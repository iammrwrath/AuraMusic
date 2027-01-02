package com.metrolist.innertube

import com.metrolist.innertube.models.AccountInfo
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.MediaInfo
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.YouTubeAccount
import com.metrolist.innertube.models.YouTubeLocale
import com.metrolist.innertube.pages.AlbumPage
import com.metrolist.innertube.pages.ArtistItemsContinuationPage
import com.metrolist.innertube.pages.ArtistItemsPage
import com.metrolist.innertube.pages.ArtistPage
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
import com.metrolist.innertube.pages.SearchSummaryPage
import com.metrolist.innertube.parser.InnerTubeItemParser
import com.metrolist.innertube.parser.InnerTubeItemParser.asObj
import com.metrolist.innertube.parser.InnerTubeItemParser.asStr
import com.metrolist.innertube.parser.InnerTubeItemParser.bestThumbnail
import com.metrolist.innertube.parser.InnerTubeItemParser.obj
import com.metrolist.innertube.parser.InnerTubeItemParser.path
import com.metrolist.innertube.parser.InnerTubeItemParser.runsText
import com.metrolist.innertube.parser.InnerTubeItemParser.str
import com.metrolist.innertube.parser.InnerTubePageParser
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.transcriptCues
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.FilterInputStream
import java.io.InputStream
import java.net.Proxy
import java.util.Locale

object YouTube {
    const val MAX_UPLOAD_SIZE: Long = 300L * 1024L * 1024L
    val SUPPORTED_UPLOAD_TYPES: Set<String> = setOf("mp3", "m4a", "wma", "flac", "ogg")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    data class ExtractionTransport(
        val generation: Long,
        val httpClient: HttpClient,
        val innerTube: InnerTube,
    )

    @Volatile
    private var transport: ExtractionTransport = createInitialTransport()

    private val innerTube: InnerTube
        get() = transport.innerTube

    private fun createInitialTransport(): ExtractionTransport {
        val client = buildHttpClient(null, null)
        return ExtractionTransport(
            generation = 1L,
            httpClient = client,
            innerTube = InnerTube(client),
        )
    }

    fun extractionTransport(): ExtractionTransport = transport

    private fun buildHttpClient(proxy: Proxy?, proxyAuth: String?): HttpClient =
        HttpClient(OkHttp) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(json)
            }
            install(ContentEncoding) {
                gzip(1.0f)
                deflate(0.9f)
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 30_000
            }
            engine {
                config {
                    if (proxy != null) {
                        proxy(proxy)
                    }
                    if (!proxyAuth.isNullOrBlank()) {
                        proxyAuthenticator { _, response ->
                            if (response.request.header("Proxy-Authorization") != null) {
                                return@proxyAuthenticator null
                            }
                            response.request.newBuilder()
                                .header("Proxy-Authorization", proxyAuth)
                                .build()
                        }
                    }
                }
            }
        }

    @Synchronized
    private fun rebuildTransport() {
        val previous = transport
        val session = previous.innerTube.sessionSnapshot()
        val newClient = buildHttpClient(proxy, proxyAuth)
        val newTube = InnerTube(newClient).apply {
            locale = session.locale
            replaceSession(
                cookie = session.cookie,
                visitorData = session.visitorData,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                useLoginForBrowse = session.useLoginForBrowse,
            )
            regionOverrideActive = session.regionOverrideActive
        }
        transport = ExtractionTransport(
            generation = previous.generation + 1L,
            httpClient = newClient,
            innerTube = newTube,
        )
        runCatching { previous.innerTube.close() }
        runCatching { previous.httpClient.close() }
    }

    var locale: YouTubeLocale
        get() = innerTube.locale
        set(value) { innerTube.locale = value }

    var visitorData: String?
        get() = innerTube.visitorData
        set(value) { innerTube.visitorData = value }

    var dataSyncId: String?
        get() = innerTube.dataSyncId
        set(value) { innerTube.dataSyncId = value }

    var cookie: String?
        get() = innerTube.cookie
        set(value) { innerTube.cookie = value }

    var authUser: String
        get() = innerTube.authUser
        set(value) { innerTube.authUser = value }

    var useLoginForBrowse: Boolean
        get() = innerTube.useLoginForBrowse
        set(value) { innerTube.useLoginForBrowse = value }

    @Volatile
    var proxy: Proxy? = null
        set(value) {
            synchronized(this) {
                if (field != value) {
                    field = value
                    rebuildTransport()
                }
            }
        }

    @Volatile
    var proxyAuth: String? = null
        set(value) {
            synchronized(this) {
                if (field != value) {
                    field = value
                    if (proxy != null) {
                        rebuildTransport()
                    }
                }
            }
        }

    private suspend inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }

    private suspend fun HttpResponse.asJsonObject(): JsonObject {
        val body = bodyAsText()
        if (!status.isSuccess()) {
            throw IllegalStateException("HTTP ${status.value}: ${body.take(200)}")
        }
        return json.parseToJsonElement(body).jsonObject
    }

    suspend fun visitorData(): Result<String> = runCatchingCancellable {
        innerTube.fetchFreshVisitorData() ?: error("Unable to fetch visitorData")
    }

    suspend fun home(continuation: String? = null, params: String? = null): Result<HomePage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = if (continuation == null) "FEmusic_home" else null,
            params = params,
            continuation = continuation,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseHomePage(response)
    }

    suspend fun explore(): Result<ExplorePage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_explore",
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseExplorePage(response)
    }

    suspend fun newReleaseAlbums(): Result<List<AlbumItem>> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_new_releases_albums",
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseLibraryPage(response).items.filterIsInstance<AlbumItem>()
    }

    suspend fun moodAndGenres(): Result<List<MoodAndGenres>> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_moods_and_genres",
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseMoodAndGenres(response)
    }

    suspend fun getChartsPage(continuation: String? = null): Result<ChartsPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = if (continuation == null) "FEmusic_charts" else null,
            continuation = continuation,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseChartsPage(response)
    }

    suspend fun browse(browseId: String, params: String?): Result<BrowseResult> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = browseId,
            params = params,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseBrowseResult(response)
    }

    suspend fun searchSummary(query: String): Result<SearchSummaryPage> = runCatchingCancellable {
        val response = innerTube.search(
            client = YouTubeClient.WEB_REMIX,
            query = query,
        ).asJsonObject()
        InnerTubePageParser.parseSearchSummary(response)
    }

    suspend fun search(query: String, filter: SearchFilter): Result<SearchResult> = runCatchingCancellable {
        val response = innerTube.search(
            client = YouTubeClient.WEB_REMIX,
            query = query,
            params = filter.value,
        ).asJsonObject()
        InnerTubePageParser.parseSearchResult(response)
    }

    suspend fun searchContinuation(continuation: String): Result<SearchResult> = runCatchingCancellable {
        val response = innerTube.search(
            client = YouTubeClient.WEB_REMIX,
            continuation = continuation,
        ).asJsonObject()
        InnerTubePageParser.parseSearchResult(response)
    }

    suspend fun searchSuggestions(query: String): Result<SearchSuggestions> = runCatchingCancellable {
        val response = innerTube.getSearchSuggestions(
            client = YouTubeClient.WEB_REMIX,
            input = query,
        ).asJsonObject()
        InnerTubePageParser.parseSearchSuggestions(response)
    }

    suspend fun album(browseId: String, withSongs: Boolean = true): Result<AlbumPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = browseId,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        val page = InnerTubePageParser.parseAlbumPage(browseId, response)
        if (withSongs && page.songs.isEmpty() && page.album.playlistId != browseId) {
            val songs = albumSongs(page.album.playlistId, page.album).getOrDefault(emptyList())
            page.copy(songs = songs)
        } else {
            page
        }
    }

    suspend fun albumSongs(playlistId: String, album: AlbumItem? = null): Result<List<SongItem>> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId",
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        val page = InnerTubePageParser.parsePlaylistPage(playlistId, response)
        val albumRef = album?.let { com.metrolist.innertube.models.Album(it.title, it.browseId) }
        page.songs.map { song ->
            song.copy(
                album = song.album ?: albumRef,
                artists = song.artists.ifEmpty { album?.artists.orEmpty() },
                thumbnail = song.thumbnail.ifBlank { album?.thumbnail.orEmpty() },
            )
        }
    }

    suspend fun artist(browseId: String): Result<ArtistPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = browseId,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseArtistPage(browseId, response)
    }

    suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = endpoint.browseId,
            params = endpoint.params,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseArtistItemsPage(response)
    }

    suspend fun artistItemsContinuation(continuation: String): Result<ArtistItemsContinuationPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            continuation = continuation,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseArtistItemsContinuation(response)
    }

    suspend fun playlist(playlistId: String): Result<PlaylistPage> = runCatchingCancellable {
        val browseId = if (playlistId.startsWith("VL") || playlistId.startsWith("FE") || playlistId.startsWith("MPSP")) {
            playlistId
        } else {
            "VL$playlistId"
        }
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = browseId,
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parsePlaylistPage(playlistId, response)
    }

    suspend fun playlistContinuation(continuation: String): Result<PlaylistContinuationPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            continuation = continuation,
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parsePlaylistContinuation(response)
    }

    suspend fun podcast(podcastId: String): Result<PodcastPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = podcastId,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parsePodcastPage(podcastId, response)
    }

    suspend fun savedPodcastShows(): Result<List<PodcastItem>> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_library_non_music_audio_list",
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parseLibraryPage(response).items.filterIsInstance<PodcastItem>()
    }

    suspend fun libraryPodcastChannels(): Result<LibraryPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_library_non_music_audio_channels_list",
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parseLibraryPage(response)
    }

    suspend fun episodesForLater(): Result<List<SongItem>> = runCatchingCancellable {
        playlist("VLSE").getOrThrow().songs
    }

    suspend fun newEpisodes(): Result<List<SongItem>> = runCatchingCancellable {
        playlist("VLRDPN").getOrThrow().songs
    }

    suspend fun newEpisodesPlaylistInfo(): Result<PlaylistItem> = runCatchingCancellable {
        playlist("VLRDPN").getOrThrow().playlist
    }

    suspend fun library(browseId: String, tabIndex: Int = 0): Result<LibraryPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = browseId,
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parseLibraryPage(response, tabIndex)
    }

    suspend fun libraryContinuation(continuation: String): Result<LibraryContinuationPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            continuation = continuation,
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parseLibraryContinuation(response)
    }

    suspend fun musicHistory(): Result<HistoryPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = "FEmusic_history",
            setLogin = true,
        ).asJsonObject()
        InnerTubePageParser.parseHistoryPage(response)
    }

    suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> = runCatchingCancellable {
        val response = innerTube.next(
            client = YouTubeClient.WEB_REMIX,
            videoId = endpoint.videoId,
            playlistId = endpoint.playlistId,
            playlistSetVideoId = endpoint.playlistSetVideoId,
            index = endpoint.index,
            params = endpoint.params,
            continuation = continuation,
        ).asJsonObject()
        InnerTubePageParser.parseNextResult(endpoint, response)
    }

    suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = endpoint.browseId,
            params = endpoint.params,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseRelatedPage(response)
    }

    suspend fun queue(videoIds: List<String>? = null, playlistId: String? = null): Result<List<SongItem>> = runCatchingCancellable {
        val response = innerTube.getQueue(
            client = YouTubeClient.WEB_REMIX,
            videoIds = videoIds,
            playlistId = playlistId,
        ).asJsonObject()
        val queueDatas = response["queueDatas"]?.let { it as? kotlinx.serialization.json.JsonArray }.orEmpty()
        queueDatas.mapNotNull { el ->
            val content = el.asObj()?.obj("content") ?: return@mapNotNull null
            InnerTubeItemParser.parseAnyItem(content) as? SongItem
        }
    }

    suspend fun lyrics(endpoint: BrowseEndpoint): Result<String?> = runCatchingCancellable {
        val response = innerTube.browse(
            client = YouTubeClient.WEB_REMIX,
            browseId = endpoint.browseId,
            params = endpoint.params,
            setLogin = useLoginForBrowse,
        ).asJsonObject()
        InnerTubePageParser.parseLyrics(response)
    }

    suspend fun transcript(videoId: String): Result<String> = runCatchingCancellable {
        val cues = innerTube.transcriptCues(YouTubeClient.WEB_REMIX, videoId)
        if (cues.isEmpty()) error("No transcript available")
        cues.joinToString("\n") { cue ->
            val totalMs = cue.startMs
            val minutes = totalMs / 60_000
            val seconds = (totalMs % 60_000) / 1000
            val centis = (totalMs % 1000) / 10
            String.format(java.util.Locale.US, "[%02d:%02d.%02d]%s", minutes, seconds, centis, cue.text.replace("\n", " "))
        }
    }

    suspend fun accountInfo(): Result<AccountInfo> = runCatchingCancellable {
        val response = innerTube.accountMenu(YouTubeClient.WEB_REMIX).asJsonObject()
        val header = response.path("actions")?.let { it as? kotlinx.serialization.json.JsonArray }
            ?.firstOrNull()?.asObj()
            ?.path("openPopupAction", "popup", "multiPageMenuRenderer", "header", "activeAccountHeaderRenderer").asObj()
            ?: error("Account header not found")
        AccountInfo(
            name = header.runsText("accountName") ?: "",
            email = header.runsText("email"),
            channelHandle = header.runsText("channelHandle"),
            thumbnailUrl = header.bestThumbnail("accountPhoto"),
        )
    }

    suspend fun accountsList(): Result<List<YouTubeAccount>> = runCatchingCancellable {
        val response = innerTube.accountsList(YouTubeClient.WEB_REMIX).asJsonObject()
        InnerTubePageParser.parseAccountsList(response)
    }

    suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatchingCancellable {
        val playerJson = runCatchingCancellable {
            innerTube.player(client = YouTubeClient.WEB_REMIX, videoId = videoId).asJsonObject()
        }.getOrNull()
        val nextJson = runCatchingCancellable {
            innerTube.next(client = YouTubeClient.WEB, videoId = videoId).asJsonObject()
        }.getOrNull()
        InnerTubePageParser.parseMediaInfo(videoId, nextJson, playerJson)
    }

    suspend fun getChannelId(browseId: String): String {
        if (browseId.startsWith("UC")) return browseId
        return artist(browseId).getOrNull()?.artist?.channelId ?: browseId
    }

    private fun io.ktor.client.statement.HttpResponse.requireMutationSuccess(op: String) {
        if (!status.isSuccess()) {
            throw IllegalStateException("YouTube $op failed with HTTP ${status.value}")
        }
    }

    suspend fun likeVideo(videoId: String, like: Boolean): Result<Unit> = runCatchingCancellable {
        val resp =
            if (like) innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId)
            else innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, videoId)
        resp.requireMutationSuccess("likeVideo")
    }

    suspend fun likePlaylist(playlistId: String, like: Boolean): Result<Unit> = runCatchingCancellable {
        val cleanId = playlistId.removePrefix("VL")
        val resp =
            if (like) innerTube.likePlaylist(YouTubeClient.WEB_REMIX, cleanId)
            else innerTube.unlikePlaylist(YouTubeClient.WEB_REMIX, cleanId)
        resp.requireMutationSuccess("likePlaylist")
    }

    suspend fun subscribeChannel(channelId: String, subscribe: Boolean, params: String? = null): Result<Unit> = runCatchingCancellable {
        val resp =
            if (subscribe) innerTube.subscribeChannel(YouTubeClient.WEB_REMIX, channelId, params)
            else innerTube.unsubscribeChannel(YouTubeClient.WEB_REMIX, channelId, params)
        resp.requireMutationSuccess("subscribeChannel")
    }

    suspend fun savePodcast(podcastId: String, save: Boolean): Result<Unit> =
        likePlaylist(podcastId, save)

    suspend fun addEpisodeToSavedEpisodes(episodeId: String): Result<Unit> =
        addToPlaylist("SE", episodeId)

    suspend fun removeEpisodeFromSavedEpisodes(episodeId: String, setVideoId: String): Result<Unit> =
        removeFromPlaylist("SE", episodeId, setVideoId)

    suspend fun toggleSongLibrary(songId: String, addToLibrary: Boolean): Result<Unit> = runCatchingCancellable {
        val song = queue(listOf(songId)).getOrNull()?.firstOrNull()
        val token = if (addToLibrary) song?.libraryAddToken else song?.libraryRemoveToken
        if (token != null) {
            feedback(listOf(token)).getOrThrow()
        }
    }

    suspend fun feedback(tokens: List<String>): Result<Boolean> = runCatchingCancellable {
        val resp = innerTube.feedback(YouTubeClient.WEB_REMIX, tokens)
        resp.status.isSuccess()
    }

    suspend fun createPlaylist(title: String): String? = runCatchingCancellable {
        val resp = innerTube.createPlaylist(YouTubeClient.WEB_REMIX, title).asJsonObject()
        resp.str("playlistId")
    }.getOrNull()

    suspend fun renamePlaylist(playlistId: String, name: String): Result<Unit> = runCatchingCancellable {
        innerTube.renamePlaylist(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"), name)
            .requireMutationSuccess("renamePlaylist")
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> = runCatchingCancellable {
        innerTube.deletePlaylist(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"))
            .requireMutationSuccess("deletePlaylist")
    }

    suspend fun addToPlaylist(playlistId: String, videoId: String): Result<Unit> = runCatchingCancellable {
        innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"), videoId)
            .requireMutationSuccess("addToPlaylist")
    }

    suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String): Result<Unit> = runCatchingCancellable {
        innerTube.addPlaylistToPlaylist(
            YouTubeClient.WEB_REMIX,
            playlistId.removePrefix("VL"),
            addPlaylistId.removePrefix("VL"),
        ).requireMutationSuccess("addPlaylistToPlaylist")
    }

    suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String): Result<Unit> = runCatchingCancellable {
        innerTube.removePlaylistSong(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"), setVideoId, videoId)
            .requireMutationSuccess("removeFromPlaylist")
    }

    suspend fun moveSongPlaylist(playlistId: String, setVideoId: String, successorSetVideoId: String?): Result<Unit> = runCatchingCancellable {
        innerTube.movePlaylistSong(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"), setVideoId, successorSetVideoId)
            .requireMutationSuccess("moveSongPlaylist")
    }

    suspend fun uploadCustomThumbnailLink(playlistId: String, image: ByteArray): Result<String> = runCatchingCancellable {
        val resp = innerTube.setPlaylistThumbnail(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL"), image).asJsonObject()
        resp.path("newHeader", "musicEditablePlaylistDetailHeaderRenderer", "header", "musicResponsiveHeaderRenderer")
            .asObj()?.bestThumbnail("thumbnail", "musicThumbnailRenderer", "thumbnail")
            ?: resp.str("thumbnailUrl")
            ?: ""
    }

    suspend fun removeThumbnailPlaylist(playlistId: String): Result<String> = runCatchingCancellable {
        val resp = innerTube.removePlaylistThumbnail(YouTubeClient.WEB_REMIX, playlistId.removePrefix("VL")).asJsonObject()
        resp.path("newHeader", "musicEditablePlaylistDetailHeaderRenderer", "header", "musicResponsiveHeaderRenderer")
            .asObj()?.bestThumbnail("thumbnail", "musicThumbnailRenderer", "thumbnail")
            ?: ""
    }

    suspend fun uploadSong(
        filename: String,
        contentLength: Long,
        content: () -> InputStream,
        onProgress: (Float) -> Unit = {},
    ): Result<Boolean> = runCatchingCancellable {
        val bytes = content().use { it.readBytes() }
        val resp = innerTube.uploadSong(filename, bytes, onProgress)
        resp.status.isSuccess()
    }

    suspend fun deleteUploadedSong(entityId: String): Result<Boolean> = runCatchingCancellable {
        val resp = innerTube.deletePrivatelyOwnedEntity(YouTubeClient.WEB_REMIX, entityId)
        resp.status.isSuccess()
    }

    suspend fun registerPlayback(
        videoId: String,
        cpn: String,
        shouldRegister: () -> Boolean = { true },
    ): Result<Boolean> = runCatchingCancellable {
        if (!shouldRegister()) return@runCatchingCancellable false
        val playerJson = innerTube.player(YouTubeClient.WEB_REMIX, videoId).asJsonObject()
        val playbackUrl = playerJson.path("playbackTracking", "videostatsPlaybackUrl", "baseUrl").asStr()
            ?: return@runCatchingCancellable false
        if (!shouldRegister()) return@runCatchingCancellable false
        val resp = innerTube.registerPlayback(
            client = YouTubeClient.WEB_REMIX,
            url = playbackUrl,
            cpn = cpn,
        )
        resp.status.isSuccess()
    }

    suspend fun resolveArtistIds(items: List<YTItem>): List<YTItem> = items

    suspend fun resolveArtistIdMap(items: List<YTItem>): Map<String, String> =
        items.filterIsInstance<SongItem>()
            .flatMap { it.artists }
            .mapNotNull { artist -> artist.id?.let { artist.name to it } }
            .toMap()

    @JvmInline
    value class SearchFilter(val value: String) {
        companion object {
            val FILTER_SONG = SearchFilter("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            val FILTER_VIDEO = SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_ALBUM = SearchFilter("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_ARTIST = SearchFilter("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_FEATURED_PLAYLIST = SearchFilter("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
            val FILTER_COMMUNITY_PLAYLIST = SearchFilter("EgeKAQQoAEABagoQAxAEEAoQCRAF")
            val FILTER_PODCAST = SearchFilter("EgWKAQJQAWoIEBAQERADEBU%3D")
            val FILTER_EPISODE = SearchFilter("EgWKAQJIAWoIEBAQERADEBU%3D")
            val FILTER_PROFILE = SearchFilter("EgWKAQJYAWoIEBAQERADEBU%3D")
        }
    }
}
