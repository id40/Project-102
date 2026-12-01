package com.trinetra.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import com.trinetra.app.ui.screens.ActiveCallAnalysisScreen
import com.trinetra.app.ui.screens.AutonomousInterventionScreen
import com.trinetra.app.ui.screens.HighRiskScamWarningScreen
import com.trinetra.app.ui.screens.IncomingCallScreen
import com.trinetra.app.ui.screens.PostCallSafetyReportScreen
import com.trinetra.app.ui.screens.ProtectionDashboardScreen
import com.trinetra.app.ui.screens.ProtectionSettingsScreen
import com.trinetra.app.ui.screens.TransparencyPanelScreen
import com.trinetra.app.ui.screens.WelcomeOnboardingScreen
import com.trinetra.app.ui.theme.TrinetraTheme

@Composable
fun TrinetraApp(
    state: TrinetraUiState,
    actions: TrinetraActions
) {
    TrinetraTheme(
        highContrastOled = state.highContrastOled,
        largeTextMode = state.largeTextMode
    ) {
        Crossfade(
            targetState = state.route,
            animationSpec = tween(durationMillis = 220),
            label = "trinetraRoute"
        ) { route ->
            when (route) {
                TrinetraRoute.WELCOME -> WelcomeOnboardingScreen(actions = actions)
                TrinetraRoute.DASHBOARD -> ProtectionDashboardScreen(state = state, actions = actions)
                TrinetraRoute.INCOMING_CALL -> IncomingCallScreen(state = state, actions = actions)
                TrinetraRoute.ACTIVE_CALL -> ActiveCallAnalysisScreen(state = state, actions = actions)
                TrinetraRoute.HIGH_RISK_WARNING -> HighRiskScamWarningScreen(state = state, actions = actions)
                TrinetraRoute.AUTONOMOUS_INTERVENTION -> AutonomousInterventionScreen(state = state, actions = actions)
                TrinetraRoute.SETTINGS -> ProtectionSettingsScreen(state = state, actions = actions)
                TrinetraRoute.TRANSPARENCY_PANEL -> TransparencyPanelScreen(state = state, actions = actions)
                TrinetraRoute.SAFETY_REPORT -> PostCallSafetyReportScreen(state = state, actions = actions)
            }
        }
    }
}
