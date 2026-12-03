/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.utils

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

object ListenBrainzClient {
    private const val SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient by lazy { HttpClient() }

    @Serializable
    private data class AdditionalInfo(
        val duration_ms: Int? = null,
        val media_player: String = "AuraMusic",
    )

    @Serializable
    private data class TrackMetadata(
        val artist_name: String,
        val track_name: String,
        val release_name: String? = null,
        val additional_info: AdditionalInfo? = null,
    )

    @Serializable
    private data class ListenPayload(
        val listened_at: Long? = null,
        val track_metadata: TrackMetadata,
    )

    @Serializable
    private data class SubmitListensRequest(
        val listen_type: String,
        val payload: List<ListenPayload>,
    )

    suspend fun submitNowPlaying(
        token: String,
        artist: String,
        track: String,
        album: String?,
        durationSeconds: Int?,
    ): Boolean = submit(
        token = token,
        listenType = "playing_now",
        payload = listOf(
            ListenPayload(
                listened_at = null,
                track_metadata = TrackMetadata(
                    artist_name = artist,
                    track_name = track,
                    release_name = album,
                    additional_info = AdditionalInfo(duration_ms = durationSeconds?.times(1000)),
                ),
            ),
        ),
    )

    suspend fun submitListen(
        token: String,
        artist: String,
        track: String,
        album: String?,
        durationSeconds: Int?,
        timestampSeconds: Long,
    ): Boolean = submit(
        token = token,
        listenType = "single",
        payload = listOf(
            ListenPayload(
                listened_at = timestampSeconds,
                track_metadata = TrackMetadata(
                    artist_name = artist,
                    track_name = track,
                    release_name = album,
                    additional_info = AdditionalInfo(duration_ms = durationSeconds?.times(1000)),
                ),
            ),
        ),
    )

    private suspend fun submit(
        token: String,
        listenType: String,
        payload: List<ListenPayload>,
    ): Boolean {
        if (token.isBlank()) return false
        return try {
            val body = json.encodeToString(SubmitListensRequest(listenType, payload))
            val response = httpClient.post(SUBMIT_URL) {
                header(HttpHeaders.Authorization, "Token $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (!response.status.isSuccess()) {
                Timber.tag("ListenBrainz").w("Submit failed: ${response.status}")
            }
            response.status.isSuccess()
        } catch (e: Exception) {
            Timber.tag("ListenBrainz").d(e, "Failed to submit listen")
            false
        }
    }
}
