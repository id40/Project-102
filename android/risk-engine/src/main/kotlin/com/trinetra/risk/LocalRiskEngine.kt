package com.trinetra.risk

import com.trinetra.contracts.AgentAction
import com.trinetra.contracts.RiskAssessment
import com.trinetra.contracts.RiskEngine
import com.trinetra.contracts.RiskLevel
import com.trinetra.contracts.ScamSignal
import com.trinetra.contracts.TranscriptEvent
import java.util.concurrent.ConcurrentHashMap

/**
 * On-device contextual [RiskEngine] implementing sliding-window signal accumulation,
 * semantic corroboration across independent threat signals, and stale-event rejection.
 */
class LocalRiskEngine(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : RiskEngine {

    private data class SessionState(
        var lastSequenceId: Long = 0L,
        val accumulatedSignals: MutableSet<ScamSignal> = mutableSetOf(),
        var rawScore: Int = 0
    )

    private val sessions = ConcurrentHashMap<String, SessionState>()

    override suspend fun assess(event: TranscriptEvent): RiskAssessment {
        val state = sessions.getOrPut(event.sessionId) { SessionState() }

        synchronized(state) {
            // Reject stale / out-of-order events
            if (event.sequenceId <= state.lastSequenceId) {
                return RiskAssessment(
                    sessionId = event.sessionId,
                    sequenceId = event.sequenceId,
                    assessedAtMs = clockMs(),
                    score = state.rawScore.coerceIn(0, 100),
                    level = RiskLevel.UNKNOWN,
                    signals = state.accumulatedSignals.toSet(),
                    semanticCorroboration = state.accumulatedSignals.size >= 2,
                    reasonCode = "STALE_SEQUENCE_REJECTED",
                    recommendedAction = AgentAction.CONTINUE
                )
            }
            state.lastSequenceId = event.sequenceId

            val matchedRules = ScamPatternLibrary.matchSignals(event.text)
            for (rule in matchedRules) {
                val isNewSignal = state.accumulatedSignals.add(rule.signal)
                state.rawScore += if (isNewSignal) rule.weight else (rule.weight / 3)
            }

            val corroborated = state.accumulatedSignals.size >= 2
            val finalScore = if (corroborated) {
                (state.rawScore + 15).coerceIn(0, 100)
            } else {
                state.rawScore.coerceIn(0, 100)
            }

            val level = when {
                finalScore >= 75 -> RiskLevel.HIGH
                finalScore >= 40 -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            }

            val action = when {
                level == RiskLevel.HIGH && corroborated -> AgentAction.REQUEST_DISCONNECT
                level == RiskLevel.HIGH || level == RiskLevel.MEDIUM -> AgentAction.WARN
                else -> AgentAction.CONTINUE
            }

            val reasonCode = if (state.accumulatedSignals.isEmpty()) {
                "NO_THREAT_SIGNALS"
            } else {
                state.accumulatedSignals.joinToString("+") { it.name }
            }

            return RiskAssessment(
                sessionId = event.sessionId,
                sequenceId = event.sequenceId,
                assessedAtMs = clockMs(),
                score = finalScore,
                level = level,
                signals = state.accumulatedSignals.toSet(),
                semanticCorroboration = corroborated,
                reasonCode = reasonCode,
                recommendedAction = action
            )
        }
    }

    override suspend fun reset(sessionId: String) {
        sessions.remove(sessionId)
    }
}
