package dev.neroxx08.neardrop.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.view.Display
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.data.AppSettings
import kotlin.math.roundToInt

/** One capability found on this device during the device check. */
data class CapabilityCheck(
    val id: String,
    val label: String,
    val ok: Boolean,
    val optional: Boolean = true,
    val detail: String,
)

/** Full result of a device check: what works and which protocols nearDrop can use. */
data class DeviceCapabilities(
    val items: List<CapabilityCheck>,
    val protocols: List<String>,
)

/**
 * Detects the capabilities of this phone so NearDrop uses only the protocols
 * the hardware supports (Wi-Fi, NFC tap, Wi-Fi Direct, haptics, background).
 */
object DeviceCapabilitiesDetector {
    /** Ordered checks shown one by one on the loading screen. */
    val checkIds = listOf(
        "wifi",
        "wifi_direct",
        "nfc",
        "haptics",
        "background",
        "battery",
        "storage",
        "display",
    )

    fun hasWifiDirect(context: Context): Boolean {
        val pm = context.packageManager
        val p2p = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager ?: return false
        return pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT) && p2p != null
    }

    fun hasNfc(context: Context): Boolean = NfcAdapter.getDefaultAdapter(context) != null

    fun check(context: Context, id: String): CapabilityCheck = when (id) {
        "wifi" -> {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            when {
                wm == null -> CapabilityCheck(
                    id = id,
                    label = "Wi-Fi",
                    ok = false,
                    optional = false,
                    detail = "No Wi-Fi hardware found.",
                )
                wm.isWifiEnabled -> CapabilityCheck(
                    id = id,
                    label = "Wi-Fi",
                    ok = true,
                    optional = false,
                    detail = "On — nearby PCs and phones on the same network.",
                )
                else -> CapabilityCheck(
                    id = id,
                    label = "Wi-Fi",
                    ok = false,
                    optional = false,
                    detail = "Available, but Wi-Fi is off. Turn it on to send.",
                )
            }
        }
        "wifi_direct" -> {
            if (hasWifiDirect(context)) {
                CapabilityCheck(
                    id = id,
                    label = "Wi-Fi Direct",
                    ok = true,
                    detail = "Supported — connect two phones without a shared Wi-Fi (Experimental).",
                )
            } else {
                CapabilityCheck(
                    id = id,
                    label = "Wi-Fi Direct",
                    ok = false,
                    detail = "Not supported on this phone. Wi-Fi sending still works.",
                )
            }
        }
        "nfc" -> {
            val adapter = NfcAdapter.getDefaultAdapter(context)
            when {
                adapter == null -> CapabilityCheck(
                    id = id,
                    label = "NFC",
                    ok = false,
                    detail = "Not available on this phone. Tap to share is hidden.",
                )
                adapter.isEnabled -> CapabilityCheck(
                    id = id,
                    label = "NFC",
                    ok = true,
                    detail = "Ready — tap two phones back to back to share.",
                )
                else -> CapabilityCheck(
                    id = id,
                    label = "NFC",
                    ok = false,
                    detail = "Present, but NFC is off. Turn it on to use Tap to share.",
                )
            }
        }
        "haptics" -> {
            if (AppSettings.hapticsSupported) {
                CapabilityCheck(
                    id = id,
                    label = "Haptics",
                    ok = true,
                    detail = "Precise haptics available for buttons and gestures.",
                )
            } else {
                CapabilityCheck(
                    id = id,
                    label = "Haptics",
                    ok = false,
                    detail = "Classic vibrator only. Soft haptics stay off.",
                )
            }
        }
        "background" -> {
            val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (allowed) {
                CapabilityCheck(
                    id = id,
                    label = "Background receiving",
                    ok = true,
                    detail = "Notifications allowed — receiving can stay active.",
                )
            } else {
                CapabilityCheck(
                    id = id,
                    label = "Background receiving",
                    ok = false,
                    detail = "Notifications not allowed yet. Allow them in Settings → Permissions.",
                )
            }
        }
        "battery" -> {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val free = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            if (free) {
                CapabilityCheck(
                    id = id,
                    label = "Battery",
                    ok = true,
                    detail = "Unrestricted — Android will not pause background receiving.",
                )
            } else {
                CapabilityCheck(
                    id = id,
                    label = "Battery",
                    ok = false,
                    detail = "Optimized — Android may pause background receiving.",
                )
            }
        }
        "storage" -> CapabilityCheck(
            id = id,
            label = "Storage",
            ok = true,
            detail = "Folders and archives up to 8 GiB are supported.",
        )
        "display" -> {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val rate = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
            CapabilityCheck(
                id = id,
                label = "Display",
                ok = true,
                detail = "${rate.roundToInt()} Hz screen — animations follow your phone.",
            )
        }
        else -> CapabilityCheck(id = id, label = id, ok = false, detail = "Unknown check.")
    }

    /** Protocols NearDrop can use on this phone, based on the finished checks. */
    fun protocols(items: List<CapabilityCheck>): List<String> {
        val ok = items.filter { it.ok }.map { it.id }.toSet()
        return buildList {
            add("Wi-Fi (same network)")
            if ("nfc" in ok) add("NFC tap")
            if ("wifi_direct" in ok) add("Wi-Fi Direct (experimental)")
            add("PC clipboard (Send text)")
        }
    }

    fun detectAll(context: Context): DeviceCapabilities {
        val items = checkIds.map { check(context, it) }
        return DeviceCapabilities(items = items, protocols = protocols(items))
    }
}
