package dev.neroxx08.neardrop.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.neroxx08.neardrop.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Latest release found on GitHub. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
    val prerelease: Boolean = false,
    val apkSizeBytes: Long? = null,
) {
    /** Download size shown in update messages, for example "3.0 MB". */
    val downloadLabel: String?
        get() = apkSizeBytes?.takeIf { it > 0L }?.let(::formatUpdateSize)
}

/** Formats a file size in decimal units, for example 2962559 -> "3.0 MB". */
fun formatUpdateSize(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.2f GB", bytes / 1_000_000_000f)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000f)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f KB", bytes / 1_000f)
    else -> "$bytes B"
}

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
    // Releases are split per platform; keep enough of them for the Android ones.
    private const val RELEASES_URL =
        "https://api.github.com/repos/neroxx08/NearDrop/releases?per_page=30"
    private const val USER_AGENT = "NearDrop-Android"

    private var cached: UpdateState? = null
    private var cachedPrerelease = false
    private val downloadMutex = Mutex()

    /**
     * Checks the latest release. With [includePrerelease] true, pre-releases
     * ("Receive Beta Version") are accepted too. Results are cached per channel.
     */
    suspend fun checkForUpdates(
        currentVersion: String,
        force: Boolean = false,
        includePrerelease: Boolean = false,
    ): UpdateState {
        if (!force && cached != null && cachedPrerelease == includePrerelease) return cached!!
        val result = try {
            val info = fetchLatestRelease(includePrerelease)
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
        cachedPrerelease = includePrerelease
        return result
    }

    suspend fun fetchLatestRelease(includePrerelease: Boolean = false): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val connection = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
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
                val releases = JSONArray(body)
                var best: UpdateInfo? = null
                for (index in 0 until releases.length()) {
                    val json = releases.optJSONObject(index) ?: continue
                    val info = parseRelease(json) ?: continue
                    if (info.prerelease && !includePrerelease) continue
                    val currentBest = best
                    if (currentBest == null || compareVersions(info.version, currentBest.version) > 0) {
                        best = info
                    }
                }
                best
            } finally {
                connection.disconnect()
            }
        }

    private fun parseRelease(json: JSONObject): UpdateInfo? {
        if (json.optBoolean("draft", false)) return null
        val tag = json.optString("tag_name").trim()
        val lowerTag = tag.lowercase(Locale.US)
        // Releases are split per platform: ignore PC (Linux/Windows) releases.
        if (lowerTag.startsWith("linux-") || lowerTag.startsWith("pc-") ||
            lowerTag.startsWith("windows-")
        ) {
            return null
        }
        // Android tags look like "android-v1.0.0"; older tags are "v0.9.2" or "0.9.2".
        val version = (if (lowerTag.startsWith("android-")) tag.substring("android-".length) else tag)
            .trim()
            .removePrefix("v")
            .removePrefix("V")
        if (version.isBlank()) return null
        var apkUrl: String? = null
        var apkSizeBytes: Long? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                // Old 0.8.6 releases also had a separate Lite APK; skip it.
                if (name.contains("lite", ignoreCase = true)) continue
                apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                if (apkUrl != null) {
                    apkSizeBytes = asset.optLong("size", 0L).takeIf { it > 0L }
                    break
                }
            }
        }
        // Only a release with an APK can update the Android app.
        if (apkUrl == null) return null
        val flagged = json.optBoolean("prerelease", false)
        val parsed = parseVersion(version)
        return UpdateInfo(
            version = version,
            notes = json.optString("body"),
            apkUrl = apkUrl,
            pageUrl = json.optString("html_url"),
            prerelease = flagged || parsed?.prerelease != null,
            apkSizeBytes = apkSizeBytes,
        )
    }

    private data class ParsedVersion(val numbers: List<Int>, val prerelease: String?)

    private val REVISION_PATTERN = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)-[rR][eE][vV](\d+)$""")
    private val CORE_PATTERN = Regex("""^[vV]?(\d+(?:\.\d+)*)$""")
    private val CHUNK_PATTERN = Regex("""\d+|\D+""")

    /** Version parts: three numbers plus a revision ("-revN") or a prerelease tag. */
    private fun parseVersion(value: String): ParsedVersion? {
        val trimmed = value.trim()
        REVISION_PATTERN.matchEntire(trimmed)?.let { match ->
            val base = (1..3).map { match.groupValues[it].toIntOrNull() ?: return null }
            val revision = match.groupValues[4].toIntOrNull() ?: return null
            return ParsedVersion(base + revision, null)
        }
        val dash = trimmed.indexOf('-')
        val core = if (dash >= 0) trimmed.substring(0, dash) else trimmed
        val suffix = if (dash >= 0) trimmed.substring(dash + 1).trim() else null
        val coreMatch = CORE_PATTERN.matchEntire(core) ?: return null
        val numbers = coreMatch.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
        if (numbers.size != 3) return null
        if (suffix != null && suffix.isBlank()) return null
        return ParsedVersion(numbers, suffix?.lowercase())
    }

    private fun comparePrerelease(a: String, b: String): Int {
        val ca = CHUNK_PATTERN.findAll(a).map { it.value }.toList()
        val cb = CHUNK_PATTERN.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(ca.size, cb.size)) {
            val x = ca[i]
            val y = cb[i]
            val xn = x.toIntOrNull()
            val yn = y.toIntOrNull()
            val cmp = when {
                xn != null && yn != null -> xn.compareTo(yn)
                xn != null -> -1
                yn != null -> 1
                else -> x.compareTo(y)
            }
            if (cmp != 0) return cmp
        }
        return ca.size.compareTo(cb.size)
    }

    private fun fallbackCompare(a: String, b: String): Int {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val aParts = parts(a)
        val bParts = parts(b)
        val size = maxOf(aParts.size, bParts.size)
        for (index in 0 until size) {
            val x = aParts.getOrElse(index) { 0 }
            val y = bParts.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        val aSuffix = a.substringAfter('-', "").lowercase()
        val bSuffix = b.substringAfter('-', "").lowercase()
        if (aSuffix.isEmpty() && bSuffix.isEmpty()) return 0
        if (aSuffix.isEmpty()) return 1
        if (bSuffix.isEmpty()) return -1
        return comparePrerelease(aSuffix, bSuffix)
    }

    private fun compareVersions(latest: String, current: String): Int {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        if (a == null || b == null) return fallbackCompare(latest, current)
        val size = maxOf(4, a.numbers.size, b.numbers.size)
        for (index in 0 until size) {
            val x = a.numbers.getOrElse(index) { 0 }
            val y = b.numbers.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        val sa = a.prerelease
        val sb = b.prerelease
        if (sa == null && sb == null) return 0
        if (sa == null) return 1
        if (sb == null) return -1
        return comparePrerelease(sa, sb)
    }

    /** Compare versions like 0.3.2, 0.3.3-rev2 or 0.8.0-beta1. */
    fun isNewer(latest: String, current: String): Boolean =
        compareVersions(latest, current) > 0

    /** True for pre-release versions such as 1.2.5-beta.1 or 1.2.5-rc.1. */
    fun isPrereleaseVersion(version: String): Boolean =
        parseVersion(version)?.prerelease != null ||
            version.contains("-beta", ignoreCase = true) ||
            version.contains("-rc", ignoreCase = true)

    /**
     * Downloads the update APK to the cache folder. [onProgress] receives
     * 0..1, or -1 when the server does not give the file size. It is called
     * on the IO thread, at most about every 80 ms.
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        fileName: String = "NearDrop-update.apk",
        onProgress: (Float) -> Unit = {},
    ): File = downloadMutex.withLock {
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val safeName = fileName.replace('/', '_').replace('\\', '_')
            val target = File(dir, safeName)
            val temp = File(dir, "$safeName.part")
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
    }

    /**
     * Automatic updates: downloads [info] in the background and remembers it,
     * so the installer opens at the next app start. Does nothing when this
     * version is already downloaded.
     */
    suspend fun prepareInstall(context: Context, info: UpdateInfo): Boolean {
        val app = context.applicationContext
        if (AppSettings.pendingUpdateVersion == info.version &&
            AppSettings.pendingUpdatePath?.let { File(it).exists() } == true
        ) {
            return true
        }
        val url = info.apkUrl ?: return false
        val file = runCatching { downloadApk(app, url) }.getOrNull() ?: return false
        AppSettings.setPendingUpdate(app, file.absolutePath, info.version)
        return true
    }

    /** True when NearDrop is allowed to open the package installer. */
    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /**
     * Opens the Android package installer for [file]. Returns false when the
     * user must first allow installs from NearDrop in system settings.
     */
    fun installApk(context: Context, file: File): Boolean {
        if (!canInstall(context)) {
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

    /** Opens Android's "install unknown apps" screen for this app. */
    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
