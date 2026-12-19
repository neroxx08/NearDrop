package dev.neroxx08.neardrop.transfer

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Real transport: uploads each file to the NearDrop service on the paired PC
 * over the local network.
 */
class HttpTransferService(private val context: Context) : TransferService {
    override suspend fun send(
        files: List<Uri>,
        destination: Device,
        onProgress: (SendProgress) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val host = destination.host
        if (host.isNullOrBlank()) {
            throw NearDropException("This device has no Wi-Fi address. Check the Wi-Fi.")
        }
        val token = destination.token?.takeIf { it.isNotBlank() }
        val store = DeviceStore(context)
        val deviceId = store.phoneId
        val fromName = store.thisDeviceName
        val resolver = context.contentResolver
        var pcName: String? = null
        // Files are sent one by one, never in parallel: the phone keeps its
        // memory low and the PC is not flooded (important for big batches).
        val batchId = UUID.randomUUID().toString()
        val total = files.size
        val sizes = files.map { fileSize(it) }
        val knownTotal = if (sizes.isNotEmpty() && sizes.all { it > 0 } && sizes.sum() > 0) sizes.sum() else -1L
        // Unpaired PCs show Allow / Deny in the DMS widget before the upload.
        var requestId: String? = null
        if (token == null) {
            val firstName = files.firstOrNull()?.let { displayName(it) } ?: "file"
            requestId = NearDropClient.requestTransfer(
                host = host,
                port = destination.port,
                pcId = destination.id,
                phoneId = deviceId,
                phoneName = fromName,
                fileCount = total,
                totalBytes = if (knownTotal > 0) knownTotal else 0L,
                firstFile = firstName,
                names = listOf(firstName),
            )
            when (NearDropClient.waitForRequest(host, destination.port, requestId, deviceId)) {
                "allowed" -> Unit
                "denied" -> throw NearDropException("Transfer declined on the PC.")
                "expired" -> throw NearDropException("The request expired on the PC. Try again.")
                else -> throw NearDropException("No answer from the PC. Allow the transfer in the NearDrop widget on the PC.")
            }
        }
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
                token = token.orEmpty(),
                deviceId = deviceId,
                fromName = fromName,
                fileName = fileName,
                mimeType = mime,
                size = sizes[offset],
                batchId = batchId,
                batchIndex = offset + 1,
                batchTotal = total,
                batchBytes = knownTotal,
                requestId = requestId,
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
        // Keep the PC name in sync if it was renamed on the PC side.
        val renamed = pcName?.takeIf { it.isNotBlank() && it != destination.name }
        if (renamed != null) {
            store.saveDevices(
                store.devices().map { if (it.id == destination.id) it.copy(name = renamed) else it },
            )
        }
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
