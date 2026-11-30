package ai.trinetra.risk

/**
 * Optional semantic corroboration interface (e.g., ONNX MiniLM / E5-small).
 * Similarity is never treated as a probability; implementations return a bounded
 * corroboration decision or Unavailable/Failed state.
 */
interface SemanticScorer {
    sealed class Result {
        data class Evaluated(
            val corroborated: Boolean,
            val scamSimilarity: Float,
            val benignSimilarity: Float
        ) : Result()

        data object Unavailable : Result()
        data class Failed(val reason: String) : Result()
    }

    suspend fun evaluate(normalizedContext: String): Result
}

object NoOpSemanticScorer : SemanticScorer {
    override suspend fun evaluate(normalizedContext: String): SemanticScorer.Result =
        SemanticScorer.Result.Unavailable
}
