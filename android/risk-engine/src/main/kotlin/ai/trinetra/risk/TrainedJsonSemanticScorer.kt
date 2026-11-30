package ai.trinetra.risk

import java.io.File
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Pure-Kotlin loader and scorer for the trained TF-IDF + Logistic Regression
 * semantic model (models/semantic/trained_semantic_model.json).
 * Verifies the SHA-256 digest in manifest.json before loading; degrades safely
 * to Unavailable/Failed if missing or tampered.
 */
class TrainedJsonSemanticScorer private constructor() : SemanticScorer {

    constructor(modelDir: File) : this() {
        loadFromDir(modelDir)
    }

    private var available = false
    private var vocab: Map<String, Int> = emptyMap()
    private var idf: DoubleArray = DoubleArray(0)
    private var weights: DoubleArray = DoubleArray(0)
    private var bias: Double = 0.0
    private var threshold: Double = 0.55
    private var nMin: Int = 3
    private var nMax: Int = 5

    private fun loadFromDir(modelDir: File) {
        val manifestFile = File(modelDir, "manifest.json")
        if (!manifestFile.isFile) return

        val manifestText = manifestFile.readText(Charsets.UTF_8)
        val modelFileName = extractStringField(manifestText, "model_file") ?: return
        val expectedSha = extractStringField(manifestText, "sha256") ?: return

        val modelFile = File(modelDir, modelFileName)
        if (!ModelManifestVerifier.verify(modelFile, expectedSha)) {
            throw IllegalStateException("Trained semantic model missing or SHA-256 mismatch")
        }
        loadModelJson(modelFile.readText(Charsets.UTF_8))
    }

    private fun loadModelJson(json: String) {
        nMin = extractNumberField(json, "n_min")?.toInt() ?: 3
        nMax = extractNumberField(json, "n_max")?.toInt() ?: 5
        threshold = extractNumberField(json, "threshold") ?: 0.55
        bias = extractNumberField(json, "bias") ?: 0.0
        vocab = extractIntMapField(json, "vocab")
        idf = extractDoubleArrayField(json, "idf")
        weights = extractDoubleArrayField(json, "weights")
        available = vocab.isNotEmpty() && idf.size == vocab.size && weights.size == vocab.size
    }

    companion object {
        fun fromJsonStrings(manifestJson: String, modelJson: String): TrainedJsonSemanticScorer {
            val scorer = TrainedJsonSemanticScorer()
            val expectedSha = scorer.extractStringField(manifestJson, "sha256")
                ?: throw IllegalStateException("Missing sha256 in manifest.json")
            val actualSha = java.security.MessageDigest.getInstance("SHA-256")
                .digest(modelJson.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(expectedSha.trim(), ignoreCase = true)) {
                throw IllegalStateException("Trained semantic model SHA-256 mismatch")
            }
            scorer.loadModelJson(modelJson)
            return scorer
        }
    }

    override suspend fun evaluate(normalizedContext: String): SemanticScorer.Result {
        if (!available || normalizedContext.isBlank()) {
            return SemanticScorer.Result.Unavailable
        }
        val padded = " $normalizedContext "
        val counts = HashMap<String, Int>()
        for (n in nMin..nMax) {
            if (padded.length < n) continue
            for (i in 0..(padded.length - n)) {
                val gram = padded.substring(i, i + n)
                counts[gram] = (counts[gram] ?: 0) + 1
            }
        }

        val vec = HashMap<Int, Double>()
        var sumSq = 0.0
        for ((gram, tf) in counts) {
            val idx = vocab[gram] ?: continue
            val value = (1.0 + ln(tf.toDouble())) * idf[idx]
            vec[idx] = value
            sumSq += value * value
        }

        val norm = sqrt(sumSq)
        var z = bias
        if (norm > 0.0) {
            for ((idx, value) in vec) {
                z += weights[idx] * (value / norm)
            }
        }
        val score = if (z >= 0.0) 1.0 / (1.0 + exp(-z)) else exp(z) / (1.0 + exp(z))
        val corroborated = score >= threshold
        return SemanticScorer.Result.Evaluated(
            corroborated = corroborated,
            scamSimilarity = score.toFloat(),
            benignSimilarity = (1.0 - score).toFloat()
        )
    }

    private fun extractStringField(json: String, key: String): String? {
        val m = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(json)
        return m?.groupValues?.get(1)
    }

    private fun extractNumberField(json: String, key: String): Double? {
        val m = Regex("\"$key\"\\s*:\\s*([-+]?[0-9]*\\.?[0-9]+(?:[eE][-+]?[0-9]+)?)").find(json)
        return m?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractDoubleArrayField(json: String, key: String): DoubleArray {
        val m = Regex("\"$key\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL).find(json)
            ?: return DoubleArray(0)
        val body = m.groupValues[1].trim()
        if (body.isEmpty()) return DoubleArray(0)
        return body.split(",").map { it.trim().toDouble() }.toDoubleArray()
    }

    private fun extractIntMapField(json: String, key: String): Map<String, Int> {
        val keyIdx = json.indexOf("\"$key\"")
        if (keyIdx < 0) return emptyMap()
        val start = json.indexOf('{', keyIdx)
        if (start < 0) return emptyMap()
        val result = HashMap<String, Int>()
        var i = start + 1
        while (i < json.length) {
            while (i < json.length && (json[i].isWhitespace() || json[i] == ',')) i++
            if (i >= json.length || json[i] == '}') break
            if (json[i] != '"') {
                i++
                continue
            }
            i++
            val keyBuf = StringBuilder()
            while (i < json.length && json[i] != '"') {
                if (json[i] == '\\' && i + 1 < json.length) {
                    i++
                    when (json[i]) {
                        'u' -> {
                            val hex = json.substring(i + 1, minOf(i + 5, json.length))
                            keyBuf.append(hex.toInt(16).toChar())
                            i += 4
                        }
                        'n' -> keyBuf.append('\n')
                        't' -> keyBuf.append('\t')
                        else -> keyBuf.append(json[i])
                    }
                } else {
                    keyBuf.append(json[i])
                }
                i++
            }
            i++ // closing quote
            val colon = json.indexOf(':', i)
            if (colon < 0) break
            var numStart = colon + 1
            while (numStart < json.length && json[numStart].isWhitespace()) numStart++
            var numEnd = numStart
            while (numEnd < json.length && (json[numEnd].isDigit() || json[numEnd] == '-')) numEnd++
            val numVal = json.substring(numStart, numEnd).toIntOrNull()
            if (numVal != null) {
                result[keyBuf.toString()] = numVal
            }
            i = numEnd
        }
        return result
    }
}
