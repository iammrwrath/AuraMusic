/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.screens.settings

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.imageLoader
import com.auramusic.music.BuildConfig
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalListenTogetherManager
import com.auramusic.music.LocalPlayerAwareWindowInsets
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.constants.AudioNormalizationKey
import com.auramusic.music.constants.AutomixMode
import com.auramusic.music.constants.AutomixModeKey
import com.auramusic.music.constants.DarkModeKey
import com.auramusic.music.constants.EnableDiscordRPCKey
import com.auramusic.music.constants.EnableLastFMScrobblingKey
import com.auramusic.music.constants.LastFMSessionKey
import com.auramusic.music.constants.OpenRouterApiKey
import com.auramusic.music.constants.PlayCountDisplayMode
import com.auramusic.music.constants.PlayCountDisplayModeKey
import com.auramusic.music.constants.PureBlackKey
import com.auramusic.music.ui.component.tiles.BentoHubTile
import com.auramusic.music.ui.component.tiles.BentoSectionHeader
import com.auramusic.music.ui.component.tiles.BentoTileRadius
import com.auramusic.music.ui.component.tiles.GridGap
import com.auramusic.music.ui.component.tiles.StatusIntegrationTile
import com.auramusic.music.ui.screens.equalizer.EQViewModel
import com.auramusic.music.utils.rememberEnumPreference
import com.auramusic.music.utils.rememberPreference

private data class SettingsHubTile(
    val id: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val statusText: String?,
    val isStatusActive: Boolean,
    val keywords: List<String>,
    val onClick: () -> Unit,
)

private data class SettingsHubGroup(
    val id: String,
    val title: String,
    val tiles: List<SettingsHubTile>,
)

@Composable
fun SettingsScreen(
    navController: NavController,
    latestVersionName: String,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val likedSongsCount by remember(database) { database.likedSongsCount() }
        .collectAsStateWithLifecycle(initialValue = -1)
    val isFreshStart = likedSongsCount == 0

    val eqViewModel: EQViewModel = hiltViewModel()
    val eqState by eqViewModel.state.collectAsStateWithLifecycle()
    val activeEqProfile = remember(eqState.profiles, eqState.activeProfileId) {
        eqState.profiles.find { it.id == eqState.activeProfileId }
    }

    val automixMode by rememberEnumPreference(AutomixModeKey, AutomixMode.OFF)
    val audioNormalization by rememberPreference(AudioNormalizationKey, true)
    val (playCountDisplayMode, onPlayCountDisplayModeChange) =
        rememberEnumPreference(PlayCountDisplayModeKey, PlayCountDisplayMode.BOTH)
    val darkMode by rememberEnumPreference(DarkModeKey, DarkMode.AUTO)
    val pureBlack by rememberPreference(PureBlackKey, false)
    val discordEnabled by rememberPreference(EnableDiscordRPCKey, false)
    val lastFmEnabled by rememberPreference(EnableLastFMScrobblingKey, false)
    val lastFmSession by rememberPreference(LastFMSessionKey, "")
    val openRouterKey by rememberPreference(OpenRouterApiKey, "")

    val hasAndroidAuto = remember {
        try {
            context.packageManager.getPackageInfo("com.google.android.projection.gearhead", 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    val totalCacheFormatted = remember(playerConnection) {
        val imageBytes = runCatching { context.imageLoader.diskCache?.size ?: 0L }.getOrDefault(0L)
        val songCacheBytes = runCatching { playerConnection?.service?.playerCache?.cacheSpace ?: 0L }.getOrDefault(0L)
        val downloadBytes = runCatching { playerConnection?.service?.downloadCache?.cacheSpace ?: 0L }.getOrDefault(0L)
        Formatter.formatShortFileSize(context, imageBytes + songCacheBytes + downloadBytes)
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showPlayCountDialog by rememberSaveable { mutableStateOf(false) }

    val statusActive = stringResource(R.string.status_active)
    val statusOff = stringResource(R.string.status_off)
    val statusConnected = stringResource(R.string.status_connected)
    val statusNotConnected = stringResource(R.string.status_not_connected)

    val playCountModeLabel = when (playCountDisplayMode) {
        PlayCountDisplayMode.BOTH -> "Both"
        PlayCountDisplayMode.YOUTUBE_ONLY -> "YouTube"
        PlayCountDisplayMode.PERSONAL_ONLY -> "Yours"
    }

    val themeStatusLabel = when {
        pureBlack -> "OLED"
        darkMode == DarkMode.ON -> "Dark"
        darkMode == DarkMode.OFF -> "Light"
        else -> "Auto"
    }

    val neuralMixStatusLabel = when (automixMode) {
        AutomixMode.OFF -> if (audioNormalization) "Norm ON" else statusOff
        AutomixMode.CROSSFADE -> "Crossfade"
        AutomixMode.SMART_AUTOMIX -> "AutoMix"
        AutomixMode.NEURALMIX_FX -> "NeuralFX"
    }

    val isLastFmConnected = lastFmEnabled && lastFmSession.isNotBlank()
    val isListenTogetherActive = listenTogetherManager?.isInRoom == true
    val hasUpdate = latestVersionName.isNotBlank() && latestVersionName != BuildConfig.VERSION_NAME

    val groups = listOf(
        SettingsHubGroup(
            id = "audio_dsp",
            title = stringResource(R.string.settings_group_audio_dsp),
            tiles = listOf(
                SettingsHubTile(
                    id = "autoeq",
                    title = stringResource(R.string.equalizer),
                    subtitle = activeEqProfile?.name ?: stringResource(R.string.autoeq_dock),
                    iconRes = R.drawable.equalizer,
                    statusText = if (activeEqProfile != null) statusActive else statusOff,
                    isStatusActive = activeEqProfile != null,
                    keywords = listOf("eq", "equalizer", "autoeq", "dsp", "parametric", "bass", "audio"),
                    onClick = { navController.navigate("equalizer") },
                ),
                SettingsHubTile(
                    id = "player_neuralmix",
                    title = stringResource(R.string.player_and_audio),
                    subtitle = stringResource(R.string.neuralmix_dock),
                    iconRes = R.drawable.graphic_eq,
                    statusText = neuralMixStatusLabel,
                    isStatusActive = automixMode != AutomixMode.OFF || audioNormalization,
                    keywords = listOf("player", "audio", "neuralmix", "automix", "crossfade", "normalization", "gapless", "silence"),
                    onClick = { navController.navigate("settings/player") },
                ),
                SettingsHubTile(
                    id = "play_counts",
                    title = stringResource(R.string.play_count_display_mode),
                    subtitle = stringResource(R.string.song_insights),
                    iconRes = R.drawable.stats,
                    statusText = playCountModeLabel,
                    isStatusActive = true,
                    keywords = listOf("play count", "plays", "views", "youtube", "analytics", "stats", "insights"),
                    onClick = { showPlayCountDialog = true },
                ),
                SettingsHubTile(
                    id = "content",
                    title = stringResource(R.string.content),
                    subtitle = stringResource(R.string.settings_desc_content),
                    iconRes = R.drawable.language,
                    statusText = null,
                    isStatusActive = false,
                    keywords = listOf("content", "language", "region", "proxy", "quality", "stream"),
                    onClick = { navController.navigate("settings/content") },
                ),
            ),
        ),
        SettingsHubGroup(
            id = "appearance_lyrics",
            title = stringResource(R.string.settings_group_appearance_lyrics),
            tiles = listOf(
                SettingsHubTile(
                    id = "appearance",
                    title = stringResource(R.string.appearance),
                    subtitle = stringResource(R.string.settings_desc_appearance),
                    iconRes = R.drawable.palette,
                    statusText = themeStatusLabel,
                    isStatusActive = pureBlack || darkMode == DarkMode.ON,
                    keywords = listOf("appearance", "theme", "dark mode", "light mode", "pure black", "oled", "font", "color"),
                    onClick = { navController.navigate("settings/appearance") },
                ),
                SettingsHubTile(
                    id = "lyrics",
                    title = stringResource(R.string.lyrics),
                    subtitle = stringResource(R.string.settings_desc_lyrics),
                    iconRes = R.drawable.lyrics,
                    statusText = null,
                    isStatusActive = false,
                    keywords = listOf("lyrics", "synced", "romanization", "lrclib", "kugou", "translation"),
                    onClick = { navController.navigate("settings/lyrics") },
                ),
                SettingsHubTile(
                    id = "ai",
                    title = stringResource(R.string.ai_settings),
                    subtitle = stringResource(R.string.ai_settings_subtitle),
                    iconRes = R.drawable.discover_tune,
                    statusText = if (openRouterKey.isNotBlank()) statusActive else statusOff,
                    isStatusActive = openRouterKey.isNotBlank(),
                    keywords = listOf("ai", "openrouter", "playlist", "translate", "api", "key"),
                    onClick = { navController.navigate("settings/ai") },
                ),
                SettingsHubTile(
                    id = "account",
                    title = stringResource(R.string.account),
                    subtitle = stringResource(R.string.wrapped_and_stats),
                    iconRes = R.drawable.account,
                    statusText = null,
                    isStatusActive = false,
                    keywords = listOf("account", "login", "youtube", "sync", "profile"),
                    onClick = { navController.navigate("account") },
                ),
            ),
        ),
        SettingsHubGroup(
            id = "integrations_social",
            title = stringResource(R.string.settings_group_integrations_social),
            tiles = listOf(
                SettingsHubTile(
                    id = "discord",
                    title = stringResource(R.string.discord_integration),
                    subtitle = "Rich Presence",
                    iconRes = R.drawable.discord,
                    statusText = if (discordEnabled) statusConnected else statusOff,
                    isStatusActive = discordEnabled,
                    keywords = listOf("discord", "rpc", "presence", "social", "integration"),
                    onClick = { navController.navigate("settings/integrations/discord") },
                ),
                SettingsHubTile(
                    id = "lastfm",
                    title = stringResource(R.string.lastfm_integration),
                    subtitle = "Scrobbling",
                    iconRes = R.drawable.music_note,
                    statusText = if (isLastFmConnected) statusConnected else statusNotConnected,
                    isStatusActive = isLastFmConnected,
                    keywords = listOf("lastfm", "last.fm", "scrobble", "scrobbling", "history"),
                    onClick = { navController.navigate("settings/integrations/lastfm") },
                ),
                SettingsHubTile(
                    id = "listen_together",
                    title = stringResource(R.string.listen_together),
                    subtitle = stringResource(R.string.listen_together_subtitle),
                    iconRes = R.drawable.group_filled,
                    statusText = if (isListenTogetherActive) statusActive else stringResource(R.string.status_ready),
                    isStatusActive = isListenTogetherActive,
                    keywords = listOf("listen together", "room", "friends", "party", "sync", "social"),
                    onClick = { navController.navigate("settings/integrations/listen_together") },
                ),
                SettingsHubTile(
                    id = "integrations_auto",
                    title = if (hasAndroidAuto) stringResource(R.string.android_auto) else stringResource(R.string.integrations),
                    subtitle = if (hasAndroidAuto) stringResource(R.string.settings_desc_android_auto) else stringResource(R.string.connected_apps),
                    iconRes = if (hasAndroidAuto) R.drawable.ic_android_auto else R.drawable.integration,
                    statusText = if (hasAndroidAuto) statusActive else null,
                    isStatusActive = hasAndroidAuto,
                    keywords = listOf("android auto", "car", "integrations", "cast"),
                    onClick = {
                        navController.navigate(if (hasAndroidAuto) "settings/android_auto" else "settings/integrations")
                    },
                ),
            ),
        ),
        SettingsHubGroup(
            id = "storage_system",
            title = stringResource(R.string.settings_group_storage_system),
            tiles = listOf(
                SettingsHubTile(
                    id = "storage",
                    title = stringResource(R.string.storage),
                    subtitle = stringResource(R.string.settings_desc_storage),
                    iconRes = R.drawable.storage,
                    statusText = totalCacheFormatted,
                    isStatusActive = false,
                    keywords = listOf("storage", "cache", "downloads", "space", "clear", "disk"),
                    onClick = { navController.navigate("settings/storage") },
                ),
                SettingsHubTile(
                    id = "backup",
                    title = stringResource(R.string.backup_restore),
                    subtitle = stringResource(R.string.import_backup_subtitle),
                    iconRes = R.drawable.restore,
                    statusText = stringResource(R.string.import_legacy_backup_badge),
                    isStatusActive = isFreshStart,
                    keywords = listOf("backup", "restore", "export", "import", "database", "metrolist", "migrate"),
                    onClick = { navController.navigate("settings/backup_restore") },
                ),
                SettingsHubTile(
                    id = "privacy",
                    title = stringResource(R.string.privacy),
                    subtitle = stringResource(R.string.settings_desc_privacy),
                    iconRes = R.drawable.security,
                    statusText = null,
                    isStatusActive = false,
                    keywords = listOf("privacy", "history", "pause", "clear", "security"),
                    onClick = { navController.navigate("settings/privacy") },
                ),
                SettingsHubTile(
                    id = "about",
                    title = stringResource(R.string.about_and_updates),
                    subtitle = "v${BuildConfig.VERSION_NAME}",
                    iconRes = if (hasUpdate) R.drawable.update else R.drawable.info,
                    statusText = if (hasUpdate) latestVersionName else "Up to date",
                    isStatusActive = hasUpdate,
                    keywords = listOf("about", "update", "updater", "version", "changelog", "github"),
                    onClick = { navController.navigate(if (hasUpdate) "settings/updater" else "settings/about") },
                ),
            ),
        ),
    )

    val trimmedQuery = searchQuery.trim().lowercase()
    val filteredGroups = remember(groups, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            groups
        } else {
            groups.mapNotNull { group ->
                val matchingTiles = group.tiles.filter { tile ->
                    tile.title.lowercase().contains(trimmedQuery) ||
                        tile.subtitle.lowercase().contains(trimmedQuery) ||
                        (tile.statusText?.lowercase()?.contains(trimmedQuery) == true) ||
                        tile.keywords.any { it.contains(trimmedQuery) } ||
                        group.title.lowercase().contains(trimmedQuery)
                }
                if (matchingTiles.isNotEmpty()) group.copy(tiles = matchingTiles) else null
            }
        }
    }

    if (showPlayCountDialog) {
        AlertDialog(
            onDismissRequest = { showPlayCountDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.play_count_display_mode),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        PlayCountDisplayMode.BOTH to R.string.play_count_display_both,
                        PlayCountDisplayMode.YOUTUBE_ONLY to R.string.play_count_display_youtube_only,
                        PlayCountDisplayMode.PERSONAL_ONLY to R.string.play_count_display_personal_only,
                    ).forEach { (mode, labelRes) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPlayCountDisplayModeChange(mode)
                                    showPlayCountDialog = false
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            RadioButton(
                                selected = playCountDisplayMode == mode,
                                onClick = {
                                    onPlayCountDisplayModeChange(mode)
                                    showPlayCountDialog = false
                                },
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlayCountDialog = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
            )
            .testTag("settings_control_hub_screen"),
    ) {
        // Sticky Control Hub Header & Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_control_hub),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Sticky Search Settings Bar
            Surface(
                shape = RoundedCornerShape(BentoTileRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (searchQuery.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.search),
                        contentDescription = stringResource(R.string.search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_settings_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_search_input"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4 Visual 2-Column Tile Groups
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = LocalPlayerAwareWindowInsets.current
                    .only(WindowInsetsSides.Bottom)
                    .asPaddingValues()
                    .calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            if (isFreshStart && trimmedQuery.isEmpty()) {
                item(key = "settings_fresh_import_backup") {
                    BentoHubTile(
                        title = stringResource(R.string.import_backup_tile),
                        subtitle = stringResource(R.string.import_backup_subtitle),
                        iconRes = R.drawable.restore,
                        countBadge = stringResource(R.string.import_legacy_backup_badge),
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { navController.navigate("settings/backup_restore") },
                        testTag = "settings_fresh_import_backup_tile",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }

            if (filteredGroups.isEmpty()) {
                item(key = "no_settings_match") {
                    Surface(
                        shape = RoundedCornerShape(BentoTileRadius),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.search),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(R.string.no_settings_match),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                filteredGroups.forEach { group ->
                    item(key = "header_${group.id}") {
                        BentoSectionHeader(
                            title = group.title,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }

                    val rows = group.tiles.chunked(2)
                    rows.forEachIndexed { rowIndex, rowTiles ->
                        item(key = "${group.id}_row_$rowIndex") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GridGap),
                            ) {
                                rowTiles.forEach { tile ->
                                    StatusIntegrationTile(
                                        title = tile.title,
                                        subtitle = tile.subtitle,
                                        iconRes = tile.iconRes,
                                        statusText = tile.statusText,
                                        isStatusActive = tile.isStatusActive,
                                        onClick = tile.onClick,
                                        testTag = "settings_tile_${tile.id}",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowTiles.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
