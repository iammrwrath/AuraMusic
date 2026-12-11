package com.metrolist.innertube.utils

import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.pages.LibraryPage
import com.metrolist.innertube.pages.PlaylistPage

object YouTubeUrlParser {
    sealed class ParsedUrl {
        data class Video(val id: String) : ParsedUrl()
        data class Playlist(val id: String) : ParsedUrl()
        data class Album(val id: String) : ParsedUrl()
        data class Artist(val id: String) : ParsedUrl()
    }

    fun isYouTubeUrl(url: String): Boolean =
        com.metrolist.innertubex.utils.YouTubeUrlParser.isYouTubeUrl(url)

    fun extractVideoId(url: String): String? =
        com.metrolist.innertubex.utils.YouTubeUrlParser.extractVideoId(url)

    fun extractPlaylistId(url: String): String? =
        com.metrolist.innertubex.utils.YouTubeUrlParser.extractPlaylistId(url)

    fun parse(url: String): ParsedUrl? =
        when (val parsed = com.metrolist.innertubex.utils.YouTubeUrlParser.parse(url)) {
            is com.metrolist.innertubex.utils.YouTubeUrlParser.ParsedUrl.Video -> ParsedUrl.Video(parsed.id)
            is com.metrolist.innertubex.utils.YouTubeUrlParser.ParsedUrl.Playlist -> ParsedUrl.Playlist(parsed.id)
            is com.metrolist.innertubex.utils.YouTubeUrlParser.ParsedUrl.Album -> ParsedUrl.Album(parsed.id)
            is com.metrolist.innertubex.utils.YouTubeUrlParser.ParsedUrl.Artist -> ParsedUrl.Artist(parsed.id)
            null -> null
        }

    fun createWatchEndpoint(url: String): WatchEndpoint? {
        val ep = com.metrolist.innertubex.utils.YouTubeUrlParser.createWatchEndpoint(url) ?: return null
        return WatchEndpoint(
            videoId = ep.videoId,
            playlistId = ep.playlistId,
            index = ep.index,
            params = ep.params,
        )
    }
}

fun parseCookieString(cookie: String): Map<String, String> =
    com.metrolist.innertubex.utils.parseCookieString(cookie)

fun sha1(str: String): String =
    com.metrolist.innertubex.utils.sha1(str)

@JvmName("completedPlaylist")
suspend fun Result<PlaylistPage>.completed(): Result<PlaylistPage> =
    runCatching {
        val page = getOrThrow()
        val songs = page.songs.toMutableList()
        var continuation = page.songsContinuation
        val seenContinuations = mutableSetOf<String>()
        while (continuation != null && seenContinuations.add(continuation)) {
            val continuationPage = YouTube.playlistContinuation(continuation).getOrNull() ?: break
            songs += continuationPage.songs
            continuation = continuationPage.continuation
        }
        page.copy(
            songs = songs.distinctBy { it.setVideoId ?: it.id },
            songsContinuation = null,
        )
    }

@JvmName("completedLibrary")
suspend fun Result<LibraryPage>.completed(): Result<LibraryPage> =
    runCatching {
        val page = getOrThrow()
        val items = page.items.toMutableList()
        var continuation = page.continuation
        val seenContinuations = mutableSetOf<String>()
        while (continuation != null && seenContinuations.add(continuation)) {
            val continuationPage = YouTube.libraryContinuation(continuation).getOrNull() ?: break
            items += continuationPage.items
            continuation = continuationPage.continuation
        }
        page.copy(
            items = items,
            continuation = null,
        )
    }

internal fun parseTime(time: String?): Int? {
    if (time.isNullOrBlank()) return null
    val parts = time.trim().split(":").mapNotNull { it.toIntOrNull() }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> null
    }
}
