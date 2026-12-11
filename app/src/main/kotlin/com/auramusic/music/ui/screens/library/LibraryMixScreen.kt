/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalPlayerAwareWindowInsets
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.constants.CONTENT_TYPE_HEADER
import com.auramusic.music.constants.LibraryViewType
import com.auramusic.music.constants.MixSortDescendingKey
import com.auramusic.music.constants.MixSortType
import com.auramusic.music.constants.MixSortTypeKey
import com.auramusic.music.constants.SongSortType
import com.auramusic.music.constants.YtmSyncKey
import com.auramusic.music.db.entities.Album
import com.auramusic.music.db.entities.Artist
import com.auramusic.music.db.entities.Playlist
import com.auramusic.music.extensions.matchesNormalizedQuery
import com.auramusic.music.extensions.normalizeForSearch
import com.auramusic.music.extensions.reversed
import com.auramusic.music.extensions.toMediaItem
import com.auramusic.music.playback.queues.ListQueue
import com.auramusic.music.playback.queues.LocalAlbumRadio
import com.auramusic.music.ui.component.CreatePlaylistDialog
import com.auramusic.music.ui.component.LibrarySearchEmptyPlaceholder
import com.auramusic.music.ui.component.LibrarySearchHeader
import com.auramusic.music.ui.component.LocalMenuState
import com.auramusic.music.ui.component.SortHeader
import com.auramusic.music.ui.component.tiles.BentoHubTile
import com.auramusic.music.ui.component.tiles.BentoSectionHeader
import com.auramusic.music.ui.component.tiles.GridGap
import com.auramusic.music.ui.component.tiles.MediaGridTile
import com.auramusic.music.ui.menu.AlbumMenu
import com.auramusic.music.ui.menu.ArtistMenu
import com.auramusic.music.ui.menu.PlaylistMenu
import com.auramusic.music.ui.theme.LocalNothingTheme
import com.auramusic.music.utils.rememberEnumPreference
import com.auramusic.music.utils.rememberPreference
import com.auramusic.music.viewmodels.LibraryMixViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryMixScreen(
    navController: NavController,
    filterContent: @Composable () -> Unit,
    viewType: LibraryViewType,
    onViewTypeChange: (LibraryViewType) -> Unit,
    onOpenPodcasts: () -> Unit = {},
    viewModel: LibraryMixViewModel = hiltViewModel(),
) {
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    val (sortType, onSortTypeChange) = rememberEnumPreference(MixSortTypeKey, MixSortType.CREATE_DATE)
    val (sortDescending, onSortDescendingChange) = rememberPreference(MixSortDescendingKey, true)
    val (ytmSync) = rememberPreference(YtmSyncKey, true)

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val debouncedSearchQuery by viewModel.debouncedSearchQuery.collectAsStateWithLifecycle()
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onPlaylistCreated = { playlistId ->
                showCreatePlaylistDialog = false
                navController.navigate("local_playlist/$playlistId")
            },
        )
    }

    // Live counts for the 2x3 Bento Hub observed cleanly from existing DAO queries
    val topSize by viewModel.topValue.collectAsStateWithLifecycle(initialValue = "50")
    val likedCount by remember(database) { database.likedSongsCount() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val downloadedCount by remember(database) {
        database.downloadedSongs(SongSortType.CREATE_DATE, true).map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val cachedCount by remember(database) {
        database.cachePlaylistSongs().map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val localAudioCount by remember(database) {
        database.uploadedSongs(SongSortType.CREATE_DATE, true).map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val podcastsCount by remember(database) {
        database.savedPodcastEpisodes(SongSortType.CREATE_DATE, true).map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)

    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()

    val normalizedQuery = remember(isSearchActive, searchQuery, debouncedSearchQuery) {
        if (isSearchActive) searchQuery.normalizeForSearch() else debouncedSearchQuery.normalizeForSearch()
    }

    val locale = LocalLocale.current.platformLocale
    val collator = remember(locale) {
        Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
    }

    val filteredItems = remember(albums, artists, playlists, sortType, sortDescending, normalizedQuery, collator) {
        val combined = albums + artists + playlists
        val sorted = when (sortType) {
            MixSortType.CREATE_DATE -> combined.sortedBy { item ->
                when (item) {
                    is Album -> item.album.bookmarkedAt
                    is Artist -> item.artist.bookmarkedAt
                    is Playlist -> item.playlist.createdAt
                    else -> null
                }
            }
            MixSortType.NAME -> combined.sortedWith(
                compareBy(collator) { item ->
                    when (item) {
                        is Album -> item.album.title
                        is Artist -> item.artist.name
                        is Playlist -> item.playlist.name
                        else -> ""
                    }
                },
            )
            MixSortType.LAST_UPDATED -> combined.sortedBy { item ->
                when (item) {
                    is Album -> item.album.lastUpdateTime
                    is Artist -> item.artist.lastUpdateTime
                    is Playlist -> item.playlist.lastUpdateTime
                    else -> null
                }
            }
        }.reversed(sortDescending)

        if (normalizedQuery.isBlank()) {
            sorted
        } else {
            sorted.filter { item ->
                when (item) {
                    is Album -> matchesNormalizedQuery(normalizedQuery, item.album.title) ||
                        item.artists.any { matchesNormalizedQuery(normalizedQuery, it.name) }
                    is Artist -> matchesNormalizedQuery(normalizedQuery, item.artist.name)
                    is Playlist -> matchesNormalizedQuery(normalizedQuery, item.playlist.name)
                    else -> false
                }
            }
        }
    }

    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val pullRefreshState = rememberPullToRefreshState()
    val lazyGridState = rememberLazyGridState()
    val isNothing = LocalNothingTheme.current

    LaunchedEffect(Unit) {
        if (ytmSync) {
            withContext(Dispatchers.IO) {
                viewModel.syncAllLibrary()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullToRefresh(
                state = pullRefreshState,
                isRefreshing = isRefreshing,
                onRefresh = viewModel::refresh,
            ),
    ) {
        val insetsPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()
        LazyVerticalGrid(
            state = lazyGridState,
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                top = insetsPadding.calculateTopPadding() + 8.dp,
                bottom = insetsPadding.calculateBottomPadding() + 92.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            verticalArrangement = Arrangement.spacedBy(GridGap),
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_bento_grid"),
        ) {
            // Fresh-start 1-tap Import Backup banner (for migrating from legacy com.metrolist.music or restoring backups)
            val isFreshStart =
                likedCount == 0 &&
                    downloadedCount == 0 &&
                    cachedCount == 0 &&
                    localAudioCount == 0 &&
                    albums.isEmpty() &&
                    artists.isEmpty() &&
                    playlists.isEmpty()
            if (isFreshStart) {
                item(key = "library_fresh_import_backup", span = { GridItemSpan(maxLineSpan) }, contentType = CONTENT_TYPE_HEADER) {
                    BentoHubTile(
                        title = stringResource(R.string.import_backup_tile),
                        subtitle = stringResource(R.string.import_backup_subtitle),
                        iconRes = R.drawable.restore,
                        countBadge = stringResource(R.string.import_legacy_backup_badge),
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { navController.navigate("settings/backup_restore") },
                        testTag = "library_fresh_import_backup_tile",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 2x3 Bento Hub at top
            item(key = "library_bento_hub", span = { GridItemSpan(maxLineSpan) }, contentType = CONTENT_TYPE_HEADER) {
                Column(verticalArrangement = Arrangement.spacedBy(GridGap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GridGap),
                    ) {
                        BentoHubTile(
                            title = stringResource(R.string.liked),
                            iconRes = R.drawable.favorite,
                            countBadge = likedCount.toString(),
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = { navController.navigate("auto_playlist/liked") },
                            testTag = "library_hub_liked",
                            modifier = Modifier.weight(1f),
                        )
                        BentoHubTile(
                            title = stringResource(R.string.offline),
                            iconRes = R.drawable.offline,
                            countBadge = downloadedCount.toString(),
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            onClick = { navController.navigate("auto_playlist/downloaded") },
                            testTag = "library_hub_downloads",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GridGap),
                    ) {
                        BentoHubTile(
                            title = stringResource(R.string.top_played),
                            iconRes = R.drawable.trending_up,
                            countBadge = "Top $topSize",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onClick = { navController.navigate("top_playlist/$topSize") },
                            testTag = "library_hub_top_played",
                            modifier = Modifier.weight(1f),
                        )
                        BentoHubTile(
                            title = stringResource(R.string.cached_playlist),
                            iconRes = R.drawable.cached,
                            countBadge = cachedCount.toString(),
                            onClick = { navController.navigate("cache_playlist/cached") },
                            testTag = "library_hub_cached",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GridGap),
                    ) {
                        BentoHubTile(
                            title = stringResource(R.string.local_audio),
                            iconRes = R.drawable.upload,
                            countBadge = localAudioCount.toString(),
                            onClick = { navController.navigate("auto_playlist/uploaded") },
                            testTag = "library_hub_local_audio",
                            modifier = Modifier.weight(1f),
                        )
                        BentoHubTile(
                            title = stringResource(R.string.filter_podcasts),
                            iconRes = R.drawable.radio,
                            countBadge = podcastsCount.toString(),
                            onClick = onOpenPodcasts,
                            testTag = "library_hub_podcasts",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 1-tap Filter Chips (All, Playlists, Albums, Artists)
            item(key = "library_filter_chips", span = { GridItemSpan(maxLineSpan) }, contentType = CONTENT_TYPE_HEADER) {
                Box(modifier = Modifier.padding(top = 4.dp)) {
                    filterContent()
                }
            }

            // Search / Sort Header
            item(key = "library_sort_header", span = { GridItemSpan(maxLineSpan) }, contentType = CONTENT_TYPE_HEADER) {
                LibrarySearchHeader(
                    isSearchActive = isSearchActive,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onBack = {
                        isSearchActive = false
                        viewModel.updateSearchQuery("")
                    },
                    keyboardController = keyboardController,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SortHeader(
                        sortType = sortType,
                        sortDescending = sortDescending,
                        onSortTypeChange = onSortTypeChange,
                        onSortDescendingChange = onSortDescendingChange,
                        sortTypeText = { type ->
                            when (type) {
                                MixSortType.CREATE_DATE -> R.string.sort_by_create_date
                                MixSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                                MixSortType.NAME -> R.string.sort_by_name
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.IconButton(
                        onClick = { isSearchActive = true },
                        modifier = Modifier.testTag("library_search_toggle"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = stringResource(R.string.search),
                        )
                    }
                }
            }

            if (filteredItems.isEmpty() && normalizedQuery.isNotBlank()) {
                item(key = "library_empty_search", span = { GridItemSpan(maxLineSpan) }) {
                    LibrarySearchEmptyPlaceholder(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp))
                }
            } else {
                items(
                    items = filteredItems,
                    key = { item ->
                        when (item) {
                            is Album -> "album_${item.id}"
                            is Artist -> "artist_${item.id}"
                            is Playlist -> "playlist_${item.id}"
                            else -> item.hashCode().toString()
                        }
                    },
                ) { item ->
                    when (item) {
                        is Playlist -> {
                            val count = if (item.songCount == 0 && item.playlist.remoteSongCount != null) {
                                item.playlist.remoteSongCount
                            } else {
                                item.songCount
                            }
                            MediaGridTile(
                                title = item.playlist.name,
                                subtitle = pluralStringResource(R.plurals.n_song, count, count),
                                thumbnailUrl = item.thumbnails.firstOrNull(),
                                placeholderIconRes = R.drawable.queue_music,
                                badgeText = count.takeIf { it > 0 }?.toString(),
                                onClick = { navController.navigate("local_playlist/${item.id}") },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuState.show {
                                        PlaylistMenu(
                                            playlist = item,
                                            coroutineScope = coroutineScope,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                                onPlayClick = {
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val playlistSongs = database.playlistSongs(item.id).first()
                                        if (playlistSongs.isNotEmpty()) {
                                            withContext(Dispatchers.Main) {
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = item.playlist.name,
                                                        items = playlistSongs.map { it.song.toMediaItem() },
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                },
                                testTag = "library_playlist_${item.id}",
                            )
                        }

                        is Album -> {
                            MediaGridTile(
                                title = item.album.title,
                                subtitle = item.artists.joinToString { it.name }.ifBlank {
                                    item.album.year?.toString()
                                },
                                thumbnailUrl = item.album.thumbnailUrl,
                                placeholderIconRes = R.drawable.album,
                                isActive = item.id == mediaMetadata?.album?.id,
                                isPlaying = isPlaying,
                                onClick = { navController.navigate("album/${item.id}") },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuState.show {
                                        AlbumMenu(
                                            originalAlbum = item,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                                onPlayClick = {
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val albumWithSongs = database.albumWithSongs(item.id).first()
                                        albumWithSongs?.let {
                                            withContext(Dispatchers.Main) {
                                                playerConnection.playQueue(LocalAlbumRadio(it))
                                            }
                                        }
                                    }
                                },
                                testTag = "library_album_${item.id}",
                            )
                        }

                        is Artist -> {
                            MediaGridTile(
                                title = item.artist.name,
                                subtitle = pluralStringResource(R.plurals.n_song, item.songCount, item.songCount),
                                thumbnailUrl = item.artist.thumbnailUrl,
                                placeholderIconRes = R.drawable.artist,
                                isCircularArtwork = true,
                                onClick = { navController.navigate("artist/${item.id}") },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuState.show {
                                        ArtistMenu(
                                            originalArtist = item,
                                            coroutineScope = coroutineScope,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                                testTag = "library_artist_${item.id}",
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }

        Indicator(
            isRefreshing = isRefreshing,
            state = pullRefreshState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(LocalPlayerAwareWindowInsets.current.asPaddingValues()),
        )

        FloatingActionButton(
            onClick = { showCreatePlaylistDialog = true },
            shape = if (isNothing) CircleShape else FloatingActionButtonDefaults.shape,
            containerColor = if (isNothing) Color(0xFFD71921) else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (isNothing) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                )
                .padding(16.dp)
                .then(
                    if (isNothing) Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape) else Modifier,
                )
                .testTag("create_playlist_fab"),
        ) {
            Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = stringResource(R.string.create_playlist),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
