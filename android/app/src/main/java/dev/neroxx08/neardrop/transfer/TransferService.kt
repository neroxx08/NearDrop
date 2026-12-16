package dev.neroxx08.neardrop.transfer

import android.net.Uri
import dev.neroxx08.neardrop.data.Device
import kotlinx.coroutines.delay

data class SendProgress(
    val fileIndex: Int,
    val fileCount: Int,
    val fileName: String,
    val fileSent: Long,
    val fileSize: Long,
    val sent: Long,
    val total: Long,
)

/**
 * Contract for a real transfer path (local network, ...).
 * The UI only knows this interface, so a real transport can replace
 * [SimulatedTransferService] without touching the screens.
 */
interface TransferService {
    suspend fun send(
        files: List<Uri>,
        destination: Device,
        onProgress: (SendProgress) -> Unit = {},
    )
}

/**
 * Demo transport used by the preview screen: waits and reports progress
 * without sending any bytes.
 */
class SimulatedTransferService : TransferService {
    override suspend fun send(
        files: List<Uri>,
        destination: Device,
        onProgress: (SendProgress) -> Unit,
    ) {
        val count = maxOf(files.size, 1)
        val total = 4_800_000L
        for (step in 1..12) {
            delay(130)
            val sent = total * step / 12
            onProgress(
                SendProgress(
                    fileIndex = 1,
                    fileCount = count,
                    fileName = "photo.jpg",
                    fileSent = sent,
                    fileSize = total,
                    sent = sent,
                    total = total,
                ),
            )
        }
    }
}
