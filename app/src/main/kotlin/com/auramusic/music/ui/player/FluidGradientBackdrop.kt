/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FLUID_GRADIENT_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    layout(color) uniform half4 uColor1;
    layout(color) uniform half4 uColor2;
    layout(color) uniform half4 uColor3;
    layout(color) uniform half4 uColor4;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uResolution, float2(1.0));
        float t = uTime * 0.25;

        float2 p1 = float2(0.25 + 0.20 * sin(t * 1.1), 0.25 + 0.18 * cos(t * 0.9));
        float2 p2 = float2(0.75 + 0.18 * cos(t * 0.8), 0.30 + 0.20 * sin(t * 1.2));
        float2 p3 = float2(0.30 + 0.22 * cos(t * 1.0 + 1.5), 0.78 + 0.16 * sin(t * 0.7));
        float2 p4 = float2(0.72 + 0.18 * sin(t * 0.9 + 2.1), 0.75 + 0.18 * cos(t * 1.1));

        float w1 = exp(-3.2 * dot(uv - p1, uv - p1));
        float w2 = exp(-3.0 * dot(uv - p2, uv - p2));
        float w3 = exp(-2.8 * dot(uv - p3, uv - p3));
        float w4 = exp(-3.2 * dot(uv - p4, uv - p4));

        float total = w1 + w2 + w3 + w4 + 0.001;
        half4 col = (uColor1 * w1 + uColor2 * w2 + uColor3 * w3 + uColor4 * w4) / total;
        return half4(col.rgb, 1.0);
    }
"""

@Composable
fun FluidGradientBackdrop(
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    if (colors.isEmpty()) return

    val c1 = colors[0]
    val c2 = colors.getOrElse(1) { c1.copy(alpha = 0.85f) }
    val c3 = colors.getOrElse(2) { Color(0xFF121218) }
    val c4 = colors.getOrElse(3) { c2.copy(alpha = 0.7f) }

    val infiniteTransition = rememberInfiniteTransition(label = "fluidGradientTime")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fluidGradientPhase",
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslFluidGradientCanvas(
                phase = phase,
                c1 = c1,
                c2 = c2,
                c3 = c3,
                c4 = c4,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            FallbackFluidGradientCanvas(
                phase = phase,
                c1 = c1,
                c2 = c2,
                c3 = c3,
                c4 = c4,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle scrim for guaranteed text legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f)),
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslFluidGradientCanvas(
    phase: Float,
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(FLUID_GRADIENT_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier) {
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", phase * 4f)
        shader.setColorUniform("uColor1", c1.toArgb())
        shader.setColorUniform("uColor2", c2.toArgb())
        shader.setColorUniform("uColor3", c3.toArgb())
        shader.setColorUniform("uColor4", c4.toArgb())
        drawRect(brush = brush)
    }
}

@Composable
private fun FallbackFluidGradientCanvas(
    phase: Float,
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawRect(color = c3)

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val radius = (maxOf(w, h) * 0.85f).coerceAtLeast(1f)

        val p1 = Offset(
            x = w * (0.28f + 0.16f * sin(phase)),
            y = h * (0.26f + 0.14f * cos(phase * 0.9f)),
        )
        val p2 = Offset(
            x = w * (0.72f + 0.16f * cos(phase * 0.8f)),
            y = h * (0.34f + 0.16f * sin(phase * 1.1f)),
        )
        val p3 = Offset(
            x = w * (0.45f + 0.18f * sin(phase + 1.8f)),
            y = h * (0.76f + 0.14f * cos(phase * 0.7f)),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.85f), Color.Transparent),
                center = p1,
                radius = radius,
            ),
            radius = radius,
            center = p1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.75f), Color.Transparent),
                center = p2,
                radius = radius,
            ),
            radius = radius,
            center = p2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c4.copy(alpha = 0.65f), Color.Transparent),
                center = p3,
                radius = radius,
            ),
            radius = radius,
            center = p3,
        )
    }
}
