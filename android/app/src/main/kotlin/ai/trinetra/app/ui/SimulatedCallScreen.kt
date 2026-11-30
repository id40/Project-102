package ai.trinetra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ai.trinetra.app.call.CallUiState
import ai.trinetra.app.call.CallViewModel
import ai.trinetra.app.call.SimulationMode

@Composable
fun SimulatedCallScreen(
    viewModel: CallViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val autoDisconnectOptIn by viewModel.autoDisconnectOptIn.collectAsState()
    var selectedMode by remember { mutableStateOf(SimulationMode.DEMO_SCENARIO) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Trinetra Ai",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        ModeSelectorRow(
            selectedMode = selectedMode,
            enabled = uiState is CallUiState.Idle,
            onModeSelected = { selectedMode = it }
        )

        AutoDisconnectOptInCard(
            checked = autoDisconnectOptIn,
            onCheckedChange = viewModel::setAutoDisconnectOptIn
        )

        when (val state = uiState) {
            is CallUiState.Idle -> IdleContent(
                selectedMode = selectedMode,
                onStartCall = { viewModel.startCall(selectedMode) }
            )
            is CallUiState.Ringing -> RingingContent(
                mode = state.mode,
                onEndCall = viewModel::endCall
            )
            is CallUiState.Monitoring -> MonitoringContent(
                state = state,
                onEndCall = viewModel::endCall
            )
            is CallUiState.Warning -> WarningContent(
                state = state,
                onEndCall = viewModel::endCall
            )
            is CallUiState.Ended -> EndedContent(
                state = state,
                onReset = viewModel::resetToIdle
            )
        }
    }
}

@Composable
private fun ModeSelectorRow(
    selectedMode: SimulationMode,
    enabled: Boolean,
    onModeSelected: (SimulationMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        FilterChip(
            selected = selectedMode == SimulationMode.DEMO_SCENARIO,
            onClick = { if (enabled) onModeSelected(SimulationMode.DEMO_SCENARIO) },
            enabled = enabled,
            label = { Text("Demo Scenarios") },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        )
        FilterChip(
            selected = selectedMode == SimulationMode.LIVE_MIC_SIMULATION,
            onClick = { if (enabled) onModeSelected(SimulationMode.LIVE_MIC_SIMULATION) },
            enabled = enabled,
            label = { Text("Live Mic Simulation") },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        )
    }
}

@Composable
private fun AutoDisconnectOptInCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Allow Trinetra Ai to auto-end high-risk scam calls",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (checked) "Auto-disconnect: ON (corroborated high risk only)" else "Auto-disconnect: OFF (warn only)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics {
                    contentDescription = "Allow Trinetra Ai to auto-end high-risk scam calls"
                }
            )
        }
    }
}

@Composable
private fun IdleContent(
    selectedMode: SimulationMode,
    onStartCall: () -> Unit
) {
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Trinetra Ai Ready", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (selectedMode == SimulationMode.DEMO_SCENARIO) {
                    "Offline demo mode active. No microphone or network required."
                } else {
                    "Live microphone simulation mode. Foreground mic consent required."
                },
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onStartCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Text("Start Simulated Call", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun RingingContent(
    mode: SimulationMode,
    onEndCall: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Incoming Simulated Call", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Mode: ${mode.name}", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onEndCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Text("Decline / End Call", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun MonitoringContent(
    state: CallUiState.Monitoring,
    onEndCall: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Call in Progress", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(8.dp))
            if (state.protectionUnavailable) {
                Text(
                    text = "UNKNOWN: Protection Unavailable",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    text = "Monitoring Session (${state.sessionId})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onEndCall,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Text("End Call", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WarningContent(
    state: CallUiState.Warning,
    onEndCall: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "POTENTIAL SCAM DETECTED",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Surface(
                    color = MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${state.assessment.score}/100",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.assessment.signals.forEach { signal ->
                    AssistChip(
                        onClick = {},
                        label = { Text("[${signal.name}]") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onEndCall,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Text("End Call Immediately", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun EndedContent(
    state: CallUiState.Ended,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Session Ended", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (state.protectionUnavailable) {
                    "Protection Unavailable (${state.reason})"
                } else {
                    "Reason: ${state.reason}"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Text("Reset & Return Home", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
