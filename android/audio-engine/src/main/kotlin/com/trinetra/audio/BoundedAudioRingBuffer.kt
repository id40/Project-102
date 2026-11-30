package com.trinetra.audio

import kotlin.math.min

/**
 * Fixed-capacity PCM16 ring buffer bounded to 10–15 seconds at 16 kHz mono.
 *
 * When the producer writes faster than the single inference worker drains,
 * oldest samples are evicted and [consumeDroppedSamples] reports the exact
 * coverage gap instead of silently hiding lost audio.
 */
class BoundedAudioRingBuffer(
    private val capacitySamples: Int = DEFAULT_CAPACITY_SAMPLES
) {
    init {
        require(capacitySamples in MIN_CAPACITY_SAMPLES..MAX_CAPACITY_SAMPLES) {
            "Ring buffer capacity must be 10-15s at 16kHz ($MIN_CAPACITY_SAMPLES..$MAX_CAPACITY_SAMPLES), got $capacitySamples"
        }
    }

    private val buffer = ShortArray(capacitySamples)
    private var head = 0
    private var tail = 0
    private var count = 0
    private var droppedSamplesSinceLastReport: Long = 0L
    private val lock = Any()

    /**
     * Appends [samples] into the bounded buffer.
     * @return number of oldest samples evicted due to overflow (0 if no overflow).
     */
    fun write(samples: ShortArray, length: Int = samples.size): Long {
        if (length <= 0) return 0L
        require(length <= samples.size) { "length ($length) exceeds samples.size (${samples.size})" }

        synchronized(lock) {
            var evicted = 0L
            // If a single write exceeds capacity, only keep the newest capacitySamples.
            val startOffset = if (length > capacitySamples) {
                val skip = length - capacitySamples
                evicted += skip
                skip
            } else {
                0
            }

            val toWrite = length - startOffset
            val overflow = (count + toWrite) - capacitySamples
            if (overflow > 0) {
                head = (head + overflow) % capacitySamples
                count -= overflow
                evicted += overflow
            }

            for (i in 0 until toWrite) {
                buffer[tail] = samples[startOffset + i]
                tail = (tail + 1) % capacitySamples
            }
            count += toWrite
            droppedSamplesSinceLastReport += evicted
            return evicted
        }
    }

    /**
     * Reads up to [requestedSamples] if at least [minSamples] are available.
     * Returns null when insufficient samples are buffered.
     */
    fun readChunkOrNull(requestedSamples: Int, minSamples: Int = requestedSamples): ShortArray? {
        synchronized(lock) {
            if (count < minSamples) return null
            val toRead = min(count, requestedSamples)
            val out = ShortArray(toRead)
            for (i in 0 until toRead) {
                out[i] = buffer[head]
                head = (head + 1) % capacitySamples
            }
            count -= toRead
            return out
        }
    }

    /**
     * Drains any remaining samples (e.g., on session stop) if at least [minSamples] exist.
     */
    fun drainRemaining(minSamples: Int = 1600): ShortArray? {
        synchronized(lock) {
            if (count < minSamples) {
                clearLocked()
                return null
            }
            val out = ShortArray(count)
            for (i in 0 until count) {
                out[i] = buffer[head]
                head = (head + 1) % capacitySamples
            }
            count = 0
            head = 0
            tail = 0
            return out
        }
    }

    fun consumeDroppedSamples(): Long = synchronized(lock) {
        val d = droppedSamplesSinceLastReport
        droppedSamplesSinceLastReport = 0L
        d
    }

    fun availableSamples(): Int = synchronized(lock) { count }

    fun clear() = synchronized(lock) { clearLocked() }

    private fun clearLocked() {
        head = 0
        tail = 0
        count = 0
        droppedSamplesSinceLastReport = 0L
        buffer.fill(0)
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val MIN_CAPACITY_SAMPLES = SAMPLE_RATE_HZ * 10 // 10s
        const val MAX_CAPACITY_SAMPLES = SAMPLE_RATE_HZ * 15 // 15s
        const val DEFAULT_CAPACITY_SAMPLES = SAMPLE_RATE_HZ * 12 // 12s
    }
}
