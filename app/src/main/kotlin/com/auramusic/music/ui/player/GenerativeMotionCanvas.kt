/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val AURORA_AGSL_SHADER = """
    uniform float2 iResolution;
    uniform float iTime;
    layout(color) uniform float4 uColor1;
    layout(color) uniform float4 uColor2;
    layout(color) uniform float4 uColor3;
    layout(color) uniform float4 uColor4;

    float hash(float2 p) {
        return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float t = iTime * 0.35;

        // Smooth orbiting control points
        float2 p1 = float2(0.35 + 0.25 * cos(t), 0.35 + 0.18 * sin(t * 1.1));
        float2 p2 = float2(0.65 + 0.22 * sin(t * 0.85), 0.60 + 0.22 * cos(t * 0.9));
        float2 p3 = float2(0.50 + 0.28 * sin(t * 0.7 + 1.5), 0.30 + 0.20 * cos(t * 1.2));
        float2 p4 = float2(0.45 + 0.20 * cos(t * 0.6 + 2.4), 0.72 + 0.18 * sin(t * 0.8));

        float d1 = exp(-3.2 * dot(uv - p1, uv - p1));
        float d2 = exp(-2.8 * dot(uv - p2, uv - p2));
        float d3 = exp(-3.5 * dot(uv - p3, uv - p3));
        float d4 = exp(-3.0 * dot(uv - p4, uv - p4));

        float3 col = float3(0.02, 0.02, 0.03);
        col += uColor1.rgb * d1 * 0.72;
        col += uColor2.rgb * d2 * 0.65;
        col += uColor3.rgb * d3 * 0.55;
        col += uColor4.rgb * d4 * 0.45;

        // Subtle film grain to prevent gradient banding
        float grain = (hash(fragCoord + fract(iTime) * 100.0) - 0.5) * 0.018;
        col = clamp(col + grain, 0.0, 1.0);

        return half4(half3(col), 1.0);
    }
"""

/**
 * Procedural generative motion background derived from album artwork colors.
 * Uses an AGSL RuntimeShader on Android 13+ (API 33+) and a zero-allocation
 * Canvas fallback on older versions, with smooth velocity damping on play/pause.
 */
@Composable
fun GenerativeMotionCanvas(
    colors: List<Color>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val themeFallback = MaterialTheme.colorScheme.primary
    val themeSecondary = MaterialTheme.colorScheme.secondary
    val themeTertiary = MaterialTheme.colorScheme.tertiary

    val palette = remember(colors, themeFallback, themeSecondary, themeTertiary) {
        when {
            colors.size >= 3 -> colors
            colors.size == 2 -> listOf(colors[0], colors[1], themeTertiary)
            colors.size == 1 -> listOf(colors[0], themeSecondary, themeTertiary)
            else -> listOf(themeFallback, themeSecondary, themeTertiary)
        }
    }

    val primaryColor = palette[0]
    val secondaryColor = palette[1]
    val tertiaryColor = palette.getOrElse(2) { palette[0] }
    val accentColor = palette.getOrElse(3) { secondaryColor }

    // Smoothly damped time accumulator: slows down on pause without jumping to 0f
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var speed = if (latestIsPlaying) 1.0f else 0.25f
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetSpeed = if (latestIsPlaying) 1.0f else 0.25f
                    speed += (targetSpeed - speed) * (dt * 4f).coerceAtMost(1f)
                    elapsedSeconds += dt * speed
                }
                lastNanos = frameNanos
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AuroraShaderCanvas(
            elapsedSeconds = elapsedSeconds,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            tertiaryColor = tertiaryColor,
            accentColor = accentColor,
            modifier = modifier,
        )
    } else {
        FallbackMotionCanvas(
            elapsedSeconds = elapsedSeconds,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            tertiaryColor = tertiaryColor,
            accentColor = accentColor,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AuroraShaderCanvas(
    elapsedSeconds: Float,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(AURORA_AGSL_SHADER) }
    val shaderBrush = remember(shader) { ShaderBrush(shader) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", elapsedSeconds)
        shader.setColorUniform("uColor1", primaryColor.toArgb())
        shader.setColorUniform("uColor2", secondaryColor.toArgb())
        shader.setColorUniform("uColor3", tertiaryColor.toArgb())
        shader.setColorUniform("uColor4", accentColor.toArgb())
        drawRect(brush = shaderBrush)
    }
}

@Composable
private fun FallbackMotionCanvas(
    elapsedSeconds: Float,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val bgColors = remember(primaryColor, secondaryColor) {
        listOf(
            primaryColor.copy(alpha = 0.45f),
            Color.Black.copy(alpha = 0.85f),
            secondaryColor.copy(alpha = 0.35f),
            Color.Black,
        )
    }
    val blob1Colors = remember(primaryColor) {
        listOf(primaryColor.copy(alpha = 0.55f), Color.Transparent)
    }
    val blob2Colors = remember(secondaryColor) {
        listOf(secondaryColor.copy(alpha = 0.48f), Color.Transparent)
    }
    val blob3Colors = remember(tertiaryColor) {
        listOf(tertiaryColor.copy(alpha = 0.40f), Color.Transparent)
    }
    val blob4Colors = remember(accentColor) {
        listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            drawRect(brush = Brush.verticalGradient(colors = bgColors))
            if (width <= 0f || height <= 0f) return@Canvas
            val minDim = minOf(width, height).coerceAtLeast(1f)

            val angle1 = (elapsedSeconds * (2f * PI.toFloat() / 16f))
            val angle2 = -(elapsedSeconds * (2f * PI.toFloat() / 21.6f))
            val breathingScale = 1.0f + 0.15f * sin(elapsedSeconds * (PI.toFloat() / 2f))

            val center1 = Offset(
                x = width * 0.35f + cos(angle1) * (width * 0.25f),
                y = height * 0.35f + sin(angle1) * (height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob1Colors,
                    center = center1,
                    radius = minDim * 0.72f * breathingScale,
                ),
                center = center1,
                radius = minDim * 0.72f * breathingScale,
            )

            val center2 = Offset(
                x = width * 0.65f + sin(angle2) * (width * 0.22f),
                y = height * 0.60f + cos(angle2) * (height * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob2Colors,
                    center = center2,
                    radius = minDim * 0.78f * (2.0f - breathingScale),
                ),
                center = center2,
                radius = minDim * 0.78f * (2.0f - breathingScale),
            )

            val center3 = Offset(
                x = width * 0.50f + sin(angle1 * 0.7f + 1.5f) * (width * 0.28f),
                y = height * 0.30f + cos(angle2 * 0.8f) * (height * 0.20f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob3Colors,
                    center = center3,
                    radius = minDim * 0.65f,
                ),
                center = center3,
                radius = minDim * 0.65f,
            )

            val center4 = Offset(
                x = width * 0.45f + cos(angle2 * 0.6f + 2.4f) * (width * 0.20f),
                y = height * 0.72f + sin(angle1 * 0.8f) * (height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob4Colors,
                    center = center4,
                    radius = minDim * 0.60f * breathingScale,
                ),
                center = center4,
                radius = minDim * 0.60f * breathingScale,
            )
        }
    }
}
