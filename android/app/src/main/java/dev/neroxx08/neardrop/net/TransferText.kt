package dev.neroxx08.neardrop.net

import java.util.Locale
import kotlin.math.roundToLong

/** Text helpers shared by the Hyper Island, the fallback overlay and notifications. */
object TransferText {
    private val PHOTO_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "tif", "tiff", "avif", "dng", "raw",
    )

    fun isPhotoName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase(Locale.US) in PHOTO_EXTENSIONS

    /**
     * Text after "wants to send you": the file name for a single file, and
     * kind counts for several ("3 photos and 1 file", "2 folders", ...).
     */
    fun summary(files: Int, photos: Int, folders: Int, firstFile: String): String {
        val total = files.coerceAtLeast(1)
        if (total == 1) return firstFile.trim().ifBlank { "a file" }
        val p = photos.coerceIn(0, total)
        val f = folders.coerceIn(0, total - p)
        val plain = (total - p - f).coerceAtLeast(0)
        val parts = ArrayList<String>(3)
        if (p > 0) parts.add(quantity(p, "photo", "photos"))
        if (f > 0) parts.add(quantity(f, "folder", "folders"))
        if (plain > 0) parts.add(quantity(plain, "file", "files"))
        if (parts.isEmpty()) return quantity(total, "file", "files")
        return when (parts.size) {
            1 -> parts[0]
            2 -> parts[0] + " and " + parts[1]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }

    fun quantity(count: Int, one: String, many: String): String =
        if (count == 1) "1 $one" else "$count $many"

    /** "12.4 MB" / "980 KB" / "512 B". */
    fun bytes(size: Long): String {
        if (size >= 1_073_741_824L) return String.format(Locale.US, "%.2f GB", size / 1_073_741_824.0)
        if (size >= 1_048_576L) return String.format(Locale.US, "%.1f MB", size / 1_048_576.0)
        if (size >= 1024L) return "${size / 1024} KB"
        return "$size B"
    }

    /** "2.4 MB/s" / "850 KB/s" / "" when the speed is not known yet. */
    fun speed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val kb = bytesPerSec / 1024.0
        return when {
            kb >= 1024 -> String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
            kb >= 1 -> String.format(Locale.US, "%.0f KB/s", kb)
            else -> "$bytesPerSec B/s"
        }
    }

    /** "12 s left" / "1 min 5 s left". Empty when the time left is unknown. */
    fun eta(seconds: Long): String {
        if (seconds < 0L) return ""
        if (seconds < 60L) return "${seconds.coerceAtLeast(1L)} s left"
        val m = seconds / 60L
        val s = seconds % 60L
        if (m >= 60L) {
            val h = m / 60L
            val rm = m % 60L
            return if (rm == 0L) "$h h left" else "$h h $rm min left"
        }
        return if (s == 0L) "$m min left" else "$m min $s s left"
    }

    /** "8.2 s" / "1 min 12 s" for the completion details. */
    fun duration(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000.0)
        if (totalSeconds < 60.0) return String.format(Locale.US, "%.1f s", totalSeconds)
        val seconds = totalSeconds.roundToLong()
        val m = seconds / 60L
        val s = seconds % 60L
        if (m >= 60L) {
            val h = m / 60L
            val rm = m % 60L
            return if (rm == 0L) "$h h" else "$h h $rm min"
        }
        return if (s == 0L) "$m min" else "$m min $s s"
    }

    /** "2.4 MB/s · 12 s left" for the transfer bubble. */
    fun progressDetail(speedBytesPerSec: Long, etaSeconds: Long): String {
        val parts = ArrayList<String>(2)
        val sp = speed(speedBytesPerSec)
        if (sp.isNotBlank()) parts.add(sp)
        val et = eta(etaSeconds)
        if (et.isNotBlank()) parts.add(et)
        return parts.joinToString(" · ")
    }

    /** "avg 2.4 MB/s · 8.2 s · Wi-Fi" for the finished bubble. */
    fun summaryDetail(summary: TransferSummary): String {
        val parts = ArrayList<String>(4)
        if (summary.files > 1) parts.add(quantity(summary.files, "file", "files"))
        val avg = speed(summary.averageSpeed)
        if (avg.isNotBlank()) parts.add("avg $avg")
        parts.add(duration(summary.durationMs))
        if (summary.method.isNotBlank()) parts.add(summary.method)
        return parts.joinToString(" · ")
    }
}
