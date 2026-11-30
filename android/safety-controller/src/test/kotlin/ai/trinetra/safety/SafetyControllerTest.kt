package ai.trinetra.safety

import ai.trinetra.contracts.AgentAction
import ai.trinetra.contracts.CallController
import ai.trinetra.contracts.RiskAssessment
import ai.trinetra.contracts.RiskLevel
import ai.trinetra.contracts.ScamSignal
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SafetyControllerTest {

    private class FakeCallController : CallController {
        val activeSessions = mutableSetOf<String>()
        val disconnectedSessions = mutableListOf<String>()

        override fun isActive(sessionId: String): Boolean = activeSessions.contains(sessionId)

        override suspend fun disconnect(sessionId: String) {
            activeSessions.remove(sessionId)
            disconnectedSessions.add(sessionId)
        }
    }

    private fun assessment(
        sessionId: String = "session-1",
        sequenceId: Long = 1L,
        assessedAtMs: Long = 10_000L,
        score: Int = 85,
        level: RiskLevel = RiskLevel.HIGH,
        signals: Set<ScamSignal> = setOf(ScamSignal.OTP_REQUEST, ScamSignal.URGENCY),
        semanticCorroboration: Boolean = true,
        recommendedAction: AgentAction = AgentAction.REQUEST_DISCONNECT
    ) = RiskAssessment(
        sessionId = sessionId,
        sequenceId = sequenceId,
        assessedAtMs = assessedAtMs,
        score = score,
        level = level,
        signals = signals,
        semanticCorroboration = semanticCorroboration,
        reasonCode = "TEST_REASON",
        recommendedAction = recommendedAction
    )

    @Test
    fun `stale or duplicate sequence ID is rejected`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("s1") }
        val controller = SafetyController(
            callController = callController,
            clockMs = { 10_500L },
            initialAutoDisconnectOptIn = false
        )

        val first = controller.evaluateRisk(assessment(sessionId = "s1", sequenceId = 2L))
        assertEquals(ActionType.WARN, first.actionType)

        val duplicate = controller.evaluateRisk(assessment(sessionId = "s1", sequenceId = 2L))
        assertFalse(duplicate.shouldDisconnect)
        assertEquals("NON_MONOTONIC_SEQUENCE_ID_STALE_RESULT", duplicate.reasonCode)

        val older = controller.evaluateRisk(assessment(sessionId = "s1", sequenceId = 1L))
        assertFalse(older.shouldDisconnect)
        assertEquals("NON_MONOTONIC_SEQUENCE_ID_STALE_RESULT", older.reasonCode)
    }

    @Test
    fun `stale timestamp is rejected`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("s1") }
        val controller = SafetyController(
            callController = callController,
            stalenessThresholdMs = 3000L,
            clockMs = { 20_000L },
            initialAutoDisconnectOptIn = true
        )

        val stale = controller.evaluateRisk(assessment(sessionId = "s1", assessedAtMs = 15_000L))
        assertFalse(stale.shouldDisconnect)
        assertEquals("STALE_RISK_ASSESSMENT_TIMEOUT", stale.reasonCode)
        assertTrue(callController.disconnectedSessions.isEmpty())
    }

    @Test
    fun `old session result is ignored during new call`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("session-new") }
        val controller = SafetyController(
            callController = callController,
            clockMs = { 10_500L },
            initialAutoDisconnectOptIn = true
        )

        val oldResult = controller.evaluateRisk(assessment(sessionId = "session-old", sequenceId = 10L))
        assertFalse(oldResult.shouldDisconnect)
        assertEquals("SESSION_NOT_ACTIVE_STALE_DATA", oldResult.reasonCode)
        assertTrue(callController.disconnectedSessions.isEmpty())
    }

    @Test
    fun `uncorroborated high risk only triggers WARN not DISCONNECT`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("s1") }
        val controller = SafetyController(
            callController = callController,
            clockMs = { 10_500L },
            initialAutoDisconnectOptIn = true
        )

        val noSemantic = controller.evaluateRisk(
            assessment(
                sessionId = "s1",
                sequenceId = 1L,
                signals = setOf(ScamSignal.OTP_REQUEST, ScamSignal.URGENCY),
                semanticCorroboration = false
            )
        )
        assertFalse(noSemantic.shouldDisconnect)
        assertEquals(ActionType.WARN, noSemantic.actionType)
        assertEquals("LACK_OF_SEMANTIC_CORROBORATION", noSemantic.reasonCode)

        val singleSignal = controller.evaluateRisk(
            assessment(
                sessionId = "s1",
                sequenceId = 2L,
                signals = setOf(ScamSignal.OTP_REQUEST),
                semanticCorroboration = true
            )
        )
        assertFalse(singleSignal.shouldDisconnect)
        assertEquals(ActionType.WARN, singleSignal.actionType)
        assertEquals("INSUFFICIENT_SCAM_SIGNAL_COUNT", singleSignal.reasonCode)
    }

    @Test
    fun `auto disconnect is disabled by default`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("s1") }
        val controller = SafetyController(
            callController = callController,
            clockMs = { 10_500L }
        )

        val result = controller.evaluateRisk(assessment(sessionId = "s1"))
        assertFalse(result.shouldDisconnect)
        assertEquals(ActionType.WARN, result.actionType)
        assertEquals("AUTO_DISCONNECT_OPT_IN_DISABLED", result.reasonCode)
        assertTrue(callController.disconnectedSessions.isEmpty())
    }

    @Test
    fun `valid corroboration plus opt-in triggers idempotent disconnect`() = runTest {
        val callController = FakeCallController().apply { activeSessions.add("s1") }
        val controller = SafetyController(
            callController = callController,
            clockMs = { 10_500L },
            initialAutoDisconnectOptIn = true
        )

        val result = controller.evaluateRisk(assessment(sessionId = "s1", sequenceId = 1L))
        assertTrue(result.shouldDisconnect)
        assertEquals(ActionType.DISCONNECT, result.actionType)
        assertEquals(listOf("s1"), callController.disconnectedSessions)
        assertFalse(callController.isActive("s1"))
    }
}
