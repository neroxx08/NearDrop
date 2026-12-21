package dev.neroxx08.neardrop.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import dev.neroxx08.neardrop.net.AndroidReceiver

/**
 * Makes this phone answer NFC taps like a tag while NearDrop is open.
 * Another NearDrop phone reads our name, Wi-Fi address, upload port and
 * session token, then sends its files to [AndroidReceiver] over Wi-Fi.
 */
class NearDropHceService : HostApduService() {
    private var payload: ByteArray = ByteArray(0)

    override fun onCreate() {
        super.onCreate()
        AndroidReceiver.ensureStarted(applicationContext)
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) return NfcPayload.sw(NfcPayload.SW_ERROR)
        val cla = commandApdu[0].toInt() and 0xFF
        val ins = commandApdu[1].toInt() and 0xFF
        // SELECT by AID: 00 A4 04 00 <Lc> <AID...>
        if (cla == 0x00 && ins == 0xA4 && commandApdu.size >= 5) {
            val lc = commandApdu[4].toInt() and 0xFF
            if (lc != NfcPayload.AID.size || commandApdu.size < 5 + lc) {
                return NfcPayload.sw(NfcPayload.SW_NOT_FOUND)
            }
            val aid = commandApdu.copyOfRange(5, 5 + lc)
            return if (aid.contentEquals(NfcPayload.AID)) {
                payload = AndroidReceiver.nfcPayload(applicationContext)
                NfcPayload.sw(NfcPayload.SW_OK)
            } else {
                NfcPayload.sw(NfcPayload.SW_NOT_FOUND)
            }
        }
        // READ BINARY: 00 B0 P1 P2 Le
        if (cla == 0x00 && ins == 0xB0 && commandApdu.size >= 5) {
            if (payload.isEmpty()) payload = AndroidReceiver.nfcPayload(applicationContext)
            val offset = ((commandApdu[2].toInt() and 0xFF) shl 8) or
                (commandApdu[3].toInt() and 0xFF)
            val le = commandApdu[4].toInt() and 0xFF
            val max = if (le == 0) 256 else le
            if (offset >= payload.size) return NfcPayload.sw(NfcPayload.SW_OK)
            val end = minOf(offset + max, payload.size)
            val chunk = payload.copyOfRange(offset, end)
            val out = ByteArray(chunk.size + 2)
            System.arraycopy(chunk, 0, out, 0, chunk.size)
            out[out.size - 2] = 0x90.toByte()
            out[out.size - 1] = 0x00
            return out
        }
        return NfcPayload.sw(NfcPayload.SW_NOT_FOUND)
    }

    override fun onDeactivated(reason: Int) {
        payload = ByteArray(0)
    }
}
