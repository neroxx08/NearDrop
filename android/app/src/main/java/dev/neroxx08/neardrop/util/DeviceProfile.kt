package dev.neroxx08.neardrop.util

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import dev.neroxx08.neardrop.data.AppSettings
import java.util.Locale
import kotlin.math.roundToInt

/** Performance class of the phone, used to choose the automatic settings. */
enum class DeviceTier(val label: String, val shortLabel: String) {
    HIGH("High performance", "High"),
    BALANCED("Balanced", "Balanced"),
    LOW("Low-end", "Low-end"),
}

/** What NearDrop detected about this phone's hardware. */
data class DeviceProfile(
    val tier: DeviceTier,
    val ramGb: Float,
    val cores: Int,
    val gpu: String,
    val glVersion: String,
    val maxRefreshRate: Float,
    val lowRamDevice: Boolean,
    val androidSdk: Int,
) {
    val ramLabel: String
        get() = if (ramGb >= 1f) {
            String.format(Locale.US, "%.1f GB", ramGb)
        } else {
            "${(ramGb * 1024f).roundToInt()} MB"
        }

    val gpuLabel: String
        get() = gpu.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(84) ?: "Unknown"

    val refreshLabel: String
        get() = "${maxRefreshRate.roundToInt()} Hz"

    val coresLabel: String
        get() = "$cores ${if (cores == 1) "core" else "cores"}"

    val presetStars: Float
        get() = when (tier) {
            DeviceTier.HIGH -> 0.55f
            DeviceTier.BALANCED -> 0.35f
            DeviceTier.LOW -> 0.12f
        }

    val presetSpeed: Float
        get() = when (tier) {
            DeviceTier.HIGH -> 0.55f
            DeviceTier.BALANCED -> 0.5f
            DeviceTier.LOW -> 0.5f
        }

    val presetSuction: Float
        get() = when (tier) {
            DeviceTier.HIGH -> 0.5f
            DeviceTier.BALANCED -> 0.5f
            DeviceTier.LOW -> 0.45f
        }

    val presetGlass: Boolean
        get() = tier != DeviceTier.LOW

    val presetGlassStrength: Float
        get() = when (tier) {
            DeviceTier.HIGH -> 0.85f
            DeviceTier.BALANCED -> 0.55f
            DeviceTier.LOW -> 0f
        }

    val presetHighRefresh: Boolean
        get() = tier == DeviceTier.HIGH && maxRefreshRate >= 90f
}

/**
 * Detects the phone's RAM, CPU cores, GPU and screen refresh rate, then picks
 * a performance profile. No benchmark runs at start: it would slow down the
 * launch and heat the phone. The GPU name is only an indicator.
 */
object DeviceProfiler {
    // Hardware never changes during a process, and probing the GPU creates an
    // EGL context. Cache the result so Setup and the Performance sheet are instant.
    @Volatile
    private var cached: DeviceProfile? = null

    fun detect(context: Context): DeviceProfile {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: detectUncached(context).also { cached = it }
        }
    }

    private fun detectUncached(context: Context): DeviceProfile {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mem = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mem) }
        val totalBytes = if (mem.totalMem > 0L) mem.totalMem else -1L
        val ramGb = if (totalBytes > 0L) totalBytes / (1024f * 1024f * 1024f) else 2f
        val lowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val (gpu, glVersion) = gpuInfo()
        val maxRefresh = maxRefreshRate(app)
        val tier = classify(ramGb, cores, lowRam, gpu)
        return DeviceProfile(
            tier = tier,
            ramGb = ramGb,
            cores = cores,
            gpu = gpu,
            glVersion = glVersion,
            maxRefreshRate = maxRefresh,
            lowRamDevice = lowRam,
            androidSdk = Build.VERSION.SDK_INT,
        )
    }

    /** Applies the automatic performance settings once, at the first start. */
    fun ensureAutoProfile(context: Context) {
        if (AppSettings.autoProfileDone) return
        val profile = detect(context)
        applyPreset(context, profile)
        AppSettings.setAutoProfileDone(context, true)
    }

    /** Applies the preset for [profile] and replaces any manual performance choice. */
    fun applyPreset(context: Context, profile: DeviceProfile) {
        applyTierPreset(context, profile, profile.tier)
    }

    /** Applies the preset of [tier] to [profile] (used by the Profiles switches). */
    fun applyTierPreset(context: Context, profile: DeviceProfile, tier: DeviceTier) {
        val preset = profile.copy(tier = tier)
        AppSettings.applyPerformancePreset(
            context = context,
            glassStrength = preset.presetGlassStrength,
            stars = preset.presetStars,
            speed = preset.presetSpeed,
            suction = preset.presetSuction,
            highRefreshRate = preset.presetHighRefresh,
            tierId = tier.name.lowercase(Locale.US),
        )
    }

    private fun classify(ramGb: Float, cores: Int, lowRam: Boolean, gpu: String): DeviceTier {
        val weakGpu = looksWeakGpu(gpu)
        return when {
            lowRam || ramGb < 3.6f -> DeviceTier.LOW
            weakGpu && ramGb < 5.6f -> DeviceTier.LOW
            ramGb >= 7.5f && cores >= 6 && !weakGpu -> DeviceTier.HIGH
            ramGb >= 6f && cores >= 8 && !weakGpu -> DeviceTier.HIGH
            else -> DeviceTier.BALANCED
        }
    }

    private fun looksWeakGpu(gpu: String): Boolean {
        val g = gpu.lowercase(Locale.US)
        if (g.isBlank() || g == "unknown") return false
        return listOf(
            "mali-4", "mali-t", "mali-6", "mali-7",
            "adreno (tm) 3", "adreno (tm) 4", "adreno (tm) 5",
            "adreno 3", "adreno 4", "adreno 5",
            "powervr", "swiftshader", "android emulator", "virgl",
        ).any { g.contains(it) }
    }

    private fun maxRefreshRate(context: Context): Float {
        val candidates = mutableListOf<Float>()
        fun add(value: Float?) {
            if (value != null && value in 30f..300f) candidates.add(value)
        }
        // Prefer DisplayManager: it works from any context, including the
        // application context where Context.display is not available.
        val display = runCatching {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            dm?.getDisplay(Display.DEFAULT_DISPLAY)
        }.getOrNull() ?: runCatching { context.display }.getOrNull()
        runCatching {
            display?.supportedModes?.forEach { mode -> add(mode.refreshRate) }
        }
        runCatching { add(display?.refreshRate) }

        // Some ROMs (MIUI / HyperOS on Xiaomi, for example) only list the
        // active mode in supportedModes when the system is set to 60 Hz,
        // while the panel supports more. Read the system refresh settings too.
        val resolver = context.contentResolver
        fun addSetting(value: String?) {
            val parsed = value?.trim()?.toFloatOrNull() ?: return
            add(parsed)
        }
        runCatching { addSetting(Settings.System.getString(resolver, "peak_refresh_rate")) }
        runCatching { addSetting(Settings.System.getString(resolver, "min_refresh_rate")) }
        runCatching { addSetting(Settings.System.getString(resolver, "user_refresh_rate")) }
        runCatching { addSetting(Settings.Secure.getString(resolver, "miui_refresh_rate")) }
        runCatching { add(Settings.System.getFloat(resolver, "peak_refresh_rate")) }
        return (candidates.maxOrNull() ?: 60f).coerceIn(30f, 240f)
    }

    /** Reads the OpenGL ES renderer name and version from a tiny offscreen context. */
    private fun gpuInfo(): Pair<String, String> {
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return "Unknown" to ""
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return "Unknown" to ""
            val configAttrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(display, configAttrs, 0, configs, 0, 1, numConfigs, 0)
            val config = configs[0] ?: return "Unknown" to ""
            val contextAttrs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE,
            )
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttrs, 0)
            val surfaceAttrs = intArrayOf(
                EGL14.EGL_WIDTH, 1,
                EGL14.EGL_HEIGHT, 1,
                EGL14.EGL_NONE,
            )
            surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttrs, 0)
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return "Unknown" to ""
            val renderer = runCatching { GLES20.glGetString(GLES20.GL_RENDERER) }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Unknown"
            val gl = runCatching { GLES20.glGetString(GLES20.GL_VERSION) }.getOrNull().orEmpty()
            renderer.trim() to gl.trim()
        } catch (_: Throwable) {
            "Unknown" to ""
        } finally {
            runCatching { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT) }
            if (surface != EGL14.EGL_NO_SURFACE) runCatching { EGL14.eglDestroySurface(display, surface) }
            if (context != EGL14.EGL_NO_CONTEXT) runCatching { EGL14.eglDestroyContext(display, context) }
            if (display != EGL14.EGL_NO_DISPLAY) runCatching { EGL14.eglTerminate(display) }
        }
    }
}
