/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.component.tiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.innertube.models.AlbumItem
import com.auramusic.music.R
import com.auramusic.music.ai.AiPlaylistGenerator
import com.auramusic.music.constants.OpenRouterApiKey
import com.auramusic.music.constants.OpenRouterBaseUrlKey
import com.auramusic.music.constants.OpenRouterDefaultBaseUrl
import com.auramusic.music.constants.OpenRouterDefaultModel
import com.auramusic.music.constants.OpenRouterModelKey
import com.auramusic.music.extensions.toMediaItem
import com.auramusic.music.playback.PlayerConnection
import com.auramusic.music.playback.queues.ListQueue
import com.auramusic.music.utils.rememberPreference
import kotlinx.coroutines.launch

@Composable
fun AiPlaylistTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BentoHubTile(
        title = stringResource(R.string.ai_playlist_generator),
        subtitle = stringResource(R.string.ai_playlist_generator_subtitle),
        iconRes = R.drawable.discover_tune,
        onClick = onClick,
        testTag = "home_tile_ai_playlist",
        modifier = modifier,
    )
}

@Composable
fun ListenTogetherTile(
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BentoHubTile(
        title = stringResource(R.string.together),
        subtitle = stringResource(R.string.listen_together_subtitle),
        iconRes = R.drawable.group_filled,
        countBadge = if (isActive) stringResource(R.string.status_active) else null,
        accentColor = if (isActive) MaterialTheme.colorScheme.primary else null,
        onClick = onClick,
        testTag = "home_tile_listen_together",
        modifier = modifier,
    )
}

@Composable
fun WrappedStatsTile(
    isWrappedReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BentoHubTile(
        title = stringResource(R.string.wrapped_and_stats),
        subtitle = stringResource(R.string.wrapped_and_stats_subtitle),
        iconRes = R.drawable.stats,
        countBadge = if (isWrappedReady) stringResource(R.string.wrapped_badge) else null,
        onClick = onClick,
        testTag = "home_tile_wrapped_stats",
        modifier = modifier,
    )
}

/**
 * Interactive 1-tap AI Playlist Generator modal wired directly to [AiPlaylistGenerator].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPlaylistGeneratorSheet(
    playerConnection: PlayerConnection,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val apiKey by rememberPreference(OpenRouterApiKey, "")
    val baseUrl by rememberPreference(OpenRouterBaseUrlKey, OpenRouterDefaultBaseUrl)
    val model by rememberPreference(OpenRouterModelKey, OpenRouterDefaultModel)

    var prompt by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val quickPresets = remember {
        listOf(
            "Late night lo-fi & chillhop",
            "High-energy workout synthwave",
            "Acoustic coffeehouse focus",
            "90s nostalgic indie road trip",
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("ai_playlist_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.discover_tune),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.ai_playlist_generator),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ai_playlist_generator_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (apiKey.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(BentoTileRadius),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ai_playlist_configure_key),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenAiSettings()
                            },
                            modifier = Modifier.testTag("ai_playlist_open_settings"),
                        ) {
                            Text(stringResource(R.string.settings))
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPresets) { preset ->
                    FilterChip(
                        selected = prompt == preset,
                        onClick = { prompt = preset },
                        label = {
                            Text(
                                text = preset,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = {
                    prompt = it
                    errorMessage = null
                },
                placeholder = { Text(stringResource(R.string.ai_playlist_prompt_hint)) },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_playlist_prompt_input"),
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    if (prompt.isBlank() || isLoading) return@Button
                    isLoading = true
                    errorMessage = null
                    scope.launch {
                        val result = AiPlaylistGenerator.generateTracks(
                            prompt = prompt.trim(),
                            apiKey = apiKey,
                            baseUrl = baseUrl,
                            model = model,
                        )
                        isLoading = false
                        result.onSuccess { tracks ->
                            playerConnection.playQueue(
                                ListQueue(
                                    title = prompt.trim(),
                                    items = tracks.map { it.toMediaItem() },
                                ),
                            )
                            onDismiss()
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Failed to generate playlist"
                        }
                    }
                },
                enabled = prompt.isNotBlank() && !isLoading && apiKey.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_playlist_generate_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.ai_playlist_generating))
                } else {
                    Text(stringResource(R.string.ai_playlist_generate))
                }
            }
        }
    }
}
