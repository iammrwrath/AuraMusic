/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.playback

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.Collections

@Serializable
data class SponsorBlockSegment(
    val segment: List<Double>,
    val category: String,
    val actionType: String = "skip",
    val UUID: String = "",
) {
    val startMs: Long get() = ((segment.getOrNull(0) ?: 0.0) * 1000.0).toLong()
    val endMs: Long get() = ((segment.getOrNull(1) ?: 0.0) * 1000.0).toLong()
}

object SponsorBlockClient {
    private const val API_URL = "https://sponsor.ajay.app/api/skipSegments"
    private const val CATEGORIES_JSON =
        """["music_offtopic","sponsor","intro","outro","selfpromo","interaction"]"""

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient by lazy {
        HttpClient()
    }

    private val cache: MutableMap<String, List<SponsorBlockSegment>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, List<SponsorBlockSegment>>(128, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<SponsorBlockSegment>>?): Boolean =
                    size > 200
            },
        )

    suspend fun getSkipSegments(videoId: String): List<SponsorBlockSegment> {
        if (videoId.isBlank()) return emptyList()
        cache[videoId]?.let { return it }

        return try {
            val response = httpClient.get(API_URL) {
                parameter("videoID", videoId)
                parameter("categories", CATEGORIES_JSON)
            }
            val segments = if (response.status.isSuccess()) {
                json.decodeFromString<List<SponsorBlockSegment>>(response.bodyAsText())
                    .filter { it.actionType == "skip" && it.endMs > it.startMs }
                    .sortedBy { it.startMs }
            } else {
                // 404 means no segments exist for this video
                emptyList()
            }
            cache[videoId] = segments
            segments
        } catch (e: Exception) {
            Timber.tag("SponsorBlock").d(e, "Failed to fetch segments for $videoId")
            emptyList()
        }
    }
}
