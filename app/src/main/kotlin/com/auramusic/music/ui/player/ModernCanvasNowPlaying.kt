/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import com.auramusic.music.extensions.togglePlayPause
import com.auramusic.music.lyrics.LyricsEntry
import com.auramusic.music.lyrics.LyricsTranslationHelper
import com.auramusic.music.lyrics.LyricsUtils
import com.auramusic.music.models.MediaMetadata
import com.auramusic.music.playback.video.VideoPlayerManager
import com.auramusic.music.ui.component.CastButton
import com.auramusic.music.ui.component.LyricCardShareSheet
import com.auramusic.music.ui.theme.LocalNothingTheme
import com.auramusic.music.ui.theme.geistMonoFontFamily
import com.auramusic.music.ui.theme.ndotFontFamily
import com.auramusic.music.utils.makeTimeString

/**
 * Modern Spotify-inspired Full-Bleed Canvas Now Playing experience — elevated with:
 * - Edge-to-edge full-bleed canvas artwork with gentle breathing motion (or Video mode)
 * - Spring-animated floating active synced lyric overlay directly above the track row
 * - Compact 48dp artwork + bold track/artist + explicit badge + Like button
 * - Tactile minimalist scrubber with elapsed & -remaining countdown
 * - Crisp circular Play/Pause transport with Shuffle glow dot & Sleep Timer
 * - Dynamic artwork-tinted glass Lyrics Preview Card peeking cleanly at the bottom
 *   (with 1-tap seek on lines, Share Lyric Card, and Fullscreen expand)
 * - Scrollable feed revealing the full Lyrics Preview + Smart Queue below the fold
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModernCanvasNowPlaying(
    mediaMetadata: MediaMetadata,
    gradientColors: List<Color>,
    effectivePosition: Long,
    duration: Long,
    isPlaying: Boolean,
    isVideoMode: Boolean,
    isVideoAvailable: Boolean,
    videoPlayerManager: VideoPlayerManager,
    sleepTimerEnabled: Boolean,
    sleepTimerTimeLeft: Long,
    onCollapse: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMenu: () -> Unit,
    onVideoModeChange: (Boolean) -> Unit,
    isPlayerExpanded: Boolean = true,
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection? = null,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val haptic = LocalHapticFeedback.current
    val isNothing = LocalNothingTheme.current

    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle(initialValue = false)
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle(initialValue = Player.REPEAT_MODE_OFF)
    val activeOutput by playerConnection.service.audioDeviceAutoEqManager.activeOutput.collectAsState()
    val signalPath by playerConnection.service.audioSignalPathTracker.signalPath.collectAsState()
    val hardwareDeckTransport by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.HardwareDeckTransportKey,
        defaultValue = false,
    )
    val translateLanguage by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.TranslateLanguageKey,
        defaultValue = "en",
    )
    val translateMode by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.TranslateModeKey,
        defaultValue = "Literal",
    )

    val isLiked = currentSong?.song?.liked == true
    val parsedLyrics = remember(currentLyrics?.lyrics) {
        currentLyrics?.lyrics
            ?.takeIf { it.isNotBlank() && it != "LYRICS_NOT_FOUND" }
            ?.let { LyricsUtils.parseLyrics(it) }
            .orEmpty()
    }

    val dbTranslatedLines = remember(
        currentLyrics?.translatedLyrics,
        currentLyrics?.translationLanguage,
        translateLanguage,
    ) {
        currentLyrics
            ?.takeIf {
                it.translatedLyrics.isNotBlank() &&
                    (it.translationLanguage.isBlank() || it.translationLanguage.equals(translateLanguage, ignoreCase = true))
            }
            ?.translatedLyrics
            ?.split("\n")
            .orEmpty()
    }

    var liveTranslatedLines by remember(mediaMetadata.id, currentLyrics?.lyrics, translateLanguage) {
        mutableStateOf<List<String>>(emptyList())
    }

    LaunchedEffect(mediaMetadata.id, currentLyrics?.lyrics, dbTranslatedLines.isNotEmpty(), translateLanguage, translateMode) {
        if (parsedLyrics.isEmpty()) return@LaunchedEffect
        val hasInlineTranslations = parsedLyrics.any { it.text.contains("^") }
        if (hasInlineTranslations || dbTranslatedLines.isNotEmpty()) return@LaunchedEffect

        val nonEmptyLines = parsedLyrics.map { it.text.trim() }.filter { it.isNotBlank() }
        if (nonEmptyLines.isEmpty()) return@LaunchedEffect

        val translated = LyricsTranslationHelper.autoTranslateLyrics(
            nonEmptyLines = nonEmptyLines,
            targetLanguage = translateLanguage,
            mode = translateMode,
            songId = mediaMetadata.id,
            database = database,
        )
        if (!translated.isNullOrEmpty()) {
            liveTranslatedLines = translated
        }
    }

    val effectiveTranslatedLines = if (dbTranslatedLines.isNotEmpty()) dbTranslatedLines else liveTranslatedLines

    // Separate original language line vs target language translation (supports inline "orig^trans", DB, and live translation)
    val bilingualLyrics = remember(parsedLyrics, effectiveTranslatedLines) {
        var nonEmptyIdx = 0
        parsedLyrics.map { entry ->
            val raw = entry.text.trim()
            val (orig, inlineTrans) = if (raw.contains("^")) {
                raw.substringBefore("^").trim() to raw.substringAfter("^").trim().takeIf { it.isNotBlank() }
            } else {
                raw to null
            }
            val dbOrLiveTrans = if (raw.isNotBlank()) {
                effectiveTranslatedLines.getOrNull(nonEmptyIdx++)?.trim()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            BilingualLyricLine(
                time = entry.time,
                original = orig,
                translation = inlineTrans ?: dbOrLiveTrans,
            )
        }
    }

    val hasAnyTranslation = remember(bilingualLyrics) {
        bilingualLyrics.any { !it.translation.isNullOrBlank() }
    }
    var showTranslationInPreview by remember(mediaMetadata.id) { mutableStateOf(true) }

    val activeLyricIndex = remember(bilingualLyrics, effectivePosition) {
        if (bilingualLyrics.isEmpty()) -1
        else bilingualLyrics.indexOfLast { it.time <= effectivePosition }
    }
    // Floating lyric above canvas ALWAYS stays in original language (Spotify style, never shows ^ or translation)
    val activeLyricLine = remember(bilingualLyrics, activeLyricIndex) {
        bilingualLyrics.getOrNull(activeLyricIndex)?.original?.takeIf { it.isNotBlank() }
    }

    // Dynamic palette color for the Lyrics Preview Card
    val rawAccent = remember(gradientColors, isNothing) {
        if (isNothing) {
            Color(0xFFD71921)
        } else {
            gradientColors.firstOrNull { it.luminance() in 0.08f..0.72f }
                ?: gradientColors.firstOrNull()
                ?: Color(0xFF4F46E5)
        }
    }

    // Rich, high-contrast card tint (never washed-out white or muddy black)
    val lyricsCardTopColor = remember(rawAccent, isNothing) {
        if (isNothing) Color(0xFF141414)
        else lerpColor(rawAccent, Color.Black, 0.16f)
    }
    val lyricsCardBottomColor = remember(rawAccent, isNothing) {
        if (isNothing) Color(0xFF0A0A0A)
        else lerpColor(rawAccent, Color.Black, 0.42f)
    }
    val cardTextColor = remember(lyricsCardTopColor, isNothing) {
        if (isNothing) Color.White
        else if (lyricsCardTopColor.luminance() > 0.52f) Color(0xFF111114) else Color.White
    }

    val accentHighlight = if (isNothing) Color(0xFFD71921) else Color(0xFF1ED760)

    var showRemainingTime by remember { mutableStateOf(true) }
    var isDraggingSlider by remember(mediaMetadata.id) { mutableStateOf(false) }
    var dragSliderPos by remember(mediaMetadata.id) { mutableFloatStateOf(0f) }
    var showLyricCardShare by remember { mutableStateOf(false) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }

    if (showLyricCardShare) {
        LyricCardShareSheet(
            songTitle = mediaMetadata.title,
            artistName = mediaMetadata.artists.joinToString { it.name },
            coverArtUrl = mediaMetadata.thumbnailUrl,
            lyricLines = bilingualLyrics.map { it.original }.filter { it.isNotBlank() },
            onDismiss = { showLyricCardShare = false },
        )
    }

    // Subtle breathing Canvas scale while playing
    val infiniteTransition = rememberInfiniteTransition(label = "canvasBreath")
    val canvasScale by infiniteTransition.animateFloat(
        initialValue = 1.04f,
        targetValue = if (isPlaying) 1.10f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "canvasZoom",
    )

    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    // Position the main stage so the Lyrics Preview card peeks cleanly at the bottom ~165dp
    val canvasStageHeight = (screenHeightDp * 0.72f).coerceIn(480.dp, 640.dp)
    val scrollState = rememberScrollState()

    val animatedCoverArt by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.AnimatedCoverArtKey,
        defaultValue = true,
    )
    val animatedCanvasWifiOnly by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.AnimatedCanvasWifiOnlyKey,
        defaultValue = false,
    )
    val animatedCanvasProceduralOnly by com.auramusic.music.utils.rememberPreference(
        com.auramusic.music.constants.AnimatedCanvasProceduralOnlyKey,
        defaultValue = false,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709)),
    ) {
        // 1. Edge-to-Edge Full-Bleed Canvas Background (Spotify-style Animated Canvas / Video / Breathing Art)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasStageHeight + 90.dp)
                .pointerInput(mediaMetadata.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDrag = 0f },
                        onHorizontalDrag = { _, delta -> horizontalDrag += delta },
                        onDragEnd = {
                            if (horizontalDrag < -110f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                playerConnection.seekToNext()
                            } else if (horizontalDrag > 110f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                playerConnection.seekToPrevious()
                            }
                            horizontalDrag = 0f
                        },
                    )
                },
        ) {
            if (isVideoMode) {
                PlayerVideoView(
                    videoPlayerManager = videoPlayerManager,
                    modifier = Modifier.fillMaxSize(),
                    isLandscape = false,
                )
            } else {
                // Instant breathing artwork base (zero black flash while canvas video buffers)
                AsyncImage(
                    model = mediaMetadata.thumbnailUrl,
                    contentDescription = mediaMetadata.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = canvasScale
                            scaleY = canvasScale
                        },
                )

                // Spotify-style muted looping full-bleed video canvas (only active while player is expanded)
                if (isPlayerExpanded && animatedCoverArt && !mediaMetadata.id.startsWith("local:")) {
                    AmbientVideoCanvas(
                        mediaId = mediaMetadata.id,
                        gradientColors = gradientColors,
                        isPlaying = isPlaying,
                        videoPlayerManager = videoPlayerManager,
                        wifiOnly = animatedCanvasWifiOnly,
                        proceduralOnly = animatedCanvasProceduralOnly,
                        showScrim = false,
                        showFallbackMotion = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Cinematic top + bottom gradient scrim for effortless legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.55f),
                            0.18f to Color.Transparent,
                            0.42f to Color.Black.copy(alpha = 0.18f),
                            0.68f to Color(0xFF070709).copy(alpha = 0.78f),
                            0.88f to Color(0xFF070709).copy(alpha = 0.96f),
                            1.0f to Color(0xFF070709),
                        ),
                    ),
            )
        }

        // 2. Scrollable Vertical Now Playing Feed
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (nestedScrollConnection != null) {
                        Modifier.nestedScroll(nestedScrollConnection)
                    } else {
                        Modifier
                    },
                )
                .verticalScroll(scrollState)
                .navigationBarsPadding(),
        ) {
            // Top Stage (over full-bleed canvas)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasStageHeight)
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Minimal Floating Top Bar (true mathematical center for Audio/Video switch)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Surface(
                        onClick = onCollapse,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.34f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.expand_more),
                                contentDescription = "Collapse",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 88.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isVideoAvailable) {
                            SongVideoSwitch(
                                isVideoMode = isVideoMode,
                                isVideoAvailable = true,
                                onModeChange = onVideoModeChange,
                            )
                        } else {
                            Surface(
                                onClick = onOpenAudioStudio,
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.36f),
                                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isNothing) Color(0xFFD71921) else Color(0xFF34D399)),
                                    )
                                    Text(
                                        text = activeOutput.activeProfileName ?: activeOutput.deviceName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CastButton(tintColor = Color.White)
                        }
                        Surface(
                            onClick = onOpenMenu,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.34f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.more_vert),
                                    contentDescription = "More",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom-anchored Controls Cluster over Canvas
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Floating Active Synced Lyric Line right over the Canvas!
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(enabled = parsedLyrics.isNotEmpty()) { onOpenFullLyrics() },
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        AnimatedContent(
                            targetState = activeLyricLine.orEmpty(),
                            transitionSpec = {
                                (slideInVertically(animationSpec = spring(stiffness = 380f)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                    (slideOutVertically(animationSpec = tween(180)) { -it / 3 } + fadeOut(tween(160)))
                            },
                            label = "floatingLiveLyric",
                        ) { line ->
                            if (line.isNotBlank()) {
                                Text(
                                    text = line,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.72f),
                                            offset = Offset(0f, 3f),
                                            blurRadius = 12f,
                                        ),
                                    ),
                                )
                            }
                        }
                    }

                    // Compact Mini-Artwork + Bold Title + Artist + Like Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = mediaMetadata.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mediaMetadata.title,
                                color = Color.White,
                                fontFamily = if (isNothing) ndotFontFamily else null,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(),
                            )
                            val artistText = mediaMetadata.artists.joinToString { it.name }
                            val albumTitle = mediaMetadata.album?.title
                                ?.takeIf { it.isNotBlank() && !it.equals(mediaMetadata.title, ignoreCase = true) }
                            val richSubtitle = if (albumTitle != null) "$artistText • $albumTitle" else artistText

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (mediaMetadata.explicit) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White.copy(alpha = 0.24f),
                                    ) {
                                        Text(
                                            text = "E",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onOpenAudioStudio,
                                    shape = RoundedCornerShape(4.dp),
                                    color = rawAccent.copy(alpha = 0.28f),
                                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.20f)),
                                ) {
                                    Text(
                                        text = signalPath.qualityBadge,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                Text(
                                    text = richSubtitle,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        val likeScale by animateFloatAsState(
                            targetValue = if (isLiked) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                            label = "likeScale",
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                playerConnection.toggleLike()
                            },
                            modifier = Modifier.graphicsLayer {
                                scaleX = likeScale
                                scaleY = likeScale
                            },
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
                                ),
                                contentDescription = "Like",
                                tint = if (isLiked) accentHighlight else Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    // Minimalist Tactile Scrubber + Artwork-Tinted Glow + Floating Drag Timestamp Bubble
                    val safeDuration = duration.coerceAtLeast(1L)
                    val displayPosition = if (isDraggingSlider) dragSliderPos.toLong() else effectivePosition.coerceIn(0L, safeDuration)
                    val progressFraction = (displayPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    var barWidthPx by remember { mutableFloatStateOf(1f) }
                    val thumbSize by animateDpAsState(
                        targetValue = if (isDraggingSlider) 15.dp else 11.dp,
                        label = "thumbSize",
                    )

                    val currentOnSeek by androidx.compose.runtime.rememberUpdatedState(onSeek)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                                .pointerInput(safeDuration) {
                                    detectTapGestures { offset ->
                                        val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                        val target = (frac * safeDuration).toLong()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnSeek(target)
                                    }
                                }
                                .pointerInput(safeDuration) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isDraggingSlider = true
                                            val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                            dragSliderPos = frac * safeDuration
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            val frac = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                                            dragSliderPos = frac * safeDuration
                                        },
                                        onDragEnd = {
                                            isDraggingSlider = false
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            currentOnSeek(dragSliderPos.toLong())
                                        },
                                        onDragCancel = {
                                            isDraggingSlider = false
                                        },
                                    )
                                },
                        ) {
                            // Zero-layout-jump floating live timestamp bubble while scrubbing
                            if (isDraggingSlider) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White,
                                    modifier = Modifier.offset {
                                        val bubbleHalfPx = 28.dp.roundToPx()
                                        val maxX = (barWidthPx - bubbleHalfPx * 2).coerceAtLeast(0f)
                                        val targetX = (progressFraction * barWidthPx - bubbleHalfPx).coerceIn(0f, maxX)
                                        androidx.compose.ui.unit.IntOffset(targetX.toInt(), (-28).dp.roundToPx())
                                    },
                                ) {
                                    Text(
                                        text = makeTimeString(displayPosition),
                                        color = Color.Black,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = geistMonoFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.22f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.White,
                                                    if (isNothing) Color(0xFFD71921) else lerpColor(Color.White, rawAccent, 0.55f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        val thumbPx = thumbSize.roundToPx()
                                        val maxOffset = (barWidthPx - thumbPx).coerceAtLeast(0f)
                                        androidx.compose.ui.unit.IntOffset(
                                            x = (progressFraction * maxOffset).toInt(),
                                            y = 0,
                                        )
                                    }
                                    .size(thumbSize)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = makeTimeString(displayPosition),
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = geistMonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = if (showRemainingTime && duration > 0L) {
                                    "-${makeTimeString((safeDuration - displayPosition).coerceAtLeast(0L))}"
                                } else {
                                    makeTimeString(duration)
                                },
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = geistMonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                modifier = Modifier.clickable { showRemainingTime = !showRemainingTime },
                            )
                        }
                    }

                    // Transport Controls: 1-tap switchable between Modern Circular & Tactile Hardware Deck
                    val isRepeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    val onToggleRepeat: () -> Unit = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val nextMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                        playerConnection.player.repeatMode = nextMode
                    }

                    AnimatedContent(
                        targetState = hardwareDeckTransport,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "transportStyle",
                    ) { useHardwareDeck ->
                        if (useHardwareDeck) {
                            TactileHardwareDeckTransport(
                                isPlaying = isPlaying,
                                isLiked = isLiked,
                                shuffleModeEnabled = shuffleModeEnabled,
                                repeatMode = repeatMode,
                                accentColor = if (isNothing) Color(0xFFD71921) else lerpColor(Color.White, rawAccent, 0.35f),
                                isNothing = isNothing,
                                onPrev = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playerConnection.seekToPrevious()
                                },
                                onPlayPause = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    playerConnection.player.togglePlayPause()
                                },
                                onNext = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playerConnection.seekToNext()
                                },
                                onToggleShuffle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                                },
                                onToggleLike = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    playerConnection.toggleLike()
                                },
                                onToggleRepeat = onToggleRepeat,
                            )
                        } else {
                            // Crisp 5-Control Modern Circular Transport Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Shuffle with glowing active dot
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.shuffle),
                                            contentDescription = "Shuffle",
                                            tint = if (shuffleModeEnabled) accentHighlight else Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    if (shuffleModeEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(accentHighlight),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playerConnection.seekToPrevious()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.skip_previous),
                                        contentDescription = "Previous",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }

                                // Signature Crisp Circular Play/Pause Button
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        playerConnection.player.togglePlayPause()
                                    },
                                    shape = CircleShape,
                                    color = if (isNothing) Color(0xFFD71921) else Color.White,
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                                            contentDescription = "Play/Pause",
                                            tint = if (isNothing) Color.White else Color.Black,
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playerConnection.seekToNext()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.skip_next),
                                        contentDescription = "Next",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }

                                // Repeat (Off -> All -> One) with glowing active dot
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(onClick = onToggleRepeat) {
                                        Icon(
                                            painter = painterResource(
                                                if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                                            ),
                                            contentDescription = "Repeat",
                                            tint = if (isRepeatActive) accentHighlight else Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    if (isRepeatActive) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(accentHighlight),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Minimal Utility Strip (Audio Studio with live EQ bars on left, Sleep Timer + Share + Queue on right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = onOpenAudioStudio,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                LiveMiniEqBars(
                                    isPlaying = isPlaying,
                                    barColor = if (isNothing) Color(0xFFD71921) else Color.White,
                                )
                                Text(
                                    text = "Audio Studio",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onOpenSleepTimer,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.bedtime),
                                    contentDescription = "Sleep Timer",
                                    tint = if (sleepTimerEnabled) accentHighlight else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { showLyricCardShare = true },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = "Share Lyric Card",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenQueueSheet,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.queue_music),
                                    contentDescription = "Queue",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Dynamic Artwork-Tinted Glass "Lyrics Preview" Card (Live translation when available + 1-tap toggle)
            ModernLyricsPreviewCard(
                bilingualLyrics = bilingualLyrics,
                activeLyricIndex = activeLyricIndex,
                hasAnyTranslation = hasAnyTranslation,
                showTranslation = showTranslationInPreview,
                targetLanguageCode = translateLanguage,
                onToggleTranslation = { showTranslationInPreview = !showTranslationInPreview },
                topColor = lyricsCardTopColor,
                bottomColor = lyricsCardBottomColor,
                textColor = cardTextColor,
                isNothing = isNothing,
                onSeekToLine = { timeMs ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeek(timeMs)
                },
                onShareCard = { showLyricCardShare = true },
                onExpandFullscreen = onOpenFullLyrics,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // 4. Below-the-Fold Inline Smart Queue Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
            ) {
                InlineQueueView(textColor = Color.White)
            }
        }
    }
}

private data class BilingualLyricLine(
    val time: Long,
    val original: String,
    val translation: String?,
)

@Composable
private fun ModernLyricsPreviewCard(
    bilingualLyrics: List<BilingualLyricLine>,
    activeLyricIndex: Int,
    hasAnyTranslation: Boolean,
    showTranslation: Boolean,
    targetLanguageCode: String,
    onToggleTranslation: () -> Unit,
    topColor: Color,
    bottomColor: Color,
    textColor: Color,
    isNothing: Boolean,
    onSeekToLine: (Long) -> Unit,
    onShareCard: () -> Unit,
    onExpandFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(26.dp)
    val previewWindow = remember(bilingualLyrics, activeLyricIndex) {
        if (bilingualLyrics.isEmpty()) {
            emptyList()
        } else {
            val start = (activeLyricIndex - 1).coerceAtLeast(0)
            val end = (start + 5).coerceAtMost(bilingualLyrics.size)
            bilingualLyrics.subList(start, end).mapIndexed { offset, entry ->
                (start + offset) to entry
            }
        }
    }

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(topColor, bottomColor),
                ),
            )
            .border(
                width = 1.dp,
                color = if (isNothing) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.16f),
                shape = cardShape,
            )
            .clickable { onExpandFullscreen() }
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Card Header: "Lyrics preview" + Translate toggle + Share Card + Expand
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val langBadge = targetLanguageCode.ifBlank { "en" }.uppercase()
                val langName = LyricsTranslationHelper.getLanguageDisplayName(targetLanguageCode)
                Text(
                    text = when {
                        isNothing && hasAnyTranslation && showTranslation -> "LYRICS PREVIEW • $langBadge"
                        isNothing -> "LYRICS PREVIEW"
                        hasAnyTranslation && showTranslation -> "Lyrics preview • $langName"
                        else -> "Lyrics preview"
                    },
                    color = textColor.copy(alpha = 0.92f),
                    fontFamily = if (isNothing) ndotFontFamily else null,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasAnyTranslation) {
                        Surface(
                            onClick = onToggleTranslation,
                            shape = CircleShape,
                            color = if (showTranslation) {
                                textColor.copy(alpha = 0.24f)
                            } else {
                                Color.Black.copy(alpha = 0.24f)
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.translate),
                                    contentDescription = "Toggle Translation",
                                    tint = textColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onShareCard,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.24f),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.share),
                                contentDescription = "Share Lyric Card",
                                tint = textColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onExpandFullscreen,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.24f),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.lyrics),
                                contentDescription = "Full Lyrics",
                                tint = textColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (previewWindow.isEmpty()) {
                Text(
                    text = "Synced lyrics will appear here when available. Tap to search or open full lyrics.",
                    color = textColor.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    previewWindow.forEach { (index, entry) ->
                        val isPastOrCurrent = index <= activeLyricIndex
                        val isActive = index == activeLyricIndex
                        val lineColor = when {
                            isNothing && isActive -> Color(0xFFD71921)
                            isPastOrCurrent -> textColor
                            else -> textColor.copy(alpha = 0.44f)
                        }
                        val displayLine = if (showTranslation && !entry.translation.isNullOrBlank()) {
                            entry.translation
                        } else {
                            entry.original
                        }
                        Text(
                            text = displayLine,
                            color = lineColor,
                            fontSize = if (isActive) 22.sp else 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekToLine(entry.time) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMiniEqBars(
    isPlaying: Boolean,
    barColor: Color,
) {
    val heights = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "miniEq")
        val bar1 by transition.animateFloat(
            initialValue = 0.30f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq1",
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 390, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq2",
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.40f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 540, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq3",
        )
        listOf(bar1, bar2, bar3)
    } else {
        listOf(0.35f, 0.55f, 0.35f)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp),
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * frac).dp)
                    .clip(RoundedCornerShape(50))
                    .background(barColor),
            )
        }
    }
}

/**
 * Teenage Engineering / Nothing-inspired Tactile Hardware Deck transport block:
 * Top row: [ Prev | Primary Play/Pause | Next ]
 * Bottom strip: [ SHUFFLE | FAVORITE | REPEAT ]
 */
@Composable
private fun TactileHardwareDeckTransport(
    isPlaying: Boolean,
    isLiked: Boolean,
    shuffleModeEnabled: Boolean,
    repeatMode: Int,
    accentColor: Color,
    isNothing: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleRepeat: () -> Unit,
) {
    val deckSurface = Color(0xFF141418).copy(alpha = 0.88f)
    val deckBorder = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f))
    val activeTint = if (isNothing) Color(0xFFD71921) else accentColor
    val isRepeatActive = repeatMode != Player.REPEAT_MODE_OFF

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Primary Deck Row: [ Prev ] [ Play/Pause ] [ Next ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                onClick = onPrev,
                shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 6.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                color = deckSurface,
                border = deckBorder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.skip_previous),
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Surface(
                onClick = onPlayPause,
                shape = RoundedCornerShape(8.dp),
                color = accentColor,
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxSize(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = "Play/Pause",
                        tint = if (accentColor.luminance() > 0.45f) Color.Black else Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Surface(
                onClick = onNext,
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 6.dp),
                color = deckSurface,
                border = deckBorder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.skip_next),
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        // Secondary Hardware Strip: [ SHUFFLE ] [ FAVORITE ] [ REPEAT ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                onClick = onToggleShuffle,
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 14.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                color = if (shuffleModeEnabled) activeTint.copy(alpha = 0.22f) else deckSurface,
                border = if (shuffleModeEnabled) BorderStroke(0.75.dp, activeTint.copy(alpha = 0.6f)) else deckBorder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = "Shuffle",
                        tint = if (shuffleModeEnabled) activeTint else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "SHUFFLE",
                        color = if (shuffleModeEnabled) Color.White else Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }

            Surface(
                onClick = onToggleLike,
                shape = RoundedCornerShape(6.dp),
                color = if (isLiked) Color(0xFFD71921).copy(alpha = 0.22f) else deckSurface,
                border = if (isLiked) BorderStroke(0.75.dp, Color(0xFFD71921).copy(alpha = 0.6f)) else deckBorder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
                        contentDescription = "Favorite",
                        tint = if (isLiked) Color(0xFFFF3B4E) else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "FAVORITE",
                        color = if (isLiked) Color.White else Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }

            Surface(
                onClick = onToggleRepeat,
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 6.dp, bottomEnd = 14.dp),
                color = if (isRepeatActive) activeTint.copy(alpha = 0.22f) else deckSurface,
                border = if (isRepeatActive) BorderStroke(0.75.dp, activeTint.copy(alpha = 0.6f)) else deckBorder,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(
                            if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                        ),
                        contentDescription = "Repeat",
                        tint = if (isRepeatActive) activeTint else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (repeatMode == Player.REPEAT_MODE_ONE) "REP 1" else "REPEAT",
                        color = if (isRepeatActive) Color.White else Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }
        }
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t,
    )
}
