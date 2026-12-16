package dev.neroxx08.neardrop.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Display

/** Asks the window for the highest display refresh rate (120 Hz when available). */
fun applyHighRefreshRate(activity: Activity?, enabled: Boolean) {
    val activity = activity ?: return
    val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.display
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay
    }
    display ?: return
    val attrs = activity.window.attributes
    if (enabled) {
        val best = display.supportedModes.maxByOrNull { it.refreshRate } ?: return
        attrs.preferredDisplayModeId = best.modeId
        attrs.preferredRefreshRate = best.refreshRate
    } else {
        attrs.preferredDisplayModeId = 0
        attrs.preferredRefreshRate = 0f
    }
    activity.window.attributes = attrs
}

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
