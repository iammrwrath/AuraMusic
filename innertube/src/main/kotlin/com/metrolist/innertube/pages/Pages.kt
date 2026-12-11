package com.metrolist.innertube.pages

import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.Run
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.filterExplicit
import com.metrolist.innertube.models.filterVideoSongs
import com.metrolist.innertube.models.filterYoutubeShorts

data class HomePage(
    val chips: List<Chip>? = null,
    val sections: List<Section>,
    val continuation: String? = null,
) {
    data class Chip(
        val title: String,
        val endpoint: BrowseEndpoint?,
        val deselectEndPoint: BrowseEndpoint? = null,
    )

    data class Section(
        val title: String,
        val label: String? = null,
        val thumbnail: String? = null,
        val endpoint: BrowseEndpoint? = null,
        val items: List<YTItem>,
    )

    fun filterExplicit(enabled: Boolean = true): HomePage =
        if (enabled) {
            copy(sections = sections.map { it.copy(items = it.items.filterExplicit(true)) })
        } else {
            this
        }
}

data class MoodAndGenres(
    val title: String,
    val items: List<Item>,
) {
    data class Item(
        val title: String,
        val stripeColor: Long = 0L,
        val endpoint: BrowseEndpoint,
    )
}

data class ExplorePage(
    val newReleaseAlbums: List<AlbumItem>,
    val moodAndGenres: List<MoodAndGenres.Item>,
)

data class ChartsPage(
    val sections: List<Section>,
    val continuation: String? = null,
) {
    data class Section(
        val title: String,
        val items: List<YTItem>,
        val chartType: ChartType = ChartType.GENERAL,
    )

    enum class ChartType {
        TOP_SONGS,
        TOP_VIDEOS,
        TRENDING,
        GENERAL,
    }
}

data class HistoryPage(
    val sections: List<HistorySection>?,
) {
    data class HistorySection(
        val title: String,
        val songs: List<SongItem>,
    )
}

data class AlbumPage(
    val album: AlbumItem,
    val songs: List<SongItem>,
    val otherVersions: List<AlbumItem> = emptyList(),
)

data class ArtistSection(
    val title: String,
    val items: List<YTItem>,
    val moreEndpoint: BrowseEndpoint? = null,
)

data class ArtistPage(
    val artist: ArtistItem,
    val sections: List<ArtistSection>,
    val description: String? = null,
    val descriptionRuns: List<Run>? = null,
    val subscriberCountText: String? = null,
    val monthlyListenerCount: String? = null,
    val isSubscribed: Boolean = false,
)

data class ArtistItemsPage(
    val title: String,
    val items: List<YTItem>,
    val continuation: String? = null,
)

data class ArtistItemsContinuationPage(
    val items: List<YTItem>,
    val continuation: String? = null,
)

data class PlaylistPage(
    val playlist: PlaylistItem,
    val songs: List<SongItem>,
    val songsContinuation: String? = null,
    val continuation: String? = null,
)

data class PlaylistContinuationPage(
    val songs: List<SongItem>,
    val continuation: String? = null,
)

data class PodcastPage(
    val podcast: PodcastItem,
    val episodes: List<EpisodeItem>,
    val continuation: String? = null,
)

data class LibraryPage(
    val items: List<YTItem>,
    val continuation: String? = null,
)

data class LibraryContinuationPage(
    val items: List<YTItem>,
    val continuation: String? = null,
)

data class BrowseResult(
    val title: String?,
    val items: List<Item>,
) {
    data class Item(
        val title: String?,
        val items: List<YTItem>,
    )

    fun filterExplicit(enabled: Boolean = true): BrowseResult =
        if (enabled) {
            copy(items = items.mapNotNull { section ->
                val filtered = section.items.filterExplicit(true)
                if (filtered.isEmpty()) null else section.copy(items = filtered)
            })
        } else {
            this
        }

    fun filterVideoSongs(disableVideos: Boolean = false): BrowseResult =
        if (disableVideos) {
            copy(items = items.mapNotNull { section ->
                val filtered = section.items.filterVideoSongs(true)
                if (filtered.isEmpty()) null else section.copy(items = filtered)
            })
        } else {
            this
        }

    fun filterYoutubeShorts(enabled: Boolean = false): BrowseResult =
        if (enabled) {
            copy(items = items.mapNotNull { section ->
                val filtered = section.items.filterYoutubeShorts(true)
                if (filtered.isEmpty()) null else section.copy(items = filtered)
            })
        } else {
            this
        }
}

data class SearchResult(
    val items: List<YTItem>,
    val continuation: String? = null,
)

data class SearchSummary(
    val title: String,
    val items: List<YTItem>,
)

data class SearchSummaryPage(
    val summaries: List<SearchSummary>,
) {
    fun filterExplicit(enabled: Boolean = true): SearchSummaryPage =
        if (enabled) {
            copy(
                summaries = summaries.mapNotNull { summary ->
                    val filtered = summary.items.filterExplicit(true)
                    if (filtered.isEmpty()) null else summary.copy(items = filtered)
                },
            )
        } else {
            this
        }

    fun filterVideoSongs(disableVideos: Boolean = false): SearchSummaryPage =
        if (disableVideos) {
            copy(
                summaries = summaries.mapNotNull { summary ->
                    val filtered = summary.items.filterVideoSongs(true)
                    if (filtered.isEmpty()) null else summary.copy(items = filtered)
                },
            )
        } else {
            this
        }

    fun filterYoutubeShorts(enabled: Boolean = false): SearchSummaryPage =
        if (enabled) {
            copy(
                summaries = summaries.mapNotNull { summary ->
                    val filtered = summary.items.filterYoutubeShorts(true)
                    if (filtered.isEmpty()) null else summary.copy(items = filtered)
                },
            )
        } else {
            this
        }
}

data class SearchSuggestions(
    val queries: List<String>,
    val recommendedItems: List<YTItem>,
)

data class NextResult(
    val title: String? = null,
    val items: List<SongItem>,
    val currentIndex: Int? = null,
    val lyricsEndpoint: BrowseEndpoint? = null,
    val relatedEndpoint: BrowseEndpoint? = null,
    val continuation: String? = null,
    val endpoint: WatchEndpoint,
)

data class RelatedPage(
    val songs: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val playlists: List<PlaylistItem> = emptyList(),
)
