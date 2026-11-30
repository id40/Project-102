package com.trinetra.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.lifecycleScope
import ai.kavach.contracts.RiskLevel
import ai.kavach.contracts.TranscriptEvent
import ai.kavach.risk.CallScanResult
import ai.kavach.risk.DeterministicRiskEngine
import ai.kavach.risk.NoOpSemanticScorer
import ai.kavach.risk.ScamArchetype
import ai.kavach.risk.SemanticScorer
import ai.kavach.risk.SpamCallScannerAgent
import ai.kavach.risk.TrainedJsonSemanticScorer
import ai.kavach.safety.ActionType
import ai.kavach.safety.SafetyController
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.trinetra.audio.AlertAudioPlayer
import com.trinetra.audio.AudioStatus
import com.trinetra.audio.OfflineAudioEngine
import com.trinetra.audio.WhisperNativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var statusPillText: TextView
    private lateinit var audioStatusText: TextView
    private lateinit var callTimerText: TextView
    private lateinit var micLevelBar: ProgressBar
    private lateinit var riskBanner: LinearLayout
    private lateinit var riskLevelText: TextView
    private lateinit var corroborationBadgeText: TextView
    private lateinit var riskProgressBar: ProgressBar
    private lateinit var archetypeBadgeText: TextView
    private lateinit var riskSignalsText: TextView
    private lateinit var guidanceText: TextView
    private lateinit var transcriptText: TextView
    private lateinit var autoDisconnectSwitch: MaterialSwitch
    private lateinit var hindiAlertSwitch: MaterialSwitch
    private lateinit var startLiveCallButton: MaterialButton
    private lateinit var demoPlaybackButton: MaterialButton
    private lateinit var scanRedditSampleButton: MaterialButton
    private lateinit var endCallButton: MaterialButton

    private val callController = SimulatedCallController()
    private val safetyController = SafetyController(
        callController = callController,
        stalenessThresholdMs = 5000L,
        initialAutoDisconnectOptIn = false
    )
    private lateinit var riskEngine: DeterministicRiskEngine
    private lateinit var scannerAgent: SpamCallScannerAgent
    private val whisperBridge = WhisperNativeBridge()
    private lateinit var audioEngine: OfflineAudioEngine
    private lateinit var alertPlayer: AlertAudioPlayer

    private var currentSessionId: String? = null
    private var timerJob: Job? = null
    private var redditSampleIndex = 0
    private var lastScanResult: CallScanResult? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechSeqCounter = 0L
    private var usingSpeechFallback = false

    private data class RedditScamScenario(
        val label: String,
        val language: String,
        val utterances: List<String>
    )

    private val redditScenarios = listOf(
        RedditScamScenario(
            label = "r/india · Digital Arrest",
            language = "en",
            utterances = listOf(
                "Calling from TRAI, your mobile number will be disconnected in two hours due to illegal calls.",
                "I am transferring you to CBI cyber cell. Stay on video call, tell nobody, and transfer 50000 rupees immediately."
            )
        ),
        RedditScamScenario(
            label = "r/Scams · FedEx Customs",
            language = "en",
            utterances = listOf(
                "FedEx customs alert: a parcel in your name has been seized with illegal passports and drugs.",
                "Pay the clearance fine via UPI immediately or an arrest warrant will be issued."
            )
        ),
        RedditScamScenario(
            label = "r/scambait · Remote Support",
            language = "en",
            utterances = listOf(
                "I am calling from your bank fraud desk to block an unauthorized debit.",
                "Install AnyDesk right now and share your 9 digit screen share code."
            )
        ),
        RedditScamScenario(
            label = "Tech Support · Microsoft Family",
            language = "en",
            utterances = listOf(
                "Good evening, I'm Arnab from Microsoft Office regarding your download error.",
                "Create a second email ID that is 18+ and add it to your Microsoft family to remove the restrictions."
            )
        ),
        RedditScamScenario(
            label = "r/india · UPI QR Refund",
            language = "hi-en",
            utterances = listOf(
                "Aapka 5000 cashback approve hua hai.",
                "UPI PIN daal kar QR scan karo paise receive karne ke liye."
            )
        ),
        RedditScamScenario(
            label = "Benign · Bank Awareness",
            language = "en",
            utterances = listOf(
                "Fraud awareness reminder from your bank.",
                "Never share your OTP, PIN, or install AnyDesk for unknown callers."
            )
        )
    )

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginLiveSimulatedCall()
        } else {
            audioStatusText.text = "Microphone permission denied (cannot capture live audio)"
            updateStatusPill("NO MIC PERM", R.color.risk_medium)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusPillText = findViewById(R.id.statusPillText)
        audioStatusText = findViewById(R.id.audioStatusText)
        callTimerText = findViewById(R.id.callTimerText)
        micLevelBar = findViewById(R.id.micLevelBar)
        riskBanner = findViewById(R.id.riskBanner)
        riskLevelText = findViewById(R.id.riskLevelText)
        corroborationBadgeText = findViewById(R.id.corroborationBadgeText)
        riskProgressBar = findViewById(R.id.riskProgressBar)
        archetypeBadgeText = findViewById(R.id.archetypeBadgeText)
        riskSignalsText = findViewById(R.id.riskSignalsText)
        guidanceText = findViewById(R.id.guidanceText)
        transcriptText = findViewById(R.id.transcriptText)
        autoDisconnectSwitch = findViewById(R.id.autoDisconnectSwitch)
        hindiAlertSwitch = findViewById(R.id.hindiAlertSwitch)
        startLiveCallButton = findViewById(R.id.startLiveCallButton)
        demoPlaybackButton = findViewById(R.id.demoPlaybackButton)
        scanRedditSampleButton = findViewById(R.id.scanRedditSampleButton)
        endCallButton = findViewById(R.id.endCallButton)

        riskEngine = DeterministicRiskEngine(
            semanticScorer = loadSemanticScorerFromAssets(),
            clockMs = { System.nanoTime() / 1_000_000L }
        )
        scannerAgent = SpamCallScannerAgent(riskEngine)

        audioEngine = OfflineAudioEngine(applicationContext, whisperBridge)
        alertPlayer = AlertAudioPlayer(applicationContext) { playing, reason ->
            audioEngine.setAlertPlaybackActive(playing, reason)
        }
        alertPlayer.initialize()

        autoDisconnectSwitch.setOnCheckedChangeListener { _, isChecked ->
            safetyController.setAutoDisconnectOptIn(isChecked)
        }

        hindiAlertSwitch.setOnCheckedChangeListener { _, _ ->
            lastScanResult?.let { updateGuidanceLanguage(it) }
        }

        loadVerifiedWhisperModelIfPresent()
        observeAudioStatus()
        observeTranscriptsAndAssessRisk()

        startLiveCallButton.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                beginLiveSimulatedCall()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        demoPlaybackButton.setOnClickListener {
            runBundledDemoPlayback()
        }

        scanRedditSampleButton.setOnClickListener {
            runNextRedditScenarioScan()
        }

        endCallButton.setOnClickListener {
            lifecycleScope.launch { endCurrentSession() }
        }
    }

    private fun loadSemanticScorerFromAssets(): SemanticScorer {
        return try {
            val semDir = File(filesDir, "models/semantic").apply { mkdirs() }
            for (name in listOf("manifest.json", "trained_semantic_model.json")) {
                val dest = File(semDir, name)
                assets.open("semantic/$name").use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
            }
            TrainedJsonSemanticScorer(semDir)
        } catch (_: Throwable) {
            NoOpSemanticScorer
        }
    }

    private fun loadVerifiedWhisperModelIfPresent() {
        val modelFile = File(filesDir, "models/whisper/ggml-tiny-q5_1.bin")
        val pinnedSha256 = "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7"
        if (!modelFile.exists()) {
            audioStatusText.text = "Whisper model not found (use Test Reddit Scam or place model)"
            updateStatusPill("AGENT READY", R.color.brand_accent)
            return
        }
        audioStatusText.text = "Verifying & loading Whisper Tiny model..."
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                whisperBridge.loadModel(modelFile, pinnedSha256)
            }
            res.onSuccess {
                audioStatusText.text = "Ready · Whisper Tiny verified offline"
                updateStatusPill("OFFLINE READY", R.color.risk_low)
            }.onFailure { err ->
                audioStatusText.text = "Model verification failed: ${err.message}"
                updateStatusPill("MODEL ERROR", R.color.risk_high)
            }
        }
    }

    private fun beginLiveSimulatedCall() {
        val sessionId = "sim-${UUID.randomUUID().toString().take(8)}"
        currentSessionId = sessionId
        callController.startSession(sessionId)
        startForegroundService(Intent(this, CallSessionForegroundService::class.java))

        setControlsRunning(true)
        resetRiskBanner()
        startCallTimer()

        if (whisperBridge.isLoaded()) {
            usingSpeechFallback = false
            transcriptText.text = "Listening (Whisper Tiny offline, RAM only)..."
            lifecycleScope.launch {
                scannerAgent.reset(sessionId)
                audioEngine.start(sessionId)
            }
        } else {
            usingSpeechFallback = true
            speechSeqCounter = 0L
            transcriptText.text = "Listening (Android Live Speech Recognition -> Scanner Agent)..."
            audioStatusText.text = "Live Mic active (Android SpeechRecognizer)"
            updateStatusPill("LIVE MIC", R.color.brand_accent)
            lifecycleScope.launch {
                scannerAgent.reset(sessionId)
                startSpeechRecognizerLoop(sessionId)
            }
        }
    }

    private fun startSpeechRecognizerLoop(sessionId: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            audioStatusText.text = "Speech recognition unavailable on this device"
            updateStatusPill("NO STT", R.color.risk_high)
            return
        }
        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            speechRecognizer = it
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (currentSessionId == sessionId) {
                    audioStatusText.text = "Listening live · Speak scam/call script..."
                }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val pct = (((rmsdB + 2f) / 12f) * 100f).toInt().coerceIn(0, 100)
                micLevelBar.progress = pct
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (usingSpeechFallback && currentSessionId == sessionId && callController.isActive(sessionId)) {
                    lifecycleScope.launch {
                        delay(250L)
                        if (usingSpeechFallback && currentSessionId == sessionId) {
                            launchRecognizerIntent(recognizer)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotEmpty() && currentSessionId == sessionId) {
                    speechSeqCounter++
                    val event = TranscriptEvent(
                        sessionId = sessionId,
                        sequenceId = speechSeqCounter,
                        text = spoken,
                        language = if (hindiAlertSwitch.isChecked) "hi" else "en",
                        elapsedRealtimeMs = System.nanoTime() / 1_000_000L
                    )
                    lifecycleScope.launch {
                        handleScannedEvent(event)
                    }
                }
                if (usingSpeechFallback && currentSessionId == sessionId && callController.isActive(sessionId)) {
                    launchRecognizerIntent(recognizer)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        launchRecognizerIntent(recognizer)
    }

    private fun launchRecognizerIntent(recognizer: SpeechRecognizer) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (hindiAlertSwitch.isChecked) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Throwable) {
            audioStatusText.text = "Failed to start SpeechRecognizer"
        }
    }

    private fun runBundledDemoPlayback() {
        val demoWav = File(filesDir, "demo-audio/scam_demo_16k.wav")
        if (!demoWav.exists()) {
            audioStatusText.text = "Place 16kHz WAV at ${demoWav.absolutePath} (or tap Test Reddit Scam)"
            return
        }
        val sessionId = "demo-${UUID.randomUUID().toString().take(8)}"
        currentSessionId = sessionId
        callController.startSession(sessionId)
        setControlsRunning(true)
        resetRiskBanner()
        transcriptText.text = "Running prerecorded scam demo audio..."
        startCallTimer()

        lifecycleScope.launch {
            scannerAgent.reset(sessionId)
            demoWav.inputStream().use { stream ->
                audioEngine.processPrerecordedWav(sessionId, stream)
            }
            endCurrentSession()
        }
    }

    private fun runNextRedditScenarioScan() {
        val scenario = redditScenarios[redditSampleIndex % redditScenarios.size]
        redditSampleIndex++

        val sessionId = "reddit-${UUID.randomUUID().toString().take(6)}"
        currentSessionId = sessionId
        callController.startSession(sessionId)
        setControlsRunning(true)
        resetRiskBanner()
        audioStatusText.text = "Agent scanning: ${scenario.label}"
        updateStatusPill("SCANNING", R.color.brand_accent)
        transcriptText.text = "=== ${scenario.label} ==="
        startCallTimer()

        lifecycleScope.launch {
            scannerAgent.reset(sessionId)
            val baseMs = System.nanoTime() / 1_000_000L
            for ((idx, line) in scenario.utterances.withIndex()) {
                if (!callController.isActive(sessionId)) break
                val event = TranscriptEvent(
                    sessionId = sessionId,
                    sequenceId = (idx + 1).toLong(),
                    text = line,
                    language = scenario.language,
                    elapsedRealtimeMs = baseMs + (idx + 1) * 1000L
                )
                handleScannedEvent(event)
                delay(750L)
            }
            endCurrentSession()
        }
    }

    private suspend fun handleScannedEvent(event: TranscriptEvent) {
        val activeId = currentSessionId ?: return
        if (event.sessionId != activeId || !callController.isActive(activeId)) return

        transcriptText.append("\n[${event.language}] ${event.text}")

        val scanResult = scannerAgent.scan(event)
        lastScanResult = scanResult
        updateRiskUi(scanResult)

        val safetyResult = safetyController.evaluateRisk(scanResult.assessment)
        if (safetyResult.actionType == ActionType.WARN ||
            safetyResult.actionType == ActionType.DISCONNECT
        ) {
            triggerVibrationWarning()
            val lang = if (hindiAlertSwitch.isChecked) "hi" else event.language
            alertPlayer.playWarning(lang)
        }

        if (safetyResult.shouldDisconnect) {
            transcriptText.append("\n[SAFETY CONTROLLER] Call auto-disconnected (${safetyResult.reasonCode}).")
            endCurrentSession()
        }
    }

    private suspend fun endCurrentSession() {
        val sessionId = currentSessionId
        usingSpeechFallback = false
        speechRecognizer?.stopListening()
        speechRecognizer?.cancel()
        timerJob?.cancel()
        timerJob = null
        audioEngine.stop()
        if (sessionId != null) {
            callController.disconnect(sessionId)
            scannerAgent.reset(sessionId)
        }
        currentSessionId = null
        startService(Intent(this, CallSessionForegroundService::class.java).apply {
            action = CallSessionForegroundService.ACTION_STOP
        })
        setControlsRunning(false)
        micLevelBar.progress = 0
    }

    private fun setControlsRunning(running: Boolean) {
        startLiveCallButton.isEnabled = !running
        demoPlaybackButton.isEnabled = !running
        scanRedditSampleButton.isEnabled = !running
        endCallButton.isEnabled = running
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        val startMs = System.currentTimeMillis()
        timerJob = lifecycleScope.launch {
            while (isActive) {
                val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
                val mins = elapsedSec / 60L
                val secs = elapsedSec % 60L
                callTimerText.text = String.format(Locale.US, "%02d:%02d", mins, secs)
                delay(1000L)
            }
        }
    }

    private fun observeAudioStatus() {
        lifecycleScope.launch {
            combine(audioEngine.status, audioEngine.micLevelPercent) { st, level ->
                st to level
            }.collectLatest { (st, level) ->
                micLevelBar.progress = level.coerceIn(0, 100)
                when (st) {
                    is AudioStatus.Idle -> {
                        if (currentSessionId == null) {
                            audioStatusText.text = if (whisperBridge.isLoaded()) {
                                "Ready · Whisper Tiny verified offline"
                            } else {
                                getString(R.string.status_idle)
                            }
                        }
                    }
                    is AudioStatus.Recording -> {
                        audioStatusText.text = "Recording live (${st.sessionId}) · Mic: $level%"
                        updateStatusPill("SCANNING", R.color.brand_accent)
                    }
                    is AudioStatus.PausedForAlert -> {
                        audioStatusText.text = "Coverage paused (${st.reason})"
                    }
                    is AudioStatus.CoverageGap -> {
                        audioStatusText.text = "COVERAGE GAP — dropped ${st.droppedSamples} samples"
                        updateStatusPill("GAP", R.color.risk_medium)
                    }
                    is AudioStatus.Error -> {
                        audioStatusText.text = "Error [${st.code}] ${st.message}"
                        updateStatusPill("ERROR", R.color.risk_high)
                    }
                }
            }
        }
    }

    private fun observeTranscriptsAndAssessRisk() {
        lifecycleScope.launch {
            audioEngine.transcripts.collect { event ->
                handleScannedEvent(event)
            }
        }
    }

    private fun resetRiskBanner() {
        lastScanResult = null
        ViewCompat.setBackgroundTintList(
            riskBanner,
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.risk_low))
        )
        riskLevelText.text = "SAFE · 0 / 100"
        riskProgressBar.progress = 0
        corroborationBadgeText.text = "SCANNING"
        archetypeBadgeText.text = "Archetype: ${ScamArchetype.BENIGN.displayName}"
        riskSignalsText.text = "Signals: None"
        guidanceText.text = ScamArchetype.BENIGN.guidanceEn
    }

    private fun updateRiskUi(result: CallScanResult) {
        val assessment = result.assessment
        val colorRes = when (assessment.level) {
            RiskLevel.LOW -> R.color.risk_low
            RiskLevel.MEDIUM -> R.color.risk_medium
            RiskLevel.HIGH -> R.color.risk_high
            RiskLevel.UNKNOWN -> R.color.risk_unknown
        }
        val color = ContextCompat.getColor(this, colorRes)
        ViewCompat.setBackgroundTintList(riskBanner, ColorStateList.valueOf(color))
        updateStatusPill(assessment.level.name, colorRes)

        riskLevelText.text = "${assessment.level.name} · ${assessment.score} / 100"
        riskProgressBar.progress = assessment.score.coerceIn(0, 100)
        corroborationBadgeText.text = if (assessment.semanticCorroboration) {
            "CORROBORATED · ${result.latencyMs}ms"
        } else {
            "RULES ONLY · ${result.latencyMs}ms"
        }
        archetypeBadgeText.text = "Archetype: ${result.archetype.displayName}"
        val evidenceSuffix = if (result.tacticEvidence.isNotEmpty()) {
            " | Cues: ${result.tacticEvidence.joinToString(", ")}"
        } else {
            ""
        }
        riskSignalsText.text = "Signals: ${assessment.reasonCode}$evidenceSuffix"
        updateGuidanceLanguage(result)
    }

    private fun updateGuidanceLanguage(result: CallScanResult) {
        guidanceText.text = if (hindiAlertSwitch.isChecked) {
            result.archetype.guidanceHi
        } else {
            result.archetype.guidanceEn
        }
    }

    private fun updateStatusPill(label: String, colorRes: Int) {
        statusPillText.text = label
        statusPillText.setTextColor(ContextCompat.getColor(this, colorRes))
    }

    private fun triggerVibrationWarning() {
        val vibrator = getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onStop() {
        super.onStop()
        lifecycleScope.launch { endCurrentSession() }
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer?.destroy()
        speechRecognizer = null
        alertPlayer.shutdown()
        lifecycleScope.launch { audioEngine.releaseNative() }
    }
}
