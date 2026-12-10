package si.jan.apphub

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import si.jan.apphub.model.*
import si.jan.apphub.ui.*
import si.jan.apphub.ui.theme.MyHubTheme

@RunWith(AndroidJUnit4::class)
class CatalogScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun serverSummaryCountsAllThreeStates() {
        val apps = (1..40).map { HubApp("a$it", "App $it", "http://nas:${8000 + it}", HostType.TRUENAS) }
        val config = HubConfig(apps = apps).withServers()
        val state = HubUiState(config = config, probeStatuses = mapOf("a1" to ProbeStatus.Online(20), "a2" to ProbeStatus.Offline("HTTP 503")))
        compose.setContent {
            MyHubTheme(ThemePreference.MIDNIGHT_SLATE) {
                ServerList(state, null, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("1 dosegljivo · 1 nedosegljivo · 38 nepreverjeno").assertIsDisplayed()
    }

    @Test fun selectedServerSupportsPortAndPathInTheEditor() {
        val server = HubServer("nas", "Domači TrueNAS", HostType.TRUENAS, "nas")
        var saved: HubApp? = null
        compose.setContent {
            MyHubTheme(ThemePreference.BOTANICAL_LINEN) {
                AppEditorDialog(null, listOf(server), server, {}, { saved = it })
            }
        }
        compose.onNodeWithText("Ime aplikacije").performTextInput("Preizkus")
        compose.onNodeWithText("URL (MagicDNS ali Web)").performTextInput("8042/ui")
        compose.onNodeWithText("Shrani").performClick()
        compose.runOnIdle { check(saved?.url == "http://nas:8042/ui" && saved?.serverId == "nas") }
    }
}
