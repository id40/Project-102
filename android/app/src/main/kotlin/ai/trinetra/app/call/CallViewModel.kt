package ai.trinetra.app.call

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.trinetra.contracts.AudioEngine
import ai.trinetra.contracts.CallController
import ai.trinetra.contracts.MockCallController
import ai.trinetra.contracts.RiskAssessment
import ai.trinetra.contracts.RiskEngine
import ai.trinetra.contracts.RiskLevel
import ai.trinetra.safety.ActionType
import ai.trinetra.safety.SafetyController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

enum class SimulationMode {
    DEMO_SCENARIO,
    LIVE_MIC_SIMULATION
}

sealed class CallUiState {
    data object Idle : CallUiState()
    data class Ringing(val sessionId: String, val mode: SimulationMode) : CallUiState()
    data class Monitoring(
        val sessionId: String,
        val elapsedRealtimeMs: Long,
        val protectionUnavailable: Boolean = false
    ) : CallUiState()
    data class Warning(
        val sessionId: String,
        val assessment: RiskAssessment,
        val protectionUnavailable: Boolean = false
    ) : CallUiState()
    data class Ended(
        val sessionId: String,
        val reason: String,
        val protectionUnavailable: Boolean = false
    ) : CallUiState()
}

/**
 * Offline Hindi/English Text-to-Speech alert helper.
 */
class TrinetraTtsAlert(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speakWarning(language: String) {
        val engine = tts ?: return
        if (!ready) return
        val isHindi = language.equals("hi", ignoreCase = true)
        engine.language = if (isHindi) Locale("hi", "IN") else Locale.ENGLISH
        val message = if (isHindi) {
            "सावधान! यह कॉल संदिग्ध हो सकती है। कृपया ओटीपी या पैसे साझा न करें।"
        } else {
            "Warning! Potential scam call detected. Do not share OTP or transfer money."
        }
        engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "trinetra_warn_${System.nanoTime()}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}

class CallViewModel(
    private val audioEngine: AudioEngine,
    private val riskEngine: RiskEngine,
    private val callController: CallController,
    private val safetyController: SafetyController,
    private val ttsAlert: TrinetraTtsAlert? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<CallUiState>(CallUiState.Idle)
    val uiState: StateFlow<CallUiState> = _uiState.asStateFlow()

    val autoDisconnectOptIn: StateFlow<Boolean> = safetyController.autoDisconnectOptIn

    private var sessionJob: Job? = null
    private var activeSessionId: String? = null

    fun setAutoDisconnectOptIn(enabled: Boolean) {
        safetyController.setAutoDisconnectOptIn(enabled)
    }

    fun startCall(mode: SimulationMode) {
        if (sessionJob?.isActive == true) return

        val sessionId = "sim-${UUID.randomUUID().toString().take(8)}"
        activeSessionId = sessionId

        sessionJob = viewModelScope.launch {
            _uiState.value = CallUiState.Ringing(sessionId = sessionId, mode = mode)
            delay(800L)

            try {
                if (callController is MockCallController) {
                    callController.startSession(sessionId)
                }
                riskEngine.reset(sessionId)
                audioEngine.start(sessionId)

                _uiState.value = CallUiState.Monitoring(
                    sessionId = sessionId,
                    elapsedRealtimeMs = 0L
                )

                audioEngine.transcripts.collect { event ->
                    if (event.sessionId != sessionId) return@collect

                    val assessment = try {
                        riskEngine.assess(event)
                    } catch (_: Exception) {
                        _uiState.value = CallUiState.Monitoring(
                            sessionId = sessionId,
                            elapsedRealtimeMs = event.elapsedRealtimeMs,
                            protectionUnavailable = true
                        )
                        return@collect
                    }

                    if (assessment.level == RiskLevel.UNKNOWN) {
                        _uiState.value = CallUiState.Monitoring(
                            sessionId = sessionId,
                            elapsedRealtimeMs = event.elapsedRealtimeMs,
                            protectionUnavailable = true
                        )
                        return@collect
                    }

                    val decision = safetyController.evaluateRisk(assessment)
                    when (decision.actionType) {
                        ActionType.DISCONNECT -> {
                            stopEnginesIdempotently(sessionId)
                            _uiState.value = CallUiState.Ended(
                                sessionId = sessionId,
                                reason = decision.reasonCode
                            )
                            sessionJob?.cancel()
                        }
                        ActionType.WARN -> {
                            ttsAlert?.speakWarning(event.language)
                            _uiState.value = CallUiState.Warning(
                                sessionId = sessionId,
                                assessment = assessment
                            )
                        }
                        ActionType.CONTINUE -> {
                            if (_uiState.value !is CallUiState.Warning) {
                                _uiState.value = CallUiState.Monitoring(
                                    sessionId = sessionId,
                                    elapsedRealtimeMs = event.elapsedRealtimeMs
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                stopEnginesIdempotently(sessionId)
                _uiState.value = CallUiState.Ended(
                    sessionId = sessionId,
                    reason = "PROTECTION_UNAVAILABLE",
                    protectionUnavailable = true
                )
            }
        }
    }

    fun endCall() {
        val sessionId = activeSessionId
        sessionJob?.cancel()
        sessionJob = null

        viewModelScope.launch {
            if (sessionId != null) {
                stopEnginesIdempotently(sessionId)
                _uiState.value = CallUiState.Ended(
                    sessionId = sessionId,
                    reason = "MANUAL_END"
                )
            } else {
                _uiState.value = CallUiState.Idle
            }
        }
    }

    fun resetToIdle() {
        val sessionId = activeSessionId
        sessionJob?.cancel()
        sessionJob = null
        activeSessionId = null
        if (sessionId != null) {
            safetyController.resetSession(sessionId)
        }
        _uiState.value = CallUiState.Idle
    }

    private suspend fun stopEnginesIdempotently(sessionId: String) {
        runCatching { audioEngine.stop() }
        runCatching {
            if (callController.isActive(sessionId)) {
                callController.disconnect(sessionId)
            }
        }
        runCatching { riskEngine.reset(sessionId) }
        safetyController.resetSession(sessionId)
    }

    override fun onCleared() {
        super.onCleared()
        sessionJob?.cancel()
        ttsAlert?.shutdown()
    }
}
