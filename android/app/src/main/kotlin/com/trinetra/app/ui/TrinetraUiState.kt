package com.trinetra.app.ui

import ai.kavach.contracts.RiskLevel
import ai.kavach.risk.ScamArchetype

enum class TrinetraRoute {
    WELCOME,
    DASHBOARD,
    INCOMING_CALL,
    ACTIVE_CALL,
    HIGH_RISK_WARNING,
    AUTONOMOUS_INTERVENTION,
    SETTINGS,
    TRANSPARENCY_PANEL,
    SAFETY_REPORT
}

data class TranscriptEntry(
    val id: Long,
    val speaker: String,
    val timestampLabel: String,
    val text: String,
    val language: String,
    val score: Int,
    val isFlagged: Boolean,
    val tacticTag: String? = null
)

data class TimelineMilestone(
    val timestampLabel: String,
    val title: String,
    val description: String,
    val score: Int,
    val tierLabel: String
)

data class ScenarioDescriptor(
    val index: Int,
    val title: String,
    val subtitle: String,
    val callerName: String,
    val callerNumber: String,
    val language: String
)

data class TrinetraUiState(
    val route: TrinetraRoute = TrinetraRoute.WELCOME,
    val previousRoute: TrinetraRoute = TrinetraRoute.DASHBOARD,
    val hasCompletedOnboarding: Boolean = false,

    // System & Engine readiness
    val whisperLoaded: Boolean = false,
    val usingSpeechFallback: Boolean = false,
    val audioStatusLabel: String = "Idle · Neural Coprocessor Ready",
    val statusPillLabel: String = "OFFLINE READY",

    // Active / Incoming Call telemetry
    val isCallActive: Boolean = false,
    val isLiveMicCall: Boolean = false,
    val isMuted: Boolean = false,
    val sessionId: String? = null,
    val callerName: String = "Unknown Caller",
    val callerNumber: String = "+91 98765 43210",
    val callerSubtitle: String = "Unverified / Private Number",
    val callDurationSec: Long = 0L,
    val micLevelPercent: Int = 0,

    // Risk & Scanner telemetry
    val riskScore: Int = 0,
    val riskLevel: RiskLevel = RiskLevel.LOW,
    val archetype: ScamArchetype = ScamArchetype.BENIGN,
    val reasonCode: String = "NONE",
    val semanticCorroboration: Boolean = false,
    val latencyMs: Long = 18L,
    val tacticEvidence: List<String> = emptyList(),
    val transcripts: List<TranscriptEntry> = emptyList(),
    val timeline: List<TimelineMilestone> = emptyList(),

    // Intervention & Report state
    val interventionTriggered: Boolean = false,
    val interventionReason: String = "",
    val activeScenarioLabel: String? = null,
    val scenarios: List<ScenarioDescriptor> = emptyList(),

    // Settings
    val autoDisconnectEnabled: Boolean = false,
    val visualHighContrastWarnings: Boolean = true,
    val earpieceVoiceWarnings: Boolean = true,
    val hapticAlertsEnabled: Boolean = true,
    val hindiWarningEnabled: Boolean = false,
    val largeTextMode: Boolean = false,
    val highContrastOled: Boolean = false,
    val voiceGuidanceEnabled: Boolean = true,

    // Diagnostics & Privacy Hygiene feedback
    val lastExportPath: String? = null,
    val lastPurgeMessage: String? = null
)

interface TrinetraActions {
    fun onGetProtected()
    fun onNavigate(route: TrinetraRoute)
    fun onBack()
    fun onStartDemoCall()
    fun onRunScenario(index: Int)
    fun onRunNextScenario()
    fun onAcceptIncomingCall()
    fun onDeclineIncomingCall()
    fun onToggleMute()
    fun onEndCallSafely()
    fun onDismissHighRiskWarning()
    fun onSetAutoDisconnect(enabled: Boolean)
    fun onSetVisualHighContrast(enabled: Boolean)
    fun onSetEarpieceVoice(enabled: Boolean)
    fun onSetHapticAlerts(enabled: Boolean)
    fun onSetHindiWarning(enabled: Boolean)
    fun onSetLargeTextMode(enabled: Boolean)
    fun onSetHighContrastOled(enabled: Boolean)
    fun onSetVoiceGuidance(enabled: Boolean)
    fun onPurgeSessionData()
    fun onExportDiagnosticsJson()
    fun onClearTransientBanners()
}
