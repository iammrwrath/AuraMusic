/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.player

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.auramusic.music.ui.theme.LocalNothingTheme
import com.auramusic.music.ui.theme.geistMonoFontFamily
import com.auramusic.music.ui.theme.ndotFontFamily
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import com.auramusic.music.ui.component.CastButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import com.auramusic.music.LocalNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.auramusic.music.LocalDatabase
import com.auramusic.music.LocalDownloadUtil
import com.auramusic.music.LocalListenTogetherManager
import com.auramusic.music.LocalPlayerConnection
import com.auramusic.music.R
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.auramusic.music.constants.AnimatedCanvasProceduralOnlyKey
import com.auramusic.music.constants.AnimatedCanvasWifiOnlyKey
import com.auramusic.music.constants.AnimatedCoverArtKey
import com.auramusic.music.constants.AudioQuality
import com.auramusic.music.constants.AudioQualityKey
import com.auramusic.music.constants.AutomixMode
import com.auramusic.music.constants.AutomixModeKey
import com.auramusic.music.constants.CropAlbumArtKey
import com.auramusic.music.ui.screens.equalizer.EQViewModel
import com.auramusic.music.constants.DarkModeKey
import com.auramusic.music.constants.HidePlayerThumbnailKey
import com.auramusic.music.constants.HideStatusBarOnFullscreenKey
import com.auramusic.music.constants.KeepScreenOn
import com.auramusic.music.constants.PlayerBackgroundStyle
import com.auramusic.music.constants.PlayerBackgroundStyleKey
import com.auramusic.music.constants.PlayerButtonsStyle
import com.auramusic.music.constants.PlayerButtonsStyleKey
import com.auramusic.music.constants.PlayerHorizontalPadding
import com.auramusic.music.constants.QueuePeekHeight
import com.auramusic.music.constants.SleepTimerDefaultKey
import com.auramusic.music.constants.SleepTimerFadeOutKey
import com.auramusic.music.constants.SleepTimerStopAfterCurrentSongKey
import com.auramusic.music.constants.SliderStyle
import com.auramusic.music.constants.SliderStyleKey
import com.auramusic.music.constants.SquigglySliderKey
import com.auramusic.music.constants.ThumbnailCornerRadius
import com.auramusic.music.constants.UseNewPlayerDesignKey
import com.auramusic.music.db.entities.LyricsEntity
import com.auramusic.music.extensions.metadata
import com.auramusic.music.extensions.togglePlayPause
import com.auramusic.music.extensions.toggleRepeatMode
import com.auramusic.music.listentogether.RoomRole
import com.auramusic.music.models.MediaMetadata
import com.auramusic.music.ui.component.BottomSheet
import com.auramusic.music.ui.component.BottomSheetState
import com.auramusic.music.ui.component.LocalBottomSheetPageState
import com.auramusic.music.ui.component.LocalMenuState
import com.auramusic.music.ui.component.Lyrics
import com.auramusic.music.ui.component.PlayerSliderTrack
import com.auramusic.music.ui.component.ResizableIconButton
import com.auramusic.music.ui.component.SquigglySlider
import com.auramusic.music.ui.component.WavySlider
import com.auramusic.music.ui.component.rememberBottomSheetState
import com.auramusic.music.ui.menu.PlayerMenu
import com.auramusic.music.ui.screens.settings.DarkMode
import com.auramusic.music.ui.theme.PlayerColorExtractor
import com.auramusic.music.ui.theme.PlayerSliderColors
import com.auramusic.music.ui.utils.ShowMediaInfo
import com.auramusic.music.ui.utils.ShowOffsetDialog
import com.auramusic.music.utils.dataStore
import com.auramusic.music.utils.makeTimeString
import com.auramusic.music.utils.rememberEnumPreference
import com.auramusic.music.utils.rememberPreference
import com.auramusic.music.utils.safeDataStoreEdit
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import com.auramusic.music.ui.component.Icon as MIcon
import com.auramusic.music.constants.SleepTimerDefaultKey
import com.auramusic.music.constants.SleepTimerFadeOutKey
import com.auramusic.music.constants.SleepTimerStopAfterCurrentSongKey


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean,
    integrateWithNavBar: Boolean = false,
) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val menuState = LocalMenuState.current
    val sleepTimerDefaultSetTemplate = stringResource(R.string.sleep_timer_default_set)
    val copiedTitleStr = stringResource(R.string.copied_title)
    val copiedArtistStr = stringResource(R.string.copied_artist)
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val videoPlayerManager = playerConnection.videoPlayerManager
    val isVideoMode by videoPlayerManager.isVideoMode.collectAsState()
    val isVideoAvailable by videoPlayerManager.isVideoAvailable.collectAsState()
    val isVideoPlaying by videoPlayerManager.isVideoPlaying.collectAsState()

    val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
        rememberPreference(
            UseNewPlayerDesignKey,
            defaultValue = true,
        )
    val (hidePlayerThumbnail, onHidePlayerThumbnailChange) = rememberPreference(HidePlayerThumbnailKey, false)
    val (hideStatusBarOnFullscreen) = rememberPreference(HideStatusBarOnFullscreenKey, false)
    val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)

    var showInlineLyrics by rememberSaveable {
        mutableStateOf(false)
    }

    var inlineMode by rememberSaveable {
        mutableStateOf(NowPlayingInlineMode.MEDIA)
    }

    LaunchedEffect(inlineMode) {
        showInlineLyrics = (inlineMode == NowPlayingInlineMode.LYRICS)
    }

    val eqViewModel: EQViewModel = hiltViewModel()
    val eqState by eqViewModel.state.collectAsStateWithLifecycle()
    val automixMode by rememberEnumPreference(
        key = AutomixModeKey,
        defaultValue = AutomixMode.OFF,
    )

    var isFullScreen by rememberSaveable {
        mutableStateOf(false)
    }

    val isNothing = LocalNothingTheme.current
    val savedPlayerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.DEFAULT,
    )
    val playerBackground = if (isNothing) PlayerBackgroundStyle.DEFAULT else savedPlayerBackground
    val animatedCanvasWifiOnly by rememberPreference(
        key = AnimatedCanvasWifiOnlyKey,
        defaultValue = false,
    )
    val animatedCanvasProceduralOnly by rememberPreference(
        key = AnimatedCanvasProceduralOnlyKey,
        defaultValue = false,
    )
    val playerButtonsStyle by rememberEnumPreference(
        key = PlayerButtonsStyleKey,
        defaultValue = PlayerButtonsStyle.DEFAULT,
    )
    val audioQuality by rememberEnumPreference(
        key = AudioQualityKey,
        defaultValue = AudioQuality.AUTO,
    )

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val useDarkTheme =
        remember(darkTheme, isSystemInDarkTheme) {
            if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
        }

    val shouldUseDarkButtonColors =
        remember(playerBackground, useDarkTheme) {
            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_CANVAS -> true
                PlayerBackgroundStyle.DEFAULT -> useDarkTheme
            }
        }

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
    val keepScreenOn = isPlaying && isKeepScreenOn

    DisposableEffect(playerBackground, state.isExpanded, useDarkTheme, keepScreenOn, isFullScreen, hideStatusBarOnFullscreen) {
        val window = (context as? android.app.Activity)?.window
        if (window != null && state.isExpanded) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)

            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_CANVAS -> {
                    insetsController.isAppearanceLightStatusBars = false
                }

                PlayerBackgroundStyle.DEFAULT -> {
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                }
            }

            if (isFullScreen && hideStatusBarOnFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }

            if (keepScreenOn && state.isExpanded) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !useDarkTheme
                insetsController.show(WindowInsetsCompat.Type.statusBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    DisposableEffect(videoPlayerManager) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                        videoPlayerManager.onAppForegrounded()
                    }
                    Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_PAUSE -> {
                        videoPlayerManager.onAppBackgrounded()
                    }
                    else -> {}
                }
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(state.isExpanded, isVideoMode, showInlineLyrics) {
        if (isVideoMode) {
            val isVisible = state.isExpanded && !showInlineLyrics
            videoPlayerManager.setPlaybackActive(isVisible)
        }
    }

    BackHandler(enabled = state.isExpanded) {
        state.collapseSoft()
    }

    val onBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurface
        }
    val useBlackBackground =
        remember(isSystemInDarkTheme, darkTheme, pureBlack) {
            val useDarkTheme =
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            useDarkTheme && pureBlack
        }

    val playbackState by playerConnection.playbackState.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val currentFormat by playerConnection.currentFormat.collectAsStateWithLifecycle(initialValue = null)
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
    val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.DEFAULT)
    val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = false)

    // Listen Together state (reactive)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRoleState = listenTogetherManager?.role?.collectAsStateWithLifecycle(initialValue = RoomRole.NONE)
    val isListenTogetherGuest = listenTogetherRoleState?.value == RoomRole.GUEST

    // Cast state - safely access castConnectionHandler to prevent crashes during service lifecycle changes
    val castHandler =
        remember(playerConnection) {
            try {
                playerConnection.service.castConnectionHandler
            } catch (e: Exception) {
                null
            }
        }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val castPosition by castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castDuration by castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castIsPlaying by castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            delay(100)
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Ignore if focus request fails
            }
        }
    }

    // Use Cast state when casting, video playing state when in video mode, otherwise local player
    val effectiveIsPlaying = if (isCasting) castIsPlaying else if (isVideoMode) (isVideoPlaying || isPlaying) else isPlaying

    // Use State objects for position/duration to pass to MiniPlayer without causing recomposition
    // These states persist across playback state changes to ensure continuous progress updates.
    // Seed from the player's current values so re-entering composition on resume shows the real
    // time immediately instead of flashing 0:00 until the first poll fires. runCatching guards the
    // player-not-ready race; the poll loop corrects duration if it isn't known yet.
    val positionState = remember { mutableLongStateOf(runCatching { playerConnection.player.currentPosition }.getOrDefault(0L)) }
    val durationState = remember {
        mutableLongStateOf(
            (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: runCatching { playerConnection.player.duration }.getOrDefault(0L).coerceAtLeast(0L),
        )
    }

    // Convenience accessors for local use
    var position by positionState
    var duration by durationState

    val effectivePosition by remember {
        derivedStateOf {
            if (isCasting) {
                castPosition
            } else {
                position
            }
        }
    }

    var sliderPosition by remember {
        mutableStateOf<Long?>(null)
    }
    // Track when we last manually set position to avoid Cast overwriting it
    var lastManualSeekTime by remember { mutableLongStateOf(0L) }

    val animatedCoverArt by rememberPreference(AnimatedCoverArtKey, true)

    var gradientColors by remember {
        mutableStateOf<List<Color>>(emptyList())
    }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    LaunchedEffect(canSkipNext, automix) {
        if (!canSkipNext && automix.isNotEmpty()) {
            playerConnection.service.addToQueueAutomix(automix[0], 0)
        }
    }

    val defaultGradientColors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)
    val fallbackColor = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(mediaMetadata?.id, playerBackground, animatedCoverArt) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT || animatedCoverArt) {
            val currentMetadata = mediaMetadata
            if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
                val cachedColors = gradientColorsCache[currentMetadata.id]
                if (cachedColors != null) {
                    gradientColors = cachedColors
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(currentMetadata.thumbnailUrl)
                            .size(100, 100)
                            .allowHardware(false)
                            .memoryCacheKey("gradient_${currentMetadata.id}")
                            .build()

                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                    if (result != null) {
                        val bitmap = result.image?.toBitmap()
                        if (bitmap != null) {
                            val palette =
                                withContext(Dispatchers.Default) {
                                    Palette
                                        .from(bitmap)
                                        .maximumColorCount(8)
                                        .resizeBitmapArea(100 * 100)
                                        .generate()
                                }
                            val extractedColors =
                                PlayerColorExtractor.extractGradientColors(
                                    palette = palette,
                                    fallbackColor = fallbackColor,
                                )
                            withContext(Dispatchers.Main) {
                                if (gradientColorsCache.size > 100) {
                                    gradientColorsCache.clear()
                                }
                                gradientColorsCache[currentMetadata.id] = extractedColors
                                gradientColors = extractedColors
                            }
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

    val TextBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_CANVAS -> Color.White
            },
        label = "TextBackgroundColor",
    )

    val icBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_CANVAS -> Color.Black
            },
        label = "icBackgroundColor",
    )

    val (textButtonColor, iconButtonColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT ||
                playerBackground == PlayerBackgroundStyle.ANIMATED_CANVAS -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(Color.White, Color.Black)
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        if (useDarkTheme) {
                            Pair(Color.White, Color.Black)
                        } else {
                            Pair(Color.Black, Color.White)
                        }
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }
        }

    // Separate colors for Previous/Next buttons in PRIMARY/TERTIARY modes
    val (sideButtonContainerColor, sideButtonContentColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT ||
                playerBackground == PlayerBackgroundStyle.ANIMATED_CANVAS -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            Color.White.copy(alpha = 0.2f),
                            Color.White,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

    val download by LocalDownloadUtil.current
        .getDownload(mediaMetadata?.id ?: "")
        .collectAsStateWithLifecycle(initialValue = null)

    val sleepTimerEnabled =
        remember(
            playerConnection.service.sleepTimer?.triggerTime,
            playerConnection.service.sleepTimer?.pauseWhenSongEnd,
        ) {
            playerConnection.service.sleepTimer?.isActive ?: false
        }

    var sleepTimerTimeLeft by remember {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(sleepTimerEnabled) {
        if (sleepTimerEnabled) {
            while (isActive) {
                sleepTimerTimeLeft =
                    if (playerConnection.service.sleepTimer?.pauseWhenSongEnd == true) {
                        playerConnection.player.duration - playerConnection.player.currentPosition
                    } else {
                        (playerConnection.service.sleepTimer?.triggerTime ?: 0L) - System.currentTimeMillis()
                    }
                delay(1000L)
            }
        }
    }

    val scope = rememberCoroutineScope()
    var showSleepTimerDialog by remember {
        mutableStateOf(false)
    }

    val sleepTimerDefault by rememberPreference(SleepTimerDefaultKey, 30f)
    var sleepTimerValue by remember { mutableFloatStateOf(sleepTimerDefault) }
    val isAtDefault by remember {
        derivedStateOf { sleepTimerValue.roundToInt() == sleepTimerDefault.roundToInt() }
    }
    LaunchedEffect(sleepTimerDefault) { sleepTimerValue = sleepTimerDefault }
    val sleepTimerStopAfterCurrentSong by rememberPreference(SleepTimerStopAfterCurrentSongKey, false)
    val sleepTimerFadeOut by rememberPreference(SleepTimerFadeOutKey, false)


    if (showSleepTimerDialog) {
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { showSleepTimerDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.bedtime),
                    contentDescription = null,
                )
            },
            title = { Text(stringResource(R.string.sleep_timer)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSleepTimerDialog = false
                        playerConnection.service.sleepTimer?.start(
                            minute = sleepTimerValue.roundToInt(),
                            stopAfterCurrentSong = sleepTimerStopAfterCurrentSong,
                            fadeOut = sleepTimerFadeOut,
                        )
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSleepTimerDialog = false },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.minute,
                                sleepTimerValue.roundToInt(),
                                sleepTimerValue.roundToInt(),
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    Slider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isAtDefault) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        } else {
                            OutlinedIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        }

                        OutlinedIconButton(
                            onClick = {
                                showSleepTimerDialog = false
                                playerConnection.service.sleepTimer?.start(minute = -1)
                            },
                        ) {
                            Text(stringResource(R.string.end_of_song))
                        }
                    }
                }
            },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Position update - only for local playback
    // When casting, we use castPosition directly to avoid sync issues
    // Use isPlaying instead of playbackState to ensure continuous updates during playback
    LaunchedEffect(effectiveIsPlaying, isCasting, isVideoMode) {
        if (!isCasting && effectiveIsPlaying) {
            while (isActive) {
                delay(100) // Update more frequently for smoother progress bar
                if (sliderPosition == null) { // Only update if user isn't dragging
                    val video = if (isVideoMode) videoPlayerManager.videoPlayer.value else null
                    if (video != null && (video.playbackState == Player.STATE_READY || video.playbackState == Player.STATE_BUFFERING)) {
                        position = video.currentPosition
                        video.duration.takeIf { it > 0 }?.let { duration = it }
                    } else {
                        position = playerConnection.player.currentPosition
                        // Don't clobber a valid (metadata-derived) duration with 0/UNSET mid-resolve.
                        playerConnection.player.duration.takeIf { it > 0 }?.let { duration = it }
                    }
                }
            }
        }
    }

    // Also update position when playback state changes (e.g., song change, seek)
    LaunchedEffect(playbackState, mediaMetadata?.id, isVideoMode) {
        if (!isCasting) {
            val video = if (isVideoMode) videoPlayerManager.videoPlayer.value else null
            if (video != null && (video.playbackState == Player.STATE_READY || video.playbackState == Player.STATE_BUFFERING)) {
                position = video.currentPosition
                video.duration.takeIf { it > 0 }?.let { duration = it }
            } else {
                position = playerConnection.player.currentPosition
                // Prefer the song's known duration (from metadata, available instantly from the restored
                // queue) so the slider range is right even when restored paused / before the stream
                // resolves; fall back to the player's duration once it is known.
                duration = (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                    ?: playerConnection.player.duration
            }
        }
    }

    // Auto-switch from repeat one to repeat all when song ends naturally
    var previousMediaId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playbackState, mediaMetadata?.id) {
        val currentId = mediaMetadata?.id

        // Only switch from REPEAT_ONE to REPEAT_ALL when playback naturally ended
        // (i.e., the player transitioned to ENDED state and then moved to next track).
        // Do NOT switch on manual skips.
        if (currentId != null &&
            currentId != previousMediaId &&
            previousMediaId != null &&
            playbackState == Player.STATE_ENDED &&
            repeatMode == Player.REPEAT_MODE_ONE &&
            !isListenTogetherGuest) {
            playerConnection.player.setRepeatMode(Player.REPEAT_MODE_ALL)
        }

        previousMediaId = currentId
    }

    // When casting, use Cast position/duration directly
    // But wait a bit after manual seeks to let Cast catch up
    LaunchedEffect(isCasting, castPosition, castDuration) {
        if (isCasting && sliderPosition == null) {
            val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
            if (timeSinceManualSeek > 1500) {
                // Only update from Cast if we haven't manually seeked recently
                position = castPosition
                if (castDuration > 0) duration = castDuration
            }
        }
    }

    val dismissedBound = QueuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

    val queueSheetState =
        rememberBottomSheetState(
            dismissedBound = dismissedBound,
            expandedBound = state.expandedBound,
            collapsedBound = dismissedBound + 1.dp,
            initialAnchor = 1,
        )

    val bottomSheetBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_CANVAS -> {
                MaterialTheme.colorScheme.surfaceContainer
            }

            else -> {
                if (useBlackBackground) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            }
        }

    val backgroundAlpha = state.progress.coerceIn(0f, 1f)

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(bottomSheetBackgroundColor),
            ) {
                when (playerBackground) {
                    PlayerBackgroundStyle.BLUR -> {
                        AnimatedContent(
                            targetState = mediaMetadata?.thumbnailUrl,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "blurBackground",
                        ) { thumbnailUrl ->
                            if (thumbnailUrl != null) {
                                Box(modifier = Modifier.alpha(backgroundAlpha)) {
                                    AsyncImage(
                                        model =
                                            ImageRequest
                                                .Builder(context)
                                                .data(thumbnailUrl)
                                                .size(100, 100)
                                                .allowHardware(false)
                                                .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .blur(if (useDarkTheme) 150.dp else 100.dp),
                                    )
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.3f)),
                                    )
                                }
                            }
                        }
                    }

                    PlayerBackgroundStyle.GRADIENT -> {
                        AnimatedContent(
                            targetState = gradientColors,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "gradientBackground",
                        ) { colors ->
                            if (colors.isNotEmpty()) {
                                FluidGradientBackdrop(
                                    colors = colors,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(backgroundAlpha),
                                )
                            }
                        }
                    }

                    PlayerBackgroundStyle.ANIMATED_CANVAS -> {
                        // Legacy style retained for backwards compatibility with saved preferences:
                        // Player background falls back to Default surface so album art can animate cleanly.
                    }

                    else -> {
                        PlayerBackgroundStyle.DEFAULT
                    }
                }
            }
        },
        onDismiss =
            if (!isListenTogetherGuest) {
                {
                    playerConnection.service.clearAutomix()
                    playerConnection.videoPlayerManager.setVideoMode(false)
                    playerConnection.player.stop()
                    playerConnection.player.clearMediaItems()
                }
            } else {
                null
            },
        collapsedContent = {
            MiniPlayer(
                positionState = positionState,
                durationState = durationState,
                integrateWithNavBar = integrateWithNavBar,
                onClick = { state.expandSoft() },
            )
        },
    ) {
        val controlsContent: @Composable ColumnScope.(MediaMetadata) -> Unit = { mediaMetadata ->
            val playPauseRoundness by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 36.dp,
                animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                label = "playPauseRoundness",
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
            ) {
                AnimatedContent(
                    targetState = showInlineLyrics,
                    label = "ThumbnailAnimation",
                ) { showLyrics ->
                    if (showLyrics) {
                        Row {
                            if (hidePlayerThumbnail) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.small_icon),
                                        contentDescription = null,
                                        modifier =
                                            Modifier
                                                .size(32.dp),
                                        tint = textButtonColor.copy(alpha = 0.7f),
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = mediaMetadata.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                                    modifier =
                                        Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                    } else {
                        Spacer(modifier = Modifier.width(0.dp))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    AnimatedContent(
                        targetState = mediaMetadata.title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    .combinedClickable(
                                        enabled = true,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                        onClick = {
                                            val albumId = mediaMetadata.album?.id
                                                ?: currentSong?.album?.id
                                                ?: currentSong?.song?.albumId
                                            if (albumId != null) {
                                                navController.navigate("album/$albumId")
                                                state.collapseSoft()
                                            }
                                        },
                                        onLongClick = {
                                            val clip = ClipData.newPlainText(copiedTitleStr, title)
                                            clipboardManager.setPrimaryClip(clip)
                                            Toast
                                                .makeText(context, copiedTitleStr, Toast.LENGTH_SHORT)
                                                .show()
                                        },
                                    ),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (mediaMetadata.explicit) MIcon.Explicit()

                        if (mediaMetadata.artists.any { it.name.isNotBlank() }) {
                            val annotatedString =
                                buildAnnotatedString {
                                    mediaMetadata.artists.forEachIndexed { index, artist ->
                                        val tag = "artist_${artist.id.orEmpty()}"
                                        pushStringAnnotation(tag = tag, annotation = artist.id.orEmpty())
                                        withStyle(SpanStyle(color = TextBackgroundColor, fontSize = 16.sp)) {
                                            append(artist.name)
                                        }
                                        pop()
                                        if (index != mediaMetadata.artists.lastIndex) append(", ")
                                    }
                                }

                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .padding(end = 12.dp),
                            ) {
                                var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                                var clickOffset by remember { mutableStateOf<Offset?>(null) }
                                Text(
                                    text = annotatedString,
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextBackgroundColor),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { layoutResult = it },
                                    modifier =
                                        Modifier
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val tapPosition = event.changes.firstOrNull()?.position
                                                        if (tapPosition != null) {
                                                            clickOffset = tapPosition
                                                        }
                                                    }
                                                }
                                            }.combinedClickable(
                                                enabled = true,
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() },
                                                onClick = {
                                                    val tapPosition = clickOffset
                                                    val layout = layoutResult
                                                    if (tapPosition != null && layout != null) {
                                                        val offset = layout.getOffsetForPosition(tapPosition)
                                                        annotatedString
                                                            .getStringAnnotations(offset, offset)
                                                            .firstOrNull()
                                                            ?.let { ann ->
                                                                val artistId = ann.item
                                                                if (artistId.isNotBlank()) {
                                                                    navController.navigate("artist/$artistId")
                                                                    state.collapseSoft()
                                                                }
                                                            }
                                                    }
                                                },
                                                onLongClick = {
                                                    val clip =
                                                        ClipData.newPlainText(
                                                            copiedArtistStr,
                                                            annotatedString,
                                                        )
                                                    clipboardManager.setPrimaryClip(clip)
                                                    Toast
                                                        .makeText(
                                                            context,
                                                            copiedArtistStr,
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                },
                                            ),
                                )
                            }
                        }
                    }

                    val showQualityBadge = currentFormat?.let { fmt ->
                        val m = fmt.mimeType.lowercase()
                        val c = fmt.codecs.lowercase()
                        m.contains("flac") || c.contains("flac") || fmt.bitrate >= 256000
                    } == true

                    AnimatedVisibility(
                        visible = showQualityBadge,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        val format = currentFormat
                        if (format != null) {
                            val mimeType = format.mimeType.lowercase()
                            val codecs = format.codecs.lowercase()
                            val itag = format.itag
                            val bitrateKbps = format.bitrate / 1000

                            val codecName = when {
                                mimeType.contains("flac") || codecs.contains("flac") -> "FLAC"
                                itag == 251 || codecs.contains("opus") || mimeType.contains("opus") -> "Opus"
                                itag == 140 || itag == 141 || codecs.contains("mp4a") || mimeType.contains("mp4a") || codecs.contains("aac") -> "AAC"
                                else -> "Audio"
                            }

                            val isLosslessOrMax = audioQuality == AudioQuality.MAX || codecName == "FLAC" || bitrateKbps >= 256
                            val badgeText = when {
                                codecName == "FLAC" -> "FLAC • Lossless"
                                isLosslessOrMax && codecName == "Opus" && bitrateKbps > 0 -> "Hi-Res Opus • $bitrateKbps kbps"
                                isLosslessOrMax && codecName == "AAC" && bitrateKbps > 0 -> "HD AAC • $bitrateKbps kbps"
                                bitrateKbps > 0 -> "$codecName • $bitrateKbps kbps"
                                else -> codecName
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isLosslessOrMax) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        } else {
                                            TextBackgroundColor.copy(alpha = 0.08f)
                                        }
                                    )
                                    .clickable {
                                        bottomSheetPageState.show {
                                            ShowMediaInfo(mediaMetadata.id)
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.graphic_eq),
                                    contentDescription = null,
                                    tint = if (isLosslessOrMax) MaterialTheme.colorScheme.primary else TextBackgroundColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(11.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = badgeText.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                        color = if (isLosslessOrMax) MaterialTheme.colorScheme.primary else TextBackgroundColor.copy(alpha = 0.75f),
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (useNewPlayerDesign) {
                    val shareShape =
                        RoundedCornerShape(
                            topStart = 50.dp,
                            bottomStart = 50.dp,
                            topEnd = 3.dp,
                            bottomEnd = 3.dp,
                        )

                    val favShape =
                        RoundedCornerShape(
                            topStart = 3.dp,
                            bottomStart = 3.dp,
                            topEnd = 50.dp,
                            bottomEnd = 50.dp,
                        )

                    val middleShape = RoundedCornerShape(3.dp)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showInlineLyrics) {
                            FilledIconButton(
                                onClick = { isFullScreen = !isFullScreen },
                                shape = if (isNothing) CircleShape else shareShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (isNothing) MaterialTheme.colorScheme.surfaceContainerHigh else textButtonColor,
                                        contentColor = if (isNothing) MaterialTheme.colorScheme.onSurface else iconButtonColor,
                                    ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(3.dp)
                                    .then(
                                        if (isNothing) Modifier.border(
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            CircleShape,
                                        ) else Modifier
                                    ),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.fullscreen),
                                    contentDescription = stringResource(R.string.fullscreen),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }

                        AnimatedContent(targetState = showInlineLyrics, label = "LikeButton") { showLyrics ->
                            if (showLyrics) {
                                val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                                FilledIconButton(
                                    onClick = {
                                        menuState.show {
                                            com.auramusic.music.ui.menu.LyricsMenu(
                                                lyricsProvider = { currentLyrics },
                                                songProvider = { currentSong?.song },
                                                mediaMetadataProvider = { mediaMetadata },
                                                onDismiss = menuState::dismiss,
                                                onShowOffsetDialog = {
                                                    bottomSheetPageState.show {
                                                        ShowOffsetDialog(
                                                            songProvider = { currentSong?.song },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    shape = if (isNothing) CircleShape else favShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = if (isNothing) MaterialTheme.colorScheme.surfaceContainerHigh else textButtonColor,
                                            contentColor = if (isNothing) MaterialTheme.colorScheme.onSurface else iconButtonColor,
                                        ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .padding(3.dp)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                CircleShape,
                                            ) else Modifier
                                        ),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_horiz),
                                        contentDescription = stringResource(R.string.more_options),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                // For episodes, show saved state (inLibrary); for songs, show liked state
                                val isEpisode = currentSong?.song?.isEpisode == true
                                val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true
                                FilledIconButton(
                                    onClick = playerConnection::toggleLike,
                                    shape = if (isNothing) CircleShape else favShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = if (isNothing) MaterialTheme.colorScheme.surfaceContainerHigh else textButtonColor,
                                            contentColor = if (isNothing) (if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) else iconButtonColor,
                                        ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .padding(3.dp)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                                CircleShape,
                                            ) else Modifier
                                        ),
                                ) {
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (isFavorite) {
                                                    R.drawable.favorite
                                                } else {
                                                    R.drawable.favorite_border
                                                },
                                            ),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    AnimatedContent(targetState = showInlineLyrics, label = "ShareButton") { showLyrics ->
                        if (showLyrics) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(if (isNothing) 42.dp else 40.dp)
                                        .clip(if (isNothing) CircleShape else RoundedCornerShape(24.dp))
                                        .background(if (isNothing) Color(0xFF141414) else textButtonColor)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                CircleShape,
                                            ) else Modifier
                                        )
                                        .clickable { isFullScreen = !isFullScreen },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.fullscreen),
                                    contentDescription = null,
                                    tint = if (isNothing) Color.White else iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .size(if (isNothing) 42.dp else 40.dp)
                                        .clip(if (isNothing) CircleShape else RoundedCornerShape(24.dp))
                                        .background(if (isNothing) Color(0xFF141414) else textButtonColor)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                CircleShape,
                                            ) else Modifier
                                        )
                                        .clickable {
                                            val intent =
                                                Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "https://music.youtube.com/watch?v=${mediaMetadata.id}",
                                                    )
                                                }
                                            context.startActivity(Intent.createChooser(intent, null))
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    tint = if (isNothing) Color.White else iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.size(12.dp))

                    AnimatedContent(targetState = showInlineLyrics, label = "LikeButton") { showLyrics ->
                        if (showLyrics) {
                            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                            Box(
                                modifier =
                                    Modifier
                                        .size(if (isNothing) 42.dp else 40.dp)
                                        .clip(if (isNothing) CircleShape else RoundedCornerShape(24.dp))
                                        .background(if (isNothing) Color(0xFF141414) else textButtonColor)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                CircleShape,
                                            ) else Modifier
                                        )
                                        .clickable {
                                            menuState.show {
                                                com.auramusic.music.ui.menu.LyricsMenu(
                                                    lyricsProvider = { currentLyrics },
                                                    songProvider = { currentSong?.song },
                                                    mediaMetadataProvider = { mediaMetadata },
                                                    onDismiss = menuState::dismiss,
                                                    onShowOffsetDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowOffsetDialog(
                                                                songProvider = { currentSong?.song },
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    tint = if (isNothing) Color.White else iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            PlayerMoreMenuButton(
                                mediaMetadata = mediaMetadata,
                                state = state,
                                textButtonColor = textButtonColor,
                                iconButtonColor = iconButtonColor,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            when (sliderStyle) {
                SliderStyle.DEFAULT -> {
                    Slider(
                        value = (sliderPosition ?: effectivePosition).toFloat(),
                        valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                        onValueChange = {
                            if (!isListenTogetherGuest) {
                                sliderPosition = it.toLong()
                            }
                        },
                        onValueChangeFinished = {
                            if (!isListenTogetherGuest) {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else if (isVideoMode) {
                                        videoPlayerManager.seekTo(it)
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            }
                        },
                        enabled = !isListenTogetherGuest,
                        colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                        modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                    )
                }

                SliderStyle.WAVY -> {
                    if (squigglySlider) {
                        SquigglySlider(
                            value = (sliderPosition ?: effectivePosition).toFloat(),
                            valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                            onValueChange = {
                                sliderPosition = it.toLong()
                            },
                            onValueChangeFinished = {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else if (isVideoMode) {
                                        videoPlayerManager.seekTo(it)
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            },
                            modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                            colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            isPlaying = effectiveIsPlaying,
                        )
                    } else {
                        WavySlider(
                            value = (sliderPosition ?: effectivePosition).toFloat(),
                            valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                            onValueChange = {
                                sliderPosition = it.toLong()
                            },
                            onValueChangeFinished = {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else if (isVideoMode) {
                                        videoPlayerManager.seekTo(it)
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            },
                            colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                            isPlaying = effectiveIsPlaying,
                        )
                    }
                }

                SliderStyle.SLIM -> {
                    val maxDuration = (if (duration == C.TIME_UNSET) 0f else duration.toFloat()).coerceAtLeast(0f)
                    val currentSliderValue = (sliderPosition ?: effectivePosition).toFloat().coerceIn(0f, maxDuration)
                    val slimSliderState = remember(maxDuration) {
                        androidx.compose.material3.SliderState(currentSliderValue, 0, 0f..maxDuration)
                    }
                    if (!slimSliderState.isDragging && slimSliderState.value != currentSliderValue) {
                        slimSliderState.value = currentSliderValue
                    }
                    Slider(
                        state = slimSliderState,
                        onValueChange = { newValue ->
                            if (!isListenTogetherGuest) {
                                slimSliderState.value = newValue
                                sliderPosition = newValue.toLong()
                            }
                        },
                        onValueChangeFinished = {
                            if (!isListenTogetherGuest) {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else if (isVideoMode) {
                                        videoPlayerManager.seekTo(it)
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            }
                        },
                        enabled = !isListenTogetherGuest,
                        thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            )
                        },
                        modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding + 4.dp),
            ) {
                Text(
                    text = makeTimeString(sliderPosition ?: effectivePosition),
                    style = if (isNothing) MaterialTheme.typography.labelMedium.copy(fontFamily = geistMonoFontFamily) else MaterialTheme.typography.labelMedium,
                    color = TextBackgroundColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = if (duration != C.TIME_UNSET) makeTimeString(duration) else "",
                    style = if (isNothing) MaterialTheme.typography.labelMedium.copy(fontFamily = geistMonoFontFamily) else MaterialTheme.typography.labelMedium,
                    color = TextBackgroundColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(24.dp))

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Column {
                    if (useNewPlayerDesign) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding),
                        ) {
                            val backInteractionSource = remember { MutableInteractionSource() }
                            val nextInteractionSource = remember { MutableInteractionSource() }
                            val playPauseInteractionSource = remember { MutableInteractionSource() }

                            val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()
                            val isBackPressed by backInteractionSource.collectIsPressedAsState()
                            val isNextPressed by nextInteractionSource.collectIsPressedAsState()

                            val playPauseWeight by animateFloatAsState(
                                targetValue =
                                    if (isPlayPausePressed) {
                                        1.9f
                                    } else if (isBackPressed || isNextPressed) {
                                        1.1f
                                    } else {
                                        1.3f
                                    },
                                animationSpec =
                                    spring(
                                        dampingRatio = 0.6f,
                                        stiffness = 500f,
                                    ),
                                label = "playPauseWeight",
                            )

                            val backButtonWeight by animateFloatAsState(
                                targetValue =
                                    if (isBackPressed) {
                                        0.65f
                                    } else if (isPlayPausePressed) {
                                        0.35f
                                    } else {
                                        0.45f
                                    },
                                animationSpec =
                                    spring(
                                        dampingRatio = 0.6f,
                                        stiffness = 500f,
                                    ),
                                label = "backButtonWeight",
                            )

                            val nextButtonWeight by animateFloatAsState(
                                targetValue =
                                    if (isNextPressed) {
                                        0.65f
                                    } else if (isPlayPausePressed) {
                                        0.35f
                                    } else {
                                        0.45f
                                    },
                                animationSpec =
                                    spring(
                                        dampingRatio = 0.6f,
                                        stiffness = 500f,
                                    ),
                                label = "nextButtonWeight",
                            )

                            FilledIconButton(
                                onClick = playerConnection::seekToPrevious,
                                enabled = canSkipPrevious && !isListenTogetherGuest,
                                shape = RoundedCornerShape(50),
                                interactionSource = backInteractionSource,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (isNothing) Color(0xFF141414) else sideButtonContainerColor,
                                        contentColor = if (isNothing) Color.White else sideButtonContentColor,
                                    ),
                                modifier =
                                    Modifier
                                        .height(68.dp)
                                        .weight(backButtonWeight)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                RoundedCornerShape(50),
                                            ) else Modifier
                                        ),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_previous),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            FilledIconButton(
                                onClick = {
                                    if (isListenTogetherGuest) {
                                        playerConnection.toggleMute()
                                        return@FilledIconButton
                                    }
                                    if (isCasting) {
                                        if (castIsPlaying) {
                                            castHandler?.pause()
                                        } else {
                                            castHandler?.play()
                                        }
                                    } else if (playbackState == STATE_ENDED) {
                                        playerConnection.player.seekTo(0, 0)
                                        playerConnection.player.playWhenReady = true
                                    } else if (isVideoMode) {
                                        videoPlayerManager.togglePlayPause()
                                    } else {
                                        playerConnection.togglePlayPause()
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                interactionSource = playPauseInteractionSource,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (isNothing) (if (effectiveIsPlaying) MaterialTheme.colorScheme.primary else Color(0xFF141414)) else textButtonColor,
                                        contentColor = if (isNothing) (if (effectiveIsPlaying) MaterialTheme.colorScheme.onPrimary else Color.White) else iconButtonColor,
                                    ),
                                modifier =
                                    Modifier
                                        .height(68.dp)
                                        .weight(playPauseWeight)
                                        .focusRequester(focusRequester)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                                                RoundedCornerShape(50),
                                            ) else Modifier
                                        ),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    if (isNothing) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (effectiveIsPlaying) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (isListenTogetherGuest) {
                                                    if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                                } else {
                                                    if (effectiveIsPlaying) R.drawable.pause else R.drawable.play
                                                },
                                            ),
                                        contentDescription =
                                            if (isListenTogetherGuest) {
                                                if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
                                            } else {
                                                if (effectiveIsPlaying) stringResource(R.string.pause) else stringResource(R.string.play)
                                            },
                                        modifier = Modifier.size(if (isNothing) 26.dp else 32.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text =
                                            if (isListenTogetherGuest) {
                                                if (isMuted) stringResource(R.string.unmute).let { if (isNothing) it.uppercase() else it } else stringResource(R.string.mute).let { if (isNothing) it.uppercase() else it }
                                            } else {
                                                if (effectiveIsPlaying) stringResource(R.string.pause).let { if (isNothing) it.uppercase() else it } else stringResource(R.string.play).let { if (isNothing) it.uppercase() else it }
                                            },
                                        style = if (isNothing) MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = ndotFontFamily,
                                            letterSpacing = 2.sp,
                                        ) else MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            FilledIconButton(
                                onClick = playerConnection::seekToNext,
                                enabled = canSkipNext && !isListenTogetherGuest,
                                shape = RoundedCornerShape(50),
                                interactionSource = nextInteractionSource,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (isNothing) Color(0xFF141414) else sideButtonContainerColor,
                                        contentColor = if (isNothing) Color.White else sideButtonContentColor,
                                    ),
                                modifier =
                                    Modifier
                                        .height(68.dp)
                                        .weight(nextButtonWeight)
                                        .then(
                                            if (isNothing) Modifier.border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                RoundedCornerShape(50),
                                            ) else Modifier
                                        ),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_next),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                val isRepeatActive = repeatMode != Player.REPEAT_MODE_OFF
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .align(Alignment.Center)
                                        .then(
                                            if (isNothing) Modifier
                                                .clip(CircleShape)
                                                .background(if (isRepeatActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color(0xFF141414))
                                                .border(
                                                    BorderStroke(1.dp, if (isRepeatActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f)),
                                                    CircleShape,
                                                )
                                            else Modifier
                                        ),
                                ) {
                                    ResizableIconButton(
                                        icon =
                                            when (repeatMode) {
                                                Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                                Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                                else -> throw IllegalStateException()
                                            },
                                        color = if (isNothing) (if (isRepeatActive) MaterialTheme.colorScheme.primary else Color.White) else TextBackgroundColor,
                                        modifier =
                                            Modifier
                                                .size(if (isNothing) 26.dp else 32.dp)
                                                .padding(if (isNothing) 0.dp else 4.dp)
                                                .align(Alignment.Center)
                                                .alpha(
                                                    if (isListenTogetherGuest || repeatMode == Player.REPEAT_MODE_OFF) 0.5f else 1f,
                                                ),
                                        enabled = !isListenTogetherGuest,
                                        onClick = {
                                            playerConnection.player.toggleRepeatMode()
                                        },
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .then(
                                            if (isNothing) Modifier
                                                .fillMaxWidth()
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .border(
                                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                                                )
                                            else Modifier
                                                .size(48.dp)
                                                .align(Alignment.Center)
                                        ),
                                ) {
                                    ResizableIconButton(
                                        icon = R.drawable.skip_previous,
                                        enabled = canSkipPrevious && !isListenTogetherGuest,
                                        color = if (isNothing) MaterialTheme.colorScheme.onSurface else TextBackgroundColor,
                                        modifier =
                                            Modifier
                                                .size(if (isNothing) 26.dp else 32.dp)
                                                .align(Alignment.Center)
                                                .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                        onClick = playerConnection::seekToPrevious,
                                    )
                                }
                            }

                            Spacer(Modifier.width(if (isNothing) 4.dp else 8.dp))

                            Box(
                                modifier =
                                    Modifier
                                        .then(
                                            if (isNothing) Modifier
                                                .weight(1.35f)
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White)
                                            else Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(playPauseRoundness))
                                                .background(textButtonColor)
                                        )
                                        .clickable {
                                            if (isListenTogetherGuest) {
                                                playerConnection.toggleMute()
                                                return@clickable
                                            }
                                            if (isCasting) {
                                                if (castIsPlaying) {
                                                    castHandler?.pause()
                                                } else {
                                                    castHandler?.play()
                                                }
                                            } else if (playbackState == STATE_ENDED) {
                                                playerConnection.player.seekTo(0, 0)
                                                playerConnection.player.playWhenReady = true
                                            } else if (isVideoMode) {
                                                videoPlayerManager.togglePlayPause()
                                            } else {
                                                playerConnection.player.togglePlayPause()
                                            }
                                        }
                                        .focusRequester(focusRequester),
                            ) {
                                Image(
                                    painter =
                                        painterResource(
                                            if (isListenTogetherGuest) {
                                                if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                            } else if (playbackState ==
                                                STATE_ENDED
                                            ) {
                                                R.drawable.replay
                                            } else if (effectiveIsPlaying) {
                                                R.drawable.pause
                                            } else {
                                                R.drawable.play
                                            },
                                        ),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(if (isNothing) Color.Black else iconButtonColor),
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(if (isNothing) 30.dp else 36.dp),
                                )
                            }

                            Spacer(Modifier.width(if (isNothing) 4.dp else 8.dp))

                            Box(modifier = Modifier.weight(1f)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .then(
                                            if (isNothing) Modifier
                                                .fillMaxWidth()
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .border(
                                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp),
                                                )
                                            else Modifier
                                                .size(48.dp)
                                                .align(Alignment.Center)
                                        ),
                                ) {
                                    ResizableIconButton(
                                        icon = R.drawable.skip_next,
                                        enabled = canSkipNext && !isListenTogetherGuest,
                                        color = if (isNothing) MaterialTheme.colorScheme.onSurface else TextBackgroundColor,
                                        modifier =
                                            Modifier
                                                .size(if (isNothing) 26.dp else 32.dp)
                                                .align(Alignment.Center)
                                                .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                        onClick = playerConnection::seekToNext,
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                val isEpisode = currentSong?.song?.isEpisode == true
                                val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .align(Alignment.Center)
                                        .then(
                                            if (isNothing) Modifier
                                                .clip(CircleShape)
                                                .background(if (isFavorite) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color(0xFF141414))
                                                .border(
                                                    BorderStroke(1.dp, if (isFavorite) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f)),
                                                    CircleShape,
                                                )
                                            else Modifier
                                        ),
                                ) {
                                    ResizableIconButton(
                                        icon = if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
                                        color = if (isFavorite) MaterialTheme.colorScheme.primary else if (isNothing) Color.White else TextBackgroundColor,
                                        modifier =
                                            Modifier
                                                .size(if (isNothing) 26.dp else 32.dp)
                                                .padding(if (isNothing) 0.dp else 4.dp)
                                                .align(Alignment.Center),
                                        onClick = playerConnection::toggleLike,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (LocalConfiguration.current.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> {
                // Calculate vertical padding like OuterTune
                val density = LocalDensity.current
                val verticalPadding =
                    max(
                        WindowInsets.systemBars.getTop(density),
                        WindowInsets.systemBars.getBottom(density),
                    )
                val verticalPaddingDp = with(density) { verticalPadding.toDp() }
                val verticalWindowInsets = WindowInsets(left = 0.dp, top = verticalPaddingDp, right = 0.dp, bottom = verticalPaddingDp)

                Row(
                    modifier =
                        Modifier
                            .windowInsetsPadding(
                                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).add(verticalWindowInsets),
                            ).padding(bottom = 24.dp)
                            .fillMaxSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .nestedScroll(state.preUpPostDownNestedScrollConnection),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = when {
                                inlineMode == NowPlayingInlineMode.QUEUE -> 3
                                inlineMode == NowPlayingInlineMode.LYRICS -> 2
                                isVideoMode -> 1
                                else -> 0
                            },
                            label = "LyricsOrVideoLandscape",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { visualState ->
                            when (visualState) {
                                3 -> {
                                    InlineQueueView(
                                        textColor = TextBackgroundColor,
                                    )
                                }
                                2 -> {
                                    InlineLyricsView(
                                        mediaMetadata = mediaMetadata,
                                        showLyrics = showInlineLyrics,
                                        positionProvider = { effectivePosition },
                                    )
                                }
                                1 -> {
                                    PlayerVideoView(
                                        videoPlayerManager = videoPlayerManager,
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                        isLandscape = true,
                                    )
                                }
                                else -> {
                                    Thumbnail(
                                        sliderPositionProvider = sliderPositionProvider,
                                        modifier = Modifier.animateContentSize(),
                                        isPlayerExpanded = isExpandedProvider,
                                        isLandscape = true,
                                        isListenTogetherGuest = isListenTogetherGuest,
                                        gradientColors = gradientColors,
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            Modifier
                                .weight(if (showInlineLyrics) 0.65f else 1f, false)
                                .animateContentSize()
                                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
                    ) {
                        SongVideoSwitch(
                            isVideoMode = isVideoMode,
                            isVideoAvailable = isVideoAvailable,
                            onModeChange = { enabled ->
                                inlineMode = NowPlayingInlineMode.MEDIA
                                showInlineLyrics = false
                                if (!enabled) {
                                    val videoPos = videoPlayerManager.videoPlayer.value?.currentPosition
                                    if (videoPos != null && videoPos > 0) {
                                        position = videoPos
                                    }
                                }
                                videoPlayerManager.setVideoMode(enabled)
                            },
                            modifier = Modifier.padding(bottom = 6.dp),
                        )

                        PlayerInlineModeSwitcher(
                            mode = inlineMode,
                            isVideoMode = isVideoMode,
                            onModeSelected = { selected ->
                                inlineMode = selected
                                showInlineLyrics = (selected == NowPlayingInlineMode.LYRICS)
                            },
                            textColor = TextBackgroundColor,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Spacer(Modifier.weight(1f))

                        mediaMetadata?.let {
                            controlsContent(it)
                        }

                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            else -> {
                var showModernAudioSheet by rememberSaveable { mutableStateOf(false) }
                if (showModernAudioSheet) {
                    AudioAndMixBottomSheet(
                        onDismiss = { showModernAudioSheet = false },
                    )
                }

                if (useNewPlayerDesign && mediaMetadata != null && inlineMode == NowPlayingInlineMode.MEDIA) {
                    val currentMeta = mediaMetadata!!
                    ModernCanvasNowPlaying(
                        mediaMetadata = currentMeta,
                        gradientColors = gradientColors,
                        effectivePosition = effectivePosition,
                        duration = duration,
                        isPlaying = effectiveIsPlaying,
                        isVideoMode = isVideoMode,
                        isVideoAvailable = isVideoAvailable,
                        videoPlayerManager = videoPlayerManager,
                        sleepTimerEnabled = sleepTimerEnabled,
                        sleepTimerTimeLeft = sleepTimerTimeLeft,
                        onCollapse = { state.collapseSoft() },
                        onSeek = { targetMs ->
                            if (isCasting) {
                                castHandler?.seekTo(targetMs)
                            } else if (isVideoMode) {
                                videoPlayerManager.seekTo(targetMs)
                                playerConnection.player.seekTo(targetMs)
                            } else {
                                playerConnection.player.seekTo(targetMs)
                            }
                            position = targetMs
                        },
                        onOpenAudioStudio = { showModernAudioSheet = true },
                        onOpenSleepTimer = {
                            if (sleepTimerEnabled) {
                                playerConnection.service.sleepTimer?.clear()
                            } else {
                                showSleepTimerDialog = true
                            }
                        },
                        onOpenFullLyrics = {
                            inlineMode = NowPlayingInlineMode.LYRICS
                            showInlineLyrics = true
                        },
                        onOpenQueueSheet = { queueSheetState.expandSoft() },
                        onOpenMenu = {
                            menuState.show {
                                PlayerMenu(
                                    mediaMetadata = currentMeta,
                                    playerBottomSheetState = state,
                                    onShowDetailsDialog = {
                                        bottomSheetPageState.show {
                                            ShowMediaInfo(currentMeta.id)
                                        }
                                    },
                                    onDismiss = menuState::dismiss,
                                )
                            }
                        },
                        onVideoModeChange = { enabled ->
                            if (!enabled) {
                                val videoPos = videoPlayerManager.videoPlayer.value?.currentPosition
                                if (videoPos != null && videoPos > 0) {
                                    position = videoPos
                                }
                            }
                            videoPlayerManager.setVideoMode(enabled)
                        },
                        isPlayerExpanded = state.isExpanded,
                        nestedScrollConnection = state.preUpPostDownNestedScrollConnection,
                    )
                } else {
                val bottomPadding by animateDpAsState(
                    targetValue = if (isFullScreen) 0.dp else queueSheetState.collapsedBound,
                    label = "bottomPadding",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                            .padding(bottom = bottomPadding)
                            .animateContentSize(),
                ) {
                    // Top App Bar matching YouTube Music: [ v ] [ 🎧 | ▶️ ] [ Cast ]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { state.collapseSoft() },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.expand_more),
                                contentDescription = null,
                                tint = TextBackgroundColor,
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        SongVideoSwitch(
                            isVideoMode = isVideoMode,
                            isVideoAvailable = isVideoAvailable,
                            onModeChange = { enabled ->
                                inlineMode = NowPlayingInlineMode.MEDIA
                                showInlineLyrics = false
                                if (!enabled) {
                                    val videoPos = videoPlayerManager.videoPlayer.value?.currentPosition
                                    if (videoPos != null && videoPos > 0) {
                                        position = videoPos
                                    }
                                }
                                videoPlayerManager.setVideoMode(enabled)
                            },
                        )

                        Spacer(Modifier.weight(1f))

                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CastButton(
                                tintColor = TextBackgroundColor,
                            )
                        }
                    }

                    // 1-Tap Inline Switcher: Art/Video | Lyrics | Queue
                    PlayerInlineModeSwitcher(
                        mode = inlineMode,
                        isVideoMode = isVideoMode,
                        onModeSelected = { selected ->
                            inlineMode = selected
                            showInlineLyrics = (selected == NowPlayingInlineMode.LYRICS)
                        },
                        textColor = TextBackgroundColor,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = when {
                                inlineMode == NowPlayingInlineMode.QUEUE -> 3
                                inlineMode == NowPlayingInlineMode.LYRICS -> 2
                                isVideoMode -> 1
                                else -> 0
                            },
                            label = "LyricsOrVideoPortrait",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { visualState ->
                            when (visualState) {
                                3 -> {
                                    InlineQueueView(
                                        textColor = TextBackgroundColor,
                                    )
                                }
                                2 -> {
                                    InlineLyricsView(
                                        mediaMetadata = mediaMetadata,
                                        showLyrics = showInlineLyrics,
                                        positionProvider = { effectivePosition },
                                    )
                                }
                                1 -> {
                                    PlayerVideoView(
                                        videoPlayerManager = videoPlayerManager,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = PlayerHorizontalPadding),
                                        isLandscape = false,
                                    )
                                }
                                else -> {
                                    Thumbnail(
                                        sliderPositionProvider = sliderPositionProvider,
                                        modifier = Modifier.nestedScroll(state.preUpPostDownNestedScrollConnection),
                                        isPlayerExpanded = isExpandedProvider,
                                        isListenTogetherGuest = isListenTogetherGuest,
                                        gradientColors = gradientColors,
                                    )
                                }
                            }
                        }
                    }

                    mediaMetadata?.let {
                        controlsContent(it)
                    }

                    Spacer(Modifier.height(10.dp))

                    var showAudioAndMixSheet by rememberSaveable { mutableStateOf(false) }
                    if (showAudioAndMixSheet) {
                        AudioAndMixBottomSheet(
                            onDismiss = { showAudioAndMixSheet = false },
                        )
                    }

                    // 5-Tile Zero-Menu Quick-Action Dock: AutoEQ | NeuralMix | Lyrics | Queue | Sleep Timer
                    NowPlayingQuickActionDock(
                        isAutoEqActive = eqState.activeProfileId != null,
                        autoEqBadge = if (eqState.activeProfileId != null) "ON" else null,
                        isNeuralMixActive = automixMode != AutomixMode.OFF,
                        neuralMixBadge = when (automixMode) {
                            AutomixMode.OFF -> null
                            AutomixMode.CROSSFADE -> "XF"
                            AutomixMode.SMART_AUTOMIX -> "MIX"
                            AutomixMode.NEURALMIX_FX -> "FX"
                        },
                        isLyricsActive = inlineMode == NowPlayingInlineMode.LYRICS,
                        isQueueActive = inlineMode == NowPlayingInlineMode.QUEUE,
                        isSleepTimerActive = sleepTimerEnabled,
                        sleepTimerBadge = if (sleepTimerEnabled) {
                            "${((sleepTimerTimeLeft + 59_999L) / 60_000L).coerceAtLeast(1)}m"
                        } else {
                            null
                        },
                        onAutoEqClick = {
                            state.collapseSoft()
                            navController.navigate("equalizer")
                        },
                        onNeuralMixClick = { showAudioAndMixSheet = true },
                        onLyricsClick = {
                            inlineMode = if (inlineMode == NowPlayingInlineMode.LYRICS) {
                                NowPlayingInlineMode.MEDIA
                            } else {
                                NowPlayingInlineMode.LYRICS
                            }
                        },
                        onQueueClick = {
                            inlineMode = if (inlineMode == NowPlayingInlineMode.QUEUE) {
                                NowPlayingInlineMode.MEDIA
                            } else {
                                NowPlayingInlineMode.QUEUE
                            }
                        },
                        onSleepTimerClick = {
                            if (sleepTimerEnabled) {
                                playerConnection.service.sleepTimer?.clear()
                            } else {
                                showSleepTimerDialog = true
                            }
                        },
                        surfaceTint = textButtonColor.copy(alpha = 0.14f),
                        contentTint = TextBackgroundColor,
                    )

                    Spacer(Modifier.height(16.dp))
                }
                }
            }
        }

        val isModernCanvasMode =
            LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE &&
                useNewPlayerDesign &&
                mediaMetadata != null &&
                inlineMode == NowPlayingInlineMode.MEDIA

        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            Queue(
                state = queueSheetState,
                playerBottomSheetState = state,
                background =
                    if (useBlackBackground) {
                        Color.Black
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                onBackgroundColor = onBackgroundColor,
                TextBackgroundColor = TextBackgroundColor,
                textButtonColor = textButtonColor,
                iconButtonColor = iconButtonColor,
                pureBlack = pureBlack,
                showInlineLyrics = showInlineLyrics,
                playerBackground = playerBackground,
                onToggleLyrics = {
                    inlineMode = if (inlineMode == NowPlayingInlineMode.LYRICS) {
                        NowPlayingInlineMode.MEDIA
                    } else {
                        NowPlayingInlineMode.LYRICS
                    }
                },
                hideCollapsedBar = isModernCanvasMode,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
    mediaMetadata: MediaMetadata?,
    showLyrics: Boolean,
    positionProvider: () -> Long,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
    val context = LocalContext.current
    val database = LocalDatabase.current

    var appInForeground by remember {
        mutableStateOf(
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
        )
    }
    DisposableEffect(Unit) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer =
            LifecycleEventObserver { _, _ ->
                appInForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val nextMetadata =
        remember(queueWindows, currentWindowIndex) {
            if (currentWindowIndex >= 0 && currentWindowIndex + 1 < queueWindows.size) {
                queueWindows[currentWindowIndex + 1].mediaItem.metadata
            } else {
                null
            }
        }

    LaunchedEffect(mediaMetadata?.id, currentLyrics) {
        if (mediaMetadata != null && currentLyrics == null) {
            delay(500)
            withContext(Dispatchers.IO) {
                try {
                    val entryPoint =
                        EntryPointAccessors.fromApplication(
                            context.applicationContext,
                            com.auramusic.music.di.LyricsHelperEntryPoint::class.java,
                        )
                    val lyricsHelper = entryPoint.lyricsHelper()
                    val fetchedLyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
                    database.query {
                        upsert(LyricsEntity(mediaMetadata.id, fetchedLyricsWithProvider.lyrics, fetchedLyricsWithProvider.provider))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }
    }

    // Prefetch lyrics for the next queue item only while the lyrics pane is visible, the app is in the
    // foreground, and the current track's lyrics row has finished loading (avoids competing with the
    // active fetch).
    LaunchedEffect(
        nextMetadata?.id,
        showLyrics,
        appInForeground,
        mediaMetadata?.id,
        currentLyrics,
    ) {
        if (!showLyrics || !appInForeground || nextMetadata == null) return@LaunchedEffect
        val loadedForCurrent =
            currentLyrics?.let { lyrics ->
                mediaMetadata == null || lyrics.id == mediaMetadata.id
            } == true
        if (mediaMetadata != null && !loadedForCurrent) return@LaunchedEffect
        val nextId = nextMetadata.id
        delay(400)
        if (!showLyrics || !appInForeground || !isActive) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val existing = database.lyrics(nextId).first()
                if (existing != null) return@withContext
                val entryPoint =
                    EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        com.auramusic.music.di.LyricsHelperEntryPoint::class.java,
                    )
                val lyricsHelper = entryPoint.lyricsHelper()
                val fetched = lyricsHelper.getLyrics(nextMetadata)
                database.query {
                    upsert(LyricsEntity(nextId, fetched.lyrics, fetched.provider))
                }
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            lyrics == null -> {
                ContainedLoadingIndicator()
            }

            lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
                Text(
                    text = stringResource(R.string.lyrics_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }

            else -> {
                val lyricsContent: @Composable () -> Unit = {
                    Lyrics(
                        sliderPositionProvider = positionProvider,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        showLyrics = showLyrics,
                    )
                }
                ProvideTextStyle(
                    value =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        ),
                ) {
                    lyricsContent()
                }
            }
        }
    }
}

@Composable
private fun PlayerMoreMenuButton(
    mediaMetadata: MediaMetadata,
    state: BottomSheetState,
    textButtonColor: Color,
    iconButtonColor: Color,
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val isNothing = LocalNothingTheme.current

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(if (isNothing) 42.dp else 40.dp)
                .clip(if (isNothing) CircleShape else RoundedCornerShape(24.dp))
                .background(if (isNothing) Color(0xFF141414) else textButtonColor)
                .then(
                    if (isNothing) Modifier.border(
                        BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        CircleShape,
                    ) else Modifier
                )
                .clickable {
                    menuState.show {
                        PlayerMenu(
                            mediaMetadata = mediaMetadata,
                            playerBottomSheetState = state,
                            onShowDetailsDialog = {
                                mediaMetadata.id.let {
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(it)
                                    }
                                }
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
    ) {
        Image(
            painter = painterResource(R.drawable.more_horiz),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (isNothing) Color.White else iconButtonColor),
        )
    }
}
