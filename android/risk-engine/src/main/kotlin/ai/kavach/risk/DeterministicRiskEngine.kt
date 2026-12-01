package ai.kavach.risk

import ai.kavach.contracts.AgentAction
import ai.kavach.contracts.RiskAssessment
import ai.kavach.contracts.RiskEngine
import ai.kavach.contracts.RiskLevel
import ai.kavach.contracts.ScamSignal
import ai.kavach.contracts.TranscriptEvent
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
    private val flaggedSentencesBySession = HashMap<String, MutableSet<String>>()
    private val sessions = object : LinkedHashMap<String, RollingSessionWindow>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RollingSessionWindow>?): Boolean {
            if (size > maxSessions && eldest != null) {
                flaggedSentencesBySession.remove(eldest.key)
                return true
            }
            return false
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
        val keywordScore = signals.sumOf { it.weight }.coerceIn(0, 100)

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

        val isAdvisoryOnly = SignalDetector.isPureAdvisory(normalized) ||
            (SignalDetector.hasAdvisoryClause(normalized) && utteranceSignals.none { it in CRITICAL_SIGNALS })

        val baseSentenceScore = if (
            semanticResult is SemanticScorer.Result.Evaluated &&
            semanticResult.corroborated &&
            !isAdvisoryOnly &&
            normalized.split(Regex("\\s+")).size >= 4
        ) {
            val uttResult = try {
                semanticScorer.evaluate(normalized)
            } catch (_: Throwable) {
                SemanticScorer.Result.Unavailable
            }
            val uttProb = (uttResult as? SemanticScorer.Result.Evaluated)?.scamSimilarity ?: 0f
            val bestProb = maxOf(semanticResult.scamSimilarity, uttProb)
            when {
                bestProb >= 0.88f -> 75
                bestProb >= 0.72f -> 50
                else -> 0
            }
        } else {
            0
        }

        val sentenceScore = if (baseSentenceScore >= 50) {
            val distinctFlagged = mutex.withLock {
                val set = flaggedSentencesBySession.getOrPut(event.sessionId) { LinkedHashSet() }
                set.add(normalized)
                set.size
            }
            if (distinctFlagged >= 3 && baseSentenceScore < 75) 75 else baseSentenceScore
        } else {
            0
        }

        val clampedScore = maxOf(keywordScore, sentenceScore).coerceIn(0, 100)

        val ruleCorroborated = signals.size >= 2 && signals.any { it in CRITICAL_SIGNALS }
        val hasCorroboration = semanticCorroborated || ruleCorroborated

        val (level, action) = when {
            clampedScore < 30 -> RiskLevel.LOW to AgentAction.CONTINUE
            clampedScore < 70 -> RiskLevel.MEDIUM to AgentAction.WARN
            hasCorroboration -> RiskLevel.HIGH to AgentAction.REQUEST_DISCONNECT
            else -> RiskLevel.HIGH to AgentAction.WARN
        }

        val reasonCode = buildReasonCode(signals, semanticResult, hasCorroboration, level, sentenceScore)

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
            flaggedSentencesBySession.remove(sessionId)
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
        level: RiskLevel,
        sentenceScore: Int = 0
    ): String {
        if (signals.isEmpty()) {
            return when {
                semanticResult is SemanticScorer.Result.Failed -> "BENIGN_SEMANTIC_FAILED"
                sentenceScore >= 75 -> "SENTENCE_SEMANTIC_HIGH"
                sentenceScore > 0 -> "SENTENCE_SEMANTIC_MEDIUM"
                else -> "NO_SCAM_SIGNALS"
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
