package dev.neroxx08.neardrop.transfer

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.NearDropAuthException
import dev.neroxx08.neardrop.net.NearDropBlockedException
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
                "denied" -> throw NearDropException("Transfer declined on this device.")
                "allowed" -> accepted(reply.token, reply.id)
                "pending" -> {
                    val outcome = NearDropClient.waitForRequest(
                        host = host,
                        port = destination.port,
                        requestId = reply.id,
                        phoneId = deviceId,
                        discoveryToken = sessionToken,
                    )
                    when (outcome?.status) {
                        "allowed" -> accepted(outcome.token, reply.id)
                        "blocked" -> throw NearDropException("This device blocked your transfer.")
                        "denied" -> throw NearDropException("Transfer declined on this device.")
                        "expired" -> throw NearDropException("The request expired on the device. Try again.")
                        else -> throw NearDropException(
                            "No answer from the device. Allow the transfer on the other device and try again.",
                        )
                    }
                }
                else -> throw NearDropException("Could not ask this device. Try again.")
            }
        }

        suspend fun uploadBatch(token: String, reqId: String?) {
            var sentBefore = 0L
            for ((offset, uri) in files.withIndex()) {
                val fileName = displayName(uri) ?: "file_${System.currentTimeMillis()}_${offset + 1}"
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                var lastFileSent = 0L
                var lastEmit = 0L
                var lastPercent = -1
                val fileSize = sizes[offset]
                val name = NearDropClient.upload(
                    host = host,
                    port = destination.port,
                    token = token,
                    deviceId = deviceId,
                    fromName = fromName,
                    fileName = fileName,
                    mimeType = mime,
                    size = sizes[offset],
                    batchId = batchId,
                    batchIndex = offset + 1,
                    batchTotal = total,
                    batchBytes = knownTotal,
                    requestId = reqId,
                    onBytes = { fileSent ->
                        lastFileSent = fileSent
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
                if (name != null) pcName = name
                sentBefore += if (sizes[offset] > 0) sizes[offset] else lastFileSent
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
