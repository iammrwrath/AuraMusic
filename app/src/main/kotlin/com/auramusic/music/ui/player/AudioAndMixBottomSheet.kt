/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import com.auramusic.music.LocalNavController
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.constants.AudioOffload
import com.auramusic.music.constants.CrossfadeDurationKey
import com.auramusic.music.constants.CrossfadeEnabledKey
import com.auramusic.music.constants.CrossfadeGaplessKey
import com.auramusic.music.playback.audio.AmbientSoundscapeType
import com.auramusic.music.utils.rememberPreference
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified Audio Studio bottom sheet:
 * - Live Roon-style Audio Signal Path
 * - Connected Output & 1-Tap Car/BT AutoEQ suggestion
 * - Live Karaoke Vocal Attenuation & BS2B Headphone Crossfeed
 * - Focus & Sleep Ambient Soundscape Mixer (Brown Noise, Rain, Vinyl, Pink)
 * - DJ Transitions / Crossfade, Speed & Pitch, Car Mode shortcut
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioAndMixBottomSheet(
    onDismiss: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val navController = LocalNavController.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Refresh signal path whenever sheet opens
    LaunchedEffect(Unit) {
        playerConnection.service.refreshAudioSignalPath()
    }

    val signalPath by playerConnection.service.audioSignalPathTracker.signalPath.collectAsState()
    val activeOutput by playerConnection.service.audioDeviceAutoEqManager.activeOutput.collectAsState()
    val autoEqSuggestion by playerConnection.service.audioDeviceAutoEqManager.suggestedAutoEq.collectAsState()
    val ambientState by playerConnection.service.ambientSoundscapeMixer.state.collectAsState()

    var signalPathExpanded by remember { mutableStateOf(false) }

    // Karaoke & BS2B Crossfeed live DSP state
    var karaokeLevel by remember { mutableFloatStateOf(playerConnection.service.getKaraokeVocalAttenuation()) }
    var crossfeedEnabled by remember { mutableStateOf(playerConnection.service.isCrossfeedEnabled()) }

    // DJ Transitions / Crossfade preferences
    var crossfadeEnabled by rememberPreference(CrossfadeEnabledKey, defaultValue = false)
    var crossfadeDuration by rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
    var crossfadeGapless by rememberPreference(CrossfadeGaplessKey, defaultValue = true)

    // Audio Offload preference
    var audioOffload by rememberPreference(AudioOffload, defaultValue = false)

    // Playback Speed & Pitch
    val currentParams = playerConnection.player.playbackParameters
    var speed by remember(currentParams) { mutableFloatStateOf(currentParams.speed) }
    var pitch by remember(currentParams) { mutableFloatStateOf(currentParams.pitch) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header + Signal Path Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.audio_and_mix),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable { signalPathExpanded = !signalPathExpanded },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = signalPath.qualityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Expandable Roon-style Audio Signal Path Chain
            AnimatedVisibility(visible = signalPathExpanded && signalPath.nodes.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "LIVE AUDIO SIGNAL PATH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        signalPath.nodes.forEachIndexed { idx, node ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (node.isLosslessOrEnhanced) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                        ),
                                )
                                Column {
                                    Text(
                                        text = node.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = node.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (idx < signalPath.nodes.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .width(2.dp)
                                        .height(8.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            }
                        }
                    }
                }
            }

            // Connected Output + Optional AutoEQ Suggestion
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeOutput.deviceName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = buildString {
                                    append(activeOutput.deviceTypeLabel)
                                    if (activeOutput.isBitPerfectUsb) append(" • Bit-Perfect DAC")
                                    activeOutput.activeProfileName?.let { append(" • EQ: $it") }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                onDismiss()
                                navController.navigate("equalizer")
                            },
                        ) {
                            Text("AutoEQ")
                        }
                    }

                    autoEqSuggestion?.let { suggestion ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Match found: ${suggestion.carEntry.modelName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    playerConnection.service.audioDeviceAutoEqManager.acceptSuggestion()
                                    playerConnection.service.refreshAudioSignalPath()
                                },
                            ) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            AudioMixCurveVisualizer(
                speed = speed,
                pitch = pitch,
                crossfadeEnabled = crossfadeEnabled,
            )

            // Live Karaoke & BS2B Headphone Crossfeed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Karaoke & Headphone DSP",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Live Karaoke Vocal Reduction", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${(karaokeLevel * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Slider(
                    value = karaokeLevel,
                    onValueChange = {
                        karaokeLevel = it
                        playerConnection.service.setKaraokeVocalAttenuation(it)
                    },
                    onValueChangeFinished = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    valueRange = 0f..1f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BS2B Headphone Crossfeed", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Natural speaker-like stereo stage that reduces headphone fatigue",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = crossfeedEnabled,
                        onCheckedChange = {
                            crossfeedEnabled = it
                            playerConnection.service.setCrossfeedEnabled(it)
                        },
                    )
                }
            }

            HorizontalDivider()

            // Focus & Sleep Ambient Soundscape Mixer
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Focus & Sleep Soundscapes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AmbientSoundscapeType.entries.forEach { type ->
                        FilterChip(
                            selected = ambientState.type == type,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                playerConnection.service.ambientSoundscapeMixer.setSoundscape(type)
                            },
                            label = { Text(type.displayName) },
                        )
                    }
                }
                if (ambientState.type != AmbientSoundscapeType.OFF) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Ambience Blend", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${(ambientState.volume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Slider(
                        value = ambientState.volume,
                        onValueChange = { playerConnection.service.ambientSoundscapeMixer.setVolume(it) },
                        valueRange = 0.05f..1f,
                    )
                }
            }

            HorizontalDivider()

            // 1. DJ Transitions & Crossfade
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.dj_transitions),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.crossfade_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.crossfade_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = crossfadeEnabled,
                        onCheckedChange = { crossfadeEnabled = it },
                    )
                }

                if (crossfadeEnabled) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.crossfade_duration), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${crossfadeDuration.roundToInt()}s",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Slider(
                            value = crossfadeDuration,
                            onValueChange = { crossfadeDuration = it },
                            valueRange = 1f..12f,
                            steps = 10,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.preserve_gapless_albums), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = crossfadeGapless,
                            onCheckedChange = { crossfadeGapless = it },
                        )
                    }
                }
            }

            HorizontalDivider()

            // 2. Playback Speed & Pitch
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.speed_and_pitch),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = {
                            speed = 1f
                            pitch = 1f
                            playerConnection.player.playbackParameters = PlaybackParameters(1f, 1f)
                        },
                    ) {
                        Text(stringResource(R.string.reset))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.speed), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        String.format("%.2fx", speed),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Slider(
                    value = speed,
                    onValueChange = {
                        speed = it
                        playerConnection.player.playbackParameters = PlaybackParameters(it, pitch)
                    },
                    valueRange = 0.5f..2.0f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.pitch), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        String.format("%.2fx", pitch),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Slider(
                    value = pitch,
                    onValueChange = {
                        pitch = it
                        playerConnection.player.playbackParameters = PlaybackParameters(speed, it)
                    },
                    valueRange = 0.5f..2.0f,
                )
            }

            HorizontalDivider()

            // 3. Output, Car Mode & System EQ
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.audio_output_and_effects),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.audio_offload), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.audio_offload_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = audioOffload,
                        onCheckedChange = { audioOffload = it },
                    )
                }

                var hardwareDeckTransport by rememberPreference(
                    com.auramusic.music.constants.HardwareDeckTransportKey,
                    defaultValue = false,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tactile Hardware Deck", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Switch Now Playing transport to segmented hardware deck controls",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = hardwareDeckTransport,
                        onCheckedChange = { hardwareDeckTransport = it },
                    )
                }

                val scope = androidx.compose.runtime.rememberCoroutineScope()
                val currentLyrics by playerConnection.currentLyrics.collectAsState(initial = null)
                val currentMeta by playerConnection.mediaMetadata.collectAsState()
                var showLyricCardSheet by remember { mutableStateOf(false) }
                var isSearchingDesktop by remember { mutableStateOf(false) }

                if (showLyricCardSheet && currentMeta != null) {
                    val lines = remember(currentLyrics?.lyrics) {
                        currentLyrics?.lyrics
                            ?.takeIf { it.isNotBlank() && it != "LYRICS_NOT_FOUND" }
                            ?.let { com.auramusic.music.lyrics.LyricsUtils.parseLyrics(it).map { line -> line.text } }
                            .orEmpty()
                    }
                    com.auramusic.music.ui.component.LyricCardShareSheet(
                        songTitle = currentMeta!!.title,
                        artistName = currentMeta!!.artists.joinToString { it.name },
                        coverArtUrl = currentMeta!!.thumbnailUrl,
                        lyricLines = lines,
                        onDismiss = { showLyricCardSheet = false },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            navController.navigate("car_mode")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Car Mode")
                    }
                    OutlinedButton(
                        enabled = !isSearchingDesktop && currentMeta != null,
                        onClick = {
                            val meta = currentMeta ?: return@OutlinedButton
                            isSearchingDesktop = true
                            scope.launch {
                                val peers = com.auramusic.music.utils.AuraConnectClient.discoverDesktopPeers()
                                val target = peers.firstOrNull()
                                if (target == null) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "No AuraMusic Desktop found on Wi-Fi",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    val pos = playerConnection.player.currentPosition
                                    val res = com.auramusic.music.utils.AuraConnectClient.handoffTrack(
                                        peer = target,
                                        trackId = meta.id,
                                        title = meta.title,
                                        artist = meta.artists.joinToString { it.name },
                                        thumbnailUrl = meta.thumbnailUrl,
                                        durationSeconds = meta.duration,
                                        positionMs = pos,
                                    )
                                    res.onSuccess {
                                        playerConnection.player.pause()
                                        android.widget.Toast.makeText(
                                            context,
                                            "Handed off to ${target.deviceName}",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                        onDismiss()
                                    }.onFailure { err ->
                                        android.widget.Toast.makeText(
                                            context,
                                            "Handoff failed: ${err.message}",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                isSearchingDesktop = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isSearchingDesktop) "Scanning…" else "To Desktop")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        enabled = currentMeta != null,
                        onClick = { showLyricCardSheet = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Lyric Card")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, playerConnection.player.audioSessionId)
                                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.equalizer),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("System EQ")
                    }
                }
            }
        }
    }
}
