package dev.neroxx08.neardrop.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.neroxx08.neardrop.data.AppSettings

// Simple flat surfaces: pure black in dark mode, soft white in light mode.
// The dark background follows the Background slider: AMOLED black at 0,
// soft dark grey at 1. Text, borders and accents flip with AppSettings.isDark.
val Night: Color
    get() = if (AppSettings.isDark) {
        lerp(Color(0xFF000000), Color(0xFF2B2B32), AppSettings.darkBackground)
    } else {
        Color(0xFFF2F2F7)
    }
val Card: Color
    get() = if (AppSettings.isDark) {
        lerp(Color(0xFF0A0A0A), Color(0xFF35353D), AppSettings.darkBackground)
    } else {
        Color(0xFFFFFFFF)
    }
val CardHigh: Color
    get() = if (AppSettings.isDark) {
        lerp(Color(0xFF141414), Color(0xFF3F3F48), AppSettings.darkBackground)
    } else {
        Color(0xFFFFFFFF)
    }
val Starlight: Color get() = if (AppSettings.isDark) Color(0xFFF4F6FA) else Color(0xFF111318)
val StarlightDim: Color get() = if (AppSettings.isDark) Color(0xFF9BA2AE) else Color(0xFF5F6673)
val OutlineSoft: Color get() = if (AppSettings.isDark) Color(0xFF282828) else Color(0xFFDFE1E6)
val Success: Color get() = if (AppSettings.isDark) Color(0xFF8BE0B0) else Color(0xFF15803D)
val Danger: Color get() = if (AppSettings.isDark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
val Ember = Color(0xFFCF8922)
val ShareNight: Color get() = Night
val WarmWhite: Color get() = if (AppSettings.isDark) Color(0xFFFFF7EA) else Color(0xFF15171C)

/** RGB colour from a hue (0..360), saturation (0..1) and value (0..1). */
fun hsvColor(hue: Float, saturation: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val color = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(h, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f)),
        ),
    )
    return if (alpha >= 1f) color else color.copy(alpha = alpha)
}

fun hexColor(color: Color): String =
    String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and color.toArgb())

/** Accent colours derived from one hue, so any color in the spectrum can be picked. */
data class AppTheme(
    val hue: Float,
    val label: String,
    val accent: Color,
    val accent2: Color,
    val accentLight: Color,
    val accent2Light: Color,
    val buttonTint: Color,
    val tabAccent: Color,
    val tabAccentLight: Color,
) {
    companion object {
        const val DEFAULT_HUE = 197f

        fun normalizeHue(hue: Float): Float = hue.coerceIn(0f, 360f)

        fun fromHue(hue: Float): AppTheme {
            val h = normalizeHue(hue)
            val h2 = (h + 8f) % 360f
            val tab = hsvColor(h, 0.72f, 0.95f)
            return AppTheme(
                hue = h,
                label = hexColor(tab),
                accent = hsvColor(h, 0.34f, 1f),
                accent2 = hsvColor(h2, 0.45f, 1f),
                accentLight = hsvColor(h, 0.85f, 0.45f),
                accent2Light = hsvColor(h2, 0.78f, 0.58f),
                buttonTint = hsvColor(h, 0.86f, 0.80f),
                tabAccent = tab,
                tabAccentLight = hsvColor(h, 0.90f, 0.65f),
            )
        }
    }
}

/** Accent colours follow the selected theme and the dark/light mode. */
val HaloGold: Color
    get() = if (AppSettings.isDark) AppSettings.theme.accent else AppSettings.theme.accentLight
val HaloBlue: Color
    get() = if (AppSettings.isDark) AppSettings.theme.accent2 else AppSettings.theme.accent2Light
val TabAccent: Color
    get() = if (AppSettings.isDark) AppSettings.theme.tabAccent else AppSettings.theme.tabAccentLight

private val NearDropTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun NearDropTheme(content: @Composable () -> Unit) {
    val theme = AppSettings.theme
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK),
        )
    }
    val colors = remember(theme) {
        darkColorScheme(
            primary = theme.accent2,
            onPrimary = Color(0xFF04070F),
            primaryContainer = Color(0xFF101827),
            onPrimaryContainer = Color(0xFFF4F6FA),
            secondary = theme.accent,
            onSecondary = Color(0xFF1A1204),
            secondaryContainer = Color(0xFF1F190C),
            onSecondaryContainer = theme.accent,
            tertiary = Color(0xFF8BE0B0),
            background = Color(0xFF000000),
            onBackground = Color(0xFFF4F6FA),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFF4F6FA),
            surfaceVariant = Color(0xFF0A0A0A),
            onSurfaceVariant = Color(0xFF9BA2AE),
            outline = Color(0xFF282828),
            outlineVariant = Color(0xFF1A1A1A),
            surfaceContainer = Color(0xFF080808),
            surfaceContainerHigh = Color(0xFF141414),
            surfaceContainerHighest = Color(0xFF181818),
            surfaceContainerLow = Color(0xFF040404),
            surfaceContainerLowest = Color(0xFF000000),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = NearDropTypography,
        content = content,
    )
}
