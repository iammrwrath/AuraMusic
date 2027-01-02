/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ai

import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber

/**
 * Generates a curated YouTube Music tracklist from a natural-language mood/vibe prompt
 * using the user's configured BYOK LLM settings (OpenRouter, OpenAI, Gemini, Claude, etc.).
 */
object AiPlaylistGenerator {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient by lazy { HttpClient() }

    @Serializable
    private data class ChatMessage(
        val role: String,
        val content: String,
    )

    @Serializable
    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double = 0.7,
    )

    suspend fun generateTracks(
        prompt: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        count: Int = 12,
    ): Result<List<SongItem>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("AI API key is not configured in Settings -> AI"))
        }
        val endpoint = baseUrl.ifBlank { "https://openrouter.ai/api/v1/chat/completions" }
        val systemPrompt =
            "You are a music curator. Given a mood, activity, or genre prompt, return ONLY $count real songs, " +
                "one per line, formatted strictly as: Artist - Title. No numbering, no commentary."

        try {
            val requestBody = json.encodeToString(
                ChatRequest(
                    model = model.ifBlank { "google/gemini-2.5-flash-lite" },
                    messages = listOf(
                        ChatMessage(role = "system", content = systemPrompt),
                        ChatMessage(role = "user", content = prompt),
                    ),
                ),
            )

            val response = httpClient.post(endpoint) {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("AI request failed (${response.status.value})"))
            }

            val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
            val content = root["choices"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("message")
                ?.jsonObject
                ?.get("content")
                ?.jsonPrimitive
                ?.content
                .orEmpty()

            val queries = content.lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .filter { it.contains(" - ") && it.length > 4 }
                .take(count)

            val resolved = mutableListOf<SongItem>()
            for (query in queries) {
                val searchResult = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                val song = searchResult?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                if (song != null && resolved.none { it.id == song.id }) {
                    resolved.add(song)
                }
            }

            if (resolved.isEmpty()) {
                Result.failure(Exception("Could not match any generated tracks on YouTube Music"))
            } else {
                Result.success(resolved)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("AiPlaylistGenerator").e(e, "Failed to generate AI playlist")
            Result.failure(e)
        }
    }
}
