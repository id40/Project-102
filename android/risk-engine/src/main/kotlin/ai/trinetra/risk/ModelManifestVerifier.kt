package ai.trinetra.risk

import java.io.File
import java.security.MessageDigest

/**
 * Verifies SHA-256 digests of optional ONNX model artifacts before loading.
 */
object ModelManifestVerifier {
    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65_536)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verify(file: File, expectedSha256: String): Boolean {
        if (!file.isFile || expectedSha256.isBlank()) return false
        return sha256Hex(file).equals(expectedSha256.trim(), ignoreCase = true)
    }
}
