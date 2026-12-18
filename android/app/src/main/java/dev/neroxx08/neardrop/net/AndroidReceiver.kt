package dev.neroxx08.neardrop.net

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.nfc.NfcPayload
import dev.neroxx08.neardrop.nfc.NfcPhone
import dev.neroxx08.neardrop.util.ImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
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
import java.util.UUID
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

    /** Called on the main thread after a file is saved (used for notifications). */
    @Volatile
    var onArrival: ((ReceivedItem) -> Unit)? = null

    /** Received files, newest first. Kept for the current app session. */
    val received = mutableStateListOf<ReceivedItem>()

    fun ensureStarted(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (!started.compareAndSet(false, true)) return
        sessionToken = UUID.randomUUID().toString()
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
                val path = requestLine.getOrNull(1)?.substringBefore('?').orEmpty()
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
                if (method == "GET" && path == "/v1/info") {
                    val store = DeviceStore(context)
                    val body = JSONObject()
                        .put("id", store.phoneId)
                        .put("name", store.thisDeviceName)
                        .put("port", port)
                        .put("kind", "android")
                        .toString()
                    respond(output, 200, body)
                    return
                }
                if (method == "POST" && path == "/v1/transfer") {
                    val token = headers["x-neardrop-token"].orEmpty()
                    if (token != sessionToken) {
                        respond(output, 401, """{"error":"pairing"}""")
                        return
                    }
                    val fixedLength = headers["content-length"]?.toLongOrNull()
                    val chunked = headers["transfer-encoding"].orEmpty().contains("chunked", ignoreCase = true)
                    if (!chunked && (fixedLength == null || fixedLength < 0)) {
                        respond(output, 411, """{"error":"length"}""")
                        return
                    }
                    val displayName = sanitizeName(decodeHeader(headers["x-neardrop-name"] ?: "file"))
                    val mime = headers["x-neardrop-mime"]?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                    val from = decodeHeader(headers["x-neardrop-from"] ?: "")
                    val destination = openDestination(context, displayName, mime)
                    if (destination == null) {
                        respond(output, 500, """{"error":"storage"}""")
                        return
                    }
                    val bytesWritten = try {
                        val copied = if (chunked) {
                            copyChunked(input, destination.stream)
                        } else {
                            copyFixed(input, destination.stream, fixedLength ?: 0L)
                        }
                        destination.stream.close()
                        if (destination.fromMediaStore) {
                            val values = ContentValues().apply {
                                put(MediaStore.MediaColumns.IS_PENDING, 0)
                            }
                            runCatching {
                                context.contentResolver.update(destination.uri, values, null, null)
                            }
                        }
                        copied
                    } catch (t: Throwable) {
                        runCatching { destination.stream.close() }
                        if (destination.fromMediaStore) {
                            runCatching { context.contentResolver.delete(destination.uri, null, null) }
                        } else {
                            runCatching { File(destination.uri.path ?: "").delete() }
                        }
                        respond(output, 500, """{"error":"write"}""")
                        return
                    }
                    val store = DeviceStore(context)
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
                        onArrival?.invoke(item)
                    }
                    loadPreview(context, item)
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
        val dir = File(baseDir, "NearDrop").apply { mkdirs() }
        val file = uniqueFile(dir, name)
        val stream = runCatching { FileOutputStream(file) }.getOrNull() ?: return null
        return Destination(Uri.fromFile(file), stream, file.name, fromMediaStore = false)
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

    private fun copyFixed(input: InputStream, out: OutputStream, length: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        var total = 0L
        while (remaining > 0L) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) break
            out.write(buffer, 0, read)
            remaining -= read
            total += read
        }
        out.flush()
        return total
    }

    private fun copyChunked(input: InputStream, out: OutputStream): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val line = readLine(input) ?: break
            val size = line.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (size == 0) {
                while (true) {
                    val trailer = readLine(input) ?: break
                    if (trailer.isEmpty()) break
                }
                break
            }
            var remaining = size
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read < 0) break
                out.write(buffer, 0, read)
                remaining -= read
                total += read
            }
            readLine(input)
        }
        out.flush()
        return total
    }

    private fun readLine(input: InputStream): String? {
        val builder = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) return if (builder.isEmpty()) null else builder.toString()
            if (b == '\n'.code) return builder.toString().trimEnd('\r')
            builder.append(b.toChar())
            if (builder.length > 4096) return builder.toString()
        }
    }

    private fun respond(out: OutputStream, status: Int, body: String) {
        val reason = when (status) {
            200 -> "OK"
            401 -> "Unauthorized"
            404 -> "Not Found"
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
