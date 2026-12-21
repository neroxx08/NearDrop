package dev.neroxx08.neardrop.transfer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.WifiDirect
import dev.neroxx08.neardrop.ui.m3.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of the checks done before a transfer starts. */
data class PreflightResult(
    val ok: Boolean,
    val protocol: String,
    val reason: String,
    val problems: List<String> = emptyList(),
    val freeBytes: Long = -1L,
    val resumeSupported: Boolean = false,
    val totalBytes: Long = -1L,
)

/**
 * Checks that a send can start: Wi-Fi, reachable device, free space on the
 * receiver and readable files. It also names the protocol NearDrop will use:
 * Wi-Fi local, or Wi-Fi Direct when the experimental direct link is active.
 */
object Preflight {
    suspend fun check(
        context: Context,
        files: List<Uri>,
        destination: Device,
    ): PreflightResult = withContext(Dispatchers.IO) {
        val problems = ArrayList<String>()
        if (files.isEmpty()) problems.add("Choose at least one file.")
        val sizes = files.map { fileSize(context, it) }
        val total = if (sizes.isNotEmpty() && sizes.all { it > 0L }) sizes.sum() else -1L
        val wifiOn = wifiEnabled(context)
        if (!wifiOn) problems.add("Turn on Wi-Fi.")

        val host = destination.host
        if (host.isNullOrBlank()) {
            problems.add("This device has no Wi-Fi address. Check the Wi-Fi.")
            return@withContext PreflightResult(
                ok = false,
                protocol = "Wi-Fi local",
                reason = "No address for this device",
                problems = problems,
                totalBytes = total,
            )
        }

        val info = NearDropClient.probe(host, destination.port)
        val directExperiment = Experiments.isOn(Experiments.WIFI_DIRECT)
        val group = WifiDirect.group
        val onDirectLink = directExperiment && group != null &&
            (host == group.ownerAddress || host == group.thisAddress)
        val protocol: String
        val reason: String
        if (onDirectLink) {
            protocol = "Wi-Fi Direct"
            reason = "Direct link between the two phones (Experimental)"
        } else {
            protocol = "Wi-Fi local"
            reason = "Same Wi-Fi network, direct upload"
        }

        if (info == null) {
            problems.add("Can't reach ${destination.name}. Check that both devices use the same Wi-Fi.")
            if (directExperiment && WifiDirect.supported) {
                problems.add("Wi-Fi Direct is available in Experimental: connect the two phones from the Send tab, then try again.")
            }
        } else {
            if (info.freeBytes >= 0L && total > 0L && info.freeBytes < total) {
                problems.add(
                    "${destination.name} has only ${formatBytes(info.freeBytes)} free. " +
                        "This transfer needs ${formatBytes(total)}.",
                )
            }
        }

        PreflightResult(
            ok = problems.isEmpty(),
            protocol = protocol,
            reason = reason,
            problems = problems,
            freeBytes = info?.freeBytes ?: -1L,
            resumeSupported = info?.resume == true,
            totalBytes = total,
        )
    }

    private fun wifiEnabled(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val networks = manager.allNetworks
        if (networks.isEmpty()) return false
        networks.any { network ->
            val caps = manager.getNetworkCapabilities(network) ?: return@any false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }
    }.getOrDefault(true)

    private fun fileSize(context: Context, uri: Uri): Long = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L }
            ?: -1L
    } catch (_: Throwable) {
        -1L
    }
}
