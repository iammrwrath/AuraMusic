package com.auramusic.music.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin

/**
 * Hardware-inspired segmented LED / Dot-Matrix waveform scrubber.
 * Supports tap-to-seek and horizontal drag-to-scrub with tactile haptic feedback.
 */
@Composable
fun DotMatrixWaveformScrubber(
    progress: Float,
    onSeek: (Float) -> Unit,
    seedKey: String,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
    barCount: Int = 36,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val clampedProgress = progress.coerceIn(0f, 1f)

    // Deterministic organic waveform heights per track ID
    val amplitudes = remember(seedKey, barCount) {
        val hash = seedKey.hashCode()
        List(barCount) { idx ->
            val wave = abs(sin((idx + 1) * 0.45 + (hash % 17) * 0.31)).toFloat()
            (0.24f + wave * 0.76f).coerceIn(0.22f, 1f)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(onSeek) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeek(fraction)
                }
            }
            .pointerInput(onSeek) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeek(fraction)
                }
            }
    ) {
        val gap = 3.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
        val activeIndex = (clampedProgress * barCount).toInt()

        amplitudes.forEachIndexed { index, amp ->
            val barHeight = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = index * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            val isPlayed = index <= activeIndex

            drawRoundRect(
                color = if (isPlayed) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/**
 * Compact monospace audiophile telemetry pill showing active audio pipeline status.
 */
@Composable
fun AudioTelemetryPill(
    crossfadeEnabled: Boolean,
    crossfadeSeconds: Int,
    speed: Float,
    audioOffload: Boolean,
    modifier: Modifier = Modifier,
) {
    val parts = buildList {
        add(if (audioOffload) "OFFLOAD" else "PCM")
        if (crossfadeEnabled) add("AUTOMIX ${crossfadeSeconds}s")
        if (abs(speed - 1.0f) > 0.01f) add(String.format("%.2fx", speed))
    }
    val label = parts.joinToString(" • ")

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * Live mini-visualizer of the active Audio & Mix curve (Speed/Pitch/Crossfade telemetry).
 */
@Composable
fun AudioMixCurveVisualizer(
    speed: Float,
    pitch: Float,
    crossfadeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val bands = remember(speed, pitch, crossfadeEnabled) {
        List(16) { i ->
            val base = 0.35f + 0.35f * abs(sin((i + 1) * 0.55 * speed + pitch)).toFloat()
            if (crossfadeEnabled) (base * 1.15f).coerceAtMost(1f) else base.coerceIn(0.2f, 0.9f)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(trackBg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (bands.size - 1)) / bands.size).coerceAtLeast(3f)
        bands.forEachIndexed { i, amp ->
            val h = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val y = size.height - h
            drawRoundRect(
                color = primary.copy(alpha = 0.45f + amp * 0.55f),
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
