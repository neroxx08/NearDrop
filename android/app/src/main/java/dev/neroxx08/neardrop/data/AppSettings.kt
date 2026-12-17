package dev.neroxx08.neardrop.data

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.util.Changelog
import dev.neroxx08.neardrop.util.LauncherIcon
import dev.neroxx08.neardrop.util.hasPreciseHaptics
import kotlin.math.roundToInt

/** Dark / light mode: fixed dark, fixed light, or follow the phone. */
enum class ThemeMode(val id: String, val label: String) {
    Dark("dark", "Dark"),
    Light("light", "Light"),
    System("system", "System");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: System
    }
}

/** Tint of the liquid glass surfaces, in dark and light mode. Accent follows the theme. */
enum class GlassTint(val id: String, val label: String, val dark: Color, val light: Color) {
    Smoke("smoke", "Smoke", Color(0xFF070C18), Color.White),
    Accent("accent", "Accent", Color(0xFF070C18), Color.White),
    Blue("blue", "Blue", Color(0xFF0A1B33), Color(0xFFDCEBFF)),
    Violet("violet", "Violet", Color(0xFF1B1035), Color(0xFFEFE4FF)),
    Rose("rose", "Rose", Color(0xFF331120), Color(0xFFFFE4EC)),
    Mint("mint", "Mint", Color(0xFF07261D), Color(0xFFDFFBF0)),
    Amber("amber", "Amber", Color(0xFF261B08), Color(0xFFFFF1D6));

    companion object {
        fun fromId(id: String?): GlassTint = entries.firstOrNull { it.id == id } ?: Smoke
    }
}

/**
 * App-wide settings shared by every screen: liquid glass, high refresh rate,
 * accent theme and dark/light mode. Stored in the same SharedPreferences file
 * as the device settings.
 */
object AppSettings {
    private const val PREFS = "neardrop"
    private const val KEY_GLASS = "liquid_glass"
    private const val KEY_120 = "high_refresh_rate"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_THEME = "theme"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_SETUP = "setup_done"
    private const val KEY_DARK_BG = "dark_bg_level"
    private const val KEY_LAST_SEEN = "last_seen_version"
    private const val KEY_GLASS_TINT = "glass_tint"
    private const val KEY_GLASS_TINT_STRENGTH = "glass_tint_strength"
    private const val KEY_ANIM_SPEED = "anim_speed"
    private const val KEY_ANIM_STARS = "anim_stars"
    private const val KEY_ANIM_SUCTION = "anim_suction"
    private const val KEY_HAPTIC_STRENGTH = "haptic_strength"

    var liquidGlass by mutableStateOf(true)
        private set
    var highRefreshRate by mutableStateOf(false)
        private set

    /** User choice for haptics. Ignored when the phone has a classic vibrator. */
    var haptics by mutableStateOf(true)
        private set

    /** True when the phone can play soft, precise haptics. */
    var hapticsSupported by mutableStateOf(true)
        private set

    /** Haptic strength: 0 = light, 1 = strong. Scales vibration amplitudes. */
    var hapticStrength by mutableStateOf(0.6f)
        private set

    /** False until the first-run setup screen has been completed. */
    var setupDone by mutableStateOf(false)
        private set

    /** Haptics actually play only when the phone supports them and they are on. */
    val hapticsActive: Boolean get() = hapticsSupported && haptics

    /** Color shown right now (a preview until it is applied). */
    var theme by mutableStateOf(AppTheme.Ocean)
        private set

    /** Color that is saved. */
    var appliedTheme by mutableStateOf(AppTheme.Ocean)
        private set

    var themeMode by mutableStateOf(ThemeMode.System)
        private set

    /** Mode that is saved (the one shown right now can be a preview). */
    var appliedThemeMode by mutableStateOf(ThemeMode.System)
        private set

    /** Dark background level: 0 = pure AMOLED black, 1 = soft dark grey. */
    var darkBackground by mutableStateOf(0f)
        private set

    /** Tint colour of the liquid glass surfaces (cards, buttons, sheets). */
    var glassTint by mutableStateOf(GlassTint.Smoke)
        private set

    /** Glass tint strength: 0 = clear, 0.5 = default depth, 1 = strong. */
    var glassTintStrength by mutableStateOf(0.5f)
        private set

    /** Send animation tuning: speed 0..1, star amount 0..1, suction force 0..1. */
    var animSpeed by mutableStateOf(0.5f)
        private set
    var animStars by mutableStateOf(0.35f)
        private set
    var animSuction by mutableStateOf(0.5f)
        private set

    /** Number of stars in the top light, from the star slider (12..140). */
    val sendStarCount: Int
        get() = (12f + animStars.coerceIn(0f, 1f) * 128f).roundToInt()

    /** Flight time of the photo into the light: 900 ms (slow) to 260 ms (fast). */
    val sendFlightMillis: Int
        get() = (900f - animSpeed.coerceIn(0f, 1f) * 640f).roundToInt()

    /** Suction curve: 1.5 (gentle) to 3.1 (strong); higher pulls harder at the end. */
    val sendSuctionExponent: Float
        get() = 1.5f + animSuction.coerceIn(0f, 1f) * 1.6f

    /** Version whose "What's new" screen was already shown. */
    var lastSeenVersion by mutableStateOf<String?>(null)
        private set

    /** True when the app must use dark colours (mode resolved with the system). */
    var isDark by mutableStateOf(true)
        private set

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val prefs = prefs(context)
        liquidGlass = prefs.getBoolean(KEY_GLASS, true)
        highRefreshRate = prefs.getBoolean(KEY_120, false)
        haptics = prefs.getBoolean(KEY_HAPTICS, true)
        hapticsSupported = hasPreciseHaptics(context)
        hapticStrength = prefs.getFloat(KEY_HAPTIC_STRENGTH, 0.6f).coerceIn(0f, 1f)
        // Existing installs that already have data skip the setup screen.
        val hadExistingData = prefs.contains(KEY_THEME) || prefs.contains(KEY_MODE) ||
            prefs.contains(KEY_GLASS) || prefs.contains(KEY_120) || prefs.contains(KEY_HAPTICS) ||
            prefs.contains("phone_id") || prefs.contains("this_device_name") ||
            prefs.contains("devices") || prefs.contains("destination_id")
        setupDone = prefs.getBoolean(KEY_SETUP, hadExistingData)
        theme = AppTheme.fromId(prefs.getString(KEY_THEME, null))
        appliedTheme = theme
        themeMode = ThemeMode.fromId(prefs.getString(KEY_MODE, null))
        appliedThemeMode = themeMode
        darkBackground = prefs.getFloat(KEY_DARK_BG, 0f).coerceIn(0f, 1f)
        lastSeenVersion = prefs.getString(KEY_LAST_SEEN, null)
        glassTint = GlassTint.fromId(prefs.getString(KEY_GLASS_TINT, null))
        glassTintStrength = prefs.getFloat(KEY_GLASS_TINT_STRENGTH, 0.5f).coerceIn(0f, 1f)
        animSpeed = prefs.getFloat(KEY_ANIM_SPEED, 0.5f).coerceIn(0f, 1f)
        animStars = prefs.getFloat(KEY_ANIM_STARS, 0.35f).coerceIn(0f, 1f)
        animSuction = prefs.getFloat(KEY_ANIM_SUCTION, 0.5f).coerceIn(0f, 1f)
        val systemDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        isDark = when (themeMode) {
            ThemeMode.Dark -> true
            ThemeMode.Light -> false
            ThemeMode.System -> systemDark
        }
        loaded = true
        // Keep the alias that started this task enabled until the app stops.
        LauncherIcon.apply(context.applicationContext, appliedTheme, keepCurrent = true)
    }

    fun setLiquidGlass(context: Context, enabled: Boolean) {
        liquidGlass = enabled
        prefs(context).edit().putBoolean(KEY_GLASS, enabled).apply()
    }

    fun setGlassTint(context: Context, tint: GlassTint) {
        if (tint == glassTint) return
        glassTint = tint
        prefs(context).edit().putString(KEY_GLASS_TINT, tint.id).apply()
    }

    fun setGlassTintStrength(context: Context, strength: Float) {
        val next = strength.coerceIn(0f, 1f)
        if (next == glassTintStrength) return
        glassTintStrength = next
        prefs(context).edit().putFloat(KEY_GLASS_TINT_STRENGTH, next).apply()
    }

    fun setAnimSpeed(context: Context, value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == animSpeed) return
        animSpeed = next
        prefs(context).edit().putFloat(KEY_ANIM_SPEED, next).apply()
    }

    fun setAnimStars(context: Context, value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == animStars) return
        animStars = next
        prefs(context).edit().putFloat(KEY_ANIM_STARS, next).apply()
    }

    fun setAnimSuction(context: Context, value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == animSuction) return
        animSuction = next
        prefs(context).edit().putFloat(KEY_ANIM_SUCTION, next).apply()
    }

    fun setHighRefreshRate(context: Context, enabled: Boolean) {
        highRefreshRate = enabled
        prefs(context).edit().putBoolean(KEY_120, enabled).apply()
    }

    fun setHaptics(context: Context, enabled: Boolean) {
        if (!hapticsSupported) return
        haptics = enabled
        prefs(context).edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun setHapticStrength(context: Context, value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == hapticStrength) return
        hapticStrength = next
        prefs(context).edit().putFloat(KEY_HAPTIC_STRENGTH, next).apply()
    }

    fun setSetupDone(context: Context, done: Boolean) {
        setupDone = done
        prefs(context).edit().putBoolean(KEY_SETUP, done).apply()
    }

    /**
     * True when the app was just updated to a version with notes, or when an
     * older install never saw the What's new screen.
     */
    fun shouldShowWhatsNew(): Boolean =
        setupDone &&
            lastSeenVersion != BuildConfig.VERSION_NAME &&
            Changelog.current() != null

    fun markVersionSeen(context: Context) {
        val version = BuildConfig.VERSION_NAME
        if (lastSeenVersion == version) return
        lastSeenVersion = version
        prefs(context).edit().putString(KEY_LAST_SEEN, version).apply()
    }

    /** Shows a color preview right away; nothing is saved yet. */
    fun previewTheme(next: AppTheme) {
        if (next != theme) theme = next
    }

    /** Shows a light/dark mode preview right away; nothing is saved yet. */
    fun previewThemeMode(next: ThemeMode) {
        if (next != themeMode) themeMode = next
    }

    /** Drops a preview that was not applied and returns to the saved look. */
    fun cancelThemePreview() {
        if (theme != appliedTheme) theme = appliedTheme
        if (themeMode != appliedThemeMode) themeMode = appliedThemeMode
    }

    /** Saves the previewed color and mode. The launcher icon follows when the app stops. */
    fun applyTheme(context: Context) {
        val editor = prefs(context).edit()
        var changed = false
        if (theme != appliedTheme) {
            appliedTheme = theme
            editor.putString(KEY_THEME, appliedTheme.id)
            changed = true
        }
        if (themeMode != appliedThemeMode) {
            appliedThemeMode = themeMode
            editor.putString(KEY_MODE, themeMode.id)
            changed = true
        }
        if (changed) editor.apply()
    }

    /** Switches the launcher icon to the applied theme. Called when the app stops. */
    fun syncLauncherIcon(context: Context) {
        LauncherIcon.apply(context.applicationContext, appliedTheme)
    }

    fun setDarkBackground(context: Context, level: Float) {
        val next = level.coerceIn(0f, 1f)
        if (next == darkBackground) return
        darkBackground = next
        prefs(context).edit().putFloat(KEY_DARK_BG, next).apply()
    }

    fun setThemeMode(context: Context, next: ThemeMode) {
        if (next == appliedThemeMode && next == themeMode) return
        themeMode = next
        appliedThemeMode = next
        prefs(context).edit().putString(KEY_MODE, next.id).apply()
    }

    /** Called by the theme with the mode resolved against the system setting. */
    fun setResolvedDark(dark: Boolean) {
        isDark = dark
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
