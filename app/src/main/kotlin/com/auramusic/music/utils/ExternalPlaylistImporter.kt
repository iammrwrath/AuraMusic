/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.utils

import com.auramusic.music.db.MusicDatabase
import com.auramusic.music.db.entities.PlaylistEntity
import com.auramusic.music.db.entities.PlaylistSongMap
import com.auramusic.music.models.toMediaMetadata
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime

data class ExternalImportResult(
    val playlistName: String,
    val importedCount: Int,
    val totalParsed: Int,
    val duplicatesSkipped: Int,
)

/**
 * Imports public Spotify or Apple Music playlist URLs by parsing public embed/JSON-LD
 * track metadata and matching each track on YouTube Music via InnerTube search,
 * with automatic duplicate track prevention.
 */
object ExternalPlaylistImporter {

    private val titleTagRegex = Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val spotifyEmbedTrackRegex = Regex("\"title\":\"([^\"]+)\",\"subtitle\":\"([^\"]+)\"")
    private val appleMusicTrackRegex = Regex("\"name\":\"([^\"]+)\"[^\\}]*?\"byArtist\":\\[?\\{\"@type\":\"MusicGroup\",\"name\":\"([^\"]+)\"")
    private val jsonLdNameRegex = Regex("\"@type\":\"MusicPlaylist\"[^\\}]*?\"name\":\"([^\"]+)\"")

    suspend fun importFromUrl(
        rawUrl: String,
        database: MusicDatabase,
        onProgress: ((matched: Int, total: Int) -> Unit)? = null,
    ): Result<ExternalImportResult> = withContext(Dispatchers.IO) {
        try {
            val trimmed = rawUrl.trim()
            val (playlistName, tracks) = when {
                trimmed.contains("spotify.com/playlist/", ignoreCase = true) -> fetchSpotifyPlaylist(trimmed)
                trimmed.contains("music.apple.com/", ignoreCase = true) -> fetchAppleMusicPlaylist(trimmed)
                else -> return@withContext Result.failure(
                    IllegalArgumentException("Paste a public Spotify or Apple Music playlist URL"),
                )
            }

            if (tracks.isEmpty()) {
                return@withContext Result.failure(
                    Exception("Could not read tracks from that URL. Make sure the playlist is public."),
                )
            }

            val seenIds = LinkedHashSet<String>()
            val matchedSongs = mutableListOf<SongItem>()
            var duplicatesSkipped = 0

            tracks.forEachIndexed { idx, (title, artist) ->
                val query = if (artist.isNotBlank()) "$title $artist" else title
                val found = try {
                    YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                        .getOrNull()
                        ?.items
                        ?.filterIsInstance<SongItem>()
                        ?.firstOrNull()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }

                if (found != null) {
                    if (seenIds.add(found.id)) {
                        matchedSongs.add(found)
                    } else {
                        duplicatesSkipped++
                    }
                }
                onProgress?.invoke(idx + 1, tracks.size)
            }

            if (matchedSongs.isEmpty()) {
                return@withContext Result.failure(Exception("No matching songs found on YouTube Music"))
            }

            val playlistEntity = PlaylistEntity(
                name = playlistName.ifBlank { "Imported Playlist" },
                createdAt = LocalDateTime.now(),
                lastUpdateTime = LocalDateTime.now(),
                // Library playlist queries only return bookmarked playlists.
                bookmarkedAt = LocalDateTime.now(),
                isEditable = true,
            )
            database.withTransaction {
                insert(playlistEntity)
                matchedSongs.forEachIndexed { pos, song ->
                    insert(song.toMediaMetadata())
                    insert(
                        PlaylistSongMap(
                            songId = song.id,
                            playlistId = playlistEntity.id,
                            position = pos,
                        ),
                    )
                }
            }

            Result.success(
                ExternalImportResult(
                    playlistName = playlistEntity.name,
                    importedCount = matchedSongs.size,
                    totalParsed = tracks.size,
                    duplicatesSkipped = duplicatesSkipped,
                ),
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchSpotifyPlaylist(url: String): Pair<String, List<Pair<String, String>>> {
        val playlistId = url.substringAfter("playlist/").substringBefore("?").substringBefore("/")
        val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
        val html = httpGet(embedUrl)

        val rawTitle = titleTagRegex.find(html)?.groupValues?.get(1)
            ?.replace(" | Spotify", "", ignoreCase = true)
            ?.let(::unescapeHtml)
            ?.trim()
            .orEmpty()
            .ifBlank { "Spotify Import" }

        val tracks = spotifyEmbedTrackRegex.findAll(html)
            .map { m ->
                unescapeJson(m.groupValues[1]) to unescapeJson(m.groupValues[2])
            }
            .filter { (t, _) -> t.isNotBlank() }
            .distinctBy { "${it.first.lowercase()}|${it.second.lowercase()}" }
            .take(100)
            .toList()

        return rawTitle to tracks
    }

    private fun fetchAppleMusicPlaylist(url: String): Pair<String, List<Pair<String, String>>> {
        val html = httpGet(url)
        val rawTitle = jsonLdNameRegex.find(html)?.groupValues?.get(1)
            ?.let(::unescapeJson)
            ?: titleTagRegex.find(html)?.groupValues?.get(1)
                ?.substringBefore(" - Apple Music")
                ?.let(::unescapeHtml)
                ?.trim()
            ?: "Apple Music Import"

        val tracks = appleMusicTrackRegex.findAll(html)
            .map { m ->
                unescapeJson(m.groupValues[1]) to unescapeJson(m.groupValues[2])
            }
            .filter { (t, _) -> t.isNotBlank() }
            .distinctBy { "${it.first.lowercase()}|${it.second.lowercase()}" }
            .take(100)
            .toList()

        return rawTitle to tracks
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
            )
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Playlist page returned HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun unescapeJson(value: String): String =
        value.replace("\\\"", "\"")
            .replace("\\u0026", "&")
            .replace("\\u0027", "'")
            .replace("\\\\", "\\")

    private fun unescapeHtml(value: String): String =
        value.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
}
