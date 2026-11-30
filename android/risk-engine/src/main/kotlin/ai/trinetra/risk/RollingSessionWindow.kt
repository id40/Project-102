package ai.trinetra.risk

import ai.trinetra.contracts.ScamSignal

/**
 * Bounded per-session rolling context window (time + character + utterance count caps).
 * Enforces monotonic sequenceId and elapsedRealtimeMs freshness.
 */
internal class RollingSessionWindow(
    private val windowDurationMs: Long = 60_000L,
    private val maxChars: Int = 4096,
    private val maxEntries: Int = 50
) {
    data class Entry(
        val sequenceId: Long,
        val elapsedRealtimeMs: Long,
        val text: String,
        val signals: Set<ScamSignal>
    )

    sealed class AppendResult {
        data class Accepted(
            val aggregatedSignals: Set<ScamSignal>,
            val aggregatedText: String
        ) : AppendResult()

        data object StaleOrOutOfOrder : AppendResult()
    }

    private val entries = ArrayDeque<Entry>()
    private var totalChars = 0
    private var lastSequenceId = Long.MIN_VALUE
    private var lastElapsedMs = Long.MIN_VALUE

    fun append(
        sequenceId: Long,
        elapsedRealtimeMs: Long,
        normalizedText: String,
        detectedSignals: Set<ScamSignal>
    ): AppendResult {
        if (sequenceId < 0L || elapsedRealtimeMs < 0L) {
            return AppendResult.StaleOrOutOfOrder
        }
        if (sequenceId <= lastSequenceId || elapsedRealtimeMs < lastElapsedMs) {
            return AppendResult.StaleOrOutOfOrder
        }

        lastSequenceId = sequenceId
        lastElapsedMs = elapsedRealtimeMs

        val boundedText = if (normalizedText.length > maxChars) {
            normalizedText.substring(normalizedText.length - maxChars)
        } else {
            normalizedText
        }

        entries.addLast(Entry(sequenceId, elapsedRealtimeMs, boundedText, detectedSignals))
        totalChars += boundedText.length

        val cutoffMs = elapsedRealtimeMs - windowDurationMs
        while (entries.isNotEmpty() && (
                entries.first().elapsedRealtimeMs < cutoffMs ||
                    totalChars > maxChars ||
                    entries.size > maxEntries
                )
        ) {
            val removed = entries.removeFirst()
            totalChars -= removed.text.length
        }

        val aggregatedSignals = LinkedHashSet<ScamSignal>()
        val textBuilder = StringBuilder()
        for (entry in entries) {
            aggregatedSignals.addAll(entry.signals)
            if (entry.text.isNotEmpty()) {
                if (textBuilder.isNotEmpty()) textBuilder.append(' ')
                textBuilder.append(entry.text)
            }
        }

        return AppendResult.Accepted(
            aggregatedSignals = aggregatedSignals,
            aggregatedText = textBuilder.toString()
        )
    }
}
