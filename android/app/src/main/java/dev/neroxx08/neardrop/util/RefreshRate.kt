package dev.neroxx08.neardrop.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import dev.neroxx08.neardrop.data.AppSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Refresh rates reported by the screen, rounded and sorted (for example
 * [60, 120]). Some ROMs (MIUI / HyperOS) only list the active mode in
 * supportedModes when the system is at 60 Hz, so the system refresh settings
 * are read too when the modes do not give several rates.
 */
fun displayRefreshRates(context: Context): List<Int> {
    val resolver = context.applicationContext.contentResolver
    val rates = sortedSetOf<Int>()
    fun add(value: Float?) {
        if (value != null && value in 30f..300f) {
            val rounded = value.roundToInt()
            if (rounded in 30..300) rates.add(rounded)
        }
    }
    val display = currentDisplay(context)
    runCatching { display?.supportedModes?.forEach { add(it.refreshRate) } }
    runCatching { add(display?.refreshRate) }

    if (rates.size <= 1) {
        fun addSetting(value: String?) {
            add(value?.trim()?.toFloatOrNull())
        }
        runCatching { addSetting(Settings.System.getString(resolver, "peak_refresh_rate")) }
        runCatching { addSetting(Settings.System.getString(resolver, "min_refresh_rate")) }
        runCatching { addSetting(Settings.System.getString(resolver, "user_refresh_rate")) }
        runCatching { addSetting(Settings.Secure.getString(resolver, "miui_refresh_rate")) }
        runCatching { add(Settings.System.getFloat(resolver, "peak_refresh_rate")) }
    }
    if (rates.isEmpty()) rates.add(60)
    return rates.toList()
}

/** Picks the display mode for [hz] (or asks for the rate directly when the ROM hides it). */
fun applyRefreshRate(activity: Activity?, hz: Int) {
    val activity = activity ?: return
    val display = currentDisplay(activity) ?: return
    val attrs = activity.window.attributes
    if (hz <= 0) {
        attrs.preferredDisplayModeId = 0
        attrs.preferredRefreshRate = 0f
    } else {
        val target = runCatching {
            display.supportedModes
                .filter { abs(it.refreshRate - hz) <= 2f || it.refreshRate.roundToInt() == hz }
                .maxWithOrNull(
                    compareBy<Display.Mode>(
                        { it.physicalWidth.toLong() * it.physicalHeight.toLong() },
                        { it.refreshRate },
                    ),
                )
        }.getOrNull()
        if (target != null) {
            attrs.preferredDisplayModeId = target.modeId
            attrs.preferredRefreshRate = target.refreshRate
        } else {
            // The ROM only lists the active mode: ask for the rate directly.
            attrs.preferredDisplayModeId = 0
            attrs.preferredRefreshRate = hz.toFloat()
        }
    }
    activity.window.attributes = attrs
}

/**
 * Applies the saved refresh rate choice. Installs from 0.9.0 or older only
 * stored a 120 Hz on/off switch; they are moved to the closest explicit rate.
 */
fun applyConfiguredRefreshRate(activity: Activity?) {
    val activity = activity ?: return
    if (AppSettings.refreshRateNeedsMigration) {
        val rates = DeviceProfiler.detect(activity).refreshRates
        val wanted = if (AppSettings.refreshRateHz < 0) {
            rates.lastOrNull() ?: 0
        } else {
            rates.firstOrNull() ?: 0
        }
        AppSettings.setRefreshRate(activity, wanted)
    }
    applyRefreshRate(activity, AppSettings.refreshRateHz)
}

private fun currentDisplay(context: Context): Display? {
    val app = context.applicationContext
    return runCatching {
        val dm = app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        dm?.getDisplay(Display.DEFAULT_DISPLAY)
    }.getOrNull() ?: runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            @Suppress("DEPRECATION")
            (context as? Activity)?.windowManager?.defaultDisplay
        }
    }.getOrNull()
}

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
