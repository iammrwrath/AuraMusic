package com.auramusic.music.desktop.audio

import com.auramusic.music.desktop.api.DesktopLyricsService
import com.auramusic.music.desktop.api.YouTubeDesktopClient
import com.auramusic.music.desktop.data.DesktopEqPreset
import com.auramusic.music.desktop.data.DesktopPlaybackState
import com.auramusic.music.desktop.data.DesktopRepeatMode
import com.auramusic.music.desktop.data.DesktopStorage
import com.auramusic.music.desktop.data.DesktopTrack
import com.auramusic.music.desktop.data.DesktopUserSettings
import com.auramusic.music.desktop.data.LyricLine
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object DesktopAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _playbackState = MutableStateFlow(DesktopPlaybackState.IDLE)
    val playbackState: StateFlow<DesktopPlaybackState> = _playbackState.asStateFlow()

    private val _currentTrack = MutableStateFlow<DesktopTrack?>(null)
    val currentTrack: StateFlow<DesktopTrack?> = _currentTrack.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(0.8f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _queue = MutableStateFlow<List<DesktopTrack>>(emptyList())
    val queue: StateFlow<List<DesktopTrack>> = _queue.asStateFlow()

    private val _queueIndex = MutableStateFlow(0)
    val queueIndex: StateFlow<Int> = _queueIndex.asStateFlow()

    private val _repeatMode = MutableStateFlow(DesktopRepeatMode.NONE)
    val repeatMode: StateFlow<DesktopRepeatMode> = _repeatMode.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _currentLyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val currentLyrics: StateFlow<List<LyricLine>> = _currentLyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var fadeInJob: Job? = null
    private var crossfadeTriggeredForTrackId: String? = null
    private val isPlatformInitialized = AtomicBoolean(false)

    init {
        try {
            Platform.startup {
                isPlatformInitialized.set(true)
            }
        } catch (e: IllegalStateException) {
            // Already initialized
            isPlatformInitialized.set(true)
        } catch (t: Throwable) {
            println("[DesktopAudioPlayer] JavaFX Platform init note: ${t.message}")
        }

        // Observe persisted Audio & Mix settings and apply them live
        scope.launch {
            DesktopStorage.userData.collect { userData ->
                val settings = userData.settings
                _volume.value = settings.volume.coerceIn(0.0f, 1.0f)
                applyAudioSettings(settings)
            }
        }
    }

    private fun effectiveVolume(settings: DesktopUserSettings = DesktopStorage.userData.value.settings): Double {
        val base = _volume.value.coerceIn(0.0f, 1.0f).toDouble()
        return if (settings.replayGainEnabled) (base * 0.85).coerceIn(0.0, 1.0) else base
    }

    private fun applyAudioSettings(settings: DesktopUserSettings) {
        runOnFx {
            val player = mediaPlayer ?: return@runOnFx
            try {
                player.volume = effectiveVolume(settings)
                val combinedRate = (settings.playbackSpeed * settings.playbackPitch).coerceIn(0.5f, 2.0f)
                player.rate = combinedRate.toDouble()

                val preset = runCatching { DesktopEqPreset.valueOf(settings.eqPreset) }
                    .getOrDefault(DesktopEqPreset.FLAT)
                val gains = when (preset) {
                    DesktopEqPreset.FLAT -> doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
                    DesktopEqPreset.BASS_BOOST -> doubleArrayOf(6.0, 5.0, 3.5, 1.5, 0.0, 0.0, 0.0, 1.0, 1.5, 2.0)
                    DesktopEqPreset.VOCAL -> doubleArrayOf(-2.0, -1.5, 0.0, 2.0, 4.0, 4.5, 3.0, 1.0, 0.0, -1.0)
                    DesktopEqPreset.STUDIO -> doubleArrayOf(1.5, 1.0, 0.5, 0.0, 0.0, 0.5, 1.5, 2.0, 2.5, 2.0)
                }
                val eq = player.audioEqualizer
                eq.isEnabled = preset != DesktopEqPreset.FLAT
                val bands = eq.bands
                for (i in 0 until minOf(bands.size, gains.size)) {
                    bands[i].gain = gains[i]
                }
            } catch (e: Exception) {
                println("[DesktopAudioPlayer] Error applying audio settings: ${e.message}")
            }
        }
    }

    private fun runOnFx(action: () -> Unit) {
        if (isPlatformInitialized.get()) {
            Platform.runLater(action)
        } else {
            action()
        }
    }

    private var playbackJob: Job? = null
    private var lyricsJob: Job? = null

    fun playTrack(track: DesktopTrack, newQueue: List<DesktopTrack> = listOf(track)) {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            _queue.value = newQueue
            val idx = newQueue.indexOfFirst { it.id == track.id }
            _queueIndex.value = if (idx >= 0) idx else 0
            startTrackPlayback(track)
        }
    }

    private suspend fun startTrackPlayback(track: DesktopTrack, fadeIn: Boolean = false) {
        _currentTrack.value = track
        _playbackState.value = DesktopPlaybackState.BUFFERING
        _lastError.value = null
        _currentPositionMs.value = 0L
        _durationMs.value = track.durationSeconds * 1000L
        _currentLyrics.value = emptyList()
        crossfadeTriggeredForTrackId = null
        fadeInJob?.cancel()
        lyricsJob?.cancel()

        DesktopStorage.addToHistory(track)

        // Fetch lyrics concurrently
        _isLoadingLyrics.value = true
        lyricsJob = scope.launch {
            try {
                val lyrics = DesktopLyricsService.getLyrics(track.title, track.artist, track.durationSeconds)
                if (_currentTrack.value?.id == track.id) {
                    _currentLyrics.value = lyrics
                }
            } finally {
                if (_currentTrack.value?.id == track.id) {
                    _isLoadingLyrics.value = false
                }
            }
        }

        // Fetch streaming URL from YouTube
        val streamUrl = YouTubeDesktopClient.getStreamUrl(track.id)
        if (streamUrl.isNullOrBlank()) {
            val msg = "Unable to load audio stream for ${track.title}"
            println("[DesktopAudioPlayer] $msg")
            _lastError.value = msg
            _playbackState.value = DesktopPlaybackState.ERROR
            return
        }

        val currentSettings = DesktopStorage.userData.value.settings
        val targetVolume = effectiveVolume(currentSettings)

        runOnFx {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.dispose()

                val media = Media(streamUrl)
                val player = MediaPlayer(media).apply {
                    volume = if (fadeIn) 0.05 else targetVolume

                    setOnReady {
                        val dur = media.duration
                        if (dur != null && !dur.isUnknown) {
                            _durationMs.value = dur.toMillis().toLong()
                        }
                        applyAudioSettings(DesktopStorage.userData.value.settings)
                        if (fadeIn) {
                            volume = 0.05
                            startFadeIn(this, DesktopStorage.userData.value.settings.crossfadeSeconds.coerceIn(1, 12))
                        }
                        _playbackState.value = DesktopPlaybackState.PLAYING
                        startProgressTracker()
                    }

                    setOnPlaying {
                        _lastError.value = null
                        _playbackState.value = DesktopPlaybackState.PLAYING
                        startProgressTracker()
                    }

                    setOnPaused {
                        _playbackState.value = DesktopPlaybackState.PAUSED
                    }

                    setOnEndOfMedia {
                        onTrackEnded()
                    }

                    setOnError {
                        val msg = error?.message ?: "MediaPlayer playback error"
                        println("[DesktopAudioPlayer] MediaPlayer error: $msg")
                        _lastError.value = msg
                        _playbackState.value = DesktopPlaybackState.ERROR
                    }
                }
                mediaPlayer = player
                player.play()
            } catch (e: Exception) {
                val msg = e.message ?: "Playback initialization error"
                println("[DesktopAudioPlayer] Playback initialization error: $msg")
                _lastError.value = msg
                _playbackState.value = DesktopPlaybackState.ERROR
            }
        }
    }

    private fun startFadeIn(player: MediaPlayer, seconds: Int) {
        fadeInJob?.cancel()
        fadeInJob = scope.launch {
            val steps = (seconds * 5).coerceAtLeast(5)
            for (step in 1..steps) {
                if (!isActive || mediaPlayer !== player) break
                val fraction = step.toDouble() / steps.toDouble()
                val vol = effectiveVolume() * fraction
                runOnFx {
                    if (mediaPlayer === player) {
                        player.volume = vol
                    }
                }
                delay(200)
            }
        }
    }

    fun togglePlayPause() {
        when (_playbackState.value) {
            DesktopPlaybackState.PLAYING -> pause()
            DesktopPlaybackState.PAUSED -> resume()
            DesktopPlaybackState.IDLE, DesktopPlaybackState.ERROR -> {
                _currentTrack.value?.let { track ->
                    scope.launch { startTrackPlayback(track) }
                }
            }
            DesktopPlaybackState.BUFFERING -> { /* no-op while buffering */ }
        }
    }

    fun pause() {
        runOnFx {
            mediaPlayer?.pause()
            _playbackState.value = DesktopPlaybackState.PAUSED
        }
    }

    fun resume() {
        runOnFx {
            mediaPlayer?.play()
            _playbackState.value = DesktopPlaybackState.PLAYING
            startProgressTracker()
        }
    }

    fun seekTo(positionMs: Long) {
        _currentPositionMs.value = positionMs
        runOnFx {
            mediaPlayer?.seek(Duration.millis(positionMs.toDouble()))
        }
    }

    fun setVolume(newVolume: Float) {
        val clamped = newVolume.coerceIn(0.0f, 1.0f)
        _volume.value = clamped
        runOnFx {
            mediaPlayer?.volume = effectiveVolume()
        }
        scope.launch {
            DesktopStorage.updateSettings { it.copy(volume = clamped) }
        }
    }

    fun next() {
        val q = _queue.value
        if (q.isEmpty()) return
        val nextIdx = if (_shuffle.value) {
            q.indices.random()
        } else {
            (_queueIndex.value + 1) % q.size
        }
        _queueIndex.value = nextIdx
        scope.launch {
            startTrackPlayback(q[nextIdx])
        }
    }

    fun previous() {
        val q = _queue.value
        if (q.isEmpty()) return
        if (_currentPositionMs.value > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (_queueIndex.value - 1 < 0) q.size - 1 else _queueIndex.value - 1
        _queueIndex.value = prevIdx
        scope.launch {
            startTrackPlayback(q[prevIdx])
        }
    }

    fun toggleRepeat() {
        _repeatMode.value = when (_repeatMode.value) {
            DesktopRepeatMode.NONE -> DesktopRepeatMode.ALL
            DesktopRepeatMode.ALL -> DesktopRepeatMode.ONE
            DesktopRepeatMode.ONE -> DesktopRepeatMode.NONE
        }
    }

    fun toggleShuffle() {
        _shuffle.value = !_shuffle.value
    }

    fun play() = resume()
    fun skipToNext() = next()
    fun skipToPrevious() = previous()
    fun toggleRepeatMode() = toggleRepeat()

    fun playQueue(tracks: List<DesktopTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val validIndex = startIndex.coerceIn(0, tracks.size - 1)
        playTrack(tracks[validIndex], tracks)
    }

    fun removeFromQueue(index: Int) {
        val current = _queue.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _queue.value = current
            if (index < _queueIndex.value) {
                _queueIndex.value -= 1
            } else if (_queueIndex.value >= current.size) {
                _queueIndex.value = (current.size - 1).coerceAtLeast(0)
            }
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _queueIndex.value = 0
    }


    private fun onTrackEnded() {
        when (_repeatMode.value) {
            DesktopRepeatMode.ONE -> {
                seekTo(0L)
                resume()
            }
            DesktopRepeatMode.ALL -> {
                next()
            }
            DesktopRepeatMode.NONE -> {
                val q = _queue.value
                if (_queueIndex.value + 1 < q.size) {
                    next()
                } else {
                    _playbackState.value = DesktopPlaybackState.IDLE
                    _currentPositionMs.value = 0L
                }
            }
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && _playbackState.value == DesktopPlaybackState.PLAYING) {
                runOnFx {
                    val current = mediaPlayer?.currentTime
                    if (current != null && !current.isUnknown) {
                        _currentPositionMs.value = current.toMillis().toLong()
                    }
                }
                val settings = DesktopStorage.userData.value.settings
                val dur = _durationMs.value
                val pos = _currentPositionMs.value
                val trackId = _currentTrack.value?.id
                val canCrossfadeToNext =
                    _repeatMode.value != DesktopRepeatMode.ONE &&
                    (_shuffle.value || _repeatMode.value == DesktopRepeatMode.ALL || _queueIndex.value + 1 < _queue.value.size)
                if (
                    settings.crossfadeEnabled &&
                    canCrossfadeToNext &&
                    dur > 0L &&
                    trackId != null &&
                    crossfadeTriggeredForTrackId != trackId &&
                    _queue.value.size > 1
                ) {
                    val crossfadeMs = settings.crossfadeSeconds.coerceIn(1, 12) * 1000L
                    val remaining = dur - pos
                    if (remaining in 1..crossfadeMs) {
                        val fraction = (remaining.toDouble() / crossfadeMs.toDouble()).coerceIn(0.05, 1.0)
                        runOnFx {
                            mediaPlayer?.volume = effectiveVolume(settings) * fraction
                        }
                        if (remaining <= 600L) {
                            crossfadeTriggeredForTrackId = trackId
                            val q = _queue.value
                            val nextIdx = if (_shuffle.value) q.indices.random() else (_queueIndex.value + 1) % q.size
                            _queueIndex.value = nextIdx
                            scope.launch { startTrackPlayback(q[nextIdx], fadeIn = true) }
                            break
                        }
                    }
                }
                delay(200)
            }
        }
    }
}
