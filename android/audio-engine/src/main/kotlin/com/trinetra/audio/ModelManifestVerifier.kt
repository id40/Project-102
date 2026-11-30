package com.trinetra.audio

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Verifies Whisper model provenance, minimum size, and pinned SHA-256 digest
 * before loading any binary into native memory. Rejects corrupt or tampered models.
 */
class ModelManifestVerifier {

    data class VerificationResult(
        val valid: Boolean,
        val actualSha256: String? = null,
        val reason: String
    )

    fun verifyModelFile(
        modelFile: File,
        expectedSha256: String,
        minSizeBytes: Long = DEFAULT_MIN_MODEL_BYTES
    ): VerificationResult {
        if (!modelFile.exists() || !modelFile.isFile) {
            return VerificationResult(false, null, "Model file missing: ${modelFile.absolutePath}")
        }
        val size = modelFile.length()
        if (size < minSizeBytes) {
            return VerificationResult(
                false,
                null,
                "Model file too small ($size bytes < $minSizeBytes bytes); likely truncated/corrupt"
            )
        }
        val normalizedExpected = expectedSha256.trim().lowercase()
        if (normalizedExpected.length != 64) {
            return VerificationResult(false, null, "Invalid pinned SHA-256 format")
        }

        val actualHash = computeSha256(modelFile)
        return if (actualHash == normalizedExpected) {
            VerificationResult(true, actualHash, "Verified pinned SHA-256")
        } else {
            VerificationResult(
                false,
                actualHash,
                "SHA-256 mismatch: expected=$normalizedExpected actual=$actualHash"
            )
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_MIN_MODEL_BYTES = 1_000_000L // >= 1 MB for quantized ggml-tiny
        private const val DEFAULT_BUFFER_SIZE = 64 * 1024
    }
}
