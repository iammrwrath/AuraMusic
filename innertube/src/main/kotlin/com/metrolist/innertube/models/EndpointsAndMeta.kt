package com.metrolist.innertube.models

import kotlinx.serialization.Serializable

typealias AccountInfo = com.metrolist.innertubex.models.AccountInfo
typealias YouTubeLocale = com.metrolist.innertubex.models.YouTubeLocale
typealias Thumbnail = com.metrolist.innertubex.models.Thumbnail
typealias Thumbnails = com.metrolist.innertubex.models.Thumbnails

@Serializable
data class BrowseEndpoint(
    val browseId: String,
    val params: String? = null,
    val browseEndpointContextSupportedConfigs: BrowseEndpointContextSupportedConfigs? = null,
) {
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
        )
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
) {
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

object ArtistConjunctions {
    @Volatile
    var conjunctions: List<String> = listOf("&", "and")
}
