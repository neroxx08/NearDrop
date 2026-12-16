package dev.neroxx08.neardrop.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Latest release found on GitHub. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    /** [progress] is 0..1, or -1 when the file size is unknown. */
    data class Downloading(val progress: Float = -1f) : UpdateState
    data class Ready(val file: File, val message: String? = null) : UpdateState
    data class Error(val message: String) : UpdateState
}

/** Checks GitHub releases and installs the latest Android APK. */
object AppUpdater {
    private const val LATEST_URL =
        "https://api.github.com/repos/neroxx08/NearDrop/releases/latest"
    private const val USER_AGENT = "NearDrop-Android"

    private var cached: UpdateState? = null

    suspend fun checkForUpdates(currentVersion: String, force: Boolean = false): UpdateState {
        if (!force) cached?.let { return it }
        val result = try {
            val info = fetchLatestRelease()
            if (info == null) {
                UpdateState.Error("Could not read the latest release.")
            } else if (isNewer(info.version, currentVersion)) {
                UpdateState.Available(info)
            } else {
                UpdateState.UpToDate(currentVersion)
            }
        } catch (t: Throwable) {
            UpdateState.Error(t.message?.takeIf { it.isNotBlank() } ?: "Could not reach GitHub.")
        }
        cached = result
        return result
    }

    suspend fun fetchLatestRelease(): UpdateInfo? = withContext(Dispatchers.IO) {
        val connection = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("GitHub returned ${connection.responseCode}.")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val version = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
            if (version.isBlank()) return@withContext null
            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (index in 0 until assets.length()) {
                    val asset = assets.optJSONObject(index) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        if (apkUrl != null) break
                    }
                }
            }
            UpdateInfo(
                version = version,
                notes = json.optString("body"),
                apkUrl = apkUrl,
                pageUrl = json.optString("html_url"),
            )
        } finally {
            connection.disconnect()
        }
    }

    private val VERSION_PATTERN =
        Regex("^[vV]?(\\d+)\\.(\\d+)\\.(\\d+)(?:-[rR][eE][vV](\\d+))?$")

    /** Version parts: major, minor, patch, revision (0 when there is no -revN). */
    private fun parseVersion(value: String): List<Int>? {
        val match = VERSION_PATTERN.matchEntire(value.trim()) ?: return null
        val base = (1..3).map { match.groupValues[it].toIntOrNull() ?: 0 }
        val revision = match.groupValues[4].toIntOrNull() ?: 0
        return base + revision
    }

    /** Compare versions like 0.3.2 and 0.3.3-rev2, including the revision. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        if (a != null && b != null) {
            for (index in 0 until 4) {
                if (a[index] != b[index]) return a[index] > b[index]
            }
            return false
        }
        if (a != null || b != null) {
            // One side is not in the X.Y.Z[-revN] form: fall back to numbers only.
            val aParts = latest.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
            val bParts = current.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
            val size = maxOf(aParts.size, bParts.size)
            for (index in 0 until size) {
                val x = aParts.getOrElse(index) { 0 }
                val y = bParts.getOrElse(index) { 0 }
                if (x != y) return x > y
            }
            return false
        }
        val aParts = latest.split('.').mapNotNull { it.toIntOrNull() }
        val bParts = current.split('.').mapNotNull { it.toIntOrNull() }
        val size = maxOf(aParts.size, bParts.size)
        for (index in 0 until size) {
            val x = aParts.getOrElse(index) { 0 }
            val y = bParts.getOrElse(index) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Downloads the update APK to the cache folder. [onProgress] receives
     * 0..1, or -1 when the server does not give the file size. It is called
     * on the IO thread, at most about every 80 ms.
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "NearDrop-update.apk")
        val temp = File(dir, "NearDrop-update.apk.part")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("GitHub returned ${connection.responseCode}.")
            }
            val total = connection.contentLengthLong
            var lastPercent = -1
            var lastEmit = 0L
            onProgress(if (total > 0L) 0f else -1f)
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = SystemClock.elapsedRealtime()
                        if (total > 0L) {
                            val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent && (percent == 100 || now - lastEmit >= 80)) {
                                lastPercent = percent
                                lastEmit = now
                                onProgress(percent / 100f)
                            }
                        } else if (now - lastEmit >= 120) {
                            lastEmit = now
                            onProgress(-1f)
                        }
                    }
                }
            }
            if (total > 0L && temp.length() != total) {
                throw IOException("Download incomplete. Try again.")
            }
        } catch (t: Throwable) {
            temp.delete()
            throw t
        } finally {
            connection.disconnect()
        }
        if (temp.length() <= 0L) {
            temp.delete()
            throw IOException("The downloaded file is empty.")
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        target
    }

    /**
     * Opens the Android package installer for [file]. Returns false when the
     * user must first allow installs from NearDrop in system settings.
     */
    fun installApk(context: Context, file: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
