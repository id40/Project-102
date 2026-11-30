package com.trinetra.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Plays offline spoken warnings in Hindi and English.
 *
 * Security & correctness rule (Member 02):
 * Own warning playback MUST NOT trigger recursive alerts. Before playing any
 * warning audio, [onPlaybackStateChanged] notifies [OfflineAudioEngine] to pause
 * recognition and disclose the coverage pause cleanly.
 */
class AlertAudioPlayer(
    private val context: Context,
    private val onPlaybackStateChanged: (isPlaying: Boolean, reason: String) -> Unit
) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    fun initialize() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    /**
     * Plays a bundled raw resource if available, otherwise falls back to offline
     * Android TTS in the requested language ("hi" or "en").
     */
    suspend fun playWarning(language: String, rawResId: Int? = null) = withContext(Dispatchers.Main) {
        onPlaybackStateChanged(true, "Playing spoken $language warning")
        try {
            if (rawResId != null && rawResId != 0) {
                playRawAssetSuspend(rawResId)
            } else {
                speakOfflineTtsSuspend(language)
            }
        } finally {
            onPlaybackStateChanged(false, "Warning playback complete")
        }
    }

    private suspend fun playRawAssetSuspend(rawResId: Int) {
        val done = CompletableDeferred<Unit>()
        val player = MediaPlayer.create(context, rawResId)
        if (player == null) {
            done.complete(Unit)
            return
        }
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        player.setOnCompletionListener {
            it.release()
            done.complete(Unit)
        }
        player.setOnErrorListener { mp, _, _ ->
            mp.release()
            done.complete(Unit)
            true
        }
        player.start()
        done.await()
    }

    private suspend fun speakOfflineTtsSuspend(language: String) {
        val engine = tts ?: return
        if (!ttsReady) return

        val isHindi = language.lowercase().startsWith("hi")
        val locale = if (isHindi) Locale("hi", "IN") else Locale("en", "IN")
        val message = if (isHindi) {
            "सावधान! यह कॉल धोखाधड़ी हो सकती है। किसी को ओटीपी या पैसे न दें।"
        } else {
            "Warning! This call shows signs of a scam. Do not share any OTP or transfer money."
        }

        val done = CompletableDeferred<Unit>()
        val utteranceId = "trinetra_warn_${System.nanoTime()}"
        engine.language = locale
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) done.complete(Unit)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) done.complete(Unit)
            }
        })
        val speakStatus = engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (speakStatus == TextToSpeech.SUCCESS) {
            withTimeoutOrNull(8_000L) {
                done.await()
            }
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
