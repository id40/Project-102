package ai.kavach.app.security

import android.util.Log
import ai.kavach.contracts.RiskAssessment
import ai.kavach.contracts.TranscriptEvent

/**
 * Privacy-preserving security logger for Kavach AI.
 * Strictly prohibits logging raw transcript text, audio buffers, or PII.
 */
object KavachSecurity {
    private const val TAG = "KavachSecurity"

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
