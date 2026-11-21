package si.jan.apphub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import si.jan.apphub.ui.HubScreen
import si.jan.apphub.ui.HubViewModel
import si.jan.apphub.ui.theme.AppHubTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AppHubTheme {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.onResume()
                }
                HubScreen(viewModel = viewModel)
            }
        }
    }
}
