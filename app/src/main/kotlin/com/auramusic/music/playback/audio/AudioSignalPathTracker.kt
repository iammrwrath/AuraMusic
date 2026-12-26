/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class SignalPathNode(
    val title: String,
    val detail: String,
    val isLosslessOrEnhanced: Boolean = false,
)

data class AudioSignalPath(
    val qualityBadge: String = "STANDARD",
    val nodes: List<SignalPathNode> = emptyList(),
)

/**
 * Tracks the live Roon-style Audio Signal Path from source stream through DSP stages
 * to the physical output hardware (Speaker / Bluetooth / Bit-Perfect USB DAC).
 */
@Singleton
class AudioSignalPathTracker @Inject constructor() {

    private val _signalPath = MutableStateFlow(AudioSignalPath())
    val signalPath: StateFlow<AudioSignalPath> = _signalPath.asStateFlow()

    fun update(
        codecLabel: String,
        bitrateKbps: Int?,
        sampleRateHz: Int?,
        normalizationEnabled: Boolean,
        eqProfileName: String?,
        karaokeLevel: Float,
        crossfeedEnabled: Boolean,
        automixModeLabel: String?,
        outputDeviceName: String,
        isBitPerfectUsb: Boolean,
    ) {
        val nodes = mutableListOf<SignalPathNode>()

        val srText = sampleRateHz?.let { "${it / 1000.0} kHz".replace(".0", "") } ?: "48 kHz"
        val brText = bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "Stream"
        val isHighRes = (bitrateKbps ?: 0) >= 256 || codecLabel.contains("FLAC", true) || codecLabel.contains("OPUS", true)

        nodes.add(
            SignalPathNode(
                title = "Source Stream",
                detail = "$codecLabel • $brText • $srText",
                isLosslessOrEnhanced = isHighRes,
            ),
        )

        if (normalizationEnabled) {
            nodes.add(
                SignalPathNode(
                    title = "Loudness Normalization",
                    detail = "Headroom-protected ReplayGain (-14 LUFS)",
                    isLosslessOrEnhanced = false,
                ),
            )
        }

        if (!eqProfileName.isNullOrBlank()) {
            nodes.add(
                SignalPathNode(
                    title = "Parametric / AutoEQ",
                    detail = eqProfileName,
                    isLosslessOrEnhanced = true,
                ),
            )
        }

        if (karaokeLevel > 0.02f) {
            nodes.add(
                SignalPathNode(
                    title = "Live Karaoke M/S DSP",
                    detail = "Vocal attenuation ${(karaokeLevel * 100).toInt()}%",
                    isLosslessOrEnhanced = true,
                ),
            )
        }

        if (crossfeedEnabled) {
            nodes.add(
                SignalPathNode(
                    title = "BS2B Headphone Crossfeed",
                    detail = "700 Hz acoustic binaural stage",
                    isLosslessOrEnhanced = true,
                ),
            )
        }

        if (!automixModeLabel.isNullOrBlank() && automixModeLabel != "Off") {
            nodes.add(
                SignalPathNode(
                    title = "NeuralMix Engine",
                    detail = automixModeLabel,
                    isLosslessOrEnhanced = true,
                ),
            )
        }

        nodes.add(
            SignalPathNode(
                title = if (isBitPerfectUsb) "Bit-Perfect USB DAC" else "Audio Output",
                detail = if (isBitPerfectUsb) "$outputDeviceName • Direct Mixer" else "$outputDeviceName • 32-bit Float Pipeline",
                isLosslessOrEnhanced = isBitPerfectUsb,
            ),
        )

        val badge = when {
            isBitPerfectUsb -> "BIT-PERFECT"
            codecLabel.contains("FLAC", true) -> "LOSSLESS"
            isHighRes -> "STUDIO HD"
            else -> "ENHANCED"
        }

        _signalPath.value = AudioSignalPath(
            qualityBadge = badge,
            nodes = nodes,
        )
    }
}
