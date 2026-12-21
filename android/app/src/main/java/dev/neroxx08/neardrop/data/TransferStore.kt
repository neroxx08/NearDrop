package dev.neroxx08.neardrop.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One finished transfer kept in the local history. */
data class TransferHistoryEntry(
    val id: String,
    val name: String,
    val size: Long,
    val deviceName: String,
    val direction: String,
    val ok: Boolean,
    val at: Long,
)

/**
 * Local transfer state: a short history of sent and received files and the
 * resume hints for interrupted uploads. Stored in its own SharedPreferences
 * file ("neardrop_transfers") so clearing it never touches identity, devices
 * or app settings. Corrupt data is ignored, never thrown.
 */
object TransferStore {
    private const val PREFS = "neardrop_transfers"
    private const val KEY_HISTORY = "history"
    private const val KEY_RESUME = "resume_hints"
    private const val MAX_HISTORY = 100
    private val lock = Any()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun history(context: Context): List<TransferHistoryEntry> = synchronized(lock) {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        try {
            val array = JSONArray(raw)
            val out = ArrayList<TransferHistoryEntry>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                out.add(
                    TransferHistoryEntry(
                        id = id,
                        name = item.optString("name").take(160),
                        size = item.optLong("size", 0L).coerceAtLeast(0L),
                        deviceName = item.optString("device").take(64),
                        direction = if (item.optString("direction") == "received") "received" else "sent",
                        ok = item.optBoolean("ok", true),
                        at = item.optLong("at", 0L),
                    ),
                )
            }
            out.sortedByDescending { it.at }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addHistory(context: Context, entry: TransferHistoryEntry) {
        synchronized(lock) {
            val current = history(context).toMutableList()
            current.removeAll { it.id == entry.id }
            current.add(0, entry)
            val trimmed = current.sortedByDescending { it.at }.take(MAX_HISTORY)
            val array = JSONArray()
            for (item in trimmed) {
                array.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("name", item.name)
                        .put("size", item.size)
                        .put("device", item.deviceName)
                        .put("direction", item.direction)
                        .put("ok", item.ok)
                        .put("at", item.at),
                )
            }
            runCatching {
                prefs(context).edit().putString(KEY_HISTORY, array.toString()).apply()
            }
        }
    }

    fun clearHistory(context: Context) {
        synchronized(lock) {
            runCatching { prefs(context).edit().remove(KEY_HISTORY).apply() }
        }
    }

    private fun hints(context: Context): JSONObject = synchronized(lock) {
        val raw = prefs(context).getString(KEY_RESUME, null) ?: return JSONObject()
        try {
            JSONObject(raw)
        } catch (_: Throwable) {
            JSONObject()
        }
    }

    /** Last known byte offset for an interrupted upload, or 0 when there is none. */
    fun resumeHint(context: Context, key: String): Long {
        if (key.isBlank()) return 0L
        return synchronized(lock) {
            val all = hints(context)
            all.optLong(key, 0L).coerceAtLeast(0L)
        }
    }

    fun setResumeHint(context: Context, key: String, offset: Long) {
        if (key.isBlank()) return
        synchronized(lock) {
            val all = hints(context)
            if (offset <= 0L) all.remove(key) else runCatching { all.put(key, offset) }
            runCatching {
                prefs(context).edit().putString(KEY_RESUME, all.toString()).apply()
            }
        }
    }

    fun clearResumeHint(context: Context, key: String) {
        if (key.isBlank()) return
        synchronized(lock) {
            val all = hints(context)
            if (!all.has(key)) return
            all.remove(key)
            runCatching {
                if (all.length() == 0) {
                    prefs(context).edit().remove(KEY_RESUME).apply()
                } else {
                    prefs(context).edit().putString(KEY_RESUME, all.toString()).apply()
                }
            }
        }
    }

    fun clearAllResumeHints(context: Context) {
        synchronized(lock) {
            runCatching { prefs(context).edit().remove(KEY_RESUME).apply() }
        }
    }

    /** Number of interrupted uploads that can still be resumed. */
    fun resumeCount(context: Context): Int = synchronized(lock) {
        val all = hints(context)
        var count = 0
        for (index in 0 until all.length()) {
            val key = all.names()?.optString(index) ?: continue
            if (all.optLong(key, 0L) > 0L) count += 1
        }
        count
    }

    /** Sum of the saved resume offsets, in bytes (only for display). */
    fun resumeBytes(context: Context): Long = synchronized(lock) {
        val all = hints(context)
        var total = 0L
        for (index in 0 until all.length()) {
            val key = all.names()?.optString(index) ?: continue
            total += all.optLong(key, 0L).coerceAtLeast(0L)
        }
        total
    }
}
