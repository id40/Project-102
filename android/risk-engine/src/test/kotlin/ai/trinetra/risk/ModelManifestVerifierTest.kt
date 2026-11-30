package ai.trinetra.risk

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.security.MessageDigest

class ModelManifestVerifierTest {

    @Test
    fun `verifies matching sha256 digest and rejects mismatch or missing file`(@TempDir tempDir: Path) {
        val file = tempDir.resolve("model.onnx").toFile()
        val payload = "trinetra-model-bytes".toByteArray()
        file.writeBytes(payload)

        val expected = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        assertTrue(ModelManifestVerifier.verify(file, expected))
        assertFalse(ModelManifestVerifier.verify(file, "0".repeat(64)))
        assertFalse(ModelManifestVerifier.verify(tempDir.resolve("missing.onnx").toFile(), expected))
    }
}
