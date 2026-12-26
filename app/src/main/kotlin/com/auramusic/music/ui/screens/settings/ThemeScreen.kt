package com.auramusic.music.ui.screens.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.auramusic.music.LocalPlayerAwareWindowInsets
import com.auramusic.music.R
import com.auramusic.music.constants.AppFont
import com.auramusic.music.constants.AppFontKey
import com.auramusic.music.constants.DarkModeKey
import com.auramusic.music.constants.DynamicThemeKey
import com.auramusic.music.constants.NothingThemeKey
import com.auramusic.music.constants.PureBlackKey
import com.auramusic.music.constants.PureBlackMiniPlayerKey
import com.auramusic.music.constants.SelectedThemeColorKey
import com.auramusic.music.constants.ThemePreset
import com.auramusic.music.constants.ThemePresetKey
import com.auramusic.music.ui.theme.CuratedThemes
import com.auramusic.music.ui.theme.DefaultThemeColor
import com.auramusic.music.ui.theme.MetrolistTheme
import com.auramusic.music.ui.theme.geistFontFamily
import com.auramusic.music.ui.theme.ndotFontFamily
import com.auramusic.music.utils.rememberEnumPreference
import com.auramusic.music.utils.rememberPreference
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

data class ThemePalette(
    val nameRes: Int,
    val seedColor: Color,
)

val PaletteColors = listOf(
    ThemePalette(R.string.palette_dynamic, Color.Transparent),
    ThemePalette(R.string.palette_nothing_red, Color(0xFFD71921)),
    ThemePalette(R.string.palette_crimson, Color(0xFFEC5464)),
    ThemePalette(R.string.palette_rose, Color(0xFFD81B60)),
    ThemePalette(R.string.palette_purple, Color(0xFF8E24AA)),
    ThemePalette(R.string.palette_deep_purple, Color(0xFF5E35B1)),
    ThemePalette(R.string.palette_indigo, Color(0xFF3949AB)),
    ThemePalette(R.string.palette_blue, Color(0xFF1E88E5)),
    ThemePalette(R.string.palette_sky_blue, Color(0xFF039BE5)),
    ThemePalette(R.string.palette_cyan, Color(0xFF00ACC1)),
    ThemePalette(R.string.palette_teal, Color(0xFF00897B)),
    ThemePalette(R.string.palette_green, Color(0xFF43A047)),
    ThemePalette(R.string.palette_light_green, Color(0xFF7CB342)),
    ThemePalette(R.string.palette_lime, Color(0xFFC0CA33)),
    ThemePalette(R.string.palette_yellow, Color(0xFFFDD835)),
    ThemePalette(R.string.palette_amber, Color(0xFFFFB300)),
    ThemePalette(R.string.palette_orange, Color(0xFFFB8C00)),
    ThemePalette(R.string.palette_deep_orange, Color(0xFFF4511E)),
    ThemePalette(R.string.palette_brown, Color(0xFF6D4C41)),
    ThemePalette(R.string.palette_grey, Color(0xFF757575)),
    ThemePalette(R.string.palette_blue_grey, Color(0xFF546E7A)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeScreen(
    navController: NavController,
) {
    val haptic = LocalHapticFeedback.current
    val (darkMode, onDarkModeChange) = rememberEnumPreference(DarkModeKey, DarkMode.AUTO)
    val (pureBlack, onPureBlackChangeRaw) = rememberPreference(PureBlackKey, defaultValue = false)
    val (_, onPureBlackMiniPlayerChange) = rememberPreference(PureBlackMiniPlayerKey, defaultValue = false)
    val (selectedThemeColorInt, onSelectedThemeColorChange) = rememberPreference(
        SelectedThemeColorKey,
        DefaultThemeColor.toArgb(),
    )
    val (_, onDynamicThemeChange) = rememberPreference(DynamicThemeKey, defaultValue = true)
    val (nothingTheme, onNothingThemeChangeRaw) = rememberPreference(NothingThemeKey, defaultValue = true)
    val (themePresetName, onThemePresetChangeRaw) = rememberPreference(
        ThemePresetKey,
        defaultValue = if (nothingTheme) ThemePreset.NOTHING_OS.name else ThemePreset.DYNAMIC.name,
    )
    val (appFontName, onAppFontChangeRaw) = rememberPreference(AppFontKey, defaultValue = AppFont.NOTHING_HYBRID.name)

    val selectedThemeColor = Color(selectedThemeColorInt)
    val selectedPreset = remember(themePresetName) { ThemePreset.fromName(themePresetName) }
    val appFont = remember(appFontName) { AppFont.fromName(appFontName) }

    val onPureBlackChange: (Boolean) -> Unit = { enabled ->
        onPureBlackChangeRaw(enabled)
        onPureBlackMiniPlayerChange(enabled)
    }

    val handlePresetSelect: (ThemePreset) -> Unit = { preset ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onThemePresetChangeRaw(preset.name)
        val isNothing = preset == ThemePreset.NOTHING_OS
        onNothingThemeChangeRaw(isNothing)
        if (isNothing) {
            onDarkModeChange(DarkMode.ON)
            onPureBlackChange(true)
        } else if (preset.forceDark) {
            onDarkModeChange(DarkMode.ON)
        }
    }

    val handleColorSelection: (Color) -> Unit = { color ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSelectedThemeColorChange(color.toArgb())
        val isDynamicColor = color == DefaultThemeColor
        onDynamicThemeChange(isDynamicColor)
        if (selectedPreset != ThemePreset.DYNAMIC) {
            onThemePresetChangeRaw(ThemePreset.DYNAMIC.name)
            onNothingThemeChangeRaw(false)
        }
    }

    val isSystemDark = isSystemInDarkTheme()
    val effectiveDark = if (selectedPreset.forceDark) true else when (darkMode) {
        DarkMode.ON -> true
        DarkMode.OFF -> false
        DarkMode.AUTO -> isSystemDark
    }

    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.theme_colors),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = insets.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Live Interactive Mini-App Theme Preview Card
            item(key = "theme_live_preview") {
                LiveThemePreviewCard(
                    preset = selectedPreset,
                    darkTheme = effectiveDark,
                    pureBlack = pureBlack,
                    themeColor = selectedThemeColor,
                    appFont = appFont,
                )
            }

            // 2. Curated Theme Gallery (12 Most Popular Themes in 2-Column Grid)
            item(key = "theme_gallery_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Curated Themes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Popular community, audiophile & OLED palettes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val presetRows = ThemePreset.entries.chunked(2)
            items(presetRows.size, key = { "preset_row_$it" }) { rowIdx ->
                val rowItems = presetRows[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { preset ->
                        ThemePresetCard(
                            preset = preset,
                            selected = selectedPreset == preset,
                            dynamicAccent = MaterialTheme.colorScheme.primary,
                            onClick = { handlePresetSelect(preset) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            // 3. Appearance Mode (Auto | Light | Dark | Pure OLED)
            item(key = "theme_mode_section") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.theme_mode),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModePill(
                                label = "Auto",
                                selected = darkMode == DarkMode.AUTO && !pureBlack && !selectedPreset.forceDark,
                                onClick = {
                                    if (selectedPreset.forceDark) {
                                        onThemePresetChangeRaw(ThemePreset.DYNAMIC.name)
                                        onNothingThemeChangeRaw(false)
                                    }
                                    onDarkModeChange(DarkMode.AUTO)
                                    onPureBlackChange(false)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ModePill(
                                label = "Light",
                                selected = darkMode == DarkMode.OFF && !selectedPreset.forceDark,
                                onClick = {
                                    if (selectedPreset.forceDark) {
                                        onThemePresetChangeRaw(ThemePreset.DYNAMIC.name)
                                        onNothingThemeChangeRaw(false)
                                    }
                                    onDarkModeChange(DarkMode.OFF)
                                    onPureBlackChange(false)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ModePill(
                                label = "Dark",
                                selected = (darkMode == DarkMode.ON || selectedPreset.forceDark) && !pureBlack,
                                onClick = {
                                    onDarkModeChange(DarkMode.ON)
                                    onPureBlackChange(false)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ModePill(
                                label = "OLED",
                                selected = pureBlack,
                                onClick = {
                                    onDarkModeChange(DarkMode.ON)
                                    onPureBlackChange(true)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 4. Typography (clean single-line pills)
            item(key = "theme_font_section") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "App Font",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                AppFont.SYSTEM to "System",
                                AppFont.GEIST to "Geist",
                                AppFont.NOTHING_HYBRID to "NDot",
                            ).forEach { (fontOption, shortLabel) ->
                                val isSelected = appFont == fontOption
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAppFontChangeRaw(fontOption.name)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 11.dp),
                                    ) {
                                        Text(
                                            text = shortLabel,
                                            fontFamily = when (fontOption) {
                                                AppFont.GEIST -> geistFontFamily
                                                AppFont.NOTHING_HYBRID -> ndotFontFamily
                                                AppFont.SYSTEM -> null
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Custom Material You Accent Seed Picker
            item(key = "theme_custom_accent") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Custom Material You Accent",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val context = LocalContext.current
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(PaletteColors) { palette ->
                                val isDynamicSentinel = palette.seedColor == Color.Transparent
                                val targetColor = if (isDynamicSentinel) DefaultThemeColor else palette.seedColor
                                val isSelected = selectedPreset == ThemePreset.DYNAMIC &&
                                    selectedThemeColor == targetColor

                                val previewScheme = if (isDynamicSentinel && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                                } else {
                                    rememberDynamicColorScheme(
                                        seedColor = targetColor,
                                        isDark = effectiveDark,
                                        style = PaletteStyle.TonalSpot,
                                    )
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            },
                                            shape = CircleShape,
                                        )
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .clickable { handleColorSelection(targetColor) },
                                ) {
                                    if (isDynamicSentinel) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.palette),
                                                contentDescription = "Dynamic Wallpaper",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    } else {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawArc(
                                                color = previewScheme.primary,
                                                startAngle = 180f,
                                                sweepAngle = 180f,
                                                useCenter = true,
                                                size = Size(size.width, size.height),
                                                topLeft = Offset.Zero,
                                            )
                                            drawArc(
                                                color = previewScheme.secondaryContainer,
                                                startAngle = 0f,
                                                sweepAngle = 90f,
                                                useCenter = true,
                                                size = Size(size.width, size.height),
                                                topLeft = Offset.Zero,
                                            )
                                            drawArc(
                                                color = previewScheme.tertiaryContainer,
                                                startAngle = 90f,
                                                sweepAngle = 90f,
                                                useCenter = true,
                                                size = Size(size.width, size.height),
                                                topLeft = Offset.Zero,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    preset: ThemePreset,
    darkTheme: Boolean,
    pureBlack: Boolean,
    themeColor: Color,
    appFont: AppFont,
) {
    MetrolistTheme(
        darkTheme = darkTheme,
        pureBlack = pureBlack,
        themeColor = themeColor,
        nothingTheme = preset == ThemePreset.NOTHING_OS,
        themePreset = preset,
        appFont = appFont,
    ) {
        val isNothing = preset == ThemePreset.NOTHING_OS
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                1.dp,
                if (isNothing) Color.White.copy(alpha = 0.22f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Miniature Live Now Playing Bar inside Preview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (isNothing) BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.music_note),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Midnight Studio",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = "AuraMusic • 24-bit Studio HD",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.play),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetCard(
    preset: ThemePreset,
    selected: Boolean,
    dynamicAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swatches = remember(preset, dynamicAccent) {
        CuratedThemes.previewSwatches(preset, dynamicAccent)
    }
    val borderColor by animateColorAsState(
        targetValue = if (selected) swatches.primary else Color.White.copy(alpha = 0.10f),
        label = "presetBorder",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = swatches.background,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier.height(106.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Color swatch strip + active indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(swatches.primary),
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(swatches.secondary),
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(swatches.card)
                            .border(0.75.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(swatches.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.check),
                            contentDescription = "Selected",
                            tint = if (swatches.primary == Color.White) Color.Black else Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName,
                    color = Color.White,
                    fontFamily = if (preset == ThemePreset.NOTHING_OS) ndotFontFamily else null,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = preset.subtitle,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}
