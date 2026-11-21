package si.jan.apphub

import android.app.Activity
import android.os.Bundle
import si.jan.apphub.data.HubRepository
import si.jan.apphub.launcher.AppLauncher
import si.jan.apphub.model.HubApp

/**
 * Zero-UI trampoline activity invoked by pinned and dynamic home-screen shortcuts.
 * Looks up the latest URL from local storage by app ID so editing a URL/port in AppHub
 * immediately updates existing home-screen icons without re-pinning.
 */
class ShortcutLaunchActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appId = intent?.getStringExtra(EXTRA_APP_ID)
        val repo = HubRepository(applicationContext)
        val app = appId?.let { repo.findAppById(it) } ?: run {
            val fallbackUrl = intent?.getStringExtra(EXTRA_FALLBACK_URL).orEmpty()
            if (fallbackUrl.isNotBlank()) {
                HubApp(
                    id = appId ?: "fallback",
                    name = intent?.getStringExtra(EXTRA_FALLBACK_NAME) ?: "App",
                    url = fallbackUrl,
                    colorHex = intent?.getStringExtra(EXTRA_FALLBACK_COLOR) ?: "#38BDF8"
                )
            } else {
                null
            }
        }

        if (app != null) {
            AppLauncher.openApp(this, app)
        }
        finish()
    }

    companion object {
        const val ACTION_LAUNCH_APP = "si.jan.apphub.ACTION_LAUNCH_APP"
        const val EXTRA_APP_ID = "extra_app_id"
        const val EXTRA_FALLBACK_URL = "extra_fallback_url"
        const val EXTRA_FALLBACK_NAME = "extra_fallback_name"
        const val EXTRA_FALLBACK_COLOR = "extra_fallback_color"
    }
}
