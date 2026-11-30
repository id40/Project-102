package ai.kavach.app

import android.Manifest
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import ai.kavach.app.ui.theme.KavachTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ai.kavach.app.call.CallViewModel
import ai.kavach.app.call.KavachTtsAlert
import ai.kavach.app.ui.SimulatedCallScreen
import ai.kavach.contracts.MockAudioEngine
import ai.kavach.contracts.MockCallController
import ai.kavach.risk.DeterministicRiskEngine
import ai.kavach.risk.NoOpSemanticScorer
import ai.kavach.risk.SemanticScorer
import ai.kavach.risk.TrainedJsonSemanticScorer
import ai.kavach.safety.SafetyController

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Demo Scenarios work offline without mic; Live Mic checks permission before capture.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)

        val viewModel = createCallViewModel(applicationContext)

        setContent {
            KavachTheme {
                SimulatedCallScreen(viewModel = viewModel)
            }
        }
    }

    private fun createCallViewModel(appContext: Context): CallViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(CallViewModel::class.java)) {
                    val monotonicClock = { SystemClock.elapsedRealtime() }
                    val audioEngine = MockAudioEngine(clockMs = monotonicClock)
                    val semanticScorer = loadSemanticScorer(appContext)
                    val riskEngine = DeterministicRiskEngine(
                        semanticScorer = semanticScorer,
                        clockMs = monotonicClock
                    )
                    val callController = MockCallController()
                    val safetyController = SafetyController(
                        callController = callController,
                        clockMs = monotonicClock
                    )
                    val ttsAlert = KavachTtsAlert(appContext)

                    return CallViewModel(
                        audioEngine = audioEngine,
                        riskEngine = riskEngine,
                        callController = callController,
                        safetyController = safetyController,
                        ttsAlert = ttsAlert
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
        return ViewModelProvider(this, factory)[CallViewModel::class.java]
    }

    private fun loadSemanticScorer(context: Context): SemanticScorer {
        return try {
            val manifest = context.assets.open("semantic/manifest.json").bufferedReader().use { it.readText() }
            val model = context.assets.open("semantic/trained_semantic_model.json").bufferedReader().use { it.readText() }
            TrainedJsonSemanticScorer.fromJsonStrings(manifest, model)
        } catch (_: Throwable) {
            NoOpSemanticScorer
        }
    }
}
