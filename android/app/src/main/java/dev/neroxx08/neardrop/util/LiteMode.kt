package dev.neroxx08.neardrop.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.neroxx08.neardrop.data.AppSettings

/**
 * NearDrop Lite is a mode of the same app, not a second app. Switching mode
 * changes the whole interface and swaps the launcher entry, so the icon and
 * name follow the active mode. No install or uninstall happens.
 */
object LiteMode {
    private const val FULL_ALIAS = "dev.neroxx08.neardrop.MainLauncher"
    private const val LITE_ALIAS = "dev.neroxx08.neardrop.LiteLauncher"

    fun apply(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        AppSettings.setLiteMode(app, enabled)
        val pm = app.packageManager
        val full = ComponentName(app.packageName, FULL_ALIAS)
        val lite = ComponentName(app.packageName, LITE_ALIAS)
        runCatching {
            pm.setComponentEnabledSetting(
                if (enabled) full else lite,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            pm.setComponentEnabledSetting(
                if (enabled) lite else full,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
