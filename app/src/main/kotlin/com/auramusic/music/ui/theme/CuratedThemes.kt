/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.auramusic.music.constants.ThemePreset

data class ThemePreviewSwatches(
    val background: Color,
    val card: Color,
    val primary: Color,
    val secondary: Color,
)

/**
 * Hand-tuned, authentic Material 3 ColorSchemes for the most popular community & audiophile themes.
 */
object CuratedThemes {

    fun previewSwatches(preset: ThemePreset, dynamicPrimary: Color): ThemePreviewSwatches = when (preset) {
        ThemePreset.DYNAMIC -> ThemePreviewSwatches(
            background = Color(0xFF141318),
            card = Color(0xFF22202A),
            primary = dynamicPrimary,
            secondary = dynamicPrimary.copy(alpha = 0.65f),
        )
        ThemePreset.NOTHING_OS -> ThemePreviewSwatches(
            background = Color(0xFF000000),
            card = Color(0xFF141414),
            primary = Color(0xFFD71921),
            secondary = Color(0xFFEAEAEA),
        )
        ThemePreset.CATPPUCCIN_MOCHA -> ThemePreviewSwatches(
            background = Color(0xFF1E1E2E),
            card = Color(0xFF313244),
            primary = Color(0xFFCBA6F7),
            secondary = Color(0xFFF5C2E7),
        )
        ThemePreset.NORD -> ThemePreviewSwatches(
            background = Color(0xFF2E3440),
            card = Color(0xFF3B4252),
            primary = Color(0xFF88C0D0),
            secondary = Color(0xFF81A1C1),
        )
        ThemePreset.TOKYO_NIGHT -> ThemePreviewSwatches(
            background = Color(0xFF1A1B26),
            card = Color(0xFF24283B),
            primary = Color(0xFF7AA2F7),
            secondary = Color(0xFFBB9AF7),
        )
        ThemePreset.DRACULA -> ThemePreviewSwatches(
            background = Color(0xFF282A36),
            card = Color(0xFF44475A),
            primary = Color(0xFFBD93F9),
            secondary = Color(0xFFFF79C6),
        )
        ThemePreset.GRUVBOX -> ThemePreviewSwatches(
            background = Color(0xFF282828),
            card = Color(0xFF3C3836),
            primary = Color(0xFFFE8019),
            secondary = Color(0xFFFABD2F),
        )
        ThemePreset.ROSE_PINE -> ThemePreviewSwatches(
            background = Color(0xFF191724),
            card = Color(0xFF26233A),
            primary = Color(0xFFEBBCBA),
            secondary = Color(0xFFC4A7E7),
        )
        ThemePreset.SPOTIFY_OLED -> ThemePreviewSwatches(
            background = Color(0xFF08080A),
            card = Color(0xFF16181A),
            primary = Color(0xFF1DB954),
            secondary = Color(0xFF1ED760),
        )
        ThemePreset.APPLE_CRIMSON -> ThemePreviewSwatches(
            background = Color(0xFF060608),
            card = Color(0xFF161519),
            primary = Color(0xFFFA243C),
            secondary = Color(0xFFFF5E73),
        )
        ThemePreset.MONOCHROME -> ThemePreviewSwatches(
            background = Color(0xFF000000),
            card = Color(0xFF151515),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFA1A1AA),
        )
        ThemePreset.CYBERPUNK -> ThemePreviewSwatches(
            background = Color(0xFF0D071A),
            card = Color(0xFF1B1033),
            primary = Color(0xFFFF2A85),
            secondary = Color(0xFF00F0FF),
        )
    }

    fun colorSchemeFor(preset: ThemePreset, pureBlack: Boolean): ColorScheme? {
        val scheme = when (preset) {
            ThemePreset.DYNAMIC, ThemePreset.NOTHING_OS -> return null

            ThemePreset.CATPPUCCIN_MOCHA -> buildCuratedDarkScheme(
                primary = Color(0xFFCBA6F7),
                onPrimary = Color(0xFF1E1E2E),
                primaryContainer = Color(0xFF3F3356),
                onPrimaryContainer = Color(0xFFF5E0DC),
                secondary = Color(0xFFF5C2E7),
                onSecondary = Color(0xFF1E1E2E),
                secondaryContainer = Color(0xFF3B2F44),
                onSecondaryContainer = Color(0xFFF5C2E7),
                tertiary = Color(0xFF94E2D5),
                bg = Color(0xFF1E1E2E),
                surfaceLow = Color(0xFF181825),
                surfaceMed = Color(0xFF242437),
                surfaceHigh = Color(0xFF313244),
                surfaceHighest = Color(0xFF45475A),
                onSurface = Color(0xFFCDD6F4),
                onSurfaceVariant = Color(0xFFA6ADC8),
                outline = Color(0xFF585B70),
                outlineVariant = Color(0xFF313244),
            )

            ThemePreset.NORD -> buildCuratedDarkScheme(
                primary = Color(0xFF88C0D0),
                onPrimary = Color(0xFF2E3440),
                primaryContainer = Color(0xFF354B59),
                onPrimaryContainer = Color(0xFFD8DEE9),
                secondary = Color(0xFF81A1C1),
                onSecondary = Color(0xFF2E3440),
                secondaryContainer = Color(0xFF3B4759),
                onSecondaryContainer = Color(0xFFE5E9F0),
                tertiary = Color(0xFFA3BE8C),
                bg = Color(0xFF2E3440),
                surfaceLow = Color(0xFF272C36),
                surfaceMed = Color(0xFF343B48),
                surfaceHigh = Color(0xFF3B4252),
                surfaceHighest = Color(0xFF4C566A),
                onSurface = Color(0xFFECEFF4),
                onSurfaceVariant = Color(0xFFD8DEE9),
                outline = Color(0xFF4C566A),
                outlineVariant = Color(0xFF3B4252),
            )

            ThemePreset.TOKYO_NIGHT -> buildCuratedDarkScheme(
                primary = Color(0xFF7AA2F7),
                onPrimary = Color(0xFF15161E),
                primaryContainer = Color(0xFF283457),
                onPrimaryContainer = Color(0xFFC0CAF5),
                secondary = Color(0xFFBB9AF7),
                onSecondary = Color(0xFF15161E),
                secondaryContainer = Color(0xFF342B4F),
                onSecondaryContainer = Color(0xFFDCD3FF),
                tertiary = Color(0xFF7DCFFF),
                bg = Color(0xFF1A1B26),
                surfaceLow = Color(0xFF16161E),
                surfaceMed = Color(0xFF1F2335),
                surfaceHigh = Color(0xFF24283B),
                surfaceHighest = Color(0xFF333B57),
                onSurface = Color(0xFFC0CAF5),
                onSurfaceVariant = Color(0xFF9AA5CE),
                outline = Color(0xFF414868),
                outlineVariant = Color(0xFF292E42),
            )

            ThemePreset.DRACULA -> buildCuratedDarkScheme(
                primary = Color(0xFFBD93F9),
                onPrimary = Color(0xFF1E1F29),
                primaryContainer = Color(0xFF41355C),
                onPrimaryContainer = Color(0xFFF8F8F2),
                secondary = Color(0xFFFF79C6),
                onSecondary = Color(0xFF1E1F29),
                secondaryContainer = Color(0xFF522D47),
                onSecondaryContainer = Color(0xFFFFD6EE),
                tertiary = Color(0xFF50FA7B),
                bg = Color(0xFF282A36),
                surfaceLow = Color(0xFF21222C),
                surfaceMed = Color(0xFF2F3241),
                surfaceHigh = Color(0xFF3A3E50),
                surfaceHighest = Color(0xFF44475A),
                onSurface = Color(0xFFF8F8F2),
                onSurfaceVariant = Color(0xFFB4B9D6),
                outline = Color(0xFF6272A4),
                outlineVariant = Color(0xFF44475A),
            )

            ThemePreset.GRUVBOX -> buildCuratedDarkScheme(
                primary = Color(0xFFFE8019),
                onPrimary = Color(0xFF1D2021),
                primaryContainer = Color(0xFF573317),
                onPrimaryContainer = Color(0xFFFBF1C7),
                secondary = Color(0xFFFABD2F),
                onSecondary = Color(0xFF1D2021),
                secondaryContainer = Color(0xFF52411B),
                onSecondaryContainer = Color(0xFFFBF1C7),
                tertiary = Color(0xFFB8BB26),
                bg = Color(0xFF282828),
                surfaceLow = Color(0xFF1D2021),
                surfaceMed = Color(0xFF32302F),
                surfaceHigh = Color(0xFF3C3836),
                surfaceHighest = Color(0xFF504945),
                onSurface = Color(0xFFEBDBB2),
                onSurfaceVariant = Color(0xFFBDAE93),
                outline = Color(0xFF665C54),
                outlineVariant = Color(0xFF3C3836),
            )

            ThemePreset.ROSE_PINE -> buildCuratedDarkScheme(
                primary = Color(0xFFEBBCBA),
                onPrimary = Color(0xFF191724),
                primaryContainer = Color(0xFF4A353D),
                onPrimaryContainer = Color(0xFFE0DEF4),
                secondary = Color(0xFFC4A7E7),
                onSecondary = Color(0xFF191724),
                secondaryContainer = Color(0xFF3B304D),
                onSecondaryContainer = Color(0xFFE0DEF4),
                tertiary = Color(0xFF9CCFD8),
                bg = Color(0xFF191724),
                surfaceLow = Color(0xFF15131E),
                surfaceMed = Color(0xFF1F1D2E),
                surfaceHigh = Color(0xFF26233A),
                surfaceHighest = Color(0xFF35314F),
                onSurface = Color(0xFFE0DEF4),
                onSurfaceVariant = Color(0xFF908CAA),
                outline = Color(0xFF524F67),
                outlineVariant = Color(0xFF26233A),
            )

            ThemePreset.SPOTIFY_OLED -> buildCuratedDarkScheme(
                primary = Color(0xFF1DB954),
                onPrimary = Color(0xFF000000),
                primaryContainer = Color(0xFF123B22),
                onPrimaryContainer = Color(0xFFC5FCD7),
                secondary = Color(0xFF1ED760),
                onSecondary = Color(0xFF000000),
                secondaryContainer = Color(0xFF182A1F),
                onSecondaryContainer = Color(0xFFD8FDE4),
                tertiary = Color(0xFFB3B3B3),
                bg = Color(0xFF08080A),
                surfaceLow = Color(0xFF0E0F11),
                surfaceMed = Color(0xFF141619),
                surfaceHigh = Color(0xFF1B1E22),
                surfaceHighest = Color(0xFF262A30),
                onSurface = Color(0xFFFFFFFF),
                onSurfaceVariant = Color(0xFFA7ACB4),
                outline = Color(0xFF333840),
                outlineVariant = Color(0xFF1F2227),
            )

            ThemePreset.APPLE_CRIMSON -> buildCuratedDarkScheme(
                primary = Color(0xFFFA243C),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF4D101B),
                onPrimaryContainer = Color(0xFFFFD9DE),
                secondary = Color(0xFFFF5E73),
                onSecondary = Color(0xFF1A0509),
                secondaryContainer = Color(0xFF38121B),
                onSecondaryContainer = Color(0xFFFFD9DE),
                tertiary = Color(0xFFFF8A9B),
                bg = Color(0xFF060608),
                surfaceLow = Color(0xFF0E0D11),
                surfaceMed = Color(0xFF16151B),
                surfaceHigh = Color(0xFF1F1D26),
                surfaceHighest = Color(0xFF2B2833),
                onSurface = Color(0xFFFAFAFC),
                onSurfaceVariant = Color(0xFFABA9B6),
                outline = Color(0xFF383542),
                outlineVariant = Color(0xFF22202A),
            )

            ThemePreset.MONOCHROME -> buildCuratedDarkScheme(
                primary = Color(0xFFFFFFFF),
                onPrimary = Color(0xFF000000),
                primaryContainer = Color(0xFF2A2A2A),
                onPrimaryContainer = Color(0xFFFFFFFF),
                secondary = Color(0xFFD4D4D8),
                onSecondary = Color(0xFF000000),
                secondaryContainer = Color(0xFF222222),
                onSecondaryContainer = Color(0xFFF4F4F5),
                tertiary = Color(0xFFA1A1AA),
                bg = Color(0xFF000000),
                surfaceLow = Color(0xFF0A0A0A),
                surfaceMed = Color(0xFF121212),
                surfaceHigh = Color(0xFF1A1A1A),
                surfaceHighest = Color(0xFF262626),
                onSurface = Color(0xFFFFFFFF),
                onSurfaceVariant = Color(0xFFA1A1AA),
                outline = Color(0xFF3F3F46),
                outlineVariant = Color(0xFF27272A),
            )

            ThemePreset.CYBERPUNK -> buildCuratedDarkScheme(
                primary = Color(0xFFFF2A85),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF4F1031),
                onPrimaryContainer = Color(0xFFFFD6E8),
                secondary = Color(0xFF00F0FF),
                onSecondary = Color(0xFF071A1D),
                secondaryContainer = Color(0xFF0E3642),
                onSecondaryContainer = Color(0xFFCFFBFF),
                tertiary = Color(0xFFB56BFF),
                bg = Color(0xFF0D071A),
                surfaceLow = Color(0xFF120A24),
                surfaceMed = Color(0xFF1A0F33),
                surfaceHigh = Color(0xFF231542),
                surfaceHighest = Color(0xFF311E59),
                onSurface = Color(0xFFF5EEFF),
                onSurfaceVariant = Color(0xFFBAAAD9),
                outline = Color(0xFF4A3573),
                outlineVariant = Color(0xFF2A1C4A),
            )
        }

        return if (pureBlack) scheme.pureBlack(true) else scheme
    }

    private fun buildCuratedDarkScheme(
        primary: Color,
        onPrimary: Color,
        primaryContainer: Color,
        onPrimaryContainer: Color,
        secondary: Color,
        onSecondary: Color,
        secondaryContainer: Color,
        onSecondaryContainer: Color,
        tertiary: Color,
        bg: Color,
        surfaceLow: Color,
        surfaceMed: Color,
        surfaceHigh: Color,
        surfaceHighest: Color,
        onSurface: Color,
        onSurfaceVariant: Color,
        outline: Color,
        outlineVariant: Color,
    ): ColorScheme = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onPrimary,
        tertiaryContainer = surfaceHigh,
        onTertiaryContainer = onSurface,
        background = bg,
        onBackground = onSurface,
        surface = bg,
        onSurface = onSurface,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceMed,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        surfaceTint = Color.Transparent,
        outline = outline,
        outlineVariant = outlineVariant,
    )
}
