package dev.neroxx08.neardrop.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.neroxx08.neardrop.ui.theme.AppTheme

/**
 * Switches the launcher icon alias so the icon uses the real accent color of
 * the applied theme. Each theme has its own activity-alias in the manifest.
 *
 * Android keeps the enabled/disabled state of a component across app updates:
 * an alias that an older version disabled stays disabled even when the new
 * manifest says enabled. So alias names must never be reused after a rename,
 * and the wanted alias is always enabled before the others are disabled.
 */
object LauncherIcon {
    /** The only alias enabled in the manifest; the others default to disabled. */
    private const val DEFAULT_ALIAS = "IconOcean"

    private fun aliasFor(theme: AppTheme): String = when (theme) {
        AppTheme.Ocean -> "IconOcean"
        AppTheme.Violet -> "IconViolet"
        AppTheme.Emerald -> "IconEmerald"
        AppTheme.Sunset -> "IconSunset"
        AppTheme.Rose -> "IconRose"
        AppTheme.Amber -> "IconAmber"
        AppTheme.Mint -> "IconMint"
        AppTheme.Indigo -> "IconIndigo"
    }

    private fun isEnabled(pm: PackageManager, component: ComponentName): Boolean =
        when (pm.getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
            // No explicit state yet: the manifest decides.
            else -> component.className.endsWith(".$DEFAULT_ALIAS")
        }

    /**
     * Shows the alias of [theme] and hides the other ones.
     *
     * The wanted alias is enabled first, so the app never ends up with no
     * launcher entry. When [keepCurrent] is true, aliases that are enabled
     * right now stay enabled: this is used while the app is in the foreground,
     * because disabling the alias that started the task closes the task. The
     * next call from the background cleans them up.
     *
     * Returns true when at least one alias changed.
     */
    fun apply(context: Context, theme: AppTheme, keepCurrent: Boolean = false): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        var changed = false
        val wanted = ComponentName(pkg, "$pkg.${aliasFor(theme)}")
        val others = AppTheme.entries
            .filter { it != theme }
            .map { ComponentName(pkg, "$pkg.${aliasFor(it)}") }

        fun set(component: ComponentName, enabled: Boolean) {
            val state = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) == state) return
            try {
                pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                changed = true
            } catch (_: Throwable) {
            }
        }

        // Enable the wanted alias first: there is always a launcher entry.
        set(wanted, true)
        others.forEach { component ->
            if (keepCurrent && isEnabled(pm, component)) return@forEach
            set(component, false)
        }
        return changed
    }
}
