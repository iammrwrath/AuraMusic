/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp

/**
 * Combined audiophile & performance DSP processor:
 * 1. Live Karaoke Vocal Attenuation: Mid-Side (M/S) band-limited center reduction
 *    that preserves low-end bass/kick (< 220 Hz) while attenuating centered vocals.
 * 2. BS2B Headphone Crossfeed: Bauer Stereophonic-to-Binaural acoustic crossfeed
 *    (700 Hz low-pass opposite-channel bleed at -4.5 dB) to reduce headphone listening fatigue.
 *
 * Zero-overhead bypass when both features are inactive.
 */
@UnstableApi
class KaraokeAndCrossfeedAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var vocalAttenuation: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var crossfeedEnabled: Boolean = false

    private var channelCount = 0
    private var sampleRate = 48_000
    private var encoding = C.ENCODING_PCM_16BIT

    // Karaoke bass-preservation 1-pole low-pass filter on Mid channel (~220 Hz)
    private var bassLpAlpha = 0.03f
    private var midBassState = 0f

    // BS2B crossfeed 1-pole low-pass filter (~700 Hz) per channel
    private var crossfeedLpAlpha = 0.09f
    private var crossfeedLpL = 0f
    private var crossfeedLpR = 0f

    // Smoothed parameter ramp to prevent clicks when toggling
    private var smoothedVocalAtten = 0f
    private var smoothedCrossfeedMix = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        encoding = inputAudioFormat.encoding

        // 1-pole filter coefficients: alpha = 1 - exp(-2*pi*fc/fs)
        bassLpAlpha = (1.0 - exp(-2.0 * PI * 220.0 / sampleRate)).toFloat()
        crossfeedLpAlpha = (1.0 - exp(-2.0 * PI * 700.0 / sampleRate)).toFloat()

        return inputAudioFormat
    }

    override fun onFlush() {
        midBassState = 0f
        crossfeedLpL = 0f
        crossfeedLpR = 0f
        smoothedVocalAtten = vocalAttenuation
        smoothedCrossfeedMix = if (crossfeedEnabled) 1f else 0f
    }

    override fun onReset() {
        onFlush()
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val targetVocal = vocalAttenuation
        val targetCross = if (crossfeedEnabled) 1f else 0f

        // Fast-path zero-overhead bypass for non-stereo or fully inactive DSP
        if (channelCount != 2 ||
            (targetVocal < 0.001f && smoothedVocalAtten < 0.001f && targetCross < 0.001f && smoothedCrossfeedMix < 0.001f)
        ) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val smoothCoeff = 0.002f
        val isFloat = encoding == C.ENCODING_PCM_FLOAT
        val frameBytes = if (isFloat) 8 else 4
        val frameCount = remaining / frameBytes

        for (i in 0 until frameCount) {
            var left: Float
            var right: Float
            if (isFloat) {
                left = inputBuffer.float
                right = inputBuffer.float
            } else {
                left = inputBuffer.short.toFloat() / 32768f
                right = inputBuffer.short.toFloat() / 32768f
            }

            smoothedVocalAtten += (targetVocal - smoothedVocalAtten) * smoothCoeff
            smoothedCrossfeedMix += (targetCross - smoothedCrossfeedMix) * smoothCoeff

            // 1. Band-limited Mid-Side vocal attenuation (preserves sub/bass < 220 Hz)
            if (smoothedVocalAtten > 0.001f) {
                val mid = 0.5f * (left + right)
                val side = 0.5f * (left - right)
                midBassState += bassLpAlpha * (mid - midBassState)
                val midHigh = mid - midBassState
                val attenuatedMid = midBassState + midHigh * (1f - smoothedVocalAtten * 0.92f)
                // Gentle side presence lift to maintain perceived loudness
                val sideBoost = 1f + smoothedVocalAtten * 0.15f
                left = attenuatedMid + side * sideBoost
                right = attenuatedMid - side * sideBoost
            }

            // 2. BS2B Headphone Crossfeed (opposite-channel low-passed bleed + slight direct trim)
            if (smoothedCrossfeedMix > 0.001f) {
                crossfeedLpL += crossfeedLpAlpha * (left - crossfeedLpL)
                crossfeedLpR += crossfeedLpAlpha * (right - crossfeedLpR)

                val feedGain = 0.34f * smoothedCrossfeedMix
                val directGain = 1f - 0.14f * smoothedCrossfeedMix
                val outL = left * directGain + crossfeedLpR * feedGain
                val outR = right * directGain + crossfeedLpL * feedGain
                left = outL
                right = outR
            }

            // Soft-clip guard
            left = left.coerceIn(-0.999f, 0.999f)
            right = right.coerceIn(-0.999f, 0.999f)

            if (isFloat) {
                out.putFloat(left)
                out.putFloat(right)
            } else {
                out.putShort((left * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                out.putShort((right * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            }
        }

        // Copy any trailing partial bytes if present
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }
}
