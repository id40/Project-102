package ai.kavach.risk

import ai.kavach.contracts.RiskLevel
import ai.kavach.contracts.TranscriptEvent
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class TrainedJsonSemanticScorerTest {

    @Test
    fun loadsAssetsModelAndFlagsScamSentences() = runBlocking {
        val assetDir = File("../app/src/main/assets/semantic")
        assertTrue(assetDir.isDirectory, "Semantic assets dir missing: ${assetDir.absolutePath}")

        val scorer = TrainedJsonSemanticScorer(assetDir)
        val engine = DeterministicRiskEngine(semanticScorer = scorer)
        val agent = SpamCallScannerAgent(engine)

        val scamRes = agent.scan(
            TranscriptEvent(
                sessionId = "test-1",
                sequenceId = 1L,
                text = "You are under digital arrest, tell me your OTP right now or police will arrest you.",
                language = "en",
                elapsedRealtimeMs = 1000L
            )
        )
        assertTrue(scamRes.assessment.score >= 50, "Expected MEDIUM or HIGH for scam sentence, got ${scamRes.assessment}")

        val sentenceOnlyRes = agent.scan(
            TranscriptEvent(
                sessionId = "test-2",
                sequenceId = 1L,
                text = "To place a hold on the warrant you must pay a bond of fifteen hundred dollars today.",
                language = "en",
                elapsedRealtimeMs = 1000L
            )
        )
        assertTrue(
            sentenceOnlyRes.assessment.score >= 50,
            "Expected sentence-level trigger >= 50, got ${sentenceOnlyRes.assessment}"
        )

        val benignRes = agent.scan(
            TranscriptEvent(
                sessionId = "test-3",
                sequenceId = 1L,
                text = "Never share your OTP with anyone, even if they say they are from the bank.",
                language = "en",
                elapsedRealtimeMs = 1000L
            )
        )
        assertEquals(RiskLevel.LOW, benignRes.assessment.level)
    }
}
