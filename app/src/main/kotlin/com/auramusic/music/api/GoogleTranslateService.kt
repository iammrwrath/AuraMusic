/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.api

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val googleTranslateJson = Json { ignoreUnknownKeys = true }

data class GoogleTranslationResult(
    val translatedLines: List<String>,
    val detectedSourceLanguage: String?,
    val isSameLanguage: Boolean,
)

/**
 * Free, zero-config translation client backed by Google Translate's public gtx endpoint.
 * Used for automatic live lyrics translation of non-English (and any non-target-language) songs
 * as well as fallback when no AI/DeepL API key is configured.
 */
object GoogleTranslateService {
    private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"
    private const val MAX_CHUNK_LINES = 25
    private const val MAX_CHUNK_CHARS = 2200
    private const val LINE_SEPARATOR_TOKEN = " ||| "

    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

    suspend fun translateLines(
        lines: List<String>,
        targetLanguage: String,
        maxRetries: Int = 2,
    ): Result<GoogleTranslationResult> =
        withContext(Dispatchers.IO) {
            if (lines.isEmpty()) {
                return@withContext Result.failure(Exception("Input lines are empty"))
            }

            val normalizedTarget = normalizeLangCode(targetLanguage.ifBlank { "en" })
            val chunks = chunkLines(lines)
            val allTranslated = ArrayList<String>(lines.size)
            val detectedCounts = mutableMapOf<String, Int>()

            for (chunk in chunks) {
                val chunkResult = translateChunkWithAlignment(chunk, targetLanguage.ifBlank { "en" }, maxRetries)
                if (chunkResult.isFailure) {
                    return@withContext Result.failure(
                        chunkResult.exceptionOrNull() ?: Exception("Translation failed"),
                    )
                }
                val (translatedChunk, detectedLang) = chunkResult.getOrThrow()
                if (!detectedLang.isNullOrBlank()) {
                    val norm = normalizeLangCode(detectedLang)
                    detectedCounts[norm] = (detectedCounts[norm] ?: 0) + chunk.size
                }
                allTranslated.addAll(translatedChunk)
            }

            val dominantSource = detectedCounts.maxByOrNull { it.value }?.key
            val changedCount =
                lines.indices.count { idx ->
                    val orig = normalizeForComparison(lines[idx])
                    val trans = normalizeForComparison(allTranslated.getOrElse(idx) { "" })
                    orig.isNotEmpty() && trans.isNotEmpty() && orig != trans
                }

            val nonTrivialCount = lines.count { normalizeForComparison(it).isNotEmpty() }
            val changeRatio = if (nonTrivialCount > 0) changedCount.toFloat() / nonTrivialCount else 0f

            // Treat as same-language only when Google detects the target language AND almost no lines changed.
            // This preserves translation for bilingual / Spanglish / K-pop-with-English-chorus tracks.
            val isSameLanguage =
                (dominantSource != null && dominantSource == normalizedTarget && changeRatio < 0.12f) ||
                    changedCount == 0

            Result.success(
                GoogleTranslationResult(
                    translatedLines = allTranslated,
                    detectedSourceLanguage = dominantSource,
                    isSameLanguage = isSameLanguage,
                ),
            )
        }

    private suspend fun translateChunkWithAlignment(
        chunk: List<String>,
        targetLanguage: String,
        maxRetries: Int,
    ): Result<Pair<List<String>, String?>> {
        val joined = chunk.joinToString("\n")
        val rawResult = requestTranslation(joined, targetLanguage, maxRetries)
        if (rawResult.isFailure) {
            return Result.failure(rawResult.exceptionOrNull() ?: Exception("Translation failed"))
        }

        val (translatedText, detectedLang) = rawResult.getOrThrow()
        val splitLines = translatedText.split("\n").map { it.trim() }

        if (splitLines.size == chunk.size) {
            return Result.success(splitLines to detectedLang)
        }

        // Fallback: retry with explicit delimiter when Google merges or splits newlines
        val delimited = chunk.joinToString(LINE_SEPARATOR_TOKEN)
        val delimitedResult = requestTranslation(delimited, targetLanguage, maxRetries)
        if (delimitedResult.isSuccess) {
            val (delimitedText, delimitedLang) = delimitedResult.getOrThrow()
            val parts = delimitedText.split(Regex("\\s*\\|\\|\\|\\s*")).map { it.trim() }
            if (parts.size == chunk.size) {
                return Result.success(parts to (delimitedLang ?: detectedLang))
            }
        }

        // Final alignment safety: pad or trim so we always keep 1:1 timestamp alignment
        val aligned =
            List(chunk.size) { idx ->
                splitLines.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: chunk[idx]
            }
        return Result.success(aligned to detectedLang)
    }

    private suspend fun requestTranslation(
        text: String,
        targetLanguage: String,
        maxRetries: Int,
    ): Result<Pair<String, String?>> {
        val url = "$ENDPOINT?client=gtx&sl=auto&tl=$targetLanguage&dt=t"
        val formBody =
            FormBody
                .Builder()
                .add("q", text)
                .build()

        repeat(maxRetries) { attempt ->
            try {
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                        .post(formBody)
                        .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val err = Exception("HTTP ${response.code}: ${response.message}")
                        if (response.code >= 500 || response.code == 429) throw err
                        return Result.failure(err)
                    }

                    val root = googleTranslateJson.parseToJsonElement(body).jsonArray
                    val segments = root.getOrNull(0) as? JsonArray
                        ?: return Result.failure(Exception("Unexpected translation response"))

                    val translatedBuilder = StringBuilder()
                    for (segment in segments) {
                        val segmentArray = segment as? JsonArray ?: continue
                        val part = segmentArray.getOrNull(0)?.jsonPrimitive?.contentOrNull
                        if (part != null) {
                            translatedBuilder.append(part)
                        }
                    }

                    val detectedLang = root.getOrNull(2)?.jsonPrimitive?.contentOrNull
                    return Result.success(translatedBuilder.toString() to detectedLang)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (attempt == maxRetries - 1) return Result.failure(error)
                delay(500L * (attempt + 1))
            }
        }

        return Result.failure(Exception("Max retries exceeded"))
    }

    private fun chunkLines(lines: List<String>): List<List<String>> {
        val chunks = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var currentChars = 0

        for (line in lines) {
            val lineLen = line.length + 1
            if (current.isNotEmpty() && (current.size >= MAX_CHUNK_LINES || currentChars + lineLen > MAX_CHUNK_CHARS)) {
                chunks.add(current)
                current = mutableListOf()
                currentChars = 0
            }
            current.add(line)
            currentChars += lineLen
        }
        if (current.isNotEmpty()) {
            chunks.add(current)
        }
        return chunks
    }

    internal fun normalizeLangCode(code: String): String {
        val lower = code.trim().lowercase()
        return when {
            lower.startsWith("zh") -> "zh"
            lower.startsWith("pt") -> "pt"
            lower.startsWith("en") -> "en"
            lower.startsWith("es") -> "es"
            lower.startsWith("fr") -> "fr"
            lower.contains("-") -> lower.substringBefore("-")
            lower.contains("_") -> lower.substringBefore("_")
            else -> lower
        }
    }

    private fun normalizeForComparison(text: String): String =
        text
            .lowercase()
            .replace(Regex("[\\p{Punct}\\s]+"), "")
}
