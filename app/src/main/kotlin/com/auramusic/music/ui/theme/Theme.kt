/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.auramusic.music.constants.AppFont

val DefaultThemeColor = Color(0xFFE5D08F)
val NothingThemeColor = Color(0xFFE5D08F)

val LocalNothingTheme = staticCompositionLocalOf { true }
val LocalAppFont = staticCompositionLocalOf { AppFont.NOTHING_HYBRID }

@Composable
fun MetrolistTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    nothingTheme: Boolean = false,
    appFont: AppFont = AppFont.NOTHING_HYBRID,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val effectiveThemeColor = if (nothingTheme) NothingThemeColor else themeColor
    // Determine if system dynamic colors should be used (Android S+ and default theme color)
    val useSystemDynamicColor = (!nothingTheme && effectiveThemeColor == DefaultThemeColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

    // Select the appropriate color scheme generation method
    val baseColorScheme = if (useSystemDynamicColor) {
        // Use standard Material 3 dynamic color functions for system wallpaper colors
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        // Use materialKolor only when a specific seed color is provided
        rememberDynamicColorScheme(
            seedColor = effectiveThemeColor,
            isDark = if (nothingTheme) true else darkTheme,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = PaletteStyle.TonalSpot
        )
    }

    // Apply Nothing OS minimal palette or pureBlack modification
    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme, nothingTheme) {
        if (nothingTheme) {
            baseColorScheme.copy(
                primary = Color(0xFFE5D08F),
                onPrimary = Color(0xFF121212),
                primaryContainer = Color(0xFF2B2516),
                onPrimaryContainer = Color(0xFFF5E6B8),
                secondary = Color(0xFFD4D4D8),
                onSecondary = Color(0xFF141414),
                secondaryContainer = Color(0xFF222224),
                onSecondaryContainer = Color(0xFFEAEAEA),
                tertiary = Color(0xFFA1A1AA),
                onTertiary = Color(0xFF141414),
                tertiaryContainer = Color(0xFF1E1E20),
                onTertiaryContainer = Color(0xFFE4E4E7),
                surface = Color.Black,
                onSurface = Color(0xFFEEEEEE),
                background = Color.Black,
                onBackground = Color(0xFFEEEEEE),
                surfaceVariant = Color(0xFF141414),
                onSurfaceVariant = Color(0xFFB0B0B0),
                surfaceContainerLowest = Color(0xFF060606),
                surfaceContainerLow = Color(0xFF0D0D0D),
                surfaceContainer = Color(0xFF121212),
                surfaceContainerHigh = Color(0xFF1A1A1A),
                surfaceContainerHighest = Color(0xFF242424),
                surfaceTint = Color.Transparent,
                inverseSurface = Color(0xFFEEEEEE),
                inverseOnSurface = Color(0xFF121212),
                inversePrimary = Color(0xFFE5D08F),
                outline = Color(0xFF2E2E2E),
                outlineVariant = Color(0xFF1F1F1F),
            )
        } else if (darkTheme && pureBlack) {
            baseColorScheme.pureBlack(true)
        } else {
            baseColorScheme
        }
    }

    val defaultTypography = MaterialTheme.typography
    val typography = remember(nothingTheme, appFont, defaultTypography) {
        when {
            nothingTheme && appFont == AppFont.GEIST -> GeistTypography
            nothingTheme -> NothingTypography
            appFont == AppFont.GEIST -> GeistTypography
            appFont == AppFont.NOTHING_HYBRID -> NothingTypography
            else -> defaultTypography
        }
    }

    CompositionLocalProvider(
        LocalNothingTheme provides nothingTheme,
        LocalAppFont provides appFont,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}

fun Bitmap.extractThemeColor(): Color = Color(
    Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .rankedColors(1, DefaultThemeColor.toArgb())
        .first()
)

internal fun Palette.rankedColors(
    desiredColorCount: Int,
    fallbackColor: Int,
): List<Int> = Score.score(
    swatches.associate { it.rgb to it.population },
    desiredColorCount,
    fallbackColor,
    true,
)

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
