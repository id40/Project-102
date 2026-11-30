package ai.trinetra.contracts

import java.util.concurrent.ConcurrentHashMap

/**
 * MockCallController provides thread-safe simulated call session lifecycle management.
 */
class MockCallController : CallController {
    private val activeSessions = ConcurrentHashMap.newKeySet<String>()

    fun startSession(sessionId: String) {
        activeSessions.add(sessionId)
    }

    override fun isActive(sessionId: String): Boolean =
        activeSessions.contains(sessionId)

    override suspend fun disconnect(sessionId: String) {
        activeSessions.remove(sessionId)
    }
}
