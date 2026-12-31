package com.metrolist.innertube.parser

import com.metrolist.innertube.models.Album
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.MediaInfo
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.YouTubeAccount
import com.metrolist.innertube.pages.AlbumPage
import com.metrolist.innertube.pages.ArtistItemsContinuationPage
import com.metrolist.innertube.pages.ArtistItemsPage
import com.metrolist.innertube.pages.ArtistPage
import com.metrolist.innertube.pages.ArtistSection
import com.metrolist.innertube.pages.BrowseResult
import com.metrolist.innertube.pages.ChartsPage
import com.metrolist.innertube.pages.ExplorePage
import com.metrolist.innertube.pages.HistoryPage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.innertube.pages.LibraryContinuationPage
import com.metrolist.innertube.pages.LibraryPage
import com.metrolist.innertube.pages.MoodAndGenres
import com.metrolist.innertube.pages.NextResult
import com.metrolist.innertube.pages.PlaylistContinuationPage
import com.metrolist.innertube.pages.PlaylistPage
import com.metrolist.innertube.pages.PodcastPage
import com.metrolist.innertube.pages.RelatedPage
import com.metrolist.innertube.pages.SearchResult
import com.metrolist.innertube.pages.SearchSuggestions
import com.metrolist.innertube.pages.SearchSummary
import com.metrolist.innertube.pages.SearchSummaryPage
import com.metrolist.innertube.parser.InnerTubeItemParser.arr
import com.metrolist.innertube.parser.InnerTubeItemParser.asArr
import com.metrolist.innertube.parser.InnerTubeItemParser.asObj
import com.metrolist.innertube.parser.InnerTubeItemParser.asStr
import com.metrolist.innertube.parser.InnerTubeItemParser.bestThumbnail
import com.metrolist.innertube.parser.InnerTubeItemParser.bool
import com.metrolist.innertube.parser.InnerTubeItemParser.extractContinuation
import com.metrolist.innertube.parser.InnerTubeItemParser.int
import com.metrolist.innertube.parser.InnerTubeItemParser.obj
import com.metrolist.innertube.parser.InnerTubeItemParser.parseAnyItem
import com.metrolist.innertube.parser.InnerTubeItemParser.parseBrowseEndpoint
import com.metrolist.innertube.parser.InnerTubeItemParser.parsePlaylistPanelVideo
import com.metrolist.innertube.parser.InnerTubeItemParser.parseWatchEndpoint
import com.metrolist.innertube.parser.InnerTubeItemParser.path
import com.metrolist.innertube.parser.InnerTubeItemParser.runs
import com.metrolist.innertube.parser.InnerTubeItemParser.runsText
import com.metrolist.innertube.parser.InnerTubeItemParser.str
import com.metrolist.innertube.parser.InnerTubeItemParser.thumbnailFromRenderer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.Locale

internal object InnerTubePageParser {

    private fun findFirstObject(root: JsonElement?, key: String): JsonObject? {
        if (root == null) return null
        when (root) {
            is JsonObject -> {
                root[key]?.asObj()?.let { return it }
                for (value in root.values) {
                    findFirstObject(value, key)?.let { return it }
                }
            }
            is JsonArray -> {
                for (el in root) {
                    findFirstObject(el, key)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findAllObjects(root: JsonElement?, key: String, out: MutableList<JsonObject> = mutableListOf()): List<JsonObject> {
        if (root == null) return out
        when (root) {
            is JsonObject -> {
                root[key]?.asObj()?.let { out += it }
                for (value in root.values) findAllObjects(value, key, out)
            }
            is JsonArray -> {
                for (el in root) findAllObjects(el, key, out)
            }
            else -> Unit
        }
        return out
    }

    private fun sectionListFromBrowse(root: JsonObject, tabIndex: Int = 0): JsonObject? {
        root.path("continuationContents", "sectionListContinuation").asObj()?.let { return it }
        val tabs = root.path("contents", "singleColumnBrowseResultsRenderer", "tabs").asArr()
            ?: root.path("contents", "twoColumnBrowseResultsRenderer", "tabs").asArr()
        val tab = tabs?.getOrNull(tabIndex)?.asObj()?.obj("tabRenderer")
            ?: tabs?.firstOrNull()?.asObj()?.obj("tabRenderer")
        tab?.path("content", "sectionListRenderer").asObj()?.let { return it }
        root.path("contents", "twoColumnBrowseResultsRenderer", "secondaryContents", "sectionListRenderer").asObj()?.let { return it }
        return findFirstObject(root, "sectionListRenderer")
    }

    private fun parseShelfOrCarousel(container: JsonObject): Triple<String, BrowseEndpoint?, List<YTItem>>? {
        container.obj("musicCarouselShelfRenderer")?.let { shelf ->
            val header = shelf.path("header", "musicCarouselShelfBasicHeaderRenderer").asObj()
            val title = header?.runsText("title") ?: ""
            val endpoint = parseBrowseEndpoint(header?.path("moreContentButton", "buttonRenderer", "navigationEndpoint").asObj())
                ?: parseBrowseEndpoint(header?.runs("title")?.firstOrNull()?.obj("navigationEndpoint"))
            val items = shelf.arr("contents")?.mapNotNull { parseAnyItem(it) }.orEmpty()
            return Triple(title, endpoint, items)
        }
        container.obj("musicShelfRenderer")?.let { shelf ->
            val title = shelf.runsText("title") ?: ""
            val endpoint = parseBrowseEndpoint(shelf.obj("bottomEndpoint"))
                ?: parseBrowseEndpoint(shelf.runs("title").firstOrNull()?.obj("navigationEndpoint"))
            val items = shelf.arr("contents")?.mapNotNull { parseAnyItem(it) }.orEmpty()
            return Triple(title, endpoint, items)
        }
        container.obj("gridRenderer")?.let { grid ->
            val title = grid.path("header", "gridHeaderRenderer").asObj()?.runsText("title") ?: ""
            val items = grid.arr("items")?.mapNotNull { parseAnyItem(it) }.orEmpty()
            return Triple(title, null, items)
        }
        return null
    }

    fun parseHomePage(root: JsonObject): HomePage {
        val sectionList = sectionListFromBrowse(root)
        val chipRenderers = findAllObjects(sectionList?.obj("header"), "chipCloudChipRenderer")
        val chips = chipRenderers.mapNotNull { chip ->
            val title = chip.runsText("text") ?: return@mapNotNull null
            HomePage.Chip(
                title = title,
                endpoint = parseBrowseEndpoint(chip.obj("navigationEndpoint")),
                deselectEndPoint = parseBrowseEndpoint(chip.obj("onDeselectedCommand")),
            )
        }.ifEmpty { null }

        val sections = sectionList?.arr("contents")?.mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            val carousel = obj.obj("musicCarouselShelfRenderer")
            val header = carousel?.path("header", "musicCarouselShelfBasicHeaderRenderer").asObj()
            val (title, endpoint, items) = parseShelfOrCarousel(obj) ?: return@mapNotNull null
            if (items.isEmpty()) return@mapNotNull null
            HomePage.Section(
                title = title,
                label = header?.runsText("strapline"),
                thumbnail = header?.thumbnailFromRenderer(),
                endpoint = endpoint,
                items = items,
            )
        }.orEmpty()

        return HomePage(
            chips = chips,
            sections = sections,
            continuation = extractContinuation(sectionList),
        )
    }

    fun parseMoodAndGenres(root: JsonObject): List<MoodAndGenres> {
        val sectionList = sectionListFromBrowse(root) ?: return emptyList()
        return sectionList.arr("contents")?.mapNotNull { el ->
            val grid = el.asObj()?.obj("gridRenderer") ?: return@mapNotNull null
            val title = grid.path("header", "gridHeaderRenderer").asObj()?.runsText("title") ?: ""
            val items = grid.arr("items")?.mapNotNull { itemEl ->
                val btn = itemEl.asObj()?.obj("musicNavigationButtonRenderer") ?: return@mapNotNull null
                val btnTitle = btn.runsText("buttonText") ?: return@mapNotNull null
                val ep = parseBrowseEndpoint(btn.obj("clickCommand")) ?: return@mapNotNull null
                val color = btn.path("solid", "leftStripeColor")?.asObj()?.str("value")?.toLongOrNull()
                    ?: btn.path("solid", "leftStripeColor").asStr()?.toLongOrNull()
                    ?: 0L
                MoodAndGenres.Item(title = btnTitle, stripeColor = color, endpoint = ep)
            }.orEmpty()
            if (items.isEmpty()) null else MoodAndGenres(title = title, items = items)
        }.orEmpty()
    }

    fun parseExplorePage(root: JsonObject): ExplorePage {
        val sectionList = sectionListFromBrowse(root)
        val newReleases = mutableListOf<AlbumItem>()
        val moods = mutableListOf<MoodAndGenres.Item>()
        sectionList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            val carousel = obj.obj("musicCarouselShelfRenderer") ?: return@forEach
            val contents = carousel.arr("contents").orEmpty()
            contents.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                itemObj.obj("musicNavigationButtonRenderer")?.let { btn ->
                    val title = btn.runsText("buttonText") ?: return@let
                    val ep = parseBrowseEndpoint(btn.obj("clickCommand")) ?: return@let
                    moods += MoodAndGenres.Item(title = title, endpoint = ep)
                }
                (parseAnyItem(itemObj) as? AlbumItem)?.let { newReleases += it }
            }
        }
        return ExplorePage(newReleaseAlbums = newReleases, moodAndGenres = moods)
    }

    fun parseChartsPage(root: JsonObject): ChartsPage {
        val sectionList = sectionListFromBrowse(root)
        val sections = sectionList?.arr("contents")?.mapNotNull { el ->
            val (title, _, items) = parseShelfOrCarousel(el.asObj() ?: return@mapNotNull null) ?: return@mapNotNull null
            if (items.isEmpty()) return@mapNotNull null
            val type = when {
                title.contains("video", ignoreCase = true) -> ChartsPage.ChartType.TOP_VIDEOS
                title.contains("trending", ignoreCase = true) -> ChartsPage.ChartType.TRENDING
                title.contains("song", ignoreCase = true) -> ChartsPage.ChartType.TOP_SONGS
                else -> ChartsPage.ChartType.GENERAL
            }
            ChartsPage.Section(title = title, items = items, chartType = type)
        }.orEmpty()
        return ChartsPage(sections = sections, continuation = extractContinuation(sectionList))
    }

    fun parseHistoryPage(root: JsonObject): HistoryPage {
        val sectionList = sectionListFromBrowse(root)
        val sections = sectionList?.arr("contents")?.mapNotNull { el ->
            val shelf = el.asObj()?.obj("musicShelfRenderer") ?: return@mapNotNull null
            val title = shelf.runsText("title") ?: ""
            val songs = shelf.arr("contents")?.mapNotNull { parseAnyItem(it) as? SongItem }.orEmpty()
            if (songs.isEmpty()) null else HistoryPage.HistorySection(title = title, songs = songs)
        }
        return HistoryPage(sections = sections)
    }

    fun parseAlbumPage(browseId: String, root: JsonObject): AlbumPage {
        val header = findFirstObject(root, "musicResponsiveHeaderRenderer")
            ?: findFirstObject(root, "musicDetailHeaderRenderer")
        val title = header?.runsText("title") ?: ""
        val thumbnail = header?.thumbnailFromRenderer() ?: ""
        val straplineRuns = header?.runs("straplineTextOne").orEmpty()
        val subtitleRuns = header?.runs("subtitle").orEmpty()
        val artists = (straplineRuns + subtitleRuns).mapNotNull { run ->
            val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
            val name = run.str("text")?.trim().orEmpty()
            if (name.isNotEmpty() && (ep != null || straplineRuns.contains(run)) && name != "•" && name != "&") {
                Artist(name = name, id = ep?.browseId)
            } else null
        }.distinctBy { it.name }.ifEmpty { null }
        val year = subtitleRuns.mapNotNull { it.str("text")?.trim()?.toIntOrNull() }
            .firstOrNull { it in 1900..2100 }
        val playlistId = findFirstObject(header, "watchPlaylistEndpoint")?.str("playlistId")
            ?: findFirstObject(header, "watchEndpoint")?.str("playlistId")
            ?: findFirstObject(root, "musicPlayButtonRenderer")?.path("playNavigationEndpoint", "watchPlaylistEndpoint", "playlistId").asStr()
            ?: browseId
        val albumRef = Album(name = title, id = browseId)
        val albumItem = AlbumItem(
            browseId = browseId,
            playlistId = playlistId,
            title = title,
            artists = artists,
            year = year,
            thumbnail = thumbnail,
            explicit = header?.let { InnerTubeItemParser.isExplicit(it) } ?: false,
        )

        val secondaryList = root.path("contents", "twoColumnBrowseResultsRenderer", "secondaryContents", "sectionListRenderer").asObj()
            ?: sectionListFromBrowse(root)
        val songs = mutableListOf<SongItem>()
        val otherVersions = mutableListOf<AlbumItem>()
        secondaryList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            obj.obj("musicShelfRenderer")?.arr("contents")?.forEach { row ->
                (parseAnyItem(row, albumFallback = albumRef, artistsFallback = artists, thumbnailFallback = thumbnail) as? SongItem)
                    ?.let { songs += it }
            }
            obj.obj("musicCarouselShelfRenderer")?.arr("contents")?.forEach { card ->
                (parseAnyItem(card) as? AlbumItem)?.let { otherVersions += it }
            }
        }
        return AlbumPage(album = albumItem, songs = songs, otherVersions = otherVersions)
    }

    fun parseArtistPage(browseId: String, root: JsonObject): ArtistPage {
        val header = findFirstObject(root, "musicImmersiveHeaderRenderer")
            ?: findFirstObject(root, "musicVisualHeaderRenderer")
            ?: findFirstObject(root, "musicHeaderRenderer")
        val title = header?.runsText("title") ?: ""
        val thumbnail = header?.thumbnailFromRenderer()
        val description = header?.runsText("description")
        val subButton = header?.path("subscriptionButton", "subscribeButtonRenderer").asObj()
        val subscriberCount = subButton?.runsText("subscriberCountText")
            ?: subButton?.runsText("shortSubscriberCountText")
            ?: subButton?.runsText("longSubscriberCountText")
        val monthlyListeners = header?.runsText("monthlyListenerCount")
        val isSubscribed = subButton?.bool("subscribed") ?: false
        val channelId = subButton?.str("channelId") ?: browseId
        val playEp = parseWatchEndpoint(header?.path("playButton", "buttonRenderer", "navigationEndpoint").asObj())
        val shuffleEp = parseWatchEndpoint(header?.path("startRadioButton", "buttonRenderer", "navigationEndpoint").asObj())
            ?: parseWatchEndpoint(header?.path("playButton", "buttonRenderer", "navigationEndpoint").asObj())
        val radioEp = parseWatchEndpoint(header?.path("startRadioButton", "buttonRenderer", "navigationEndpoint").asObj())

        val sectionList = sectionListFromBrowse(root)
        val sections = sectionList?.arr("contents")?.mapNotNull { el ->
            val (secTitle, moreEp, items) = parseShelfOrCarousel(el.asObj() ?: return@mapNotNull null) ?: return@mapNotNull null
            if (items.isEmpty()) null else ArtistSection(title = secTitle, items = items, moreEndpoint = moreEp)
        }.orEmpty()

        return ArtistPage(
            artist = ArtistItem(
                id = browseId,
                title = title,
                thumbnail = thumbnail,
                channelId = channelId,
                playEndpoint = playEp,
                shuffleEndpoint = shuffleEp,
                radioEndpoint = radioEp,
            ),
            sections = sections,
            description = description,
            subscriberCountText = subscriberCount,
            monthlyListenerCount = monthlyListeners,
            isSubscribed = isSubscribed,
        )
    }

    fun parseArtistItemsPage(root: JsonObject): ArtistItemsPage {
        val title = findFirstObject(root, "musicHeaderRenderer")?.runsText("title") ?: ""
        val sectionList = sectionListFromBrowse(root)
        val items = mutableListOf<YTItem>()
        var continuation = extractContinuation(sectionList)
        sectionList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            obj.obj("musicShelfRenderer")?.let { shelf ->
                shelf.arr("contents")?.mapNotNullTo(items) { parseAnyItem(it) }
                if (continuation == null) continuation = extractContinuation(shelf)
            }
            obj.obj("gridRenderer")?.let { grid ->
                grid.arr("items")?.mapNotNullTo(items) { parseAnyItem(it) }
                if (continuation == null) continuation = extractContinuation(grid)
            }
        }
        return ArtistItemsPage(title = title, items = items, continuation = continuation)
    }

    fun parseArtistItemsContinuation(root: JsonObject): ArtistItemsContinuationPage {
        val shelf = root.path("continuationContents", "musicShelfContinuation").asObj()
            ?: root.path("continuationContents", "gridContinuation").asObj()
            ?: findFirstObject(root, "musicShelfContinuation")
            ?: findFirstObject(root, "gridContinuation")
        val items = (shelf?.arr("contents") ?: shelf?.arr("items"))?.mapNotNull { parseAnyItem(it) }.orEmpty()
        return ArtistItemsContinuationPage(items = items, continuation = extractContinuation(shelf))
    }

    fun parsePlaylistPage(playlistId: String, root: JsonObject): PlaylistPage {
        val header = findFirstObject(root, "musicResponsiveHeaderRenderer")
            ?: findFirstObject(root, "musicEditablePlaylistDetailHeaderRenderer")?.path("header", "musicResponsiveHeaderRenderer").asObj()
            ?: findFirstObject(root, "musicDetailHeaderRenderer")
        val isEditable = findFirstObject(root, "musicEditablePlaylistDetailHeaderRenderer") != null
        val title = header?.runsText("title") ?: ""
        val thumbnail = header?.thumbnailFromRenderer()
        val description = header?.path("description", "musicDescriptionShelfRenderer").asObj()?.runsText("description")
            ?: header?.runsText("description")
        val straplineRuns = header?.runs("straplineTextOne").orEmpty()
        val author = straplineRuns.firstNotNullOfOrNull { run ->
            val name = run.str("text")?.trim().orEmpty()
            if (name.isNotEmpty() && name != "•") Artist(name, parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId) else null
        }
        val songCountText = header?.runsText("secondSubtitle")
        val authorAvatar = header?.bestThumbnail("straplineThumbnail", "musicThumbnailRenderer", "thumbnail")

        val secondaryList = root.path("contents", "twoColumnBrowseResultsRenderer", "secondaryContents", "sectionListRenderer").asObj()
            ?: sectionListFromBrowse(root)
        val songs = mutableListOf<SongItem>()
        var songsContinuation: String? = null
        secondaryList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            val shelf = obj.obj("musicPlaylistShelfRenderer") ?: obj.obj("musicShelfRenderer")
            if (shelf != null) {
                shelf.arr("contents")?.forEach { row ->
                    when (val item = parseAnyItem(row)) {
                        is SongItem -> songs += item
                        is EpisodeItem -> songs += item.asSongItem()
                        else -> Unit
                    }
                    if (songsContinuation == null) {
                        songsContinuation = extractContinuation(row.asObj())
                    }
                }
                if (songsContinuation == null) songsContinuation = extractContinuation(shelf)
            }
        }
        val cleanId = playlistId.removePrefix("VL")
        return PlaylistPage(
            playlist = PlaylistItem(
                id = cleanId,
                title = title,
                author = author,
                songCountText = songCountText,
                thumbnail = thumbnail,
                playEndpoint = WatchEndpoint(playlistId = cleanId),
                shuffleEndpoint = WatchEndpoint(playlistId = cleanId, params = "wAEB8gECKAE%3D"),
                radioEndpoint = WatchEndpoint(playlistId = "RDAMPL$cleanId"),
                isEditable = isEditable,
                isPodcast = cleanId == "SE" || cleanId == "RDPN" || playlistId.startsWith("MPSP"),
                description = description,
                authorAvatarUrl = authorAvatar,
            ),
            songs = songs,
            songsContinuation = songsContinuation,
            continuation = extractContinuation(secondaryList),
        )
    }

    fun parsePlaylistContinuation(root: JsonObject): PlaylistContinuationPage {
        val contShelf = root.path("continuationContents", "musicPlaylistShelfContinuation").asObj()
            ?: root.path("continuationContents", "musicShelfContinuation").asObj()
        val songs = mutableListOf<SongItem>()
        var nextToken: String? = extractContinuation(contShelf)

        val rows = contShelf?.arr("contents")
            ?: root.arr("onResponseReceivedActions")
                ?.firstOrNull()?.asObj()
                ?.path("appendContinuationItemsAction", "continuationItems").asArr()
            ?: emptyList()
        for (row in rows) {
            when (val item = parseAnyItem(row)) {
                is SongItem -> songs += item
                is EpisodeItem -> songs += item.asSongItem()
                else -> Unit
            }
            if (nextToken == null) nextToken = extractContinuation(row.asObj())
        }
        return PlaylistContinuationPage(songs = songs, continuation = nextToken)
    }

    fun parsePodcastPage(podcastId: String, root: JsonObject): PodcastPage {
        val header = findFirstObject(root, "musicResponsiveHeaderRenderer")
            ?: findFirstObject(root, "musicDetailHeaderRenderer")
        val title = header?.runsText("title") ?: ""
        val thumbnail = header?.thumbnailFromRenderer()
        val straplineRuns = header?.runs("straplineTextOne").orEmpty()
        val author = straplineRuns.firstNotNullOfOrNull { run ->
            val name = run.str("text")?.trim().orEmpty()
            if (name.isNotEmpty() && name != "•") Artist(name, parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId) else null
        }
        val podcastRef = Album(name = title, id = podcastId)
        val secondaryList = root.path("contents", "twoColumnBrowseResultsRenderer", "secondaryContents", "sectionListRenderer").asObj()
            ?: sectionListFromBrowse(root)
        val episodes = mutableListOf<EpisodeItem>()
        var continuation: String? = null
        secondaryList?.arr("contents")?.forEach { el ->
            val shelf = el.asObj()?.obj("musicShelfRenderer") ?: el.asObj()?.obj("musicPlaylistShelfRenderer") ?: return@forEach
            shelf.arr("contents")?.forEach { row ->
                when (val item = parseAnyItem(row, albumFallback = podcastRef, thumbnailFallback = thumbnail)) {
                    is EpisodeItem -> episodes += item
                    is SongItem -> episodes += EpisodeItem(
                        id = item.id,
                        title = item.title,
                        author = item.artists.firstOrNull() ?: author,
                        podcast = podcastRef,
                        duration = item.duration,
                        thumbnail = item.thumbnail,
                        explicit = item.explicit,
                        endpoint = item.endpoint,
                        setVideoId = item.setVideoId,
                        libraryAddToken = item.libraryAddToken,
                        libraryRemoveToken = item.libraryRemoveToken,
                    )
                    else -> Unit
                }
            }
            if (continuation == null) continuation = extractContinuation(shelf)
        }
        return PodcastPage(
            podcast = PodcastItem(
                id = podcastId,
                title = title,
                author = author,
                episodeCountText = header?.runsText("secondSubtitle"),
                thumbnail = thumbnail,
                channelId = author?.id,
            ),
            episodes = episodes,
            continuation = continuation,
        )
    }

    fun parseLibraryPage(root: JsonObject, tabIndex: Int = 0): LibraryPage {
        val sectionList = sectionListFromBrowse(root, tabIndex)
        val items = mutableListOf<YTItem>()
        var continuation = extractContinuation(sectionList)
        sectionList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            obj.obj("gridRenderer")?.let { grid ->
                grid.arr("items")?.mapNotNullTo(items) { parseAnyItem(it) }
                if (continuation == null) continuation = extractContinuation(grid)
            }
            obj.obj("musicShelfRenderer")?.let { shelf ->
                shelf.arr("contents")?.mapNotNullTo(items) { parseAnyItem(it) }
                if (continuation == null) continuation = extractContinuation(shelf)
            }
        }
        return LibraryPage(items = items, continuation = continuation)
    }

    fun parseLibraryContinuation(root: JsonObject): LibraryContinuationPage {
        val cont = root.path("continuationContents", "gridContinuation").asObj()
            ?: root.path("continuationContents", "musicShelfContinuation").asObj()
            ?: root.path("continuationContents", "sectionListContinuation").asObj()
        val items = (cont?.arr("items") ?: cont?.arr("contents"))?.mapNotNull { parseAnyItem(it) }.orEmpty()
        return LibraryContinuationPage(items = items, continuation = extractContinuation(cont))
    }

    fun parseBrowseResult(root: JsonObject): BrowseResult {
        val title = findFirstObject(root, "musicHeaderRenderer")?.runsText("title")
        val sectionList = sectionListFromBrowse(root)
        val sections = sectionList?.arr("contents")?.mapNotNull { el ->
            val (secTitle, _, items) = parseShelfOrCarousel(el.asObj() ?: return@mapNotNull null) ?: return@mapNotNull null
            if (items.isEmpty()) null else BrowseResult.Item(title = secTitle.ifBlank { null }, items = items)
        }.orEmpty()
        return BrowseResult(title = title, items = sections)
    }

    fun parseSearchSummary(root: JsonObject): SearchSummaryPage {
        val sectionList = findFirstObject(root, "sectionListRenderer")
        val summaries = mutableListOf<SearchSummary>()
        sectionList?.arr("contents")?.forEach { el ->
            val obj = el.asObj() ?: return@forEach
            obj.obj("musicCardShelfRenderer")?.let { card ->
                val title = card.path("header", "musicCardShelfHeaderBasicRenderer").asObj()?.runsText("title") ?: "Top result"
                val cardItems = mutableListOf<YTItem>()
                val mainTitle = card.runsText("title")
                val nav = card.path("title", "runs")?.asArr()?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
                val watch = parseWatchEndpoint(nav)
                val browse = parseBrowseEndpoint(nav)
                val thumb = card.thumbnailFromRenderer() ?: ""
                if (mainTitle != null && watch?.videoId != null) {
                    cardItems += SongItem(
                        id = watch.videoId,
                        title = mainTitle,
                        artists = card.runs("subtitle").mapNotNull { run ->
                            val t = run.str("text")?.trim().orEmpty()
                            if (t.isNotEmpty() && t != "•" && t != "Song" && t != "Video") Artist(t, parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId) else null
                        }.take(2),
                        thumbnail = thumb,
                        endpoint = watch,
                    )
                } else if (mainTitle != null && browse != null) {
                    cardItems += when {
                        browse.isArtistEndpoint -> ArtistItem(browse.browseId, mainTitle, thumb.ifBlank { null }, browse.browseId, null, null, null)
                        browse.isAlbumEndpoint -> AlbumItem(browse.browseId, browse.browseId, title = mainTitle, thumbnail = thumb)
                        else -> PlaylistItem(browse.browseId.removePrefix("VL"), mainTitle, null, null, thumb.ifBlank { null }, null, null, null)
                    }
                }
                card.arr("contents")?.mapNotNullTo(cardItems) { parseAnyItem(it) }
                if (cardItems.isNotEmpty()) summaries += SearchSummary(title = title, items = cardItems)
            }
            obj.obj("musicShelfRenderer")?.let { shelf ->
                val title = shelf.runsText("title") ?: ""
                val items = shelf.arr("contents")?.mapNotNull { parseAnyItem(it) }.orEmpty()
                if (items.isNotEmpty()) summaries += SearchSummary(title = title, items = items)
            }
        }
        return SearchSummaryPage(summaries = summaries)
    }

    fun parseSearchResult(root: JsonObject): SearchResult {
        val contShelf = root.path("continuationContents", "musicShelfContinuation").asObj()
        if (contShelf != null) {
            val items = contShelf.arr("contents")?.mapNotNull { parseAnyItem(it) }.orEmpty()
            return SearchResult(items = items, continuation = extractContinuation(contShelf))
        }
        val shelf = findFirstObject(root, "musicShelfRenderer")
        val items = shelf?.arr("contents")?.mapNotNull { parseAnyItem(it) }.orEmpty()
        return SearchResult(items = items, continuation = extractContinuation(shelf))
    }

    fun parseSearchSuggestions(root: JsonObject): SearchSuggestions {
        val queries = mutableListOf<String>()
        val items = mutableListOf<YTItem>()
        root.arr("contents")?.forEach { sec ->
            val section = sec.asObj()?.obj("searchSuggestionsSectionRenderer") ?: return@forEach
            section.arr("contents")?.forEach { itemEl ->
                val obj = itemEl.asObj() ?: return@forEach
                obj.obj("searchSuggestionRenderer")?.runsText("suggestion")?.let { queries += it }
                obj.obj("historySuggestionRenderer")?.runsText("suggestion")?.let { queries += it }
                parseAnyItem(obj)?.let { items += it }
            }
        }
        return SearchSuggestions(queries = queries.distinct(), recommendedItems = items)
    }

    fun parseNextResult(endpoint: WatchEndpoint, root: JsonObject): NextResult {
        val contPanel = root.path("continuationContents", "playlistPanelContinuation").asObj()
        val panel = contPanel ?: findFirstObject(root, "playlistPanelRenderer")
        val items = panel?.arr("contents")?.mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            obj.obj("playlistPanelVideoRenderer")?.let { parsePlaylistPanelVideo(it) }
                ?: obj.obj("playlistPanelVideoWrapperRenderer")?.obj("primaryRenderer")?.obj("playlistPanelVideoRenderer")?.let { parsePlaylistPanelVideo(it) }
        }.orEmpty()
        val currentIndex = panel?.arr("contents")?.indexOfFirst { el ->
            val obj = el.asObj()
            val primary = obj?.obj("playlistPanelVideoRenderer")
                ?: obj?.obj("playlistPanelVideoWrapperRenderer")?.obj("primaryRenderer")?.obj("playlistPanelVideoRenderer")
            primary?.bool("selected") == true
        }?.takeIf { it >= 0 }

        val tabs = root.path(
            "contents",
            "singleColumnMusicWatchNextResultsRenderer",
            "tabbedRenderer",
            "watchNextTabbedResultsRenderer",
            "tabs",
        ).asArr().orEmpty()
        val lyricsEp = tabs.getOrNull(1)?.asObj()?.path("tabRenderer", "endpoint").asObj()?.let(::parseBrowseEndpoint)
        val relatedEp = tabs.getOrNull(2)?.asObj()?.path("tabRenderer", "endpoint").asObj()?.let(::parseBrowseEndpoint)

        val resolvedPlaylistId = panel?.str("playlistId") ?: endpoint.playlistId
        return NextResult(
            title = panel?.str("title"),
            items = items,
            currentIndex = currentIndex,
            lyricsEndpoint = lyricsEp,
            relatedEndpoint = relatedEp,
            continuation = extractContinuation(panel),
            endpoint = endpoint.copy(playlistId = resolvedPlaylistId),
        )
    }

    fun parseRelatedPage(root: JsonObject): RelatedPage {
        val sectionList = sectionListFromBrowse(root)
        val songs = mutableListOf<SongItem>()
        val albums = mutableListOf<AlbumItem>()
        val artists = mutableListOf<ArtistItem>()
        val playlists = mutableListOf<PlaylistItem>()
        sectionList?.arr("contents")?.forEach { el ->
            val (_, _, items) = parseShelfOrCarousel(el.asObj() ?: return@forEach) ?: return@forEach
            for (item in items) {
                when (item) {
                    is SongItem -> songs += item
                    is AlbumItem -> albums += item
                    is ArtistItem -> artists += item
                    is PlaylistItem -> playlists += item
                    else -> Unit
                }
            }
        }
        return RelatedPage(songs = songs, albums = albums, artists = artists, playlists = playlists)
    }

    fun parseLyrics(root: JsonObject): String? {
        val shelf = findFirstObject(root, "musicDescriptionShelfRenderer")
        return shelf?.runsText("description")
    }

    fun parseMediaInfo(videoId: String, nextJson: JsonObject?, playerJson: JsonObject?): MediaInfo {
        val details = playerJson?.obj("videoDetails")
        val title = details?.str("title")
        val author = details?.str("author")
        val authorId = details?.str("channelId")
        val viewCount = details?.str("viewCount")?.toIntOrNull()
        val desc = details?.str("shortDescription")
        val owner = findFirstObject(nextJson, "videoOwnerRenderer")
        val primaryInfo = findFirstObject(nextJson, "videoPrimaryInfoRenderer")
        val likeText = findFirstObject(primaryInfo, "segmentedLikeDislikeButtonViewModel")
            ?.path("likeButtonViewModel", "likeButtonViewModel", "toggleButtonViewModel", "toggleButtonViewModel", "defaultButtonViewModel", "buttonViewModel", "title").asStr()
        return MediaInfo(
            videoId = videoId,
            title = title,
            author = author ?: owner?.runsText("title"),
            authorId = authorId,
            authorThumbnail = owner?.bestThumbnail("thumbnail"),
            description = desc,
            uploadDate = primaryInfo?.runsText("dateText"),
            subscribers = owner?.runsText("subscriberCountText"),
            viewCount = viewCount,
            like = likeText?.replace(Regex("[^0-9]"), "")?.toIntOrNull(),
        )
    }

    fun parseAccountsList(root: JsonObject): List<YouTubeAccount> {
        val items = findAllObjects(root, "accountItem")
        return items.mapNotNull { item ->
            val name = item.runsText("accountName") ?: return@mapNotNull null
            val handle = item.runsText("channelHandle")
            val byline = item.runsText("accountByline")
            val thumb = item.bestThumbnail("accountPhoto")
            val isSelected = item.bool("isSelected") ?: false
            val tokens = item.path("serviceEndpoint", "selectActiveIdentityEndpoint", "supportedTokens").asArr().orEmpty()
            var signinUrl: String? = null
            var pageId: String? = null
            var authUser: String? = null
            for (t in tokens) {
                val obj = t.asObj() ?: continue
                obj.path("accountSigninToken", "signinUrl").asStr()?.let { signinUrl = it }
                obj.path("pageIdToken", "pageId").asStr()?.let { pageId = it }
                obj.path("accountStateToken", "obfuscatedGaiaId").asStr()?.let { authUser = it }
            }
            YouTubeAccount(
                name = name,
                channelHandle = handle,
                byline = byline,
                thumbnailUrl = thumb,
                isSelected = isSelected,
                signinUrl = signinUrl,
                authUser = authUser,
                pageId = pageId,
            )
        }
    }
}
