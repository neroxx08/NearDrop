package dev.neroxx08.neardrop.airdrop

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One nearby Apple device, seen through its Bluetooth Continuity adverts.
 *
 * AirDrop detection is read-only: stock Android gives apps no access to
 * Apple's AWDL link, so NearDrop can list the device but cannot send to it.
 */
data class AirDropDevice(
    val id: String,
    val airDropReceiving: Boolean,
    val airDropSharing: Boolean,
    val activity: Int?,
    val wifiOn: Boolean?,
    val rssi: Int,
    val lastSeen: Long,
    val lastSharing: Long,
) {
    /** True when the device says it can take an AirDrop. */
    val visible: Boolean get() = airDropReceiving || airDropSharing

    /** 0 = right next to you, 1 = close, 2 = nearby. */
    val proximity: Int
        get() = when {
            rssi >= -60 -> 0
            rssi >= -78 -> 1
            else -> 2
        }

    val activityLabel: String?
        get() = when (activity) {
            0x01 -> "Reporting off"
            0x03 -> "Idle"
            0x05 -> "Audio playing"
            0x07 -> "Screen on"
            0x09 -> "Video playing"
            0x0A -> "Watch unlocked"
            0x0D -> "Driving"
            0x0E -> "On a call"
            else -> null
        }
}

/** What one Apple Continuity manufacturer advertisement tells us. */
data class AppleContinuityAd(
    val nearbyInfo: Boolean = false,
    val airDropReceiving: Boolean = false,
    val airDropSharing: Boolean = false,
    val handoff: Boolean = false,
    val activity: Int? = null,
    val wifiOn: Boolean? = null,
) {
    val relevant: Boolean get() = nearbyInfo || airDropSharing || handoff
}

/**
 * Parser for Apple Continuity Bluetooth advertisements (company ID 0x004C).
 * The data is a list of type, length, value records:
 * - 0x05 AirDrop: an Apple device is sharing or browsing AirDrop;
 * - 0x10 Nearby Info: sent all the time by iPhone, iPad and Mac. Byte 0 high
 *   nibble holds the status flags (bit 0x04 = AirDrop receiving is enabled),
 *   low nibble holds the activity. Byte 1 bit 0x04 = Wi-Fi is on;
 * - 0x0C Handoff: another Apple device advert.
 * AirPods and other audio accessories (0x07) are ignored.
 */
object AppleContinuity {
    const val COMPANY_ID = 0x004C

    fun parse(data: ByteArray?): AppleContinuityAd? {
        if (data == null || data.size < 2) return null
        var info = AppleContinuityAd()
        var index = 0
        while (index + 1 < data.size) {
            val type = data[index].toInt() and 0xFF
            val length = data[index + 1].toInt() and 0xFF
            val start = index + 2
            if (start + length > data.size) break
            when (type) {
                0x05 -> info = info.copy(airDropSharing = true)
                0x0C -> info = info.copy(handoff = true)
                0x10 -> {
                    if (length >= 1) {
                        val first = data[start].toInt() and 0xFF
                        val flags = first ushr 4
                        val dataFlags = if (length >= 2) data[start + 1].toInt() and 0xFF else 0
                        info = info.copy(
                            nearbyInfo = true,
                            airDropReceiving = (flags and 0x04) != 0,
                            activity = first and 0x0F,
                            wifiOn = if (length >= 2) (dataFlags and 0x04) != 0 else null,
                        )
                    }
                }
            }
            index = start + length
        }
        return if (info.relevant) info else null
    }
}

/**
 * Scans Bluetooth Low Energy for Apple Continuity adverts while the Send tab
 * is open. Updates [devices] as adverts arrive and drops devices that have
 * not been seen for [STALE_MS].
 */
class AirDropScanner(context: Context) {
    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val known = LinkedHashMap<String, AirDropDevice>()
    private var callback: ScanCallback? = null
    private var scanning = false

    /** Nearby Apple devices, AirDrop-enabled and closest first. */
    val devices = mutableStateListOf<AirDropDevice>()

    var scanError by mutableStateOf(false)
        private set

    val supported: Boolean
        get() = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            adapter != null

    val enabled: Boolean
        get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    private val adapter: BluetoothAdapter?
        get() = runCatching { bluetoothManager?.adapter }.getOrNull()

    /** Runtime permissions needed for a BLE scan on this Android version. */
    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun hasPermission(): Boolean = requiredPermissions().all { permission ->
        runCatching {
            appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun start() {
        if (scanning || !supported || !enabled || !hasPermission()) return
        val scanner = runCatching { adapter?.bluetoothLeScanner }.getOrNull() ?: return
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>?) {
                results?.forEach(::handleResult)
            }

            override fun onScanFailed(errorCode: Int) {
                scanning = false
                callback = null
                scanError = true
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0L)
            .build()
        runCatching { scanner.startScan(null, settings, cb) }
            .onSuccess {
                callback = cb
                scanning = true
                scanError = false
            }
            .onFailure { scanError = true }
    }

    fun stop() {
        val cb = callback
        callback = null
        scanning = false
        if (cb != null) {
            runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
        }
    }

    private fun handleResult(result: ScanResult) {
        val data = result.scanRecord?.getManufacturerSpecificData(AppleContinuity.COMPANY_ID)
            ?: return
        val address = runCatching { result.device.address }.getOrNull() ?: return
        ingest(address, data, result.rssi)
    }

    /** Feeds one manufacturer advertisement (without the company ID) into the list. */
    fun ingest(address: String, manufacturerData: ByteArray, rssi: Int) {
        val ad = AppleContinuity.parse(manufacturerData) ?: return
        val now = SystemClock.elapsedRealtime()
        val previous = known[address]
        val sharing = ad.airDropSharing ||
            (previous != null && previous.lastSharing > 0 && now - previous.lastSharing <= SHARING_HOLD_MS)
        val merged = AirDropDevice(
            id = address,
            airDropReceiving = if (ad.nearbyInfo) ad.airDropReceiving else previous?.airDropReceiving ?: false,
            airDropSharing = sharing,
            activity = if (ad.nearbyInfo) ad.activity else previous?.activity,
            wifiOn = if (ad.nearbyInfo) ad.wifiOn else previous?.wifiOn,
            rssi = rssi,
            lastSeen = now,
            lastSharing = if (ad.airDropSharing) now else previous?.lastSharing ?: 0L,
        )
        known[address] = merged
        publish()
    }

    /** Forgets devices that have been silent for too long and updates flags. */
    fun prune() {
        val now = SystemClock.elapsedRealtime()
        val removed = known.entries.removeAll { now - it.value.lastSeen > STALE_MS }
        val expiredSharing = devices.any { device ->
            device.airDropSharing && (device.lastSharing <= 0 || now - device.lastSharing > SHARING_HOLD_MS)
        }
        if (removed || expiredSharing) publish()
    }

    private fun publish() {
        val now = SystemClock.elapsedRealtime()
        val list = known.values
            .filter { now - it.lastSeen <= STALE_MS }
            .map { device ->
                if (device.airDropSharing && now - device.lastSharing > SHARING_HOLD_MS) {
                    device.copy(airDropSharing = false)
                } else {
                    device
                }
            }
            .sortedWith(
                compareByDescending<AirDropDevice> { it.visible }
                    .thenByDescending { it.rssi },
            )
        devices.clear()
        devices.addAll(list)
    }

    private companion object {
        const val STALE_MS = 15_000L
        const val SHARING_HOLD_MS = 8_000L
    }
}
