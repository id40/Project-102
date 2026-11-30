package ai.trinetra.contracts

import kotlinx.coroutines.flow.Flow

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    UNKNOWN
}

enum class AgentAction {
    CONTINUE,
    WARN,
    REQUEST_DISCONNECT
}

enum class ScamSignal(val weight: Int) {
    OTP_REQUEST(40),
    REMOTE_ACCESS(35),
    MONEY_REQUEST(30),
    THREAT(25),
    IMPERSONATION(15),
    URGENCY(15),
    SECRECY(15)
}

data class TranscriptEvent(
    val sessionId: String,
    val sequenceId: Long,
    val text: String,
    val language: String,
    val elapsedRealtimeMs: Long
)

data class RiskAssessment(
    val sessionId: String,
    val sequenceId: Long,
    val assessedAtMs: Long,
    val score: Int,
    val level: RiskLevel,
    val signals: Set<ScamSignal>,
    val semanticCorroboration: Boolean,
    val reasonCode: String,
    val recommendedAction: AgentAction
) {
    init {
        require(score in 0..100) { "score must be clamped to 0..100, got $score" }
    }
}

interface AudioEngine {
    val transcripts: Flow<TranscriptEvent>
    suspend fun start(sessionId: String)
    suspend fun stop()
}

interface RiskEngine {
    suspend fun assess(event: TranscriptEvent): RiskAssessment
    suspend fun reset(sessionId: String)
}

interface CallController {
    fun isActive(sessionId: String): Boolean
    suspend fun disconnect(sessionId: String)
}
