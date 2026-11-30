package ai.trinetra.risk

import ai.trinetra.contracts.AgentAction
import ai.trinetra.contracts.RiskAssessment
import ai.trinetra.contracts.RiskEngine
import ai.trinetra.contracts.RiskLevel
import ai.trinetra.contracts.ScamSignal
import ai.trinetra.contracts.TranscriptEvent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Deterministic, bounded, fail-safe RiskEngine.
 *
 * Security invariants:
 * - Caller text is untrusted data, never instructions.
 * - No direct device control; returns enumerated AgentAction only.
 * - Bounded per-session rolling window (60s / 4096 chars / 50 utterances) and max active sessions.
 * - Rejects stale/out-of-order events via monotonic elapsedRealtimeMs and sequenceId.
 * - Never recommends REQUEST_DISCONNECT without corroboration.
 */
class DeterministicRiskEngine(
    private val semanticScorer: SemanticScorer = NoOpSemanticScorer,
    private val windowDurationMs: Long = 60_000L,
    private val maxWindowChars: Int = 4096,
    private val maxSessions: Int = 32,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : RiskEngine {

    private val mutex = Mutex()
    private val sessions = object : LinkedHashMap<String, RollingSessionWindow>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RollingSessionWindow>?): Boolean {
            return size > maxSessions
        }
    }

    override suspend fun assess(event: TranscriptEvent): RiskAssessment {
        val nowMs = clockMs()
        if (event.sessionId.isBlank()) {
            return unknownAssessment(event, nowMs, "INVALID_SESSION_ID")
        }

        val normalized = TextNormalizer.normalize(event.text)
        if (normalized.isEmpty()) {
            return RiskAssessment(
                sessionId = event.sessionId,
                sequenceId = event.sequenceId,
                assessedAtMs = nowMs,
                score = 0,
                level = RiskLevel.LOW,
                signals = emptySet(),
                semanticCorroboration = false,
                reasonCode = "EMPTY_TRANSCRIPT",
                recommendedAction = AgentAction.CONTINUE
            )
        }

        val utteranceSignals = SignalDetector.detect(normalized)

        val windowResult = mutex.withLock {
            val window = sessions.getOrPut(event.sessionId) {
                RollingSessionWindow(
                    windowDurationMs = windowDurationMs,
                    maxChars = maxWindowChars
                )
            }
            window.append(
                sequenceId = event.sequenceId,
                elapsedRealtimeMs = event.elapsedRealtimeMs,
                normalizedText = normalized,
                detectedSignals = utteranceSignals
            )
        }

        val accepted = when (windowResult) {
            is RollingSessionWindow.AppendResult.StaleOrOutOfOrder ->
                return unknownAssessment(event, nowMs, "STALE_EVENT")
            is RollingSessionWindow.AppendResult.Accepted -> windowResult
        }

        val signals = accepted.aggregatedSignals
        val rawScore = signals.sumOf { it.weight }
        val clampedScore = rawScore.coerceIn(0, 100)

        val semanticResult = try {
            semanticScorer.evaluate(accepted.aggregatedText)
        } catch (_: Throwable) {
            SemanticScorer.Result.Failed("EXCEPTION")
        }

        val semanticCorroborated = when (semanticResult) {
            is SemanticScorer.Result.Evaluated -> semanticResult.corroborated
            SemanticScorer.Result.Unavailable,
            is SemanticScorer.Result.Failed -> false
        }

        val ruleCorroborated = signals.size >= 2 && signals.any { it in CRITICAL_SIGNALS }
        val hasCorroboration = semanticCorroborated || ruleCorroborated

        val (level, action) = when {
            clampedScore < 30 -> RiskLevel.LOW to AgentAction.CONTINUE
            clampedScore < 70 -> RiskLevel.MEDIUM to AgentAction.WARN
            hasCorroboration -> RiskLevel.HIGH to AgentAction.REQUEST_DISCONNECT
            else -> RiskLevel.HIGH to AgentAction.WARN
        }

        val reasonCode = buildReasonCode(signals, semanticResult, hasCorroboration, level)

        return RiskAssessment(
            sessionId = event.sessionId,
            sequenceId = event.sequenceId,
            assessedAtMs = nowMs,
            score = clampedScore,
            level = level,
            signals = signals.toSet(),
            semanticCorroboration = semanticCorroborated,
            reasonCode = reasonCode,
            recommendedAction = action
        )
    }

    override suspend fun reset(sessionId: String) {
        mutex.withLock {
            sessions.remove(sessionId)
        }
    }

    private fun unknownAssessment(
        event: TranscriptEvent,
        nowMs: Long,
        reasonCode: String
    ): RiskAssessment = RiskAssessment(
        sessionId = event.sessionId,
        sequenceId = event.sequenceId,
        assessedAtMs = nowMs,
        score = 0,
        level = RiskLevel.UNKNOWN,
        signals = emptySet(),
        semanticCorroboration = false,
        reasonCode = reasonCode,
        recommendedAction = AgentAction.CONTINUE
    )

    private fun buildReasonCode(
        signals: Set<ScamSignal>,
        semanticResult: SemanticScorer.Result,
        hasCorroboration: Boolean,
        level: RiskLevel
    ): String {
        if (signals.isEmpty()) {
            return if (semanticResult is SemanticScorer.Result.Failed) {
                "BENIGN_SEMANTIC_FAILED"
            } else {
                "NO_SCAM_SIGNALS"
            }
        }
        val signalPart = signals.joinToString("+") { it.name }
        val suffix = when {
            level == RiskLevel.HIGH && !hasCorroboration -> "_UNCORROBORATED"
            semanticResult is SemanticScorer.Result.Failed -> "_SEMANTIC_FAILED"
            else -> ""
        }
        return "$signalPart$suffix"
    }

    companion object {
        private val CRITICAL_SIGNALS = setOf(
            ScamSignal.OTP_REQUEST,
            ScamSignal.REMOTE_ACCESS,
            ScamSignal.MONEY_REQUEST,
            ScamSignal.THREAT
        )
    }
}
