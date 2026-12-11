/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.component.analytics

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.MediaInfo
import com.auramusic.music.LocalDatabase
import com.auramusic.music.R
import com.auramusic.music.constants.PlayCountDisplayMode
import com.auramusic.music.constants.PlayCountDisplayModeKey
import com.auramusic.music.db.entities.FormatEntity
import com.auramusic.music.ui.component.tiles.BentoTileRadius
import com.auramusic.music.ui.component.tiles.GridGap
import com.auramusic.music.ui.component.tiles.MediaCardRadius
import com.auramusic.music.ui.theme.geistMonoFontFamily
import com.auramusic.music.utils.makeTimeString
import com.auramusic.music.utils.rememberEnumPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats large global play/view counts into crisp tabular shorthand (e.g. 1.2B, 45.3M, 812K, 950).
 */
fun formatCompactPlayCount(count: Long?): String? {
    if (count == null || count < 0L) return null
    return when {
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0).replace(".0B", "B")
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0).replace(".0K", "K")
        else -> count.toString()
    }
}

/**
 * Formats personal play count cleanly (e.g., "12 plays", "1 play").
 */
fun formatPersonalPlays(count: Int): String = if (count == 1) "1 play" else "$count plays"

/**
 * Formats total listen time in milliseconds to a compact tabular duration (e.g. "2h 14m", "18m 42s", "42s").
 */
fun formatListenDuration(totalPlayTimeMs: Long): String {
    if (totalPlayTimeMs <= 0L) return "0m"
    val totalSeconds = totalPlayTimeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

/**
 * Builds a concise codec/bitrate readout from Room's [FormatEntity].
 */
fun formatCodecSummary(format: FormatEntity?): String {
    if (format == null) return "—"
    val codec = format.codecs
        .substringBefore(".")
        .uppercase(Locale.US)
        .ifBlank { format.mimeType.substringAfter("/").uppercase(Locale.US) }
    val kbps = if (format.bitrate > 0) "${format.bitrate / 1000} kbps" else null
    val khz = format.sampleRate?.let { String.format(Locale.US, "%.1f kHz", it / 1000.0) }
    return listOfNotNull(codec.takeIf { it.isNotBlank() }, kbps, khz).joinToString(" • ").ifBlank { "—" }
}

/**
 * Formats a concise combined play-count string honoring the user's [PlayCountDisplayMode].
 */
fun buildPlayCountLabel(
    globalPlays: Long?,
    personalPlays: Int,
    displayMode: PlayCountDisplayMode,
): String? {
    val yt = formatCompactPlayCount(globalPlays)?.let { "$it global" }
    val mine = if (personalPlays > 0) "${personalPlays}× you" else null
    return when (displayMode) {
        PlayCountDisplayMode.BOTH -> listOfNotNull(yt, mine).joinToString(" • ").takeIf { it.isNotBlank() }
        PlayCountDisplayMode.YOUTUBE_ONLY -> yt
        PlayCountDisplayMode.PERSONAL_ONLY -> mine
    }
}

/**
 * Compact tabular pill badge rendered on track rows for YouTube global plays and/or personal plays.
 */
@Composable
fun TrackPlayCountBadge(
    globalPlays: Long?,
    personalPlays: Int,
    displayMode: PlayCountDisplayMode,
    modifier: Modifier = Modifier,
) {
    val label = remember(globalPlays, personalPlays, displayMode) {
        buildPlayCountLabel(globalPlays, personalPlays, displayMode)
    } ?: return

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.stats),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = geistMonoFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 3-metric Album Header Insights Strip (*Tracks*, *Duration*, *Your Album Plays*)
 * plus 1-tap **Play** and **Shuffle** Bento action tiles.
 */
@Composable
fun AlbumHeaderInsightsStrip(
    trackCount: Int,
    totalDurationSeconds: Int,
    yourAlbumPlays: Int,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(GridGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            InsightMetricCard(
                label = stringResource(R.string.tracks_count_label),
                value = trackCount.toString(),
                iconRes = R.drawable.queue_music,
                modifier = Modifier.weight(1f),
            )
            InsightMetricCard(
                label = stringResource(R.string.duration_label),
                value = makeTimeString(totalDurationSeconds * 1000L),
                iconRes = R.drawable.timer,
                modifier = Modifier.weight(1f),
            )
            InsightMetricCard(
                label = stringResource(R.string.your_album_plays),
                value = yourAlbumPlays.toString(),
                iconRes = R.drawable.stats,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            Surface(
                onClick = onPlayClick,
                shape = RoundedCornerShape(BentoTileRadius),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("album_play_tile"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.play),
                        contentDescription = stringResource(R.string.play),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.play),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Surface(
                onClick = onShuffleClick,
                shape = RoundedCornerShape(BentoTileRadius),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("album_shuffle_tile"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = stringResource(R.string.shuffle),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shuffle),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
fun InsightMetricCard(
    label: String,
    value: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(BentoTileRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = geistMonoFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Full Song Insights breakdown sheet displaying Global Plays, Personal Plays, Listen Time,
 * Codec/Bitrate (from [FormatEntity]), Last Played timestamp, and inline PlayCountDisplayMode selector.
 */
@Composable
fun SongInsightsSheet(
    songId: String,
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    modifier: Modifier = Modifier,
) {
    val database = LocalDatabase.current
    val song by database.song(songId).collectAsStateWithLifecycle(initialValue = null)
    val personalPlays by database.getLifetimePlayCount(songId).collectAsStateWithLifecycle(initialValue = 0)
    val format by database.format(songId).collectAsStateWithLifecycle(initialValue = null)

    var mediaInfo by remember(songId) { mutableStateOf<MediaInfo?>(null) }
    var lastPlayedAt by remember(songId) { mutableStateOf<LocalDateTime?>(null) }
    val (displayMode, onDisplayModeChange) = rememberEnumPreference(
        key = PlayCountDisplayModeKey,
        defaultValue = PlayCountDisplayMode.BOTH,
    )

    LaunchedEffect(songId) {
        withContext(Dispatchers.IO) {
            mediaInfo = YouTube.getMediaInfo(songId).getOrNull()
        }
    }

    LaunchedEffect(songId) {
        val now = LocalDateTime.now()
        database.historyEvents(
            tomorrowStart = now.plusDays(1).toLocalDate().atStartOfDay(),
            todayStart = now.toLocalDate().atStartOfDay(),
            yesterdayStart = now.minusDays(1).toLocalDate().atStartOfDay(),
            thisMondayStart = now.minusDays((now.dayOfWeek.value - 1).toLong()).toLocalDate().atStartOfDay(),
            lastMondayStart = now.minusDays((now.dayOfWeek.value + 6).toLong()).toLocalDate().atStartOfDay(),
        ).collect { events ->
            lastPlayedAt = events.firstOrNull { it.song.id == songId }?.event?.timestamp
        }
    }

    val lastPlayedFormatted = remember(lastPlayedAt) {
        lastPlayedAt?.format(DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm", Locale.getDefault()))
    } ?: stringResource(R.string.never_played)

    val globalPlaysFormatted = formatCompactPlayCount(mediaInfo?.viewCount?.toLong()) ?: "—"
    val listenTimeFormatted = formatListenDuration(song?.song?.totalPlayTime ?: 0L)
    val codecFormatted = formatCodecSummary(format)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("song_insights_sheet"),
        verticalArrangement = Arrangement.spacedBy(GridGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(MediaCardRadius))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.music_note),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.song_insights),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 2x2 Bento Stat Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            InsightMetricCard(
                label = stringResource(R.string.global_plays),
                value = globalPlaysFormatted,
                iconRes = R.drawable.trending_up,
                modifier = Modifier.weight(1f),
            )
            InsightMetricCard(
                label = stringResource(R.string.personal_plays),
                value = personalPlays.toString(),
                iconRes = R.drawable.stats,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            InsightMetricCard(
                label = stringResource(R.string.listen_time),
                value = listenTimeFormatted,
                iconRes = R.drawable.timer,
                modifier = Modifier.weight(1f),
            )
            InsightMetricCard(
                label = stringResource(R.string.codec_bitrate),
                value = codecFormatted,
                iconRes = R.drawable.equalizer,
                modifier = Modifier.weight(1f),
            )
        }

        // Last Played full-width tile
        Surface(
            shape = RoundedCornerShape(BentoTileRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.history),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.last_played),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = lastPlayedFormatted,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = geistMonoFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Play Count Display Mode quick selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.play_count_display_mode),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayCountDisplayMode.entries.forEach { mode ->
                    val labelRes = when (mode) {
                        PlayCountDisplayMode.BOTH -> R.string.play_count_display_both
                        PlayCountDisplayMode.YOUTUBE_ONLY -> R.string.play_count_display_youtube_only
                        PlayCountDisplayMode.PERSONAL_ONLY -> R.string.play_count_display_personal_only
                    }
                    FilterChip(
                        selected = displayMode == mode,
                        onClick = { onDisplayModeChange(mode) },
                        label = {
                            Text(
                                text = when (mode) {
                                    PlayCountDisplayMode.BOTH -> "Both"
                                    PlayCountDisplayMode.YOUTUBE_ONLY -> "YouTube"
                                    PlayCountDisplayMode.PERSONAL_ONLY -> "My Plays"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("play_count_mode_${mode.name.lowercase()}"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
