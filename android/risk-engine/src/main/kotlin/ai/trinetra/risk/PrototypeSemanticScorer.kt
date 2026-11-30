package ai.trinetra.risk

import kotlin.math.sqrt

/**
 * Pure-Kotlin character n-gram cosine prototype scorer.
 * Provides offline semantic corroboration without requiring native ONNX binaries,
 * while strictly distinguishing similarity from probability.
 */
class PrototypeSemanticScorer(
    scamExamples: List<String>,
    benignExamples: List<String>,
    private val minScamSim: Float = 0.22f,
    private val minMargin: Float = 0.05f
) : SemanticScorer {

    private val scamVectors: List<Map<String, Float>> = scamExamples
        .map { TextNormalizer.normalize(it) }
        .filter { it.isNotEmpty() }
        .map { charNgrams(it) }

    private val benignVectors: List<Map<String, Float>> = benignExamples
        .map { TextNormalizer.normalize(it) }
        .filter { it.isNotEmpty() }
        .map { charNgrams(it) }

    override suspend fun evaluate(normalizedContext: String): SemanticScorer.Result {
        if (normalizedContext.isBlank() || scamVectors.isEmpty()) {
            return SemanticScorer.Result.Unavailable
        }
        val vec = charNgrams(normalizedContext)
        val scamSim = scamVectors.maxOfOrNull { cosine(vec, it) } ?: 0f
        val benignSim = benignVectors.maxOfOrNull { cosine(vec, it) } ?: 0f
        val corroborated = scamSim >= minScamSim && (scamSim - benignSim) >= minMargin
        return SemanticScorer.Result.Evaluated(
            corroborated = corroborated,
            scamSimilarity = scamSim,
            benignSimilarity = benignSim
        )
    }

    private fun charNgrams(text: String, nMin: Int = 3, nMax: Int = 5): Map<String, Float> {
        val padded = " $text "
        val counts = HashMap<String, Float>()
        for (n in nMin..nMax) {
            if (padded.length < n) continue
            for (i in 0..(padded.length - n)) {
                val gram = padded.substring(i, i + n)
                counts[gram] = (counts[gram] ?: 0f) + 1f
            }
        }
        var sumSq = 0f
        for (v in counts.values) sumSq += v * v
        val norm = sqrt(sumSq)
        if (norm == 0f) return emptyMap()
        for ((k, v) in counts) {
            counts[k] = v / norm
        }
        return counts
    }

    private fun cosine(a: Map<String, Float>, b: Map<String, Float>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val (small, large) = if (a.size <= b.size) a to b else b to a
        var dot = 0f
        for ((k, v) in small) {
            val other = large[k]
            if (other != null) dot += v * other
        }
        return dot
    }
}
