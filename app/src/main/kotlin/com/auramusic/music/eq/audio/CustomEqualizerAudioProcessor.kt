package com.auramusic.music.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.auramusic.music.eq.data.ParametricEQ
import com.auramusic.music.eq.data.ParametricEQBand
import timber.log.Timber
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/**
 * Custom audio processor for ExoPlayer that applies parametric EQ using biquad filters
 * Uses ParametricEQ format from AutoEQ project
 */
@UnstableApi
@SuppressWarnings("Deprecated")
class CustomEqualizerAudioProcessor : AudioProcessor {

    private data class FilterState(
        val enabled: Boolean = false,
        val preampGain: Double = 1.0,
        val filters: List<BiquadFilter> = emptyList(),
    )

    private var sampleRate = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var isActive = false

    private var buffer: ByteBuffer = EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    @Volatile
    private var filterState: FilterState = FilterState()
    private var activeProfile: ParametricEQ? = null

    companion object {
        private const val TAG = "CustomEqualizerAudioProcessor"
        private val EMPTY_BUFFER: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }

    /**
     * Apply an EQ profile
     */
    @Synchronized
    fun applyProfile(parametricEQ: ParametricEQ) {
        activeProfile = parametricEQ
        if (sampleRate <= 0 || channelCount !in 1..2) {
            Timber.tag(TAG)
                .d("Audio processor not configured yet. Storing profile with ${parametricEQ.bands.size} bands")
            return
        }

        val newPreampGain = 10.0.pow(parametricEQ.preamp / 20.0)
        val newFilters = buildFilters(parametricEQ.bands, sampleRate)
        filterState = FilterState(
            enabled = true,
            preampGain = newPreampGain,
            filters = newFilters,
        )

        Timber.tag(TAG)
            .d("Applied EQ profile with ${newFilters.size} bands and ${parametricEQ.preamp} dB preamp")
    }

    /**
     * Disable the equalizer
     */
    @Synchronized
    fun disable() {
        activeProfile = null
        filterState = FilterState()
        Timber.tag(TAG).d("Equalizer disabled")
    }

    /**
     * Check if equalizer is enabled
     */
    fun isEnabled(): Boolean = filterState.enabled

    /**
     * Create biquad filters from ParametricEQ bands
     * Only creates filters for enabled bands below Nyquist frequency
     * Supports PK (peaking), LSC (low-shelf), and HSC (high-shelf) filter types
     */
    private fun buildFilters(bands: List<ParametricEQBand>, targetSampleRate: Int): List<BiquadFilter> {
        if (targetSampleRate <= 0) {
            Timber.tag(TAG).w("Cannot create filters: sample rate not set")
            return emptyList()
        }

        // Filter out disabled bands, invalid parameters, and frequencies above Nyquist limit
        val created = bands
            .filter {
                it.enabled &&
                    it.frequency > 0.0 &&
                    it.frequency < targetSampleRate / 2.0 &&
                    it.q > 0.0
            }
            .map { band ->
                BiquadFilter(
                    sampleRate = targetSampleRate,
                    frequency = band.frequency,
                    gain = band.gain,
                    q = band.q,
                    filterType = band.filterType
                )
            }

        Timber.tag(TAG)
            .d("Created ${created.size} biquad filters from ${bands.size} bands (PK/LSC/HSC)")
        return created
    }

    @Synchronized
    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val previousSampleRate = sampleRate
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding

        Timber.tag(TAG)
            .d("Configured: sampleRate=$sampleRate, channels=$channelCount, encoding=$encoding")

        // Support 16-bit and 32-bit float PCM mono/stereo with a valid sample rate; bypass cleanly otherwise
        if (
            (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) ||
            channelCount !in 1..2 ||
            sampleRate <= 0
        ) {
            isActive = false
            return AudioProcessor.AudioFormat.NOT_SET
        }

        // Recalculate filters whenever sampleRate changes or after reset() using retained activeProfile
        val profile = activeProfile
        if (profile != null && (previousSampleRate != sampleRate || !filterState.enabled)) {
            val newPreampGain = 10.0.pow(profile.preamp / 20.0)
            val newFilters = buildFilters(profile.bands, sampleRate)
            filterState = FilterState(
                enabled = true,
                preampGain = newPreampGain,
                filters = newFilters,
            )
            Timber.tag(TAG)
                .d("Configured EQ profile for sampleRate=$sampleRate with ${newFilters.size} bands and ${profile.preamp} dB preamp")
        }

        isActive = true
        return inputAudioFormat
    }

    override fun isActive(): Boolean = isActive

    override fun queueInput(inputBuffer: ByteBuffer) {
        val state = filterState
        val inputSize = inputBuffer.remaining()
        if (inputSize == 0) {
            return
        }

        if (!state.enabled || state.filters.isEmpty()) {
            // Passthrough mode - directly copy input to output
            val out = replaceOutputBuffer(inputSize)
            out.put(inputBuffer)
            out.flip()
            return
        }

        // Ensure we have our own output buffer (reuse if possible to avoid allocations)
        // Note: We MUST NOT use inputBuffer as outputBuffer if we modify it
        val out = replaceOutputBuffer(inputSize)

        // Process audio samples
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                processAudioBuffer16Bit(inputBuffer, out, state)
            }
            C.ENCODING_PCM_FLOAT -> {
                processAudioBufferFloat(inputBuffer, out, state)
            }
            else -> {
                // Unsupported format, passthrough
                out.put(inputBuffer)
            }
        }

        out.flip()
    }

    /**
     * Process 16-bit PCM audio through all biquad filters
     */
    private fun processAudioBuffer16Bit(input: ByteBuffer, output: ByteBuffer, state: FilterState) {
        val activeFilters = state.filters
        val activePreamp = state.preampGain
        val sampleCount = input.remaining() / 2 // 2 bytes per 16-bit sample

        repeat(sampleCount / channelCount) {
            when (channelCount) {
                1 -> {
                    // Mono
                    val sample = input.getShort().toDouble() / 32768.0 // Normalize to [-1, 1]
                    var processed = sample

                    // Apply all filters in series
                    for (filter in activeFilters) {
                        processed = filter.processSample(processed)
                    }

                    // Apply preamp gain
                    processed *= activePreamp

                    // Clamp and convert back to 16-bit
                    val outputSample = (processed * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
                    output.putShort(outputSample)
                }
                2 -> {
                    // Stereo
                    val leftSample = input.getShort().toDouble() / 32768.0
                    val rightSample = input.getShort().toDouble() / 32768.0

                    var processedLeft = leftSample
                    var processedRight = rightSample

                    // Apply all filters in series
                    for (filter in activeFilters) {
                        val (left, right) = filter.processStereo(processedLeft, processedRight)
                        processedLeft = left
                        processedRight = right
                    }

                    // Apply preamp gain
                    processedLeft *= activePreamp
                    processedRight *= activePreamp

                    // Clamp and convert back to 16-bit
                    val outputLeft = (processedLeft * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
                    val outputRight = (processedRight * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort()

                    output.putShort(outputLeft)
                    output.putShort(outputRight)
                }
                else -> {
                    // Should not happen as configure rejects channels outside 1..2
                    repeat(channelCount) {
                        output.putShort(input.getShort())
                    }
                }
            }
        }
    }

    /**
     * Process 32-bit float PCM audio through all biquad filters
     */
    private fun processAudioBufferFloat(input: ByteBuffer, output: ByteBuffer, state: FilterState) {
        val activeFilters = state.filters
        val activePreamp = state.preampGain
        val sampleCount = input.remaining() / 4 // 4 bytes per 32-bit float sample

        repeat(sampleCount / channelCount) {
            when (channelCount) {
                1 -> {
                    var processed = input.getFloat().toDouble()
                    for (filter in activeFilters) {
                        processed = filter.processSample(processed)
                    }
                    processed *= activePreamp
                    output.putFloat(processed.coerceIn(-1.0, 1.0).toFloat())
                }
                2 -> {
                    var processedLeft = input.getFloat().toDouble()
                    var processedRight = input.getFloat().toDouble()
                    for (filter in activeFilters) {
                        val (left, right) = filter.processStereo(processedLeft, processedRight)
                        processedLeft = left
                        processedRight = right
                    }
                    processedLeft *= activePreamp
                    processedRight *= activePreamp
                    output.putFloat(processedLeft.coerceIn(-1.0, 1.0).toFloat())
                    output.putFloat(processedRight.coerceIn(-1.0, 1.0).toFloat())
                }
                else -> {
                    repeat(channelCount) {
                        output.putFloat(input.getFloat())
                    }
                }
            }
        }
    }

    override fun getOutput(): ByteBuffer {
        // Return output buffer ready for reading (already flipped in queueInput)
        val buffer = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return buffer
    }

    override fun isEnded(): Boolean {
        return inputEnded && outputBuffer.remaining() == 0
    }

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false

        // Reset filter states
        filterState.filters.forEach { it.reset() }
    }

    @Synchronized
    override fun reset() {
        @Suppress("DEPRECATION")
        flush()
        buffer = EMPTY_BUFFER
        sampleRate = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        isActive = false
        filterState = FilterState()
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
        outputBuffer = buffer
        return buffer
    }
}
