package ai.trinetra.risk

import java.text.Normalizer

/**
 * Normalizes untrusted transcript text while preserving meaning and negation.
 * Strips zero-width/control characters, applies NFKC, collapses whitespace, and caps length.
 */
object TextNormalizer {
    const val DEFAULT_MAX_CHARS = 1024

    private val ZERO_WIDTH_REGEX = Regex("[\\u200B-\\u200D\\uFEFF\\u00AD]")
    private val CONTROL_CHARS_REGEX = Regex("[\\p{Cc}&&[^\\n\\t ]]")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val CLAUSE_SPLIT_REGEX = Regex("[.!?;\\n]+|\\b(?:but|however|except|lekin|par|magar)\\b", RegexOption.IGNORE_CASE)

    fun normalize(raw: String, maxChars: Int = DEFAULT_MAX_CHARS): String {
        if (raw.isBlank() || maxChars <= 0) return ""
        val capped = if (raw.length > maxChars) raw.substring(0, maxChars) else raw
        val nfkc = Normalizer.normalize(capped, Normalizer.Form.NFKC)
        val noZeroWidth = ZERO_WIDTH_REGEX.replace(nfkc, "")
        val noControl = CONTROL_CHARS_REGEX.replace(noZeroWidth, " ")
        return WHITESPACE_REGEX.replace(noControl, " ").trim().lowercase()
    }

    fun splitClauses(normalizedText: String): List<String> {
        if (normalizedText.isBlank()) return emptyList()
        return CLAUSE_SPLIT_REGEX.split(normalizedText)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
