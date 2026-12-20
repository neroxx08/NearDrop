package dev.neroxx08.neardrop.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.neroxx08.neardrop.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** One unfinished feature that can be tested from Settings → Miscellaneous → Experimental Features. */
data class Experiment(
    val id: String,
    val name: String,
    val description: String,
    val knownBugs: List<String>,
    val addsTab: String? = null,
)

/**
 * Experimental features (Labs): off by default behind a master switch, each one
 * with its own flag. Nothing here changes the app while the master switch is off.
 */
object Experiments {
    const val DEVICE_TAB = "device_tab"
    const val WIFI_DIRECT = "wifi_direct"

    private const val PREFS = "neardrop_experiments"
    private const val KEY_MASTER = "experimental_enabled"
    private const val KEY_FLAG = "experiment_"
    private const val KEY_PENDING = "startup_pending"
    private const val KEY_CRASHES = "startup_crashes"
    private const val KEY_NOTICE = "notice"
    private const val KEY_REMOTE_AT = "remote_at"
    private const val KEY_REMOTE_IDS = "remote_disabled"
    private const val REMOTE_URL =
        "https://raw.githubusercontent.com/neroxx08/NearDrop/main/experiments.json"
    private const val REMOTE_INTERVAL_MS = 6 * 60 * 60 * 1000L
    private const val RETRY_AFTER_FAILURE_MS = 30 * 60 * 1000L
    private const val MAX_STARTUP_CRASHES = 2

    val ALL: List<Experiment> = listOf(
        Experiment(
            id = DEVICE_TAB,
            name = "Device tab",
            description = "Adds an early Device tab with your trusted and blocked devices and quick actions.",
            knownBugs = listOf(
                "Preview only: battery level and notifications are not shown yet.",
                "Layouts and labels may change in later updates.",
            ),
            addsTab = "Device",
        ),
        Experiment(
            id = WIFI_DIRECT,
            name = "Wi-Fi Direct",
            description = "Connect two Android phones directly over Wi-Fi Direct, without a shared Wi-Fi network, then send with NearDrop.",
            knownBugs = listOf(
                "Android only: works between two Android phones with NearDrop open and this experiment on.",
                "Wi-Fi chips differ: on some phones connecting briefly interrupts the current Wi-Fi, or the other phone does not appear.",
                "After connecting, NearDrop lists the other phone over the direct link; the PC keeps using normal Wi-Fi.",
            ),
        ),
    )

    var enabled by mutableStateOf(false)
        private set
    private val flags = mutableStateMapOf<String, Boolean>()
    var notice by mutableStateOf<String?>(null)
        private set
    var remoteDisabled by mutableStateOf<Set<String>>(emptySet())
        private set
    private var prefs: SharedPreferences? = null

    /** True for beta builds such as 1.2.6-beta.1 or 1.3.0-rc.1. */
    fun isBetaVersion(): Boolean {
        val name = BuildConfig.VERSION_NAME.lowercase(Locale.US)
        return name.contains("-beta") || name.contains("-rc")
    }

    fun load(context: Context) {
        val p = prefs(context)
        enabled = p.getBoolean(KEY_MASTER, false)
        flags.clear()
        ALL.forEach { flags[it.id] = p.getBoolean(KEY_FLAG + it.id, false) }
        notice = p.getString(KEY_NOTICE, null)
        remoteDisabled = p.getStringSet(KEY_REMOTE_IDS, emptySet()).orEmpty().toSet()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).also { prefs = it }

    /** Master switch (Settings → Miscellaneous → Experimental Features). */
    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        val edit = prefs(context).edit().putBoolean(KEY_MASTER, value)
        if (!value) {
            notice = null
            edit.remove(KEY_NOTICE)
        }
        edit.apply()
    }

    fun flag(id: String): Boolean = flags[id] == true

    /** True only when the master switch is on, the feature flag is on and it is not disabled remotely. */
    fun isOn(id: String): Boolean =
        enabled && flags[id] == true && id !in remoteDisabled

    fun setFlag(context: Context, id: String, value: Boolean) {
        if (ALL.none { it.id == id }) return
        flags[id] = value
        prefs(context).edit().putBoolean(KEY_FLAG + id, value).apply()
    }

    /**
     * Call once at app start, before the UI. If the previous start never reached
     * [markHealthy] (the app crashed twice in a row with experiments on), every
     * experiment is switched off so the app can start again.
     */
    fun onStartup(context: Context) {
        val p = prefs(context)
        val anyOn = enabled && ALL.any { flags[it.id] == true }
        if (!anyOn) {
            p.edit().putBoolean(KEY_PENDING, false).putInt(KEY_CRASHES, 0).apply()
            return
        }
        if (!p.getBoolean(KEY_PENDING, false)) {
            p.edit().putBoolean(KEY_PENDING, true).apply()
            return
        }
        val crashes = p.getInt(KEY_CRASHES, 0) + 1
        if (crashes >= MAX_STARTUP_CRASHES) {
            val edit = p.edit()
            ALL.forEach {
                flags[it.id] = false
                edit.putBoolean(KEY_FLAG + it.id, false)
            }
            val message = "Experimental features were turned off after 2 crashes at startup."
            notice = message
            edit.putString(KEY_NOTICE, message)
                .putBoolean(KEY_PENDING, false)
                .putInt(KEY_CRASHES, 0)
            edit.apply()
        } else {
            // One crash seen: keep the guard armed for the next start.
            p.edit().putInt(KEY_CRASHES, crashes).putBoolean(KEY_PENDING, true).apply()
        }
    }

    /** Call after the first screen composed successfully. */
    fun markHealthy(context: Context) {
        val p = prefs(context)
        if (!p.getBoolean(KEY_PENDING, false) && p.getInt(KEY_CRASHES, 0) == 0) return
        p.edit().putBoolean(KEY_PENDING, false).putInt(KEY_CRASHES, 0).apply()
    }

    /**
     * Best effort remote kill switch: reads experiments.json from GitHub
     * ({"disabled": ["device_tab"]}) and caches it for 6 hours. When the network
     * fails the last cached list stays in use.
     */
    suspend fun refreshRemote(context: Context) = withContext(Dispatchers.IO) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val lastAt = p.getLong(KEY_REMOTE_AT, 0L)
        if (now - lastAt < REMOTE_INTERVAL_MS) return@withContext
        val fetched: Set<String>? = runCatching {
            val connection = (URL(REMOTE_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "NearDrop-Android")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val ids = mutableSetOf<String>()
                val array: JSONArray = json.optJSONArray("disabled") ?: JSONArray()
                for (index in 0 until array.length()) {
                    val id = array.optString(index).trim()
                    if (id.isNotEmpty()) ids.add(id)
                }
                ids as Set<String>
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
        if (fetched == null) {
            // Offline or GitHub down: retry in 30 minutes instead of on every app open.
            p.edit().putLong(KEY_REMOTE_AT, now - REMOTE_INTERVAL_MS + RETRY_AFTER_FAILURE_MS).apply()
            return@withContext
        }
        val disabled = fetched
        val turnedOff = ALL.filter { flags[it.id] == true && it.id in disabled }
        val message = if (turnedOff.isNotEmpty()) {
            "An experimental feature was turned off remotely: " +
                turnedOff.joinToString { it.name } + "."
        } else {
            null
        }
        val edit = p.edit()
            .putLong(KEY_REMOTE_AT, now)
            .putStringSet(KEY_REMOTE_IDS, disabled)
        turnedOff.forEach { edit.putBoolean(KEY_FLAG + it.id, false) }
        if (message != null) edit.putString(KEY_NOTICE, message)
        edit.apply()
        // Compose state is only changed on the main thread.
        withContext(Dispatchers.Main) {
            turnedOff.forEach { flags[it.id] = false }
            if (message != null) notice = message
            remoteDisabled = disabled
        }
    }
}
