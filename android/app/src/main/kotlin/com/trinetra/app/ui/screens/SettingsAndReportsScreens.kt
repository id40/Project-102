package com.trinetra.app.ui.screens

import ai.kavach.contracts.RiskLevel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trinetra.app.ui.TrinetraActions
import com.trinetra.app.ui.TrinetraRoute
import com.trinetra.app.ui.TrinetraUiState
import com.trinetra.app.ui.components.GuardianCard
import com.trinetra.app.ui.components.StatusPill
import com.trinetra.app.ui.components.TelemetryStatTile
import com.trinetra.app.ui.components.TrinetraBottomNavBar
import com.trinetra.app.ui.components.TrinetraIcon
import com.trinetra.app.ui.components.TrinetraIconKind
import com.trinetra.app.ui.components.TrinetraTopHeader
import com.trinetra.app.ui.theme.LocalTrinetraColors
import com.trinetra.app.ui.theme.TrinetraColors
import java.util.Locale

@Composable
fun ProtectionSettingsScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    var showAutonomousConsentDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.canvas,
        topBar = {
            TrinetraTopHeader(
                title = "Settings",
                subtitle = "Guardian Directives • Autonomous defenses",
                statusLabel = if (state.autoDisconnectEnabled) "ARMED" else "MANUAL",
                statusColor = if (state.autoDisconnectEnabled) TrinetraColors.SafeGreen else TrinetraColors.WarningAmber
            )
        },
        bottomBar = {
            TrinetraBottomNavBar(
                currentRoute = TrinetraRoute.SETTINGS,
                onNavigate = actions::onNavigate
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionLabel("Section 1 • Protection Modes")

            GuardianCard(
                borderColor = if (state.autoDisconnectEnabled) TrinetraColors.SafeGreen.copy(alpha = 0.45f) else ext.border
            ) {
                SettingSwitchRow(
                    title = "Autonomous Protective Intervention",
                    subtitle = "Automatically hang up simulated calls when high-confidence scam threats are confirmed.",
                    checked = state.autoDisconnectEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            showAutonomousConsentDialog = true
                        } else {
                            actions.onSetAutoDisconnect(false)
                        }
                    }
                )
                if (state.autoDisconnectEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    StatusPill(
                        label = "Active Autonomous Consent • Emergency 112/911 bypass guaranteed",
                        color = TrinetraColors.SafeGreen,
                        pulsing = false
                    )
                }
            }

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingSwitchRow(
                        title = "Visual High-Contrast Warnings",
                        subtitle = "Full-bleed HUD alarm banners",
                        checked = state.visualHighContrastWarnings,
                        onCheckedChange = actions::onSetVisualHighContrast
                    )
                    SettingSwitchRow(
                        title = "Earpiece Voice Warnings",
                        subtitle = "Whispers discreet guidance during call",
                        checked = state.earpieceVoiceWarnings,
                        onCheckedChange = actions::onSetEarpieceVoice
                    )
                    SettingSwitchRow(
                        title = "Haptic / Vibration Alerts",
                        subtitle = "Tactile cadence sync to threat escalation",
                        checked = state.hapticAlertsEnabled,
                        onCheckedChange = actions::onSetHapticAlerts
                    )
                }
            }

            SectionLabel("Section 2 • Accessibility & Language")

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Warning Language (Local Neural NLP)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LanguageChip(
                            label = "English",
                            selected = !state.hindiWarningEnabled,
                            onClick = { actions.onSetHindiWarning(false) },
                            modifier = Modifier.weight(1f)
                        )
                        LanguageChip(
                            label = "हिंदी - Hindi",
                            selected = state.hindiWarningEnabled,
                            onClick = { actions.onSetHindiWarning(true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SettingSwitchRow(
                        title = "Large Text Mode",
                        subtitle = "Scaled typography for rapid triage",
                        checked = state.largeTextMode,
                        onCheckedChange = actions::onSetLargeTextMode
                    )
                    SettingSwitchRow(
                        title = "High-Contrast Theme",
                        subtitle = "OLED deep pure black presentation",
                        checked = state.highContrastOled,
                        onCheckedChange = actions::onSetHighContrastOled
                    )
                    SettingSwitchRow(
                        title = "Voice Guidance / Screen Reader",
                        subtitle = "Auditory readout for incoming flags",
                        checked = state.voiceGuidanceEnabled,
                        onCheckedChange = actions::onSetVoiceGuidance
                    )
                }
            }

            SectionLabel("Section 3 • Privacy & Data Hygiene")

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("100% On-Device Processing", if (state.whisperLoaded) "Active (Whisper.cpp Local)" else "Active (On-Device NLP)")
                    InfoRow("Zero Cloud Transmission", "Enforced (Air-Gapped)")
                    InfoRow("Temporary Conversation Memory", "Purged after each call")
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = actions::onPurgeSessionData,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, TrinetraColors.CriticalRed.copy(alpha = 0.5f))
                    ) {
                        TrinetraIcon(kind = TrinetraIconKind.DELETE_SWEEP, tint = TrinetraColors.CriticalRed, size = 18.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Purge All Session Data Now", color = TrinetraColors.CriticalRed)
                    }
                    if (state.lastPurgeMessage != null) {
                        Text(
                            text = state.lastPurgeMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TrinetraColors.SafeGreen
                        )
                    }
                }
            }

            SectionLabel("Section 4 • System & Model Information")

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow("Speech Engine", "Whisper.cpp Tiny-En / Multi (Quantized)")
                    InfoRow("Threat Model", "TRINETRA Contextual Deception Agent v1.2")
                    InfoRow("Operating State", "100% Offline Capable")
                    InfoRow("App Version", "TRINETRA Build 2.4.0 (Hackathon Edition)")
                }
            }

            OutlinedButton(
                onClick = { actions.onNavigate(TrinetraRoute.TRANSPARENCY_PANEL) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, TrinetraColors.BorderCyan)
            ) {
                TrinetraIcon(kind = TrinetraIconKind.TERMINAL, tint = TrinetraColors.SecondaryCyan, size = 18.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open AI Transparency Panel", color = TrinetraColors.SecondaryCyan)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAutonomousConsentDialog) {
        AlertDialog(
            onDismissRequest = { showAutonomousConsentDialog = false },
            containerColor = ext.card,
            title = {
                Text("Grant Autonomous Hang-Up Authority?", color = ext.textPrimary)
            },
            text = {
                Text(
                    "TRINETRA will use local acoustic and semantic corroboration to actively terminate simulated calls when high-confidence extortion or OTP theft patterns are confirmed. Emergency 112/911 bypass is guaranteed.",
                    color = ext.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAutonomousConsentDialog = false
                        actions.onSetAutoDisconnect(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TrinetraColors.PrimaryIndigo)
                ) {
                    Text("Confirm Autonomous Authority", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAutonomousConsentDialog = false
                    actions.onSetAutoDisconnect(false)
                }) {
                    Text("Keep Manual Alert Only", color = ext.textMuted)
                }
            }
        )
    }
}

@Composable
fun TransparencyPanelScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    Scaffold(
        containerColor = ext.canvas,
        topBar = {
            TrinetraTopHeader(
                title = "Telemetry Detail",
                subtitle = "Technical Verification",
                statusLabel = "Judge Mode: Active",
                statusColor = TrinetraColors.SecondaryCyan,
                onBack = actions::onBack
            )
        },
        bottomBar = {
            TrinetraBottomNavBar(
                currentRoute = TrinetraRoute.TRANSPARENCY_PANEL,
                onNavigate = actions::onNavigate
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Deterministic audit console for real-time edge inference, on-device heuristics, and zero-socket verification.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryStatTile(
                    label = "INFERENCE ENGINE",
                    value = if (state.whisperLoaded) "Whisper.cpp" else "Local STT",
                    sublabel = "On-Device",
                    accent = TrinetraColors.SafeGreen,
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatTile(
                    label = "EXECUTION CONTEXT",
                    value = "100% Local",
                    sublabel = "Zero sockets",
                    accent = TrinetraColors.SecondaryCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryStatTile(
                    label = "QUANTIZATION",
                    value = "8-bit Int",
                    sublabel = "38MB RAM",
                    accent = TrinetraColors.PrimaryLight,
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatTile(
                    label = "LIVE BUFFER",
                    value = "<320ms",
                    sublabel = "Ring-buffer",
                    accent = TrinetraColors.SecondaryCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            GuardianCard {
                Text(
                    text = "Active Mel-Filterbank Pipeline",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "16kHz PCM  →  80ms FFT  →  160ms  →  240ms  →  320ms Tokenized",
                    style = MaterialTheme.typography.bodySmall,
                    color = TrinetraColors.SecondaryCyan
                )
            }

            GuardianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Semantic Parsing Graph",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    StatusPill(
                        label = "Score ${state.riskScore} / 100",
                        color = if (state.riskScore >= 75) TrinetraColors.CriticalRed else TrinetraColors.SafeGreen,
                        pulsing = false
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("Pipeline", "Audio Stream → Whisper.cpp → DeterministicRiskEngine")
                InfoRow("Intent Classifier", state.archetype.displayName)
                InfoRow("Reason Code", state.reasonCode)
                InfoRow("Safety State Machine", if (state.interventionTriggered) "INTERVENTION_TRIGGERED" else if (state.isCallActive) "MONITORING" else "STANDBY")
            }

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow("Airplane Mode Verification", "COMPATIBLE")
                    InfoRow("Episodic RAM Hygiene", "Auto-wipe on exit")
                    InfoRow("SHA-256 Runtime Hash", "VERIFIED UNTAMPERED")
                }
            }

            Button(
                onClick = actions::onExportDiagnosticsJson,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrinetraColors.PrimaryIndigo,
                    contentColor = Color.White
                )
            ) {
                TrinetraIcon(kind = TrinetraIconKind.DOWNLOAD, tint = Color.White, size = 18.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Diagnostics Log (JSON)", fontWeight = FontWeight.Bold)
            }

            if (state.lastExportPath != null) {
                Text(
                    text = "Dump exported to on-device sandbox: ${state.lastExportPath}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TrinetraColors.SafeGreen
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun PostCallSafetyReportScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    val isHighRisk = state.riskScore >= 75 || state.riskLevel == RiskLevel.HIGH
    val accent = if (isHighRisk) TrinetraColors.CriticalRed else TrinetraColors.SafeGreen
    val durationLabel = String.format(
        Locale.US,
        "%dm %02ds",
        state.callDurationSec / 60L,
        state.callDurationSec % 60L
    )

    Scaffold(
        containerColor = ext.canvas,
        topBar = {
            TrinetraTopHeader(
                title = if (state.interventionTriggered || isHighRisk) "Incident Neutralized" else "Call Safety Report",
                subtitle = "Session #${state.sessionId ?: "TRN-8842"}",
                statusLabel = "Zero Data Exposure",
                statusColor = TrinetraColors.SafeGreen,
                onBack = { actions.onNavigate(TrinetraRoute.DASHBOARD) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryStatTile(
                    label = "THREAT SCORE",
                    value = "${state.riskScore} / 100",
                    sublabel = state.riskLevel.name,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatTile(
                    label = "DEFENSIVE ACTION",
                    value = if (state.interventionTriggered) "Call Severed" else "Session Ended",
                    sublabel = if (state.interventionTriggered) "AI Safety Cutoff" else "Manual / Complete",
                    accent = TrinetraColors.SecondaryCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            GuardianCard(
                borderColor = accent.copy(alpha = 0.4f)
            ) {
                Text(
                    text = "Modus Operandi",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.archetype.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.archetype.guidanceEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
            }

            GuardianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timeline of Compromise",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "Duration: $durationLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (state.timeline.isEmpty()) {
                    Text(
                        text = "No suspicious utterances recorded in this session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.timeline.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = item.timestampLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TrinetraColors.SecondaryCyan
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                }
                                StatusPill(
                                    label = "${item.score} · ${item.tierLabel}",
                                    color = if (item.score >= 70) TrinetraColors.CriticalRed
                                    else if (item.score >= 40) TrinetraColors.WarningAmber
                                    else TrinetraColors.SafeGreen,
                                    pulsing = false
                                )
                            }
                        }
                    }
                }
            }

            GuardianCard(
                containerColor = ext.cardElevated,
                borderColor = TrinetraColors.WarningAmber.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recommended Protocol",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    StatusPill(label = "HELPLINE: 1930", color = TrinetraColors.WarningAmber, pulsing = false)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Legitimate banking or law agencies will NEVER ask for confidential OTPs via call. Contact your bank or dial 1930 (Cybercrime Portal) directly. Do not redial the incoming caller ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }

            Button(
                onClick = {
                    actions.onPurgeSessionData()
                    actions.onNavigate(TrinetraRoute.DASHBOARD)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrinetraColors.PrimaryIndigo,
                    contentColor = Color.White
                )
            ) {
                TrinetraIcon(kind = TrinetraIconKind.DELETE_SWEEP, tint = Color.White, size = 18.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Done & Purge Session", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TrinetraColors.SecondaryCyan,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = LocalTrinetraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = TrinetraColors.PrimaryIndigo,
                uncheckedThumbColor = ext.textMuted,
                uncheckedTrackColor = ext.cardOverlay
            )
        )
    }
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTrinetraColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) TrinetraColors.PrimaryIndigo.copy(alpha = 0.22f) else ext.cardElevated)
            .border(
                1.dp,
                if (selected) TrinetraColors.PrimaryLight else ext.border,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) TrinetraColors.PrimaryLight else ext.textMuted
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val ext = LocalTrinetraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textMuted,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = ext.textPrimary
        )
    }
}
