package dev.neroxx08.neardrop.transfer

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.TransferHistoryEntry
import dev.neroxx08.neardrop.data.TransferStore
import dev.neroxx08.neardrop.net.NearDropCancelledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class TransferStatus { Queued, Running, Paused, Completed, Failed, Cancelled }

/** One send job in the in-memory transfer queue. */
data class TransferItem(
    val id: String,
    val uris: List<Uri>,
    val fileNames: List<String> = emptyList(),
    val fileSizes: List<Long> = emptyList(),
    val totalBytes: Long = -1L,
    val destination: Device,
    val destinationName: String,
    val protocol: String,
    val status: TransferStatus = TransferStatus.Queued,
    val progress: SendProgress? = null,
    val sentBytes: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val etaSeconds: Long? = null,
    val error: String? = null,
    val completedFiles: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val title: String
        get() = when {
            fileNames.isEmpty() -> if (uris.size == 1) "1 file" else "${uris.size} files"
            fileNames.size == 1 -> fileNames[0]
            else -> "${fileNames[0]} +${fileNames.size - 1}"
        }

    val isFinished: Boolean
        get() = status == TransferStatus.Completed || status == TransferStatus.Failed || status == TransferStatus.Cancelled

    val isActive: Boolean
        get() = status == TransferStatus.Running || status == TransferStatus.Queued || status == TransferStatus.Paused

    val fraction: Float
        get() {
            val p = progress
            return when {
                p != null && p.total > 0L -> (p.sent.toFloat() / p.total).coerceIn(0f, 1f)
                totalBytes > 0L -> (sentBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                else -> 0f
            }
        }
}

/**
 * Single sequential queue for outgoing transfers. It gives every send job
 * pause, resume, cancel and retry, and keeps speed, time left and history.
 * Only one job runs at a time so the receiver and the Wi-Fi link stay stable.
 */
object TransferManager {
    val items = mutableStateListOf<TransferItem>()

    /** Id of the job currently uploading, or null. */
    var currentId by mutableStateOf<String?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private val jobs = HashMap<String, Job>()
    private val pauseRequested = HashSet<String>()
    private val cancelRequested = HashSet<String>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** Adds a job at the end of the queue and starts it when the queue is free. */
    fun enqueue(
        context: Context,
        files: List<Uri>,
        destination: Device,
        protocol: String = "Wi-Fi local",
    ): String {
        init(context)
        val id = UUID.randomUUID().toString()
        val item = TransferItem(
            id = id,
            uris = files,
            destination = destination,
            destinationName = destination.name,
            protocol = protocol,
        )
        items.add(item)
        trimOld()
        scope.launch {
            val metas = withContext(Dispatchers.IO) {
                files.map { uri -> nameOf(context, uri) to sizeOf(context, uri) }
            }
            val sizes = metas.map { it.second }
            val known = if (sizes.isNotEmpty() && sizes.all { it > 0L }) sizes.sum() else -1L
            update(id) {
                it.copy(
                    fileNames = metas.map { meta -> meta.first },
                    fileSizes = sizes,
                    totalBytes = known,
                )
            }
            startNext()
        }
        return id
    }

    /** Pauses the running job (or a queued one). A paused job can resume later. */
    fun pause(id: String) {
        val item = find(id) ?: return
        when (item.status) {
            TransferStatus.Running -> {
                pauseRequested.add(id)
                jobs[id]?.cancel()
            }
            TransferStatus.Queued -> update(id) { it.copy(status = TransferStatus.Paused) }
            else -> Unit
        }
    }

    /** Puts a paused or failed job back in the queue. */
    fun resume(id: String) {
        val item = find(id) ?: return
        if (item.status != TransferStatus.Paused && item.status != TransferStatus.Failed) return
        update(id) { it.copy(status = TransferStatus.Queued, error = null) }
        startNext()
    }

    /** Cancels a job for good and clears its resume data. */
    fun cancel(id: String) {
        val item = find(id) ?: return
        when (item.status) {
            TransferStatus.Running -> {
                cancelRequested.add(id)
                jobs[id]?.cancel()
            }
            TransferStatus.Queued, TransferStatus.Paused, TransferStatus.Failed -> {
                clearResumeHints(item)
                update(id) {
                    it.copy(
                        status = TransferStatus.Cancelled,
                        speedBytesPerSec = 0.0,
                        etaSeconds = null,
                    )
                }
            }
            else -> Unit
        }
    }

    /** Removes a finished job from the visible list. */
    fun remove(id: String) {
        val item = find(id) ?: return
        if (item.status == TransferStatus.Running || item.status == TransferStatus.Queued) return
        clearResumeHints(item)
        items.removeAll { it.id == id }
    }

    /** Removes all finished jobs from the list. */
    fun clearFinished() {
        items.removeAll { it.isFinished }
    }

    fun find(id: String): TransferItem? = items.firstOrNull { it.id == id }

    private fun update(id: String, transform: (TransferItem) -> TransferItem) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = transform(items[index])
    }

    private fun clearResumeHints(item: TransferItem) {
        val ctx = appContext ?: return
        for (index in item.fileNames.indices) {
            val size = item.fileSizes.getOrNull(index) ?: continue
            if (size > 0L) {
                TransferStore.clearResumeHint(ctx, "${item.destination.id}|${item.fileNames[index]}|$size")
            }
        }
    }

    private fun trimOld() {
        val finished = items.filter { it.isFinished }
        if (finished.size > 20) {
            val removeIds = finished.take(finished.size - 20).map { it.id }.toSet()
            items.removeAll { it.id in removeIds }
        }
    }

    private fun startNext() {
        if (currentId != null) return
        val next = find(items.firstOrNull { it.status == TransferStatus.Queued && it.fileNames.isNotEmpty() }?.id ?: return) ?: return
        val ctx = appContext ?: return
        currentId = next.id
        update(next.id) { it.copy(status = TransferStatus.Running, error = null, progress = null, speedBytesPerSec = 0.0, etaSeconds = null) }
        val baseCompleted = next.completedFiles.coerceIn(0, next.uris.size)
        val pendingUris = next.uris.drop(baseCompleted)
        if (pendingUris.isEmpty()) {
            update(next.id) { it.copy(status = TransferStatus.Completed, sentBytes = it.totalBytes.coerceAtLeast(0L), etaSeconds = 0L) }
            addHistory(ctx, next, false)
            currentId = null
            startNext()
            return
        }
        val job = scope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            var lastTime = startedAt
            var lastBytes = 0L
            var lastSpeed = 0.0
            fun finishStopped() {
                val cancelled = cancelRequested.contains(next.id)
                val status = if (cancelled) TransferStatus.Cancelled else TransferStatus.Paused
                update(next.id) {
                    it.copy(status = status, speedBytesPerSec = 0.0, etaSeconds = null)
                }
                if (cancelled) {
                    clearResumeHints(next)
                    addHistory(ctx, next, true)
                }
            }
            try {
                val service = HttpTransferService(ctx)
                service.send(pendingUris, next.destination) { p ->
                    val now = SystemClock.elapsedRealtime()
                    val dt = (now - lastTime) / 1000.0
                    if (dt >= 0.15) {
                        val instant = (p.sent - lastBytes).coerceAtLeast(0L) / dt
                        lastSpeed = if (lastSpeed <= 0.0) instant else lastSpeed * 0.65 + instant * 0.35
                        lastTime = now
                        lastBytes = p.sent
                    }
                    val remaining = if (p.total > 0L) (p.total - p.sent).coerceAtLeast(0L) else -1L
                    val eta = if (lastSpeed > 1.0 && remaining >= 0L) (remaining / lastSpeed).toLong() else null
                    val completedInBatch = if (p.fileSize > 0L && p.fileSent >= p.fileSize) {
                        p.fileIndex
                    } else {
                        (p.fileIndex - 1).coerceAtLeast(0)
                    }
                    update(next.id) { prev ->
                        prev.copy(
                            progress = p,
                            sentBytes = p.sent,
                            speedBytesPerSec = lastSpeed,
                            etaSeconds = eta,
                            completedFiles = (baseCompleted + completedInBatch).coerceAtMost(prev.uris.size),
                        )
                    }
                }
                update(next.id) { prev ->
                    val total = if (prev.totalBytes > 0L) prev.totalBytes else prev.sentBytes
                    prev.copy(
                        status = TransferStatus.Completed,
                        sentBytes = total,
                        completedFiles = prev.uris.size,
                        progress = prev.progress?.copy(sent = total, total = if (total > 0L) total else prev.progress.total),
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        error = null,
                    )
                }
                addHistory(ctx, next, false)
            } catch (_: NearDropCancelledException) {
                finishStopped()
            } catch (_: CancellationException) {
                finishStopped()
            } catch (t: Throwable) {
                val message = t.message?.takeIf { it.isNotBlank() }
                    ?: "Could not send. Check the Wi-Fi and try again."
                update(next.id) {
                    it.copy(
                        status = TransferStatus.Failed,
                        error = message,
                        speedBytesPerSec = 0.0,
                        etaSeconds = null,
                    )
                }
                addHistory(ctx, next, false)
            } finally {
                jobs.remove(next.id)
                pauseRequested.remove(next.id)
                cancelRequested.remove(next.id)
                if (currentId == next.id) currentId = null
                startNext()
            }
        }
        jobs[next.id] = job
    }

    private fun addHistory(context: Context, queued: TransferItem, cancelled: Boolean) {
        val current = find(queued.id) ?: queued
        val ok = current.status == TransferStatus.Completed
        val size = if (current.totalBytes > 0L) current.totalBytes else current.sentBytes
        runCatching {
            TransferStore.addHistory(
                context,
                TransferHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    name = current.title,
                    size = size,
                    deviceName = current.destinationName,
                    direction = "sent",
                    ok = ok && !cancelled,
                    at = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun nameOf(context: Context, uri: Uri): String = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null }
            ?: "file"
    } catch (_: Throwable) {
        "file"
    }

    private fun sizeOf(context: Context, uri: Uri): Long = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L }
            ?: -1L
    } catch (_: Throwable) {
        -1L
    }
}
