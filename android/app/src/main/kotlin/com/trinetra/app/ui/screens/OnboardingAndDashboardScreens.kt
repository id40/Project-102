package com.trinetra.app.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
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
import com.trinetra.app.ui.components.GuardianCard
import com.trinetra.app.ui.components.StatusPill
import com.trinetra.app.ui.components.TelemetryStatTile
import com.trinetra.app.ui.components.TrinetraBottomNavBar
import com.trinetra.app.ui.components.TrinetraIcon
import com.trinetra.app.ui.components.TrinetraIconKind
import com.trinetra.app.ui.components.TrinetraTopHeader
import com.trinetra.app.ui.theme.LocalTrinetraColors
import com.trinetra.app.ui.theme.TrinetraColors

@Composable
fun WelcomeOnboardingScreen(
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(TrinetraColors.PrimaryIndigo, TrinetraColors.SecondaryCyan)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    TrinetraIcon(kind = TrinetraIconKind.SHIELD, tint = Color.White, size = 22.dp)
                }
                Column {
                    Text(
                        text = "TRINETRA",
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Autonomous Core",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                }
            }
            StatusPill(label = "Active Guard", color = TrinetraColors.SafeGreen)
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Hero Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            TrinetraColors.PrimaryIndigo.copy(alpha = 0.22f),
                            ext.card
                        )
                    )
                )
                .border(1.dp, TrinetraColors.BorderCyan, RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusPill(
                label = "ZERO CLOUD LEAK",
                color = TrinetraColors.SecondaryCyan,
                pulsing = false
            )
            Text(
                text = "Your Personal\nAI Guardian",
                style = MaterialTheme.typography.displayLarge,
                color = ext.textPrimary
            )
            Text(
                text = "Intelligent protection against scams, fraud and manipulation. Privately. Automatically. On your device.",
                style = MaterialTheme.typography.bodyLarge,
                color = ext.textMuted
            )
        }

        // 3 Core Guarantees
        OnboardingFeatureCard(
            icon = TrinetraIconKind.LOCK,
            accent = TrinetraColors.SecondaryCyan,
            title = "100% On-Device Processing",
            description = "Zero audio, call records, or personal telemetry ever leaves your hardware enclave."
        )
        OnboardingFeatureCard(
            icon = TrinetraIconKind.WIFI_OFF,
            accent = TrinetraColors.SafeGreen,
            title = "Works Without Internet",
            description = "Fully autonomous local Whisper model and neural scam heuristic engine operate 24/7 offline."
        )
        OnboardingFeatureCard(
            icon = TrinetraIconKind.SHIELD,
            accent = TrinetraColors.PrimaryLight,
            title = "You Remain in Control",
            description = "Autonomous intervention strictly advises and blocks only upon your explicit authorization."
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Primary CTA
        Button(
            onClick = actions::onGetProtected,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(27.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TrinetraColors.PrimaryIndigo,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Get Protected",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            TrinetraIcon(kind = TrinetraIconKind.ARROW_FORWARD, tint = Color.White, size = 18.dp)
        }

        TextButton(
            onClick = { actions.onNavigate(TrinetraRoute.TRANSPARENCY_PANEL) },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            TrinetraIcon(kind = TrinetraIconKind.INFO, tint = TrinetraColors.SecondaryCyan, size = 16.dp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "How TRINETRA Works",
                style = MaterialTheme.typography.labelLarge,
                color = TrinetraColors.SecondaryCyan
            )
        }

        Text(
            text = "Detect Deception • Prevent Harm • Protect Everyone",
            style = MaterialTheme.typography.bodySmall,
            color = ext.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: TrinetraIconKind,
    accent: Color,
    title: String,
    description: String
) {
    val ext = LocalTrinetraColors.current
    GuardianCard {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                TrinetraIcon(kind = icon, tint = accent, size = 20.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectionDashboardScreen(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    val ext = LocalTrinetraColors.current
    var showScenarioSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.canvas,
        topBar = {
            TrinetraTopHeader(
                title = "TRINETRA",
                subtitle = "Guardian • ${state.audioStatusLabel}",
                statusLabel = state.statusPillLabel,
                statusColor = TrinetraColors.SafeGreen
            )
        },
        bottomBar = {
            TrinetraBottomNavBar(
                currentRoute = TrinetraRoute.DASHBOARD,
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Live Monitor Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                TrinetraColors.SafeGreen.copy(alpha = 0.15f),
                                ext.card
                            )
                        )
                    )
                    .border(1.dp, TrinetraColors.SafeGreen.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = "Live Monitor", color = TrinetraColors.SecondaryCyan)
                    StatusPill(label = "Safe & Protected", color = TrinetraColors.SafeGreen)
                }
                Text(
                    text = "You Are Protected",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ext.textPrimary
                )
                Text(
                    text = "Your personal AI guardian is ready and autonomously listening for threats.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )

                // 3 Telemetry Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryStatTile(
                        label = "LATENCY",
                        value = "${state.latencyMs}ms",
                        sublabel = "Ultra Low",
                        accent = TrinetraColors.SecondaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatTile(
                        label = "MODEL",
                        value = if (state.whisperLoaded) "Whisper-T" else "Rules+NLP",
                        sublabel = "Quantized",
                        accent = TrinetraColors.PrimaryLight,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatTile(
                        label = "CLOUD DATA",
                        value = "0.00 KB",
                        sublabel = "Zero Leak",
                        accent = TrinetraColors.SafeGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Primary Actions
            Button(
                onClick = actions::onStartDemoCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrinetraColors.PrimaryIndigo,
                    contentColor = Color.White
                )
            ) {
                TrinetraIcon(kind = TrinetraIconKind.PHONE, tint = Color.White, size = 18.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Start Demo Call",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            GuardianCard(
                containerColor = ext.cardElevated,
                borderColor = TrinetraColors.BorderCyan,
                onClick = { showScenarioSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TrinetraColors.SecondaryCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            TrinetraIcon(
                                kind = TrinetraIconKind.PSYCHOLOGY,
                                tint = TrinetraColors.SecondaryCyan,
                                size = 20.dp
                            )
                        }
                        Column {
                            Text(
                                text = "Try a Scam Scenario Simulator",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.textPrimary
                            )
                            Text(
                                text = "${state.scenarios.size} Real-World Scenarios • Offline Replay",
                                style = MaterialTheme.typography.bodySmall,
                                color = TrinetraColors.SecondaryCyan
                            )
                        }
                    }
                    TrinetraIcon(
                        kind = TrinetraIconKind.CHEVRON_RIGHT,
                        tint = ext.textMuted,
                        size = 20.dp
                    )
                }
            }

            // System Readiness
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "System Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = "4 Modules Verified",
                    style = MaterialTheme.typography.labelMedium,
                    color = TrinetraColors.SafeGreen
                )
            }

            GuardianCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ReadinessRow(
                        icon = TrinetraIconKind.TERMINAL,
                        title = "Offline AI Engine",
                        subtitle = "Neural Coprocessor Active",
                        badge = "Ready",
                        badgeColor = TrinetraColors.SafeGreen
                    )
                    ReadinessRow(
                        icon = TrinetraIconKind.MIC,
                        title = "Speech Recognition",
                        subtitle = if (state.whisperLoaded) "Whisper.cpp Local Enclave" else "Local Vector Transcriber",
                        badge = if (state.whisperLoaded) "Whisper Local" else "Live STT",
                        badgeColor = TrinetraColors.SecondaryCyan
                    )
                    ReadinessRow(
                        icon = TrinetraIconKind.LOCK,
                        title = "Privacy Protection",
                        subtitle = "Hardware-isolated enclave",
                        badge = "Zero Cloud",
                        badgeColor = TrinetraColors.SafeGreen
                    )
                    ReadinessRow(
                        icon = TrinetraIconKind.BOLT,
                        title = "Automatic Intervention",
                        subtitle = "Call drop on fraud score ≥ 85",
                        badge = if (state.autoDisconnectEnabled) "Armed" else "Manual Only",
                        badgeColor = if (state.autoDisconnectEnabled) TrinetraColors.PrimaryLight else TrinetraColors.WarningAmber,
                        onClick = { actions.onNavigate(TrinetraRoute.SETTINGS) }
                    )
                }
            }

            // Privacy Footer
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TrinetraColors.SafeGreen.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, TrinetraColors.SafeGreen.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrinetraIcon(
                        kind = TrinetraIconKind.SHIELD,
                        tint = TrinetraColors.SafeGreen,
                        size = 18.dp
                    )
                    Text(
                        text = "TRINETRA operates 100% offline. No audio or transcripts are ever stored, monetized, or uploaded to any remote server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showScenarioSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScenarioSheet = false },
            containerColor = ext.card,
            contentColor = ext.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Scam Scenario Simulator",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = "Select an offline simulated call script to test TRINETRA's real-time detection and safety controller.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
                state.scenarios.forEach { scenario ->
                    GuardianCard(
                        containerColor = ext.cardElevated,
                        onClick = {
                            showScenarioSheet = false
                            actions.onRunScenario(scenario.index)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scenario.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = "${scenario.subtitle} • ${scenario.callerNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                            StatusPill(
                                label = scenario.language.uppercase(),
                                color = TrinetraColors.SecondaryCyan,
                                pulsing = false
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        showScenarioSheet = false
                        actions.onRunNextScenario()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, TrinetraColors.BorderCyan)
                ) {
                    Text("Quick-Run Next Scenario", color = TrinetraColors.SecondaryCyan)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ReadinessRow(
    icon: TrinetraIconKind,
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalTrinetraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ext.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                TrinetraIcon(kind = icon, tint = TrinetraColors.SecondaryCyan, size = 18.dp)
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }
        }
        StatusPill(label = badge, color = badgeColor, pulsing = false)
    }
}
