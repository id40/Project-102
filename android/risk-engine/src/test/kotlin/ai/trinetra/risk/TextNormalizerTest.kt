package ai.trinetra.risk

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TextNormalizerTest {

    @Test
    fun `strips zero-width characters and collapses whitespace`() {
        val raw = "  Please   sh\u200bare   your  O\u200bT\u200bP  "
        assertEquals("please share your otp", TextNormalizer.normalize(raw))
    }

    @Test
    fun `caps oversized input to maxChars`() {
        val raw = "a".repeat(2000)
        assertEquals(1024, TextNormalizer.normalize(raw).length)
    }

    @Test
    fun `splits clauses on punctuation and contrast words`() {
        val norm = TextNormalizer.normalize("Never share your OTP, but tell me the code now; hurry!")
        val clauses = TextNormalizer.splitClauses(norm)
        assertEquals(listOf("never share your otp,", "tell me the code now", "hurry"), clauses)
    }
}
