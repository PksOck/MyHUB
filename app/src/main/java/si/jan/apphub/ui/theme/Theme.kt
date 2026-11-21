package si.jan.apphub.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import si.jan.apphub.R
import si.jan.apphub.model.ThemePreference

val NewsreaderFontFamily = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_medium_italic, FontWeight.Medium, FontStyle.Italic)
)

val DmSansFontFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold)
)

val IbmPlexMonoFontFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium)
)

@Immutable
data class MyHubPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val primaryButtonBg: Color,
    val primaryButtonFg: Color,
    val statusOnline: Color,
    val statusOffline: Color,
    val monogramBg: Color,
    val monogramFg: Color,
    val isDark: Boolean
)

val BotanicalLinenPalette = MyHubPalette(
    background = Color(0xFFF2EDE4),
    surface = Color(0xFFFAF8F3),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0x1C162B24),
    ink = Color(0xFF162B24),
    inkMuted = Color(0xFF58655F),
    accent = Color(0xFF9E7B4F),
    primaryButtonBg = Color(0xFF162B24),
    primaryButtonFg = Color(0xFFFAF8F3),
    statusOnline = Color(0xFF16A34A),
    statusOffline = Color(0xFFDC2626),
    monogramBg = Color(0xFFEBE4D7),
    monogramFg = Color(0xFF162B24),
    isDark = false
)

val MidnightSlatePalette = MyHubPalette(
    background = Color(0xFF0C121C),
    surface = Color(0xFF151F2E),
    surfaceElevated = Color(0xFF1B273A),
    border = Color(0x1AEFF2F7),
    ink = Color(0xFFEEF1F6),
    inkMuted = Color(0xFF8E9CB0),
    accent = Color(0xFFD4976C),
    primaryButtonBg = Color(0xFFD4976C),
    primaryButtonFg = Color(0xFF0C121C),
    statusOnline = Color(0xFF22C55E),
    statusOffline = Color(0xFFEF4444),
    monogramBg = Color(0xFF1B2638),
    monogramFg = Color(0xFFD4976C),
    isDark = true
)

val LocalMyHubPalette = staticCompositionLocalOf { MidnightSlatePalette }

private val MyHubTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun MyHubTheme(
    themePreference: ThemePreference = ThemePreference.AUTO,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.AUTO -> isSystemInDarkTheme()
        ThemePreference.BOTANICAL_LINEN -> false
        ThemePreference.MIDNIGHT_SLATE -> true
    }

    val palette = if (useDark) MidnightSlatePalette else BotanicalLinenPalette

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.primaryButtonBg,
            onPrimary = palette.primaryButtonFg,
            secondary = palette.accent,
            onSecondary = palette.background,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            error = palette.statusOffline
        )
    } else {
        lightColorScheme(
            primary = palette.primaryButtonBg,
            onPrimary = palette.primaryButtonFg,
            secondary = palette.accent,
            onSecondary = palette.surface,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.monogramBg,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            error = palette.statusOffline
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalMyHubPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MyHubTypography,
            content = content
        )
    }
}
