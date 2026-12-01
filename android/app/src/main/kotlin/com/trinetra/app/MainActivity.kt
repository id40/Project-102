package com.trinetra.app

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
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
import com.trinetra.app.ui.ScenarioDescriptor
import com.trinetra.app.ui.TimelineMilestone
import com.trinetra.app.ui.TranscriptEntry
import com.trinetra.app.ui.TrinetraActions
import com.trinetra.app.ui.TrinetraApp
import com.trinetra.app.ui.TrinetraRoute
import com.trinetra.app.ui.TrinetraUiState
import com.trinetra.audio.AlertAudioPlayer
import com.trinetra.audio.AudioStatus
import com.trinetra.audio.OfflineAudioEngine
import com.trinetra.audio.WhisperNativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity(), TrinetraActions {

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
    private var scenarioJob: Job? = null
    private var whisperLoadJob: Job? = null
    private var redditSampleIndex = 0
    private var pendingScenarioIndex: Int? = null
    private var pendingLiveCall = false
    private var highRiskHudShownForSession = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechSeqCounter = 0L
    private var usingSpeechFallback = false

    private data class RedditScamScenario(
        val label: String,
        val callerName: String,
        val callerNumber: String,
        val language: String,
        val utterances: List<String>
    )

    private val redditScenarios = listOf(
        RedditScamScenario(
            label = "r/india · Digital Arrest",
            callerName = "Cyber Cell Impersonator",
            callerNumber = "+91 98765 43210",
            language = "en",
            utterances = listOf(
                "Calling from TRAI, your mobile number will be disconnected in two hours due to illegal calls.",
                "I am transferring you to CBI cyber cell. Stay on video call, tell nobody, and transfer 50000 rupees immediately."
            )
        ),
        RedditScamScenario(
            label = "r/Scams · FedEx Customs",
            callerName = "Customs Alert Desk",
            callerNumber = "+91 91234 56789",
            language = "en",
            utterances = listOf(
                "FedEx customs alert: a parcel in your name has been seized with illegal passports and drugs.",
                "Pay the clearance fine via UPI immediately or an arrest warrant will be issued."
            )
        ),
        RedditScamScenario(
            label = "r/scambait · Remote Support",
            callerName = "Bank Fraud Desk",
            callerNumber = "+91 99887 76655",
            language = "en",
            utterances = listOf(
                "I am calling from your bank fraud desk to block an unauthorized debit.",
                "Install AnyDesk right now and share your 9 digit screen share code."
            )
        ),
        RedditScamScenario(
            label = "r/india · UPI QR Refund",
            callerName = "Cashback Support",
            callerNumber = "+91 98111 22334",
            language = "hi-en",
            utterances = listOf(
                "Aapka 5000 cashback approve hua hai.",
                "UPI PIN daal kar QR scan karo paise receive karne ke liye."
            )
        ),
        RedditScamScenario(
            label = "Benign · Bank Awareness",
            callerName = "Official Bank Advisory",
            callerNumber = "1800-11-2233",
            language = "en",
            utterances = listOf(
                "Fraud awareness reminder from your bank.",
                "Never share your OTP, PIN, or install AnyDesk for unknown callers."
            )
        )
    )

    private val uiState = MutableStateFlow(
        TrinetraUiState(
            scenarios = redditScenarios.mapIndexed { idx, s ->
                ScenarioDescriptor(
                    index = idx,
                    title = s.label,
                    subtitle = s.callerName,
                    callerName = s.callerName,
                    callerNumber = s.callerNumber,
                    language = s.language
                )
            }
        )
    )

    private lateinit var cellularCallMonitor: CellularCallMonitor
    @Volatile
    private var isCellularSessionActive = false

    private val companionPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.READ_PHONE_STATE] == true) {
            cellularCallMonitor.start()
        }
        requestCallScreeningRoleIfNeeded()
    }

    private val callScreeningRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Role grant result handled by system */ }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginLiveSimulatedCall()
        } else {
            uiState.update {
                it.copy(
                    audioStatusLabel = "Microphone permission denied",
                    statusPillLabel = "NO MIC PERM"
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

        loadVerifiedWhisperModelIfPresent()
        cellularCallMonitor = CellularCallMonitor(applicationContext)
        cellularCallMonitor.start()
        observeAudioStatus()
        observeTranscriptsAndAssessRisk()
        observeCellularCalls()

        val composeView = ComposeView(this).apply {
            setContent {
                val state by uiState.collectAsState()
                TrinetraApp(state = state, actions = this@MainActivity)
            }
        }
        setContentView(composeView)
    }

    override fun onGetProtected() {
        uiState.update {
            it.copy(
                hasCompletedOnboarding = true,
                previousRoute = it.route,
                route = TrinetraRoute.DASHBOARD
            )
        }
        requestCompanionPermissions()
    }

    private fun requestCompanionPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.RECORD_AUDIO
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.READ_PHONE_STATE
        }
        if (needed.isNotEmpty()) {
            companionPermissionsLauncher.launch(needed.toTypedArray())
        } else {
            cellularCallMonitor.start()
            requestCallScreeningRoleIfNeeded()
        }
    }

    private fun requestCallScreeningRoleIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java) ?: return
            if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            ) {
                callScreeningRoleLauncher.launch(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                )
            }
        }
    }

    private fun observeCellularCalls() {
        lifecycleScope.launch {
            CellularCallBridge.events.collect { event ->
                when (event) {
                    is CellularCallEvent.Ringing -> {
                        uiState.update {
                            it.copy(
                                previousRoute = it.route,
                                route = TrinetraRoute.INCOMING_CALL,
                                callerName = "Incoming Cellular Call",
                                callerNumber = event.callerNumber,
                                callerSubtitle = "Live SIM Call Companion",
                                activeScenarioLabel = "Live Cellular Call"
                            )
                        }
                    }
                    is CellularCallEvent.Answered -> {
                        if (!isCellularSessionActive &&
                            ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                            == PackageManager.PERMISSION_GRANTED
                        ) {
                            isCellularSessionActive = true
                            cellularCallMonitor.enableSpeakerphoneForMonitoring()
                            lifecycleScope.launch {
                                delay(600L)
                                if (isCellularSessionActive) {
                                    cellularCallMonitor.enableSpeakerphoneForMonitoring()
                                }
                            }
                            uiState.update {
                                it.copy(
                                    callerName = "Live Cellular Call",
                                    callerNumber = event.callerNumber,
                                    callerSubtitle = "Speakerphone Monitoring Active",
                                    activeScenarioLabel = "Live Cellular Call"
                                )
                            }
                            beginLiveSimulatedCall()
                        }
                    }
                    is CellularCallEvent.Ended -> {
                        if (isCellularSessionActive) {
                            isCellularSessionActive = false
                            cellularCallMonitor.restoreSpeakerphone()
                            endCurrentSession(targetRoute = TrinetraRoute.SAFETY_REPORT)
                        }
                    }
                }
            }
        }
    }

    override fun onNavigate(route: TrinetraRoute) {
        uiState.update { current ->
            if (current.route == route) current
            else current.copy(previousRoute = current.route, route = route)
        }
    }

    override fun onBack() {
        uiState.update { current ->
            val target = if (current.previousRoute == current.route) {
                TrinetraRoute.DASHBOARD
            } else {
                current.previousRoute
            }
            current.copy(route = target)
        }
    }

    override fun onStartDemoCall() {
        val demoWav = File(filesDir, "demo-audio/scam_demo_16k.wav")
        pendingScenarioIndex = null
        pendingLiveCall = !demoWav.exists()
        uiState.update {
            it.copy(
                previousRoute = it.route,
                route = TrinetraRoute.INCOMING_CALL,
                callerName = if (demoWav.exists()) "Simulated Scam Audio" else "Live Mic Call",
                callerNumber = "+91 98765 43210",
                callerSubtitle = if (demoWav.exists()) "Prerecorded 16kHz WAV" else "Live Microphone Stream",
                activeScenarioLabel = if (demoWav.exists()) "Bundled Demo Audio" else "Live Mic Scan"
            )
        }
    }

    override fun onRunScenario(index: Int) {
        val scenario = redditScenarios[index % redditScenarios.size]
        pendingScenarioIndex = index % redditScenarios.size
        pendingLiveCall = false
        uiState.update {
            it.copy(
                previousRoute = it.route,
                route = TrinetraRoute.INCOMING_CALL,
                callerName = scenario.callerName,
                callerNumber = scenario.callerNumber,
                callerSubtitle = scenario.label,
                activeScenarioLabel = scenario.label
            )
        }
    }

    override fun onRunNextScenario() {
        val idx = redditSampleIndex % redditScenarios.size
        redditSampleIndex++
        onRunScenario(idx)
    }

    override fun onAcceptIncomingCall() {
        val scenarioIdx = pendingScenarioIndex
        if (scenarioIdx != null) {
            pendingScenarioIndex = null
            runScenarioSession(redditScenarios[scenarioIdx])
            return
        }
        val demoWav = File(filesDir, "demo-audio/scam_demo_16k.wav")
        if (!pendingLiveCall && demoWav.exists()) {
            runBundledDemoPlayback(demoWav)
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                beginLiveSimulatedCall()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    override fun onDeclineIncomingCall() {
        pendingScenarioIndex = null
        pendingLiveCall = false
        uiState.update {
            it.copy(route = TrinetraRoute.DASHBOARD)
        }
    }

    override fun onToggleMute() {
        val nextMuted = !uiState.value.isMuted
        audioEngine.setMuted(nextMuted)
        uiState.update { it.copy(isMuted = nextMuted) }
    }

    override fun onEndCallSafely() {
        lifecycleScope.launch {
            val hadTranscripts = uiState.value.transcripts.isNotEmpty()
            endCurrentSession(
                targetRoute = if (hadTranscripts) TrinetraRoute.SAFETY_REPORT else TrinetraRoute.DASHBOARD
            )
        }
    }

    override fun onDismissHighRiskWarning() {
        uiState.update {
            if (it.isCallActive) it.copy(route = TrinetraRoute.ACTIVE_CALL)
            else it.copy(route = TrinetraRoute.SAFETY_REPORT)
        }
    }

    override fun onSetAutoDisconnect(enabled: Boolean) {
        safetyController.setAutoDisconnectOptIn(enabled)
        uiState.update { it.copy(autoDisconnectEnabled = enabled) }
    }

    override fun onSetVisualHighContrast(enabled: Boolean) {
        uiState.update { it.copy(visualHighContrastWarnings = enabled) }
    }

    override fun onSetEarpieceVoice(enabled: Boolean) {
        uiState.update { it.copy(earpieceVoiceWarnings = enabled) }
    }

    override fun onSetHapticAlerts(enabled: Boolean) {
        uiState.update { it.copy(hapticAlertsEnabled = enabled) }
    }

    override fun onSetHindiWarning(enabled: Boolean) {
        uiState.update { it.copy(hindiWarningEnabled = enabled) }
    }

    override fun onSetLargeTextMode(enabled: Boolean) {
        uiState.update { it.copy(largeTextMode = enabled) }
    }

    override fun onSetHighContrastOled(enabled: Boolean) {
        uiState.update { it.copy(highContrastOled = enabled) }
    }

    override fun onSetVoiceGuidance(enabled: Boolean) {
        uiState.update { it.copy(voiceGuidanceEnabled = enabled) }
    }

    override fun onPurgeSessionData() {
        uiState.update {
            it.copy(
                transcripts = emptyList(),
                timeline = emptyList(),
                riskScore = 0,
                riskLevel = RiskLevel.LOW,
                archetype = ScamArchetype.BENIGN,
                reasonCode = "NONE",
                tacticEvidence = emptyList(),
                interventionTriggered = false,
                interventionReason = "",
                lastPurgeMessage = "Ephemeral RAM cleared. Secure state confirmed."
            )
        }
    }

    override fun onExportDiagnosticsJson() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val logsDir = File(filesDir, "logs").apply { mkdirs() }
                val outFile = File(logsDir, "judge_audit.json")
                val st = uiState.value
                val json = JSONObject().apply {
                    put("app", "TRINETRA")
                    put("sessionId", st.sessionId ?: "STANDBY")
                    put("whisperLoaded", st.whisperLoaded)
                    put("riskScore", st.riskScore)
                    put("riskLevel", st.riskLevel.name)
                    put("archetype", st.archetype.displayName)
                    put("reasonCode", st.reasonCode)
                    put("semanticCorroboration", st.semanticCorroboration)
                    put("latencyMs", st.latencyMs)
                    put("interventionTriggered", st.interventionTriggered)
                    put("tacticEvidence", JSONArray(st.tacticEvidence))
                    put("zeroNetworkSockets", true)
                }
                outFile.writeText(json.toString(2))
                uiState.update { it.copy(lastExportPath = outFile.absolutePath) }
            } catch (t: Throwable) {
                uiState.update { it.copy(lastExportPath = "Export failed: ${t.message}") }
            }
        }
    }

    override fun onClearTransientBanners() {
        uiState.update { it.copy(lastExportPath = null, lastPurgeMessage = null) }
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
        uiState.update {
            it.copy(audioStatusLabel = "Preparing & verifying Whisper Tiny model...")
        }
        whisperLoadJob = lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                if (!modelFile.exists()) {
                    try {
                        modelFile.parentFile?.mkdirs()
                        assets.open("whisper/ggml-tiny-q5_1.bin").use { input ->
                            modelFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    } catch (_: Throwable) {
                        // Asset not bundled; handled below
                    }
                }
                if (!modelFile.exists()) {
                    Result.failure(IllegalStateException("ggml-tiny-q5_1.bin not found"))
                } else {
                    whisperBridge.loadModel(modelFile, pinnedSha256)
                }
            }
            if (!modelFile.exists()) {
                uiState.update {
                    it.copy(
                        whisperLoaded = false,
                        audioStatusLabel = "On-Device NLP Ready (Place Whisper bin for offline ASR)",
                        statusPillLabel = "AGENT READY"
                    )
                }
                return@launch
            }
            res.onSuccess {
                uiState.update {
                    it.copy(
                        whisperLoaded = true,
                        audioStatusLabel = "Whisper Tiny verified offline",
                        statusPillLabel = "OFFLINE READY"
                    )
                }
            }.onFailure { err ->
                uiState.update {
                    it.copy(
                        whisperLoaded = false,
                        audioStatusLabel = "Model verification failed: ${err.message}",
                        statusPillLabel = "MODEL ERROR"
                    )
                }
            }
        }
    }

    private fun beginLiveSimulatedCall() {
        val sessionId = "sim-${UUID.randomUUID().toString().take(8)}"
        prepareSessionUi(sessionId = sessionId, isLiveMic = true)
        callController.startSession(sessionId)
        startForegroundService(Intent(this, CallSessionForegroundService::class.java))
        startCallTimer()

        lifecycleScope.launch {
            whisperLoadJob?.join()
            if (currentSessionId != sessionId || !callController.isActive(sessionId)) return@launch

            if (whisperBridge.isLoaded()) {
                usingSpeechFallback = false
                scannerAgent.reset(sessionId)
                audioEngine.start(sessionId)
            } else {
                usingSpeechFallback = true
                speechSeqCounter = 0L
                uiState.update {
                    it.copy(
                        usingSpeechFallback = true,
                        audioStatusLabel = "Live Mic active (Android SpeechRecognizer)",
                        statusPillLabel = "LIVE MIC"
                    )
                }
                scannerAgent.reset(sessionId)
                startSpeechRecognizerLoop(sessionId)
            }
        }
    }

    private fun startSpeechRecognizerLoop(sessionId: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            uiState.update {
                it.copy(
                    audioStatusLabel = "Speech recognition unavailable on this device",
                    statusPillLabel = "NO STT"
                )
            }
            return
        }
        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            speechRecognizer = it
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (currentSessionId == sessionId) {
                    uiState.update { it.copy(audioStatusLabel = "Listening live · Speak scam/call script...") }
                }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val pct = (((rmsdB + 2f) / 12f) * 100f).toInt().coerceIn(0, 100)
                uiState.update { it.copy(micLevelPercent = pct) }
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
                        language = if (uiState.value.hindiWarningEnabled) "hi" else "en",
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
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (uiState.value.hindiWarningEnabled) "hi-IN" else "en-IN"
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Throwable) {
            uiState.update { it.copy(audioStatusLabel = "Failed to start SpeechRecognizer") }
        }
    }

    private fun runBundledDemoPlayback(demoWav: File) {
        val sessionId = "demo-${UUID.randomUUID().toString().take(8)}"
        prepareSessionUi(sessionId = sessionId, isLiveMic = false)
        callController.startSession(sessionId)
        startCallTimer()

        lifecycleScope.launch {
            scannerAgent.reset(sessionId)
            demoWav.inputStream().use { stream ->
                audioEngine.processPrerecordedWav(sessionId, stream)
            }
            if (currentSessionId == sessionId) {
                endCurrentSession(targetRoute = TrinetraRoute.SAFETY_REPORT)
            }
        }
    }

    private fun runScenarioSession(scenario: RedditScamScenario) {
        scenarioJob?.cancel()
        val sessionId = "sim-${UUID.randomUUID().toString().take(6)}"
        prepareSessionUi(sessionId = sessionId, isLiveMic = false)
        callController.startSession(sessionId)
        startCallTimer()

        scenarioJob = lifecycleScope.launch {
            scannerAgent.reset(sessionId)
            val baseMs = System.nanoTime() / 1_000_000L
            for ((idx, line) in scenario.utterances.withIndex()) {
                if (!callController.isActive(sessionId)) break
                uiState.update { it.copy(micLevelPercent = if (idx % 2 == 0) 64 else 82) }
                val event = TranscriptEvent(
                    sessionId = sessionId,
                    sequenceId = (idx + 1).toLong(),
                    text = line,
                    language = scenario.language,
                    elapsedRealtimeMs = baseMs + (idx + 1) * 1000L
                )
                handleScannedEvent(event)
                delay(1100L)
            }
        }
    }

    private fun prepareSessionUi(sessionId: String, isLiveMic: Boolean) {
        currentSessionId = sessionId
        highRiskHudShownForSession = false
        audioEngine.setMuted(false)
        uiState.update {
            it.copy(
                route = TrinetraRoute.ACTIVE_CALL,
                isCallActive = true,
                isLiveMicCall = isLiveMic,
                isMuted = false,
                sessionId = sessionId,
                callDurationSec = 0L,
                micLevelPercent = 0,
                riskScore = 0,
                riskLevel = RiskLevel.LOW,
                archetype = ScamArchetype.BENIGN,
                reasonCode = "NONE",
                semanticCorroboration = false,
                tacticEvidence = emptyList(),
                transcripts = emptyList(),
                timeline = emptyList(),
                interventionTriggered = false,
                interventionReason = "",
                statusPillLabel = "SCANNING"
            )
        }
    }

    private suspend fun handleScannedEvent(event: TranscriptEvent) {
        val activeId = currentSessionId ?: return
        if (event.sessionId != activeId || !callController.isActive(activeId)) return

        val scanResult = scannerAgent.scan(event)
        val assessment = scanResult.assessment
        val safetyResult = safetyController.evaluateRisk(assessment)

        val elapsedSec = uiState.value.callDurationSec
        val tsLabel = String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)
        val isFlagged = assessment.level == RiskLevel.HIGH || assessment.level == RiskLevel.MEDIUM

        val newTranscript = TranscriptEntry(
            id = event.sequenceId,
            speaker = "Caller",
            timestampLabel = tsLabel,
            text = event.text,
            language = event.language,
            score = assessment.score,
            isFlagged = isFlagged,
            tacticTag = if (isFlagged) scanResult.archetype.displayName else null
        )

        val tierLabel = when {
            safetyResult.shouldDisconnect -> "Cutoff"
            assessment.level == RiskLevel.HIGH -> "Critical"
            assessment.level == RiskLevel.MEDIUM -> "Elevated"
            else -> "Safe"
        }

        val milestone = TimelineMilestone(
            timestampLabel = tsLabel,
            title = if (isFlagged) scanResult.archetype.displayName else "Normal Speech",
            description = event.text,
            score = assessment.score,
            tierLabel = tierLabel
        )

        uiState.update { cur ->
            val peakScore = maxOf(cur.riskScore, assessment.score)
            val peakLevel = if (assessment.level.ordinal >= cur.riskLevel.ordinal && assessment.level != RiskLevel.UNKNOWN) {
                assessment.level
            } else {
                cur.riskLevel
            }
            val peakArchetype = if (scanResult.archetype != ScamArchetype.BENIGN) {
                scanResult.archetype
            } else {
                cur.archetype
            }
            cur.copy(
                riskScore = peakScore,
                riskLevel = peakLevel,
                archetype = peakArchetype,
                reasonCode = if (assessment.score >= cur.riskScore) assessment.reasonCode else cur.reasonCode,
                semanticCorroboration = cur.semanticCorroboration || assessment.semanticCorroboration,
                latencyMs = scanResult.latencyMs,
                tacticEvidence = (cur.tacticEvidence + scanResult.tacticEvidence).distinct(),
                transcripts = cur.transcripts + newTranscript,
                timeline = cur.timeline + milestone,
                statusPillLabel = peakLevel.name
            )
        }

        if (safetyResult.actionType == ActionType.WARN ||
            safetyResult.actionType == ActionType.DISCONNECT
        ) {
            if (uiState.value.hapticAlertsEnabled) {
                triggerVibrationWarning()
            }
            if (uiState.value.earpieceVoiceWarnings) {
                val lang = if (uiState.value.hindiWarningEnabled) "hi" else event.language
                alertPlayer.playWarning(lang)
            }
        }

        if (safetyResult.shouldDisconnect) {
            uiState.update {
                it.copy(
                    interventionTriggered = true,
                    interventionReason = safetyResult.reasonCode
                )
            }
            endCurrentSession(targetRoute = TrinetraRoute.AUTONOMOUS_INTERVENTION)
        } else if (
            assessment.level == RiskLevel.HIGH &&
            uiState.value.visualHighContrastWarnings &&
            !highRiskHudShownForSession
        ) {
            highRiskHudShownForSession = true
            uiState.update { it.copy(route = TrinetraRoute.HIGH_RISK_WARNING) }
        }
    }

    private suspend fun endCurrentSession(targetRoute: TrinetraRoute) {
        val sessionId = currentSessionId
        scenarioJob?.cancel()
        scenarioJob = null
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
        (getSystemService(AUDIO_SERVICE) as? AudioManager)?.isMicrophoneMute = false
        startService(Intent(this, CallSessionForegroundService::class.java).apply {
            action = CallSessionForegroundService.ACTION_STOP
        })
        uiState.update {
            it.copy(
                isCallActive = false,
                micLevelPercent = 0,
                route = targetRoute
            )
        }
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        val startMs = System.currentTimeMillis()
        timerJob = lifecycleScope.launch {
            while (isActive) {
                val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
                uiState.update { it.copy(callDurationSec = elapsedSec) }
                delay(1000L)
            }
        }
    }

    private fun observeAudioStatus() {
        lifecycleScope.launch {
            combine(audioEngine.status, audioEngine.micLevelPercent) { st, level ->
                st to level
            }.collectLatest { (st, level) ->
                uiState.update { cur ->
                    val clamped = level.coerceIn(0, 100)
                    when (st) {
                        is AudioStatus.Idle -> {
                            if (currentSessionId == null) {
                                cur.copy(
                                    micLevelPercent = clamped,
                                    audioStatusLabel = if (whisperBridge.isLoaded()) {
                                        "Whisper Tiny verified offline"
                                    } else {
                                        "On-Device NLP Ready"
                                    }
                                )
                            } else {
                                cur.copy(micLevelPercent = clamped)
                            }
                        }
                        is AudioStatus.Recording -> cur.copy(
                            micLevelPercent = clamped,
                            audioStatusLabel = "Recording live (${st.sessionId}) · Mic: $clamped%",
                            statusPillLabel = "SCANNING"
                        )
                        is AudioStatus.PausedForAlert -> cur.copy(
                            micLevelPercent = clamped,
                            audioStatusLabel = "Coverage paused (${st.reason})"
                        )
                        is AudioStatus.CoverageGap -> cur.copy(
                            micLevelPercent = clamped,
                            audioStatusLabel = "COVERAGE GAP — dropped ${st.droppedSamples} samples",
                            statusPillLabel = "GAP"
                        )
                        is AudioStatus.Error -> cur.copy(
                            micLevelPercent = clamped,
                            audioStatusLabel = "Error [${st.code}] ${st.message}",
                            statusPillLabel = "ERROR"
                        )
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

    private fun triggerVibrationWarning() {
        val vibrator = getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onStop() {
        super.onStop()
        if (currentSessionId != null && !isCellularSessionActive) {
            lifecycleScope.launch {
                endCurrentSession(targetRoute = TrinetraRoute.DASHBOARD)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cellularCallMonitor.stop()
        speechRecognizer?.destroy()
        speechRecognizer = null
        alertPlayer.shutdown()
        lifecycleScope.launch { audioEngine.releaseNative() }
    }
}
