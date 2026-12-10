package si.jan.apphub.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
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
import si.jan.apphub.model.httpAddress
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubLogic
import si.jan.apphub.network.CachedAppIcon
import si.jan.apphub.network.PwaIconFetcher

object AppLauncher {

    fun openApp(context: Context, app: HubApp, forceExternalBrowser: Boolean = false) {
        val normalized = HubLogic.normalizeUrl(app.url, app.hostType)
        if (httpAddress(normalized) == null) {
            Toast.makeText(context, "Preveri naslov aplikacije.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse(normalized)
        val useExternal = forceExternalBrowser || app.openExternalBrowser

        if (!useExternal) {
            try {
                val lightParams = CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(Color.parseColor("#FAF8F3"))
                    .build()
                val darkParams = CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(Color.parseColor("#151F2E"))
                    .build()

                val customTabsIntent = CustomTabsIntent.Builder()
                    .setColorScheme(CustomTabsIntent.COLOR_SCHEME_SYSTEM)
                    .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_LIGHT, lightParams)
                    .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_DARK, darkParams)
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
        val cached = PwaIconFetcher(context).loadCachedIcon(app.id, app.url)
        val shortcutInfo = buildShortcutInfo(context, app, cached)
        return ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
    }

    fun syncDynamicShortcuts(context: Context, apps: List<HubApp>) {
        runCatching {
            val fetcher = PwaIconFetcher(context)
            val maxCount = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceAtMost(4)
            val topApps = apps
                .sortedWith(compareByDescending<HubApp> { it.favorite }.thenByDescending { it.environment == AppEnvironment.PROD })
                .take(maxCount)
                .map { app ->
                    buildShortcutInfo(context, app, fetcher.loadCachedIcon(app.id, app.url))
                }
            ShortcutManagerCompat.setDynamicShortcuts(context, topApps)
        }
    }

    private fun buildShortcutInfo(
        context: Context,
        app: HubApp,
        cachedIcon: CachedAppIcon?
    ): ShortcutInfoCompat {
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
        return ShortcutInfoCompat.Builder(context, "myhub_${app.id}")
            .setShortLabel(label.take(24))
            .setLongLabel("${app.name} (${app.hostType.shortLabel})")
            .setIcon(IconCompat.createWithBitmap(renderShortcutBitmap(app, cachedIcon)))
            .setIntent(launchIntent)
            .build()
    }

    private fun renderShortcutBitmap(app: HubApp, cachedIcon: CachedAppIcon?): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val tileRect = RectF(6f, 6f, size - 6f, size - 6f)
        val corner = 44f

        val clipPath = Path().apply {
            addRoundRect(tileRect, corner, corner, Path.Direction.CW)
        }

        if (cachedIcon != null) {
            canvas.save()
            canvas.clipPath(clipPath)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#151F2E")
            }
            canvas.drawRect(tileRect, bgPaint)

            val pad = if (cachedIcon.isMaskable) 0f else 22f
            val destRect = RectF(
                tileRect.left + pad,
                tileRect.top + pad,
                tileRect.right - pad,
                tileRect.bottom - pad
            )
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(cachedIcon.bitmap, null, destRect, imgPaint)
            canvas.restore()
        } else {
            // Refined Midnight Slate + Copper typographic monogram fallback
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B2638")
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(tileRect, corner, corner, bgPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 238, 241, 246)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(tileRect, corner, corner, borderPaint)

            val (first, second) = HubLogic.monogramFor(app.name)
            val monogram = first + second
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4976C")
                textSize = 74f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val bounds = Rect()
            textPaint.getTextBounds(monogram, 0, monogram.length, bounds)
            canvas.drawText(monogram, size / 2f, size / 2f - bounds.exactCenterY(), textPaint)
        }

        // Subtle DEV indicator only for development shortcuts
        if (app.environment == AppEnvironment.DEV) {
            val badgeRect = RectF(size - 78f, size - 48f, size - 14f, size - 14f)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#151F2E")
            }
            val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4976C")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(badgeRect, 12f, 12f, badgeBg)
            canvas.drawRoundRect(badgeRect, 12f, 12f, badgeStroke)

            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4976C")
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("DEV", badgeRect.centerX(), badgeRect.centerY() + 7f, badgeText)
        }

        return bitmap
    }
}
