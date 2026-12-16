#!/usr/bin/env python3
"""
AuraMusic AI Issue Solver
Analyzes mobile diagnostic reports and GitHub Issues using Gemini,
identifies the root cause in the codebase, and applies a validated code fix.
"""

import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

DEFAULT_MODEL = "gemini-2.5-flash"
FALLBACK_MODELS = [
    "gemini-2.5-flash",
    "gemini-2.5-flash-lite",
    "gemini-flash-latest",
    "gemini-flash-lite-latest",
]
ALLOWED_SOURCE_RE = re.compile(r"^(app|innertube)/src/main/.*\.(kt|java)$")
MAX_FILE_CHARS = 300_000
MAX_TOTAL_CONTEXT_CHARS = 600_000
API_TIMEOUT_SECONDS = 180
MAX_OUTPUT_TOKENS = 65536


def get_env_var(name: str, default: str = "") -> str:
    return os.environ.get(name, default).strip()


def load_issue_details() -> tuple[str, str, str]:
    """Loads issue metadata from environment variables or an optional JSON file."""
    issue_json_path = get_env_var("ISSUE_JSON_PATH")
    if issue_json_path and os.path.isfile(issue_json_path):
        with open(issue_json_path, "r", encoding="utf-8") as f:
            data = json.load(f)
        title = str(data.get("title") or "Diagnostic Report").strip()
        body = str(data.get("body") or "").strip()
        number = str(data.get("number") or get_env_var("ISSUE_NUMBER", "0")).strip()
        return title, body, number

    return (
        get_env_var("ISSUE_TITLE", "Diagnostic Report"),
        get_env_var("ISSUE_BODY", ""),
        get_env_var("ISSUE_NUMBER", "0"),
    )


def write_summary(markdown: str) -> None:
    """Writes summary markdown both locally and to GitHub Actions step summary."""
    with open("ai_solution_summary.md", "w", encoding="utf-8") as f:
        f.write(markdown)

    step_summary_path = get_env_var("GITHUB_STEP_SUMMARY")
    if step_summary_path:
        try:
            with open(step_summary_path, "a", encoding="utf-8") as f:
                f.write(markdown.rstrip() + "\n\n")
        except OSError as e:
            print(f"[!] Could not write GITHUB_STEP_SUMMARY: {e}", file=sys.stderr)


def collect_source_files() -> list[str]:
    """Returns all Kotlin/Java source files under allowed modules."""
    all_files = []
    for root in ("app/src/main", "innertube/src/main"):
        root_path = Path(root)
        if not root_path.exists():
            continue
        for p in root_path.rglob("*"):
            if p.is_file() and p.suffix in (".kt", ".java"):
                all_files.append(p.as_posix())
    all_files.sort()
    return all_files


def search_candidate_files(issue_text: str, all_files: list[str] | None = None) -> list[str]:
    """
    Finds and ranks source files referenced in the issue body, stack traces,
    and flight recorder logs.
    """
    if all_files is None:
        all_files = collect_source_files()

    scores = {f: 0 for f in all_files}
    issue_lower = issue_text.lower()

    # 1. Direct stack trace matches (e.g., at com.auramusic...ClassName(File.kt:123))
    st_matches = re.findall(r"([A-Za-z0-9_]+\.(?:kt|java))", issue_text)
    for fn in set(st_matches):
        for f in all_files:
            if f.endswith("/" + fn):
                scores[f] += 10000

    # 1b. Kotlin top-level synthetic class matches (e.g. UtilsKt, SyncUtilsKt)
    kt_matches = re.findall(r"([A-Za-z0-9_]+)Kt\b", issue_text)
    for stem in set(kt_matches):
        for f in all_files:
            if Path(f).stem == stem:
                scores[f] += 10000

    # 2. Log tag matches (e.g., [20:40:28.344] W/MusicService :)
    # Android log tags are often truncated to 15 chars, so map known prefixes too.
    tag_aliases = {
        "innertubeextrac": ("InnerTubeXPlayer",),
        "playerclientdir": ("InnerTubeXPlayer", "PlayerConnection"),
        "discordsvc": ("DiscordRpcManager", "DiscordGateway"),
        "volumenormaliza": ("VolumeNormalizationAudioProcessor",),
        "videoplayermana": ("VideoPlayerManager",),
        "potokengenerato": ("PoTokenGenerator",),
        "customequalizer": ("CustomEqualizerAudioProcessor",),
    }
    tag_matches = re.findall(r"\[\d{2}:\d{2}:\d{2}\.\d{3}\]\s+([EWDIV])/([A-Za-z0-9_]+)", issue_text)
    tag_counts: dict[tuple[str, str], int] = {}
    for level, tag in tag_matches:
        key = (level, tag.lower())
        tag_counts[key] = min(tag_counts.get(key, 0) + 1, 3)

    for (level, tag_lower), count in tag_counts.items():
        pts = {"E": 5000, "W": 4000, "D": 1200, "I": 1000, "V": 300}.get(level, 500) * count
        alias_stems = {s.lower() for s in tag_aliases.get(tag_lower, ())}
        for f in all_files:
            stem_lower = Path(f).stem.lower()
            if (
                stem_lower == tag_lower
                or stem_lower.startswith(tag_lower)
                or stem_lower in alias_stems
            ):
                scores[f] += pts

    # 3. Domain error keywords in issue text
    playback_keywords = [
        "ExoPlaybackException", "Source error", "MatroskaExtractor", "EOFException",
        "errorCode=2000", "AudioTrack", "DefaultExtractorInput", "ProgressiveMediaPeriod",
        "playQueue called before player", "ForegroundServiceStartNotAllowedException",
        "EJS solve failed", "poToken generation timed out", "StreamResolveException",
        "no playable clients", "keeps skipping", "keep skipping", "songs skip",
        "song skip", "skipping",
    ]
    has_playback_issue = any(k.lower() in issue_lower for k in playback_keywords)
    if has_playback_issue:
        for f in all_files:
            if f.endswith("/MusicService.kt"):
                scores[f] += 15000
            elif f.endswith("/InnerTubeXPlayer.kt"):
                scores[f] += 10000
            elif f.endswith("/PlayerConnection.kt"):
                scores[f] += 8000
            elif f.endswith("/DownloadUtil.kt"):
                scores[f] += 6000

    discord_keywords = ["discord", "discordsvc", "discordrpc", "ktor", "presence"]
    if any(k in issue_lower for k in discord_keywords):
        for f in all_files:
            if f.endswith("/DiscordRpcManager.kt") or f.endswith("/DiscordGateway.kt"):
                scores[f] += 12000

    theme_keywords = ["theme", "color", "colors", "dark mode", "light mode", "ui/ux", "contrast", "clash"]
    if any(k in issue_lower for k in theme_keywords):
        for f in all_files:
            if f.endswith("/Theme.kt") or f.endswith("/PlayerColorExtractor.kt") or f.endswith("/ThemeScreen.kt"):
                scores[f] += 12000

    # 4. PascalCase identifiers mentioned in text (excluding common noisy keywords)
    ignore_words = {
        "Android", "Google", "Pixel", "FlightRecorder", "Diagnostics", "AuraMusic",
        "Metrolist", "Exception", "String", "Error", "Caused", "Thread", "DefaultDispatcher",
        "Handler", "Looper", "HandlerThread", "ThreadPoolExecutor",
    }
    class_matches = re.findall(r"\b([A-Z][A-Za-z0-9_]{3,})\b", issue_text)
    for cls in set(class_matches):
        if cls in ignore_words:
            continue
        for f in all_files:
            if Path(f).stem == cls:
                scores[f] += 150

    ranked_files = [f for f, s in sorted(scores.items(), key=lambda x: x[1], reverse=True) if s > 0]

    # Ensure core playback files are included when playback symptoms are reported
    if has_playback_issue:
        fallback_playback = [
            "app/src/main/kotlin/com/auramusic/music/playback/MusicService.kt",
            "app/src/main/kotlin/com/auramusic/music/playback/PlayerConnection.kt",
        ]
        for fb in reversed(fallback_playback):
            if fb in scores and fb not in ranked_files[:5]:
                ranked_files.insert(0, fb)

    if not ranked_files:
        default_fallbacks = [
            "app/src/main/kotlin/com/auramusic/music/playback/MusicService.kt",
            "app/src/main/kotlin/com/auramusic/music/playback/PlayerConnection.kt",
        ]
        ranked_files = [f for f in default_fallbacks if f in scores]

    return ranked_files[:5]


def extract_response_text(res_data: dict) -> tuple[str, str]:
    """
    Extracts non-thought response text and finishReason from a Gemini
    generateContent JSON payload.
    """
    candidates = res_data.get("candidates") or []
    if not candidates:
        block_reason = (res_data.get("promptFeedback") or {}).get("blockReason", "UNKNOWN")
        raise RuntimeError(f"Gemini returned no candidates (blockReason={block_reason})")

    candidate = candidates[0]
    finish_reason = candidate.get("finishReason", "UNKNOWN")
    parts = (candidate.get("content") or {}).get("parts") or []

    text_chunks = [
        p["text"]
        for p in parts
        if isinstance(p, dict) and "text" in p and not p.get("thought", False)
    ]
    return "".join(text_chunks).strip(), finish_reason


def call_gemini_api(api_key: str, prompt: str, primary_model: str = DEFAULT_MODEL) -> str:
    """Calls Gemini generateContent REST API with retries and active-model fallback."""
    models_to_try = []
    for m in [primary_model, *FALLBACK_MODELS]:
        if m and m not in models_to_try:
            models_to_try.append(m)

    payload = {
        "contents": [
            {
                "parts": [
                    {"text": prompt}
                ]
            }
        ],
        "generationConfig": {
            "maxOutputTokens": MAX_OUTPUT_TOKENS,
        },
    }
    encoded_payload = json.dumps(payload).encode("utf-8")

    last_error = None
    for model in models_to_try:
        url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={api_key}"

        for attempt in (1, 2):
            req = urllib.request.Request(
                url,
                data=encoded_payload,
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            try:
                print(f"[*] Querying Gemini model: {model} (attempt {attempt})...", flush=True)
                with urllib.request.urlopen(req, timeout=API_TIMEOUT_SECONDS) as response:
                    res_data = json.loads(response.read().decode("utf-8"))

                text, finish_reason = extract_response_text(res_data)
                usage = res_data.get("usageMetadata") or {}
                print(
                    f"[*] Model {model} responded (finishReason={finish_reason}, "
                    f"promptTokens={usage.get('promptTokenCount')}, "
                    f"outputTokens={usage.get('candidatesTokenCount')}, "
                    f"thoughtTokens={usage.get('thoughtsTokenCount')})",
                    flush=True,
                )
                if not text:
                    raise RuntimeError(
                        f"Model {model} returned empty text (finishReason={finish_reason})"
                    )
                return text
            except urllib.error.HTTPError as e:
                err_body = e.read().decode("utf-8", errors="ignore")
                print(f"[!] Model {model} HTTP Error {e.code}: {err_body}", file=sys.stderr, flush=True)
                last_error = e
                if e.code in (429, 500, 503) and attempt == 1:
                    time.sleep(5)
                    continue
                if e.code in (400, 404, 429, 500, 503):
                    break
                raise
            except Exception as e:
                print(f"[!] Model {model} unexpected error: {e}", file=sys.stderr, flush=True)
                last_error = e
                if attempt == 1:
                    time.sleep(3)
                    continue
                break

    if last_error:
        raise last_error
    raise RuntimeError("All Gemini model attempts failed.")


def normalize_repo_path(raw_path: str) -> str:
    """Normalizes a model-supplied relative path and validates it is an allowed Kotlin/Java file."""
    cleaned = raw_path.strip().strip("`\"'")
    if cleaned.startswith("a/") or cleaned.startswith("b/"):
        cleaned = cleaned[2:]
    cleaned = cleaned.lstrip("./")

    if not ALLOWED_SOURCE_RE.match(cleaned):
        raise ValueError(f"Disallowed target path: {cleaned}")

    repo_root = Path.cwd().resolve()
    resolved = (repo_root / cleaned).resolve()
    try:
        resolved.relative_to(repo_root)
    except ValueError as exc:
        raise ValueError(f"Path escapes repository root: {cleaned}") from exc

    return cleaned


def extract_search_replace_edits(response_text: str) -> list[tuple[str, str, str]]:
    """
    Extracts structured SEARCH/REPLACE blocks of the form:
    ### FILE: path/to/File.kt
    <<<<<<< SEARCH
    ...
    =======
    ...
    >>>>>>> REPLACE
    Supports multiple SEARCH/REPLACE blocks under a single FILE header and empty replacements.
    """
    normalized = response_text.replace("\r\n", "\n")
    edits: list[tuple[str, str, str]] = []
    file_header_re = re.compile(r"(?m)^###\s*FILE:\s*([^\n]+?)\s*$")
    block_re = re.compile(
        r"<<<<<<< SEARCH[ \t]*\n(.*?)\n=======[ \t]*\n(.*?)>>>>>>> REPLACE",
        re.DOTALL,
    )

    headers = list(file_header_re.finditer(normalized))
    for i, hdr in enumerate(headers):
        path = hdr.group(1).strip()
        section_start = hdr.end()
        section_end = headers[i + 1].start() if i + 1 < len(headers) else len(normalized)
        section = normalized[section_start:section_end]
        for block in block_re.finditer(section):
            search_block = block.group(1)
            replace_block = block.group(2)
            if replace_block.endswith("\n"):
                replace_block = replace_block[:-1]
            edits.append((path, search_block, replace_block))
    return edits


def find_unique_span(content: str, search_block: str) -> tuple[int, int] | None:
    """
    Finds a unique span (start, end) for search_block inside content.
    Falls back to trailing-whitespace-insensitive line matching if exact match fails.
    """
    idx = content.find(search_block)
    if idx != -1:
        if content.find(search_block, idx + 1) != -1:
            return None  # ambiguous
        return idx, idx + len(search_block)

    # Trailing-whitespace tolerant line match
    content_lines = content.splitlines(keepends=True)
    search_lines = [line.rstrip() for line in search_block.splitlines()]
    if not search_lines:
        return None

    stripped_content = [line.rstrip() for line in content_lines]
    n = len(search_lines)
    matches = []
    for i in range(len(stripped_content) - n + 1):
        if stripped_content[i : i + n] == search_lines:
            matches.append(i)

    if len(matches) != 1:
        return None

    start_line = matches[0]
    start_char = sum(len(l) for l in content_lines[:start_line])
    end_char = sum(len(l) for l in content_lines[: start_line + n])
    # Preserve trailing newline if search_block didn't end with one
    if end_char > start_char and content[end_char - 1] == "\n" and not search_block.endswith("\n"):
        end_char -= 1
    return start_char, end_char


def apply_search_replace_edits(edits: list[tuple[str, str, str]]) -> tuple[bool, str]:
    """Applies all SEARCH/REPLACE edits atomically to the working tree."""
    original_contents: dict[str, str] = {}
    pending_contents: dict[str, str] = {}

    for raw_path, search_block, replace_block in edits:
        try:
            rel_path = normalize_repo_path(raw_path)
        except ValueError as e:
            return False, str(e)

        if rel_path not in pending_contents:
            if not os.path.isfile(rel_path):
                return False, f"Target file does not exist: {rel_path}"
            with open(rel_path, "r", encoding="utf-8") as f:
                data = f.read()
            original_contents[rel_path] = data
            pending_contents[rel_path] = data

        content = pending_contents[rel_path]
        span = find_unique_span(content, search_block)
        if span is None:
            preview = search_block.splitlines()[0] if search_block else ""
            return (
                False,
                f"Could not uniquely match SEARCH block in {rel_path} (starts with: {preview!r})",
            )

        start, end = span
        pending_contents[rel_path] = content[:start] + replace_block + content[end:]

    changed = any(pending_contents[p] != original_contents[p] for p in pending_contents)
    if not changed:
        return False, "SEARCH/REPLACE edits produced no file changes."

    for rel_path, updated in pending_contents.items():
        if updated != original_contents[rel_path]:
            with open(rel_path, "w", encoding="utf-8") as f:
                f.write(updated)

    return True, ""


def extract_patch(response_text: str) -> str:
    """Extracts a Git unified diff patch from the model response as a fallback."""
    match = re.search(r"```(?:diff|patch)?\s+(diff --git .*?)```", response_text, re.DOTALL)
    if match:
        return match.group(1).strip() + "\n"

    match = re.search(r"```(?:diff|patch)?\s+(--- [ab]/.*?)```", response_text, re.DOTALL)
    if match:
        return match.group(1).strip() + "\n"

    match = re.search(r"```diff\s+(.*?)\s+```", response_text, re.DOTALL)
    if match and ("--- " in match.group(1) or "@@" in match.group(1)):
        return match.group(1).strip() + "\n"

    return ""


def apply_unified_diff(patch_content: str) -> tuple[bool, str]:
    """Attempts to apply a unified diff patch via git apply."""
    patch_file = "ai_fix.patch"
    with open(patch_file, "w", encoding="utf-8") as f:
        f.write(patch_content)

    try:
        apply_proc = subprocess.run(
            ["git", "apply", "--ignore-whitespace", "--recount", patch_file],
            capture_output=True,
            text=True,
        )
        if apply_proc.returncode != 0:
            print(f"[!] Standard git apply failed: {apply_proc.stderr}", flush=True)
            print("[*] Trying git apply with 3-way merge...", flush=True)
            apply_proc = subprocess.run(
                ["git", "apply", "-3", patch_file],
                capture_output=True,
                text=True,
            )

        if apply_proc.returncode != 0:
            subprocess.run(["git", "checkout", "--", "."], capture_output=True)
            return False, apply_proc.stderr.strip()

        return True, ""
    finally:
        if os.path.exists(patch_file):
            os.remove(patch_file)


def extract_diagnosis(response_text: str) -> str:
    match = re.search(r"##\s*DIAGNOSIS\s+(.*?)(?=##\s*PATCH|$)", response_text, re.DOTALL)
    return match.group(1).strip() if match else "AI automated diagnosis completed."


def response_explicitly_no_patch(response_text: str) -> bool:
    patch_section = re.search(r"##\s*PATCH\s+(.*)$", response_text, re.DOTALL)
    if not patch_section:
        return False
    body = patch_section.group(1).strip()
    body_unwrapped = re.sub(r"^```[a-zA-Z]*\s*|\s*```$", "", body, flags=re.DOTALL).strip()
    if not body_unwrapped:
        return False
    first_line = body_unwrapped.splitlines()[0].strip().strip("`*_.").lower()
    return first_line in ("none", "n/a", "no patch", "no patch needed")


def build_code_context(candidate_files: list[str]) -> str:
    files_context = []
    total_chars = 0
    for fpath in candidate_files:
        if not os.path.isfile(fpath):
            continue
        with open(fpath, "r", encoding="utf-8", errors="ignore") as f:
            content = f.read()

        remaining = MAX_TOTAL_CONTEXT_CHARS - total_chars
        if remaining <= 1000:
            break

        limit = min(MAX_FILE_CHARS, remaining)
        if len(content) > limit:
            content = content[:limit] + "\n... [truncated for context limit]"
        files_context.append(f"=== FILE: {fpath} ===\n{content}")
        total_chars += len(content)

    return "\n\n".join(files_context)


def try_apply_response(response_text: str) -> tuple[bool, bool, str]:
    """
    Parses and applies edits from response_text.
    Returns (had_edits, applied_ok, error_message).
    """
    edits = extract_search_replace_edits(response_text)
    if edits:
        print(f"[*] Found {len(edits)} SEARCH/REPLACE edit(s). Applying...", flush=True)
        ok, err = apply_search_replace_edits(edits)
        return True, ok, err

    patch_content = extract_patch(response_text)
    if patch_content:
        print("[*] Found unified diff patch. Attempting git apply...", flush=True)
        ok, err = apply_unified_diff(patch_content)
        return True, ok, err

    return False, False, "No SEARCH/REPLACE blocks or unified diff found in response."


def main() -> None:
    issue_title, issue_body, issue_number = load_issue_details()
    model_name = get_env_var("GEMINI_MODEL", DEFAULT_MODEL) or DEFAULT_MODEL

    api_key = get_env_var("GEMINI_API_KEY")
    if not api_key:
        msg = (
            f"### AI Issue Solver — Configuration Error\n\n"
            f"`GEMINI_API_KEY` is not configured in repository secrets for Issue #{issue_number}.\n"
        )
        print("ERROR: GEMINI_API_KEY environment variable is not set.", file=sys.stderr, flush=True)
        write_summary(msg)
        sys.exit(1)

    print(f"[*] Processing Issue #{issue_number}: {issue_title}", flush=True)
    print(f"[*] Configured Gemini Model: {model_name}", flush=True)

    full_issue_text = f"{issue_title}\n\n{issue_body}"
    all_files = collect_source_files()
    candidate_files = search_candidate_files(full_issue_text, all_files=all_files)
    print(f"[*] Top ranked candidate source files: {candidate_files}", flush=True)

    code_context_str = build_code_context(candidate_files)
    if not code_context_str:
        print("ERROR: No candidate Kotlin/Java source files could be loaded.", file=sys.stderr, flush=True)
        sys.exit(1)

    prompt = f"""You are an expert Android Kotlin engineer working on the AuraMusic music app (package `com.auramusic.music`).
A user reported the following bug / diagnostic report from their mobile device:

--- ISSUE TITLE ---
{issue_title}

--- ISSUE DETAILS & FLIGHT RECORDER LOGS ---
{issue_body}

--- SOURCE CODE CONTEXT ---
{code_context_str}

Instructions:
1. Determine whether the diagnostic report, user description, and logs indicate a concrete, fixable bug in the provided source files.
   - IMPORTANT: Repeated `W/MusicService : playQueue called before player initialization`, `ForegroundServiceStartNotAllowedException`, `EJS solve failed`, or repeated unintended track skipping/clearing in `MusicService` are CRITICAL playback bugs — never dismiss those as healthy operation.
   - If the report shows completely normal/healthy operation with no identifiable bug in the provided source files, explain why in `## DIAGNOSIS` and output exactly `None` under `## PATCH`.
2. If a concrete bug IS present in the provided source files:
   - Explain the root cause clearly under `## DIAGNOSIS`.
   - Provide minimal, safe, Kotlin 2.x / Android-clean code edits under `## PATCH` using one or more exact `SEARCH/REPLACE` blocks (preferred):

### FILE: app/src/main/kotlin/com/auramusic/music/path/ToFile.kt
<<<<<<< SEARCH
exact existing lines copied verbatim from SOURCE CODE CONTEXT
=======
replacement lines
>>>>>>> REPLACE

   - Rules for edits:
     - Only modify existing files under `app/src/main/.../*.kt` or `innertube/src/main/.../*.kt` (or `.java`).
     - Copy the `SEARCH` lines verbatim from `SOURCE CODE CONTEXT` with enough surrounding context (3–8 lines) so the match is unique.
     - Do not invent APIs, imports, or database schema changes.

Format your response strictly as:
## DIAGNOSIS
<Root cause explanation or confirmation of healthy/non-actionable report>

## PATCH
<One or more ### FILE / SEARCH/REPLACE blocks, OR literally `None` if no code change is warranted>
"""

    print(f"[*] Contacting Gemini API ({model_name}) for diagnosis and code fix...", flush=True)
    try:
        response_text = call_gemini_api(api_key, prompt, primary_model=model_name)
    except Exception as e:
        print(f"[!] Gemini API query failed: {e}", file=sys.stderr, flush=True)
        if isinstance(e, urllib.error.HTTPError) and e.code == 402:
            msg = (
                f"### AI Issue Solver — Gemini Billing Required (Issue #{issue_number})\n\n"
                f"The Gemini API rejected this run because the configured project's prepaid "
                f"credits are depleted (HTTP 402).\n\n"
                f"Add billing/credits at "
                f"[Google AI Studio](https://aistudio.google.com/billing), then rerun this workflow."
            )
            write_summary(msg)
            sys.exit(0)
        write_summary(
            f"### AI Issue Solver — API Error (Issue #{issue_number})\n\n"
            f"Automated diagnosis failed while contacting Gemini:\n\n"
            f"> `{e}`\n"
        )
        sys.exit(1)

    diagnosis = extract_diagnosis(response_text)
    print(f"[*] Diagnosis preview:\n{diagnosis[:1500]}", flush=True)

    had_edits, applied_ok, apply_error = try_apply_response(response_text)

    # Single repair turn if the model proposed edits that failed to apply,
    # or omitted a patch without explicitly declaring `None`.
    should_repair = (had_edits and not applied_ok) or (
        not had_edits and not response_explicitly_no_patch(response_text)
    )
    if should_repair:
        print(f"[!] Initial patch attempt did not apply ({apply_error}). Requesting repair...", flush=True)
        repair_prompt = f"""Your previous response for Issue #{issue_number} could not be applied automatically.

Failure reason:
{apply_error}

Your previous diagnosis:
{diagnosis}

Available source code context:
{code_context_str}

Please either:
1. Output corrected `### FILE: ...` + `<<<<<<< SEARCH` / `=======` / `>>>>>>> REPLACE` blocks where every `SEARCH` block is copied VERBATIM from the source code context above and matches uniquely, OR
2. If no concrete code fix is warranted from the provided files, output literally `None` under `## PATCH`.

Respond strictly in this format:
## DIAGNOSIS
<brief diagnosis>

## PATCH
<corrected SEARCH/REPLACE blocks or None>
"""
        try:
            repair_response = call_gemini_api(api_key, repair_prompt, primary_model=model_name)
            diagnosis = extract_diagnosis(repair_response) or diagnosis
            had_edits, applied_ok, apply_error = try_apply_response(repair_response)
            response_text = repair_response
        except Exception as e:
            print(f"[!] Repair query failed: {e}", file=sys.stderr, flush=True)
            apply_error = f"{apply_error}; repair query failed: {e}"

    if applied_ok:
        diff_stat = subprocess.run(["git", "diff", "--stat"], capture_output=True, text=True).stdout.strip()
        diff_text = subprocess.run(["git", "diff"], capture_output=True, text=True).stdout
        print(f"[OK] Patch applied successfully!\n{diff_stat}", flush=True)
        write_summary(
            f"### AI Issue Solver — Patch Generated (Issue #{issue_number})\n\n"
            f"#### Diagnosis\n{diagnosis}\n\n"
            f"#### Changed Files\n```\n{diff_stat}\n```\n\n"
            f"<details><summary>Patch Diff</summary>\n\n```diff\n{diff_text[:12000]}\n```\n</details>\n"
        )
        sys.exit(0)

    if not had_edits and response_explicitly_no_patch(response_text):
        print("[*] Model determined no code patch is warranted for this issue.", flush=True)
        write_summary(
            f"### AI Issue Solver — No Patch Needed (Issue #{issue_number})\n\n"
            f"{diagnosis}\n"
        )
        sys.exit(0)

    # Edits were attempted or expected but failed to parse/apply
    print(f"[ERROR] Failed to produce an applicable patch: {apply_error}", file=sys.stderr, flush=True)
    write_summary(
        f"### AI Issue Solver — Patch Application Failed (Issue #{issue_number})\n\n"
        f"> Error: `{apply_error}`\n\n"
        f"#### Diagnosis\n{diagnosis}\n"
    )
    sys.exit(1)


if __name__ == "__main__":
    main()
