package ai.trinetra.safety

import ai.trinetra.contracts.AgentAction
import ai.trinetra.contracts.CallController
import ai.trinetra.contracts.RiskAssessment
import ai.trinetra.contracts.RiskLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Deterministic SafetyController that gates automated call actions on:
 * - Active session check
 * - Strictly increasing sequence IDs per session
 * - Monotonic freshness window
 * - Valid score (0..100) and non-UNKNOWN RiskLevel
 * - Corroboration (>= 2 distinct ScamSignals + semanticCorroboration == true)
 * - Explicit user opt-in (default OFF)
 */
class SafetyController(
    private val callController: CallController,
    private val stalenessThresholdMs: Long = 3000L,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    initialAutoDisconnectOptIn: Boolean = false
) {
    private val _autoDisconnectOptIn = MutableStateFlow(initialAutoDisconnectOptIn)
    val autoDisconnectOptIn: StateFlow<Boolean> = _autoDisconnectOptIn.asStateFlow()

    private val _uiWarningState = MutableStateFlow<UiWarningState>(UiWarningState.Idle)
    val uiWarningState: StateFlow<UiWarningState> = _uiWarningState.asStateFlow()

    private val lastSequenceBySession = ConcurrentHashMap<String, Long>()
    private val disconnectedSessions = ConcurrentHashMap.newKeySet<String>()
    private val sequenceLock = Any()

    fun setAutoDisconnectOptIn(enabled: Boolean) {
        _autoDisconnectOptIn.value = enabled
    }

    suspend fun evaluateRisk(assessment: RiskAssessment): SafetyEvaluationResult {
        if (!callController.isActive(assessment.sessionId)) {
            return reject("SESSION_NOT_ACTIVE_STALE_DATA")
        }

        if (assessment.level == RiskLevel.UNKNOWN) {
            return warn("UNKNOWN_RISK_LEVEL_DETECTED")
        }

        if (assessment.score !in 0..100) {
            return reject("INVALID_RISK_SCORE_RANGE")
        }

        val ageMs = clockMs() - assessment.assessedAtMs
        if (ageMs < 0 || ageMs > stalenessThresholdMs) {
            return reject("STALE_RISK_ASSESSMENT_TIMEOUT")
        }

        val isMonotonic = synchronized(sequenceLock) {
            val prev = lastSequenceBySession[assessment.sessionId] ?: 0L
            if (assessment.sequenceId > prev) {
                lastSequenceBySession[assessment.sessionId] = assessment.sequenceId
                true
            } else {
                false
            }
        }
        if (!isMonotonic) {
            return reject("NON_MONOTONIC_SEQUENCE_ID_STALE_RESULT")
        }

        if (assessment.recommendedAction != AgentAction.REQUEST_DISCONNECT) {
            return if (assessment.recommendedAction == AgentAction.WARN) {
                warn(assessment.reasonCode.ifBlank { "RISK_WARNING" })
            } else {
                SafetyEvaluationResult(
                    shouldDisconnect = false,
                    actionType = ActionType.CONTINUE,
                    reasonCode = assessment.reasonCode.ifBlank { "RISK_ACCEPTABLE" }
                ).also { _uiWarningState.value = UiWarningState.Info(it.reasonCode) }
            }
        }

        if (!assessment.semanticCorroboration) {
            return warn("LACK_OF_SEMANTIC_CORROBORATION")
        }

        if (assessment.signals.size < 2) {
            return warn("INSUFFICIENT_SCAM_SIGNAL_COUNT")
        }

        if (!_autoDisconnectOptIn.value) {
            return warn("AUTO_DISCONNECT_OPT_IN_DISABLED")
        }

        // Idempotent disconnect: only trigger once per session
        val firstDisconnect = disconnectedSessions.add(assessment.sessionId)
        if (firstDisconnect) {
            return try {
                callController.disconnect(assessment.sessionId)
                SafetyEvaluationResult(
                    shouldDisconnect = true,
                    actionType = ActionType.DISCONNECT,
                    reasonCode = "AUTO_DISCONNECT_AUTHORIZED"
                ).also {
                    _uiWarningState.value = UiWarningState.Critical(it.reasonCode)
                }
            } catch (e: Exception) {
                disconnectedSessions.remove(assessment.sessionId)
                SafetyEvaluationResult(
                    shouldDisconnect = false,
                    actionType = ActionType.WARN,
                    reasonCode = "DISCONNECT_FAILED"
                ).also {
                    _uiWarningState.value = UiWarningState.Error("DISCONNECT_FAILED: ${e.message}")
                }
            }
        }

        return SafetyEvaluationResult(
            shouldDisconnect = false,
            actionType = ActionType.CONTINUE,
            reasonCode = "SESSION_ALREADY_DISCONNECTED"
        )
    }

    fun resetSession(sessionId: String) {
        synchronized(sequenceLock) {
            lastSequenceBySession.remove(sessionId)
        }
        disconnectedSessions.remove(sessionId)
        _uiWarningState.value = UiWarningState.Idle
    }

    private fun reject(reasonCode: String): SafetyEvaluationResult {
        return SafetyEvaluationResult(
            shouldDisconnect = false,
            actionType = ActionType.CONTINUE,
            reasonCode = reasonCode
        )
    }

    private fun warn(reasonCode: String): SafetyEvaluationResult {
        return SafetyEvaluationResult(
            shouldDisconnect = false,
            actionType = ActionType.WARN,
            reasonCode = reasonCode
        ).also {
            _uiWarningState.value = UiWarningState.Warning(reasonCode)
        }
    }
}

sealed class UiWarningState {
    data object Idle : UiWarningState()
    data class Info(val message: String) : UiWarningState()
    data class Warning(val reasonCode: String) : UiWarningState()
    data class Critical(val action: String) : UiWarningState()
    data class Error(val message: String) : UiWarningState()
}

enum class ActionType {
    CONTINUE,
    WARN,
    DISCONNECT
}

data class SafetyEvaluationResult(
    val shouldDisconnect: Boolean,
    val actionType: ActionType,
    val reasonCode: String
)
