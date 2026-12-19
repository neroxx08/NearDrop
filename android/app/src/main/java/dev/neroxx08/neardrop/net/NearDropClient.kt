package dev.neroxx08.neardrop.net

import android.util.Base64
import dev.neroxx08.neardrop.data.Device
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
            id = "android:$host:$port",
            name = name,
            host = host,
            port = port,
            token = session,
        )
    }
}

class NearDropException(message: String) : IOException(message)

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
     * Asks an unpaired PC for permission to send a batch. The PC shows Allow /
     * Deny in the DMS widget; paired PCs answer allowed immediately.
     */
    fun requestTransfer(
        host: String,
        port: Int,
        pcId: String,
        phoneId: String,
        phoneName: String,
        fileCount: Int,
        totalBytes: Long,
        firstFile: String,
        names: List<String>,
    ): String {
        val body = JSONObject()
            .put("device_id", phoneId)
            .put("device_name", phoneName)
            .put("kind", "android")
            .put("files", fileCount)
            .put("bytes", totalBytes.coerceAtLeast(0L))
            .put("first_file", firstFile)
            .put("names", org.json.JSONArray(names.take(8)))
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
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check that both devices use the same Wi-Fi.")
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
                throw NearDropException("This PC needs the new NearDrop update for unpaired sending.")
            }
            if (status != 200) throw NearDropException("Could not ask this PC ($status).")
            val json = JSONObject(text)
            val id = json.optString("id")
            if (id.isBlank()) throw NearDropException("The PC did not answer the request.")
            return id
        } catch (e: NearDropException) {
            throw e
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check that both devices use the same Wi-Fi.")
        } finally {
            connection.disconnect()
        }
    }

    /** Polls an unpaired transfer request: allowed, denied, expired or null on timeout. */
    fun waitForRequest(
        host: String,
        port: Int,
        requestId: String,
        phoneId: String,
        timeoutMs: Long = 65000,
    ): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val connection = try {
                (URL("http://$host:$port/v1/request?id=${android.net.Uri.encode(requestId)}").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3000
                    readTimeout = 5000
                    setRequestProperty("X-NearDrop-Device", phoneId)
                }
            } catch (_: IOException) {
                null
            }
            if (connection != null) {
                try {
                    val status = connection.responseCode
                    if (status == 200) {
                        val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val state = JSONObject(text).optString("status")
                        if (state == "allowed" || state == "denied" || state == "expired") return state
                    }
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
            )
        } catch (_: Throwable) {
            throw NearDropException("This address is not a NearDrop PC.")
        }
    }

    fun pair(host: String, port: Int, code: String, deviceName: String, deviceId: String): Device {
        val body = JSONObject()
            .put("code", code.trim())
            .put("device_name", deviceName)
            .put("device_id", deviceId)
            .toString()
        val connection = try {
            (URL("http://$host:$port/v1/pair").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val text = try {
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (status == 200) {
                val json = JSONObject(text)
                val token = json.optString("token")
                val serverId = json.optString("server_id")
                if (token.isBlank() || serverId.isBlank()) throw NearDropException("Pairing failed. Try again.")
                return Device(
                    id = serverId,
                    name = json.optString("server_name").ifBlank { "NearDrop PC" },
                    host = host,
                    port = json.optInt("port", port),
                    token = token,
                )
            }
            when (status) {
                401, 403 -> throw NearDropException("Wrong code. Check the code shown in DMS on your PC.")
                429 -> throw NearDropException("Too many tries. Wait a minute and try again.")
                else -> throw NearDropException("Could not pair with this PC ($status).")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this PC.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
        } finally {
            connection.disconnect()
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
        onBytes: ((Long) -> Unit)? = null,
        open: () -> InputStream,
    ): String? {
        val connection = try {
            (URL("http://$host:$port/v1/transfer").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 30000
                doOutput = true
            }
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
        }
        try {
            connection.setRequestProperty("Content-Type", "application/octet-stream")
            connection.setRequestProperty("X-NearDrop-Device", deviceId)
            connection.setRequestProperty("X-NearDrop-Kind", "android")
            if (token.isNotBlank()) connection.setRequestProperty("X-NearDrop-Token", token)
            if (!requestId.isNullOrBlank()) connection.setRequestProperty("X-NearDrop-Request", requestId)
            connection.setRequestProperty("X-NearDrop-Name", encodeHeader(fileName))
            connection.setRequestProperty("X-NearDrop-Mime", mimeType)
            connection.setRequestProperty("X-NearDrop-From", encodeHeader(fromName))
            if (batchId != null && batchTotal > 0) {
                connection.setRequestProperty("X-NearDrop-Batch", batchId)
                connection.setRequestProperty("X-NearDrop-Batch-Index", batchIndex.toString())
                connection.setRequestProperty("X-NearDrop-Batch-Total", batchTotal.toString())
                if (batchBytes > 0) connection.setRequestProperty("X-NearDrop-Batch-Bytes", batchBytes.toString())
            }
            // Stream the body directly: never buffer a whole file in memory.
            if (size >= 0) connection.setFixedLengthStreamingMode(size) else connection.setChunkedStreamingMode(64 * 1024)
            connection.outputStream.use { out ->
                open().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        sent += read
                        onBytes?.invoke(sent)
                    }
                }
            }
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
            when (status) {
                403 -> throw if (!requestId.isNullOrBlank()) {
                    NearDropException("Transfer declined on the PC.")
                } else {
                    NearDropException("Pairing expired. Open NearDrop on your phone and pair this PC again.")
                }
                401 -> throw NearDropException("Pairing expired. Open NearDrop on your phone and pair this PC again.")
                413 -> throw NearDropException("This file is too big for NearDrop.")
                else -> throw NearDropException("Could not send ($status). Try again.")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("The PC did not answer. Check the Wi-Fi and try again.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check that both devices use the same Wi-Fi.")
        } finally {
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
            throw NearDropException("This device is not paired. Open NearDrop and pair your PC.")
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
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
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
                401, 403 -> throw NearDropException("Pairing expired. Pair this PC again.")
                else -> throw NearDropException("Clipboard unavailable ($status).")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this PC.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
        } finally {
            connection.disconnect()
        }
    }

    fun sendClipboard(device: Device, deviceId: String, text: String): Int {
        val host = device.host
        val token = device.token
        if (host.isNullOrBlank() || token.isNullOrBlank()) {
            throw NearDropException("This device is not paired. Open NearDrop and pair your PC.")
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
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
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
                401, 403 -> throw NearDropException("Pairing expired. Pair this PC again.")
                400 -> throw NearDropException("This text is empty or too long.")
                else -> throw NearDropException("Clipboard failed ($status).")
            }
        } catch (e: NearDropException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw NearDropException("No answer from this PC.")
        } catch (_: IOException) {
            throw NearDropException("Can't reach this PC. Check the Wi-Fi.")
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
