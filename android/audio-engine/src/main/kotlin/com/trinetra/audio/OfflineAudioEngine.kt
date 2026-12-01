package com.trinetra.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import ai.kavach.contracts.AudioEngine
import ai.kavach.contracts.TranscriptEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Consent-based, bounded, 100% offline AudioEngine for KAVACH AI / TRINETRA.
 *
 * Pipeline:
 * 1. Explicit foreground capture via [AudioRecord] (16 kHz mono PCM16) OR prerecorded
 *    16 kHz mono PCM16 WAV stream through the exact same pipeline.
 * 2. Bounded 12-second [BoundedAudioRingBuffer] with explicit overflow/gap reporting.
 * 3. 3-second chunking + lightweight [SilenceGate].
 * 4. Single inference worker calling [WhisperNativeBridge] (quantized Whisper Tiny).
 * 5. Never writes raw audio to persistent storage.
 */
class OfflineAudioEngine(
    private val context: Context,
    private val whisperBridge: WhisperNativeBridge = WhisperNativeBridge(),
    private val ringBuffer: BoundedAudioRingBuffer = BoundedAudioRingBuffer(),
    private val silenceGate: SilenceGate = SilenceGate()
) : AudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _transcripts = MutableSharedFlow<TranscriptEvent>(extraBufferCapacity = 32)
    override val transcripts: Flow<TranscriptEvent> = _transcripts.asSharedFlow()

    private val _status = MutableStateFlow<AudioStatus>(AudioStatus.Idle)
    val status: StateFlow<AudioStatus> = _status.asStateFlow()

    private val _micLevelPercent = MutableStateFlow(0)
    val micLevelPercent: StateFlow<Int> = _micLevelPercent.asStateFlow()

    private val isRunning = AtomicBoolean(false)
    private val alertPlaybackActive = AtomicBoolean(false)
    private val micMuted = AtomicBoolean(false)
    private val sequenceCounter = AtomicLong(0L)

    private var activeSessionId: String? = null
    private var captureJob: Job? = null
    private var workerJob: Job? = null

    /**
     * Pauses recognition during own spoken warning playback so alert audio
     * can never re-enter recognition and cause recursive alerts.
     */
    fun setAlertPlaybackActive(active: Boolean, reason: String = "Alert playback") {
        alertPlaybackActive.set(active)
        val sessionId = activeSessionId ?: return
        if (active) {
            ringBuffer.clear()
            _status.value = AudioStatus.PausedForAlert(sessionId, reason)
        } else if (isRunning.get()) {
            _status.value = AudioStatus.Recording(sessionId)
        }
    }

    fun setMuted(muted: Boolean) {
        micMuted.set(muted)
        if (muted) {
            _micLevelPercent.value = 0
        }
    }

    override suspend fun start(sessionId: String) {
        stop()
        if (isRunning.getAndSet(true)) return

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            isRunning.set(false)
            _status.value = AudioStatus.Error("PERMISSION_DENIED", "RECORD_AUDIO permission not granted")
            return
        }

        activeSessionId = sessionId
        sequenceCounter.set(0L)
        ringBuffer.clear()
        _status.value = AudioStatus.Recording(sessionId)

        workerJob = scope.launch(Dispatchers.Default) {
            runInferenceWorker(sessionId)
        }
        captureJob = scope.launch(Dispatchers.IO) {
            runLiveMicrophoneCapture(sessionId)
        }
    }

    /**
     * Processes a prerecorded 16 kHz mono PCM16 WAV stream through the exact same
     * bounded buffer, silence gate, and inference worker (backup demo path).
     */
    suspend fun processPrerecordedWav(sessionId: String, wavInput: InputStream) {
        stop()
        isRunning.set(true)
        activeSessionId = sessionId
        sequenceCounter.set(0L)
        ringBuffer.clear()
        _status.value = AudioStatus.Recording(sessionId)

        workerJob = scope.launch(Dispatchers.Default) {
            runInferenceWorker(sessionId)
        }

        try {
            val header = ByteArray(44)
            val headerRead = wavInput.read(header)
            if (headerRead < 44) {
                _status.value = AudioStatus.Error("INVALID_WAV", "WAV header shorter than 44 bytes")
                return
            }

            val byteChunk = ByteArray(READ_FRAME_SAMPLES * 2)
            while (isRunning.get()) {
                val bytesRead = wavInput.read(byteChunk)
                if (bytesRead <= 0) break
                val sampleCount = bytesRead / 2
                val shorts = ShortArray(sampleCount)
                ByteBuffer.wrap(byteChunk, 0, sampleCount * 2)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                    .get(shorts)

                if (!alertPlaybackActive.get()) {
                    val dropped = ringBuffer.write(shorts, sampleCount)
                    if (dropped > 0) {
                        _status.value = AudioStatus.CoverageGap(
                            sessionId = sessionId,
                            droppedSamples = dropped,
                            reason = "Ring buffer overflow during prerecorded playback",
                            elapsedRealtimeMs = SystemClock.elapsedRealtime()
                        )
                    }
                }
                delay(150L)
            }
            // Wait for inference worker to drain all buffered chunks from the prerecorded file
            var waitLoops = 0
            while (isRunning.get() && ringBuffer.availableSamples() >= CHUNK_SAMPLES && waitLoops < 120) {
                delay(250L)
                waitLoops++
            }
            // Allow final chunk inference to finish before stopping
            delay(4000L)
        } finally {
            stop()
        }
    }

    override suspend fun stop() {
        if (!isRunning.getAndSet(false)) return
        captureJob?.cancelAndJoin()
        captureJob = null
        workerJob?.cancelAndJoin()
        workerJob = null
        ringBuffer.clear()
        activeSessionId = null
        _status.value = AudioStatus.Idle
    }

    suspend fun releaseNative() {
        stop()
        whisperBridge.release()
    }

    private suspend fun runLiveMicrophoneCapture(sessionId: String) {
        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(READ_FRAME_SAMPLES * 2 * 2)

        val recorder = try {
            createAudioRecordWithFallback(minBufBytes)
        } catch (se: SecurityException) {
            _status.value = AudioStatus.Error("PERMISSION_REVOKED", se.message ?: "RECORD_AUDIO revoked")
            isRunning.set(false)
            return
        }

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            _status.value = AudioStatus.Error("AUDIO_INIT_FAILED", "AudioRecord failed to initialize")
            isRunning.set(false)
            return
        }

        val readBuffer = ShortArray(READ_FRAME_SAMPLES)
        try {
            recorder.startRecording()
            while (scope.isActive && isRunning.get()) {
                val read = recorder.read(readBuffer, 0, readBuffer.size)
                if (read < 0) {
                    _status.value = AudioStatus.Error("AUDIO_READ_ERROR", "AudioRecord read error: $read")
                    break
                }
                if (read > 0 && !alertPlaybackActive.get() && !micMuted.get()) {
                    val rms = silenceGate.computeRms(readBuffer.copyOf(read))
                    _micLevelPercent.value = ((rms / 600.0) * 100.0).toInt().coerceIn(0, 100)
                    val dropped = ringBuffer.write(readBuffer, read)
                    if (dropped > 0) {
                        _status.value = AudioStatus.CoverageGap(
                            sessionId = sessionId,
                            droppedSamples = dropped,
                            reason = "Inference backlog dropped $dropped samples",
                            elapsedRealtimeMs = SystemClock.elapsedRealtime()
                        )
                    }
                }
            }
        } catch (_: CancellationException) {
            // Normal shutdown
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: IllegalStateException) {
            }
            recorder.release()
        }
    }

    private suspend fun runInferenceWorker(sessionId: String) {
        try {
            while (scope.isActive && isRunning.get()) {
                if (alertPlaybackActive.get()) {
                    delay(100L)
                    continue
                }

                val chunk = ringBuffer.readChunkOrNull(CHUNK_SAMPLES, STEP_SAMPLES)
                if (chunk == null) {
                    delay(100L)
                    continue
                }

                val chunkRms = silenceGate.computeRms(chunk)
                if (!silenceGate.hasSpeechEnergy(chunk)) {
                    Log.d("OfflineAudioEngine", "Chunk skipped by SilenceGate (rms=$chunkRms)")
                    continue
                }
                Log.d("OfflineAudioEngine", "Transcribing chunk (rms=$chunkRms)")

                if (!whisperBridge.isLoaded()) {
                    Log.w("OfflineAudioEngine", "Skipping chunk: Whisper model not loaded")
                    continue
                }

                val result = whisperBridge.transcribeChunk(chunk, SAMPLE_RATE_HZ)
                result.onSuccess { nativeTranscript ->
                    val cleaned = sanitizeTranscript(nativeTranscript.text)
                    Log.d("OfflineAudioEngine", "Whisper [${nativeTranscript.language}]: '$cleaned'")
                    if (cleaned.isNotBlank()) {
                        val seq = sequenceCounter.incrementAndGet()
                        _transcripts.emit(
                            TranscriptEvent(
                                sessionId = sessionId,
                                sequenceId = seq,
                                text = cleaned,
                                language = nativeTranscript.language,
                                elapsedRealtimeMs = SystemClock.elapsedRealtime()
                            )
                        )
                    }
                }.onFailure { err ->
                    Log.e("OfflineAudioEngine", "Inference failed", err)
                    _status.value = AudioStatus.Error("INFERENCE_ERROR", err.message ?: "Unknown inference error")
                }
            }
        } catch (_: CancellationException) {
            // Normal shutdown
        }
    }

    private fun sanitizeTranscript(raw: String): String {
        val stripped = raw
            .replace(NON_SPEECH_TAG_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        if (stripped.isEmpty()) return ""
        if (FOREIGN_HALLUCINATION_REGEX.containsMatchIn(stripped)) return ""
        val deduped = collapseRepeatedPhrases(stripped)
        if (SILENCE_HALLUCINATION_REGEX.matches(deduped)) return ""
        return deduped
    }

    private fun collapseRepeatedPhrases(text: String): String {
        val parts = text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) return text
        val unique = LinkedHashSet<String>()
        for (part in parts) {
            unique.add(part)
        }
        return unique.joinToString(" ")
    }

    private fun createAudioRecordWithFallback(minBufBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val candidate = AudioRecord(
                source,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufBytes
            )
            if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                Log.i("OfflineAudioEngine", "AudioRecord initialized with source=$source")
                return candidate
            }
            candidate.release()
        }
        return null
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val CHUNK_SAMPLES = SAMPLE_RATE_HZ * 3 // 3.0-second window so sentences aren't cut in half
        const val STEP_SAMPLES = SAMPLE_RATE_HZ * 2  // 2.0-second hop (1.0s overlap)
        const val READ_FRAME_SAMPLES = 1_600 // 100 ms read frames
        private val NON_SPEECH_TAG_REGEX = Regex("\\[[^\\]]*]|\\([^)]*\\)")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val FOREIGN_HALLUCINATION_REGEX = Regex("[\\u4E00-\\u9FFF\\u3040-\\u30FF\\uAC00-\\uD7AF\\u0600-\\u06FF\\u0400-\\u04FF]")
        private val SILENCE_HALLUCINATION_REGEX = Regex(
            "(?i)^(?:thank you(?: so much)?|thanks for watching|please subscribe|you)[.!?\\s]*$"
        )
    }
}
