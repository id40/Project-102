package com.trinetra.audio

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe JNI wrapper around whisper.cpp.
 *
 * Guarantees:
 * - Model is loaded once and kept resident across chunks.
 * - Sample rate (16 kHz) and sample counts are validated before crossing JNI.
 * - Release waits on [inferenceMutex] so native handles are never freed while
 *   an inference worker is executing.
 */
class WhisperNativeBridge(
    private val verifier: ModelManifestVerifier = ModelManifestVerifier()
) {
    private val nativeHandle = AtomicLong(0L)
    private val inferenceMutex = Mutex()
    private val libraryLoaded = AtomicBoolean(false)

    data class NativeTranscript(
        val language: String,
        val text: String
    )

    fun ensureNativeLibraryLoaded(): Boolean {
        if (libraryLoaded.get()) return true
        return try {
            System.loadLibrary("trinetra_whisper")
            libraryLoaded.set(true)
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    suspend fun loadModel(
        modelFile: File,
        expectedSha256: String,
        threads: Int = DEFAULT_THREADS
    ): Result<Unit> = inferenceMutex.withLock {
        if (nativeHandle.get() != 0L) {
            return@withLock Result.success(Unit)
        }

        val verification = verifier.verifyModelFile(modelFile, expectedSha256)
        if (!verification.valid) {
            return@withLock Result.failure(IllegalStateException(verification.reason))
        }

        if (!ensureNativeLibraryLoaded()) {
            return@withLock Result.failure(UnsatisfiedLinkError("trinetra_whisper native library unavailable"))
        }

        val clampedThreads = threads.coerceIn(1, 4)
        val handle = nativeInitContext(modelFile.absolutePath, clampedThreads)
        if (handle == 0L) {
            return@withLock Result.failure(IllegalStateException("nativeInitContext returned null handle"))
        }
        nativeHandle.set(handle)
        Result.success(Unit)
    }

    suspend fun transcribeChunk(
        pcm16Samples: ShortArray,
        sampleRateHz: Int = SAMPLE_RATE_HZ
    ): Result<NativeTranscript> = inferenceMutex.withLock {
        val handle = nativeHandle.get()
        if (handle == 0L) {
            return@withLock Result.failure(IllegalStateException("Whisper model not loaded"))
        }
        if (sampleRateHz != SAMPLE_RATE_HZ) {
            return@withLock Result.failure(IllegalArgumentException("Expected 16000 Hz, got $sampleRateHz"))
        }
        if (pcm16Samples.size < MIN_SAMPLES || pcm16Samples.size > MAX_SAMPLES) {
            return@withLock Result.failure(
                IllegalArgumentException("Sample count ${pcm16Samples.size} outside [$MIN_SAMPLES, $MAX_SAMPLES]")
            )
        }

        val raw = nativeTranscribePcm16(handle, pcm16Samples, sampleRateHz)
        if (raw.startsWith("ERR:")) {
            return@withLock Result.failure(IllegalStateException("Native inference error: $raw"))
        }
        val parts = raw.split("|", limit = 3)
        if (parts.size < 3 || parts[0] != "OK") {
            return@withLock Result.failure(IllegalStateException("Malformed native response: $raw"))
        }
        Result.success(NativeTranscript(language = parts[1].ifBlank { "en" }, text = parts[2].trim()))
    }

    suspend fun release() = inferenceMutex.withLock {
        val handle = nativeHandle.getAndSet(0L)
        if (handle != 0L && libraryLoaded.get()) {
            nativeReleaseContext(handle)
        }
    }

    fun isLoaded(): Boolean = nativeHandle.get() != 0L

    private external fun nativeInitContext(modelPath: String, numThreads: Int): Long
    private external fun nativeTranscribePcm16(handle: Long, pcmSamples: ShortArray, sampleRate: Int): String
    private external fun nativeReleaseContext(handle: Long)

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val MIN_SAMPLES = 1_600
        const val MAX_SAMPLES = 16_000 * 15
        const val DEFAULT_THREADS = 2
    }
}
