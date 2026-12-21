package dev.neroxx08.neardrop.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.util.Changelog
import dev.neroxx08.neardrop.util.hasPreciseHaptics
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * App-wide settings shared by every screen: performance, haptics and accent
 * theme. Stored in the same SharedPreferences file as the device settings.
 */
object AppSettings {
    private const val PREFS = "neardrop"
    private const val KEY_120 = "high_refresh_rate"
    private const val KEY_REFRESH_HZ = "refresh_rate_hz"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_THEME = "theme"
    private const val KEY_ACCENT_HUE = "accent_hue"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_HIGH_CONTRAST = "high_contrast"
    private const val KEY_DARK_BG = "dark_bg_level"
    private const val KEY_LAST_SEEN = "last_seen_version"
    private const val KEY_ANIM_SPEED = "anim_speed"
    private const val KEY_ANIM_STARS = "anim_stars"
    private const val KEY_ANIM_SUCTION = "anim_suction"
    private const val KEY_HAPTIC_STRENGTH = "haptic_strength"
    private const val KEY_UPDATE_BETA = "update_beta"
    private const val KEY_UPDATE_AUTO = "update_auto"
    private const val KEY_PENDING_PATH = "pending_update_path"
    private const val KEY_PENDING_VERSION = "pending_update_version"
    private const val KEY_AUTO_PROFILE = "auto_profile_done"
    private const val KEY_LITE_MODE = "lite_mode"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_DEVICE_CHECK = "device_check_done"
    private const val KEY_CORNER = "corner_roundness"
    private const val KEY_TAB_ANIM = "tab_animations"
    private const val KEY_GLOW = "glow_effects"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_BG_FX = "background_fx"
    private const val KEY_PROFILE_TIER = "profile_tier"
    private const val KEY_ISLAND_ENABLED = "island_enabled"
    private const val KEY_ISLAND_ACCENT = "island_accent"
    private const val KEY_ISLAND_STYLE = "island_style"
    private const val KEY_ISLAND_GLOW = "island_glow"
    private const val KEY_ISLAND_TIMEOUT = "island_timeout"
    private const val KEY_ISLAND_SHOW_SIZE = "island_show_size"

    /** Last chosen profile tier id ("high", "balanced", "low"), or null for automatic. */
    var profileTier by mutableStateOf<String?>(null)
        private set

    /** Chosen display refresh rate in Hz; -1 only while an old install is migrated. */
    var refreshRateHz by mutableStateOf(0)
        private set

    /** True until an install from 0.9.0 or older picks an explicit refresh rate. */
    var refreshRateNeedsMigration by mutableStateOf(false)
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

    /** True once the hardware profile was applied automatically at first start. */
    var autoProfileDone by mutableStateOf(false)
        private set

    /** True when the app runs in Lite mode: a lighter interface with no animations. */
    var liteMode by mutableStateOf(false)
        private set

    /** True once the "Get started" setup was finished or skipped. */
    var onboarded by mutableStateOf(false)
        private set

    /** True once the first-run device check (capabilities + summary) was finished. */
    var deviceCheckDone by mutableStateOf(false)
        private set

    /** Haptics actually play only when the phone supports them and they are on. */
    val hapticsActive: Boolean get() = hapticsSupported && haptics

    /** Applied accent color. It changes only when the user taps Apply in the picker. */
    var theme by mutableStateOf(AppTheme.fromHue(AppTheme.DEFAULT_HUE))
        private set

    /** Dark background level: 0 = pure AMOLED black, 1 = soft dark grey. */
    var darkBackground by mutableStateOf(0f)
        private set

    /** Send animation tuning: speed 0..1, star amount 0..1, suction force 0..1. */
    var animSpeed by mutableStateOf(0.5f)
        private set
    var animStars by mutableStateOf(0.35f)
        private set
    var animSuction by mutableStateOf(0.5f)
        private set

    /** Interface roundness: 0 = square-ish, 0.5 = default, 1 = extra round. */
    var cornerRoundness by mutableStateOf(0.5f)
        private set

    /** Animated tab transitions. */
    var tabAnimations by mutableStateOf(true)
        private set

    /** Glow, light and star effects on the send/receive screens. */
    var glowEffects by mutableStateOf(true)
        private set

    /** Reduced motion: short, calm transitions and no drifting stars. */
    var reduceMotion by mutableStateOf(false)
        private set

    /** Soft animated color glow behind the app content. */
    var backgroundFx by mutableStateOf(true)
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

    /** Short flight time when reduced motion is on. */
    val effectiveFlightMillis: Int
        get() = if (reduceMotion) 140 else sendFlightMillis

    /** Corner radius multiplier derived from the roundness slider (0.4x .. 1.6x). */
    val cornerFactor: Float
        get() = 0.4f + cornerRoundness.coerceIn(0f, 1f) * 1.2f

    /** True when update checks also accept GitHub pre-releases. */
    var updateBeta by mutableStateOf(false)
        private set

    /** True when a found update is downloaded in the background. */
    var updateAuto by mutableStateOf(false)
        private set

    /** Downloaded update APK waiting for the next app start. */
    var pendingUpdatePath by mutableStateOf<String?>(null)
        private set
    var pendingUpdateVersion by mutableStateOf<String?>(null)
        private set

    /** Version whose "What's new" screen was already shown. */
    var lastSeenVersion by mutableStateOf<String?>(null)
        private set

    /** Hyper Island (Xiaomi HyperOS 3) switch and personalization. */
    var islandEnabled by mutableStateOf(true)
        private set
    var islandAccent by mutableStateOf("blue")
        private set
    var islandStyle by mutableStateOf("tonal")
        private set
    var islandGlow by mutableStateOf(true)
        private set
    var islandTimeoutMs by mutableStateOf(15_000)
        private set
    var islandShowSize by mutableStateOf(true)
        private set

    /** Appearance mode: "system" follows Android, "light" and "dark" force a theme. */
    var themeMode by mutableStateOf("dark")
        private set

    /** Boosts outlines and secondary text contrast in both themes. */
    var highContrast by mutableStateOf(false)
        private set

    /** Last known Android night-mode value, updated by NearDropTheme. */
    var systemDark by mutableStateOf(true)
        private set

    /** Resolved darkness used by the theme colour getters and custom painters. */
    val isDark: Boolean
        get() = when (themeMode) {
            "light" -> false
            "dark" -> true
            else -> systemDark
        }

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val prefs = prefs(context)
        profileTier = prefs.getString(KEY_PROFILE_TIER, null)
        val hadExistingData = prefs.contains(KEY_THEME) || prefs.contains(KEY_MODE) ||
            prefs.contains(KEY_120) || prefs.contains(KEY_REFRESH_HZ) ||
            prefs.contains(KEY_HAPTICS) || prefs.contains("phone_id") ||
            prefs.contains("this_device_name") || prefs.contains("devices") ||
            prefs.contains("destination_id")
        // 0.9.0 and older only saved a 120 Hz on/off switch (KEY_120).
        if (prefs.contains(KEY_REFRESH_HZ)) {
            refreshRateHz = prefs.getInt(KEY_REFRESH_HZ, 0).coerceIn(0, 300)
            refreshRateNeedsMigration = false
        } else {
            refreshRateNeedsMigration = true
            refreshRateHz = if (prefs.getBoolean(KEY_120, false)) -1 else 0
        }
        haptics = prefs.getBoolean(KEY_HAPTICS, true)
        hapticsSupported = hasPreciseHaptics(context)
        hapticStrength = prefs.getFloat(KEY_HAPTIC_STRENGTH, 0.6f).coerceIn(0f, 1f)
        val hasHue = prefs.contains(KEY_ACCENT_HUE)
        val savedHue = if (hasHue) {
            prefs.getFloat(KEY_ACCENT_HUE, AppTheme.DEFAULT_HUE)
        } else {
            legacyHue(prefs.getString(KEY_THEME, null))
        }
        theme = AppTheme.fromHue(savedHue)
        darkBackground = prefs.getFloat(KEY_DARK_BG, 0f).coerceIn(0f, 1f)
        lastSeenVersion = prefs.getString(KEY_LAST_SEEN, null)
        if (!hadExistingData) {
            // Fresh install: no What's new overlay on the first start.
            lastSeenVersion = BuildConfig.VERSION_NAME
            prefs.edit().putString(KEY_LAST_SEEN, lastSeenVersion).apply()
        }
        animSpeed = prefs.getFloat(KEY_ANIM_SPEED, 0.5f).coerceIn(0f, 1f)
        animStars = prefs.getFloat(KEY_ANIM_STARS, 0.35f).coerceIn(0f, 1f)
        animSuction = prefs.getFloat(KEY_ANIM_SUCTION, 0.5f).coerceIn(0f, 1f)
        cornerRoundness = prefs.getFloat(KEY_CORNER, 0.5f).coerceIn(0f, 1f)
        tabAnimations = prefs.getBoolean(KEY_TAB_ANIM, true)
        glowEffects = prefs.getBoolean(KEY_GLOW, true)
        reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false)
        backgroundFx = prefs.getBoolean(KEY_BG_FX, true)
        updateBeta = prefs.getBoolean(KEY_UPDATE_BETA, false)
        updateAuto = prefs.getBoolean(KEY_UPDATE_AUTO, false)
        pendingUpdatePath = prefs.getString(KEY_PENDING_PATH, null)
        pendingUpdateVersion = prefs.getString(KEY_PENDING_VERSION, null)
        autoProfileDone = prefs.getBoolean(KEY_AUTO_PROFILE, false)
        liteMode = prefs.getBoolean(KEY_LITE_MODE, false)
        onboarded = prefs.getBoolean(KEY_ONBOARDED, false)
        deviceCheckDone = prefs.getBoolean(KEY_DEVICE_CHECK, false)
        islandEnabled = prefs.getBoolean(KEY_ISLAND_ENABLED, true)
        islandAccent = prefs.getString(KEY_ISLAND_ACCENT, "blue") ?: "blue"
        islandStyle = prefs.getString(KEY_ISLAND_STYLE, "tonal") ?: "tonal"
        islandGlow = prefs.getBoolean(KEY_ISLAND_GLOW, true)
        islandTimeoutMs = prefs.getInt(KEY_ISLAND_TIMEOUT, 15_000).coerceIn(5000, 60000)
        islandShowSize = prefs.getBoolean(KEY_ISLAND_SHOW_SIZE, true)
        themeMode = prefs.getString(KEY_MODE, "dark")
            ?.takeIf { it == "system" || it == "light" || it == "dark" }
            ?: "dark"
        highContrast = prefs.getBoolean(KEY_HIGH_CONTRAST, false)
        loaded = true
    }

    /**
     * Applies a whole performance preset in one preference write instead of
     * five separate ones, so tapping a profile is instant.
     */
    fun applyPerformancePreset(
        context: Context,
        stars: Float,
        speed: Float,
        suction: Float,
        refreshRateHz: Int,
        tierId: String,
    ) {
        val s = stars.coerceIn(0f, 1f)
        val v = speed.coerceIn(0f, 1f)
        val u = suction.coerceIn(0f, 1f)
        val hz = refreshRateHz.coerceIn(0, 300)
        this.animStars = s
        this.animSpeed = v
        this.animSuction = u
        this.refreshRateHz = hz
        this.refreshRateNeedsMigration = false
        this.profileTier = tierId
        this.autoProfileDone = true
        prefs(context).edit()
            .putFloat(KEY_ANIM_STARS, s)
            .putFloat(KEY_ANIM_SPEED, v)
            .putFloat(KEY_ANIM_SUCTION, u)
            .putInt(KEY_REFRESH_HZ, hz)
            .putBoolean(KEY_120, hz > 0)
            .putString(KEY_PROFILE_TIER, tierId)
            .putBoolean(KEY_AUTO_PROFILE, true)
            .apply()
    }

    fun setProfileTier(context: Context, tierId: String) {
        if (profileTier == tierId) return
        profileTier = tierId
        prefs(context).edit().putString(KEY_PROFILE_TIER, tierId).apply()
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

    fun setCornerRoundness(context: Context, value: Float) {
        val next = value.coerceIn(0f, 1f)
        if (next == cornerRoundness) return
        cornerRoundness = next
        prefs(context).edit().putFloat(KEY_CORNER, next).apply()
    }

    fun setTabAnimations(context: Context, enabled: Boolean) {
        if (tabAnimations == enabled) return
        tabAnimations = enabled
        prefs(context).edit().putBoolean(KEY_TAB_ANIM, enabled).apply()
    }

    fun setGlowEffects(context: Context, enabled: Boolean) {
        if (glowEffects == enabled) return
        glowEffects = enabled
        prefs(context).edit().putBoolean(KEY_GLOW, enabled).apply()
    }

    fun setReduceMotion(context: Context, enabled: Boolean) {
        if (reduceMotion == enabled) return
        reduceMotion = enabled
        prefs(context).edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
    }

    fun setBackgroundFx(context: Context, enabled: Boolean) {
        if (backgroundFx == enabled) return
        backgroundFx = enabled
        prefs(context).edit().putBoolean(KEY_BG_FX, enabled).apply()
    }

    fun setRefreshRate(context: Context, hz: Int) {
        val next = hz.coerceIn(0, 300)
        if (refreshRateHz == next && !refreshRateNeedsMigration) return
        refreshRateHz = next
        refreshRateNeedsMigration = false
        prefs(context).edit()
            .putInt(KEY_REFRESH_HZ, next)
            .putBoolean(KEY_120, next > 0)
            .apply()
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

    fun setUpdateBeta(context: Context, enabled: Boolean) {
        if (enabled == updateBeta) return
        updateBeta = enabled
        prefs(context).edit().putBoolean(KEY_UPDATE_BETA, enabled).apply()
    }

    fun setUpdateAuto(context: Context, enabled: Boolean) {
        if (enabled == updateAuto) return
        updateAuto = enabled
        prefs(context).edit().putBoolean(KEY_UPDATE_AUTO, enabled).apply()
    }

    /** Remembers a downloaded update so it installs at the next app start. */
    fun setPendingUpdate(context: Context, path: String, version: String) {
        pendingUpdatePath = path
        pendingUpdateVersion = version
        prefs(context).edit()
            .putString(KEY_PENDING_PATH, path)
            .putString(KEY_PENDING_VERSION, version)
            .apply()
    }

    fun clearPendingUpdate(context: Context) {
        if (pendingUpdatePath == null && pendingUpdateVersion == null) return
        pendingUpdatePath = null
        pendingUpdateVersion = null
        prefs(context).edit()
            .remove(KEY_PENDING_PATH)
            .remove(KEY_PENDING_VERSION)
            .apply()
    }

    fun setAutoProfileDone(context: Context, done: Boolean) {
        autoProfileDone = done
        prefs(context).edit().putBoolean(KEY_AUTO_PROFILE, done).apply()
    }

    fun setLiteMode(context: Context, enabled: Boolean) {
        liteMode = enabled
        prefs(context).edit().putBoolean(KEY_LITE_MODE, enabled).apply()
    }

    fun setOnboarded(context: Context, done: Boolean) {
        onboarded = done
        prefs(context).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun setDeviceCheckDone(context: Context, done: Boolean) {
        deviceCheckDone = done
        prefs(context).edit().putBoolean(KEY_DEVICE_CHECK, done).apply()
    }

    fun setIslandEnabled(context: Context, enabled: Boolean) {
        if (enabled == islandEnabled) return
        islandEnabled = enabled
        prefs(context).edit().putBoolean(KEY_ISLAND_ENABLED, enabled).apply()
    }

    fun setIslandAccent(context: Context, id: String) {
        if (id == islandAccent) return
        islandAccent = id
        prefs(context).edit().putString(KEY_ISLAND_ACCENT, id).apply()
    }

    fun setIslandStyle(context: Context, style: String) {
        if (style == islandStyle) return
        islandStyle = style
        prefs(context).edit().putString(KEY_ISLAND_STYLE, style).apply()
    }

    fun setIslandGlow(context: Context, enabled: Boolean) {
        if (enabled == islandGlow) return
        islandGlow = enabled
        prefs(context).edit().putBoolean(KEY_ISLAND_GLOW, enabled).apply()
    }

    fun setIslandTimeout(context: Context, millis: Int) {
        val next = millis.coerceIn(5000, 60000)
        if (next == islandTimeoutMs) return
        islandTimeoutMs = next
        prefs(context).edit().putInt(KEY_ISLAND_TIMEOUT, next).apply()
    }

    fun setIslandShowSize(context: Context, enabled: Boolean) {
        if (enabled == islandShowSize) return
        islandShowSize = enabled
        prefs(context).edit().putBoolean(KEY_ISLAND_SHOW_SIZE, enabled).apply()
    }

    /** True when this version has notes and the user has not seen them yet. */
    fun shouldShowWhatsNew(): Boolean =
        lastSeenVersion != BuildConfig.VERSION_NAME &&
            Changelog.current() != null

    fun markVersionSeen(context: Context) {
        val version = BuildConfig.VERSION_NAME
        if (lastSeenVersion == version) return
        lastSeenVersion = version
        prefs(context).edit().putString(KEY_LAST_SEEN, version).apply()
    }

    /**
     * Applies [hue] to the whole app and saves it. Called only when the user
     * taps Apply in the color picker, never while the lens is dragged.
     */
    fun setAccentHue(context: Context, hue: Float) {
        val normalized = AppTheme.normalizeHue(hue)
        if (abs(normalized - theme.hue) <= 0.01f) return
        theme = AppTheme.fromHue(normalized)
        prefs(context).edit().putFloat(KEY_ACCENT_HUE, normalized).apply()
    }

    /** Hue used before custom colors existed, from the old named themes. */
    private fun legacyHue(id: String?): Float = when (id) {
        "ocean" -> 197f
        "violet" -> 272f
        "emerald" -> 160f
        "sunset" -> 26f
        "rose" -> 334f
        "amber" -> 38f
        "mint" -> 173f
        "indigo" -> 235f
        else -> AppTheme.DEFAULT_HUE
    }

    fun setDarkBackground(context: Context, level: Float) {
        val next = level.coerceIn(0f, 1f)
        if (next == darkBackground) return
        darkBackground = next
        prefs(context).edit().putFloat(KEY_DARK_BG, next).apply()
    }

    fun setThemeMode(context: Context, mode: String) {
        val clean = mode.takeIf { it == "system" || it == "light" || it == "dark" } ?: "dark"
        if (clean == themeMode) return
        themeMode = clean
        prefs(context).edit().putString(KEY_MODE, clean).apply()
    }

    fun setHighContrast(context: Context, enabled: Boolean) {
        if (enabled == highContrast) return
        highContrast = enabled
        prefs(context).edit().putBoolean(KEY_HIGH_CONTRAST, enabled).apply()
    }

    /** Called by NearDropTheme when Android's night mode is known. */
    fun updateSystemDark(dark: Boolean) {
        if (systemDark != dark) systemDark = dark
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
