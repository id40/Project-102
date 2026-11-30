package com.trinetra.risk

import com.trinetra.contracts.AgentAction
import com.trinetra.contracts.RiskLevel
import com.trinetra.contracts.ScamSignal
import com.trinetra.contracts.TranscriptEvent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalRiskEngineTest {

    @Test
    fun `benign conversation remains low risk`() = runTest {
        val engine = LocalRiskEngine()
        val result = engine.assess(
            TranscriptEvent("s1", 1L, "Hello beta, I reached home safely.", "en", 1000L)
        )
        assertEquals(RiskLevel.LOW, result.level)
        assertEquals(AgentAction.CONTINUE, result.recommendedAction)
        assertFalse(result.semanticCorroboration)
    }

    @Test
    fun `corroborated impersonation and otp request escalates to high risk disconnect`() = runTest {
        val engine = LocalRiskEngine()

        val step1 = engine.assess(
            TranscriptEvent("s2", 1L, "I am calling from CBI cyber cell.", "en", 1000L)
        )
        assertEquals(ScamSignal.IMPERSONATION, step1.signals.first())

        val step2 = engine.assess(
            TranscriptEvent("s2", 2L, "Share your OTP right now or digital arrest warrant will issue.", "en", 4000L)
        )
        assertEquals(RiskLevel.HIGH, step2.level)
        assertTrue(step2.semanticCorroboration)
        assertEquals(AgentAction.REQUEST_DISCONNECT, step2.recommendedAction)
    }

    @Test
    fun `stale sequence numbers are rejected`() = runTest {
        val engine = LocalRiskEngine()
        engine.assess(TranscriptEvent("s3", 5L, "Share your OTP", "en", 2000L))
        val stale = engine.assess(TranscriptEvent("s3", 4L, "Hello", "en", 1000L))
        assertEquals(RiskLevel.UNKNOWN, stale.level)
        assertEquals("STALE_SEQUENCE_REJECTED", stale.reasonCode)
    }
}
