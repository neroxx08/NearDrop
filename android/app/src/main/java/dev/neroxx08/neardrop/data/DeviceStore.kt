package dev.neroxx08.neardrop.data

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * A device known to this phone.
 *
 * - [trusted] devices are on the incoming whitelist: they can send files
 *   without asking. [incomingToken] is the token this phone issued to them.
 * - [blocked] devices are on the incoming blacklist: every incoming transfer
 *   is refused.
 * - [token] is the token a receiver issued to us (PC trust token or Android
 *   trust token) so we can upload directly next time.
 * - [sessionToken] is the short-lived discovery / NFC token used to ask a
 *   device for permission (Android receivers only).
 */
data class Device(
    val id: String,
    val name: String,
    val kind: String = "pc",
    val host: String? = null,
    val port: Int = 8787,
    val token: String? = null,
    val sessionToken: String? = null,
    val incomingToken: String? = null,
    val trusted: Boolean = false,
    val blocked: Boolean = false,
    val addedAt: Long = 0L,
    val lastSeen: Long = 0L,
) {
    /** True when we can upload directly with a token issued by this device. */
    val isPaired: Boolean
        get() = !host.isNullOrBlank() && !token.isNullOrBlank()

    val isTrusted: Boolean get() = trusted && !blocked
    val isBlocked: Boolean get() = blocked
    val canSend: Boolean get() = !blocked && !host.isNullOrBlank()
}

/**
 * Local settings for NearDrop: the name of this phone, its stable id, known
 * devices (trusted whitelist, blocked blacklist, send destinations) and the
 * current destination. Stored in SharedPreferences.
 *
 * Storage version 2 resets the old 1.0 "paired" device list once: trust is a
 * new model and old entries are not migrated.
 */
class DeviceStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("neardrop", Context.MODE_PRIVATE)

    init {
        if (prefs.getInt(KEY_SCHEMA, 1) < SCHEMA_VERSION) {
            prefs.edit()
                .remove(KEY_DEVICES)
                .remove(KEY_DESTINATION)
                .putInt(KEY_SCHEMA, SCHEMA_VERSION)
                .apply()
        }
    }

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
        get() = synchronized(this) {
            val stored = prefs.getString(KEY_PHONE_ID, null)
            if (!stored.isNullOrBlank()) return stored
            val fresh = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_PHONE_ID, fresh).apply()
            fresh
        }

    var destinationId: String?
        get() = prefs.getString(KEY_DESTINATION, null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove(KEY_DESTINATION) else editor.putString(KEY_DESTINATION, value)
            editor.apply()
        }

    @Synchronized
    fun devices(): List<Device> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = item.optString("name").takeIf { it.isNotBlank() } ?: "Device"
                Device(
                    id = id,
                    name = name.take(48),
                    kind = item.optString("kind").ifBlank { "pc" }.take(16),
                    host = item.optNullableString("host"),
                    port = item.optInt("port", 8787).takeIf { it in 1..65535 } ?: 8787,
                    token = item.optNullableString("token"),
                    sessionToken = item.optNullableString("session_token"),
                    incomingToken = item.optNullableString("incoming_token"),
                    trusted = item.optBoolean("trusted", false),
                    blocked = item.optBoolean("blocked", false),
                    addedAt = item.optLong("added_at", 0L),
                    lastSeen = item.optLong("last_seen", 0L),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveDevices(devices: List<Device>) {
        writeDevices(devices)
    }

    /** Devices the user can pick as a send destination. */
    @Synchronized
    fun destinations(): List<Device> = devices().filter { it.canSend }

    /** Incoming whitelist. */
    @Synchronized
    fun trusted(): List<Device> = devices().filter { it.trusted && !it.blocked }

    /** Incoming blacklist. */
    @Synchronized
    fun blocked(): List<Device> = devices().filter { it.blocked }

    @Synchronized
    fun find(id: String): Device? = devices().firstOrNull { it.id == id }

    @Synchronized
    fun findByIncomingToken(token: String): Device? {
        if (token.isBlank()) return null
        return devices().firstOrNull { it.trusted && !it.blocked && it.incomingToken == token }
    }

    @Synchronized
    fun isTrusted(id: String): Boolean =
        devices().any { it.id == id && it.trusted && !it.blocked }

    @Synchronized
    fun isBlocked(id: String): Boolean =
        devices().any { it.id == id && it.blocked }

    /**
     * Adds or updates a device without changing its trusted/blocked flags.
     * Keeps known host/port/tokens when the incoming object has none.
     */
    @Synchronized
    fun remember(device: Device): Device {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == device.id }
        val existing = list.getOrNull(index)
        val now = System.currentTimeMillis()
        val merged = if (existing == null) {
            device.copy(
                name = device.name.trim().take(48).ifBlank { "Device" },
                kind = device.kind.ifBlank { "pc" },
                addedAt = if (device.addedAt > 0) device.addedAt else now,
                lastSeen = if (device.lastSeen > 0) device.lastSeen else now,
            )
        } else {
            existing.copy(
                name = device.name.trim().take(48).ifBlank { existing.name },
                kind = device.kind.ifBlank { existing.kind },
                host = device.host ?: existing.host,
                port = if (device.host != null) device.port else existing.port,
                token = device.token?.takeIf { it.isNotBlank() } ?: existing.token,
                sessionToken = device.sessionToken?.takeIf { it.isNotBlank() } ?: existing.sessionToken,
                incomingToken = existing.incomingToken,
                trusted = existing.trusted,
                blocked = existing.blocked,
                addedAt = existing.addedAt.takeIf { it > 0 } ?: now,
                lastSeen = now,
            )
        }
        if (index >= 0) list[index] = merged else list.add(merged)
        writeDevices(list)
        return merged
    }

    /** Adds or updates a device and makes it the current send destination. */
    @Synchronized
    fun saveDestination(device: Device): Device {
        val saved = remember(device)
        destinationId = saved.id
        return saved
    }

    /** Saves the token a receiver issued to us so future sends go directly. */
    @Synchronized
    fun savePeerToken(device: Device, token: String): Device {
        if (token.isBlank()) return device
        return remember(device.copy(token = token))
    }

    @Synchronized
    fun clearPeerToken(id: String) {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = list[index]
        if (current.token != null) {
            list[index] = current.copy(token = null)
            writeDevices(list)
        }
    }

    @Synchronized
    fun rename(id: String, name: String) {
        val clean = name.trim().take(48)
        if (clean.isEmpty()) return
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = list[index]
        if (current.name != clean) {
            list[index] = current.copy(name = clean)
            writeDevices(list)
        }
    }

    /** Adds a device to the incoming whitelist (issues a trust token if needed). */
    @Synchronized
    fun trust(device: Device): Device {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == device.id }
        val existing = list.getOrNull(index)
        val now = System.currentTimeMillis()
        val base = existing ?: device
        val cleanName = device.name.trim().take(48).takeIf { it.isNotBlank() }
            ?: existing?.name?.takeIf { it.isNotBlank() }
            ?: "Device"
        val cleanKind = device.kind.ifBlank { existing?.kind ?: "pc" }
        val token = existing?.incomingToken?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val merged = base.copy(
            name = cleanName,
            kind = cleanKind,
            host = device.host ?: existing?.host,
            port = if (device.host != null) device.port else existing?.port ?: device.port,
            token = existing?.token ?: device.token,
            sessionToken = device.sessionToken?.takeIf { it.isNotBlank() } ?: existing?.sessionToken,
            incomingToken = token,
            trusted = true,
            blocked = false,
            addedAt = existing?.addedAt?.takeIf { it > 0 } ?: now,
            lastSeen = now,
        )
        if (index >= 0) list[index] = merged else list.add(merged)
        writeDevices(list)
        return merged
    }

    /** Adds a device to the incoming blacklist. */
    @Synchronized
    fun block(device: Device): Device {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == device.id }
        val existing = list.getOrNull(index)
        val now = System.currentTimeMillis()
        val base = existing ?: device
        val cleanName = device.name.trim().take(48).takeIf { it.isNotBlank() }
            ?: existing?.name?.takeIf { it.isNotBlank() }
            ?: "Device"
        val cleanKind = device.kind.ifBlank { existing?.kind ?: "pc" }
        val merged = base.copy(
            name = cleanName,
            kind = cleanKind,
            host = device.host ?: existing?.host,
            port = if (device.host != null) device.port else existing?.port ?: device.port,
            token = existing?.token ?: device.token,
            sessionToken = device.sessionToken?.takeIf { it.isNotBlank() } ?: existing?.sessionToken,
            incomingToken = null,
            trusted = false,
            blocked = true,
            addedAt = existing?.addedAt?.takeIf { it > 0 } ?: now,
            lastSeen = now,
        )
        if (index >= 0) list[index] = merged else list.add(merged)
        writeDevices(list)
        if (destinationId == device.id) {
            val next = list.firstOrNull { it.canSend }
            destinationId = next?.id
        }
        return merged
    }

    @Synchronized
    fun untrust(id: String): Boolean {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return false
        val current = list[index]
        if (!current.trusted) return false
        val updated = current.copy(trusted = false, incomingToken = null)
        if (updated.host.isNullOrBlank() && !updated.blocked && updated.token.isNullOrBlank()) {
            list.removeAt(index)
        } else {
            list[index] = updated
        }
        writeDevices(list)
        return true
    }

    @Synchronized
    fun unblock(id: String): Boolean {
        val list = devices().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return false
        val current = list[index]
        if (!current.blocked) return false
        val updated = current.copy(blocked = false)
        if (updated.host.isNullOrBlank() && !updated.trusted && updated.token.isNullOrBlank()) {
            list.removeAt(index)
        } else {
            list[index] = updated
        }
        writeDevices(list)
        return true
    }

    @Synchronized
    fun removeDevice(id: String): Boolean {
        val list = devices().toMutableList()
        val removed = list.removeAll { it.id == id }
        if (removed) writeDevices(list)
        if (destinationId == id) {
            destinationId = list.firstOrNull { it.canSend }?.id
        }
        return removed
    }

    @Synchronized
    fun destination(): Device? {
        val id = destinationId ?: return null
        return devices().firstOrNull { it.id == id && it.canSend }
    }

    private fun writeDevices(devices: List<Device>) {
        val array = JSONArray()
        devices.forEach { device ->
            array.put(
                JSONObject()
                    .put("id", device.id)
                    .put("name", device.name)
                    .put("kind", device.kind)
                    .put("host", device.host ?: JSONObject.NULL)
                    .put("port", device.port)
                    .put("token", device.token ?: JSONObject.NULL)
                    .put("session_token", device.sessionToken ?: JSONObject.NULL)
                    .put("incoming_token", device.incomingToken ?: JSONObject.NULL)
                    .put("trusted", device.trusted)
                    .put("blocked", device.blocked)
                    .put("added_at", device.addedAt)
                    .put("last_seen", device.lastSeen),
            )
        }
        prefs.edit().putString(KEY_DEVICES, array.toString()).apply()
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

    @Synchronized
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

    /** Android's optString turns JSON null into the literal string "null". */
    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun defaultName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isBlank()) "My phone" else model.replace('_', ' ').take(32)
    }

    companion object {
        private const val SCHEMA_VERSION = 2
        private const val KEY_SCHEMA = "storage_schema"
        private const val KEY_THIS_NAME = "this_device_name"
        private const val KEY_PHONE_ID = "phone_id"
        private const val KEY_DEVICES = "devices"
        private const val KEY_DESTINATION = "destination_id"
        private const val KEY_SENT = "sent_history"
    }
}
