package dev.neroxx08.neardrop.net

import android.util.Base64
import dev.neroxx08.neardrop.data.Device
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URL

data class DiscoveredPc(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val kind: String = "pc",
    val token: String? = null,
) {
    val isAndroid: Boolean get() = kind == "android"

    /** Android receivers hand out a session token with their discovery reply. */
    fun toAndroidDevice(): Device? {
        val session = token?.takeIf { it.isNotBlank() } ?: return null
        return Device(
            id = id.ifBlank { "android:$host:$port" },
            name = name,
            kind = "android",
            host = host,
            port = port,
            sessionToken = session,
        )
    }

    /** Any discovered device, ready to ask for access or to send to. */
    fun toDevice(): Device = Device(
        id = id.ifBlank { "$kind:$host:$port" },
        name = name,
        kind = kind.ifBlank { "pc" },
        host = host,
        port = port,
        sessionToken = if (isAndroid) token?.takeIf { it.isNotBlank() } else null,
    )
}

/** Reply to POST /v1/request or GET /v1/request. */
data class RequestReply(
    val id: String,
    val status: String,
    val token: String? = null,
)

open class NearDropException(message: String) : IOException(message)

class NearDropAuthException(message: String) : NearDropException(message)

class NearDropBlockedException(message: String) : NearDropException(message)

/** The receiver explicitly refused the transfer. */
class NearDropDeclinedException(message: String = "The receiver denied the transfer.") : NearDropException(message)

/** The user paused or cancelled a transfer. */
class NearDropCancelledException : NearDropException("Transfer cancelled.")

/** The receiver's partial file does not match our resume offset. */
class NearDropOffsetMismatchException(val serverOffset: Long) : NearDropException("Resume offset mismatch.")

/** Optional receiver capabilities advertised by GET /v1/info. */
data class ReceiverInfo(
    val resume: Boolean = false,
    val freeBytes: Long = -1L,
)

/**
 * Talks to the NearDrop service on the PC (see NearDrop/pc):
 * UDP broadcast discovery, HTTP pairing and HTTP file transfer.
 */
object NearDropClient {
    const val DEFAULT_PORT = 8787
    private const val DISCOVER_MSG = "NEARDROP_DISCOVER_V1"
    private const val HELLO_PREFIX = "NEARDROP_HELLO_V1 "

    fun discover(timeoutMs: Long = 4000): List<DiscoveredPc> {
        val found = LinkedHashMap<String, DiscoveredPc>()
        val socket = try {
            DatagramSocket()
        } catch (t: Throwable) {
            return emptyList()
        }
        socket.broadcast = true
        socket.soTimeout = 250
        val message = DISCOVER_MSG.toByteArray(Charsets.UTF_8)
        val localAddresses = localIpv4Addresses()
        val targets = broadcastAddresses() + listOfNotNull(runCatching { InetAddress.getByName("255.255.255.255") }.getOrNull())
        val deadline = System.currentTimeMillis() + timeoutMs
        var nextSend = 0L
        try {
            while (System.currentTimeMillis() < deadline) {
                val now = System.currentTimeMillis()
                if (now >= nextSend) {
                    for (address in targets) {
                        try {
                            socket.send(DatagramPacket(message, message.size, address, DEFAULT_PORT))
                        } catch (_: Throwable) {
                        }
                    }
                    nextSend = now + 700
                }
                val buffer = ByteArray(2048)
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    if (text.startsWith(HELLO_PREFIX)) {
                        val json = JSONObject(text.removePrefix(HELLO_PREFIX))
                        val id = json.optString("id")
                        val name = json.optString("name")
                        val host = packet.address.hostAddress
                        // Ignore replies from this phone itself (it answers its own broadcast).
                        if (host != null && host in localAddresses) continue
                        if (id.isNotBlank() && name.isNotBlank() && !host.isNullOrBlank()) {
                            found[id] = DiscoveredPc(
                                id = id,
                                name = name,
                                host = host,
                                port = json.optInt("port", DEFAULT_PORT),
                                kind = json.optString("kind").ifBlank { "pc" },
                                token = json.optString("token").takeIf { it.isNotBlank() },
                            )
                        }
                    }
                } catch (_: SocketTimeoutException) {
                    // Keep listening until the deadline.
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        } finally {
            socket.close()
        }
        return found.values.toList()
    }

    /**
     * Asks a PC or Android phone for permission to send a batch. The receiver
     * shows Allow once / Always trust / Block. Trusted devices answer allowed
     * with a peer token; blocked devices answer blocked.
     */
    fun postRequest(
        host: String,
        port: Int,
        discoveryToken: String?,
        phoneId: String,
        phoneName: String,
        fileCount: Int,
        totalBytes: Long,
        firstFile: String,
        names: List<String>,
        photos: Int = 0,
        folders: Int = 0,
    ): RequestReply {
        val body = JSONObject()
            .put("device_id", phoneId)
            .put("device_name", phoneName)
            .put("kind", "android")
            .put("files", fileCount)
            .put("bytes", totalBytes.coerceAtLeast(0L))
            .put("first_file", firstFile)
            .put("names", JSONArray(names.take(8)))
            .put("photos", photos.coerceAtLeast(0))
            .put("folders", folders.coerceAtLeast(0))
            .toString()
            .toByteArray(Charsets.UTF_8)
        val connection = try {
            (URL("http://$host:$port/v1/request").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-NearDrop-Device", phoneId)
                setRequestProperty("X-NearDrop-Kind", "android")
                if (!discoveryToken.isNullOrBlank()) {
                    setRequestProperty("X-NearDrop-Token", discoveryToken)
                }
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check that both devices use the same Wi-Fi.")
        }
        try {
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val text = try {
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (status == 404) {
                throw NearDropException("This device needs the new NearDrop update for requests.")
            }
            if (status == 401) throw NearDropException("The other phone restarted. Try again.")
            if (status != 200) throw NearDropException("Could not ask this device ($status).")
            val json = JSONObject(text)
            val state = json.optString("status")
            val error = json.optString("error")
            val id = json.optString("id")
            val token = json.optString("token").takeIf { it.isNotBlank() }
            if (state == "blocked" || error == "blocked") {
                return RequestReply("", "blocked")
            }
            if (state == "denied") return RequestReply(id, "denied")
            if (state == "allowed") {
                if (id.isBlank() && token == null) throw NearDropException("The device did not answer the request.")
                return RequestReply(id, "allowed", token)
            }
            if (state == "pending" || (state.isBlank() && id.isNotBlank() && truthy(json.opt("ok")))) {
                if (id.isBlank()) throw NearDropException("The device did not answer the request.")
                return RequestReply(id, "pending", token)
            }
            throw NearDropException("The device refused the request.")
        } catch (e: NearDropException) {
            throw e
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check that both devices use the same Wi-Fi.")
        } catch (_: Throwable) {
            throw NearDropException("The device did not answer the request.")
        } finally {
            connection.disconnect()
        }
    }

    private fun truthy(value: Any?): Boolean = when (value) {
        null, false -> false
        is Boolean -> value
        is Number -> value.toInt() != 0
        else -> value.toString().lowercase() in setOf("true", "1", "yes", "ok")
    }

    /** Polls a pending request: allowed (+ token), denied, blocked, expired, or null on timeout. */
    fun waitForRequest(
        host: String,
        port: Int,
        requestId: String,
        phoneId: String,
        discoveryToken: String? = null,
        timeoutMs: Long = 65000,
        isCancelled: () -> Boolean = { false },
    ): RequestReply? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (isCancelled()) throw NearDropCancelledException()
            val connection = try {
                (
                    URL(
                        "http://$host:$port/v1/request?id=${android.net.Uri.encode(requestId)}&device=${android.net.Uri.encode(phoneId)}",
                    ).openConnection() as HttpURLConnection
                    ).apply {
                    requestMethod = "GET"
                    connectTimeout = 3000
                    readTimeout = 5000
                    setRequestProperty("X-NearDrop-Device", phoneId)
                    if (!discoveryToken.isNullOrBlank()) {
                        setRequestProperty("X-NearDrop-Token", discoveryToken)
                    }
                }
            } catch (_: IOException) {
                null
            }
            if (connection != null) {
                try {
                    val status = connection.responseCode
                    if (status == 401) {
                        // The receiver restarted (new session token): no point waiting for the timeout.
                        throw NearDropException("The other phone restarted. Try again.")
                    }
                    if (status == 200) {
                        val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val json = JSONObject(text)
                        val state = json.optString("status")
                        val token = json.optString("token").takeIf { it.isNotBlank() }
                        if (state == "allowed" || state == "denied" || state == "expired" || state == "blocked") {
                            return RequestReply(json.optString("id").ifBlank { requestId }, state, token)
                        }
                        if (state.isBlank() && json.optString("error") == "blocked") {
                            return RequestReply(requestId, "blocked")
                        }
                    }
                } catch (e: NearDropException) {
                    connection.disconnect()
                    throw e
                } catch (_: Throwable) {
                } finally {
                    connection.disconnect()
                }
            }
            try {
                Thread.sleep(450)
            } catch (_: InterruptedException) {
                return null
            }
            if (isCancelled()) throw NearDropCancelledException()
        }
        return null
    }

    fun info(address: String, defaultPort: Int = DEFAULT_PORT): DiscoveredPc {
        val trimmed = address.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
        val host: String
        val port: Int
        if (trimmed.count { it == ':' } == 1) {
            host = trimmed.substringBefore(':')
            port = trimmed.substringAfter(':').toIntOrNull()?.takeIf { it in 1..65535 } ?: defaultPort
        } else {
            host = trimmed
            port = defaultPort
        }
        val text = try {
            val connection = (URL("http://$host:$port/v1/info").openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 4000
                requestMethod = "GET"
            }
            try {
                val status = connection.responseCode
                if (status != 200) throw NearDropException("No NearDrop PC at this address.")
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this address.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this address. Check the IP and the Wi-Fi.")
        }
        return try {
            val json = JSONObject(text)
            DiscoveredPc(
                id = json.optString("id"),
                name = json.optString("name").ifBlank { "NearDrop PC" },
                host = host,
                port = json.optInt("port", port),
                kind = json.optString("kind").ifBlank { "pc" },
            )
        } catch (_: Throwable) {
            throw NearDropException("This address is not a NearDrop PC.")
        }
    }

    /** Reads GET /v1/info. Returns null when the device cannot be reached or is not NearDrop. */
    fun probe(host: String, port: Int, connectTimeoutMs: Int = 1800, readTimeoutMs: Int = 2200): ReceiverInfo? {
        return try {
            val connection = (URL("http://$host:$port/v1/info").openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
            }
            try {
                if (connection.responseCode != 200) return null
                val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(text)
                ReceiverInfo(
                    resume = json.optBoolean("resume", false),
                    freeBytes = json.optLong("free_bytes", -1L),
                )
            } finally {
                connection.disconnect()
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Reads the optional resume / free space fields from GET /v1/info. Never throws. */
    fun receiverInfo(host: String, port: Int): ReceiverInfo = probe(host, port) ?: ReceiverInfo()

    /**
     * Asks the receiver how many bytes of a fixed-length file it already has.
     * Returns 0 when the receiver has no partial file, the file changed, or
     * the query failed.
     */
    fun resumeOffset(
        host: String,
        port: Int,
        deviceId: String,
        fileName: String,
        fileSize: Long,
    ): Long {
        if (fileSize <= 0L) return 0L
        return try {
            val connection = (URL("http://$host:$port/v1/resume").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2000
                readTimeout = 2500
                setRequestProperty("X-NearDrop-Device", deviceId)
                setRequestProperty("X-NearDrop-Name", encodeHeader(fileName))
                setRequestProperty("X-NearDrop-File-Size", fileSize.toString())
            }
            try {
                if (connection.responseCode != 200) return 0L
                val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(text).optLong("offset", 0L).coerceIn(0L, (fileSize - 1L).coerceAtLeast(0L))
            } finally {
                connection.disconnect()
            }
        } catch (_: Throwable) {
            0L
        }
    }

    fun upload(
        host: String,
        port: Int,
        token: String,
        deviceId: String,
        fromName: String,
        fileName: String,
        mimeType: String,
        size: Long,
        batchId: String? = null,
        batchIndex: Int = 0,
        batchTotal: Int = 0,
        batchBytes: Long = -1L,
        requestId: String? = null,
        archive: Boolean = false,
        offset: Long = 0L,
        isCancelled: () -> Boolean = { false },
        onBytes: ((Long) -> Unit)? = null,
        open: () -> InputStream,
    ): String? {
        if (isCancelled()) throw NearDropCancelledException()
        // Open the local file first so a revoked or missing file is reported as such,
        // not as a Wi-Fi / connection problem.
        val source = try {
            open()
        } catch (_: Throwable) {
            throw NearDropException("Could not read this file.")
        }
        if (isCancelled()) {
            runCatching { source.close() }
            throw NearDropCancelledException()
        }
        val connection = try {
            (URL("http://$host:$port/v1/transfer").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 30000
                doOutput = true
            }
        } catch (_: IOException) {
            runCatching { source.close() }
            throw NearDropException("Can't reach this device. Check the Wi-Fi.")
        }
        try {
            connection.setRequestProperty("Content-Type", "application/octet-stream")
            connection.setRequestProperty("X-NearDrop-Device", deviceId)
            connection.setRequestProperty("X-NearDrop-Kind", "android")
            if (token.isNotBlank()) connection.setRequestProperty("X-NearDrop-Token", token)
            if (!requestId.isNullOrBlank()) connection.setRequestProperty("X-NearDrop-Request", requestId)
            if (archive) connection.setRequestProperty("X-NearDrop-Archive", "folder")
            connection.setRequestProperty("X-NearDrop-Name", encodeHeader(fileName))
            connection.setRequestProperty("X-NearDrop-Mime", mimeType)
            connection.setRequestProperty("X-NearDrop-From", encodeHeader(fromName))
            if (size >= 0L) connection.setRequestProperty("X-NearDrop-File-Size", size.toString())
            if (offset > 0L) connection.setRequestProperty("X-NearDrop-Offset", offset.toString())
            if (batchId != null && batchTotal > 0) {
                connection.setRequestProperty("X-NearDrop-Batch", batchId)
                connection.setRequestProperty("X-NearDrop-Batch-Index", batchIndex.toString())
                connection.setRequestProperty("X-NearDrop-Batch-Total", batchTotal.toString())
                if (batchBytes > 0) connection.setRequestProperty("X-NearDrop-Batch-Bytes", batchBytes.toString())
            }
            if (size >= 0L && offset >= size) {
                throw NearDropException("This file has already been sent.")
            }
            // Stream the body directly: never buffer a whole file in memory.
            val remaining = if (size >= 0L) (size - offset).coerceAtLeast(0L) else -1L
            if (remaining >= 0L) {
                connection.setFixedLengthStreamingMode(remaining)
            } else {
                connection.setChunkedStreamingMode(64 * 1024)
            }
            connection.outputStream.use { out ->
                source.use { input ->
                    // Resume: skip the bytes the receiver already has.
                    var toSkip = offset
                    while (toSkip > 0L) {
                        if (isCancelled()) throw NearDropCancelledException()
                        val skipped = try {
                            input.skip(toSkip)
                        } catch (_: Throwable) {
                            -1L
                        }
                        if (skipped > 0L) {
                            toSkip -= skipped
                        } else if (input.read() >= 0) {
                            toSkip -= 1L
                        } else {
                            break
                        }
                    }
                    if (toSkip > 0L) throw NearDropOffsetMismatchException(-1L)
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    while (true) {
                        if (isCancelled()) throw NearDropCancelledException()
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        sent += read
                        onBytes?.invoke(offset + sent)
                    }
                }
            }
            if (isCancelled()) throw NearDropCancelledException()
            val status = connection.responseCode
            if (status == 200) {
                return try {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    JSONObject(body).optString("server_name").takeIf { it.isNotBlank() }
                } catch (_: Throwable) {
                    null
                }
            }
            val errorBody = try {
                connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            val errorCode = try {
                JSONObject(errorBody).optString("error")
            } catch (_: Throwable) {
                ""
            }
            when {
                status == 409 || errorCode == "offset_mismatch" || errorCode == "bad_offset" -> {
                    val serverOffset = try {
                        JSONObject(errorBody).optLong("offset", 0L)
                    } catch (_: Throwable) {
                        0L
                    }
                    throw NearDropOffsetMismatchException(serverOffset)
                }
                status == 413 -> throw NearDropException("This file is too big for NearDrop.")
                errorCode == "blocked" -> throw NearDropBlockedException("This device blocked your transfer.")
                status == 401 || (status == 403 && errorCode == "approval_required") ->
                    throw NearDropAuthException("Access expired. Ask this device again.")
                status == 403 || errorCode == "denied" -> throw NearDropDeclinedException()
                else -> throw NearDropException("Could not send ($status). Try again.")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("The device did not answer. Check the Wi-Fi and try again.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check that both devices use the same Wi-Fi.")
        } finally {
            runCatching { source.close() }
            connection.disconnect()
        }
    }

    // ------------------------------------------------------------------
    // Shared clipboard
    // ------------------------------------------------------------------
    data class ClipEntry(
        val seq: Int,
        val text: String,
        val from: String,
        val at: Long,
    )

    data class ClipboardSnapshot(
        val seq: Int,
        val text: String,
        val from: String,
        val at: Long,
        val history: List<ClipEntry>,
    )

    /**
     * Tells the PC that this phone is getting ready to send files to it, so the
     * PC widget can show "Ready to receive…". Best-effort heartbeat.
     */
    fun prepare(device: Device, deviceId: String, active: Boolean) {
        val host = device.host
        val token = device.token
        if (host.isNullOrBlank() || token.isNullOrBlank()) return
        val body = JSONObject().put("active", active).toString()
        val connection = try {
            (URL("http://$host:${device.port}/v1/prepare").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 900
                readTimeout = 1400
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-NearDrop-Device", deviceId)
                setRequestProperty("X-NearDrop-Token", token)
            }
        } catch (_: Throwable) {
            return
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            connection.responseCode
        } catch (_: Throwable) {
        } finally {
            connection.disconnect()
        }
    }

    fun fetchClipboard(device: Device, deviceId: String): ClipboardSnapshot {
        val host = device.host
        val token = device.token
        if (host.isNullOrBlank() || token.isNullOrBlank()) {
            throw NearDropException("This device is not trusted yet. Send a file to ask for access.")
        }
        val connection = try {
            (URL("http://$host:${device.port}/v1/clip").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 5000
                setRequestProperty("X-NearDrop-Device", deviceId)
                setRequestProperty("X-NearDrop-Token", token)
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check the Wi-Fi.")
        }
        try {
            val status = connection.responseCode
            val text = try {
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (status == 200) {
                val json = JSONObject(text)
                val history = mutableListOf<ClipEntry>()
                val array = json.optJSONArray("history")
                if (array != null) {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        history.add(
                            ClipEntry(
                                seq = item.optInt("seq"),
                                text = item.optString("text"),
                                from = item.optString("from"),
                                at = (item.optDouble("at", 0.0) * 1000.0).toLong(),
                            ),
                        )
                    }
                }
                return ClipboardSnapshot(
                    seq = json.optInt("seq"),
                    text = json.optString("text"),
                    from = json.optString("from"),
                    at = (json.optDouble("at", 0.0) * 1000.0).toLong(),
                    history = history,
                )
            }
            when (status) {
                401, 403 -> throw NearDropException("Access expired. Send a file to ask this PC again.")
                else -> throw NearDropException("Clipboard unavailable ($status).")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this device.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check the Wi-Fi.")
        } finally {
            connection.disconnect()
        }
    }

    fun sendClipboard(device: Device, deviceId: String, text: String): Int {
        val host = device.host
        val token = device.token
        if (host.isNullOrBlank() || token.isNullOrBlank()) {
            throw NearDropException("This device is not trusted yet. Send a file to ask for access.")
        }
        val body = JSONObject().put("text", text).toString().toByteArray(Charsets.UTF_8)
        val connection = try {
            (URL("http://$host:${device.port}/v1/clip").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-NearDrop-Device", deviceId)
                setRequestProperty("X-NearDrop-Token", token)
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check the Wi-Fi.")
        }
        try {
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val textBody = try {
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (status == 200) {
                return JSONObject(textBody).optInt("seq")
            }
            when (status) {
                401, 403 -> throw NearDropException("Access expired. Send a file to ask this PC again.")
                400 -> throw NearDropException("This text is empty or too long.")
                else -> throw NearDropException("Clipboard failed ($status).")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this device.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this device. Check the Wi-Fi.")
        } finally {
            connection.disconnect()
        }
    }

    private fun encodeHeader(value: String): String =
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun broadcastAddresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return result
            for (networkInterface in interfaces) {
                if (!networkInterface.isUp || networkInterface.isLoopback) continue
                val name = networkInterface.name.lowercase()
                // Only local networks. Skip cellular, VPN and dummy interfaces.
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") ||
                    name.startsWith("ppp") || name.startsWith("dummy")
                ) {
                    continue
                }
                for (address in networkInterface.interfaceAddresses) {
                    address.broadcast?.let { result.add(it) }
                }
            }
        } catch (_: Throwable) {
        }
        return result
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
}
