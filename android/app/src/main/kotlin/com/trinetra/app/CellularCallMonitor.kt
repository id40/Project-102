package com.trinetra.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Observes real SIM / cellular call state transitions (RINGING -> OFFHOOK -> IDLE)
 * when READ_PHONE_STATE is granted, and manages speakerphone routing so the
 * offline risk engine can monitor live caller audio on speakerphone.
 */
class CellularCallMonitor(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var registered = false
    private var lastState = TelephonyManager.CALL_STATE_IDLE
    private var previousSpeakerphoneState: Boolean? = null

    private var api31Callback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    fun start() {
        if (registered) return
        val tm = telephonyManager ?: return
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleStateTransition(state, null)
                }
            }
            tm.registerTelephonyCallback(context.mainExecutor, cb)
            api31Callback = cb
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleStateTransition(state, phoneNumber)
                }
            }
            @Suppress("DEPRECATION")
            tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            legacyListener = listener
        }
        registered = true
    }

    fun stop() {
        if (!registered) return
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = api31Callback as? TelephonyCallback
            if (cb != null) {
                tm.unregisterTelephonyCallback(cb)
            }
            api31Callback = null
        } else {
            @Suppress("DEPRECATION")
            val listener = legacyListener
            if (listener != null) {
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_NONE)
            }
            legacyListener = null
        }
        restoreSpeakerphone()
        registered = false
    }

    fun enableSpeakerphoneForMonitoring() {
        val am = audioManager ?: return
        if (previousSpeakerphoneState == null) {
            @Suppress("DEPRECATION")
            previousSpeakerphoneState = am.isSpeakerphoneOn
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val speaker = am.availableCommunicationDevices
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (speaker != null) {
                am.setCommunicationDevice(speaker)
            }
        }
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = true
    }

    fun restoreSpeakerphone() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.clearCommunicationDevice()
        }
        val prev = previousSpeakerphoneState ?: return
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = prev
        previousSpeakerphoneState = null
    }

    private fun handleStateTransition(newState: Int, number: String?) {
        if (newState == lastState) return
        val prev = lastState
        lastState = newState
        when (newState) {
            TelephonyManager.CALL_STATE_RINGING -> {
                CellularCallBridge.emitRinging(number)
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                CellularCallBridge.emitAnswered(number)
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (prev == TelephonyManager.CALL_STATE_RINGING ||
                    prev == TelephonyManager.CALL_STATE_OFFHOOK
                ) {
                    restoreSpeakerphone()
                    CellularCallBridge.emitEnded()
                }
            }
        }
    }
}
