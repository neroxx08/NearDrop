package dev.neroxx08.neardrop.clipboard

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Shared state between the background clipboard service and the UI.
 * Stored in its own SharedPreferences file; never contains passwords or tokens.
 */
object ClipPrefs {
    const val PREFS = "neardrop_clip"

    private const val KEY_STATE = "state"
    private const val KEY_MESSAGE = "message"
    private const val KEY_LAST_SYNC = "last_sync_at"
    private const val KEY_LAST_PC_SEQ = "last_pc_seq"
    private const val KEY_LAST_PC_TEXT = "last_pc_text"
    private const val KEY_LAST_PHONE_TEXT = "last_phone_text"
    private const val KEY_LAST_PC_AT = "last_pc_at"
    private const val KEY_LAST_PC_FROM = "last_pc_from"
    private const val KEY_DEVICE_ID = "device_id"

    const val STATE_OFF = "off"
    const val STATE_ON = "on"
    const val STATE_SYNCED = "synced"
    const val STATE_SYNCING = "syncing"
    const val STATE_SCREEN_OFF = "screen_off"
    const val STATE_NO_DEVICE = "no_device"
    const val STATE_OFFLINE = "offline"
    const val STATE_ERROR = "error"

    data class Status(
        val enabled: Boolean,
        val state: String,
        val message: String,
        val lastSyncAt: Long,
        val lastPcSeq: Int,
        val lastPcAt: Long,
        val lastPcFrom: String,
        val lastPcPreview: String,
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean {
        val component = ComponentName(context.packageName, ClipboardAccessibilityService::class.java.name)
        val enabled = try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
        } catch (_: Throwable) {
            ""
        }
        val flat = component.flattenToString()
        val short = component.flattenToShortString()
        return enabled.split(':').any {
            it.equals(flat, ignoreCase = true) || it.equals(short, ignoreCase = true)
        }
    }

    fun status(context: Context): Status {
        val enabled = isEnabled(context)
        val p = prefs(context)
        val state = if (enabled) p.getString(KEY_STATE, STATE_ON) ?: STATE_ON else STATE_OFF
        val message = if (enabled) p.getString(KEY_MESSAGE, "") ?: "" else "Clipboard sync is off"
        return Status(
            enabled = enabled,
            state = state,
            message = message,
            lastSyncAt = p.getLong(KEY_LAST_SYNC, 0L),
            lastPcSeq = p.getInt(KEY_LAST_PC_SEQ, -1),
            lastPcAt = p.getLong(KEY_LAST_PC_AT, 0L),
            lastPcFrom = p.getString(KEY_LAST_PC_FROM, "") ?: "",
            lastPcPreview = (p.getString(KEY_LAST_PC_TEXT, "") ?: "").take(160),
        )
    }

    fun setStatus(context: Context, state: String, message: String, syncedAt: Long = 0L) {
        val p = prefs(context)
        val previousState = p.getString(KEY_STATE, "") ?: ""
        val previousMessage = p.getString(KEY_MESSAGE, "") ?: ""
        if (previousState == state && previousMessage == message && syncedAt == 0L) return
        val editor = p.edit().putString(KEY_STATE, state).putString(KEY_MESSAGE, message)
        if (syncedAt > 0L) editor.putLong(KEY_LAST_SYNC, syncedAt)
        editor.apply()
    }

    fun lastPcSeq(context: Context): Int = prefs(context).getInt(KEY_LAST_PC_SEQ, -1)

    fun lastPcText(context: Context): String = prefs(context).getString(KEY_LAST_PC_TEXT, "") ?: ""

    fun lastPhoneText(context: Context): String = prefs(context).getString(KEY_LAST_PHONE_TEXT, "") ?: ""

    fun resetForDevice(context: Context, deviceId: String) {
        prefs(context).edit()
            .putString(KEY_DEVICE_ID, deviceId)
            .putInt(KEY_LAST_PC_SEQ, -1)
            .putString(KEY_LAST_PC_TEXT, "")
            .putString(KEY_LAST_PHONE_TEXT, "")
            .apply()
    }

    fun lastDeviceId(context: Context): String = prefs(context).getString(KEY_DEVICE_ID, "") ?: ""

    /** PC clipboard text was applied to the phone (or is already the same). */
    fun markPcApplied(context: Context, seq: Int, text: String, at: Long, from: String) {
        val now = System.currentTimeMillis()
        prefs(context).edit()
            .putInt(KEY_LAST_PC_SEQ, seq)
            .putString(KEY_LAST_PC_TEXT, text)
            .putString(KEY_LAST_PHONE_TEXT, text)
            .putLong(KEY_LAST_PC_AT, at)
            .putString(KEY_LAST_PC_FROM, from)
            .putString(KEY_STATE, STATE_SYNCED)
            .putString(KEY_MESSAGE, if (from.equals("PC", true)) "Synced from PC" else "Synced from $from")
            .putLong(KEY_LAST_SYNC, now)
            .apply()
    }

    /** Phone clipboard text was pushed to the PC. */
    fun markPhonePushed(context: Context, seq: Int, text: String) {
        val now = System.currentTimeMillis()
        prefs(context).edit()
            .putInt(KEY_LAST_PC_SEQ, seq)
            .putString(KEY_LAST_PC_TEXT, text)
            .putString(KEY_LAST_PHONE_TEXT, text)
            .putLong(KEY_LAST_PC_AT, now)
            .putString(KEY_LAST_PC_FROM, "Phone")
            .putString(KEY_STATE, STATE_SYNCED)
            .putString(KEY_MESSAGE, "Synced to PC")
            .putLong(KEY_LAST_SYNC, now)
            .apply()
    }

    /** UI copied a PC item to the phone: remember it so the service does not send it back. */
    fun markLocalCopy(context: Context, text: String) {
        prefs(context).edit().putString(KEY_LAST_PHONE_TEXT, text).apply()
    }

    fun setPcCache(context: Context, seq: Int, text: String, at: Long, from: String) {
        prefs(context).edit()
            .putInt(KEY_LAST_PC_SEQ, seq)
            .putString(KEY_LAST_PC_TEXT, text)
            .putLong(KEY_LAST_PC_AT, at)
            .putString(KEY_LAST_PC_FROM, from)
            .apply()
    }
}
