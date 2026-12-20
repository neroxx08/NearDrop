package dev.neroxx08.neardrop.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import dev.neroxx08.neardrop.data.Device
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Another NearDrop Android phone, read from its NFC tag. */
data class NfcPhone(
    val name: String,
    val host: String,
    val port: Int,
    val token: String,
    val id: String = "",
) {
    /** Reuses the normal upload path: the receiver speaks the same /v1/transfer protocol. */
    fun toDevice(): Device = Device(
        id = id.ifBlank { "android:$host:$port" },
        name = name,
        kind = "android",
        host = host,
        port = port,
        sessionToken = token,
    )
}

/**
 * NFC payload shared on tap: JSON with the receiver name, Wi-Fi address,
 * upload port and one-session token. Sent as 2 length bytes + JSON over
 * ISO-DEP APDUs, so both phones only need our app (no NDEF formatting).
 */
object NfcPayload {
    // ASCII "NEARDROP-ANDROID" (16 bytes): the AID our HCE service answers to.
    val AID: ByteArray = "NEARDROP-ANDROID".toByteArray(Charsets.US_ASCII)
    const val AID_HEX = "4E45415244524F502D414E44524F4944"
    const val SW_OK = 0x9000
    const val SW_NOT_FOUND = 0x6A82
    const val SW_ERROR = 0x6F00

    fun encode(phone: NfcPhone): ByteArray {
        val json = JSONObject()
            .put("v", 1)
            .put("name", phone.name)
            .put("host", phone.host)
            .put("port", phone.port)
            .put("token", phone.token)
            .put("id", phone.id)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val out = ByteArray(2 + json.size)
        out[0] = ((json.size shr 8) and 0xFF).toByte()
        out[1] = (json.size and 0xFF).toByte()
        System.arraycopy(json, 0, out, 2, json.size)
        return out
    }

    fun decode(raw: ByteArray): NfcPhone? {
        if (raw.size < 2) return null
        val length = ((raw[0].toInt() and 0xFF) shl 8) or (raw[1].toInt() and 0xFF)
        if (length <= 0 || raw.size < 2 + length) return null
        return try {
            val json = JSONObject(String(raw, 2, length, Charsets.UTF_8))
            val name = json.optString("name").trim().ifBlank { "Android phone" }.take(32)
            val host = json.optString("host").trim()
            val port = json.optInt("port", 0)
            val token = json.optString("token").trim()
            val id = json.optString("id").trim().take(64)
            if (host.isBlank() || port !in 1..65535 || token.isBlank()) null
            else NfcPhone(name, host, port, token, id)
        } catch (_: Throwable) {
            null
        }
    }

    fun sw(code: Int): ByteArray =
        byteArrayOf(((code shr 8) and 0xFF).toByte(), (code and 0xFF).toByte())
}

/**
 * Reads the NearDrop tag of another Android phone while the share screen is
 * open. The phone must have NFC on and NearDrop open in front.
 */
class NfcPhoneReader(
    private val activity: Activity,
    private val onPhone: (NfcPhone) -> Unit,
    private val onFail: () -> Unit,
) {
    private val adapter: NfcAdapter? = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull()
    val available: Boolean get() = adapter != null

    val isEnabled: Boolean
        get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    private val callback = NfcAdapter.ReaderCallback { tag ->
        val phone = readTag(tag)
        activity.runOnUiThread {
            if (phone != null) onPhone(phone) else onFail()
        }
    }

    fun enable() {
        val adapter = adapter ?: return
        runCatching {
            adapter.enableReaderMode(
                activity,
                callback,
                NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
                    NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS,
                null,
            )
        }
    }

    fun disable() {
        runCatching { adapter?.disableReaderMode(activity) }
    }
}

private fun readTag(tag: Tag): NfcPhone? {
    val iso = IsoDep.get(tag) ?: return null
    return try {
        iso.connect()
        iso.timeout = 2000
        // SELECT our AID: 00 A4 04 00 <Lc> <AID>
        val select = ByteArray(5 + NfcPayload.AID.size)
        select[0] = 0x00
        select[1] = 0xA4.toByte()
        select[2] = 0x04
        select[3] = 0x00
        select[4] = NfcPayload.AID.size.toByte()
        System.arraycopy(NfcPayload.AID, 0, select, 5, NfcPayload.AID.size)
        val selected = iso.transceive(select)
        if (selected.size < 2 || apduStatus(selected) != NfcPayload.SW_OK) return null
        // READ BINARY: 00 B0 P1 P2 Le, 128 bytes at a time.
        val buffer = ByteArrayOutputStream()
        var offset = 0
        var total: Int? = null
        while (true) {
            val read = byteArrayOf(
                0x00,
                0xB0.toByte(),
                ((offset shr 8) and 0xFF).toByte(),
                (offset and 0xFF).toByte(),
                0x80.toByte(),
            )
            val response = iso.transceive(read)
            if (response.size < 2 || apduStatus(response) != NfcPayload.SW_OK) break
            val chunk = response.size - 2
            if (chunk <= 0) break
            buffer.write(response, 0, chunk)
            offset += chunk
            if (total == null && buffer.size() >= 2) {
                val head = buffer.toByteArray()
                val length = ((head[0].toInt() and 0xFF) shl 8) or (head[1].toInt() and 0xFF)
                total = 2 + length
            }
            val expected = total
            if (expected != null && buffer.size() >= expected) break
            if (chunk < 0x80 && expected == null) break
            if (offset > 8192) break
        }
        NfcPayload.decode(buffer.toByteArray())
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { iso.close() }
    }
}

private fun apduStatus(response: ByteArray): Int =
    ((response[response.size - 2].toInt() and 0xFF) shl 8) or
        (response[response.size - 1].toInt() and 0xFF)
