package si.jan.apphub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import si.jan.apphub.ui.HubScreen
import si.jan.apphub.ui.HubViewModel
import si.jan.apphub.ui.theme.MyHubTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            MyHubTheme(themePreference = uiState.themePreference) {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.onResume()
                }
                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onPause() }
                HubScreen(viewModel = viewModel)
            }
        }
    }
}
