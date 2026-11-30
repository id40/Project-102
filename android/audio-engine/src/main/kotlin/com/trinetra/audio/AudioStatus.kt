package com.trinetra.audio

/**
 * Explicit status of the on-device audio capture and inference pipeline.
 * Ensures coverage gaps, permission loss, and alert playback pauses are never hidden.
 */
sealed class AudioStatus {
    data object Idle : AudioStatus()
    data class Recording(val sessionId: String) : AudioStatus()
    data class PausedForAlert(val sessionId: String, val reason: String) : AudioStatus()
    data class CoverageGap(
        val sessionId: String,
        val droppedSamples: Long,
        val reason: String,
        val elapsedRealtimeMs: Long
    ) : AudioStatus()
    data class Error(val code: String, val message: String) : AudioStatus()
}
