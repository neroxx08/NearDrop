package dev.neroxx08.neardrop.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.neroxx08.neardrop.data.AppSettings

// Material 3 Expressive roles. Dark surfaces follow the AMOLED switch
// (pure black at 0, soft charcoal at higher values); light mode uses clean
// tonal surfaces. Both support a high-contrast variant.
val Night: Color
    get() = if (AppSettings.isDark) {
        if (AppSettings.darkBackground <= 0.01f) Color.Black
        else lerp(Color(0xFF08090C), Color(0xFF22242B), AppSettings.darkBackground)
    } else {
        Color(0xFFF2F2F7)
    }
val Card: Color
    get() = if (AppSettings.isDark) {
        lerp(Color(0xFF0E1015), Color(0xFF2A2D35), AppSettings.darkBackground)
    } else {
        Color(0xFFFFFFFF)
    }
val CardHigh: Color
    get() = if (AppSettings.isDark) {
        lerp(Color(0xFF151820), Color(0xFF333742), AppSettings.darkBackground)
    } else {
        Color(0xFFFFFFFF)
    }
val Starlight: Color get() = if (AppSettings.isDark) Color(0xFFF4F6FA) else Color(0xFF111318)
val StarlightDim: Color get() = if (AppSettings.isDark) Color(0xFFA8AFBD) else Color(0xFF5F6673)
val OutlineSoft: Color get() = if (AppSettings.isDark) Color(0xFF2C303A) else Color(0xFFDFE1E6)
val Success: Color get() = if (AppSettings.isDark) Color(0xFF8BE0B0) else Color(0xFF15803D)
val Danger: Color get() = if (AppSettings.isDark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
val Ember = Color(0xFFCF8922)
val ShareNight: Color get() = Night
val WarmWhite: Color get() = if (AppSettings.isDark) Color(0xFFF7F8FC) else Color(0xFF15171C)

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

/** Material 3 Expressive shape scale: larger roundings and decorative shapes. */
private fun scaledShape(base: Float, factor: Float): RoundedCornerShape =
    RoundedCornerShape((base * factor).coerceIn(2f, 72f).dp)

val NearDropShapes: Shapes
    get() {
        val f = AppSettings.cornerFactor
        return Shapes(
            extraSmall = scaledShape(8f, f),
            small = scaledShape(12f, f),
            medium = scaledShape(16f, f),
            large = scaledShape(20f, f),
            largeIncreased = scaledShape(24f, f),
            extraLarge = scaledShape(28f, f),
            extraLargeIncreased = scaledShape(32f, f),
            extraExtraLarge = scaledShape(48f, f),
        )
    }

/** Material 3 tonal dark scheme built from the chosen accent hue. */
private fun expressiveDarkScheme(hue: Float, background: Float, highContrast: Boolean): ColorScheme {
    val level = background.coerceIn(0f, 1f)
    val amoled = level <= 0.01f
    val bg = if (amoled) Color.Black else lerp(Color(0xFF08090C), Color(0xFF22242B), level)
    // In AMOLED mode the background is true black, but cards keep a dark
    // charcoal base so they stay visible against it.
    val surfaceBase = if (amoled) lerp(Color(0xFF08090C), Color(0xFF22242B), 0.6f) else bg
    fun step(fraction: Float): Color = lerp(surfaceBase, Color.White, fraction)
    return darkColorScheme(
        primary = hsvColor(hue, 0.50f, 1f),
        onPrimary = hsvColor(hue, 0.72f, if (highContrast) 0.10f else 0.17f),
        primaryContainer = hsvColor(hue, 0.68f, if (highContrast) 0.46f else 0.40f),
        onPrimaryContainer = hsvColor(hue, 0.24f, 1f),
        inversePrimary = hsvColor(hue, 0.70f, 0.42f),
        secondary = hsvColor(hue + 52f, 0.32f, 0.96f),
        onSecondary = hsvColor(hue + 52f, 0.55f, 0.18f),
        secondaryContainer = hsvColor(hue + 52f, 0.42f, if (highContrast) 0.34f else 0.29f),
        onSecondaryContainer = hsvColor(hue + 52f, 0.22f, 0.96f),
        tertiary = hsvColor(hue + 128f, 0.40f, 0.95f),
        onTertiary = hsvColor(hue + 128f, 0.55f, 0.17f),
        tertiaryContainer = hsvColor(hue + 128f, 0.44f, if (highContrast) 0.34f else 0.29f),
        onTertiaryContainer = hsvColor(hue + 128f, 0.22f, 0.96f),
        background = bg,
        onBackground = if (highContrast) Color.White else Color(0xFFF3F5FA),
        surface = bg,
        onSurface = if (highContrast) Color.White else Color(0xFFF3F5FA),
        surfaceVariant = step(if (highContrast) 0.14f else 0.08f),
        onSurfaceVariant = if (highContrast) Color(0xFFE0E5EF) else Color(0xFFB3BAC8),
        surfaceTint = hsvColor(hue, 0.50f, 1f),
        inverseSurface = Color(0xFFE4E6EC),
        inverseOnSurface = Color(0xFF1A1C22),
        outline = if (highContrast) Color(0xFFC3CAD8) else Color(0xFF838B9B),
        outlineVariant = step(if (highContrast) 0.30f else 0.14f),
        surfaceBright = step(if (highContrast) 0.20f else 0.16f),
        surfaceDim = bg,
        surfaceContainerLowest = lerp(surfaceBase, Color.Black, 0.25f),
        surfaceContainerLow = step(if (highContrast) 0.06f else 0.035f),
        surfaceContainer = step(if (highContrast) 0.10f else 0.06f),
        surfaceContainerHigh = step(if (highContrast) 0.15f else 0.09f),
        surfaceContainerHighest = step(if (highContrast) 0.21f else 0.13f),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        scrim = Color.Black,
    )
}

/** Material 3 tonal light scheme built from the same accent hue. */
private fun expressiveLightScheme(hue: Float, highContrast: Boolean): ColorScheme {
    val bg = Color(0xFFF8F9FC)
    val ink = Color(0xFF12151B)
    val primary = hsvColor(hue, 0.80f, if (highContrast) 0.38f else 0.46f)
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = hsvColor(hue, 0.44f, if (highContrast) 0.88f else 0.93f),
        onPrimaryContainer = hsvColor(hue, 0.78f, if (highContrast) 0.13f else 0.20f),
        inversePrimary = hsvColor(hue, 0.55f, 0.92f),
        secondary = hsvColor(hue + 52f, 0.45f, if (highContrast) 0.34f else 0.42f),
        onSecondary = Color.White,
        secondaryContainer = hsvColor(hue + 52f, 0.40f, if (highContrast) 0.86f else 0.92f),
        onSecondaryContainer = hsvColor(hue + 52f, 0.62f, if (highContrast) 0.13f else 0.20f),
        tertiary = hsvColor(hue + 128f, 0.45f, if (highContrast) 0.34f else 0.42f),
        onTertiary = Color.White,
        tertiaryContainer = hsvColor(hue + 128f, 0.38f, if (highContrast) 0.86f else 0.92f),
        onTertiaryContainer = hsvColor(hue + 128f, 0.60f, if (highContrast) 0.13f else 0.20f),
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = Color(0xFFE5E8EF),
        onSurfaceVariant = if (highContrast) Color(0xFF1F242D) else Color(0xFF4B5363),
        surfaceTint = primary,
        inverseSurface = Color(0xFF2A2E37),
        inverseOnSurface = Color(0xFFF1F3F8),
        outline = if (highContrast) Color(0xFF1F242D) else Color(0xFF7A8394),
        outlineVariant = if (highContrast) Color(0xFF6A7383) else Color(0xFFC7CCD8),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFE2E5EC),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF3F5F9),
        surfaceContainer = Color(0xFFEEF1F6),
        surfaceContainerHigh = Color(0xFFE8ECF3),
        surfaceContainerHighest = Color(0xFFE0E5EE),
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF5F1410),
        scrim = Color.Black,
    )
}

@Composable
fun NearDropTheme(content: @Composable () -> Unit) {
    val theme = AppSettings.theme
    val darkBackground = AppSettings.darkBackground
    val highContrast = AppSettings.highContrast
    val systemDark = isSystemInDarkTheme()
    val dark = when (AppSettings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val view = LocalView.current
    SideEffect {
        AppSettings.updateSystemDark(systemDark)
    }
    val colors = remember(theme, darkBackground, dark, highContrast) {
        if (dark) {
            expressiveDarkScheme(theme.hue, darkBackground, highContrast)
        } else {
            expressiveLightScheme(theme.hue, highContrast)
        }
    }
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(colors.background.toArgb()),
        )
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        shapes = NearDropShapes,
        typography = Typography(),
        content = content,
    )
}
