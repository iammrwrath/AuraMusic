/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import com.auramusic.music.LocalArtistNameAliases
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalListenTogetherManager
import com.auramusic.music.LocalNavController
import com.auramusic.music.LocalPlayerAwareWindowInsets
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.constants.AutoRadioQueueKey
import com.auramusic.music.constants.FilterAiTracksKey
import com.auramusic.music.constants.HideVideoSongsKey
import com.auramusic.music.constants.InnerTubeCookieKey
import com.auramusic.music.constants.ShuffleFewerRepeatsKey
import com.auramusic.music.constants.SongSortType
import com.auramusic.music.db.entities.Album
import com.auramusic.music.db.entities.Song
import com.auramusic.music.extensions.toMediaItem
import com.auramusic.music.models.toMediaMetadata
import com.auramusic.music.playback.queues.ListQueue
import com.auramusic.music.playback.queues.LocalAlbumRadio
import com.auramusic.music.playback.queues.YouTubeAlbumRadio
import com.auramusic.music.playback.queues.YouTubeQueue
import com.auramusic.music.ui.component.LocalMenuState
import com.auramusic.music.ui.component.tiles.AiPlaylistGeneratorSheet
import com.auramusic.music.ui.component.tiles.BentoHubTile
import com.auramusic.music.ui.component.tiles.BentoSectionHeader
import com.auramusic.music.ui.component.tiles.GridGap
import com.auramusic.music.ui.component.tiles.MediaGridTile
import com.auramusic.music.ui.component.tiles.QuickActionTile
import com.auramusic.music.ui.menu.YouTubeAlbumMenu
import com.auramusic.music.ui.menu.YouTubeArtistMenu
import com.auramusic.music.ui.menu.YouTubePlaylistMenu
import com.auramusic.music.ui.menu.YouTubeSongMenu
import com.auramusic.music.utils.ArtistNameAliases
import com.auramusic.music.utils.rememberPreference
import com.auramusic.music.viewmodels.HomeViewModel
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.utils.parseCookieString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class HomeQuickPlayTab {
    FOR_YOU,
    RELEASES,
    PICKS,
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    snackbarHostState: SnackbarHostState,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val haptic = LocalHapticFeedback.current
    val artistNameAliases = LocalArtistNameAliases.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val isListenTogetherActive = listenTogetherManager?.isInRoom == true
    val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false

    val isPlayingState = playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val isPlaying by isPlayingState
    val mediaMetadataState = playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val mediaMetadata by mediaMetadataState

    val quickPicks by viewModel.quickPicks.collectAsStateWithLifecycle()
    val pinnedSpeedDialItems by viewModel.pinnedSpeedDialItems.collectAsStateWithLifecycle()
    val speedDialItems by viewModel.speedDialItems.collectAsStateWithLifecycle()
    val explorePage by viewModel.explorePage.collectAsStateWithLifecycle()
    val homePage by viewModel.homePage.collectAsStateWithLifecycle()
    val allLocalItems by viewModel.allLocalItems.collectAsStateWithLifecycle()
    val allYtItems by viewModel.allYtItems.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val homeLoadError by viewModel.homeLoadError.collectAsStateWithLifecycle()
    val accountName by viewModel.accountName.collectAsStateWithLifecycle()
    val wrappedState by viewModel.wrappedManager.state.collectAsStateWithLifecycle()

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val autoRadioQueue by rememberPreference(AutoRadioQueueKey, defaultValue = true)
    var filterAiTracks by rememberPreference(FilterAiTracksKey, defaultValue = false)
    var hideVideoSongs by rememberPreference(HideVideoSongsKey, defaultValue = false)
    var shuffleFewerRepeats by rememberPreference(ShuffleFewerRepeatsKey, defaultValue = false)
    val pureMusicEnabled = filterAiTracks && hideVideoSongs
    val isLoggedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }

    // Live DB counters for instant 1-tap Bento badges
    val likedCount by remember(database) { database.likedSongsCount() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val downloadedCount by remember(database) {
        database.downloadedSongs(SongSortType.CREATE_DATE, true).map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)

    val newReleases = remember(explorePage) {
        explorePage?.newReleaseAlbums.orEmpty().distinctBy { it.id }
    }
    val moodCount = explorePage?.moodAndGenres?.size ?: 0

    var showAiPlaylistSheet by rememberSaveable { mutableStateOf(false) }
    var activePlayTab by rememberSaveable { mutableStateOf(HomeQuickPlayTab.FOR_YOU) }

    val gridState = rememberLazyGridState()
    val pullRefreshState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop = backStackEntry?.savedStateHandle
        ?.getStateFlow("scrollToTop", false)
        ?.collectAsStateWithLifecycle()

    val wrappedDismissed by backStackEntry?.savedStateHandle
        ?.getStateFlow("wrapped_seen", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    val foundInSettings = stringResource(R.string.found_in_settings_content)

    LaunchedEffect(Unit) { viewModel.loadHomeData() }

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            gridState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    LaunchedEffect(wrappedDismissed) {
        if (wrappedDismissed) {
            viewModel.markWrappedAsSeen()
            scope.launch { snackbarHostState.showSnackbar(foundInSettings) }
            backStackEntry?.savedStateHandle?.set("wrapped_seen", false)
        }
    }

    if (showAiPlaylistSheet && playerConnection != null) {
        AiPlaylistGeneratorSheet(
            playerConnection = playerConnection,
            onOpenAiSettings = { navController.navigate("settings/ai") },
            onDismiss = { showAiPlaylistSheet = false },
        )
    }

    fun launchYtItem(item: YTItem, playDirectly: Boolean) {
        if (isListenTogetherGuest && playDirectly) return
        when (item) {
            is SongItem -> {
                if (!isListenTogetherGuest && playerConnection != null) {
                    if (item.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                    } else {
                        playerConnection.playQueue(
                            if (autoRadioQueue) {
                                YouTubeQueue(
                                    item.endpoint ?: WatchEndpoint(videoId = item.id),
                                    item.toMediaMetadata(),
                                )
                            } else {
                                ListQueue(
                                    title = item.title,
                                    items = listOf(item.toMediaItem()),
                                )
                            },
                        )
                    }
                }
            }

            is AlbumItem -> {
                if (playDirectly && !isListenTogetherGuest && playerConnection != null) {
                    playerConnection.playQueue(YouTubeAlbumRadio(item.playlistId))
                } else {
                    navController.navigate("album/${item.browseId}")
                }
            }

            is PlaylistItem -> {
                if (playDirectly && !isListenTogetherGuest && item.playEndpoint != null && playerConnection != null) {
                    playerConnection.playQueue(YouTubeQueue(item.playEndpoint!!))
                } else {
                    navController.navigate("online_playlist/${item.id}")
                }
            }

            is ArtistItem -> {
                if (playDirectly && !isListenTogetherGuest && item.radioEndpoint != null && playerConnection != null) {
                    playerConnection.playQueue(YouTubeQueue(item.radioEndpoint!!))
                } else {
                    navController.navigate("artist/${item.id}")
                }
            }

            is PodcastItem -> {
                if (playDirectly && !isListenTogetherGuest && item.playEndpoint != null && playerConnection != null) {
                    playerConnection.playQueue(YouTubeQueue(item.playEndpoint!!))
                } else {
                    navController.navigate("online_podcast/${item.id}")
                }
            }

            is EpisodeItem -> {
                if (!isListenTogetherGuest && playerConnection != null) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = item.title,
                            items = listOf(item.toMediaMetadata().toMediaItem()),
                        ),
                    )
                }
            }
        }
    }

    fun showYtItemMenu(item: YTItem) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            when (item) {
                is SongItem -> YouTubeSongMenu(song = item, onDismiss = menuState::dismiss)
                is AlbumItem -> YouTubeAlbumMenu(albumItem = item, onDismiss = menuState::dismiss)
                is PlaylistItem -> YouTubePlaylistMenu(playlist = item, coroutineScope = scope, onDismiss = menuState::dismiss)
                is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                else -> menuState.dismiss()
            }
        }
    }

    fun shuffleQuickStart() {
        if (isListenTogetherGuest || playerConnection == null) return
        scope.launch {
            val localCandidates = allLocalItems.filter { it is Song || it is Album }
            val ytCandidates = (speedDialItems + allYtItems + newReleases).distinctBy { it.id }
            when {
                localCandidates.isNotEmpty() -> {
                    when (val picked = localCandidates.random()) {
                        is Song -> playerConnection.playQueue(YouTubeQueue.radio(picked.toMediaMetadata()))
                        is Album -> {
                            val albumWithSongs = withContext(Dispatchers.IO) {
                                database.albumWithSongs(picked.id).first()
                            }
                            albumWithSongs?.let { playerConnection.playQueue(LocalAlbumRadio(it)) }
                        }
                        else -> Unit
                    }
                }
                ytCandidates.isNotEmpty() -> launchYtItem(ytCandidates.random(), playDirectly = true)
                else -> navController.navigate("charts_screen")
            }
        }
    }

    // Single curated 1-tap play grid (max 8 items) — switches cleanly in place instead of stacking 10 sections
    val displayedGridItems: List<YTItem> = remember(activePlayTab, speedDialItems, newReleases, quickPicks, homePage) {
        when (activePlayTab) {
            HomeQuickPlayTab.FOR_YOU -> {
                speedDialItems.ifEmpty {
                    homePage?.sections.orEmpty().flatMap { it.items }
                }.distinctBy { it.id }.take(8)
            }
            HomeQuickPlayTab.RELEASES -> newReleases.take(8)
            HomeQuickPlayTab.PICKS -> {
                val localPicks = quickPicks.orEmpty().map { song ->
                    SongItem(
                        id = song.id,
                        title = song.title,
                        artists = song.artists.map { com.metrolist.innertube.models.Artist(name = it.name, id = it.id) },
                        thumbnail = song.thumbnailUrl.orEmpty(),
                    )
                }
                localPicks.ifEmpty {
                    homePage?.sections.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>()
                }.distinctBy { it.id }.take(8)
            }
        }
    }

    val insetsPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = viewModel::refresh,
        indicator = {
            Indicator(
                isRefreshing = isRefreshing,
                state = pullRefreshState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = insetsPadding.calculateTopPadding()),
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                top = insetsPadding.calculateTopPadding() + 8.dp,
                bottom = insetsPadding.calculateBottomPadding() + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            verticalArrangement = Arrangement.spacedBy(GridGap),
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_launchpad_grid"),
        ) {
            // 0. Contextual Command Center Strip (Time-of-Day + Pure Music + Fewer Repeats)
            item(key = "home_command_strip", span = { GridItemSpan(maxLineSpan) }) {
                val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
                val moodLabel = when (hour) {
                    in 5..11 -> "Morning Energy"
                    in 12..16 -> "Afternoon Focus"
                    in 17..21 -> "Evening Unwind"
                    else -> "Late Night Focus"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = moodLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = pureMusicEnabled,
                            onClick = {
                                val next = !pureMusicEnabled
                                filterAiTracks = next
                                hideVideoSongs = next
                            },
                            label = { Text("Pure Music", style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(50),
                        )
                        FilterChip(
                            selected = shuffleFewerRepeats,
                            onClick = {
                                shuffleFewerRepeats = !shuffleFewerRepeats
                                if (shuffleFewerRepeats) shuffleQuickStart()
                            },
                            label = { Text(stringResource(R.string.shuffle_fewer_repeats), style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }

            // 1. Instant 1-Tap Action Strip (4 compact quick actions)
            item(key = "home_quick_actions", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_quick_action_strip"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        label = stringResource(R.string.shuffle),
                        iconRes = R.drawable.shuffle,
                        isActive = true,
                        onClick = ::shuffleQuickStart,
                        testTag = "home_action_shuffle",
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        label = stringResource(R.string.identify_song),
                        iconRes = R.drawable.mic,
                        onClick = { navController.navigate("recognition") },
                        testTag = "home_action_recognize",
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        label = stringResource(R.string.history),
                        iconRes = R.drawable.history,
                        onClick = { navController.navigate("history") },
                        testTag = "home_action_history",
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        label = stringResource(R.string.equalizer),
                        iconRes = R.drawable.equalizer,
                        onClick = { navController.navigate("equalizer") },
                        testTag = "home_action_equalizer",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 1.5 Dedicated Quick Access (Pinned) section with pin badges
            if (pinnedSpeedDialItems.isNotEmpty()) {
                item(key = "home_pinned_header", span = { GridItemSpan(maxLineSpan) }) {
                    BentoSectionHeader(
                        title = stringResource(R.string.quick_access_pinned),
                        trailingBadge = pinnedSpeedDialItems.size.toString(),
                        modifier = Modifier.padding(horizontal = 0.dp),
                    )
                }

                items(
                    items = pinnedSpeedDialItems.take(8),
                    key = { "home_pinned_${it.id}" },
                ) { pinned ->
                    val ytItem = remember(pinned) { pinned.toYTItem() }
                    val isActive = when (ytItem) {
                        is SongItem -> ytItem.id == mediaMetadata?.id
                        is AlbumItem -> ytItem.id == mediaMetadata?.album?.id
                        else -> false
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        MediaGridTile(
                            title = ytItem.title,
                            subtitle = when (ytItem) {
                                is SongItem -> ytItem.artists.joinToString {
                                    artistNameAliases[it.id] ?: it.name
                                }
                                is AlbumItem -> ytItem.artists?.joinToString {
                                    artistNameAliases[it.id] ?: it.name
                                } ?: ytItem.year?.toString()
                                is PlaylistItem -> ytItem.author?.name
                                is ArtistItem -> stringResource(R.string.filter_artists)
                                else -> null
                            },
                            thumbnailUrl = ytItem.thumbnail,
                            placeholderIconRes = when (ytItem) {
                                is AlbumItem -> R.drawable.album
                                is PlaylistItem -> R.drawable.queue_music
                                is ArtistItem -> R.drawable.artist
                                else -> R.drawable.music_note
                            },
                            isActive = isActive,
                            isPlaying = isPlaying,
                            onClick = { launchYtItem(ytItem, playDirectly = ytItem is SongItem) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                launchYtItem(ytItem, playDirectly = false)
                            },
                            onPlayClick = { launchYtItem(ytItem, playDirectly = true) },
                            testTag = "home_pinned_tile_${ytItem.id}",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_push_pin),
                                    contentDescription = stringResource(R.string.quick_access_pinned),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Primary 2-Column 1-Tap Bento Launchpad
            item(key = "home_hub_header", span = { GridItemSpan(maxLineSpan) }) {
                BentoSectionHeader(
                    title = stringResource(R.string.home_hub_title),
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }

            item(key = "home_tile_liked") {
                BentoHubTile(
                    title = stringResource(R.string.liked_songs),
                    subtitle = stringResource(R.string.home_tile_liked_sub),
                    iconRes = R.drawable.favorite,
                    countBadge = likedCount.takeIf { it > 0 }?.toString(),
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { navController.navigate("auto_playlist/liked") },
                    testTag = "home_tile_liked",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_downloads") {
                BentoHubTile(
                    title = stringResource(R.string.offline),
                    subtitle = stringResource(R.string.home_tile_downloads_sub),
                    iconRes = R.drawable.offline,
                    countBadge = downloadedCount.takeIf { it > 0 }?.toString(),
                    onClick = { navController.navigate("auto_playlist/downloaded") },
                    testTag = "home_tile_downloads",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_top_played") {
                BentoHubTile(
                    title = stringResource(R.string.top_played),
                    subtitle = stringResource(R.string.home_tile_top_played_sub),
                    iconRes = R.drawable.trending_up,
                    countBadge = "Top 50",
                    onClick = { navController.navigate("top_playlist/50") },
                    testTag = "home_tile_top_played",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_new_releases") {
                BentoHubTile(
                    title = stringResource(R.string.new_release_albums),
                    subtitle = stringResource(R.string.home_tile_new_releases_sub),
                    iconRes = R.drawable.album,
                    countBadge = newReleases.size.takeIf { it > 0 }?.toString(),
                    onClick = { navController.navigate("new_release") },
                    testTag = "home_tile_new_releases",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_charts") {
                BentoHubTile(
                    title = stringResource(R.string.charts),
                    subtitle = stringResource(R.string.home_tile_charts_sub),
                    iconRes = R.drawable.explore_outlined,
                    onClick = { navController.navigate("charts_screen") },
                    testTag = "home_tile_charts",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_moods") {
                BentoHubTile(
                    title = stringResource(R.string.mood_and_genres),
                    subtitle = stringResource(R.string.home_tile_moods_sub),
                    iconRes = R.drawable.radio,
                    countBadge = moodCount.takeIf { it > 0 }?.toString(),
                    onClick = { navController.navigate("mood_and_genres") },
                    testTag = "home_tile_moods",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_ai_playlist") {
                com.auramusic.music.ui.component.tiles.AiPlaylistTile(
                    onClick = { showAiPlaylistSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_listen_together") {
                com.auramusic.music.ui.component.tiles.ListenTogetherTile(
                    isActive = isListenTogetherActive,
                    onClick = { navController.navigate("listen_together_from_topbar") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_stats") {
                com.auramusic.music.ui.component.tiles.WrappedStatsTile(
                    isWrappedReady = wrappedState.isDataReady,
                    onClick = {
                        if (wrappedState.isDataReady) {
                            navController.navigate("wrapped")
                        } else {
                            navController.navigate("stats")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "home_tile_account") {
                BentoHubTile(
                    title = if (isLoggedIn && accountName.isNotBlank()) accountName else stringResource(R.string.account),
                    subtitle = stringResource(
                        if (isLoggedIn) R.string.home_tile_account_sub else R.string.home_tile_signin_sub,
                    ),
                    iconRes = R.drawable.person,
                    countBadge = if (isLoggedIn) stringResource(R.string.status_connected) else null,
                    onClick = {
                        if (isLoggedIn) {
                            navController.navigate("account")
                        } else {
                            navController.navigate("login")
                        }
                    },
                    testTag = "home_tile_account",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 3. Single Compact 1-Tap Play Grid (tabbed in place — no stacked carousels)
            if (displayedGridItems.isNotEmpty() || speedDialItems.isNotEmpty() || newReleases.isNotEmpty() || isLoading || isRefreshing || homeLoadError) {
                item(key = "home_quick_play_header", span = { GridItemSpan(maxLineSpan) }) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        BentoSectionHeader(
                            title = stringResource(R.string.home_quick_play_title),
                            trailingBadge = displayedGridItems.size.takeIf { it > 0 }?.toString(),
                            modifier = Modifier.padding(horizontal = 0.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilterChip(
                                selected = activePlayTab == HomeQuickPlayTab.FOR_YOU,
                                onClick = { activePlayTab = HomeQuickPlayTab.FOR_YOU },
                                label = { Text(stringResource(R.string.home_filter_for_you)) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("home_tab_for_you"),
                            )
                            FilterChip(
                                selected = activePlayTab == HomeQuickPlayTab.RELEASES,
                                onClick = { activePlayTab = HomeQuickPlayTab.RELEASES },
                                label = { Text(stringResource(R.string.home_filter_releases)) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("home_tab_releases"),
                            )
                            FilterChip(
                                selected = activePlayTab == HomeQuickPlayTab.PICKS,
                                onClick = { activePlayTab = HomeQuickPlayTab.PICKS },
                                label = { Text(stringResource(R.string.home_filter_picks)) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("home_tab_picks"),
                            )
                        }
                    }
                }

                if (displayedGridItems.isNotEmpty()) {
                    items(
                        items = displayedGridItems,
                        key = { "home_quick_tile_${activePlayTab.name}_${it.id}" },
                    ) { item ->
                        val subtitle = when (item) {
                            is SongItem -> item.artists.joinToString { ArtistNameAliases.resolve(artistNameAliases, it.id, it.name) }
                            is AlbumItem -> item.artists?.joinToString { ArtistNameAliases.resolve(artistNameAliases, it.id, it.name) }
                                ?: item.year?.toString()
                            is PlaylistItem -> item.author?.name ?: item.songCountText
                            is ArtistItem -> stringResource(R.string.filter_artists)
                            is PodcastItem -> item.author?.name
                            is EpisodeItem -> item.author?.name
                        }
                        val isActive = when (item) {
                            is SongItem -> item.id == mediaMetadata?.id
                            is AlbumItem -> item.browseId == mediaMetadata?.album?.id
                            else -> false
                        }
                        MediaGridTile(
                            title = item.title,
                            subtitle = subtitle,
                            thumbnailUrl = item.thumbnail,
                            isCircularArtwork = item is ArtistItem,
                            isActive = isActive,
                            isPlaying = isPlaying,
                            onClick = { launchYtItem(item, playDirectly = item is SongItem || item is EpisodeItem) },
                            onLongClick = { showYtItemMenu(item) },
                            onPlayClick = { launchYtItem(item, playDirectly = true) },
                            testTag = "home_quick_play_${item.id}",
                        )
                    }
                } else if (isLoading || isRefreshing) {
                    item(key = "home_quick_play_loading", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_quick_play_loading_card"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.home_quick_play_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "home_quick_play_empty", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_quick_play_empty_card"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.home_quick_play_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(
                                    onClick = { viewModel.refresh() },
                                    modifier = Modifier.testTag("home_quick_play_retry"),
                                ) {
                                    Text(text = stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "home_bottom_spacer", span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
