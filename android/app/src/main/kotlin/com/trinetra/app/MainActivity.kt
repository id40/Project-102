package com.trinetra.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import ai.kavach.contracts.RiskLevel
import ai.kavach.risk.DeterministicRiskEngine
import ai.kavach.risk.NoOpSemanticScorer
import ai.kavach.risk.SemanticScorer
import ai.kavach.risk.TrainedJsonSemanticScorer
import ai.kavach.safety.ActionType
import ai.kavach.safety.SafetyController
import com.trinetra.audio.AlertAudioPlayer
import com.trinetra.audio.AudioStatus
import com.trinetra.audio.OfflineAudioEngine
import com.trinetra.audio.WhisperNativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var audioStatusText: TextView
    private lateinit var riskBanner: LinearLayout
    private lateinit var riskLevelText: TextView
    private lateinit var riskSignalsText: TextView
    private lateinit var transcriptText: TextView
    private lateinit var autoDisconnectSwitch: Switch
    private lateinit var hindiAlertSwitch: Switch
    private lateinit var startLiveCallButton: Button
    private lateinit var demoPlaybackButton: Button
    private lateinit var endCallButton: Button

    private val callController = SimulatedCallController()
    private val safetyController = SafetyController(
        callController = callController,
        stalenessThresholdMs = 5000L,
        initialAutoDisconnectOptIn = false
    )
    private lateinit var riskEngine: DeterministicRiskEngine
    private val whisperBridge = WhisperNativeBridge()
    private lateinit var audioEngine: OfflineAudioEngine
    private lateinit var alertPlayer: AlertAudioPlayer

    private var currentSessionId: String? = null

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginLiveSimulatedCall()
        } else {
            audioStatusText.text = "Status: Microphone permission denied (cannot capture live audio)"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        audioStatusText = findViewById(R.id.audioStatusText)
        riskBanner = findViewById(R.id.riskBanner)
        riskLevelText = findViewById(R.id.riskLevelText)
        riskSignalsText = findViewById(R.id.riskSignalsText)
        transcriptText = findViewById(R.id.transcriptText)
        autoDisconnectSwitch = findViewById(R.id.autoDisconnectSwitch)
        hindiAlertSwitch = findViewById(R.id.hindiAlertSwitch)
        startLiveCallButton = findViewById(R.id.startLiveCallButton)
        demoPlaybackButton = findViewById(R.id.demoPlaybackButton)
        endCallButton = findViewById(R.id.endCallButton)

        riskEngine = DeterministicRiskEngine(
            semanticScorer = loadSemanticScorerFromAssets(),
            clockMs = { System.nanoTime() / 1_000_000L }
        )

        audioEngine = OfflineAudioEngine(applicationContext, whisperBridge)
        alertPlayer = AlertAudioPlayer(applicationContext) { playing, reason ->
            audioEngine.setAlertPlaybackActive(playing, reason)
        }
        alertPlayer.initialize()

        autoDisconnectSwitch.setOnCheckedChangeListener { _, isChecked ->
            safetyController.setAutoDisconnectOptIn(isChecked)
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
            audioStatusText.text = "Status: Model missing at ${modelFile.absolutePath}"
            return
        }
        audioStatusText.text = "Status: Verifying & loading Whisper Tiny model..."
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                whisperBridge.loadModel(modelFile, pinnedSha256)
            }
            res.onSuccess {
                audioStatusText.text = "Status: Ready (Whisper Tiny verified offline)"
            }.onFailure { err ->
                audioStatusText.text = "Model verification failed: ${err.message}"
            }
        }
    }

    private fun beginLiveSimulatedCall() {
        val sessionId = "sim-${UUID.randomUUID().toString().take(8)}"
        currentSessionId = sessionId
        callController.startSession(sessionId)
        startForegroundService(Intent(this, CallSessionForegroundService::class.java))

        startLiveCallButton.isEnabled = false
        endCallButton.isEnabled = true
        transcriptText.text = "Listening (16 kHz mono PCM16, RAM only)..."

        lifecycleScope.launch {
            riskEngine.reset(sessionId)
            audioEngine.start(sessionId)
        }
    }

    private fun runBundledDemoPlayback() {
        val demoWav = File(filesDir, "demo-audio/scam_demo_16k.wav")
        if (!demoWav.exists()) {
            audioStatusText.text = "Status: Place 16kHz PCM16 WAV at ${demoWav.absolutePath} to run file demo"
            return
        }
        val sessionId = "demo-${UUID.randomUUID().toString().take(8)}"
        currentSessionId = sessionId
        callController.startSession(sessionId)
        startLiveCallButton.isEnabled = false
        endCallButton.isEnabled = true

        lifecycleScope.launch {
            riskEngine.reset(sessionId)
            demoWav.inputStream().use { stream ->
                audioEngine.processPrerecordedWav(sessionId, stream)
            }
            endCurrentSession()
        }
    }

    private suspend fun endCurrentSession() {
        val sessionId = currentSessionId
        audioEngine.stop()
        if (sessionId != null) {
            callController.disconnect(sessionId)
            riskEngine.reset(sessionId)
        }
        currentSessionId = null
        startService(Intent(this, CallSessionForegroundService::class.java).apply {
            action = CallSessionForegroundService.ACTION_STOP
        })
        startLiveCallButton.isEnabled = true
        endCallButton.isEnabled = false
    }

    private fun observeAudioStatus() {
        lifecycleScope.launch {
            combine(audioEngine.status, audioEngine.micLevelPercent) { st, level ->
                st to level
            }.collectLatest { (st, level) ->
                audioStatusText.text = when (st) {
                    is AudioStatus.Idle -> {
                        if (whisperBridge.isLoaded()) "Status: Ready (Whisper Tiny verified offline)"
                        else getString(R.string.status_idle)
                    }
                    is AudioStatus.Recording -> "Status: Recording live (${st.sessionId}) | Mic: $level%"
                    is AudioStatus.PausedForAlert -> "Status: Coverage paused (${st.reason})"
                    is AudioStatus.CoverageGap -> "Status: COVERAGE GAP — dropped ${st.droppedSamples} samples"
                    is AudioStatus.Error -> "Status: Error [${st.code}] ${st.message}"
                }
            }
        }
    }

    private fun observeTranscriptsAndAssessRisk() {
        lifecycleScope.launch {
            audioEngine.transcripts.collect { event ->
                val activeId = currentSessionId ?: return@collect
                if (event.sessionId != activeId || !callController.isActive(activeId)) return@collect

                transcriptText.append("\n[${event.language}] ${event.text}")

                val assessment = riskEngine.assess(event)
                updateRiskUi(assessment.level, assessment.score, assessment.reasonCode)

                val safetyResult = safetyController.evaluateRisk(assessment)
                if (safetyResult.actionType == ActionType.WARN ||
                    safetyResult.actionType == ActionType.DISCONNECT
                ) {
                    triggerVibrationWarning()
                    val lang = if (hindiAlertSwitch.isChecked) "hi" else event.language
                    alertPlayer.playWarning(lang)
                }

                if (safetyResult.shouldDisconnect) {
                    endCurrentSession()
                    transcriptText.append("\n[SAFETY CONTROLLER] Call automatically terminated (${safetyResult.reasonCode}).")
                }
            }
        }
    }

    private fun updateRiskUi(level: RiskLevel, score: Int, reasonCode: String) {
        val colorRes = when (level) {
            RiskLevel.LOW -> R.color.risk_low
            RiskLevel.MEDIUM -> R.color.risk_medium
            RiskLevel.HIGH -> R.color.risk_high
            RiskLevel.UNKNOWN -> R.color.risk_unknown
        }
        riskBanner.setBackgroundColor(ContextCompat.getColor(this, colorRes))
        riskLevelText.text = "${level.name} RISK (Score: $score / 100)"
        riskSignalsText.text = "Signals: $reasonCode"
    }

    private fun triggerVibrationWarning() {
        val vibrator = getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onStop() {
        super.onStop()
        // Stop capture when app is backgrounded to honor foreground-only privacy rule
        lifecycleScope.launch { endCurrentSession() }
    }

    override fun onDestroy() {
        super.onDestroy()
        alertPlayer.shutdown()
        lifecycleScope.launch { audioEngine.releaseNative() }
    }
}
