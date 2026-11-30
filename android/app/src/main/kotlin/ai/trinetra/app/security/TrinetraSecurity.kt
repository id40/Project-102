package ai.trinetra.app.security

import android.util.Log
import ai.trinetra.contracts.RiskAssessment
import ai.trinetra.contracts.TranscriptEvent

/**
 * Privacy-preserving security logger for Trinetra Ai.
 * Strictly prohibits logging raw transcript text, audio buffers, or PII.
 */
object TrinetraSecurity {
    private const val TAG = "TrinetraSecurity"

    /**
     * Logs only metadata (sessionId, sequenceId, language, monotonic timestamp).
     * Transcript text is intentionally redacted.
     */
    fun logTranscriptMetadata(event: TranscriptEvent) {
        Log.i(
            TAG,
            "transcript_meta session=${maskSessionId(event.sessionId)} " +
                "seq=${event.sequenceId} lang=${event.language} " +
                "tMs=${event.elapsedRealtimeMs} textLen=${event.text.length}"
        )
    }

    /**
     * Logs risk assessment enums, score, and reasonCode without raw transcript content.
     */
    fun logAssessment(assessment: RiskAssessment) {
        Log.i(
            TAG,
            "risk_assessment session=${maskSessionId(assessment.sessionId)} " +
                "seq=${assessment.sequenceId} score=${assessment.score} " +
                "level=${assessment.level} signals=${assessment.signals} " +
                "corroborated=${assessment.semanticCorroboration} " +
                "action=${assessment.recommendedAction} reason=${assessment.reasonCode}"
        )
    }

    fun logSafetyDecision(sessionId: String, action: String, reasonCode: String) {
        Log.i(
            TAG,
            "safety_decision session=${maskSessionId(sessionId)} action=$action reason=$reasonCode"
        )
    }

    private fun maskSessionId(sessionId: String): String {
        return if (sessionId.length <= 6) "***" else "${sessionId.take(4)}***"
    }
}
