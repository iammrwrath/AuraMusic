package com.metrolist.innertube.models

import kotlinx.serialization.Serializable

typealias AccountInfo = com.metrolist.innertubex.models.AccountInfo
typealias YouTubeLocale = com.metrolist.innertubex.models.YouTubeLocale
typealias Thumbnail = com.metrolist.innertubex.models.Thumbnail
typealias Thumbnails = com.metrolist.innertubex.models.Thumbnails

@Serializable
sealed class Endpoint

@Serializable
data class BrowseEndpoint(
    val browseId: String,
    val params: String? = null,
    val browseEndpointContextSupportedConfigs: BrowseEndpointContextSupportedConfigs? = null,
) : Endpoint() {
    val isArtistEndpoint: Boolean
        get() = browseId.startsWith("UC") ||
            browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType ==
            "MUSIC_PAGE_TYPE_ARTIST"

    val isAlbumEndpoint: Boolean
        get() = browseId.startsWith("MPRE") ||
            browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType ==
            "MUSIC_PAGE_TYPE_ALBUM"

    val isPlaylistEndpoint: Boolean
        get() = browseId.startsWith("VL") || browseId.startsWith("PL") ||
            browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType ==
            "MUSIC_PAGE_TYPE_PLAYLIST"

    @Serializable
    data class BrowseEndpointContextSupportedConfigs(
        val browseEndpointContextMusicConfig: BrowseEndpointContextMusicConfig,
    ) {
        @Serializable
        data class BrowseEndpointContextMusicConfig(
            val pageType: String,
        ) {
            companion object {
                const val MUSIC_PAGE_TYPE_ALBUM = "MUSIC_PAGE_TYPE_ALBUM"
                const val MUSIC_PAGE_TYPE_AUDIOBOOK = "MUSIC_PAGE_TYPE_AUDIOBOOK"
                const val MUSIC_PAGE_TYPE_PLAYLIST = "MUSIC_PAGE_TYPE_PLAYLIST"
                const val MUSIC_PAGE_TYPE_ARTIST = "MUSIC_PAGE_TYPE_ARTIST"
                const val MUSIC_PAGE_TYPE_USER_CHANNEL = "MUSIC_PAGE_TYPE_USER_CHANNEL"
                const val MUSIC_PAGE_TYPE_TRACK_LYRICS = "MUSIC_PAGE_TYPE_TRACK_LYRICS"
                const val MUSIC_PAGE_TYPE_TRACK_RELATED = "MUSIC_PAGE_TYPE_TRACK_RELATED"
                const val MUSIC_PAGE_TYPE_LIBRARY_ARTIST = "MUSIC_PAGE_TYPE_LIBRARY_ARTIST"
                const val MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE = "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE"
                const val MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE = "MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE"
            }
        }
    }
}

@Serializable
data class WatchEndpoint(
    val videoId: String? = null,
    val playlistId: String? = null,
    val playlistSetVideoId: String? = null,
    val params: String? = null,
    val index: Int? = null,
    val watchEndpointMusicSupportedConfigs: WatchEndpointMusicSupportedConfigs? = null,
) : Endpoint() {
    @Serializable
    data class WatchEndpointMusicSupportedConfigs(
        val watchEndpointMusicConfig: WatchEndpointMusicConfig,
    ) {
        @Serializable
        data class WatchEndpointMusicConfig(
            val musicVideoType: String,
        ) {
            companion object {
                const val MUSIC_VIDEO_TYPE_OMV = "MUSIC_VIDEO_TYPE_OMV"
                const val MUSIC_VIDEO_TYPE_UGC = "MUSIC_VIDEO_TYPE_UGC"
                const val MUSIC_VIDEO_TYPE_ATV = "MUSIC_VIDEO_TYPE_ATV"
                const val MUSIC_VIDEO_TYPE_PODCAST_EPISODE = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"
            }
        }
    }
}

data class MediaInfo(
    val videoId: String,
    val title: String? = null,
    val author: String? = null,
    val authorId: String? = null,
    val authorThumbnail: String? = null,
    val description: String? = null,
    val uploadDate: String? = null,
    val subscribers: String? = null,
    val viewCount: Int? = null,
    val like: Int? = null,
    val dislike: Int? = null,
)

data class YouTubeAccount(
    val name: String,
    val channelHandle: String? = null,
    val byline: String? = null,
    val thumbnailUrl: String? = null,
    val isSelected: Boolean = false,
    val signinUrl: String? = null,
    val authUser: String? = null,
    val pageId: String? = null,
    val dataSyncId: String? = null,
)

@Serializable
data class UrlEndpoint(
    val url: String,
)

@Serializable
data class RunNavigationEndpoint(
    val browseEndpoint: BrowseEndpoint? = null,
    val watchEndpoint: WatchEndpoint? = null,
    val urlEndpoint: UrlEndpoint? = null,
)

@Serializable
data class Run(
    val text: String,
    val navigationEndpoint: RunNavigationEndpoint? = null,
)

@Serializable
data class Runs(
    val runs: List<Run>? = null,
)

@Serializable
data class FeedbackEndpoint(
    val feedbackToken: String,
) : Endpoint()

@Serializable
data class DefaultServiceEndpoint(
    var subscribeEndpoint: SubscribeEndpoint? = null,
    var feedbackEndpoint: FeedbackEndpoint? = null,
) : Endpoint() {
    @Serializable
    data class SubscribeEndpoint(
        val channelIds: List<String>,
        val params: String? = null,
    ) : Endpoint()
}

@Serializable
data class ToggledServiceEndpoint(
    var feedbackEndpoint: FeedbackEndpoint? = null,
) : Endpoint()

@Serializable
data class SearchEndpoint(
    val params: String? = null,
    val query: String,
) : Endpoint()

@Serializable
data class QueueAddEndpoint(
    val queueInsertPosition: String,
    val queueTarget: QueueTarget,
) : Endpoint() {
    @Serializable
    data class QueueTarget(
        val videoId: String? = null,
        val playlistId: String? = null,
    )
}

@Serializable
data class ShareEntityEndpoint(
    val serializedShareEntity: String,
) : Endpoint()

fun List<Run>.splitBySeparator(): List<List<Run>> {
    val res = mutableListOf<List<Run>>()
    var tmp = mutableListOf<Run>()
    forEach { run ->
        if (run.text.trim() == "•") {
            res.add(tmp)
            tmp = mutableListOf()
        } else {
            tmp.add(run)
        }
    }
    res.add(tmp)
    return res
}

fun <T> List<T>.oddElements(): List<T> = filterIndexed { index, _ -> index % 2 == 0 }

fun List<Run>.splitArtistsByConjunction(): List<Run> {
    val result = mutableListOf<Run>()
    val words = ArtistConjunctions.conjunctions
    val conjunctionPattern = Regex(
        if (words.isNotEmpty()) " (${words.joinToString("|") { Regex.escape(it) }}) | & "
        else " & ",
        RegexOption.IGNORE_CASE
    )
    forEach { run ->
        val text = run.text
        if (text.contains(conjunctionPattern)) {
            val parts = text.split(conjunctionPattern)
            parts.forEachIndexed { index, part ->
                if (part.isNotBlank()) {
                    result.add(Run(part.trim(), if (index == 0) run.navigationEndpoint else null))
                }
            }
        } else if (text.trim().equals("&", ignoreCase = true) ||
            text.trim().equals("•") ||
            words.any { text.trim().equals(it, ignoreCase = true) }
        ) {
        } else {
            result.add(run)
        }
    }
    return result
}

object ArtistConjunctions {
    @Volatile
    var conjunctions: List<String> = listOf("&", "and")
}
