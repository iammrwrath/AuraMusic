/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.utils

data class TrackChapter(
    val title: String,
    val startMs: Long,
)

/**
 * Parses YouTube/podcast description timestamps (e.g. "0:00 Intro", "12:34 Drop", "1:05:20 Finale")
 * into sorted clickable chapters for DJ mixes, live concerts, and podcasts.
 */
object ChapterParser {
    private val lineRegex = Regex("""(?:^|\s)(\d{1,2}:)?(\d{1,2}):(\d{2})(?:\s*[-–—:|•]?\s*)(.+)""")

    fun parse(description: String?): List<TrackChapter> {
        if (description.isNullOrBlank()) return emptyList()
        val chapters = mutableListOf<TrackChapter>()
        for (rawLine in description.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val match = lineRegex.find(line) ?: continue
            val hours = match.groupValues[1].removeSuffix(":").toLongOrNull() ?: 0L
            val minutes = match.groupValues[2].toLongOrNull() ?: continue
            val seconds = match.groupValues[3].toLongOrNull() ?: continue
            if (minutes >= 60 || seconds >= 60) continue
            val title = match.groupValues[4].trim().trimStart('-', '–', '—', ':', '|', '•').trim()
            if (title.isEmpty()) continue
            val startMs = ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L
            chapters.add(TrackChapter(title = title, startMs = startMs))
        }
        return chapters
            .distinctBy { it.startMs }
            .sortedBy { it.startMs }
            .takeIf { it.size >= 2 }
            .orEmpty()
    }
}
