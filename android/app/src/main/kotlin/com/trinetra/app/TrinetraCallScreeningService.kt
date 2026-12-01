package com.trinetra.app

import android.telecom.Call
import android.telecom.CallScreeningService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class CellularCallEvent {
    data class Ringing(val callerNumber: String) : CellularCallEvent()
    data class Answered(val callerNumber: String) : CellularCallEvent()
    data object Ended : CellularCallEvent()
}

/**
 * In-memory, RAM-only event bus bridging Android Telephony / CallScreeningService
 * events to MainActivity without persisting caller numbers to disk.
 */
object CellularCallBridge {
    private val _events = MutableSharedFlow<CellularCallEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<CellularCallEvent> = _events.asSharedFlow()

    @Volatile
    var lastCallerNumber: String = "Unknown Caller"
        private set

    fun emitRinging(number: String?) {
        val clean = number?.takeIf { it.isNotBlank() } ?: "Unknown Caller"
        lastCallerNumber = clean
        _events.tryEmit(CellularCallEvent.Ringing(clean))
    }

    fun emitAnswered(number: String? = null) {
        val clean = number?.takeIf { it.isNotBlank() } ?: lastCallerNumber
        lastCallerNumber = clean
        _events.tryEmit(CellularCallEvent.Answered(clean))
    }

    fun emitEnded() {
        _events.tryEmit(CellularCallEvent.Ended)
    }
}

/**
 * Receives incoming cellular call metadata when TRINETRA holds ROLE_CALL_SCREENING.
 * Never blocks calls silently; forwards caller number to the RAM-only bridge.
 */
class TrinetraCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart
        CellularCallBridge.emitRinging(number)
        respondToCall(callDetails, CallResponse.Builder().build())
    }
}
