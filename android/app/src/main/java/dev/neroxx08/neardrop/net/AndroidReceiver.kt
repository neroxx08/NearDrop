package dev.neroxx08.neardrop.net

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.TransferHistoryEntry
import dev.neroxx08.neardrop.data.TransferStore
import dev.neroxx08.neardrop.nfc.NfcPayload
import dev.neroxx08.neardrop.nfc.NfcPhone
import dev.neroxx08.neardrop.util.ImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLConnection
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream
import java.util.concurrent.atomic.AtomicBoolean

/** One file received from another Android phone through NFC + Wi-Fi. */
data class ReceivedItem(
    val id: String,
    val name: String,
    val size: Long,
    val mime: String,
    val uri: Uri,
    val from: String,
    val savedToGallery: Boolean,
    val at: Long,
    val preview: ImageBitmap? = null,
)

/** An unknown PC or phone asking to send files to this phone. */
data class IncomingRequest(
    val id: String,
    val fromId: String,
    val fromName: String,
    val files: Int,
    val bytes: Long,
    val firstFile: String,
    val createdAt: Long,
    val kind: String = "pc",
    /** Requests from this device in the last 5 minutes, including this one. */
    val recent: Int = 1,
    /** File kind counts used by the request cards ("3 photos and 1 file"). */
    val photos: Int = 0,
    val folders: Int = 0,
) {
    /** Block is offered only after more than 3 requests from the same device in 5 minutes. */
    val canBlock: Boolean get() = recent > SPAM_BLOCK_AFTER

    /** Short text after "wants to send you": the file name for one file, counts for several. */
    fun summaryText(): String = TransferText.summary(files, photos, folders, firstFile)

    companion object {
        const val SPAM_WINDOW_MS = 5 * 60_000L
        const val SPAM_BLOCK_AFTER = 3
    }
}

/** Live receive progress shown in the app and in the background notification. */
data class TransferProgress(
    val active: Boolean = false,
    val file: String = "",
    val from: String = "",
    val index: Int = 1,
    val total: Int = 1,
    val received: Long = 0L,
    val size: Long = 0L,
    val percent: Float = 0f,
    val speed: Long = 0L,
    /** Seconds left, or -1 when the speed or the total size is not known. */
    val etaSec: Long = -1L,
)

/** Result of a finished receive, shown by the "File received" bubble and the overlay details. */
data class TransferSummary(
    val files: Int = 1,
    val bytes: Long = 0L,
    val durationMs: Long = 0L,
    val averageSpeed: Long = 0L,
    val method: String = "Wi-Fi",
)

private data class RequestRecord(
    val id: String,
    val fromId: String,
    var fromName: String,
    var kind: String = "pc",
    var files: Int,
    var bytes: Long,
    var firstFile: String,
    var photos: Int = 0,
    var folders: Int = 0,
    var status: String,
    val createdAt: Long,
    var updatedAt: Long,
    var expiresAt: Long,
    var allowUntil: Long,
    var token: String? = null,
)

/**
 * Android-to-Android receiver. Runs a small HTTP server on the local Wi-Fi
 * while the app is open and answers NFC taps as a host card emulation tag
 * (see NearDropHceService). A NearDrop phone that taps ours reads the address
 * and session token over NFC, then uploads each file to this server.
 */
object AndroidReceiver {
    private const val TAG = "NearDropReceiver"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val started = AtomicBoolean(false)

    var listening by mutableStateOf(false)
        private set
    var port by mutableStateOf(0)
        private set
    @Volatile
    private var sessionToken = ""
    private var appContext: Context? = null

    // Other NearDrop phones see this phone while the Receive tab is open, or
    // at all times while background mode is on.
    @Volatile
    private var tabVisible = false
    @Volatile
    private var backgroundActive = false

    /** Shows or hides this phone in the Android devices list of other phones. */
    fun setDiscoverable(value: Boolean) {
        tabVisible = value
    }

    /** Background mode keeps the phone discoverable and reachable when the app is away. */
    fun setBackgroundActive(active: Boolean) {
        backgroundActive = active
    }

    /**
     * Called on the main thread when a file, a folder or a whole send batch is saved.
     * A batch of several files is delivered once with every saved item and the batch
     * summary, so notifications show the total instead of one alert per file.
     */
    @Volatile
    var onArrival: ((List<ReceivedItem>, TransferSummary) -> Unit)? = null

    /** Received files, newest first. Kept for the current app session. */
    val received = mutableStateListOf<ReceivedItem>()

    /** Pending Allow once / Always trust / Deny requests from unknown devices. */
    val pendingRequests = mutableStateListOf<IncomingRequest>()

    /** Request timestamps per device (5 minute window) used to offer Block on repeat senders. */
    private val requestAttempts = HashMap<String, ArrayList<Long>>()

    /** Live receive progress for the in-app card and the background notification. */
    var transfer by mutableStateOf(TransferProgress())
        private set

    /** True only while MainActivity is resumed. A foreground service keeps the process
     *  importance high, so process importance cannot tell whether the UI is on screen. */
    @Volatile
    private var uiVisible = false

    /** Background service hooks when the app goes to background or comes back on screen. */
    @Volatile
    var onUiHidden: (() -> Unit)? = null
    @Volatile
    var onUiShown: (() -> Unit)? = null

    /** Called by MainActivity from onResume (true) and onPause (false). */
    fun setUiVisible(visible: Boolean) {
        if (uiVisible == visible) return
        uiVisible = visible
        mainHandler.post {
            if (visible) onUiShown?.invoke() else onUiHidden?.invoke()
        }
    }

    fun isUiVisible(): Boolean = uiVisible

    /** Background service hooks. */
    @Volatile
    var onRequest: ((IncomingRequest) -> Unit)? = null
    @Volatile
    var onRequestResolved: ((String) -> Unit)? = null
    @Volatile
    var onTransferUpdate: ((TransferProgress) -> Unit)? = null
    @Volatile
    var onTransferFinished: ((TransferProgress) -> Unit)? = null

    private const val REQUEST_TIMEOUT_MS = 60_000L
    private const val REQUEST_ALLOW_MS = 180_000L
    private const val BATCH_HOLD_MS = 6_000L
    private val requestLock = Any()
    private val requests = HashMap<String, RequestRecord>()
    private val batchLock = Any()
    private val batchDone = HashMap<String, Long>()
    private val progressLock = Any()
    private var trLastTime = 0L
    private var trLastBytes = 0L
    private var trSpeed = 0.0
    private var trLastEmit = 0L
    private var trFile = ""
    private var trFrom = ""
    private var trIndex = 1
    private var trTotal = 1
    private var trSize = -1L
    private var trBatchBefore = 0L
    private var trBatchTotal = -1L

    // Batch metrics for the "File received" details (average speed, duration, method).
    private val summaryLock = Any()
    private var sumStart = 0L
    private var sumBytes = 0L
    private var sumFiles = 0
    private var sumBatchId = ""
    private var sumMethod = "Wi-Fi"
    private var sumLastAt = 0L

    fun ensureStarted(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (!started.compareAndSet(false, true)) return
        sessionToken = UUID.randomUUID().toString()
        scope.launch {
            while (true) {
                delay(1000)
                sweepExpiredRequests()
            }
        }
        sweepStaleParts(app)
        scope.launch {
            while (true) {
                delay(60L * 60L * 1000L)
                sweepStaleParts(app)
            }
        }
        scope.launch {
            try {
                val server = ServerSocket(0)
                port = server.localPort
                listening = true
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "listening on port $port token=$sessionToken")
                } else {
                    Log.i(TAG, "listening on port $port")
                }
                scope.launch { runDiscoveryResponder() }
                while (true) {
                    val socket = try {
                        server.accept()
                    } catch (_: Throwable) {
                        break
                    }
                    launch { handleSocket(socket) }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "receiver failed", t)
                listening = false
                port = 0
                started.set(false)
            }
        }
    }

    fun token(): String = sessionToken

    /** Removes an item from the Receive list. The saved file stays on the phone. */
    fun dismiss(id: String) {
        received.removeAll { it.id == id }
    }

    /** Deletes the saved file from the phone and removes it from the Receive list. */
    fun deleteFromDevice(context: Context, id: String) {
        val item = received.firstOrNull { it.id == id } ?: return
        received.removeAll { it.id == id }
        val app = context.applicationContext
        scope.launch {
            runCatching {
                if (item.savedToGallery) {
                    app.contentResolver.delete(item.uri, null, null)
                } else {
                    File(item.uri.path ?: "").delete()
                }
            }
        }
    }

    /**
     * Answers the NearDrop UDP discovery broadcast while the Receive tab is
     * open, so another phone on the same Wi-Fi can list this phone and send
     * files to it without an NFC tap. The reply carries the session token.
     */
    private fun runDiscoveryResponder() {
        val socket = try {
            DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(NearDropClient.DEFAULT_PORT))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "discovery socket unavailable", t)
            return
        }
        val buffer = ByteArray(1024)
        while (true) {
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val text = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                if (text != "NEARDROP_DISCOVER_V1") continue
                // Never answer this phone's own discovery broadcast.
                val sender = packet.address?.hostAddress
                if (sender != null && sender in localIpv4Addresses()) continue
                if (!tabVisible && !backgroundActive) continue
                val context = appContext ?: continue
                val httpPort = port
                if (httpPort <= 0) continue
                val store = DeviceStore(context)
                val json = JSONObject()
                    .put("id", store.phoneId)
                    .put("name", store.thisDeviceName)
                    .put("port", httpPort)
                    .put("kind", "android")
                    .put("token", sessionToken)
                val reply = "NEARDROP_HELLO_V1 $json".toByteArray(Charsets.UTF_8)
                socket.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
            } catch (_: Throwable) {
                // Keep listening for the next discovery broadcast.
            }
        }
    }

    /** NFC payload read by the sending phone: our name, address, port and token. */
    fun nfcPayload(context: Context): ByteArray {
        ensureStarted(context)
        val deadline = SystemClock.elapsedRealtime() + 1500
        while (port == 0 && SystemClock.elapsedRealtime() < deadline) {
            try {
                Thread.sleep(20)
            } catch (_: InterruptedException) {
                break
            }
        }
        val store = DeviceStore(context.applicationContext)
        val phone = NfcPhone(
            name = store.thisDeviceName,
            host = localIpv4().orEmpty(),
            port = port,
            token = sessionToken,
            id = store.phoneId,
        )
        return NfcPayload.encode(phone)
    }

    private fun handleSocket(socket: Socket) {
        try {
            socket.use { s ->
                s.soTimeout = 20000
                val input = BufferedInputStream(s.getInputStream())
                val output = s.getOutputStream()
                val headerText = readHeaders(input) ?: return
                val lines = headerText.split("\r\n")
                val requestLine = lines.firstOrNull()?.split(" ") ?: return
                val method = requestLine.getOrNull(0).orEmpty()
                val rawPath = requestLine.getOrNull(1).orEmpty()
                val path = rawPath.substringBefore('?')
                val query = rawPath.substringAfter('?', "")
                val headers = HashMap<String, String>()
                for (index in 1 until lines.size) {
                    val line = lines[index]
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase()] =
                            line.substring(colon + 1).trim()
                    }
                }
                val context = appContext ?: run {
                    respond(output, 500, "{}")
                    return
                }
                // Headers are in: a large file may legitimately pause for a while between chunks.
                s.soTimeout = 120000
                val transferMethod = transferMethodFor(s.localAddress?.hostAddress)
                if (method == "GET" && path == "/v1/info") {
                    val store = DeviceStore(context)
                    val body = JSONObject()
                        .put("id", store.phoneId)
                        .put("name", store.thisDeviceName)
                        .put("port", port)
                        .put("kind", "android")
                        .put("resume", true)
                        .put("free_bytes", freeBytes(context))
                        .toString()
                    respond(output, 200, body)
                    return
                }
                if (method == "POST" && path == "/v1/request") {
                    handleRequestPost(context, headers, input, output)
                    return
                }
                if (method == "GET" && path == "/v1/request") {
                    handleRequestGet(headers, query, output)
                    return
                }
                if (method == "GET" && path == "/v1/resume") {
                    handleResumeGet(context, headers, output)
                    return
                }
                if (method == "POST" && path == "/v1/transfer") {
                    val token = headers["x-neardrop-token"].orEmpty()
                    val fromId = headers["x-neardrop-device"].orEmpty()
                    val store = DeviceStore(context)
                    if (fromId.isNotBlank() && store.isBlocked(fromId)) {
                        respond(output, 403, """{"error":"blocked"}""")
                        return
                    }
                    val trustedMatch = fromId.isNotBlank() && token.isNotBlank() &&
                        store.find(fromId)?.let {
                            it.trusted && !it.blocked && it.incomingToken != null && sameToken(it.incomingToken.orEmpty(), token)
                        } == true
                    val reqId = headers["x-neardrop-request"].orEmpty()
                    val requestOk = requestAllowsUpload(reqId, fromId)
                    if (!trustedMatch && !requestOk) {
                        respond(output, 403, """{"error":"approval_required"}""")
                        return
                    }
                    val isArchive = headers["x-neardrop-archive"].orEmpty()
                        .trim().equals("folder", ignoreCase = true)
                    val fixedLength = headers["content-length"]?.toLongOrNull()
                    val chunked = headers["transfer-encoding"].orEmpty().contains("chunked", ignoreCase = true)
                    if (!chunked && (fixedLength == null || fixedLength < 0)) {
                        respond(output, 411, """{"error":"length"}""")
                        return
                    }
                    val displayName = sanitizeName(decodeHeader(headers["x-neardrop-name"] ?: "file"))
                    val mime = headers["x-neardrop-mime"]?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                    val from = decodeHeader(headers["x-neardrop-from"] ?: "")
                        .trim()
                        .ifBlank { headers["x-neardrop-device"].orEmpty().take(32) }
                    val batchId = headers["x-neardrop-batch"].orEmpty()
                    val batchIndex = headers["x-neardrop-batch-index"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val batchTotal = headers["x-neardrop-batch-total"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val batchTotalBytes = headers["x-neardrop-batch-bytes"]?.toLongOrNull() ?: -1L
                    val fileSize = if (chunked) -1L else fixedLength ?: 0L
                    val batchBefore = synchronized(batchLock) {
                        if (batchId.isNotBlank()) batchDone[batchId] ?: 0L else 0L
                    }
                    if (isArchive) {
                        val tempZip = File(context.cacheDir, "nd-folder-${UUID.randomUUID()}.zip")
                        startTransferState(
                            file = displayName,
                            from = from,
                            index = batchIndex,
                            total = batchTotal,
                            size = fileSize,
                            batchBefore = batchBefore,
                            batchTotalBytes = batchTotalBytes,
                            batchId = batchId,
                            method = transferMethod,
                        )
                        val archiveBytes = try {
                            var copied = 0L
                            FileOutputStream(tempZip).use { out ->
                                copied = if (chunked) {
                                    copyChunked(input, out) { sent -> updateTransferState(sent) }
                                } else {
                                    copyFixed(input, out, fixedLength ?: 0L) { sent -> updateTransferState(sent) }
                                }
                                out.flush()
                            }
                            copied
                        } catch (_: Throwable) {
                            finishTransferState()
                            runCatching { tempZip.delete() }
                            respond(output, 500, """{"error":"write"}""")
                            return
                        }
                        finishTransferState(keepForBatch = noteBatchFileDone(batchId, batchIndex, batchTotal))
                        val saved = try {
                            saveFolderArchive(context, tempZip, displayName, from)
                        } catch (_: Throwable) {
                            runCatching { tempZip.delete() }
                            respond(output, 500, """{"error":"extract"}""")
                            return
                        }
                        runCatching { tempZip.delete() }
                        if (saved.isEmpty()) {
                            respond(output, 500, """{"error":"extract"}""")
                            return
                        }
                        if (batchId.isNotBlank()) {
                            synchronized(batchLock) {
                                batchDone[batchId] = (batchDone[batchId] ?: 0L) + archiveBytes
                            }
                        }
                        val summary = recordTransferDone(archiveBytes, saved.size.coerceAtLeast(1), batchId)
                        mainHandler.post {
                            for (item in saved.asReversed()) received.add(0, item)
                            queueArrival(saved, summary, batchId, batchIndex, batchTotal)
                        }
                        saved.forEach { loadPreview(context, it) }
                        saved.forEach { item ->
                            runCatching {
                                TransferStore.addHistory(
                                    context,
                                    TransferHistoryEntry(
                                        id = item.id,
                                        name = item.name,
                                        size = item.size,
                                        deviceName = item.from,
                                        direction = "received",
                                        ok = true,
                                        at = item.at,
                                    ),
                                )
                            }
                        }
                        respond(
                            output,
                            200,
                            JSONObject()
                                .put("server_name", store.thisDeviceName)
                                .put("folder", true)
                                .put("files", saved.size)
                                .toString(),
                        )
                        return
                    }
                    val offsetHeader = headers["x-neardrop-offset"]
                    val resumeOffset = offsetHeader?.trim()?.toLongOrNull() ?: 0L
                    if (offsetHeader != null && (resumeOffset < 0L || (resumeOffset > 0L && chunked))) {
                        respond(output, 400, """{"error":"bad_offset"}""")
                        return
                    }
                    val announcedTotal = headers["x-neardrop-file-size"]?.trim()?.toLongOrNull()?.takeIf { it > 0L }
                    val fullSize = if (chunked) {
                        -1L
                    } else {
                        announcedTotal ?: (resumeOffset + (fixedLength ?: 0L))
                    }
                    // Fixed-length uploads go to a private .part file first so a
                    // dropped connection can resume where it stopped. Chunked
                    // uploads (unknown size) still work but cannot resume.
                    val incomingDir = File(context.filesDir, "incoming").apply { mkdirs() }
                    val tempFile = if (chunked) {
                        File(incomingDir, "chunked-${UUID.randomUUID()}.part")
                    } else {
                        File(incomingDir, partNameFor(fromId, from, displayName, fullSize))
                    }
                    if (!chunked && announcedTotal != null && resumeOffset + (fixedLength ?: 0L) != announcedTotal) {
                        val have = if (tempFile.exists()) tempFile.length() else 0L
                        respond(
                            output,
                            409,
                            JSONObject()
                                .put("error", "offset_mismatch")
                                .put("offset", have)
                                .toString(),
                        )
                        return
                    }
                    if (!chunked && resumeOffset > 0L) {
                        val have = if (tempFile.exists()) tempFile.length() else 0L
                        if (have != resumeOffset) {
                            respond(
                                output,
                                409,
                                JSONObject()
                                    .put("error", "offset_mismatch")
                                    .put("offset", have)
                                    .toString(),
                            )
                            return
                        }
                    }
                    startTransferState(
                        file = displayName,
                        from = from,
                        index = batchIndex,
                        total = batchTotal,
                        size = fullSize,
                        batchBefore = batchBefore,
                        batchTotalBytes = batchTotalBytes,
                        batchId = batchId,
                        method = transferMethod,
                    )
                    if (!chunked && resumeOffset > 0L) updateTransferState(resumeOffset)
                    try {
                        FileOutputStream(tempFile, !chunked && resumeOffset > 0L).use { out ->
                            if (chunked) {
                                copyChunked(input, out) { sent -> updateTransferState(sent) }
                            } else {
                                copyFixed(input, out, fixedLength ?: 0L) { sent ->
                                    updateTransferState(resumeOffset + sent)
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        // Keep a fixed-length .part so the sender can resume later.
                        finishTransferState()
                        if (chunked) runCatching { tempFile.delete() }
                        respond(output, 500, """{"error":"write"}""")
                        return
                    }
                    val expectedTotal = if (chunked) -1L else fullSize
                    if (expectedTotal >= 0L && tempFile.length() != expectedTotal) {
                        finishTransferState()
                        respond(output, 500, """{"error":"write"}""")
                        return
                    }
                    val bytesWritten = tempFile.length()
                    val destination = openDestination(context, displayName, mime)
                    if (destination == null) {
                        finishTransferState()
                        respond(output, 500, """{"error":"storage"}""")
                        return
                    }
                    try {
                        tempFile.inputStream().use { src ->
                            destination.stream.use { dst -> src.copyTo(dst, 64 * 1024) }
                        }
                        if (destination.fromMediaStore) {
                            val values = ContentValues().apply {
                                put(MediaStore.MediaColumns.IS_PENDING, 0)
                            }
                            runCatching {
                                context.contentResolver.update(destination.uri, values, null, null)
                            }
                        }
                    } catch (t: Throwable) {
                        finishTransferState()
                        runCatching { if (destination.fromMediaStore) context.contentResolver.delete(destination.uri, null, null) else File(destination.uri.path ?: "").delete() }
                        respond(output, 500, """{"error":"storage"}""")
                        return
                    }
                    runCatching { tempFile.delete() }
                    if (batchId.isNotBlank()) {
                        synchronized(batchLock) {
                            batchDone[batchId] = (batchDone[batchId] ?: 0L) + bytesWritten
                        }
                    }
                    finishTransferState(keepForBatch = noteBatchFileDone(batchId, batchIndex, batchTotal))
                    val summary = recordTransferDone(bytesWritten, 1, batchId)
                    val item = ReceivedItem(
                        id = UUID.randomUUID().toString(),
                        name = destination.name,
                        size = bytesWritten,
                        mime = mime,
                        uri = destination.uri,
                        from = from.trim().take(32),
                        savedToGallery = destination.fromMediaStore,
                        at = System.currentTimeMillis(),
                    )
                    mainHandler.post {
                        received.add(0, item)
                        queueArrival(listOf(item), summary, batchId, batchIndex, batchTotal)
                    }
                    loadPreview(context, item)
                    runCatching {
                        TransferStore.addHistory(
                            context,
                            TransferHistoryEntry(
                                id = item.id,
                                name = item.name,
                                size = item.size,
                                deviceName = item.from,
                                direction = "received",
                                ok = true,
                                at = item.at,
                            ),
                        )
                    }
                    respond(
                        output,
                        200,
                        JSONObject().put("server_name", store.thisDeviceName).toString(),
                    )
                    return
                }
                respond(output, 404, """{"error":"not_found"}""")
            }
        } catch (_: Throwable) {
            // Dropped connection or bad request: ignore.
        }
    }

    // ------------------------------------------------------------------
    // Unpaired transfer requests (allow / deny) and live progress
    // ------------------------------------------------------------------

    /** Approves, trusts, denies or blocks a pending request from the UI or a notification action. */
    fun resolveRequest(id: String, decision: String) {
        if (id.isBlank()) return
        val now = System.currentTimeMillis()
        var changed = false
        val normalized = decision.trim().lowercase()
        synchronized(requestLock) {
            pruneRequestsLocked(now)
            val record = requests[id]
            if (record != null && record.status == "pending") {
                val context = appContext
                when (normalized) {
                    "once", "allow", "allowed" -> {
                        record.status = "allowed"
                        record.allowUntil = now + REQUEST_ALLOW_MS
                        record.token = null
                    }
                    "trust", "always", "always_trust" -> {
                        val trusted = if (context != null) {
                            DeviceStore(context).trust(
                                Device(
                                    id = record.fromId,
                                    name = record.fromName,
                                    kind = record.kind.ifBlank { "pc" },
                                ),
                            )
                        } else null
                        val token = trusted?.incomingToken
                        if (token.isNullOrBlank()) {
                            record.status = "denied"
                            record.allowUntil = 0L
                            record.token = null
                        } else {
                            record.status = "allowed"
                            record.allowUntil = now + REQUEST_ALLOW_MS
                            record.token = token
                        }
                    }
                    "block", "blacklist" -> {
                        if (context != null) {
                            DeviceStore(context).block(
                                Device(
                                    id = record.fromId,
                                    name = record.fromName,
                                    kind = record.kind.ifBlank { "pc" },
                                ),
                            )
                        }
                        record.status = "blocked"
                        record.allowUntil = 0L
                        record.token = null
                    }
                    "deny", "denied", "reject", "no", "false", "0" -> {
                        record.status = "denied"
                        record.allowUntil = 0L
                        record.token = null
                    }
                    else -> {
                        record.status = "denied"
                        record.allowUntil = 0L
                        record.token = null
                    }
                }
                record.updatedAt = now
                changed = true
            }
        }
        if (changed) {
            mainHandler.post {
                pendingRequests.removeAll { it.id == id }
                onRequestResolved?.invoke(id)
            }
        }
    }

    /** Two-way helper kept for old call sites: allow once or deny. */
    fun resolveRequest(id: String, allow: Boolean) {
        resolveRequest(id, if (allow) "once" else "deny")
    }

    private fun sweepExpiredRequests() {
        val now = System.currentTimeMillis()
        synchronized(batchLock) {
            if (batchDone.size > 256) batchDone.clear()
        }
        val expired = synchronized(requestLock) {
            pruneRequestsLocked(now)
            requests.values.filter { it.status == "expired" }.map { it.id }.toSet()
        }
        if (expired.isEmpty()) return
        mainHandler.post {
            val removed = pendingRequests.filter { it.id in expired }
            if (removed.isNotEmpty()) {
                pendingRequests.removeAll { it.id in expired }
                removed.forEach { onRequestResolved?.invoke(it.id) }
            }
        }
    }

    private fun pruneRequestsLocked(now: Long) {
        val iterator = requests.values.iterator()
        while (iterator.hasNext()) {
            val record = iterator.next()
            if (record.status == "pending" && now > record.expiresAt) {
                record.status = "expired"
                record.updatedAt = now
            }
            if (record.status == "allowed" && record.allowUntil > 0 && now > record.allowUntil) {
                record.status = "expired"
                record.updatedAt = now
            }
            if ((record.status == "denied" || record.status == "expired" || record.status == "blocked") && now - record.updatedAt > 300_000L) {
                iterator.remove()
            }
        }
        val attempts = requestAttempts.entries.iterator()
        while (attempts.hasNext()) {
            val entry = attempts.next()
            entry.value.removeAll { now - it > IncomingRequest.SPAM_WINDOW_MS }
            if (entry.value.isEmpty()) attempts.remove()
        }
    }

    /** Records a request attempt and returns how many this device sent in the 5 minute window. */
    private fun recordRequestAttemptLocked(fromId: String, now: Long): Int {
        val times = requestAttempts.getOrPut(fromId) { ArrayList() }
        times.removeAll { now - it > IncomingRequest.SPAM_WINDOW_MS }
        times.add(now)
        return times.size
    }

    private fun requestAllowsUpload(requestId: String, fromId: String): Boolean {
        if (requestId.isBlank() || fromId.isBlank()) return false
        val now = System.currentTimeMillis()
        synchronized(requestLock) {
            pruneRequestsLocked(now)
            val record = requests[requestId] ?: return false
            return record.fromId == fromId && record.status == "allowed" && now <= record.allowUntil
        }
    }

    private fun handleRequestPost(
        context: Context,
        headers: Map<String, String>,
        input: InputStream,
        output: OutputStream,
    ) {
        if (!sameToken(headers["x-neardrop-token"].orEmpty(), sessionToken)) {
            respond(output, 401, """{"error":"session_expired"}""")
            return
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        if (length <= 0 || length > 65536) {
            respond(output, 400, """{"error":"bad_request"}""")
            return
        }
        val raw = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(raw, offset, length - offset)
            if (read < 0) break
            offset += read
        }
        val json = try {
            JSONObject(String(raw, 0, offset, Charsets.UTF_8))
        } catch (_: Throwable) {
            respond(output, 400, """{"error":"bad_request"}""")
            return
        }
        val fromId = json.optString("device_id")
            .ifBlank { json.optString("from_id") }
            .trim().take(64)
        val fromName = json.optString("device_name")
            .ifBlank { json.optString("from_name") }
            .trim().take(48).ifBlank { "NearDrop device" }
        if (fromId.isBlank()) {
            respond(output, 400, """{"error":"bad_request"}""")
            return
        }
        val kind = json.optString("kind")
            .ifBlank { headers["x-neardrop-kind"].orEmpty() }
            .trim().lowercase().ifBlank { "pc" }.take(16)
        val files = json.optInt("files", 1).coerceIn(1, 999)
        val bytes = json.optLong("bytes", 0L).coerceAtLeast(0L)
        val firstFile = json.optString("first_file").take(120)
        // New senders send photo and folder counts. Older senders only send names:
        // fall back to the photo extensions in those names.
        val names = json.optJSONArray("names")?.let { array ->
            (0 until minOf(array.length(), 16)).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotBlank() }
            }
        } ?: emptyList()
        val photosRaw = json.optInt("photos", -1)
        val foldersRaw = json.optInt("folders", -1)
        val photos = if (photosRaw >= 0) {
            photosRaw.coerceIn(0, files)
        } else {
            names.count { TransferText.isPhotoName(it) }.coerceAtMost(files)
        }
        val folders = if (foldersRaw >= 0) foldersRaw.coerceIn(0, files - photos) else 0
        val now = System.currentTimeMillis()
        val store = DeviceStore(context)

        // Blacklist: refuse every incoming transfer and drop pending requests.
        if (store.isBlocked(fromId)) {
            val removed = mutableListOf<IncomingRequest>()
            synchronized(requestLock) {
                pruneRequestsLocked(now)
                for (record in requests.values) {
                    if (record.fromId == fromId && record.status == "pending") {
                        record.status = "blocked"
                        record.updatedAt = now
                        record.allowUntil = 0L
                        record.token = null
                    }
                }
            }
            mainHandler.post {
                removed.addAll(pendingRequests.filter { it.fromId == fromId })
                if (removed.isNotEmpty()) {
                    pendingRequests.removeAll { it.fromId == fromId }
                    removed.forEach { onRequestResolved?.invoke(it.id) }
                }
            }
            respond(
                output,
                200,
                JSONObject().put("ok", false).put("status", "blocked").put("error", "blocked").toString(),
            )
            return
        }

        // Whitelist: trusted devices are allowed right away and get their token.
        val existingTrusted = store.find(fromId)?.takeIf { it.trusted && !it.blocked }
        if (existingTrusted != null) {
            val trusted = store.trust(existingTrusted.copy(name = fromName, kind = kind, lastSeen = now))
            val token = trusted.incomingToken.orEmpty()
            val rid = "req-" + UUID.randomUUID().toString().take(16)
            synchronized(requestLock) {
                pruneRequestsLocked(now)
                for (record in requests.values) {
                    if (record.fromId == fromId && record.status == "pending") {
                        record.status = "allowed"
                        record.updatedAt = now
                        record.allowUntil = now + REQUEST_ALLOW_MS
                        record.token = token
                    }
                }
                requests[rid] = RequestRecord(
                    id = rid, fromId = fromId, fromName = fromName, kind = kind,
                    files = files, bytes = bytes, firstFile = firstFile, photos = photos, folders = folders,
                    status = "allowed",
                    createdAt = now, updatedAt = now, expiresAt = now + REQUEST_ALLOW_MS,
                    allowUntil = now + REQUEST_ALLOW_MS, token = token,
                )
            }
            mainHandler.post {
                val removed = pendingRequests.filter { it.fromId == fromId }
                if (removed.isNotEmpty()) {
                    pendingRequests.removeAll { it.fromId == fromId }
                    removed.forEach { onRequestResolved?.invoke(it.id) }
                }
            }
            respond(
                output,
                200,
                JSONObject().put("ok", true).put("id", rid).put("status", "allowed").put("token", token).toString(),
            )
            return
        }

        var created: IncomingRequest? = null
        val reply: Pair<String, String> = synchronized(requestLock) {
            pruneRequestsLocked(now)
            val recent = recordRequestAttemptLocked(fromId, now)
            val existing = requests.values.firstOrNull {
                it.fromId == fromId && it.status == "pending" && now <= it.expiresAt
            }
            if (existing != null) {
                existing.fromName = fromName
                existing.kind = kind
                existing.files = files
                existing.bytes = bytes
                existing.firstFile = firstFile
                existing.photos = photos
                existing.folders = folders
                existing.updatedAt = now
                existing.expiresAt = now + REQUEST_TIMEOUT_MS
                created = IncomingRequest(
                    existing.id, fromId, fromName, files, bytes, firstFile, existing.createdAt, kind, recent,
                    photos, folders,
                )
                Pair(existing.id, "pending")
            } else {
                val rid = "req-" + UUID.randomUUID().toString().take(16)
                requests[rid] = RequestRecord(
                    id = rid, fromId = fromId, fromName = fromName, kind = kind,
                    files = files, bytes = bytes, firstFile = firstFile, photos = photos, folders = folders,
                    status = "pending",
                    createdAt = now, updatedAt = now, expiresAt = now + REQUEST_TIMEOUT_MS,
                    allowUntil = 0L, token = null,
                )
                created = IncomingRequest(rid, fromId, fromName, files, bytes, firstFile, now, kind, recent, photos, folders)
                Pair(rid, "pending")
            }
        }
        val incoming = created
        if (incoming != null) {
            mainHandler.post {
                pendingRequests.removeAll { it.fromId == incoming.fromId }
                pendingRequests.add(incoming)
                onRequest?.invoke(incoming)
            }
        }
        respond(
            output,
            200,
            JSONObject().put("ok", true).put("id", reply.first).put("status", reply.second).toString(),
        )
    }

    private fun handleRequestGet(headers: Map<String, String>, query: String, output: OutputStream) {
        if (!sameToken(headers["x-neardrop-token"].orEmpty(), sessionToken)) {
            respond(output, 401, """{"error":"session_expired"}""")
            return
        }
        val id = queryParam(query, "id")
        if (id.isBlank()) {
            respond(output, 400, """{"error":"bad_request"}""")
            return
        }
        val device = headers["x-neardrop-device"].orEmpty().ifBlank { queryParam(query, "device") }
        val now = System.currentTimeMillis()
        var status: String? = null
        var token: String? = null
        synchronized(requestLock) {
            pruneRequestsLocked(now)
            val record = requests[id]
            if (record != null && (device.isBlank() || record.fromId == device)) {
                status = record.status
                token = if (record.status == "allowed") record.token else null
            }
        }
        val state = status
        if (state == null) {
            respond(output, 404, """{"error":"not_found"}""")
            return
        }
        val body = JSONObject().put("ok", true).put("id", id).put("status", state)
        if (state == "blocked") body.put("error", "blocked")
        if (state == "allowed") body.put("token", token.orEmpty())
        respond(output, 200, body.toString())
    }

    private fun queryParam(query: String, key: String): String {
        if (query.isBlank()) return ""
        for (part in query.split('&')) {
            val name = part.substringBefore('=')
            if (name == key) return Uri.decode(part.substringAfter('=', ""))
        }
        return ""
    }

    private fun startTransferState(
        file: String,
        from: String,
        index: Int,
        total: Int,
        size: Long,
        batchBefore: Long,
        batchTotalBytes: Long,
        batchId: String,
        method: String,
    ) {
        val snapshot: TransferProgress
        val now = System.currentTimeMillis()
        synchronized(progressLock) {
            trFile = file
            trFrom = from
            trIndex = index
            trTotal = total
            trSize = size
            trBatchBefore = batchBefore
            trBatchTotal = batchTotalBytes
            trLastTime = now
            trLastBytes = 0L
            trSpeed = 0.0
            trLastEmit = 0L
            val totalKnown = if (batchTotalBytes > 0) batchTotalBytes else size
            snapshot = TransferProgress(
                active = true,
                file = file,
                from = from,
                index = index,
                total = total,
                received = batchBefore,
                size = if (totalKnown > 0) totalKnown else 0L,
                percent = if (totalKnown > 0) {
                    ((batchBefore.toDouble() * 100.0 / totalKnown).coerceIn(0.0, 100.0)).toFloat()
                } else 0f,
                speed = 0L,
                etaSec = -1L,
            )
        }
        mainHandler.post {
            cancelArrivalFlush(batchId)
            mainHandler.removeCallbacks(endHeldBatch)
        }
        synchronized(summaryLock) {
            val freshBatch = batchId.isNotBlank() && batchId != sumBatchId
            val freshSingle = batchId.isBlank() && (sumFiles > 0 || now - sumLastAt > 20_000L)
            if (sumStart == 0L || now - sumLastAt > 20_000L || freshBatch || freshSingle) {
                sumStart = now
                sumBytes = batchBefore.coerceAtLeast(0L)
                sumFiles = 0
                sumBatchId = batchId
                sumMethod = method.ifBlank { "Wi-Fi" }
            }
            sumLastAt = now
        }
        mainHandler.post { transfer = snapshot }
        onTransferUpdate?.invoke(snapshot)
    }

    /** Adds the bytes of a saved file to the current transfer session and returns its totals. */
    private fun recordTransferDone(bytes: Long, files: Int, batchId: String): TransferSummary {
        synchronized(summaryLock) {
            val now = System.currentTimeMillis()
            if (sumStart == 0L) sumStart = now
            sumBytes += bytes.coerceAtLeast(0L)
            sumFiles += files.coerceAtLeast(1)
            sumLastAt = now
            if (batchId.isNotBlank()) sumBatchId = batchId
            val duration = (now - sumStart).coerceAtLeast(1L)
            val average = if (sumBytes > 0L) sumBytes * 1000L / duration else 0L
            return TransferSummary(
                files = sumFiles,
                bytes = sumBytes,
                durationMs = duration,
                averageSpeed = average,
                method = sumMethod.ifBlank { "Wi-Fi" },
            )
        }
    }

    /** Labels the link as Wi-Fi Direct when the upload landed on a p2p interface. */
    private fun transferMethodFor(localHost: String?): String {
        if (localHost.isNullOrBlank()) return "Wi-Fi"
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "Wi-Fi"
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp) continue
                val addresses = networkInterface.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress }
                if (localHost in addresses && networkInterface.name.startsWith("p2p", ignoreCase = true)) {
                    return "Wi-Fi Direct"
                }
            }
            "Wi-Fi"
        }.getOrDefault("Wi-Fi")
    }

    private fun updateTransferState(fileReceived: Long) {
        val now = System.currentTimeMillis()
        var snapshot: TransferProgress? = null
        synchronized(progressLock) {
            val dt = now - trLastTime
            if (dt >= 80) {
                val db = fileReceived - trLastBytes
                if (db > 0) {
                    val instant = db * 1000.0 / dt
                    trSpeed = if (trSpeed <= 0.0) instant else trSpeed * 0.65 + instant * 0.35
                }
                trLastTime = now
                trLastBytes = fileReceived
            }
            if (now - trLastEmit >= 80 || fileReceived <= 0L) {
                trLastEmit = now
                val overall = trBatchBefore + fileReceived
                val totalKnown = if (trBatchTotal > 0) trBatchTotal else trSize
                val percent = if (totalKnown > 0) {
                    ((overall.toDouble() * 100.0 / totalKnown).coerceIn(0.0, 100.0)).toFloat()
                } else 0f
                val remaining = if (totalKnown > 0) (totalKnown - overall).coerceAtLeast(0L) else 0L
                val eta = if (trSpeed > 1.0 && remaining > 0L) {
                    (remaining / trSpeed).toLong().coerceIn(0L, 86_400L)
                } else {
                    -1L
                }
                snapshot = TransferProgress(
                    active = true,
                    file = trFile,
                    from = trFrom,
                    index = trIndex,
                    total = trTotal,
                    received = overall,
                    size = if (totalKnown > 0) totalKnown else 0L,
                    percent = percent,
                    speed = trSpeed.toLong(),
                    etaSec = eta,
                )
            }
        }
        val value = snapshot ?: return
        mainHandler.post { transfer = value }
        onTransferUpdate?.invoke(value)
    }

    // Batches of several files are held until the last file lands (or 6 s of quiet)
    // and then reported once for the whole total. Main thread only.
    private val batchFilesLock = Any()
    private val batchFilesDone = HashMap<String, MutableSet<Int>>()
    private val endHeldBatch = Runnable { finishTransferState() }

    /** Records a finished upload in its batch; true when more files of the batch are still expected. */
    private fun noteBatchFileDone(batchId: String, batchIndex: Int, batchTotal: Int): Boolean {
        if (batchId.isBlank() || batchTotal <= 1) return false
        synchronized(batchFilesLock) {
            val done = batchFilesDone.getOrPut(batchId) { HashSet() }
            done.add(batchIndex)
            if (done.size >= batchTotal) {
                batchFilesDone.remove(batchId)
                return false
            }
            return true
        }
    }

    private fun finishTransferState(keepForBatch: Boolean = false) {
        synchronized(progressLock) {
            trLastTime = 0L
            trLastBytes = 0L
            trSpeed = 0.0
            trLastEmit = 0L
        }
        if (keepForBatch) {
            // Another file of the same batch is coming: keep the island on screen
            // instead of removing it and showing it again between files.
            mainHandler.removeCallbacks(endHeldBatch)
            mainHandler.postDelayed(endHeldBatch, BATCH_HOLD_MS)
            return
        }
        mainHandler.removeCallbacks(endHeldBatch)
        val finished = TransferProgress()
        mainHandler.post { transfer = finished }
        // Pass the final inactive snapshot: the HTTP thread must not read a stale active one.
        onTransferFinished?.invoke(finished)
    }

    // Batches of several files are held until the last file lands (or 1.8 s of quiet)
    // and then reported once for the whole total. Main thread only.
    private var pendingArrivalBatchId = ""
    private var pendingArrivalTotal = 1
    private val pendingArrivalIndexes = HashSet<Int>()
    private val pendingArrivalItems = ArrayList<ReceivedItem>()
    private var pendingArrivalSummary: TransferSummary? = null
    private val flushArrivalBatch = Runnable { flushPendingArrival() }

    private fun queueArrival(
        items: List<ReceivedItem>,
        summary: TransferSummary,
        batchId: String,
        batchIndex: Int,
        batchTotal: Int,
    ) {
        val batched = batchId.isNotBlank() && batchTotal > 1
        if (!batched) {
            flushPendingArrival()
            if (items.isNotEmpty()) onArrival?.invoke(items, summary)
            return
        }
        if (pendingArrivalBatchId != batchId) {
            flushPendingArrival()
            pendingArrivalBatchId = batchId
            pendingArrivalTotal = batchTotal
        }
        pendingArrivalTotal = maxOf(pendingArrivalTotal, batchTotal)
        if (pendingArrivalIndexes.add(batchIndex)) pendingArrivalItems.addAll(items)
        pendingArrivalSummary = summary
        mainHandler.removeCallbacks(flushArrivalBatch)
        if (pendingArrivalIndexes.size >= pendingArrivalTotal) {
            flushPendingArrival()
        } else {
            mainHandler.postDelayed(flushArrivalBatch, 1800L)
        }
    }

    private fun cancelArrivalFlush(batchId: String) {
        if (batchId.isNotBlank() && pendingArrivalBatchId == batchId) {
            mainHandler.removeCallbacks(flushArrivalBatch)
        }
    }

    private fun flushPendingArrival() {
        mainHandler.removeCallbacks(flushArrivalBatch)
        val summary = pendingArrivalSummary
        val items = pendingArrivalItems.toList()
        pendingArrivalBatchId = ""
        pendingArrivalTotal = 1
        pendingArrivalIndexes.clear()
        pendingArrivalItems.clear()
        pendingArrivalSummary = null
        if (summary != null && items.isNotEmpty()) onArrival?.invoke(items, summary)
    }

    private fun loadPreview(context: Context, item: ReceivedItem) {
        scope.launch {
            val bitmap = if (item.mime.startsWith("image/")) {
                ImageLoader.loadPreview(context, item.uri, 900)
            } else {
                null
            }
            mainHandler.post {
                val index = received.indexOfFirst { it.id == item.id }
                if (index >= 0) received[index] = received[index].copy(preview = bitmap)
            }
        }
    }

    private class Destination(
        val uri: Uri,
        val stream: OutputStream,
        val name: String,
        val fromMediaStore: Boolean,
    )

    private fun openDestination(context: Context, name: String, mime: String): Destination? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection: Uri
            val relativePath: String
            when {
                mime.startsWith("image/") -> {
                    collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    relativePath = Environment.DIRECTORY_PICTURES + "/NearDrop"
                }
                mime.startsWith("video/") -> {
                    collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    relativePath = Environment.DIRECTORY_MOVIES + "/NearDrop"
                }
                else -> {
                    collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                    relativePath = Environment.DIRECTORY_DOWNLOADS + "/NearDrop"
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
            val stream = runCatching { resolver.openOutputStream(uri) }.getOrNull()
            if (stream == null) {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
            // MediaStore may change the display name when a file already exists.
            val savedName = runCatching {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
                    }
            }.getOrNull() ?: name
            return Destination(uri, stream, savedName, fromMediaStore = true)
        }
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val downloadBase = legacyPublicDownloads(context) ?: baseDir
        val dir = File(downloadBase, "NearDrop").apply { mkdirs() }
        val file = uniqueFile(dir, name)
        val stream = runCatching { FileOutputStream(file) }.getOrNull() ?: return null
        return Destination(Uri.fromFile(file), stream, file.name, fromMediaStore = false)
    }

    /** Android 9 and older: save in the public Downloads folder so any file manager can open the file. */
    private fun legacyPublicDownloads(context: Context): File? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return null
        return try {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (dir != null && (dir.exists() || dir.mkdirs()) && dir.canWrite()) dir else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun partNameFor(fromId: String, from: String, displayName: String, totalSize: Long): String {
        val senderKey = fromId.ifBlank { from.ifBlank { "unknown" } }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$senderKey|$displayName|$totalSize".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return "$digest.part"
    }

    /** Tells the sender how many bytes of this file are already stored in its .part file. */
    private fun handleResumeGet(context: Context, headers: Map<String, String>, output: OutputStream) {
        val fromId = headers["x-neardrop-device"].orEmpty()
        val from = decodeHeader(headers["x-neardrop-from"] ?: "").trim()
        val store = DeviceStore(context)
        if (fromId.isNotBlank() && store.isBlocked(fromId)) {
            respond(output, 200, """{"offset":0}""")
            return
        }
        val displayName = sanitizeName(decodeHeader(headers["x-neardrop-name"] ?: ""))
        val totalSize = headers["x-neardrop-file-size"]?.trim()?.toLongOrNull() ?: -1L
        if (displayName.isBlank() || totalSize <= 0L) {
            respond(output, 200, """{"offset":0}""")
            return
        }
        val temp = File(File(context.filesDir, "incoming"), partNameFor(fromId, from, displayName, totalSize))
        val have = if (temp.exists()) temp.length() else 0L
        val offset = if (have in 0L until totalSize) have else 0L
        respond(output, 200, JSONObject().put("offset", offset).toString())
    }

    private fun sweepStaleParts(context: Context) {
        runCatching {
            val dir = File(context.filesDir, "incoming")
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(".part") && file.lastModified() < cutoff) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private fun freeBytes(context: Context): Long = runCatching {
        val dir = File(context.filesDir, "incoming").apply { mkdirs() }
        StatFs(dir.absolutePath).availableBytes
    }.getOrDefault(-1L)

    private fun sameToken(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    private fun readHeaders(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        var matched = 0
        val end = byteArrayOf(13, 10, 13, 10)
        while (out.size() < 32768) {
            val b = input.read()
            if (b < 0) return null
            out.write(b)
            if (b.toByte() == end[matched]) {
                matched++
                if (matched == 4) return String(out.toByteArray(), Charsets.ISO_8859_1).dropLast(4)
            } else {
                matched = if (b.toByte() == end[0]) 1 else 0
            }
        }
        return null
    }

    private fun copyFixed(
        input: InputStream,
        out: OutputStream,
        length: Long,
        onProgress: ((Long) -> Unit)? = null,
    ): Long {
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        var total = 0L
        while (remaining > 0L) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) break
            out.write(buffer, 0, read)
            remaining -= read
            total += read
            onProgress?.invoke(total)
        }
        if (total != length) throw IOException("truncated upload")
        out.flush()
        return total
    }

    private fun copyChunked(
        input: InputStream,
        out: OutputStream,
        onProgress: ((Long) -> Unit)? = null,
    ): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val line = readLineStrict(input) ?: throw IOException("truncated chunk header")
            val size = line.substringBefore(';').trim().toIntOrNull(16) ?: throw IOException("bad chunk size")
            if (size == 0) {
                while (true) {
                    val trailer = readLineStrict(input) ?: throw IOException("truncated trailer")
                    if (trailer.isEmpty()) break
                }
                break
            }
            if (size < 0) throw IOException("bad chunk size")
            var remaining = size
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read < 0) throw IOException("truncated chunk")
                out.write(buffer, 0, read)
                remaining -= read
                total += read
                onProgress?.invoke(total)
            }
            val terminator = readLineStrict(input) ?: throw IOException("truncated chunk")
            if (terminator.isNotEmpty()) throw IOException("bad chunk terminator")
        }
        out.flush()
        return total
    }

    /** Reads one CRLF line; returns null at EOF so a cut connection is never taken for the end of a stream. */
    private fun readLineStrict(input: InputStream): String? {
        val builder = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) return null
            if (b == '\n'.code) return builder.toString().trimEnd('\r')
            builder.append(b.toChar())
            if (builder.length > 4096) throw IOException("chunk line too long")
        }
    }

    private fun respond(out: OutputStream, status: Int, body: String) {
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            409 -> "Conflict"
            411 -> "Length Required"
            else -> "Internal Server Error"
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status $reason\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        runCatching {
            out.write(head.toByteArray(Charsets.US_ASCII))
            out.write(bytes)
            out.flush()
        }
    }

    private fun markDestinationComplete(context: Context, destination: Destination) {
        if (destination.fromMediaStore) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            runCatching { context.contentResolver.update(destination.uri, values, null, null) }
        }
    }

    private fun cleanZipSegment(part: String): String? {
        val filtered = part.filter { code ->
            code.code >= 32 && code != ':' && code != '*' && code != '?' && code != '"' &&
                code != '<' && code != '>' && code != '|'
        }.trim().take(120)
        if (filtered.isBlank() || filtered == "." || filtered == "..") return null
        return filtered
    }

    private fun sanitizeZipPath(raw: String): String? {
        val parts = raw.replace('\\', '/').split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.size > 12) return null
        if (parts.any { it == ".." || it.contains(':') }) return null
        val clean = parts.map { cleanZipSegment(it) ?: return null }
        return clean.joinToString("/")
    }

    private fun guessMime(name: String): String =
        runCatching { URLConnection.guessContentTypeFromName(name) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "application/octet-stream"

    private fun openArchiveEntry(
        context: Context,
        folderName: String,
        subDir: String,
        fileName: String,
        mime: String,
    ): Destination? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relative = buildString {
                append(Environment.DIRECTORY_DOWNLOADS).append("/NearDrop/").append(folderName)
                if (subDir.isNotBlank()) append('/').append(subDir)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null
            val stream = runCatching { resolver.openOutputStream(uri) }.getOrNull()
            if (stream == null) {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
            val savedName = runCatching {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
                    }
            }.getOrNull() ?: fileName
            return Destination(uri, stream, savedName, fromMediaStore = true)
        }
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val downloadBase = legacyPublicDownloads(context) ?: baseDir
        val dir = File(downloadBase, "NearDrop/$folderName" + if (subDir.isBlank()) "" else "/$subDir")
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = uniqueFile(dir, fileName)
        val stream = runCatching { FileOutputStream(file) }.getOrNull() ?: return null
        return Destination(Uri.fromFile(file), stream, file.name, fromMediaStore = false)
    }

    /** Safely extracts a folder archive into Downloads/NearDrop/<folder>/. Returns saved items. Throws when the archive is cut or too large. */
    private fun saveFolderArchive(
        context: Context,
        zipFile: File,
        archiveName: String,
        from: String,
    ): List<ReceivedItem> {
        val stem = archiveName.substringBeforeLast('.', archiveName)
        val folderName = sanitizeName(stem.ifBlank { "Folder" })
        val saved = mutableListOf<ReceivedItem>()
        var entries = 0
        var totalBytes = 0L
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    entries++
                    if (entries > 2000) throw IOException("too many entries")
                    val rel = sanitizeZipPath(entry.name) ?: continue
                    val fileName = rel.substringAfterLast('/')
                    val subDir = rel.substringBeforeLast('/', "")
                    val mime = guessMime(fileName)
                    val destination = openArchiveEntry(context, folderName, subDir, fileName, mime)
                        ?: throw IOException("storage")
                    var written = 0L
                    try {
                        destination.stream.use { out ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = zip.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                written += read
                                totalBytes += read
                                if (totalBytes > 8L * 1024 * 1024 * 1024) throw IOException("archive too large")
                            }
                            out.flush()
                        }
                        markDestinationComplete(context, destination)
                    } catch (t: Throwable) {
                        runCatching { destination.stream.close() }
                        runCatching {
                            if (destination.fromMediaStore) {
                                context.contentResolver.delete(destination.uri, null, null)
                            } else {
                                File(destination.uri.path ?: "").delete()
                            }
                        }
                        throw IOException("archive entry failed", t)
                    }
                    saved.add(
                        ReceivedItem(
                            id = UUID.randomUUID().toString(),
                            name = "$folderName/$rel",
                            size = written,
                            mime = mime,
                            uri = destination.uri,
                            from = from.trim().take(32),
                            savedToGallery = destination.fromMediaStore,
                            at = System.currentTimeMillis(),
                        ),
                    )
                }
            }
        } catch (t: Throwable) {
            // Never keep a half-extracted folder: delete everything saved so far.
            saved.forEach { item ->
                runCatching {
                    if (item.savedToGallery) {
                        context.contentResolver.delete(item.uri, null, null)
                    } else {
                        File(item.uri.path ?: "").delete()
                    }
                }
            }
            throw IOException("archive extraction failed", t)
        }
        return saved
    }

    private fun sanitizeName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base.filter { code ->
            code.code >= 32 && code != ':' && code != '*' && code != '?' && code != '"' &&
                code != '<' && code != '>' && code != '|'
        }.trim().take(120)
        return cleaned.ifBlank { "file" }
    }

    private fun decodeHeader(value: String): String = try {
        val bytes = android.util.Base64.decode(value, android.util.Base64.DEFAULT)
        String(bytes, Charsets.UTF_8)
    } catch (_: Throwable) {
        value
    }

    private fun localIpv4Addresses(): Set<String> {
        val result = mutableSetOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return result
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp) continue
                for (address in networkInterface.inetAddresses) {
                    if (address is Inet4Address) address.hostAddress?.let { result.add(it) }
                }
            }
        } catch (_: Throwable) {
        }
        return result
    }

    /** Wi-Fi address of this phone, used by the sending phone after the NFC tap. */
    fun localIpv4(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp || networkInterface.isLoopback) continue
                val name = networkInterface.name.lowercase()
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") ||
                    name.startsWith("dummy")
                ) {
                    continue
                }
                val score = when {
                    name.startsWith("wlan") || name.startsWith("swlan") ||
                        name.startsWith("ap") || name.startsWith("eth") -> 0
                    name.startsWith("p2p") -> 3
                    else -> 1
                }
                for (address: InetAddress in networkInterface.inetAddresses) {
                    if (address is Inet4Address && !address.isLoopbackAddress && address.isSiteLocalAddress) {
                        val host = address.hostAddress ?: continue
                        candidates.add(score to host)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return candidates.minByOrNull { it.first }?.second
    }
}
