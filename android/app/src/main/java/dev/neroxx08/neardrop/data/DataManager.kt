package dev.neroxx08.neardrop.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dev.neroxx08.neardrop.clipboard.ClipPrefs
import java.io.File

/** One category of local data shown on the "Your data" settings page. */
data class DataCategory(
    val id: String,
    val title: String,
    val detail: String,
    val bytes: Long,
    val itemCount: Int,
    val clearable: Boolean = true,
)

/** Result of a clear action. [message] is null when everything was removed. */
data class ClearResult(val ok: Boolean, val message: String?)

/**
 * Inventory and clearing for everything NearDrop stores on this phone.
 * Never touches the "neardrop" SharedPreferences file: it holds the phone
 * identity, the phone name, devices and app settings.
 */
object DataManager {
    const val ID_RECEIVED = "received"
    const val ID_HISTORY = "history"
    const val ID_TEMPORARY = "temporary"
    const val ID_DEVICES = "devices"
    const val ID_CLIPBOARD = "clipboard"

    private data class MediaQuery(val uri: Uri, val prefix: String)

    private fun mediaQueries(): List<MediaQuery> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        listOf(
            MediaQuery(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${Environment.DIRECTORY_DOWNLOADS}/NearDrop/",
            ),
            MediaQuery(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                "${Environment.DIRECTORY_PICTURES}/NearDrop/",
            ),
            MediaQuery(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                "${Environment.DIRECTORY_MOVIES}/NearDrop/",
            ),
        )
    } else {
        // RELATIVE_PATH only exists from Android 10. Android 9 and older use
        // the public Downloads/NearDrop folder found by receivedDirs().
        emptyList()
    }

    private fun receivedDirs(context: Context): List<File> {
        val dirs = ArrayList<File>(3)
        // Folder used on Android 10+ when MediaStore is not reachable, and the
        // fallback folder used by AndroidReceiver when external storage is null.
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { base ->
            dirs.add(File(base, "NearDrop"))
        }
        dirs.add(File(context.filesDir, "NearDrop"))
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            runCatching {
                @Suppress("DEPRECATION")
                val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (publicDownloads != null) dirs.add(File(publicDownloads, "NearDrop"))
            }
        }
        return dirs.distinctBy { it.absolutePath }
    }

    private fun treeSize(file: File): Pair<Int, Long> {
        if (!file.exists()) return 0 to 0L
        if (file.isFile) return 1 to file.length()
        var count = 0
        var bytes = 0L
        file.walkTopDown().forEach { item ->
            if (item.isFile) {
                count += 1
                bytes += item.length()
            }
        }
        return count to bytes
    }

    private fun tempFiles(context: Context): List<File> {
        val found = ArrayList<File>()
        fun scan(dir: File?) {
            if (dir == null || !dir.exists()) return
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val name = file.name
                    if (name.endsWith(".part") || (name.startsWith("nd-folder-") && name.endsWith(".zip"))) {
                        found.add(file)
                    }
                }
            }
        }
        scan(context.cacheDir)
        scan(File(context.filesDir, "incoming"))
        return found.distinctBy { it.absolutePath }
    }

    private fun updateFiles(context: Context): List<File> {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()?.filter { it.isFile } ?: emptyList()
    }

    private fun clipboardEntries(context: Context): Map<String, *> = runCatching {
        context.applicationContext
            .getSharedPreferences(ClipPrefs.PREFS, Context.MODE_PRIVATE)
            .all
    }.getOrNull() ?: emptyMap<String, Any?>()

    fun categories(context: Context): List<DataCategory> {
        val app = context.applicationContext
        val out = ArrayList<DataCategory>(5)

        // Received files: MediaStore rows in the NearDrop folders + app folders.
        var receivedCount = 0
        var receivedBytes = 0L
        for (query in mediaQueries()) {
            runCatching {
                app.contentResolver.query(
                    query.uri,
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("${query.prefix}%"),
                    null,
                )?.use { cursor ->
                    val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    while (cursor.moveToNext()) {
                        receivedCount += 1
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            receivedBytes += cursor.getLong(sizeIndex).coerceAtLeast(0L)
                        }
                    }
                }
            }
        }
        for (dir in receivedDirs(app)) {
            val (count, bytes) = treeSize(dir)
            receivedCount += count
            receivedBytes += bytes
        }
        out.add(
            DataCategory(
                id = ID_RECEIVED,
                title = "Received files",
                detail = "Files saved in the NearDrop folders (Downloads, Pictures, Movies).",
                bytes = receivedBytes,
                itemCount = receivedCount,
            ),
        )

        // Transfer history.
        val history = TransferStore.history(app)
        out.add(
            DataCategory(
                id = ID_HISTORY,
                title = "Transfer history",
                detail = "The list of recent sent and received transfers.",
                bytes = 0L,
                itemCount = history.size,
            ),
        )

        // Temporary files and resume hints.
        val temps = tempFiles(app)
        val updates = updateFiles(app)
        val resumeCount = TransferStore.resumeCount(app)
        val tempBytes = temps.sumOf { it.length() } + updates.sumOf { it.length() }
        val tempItems = temps.size + updates.size + resumeCount
        out.add(
            DataCategory(
                id = ID_TEMPORARY,
                title = "Temporary files",
                detail = if (resumeCount > 0) {
                    "Partial downloads, update files and $resumeCount interrupted transfer(s)."
                } else {
                    "Partial downloads, folder archives and update files."
                },
                bytes = tempBytes,
                itemCount = tempItems,
            ),
        )

        // Known devices (trusted, blocked, previous destinations).
        val devices = runCatching { DeviceStore(app).devices() }.getOrNull().orEmpty()
        out.add(
            DataCategory(
                id = ID_DEVICES,
                title = "Devices",
                detail = "Trusted, blocked and known devices. Your phone name and ID stay.",
                bytes = 0L,
                itemCount = devices.size,
            ),
        )

        // Shared clipboard cache.
        val clip = clipboardEntries(app)
        val clipCount = clip.count { (_, value) ->
            (value is String && value.isNotEmpty()) ||
                value is Int || value is Long || value is Boolean
        }
        val clipBytes = clip.values.sumOf { value ->
            when (value) {
                is String -> value.length.toLong() * 2L
                else -> 0L
            }
        }
        out.add(
            DataCategory(
                id = ID_CLIPBOARD,
                title = "Clipboard data",
                detail = "Shared clipboard cache and sync status.",
                bytes = clipBytes,
                itemCount = clipCount,
            ),
        )
        return out
    }

    private fun deleteMediaRows(context: Context): Int {
        var failures = 0
        for (query in mediaQueries()) {
            runCatching {
                val ids = ArrayList<Long>()
                context.contentResolver.query(
                    query.uri,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("${query.prefix}%"),
                    null,
                )?.use { cursor ->
                    val idIndex = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                    while (cursor.moveToNext()) {
                        if (idIndex >= 0 && !cursor.isNull(idIndex)) ids.add(cursor.getLong(idIndex))
                    }
                }
                for (id in ids) {
                    val row = ContentUris.withAppendedId(query.uri, id)
                    val deleted = runCatching { context.contentResolver.delete(row, null, null) }
                    if (deleted.getOrDefault(0) <= 0) failures += 1
                }
            }.onFailure { failures += 1 }
        }
        return failures
    }

    private fun deleteTree(file: File): Int {
        if (!file.exists()) return 0
        if (file.isFile) return if (file.delete()) 0 else 1
        var failures = 0
        file.walkBottomUp().forEach { item ->
            if (item != file && !item.delete()) failures += 1
        }
        return failures
    }

    fun clear(context: Context, id: String): ClearResult {
        val app = context.applicationContext
        return when (id) {
            ID_RECEIVED -> {
                var failures = deleteMediaRows(app)
                for (dir in receivedDirs(app)) {
                    failures += deleteTree(dir)
                }
                if (failures > 0) {
                    ClearResult(false, "Some files could not be deleted. Delete them from Files.")
                } else {
                    ClearResult(true, null)
                }
            }
            ID_HISTORY -> {
                TransferStore.clearHistory(app)
                ClearResult(true, null)
            }
            ID_TEMPORARY -> {
                var failures = 0
                val now = System.currentTimeMillis()
                for (file in tempFiles(app)) {
                    // Keep fresh incoming .part files: an upload may be writing them right now.
                    if (file.parentFile?.name == "incoming" && file.name.endsWith(".part") &&
                        now - file.lastModified() < 60L * 60L * 1000L
                    ) {
                        continue
                    }
                    failures += deleteTree(file)
                }
                for (file in updateFiles(app)) {
                    failures += deleteTree(file)
                }
                TransferStore.clearAllResumeHints(app)
                if (failures == 0) AppSettings.clearPendingUpdate(app)
                if (failures > 0) {
                    ClearResult(false, "Some temporary files could not be deleted.")
                } else {
                    ClearResult(true, null)
                }
            }
            ID_DEVICES -> {
                runCatching {
                    val store = DeviceStore(app)
                    store.saveDevices(emptyList())
                    store.destinationId = null
                }.fold(
                    onSuccess = { ClearResult(true, null) },
                    onFailure = { ClearResult(false, "Could not clear the device list.") },
                )
            }
            ID_CLIPBOARD -> {
                runCatching {
                    app.getSharedPreferences(ClipPrefs.PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .apply()
                }.fold(
                    onSuccess = { ClearResult(true, null) },
                    onFailure = { ClearResult(false, "Could not clear clipboard data.") },
                )
            }
            else -> ClearResult(false, "Unknown data category.")
        }
    }

    fun clearAll(context: Context): ClearResult {
        var failures = 0
        val messages = ArrayList<String>()
        for (id in listOf(ID_RECEIVED, ID_HISTORY, ID_TEMPORARY, ID_DEVICES, ID_CLIPBOARD)) {
            val result = clear(context, id)
            if (!result.ok) {
                failures += 1
                result.message?.let { messages.add(it) }
            }
        }
        return if (failures == 0) {
            ClearResult(true, null)
        } else {
            ClearResult(false, messages.distinct().joinToString(" ").ifBlank { "Some data could not be cleared." })
        }
    }
}
