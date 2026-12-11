/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.menu

import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadService
import coil3.compose.AsyncImage
import com.auramusic.music.LocalNavController
import com.metrolist.innertube.YouTube
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalDownloadUtil
import com.auramusic.music.LocalListenTogetherManager
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.LocalSyncUtils
import com.auramusic.music.R
import com.auramusic.music.constants.ListItemHeight
import com.auramusic.music.constants.ListThumbnailSize
import com.auramusic.music.db.entities.ArtistEntity
import com.auramusic.music.db.entities.Event
import com.auramusic.music.db.entities.PlaylistSong
import com.auramusic.music.db.entities.PodcastEntity
import com.auramusic.music.db.entities.Song
import com.auramusic.music.db.entities.SpeedDialItem
import com.auramusic.music.extensions.toMediaItem
import com.auramusic.music.models.toMediaMetadata
import com.auramusic.music.playback.ExoDownloadService
import com.auramusic.music.playback.queues.YouTubeQueue
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.testTag
import com.auramusic.music.constants.AudioNormalizationKey
import com.auramusic.music.ui.component.DefaultDialog
import com.auramusic.music.ui.component.ListDialog
import com.auramusic.music.ui.component.LocalBottomSheetPageState
import com.auramusic.music.ui.component.Material3MenuGroup
import com.auramusic.music.ui.component.Material3MenuItemData
import com.auramusic.music.ui.component.NewAction
import com.auramusic.music.ui.component.NewActionGrid
import com.auramusic.music.ui.component.SongListItem
import com.auramusic.music.ui.component.TextFieldDialog
import com.auramusic.music.ui.component.analytics.SongInsightsSheet
import com.auramusic.music.ui.player.CompactMenuActionGrid2x4
import com.auramusic.music.ui.utils.ShowMediaInfo
import com.auramusic.music.utils.rememberPreference
import com.auramusic.music.viewmodels.CachePlaylistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime

@Composable
fun SongMenu(
    originalSong: Song,
    event: Event? = null,
    playlistSong: PlaylistSong? = null,
    playlistBrowseId: String? = null,
    onDismiss: () -> Unit,
    isFromCache: Boolean = false,
) {
    val navController = LocalNavController.current
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val songState = database.song(originalSong.id).collectAsStateWithLifecycle(initialValue = originalSong)
    val song = songState.value ?: originalSong
    val downloadUtil = LocalDownloadUtil.current
    val download by downloadUtil
        .getDownload(originalSong.id)
        .collectAsStateWithLifecycle(initialValue = null)
    val coroutineScope = rememberCoroutineScope()
    val syncUtils = LocalSyncUtils.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val scope = rememberCoroutineScope()
    var refetchIconDegree by remember { mutableFloatStateOf(0f) }

    val cacheViewModel = hiltViewModel<CachePlaylistViewModel>()

    val rotationAnimation by animateFloatAsState(
        targetValue = refetchIconDegree,
        animationSpec = tween(durationMillis = 800),
        label = "",
    )

    val isPinned by database.speedDialDao.isPinned(song.id).collectAsStateWithLifecycle(initialValue = false)

    // Podcast subscription state for episodes
    val podcastEntity by produceState<PodcastEntity?>(initialValue = null, song) {
        val podcastId = song.song.albumId
        if (song.song.isEpisode && podcastId != null) {
            database.podcast(podcastId).collect { value = it }
        }
    }
    val isPodcastSubscribed = podcastEntity?.bookmarkedAt != null

    var showEditDialog by rememberSaveable {
        mutableStateOf(false)
    }

    val TextFieldValueSaver: Saver<TextFieldValue, *> =
        Saver(
            save = { it.text },
            restore = { text -> TextFieldValue(text, TextRange(text.length)) },
        )

    var titleField by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(song.song.title))
    }

    var artistField by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(
            TextFieldValue(
                song.orderedArtists.joinToString(", ") { it.name },
            ),
        )
    }

    if (showEditDialog) {
        TextFieldDialog(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.edit),
                    contentDescription = null,
                )
            },
            title = {
                Text(text = stringResource(R.string.edit_song))
            },
            textFields =
                listOf(
                    stringResource(R.string.song_title) to titleField,
                    stringResource(R.string.artist_name) to artistField,
                ),
            onTextFieldsChange = { index, newValue ->
                if (index == 0) {
                    titleField = newValue
                } else {
                    artistField = newValue
                }
            },
            onDoneMultiple = { values ->
                val newTitle = values[0]
                val newArtistNames =
                    values[1]
                        .split(',')
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .distinct()
                val artistsChanged = newArtistNames != song.orderedArtists.map { it.name }

                coroutineScope.launch {
                    database.withTransaction {
                        update(song.song.copy(title = newTitle))
                        if (artistsChanged) {
                            val replacementArtists =
                                newArtistNames.map { name ->
                                    artistByName(name)
                                        ?: ArtistEntity(
                                            id = ArtistEntity.generateArtistId(),
                                            name = name,
                                            isLocal = true,
                                        )
                                }
                            replaceSongArtists(song.id, replacementArtists)
                        }
                    }
                    database.song(song.id).first()?.let(playerConnection::refreshSongMetadata)

                    showEditDialog = false
                    onDismiss()
                }
            },
            onDismiss = { showEditDialog = false },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var showErrorPlaylistAddDialog by rememberSaveable {
        mutableStateOf(false)
    }

    AddToPlaylistDialog(
        isVisible = showChoosePlaylistDialog,
        onGetSong = { playlist ->
            coroutineScope.launch(Dispatchers.IO) {
                playlist.playlist.browseId?.let { browseId ->
                    YouTube.addToPlaylist(browseId, song.id)
                }
            }
            listOf(song.id)
        },
        onGetSongIds = { listOf(song.id) },
        onDismiss = {
            showChoosePlaylistDialog = false
        },
    )

    if (showErrorPlaylistAddDialog) {
        ListDialog(
            onDismiss = {
                showErrorPlaylistAddDialog = false
                onDismiss()
            },
        ) {
            item {
                ListItem(
                    content = { Text(text = stringResource(R.string.already_in_playlist)) },
                    leadingContent = {
                        Image(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
                            modifier = Modifier.size(ListThumbnailSize),
                        )
                    },
                    modifier = Modifier.clickable { showErrorPlaylistAddDialog = false },
                )
            }

            items(listOf(song)) { song ->
                SongListItem(song = song)
            }
        }
    }

    var showSelectArtistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var showDeleteUploadedDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var isDeleting by remember { mutableStateOf(false) }

    if (showDeleteUploadedDialog) {
        DefaultDialog(
            onDismiss = { if (!isDeleting) showDeleteUploadedDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.delete),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text(stringResource(R.string.delete_uploaded_song)) },
            buttons = {
                TextButton(
                    onClick = { showDeleteUploadedDialog = false },
                    enabled = !isDeleting,
                ) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(
                    onClick = {
                        val entityId = song.song.uploadEntityId ?: song.song.id
                        if (entityId.isBlank()) {
                            Toast
                                .makeText(
                                    context,
                                    R.string.delete_uploaded_song_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            showDeleteUploadedDialog = false
                            return@TextButton
                        }
                        isDeleting = true
                        coroutineScope.launch(Dispatchers.IO) {
                            YouTube
                                .deleteUploadedSong(entityId)
                                .onSuccess {
                                    database.query {
                                        delete(song.song)
                                    }
                                    withContext(Dispatchers.Main) {
                                        Toast
                                            .makeText(
                                                context,
                                                R.string.delete_uploaded_song_success,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        isDeleting = false
                                        showDeleteUploadedDialog = false
                                        onDismiss()
                                    }
                                }.onFailure {
                                    withContext(Dispatchers.Main) {
                                        Toast
                                            .makeText(
                                                context,
                                                R.string.delete_uploaded_song_failed,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        isDeleting = false
                                        showDeleteUploadedDialog = false
                                    }
                                }
                        }
                    },
                    enabled = !isDeleting,
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
        ) {
            Text(
                text = stringResource(R.string.delete_uploaded_song_confirm),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    if (showSelectArtistDialog) {
        ListDialog(
            onDismiss = { showSelectArtistDialog = false },
        ) {
            items(
                items = song.orderedArtists.distinctBy { it.id },
                key = { "menu_song_artist_${it.id}" },
            ) { artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .height(ListItemHeight)
                            .clickable {
                                navController.navigate("artist/${artist.id}")
                                showSelectArtistDialog = false
                                onDismiss()
                            }.padding(horizontal = 12.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = artist.thumbnailUrl,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .size(ListThumbnailSize)
                                    .clip(CircleShape),
                        )
                    }
                    Text(
                        text = artist.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }

    SongListItem(
        song = song,
        badges = {},
        trailingContent = {
            // For episodes, show saved state and toggle save for later
            val isEpisode = song.song.isEpisode
            val isFavorite = if (isEpisode) song.song.inLibrary != null else song.song.liked
            IconButton(
                onClick = {
                    if (isEpisode) {
                        // Episode: toggle save for later (same pattern as songs)
                        val isCurrentlySaved = song.song.inLibrary != null
                        database.query {
                            update(
                                song.song.copy(
                                    inLibrary = if (isCurrentlySaved) null else LocalDateTime.now(),
                                    isEpisode = true,
                                ),
                            )
                        }
                        coroutineScope.launch(Dispatchers.IO) {
                            if (isCurrentlySaved) {
                                val setVideoIdEntity = database.getSetVideoId(song.id)
                                val setVideoId = setVideoIdEntity?.setVideoId
                                if (setVideoId != null) {
                                    YouTube
                                        .removeEpisodeFromSavedEpisodes(song.id, setVideoId)
                                        .onSuccess {
                                            Timber.d("[EPISODE_SAVE] Removed episode from Episodes for Later: ${song.id}")
                                        }.onFailure { e ->
                                            Timber.e(e, "[EPISODE_SAVE] Failed to remove episode: ${song.id}")
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, R.string.error_episode_remove, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                }
                            } else {
                                YouTube
                                    .addEpisodeToSavedEpisodes(song.id)
                                    .onSuccess {
                                        Timber.d("[EPISODE_SAVE] Saved episode to Episodes for Later: ${song.id}")
                                    }.onFailure { e ->
                                        Timber.e(e, "[EPISODE_SAVE] Failed to save episode: ${song.id}")
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, R.string.error_episode_save, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                            }
                        }
                    } else {
                        // Regular song: toggle like
                        val s = song.song.toggleLike()
                        database.query {
                            update(s)
                        }
                        syncUtils.likeSong(s)
                    }
                },
            ) {
                Icon(
                    painter = painterResource(if (isFavorite) R.drawable.favorite else R.drawable.favorite_border),
                    tint = if (isFavorite) MaterialTheme.colorScheme.error else LocalContentColor.current,
                    contentDescription = null,
                )
            }
        },
    )

    HorizontalDivider()

    Spacer(modifier = Modifier.height(12.dp))

    val bottomSheetPageState = LocalBottomSheetPageState.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost
    val isVideoMode by playerConnection.videoPlayerManager.isVideoMode.collectAsStateWithLifecycle()
    val (audioNormalization, onAudioNormalizationChange) =
        rememberPreference(AudioNormalizationKey, defaultValue = true)
    val castHandler = remember(playerConnection) {
        try {
            playerConnection.service.castConnectionHandler
        } catch (_: Exception) {
            null
        }
    }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding())
            .testTag("song_menu_compact_sheet"),
    ) {
        // Compact contextual strip: Play Next, Queue, Artist, Album, Remove (if applicable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isGuest) {
                SongMenuQuickPill(
                    label = stringResource(R.string.play_next),
                    iconRes = R.drawable.playlist_play,
                    onClick = {
                        onDismiss()
                        playerConnection.playNext(song.toMediaItem())
                    },
                )
                SongMenuQuickPill(
                    label = stringResource(R.string.add_to_queue),
                    iconRes = R.drawable.queue_music,
                    onClick = {
                        onDismiss()
                        playerConnection.addToQueue(song.toMediaItem())
                    },
                )
            }
            if (!song.song.isEpisode && song.orderedArtists.isNotEmpty()) {
                SongMenuQuickPill(
                    label = stringResource(R.string.view_artist),
                    iconRes = R.drawable.artist,
                    onClick = {
                        if (song.orderedArtists.size == 1) {
                            navController.navigate("artist/${song.orderedArtists[0].id}")
                            onDismiss()
                        } else {
                            showSelectArtistDialog = true
                        }
                    },
                )
            }
            if (song.song.albumId != null) {
                val isPodcast = song.song.isEpisode
                SongMenuQuickPill(
                    label = stringResource(if (isPodcast) R.string.view_podcast else R.string.view_album),
                    iconRes = if (isPodcast) R.drawable.mic else R.drawable.album,
                    onClick = {
                        onDismiss()
                        if (isPodcast) {
                            navController.navigate("online_podcast/${song.song.albumId}")
                        } else {
                            navController.navigate("album/${song.song.albumId}")
                        }
                    },
                )
            }
            SongMenuQuickPill(
                label = stringResource(R.string.edit),
                iconRes = R.drawable.edit,
                onClick = {
                    titleField = TextFieldValue(song.song.title)
                    artistField = TextFieldValue(song.orderedArtists.joinToString(", ") { it.name })
                    showEditDialog = true
                },
            )
            if (playlistSong != null) {
                SongMenuQuickPill(
                    label = stringResource(R.string.remove_from_playlist),
                    iconRes = R.drawable.delete,
                    onClick = {
                        val capturedSetVideoId = playlistSong.map.setVideoId
                        database.transaction {
                            move(playlistSong.map.playlistId, playlistSong.map.position, Int.MAX_VALUE)
                            delete(playlistSong.map.copy(position = Int.MAX_VALUE))
                        }
                        playlistBrowseId?.let { browseId ->
                            syncUtils.scheduleRemoveFromPlaylist(
                                browseId,
                                playlistSong.map.songId,
                                playlistSong.map.playlistId,
                            ) { capturedSetVideoId }
                        }
                        onDismiss()
                    },
                )
            }
            if (event != null) {
                SongMenuQuickPill(
                    label = stringResource(R.string.remove_from_history),
                    iconRes = R.drawable.delete,
                    onClick = {
                        onDismiss()
                        database.query { delete(event) }
                    },
                )
            }
            if (isFromCache) {
                SongMenuQuickPill(
                    label = stringResource(R.string.remove_from_cache),
                    iconRes = R.drawable.delete,
                    onClick = {
                        onDismiss()
                        cacheViewModel.removeSongFromCache(song.id)
                    },
                )
            }
        }

        // Compact, Non-Scrolling 2x4 Icon Tile Grid
        CompactMenuActionGrid2x4(
            isDownloaded = download?.state == Download.STATE_COMPLETED,
            isDownloading = download?.state == Download.STATE_QUEUED || download?.state == Download.STATE_DOWNLOADING,
            isVideoMode = isVideoMode,
            isNormalizationEnabled = audioNormalization,
            isCasting = isCasting,
            onAddToPlaylistClick = { showChoosePlaylistDialog = true },
            onDownloadClick = {
                when (download?.state) {
                    Download.STATE_COMPLETED, Download.STATE_QUEUED, Download.STATE_DOWNLOADING -> {
                        DownloadService.sendRemoveDownload(
                            context,
                            ExoDownloadService::class.java,
                            song.id,
                            false,
                        )
                    }
                    else -> {
                        downloadUtil.download(song)
                    }
                }
            },
            onStartRadioClick = {
                onDismiss()
                if (!isGuest) {
                    playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                }
            },
            onInsightsClick = {
                onDismiss()
                bottomSheetPageState.show {
                    SongInsightsSheet(
                        songId = song.id,
                        title = song.song.title,
                        subtitle = song.orderedArtists.joinToString { it.name },
                        thumbnailUrl = song.song.thumbnailUrl,
                    )
                }
            },
            onShareClick = {
                onDismiss()
                val intent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                }
                context.startActivity(Intent.createChooser(intent, null))
            },
            onAudioVideoSwitchClick = {
                playerConnection.videoPlayerManager.setVideoMode(!isVideoMode)
                if (!isGuest) {
                    playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                }
                onDismiss()
            },
            onVolumeNormalizationClick = {
                onAudioNormalizationChange(!audioNormalization)
            },
            onAudioOutputCastClick = {
                onDismiss()
                try {
                    val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_VOLUME)
                    } else {
                        Intent(Settings.ACTION_SOUND_SETTINGS)
                    }
                    context.startActivity(panelIntent)
                } catch (_: Exception) {
                    navController.navigate("equalizer")
                }
            },
        )
    }
}

@Composable
private fun SongMenuQuickPill(
    label: String,
    @androidx.annotation.DrawableRes iconRes: Int,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
