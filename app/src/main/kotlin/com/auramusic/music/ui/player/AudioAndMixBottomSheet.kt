/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.constants.AudioOffload
import com.auramusic.music.constants.CrossfadeDurationKey
import com.auramusic.music.constants.CrossfadeEnabledKey
import com.auramusic.music.constants.CrossfadeGaplessKey
import com.auramusic.music.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioAndMixBottomSheet(
    onDismiss: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                AudioTelemetryPill(
                    crossfadeEnabled = crossfadeEnabled,
                    crossfadeSeconds = crossfadeDuration.roundToInt(),
                    speed = speed,
                    audioOffload = audioOffload,
                )
            }

            AudioMixCurveVisualizer(
                speed = speed,
                pitch = pitch,
                crossfadeEnabled = crossfadeEnabled,
            )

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

            // 3. AutoEQ & Audio Output / Effects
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

                Spacer(Modifier.height(4.dp))

                OutlinedButton(
                    onClick = {
                        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, playerConnection.player.audioSessionId)
                            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.equalizer),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.system_equalizer_autoeq))
                }
            }
        }
    }
}
