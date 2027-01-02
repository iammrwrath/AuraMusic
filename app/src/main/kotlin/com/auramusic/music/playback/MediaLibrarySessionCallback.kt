/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.filterExplicit
import com.metrolist.innertube.models.filterVideoSongs
import com.auramusic.music.R
import com.auramusic.music.constants.AndroidAutoSearchLocalLimitKey
import com.auramusic.music.constants.HideExplicitKey
import com.auramusic.music.constants.HideVideoSongsKey
import com.auramusic.music.constants.MediaSessionConstants
import com.auramusic.music.constants.SongSortType
import com.auramusic.music.db.MusicDatabase
import com.auramusic.music.db.entities.PlaylistEntity
import com.auramusic.music.db.entities.Song
import com.auramusic.music.extensions.toMediaItem
import com.auramusic.music.extensions.toggleRepeatMode
import com.auramusic.music.models.toMediaMetadata
import com.auramusic.music.utils.dataStore
import com.auramusic.music.utils.ArtistNameAliases
import com.auramusic.music.utils.get
import com.auramusic.music.utils.getArtistSeparator
import com.auramusic.music.utils.joinToArtistString
import com.auramusic.music.utils.reportException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.auramusic.music.constants.AndroidAutoPlaylistSortDescendingKey
import com.auramusic.music.constants.AndroidAutoPlaylistSortTypeKey
import com.auramusic.music.constants.AndroidAutoSectionsOrderKey
import com.auramusic.music.constants.AndroidAutoShowSortFoldersKey
import com.auramusic.music.constants.AndroidAutoYouTubePlaylistsKey
import com.auramusic.music.constants.AutoRadioQueueKey
import com.auramusic.music.constants.PlaylistSortType
import com.auramusic.music.extensions.toEnum
import com.auramusic.music.playback.queues.ListQueue
import com.auramusic.music.playback.queues.YouTubeQueue
import com.auramusic.music.ui.screens.settings.AndroidAutoSection
import com.auramusic.music.ui.screens.settings.deserializeSections
import com.auramusic.music.ui.screens.settings.serializeSections
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import timber.log.Timber

class MediaLibrarySessionCallback
@Inject
constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val downloadUtil: DownloadUtil,
) : MediaLibrarySession.Callback {
    private val scope = CoroutineScope(Dispatchers.Main) + kotlinx.coroutines.SupervisorJob()
    private val searchCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<Song>>>()
    private val youtubeBrowseCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<MediaItem>>>()
    lateinit var service: MusicService
    var toggleLike: () -> Unit = {}
    var toggleStartRadio: () -> Unit = {}
    var toggleLibrary: () -> Unit = {}
    var addToTargetPlaylist: () -> Unit = {}
    var toggleCarLyrics: () -> Unit = {}

    fun release() {
        scope.cancel()
    }

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
        val connectionResult = super.onConnect(session, controller)
        return MediaSession.ConnectionResult.accept(
            connectionResult.availableSessionCommands
                .buildUpon()
                .add(MediaSessionConstants.CommandToggleLike)
                .add(MediaSessionConstants.CommandToggleStartRadio)
                .add(MediaSessionConstants.CommandToggleLibrary)
                .add(MediaSessionConstants.CommandToggleShuffle)
                .add(MediaSessionConstants.CommandToggleRepeatMode)
                .add(MediaSessionConstants.CommandAddToTargetPlaylist)
                .add(MediaSessionConstants.CommandToggleCarLyrics)
                .build(),
            connectionResult.availablePlayerCommands,
        )
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            MediaSessionConstants.ACTION_TOGGLE_LIKE -> toggleLike()
            MediaSessionConstants.ACTION_TOGGLE_START_RADIO -> toggleStartRadio()
            MediaSessionConstants.ACTION_TOGGLE_LIBRARY -> toggleLibrary()
            MediaSessionConstants.ACTION_TOGGLE_SHUFFLE -> session.player.shuffleModeEnabled =
                !session.player.shuffleModeEnabled

            MediaSessionConstants.ACTION_TOGGLE_REPEAT_MODE -> session.player.toggleRepeatMode()
            MediaSessionConstants.ACTION_ADD_TO_TARGET_PLAYLIST -> addToTargetPlaylist()
            MediaSessionConstants.ACTION_TOGGLE_CAR_LYRICS -> toggleCarLyrics()
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onPlayerCommandRequest(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        playerCommand: Int,
    ): Int {
        if (playerCommand == Player.COMMAND_SEEK_TO_NEXT || playerCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
            if (::service.isInitialized && service.triggerManualTransition()) {
                return SessionResult.RESULT_INFO_SKIPPED
            }
        }
        return super.onPlayerCommandRequest(session, controller, playerCommand)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo
    ): ListenableFuture<MediaItemsWithStartPosition> =
        scope.future(Dispatchers.Main) {
            // If the player already has items, resume at current index/position (must be on Main thread)
            if (mediaSession.player.mediaItemCount > 0) {
                val currentItems = List(mediaSession.player.mediaItemCount) { i ->
                    mediaSession.player.getMediaItemAt(i)
                }
                val currentIndex = mediaSession.player.currentMediaItemIndex.coerceAtLeast(0)
                val currentPosition = mediaSession.player.currentPosition.coerceAtLeast(0L)
                return@future MediaItemsWithStartPosition(currentItems, currentIndex, currentPosition)
            }

            // Otherwise, load user's liked songs or recent songs from database on IO dispatcher
            withContext(Dispatchers.IO) {
                val likedSongs = database.likedSongs(SongSortType.CREATE_DATE, descending = true).first()
                if (likedSongs.isNotEmpty()) {
                    return@withContext MediaItemsWithStartPosition(
                        likedSongs.map { it.toMediaItem() },
                        0,
                        C.TIME_UNSET
                    )
                }

                val recentSongs = database.songsByCreateDateAsc().first()
                if (recentSongs.isNotEmpty()) {
                    return@withContext MediaItemsWithStartPosition(
                        recentSongs.map { it.toMediaItem() },
                        0,
                        C.TIME_UNSET
                    )
                }

                MediaItemsWithStartPosition(emptyList(), 0, C.TIME_UNSET)
            }
        }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val rootExtras = (params?.extras ?: Bundle()).apply {
            putBoolean("android.service.media.extra.SEARCH_SUPPORTED", true)
            putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
            putBoolean("android.service.media.extra.CONTENT_STYLE_SUPPORTED", true)
            putInt("android.service.media.extra.CONTENT_STYLE_BROWSABLE_HINT", 1)
            putInt("android.service.media.extra.CONTENT_STYLE_PLAYABLE_HINT", 1)
        }
        val rootParams = MediaLibraryService.LibraryParams.Builder()
            .setExtras(rootExtras)
            .build()

        return Futures.immediateFuture(
            LibraryResult.ofItem(
                MediaItem
                    .Builder()
                    .setMediaId(MusicService.ROOT)
                    .setMediaMetadata(
                        MediaMetadata
                            .Builder()
                            .setIsPlayable(false)
                            .setIsBrowsable(true)
                            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                            .build(),
                    ).build(),
                rootParams,
            ),
        )
    }

    override fun onSubscribe(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> =
        Futures.immediateFuture(
            if (isBrowsableMediaId(parentId)) {
                LibraryResult.ofVoid(params)
            } else {
                LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
            },
        )

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        scope.future(Dispatchers.IO) {
            try {
                loadLocalChildren(parentId, page, pageSize)?.let { children ->
                    return@future LibraryResult.ofItemList(children, params)
                }

                val children = when (parentId) {
                    MusicService.ROOT -> {
                        val sectionsRaw = context.dataStore.get(
                            AndroidAutoSectionsOrderKey,
                            serializeSections(AndroidAutoSection.values().map { it to true })
                        )
                        val sections = deserializeSections(sectionsRaw)
                        val showYoutubePlaylists = context.dataStore.get(AndroidAutoYouTubePlaylistsKey, false)
                        val rootItems = sections
                            .filter { (_, enabled) -> enabled }
                            .ifEmpty { listOf(AndroidAutoSection.LIKED to true) }
                            .map { (section, _) ->
                                when (section) {
                                    AndroidAutoSection.LIKED -> browsableMediaItem(
                                        "${MusicService.PLAYLIST}/${PlaylistEntity.LIKED_PLAYLIST_ID}",
                                        context.getString(R.string.liked_songs),
                                        null,
                                        drawableUri(R.drawable.favorite),
                                        MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                    )
                                   AndroidAutoSection.SONGS -> browsableMediaItem(
                                        MusicService.SONG,
                                        context.getString(R.string.songs),
                                        null,
                                        drawableUri(R.drawable.music_note),
                                        MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                    )
                                    AndroidAutoSection.ARTISTS -> browsableMediaItem(
                                        MusicService.ARTIST,
                                        context.getString(R.string.artists),
                                        null,
                                        drawableUri(R.drawable.artist),
                                        MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                                    )
                                    AndroidAutoSection.ALBUMS -> browsableMediaItem(
                                        MusicService.ALBUM,
                                        context.getString(R.string.albums),
                                        null,
                                        drawableUri(R.drawable.album),
                                        MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                                    )
                                    AndroidAutoSection.PLAYLISTS -> browsableMediaItem(
                                        MusicService.PLAYLIST,
                                        context.getString(R.string.playlists),
                                        null,
                                        drawableUri(R.drawable.queue_music),
                                        MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                                    )
                                }
                            }
                        if (showYoutubePlaylists) {
                            rootItems + browsableMediaItem(
                                MusicService.YOUTUBE_PLAYLIST,
                                context.getString(R.string.mixes),
                                null,
                                drawableUri(R.drawable.explore_outlined),
                                MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                            )
                        } else {
                            rootItems
                        }
                    }
                    MusicService.YOUTUBE_PLAYLIST -> {
                        if (!context.dataStore.get(AndroidAutoYouTubePlaylistsKey, false)) {
                            emptyList()
                        } else {
                            val now = System.currentTimeMillis()
                            val cached = youtubeBrowseCache[parentId]
                            if (cached != null && (now - cached.first) < YOUTUBE_BROWSE_CACHE_TTL_MS && page > 0) {
                                cached.second
                            } else if (cached != null && (now - cached.first) < YOUTUBE_BROWSE_CACHE_TTL_MS) {
                                cached.second
                            } else {
                                try {
                                    val allSections = mutableListOf<com.metrolist.innertube.pages.HomePage.Section>()
                                    var continuation: String? = null
                                    val maxPages = 4

                                    for (pageIdx in 0 until maxPages) {
                                        val result = YouTube.home(continuation)
                                            .onFailure { reportException(it) }
                                            .getOrNull() ?: break
                                        allSections.addAll(result.sections)
                                        continuation = result.continuation
                                        if (continuation == null) break
                                    }

                                    // Drop playlists already saved to the local library,
                                    // which are exposed under MusicService.PLAYLIST.
                                    val savedBrowseIds = database.bookmarkedPlaylistBrowseIds().toSet()

                                    val playlists = allSections
                                        .flatMap { it.items }
                                        .filterIsInstance<PlaylistItem>()
                                        .filterNot { it.id in savedBrowseIds }
                                        .distinctBy { it.id }

                                    val items = playlists.map { playlist ->
                                        browsableMediaItem(
                                            "${MusicService.YOUTUBE_PLAYLIST}/${playlist.id}",
                                            playlist.title,
                                            playlist.author?.name,
                                            playlist.thumbnail?.toUri(),
                                            MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                        )
                                    }
                                    if (items.isNotEmpty()) {
                                        youtubeBrowseCache[parentId] = now to items
                                    }
                                    items
                                } catch (e: Exception) {
                                    reportException(e)
                                    emptyList()
                                }
                            }
                        }
                    }

                    else ->
                        when {
                            parentId.startsWith("${MusicService.YOUTUBE_PLAYLIST}/") -> {
                                val now = System.currentTimeMillis()
                                val cached = youtubeBrowseCache[parentId]
                                if (cached != null && (now - cached.first) < YOUTUBE_BROWSE_CACHE_TTL_MS) {
                                    cached.second
                                } else {
                                    val playlistId = parentId.removePrefix("${MusicService.YOUTUBE_PLAYLIST}/")
                                    try {
                                        val songs = YouTube.playlist(playlistId).getOrNull()?.songs
                                            ?.take(100)
                                            ?.filterExplicit(context.dataStore.get(HideExplicitKey, false))
                                            ?.filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false))
                                            ?: emptyList()

                                        // Add shuffle item at the top
                                        val items = listOf(
                                            MediaItem.Builder()
                                                .setMediaId("$parentId/${MusicService.SHUFFLE_ACTION}")
                                                .setMediaMetadata(
                                                    MediaMetadata.Builder()
                                                        .setTitle(context.getString(R.string.shuffle))
                                                        .setArtworkUri(drawableUri(R.drawable.shuffle))
                                                        .setIsPlayable(true)
                                                        .setIsBrowsable(false)
                                                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                                                        .build()
                                                ).build()
                                        ) + songs.map { songItem ->
                                            MediaItem.Builder()
                                                .setMediaId("$parentId/${songItem.id}")
                                                .setMediaMetadata(
                                                    MediaMetadata.Builder()
                                                        .setTitle(songItem.title)
                                                        .setSubtitle(songItem.artists.joinToArtistString(getArtistSeparator(context)) {
                                                            ArtistNameAliases.resolve(it.id, it.name)
                                                        })
                                                        .setArtist(songItem.artists.joinToArtistString(getArtistSeparator(context)) {
                                                            ArtistNameAliases.resolve(it.id, it.name)
                                                        })
                                                        .setArtworkUri(songItem.thumbnail.toUri())
                                                        .setIsPlayable(true)
                                                        .setIsBrowsable(false)
                                                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                                                        .build()
                                                )
                                                .build()
                                        }
                                        if (songs.isNotEmpty()) {
                                            youtubeBrowseCache[parentId] = now to items
                                        }
                                        items
                                    } catch (e: Exception) {
                                        reportException(e)
                                        emptyList()
                                    }
                                }
                            }

                            else -> emptyList()
                        }
                }
                LibraryResult.ofItemList(children.paginate(page, pageSize), params)
            } catch (e: Exception) {
                reportException(e)
                LibraryResult.ofItemList(emptyList(), params)
            }
        }

    private suspend fun loadLocalChildren(
        parentId: String,
        page: Int,
        pageSize: Int,
    ): List<MediaItem>? {
        val request = androidAutoPageRequest(page, pageSize)
        return when {
            parentId == MusicService.ARTIST ->
                database.artistsByCreateDateAsc(request.limit, request.offset).map { artist ->
                    browsableMediaItem(
                        "${MusicService.ARTIST}/${artist.id}",
                        ArtistNameAliases.resolve(artist.id, artist.artist.name),
                        context.resources.getQuantityString(
                            R.plurals.n_song,
                            artist.songCount,
                            artist.songCount,
                        ),
                        artist.artist.thumbnailUrl?.toUri(),
                        MediaMetadata.MEDIA_TYPE_ARTIST,
                    )
                }

            parentId == MusicService.ALBUM ->
                database.albumsByCreateDateAsc(request.limit, request.offset).map { album ->
                    browsableMediaItem(
                        "${MusicService.ALBUM}/${album.id}",
                        album.album.title,
                        album.artists.joinToString {
                            ArtistNameAliases.resolve(it.id, it.name)
                        },
                        album.album.thumbnailUrl?.toUri(),
                        MediaMetadata.MEDIA_TYPE_ALBUM,
                    )
                }

            parentId == MusicService.PLAYLIST ->
                loadPlaylistContainers(request)

            parentId == "${MusicService.PLAYLIST}/_sort_updated" ->
                loadSortedPlaylists(PlaylistSortType.LAST_UPDATED, descending = true, request)

            parentId == "${MusicService.PLAYLIST}/_sort_alpha" ->
                loadSortedPlaylists(PlaylistSortType.NAME, descending = false, request)

            parentId == "${MusicService.PLAYLIST}/_by_letter" ->
                loadLetterFolders(request)

            parentId.startsWith("${MusicService.PLAYLIST}/_letter/") -> {
                val letter = parentId.removePrefix("${MusicService.PLAYLIST}/_letter/")
                loadPlaylistsByLetter(letter, request)
            }

            parentId.startsWith("${MusicService.PLAYLIST}/") ->
                loadPlaylistChildren(parentId, request)

            parentId == MusicService.SONG ->
                database.songsByCreateDateAsc(request.limit, request.offset)
                    .map { it.toMediaItem(parentId) }

            parentId.startsWith("${MusicService.ARTIST}/") ->
                database.artistSongsByCreateDateAsc(
                    parentId.removePrefix("${MusicService.ARTIST}/"),
                    request.limit,
                    request.offset,
                ).map { it.toMediaItem(parentId) }

            parentId.startsWith("${MusicService.ALBUM}/") ->
                database.albumSongs(
                    parentId.removePrefix("${MusicService.ALBUM}/"),
                    request.limit,
                    request.offset,
                ).map { it.toMediaItem(parentId) }

            else -> null
        }
    }

    private suspend fun loadPlaylistContainers(request: AndroidAutoPageRequest): List<MediaItem> {
        val showSortFolders = context.dataStore.get(AndroidAutoShowSortFoldersKey, true)
        val headerItems = buildList {
            val likedSongCount = database.likedSongsCount().first()
            val downloadedSongCount = downloadUtil.downloads.value.size
            add(
                browsableMediaItem(
                    "${MusicService.PLAYLIST}/${PlaylistEntity.LIKED_PLAYLIST_ID}",
                    context.getString(R.string.liked_songs),
                    context.resources.getQuantityString(R.plurals.n_song, likedSongCount, likedSongCount),
                    drawableUri(R.drawable.favorite),
                    MediaMetadata.MEDIA_TYPE_PLAYLIST,
                ),
            )
            add(
                browsableMediaItem(
                    "${MusicService.PLAYLIST}/${PlaylistEntity.DOWNLOADED_PLAYLIST_ID}",
                    context.getString(R.string.downloaded_songs),
                    context.resources.getQuantityString(
                        R.plurals.n_song,
                        downloadedSongCount,
                        downloadedSongCount,
                    ),
                    drawableUri(R.drawable.download),
                    MediaMetadata.MEDIA_TYPE_PLAYLIST,
                ),
            )
            if (showSortFolders) {
                add(
                    browsableMediaItem(
                        "${MusicService.PLAYLIST}/_sort_updated",
                        context.getString(R.string.recently_modified),
                        null,
                        drawableUri(R.drawable.history),
                        MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    ),
                )
                add(
                    browsableMediaItem(
                        "${MusicService.PLAYLIST}/_sort_alpha",
                        context.getString(R.string.alphabetical_az),
                        null,
                        drawableUri(R.drawable.list),
                        MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    ),
                )
                add(
                    browsableMediaItem(
                        "${MusicService.PLAYLIST}/_by_letter",
                        context.getString(R.string.by_letter),
                        null,
                        drawableUri(R.drawable.queue_music),
                        MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    ),
                )
            }
        }

        val leadingCount = headerItems.size
        val builtInItems =
            if (request.offset < leadingCount && request.limit > 0) {
                headerItems.drop(request.offset).take(request.limit)
            } else {
                emptyList()
            }

        val playlistRequest = request.afterLeadingItems(leadingCount)
        val playlists =
            if (playlistRequest.limit == 0) {
                emptyList()
            } else {
                val sortType = context.dataStore.get(AndroidAutoPlaylistSortTypeKey, PlaylistSortType.LAST_UPDATED.name)
                    .toEnum(PlaylistSortType.LAST_UPDATED)
                val descending = context.dataStore.get(
                    AndroidAutoPlaylistSortDescendingKey,
                    sortType != PlaylistSortType.NAME,
                )
                database.playlistsSorted(sortType, descending, playlistRequest.limit, playlistRequest.offset)
            }

        return builtInItems + playlists.map { playlist ->
            browsableMediaItem(
                "${MusicService.PLAYLIST}/${playlist.id}",
                playlist.playlist.name,
                context.resources.getQuantityString(R.plurals.n_song, playlist.songCount, playlist.songCount),
                playlist.thumbnails.firstOrNull()?.toUri(),
                MediaMetadata.MEDIA_TYPE_PLAYLIST,
            )
        }
    }

    private suspend fun loadSortedPlaylists(
        sortType: PlaylistSortType,
        descending: Boolean,
        request: AndroidAutoPageRequest,
    ): List<MediaItem> {
        val playlists = database.playlistsSorted(sortType, descending, request.limit, request.offset)
        return playlists.map { playlist ->
            browsableMediaItem(
                "${MusicService.PLAYLIST}/${playlist.id}",
                playlist.playlist.name,
                context.resources.getQuantityString(R.plurals.n_song, playlist.songCount, playlist.songCount),
                playlist.thumbnails.firstOrNull()?.toUri(),
                MediaMetadata.MEDIA_TYPE_PLAYLIST,
            )
        }
    }

    private suspend fun loadLetterFolders(request: AndroidAutoPageRequest): List<MediaItem> {
        val allPlaylists = database.playlistEntitiesByNameAsc().filter { it.bookmarkedAt != null }
        val grouped = allPlaylists.groupBy { playlist ->
            val first = playlist.name.trim().firstOrNull()?.uppercaseChar()
            if (first != null && first in 'A'..'Z') first.toString() else "#"
        }
        val sortedKeys = grouped.keys.sortedWith { a, b ->
            when {
                a == "#" -> 1
                b == "#" -> -1
                else -> a.compareTo(b)
            }
        }
        val pagedKeys = sortedKeys.drop(request.offset).take(request.limit)
        return pagedKeys.map { letter ->
            val count = grouped[letter]?.size ?: 0
            browsableMediaItem(
                "${MusicService.PLAYLIST}/_letter/$letter",
                letter,
                context.resources.getQuantityString(R.plurals.n_playlist, count, count),
                drawableUri(R.drawable.queue_music),
                MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
            )
        }
    }

    private suspend fun loadPlaylistsByLetter(
        letter: String,
        request: AndroidAutoPageRequest,
    ): List<MediaItem> {
        val allPlaylists = database.playlistsByNameAsc(Int.MAX_VALUE, 0)
        val filtered = allPlaylists.filter { playlist ->
            val first = playlist.playlist.name.trim().firstOrNull()?.uppercaseChar()
            if (letter == "#") {
                first == null || first !in 'A'..'Z'
            } else {
                first?.toString() == letter.uppercase()
            }
        }
        val paged = filtered.drop(request.offset).take(request.limit)
        return paged.map { playlist ->
            browsableMediaItem(
                "${MusicService.PLAYLIST}/${playlist.id}",
                playlist.playlist.name,
                context.resources.getQuantityString(R.plurals.n_song, playlist.songCount, playlist.songCount),
                playlist.thumbnails.firstOrNull()?.toUri(),
                MediaMetadata.MEDIA_TYPE_PLAYLIST,
            )
        }
    }

    private suspend fun loadPlaylistChildren(
        parentId: String,
        request: AndroidAutoPageRequest,
    ): List<MediaItem> {
        val playlistId = parentId.removePrefix("${MusicService.PLAYLIST}/")
        val includeShuffle = request.offset == 0 && request.limit > 0
        val songRequest = request.afterLeadingItems(1)
        val songs = when {
            songRequest.limit == 0 -> emptyList()
            playlistId == PlaylistEntity.LIKED_PLAYLIST_ID ->
                database.likedSongsByCreateDateDesc(songRequest.limit, songRequest.offset)

            playlistId == PlaylistEntity.DOWNLOADED_PLAYLIST_ID -> {
                val downloads = downloadUtil.downloads.value
                val completedSongIds = downloads.entries
                    .asSequence()
                    .filter { it.value.state == Download.STATE_COMPLETED }
                    .sortedBy { it.value.updateTimeMs }
                    .map { it.key }
                    .toList()
                val existingSongIds = completedSongIds
                    .chunked(MAX_ANDROID_AUTO_PAGE_SIZE)
                    .flatMapTo(mutableSetOf()) { database.existingSongIds(it) }
                val songIds = completedSongIds.asSequence()
                    .filter(existingSongIds::contains)
                    .drop(songRequest.offset)
                    .take(songRequest.limit)
                    .toList()
                val songsById = database.getSongsByIds(songIds).associateBy { it.id }
                songIds.mapNotNull(songsById::get)
            }

            else ->
                database.playlistSongs(playlistId, songRequest.limit, songRequest.offset)
                    .map { it.song }
        }

        return buildList {
            if (includeShuffle) {
                add(
                    MediaItem.Builder()
                        .setMediaId("$parentId/${MusicService.SHUFFLE_ACTION}")
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(context.getString(R.string.shuffle))
                                .setArtworkUri(drawableUri(R.drawable.shuffle))
                                .setIsPlayable(true)
                                .setIsBrowsable(false)
                                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                                .build()
                        ).build()
                )
            }
            addAll(songs.map { it.toMediaItem(parentId) })
        }
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> =
        scope.future(Dispatchers.IO) {
            try {
                database.song(mediaId).first()?.toMediaItem()?.let {
                    LibraryResult.ofItem(it, null)
                } ?: LibraryResult.ofError(SessionError.ERROR_UNKNOWN)
            } catch (e: Exception) {
                reportException(e)
                LibraryResult.ofError(SessionError.ERROR_UNKNOWN)
            }
        }

    private suspend fun performSearch(query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        val cached = searchCache[trimmed.lowercase()]
        if (cached != null && (now - cached.first) < 30_000L) {
            return cached.second
        }

        val searchResults = mutableListOf<Song>()
        val limit = context.dataStore.get(AndroidAutoSearchLocalLimitKey, 75)

        val allLocalSongs = database.searchSongsExtended(trimmed, limit).first()
        searchResults.addAll(allLocalSongs)

        try {
            var rawItems = YouTube.search(trimmed, YouTube.SearchFilter.FILTER_SONG)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                .orEmpty()

            // Fallback: If strict song filter returned nothing (e.g. artist voice search or unclassified release), try video/general filter
            if (rawItems.isEmpty()) {
                rawItems = YouTube.search(trimmed, YouTube.SearchFilter.FILTER_VIDEO)
                    .getOrNull()
                    ?.items
                    ?.filterIsInstance<SongItem>()
                    .orEmpty()
            }

            val onlineResults = rawItems
                .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                .filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false))
                .filter { onlineSong ->
                    !allLocalSongs.any { localSong ->
                        localSong.id == onlineSong.id ||
                        (localSong.song.title.equals(onlineSong.title, ignoreCase = true) &&
                         localSong.artists.any { artist ->
                             onlineSong.artists.any {
                                 it.name.equals(artist.name, ignoreCase = true)
                             }
                         })
                    }
                }

            database.withTransaction {
                onlineResults.forEach { songItem ->
                    try {
                        insert(songItem.toMediaMetadata())
                    } catch (e: Exception) {
                    }
                }
            }
            onlineResults.forEach { songItem ->
                try {
                    database.song(songItem.id).first()?.let { newSong ->
                        searchResults.add(newSong)
                    }
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
            reportException(e)
        }

        val resultList = searchResults.toList()
        if (searchCache.size > 50) {
            val cutoff = now - 60_000L
            searchCache.entries.removeIf { it.value.first < cutoff }
        }
        searchCache[trimmed.lowercase()] = Pair(now, resultList)
        return resultList
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<Void>> {
        scope.launch(Dispatchers.IO) {
            performSearch(query)
        }
        session.notifySearchResultChanged(browser, query, 1, params)
        return Futures.immediateFuture(LibraryResult.ofVoid())
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        return scope.future(Dispatchers.IO) {
            if (query.isEmpty()) {
                return@future LibraryResult.ofItemList(emptyList(), params)
            }

            try {
                val songs = performSearch(query)
                val searchResults = songs.map { song ->
                    song.toMediaItem(
                        path = "${MusicService.SEARCH}/$query",
                        isPlayable = true,
                        isBrowsable = false,
                    )
                }
                LibraryResult.ofItemList(searchResults, params)
            } catch (e: Exception) {
                reportException(e)
                LibraryResult.ofItemList(emptyList(), params)
            }
        }
    }

    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> =
        scope.future(Dispatchers.IO) {
            val defaultResult = MediaItemsWithStartPosition(emptyList(), startIndex, startPositionMs)
            val firstItem = mediaItems.firstOrNull()
            val requestMetadata = firstItem?.requestMetadata
            val extras = requestMetadata?.extras
            val mediaUri = requestMetadata?.mediaUri

            // Extract and synthesize voice query from various intent extras used by Gemini & Google Assistant
            val rawTitle = extras?.getString("android.intent.extra.title")?.takeIf { it.isNotBlank() }
            val rawArtist = extras?.getString("android.intent.extra.artist")?.takeIf { it.isNotBlank() }
            val rawAlbum = extras?.getString("android.intent.extra.album")?.takeIf { it.isNotBlank() }

            val synthesizedFromExtras = when {
                !rawTitle.isNullOrBlank() && !rawArtist.isNullOrBlank() -> "$rawTitle $rawArtist"
                !rawTitle.isNullOrBlank() -> rawTitle
                !rawArtist.isNullOrBlank() -> rawArtist
                !rawAlbum.isNullOrBlank() -> rawAlbum
                else -> null
            }

            val extractedQuery = requestMetadata?.searchQuery?.takeIf { it.isNotBlank() }
                ?: synthesizedFromExtras
                ?: extras?.getString("query")?.takeIf { it.isNotBlank() }
                ?: mediaUri?.getQueryParameter("query")?.takeIf { it.isNotBlank() }
                ?: mediaUri?.getQueryParameter("q")?.takeIf { it.isNotBlank() }

            val voiceQuery = extractedQuery?.let { VoiceSearchMatcher.cleanVoiceQuery(it) }?.takeIf { it.isNotBlank() }

            val rawMediaId = firstItem?.mediaId
            val path: List<String>? = if (!voiceQuery.isNullOrBlank()) {
                listOf(MusicService.SEARCH, voiceQuery, "")
            } else if (!rawMediaId.isNullOrBlank()) {
                rawMediaId.split("/")
            } else {
                null
            }

            if (path == null || path.isEmpty() || path.firstOrNull() == MusicService.ROOT || path.firstOrNull().isNullOrBlank()) {
                // Generic "Play music" command from Gemini/Assistant or Android Auto autoplay
                val likedSongs = database.likedSongs(SongSortType.CREATE_DATE, descending = true).first()
                if (likedSongs.isNotEmpty()) {
                    return@future MediaItemsWithStartPosition(
                        likedSongs.map { it.toMediaItem() },
                        0,
                        C.TIME_UNSET
                    )
                }
                val allSongs = database.songsByCreateDateAsc().first()
                if (allSongs.isNotEmpty()) {
                    return@future MediaItemsWithStartPosition(
                        allSongs.map { it.toMediaItem() },
                        0,
                        C.TIME_UNSET
                    )
                }
                return@future defaultResult
            }

            when (path.firstOrNull()) {
                MusicService.SONG -> {
                    val songId = path.getOrNull(1) ?: return@future defaultResult
                    val allSongs = database.songsByCreateDateAsc().first()
                    MediaItemsWithStartPosition(
                        allSongs.map { it.toMediaItem() },
                        allSongs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
                        startPositionMs
                    )
                }

                MusicService.ARTIST -> {
                    val songId = path.getOrNull(2) ?: return@future defaultResult
                    val artistId = path.getOrNull(1) ?: return@future defaultResult
                    val songs = database.artistSongsByCreateDateAsc(artistId).first()
                    MediaItemsWithStartPosition(
                        songs.map { it.toMediaItem() },
                        songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
                        startPositionMs
                    )
                }

                MusicService.ALBUM -> {
                    val songId = path.getOrNull(2) ?: return@future defaultResult
                    val albumId = path.getOrNull(1) ?: return@future defaultResult
                    val albumWithSongs = database.albumWithSongs(albumId).first() ?: return@future defaultResult
                    MediaItemsWithStartPosition(
                        albumWithSongs.songs.map { it.toMediaItem() },
                        albumWithSongs.songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
                        startPositionMs
                    )
                }

                MusicService.PLAYLIST -> {
                    val songId = path.getOrNull(2) ?: return@future defaultResult
                    val playlistId = path.getOrNull(1) ?: return@future defaultResult
                    val songs = when (playlistId) {
                        PlaylistEntity.LIKED_PLAYLIST_ID -> database.likedSongs(SongSortType.CREATE_DATE, descending = true)
                        PlaylistEntity.DOWNLOADED_PLAYLIST_ID -> {
                            val downloads = downloadUtil.downloads.value
                            database
                                .allSongs()
                                .flowOn(Dispatchers.IO)
                                .map { songs ->
                                    songs.filter {
                                        downloads[it.id]?.state == Download.STATE_COMPLETED
                                    }
                                }.map { songs ->
                                    songs
                                        .map { it to downloads[it.id] }
                                        .sortedBy { it.second?.updateTimeMs ?: 0L }
                                        .map { it.first }
                                }
                        }
                        else -> database.playlistSongs(playlistId).map { list ->
                            list.map { it.song }
                        }
                    }.first()

                    // Check if this is a shuffle action
                    if (songId == MusicService.SHUFFLE_ACTION) {
                        MediaItemsWithStartPosition(
                            songs.shuffled().map { it.toMediaItem() },
                            0,
                            C.TIME_UNSET
                        )
                    } else {
                        MediaItemsWithStartPosition(
                            songs.map { it.toMediaItem() },
                            songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
                            startPositionMs
                        )
                    }
                }

                MusicService.YOUTUBE_PLAYLIST -> {
                    val songId = path.getOrNull(2) ?: return@future defaultResult
                    val playlistId = path.getOrNull(1) ?: return@future defaultResult

                    val songs = try {
                        YouTube.playlist(playlistId).getOrNull()?.songs?.map {
                            it.toMediaItem()
                        } ?: emptyList()
                    } catch (e: Exception) {
                        reportException(e)
                        return@future defaultResult
                    }

                    // Check if this is a shuffle action
                    if (songId == MusicService.SHUFFLE_ACTION) {
                        MediaItemsWithStartPosition(
                            songs.shuffled(),
                            0,
                            C.TIME_UNSET
                        )
                    } else {
                        MediaItemsWithStartPosition(
                            songs,
                            songs.indexOfFirst { it.mediaId.endsWith(songId) }.takeIf { it != -1 } ?: 0,
                            C.TIME_UNSET
                        )
                    }
                }

                MusicService.SEARCH -> {
                    val songId = path.getOrNull(2) ?: return@future defaultResult
                    val searchQuery = path.getOrNull(1) ?: return@future defaultResult

                    val isVoiceSearch = songId.isBlank() && searchQuery.isNotBlank()

                    if (isVoiceSearch) {
                        //Search if the voiceQuery is about a local playlist and play only the songs in that playlist
                        val localPlaylists = database.searchPlaylists(searchQuery).first()
                        val exactLocalPlaylist = localPlaylists.firstOrNull {
                            it.playlist.name.equals(searchQuery, ignoreCase = true)
                        }
                        if (exactLocalPlaylist != null) {
                            val playlistSongs = database.playlistSongs(exactLocalPlaylist.playlist.id).first()
                            if (playlistSongs.isNotEmpty()) {
                                return@future MediaItemsWithStartPosition(
                                    playlistSongs.map { it.song.toMediaItem() },
                                    0,
                                    C.TIME_UNSET
                                )
                            }
                        }
                    }

                    val searchResults = performSearch(searchQuery).toMutableList()
                    if (!isVoiceSearch && songId.isNotBlank() && searchResults.indexOfFirst { it.id == songId } == -1) {
                        database.song(songId).first()?.let { searchResults.add(it) }
                    }

                    if (searchResults.isEmpty()) {
                        return@future defaultResult
                    }

                    val selectedSong =
                        if (isVoiceSearch) {    //Check if the voiceQuery is about a specific song
                            val snapshot: List<Song> =
                                synchronized(searchResults) { searchResults.toList() }
                            VoiceSearchMatcher.findBest(searchQuery, snapshot) ?: searchResults.firstOrNull()
                        } else {
                            searchResults.firstOrNull { it.id == songId } ?: searchResults.firstOrNull()
                        }

                    val items = listOf(selectedSong?.toMediaItem() ?: return@future defaultResult)
                    val autoRadioEnabled = context.dataStore.get(AutoRadioQueueKey, true)

                    if (isVoiceSearch && autoRadioEnabled) {
                        // For Android Auto voice queries: return playback immediately to prevent head unit 3-second watchdog timeouts,
                        // and expand the radio queue asynchronously in the background.
                        val songMetadata = selectedSong.toMediaMetadata()
                        scope.launch(Dispatchers.IO) {
                            try {
                                val radioQueue = YouTubeQueue.radio(songMetadata)
                                val radioStatus = radioQueue
                                    .getInitialStatus()
                                    .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                                    .filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false))

                                if (radioStatus.items.isNotEmpty()) {
                                    val radioItemsWithoutCurrent = radioStatus.items.filter { it.mediaId != selectedSong.id }
                                    withContext(Dispatchers.Main) {
                                        service.adoptQueue(radioQueue, radioStatus.title, radioStatus.items.size)

                                        // The player may not have transitioned to the selected song yet because
                                        // onSetMediaItems returns before ExoPlayer prepares. Retry for up to 3 s.
                                        var retries = 0
                                        val maxRetries = 6
                                        while (retries < maxRetries) {
                                            val currentId = service.player.currentMediaItem?.mediaId
                                            if (currentId == selectedSong.id) {
                                                if (radioItemsWithoutCurrent.isNotEmpty()) {
                                                    val currentIndex = service.player.currentMediaItemIndex
                                                    service.player.addMediaItems(currentIndex + 1, radioItemsWithoutCurrent)
                                                    Timber.tag("MediaLibrarySessionCallback")
                                                        .d("Voice radio expansion succeeded for ${selectedSong.id} after $retries retries")
                                                }
                                                break
                                            }
                                            retries++
                                            if (retries >= maxRetries) {
                                                // Player never landed on the song (e.g. user skipped quickly) — still add items
                                                if (radioItemsWithoutCurrent.isNotEmpty() && service.player.mediaItemCount > 0) {
                                                    val currentIndex = service.player.currentMediaItemIndex
                                                    service.player.addMediaItems(currentIndex + 1, radioItemsWithoutCurrent)
                                                    Timber.tag("MediaLibrarySessionCallback")
                                                        .d("Voice radio expansion added without song match for ${selectedSong.id}")
                                                }
                                                break
                                            }
                                            // Brief pause then re-check on Main
                                            withContext(Dispatchers.IO) { delay(500L) }
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                reportException(e)
                            }
                        }

                        withContext(Dispatchers.Main) {
                            service.adoptQueue(
                                ListQueue(
                                    title = selectedSong.song.title,
                                    items = items,
                                ),
                                title = selectedSong.song.title,
                            )
                        }

                        return@future MediaItemsWithStartPosition(
                            items,
                            0,
                            C.TIME_UNSET,
                        )
                    }

                    if (autoRadioEnabled) {
                        val radioQueue = YouTubeQueue.radio(selectedSong?.toMediaMetadata() ?: return@future defaultResult)
                        val radioStatus = runCatching {
                            withContext(Dispatchers.IO) {
                                radioQueue
                                    .getInitialStatus()
                                    .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                                    .filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false))
                            }
                        }.getOrNull()

                        if (radioStatus != null && radioStatus.items.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                service.adoptQueue(radioQueue, radioStatus.title, radioStatus.items.size) //Used to make the radio queue load more songs when near the end
                            }
                            return@future MediaItemsWithStartPosition(
                                radioStatus.items,
                                radioStatus.items.indexOfFirst { it.mediaId == selectedSong.id }.coerceAtLeast(0),
                                C.TIME_UNSET,
                            )
                        }
                    }

                    withContext(Dispatchers.Main) {
                        service.adoptQueue(
                            ListQueue(
                                title = selectedSong.song.title,
                                items = items,
                            ),
                            title = selectedSong.song.title,
                        )
                    }
                    MediaItemsWithStartPosition(
                        items,
                        0,
                        C.TIME_UNSET
                    )
                }

                else -> defaultResult
            }
        }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> =
        scope.future(Dispatchers.IO) {
            val resolvedList = mutableListOf<MediaItem>()
            for (item in mediaItems) {
                val mediaId = item.mediaId
                if (mediaId.startsWith(MusicService.SONG)) {
                    val songId = mediaId.removePrefix("${MusicService.SONG}/")
                    database.song(songId).first()?.toMediaItem()?.let { resolvedList.add(it) }
                        ?: resolvedList.add(item)
                } else if (mediaId.isNotBlank()) {
                    database.song(mediaId).first()?.toMediaItem()?.let { resolvedList.add(it) }
                        ?: resolvedList.add(item)
                } else {
                    resolvedList.add(item)
                }
            }
            resolvedList
        }

    private fun drawableUri(
        @DrawableRes id: Int,
    ) = Uri
        .Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(context.resources.getResourcePackageName(id))
        .appendPath(context.resources.getResourceTypeName(id))
        .appendPath(context.resources.getResourceEntryName(id))
        .build()

    private fun browsableMediaItem(
        id: String,
        title: String,
        subtitle: String?,
        iconUri: Uri?,
        mediaType: Int = MediaMetadata.MEDIA_TYPE_MUSIC,
    ) = MediaItem
        .Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setArtist(subtitle)
                .setArtworkUri(iconUri)
                .setIsPlayable(false)
                .setIsBrowsable(true)
                .setMediaType(mediaType)
                .build(),
        ).build()

    private fun Song.toMediaItem(path: String, isPlayable: Boolean = true, isBrowsable: Boolean = false): MediaItem {
        return MediaItem
            .Builder()
            .setMediaId("$path/$id")
            .setMediaMetadata(
                 MediaMetadata
                     .Builder()
                     .setTitle(song.title)
                     .setSubtitle(artists.joinToArtistString(getArtistSeparator(context)) {
                         ArtistNameAliases.resolve(it.id, it.name)
                     })
                     .setArtist(artists.joinToArtistString(getArtistSeparator(context)) {
                         ArtistNameAliases.resolve(it.id, it.name)
                     })
                     .setArtworkUri(song.thumbnailUrl?.toUri())
                    .setIsPlayable(isPlayable)
                    .setIsBrowsable(isBrowsable)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build(),
            ).build()
    }
}

internal fun isBrowsableMediaId(mediaId: String): Boolean =
    mediaId == MusicService.ROOT ||
        mediaId == MusicService.SONG ||
        mediaId == MusicService.ARTIST ||
        mediaId == MusicService.ALBUM ||
        mediaId == MusicService.PLAYLIST ||
        mediaId == MusicService.YOUTUBE_PLAYLIST ||
        mediaId.startsWith("${MusicService.ARTIST}/") ||
        mediaId.startsWith("${MusicService.ALBUM}/") ||
        mediaId.startsWith("${MusicService.PLAYLIST}/") ||
        mediaId.startsWith("${MusicService.YOUTUBE_PLAYLIST}/")

internal fun <T> List<T>.paginate(
    page: Int,
    pageSize: Int,
): List<T> {
    val safePage = page.coerceAtLeast(0)
    val safePageSize = pageSize.coerceAtLeast(0)
    val fromIndex = (safePage.toLong() * safePageSize).coerceAtMost(size.toLong()).toInt()
    val toIndex = (fromIndex.toLong() + safePageSize).coerceAtMost(size.toLong()).toInt()
    return subList(fromIndex, toIndex)
}

internal const val MAX_ANDROID_AUTO_PAGE_SIZE = 500
private const val YOUTUBE_BROWSE_CACHE_TTL_MS = 5 * 60 * 1_000L

internal data class AndroidAutoPageRequest(
    val offset: Int,
    val limit: Int,
) {
    fun afterLeadingItems(count: Int): AndroidAutoPageRequest {
        val leadingItemsOnPage = (count - offset).coerceIn(0, limit)
        return AndroidAutoPageRequest(
            offset = (offset - count).coerceAtLeast(0),
            limit = limit - leadingItemsOnPage,
        )
    }
}

internal fun androidAutoPageRequest(
    page: Int,
    pageSize: Int,
): AndroidAutoPageRequest {
    val safePage = page.coerceAtLeast(0)
    val safePageSize = pageSize.coerceAtLeast(0)
    val effectivePageSize = safePageSize.coerceAtMost(MAX_ANDROID_AUTO_PAGE_SIZE)
    return AndroidAutoPageRequest(
        offset = (safePage.toLong() * effectivePageSize).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        limit = effectivePageSize,
    )
}
