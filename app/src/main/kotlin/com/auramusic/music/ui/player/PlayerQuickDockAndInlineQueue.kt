/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.extensions.metadata
import com.auramusic.music.ui.component.tiles.BentoTileRadius
import com.auramusic.music.ui.component.tiles.GridGap
import com.auramusic.music.ui.component.tiles.MediaCardRadius
import com.auramusic.music.ui.component.tiles.QuickActionTile
import com.auramusic.music.ui.theme.geistMonoFontFamily
import com.auramusic.music.utils.makeTimeString

enum class NowPlayingInlineMode {
    MEDIA,
    LYRICS,
    QUEUE,
}

/**
 * 1-tap inline segmented switcher inside Now Playing:
 * switches cleanly between Album Art / Video, Synced Lyrics, and Queue.
 */
@Composable
fun PlayerInlineModeSwitcher(
    mode: NowPlayingInlineMode,
    isVideoMode: Boolean,
    onModeSelected: (NowPlayingInlineMode) -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        NowPlayingInlineMode.MEDIA to if (isVideoMode) stringResource(R.string.video_mode) else stringResource(R.string.art_video_mode),
        NowPlayingInlineMode.LYRICS to stringResource(R.string.lyrics_dock),
        NowPlayingInlineMode.QUEUE to stringResource(R.string.queue_dock),
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = textColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.16f)),
        modifier = modifier.testTag("player_inline_mode_switcher"),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (tabMode, label) ->
                val selected = mode == tabMode
                Surface(
                    onClick = { onModeSelected(tabMode) },
                    shape = RoundedCornerShape(11.dp),
                    color = if (selected) textColor.copy(alpha = 0.22f) else Color.Transparent,
                    modifier = Modifier.testTag("player_inline_tab_${tabMode.name.lowercase()}"),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) textColor else textColor.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * 5-tile Quick-Action Dock directly beneath the Now Playing transport controls:
 * AutoEQ, NeuralMix, Lyrics, Queue, and Sleep Timer.
 */
@Composable
fun NowPlayingQuickActionDock(
    isAutoEqActive: Boolean,
    autoEqBadge: String?,
    isNeuralMixActive: Boolean,
    neuralMixBadge: String?,
    isLyricsActive: Boolean,
    isQueueActive: Boolean,
    isSleepTimerActive: Boolean,
    sleepTimerBadge: String?,
    onAutoEqClick: () -> Unit,
    onNeuralMixClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onQueueClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    surfaceTint: Color,
    contentTint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("now_playing_quick_dock"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickActionTile(
            label = stringResource(R.string.autoeq_dock),
            iconRes = R.drawable.equalizer,
            isActive = isAutoEqActive,
            statusBadge = autoEqBadge,
            containerColor = if (isAutoEqActive) MaterialTheme.colorScheme.primaryContainer else surfaceTint,
            contentColor = if (isAutoEqActive) MaterialTheme.colorScheme.onPrimaryContainer else contentTint,
            onClick = onAutoEqClick,
            testTag = "player_dock_autoeq",
            modifier = Modifier.weight(1f),
        )
        QuickActionTile(
            label = stringResource(R.string.neuralmix_dock),
            iconRes = R.drawable.graphic_eq,
            isActive = isNeuralMixActive,
            statusBadge = neuralMixBadge,
            containerColor = if (isNeuralMixActive) MaterialTheme.colorScheme.primaryContainer else surfaceTint,
            contentColor = if (isNeuralMixActive) MaterialTheme.colorScheme.onPrimaryContainer else contentTint,
            onClick = onNeuralMixClick,
            testTag = "player_dock_neuralmix",
            modifier = Modifier.weight(1f),
        )
        QuickActionTile(
            label = stringResource(R.string.sleep_timer_dock),
            iconRes = R.drawable.bedtime,
            isActive = isSleepTimerActive,
            statusBadge = sleepTimerBadge,
            containerColor = if (isSleepTimerActive) MaterialTheme.colorScheme.primaryContainer else surfaceTint,
            contentColor = if (isSleepTimerActive) MaterialTheme.colorScheme.onPrimaryContainer else contentTint,
            onClick = onSleepTimerClick,
            testTag = "player_dock_sleep_timer",
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Inline scrollable Up-Next Queue view rendered directly inside the Now Playing canvas
 * when the user taps the inline Queue switch or Queue dock tile.
 */
@Composable
fun InlineQueueView(
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    var steeringVibe by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.auramusic.music.playback.QueueVibe?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = textColor.copy(alpha = 0.08f),
        border = if (com.auramusic.music.ui.theme.LocalNothingTheme.current) {
            BorderStroke(1.dp, textColor.copy(alpha = 0.16f))
        } else {
            null
        },
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("player_inline_queue_view"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.up_next_inline),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = textColor,
                    )
                    Text(
                        text = "${queueWindows.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = geistMonoFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                        ),
                        color = textColor.copy(alpha = 0.72f),
                    )
                }

                Surface(
                    onClick = {
                        val removed = com.auramusic.music.playback.SmartQueueTools.deduplicateUpcomingQueue(playerConnection.player)
                        val msg = if (removed > 0) "Removed $removed duplicate(s)" else "Queue already clean"
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(50),
                    color = textColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "Deduplicate",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Smart Queue Vibe Chips
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                items(com.auramusic.music.playback.QueueVibe.entries.size) { i ->
                    val vibe = com.auramusic.music.playback.QueueVibe.entries[i]
                    val isBusy = steeringVibe == vibe
                    Surface(
                        onClick = {
                            if (steeringVibe != null) return@Surface
                            steeringVibe = vibe
                            scope.launch {
                                val added = com.auramusic.music.playback.SmartQueueTools.steerQueueWithVibe(
                                    playerConnection = playerConnection,
                                    vibe = vibe,
                                )
                                steeringVibe = null
                                val msg = if (added > 0) "Added $added ${vibe.label} tracks" else "No tracks found"
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (isBusy) textColor.copy(alpha = 0.28f) else textColor.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = if (isBusy) "${vibe.label}…" else vibe.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = queueWindows,
                    key = { index, window -> "${window.uid}_$index" },
                ) { index, window ->
                    val meta = window.mediaItem.metadata
                    val isCurrent = index == currentWindowIndex
                    Surface(
                        shape = RoundedCornerShape(MediaCardRadius),
                        color = if (isCurrent) textColor.copy(alpha = 0.18f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MediaCardRadius))
                            .clickable {
                                playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                                playerConnection.player.playWhenReady = true
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = meta?.thumbnailUrl,
                                contentDescription = meta?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta?.title ?: window.mediaItem.mediaMetadata.title?.toString().orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = meta?.artists?.joinToString { it.name }.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColor.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            meta?.duration?.takeIf { it > 0 }?.let { dur ->
                                Text(
                                    text = makeTimeString(dur * 1000L),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = geistMonoFontFamily,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = textColor.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact, non-scrolling 2x4 Icon Tile Grid shared by PlayerMenu & SongMenu:
 * Row 1: Add to Playlist, Download, Start Radio / AutoMix, Song Insights & Stats
 * Row 2: Share, Audio / Video Switch, Volume Normalization, Audio Output / Cast
 */
@Composable
fun CompactMenuActionGrid2x4(
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isVideoMode: Boolean,
    isNormalizationEnabled: Boolean,
    isCasting: Boolean,
    onAddToPlaylistClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onStartRadioClick: () -> Unit,
    onInsightsClick: () -> Unit,
    onShareClick: () -> Unit,
    onAudioVideoSwitchClick: () -> Unit,
    onVolumeNormalizationClick: () -> Unit,
    onAudioOutputCastClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("compact_menu_2x4_grid"),
        verticalArrangement = Arrangement.spacedBy(GridGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            QuickActionTile(
                label = stringResource(R.string.add_to_playlist),
                iconRes = R.drawable.playlist_add,
                onClick = onAddToPlaylistClick,
                testTag = "menu_tile_add_playlist",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.action_download),
                iconRes = if (isDownloaded) R.drawable.offline else R.drawable.download,
                isActive = isDownloaded || isDownloading,
                statusBadge = when {
                    isDownloaded -> "OK"
                    isDownloading -> "…"
                    else -> null
                },
                onClick = onDownloadClick,
                testTag = "menu_tile_download",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.start_radio_automix),
                iconRes = R.drawable.radio,
                onClick = onStartRadioClick,
                testTag = "menu_tile_radio",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.song_insights_and_stats),
                iconRes = R.drawable.stats,
                isActive = true,
                onClick = onInsightsClick,
                testTag = "menu_tile_insights",
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            QuickActionTile(
                label = stringResource(R.string.share),
                iconRes = R.drawable.share,
                onClick = onShareClick,
                testTag = "menu_tile_share",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.audio_video_switch),
                iconRes = R.drawable.smart_display,
                isActive = isVideoMode,
                statusBadge = if (isVideoMode) "VID" else "AUD",
                onClick = onAudioVideoSwitchClick,
                testTag = "menu_tile_audio_video",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.volume_norm_short),
                iconRes = R.drawable.volume_up,
                isActive = isNormalizationEnabled,
                statusBadge = if (isNormalizationEnabled) "ON" else "OFF",
                onClick = onVolumeNormalizationClick,
                testTag = "menu_tile_normalization",
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                label = stringResource(R.string.audio_output_cast),
                iconRes = if (isCasting) R.drawable.cast_connected else R.drawable.cast,
                isActive = isCasting,
                statusBadge = if (isCasting) "LIVE" else null,
                onClick = onAudioOutputCastClick,
                testTag = "menu_tile_cast",
                modifier = Modifier.weight(1f),
            )
        }
    }
}
