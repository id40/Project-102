package com.trinetra.audio

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight energy-based silence gate for 16 kHz mono PCM16 chunks.
 * Avoids running Whisper inference on prolonged silence to preserve battery and thermals.
 */
class SilenceGate(
    private val rmsThreshold: Double = DEFAULT_RMS_THRESHOLD,
    private val peakThreshold: Int = DEFAULT_PEAK_THRESHOLD
) {
    /**
     * Returns true if the audio chunk contains enough speech/signal energy to transcribe.
     */
    fun hasSpeechEnergy(samples: ShortArray): Boolean {
        if (samples.isEmpty()) return false

        var sumSquares = 0.0
        var maxPeak = 0
        for (sample in samples) {
            val s = sample.toInt()
            val absSample = abs(s)
            if (absSample > maxPeak) {
                maxPeak = absSample
            }
            sumSquares += s.toDouble() * s.toDouble()
        }

        val rms = sqrt(sumSquares / samples.size)
        return rms >= rmsThreshold || maxPeak >= peakThreshold
    }

    fun computeRms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSquares = 0.0
        for (sample in samples) {
            val s = sample.toDouble()
            sumSquares += s * s
        }
        return sqrt(sumSquares / samples.size)
    }

    companion object {
        const val DEFAULT_RMS_THRESHOLD = 45.0
        const val DEFAULT_PEAK_THRESHOLD = 240
    }
}
