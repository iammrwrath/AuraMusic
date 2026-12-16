package com.auramusic.music.utils

import com.metrolist.innertube.models.SongItem

/**
 * Lightweight heuristic classifier for identifying likely AI-generated tracks
 * or unofficial AI voice covers from YouTube Music / Innertube metadata.
 */
object AiTrackDetector {
    private val explicitAiPattern = Regex(
        pattern = """(?i)(\bAI\s+(Cover|Generated|Version|Voice|Remix|Music|Song|Track)\b|\(AI\)|\[AI\]|\b(Suno|Udio)(\s+AI)?\b)""",
    )

    private val ugcSyntheticPattern = Regex(
        pattern = """(?i)\b(AI\s+vocals|voice\s+clone|ai\s+singing)\b""",
    )

    fun isLikelyAiTrack(title: String, artistNames: List<String>, isUnofficialUpload: Boolean = false): Boolean {
        if (explicitAiPattern.containsMatchIn(title)) return true
        if (artistNames.any { explicitAiPattern.containsMatchIn(it) }) return true
        if (isUnofficialUpload && ugcSyntheticPattern.containsMatchIn(title)) return true
        return false
    }

    fun isLikelyAiTrack(item: SongItem): Boolean {
        val isUnofficial = item.isVideoSong && item.album == null
        return isLikelyAiTrack(
            title = item.title,
            artistNames = item.artists.map { it.name },
            isUnofficialUpload = isUnofficial,
        )
    }
}
