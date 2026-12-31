/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSoundscapeType(val displayName: String, val subtitle: String) {
    OFF("Off", "Silent"),
    BROWN_NOISE("Brown Noise", "Deep warm focus"),
    RAIN("Soft Rain", "Gentle steady rainfall"),
    VINYL("Vinyl Crackle", "Analog warmth & pops"),
    LOFI_CAFE("Warm Pink", "Balanced room ambience"),
}

data class AmbientSoundscapeState(
    val type: AmbientSoundscapeType = AmbientSoundscapeType.OFF,
    val volume: Float = 0.28f,
    val isPlaying: Boolean = false,
)

/**
 * Procedural Focus & Sleep Ambient Soundscape Mixer.
 * Synthesizes Brown Noise, Soft Rain, Vinyl Crackle, and Warm Pink Noise in real time
 * with zero bundled audio asset bloat, playable underneath music or standalone.
 */
@Singleton
class AmbientSoundscapeMixer @Inject constructor() {

    private val _state = MutableStateFlow(AmbientSoundscapeState())
    val state: StateFlow<AmbientSoundscapeState> = _state.asStateFlow()

    private val sessionToken = java.util.concurrent.atomic.AtomicLong(0L)

    @Volatile
    private var currentType = AmbientSoundscapeType.OFF

    @Volatile
    private var targetVolume = 0.28f

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    private var renderThread: Thread? = null

    @Synchronized
    fun setSoundscape(type: AmbientSoundscapeType) {
        currentType = type
        if (type == AmbientSoundscapeType.OFF) {
            stop()
        } else {
            _state.value = _state.value.copy(type = type, isPlaying = true)
            ensureStarted()
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        targetVolume = clamped
        _state.value = _state.value.copy(volume = clamped)
    }

    @Synchronized
    fun stop() {
        sessionToken.incrementAndGet()
        currentType = AmbientSoundscapeType.OFF
        val trackToStop = activeAudioTrack
        runCatching {
            trackToStop?.pause()
            trackToStop?.flush()
            trackToStop?.stop()
        }
        renderThread?.interrupt()
        renderThread = null
        _state.value = _state.value.copy(type = AmbientSoundscapeType.OFF, isPlaying = false)
    }

    @Synchronized
    private fun ensureStarted() {
        if (renderThread?.isAlive == true && currentType != AmbientSoundscapeType.OFF) return
        val myToken = sessionToken.incrementAndGet()
        renderThread = Thread({
            runAudioLoop(myToken)
        }, "AuraAmbientMixer").apply {
            priority = Thread.MIN_PRIORITY + 1
            isDaemon = true
            start()
        }
    }

    private fun runAudioLoop(myToken: Long) {
        val sampleRate = 24_000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Timber.tag("AmbientMixer").e(e, "Failed to initialize ambient AudioTrack")
            if (sessionToken.get() == myToken) {
                _state.value = _state.value.copy(isPlaying = false)
            }
            return
        }

        val frames = 1024
        val pcm = ShortArray(frames * 2)
        val rng = Random(System.nanoTime())

        // Filter states
        var brownL = 0f
        var brownR = 0f
        var b0L = 0f; var b1L = 0f; var b2L = 0f
        var b0R = 0f; var b1R = 0f; var b2R = 0f
        var rainEnv = 0f
        var rainPhase = 0.0
        var smoothGain = 0f

        try {
            if (sessionToken.get() != myToken || currentType == AmbientSoundscapeType.OFF) {
                return
            }
            activeAudioTrack = track
            track.play()
            while (sessionToken.get() == myToken && !Thread.currentThread().isInterrupted) {
                val type = currentType
                if (type == AmbientSoundscapeType.OFF) break
                val vol = targetVolume * 0.45f

                for (i in 0 until frames) {
                    smoothGain += (vol - smoothGain) * 0.002f
                    val wL = rng.nextFloat() * 2f - 1f
                    val wR = rng.nextFloat() * 2f - 1f

                    var outL = 0f
                    var outR = 0f

                    when (type) {
                        AmbientSoundscapeType.BROWN_NOISE -> {
                            brownL = (brownL + 0.025f * wL).coerceIn(-1f, 1f) * 0.996f
                            brownR = (brownR + 0.025f * wR).coerceIn(-1f, 1f) * 0.996f
                            outL = brownL * 2.2f
                            outR = brownR * 2.2f
                        }

                        AmbientSoundscapeType.LOFI_CAFE -> {
                            // 3-pole pink noise approximation
                            b0L = 0.997f * b0L + wL * 0.029f
                            b1L = 0.985f * b1L + wL * 0.032f
                            b2L = 0.950f * b2L + wL * 0.048f
                            b0R = 0.997f * b0R + wR * 0.029f
                            b1R = 0.985f * b1R + wR * 0.032f
                            b2R = 0.950f * b2R + wR * 0.048f
                            outL = (b0L + b1L + b2L + wL * 0.018f) * 0.9f
                            outR = (b0R + b1R + b2R + wR * 0.018f) * 0.9f
                        }

                        AmbientSoundscapeType.RAIN -> {
                            // Soft pink base + slow swell + occasional water droplet ticks
                            b0L = 0.995f * b0L + wL * 0.035f
                            b1L = 0.960f * b1L + wL * 0.055f
                            b0R = 0.995f * b0R + wR * 0.035f
                            b1R = 0.960f * b1R + wR * 0.055f
                            rainPhase += 0.00018
                            val swell = (0.85 + 0.15 * sin(rainPhase * 2.0 * PI)).toFloat()
                            val drop = if (rng.nextFloat() < 0.0008f) {
                                rainEnv = 0.35f + rng.nextFloat() * 0.25f
                                rainEnv
                            } else {
                                rainEnv *= 0.96f
                                rainEnv
                            }
                            outL = (b0L + b1L) * swell + drop * wL * 0.4f
                            outR = (b0R + b1R) * swell + drop * wR * 0.4f
                        }

                        AmbientSoundscapeType.VINYL -> {
                            // Gentle warm floor + sparse analog crackles/pops
                            brownL = (brownL + 0.015f * wL).coerceIn(-1f, 1f) * 0.992f
                            brownR = (brownR + 0.015f * wR).coerceIn(-1f, 1f) * 0.992f
                            val crackle = if (rng.nextFloat() < 0.0012f) (rng.nextFloat() * 2f - 1f) * 0.65f else 0f
                            val fineTick = if (rng.nextFloat() < 0.006f) (rng.nextFloat() * 2f - 1f) * 0.16f else 0f
                            outL = brownL * 0.45f + crackle + fineTick
                            outR = brownR * 0.45f + crackle * 0.85f + fineTick
                        }

                        AmbientSoundscapeType.OFF -> Unit
                    }

                    pcm[i * 2] = (outL * smoothGain * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    pcm[i * 2 + 1] = (outR * smoothGain * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                val written = track.write(pcm, 0, pcm.size)
                if (written < 0) break
            }
        } catch (_: InterruptedException) {
            // Normal stop
        } catch (e: Exception) {
            Timber.tag("AmbientMixer").w(e, "Ambient soundscape loop ended")
        } finally {
            if (activeAudioTrack === track) {
                activeAudioTrack = null
            }
            runCatching {
                track.pause()
                track.flush()
                track.stop()
            }
            runCatching {
                track.release()
            }
            if (sessionToken.get() == myToken) {
                _state.value = _state.value.copy(isPlaying = false)
            }
        }
    }
}
