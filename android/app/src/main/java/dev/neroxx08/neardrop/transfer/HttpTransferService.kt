package dev.neroxx08.neardrop.transfer

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.TransferStore
import dev.neroxx08.neardrop.net.NearDropAuthException
import dev.neroxx08.neardrop.net.NearDropBlockedException
import dev.neroxx08.neardrop.net.NearDropCancelledException
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropDeclinedException
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.net.NearDropOffsetMismatchException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Real transport: uploads each file to a nearby PC or Android phone.
 *
 * Access model (1.2):
 * - A receiver that trusted this phone issues a peer token; it is saved in
 *   [Device.token] and used for direct uploads.
 * - Otherwise this phone asks POST /v1/request. The receiver shows
 *   Allow once / Always trust / Block. Allow once returns a request id,
 *   Always trust returns a peer token, Block refuses.
 */
class HttpTransferService(private val context: Context) : TransferService {
    private data class Access(val requestId: String?, val token: String)

    override suspend fun send(
        files: List<Uri>,
        destination: Device,
        onProgress: (SendProgress) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val sendContext = currentCoroutineContext()
        val host = destination.host
        if (host.isNullOrBlank()) {
            throw NearDropException("This device has no Wi-Fi address. Check the Wi-Fi.")
        }
        val store = DeviceStore(context)
        val deviceId = store.phoneId
        val fromName = store.thisDeviceName
        val resolver = context.contentResolver
        // Discovery / NFC token of an Android receiver (used only for /v1/request).
        val sessionToken = destination.sessionToken
        val existingPeerToken = destination.token?.takeIf { token ->
            token.isNotBlank() && token != sessionToken
        }
        // Remember the device (host, session token) without changing trust flags.
        store.remember(
            destination.copy(
                host = host,
                sessionToken = sessionToken ?: destination.sessionToken,
                token = existingPeerToken,
            ),
        )
        val batchId = UUID.randomUUID().toString()
        val total = files.size
        val sizes = files.map { fileSize(it) }
        val knownTotal = if (sizes.isNotEmpty() && sizes.all { it > 0 } && sizes.sum() > 0) sizes.sum() else -1L
        val names = files.take(8).map { uri -> displayName(uri) ?: "file" }
        val firstName = names.firstOrNull() ?: "file"
        val photoCount = files.count { uri ->
            runCatching { resolver.getType(uri) }.getOrNull()?.startsWith("image/") == true
        }
        var pcName: String? = null
        var activeTokenSelected = existingPeerToken ?: ""
        var requestId: String? = null

        suspend fun askAccess(): Access {
            val reply = NearDropClient.postRequest(
                host = host,
                port = destination.port,
                discoveryToken = sessionToken,
                phoneId = deviceId,
                phoneName = fromName,
                fileCount = total,
                totalBytes = if (knownTotal > 0) knownTotal else 0L,
                firstFile = firstName,
                names = names,
                photos = photoCount,
                folders = 0,
            )
            fun accepted(token: String?, fallbackRequestId: String): Access {
                val clean = token?.takeIf { it.isNotBlank() }
                if (clean != null) {
                    store.savePeerToken(
                        destination.copy(host = host, sessionToken = sessionToken ?: destination.sessionToken),
                        clean,
                    )
                    return Access(null, clean)
                }
                return Access(fallbackRequestId.takeIf { it.isNotBlank() }, "")
            }
            return when (reply.status) {
                "blocked" -> throw NearDropException("This device blocked your transfer.")
                "denied" -> throw NearDropDeclinedException()
                "allowed" -> accepted(reply.token, reply.id)
                "pending" -> {
                    val outcome = NearDropClient.waitForRequest(
                        host = host,
                        port = destination.port,
                        requestId = reply.id,
                        phoneId = deviceId,
                        discoveryToken = sessionToken,
                        isCancelled = { !sendContext.isActive },
                    )
                    when (outcome?.status) {
                        "allowed" -> accepted(outcome.token, reply.id)
                        "blocked" -> throw NearDropException("This device blocked your transfer.")
                        "denied" -> throw NearDropDeclinedException()
                        "expired" -> throw NearDropException("The request expired on the device. Try again.")
                        else -> throw NearDropException(
                            "No answer from the device. Allow the transfer on the other device and try again.",
                        )
                    }
                }
                else -> throw NearDropException("Could not ask this device. Try again.")
            }
        }

        val resumeSupported = NearDropClient.receiverInfo(host, destination.port).resume

        suspend fun uploadBatch(token: String, reqId: String?) {
            var sentBefore = 0L
            for ((offset, uri) in files.withIndex()) {
                val fileName = displayName(uri) ?: "file_${System.currentTimeMillis()}_${offset + 1}"
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val fileSize = sizes[offset]
                var lastFileSent = 0L
                var lastEmit = 0L
                var lastPercent = -1
                var lastSavedAt = 0L
                var lastSavedBytes = 0L
                var pcNameResult: String? = null
                val resumeKey = if (resumeSupported && fileSize > 0L) {
                    "${destination.id}|$fileName|$fileSize"
                } else {
                    null
                }
                var resumeOffset = if (resumeKey != null) {
                    val hint = TransferStore.resumeHint(context, resumeKey).coerceIn(0L, fileSize - 1L)
                    // Ask the receiver for its real partial size so the offset always matches.
                    if (hint > 0L || fileSize >= 1_000_000L) {
                        NearDropClient.resumeOffset(host, destination.port, deviceId, fileName, fileSize)
                    } else {
                        0L
                    }
                } else {
                    0L
                }
                var attempt = 0
                while (true) {
                    lastFileSent = resumeOffset
                    val name = try {
                        NearDropClient.upload(
                            host = host,
                            port = destination.port,
                            token = token,
                            deviceId = deviceId,
                            fromName = fromName,
                            fileName = fileName,
                            mimeType = mime,
                            size = fileSize,
                            batchId = batchId,
                            batchIndex = offset + 1,
                            batchTotal = total,
                            batchBytes = knownTotal,
                            requestId = reqId,
                            offset = resumeOffset,
                            isCancelled = { !sendContext.isActive },
                            onBytes = { fileSent ->
                                lastFileSent = fileSent
                                if (resumeKey != null) {
                                    val nowSave = SystemClock.elapsedRealtime()
                                    if (fileSent - lastSavedBytes >= 1_000_000L || nowSave - lastSavedAt >= 1500L) {
                                        TransferStore.setResumeHint(context, resumeKey, fileSent)
                                        lastSavedBytes = fileSent
                                        lastSavedAt = nowSave
                                    }
                                }
                                // Throttle UI updates: big files would otherwise post
                                // progress thousands of times and slow the screen down.
                                val now = SystemClock.elapsedRealtime()
                                val percent = if (fileSize > 0) ((fileSent * 100) / fileSize).toInt().coerceIn(0, 100) else -1
                                val done = fileSize > 0 && fileSent >= fileSize
                                val due = now - lastEmit >= 80
                                if (done || (due && (fileSize <= 0 || percent != lastPercent))) {
                                    lastPercent = percent
                                    lastEmit = now
                                    onProgress(
                                        SendProgress(
                                            fileIndex = offset + 1,
                                            fileCount = total,
                                            fileName = fileName,
                                            fileSent = fileSent,
                                            fileSize = fileSize,
                                            sent = sentBefore + fileSent,
                                            total = knownTotal,
                                        ),
                                    )
                                }
                            },
                        ) {
                            resolver.openInputStream(uri) ?: throw NearDropException("Could not read this file.")
                        }
                    } catch (e: NearDropOffsetMismatchException) {
                        attempt++
                        val next = if (e.serverOffset in 0L until fileSize) e.serverOffset else 0L
                        if (next == resumeOffset || attempt > 2) {
                            if (resumeOffset == 0L) {
                                if (resumeKey != null) TransferStore.clearResumeHint(context, resumeKey)
                                throw NearDropException("Could not send this file. Try again.")
                            }
                            resumeOffset = 0L
                            if (resumeKey != null) TransferStore.clearResumeHint(context, resumeKey)
                        } else {
                            resumeOffset = next
                        }
                        continue
                    } catch (e: NearDropCancelledException) {
                        if (resumeKey != null) TransferStore.setResumeHint(context, resumeKey, lastFileSent)
                        throw e
                    } catch (e: NearDropException) {
                        if (resumeKey != null && lastFileSent > 0L) {
                            TransferStore.setResumeHint(context, resumeKey, lastFileSent)
                        }
                        throw e
                    }
                    pcNameResult = name
                    if (resumeKey != null) TransferStore.clearResumeHint(context, resumeKey)
                    break
                }
                if (pcNameResult != null) pcName = pcNameResult
                sentBefore += if (fileSize > 0) fileSize else lastFileSent
                if (offset < total - 1) delay(80)
            }
        }

        var access: Access
        if (existingPeerToken != null) {
            access = Access(null, existingPeerToken)
        } else {
            access = askAccess()
        }
        activeTokenSelected = access.token
        requestId = access.requestId
        try {
            uploadBatch(access.token, access.requestId)
        } catch (e: NearDropAuthException) {
            // The receiver forgot this phone (untrusted): ask again once.
            if (existingPeerToken == null) throw NearDropException(e.message ?: "Access was refused.")
            store.clearPeerToken(destination.id)
            access = askAccess()
            activeTokenSelected = access.token
            requestId = access.requestId
            try {
                uploadBatch(access.token, access.requestId)
            } catch (inner: NearDropBlockedException) {
                throw NearDropException(inner.message ?: "This device blocked your transfer.")
            }
        } catch (e: NearDropBlockedException) {
            throw NearDropException(e.message ?: "This device blocked your transfer.")
        }
        if (activeTokenSelected.isNotBlank()) {
            store.savePeerToken(
                destination.copy(host = host, sessionToken = sessionToken ?: destination.sessionToken),
                activeTokenSelected,
            )
        }
        // Keep the receiver name in sync if it was renamed on the other side.
        val renamed = pcName?.takeIf { it.isNotBlank() && it != destination.name }
        if (renamed != null) store.rename(destination.id, renamed)
    }

    private fun displayName(uri: Uri): String? = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
    } catch (_: Throwable) {
        null
    }

    private fun fileSize(uri: Uri): Long = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
            } ?: -1L
    } catch (_: Throwable) {
        -1L
    }
}
