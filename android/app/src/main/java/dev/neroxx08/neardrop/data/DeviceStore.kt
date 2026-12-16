package dev.neroxx08.neardrop.data

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Device(
    val id: String,
    val name: String,
    val host: String? = null,
    val port: Int = 8787,
    val token: String? = null,
) {
    val isPaired: Boolean
        get() = !host.isNullOrBlank() && !token.isNullOrBlank()
}

/**
 * Local settings for NearDrop: the name of this phone, its stable id, the
 * paired devices (address + token) and the current destination.
 * Stored in SharedPreferences.
 */
class DeviceStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("neardrop", Context.MODE_PRIVATE)

    var thisDeviceName: String
        get() = prefs.getString(KEY_THIS_NAME, null)?.takeIf { it.isNotBlank() } ?: defaultName()
        set(value) {
            val name = value.trim().take(32)
            if (name.isEmpty()) {
                prefs.edit().remove(KEY_THIS_NAME).apply()
            } else {
                prefs.edit().putString(KEY_THIS_NAME, name).apply()
            }
        }

    val phoneId: String
        get() {
            val stored = prefs.getString(KEY_PHONE_ID, null)
            if (!stored.isNullOrBlank()) return stored
            val fresh = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_PHONE_ID, fresh).apply()
            return fresh
        }

    var destinationId: String?
        get() = prefs.getString(KEY_DESTINATION, null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove(KEY_DESTINATION) else editor.putString(KEY_DESTINATION, value)
            editor.apply()
        }

    fun devices(): List<Device> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val host = item.optString("host").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val token = item.optString("token").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Device(
                    id = id,
                    name = name.take(32),
                    host = host,
                    port = item.optInt("port", 8787),
                    token = token,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveDevices(devices: List<Device>) {
        val array = JSONArray()
        devices.forEach { device ->
            array.put(
                JSONObject()
                    .put("id", device.id)
                    .put("name", device.name)
                    .put("host", device.host)
                    .put("port", device.port)
                    .put("token", device.token),
            )
        }
        prefs.edit().putString(KEY_DEVICES, array.toString()).apply()
    }

    fun destination(): Device? {
        val id = destinationId ?: return null
        return devices().firstOrNull { it.id == id }
    }

    data class SentEntry(
        val name: String,
        val to: String,
        val size: Long,
        val at: Long,
        val count: Int = 1,
    )

    fun sentHistory(): List<SentEntry> {
        val raw = prefs.getString(KEY_SENT, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                SentEntry(
                    name = name,
                    to = item.optString("to"),
                    size = item.optLong("size"),
                    at = item.optLong("at"),
                    count = item.optInt("count", 1),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addSent(entries: List<SentEntry>) {
        if (entries.isEmpty()) return
        val merged = (entries + sentHistory()).take(24)
        val array = JSONArray()
        merged.forEach { entry ->
            array.put(
                JSONObject()
                    .put("name", entry.name)
                    .put("to", entry.to)
                    .put("size", entry.size)
                    .put("at", entry.at)
                    .put("count", entry.count),
            )
        }
        prefs.edit().putString(KEY_SENT, array.toString()).apply()
    }

    private fun defaultName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isBlank()) "My phone" else model.replace('_', ' ').take(32)
    }

    companion object {
        private const val KEY_THIS_NAME = "this_device_name"
        private const val KEY_PHONE_ID = "phone_id"
        private const val KEY_DEVICES = "devices"
        private const val KEY_DESTINATION = "destination_id"
        private const val KEY_SENT = "sent_history"
    }
}
