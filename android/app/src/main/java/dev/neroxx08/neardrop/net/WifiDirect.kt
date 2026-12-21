package dev.neroxx08.neardrop.net

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.net.NetworkInterface

/** One device found through Wi-Fi Direct discovery. */
data class WifiDirectPeer(
    val name: String,
    val address: String,
    val status: Int,
    val isGroupOwner: Boolean = false,
)

/** Formed Wi-Fi Direct group: who owns it and the IPv4 addresses on the direct link. */
data class WifiDirectGroup(
    val isOwner: Boolean,
    val ownerAddress: String?,
    val thisAddress: String?,
    val networkName: String? = null,
)

/**
 * Experimental Wi-Fi Direct (Wi-Fi P2P) helper. It only discovers peers, forms
 * a direct group and reports the group addresses. File transfer then uses the
 * normal NearDrop flow over the direct link (both phones run the normal
 * receiver and discovery responder).
 */
object WifiDirect {
    private const val POLLS = 8
    private const val POLL_MS = 1200L

    var supported by mutableStateOf(false)
        private set
    var wifiEnabled by mutableStateOf(false)
        private set
    var discovering by mutableStateOf(false)
        private set
    var connecting by mutableStateOf(false)
        private set
    var peers = mutableStateListOf<WifiDirectPeer>()
        private set
    var group by mutableStateOf<WifiDirectGroup?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var statusText by mutableStateOf("Not started")
        private set

    private var manager: WifiP2pManager? = null
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private var appContext: Context? = null
    private var started = false
    private var polls = 0
    private val handler = Handler(Looper.getMainLooper())

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!started || !discovering) return
            requestPeers()
            polls += 1
            if (polls < POLLS) {
                handler.postDelayed(this, POLL_MS)
            } else {
                discovering = false
                requestPeers()
            }
        }
    }

    private val filter = IntentFilter().apply {
        addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
    }

    /** Starts Wi-Fi Direct for the current screen. Call [stop] when it closes. */
    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (started) return
        val app = context.applicationContext
        appContext = app
        error = null
        val m = app.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
        if (m == null) {
            supported = false
            statusText = "Wi-Fi Direct is not available on this phone."
            return
        }
        val ch = try {
            m.initialize(app, Looper.getMainLooper(), null)
        } catch (_: Throwable) {
            null
        }
        if (ch == null) {
            supported = false
            statusText = "Wi-Fi Direct could not start on this phone."
            return
        }
        manager = m
        channel = ch
        supported = true
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                        wifiEnabled = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1) ==
                            WifiP2pManager.WIFI_P2P_STATE_ENABLED
                        if (!wifiEnabled) {
                            discovering = false
                            handler.removeCallbacks(pollRunnable)
                        }
                    }
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> requestConnectionInfo()
                    WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> requestConnectionInfo()
                }
            }
        }
        receiver = r
        try {
            ContextCompat.registerReceiver(app, r, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (t: Throwable) {
            receiver = null
            supported = false
            statusText = "Wi-Fi Direct could not start on this phone."
            return
        }
        started = true
        wifiEnabled = m.wifiEnabledCompat(app)
        statusText = if (wifiEnabled) "Ready to search." else "Turn Wi-Fi on to use Wi-Fi Direct."
        requestConnectionInfo()
    }

    /** Stops discovery and unregisters the receiver. The formed group stays until [disconnect]. */
    fun stop() {
        handler.removeCallbacks(pollRunnable)
        discovering = false
        connecting = false
        val r = receiver
        val app = appContext
        if (r != null && app != null) {
            try {
                app.unregisterReceiver(r)
            } catch (_: Throwable) {
                // Already unregistered.
            }
        }
        receiver = null
        started = false
        manager = null
        channel = null
    }

    /** Starts Wi-Fi Direct discovery; peers arrive through broadcasts and polling. */
    @SuppressLint("MissingPermission")
    fun discover() {
        val m = manager ?: return
        val ch = channel ?: return
        if (discovering) return
        error = null
        if (!wifiEnabled) {
            error = "Turn Wi-Fi on first."
            return
        }
        discovering = true
        polls = 0
        statusText = "Searching for nearby devices…"
        peers.clear()
        try {
            m.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    handler.removeCallbacks(pollRunnable)
                    handler.postDelayed(pollRunnable, 600)
                }

                override fun onFailure(reason: Int) {
                    discovering = false
                    error = failureText(reason)
                    statusText = "Search failed."
                }
            })
        } catch (_: SecurityException) {
            discovering = false
            error = "The Nearby devices permission is needed to search."
            statusText = "Permission needed."
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestPeers() {
        val m = manager ?: return
        val ch = channel ?: return
        try {
            m.requestPeers(ch) { list ->
                val fresh = list?.deviceList.orEmpty().mapNotNull { d ->
                    val address = d.deviceAddress ?: return@mapNotNull null
                    if (address.isBlank()) return@mapNotNull null
                    val rawName = d.deviceName
                    WifiDirectPeer(
                        name = if (!rawName.isNullOrBlank() && rawName != "?") rawName else address,
                        address = address,
                        status = d.status,
                        isGroupOwner = d.isGroupOwner,
                    )
                }.sortedBy { it.name.lowercase() }
                peers.clear()
                peers.addAll(fresh)
                if (group == null && !connecting) {
                    statusText = when {
                        fresh.isNotEmpty() -> "${fresh.size} nearby device${if (fresh.size == 1) "" else "s"}"
                        discovering -> "Searching for nearby devices…"
                        else -> "No device found. Tap Discover to search again."
                    }
                }
            }
        } catch (_: SecurityException) {
            error = "The Nearby devices permission is needed."
        }
    }

    /** Connects to [peer]. NearDrop asks to be the client so the other phone owns the group. */
    @SuppressLint("MissingPermission")
    fun connect(peer: WifiDirectPeer) {
        val m = manager ?: return
        val ch = channel ?: return
        if (connecting) return
        handler.removeCallbacks(pollRunnable)
        discovering = false
        connecting = true
        error = null
        statusText = "Connecting to ${peer.name}…"
        val config = WifiP2pConfig().apply {
            deviceAddress = peer.address
            groupOwnerIntent = 0
        }
        try {
            m.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    // The group result arrives through WIFI_P2P_CONNECTION_CHANGED_ACTION.
                }

                override fun onFailure(reason: Int) {
                    connecting = false
                    error = failureText(reason)
                    statusText = "Connection failed."
                }
            })
        } catch (_: SecurityException) {
            connecting = false
            error = "The Nearby devices permission is needed to connect."
            statusText = "Permission needed."
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestConnectionInfo() {
        val m = manager ?: return
        val ch = channel ?: return
        try {
            m.requestConnectionInfo(ch) { info ->
                if (info != null && info.groupFormed) {
                    connecting = false
                    discovering = false
                    handler.removeCallbacks(pollRunnable)
                    val owner = info.groupOwnerAddress?.hostAddress
                    group = WifiDirectGroup(
                        isOwner = info.isGroupOwner,
                        ownerAddress = owner,
                        thisAddress = p2pAddress(),
                    )
                    statusText = if (info.isGroupOwner) {
                        "Connected · this phone is the group owner ($owner)"
                    } else {
                        "Connected · group owner is $owner"
                    }
                    requestGroupInfo()
                } else {
                    if (group != null) statusText = "Not connected."
                    group = null
                    if (!connecting && !discovering) statusText = "Not connected."
                }
            }
        } catch (_: SecurityException) {
            // Permission missing: the screen asks for it before searching or connecting.
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestGroupInfo() {
        val m = manager ?: return
        val ch = channel ?: return
        try {
            m.requestGroupInfo(ch) { info ->
                if (info != null) {
                    val name = info.networkName?.takeIf { it.isNotBlank() }
                    group = group?.copy(networkName = name)
                }
            }
        } catch (_: SecurityException) {
            // Ignore.
        }
    }

    /** Leaves the Wi-Fi Direct group and returns to normal Wi-Fi. */
    @SuppressLint("MissingPermission")
    fun disconnect() {
        val m = manager ?: return
        val ch = channel ?: return
        handler.removeCallbacks(pollRunnable)
        discovering = false
        connecting = false
        error = null
        try {
            m.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    group = null
                    statusText = "Disconnected. Back on normal Wi-Fi."
                }

                override fun onFailure(reason: Int) {
                    group = null
                    statusText = "Disconnected."
                    if (reason != WifiP2pManager.BUSY) error = failureText(reason)
                }
            })
        } catch (_: SecurityException) {
            group = null
            statusText = "Disconnected."
        }
    }

    private fun failureText(reason: Int): String = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct is not supported on this phone."
        WifiP2pManager.BUSY -> "Wi-Fi Direct is busy. Try again in a moment."
        WifiP2pManager.NO_SERVICE_REQUESTS -> "Another app is using Wi-Fi Direct right now."
        else -> "Wi-Fi Direct failed (code $reason). Try again."
    }

    /** IPv4 address of the direct link (p2p interface), when the group is formed. */
    private fun p2pAddress(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (nic in interfaces) {
                if (!nic.isUp) continue
                val name = nic.name.lowercase()
                if (!name.startsWith("p2p")) continue
                for (address in nic.inetAddresses) {
                    if (!address.isLoopbackAddress) {
                        val host = address.hostAddress ?: continue
                        if (host.contains('.') && !host.contains(':')) return host
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun WifiP2pManager.wifiEnabledCompat(context: Context): Boolean {
        return try {
            val service = context.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            service?.isWifiEnabled == true
        } catch (_: Throwable) {
            true
        }
    }

    fun peerStatusLabel(status: Int): String = when (status) {
        WifiP2pDevice.AVAILABLE -> "Available"
        WifiP2pDevice.INVITED -> "Invited"
        WifiP2pDevice.FAILED -> "Failed"
        WifiP2pDevice.UNAVAILABLE -> "Unavailable"
        WifiP2pDevice.CONNECTED -> "Connected"
        else -> "Unknown"
    }
}
