package com.trinetra.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AudioEngineUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `ring buffer bounds capacity and reports dropped samples on overflow`() {
        val capacity = BoundedAudioRingBuffer.MIN_CAPACITY_SAMPLES // 160,000 (10s)
        val buffer = BoundedAudioRingBuffer(capacity)

        val chunk = ShortArray(80_000) { 100 }
        assertEquals(0L, buffer.write(chunk))
        assertEquals(0L, buffer.write(chunk))
        assertEquals(capacity, buffer.availableSamples())

        // Writing 10,000 more samples must evict 10,000 oldest samples and report gap
        val overflowChunk = ShortArray(10_000) { 200 }
        val dropped = buffer.write(overflowChunk)
        assertEquals(10_000L, dropped)
        assertEquals(10_000L, buffer.consumeDroppedSamples())
        assertEquals(0L, buffer.consumeDroppedSamples())

        val read = buffer.readChunkOrNull(16_000)
        assertNotNull(read)
        assertEquals(16_000, read!!.size)
    }

    @Test
    fun `ring buffer returns null until minimum chunk is available`() {
        val buffer = BoundedAudioRingBuffer()
        buffer.write(ShortArray(1_000) { 50 })
        assertNull(buffer.readChunkOrNull(48_000))
    }

    @Test
    fun `silence gate rejects near-zero noise and accepts speech energy`() {
        val gate = SilenceGate()
        val silence = ShortArray(16_000) { 15 }
        val speech = ShortArray(16_000) { if (it % 2 == 0) 2500 else -2500 }

        assertFalse(gate.hasSpeechEnergy(silence))
        assertTrue(gate.hasSpeechEnergy(speech))
    }

    @Test
    fun `model verifier rejects missing, tiny, and hash-mismatched files`() {
        val verifier = ModelManifestVerifier()
        val missing = tempFolder.newFile("missing.bin").apply { delete() }
        assertFalse(verifier.verifyModelFile(missing, "a".repeat(64)).valid)

        val tiny = tempFolder.newFile("tiny.bin").apply { writeBytes(ByteArray(128) { 1 }) }
        assertFalse(verifier.verifyModelFile(tiny, "a".repeat(64)).valid)

        val validSized = tempFolder.newFile("model.bin").apply {
            writeBytes(ByteArray(1_100_000) { 7 })
        }
        val actualSha = verifier.computeSha256(validSized)
        assertTrue(verifier.verifyModelFile(validSized, actualSha).valid)
        assertFalse(verifier.verifyModelFile(validSized, "b".repeat(64)).valid)
    }
}
