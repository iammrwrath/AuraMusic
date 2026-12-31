package com.metrolist.innertube.parser

import com.metrolist.innertube.models.Album
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.utils.parseTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object InnerTubeItemParser {

    fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
    fun JsonElement?.asArr(): JsonArray? = this as? JsonArray
    fun JsonElement?.asStr(): String? = (this as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    fun JsonElement?.asInt(): Int? = (this as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull
    fun JsonElement?.asBool(): Boolean? = (this as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull

    fun JsonObject.obj(key: String): JsonObject? = this[key].asObj()
    fun JsonObject.arr(key: String): JsonArray? = this[key].asArr()
    fun JsonObject.str(key: String): String? = this[key].asStr()
    fun JsonObject.int(key: String): Int? = this[key].asInt()
    fun JsonObject.bool(key: String): Boolean? = this[key].asBool()

    fun JsonObject.path(vararg keys: String): JsonElement? {
        var cur: JsonElement? = this
        for (k in keys) {
            cur = cur.asObj()?.get(k) ?: return null
        }
        return cur
    }

    fun JsonObject.runs(vararg keys: String): List<JsonObject> =
        path(*keys).asObj()?.arr("runs")?.mapNotNull { it.asObj() }.orEmpty()

    fun JsonObject.runsText(vararg keys: String): String? {
        val runs = runs(*keys)
        if (runs.isNotEmpty()) {
            return runs.mapNotNull { it.str("text") }.joinToString("").takeIf { it.isNotBlank() }
        }
        return path(*keys).asObj()?.str("simpleText")?.takeIf { it.isNotBlank() }
    }

    fun JsonObject.bestThumbnail(vararg keys: String): String? {
        val list = path(*keys).asObj()?.arr("thumbnails")?.mapNotNull { it.asObj() }
            ?: path(*keys).asArr()?.mapNotNull { it.asObj() }
            ?: return null
        return list.lastOrNull()?.str("url")
    }

    fun JsonObject.thumbnailFromRenderer(): String? =
        bestThumbnail("thumbnail", "musicThumbnailRenderer", "thumbnail")
            ?: bestThumbnail("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail")
            ?: bestThumbnail("thumbnail")

    fun parseBrowseEndpoint(obj: JsonObject?): BrowseEndpoint? {
        val be = obj?.obj("browseEndpoint") ?: obj ?: return null
        val browseId = be.str("browseId") ?: return null
        val pageType = be.path(
            "browseEndpointContextSupportedConfigs",
            "browseEndpointContextMusicConfig",
            "pageType",
        ).asStr()
        return BrowseEndpoint(
            browseId = browseId,
            params = be.str("params"),
            browseEndpointContextSupportedConfigs = pageType?.let {
                BrowseEndpoint.BrowseEndpointContextSupportedConfigs(
                    BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig(it),
                )
            },
        )
    }

    fun parseWatchEndpoint(obj: JsonObject?): WatchEndpoint? {
        val we = obj?.obj("watchEndpoint")
            ?: obj?.obj("watchPlaylistEndpoint")
            ?: obj
            ?: return null
        val videoId = we.str("videoId")
        val playlistId = we.str("playlistId")
        if (videoId == null && playlistId == null) return null
        val musicVideoType = we.path(
            "watchEndpointMusicSupportedConfigs",
            "watchEndpointMusicConfig",
            "musicVideoType",
        ).asStr()
        return WatchEndpoint(
            videoId = videoId,
            playlistId = playlistId,
            playlistSetVideoId = we.str("playlistSetVideoId"),
            params = we.str("params"),
            index = we.int("index"),
            watchEndpointMusicSupportedConfigs = musicVideoType?.let {
                WatchEndpoint.WatchEndpointMusicSupportedConfigs(
                    WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig(it),
                )
            },
        )
    }

    fun extractContinuation(obj: JsonObject?): String? {
        if (obj == null) return null
        obj.arr("continuations")?.forEach { c ->
            val token = c.asObj()?.path("nextContinuationData", "continuation").asStr()
                ?: c.asObj()?.path("nextRadioContinuationData", "continuation").asStr()
            if (!token.isNullOrBlank()) return token
        }
        obj.obj("continuationItemRenderer")?.let { cir ->
            val token = cir.path("continuationEndpoint", "continuationCommand", "token").asStr()
            if (!token.isNullOrBlank()) return token
        }
        return null
    }

    fun isExplicit(obj: JsonObject): Boolean {
        val badges = obj.arr("badges") ?: obj.arr("subtitleBadges") ?: return false
        return badges.any { badge ->
            val iconType = badge.asObj()?.path("musicInlineBadgeRenderer", "icon", "iconType").asStr()
            iconType == "MUSIC_EXPLICIT_BADGE"
        }
    }

    fun parseMenuTokens(menuObj: JsonObject?): MenuTokens {
        var libraryAddToken: String? = null
        var libraryRemoveToken: String? = null
        var historyRemoveToken: String? = null
        var uploadEntityId: String? = null
        var playEndpoint: WatchEndpoint? = null
        var shuffleEndpoint: WatchEndpoint? = null
        var radioEndpoint: WatchEndpoint? = null
        val items = menuObj?.path("menuRenderer", "items").asArr() ?: return MenuTokens()
        for (el in items) {
            val itemObj = el.asObj() ?: continue
            itemObj.obj("toggleMenuServiceItemRenderer")?.let { toggle ->
                val defaultIcon = toggle.path("defaultIcon", "iconType").asStr()
                val defaultToken = toggle.path("defaultServiceEndpoint", "feedbackEndpoint", "feedbackToken").asStr()
                val toggledToken = toggle.path("toggledServiceEndpoint", "feedbackEndpoint", "feedbackToken").asStr()
                when (defaultIcon) {
                    "LIBRARY_ADD", "BOOKMARK_BORDER" -> {
                        if (libraryAddToken == null) libraryAddToken = defaultToken
                        if (libraryRemoveToken == null) libraryRemoveToken = toggledToken
                    }
                    "LIBRARY_SAVED", "LIBRARY_REMOVE", "BOOKMARK" -> {
                        if (libraryRemoveToken == null) libraryRemoveToken = defaultToken
                        if (libraryAddToken == null) libraryAddToken = toggledToken
                    }
                }
            }
            itemObj.obj("menuServiceItemRenderer")?.let { svc ->
                val iconType = svc.path("icon", "iconType").asStr()
                val fbToken = svc.path("serviceEndpoint", "feedbackEndpoint", "feedbackToken").asStr()
                if (iconType == "DELETE" && fbToken != null) {
                    historyRemoveToken = fbToken
                }
                val deleteEntityId = svc.path("serviceEndpoint", "musicDeletePrivatelyOwnedEntityCommand", "entityId").asStr()
                if (deleteEntityId != null) {
                    uploadEntityId = deleteEntityId
                }
            }
            itemObj.obj("menuNavigationItemRenderer")?.let { nav ->
                val iconType = nav.path("icon", "iconType").asStr()
                val navEp = nav.obj("navigationEndpoint")
                when (iconType) {
                    "MUSIC_SHUFFLE" -> shuffleEndpoint = parseWatchEndpoint(navEp)
                    "MIX" -> radioEndpoint = parseWatchEndpoint(navEp)
                    "PLAY_ARROW" -> playEndpoint = parseWatchEndpoint(navEp)
                }
            }
        }
        return MenuTokens(
            libraryAddToken = libraryAddToken,
            libraryRemoveToken = libraryRemoveToken,
            historyRemoveToken = historyRemoveToken,
            uploadEntityId = uploadEntityId,
            playEndpoint = playEndpoint,
            shuffleEndpoint = shuffleEndpoint,
            radioEndpoint = radioEndpoint,
        )
    }

    data class MenuTokens(
        val libraryAddToken: String? = null,
        val libraryRemoveToken: String? = null,
        val historyRemoveToken: String? = null,
        val uploadEntityId: String? = null,
        val playEndpoint: WatchEndpoint? = null,
        val shuffleEndpoint: WatchEndpoint? = null,
        val radioEndpoint: WatchEndpoint? = null,
    )

    fun parseResponsiveListItem(
        renderer: JsonObject,
        albumFallback: Album? = null,
        artistsFallback: List<Artist>? = null,
        thumbnailFallback: String? = null,
    ): YTItem? {
        val flexColumns = renderer.arr("flexColumns")?.mapNotNull {
            it.asObj()?.obj("musicResponsiveListItemFlexColumnRenderer")
        }.orEmpty()
        val fixedColumns = renderer.arr("fixedColumns")?.mapNotNull {
            it.asObj()?.obj("musicResponsiveListItemFixedColumnRenderer")
        }.orEmpty()

        val titleRuns = flexColumns.getOrNull(0)?.runs("text").orEmpty()
        val title = titleRuns.mapNotNull { it.str("text") }.joinToString("").trim()
        if (title.isBlank()) return null

        val subtitleRuns = flexColumns.getOrNull(1)?.runs("text").orEmpty()
        val thirdColumnRuns = flexColumns.getOrNull(2)?.runs("text").orEmpty()
        val allSubtitleRuns = subtitleRuns + thirdColumnRuns

        val navEndpoint = renderer.obj("navigationEndpoint")
            ?: titleRuns.firstOrNull()?.obj("navigationEndpoint")
        val overlayWatch = renderer.path(
            "overlay",
            "musicItemThumbnailOverlayRenderer",
            "content",
            "musicPlayButtonRenderer",
            "playNavigationEndpoint",
        ).asObj()
        val playlistItemData = renderer.obj("playlistItemData")
        val videoId = playlistItemData?.str("videoId")
            ?: titleRuns.firstOrNull()?.path("navigationEndpoint", "watchEndpoint", "videoId").asStr()
            ?: overlayWatch?.path("watchEndpoint", "videoId").asStr()
        val setVideoId = playlistItemData?.str("playlistSetVideoId")
        val browseEp = parseBrowseEndpoint(navEndpoint)
        val pageType = browseEp?.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType
        val thumbnail = renderer.thumbnailFromRenderer() ?: thumbnailFallback ?: ""
        val explicit = isExplicit(renderer)
        val menuTokens = parseMenuTokens(renderer.obj("menu"))

        if (videoId != null) {
            val watchEp = parseWatchEndpoint(titleRuns.firstOrNull()?.obj("navigationEndpoint"))
                ?: parseWatchEndpoint(overlayWatch)
                ?: WatchEndpoint(videoId = videoId)
            val musicVideoType = watchEp.watchEndpointMusicSupportedConfigs?.watchEndpointMusicConfig?.musicVideoType
            val isEpisode = musicVideoType == WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.MUSIC_VIDEO_TYPE_PODCAST_EPISODE ||
                allSubtitleRuns.any { run ->
                    run.path("navigationEndpoint", "browseEndpoint", "browseId").asStr()?.startsWith("MPSP") == true
                }

            val parsedArtists = mutableListOf<Artist>()
            var parsedAlbum: Album? = null
            var duration: Int? = fixedColumns.firstOrNull()?.runsText("text")?.let(::parseTime)

            for (run in allSubtitleRuns) {
                val text = run.str("text")?.trim().orEmpty()
                if (text.isEmpty() || text == "•" || text == "," || text == "&") continue
                val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
                val pt = ep?.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType
                when {
                    pt == "MUSIC_PAGE_TYPE_ARTIST" || pt == "MUSIC_PAGE_TYPE_USER_CHANNEL" || ep?.browseId?.startsWith("UC") == true -> {
                        parsedArtists += Artist(name = text, id = ep?.browseId)
                    }
                    pt == "MUSIC_PAGE_TYPE_ALBUM" || pt == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE" || ep?.browseId?.startsWith("MPRE") == true || ep?.browseId?.startsWith("MPSP") == true -> {
                        if (parsedAlbum == null && ep != null) parsedAlbum = Album(name = text, id = ep.browseId)
                    }
                    duration == null && text.contains(":") -> {
                        duration = parseTime(text)
                    }
                }
            }
            if (parsedArtists.isEmpty()) {
                val fallbackArtists = artistsFallback?.takeIf { it.isNotEmpty() }
                    ?: subtitleRuns.mapNotNull { it.str("text")?.trim() }
                        .filter { it.isNotEmpty() && it != "•" && it != "Song" && it != "Video" && it != "Episode" && !it.contains(":") && !it.endsWith("plays") && !it.endsWith("views") }
                        .take(1)
                        .map { Artist(name = it, id = null) }
                parsedArtists += fallbackArtists
            }
            if (isEpisode) {
                return EpisodeItem(
                    id = videoId,
                    title = title,
                    author = parsedArtists.firstOrNull(),
                    podcast = parsedAlbum ?: albumFallback,
                    duration = duration,
                    thumbnail = thumbnail,
                    explicit = explicit,
                    endpoint = watchEp,
                    setVideoId = setVideoId,
                    libraryAddToken = menuTokens.libraryAddToken,
                    libraryRemoveToken = menuTokens.libraryRemoveToken,
                )
            }
            return SongItem(
                id = videoId,
                title = title,
                artists = parsedArtists,
                album = parsedAlbum ?: albumFallback,
                duration = duration,
                thumbnail = thumbnail,
                explicit = explicit,
                endpoint = watchEp,
                setVideoId = setVideoId,
                libraryAddToken = menuTokens.libraryAddToken,
                libraryRemoveToken = menuTokens.libraryRemoveToken,
                historyRemoveToken = menuTokens.historyRemoveToken,
                musicVideoType = musicVideoType,
                isEpisode = false,
                uploadEntityId = menuTokens.uploadEntityId,
            )
        }

        if (browseEp != null) {
            val browseId = browseEp.browseId
            return when {
                pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" || browseId.startsWith("UC") -> {
                    ArtistItem(
                        id = browseId,
                        title = title,
                        thumbnail = thumbnail.ifBlank { null },
                        channelId = browseId,
                        playEndpoint = menuTokens.playEndpoint,
                        shuffleEndpoint = menuTokens.shuffleEndpoint,
                        radioEndpoint = menuTokens.radioEndpoint,
                        isProfile = pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL",
                    )
                }
                pageType == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE" || browseId.startsWith("MPSP") -> {
                    val author = subtitleRuns.firstNotNullOfOrNull { run ->
                        val text = run.str("text")?.trim().orEmpty()
                        if (text.isNotEmpty() && text != "•" && text != "Podcast") {
                            Artist(name = text, id = parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId)
                        } else null
                    }
                    PodcastItem(
                        id = browseId,
                        title = title,
                        author = author,
                        thumbnail = thumbnail.ifBlank { null },
                        playEndpoint = parseWatchEndpoint(overlayWatch) ?: menuTokens.playEndpoint,
                        shuffleEndpoint = menuTokens.shuffleEndpoint,
                        channelId = author?.id,
                        libraryAddToken = menuTokens.libraryAddToken,
                        libraryRemoveToken = menuTokens.libraryRemoveToken,
                    )
                }
                pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPRE") || browseId.startsWith("FEmusic_library_privately_owned_release_detail") -> {
                    val artists = subtitleRuns.mapNotNull { run ->
                        val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
                        val text = run.str("text")?.trim().orEmpty()
                        if (ep != null && text.isNotEmpty()) Artist(text, ep.browseId) else null
                    }.ifEmpty { null }
                    val year = subtitleRuns.mapNotNull { it.str("text")?.trim()?.toIntOrNull() }
                        .firstOrNull { it in 1900..2100 }
                    val playlistId = parseWatchEndpoint(overlayWatch)?.playlistId
                        ?: menuTokens.playEndpoint?.playlistId
                        ?: menuTokens.shuffleEndpoint?.playlistId
                        ?: browseId
                    AlbumItem(
                        browseId = browseId,
                        playlistId = playlistId,
                        title = title,
                        artists = artists,
                        year = year,
                        thumbnail = thumbnail,
                        explicit = explicit,
                        isUploaded = browseId.startsWith("FEmusic_library_privately_owned_release_detail"),
                    )
                }
                else -> {
                    val cleanId = browseId.removePrefix("VL")
                    val authorRun = subtitleRuns.firstOrNull { run ->
                        val t = run.str("text")?.trim().orEmpty()
                        t.isNotEmpty() && t != "•" && t != "Playlist" && !t.contains("song", ignoreCase = true)
                    }
                    val songCountText = subtitleRuns.mapNotNull { it.str("text")?.trim() }
                        .firstOrNull { it.contains("song", ignoreCase = true) || it.contains("track", ignoreCase = true) || it.contains("episode", ignoreCase = true) }
                    PlaylistItem(
                        id = cleanId,
                        title = title,
                        author = authorRun?.str("text")?.let { Artist(it, parseBrowseEndpoint(authorRun.obj("navigationEndpoint"))?.browseId) },
                        songCountText = songCountText,
                        thumbnail = thumbnail.ifBlank { null },
                        playEndpoint = parseWatchEndpoint(overlayWatch) ?: menuTokens.playEndpoint ?: WatchEndpoint(playlistId = cleanId),
                        shuffleEndpoint = menuTokens.shuffleEndpoint,
                        radioEndpoint = menuTokens.radioEndpoint,
                        isEditable = false,
                        isPodcast = browseId.startsWith("MPSP") || cleanId == "SE" || cleanId == "RDPN",
                    )
                }
            }
        }
        return null
    }

    fun parseTwoRowItem(renderer: JsonObject): YTItem? {
        val title = renderer.runsText("title") ?: return null
        val subtitleRuns = renderer.runs("subtitle")
        val navEndpoint = renderer.obj("navigationEndpoint")
        val overlayWatch = renderer.path(
            "thumbnailOverlay",
            "musicItemThumbnailOverlayRenderer",
            "content",
            "musicPlayButtonRenderer",
            "playNavigationEndpoint",
        ).asObj()
        val thumbnail = renderer.thumbnailFromRenderer() ?: ""
        val explicit = isExplicit(renderer)
        val menuTokens = parseMenuTokens(renderer.obj("menu"))

        val watchEp = parseWatchEndpoint(navEndpoint)
        if (watchEp?.videoId != null) {
            val artists = subtitleRuns.mapNotNull { run ->
                val text = run.str("text")?.trim().orEmpty()
                if (text.isEmpty() || text == "•" || text == "&" || text == "," || text == "Song" || text == "Video") null
                else {
                    val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
                    if (ep != null || subtitleRuns.size <= 3) Artist(text, ep?.browseId) else null
                }
            }
            return SongItem(
                id = watchEp.videoId,
                title = title,
                artists = artists,
                thumbnail = thumbnail,
                explicit = explicit,
                endpoint = watchEp,
                libraryAddToken = menuTokens.libraryAddToken,
                libraryRemoveToken = menuTokens.libraryRemoveToken,
                musicVideoType = watchEp.watchEndpointMusicSupportedConfigs?.watchEndpointMusicConfig?.musicVideoType,
            )
        }

        val browseEp = parseBrowseEndpoint(navEndpoint) ?: return null
        val browseId = browseEp.browseId
        val pageType = browseEp.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType
        return when {
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" || browseId.startsWith("UC") -> {
                ArtistItem(
                    id = browseId,
                    title = title,
                    thumbnail = thumbnail.ifBlank { null },
                    channelId = browseId,
                    playEndpoint = parseWatchEndpoint(overlayWatch) ?: menuTokens.playEndpoint,
                    shuffleEndpoint = menuTokens.shuffleEndpoint,
                    radioEndpoint = menuTokens.radioEndpoint,
                    isProfile = pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL",
                )
            }
            pageType == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE" || browseId.startsWith("MPSP") -> {
                val author = subtitleRuns.firstNotNullOfOrNull { run ->
                    val text = run.str("text")?.trim().orEmpty()
                    if (text.isNotEmpty() && text != "•") Artist(text, parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId) else null
                }
                PodcastItem(
                    id = browseId,
                    title = title,
                    author = author,
                    thumbnail = thumbnail.ifBlank { null },
                    playEndpoint = parseWatchEndpoint(overlayWatch) ?: menuTokens.playEndpoint,
                    shuffleEndpoint = menuTokens.shuffleEndpoint,
                    channelId = author?.id,
                    libraryAddToken = menuTokens.libraryAddToken,
                    libraryRemoveToken = menuTokens.libraryRemoveToken,
                )
            }
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPRE") || browseId.startsWith("FEmusic_library_privately_owned_release_detail") -> {
                val artists = subtitleRuns.mapNotNull { run ->
                    val text = run.str("text")?.trim().orEmpty()
                    val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
                    if (text.isEmpty() || text == "•" || text == "Album" || text == "Single" || text == "EP" || text.toIntOrNull() != null) null
                    else Artist(text, ep?.browseId)
                }.ifEmpty { null }
                val year = subtitleRuns.mapNotNull { it.str("text")?.trim()?.toIntOrNull() }
                    .firstOrNull { it in 1900..2100 }
                val playlistId = parseWatchEndpoint(overlayWatch)?.playlistId
                    ?: menuTokens.playEndpoint?.playlistId
                    ?: menuTokens.shuffleEndpoint?.playlistId
                    ?: browseId
                AlbumItem(
                    browseId = browseId,
                    playlistId = playlistId,
                    title = title,
                    artists = artists,
                    year = year,
                    thumbnail = thumbnail,
                    explicit = explicit,
                    isUploaded = browseId.startsWith("FEmusic_library_privately_owned_release_detail"),
                )
            }
            else -> {
                val cleanId = browseId.removePrefix("VL")
                val author = subtitleRuns.firstNotNullOfOrNull { run ->
                    val text = run.str("text")?.trim().orEmpty()
                    if (text.isNotEmpty() && text != "•" && text != "Playlist") {
                        Artist(text, parseBrowseEndpoint(run.obj("navigationEndpoint"))?.browseId)
                    } else null
                }
                PlaylistItem(
                    id = cleanId,
                    title = title,
                    author = author,
                    songCountText = null,
                    thumbnail = thumbnail.ifBlank { null },
                    playEndpoint = parseWatchEndpoint(overlayWatch) ?: menuTokens.playEndpoint ?: WatchEndpoint(playlistId = cleanId),
                    shuffleEndpoint = menuTokens.shuffleEndpoint,
                    radioEndpoint = menuTokens.radioEndpoint,
                    isPodcast = cleanId == "SE" || cleanId == "RDPN",
                )
            }
        }
    }

    fun parsePlaylistPanelVideo(renderer: JsonObject): SongItem? {
        val videoId = renderer.str("videoId") ?: return null
        val title = renderer.runsText("title") ?: return null
        val longBylineRuns = renderer.runs("longBylineText")
        val shortBylineRuns = renderer.runs("shortBylineText")
        val bylineRuns = longBylineRuns.ifEmpty { shortBylineRuns }
        val artists = mutableListOf<Artist>()
        var album: Album? = null
        for (run in bylineRuns) {
            val text = run.str("text")?.trim().orEmpty()
            if (text.isEmpty() || text == "•" || text == "&" || text == ",") continue
            val ep = parseBrowseEndpoint(run.obj("navigationEndpoint"))
            val pt = ep?.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig?.pageType
            when {
                pt == "MUSIC_PAGE_TYPE_ALBUM" || ep?.browseId?.startsWith("MPRE") == true -> {
                    if (album == null && ep != null) album = Album(text, ep.browseId)
                }
                pt == "MUSIC_PAGE_TYPE_ARTIST" || pt == "MUSIC_PAGE_TYPE_USER_CHANNEL" || ep?.browseId?.startsWith("UC") == true -> {
                    artists += Artist(text, ep?.browseId)
                }
                artists.isEmpty() && text.toIntOrNull() == null -> {
                    artists += Artist(text, null)
                }
            }
        }
        val watchEp = parseWatchEndpoint(renderer.obj("navigationEndpoint")) ?: WatchEndpoint(videoId = videoId)
        val menuTokens = parseMenuTokens(renderer.obj("menu"))
        return SongItem(
            id = videoId,
            title = title,
            artists = artists,
            album = album,
            duration = parseTime(renderer.runsText("lengthText")),
            thumbnail = renderer.thumbnailFromRenderer() ?: "",
            explicit = isExplicit(renderer),
            endpoint = watchEp,
            setVideoId = renderer.str("playlistSetVideoId"),
            libraryAddToken = menuTokens.libraryAddToken,
            libraryRemoveToken = menuTokens.libraryRemoveToken,
            musicVideoType = watchEp.watchEndpointMusicSupportedConfigs?.watchEndpointMusicConfig?.musicVideoType,
        )
    }

    fun parseAnyItem(
        el: JsonElement,
        albumFallback: Album? = null,
        artistsFallback: List<Artist>? = null,
        thumbnailFallback: String? = null,
    ): YTItem? {
        val obj = el.asObj() ?: return null
        obj.obj("musicResponsiveListItemRenderer")?.let {
            return parseResponsiveListItem(it, albumFallback, artistsFallback, thumbnailFallback)
        }
        obj.obj("musicTwoRowItemRenderer")?.let {
            return parseTwoRowItem(it)
        }
        obj.obj("musicMultiRowListItemRenderer")?.let { multi ->
            val videoId = multi.path("onTap", "watchEndpoint", "videoId").asStr()
                ?: multi.path("overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint", "videoId").asStr()
                ?: return null
            val title = multi.runsText("title") ?: return null
            val subtitle = multi.runsText("subtitle")
            return EpisodeItem(
                id = videoId,
                title = title,
                author = subtitle?.let { Artist(it, null) },
                duration = parseTime(multi.runsText("secondTitle")),
                thumbnail = multi.thumbnailFromRenderer() ?: thumbnailFallback ?: "",
                explicit = isExplicit(multi),
                endpoint = WatchEndpoint(videoId = videoId),
            )
        }
        obj.obj("playlistPanelVideoRenderer")?.let {
            return parsePlaylistPanelVideo(it)
        }
        obj.obj("playlistPanelVideoWrapperRenderer")?.obj("primaryRenderer")?.obj("playlistPanelVideoRenderer")?.let {
            return parsePlaylistPanelVideo(it)
        }
        return null
    }
}
