package com.trinetra.app.ui.screens

import ai.kavach.contracts.RiskLevel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinetra.app.ui.TrinetraActions
import com.trinetra.app.ui.TrinetraRoute
import com.trinetra.app.ui.TrinetraUiState
import com.trinetra.app.ui.components.AcousticWaveformBar
import com.trinetra.app.ui.components.GuardianCard
import com.trinetra.app.ui.components.StatusPill
import com.trinetra.app.ui.components.TelemetryStatTile
import com.trinetra.app.ui.components.TrinetraIcon
import com.trinetra.app.ui.components.TrinetraIconKind
import com.trinetra.app.ui.components.TrinetraTopHeader
import com.trinetra.app.ui.theme.LocalTrinetraColors
import com.trinetra.app.ui.theme.TrinetraColors
import java.util.Locale

private fun formatDuration(sec: Long): String {
    val m = sec / 60L
    val s = sec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

private fun riskColor(level: RiskLevel, score: Int): Color = when {
    level == RiskLevel.HIGH || score >= 75 -> TrinetraColors.CriticalRed
    level == RiskLevel.MEDIUM || score >= 45 -> TrinetraColors.WarningAmber
    else -> TrinetraColors.SafeGreen
}

@Composable
fun IncomingCallScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C1427), ext.canvas)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Environment Pill
        StatusPill(
            label = "Simulated Call • Test Environment",
            color = TrinetraColors.SecondaryCyan
        )

        // Caller Identity
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(ext.cardElevated)
                    .border(2.dp, TrinetraColors.BorderCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                TrinetraIcon(
                    kind = TrinetraIconKind.PHONE,
                    tint = TrinetraColors.SecondaryCyan,
                    size = 40.dp
                )
            }
            Text(
                text = state.callerName,
                style = MaterialTheme.typography.headlineLarge,
                color = ext.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = state.callerNumber,
                style = MaterialTheme.typography.titleLarge,
                color = TrinetraColors.SecondaryCyan
            )
            StatusPill(
                label = state.callerSubtitle,
                color = TrinetraColors.WarningAmber,
                pulsing = false
            )
            Text(
                text = "Incoming Call...",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted
            )
        }

        // TRINETRA Armed Card
        GuardianCard(
            containerColor = ext.cardElevated,
            borderColor = TrinetraColors.SafeGreen.copy(alpha = 0.35f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRINETRA AI Guardian Ready",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                StatusPill(label = "ARMED", color = TrinetraColors.SafeGreen)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "AI protection is ready to analyse this conversation in real time on-device. Voice spoof & phishing filters engaged.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(label = "Local Neural Core", color = TrinetraColors.PrimaryLight, pulsing = false)
                StatusPill(label = "Acoustic Guard", color = TrinetraColors.SecondaryCyan, pulsing = false)
            }
        }

        // Action Controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = actions::onDeclineIncomingCall,
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrinetraColors.CriticalRed,
                        contentColor = Color.White
                    )
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.PHONE_END, tint = Color.White, size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Decline", style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = actions::onAcceptIncomingCall,
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrinetraColors.SafeGreen,
                        contentColor = Color(0xFF002109)
                    )
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.PHONE, tint = Color(0xFF002109), size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Accept",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = "Tap Accept to begin real-time on-device AI screening",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveCallAnalysisScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    val accent = riskColor(state.riskLevel, state.riskScore)
    var showDiagnosticModal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Call Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = "REC ${formatDuration(state.callDurationSec)}",
                color = TrinetraColors.CriticalRed
            )
            StatusPill(
                label = if (state.isLiveMicCall) "LIVE MIC AI" else "SIMULATED",
                color = TrinetraColors.SecondaryCyan,
                pulsing = false
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Caller + Live Risk Score Hero Card
            GuardianCard(
                containerColor = ext.cardElevated,
                borderColor = accent.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.callerName,
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.textPrimary
                        )
                        Text(
                            text = state.callerNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${state.riskScore}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = " / 100",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textMuted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { (state.riskScore.coerceIn(0, 100) / 100f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = ext.cardOverlay
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = when {
                            state.riskScore >= 75 || state.riskLevel == RiskLevel.HIGH -> "Critical Threat"
                            state.riskScore >= 45 || state.riskLevel == RiskLevel.MEDIUM -> "Elevated Risk"
                            else -> "Safe Monitoring"
                        },
                        color = accent
                    )
                    Text(
                        text = state.archetype.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = TrinetraColors.SecondaryCyan
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Acoustic Ingress • ${if (state.whisperLoaded) "Whisper Local" else "Neural Parse"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                AcousticWaveformBar(levelPercent = state.micLevelPercent, accent = accent)
            }

            // Corroborated Heuristics
            if (state.tacticEvidence.isNotEmpty() || state.reasonCode != "NONE") {
                GuardianCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Corroborated Heuristics",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary
                        )
                        StatusPill(
                            label = if (state.semanticCorroboration) "CORROBORATED" else "RULES ACTIVE",
                            color = if (state.semanticCorroboration) TrinetraColors.CriticalRed else TrinetraColors.WarningAmber,
                            pulsing = false
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chips = if (state.tacticEvidence.isNotEmpty()) {
                            state.tacticEvidence
                        } else {
                            listOf(state.reasonCode)
                        }
                        chips.forEach { cue ->
                            StatusPill(
                                label = cue.replace('_', ' '),
                                color = accent,
                                pulsing = false
                            )
                        }
                    }
                }
            }

            // Live Semantic Intercept (Transcripts)
            GuardianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Semantic Intercept",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "LATENCY: ${state.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrinetraColors.SecondaryCyan
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (state.transcripts.isEmpty()) {
                    Text(
                        text = state.audioStatusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.transcripts.forEach { entry ->
                            val entryColor = if (entry.isFlagged) TrinetraColors.CriticalRed else ext.border
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (entry.isFlagged) TrinetraColors.CriticalRed.copy(alpha = 0.1f)
                                        else ext.cardElevated
                                    )
                                    .border(1.dp, entryColor, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${entry.speaker} · ${entry.language.uppercase()}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (entry.isFlagged) TrinetraColors.CriticalRed else TrinetraColors.SecondaryCyan
                                    )
                                    Text(
                                        text = entry.timestampLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                }
                                Text(
                                    text = "“${entry.text}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textPrimary
                                )
                                if (entry.tacticTag != null) {
                                    Text(
                                        text = entry.tacticTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TrinetraColors.WarningAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TRINETRA System Whisper Guidance
            GuardianCard(
                containerColor = TrinetraColors.PrimaryIndigo.copy(alpha = 0.14f),
                borderColor = TrinetraColors.PrimaryLight.copy(alpha = 0.35f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrinetraIcon(
                        kind = TrinetraIconKind.SHIELD,
                        tint = TrinetraColors.PrimaryLight,
                        size = 18.dp
                    )
                    Text(
                        text = "TRINETRA System Whisper",
                        style = MaterialTheme.typography.titleMedium,
                        color = TrinetraColors.PrimaryLight
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.hindiWarningEnabled) state.archetype.guidanceHi else state.archetype.guidanceEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textPrimary
                )
            }

            if (state.riskScore >= 45 || state.riskLevel != RiskLevel.LOW) {
                OutlinedButton(
                    onClick = { actions.onNavigate(TrinetraRoute.HIGH_RISK_WARNING) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, TrinetraColors.CriticalRed.copy(alpha = 0.6f))
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.WARNING, tint = TrinetraColors.CriticalRed, size = 18.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open High-Risk Warning HUD", color = TrinetraColors.CriticalRed)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Bottom Call Controls
        Surface(
            color = ext.card,
            border = BorderStroke(1.dp, ext.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = actions::onToggleMute,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, ext.border)
                ) {
                    TrinetraIcon(
                        kind = if (state.isMuted) TrinetraIconKind.MIC_OFF else TrinetraIconKind.MIC,
                        tint = if (state.isMuted) TrinetraColors.WarningAmber else ext.textPrimary,
                        size = 18.dp
                    )
                }
                OutlinedButton(
                    onClick = { showDiagnosticModal = true },
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, TrinetraColors.BorderCyan)
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.TERMINAL, tint = TrinetraColors.SecondaryCyan, size = 16.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Heuristics", color = TrinetraColors.SecondaryCyan)
                }
                Button(
                    onClick = actions::onEndCallSafely,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrinetraColors.CriticalRed,
                        contentColor = Color.White
                    )
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.PHONE_END, tint = Color.White, size = 18.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("End Call", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDiagnosticModal) {
        AlertDialog(
            onDismissRequest = { showDiagnosticModal = false },
            containerColor = ext.card,
            title = {
                Text("Neural Diagnostic Breakdown", color = ext.textPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Archetype: ${state.archetype.displayName}", color = ext.textPrimary)
                    Text("Reason Code: ${state.reasonCode}", color = TrinetraColors.SecondaryCyan)
                    Text(
                        "Semantic Corroboration: ${if (state.semanticCorroboration) "Confirmed" else "Rules Only"}",
                        color = ext.textMuted
                    )
                    Text("Inference Latency: ${state.latencyMs} ms", color = ext.textMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiagnosticModal = false
                    actions.onNavigate(TrinetraRoute.TRANSPARENCY_PANEL)
                }) {
                    Text("Full Telemetry", color = TrinetraColors.SecondaryCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiagnosticModal = false }) {
                    Text("Close", color = ext.textMuted)
                }
            }
        )
    }
}

@Composable
fun HighRiskScamWarningScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    var showContinueConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B0A10), ext.canvas)
                )
            )
            .navigationBarsPadding()
    ) {
        TrinetraTopHeader(
            title = "Emergency Alert",
            subtitle = state.activeScenarioLabel ?: "Live Threat Intercept",
            onBack = actions::onDismissHighRiskWarning,
            trailingAction = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.cardElevated,
                    border = BorderStroke(1.dp, TrinetraColors.BorderCyan),
                    modifier = Modifier.clickable {
                        actions.onSetHindiWarning(!state.hindiWarningEnabled)
                    }
                ) {
                    Text(
                        text = if (state.hindiWarningEnabled) "हिंदी | ENG" else "ENG | हिंदी",
                        style = MaterialTheme.typography.labelMedium,
                        color = TrinetraColors.SecondaryCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Critical Threat Banner
            GuardianCard(
                containerColor = TrinetraColors.CriticalRed.copy(alpha = 0.16f),
                borderColor = TrinetraColors.CriticalRed.copy(alpha = 0.65f)
            ) {
                StatusPill(label = "POTENTIAL SCAM DETECTED", color = TrinetraColors.CriticalRed)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Threat Level: ${state.riskLevel.name} (Score ${state.riskScore}/100)",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Do NOT share your OTP, password or transfer money.",
                    style = MaterialTheme.typography.titleLarge,
                    color = TrinetraColors.WarningAmber,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.archetype.guidanceEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textPrimary
                )
            }

            // Hindi Voice Sync Card
            GuardianCard(
                containerColor = ext.cardElevated,
                borderColor = TrinetraColors.WarningAmber.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.TRANSLATE, tint = TrinetraColors.WarningAmber, size = 18.dp)
                    Text(
                        text = "हिंदी चेतावनी (Hindi Voice Sync)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TrinetraColors.WarningAmber
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.archetype.guidanceHi,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.VOLUME_UP, tint = TrinetraColors.SecondaryCyan, size = 16.dp)
                    Text(
                        text = "Audio Safeguard Active • Whispering counter-guidance",
                        style = MaterialTheme.typography.bodySmall,
                        color = TrinetraColors.SecondaryCyan
                    )
                }
            }

            // Detected Threat Indicators
            GuardianCard {
                Text(
                    text = "Detected Threat Indicators",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                val indicators = if (state.tacticEvidence.isNotEmpty()) {
                    state.tacticEvidence
                } else {
                    listOf(state.reasonCode)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    indicators.forEach { cue ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TrinetraIcon(
                                kind = TrinetraIconKind.WARNING,
                                tint = TrinetraColors.CriticalRed,
                                size = 16.dp
                            )
                            Text(
                                text = cue.replace('_', ' '),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textPrimary
                            )
                        }
                    }
                }
            }

            // Primary Safe Disconnect CTA
            Button(
                onClick = actions::onEndCallSafely,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrinetraColors.CriticalRed,
                    contentColor = Color.White
                )
            ) {
                TrinetraIcon(kind = TrinetraIconKind.PHONE_END, tint = Color.White, size = 20.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "End Call Safely",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { showContinueConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ext.border)
            ) {
                Text("Continue Call (Not Recommended)", color = ext.textMuted)
            }
        }
    }

    if (showContinueConfirm) {
        AlertDialog(
            onDismissRequest = { showContinueConfirm = false },
            containerColor = ext.card,
            title = { Text("Are you sure?", color = TrinetraColors.CriticalRed) },
            text = {
                Text(
                    "The caller has active signals matched to ${state.archetype.displayName}.",
                    color = ext.textPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showContinueConfirm = false
                        actions.onEndCallSafely()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TrinetraColors.CriticalRed)
                ) {
                    Text("End Call Now", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showContinueConfirm = false
                    actions.onDismissHighRiskWarning()
                }) {
                    Text("I Accept the Risk", color = TrinetraColors.WarningAmber)
                }
            }
        )
    }
}

@Composable
fun AutonomousInterventionScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1D1A), ext.canvas)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = "SHIELDED", color = TrinetraColors.SafeGreen)
            Text(
                text = "ID #${state.sessionId ?: "TRI-9082"}",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textMuted
            )
        }

        GuardianCard(
            containerColor = TrinetraColors.SafeGreen.copy(alpha = 0.12f),
            borderColor = TrinetraColors.SafeGreen.copy(alpha = 0.4f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrinetraIcon(kind = TrinetraIconKind.SHIELD, tint = TrinetraColors.SafeGreen, size = 28.dp)
                Text(
                    text = "Autonomous Intervention Successful",
                    style = MaterialTheme.typography.titleMedium,
                    color = TrinetraColors.SafeGreen
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Threat Interrupted.",
                style = MaterialTheme.typography.headlineLarge,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "TRINETRA safely terminated the call to protect your bank accounts, OTPs, and confidential identity.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryStatTile(
                label = "REACTION",
                value = "${state.latencyMs}ms",
                sublabel = "Real-time edge",
                accent = TrinetraColors.SecondaryCyan,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatTile(
                label = "ISOLATION",
                value = "100%",
                sublabel = "Zero leak",
                accent = TrinetraColors.SafeGreen,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatTile(
                label = "STATE",
                value = "Secure",
                sublabel = "RAM purged",
                accent = TrinetraColors.PrimaryLight,
                modifier = Modifier.weight(1f)
            )
        }

        GuardianCard {
            Text(
                text = "Incident Telemetry",
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Threat Classification: ${state.archetype.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = TrinetraColors.CriticalRed,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Trigger Vector: ${state.interventionReason.ifEmpty { state.reasonCode }} (Score ${state.riskScore}/100)",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                label = "Pre-authorized Autonomous Kill-Switch • Active",
                color = TrinetraColors.SafeGreen,
                pulsing = false
            )
        }

        GuardianCard(
            containerColor = ext.cardElevated,
            borderColor = TrinetraColors.BorderCyan
        ) {
            Text(
                text = "Zero-Knowledge Defense Guarantee",
                style = MaterialTheme.typography.titleMedium,
                color = TrinetraColors.SecondaryCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Volatile session audio buffer instantly purged from RAM. Zero biometric or voice transcripts recorded or stored.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
        }

        Button(
            onClick = { actions.onNavigate(TrinetraRoute.SAFETY_REPORT) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TrinetraColors.PrimaryIndigo,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "View Safety Forensics Report",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = { actions.onNavigate(TrinetraRoute.DASHBOARD) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ext.border)
        ) {
            Text("Return to Protected Dashboard", color = ext.textPrimary)
        }
    }
}
