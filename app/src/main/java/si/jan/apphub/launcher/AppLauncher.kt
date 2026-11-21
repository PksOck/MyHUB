package si.jan.apphub.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import si.jan.apphub.ShortcutLaunchActivity
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubLogic

object AppLauncher {

    fun openApp(context: Context, app: HubApp, forceExternalBrowser: Boolean = false) {
        val normalized = HubLogic.normalizeUrl(app.url, app.hostType)
        if (normalized.isBlank()) {
            Toast.makeText(context, "URL ni nastavljen.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse(normalized)
        val useExternal = forceExternalBrowser || app.openExternalBrowser

        if (!useExternal) {
            try {
                val toolbarColor = parseColorSafe(app.colorHex, Color.parseColor("#0F172A"))
                val colorSchemeParams = CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(toolbarColor)
                    .build()

                val customTabsIntent = CustomTabsIntent.Builder()
                    .setDefaultColorSchemeParams(colorSchemeParams)
                    .setColorScheme(CustomTabsIntent.COLOR_SCHEME_SYSTEM)
                    .setUrlBarHidingEnabled(true)
                    .setShowTitle(true)
                    .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                    .build()

                if (context !is android.app.Activity) {
                    customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                customTabsIntent.launchUrl(context, uri)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to default browser below
            } catch (_: Exception) {
                // Fall back to default browser below
            }
        }

        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "Ni mogoče odpreti: $normalized", Toast.LENGTH_SHORT).show()
        }
    }

    fun pinShortcutToHomeScreen(context: Context, app: HubApp): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val shortcutInfo = buildShortcutInfo(context, app)
        return ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
    }

    fun syncDynamicShortcuts(context: Context, apps: List<HubApp>) {
        runCatching {
            val maxCount = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceAtMost(4)
            val topApps = apps
                .sortedByDescending { it.favorite }
                .take(maxCount)
                .map { buildShortcutInfo(context, it) }
            ShortcutManagerCompat.setDynamicShortcuts(context, topApps)
        }
    }

    private fun buildShortcutInfo(context: Context, app: HubApp): ShortcutInfoCompat {
        val label = when (app.environment) {
            AppEnvironment.DEV -> "${app.name} DEV"
            AppEnvironment.PROD, AppEnvironment.NONE -> app.name
        }
        val launchIntent = Intent(context, ShortcutLaunchActivity::class.java).apply {
            action = ShortcutLaunchActivity.ACTION_LAUNCH_APP
            putExtra(ShortcutLaunchActivity.EXTRA_APP_ID, app.id)
            putExtra(ShortcutLaunchActivity.EXTRA_FALLBACK_URL, app.url)
            putExtra(ShortcutLaunchActivity.EXTRA_FALLBACK_NAME, app.name)
            putExtra(ShortcutLaunchActivity.EXTRA_FALLBACK_COLOR, app.colorHex)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return ShortcutInfoCompat.Builder(context, "apphub_${app.id}")
            .setShortLabel(label.take(24))
            .setLongLabel("${app.name} (${app.hostType.shortLabel})")
            .setIcon(IconCompat.createWithBitmap(renderShortcutBitmap(app)))
            .setIntent(launchIntent)
            .build()
    }

    private fun renderShortcutBitmap(app: HubApp): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = parseColorSafe(app.colorHex, Color.parseColor("#38BDF8"))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 42f, 42f, bgPaint)

        // Subtle dark scrim for crisp contrast
        val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 0, 0, 0)
        }
        canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 42f, 42f, overlayPaint)

        val initials = app.name
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "A" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (initials.length == 1) 82f else 66f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textBounds = android.graphics.Rect()
        textPaint.getTextBounds(initials, 0, initials.length, textBounds)
        val textY = size / 2f - textBounds.exactCenterY()
        canvas.drawText(initials, size / 2f, textY, textPaint)

        // Small environment corner pill for DEV / PROD
        if (app.environment != AppEnvironment.NONE) {
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (app.environment == AppEnvironment.PROD) {
                    Color.parseColor("#059669")
                } else {
                    Color.parseColor("#D97706")
                }
            }
            val badgeRect = RectF(size - 84f, size - 54f, size - 14f, size - 16f)
            canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBg)

            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(app.environment.label, badgeRect.centerX(), badgeRect.centerY() + 8f, badgeText)
        }

        return bitmap
    }

    fun parseColorSafe(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }
}
