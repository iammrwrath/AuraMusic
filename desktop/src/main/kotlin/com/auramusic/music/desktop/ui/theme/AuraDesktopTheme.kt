package com.auramusic.music.desktop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalDesktopNothingTheme = staticCompositionLocalOf { true }

val AuraPrimary = Color(0xFFFF2E56)
val AuraPrimaryGlow = Color(0x40FF2E56)
val AuraSecondary = Color(0xFF8B5CF6)
val AuraAccentCyan = Color(0xFF00E5FF)
val AuraBackground = Color(0xFF09090B)
val AuraSurface = Color(0xFF111116)
val AuraSurfaceVariant = Color(0xFF181820)
val AuraSurfaceGlass = Color(0xDD14141B)
val AuraBorder = Color(0x1AFFFFFF)
val AuraBorderStrong = Color(0x33FFFFFF)
val AuraOnSurface = Color(0xFFF4F4F7)
val AuraOnSurfaceVariant = Color(0xFFA1A1AA)

val AuraNeonGradient = Brush.linearGradient(
    listOf(AuraPrimary, AuraSecondary)
)
val AuraSubtleGlassGradient = Brush.verticalGradient(
    listOf(Color(0xFF1A1A24), Color(0xFF101017))
)

val AuraDarkColorScheme = darkColorScheme(
    primary = AuraPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF38101A),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = AuraSecondary,
    onSecondary = Color.White,
    background = AuraBackground,
    onBackground = AuraOnSurface,
    surface = AuraSurface,
    onSurface = AuraOnSurface,
    surfaceVariant = AuraSurfaceVariant,
    onSurfaceVariant = AuraOnSurfaceVariant,
    error = Color(0xFFFF453A),
    onError = Color.Black,
)

private val DesktopDotMatrixTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 48.sp, letterSpacing = 1.5.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = 1.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 0.8.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.6.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.5.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.4.sp),
)

@Composable
fun AuraDesktopTheme(
    darkTheme: Boolean = true,
    pureBlack: Boolean = false,
    nothingMode: Boolean = true,
    accentColor: Color = AuraPrimary,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        !darkTheme -> lightColorScheme(
            primary = accentColor,
            onPrimary = Color.White,
            secondary = AuraSecondary,
            onSecondary = Color.White,
            background = Color(0xFFF6F6F9),
            onBackground = Color(0xFF111116),
            surface = Color.White,
            onSurface = Color(0xFF111116),
            surfaceVariant = Color(0xFFEAEAF0),
            onSurfaceVariant = Color(0xFF52525B),
            error = Color(0xFFD93025),
            onError = Color.White,
        )
        nothingMode || pureBlack -> darkColorScheme(
            primary = accentColor,
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF1F1F1F),
            onPrimaryContainer = Color.White,
            secondary = accentColor,
            onSecondary = Color.Black,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF141414),
            onSurfaceVariant = Color(0xFFAAAAAA),
            outlineVariant = Color(0xFF2B2B2B),
            error = Color(0xFFFF453A),
            onError = Color.Black,
        )
        else -> AuraDarkColorScheme.copy(primary = accentColor)
    }

    val typography = if (nothingMode) DesktopDotMatrixTypography else Typography()

    CompositionLocalProvider(LocalDesktopNothingTheme provides nothingMode) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

