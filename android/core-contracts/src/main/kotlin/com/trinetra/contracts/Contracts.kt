package com.trinetra.contracts

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Shared typed contracts for KAVACH AI / TRINETRA.
 *
 * All timestamps use Android monotonic elapsed realtime (`SystemClock.elapsedRealtime()`)
 * for freshness. Session IDs and monotonically increasing sequence IDs are assigned
 * by trusted app/engine code; downstream consumers reject stale events.
 */
data class TranscriptEvent(
    val sessionId: String,
    val sequenceId: Long,
    val text: String,
    val language: String,
    val elapsedRealtimeMs: Long
)

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    UNKNOWN
}

enum class AgentAction {
    CONTINUE,
    WARN,
    REQUEST_DISCONNECT
}

enum class ScamSignal {
    OTP_REQUEST,
    MONEY_REQUEST,
    IMPERSONATION,
    THREAT,
    URGENCY,
    REMOTE_ACCESS,
    SECRECY
}

data class RiskAssessment(
    val sessionId: String,
    val sequenceId: Long,
    val assessedAtMs: Long,
    val score: Int,
    val level: RiskLevel,
    val signals: Set<ScamSignal>,
    val semanticCorroboration: Boolean,
    val reasonCode: String,
    val recommendedAction: AgentAction
) {
    init {
        require(score in 0..100) { "Risk score must be in 0..100, got $score" }
    }
}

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

/**
 * Member 02 contract: consent-based, bounded offline audio-to-transcript engine.
 */
interface AudioEngine {
    val transcripts: Flow<TranscriptEvent>
    val status: StateFlow<AudioStatus>

    suspend fun start(sessionId: String)
    suspend fun stop()
}

/**
 * Member 03 contract: local contextual risk scoring engine.
 */
interface RiskEngine {
    suspend fun assess(event: TranscriptEvent): RiskAssessment
    suspend fun reset(sessionId: String)
}

/**
 * Call session controller (simulated dialer for MVP).
 * Models have no direct device control; only the independent safety controller
 * may invoke [disconnect] when explicitly enabled by the user.
 */
interface CallController {
    fun isActive(sessionId: String): Boolean
    suspend fun disconnect(sessionId: String)
}
