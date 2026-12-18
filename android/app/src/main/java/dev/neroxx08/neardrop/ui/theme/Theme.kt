package dev.neroxx08.neardrop.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.ThemeMode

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

/** Accent colours and launcher icon follow the picked colour. */
enum class AppTheme(
    val id: String,
    val label: String,
    val accent: Color,
    val accent2: Color,
    val accentLight: Color,
    val accent2Light: Color,
    val buttonTint: Color,
    val tabAccent: Color,
    val tabAccentLight: Color,
) {
    Ocean(
        id = "ocean",
        label = "Ocean",
        accent = Color(0xFF9CE7FF),
        accent2 = Color(0xFF7DD3FC),
        accentLight = Color(0xFF0C4A6E),
        accent2Light = Color(0xFF0369A1),
        buttonTint = Color(0xFF0284C7),
        tabAccent = Color(0xFF38BDF8),
        tabAccentLight = Color(0xFF0369A1),
    ),
    Violet(
        id = "violet",
        label = "Violet",
        accent = Color(0xFFE9B8FF),
        accent2 = Color(0xFFC4B5FD),
        accentLight = Color(0xFF6D28D9),
        accent2Light = Color(0xFF7C3AED),
        buttonTint = Color(0xFF7C3AED),
        tabAccent = Color(0xFFA855F7),
        tabAccentLight = Color(0xFF7C3AED),
    ),
    Emerald(
        id = "emerald",
        label = "Emerald",
        accent = Color(0xFFA7F3D0),
        accent2 = Color(0xFF6EE7B7),
        accentLight = Color(0xFF047857),
        accent2Light = Color(0xFF059669),
        buttonTint = Color(0xFF059669),
        tabAccent = Color(0xFF10B981),
        tabAccentLight = Color(0xFF059669),
    ),
    Sunset(
        id = "sunset",
        label = "Sunset",
        accent = Color(0xFFFFB38A),
        accent2 = Color(0xFFFDBA74),
        accentLight = Color(0xFFC2410C),
        accent2Light = Color(0xFFEA580C),
        buttonTint = Color(0xFFEA580C),
        tabAccent = Color(0xFFF97316),
        tabAccentLight = Color(0xFFEA580C),
    ),
    ;

    companion object {
        fun fromId(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: Ocean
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
    val dark = when (AppSettings.themeMode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    if (AppSettings.isDark != dark) {
        AppSettings.setResolvedDark(dark)
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        // Keep the window behind Compose light too, so no black area shows in light mode.
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                if (dark) android.graphics.Color.BLACK else android.graphics.Color.parseColor("#F2F2F7"),
            ),
        )
    }
    val colors = if (dark) {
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
    } else {
        lightColorScheme(
            primary = theme.accent2Light,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE8FF),
            onPrimaryContainer = Color(0xFF0B1B3A),
            secondary = theme.accentLight,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF2E6CF),
            onSecondaryContainer = theme.accentLight,
            tertiary = Color(0xFF15803D),
            background = Color(0xFFF2F2F7),
            onBackground = Color(0xFF111318),
            surface = Color(0xFFF2F2F7),
            onSurface = Color(0xFF111318),
            surfaceVariant = Color(0xFFFFFFFF),
            onSurfaceVariant = Color(0xFF5F6673),
            outline = Color(0xFFDFE1E6),
            outlineVariant = Color(0xFFE7E8EC),
            surfaceContainer = Color(0xFFFFFFFF),
            surfaceContainerHigh = Color(0xFFFFFFFF),
            surfaceContainerHighest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFFFFF),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            error = Color(0xFFB3261E),
            onError = Color.White,
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = NearDropTypography,
        content = content,
    )
}
