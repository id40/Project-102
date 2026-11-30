package com.trinetra.app

import com.trinetra.contracts.CallController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Simulated dialer [CallController] for the MVP.
 * Models never call [disconnect] directly; only the independent safety controller
 * invokes it when semantic corroboration + HIGH risk + explicit user opt-in are true.
 */
class SimulatedCallController : CallController {

    private val activeSessions = ConcurrentHashMap.newKeySet<String>()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    fun startSession(sessionId: String) {
        activeSessions.add(sessionId)
        _activeSessionId.value = sessionId
    }

    override fun isActive(sessionId: String): Boolean = activeSessions.contains(sessionId)

    override suspend fun disconnect(sessionId: String) {
        activeSessions.remove(sessionId)
        if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = null
        }
    }
}
