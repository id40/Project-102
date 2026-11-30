package ai.trinetra.contracts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * MockAudioEngine provides fake transcript events for testing and UI simulation.
 */
class MockAudioEngine(
    private val tickerIntervalMs: Long = 1500L,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val phrases: List<String> = listOf(
        "Share your OTP code",
        "Police verification urgent",
        "Money transfer required now",
        "Call me back in 5 minutes",
        "Your account is suspended",
        "Send money to verify",
        "Don't tell anyone else",
        "I am from the bank",
        "Click this link urgently",
        "Give me remote access"
    ),
    private val languages: List<String> = listOf("hi", "en")
) : AudioEngine {

    private val _transcripts = MutableSharedFlow<TranscriptEvent>(extraBufferCapacity = 16)
    override val transcripts: Flow<TranscriptEvent> = _transcripts.asSharedFlow()

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var emitJob: Job? = null
    private val sequenceCounter = AtomicLong(0L)

    override suspend fun start(sessionId: String) {
        stop()
        sequenceCounter.set(0L)
        emitJob = scope.launch {
            while (isActive) {
                val phrase = phrases.random()
                val event = TranscriptEvent(
                    sessionId = sessionId,
                    sequenceId = sequenceCounter.incrementAndGet(),
                    text = phrase,
                    language = languages.random(),
                    elapsedRealtimeMs = clockMs()
                )
                _transcripts.emit(event)
                delay(tickerIntervalMs)
            }
        }
    }

    override suspend fun stop() {
        emitJob?.cancel()
        emitJob = null
    }
}

/**
 * MockRiskEngine provides deterministic risk assessments based on transcript keywords.
 */
class MockRiskEngine(
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L }
) : RiskEngine {

    private val keywordRules: List<Pair<List<String>, ScamSignal>> = listOf(
        listOf("otp") to ScamSignal.OTP_REQUEST,
        listOf("money", "transfer") to ScamSignal.MONEY_REQUEST,
        listOf("police", "bank") to ScamSignal.IMPERSONATION,
        listOf("threat", "kill", "harm", "suspended") to ScamSignal.THREAT,
        listOf("urgent", "now", "quick", "minutes") to ScamSignal.URGENCY,
        listOf("remote access", "access") to ScamSignal.REMOTE_ACCESS,
        listOf("secret", "don't tell") to ScamSignal.SECRECY
    )

    private val phraseToReasonCode = mapOf(
        "Share your OTP code" to "OTP_EXTRACTIVE_REQUEST",
        "Money transfer required now" to "FINANCIAL_FRAUD_SUSPECTED",
        "Don't tell anyone else" to "INFORMATION_SECURITY_VIOLATION",
        "Call me back in 5 minutes" to "TIME_PRESSURE_TACTIC"
    )

    override suspend fun assess(event: TranscriptEvent): RiskAssessment {
        val detectedSignals = mutableSetOf<ScamSignal>()
        var rawScore = 0

        keywordRules.forEach { (keywords, signal) ->
            if (keywords.any { k -> event.text.contains(k, ignoreCase = true) }) {
                if (detectedSignals.add(signal)) {
                    rawScore += signal.weight
                }
            }
        }

        val reasonCode = phraseToReasonCode.entries
            .firstOrNull { (phrase, _) -> event.text.equals(phrase, ignoreCase = true) }
            ?.value ?: if (detectedSignals.isNotEmpty()) "SCAM_PATTERN_DETECTED" else "NO_THREAT_DETECTED"

        val semanticCorroboration = detectedSignals.size >= 2
        if (semanticCorroboration) {
            rawScore += 15
        }

        val score = rawScore.coerceIn(0, 100)

        val riskLevel = when {
            score < 30 -> RiskLevel.LOW
            score < 60 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }

        val action = when (riskLevel) {
            RiskLevel.HIGH -> AgentAction.REQUEST_DISCONNECT
            RiskLevel.MEDIUM -> AgentAction.WARN
            RiskLevel.LOW, RiskLevel.UNKNOWN -> AgentAction.CONTINUE
        }

        return RiskAssessment(
            sessionId = event.sessionId,
            sequenceId = event.sequenceId,
            assessedAtMs = clockMs(),
            score = score,
            level = riskLevel,
            signals = detectedSignals,
            semanticCorroboration = semanticCorroboration,
            reasonCode = reasonCode,
            recommendedAction = action
        )
    }

    override suspend fun reset(sessionId: String) {
        // Stateless mock; real risk engine clears session history here
    }
}
