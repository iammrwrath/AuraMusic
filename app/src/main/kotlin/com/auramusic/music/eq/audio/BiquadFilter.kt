package com.auramusic.music.eq.audio

import com.auramusic.music.eq.data.FilterType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Biquad filter implementation for EQ
 * Supports peaking (PK), low-shelf (LSC), and high-shelf (HSC) filters
 * Based on Robert Bristow-Johnson's Audio EQ Cookbook
 */
class BiquadFilter(
    private val sampleRate: Int,
    private val frequency: Double,
    private val gain: Double,
    private val q: Double = 1.41,
    private val filterType: FilterType = FilterType.PK
) {
    // Filter coefficients
    private var a0 = 1.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0

    // State variables for filtering (per channel)
    private var x1L = 0.0
    private var x2L = 0.0
    private var y1L = 0.0
    private var y2L = 0.0

    private var x1R = 0.0
    private var x2R = 0.0
    private var y1R = 0.0
    private var y2R = 0.0

    init {
        calculateCoefficients()
    }

    private fun setUnityCoefficients() {
        b0 = 1.0
        b1 = 0.0
        b2 = 0.0
        a0 = 1.0
        a1 = 0.0
        a2 = 0.0
    }

    private fun normalizeCoefficients() {
        if (!a0.isFinite() || abs(a0) <= 1e-12) {
            setUnityCoefficients()
            return
        }
        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0
        if (!nb0.isFinite() || !nb1.isFinite() || !nb2.isFinite() || !na1.isFinite() || !na2.isFinite()) {
            setUnityCoefficients()
            return
        }
        b0 = nb0
        b1 = nb1
        b2 = nb2
        a1 = na1
        a2 = na2
        a0 = 1.0
    }

    /**
     * Calculate biquad filter coefficients based on filter type
     * Based on Robert Bristow-Johnson's Audio EQ Cookbook
     */
    private fun calculateCoefficients() {
        if (
            sampleRate <= 0 ||
            !frequency.isFinite() || frequency <= 0.0 || frequency >= sampleRate / 2.0 ||
            !q.isFinite() || q <= 0.0 ||
            !gain.isFinite()
        ) {
            setUnityCoefficients()
            return
        }
        when (filterType) {
            FilterType.PK -> calculatePeakingCoefficients()
            FilterType.LSC -> calculateLowShelfCoefficients()
            FilterType.HSC -> calculateHighShelfCoefficients()
            else -> {
                // Handle any unexpected filter type
                calculatePeakingCoefficients()
            }
        }
    }

    /**
     * Calculate peaking EQ coefficients (PK)
     * Boosts or cuts around a center frequency
     */
    private fun calculatePeakingCoefficients() {
        val A = 10.0.pow(gain / 40.0) // Gain in linear scale
        val omega = 2.0 * PI * frequency / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2.0 * q)

        // Peaking EQ coefficients
        b0 = 1.0 + alpha * A
        b1 = -2.0 * cosOmega
        b2 = 1.0 - alpha * A
        a0 = 1.0 + alpha / A
        a1 = -2.0 * cosOmega
        a2 = 1.0 - alpha / A

        normalizeCoefficients()
    }

    /**
     * Calculate low-shelf coefficients (LSC)
     * Boosts or cuts frequencies below the cutoff frequency
     */
    private fun calculateLowShelfCoefficients() {
        val A = sqrt(10.0.pow(gain / 20.0)) // Gain amplitude
        val omega = 2.0 * PI * frequency / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val S = 1.0 // Shelf slope parameter (could be made adjustable)
        val alpha = sinOmega / 2.0 * sqrt((A + 1.0 / A) * (1.0 / S - 1.0) + 2.0)
        val sqrtA = sqrt(A)

        // Low-shelf coefficients
        val aPlusOne = A + 1.0
        val aMinusOne = A - 1.0
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha

        b0 = A * (aPlusOne - aMinusOne * cosOmega + twoSqrtAAlpha)
        b1 = 2.0 * A * (aMinusOne - aPlusOne * cosOmega)
        b2 = A * (aPlusOne - aMinusOne * cosOmega - twoSqrtAAlpha)
        a0 = aPlusOne + aMinusOne * cosOmega + twoSqrtAAlpha
        a1 = -2.0 * (aMinusOne + aPlusOne * cosOmega)
        a2 = aPlusOne + aMinusOne * cosOmega - twoSqrtAAlpha

        normalizeCoefficients()
    }

    /**
     * Calculate high-shelf coefficients (HSC)
     * Boosts or cuts frequencies above the cutoff frequency
     */
    private fun calculateHighShelfCoefficients() {
        val A = sqrt(10.0.pow(gain / 20.0)) // Gain amplitude
        val omega = 2.0 * PI * frequency / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val S = 1.0 // Shelf slope parameter (could be made adjustable)
        val alpha = sinOmega / 2.0 * sqrt((A + 1.0 / A) * (1.0 / S - 1.0) + 2.0)
        val sqrtA = sqrt(A)

        // High-shelf coefficients
        val aPlusOne = A + 1.0
        val aMinusOne = A - 1.0
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha

        b0 = A * (aPlusOne + aMinusOne * cosOmega + twoSqrtAAlpha)
        b1 = -2.0 * A * (aMinusOne + aPlusOne * cosOmega)
        b2 = A * (aPlusOne + aMinusOne * cosOmega - twoSqrtAAlpha)
        a0 = aPlusOne - aMinusOne * cosOmega + twoSqrtAAlpha
        a1 = 2.0 * (aMinusOne - aPlusOne * cosOmega)
        a2 = aPlusOne - aMinusOne * cosOmega - twoSqrtAAlpha

        normalizeCoefficients()
    }

    /**
     * Process a single sample (mono)
     */
    fun processSample(input: Double): Double {
        val output = b0 * input + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L

        // Update state
        x2L = x1L
        x1L = input
        y2L = y1L
        y1L = output

        return output
    }

    /**
     * Process stereo samples (left and right channels)
     */
    fun processStereo(inputLeft: Double, inputRight: Double): Pair<Double, Double> {
        // Left channel
        val outputLeft = b0 * inputLeft + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L
        x1L = inputLeft
        y2L = y1L
        y1L = outputLeft

        // Right channel
        val outputRight = b0 * inputRight + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
        x2R = x1R
        x1R = inputRight
        y2R = y1R
        y1R = outputRight

        return Pair(outputLeft, outputRight)
    }

    /**
     * Reset filter state (clears history)
     */
    fun reset() {
        x1L = 0.0
        x2L = 0.0
        y1L = 0.0
        y2L = 0.0
        x1R = 0.0
        x2R = 0.0
        y1R = 0.0
        y2R = 0.0
    }
}