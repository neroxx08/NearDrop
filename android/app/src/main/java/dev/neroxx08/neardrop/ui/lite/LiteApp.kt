package dev.neroxx08.neardrop.ui.lite

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.nfc.NfcPhone
import dev.neroxx08.neardrop.nfc.NfcPhoneReader
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.IncomingRequest
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.net.TransferProgress
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.ui.displayName
import dev.neroxx08.neardrop.ui.fileSize
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Shared files or text sent into Lite from the Android share sheet. */
data class LiteShare(
    val id: Int,
    val uris: List<Uri>,
    val text: String?,
)

private const val LITE_TAB_SEND = 0
private const val LITE_TAB_RECEIVE = 1
private const val LITE_TAB_SETTINGS = 2

/**
 * NearDrop Lite: every NearDrop feature (send to PC or Android, receive,
 * pairing, NFC tap, background mode, updates, share sheet) on a flat
 * Material UI with no liquid glass and no animations, for low-end phones.
 */
@Composable
fun LiteApp(
    store: DeviceStore,
    share: LiteShare? = null,
    openReceiveSignal: Int = 0,
    onShareConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(LITE_TAB_SEND) }
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.devices()) } }
    val transfer = remember { HttpTransferService(context.applicationContext) }
    val received = AndroidReceiver.received
    val pendingRequests = AndroidReceiver.pendingRequests
    val receiving = AndroidReceiver.transfer

    var pickedFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var sharedText by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var resultOk by remember { mutableStateOf(true) }

    var discovered by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var scanRound by remember { mutableIntStateOf(0) }
    var nfcActive by remember { mutableStateOf(false) }
    var nfcPhone by remember { mutableStateOf<NfcPhone?>(null) }
    var nfcMessage by remember { mutableStateOf<String?>(null) }
    val activity = remember(context) { context.findActivity() }
    val nfcReader = remember(activity) {
        activity?.let { act ->
            NfcPhoneReader(
                activity = act,
                onPhone = { phone -> nfcPhone = phone },
                onFail = { nfcMessage = "Could not read the tag. Touch the other phone again." },
            )
        }
    }

    LaunchedEffect(Unit) {
        AndroidReceiver.ensureStarted(context.applicationContext)
    }
    LaunchedEffect(openReceiveSignal) {
        if (openReceiveSignal > 0) tab = LITE_TAB_RECEIVE
    }
    LaunchedEffect(share?.id) {
        val incoming = share ?: return@LaunchedEffect
        if (incoming.uris.isNotEmpty()) pickedFiles = incoming.uris
        if (!incoming.text.isNullOrBlank()) sharedText = incoming.text
        if (incoming.uris.isNotEmpty() || !incoming.text.isNullOrBlank()) {
            tab = LITE_TAB_SEND
            resultText = null
        }
        onShareConsumed()
    }

    // This phone is discoverable by other Android phones while the Receive tab is open.
    DisposableEffect(tab) {
        AndroidReceiver.setDiscoverable(tab == LITE_TAB_RECEIVE)
        onDispose { AndroidReceiver.setDiscoverable(false) }
    }

    // Scan the local Wi-Fi when the Send tab opens.
    LaunchedEffect(tab) {
        if (tab == LITE_TAB_SEND) scanRound += 1
    }
    LaunchedEffect(scanRound) {
        if (scanRound == 0) return@LaunchedEffect
        scanning = true
        discovered = withContext(Dispatchers.IO) {
            runCatching { NearDropClient.discover(3500) }.getOrDefault(emptyList())
        }
        scanning = false
    }

    // NFC tap to send the picked files to another Android phone.
    LaunchedEffect(nfcActive) {
        if (nfcActive) nfcReader?.enable() else nfcReader?.disable()
    }
    DisposableEffect(Unit) { onDispose { nfcReader?.disable() } }
    LaunchedEffect(nfcPhone) {
        val phone = nfcPhone ?: return@LaunchedEffect
        nfcPhone = null
        nfcActive = false
        if (sending) {
            nfcMessage = "Wait for the current send to finish."
        } else if (pickedFiles.isEmpty()) {
            nfcMessage = "Pick files first, then tap phones."
        } else {
            nfcMessage = null
            scope.launch {
                sending = true
                resultText = null
                progressText = null
                try {
                    transfer.send(pickedFiles, phone.toDevice()) { p ->
                        val percent = if (p.fileSize > 0) ((p.fileSent * 100) / p.fileSize).toInt() else -1
                        scope.launch {
                            progressText = "${p.fileName} (${p.fileIndex}/${p.fileCount})" +
                                if (percent >= 0) " $percent%" else ""
                        }
                    }
                    store.addSent(
                        listOf(
                            DeviceStore.SentEntry(
                                name = pickedFiles.firstOrNull()?.let { displayName(context, it) } ?: "File",
                                to = phone.name,
                                size = 0L,
                                at = System.currentTimeMillis(),
                                count = pickedFiles.size,
                            ),
                        ),
                    )
                    pickedFiles = emptyList()
                    resultOk = true
                    resultText = "Sent to ${phone.name}"
                } catch (t: Throwable) {
                    resultOk = false
                    resultText = t.message?.takeIf { it.isNotBlank() } ?: "Send failed."
                } finally {
                    sending = false
                    progressText = null
                }
            }
        }
    }

    fun sendFilesTo(target: Device) {
        if (sending) return
        if (pickedFiles.isEmpty()) return
        val files = pickedFiles
        scope.launch {
            sending = true
            resultText = null
            progressText = if (target.token.isNullOrBlank()) "Waiting for approval on the PC…" else null
            try {
                transfer.send(files, target) { p ->
                    val percent = if (p.fileSize > 0) ((p.fileSent * 100) / p.fileSize).toInt() else -1
                    scope.launch {
                        progressText = "${p.fileName} (${p.fileIndex}/${p.fileCount})" +
                            if (percent >= 0) " $percent%" else ""
                    }
                }
                store.addSent(
                    listOf(
                        DeviceStore.SentEntry(
                            name = files.firstOrNull()?.let { displayName(context, it) } ?: "File",
                            to = target.name,
                            size = 0L,
                            at = System.currentTimeMillis(),
                            count = files.size,
                        ),
                    ),
                )
                pickedFiles = emptyList()
                nfcActive = false
                resultOk = true
                resultText = "Sent to ${target.name}"
            } catch (t: Throwable) {
                resultOk = false
                resultText = t.message?.takeIf { it.isNotBlank() } ?: "Send failed."
            } finally {
                sending = false
                progressText = null
            }
        }
    }

    fun sendTextTo(target: Device) {
        val text = sharedText?.takeIf { it.isNotBlank() } ?: return
        if (sending) return
        scope.launch {
            sending = true
            resultText = null
            try {
                withContext(Dispatchers.IO) {
                    NearDropClient.sendClipboard(target, store.phoneId, text)
                }
                sharedText = null
                resultOk = true
                resultText = "Text sent to ${target.name}"
            } catch (t: Throwable) {
                resultOk = false
                resultText = t.message?.takeIf { it.isNotBlank() } ?: "Send failed."
            } finally {
                sending = false
            }
        }
    }

    val liteColors = darkColorScheme(
        primary = TabAccent,
        onPrimary = Color.White,
        primaryContainer = TabAccent.copy(alpha = 0.30f),
        onPrimaryContainer = Starlight,
        secondary = TabAccent,
        onSecondary = Color.White,
        secondaryContainer = TabAccent.copy(alpha = 0.28f),
        onSecondaryContainer = Starlight,
        background = Color(0xFF070B12),
        onBackground = Starlight,
        surface = Color(0xFF0D1119),
        onSurface = Starlight,
        surfaceVariant = Color(0xFF0F1520),
        onSurfaceVariant = Starlight.copy(alpha = 0.6f),
        outline = Color(0xFF3A4555),
    )
    MaterialTheme(colorScheme = liteColors, typography = MaterialTheme.typography) {
    Scaffold(
        containerColor = Color(0xFF070B12),
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D1119)) {
                val labels = listOf("Send", "Receive", "Settings")
                for (index in 0..2) {
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { LiteTabGlyph(index, if (tab == index) Starlight else Starlight.copy(alpha = 0.55f)) },
                        label = { Text(labels[index]) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
        ) {
            when (tab) {
                LITE_TAB_SEND -> LiteSendTab(
                    context = context,
                    store = store,
                    devices = devices,
                    pickedFiles = pickedFiles,
                    sharedText = sharedText,
                    sending = sending,
                    progressText = progressText,
                    resultText = resultText,
                    resultOk = resultOk,
                    scanning = scanning,
                    discovered = discovered,
                    nfcActive = nfcActive,
                    nfcMessage = nfcMessage,
                    nfcSupported = nfcReader != null,
                    onPickFiles = { pickedFiles = it },
                    onClearFiles = { pickedFiles = emptyList() },
                    onClearText = { sharedText = null },
                    onClearResult = { resultText = null },
                    onScan = {
                        if (!scanning) scanRound += 1
                    },
                    onSendFiles = { target -> sendFilesTo(target) },
                    onSendText = { target -> sendTextTo(target) },
                    onToggleNfc = {
                        nfcMessage = null
                        nfcActive = !nfcActive
                    },
                )
                LITE_TAB_RECEIVE -> LiteReceiveTab(
                    context = context,
                    received = received,
                    pending = pendingRequests,
                    receiving = receiving,
                )
                else -> LiteSettingsTab(
                    context = context,
                    store = store,
                    devices = devices,
                    onDevicesChanged = { updated ->
                        devices.clear()
                        devices.addAll(updated)
                        store.saveDevices(updated)
                    },
                )
            }
        }
    }

    }

    // Automatic update download, same rule as NearDrop.
    LaunchedEffect(Unit) {
        val path = AppSettings.pendingUpdatePath
        val version = AppSettings.pendingUpdateVersion
        val file = path?.let { File(it) }
        if (file != null && file.exists() && !version.isNullOrBlank() &&
            AppUpdater.isNewer(version, BuildConfig.VERSION_NAME) && AppSettings.updateAuto
        ) {
            delay(1200)
            if (AppUpdater.canInstall(context) && AppUpdater.installApk(context, file)) {
                AppSettings.clearPendingUpdate(context)
            }
        }
    }
    LaunchedEffect(AppSettings.updateBeta, AppSettings.updateAuto) {
        val result = runCatching {
            AppUpdater.checkForUpdates(
                BuildConfig.VERSION_NAME,
                includePrerelease = AppSettings.updateBeta,
            )
        }.getOrNull()
        val info = (result as? UpdateState.Available)?.info ?: return@LaunchedEffect
        if (AppSettings.updateAuto) runCatching { AppUpdater.prepareInstall(context, info) }
    }
}

@Composable
private fun LiteTabGlyph(index: Int, color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (index) {
            0 -> {
                drawLine(color, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.2f), sw, StrokeCap.Round)
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.46f)
                    lineTo(w * 0.5f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.46f)
                }
                drawPath(path, color, style = stroke)
            }
            1 -> {
                drawLine(color, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.62f), sw, StrokeCap.Round)
                val path = Path().apply {
                    moveTo(w * 0.24f, h * 0.42f)
                    lineTo(w * 0.5f, h * 0.68f)
                    lineTo(w * 0.76f, h * 0.42f)
                }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(w * 0.2f, h * 0.86f), Offset(w * 0.8f, h * 0.86f), sw, StrokeCap.Round)
            }
            else -> {
                val ys = listOf(h * 0.26f, h * 0.5f, h * 0.74f)
                val knobs = listOf(w * 0.66f, w * 0.34f, w * 0.60f)
                for (i in 0..2) {
                    drawLine(color, Offset(w * 0.14f, ys[i]), Offset(w * 0.86f, ys[i]), sw, StrokeCap.Round)
                    drawCircle(color, radius = w * 0.09f, center = Offset(knobs[i], ys[i]))
                }
            }
        }
    }
}

@Composable
private fun LiteSendTab(
    context: Context,
    store: DeviceStore,
    devices: List<Device>,
    pickedFiles: List<Uri>,
    sharedText: String?,
    sending: Boolean,
    progressText: String?,
    resultText: String?,
    resultOk: Boolean,
    scanning: Boolean,
    discovered: List<DiscoveredPc>,
    nfcActive: Boolean,
    nfcMessage: String?,
    nfcSupported: Boolean,
    onPickFiles: (List<Uri>) -> Unit,
    onClearFiles: () -> Unit,
    onClearText: () -> Unit,
    onClearResult: () -> Unit,
    onScan: () -> Unit,
    onSendFiles: (Device) -> Unit,
    onSendText: (Device) -> Unit,
    onToggleNfc: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onPickFiles(uris)
    }
    var fileInfos by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    LaunchedEffect(pickedFiles) {
        fileInfos = if (pickedFiles.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                pickedFiles.map { uri -> displayName(context, uri) to fileSize(context, uri) }
            }
        }
    }
    val androidPhones = discovered.mapNotNull { pc ->
        if (pc.isAndroid) pc.toAndroidDevice() else null
    }
    val nearbyPcs = discovered
        .filter { !it.isAndroid && devices.none { device -> device.id == it.id } }
        .map { pc ->
            Device(
                id = pc.id,
                name = pc.name,
                host = pc.host,
                port = pc.port,
                token = null,
            )
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text("Send", style = MaterialTheme.typography.headlineMedium, color = Starlight)
        Text(
            "Choose files, then pick a device.",
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !sending,
            colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Pick Files")
        }

        if (pickedFiles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F1520), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                val total = fileInfos.sumOf { it.second.coerceAtLeast(0L) }
                Text(
                    "${pickedFiles.size} ${if (pickedFiles.size == 1) "file" else "files"}" +
                        if (total > 0) " · ${formatBytes(total)}" else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                )
                Spacer(Modifier.height(6.dp))
                fileInfos.take(6).forEach { (name, size) ->
                    Text(
                        text = if (size > 0) "$name · ${formatBytes(size)}" else name,
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pickedFiles.size > 6) {
                    Text(
                        "+ ${pickedFiles.size - 6} more",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.5f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onClearFiles, enabled = !sending) {
                    Text("Clear files", color = TabAccent)
                }
            }
        }

        if (!sharedText.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F1520), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text("Shared text", style = MaterialTheme.typography.titleSmall, color = Starlight)
                Spacer(Modifier.height(4.dp))
                Text(
                    sharedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.75f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onClearText, enabled = !sending) {
                    Text("Clear text", color = TabAccent)
                }
            }
        }

        if (resultText != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                resultText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (resultOk) Color(0xFF7CE0A3) else Color(0xFFFF8A8A),
            )
        }
        if (progressText != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Sending… $progressText",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.8f),
            )
        }

        if (pickedFiles.isNotEmpty() || !sharedText.isNullOrBlank()) {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SEND TO",
                    style = MaterialTheme.typography.labelSmall,
                    color = Starlight.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onScan, enabled = !scanning && !sending) {
                    Text(if (scanning) "Scanning…" else "Scan Wi-Fi", color = TabAccent)
                }
            }

            val hasTargets = devices.isNotEmpty() || androidPhones.isNotEmpty() || nearbyPcs.isNotEmpty()
            if (!hasTargets) {
                Text(
                    "No device found yet. Pair your PC in Settings, open NearDrop on the PC, or open Receive on the other phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.6f),
                )
            }
            nearbyPcs.forEach { device ->
                LiteTargetRow(
                    title = device.name,
                    subtitle = "PC · ${device.host}:${device.port} · Allow on PC",
                    label = "Send files",
                    enabled = !sending && pickedFiles.isNotEmpty(),
                    onClick = {
                        onClearResult()
                        onSendFiles(device)
                    },
                )
            }
            devices.forEach { device ->
                val filesReady = pickedFiles.isNotEmpty()
                val textReady = !sharedText.isNullOrBlank()
                LiteTargetRow(
                    title = device.name,
                    subtitle = "Paired PC · ${device.host}:${device.port}",
                    label = if (filesReady) "Send files" else "Send text to PC clipboard",
                    enabled = !sending && (filesReady || textReady),
                    onClick = {
                        onClearResult()
                        if (filesReady) onSendFiles(device) else onSendText(device)
                    },
                    secondaryLabel = if (filesReady && textReady && !sending) {
                        "Send text to PC clipboard"
                    } else {
                        null
                    },
                    onSecondary = if (filesReady && textReady && !sending) {
                        { onClearResult(); onSendText(device) }
                    } else {
                        null
                    },
                )
            }
            androidPhones.forEach { device ->
                LiteTargetRow(
                    title = device.name,
                    subtitle = "Nearby Android phone",
                    label = if (pickedFiles.isNotEmpty()) "Send files" else "Pick files first",
                    enabled = !sending && pickedFiles.isNotEmpty(),
                    onClick = {
                        onClearResult()
                        onSendFiles(device)
                    },
                )
            }

            if (pickedFiles.isNotEmpty() && nfcSupported) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onToggleNfc,
                    enabled = !sending,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (nfcActive) "Cancel NFC tap" else "Send by NFC tap (two phones)",
                        color = Starlight,
                    )
                }
                if (nfcActive) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Touch the back of this phone to the other phone. NearDrop Lite must be open on the other phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.7f),
                    )
                }
                if (nfcMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        nfcMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.8f),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LiteTargetRow(
    title: String,
    subtitle: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .background(Color(0xFF0F1520), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Starlight, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Starlight.copy(alpha = 0.55f))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
            ) {
                Text(label)
            }
            if (secondaryLabel != null && onSecondary != null) {
                OutlinedButton(onClick = onSecondary, enabled = enabled) {
                    Text(secondaryLabel, color = Starlight)
                }
            }
        }
    }
}

@Composable
private fun LiteReceiveTab(
    context: Context,
    received: List<ReceivedItem>,
    pending: List<IncomingRequest>,
    receiving: TransferProgress,
) {
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context.applicationContext) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text("Receive", style = MaterialTheme.typography.headlineMedium, color = Starlight)
        Text(
            if (!AndroidReceiver.listening) {
                "Starting the receiver…"
            } else if (BackgroundMode.isEnabled(context)) {
                "Discoverable at all times with Background mode."
            } else {
                "Discoverable while this tab is open. Keep both devices on the same Wi-Fi."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(16.dp))

        pending.forEach { request ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .background(Color(0xFF141B28), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(
                    "Transfer request",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${request.fromName} wants to send " +
                        if (request.files == 1) "1 file" else "${request.files} files",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.72f),
                )
                if (request.firstFile.isNotBlank()) {
                    Text(
                        request.firstFile + if (request.bytes > 0) " · ${formatBytes(request.bytes)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { AndroidReceiver.resolveRequest(request.id, false) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Deny", color = Starlight)
                    }
                    Button(
                        onClick = { AndroidReceiver.resolveRequest(request.id, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Allow")
                    }
                }
            }
        }

        if (receiving.active) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .background(Color(0xFF0F1520), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Receiving… ${receiving.percent.toInt().coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = Starlight,
                        modifier = Modifier.weight(1f),
                    )
                    if (receiving.speed > 0) {
                        Text(
                            String.format(java.util.Locale.US, "%.1f MB/s", receiving.speed / 1_048_576.0),
                            style = MaterialTheme.typography.bodySmall,
                            color = TabAccent,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    receiving.file.ifBlank { "Incoming file" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (receiving.size > 0) {
                        "${formatBytes(receiving.received)} / ${formatBytes(receiving.size)}" +
                            if (receiving.from.isNotBlank()) " · from ${receiving.from}" else ""
                    } else {
                        formatBytes(receiving.received) +
                            if (receiving.from.isNotBlank()) " · from ${receiving.from}" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.5f),
                )
            }
        }

        if (received.isEmpty()) {
            Text(
                "Waiting to receive",
                style = MaterialTheme.typography.titleMedium,
                color = Starlight,
                modifier = Modifier.padding(top = 48.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Files and photos sent from your PC or another Android phone appear here. On Android, tap phones with NFC or pick this phone in Send.",
                style = MaterialTheme.typography.bodyMedium,
                color = Starlight.copy(alpha = 0.6f),
            )
        } else {
            received.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .background(Color(0xFF0F1520), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        item.preview?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(Color(0xFF1A2230), RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Starlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${formatBytes(item.size)} · from ${item.from}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.55f),
                            )
                            Text(
                                if (item.savedToGallery) "Saved to Gallery" else "Saved to Downloads/NearDrop",
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.45f),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { openReceived(context, item) }) {
                            Text("Open", color = TabAccent)
                        }
                        TextButton(onClick = { AndroidReceiver.dismiss(item.id) }) {
                            Text("Dismiss", color = Starlight.copy(alpha = 0.75f))
                        }
                        TextButton(onClick = { AndroidReceiver.deleteFromDevice(context, item.id) }) {
                            Text("Delete", color = Color(0xFFFF8A8A))
                        }
                    }
                }
            }
        }
    }
}

private fun openReceived(context: Context, item: ReceivedItem) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mime.takeIf { it.isNotBlank() } ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
private fun LiteSettingsTab(
    context: Context,
    store: DeviceStore,
    devices: List<Device>,
    onDevicesChanged: (List<Device>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(store.thisDeviceName) }
    var nameStatus by remember { mutableStateOf<String?>(null) }
    var showPair by remember { mutableStateOf(false) }
    var pairScanRound by remember { mutableIntStateOf(0) }
    var pairScanning by remember { mutableStateOf(false) }
    var pcs by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var manualAddress by remember { mutableStateOf("") }
    var target by remember { mutableStateOf<DiscoveredPc?>(null) }
    var code by remember { mutableStateOf("") }
    var pairing by remember { mutableStateOf(false) }
    var pairError by remember { mutableStateOf<String?>(null) }
    var confirmSwitch by remember { mutableStateOf(false) }

    LaunchedEffect(pairScanRound) {
        if (pairScanRound == 0) return@LaunchedEffect
        pairScanning = true
        pcs = withContext(Dispatchers.IO) {
            runCatching { NearDropClient.discover(4000).filter { !it.isAndroid } }.getOrDefault(emptyList())
        }
        pairScanning = false
    }

    // Background mode + update state refreshes when the user comes back.
    val owner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var backgroundOn by remember { mutableStateOf(BackgroundMode.isEnabled(context)) }
    LaunchedEffect(resumeTick) { backgroundOn = BackgroundMode.isEnabled(context) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}

    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var receiveBeta by remember { mutableStateOf(AppSettings.updateBeta) }
    var updateAuto by remember { mutableStateOf(AppSettings.updateAuto) }
    var updateNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        updateState = runCatching {
            AppUpdater.checkForUpdates(
                BuildConfig.VERSION_NAME,
                includePrerelease = AppSettings.updateBeta,
            )
        }.getOrElse { UpdateState.Error(it.message ?: "Could not reach GitHub.") }
    }
    val updateScope = rememberCoroutineScope()

    fun installUpdate(info: dev.neroxx08.neardrop.util.UpdateInfo) {
        val url = info.apkUrl
        if (url == null) {
            updateState = UpdateState.Error("No APK found in the latest release.")
            return
        }
        updateScope.launch {
            updateState = UpdateState.Downloading(0f)
            try {
                val file = AppUpdater.downloadApk(context, url) { progress ->
                    updateScope.launch {
                        if (updateState is UpdateState.Downloading) {
                            updateState = UpdateState.Downloading(progress)
                        }
                    }
                }
                if (AppUpdater.installApk(context, file)) {
                    updateNote = null
                    updateState = UpdateState.Ready(file)
                } else {
                    updateNote = "Allow installs from NearDrop Lite, then tap Install again."
                    updateState = UpdateState.Ready(file)
                }
            } catch (t: Throwable) {
                updateState = UpdateState.Error(t.message?.takeIf { it.isNotBlank() } ?: "Download failed.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, color = Starlight)
        Spacer(Modifier.height(14.dp))

        LiteSection("This phone") {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = { Text("Phone name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        store.thisDeviceName = name
                        name = store.thisDeviceName
                        nameStatus = "Saved"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                ) {
                    Text("Save name")
                }
                if (nameStatus != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(nameStatus.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color(0xFF7CE0A3))
                }
            }
        }

        LiteSection("Paired PCs") {
            if (devices.isEmpty()) {
                Text(
                    "No PC paired yet. Pair NearDrop for Linux under the same Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(6.dp))
            }
            devices.forEach { device ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(device.name, style = MaterialTheme.typography.titleSmall, color = Starlight)
                        Text(
                            "${device.host}:${device.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.55f),
                        )
                    }
                    TextButton(onClick = { onDevicesChanged(devices.filterNot { it.id == device.id }) }) {
                        Text("Remove", color = Color(0xFFFF8A8A))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (!showPair) {
                OutlinedButton(
                    onClick = {
                        showPair = true
                        pairError = null
                        target = null
                        code = ""
                        pairScanRound += 1
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Pair a PC", color = Starlight)
                }
            } else {
                Text("Pair a PC", style = MaterialTheme.typography.titleSmall, color = Starlight)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tap Pair on the PC app to see its 6-digit code. Start from the PC list below or type its address.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (pairScanning) "Scanning…" else "Nearby PCs",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { if (!pairScanning) pairScanRound += 1 }) {
                        Text("Scan again", color = TabAccent)
                    }
                }
                pcs.forEach { pc ->
                    val selected = target?.host == pc.host && target?.port == pc.port
                    OutlinedButton(
                        onClick = {
                            target = pc
                            pairError = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    ) {
                        Text(
                            (if (selected) "✓ " else "") + "${pc.name} · ${pc.host}:${pc.port}",
                            color = if (selected) TabAccent else Starlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = manualAddress,
                    onValueChange = { manualAddress = it.trim() },
                    label = { Text("PC address (192.168.1.20 or host:port)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        val raw = manualAddress.trim()
                        val host = raw.substringBefore(':').trim()
                        val portPart = raw.substringAfter(':', "").trim()
                        val port = portPart.toIntOrNull() ?: NearDropClient.DEFAULT_PORT
                        if (host.isBlank()) {
                            pairError = "Type the PC address."
                        } else {
                            target = DiscoveredPc(
                                id = "manual:$host:$port",
                                name = "NearDrop PC",
                                host = host,
                                port = port,
                            )
                            pairError = null
                        }
                    },
                    enabled = manualAddress.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Use this address", color = Starlight)
                }
                val currentTarget = target
                if (currentTarget != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Pairing with ${currentTarget.name} (${currentTarget.host}:${currentTarget.port})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = code,
                        onValueChange = { value -> code = value.filter { it.isDigit() }.take(6) },
                        label = { Text("6-digit code from the PC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (pairing) return@Button
                            if (code.length != 6) {
                                pairError = "Type the 6-digit code shown on the PC."
                                return@Button
                            }
                            pairing = true
                            pairError = null
                            scope.launch {
                                try {
                                    val device = withContext(Dispatchers.IO) {
                                        NearDropClient.pair(
                                            host = currentTarget.host,
                                            port = currentTarget.port,
                                            code = code,
                                            deviceName = store.thisDeviceName,
                                            deviceId = store.phoneId,
                                        )
                                    }
                                    val updated = devices.filterNot { it.id == device.id } + device
                                    onDevicesChanged(updated)
                                    showPair = false
                                    target = null
                                    code = ""
                                    manualAddress = ""
                                } catch (t: Throwable) {
                                    pairError = t.message?.takeIf { it.isNotBlank() } ?: "Pairing failed."
                                } finally {
                                    pairing = false
                                }
                            }
                        },
                        enabled = !pairing && code.length == 6,
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                    ) {
                        Text(if (pairing) "Pairing…" else "Pair")
                    }
                }
                if (pairError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(pairError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF8A8A))
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { showPair = false; pairError = null }) {
                    Text("Cancel", color = Starlight.copy(alpha = 0.7f))
                }
            }
        }

        LiteSection("Background receive") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Background mode", style = MaterialTheme.typography.titleSmall, color = Starlight)
                    Text(
                        "Keep ready to receive files from nearby phones while NearDrop Lite is away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                    )
                }
                Switch(
                    checked = backgroundOn,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            BackgroundMode.enable(context)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                runCatching { notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                            }
                        } else {
                            BackgroundMode.disable(context)
                        }
                        backgroundOn = enabled
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }.onFailure {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Battery optimization settings", color = Starlight)
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = { AppUpdater.openInstallPermissionSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Allow installing updates", color = Starlight)
            }
        }

        LiteSection("Updates") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Receive Beta Version", style = MaterialTheme.typography.titleSmall, color = Starlight)
                    Text(
                        "Also get beta releases, which may be unstable or crash.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                    )
                }
                Switch(
                    checked = receiveBeta,
                    onCheckedChange = { enabled ->
                        receiveBeta = enabled
                        AppSettings.setUpdateBeta(context, enabled)
                        updateScope.launch {
                            updateState = runCatching {
                                AppUpdater.checkForUpdates(
                                    BuildConfig.VERSION_NAME,
                                    force = true,
                                    includePrerelease = enabled,
                                )
                            }.getOrElse { UpdateState.Error(it.message ?: "Could not reach GitHub.") }
                        }
                    },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Update Automatically", style = MaterialTheme.typography.titleSmall, color = Starlight)
                    Text(
                        "Download new releases in the background and install them next time you open NearDrop Lite.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                    )
                }
                Switch(
                    checked = updateAuto,
                    onCheckedChange = { enabled ->
                        updateAuto = enabled
                        AppSettings.setUpdateAuto(context, enabled)
                        val info = (updateState as? UpdateState.Available)?.info
                        if (enabled && info != null) {
                            updateScope.launch { runCatching { AppUpdater.prepareInstall(context, info) } }
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "NearDrop Lite V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(6.dp))
            when (val state = updateState) {
                UpdateState.Idle, UpdateState.Checking -> {
                    Text("Checking for updates…", style = MaterialTheme.typography.bodySmall, color = Starlight.copy(alpha = 0.7f))
                }
                is UpdateState.UpToDate -> {
                    Text("You have the latest version.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF7CE0A3))
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            updateScope.launch {
                                updateState = UpdateState.Checking
                                updateState = runCatching {
                                    AppUpdater.checkForUpdates(
                                        BuildConfig.VERSION_NAME,
                                        force = true,
                                        includePrerelease = AppSettings.updateBeta,
                                    )
                                }.getOrElse { UpdateState.Error(it.message ?: "Could not reach GitHub.") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Check again", color = Starlight)
                    }
                }
                is UpdateState.Available -> {
                    val size = state.info.downloadLabel?.let { " (Download: $it)" } ?: ""
                    Text(
                        "Update available: V${state.info.version}$size. You have V${BuildConfig.VERSION_NAME}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight,
                    )
                    if (state.info.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            state.info.notes.take(1200),
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.6f),
                            maxLines = 12,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { installUpdate(state.info) },
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Download & Install")
                    }
                }
                is UpdateState.Downloading -> {
                    Text(
                        if (state.progress >= 0f) "Downloading… ${(state.progress * 100).toInt()}%"
                        else "Downloading…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.8f),
                    )
                }
                is UpdateState.Ready -> {
                    Text(
                        updateNote ?: "Downloaded. Open the installer if it did not open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (AppUpdater.installApk(context, state.file)) {
                                updateNote = null
                            } else {
                                updateNote = "Allow installs from NearDrop Lite, then tap Install again."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Install")
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { AppUpdater.openInstallPermissionSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Allow installing updates", color = Starlight)
                    }
                }
                is UpdateState.Error -> {
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF8A8A))
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            updateScope.launch {
                                updateState = UpdateState.Checking
                                updateState = runCatching {
                                    AppUpdater.checkForUpdates(
                                        BuildConfig.VERSION_NAME,
                                        force = true,
                                        includePrerelease = AppSettings.updateBeta,
                                    )
                                }.getOrElse { UpdateState.Error(it.message ?: "Could not reach GitHub.") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Try again", color = Starlight)
                    }
                }
            }
        }

        LiteSection("About") {
            Text(
                "NearDrop Lite mode · V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleSmall,
                color = Starlight,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Every NearDrop feature without liquid glass or animations. Same app, same local Wi-Fi transfers, no account, no cloud, no cable.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { confirmSwitch = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Switch to NearDrop", color = Starlight)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "NearDrop switches to the full interface with liquid glass and animations. Your phone name, paired PCs and settings stay on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.5f),
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmSwitch) {
        AlertDialog(
            onDismissRequest = { confirmSwitch = false },
            containerColor = Color(0xFF111722),
            title = {
                Text("Switch to NearDrop?", color = Starlight, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "The whole app switches to the full interface with liquid glass and animations. Your phone name, paired PCs and settings stay on this phone. You can switch back from Settings → About.",
                    color = Starlight.copy(alpha = 0.7f),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSwitch = false
                    LiteMode.apply(context, false)
                }) {
                    Text("Switch", color = TabAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSwitch = false }) {
                    Text("Cancel", color = Starlight.copy(alpha = 0.7f))
                }
            },
        )
    }
}

@Composable
private fun LiteSection(title: String, content: @Composable () -> Unit) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TabAccent.copy(alpha = 0.9f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D131D), RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        content()
    }
}
