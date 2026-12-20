package dev.neroxx08.neardrop.ui.lite

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import dev.neroxx08.neardrop.net.IslandSupport
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.net.TransferProgress
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.ui.AddDeviceSheet
import dev.neroxx08.neardrop.ui.IslandAccentRow
import dev.neroxx08.neardrop.ui.IslandStyleGroup
import dev.neroxx08.neardrop.ui.displayName
import dev.neroxx08.neardrop.ui.fileSize
import dev.neroxx08.neardrop.ui.m3.BrandMark
import dev.neroxx08.neardrop.ui.m3.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdHeader
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.NdSwipeTabs
import dev.neroxx08.neardrop.ui.m3.NdSwitch
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.ui.m3.RippleDots
import dev.neroxx08.neardrop.ui.m3.formatBytes
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.UpdateInfo
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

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
 * trusted devices, NFC tap, background mode, updates, share sheet) in a lighter
 * Material 3 Expressive interface with fewer animations, for low-end phones.
 */
@Composable
fun LiteApp(
    store: DeviceStore,
    share: LiteShare? = null,
    openReceiveSignal: Int = 0,
    onShareConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(LITE_TAB_SEND) }
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.destinations()) } }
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

    // This phone is discoverable on any tab while NearDrop Lite is open.
    val liteOwner = LocalLifecycleOwner.current
    DisposableEffect(liteOwner) {
        AndroidReceiver.setDiscoverable(
            liteOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
        )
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
            progressText = if (target.token.isNullOrBlank()) "Waiting for approval on the other device…" else null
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

    Box(modifier = Modifier.fillMaxSize()) {
        dev.neroxx08.neardrop.ui.AuroraBackground(modifier = Modifier.fillMaxSize())
        androidx.compose.material3.Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    val labels = listOf("Send", "Receive", "Settings")
                    val icons = listOf(Icons.Rounded.Send, Icons.Rounded.Download, Icons.Rounded.Settings)
                    NdSwipeTabs(
                        options = listOf(0, 1, 2),
                        selected = tab,
                        onSelected = { tab = it },
                        modifier = Modifier.fillMaxWidth(),
                        height = 72.dp,
                        inset = 6.dp,
                        showIndicator = false,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        onTick = { haptics.tick() },
                        onConfirm = { haptics.select() },
                    ) { index, _ ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = icons[index],
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = labels[index],
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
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
                        onScan = { if (!scanning) scanRound += 1 },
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
                        onDevicesChanged = {
                            devices.clear()
                            devices.addAll(store.destinations())
                        },
                    )
                }
            }
        }

        // Automatic update download, same rule as NearDrop.
        LaunchedEffect(Unit) {
            // First screen composed in Lite mode: clear the experimental crash guard.
            dev.neroxx08.neardrop.data.Experiments.markHealthy(context)
            dev.neroxx08.neardrop.data.Experiments.refreshRemote(context.applicationContext)
            val path = AppSettings.pendingUpdatePath
            val version = AppSettings.pendingUpdateVersion
            val file = path?.let { File(it) }
            if (file != null && file.exists() && !version.isNullOrBlank() &&
                AppUpdater.isNewer(version, BuildConfig.VERSION_NAME) && AppSettings.updateAuto &&
                (AppSettings.updateBeta || !AppUpdater.isPrereleaseVersion(version))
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
}

private fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val kb = bytesPerSec / 1024.0
    return when {
        kb >= 1024 -> String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
        kb >= 1 -> String.format(Locale.US, "%.0f KB/s", kb)
        else -> "$bytesPerSec B/s"
    }
}

@Composable
private fun LiteSendTab(
    context: android.content.Context,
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
        .map { pc -> pc.toDevice() }
    val total = fileInfos.sumOf { it.second.coerceAtLeast(0L) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        NdHeader(title = "Send", subtitle = "Pick files, then choose a device.")
        Spacer(Modifier.height(18.dp))

        NdButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !sending,
            modifier = Modifier
                .fillMaxWidth()
                .rememberEnter(),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Pick Files", style = MaterialTheme.typography.labelLargeEmphasized)
        }

        if (pickedFiles.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            NdCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.rememberEnter(delayMillis = 40),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NdSectionLabel(
                        text = "${pickedFiles.size} ${if (pickedFiles.size == 1) "file" else "files"}" +
                            if (total > 0) " · ${formatBytes(total)}" else "",
                        modifier = Modifier.weight(1f),
                    )
                    NdTag(text = "Ready", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.height(8.dp))
                fileInfos.take(6).forEach { (name, size) ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Upload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (size > 0) "$name · ${formatBytes(size)}" else name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (pickedFiles.size > 6) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "+ ${pickedFiles.size - 6} more",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                NdButton(
                    onClick = onClearFiles,
                    enabled = !sending,
                    style = NdButtonStyle.Text,
                    height = 44.dp,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear files")
                }
            }
        }

        if (!sharedText.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            NdCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.rememberEnter(delayMillis = 50),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Shared text",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    NdTag(text = "TEXT", containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    sharedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                NdButton(
                    onClick = onClearText,
                    enabled = !sending,
                    style = NdButtonStyle.Text,
                    height = 44.dp,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear text")
                }
            }
        }

        if (resultText != null) {
            Spacer(Modifier.height(12.dp))
            NdCard(
                containerColor = if (resultOk) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (resultOk) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (resultOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        resultText,
                        style = MaterialTheme.typography.bodyMediumEmphasized,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (progressText != null) {
            Spacer(Modifier.height(12.dp))
            NdCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NdLoadingIndicator(modifier = Modifier.size(28.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Sending…",
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        if (progressText.isNotBlank()) {
                            Text(
                                progressText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                NdWavyLoading(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                )
            }
        }

        if (pickedFiles.isNotEmpty() || !sharedText.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NdSectionLabel(text = "Send to", modifier = Modifier.weight(1f))
                NdButton(
                    onClick = onScan,
                    enabled = !scanning && !sending,
                    style = NdButtonStyle.Tonal,
                    height = 40.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (scanning) "Scanning…" else "Scan Wi-Fi", style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
            if (scanning) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NdLoadingIndicator(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Looking for devices on this Wi-Fi…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            val hasTargets = devices.isNotEmpty() || androidPhones.isNotEmpty() || nearbyPcs.isNotEmpty()
            if (!hasTargets) {
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "No device found yet. Add your PC in Settings, open NearDrop on the PC, or open Receive on the other phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            nearbyPcs.forEach { device ->
                LiteTargetRow(
                    title = device.name,
                    subtitle = "PC · ${device.host}:${device.port}",
                    badge = "Ask on PC",
                    iconKind = 0,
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
                val isPc = device.kind != "android"
                val textReady = isPc && !sharedText.isNullOrBlank()
                LiteTargetRow(
                    title = device.name,
                    subtitle = (if (!isPc) "Android phone · " else "Known PC · ") + "${device.host}:${device.port}",
                    badge = if (!isPc) "Known" else "Known PC",
                    iconKind = if (!isPc) 1 else 0,
                    label = if (filesReady) "Send files" else if (textReady) "Send text to PC clipboard" else "Pick files first",
                    enabled = !sending && (filesReady || textReady),
                    onClick = {
                        onClearResult()
                        if (filesReady) onSendFiles(device) else onSendText(device)
                    },
                    secondaryLabel = if (filesReady && textReady && !sending) "Send text to PC clipboard" else null,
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
                    badge = "Ask on phone",
                    iconKind = 1,
                    label = if (pickedFiles.isNotEmpty()) "Send files" else "Pick files first",
                    enabled = !sending && pickedFiles.isNotEmpty(),
                    onClick = {
                        onClearResult()
                        onSendFiles(device)
                    },
                )
            }

            if (pickedFiles.isNotEmpty() && nfcSupported) {
                Spacer(Modifier.height(10.dp))
                NdButton(
                    onClick = onToggleNfc,
                    enabled = !sending,
                    style = if (nfcActive) NdButtonStyle.Tonal else NdButtonStyle.Outlined,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Nfc, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (nfcActive) "Cancel NFC tap" else "Send by NFC tap (two phones)", style = MaterialTheme.typography.labelLargeEmphasized)
                }
                if (nfcActive) {
                    Spacer(Modifier.height(8.dp))
                    NdCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Touch the back of this phone to the other phone. NearDrop Lite must be open on the other phone.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (nfcMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        nfcMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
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
    badge: String,
    iconKind: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    NdCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                size = 40.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                DeviceKindGlyph(kind = iconKind, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    NdTag(
                        text = badge,
                        containerColor = if (badge == "Known PC" || badge == "Known") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (badge == "Known PC" || badge == "Known") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NdButton(
                onClick = onClick,
                enabled = enabled,
                style = NdButtonStyle.Primary,
                height = 44.dp,
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Text(label, style = MaterialTheme.typography.labelMediumEmphasized)
            }
            if (secondaryLabel != null && onSecondary != null) {
                NdButton(
                    onClick = onSecondary,
                    enabled = enabled,
                    style = NdButtonStyle.Outlined,
                    height = 44.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Text(secondaryLabel, style = MaterialTheme.typography.labelMediumEmphasized)
                }
            }
        }
    }
}

@Composable
private fun LiteReceiveTab(
    context: android.content.Context,
    received: List<ReceivedItem>,
    pending: List<IncomingRequest>,
    receiving: TransferProgress,
) {
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context.applicationContext) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        NdHeader(
            title = "Receive",
            subtitle = if (!AndroidReceiver.listening) {
                "Starting the receiver…"
            } else if (BackgroundMode.isEnabled(context)) {
                "Discoverable at all times with Background mode."
            } else {
                "Discoverable while this tab is open. Keep both devices on the same Wi-Fi."
            },
        )
        Spacer(Modifier.height(18.dp))

        pending.forEach { request ->
            NdCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .rememberEnter(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NdIconBadge(
                        size = 40.dp,
                        containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text("?", style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "NearDrop request",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            "${request.fromName} wants to send " +
                                if (request.files == 1) "1 file" else "${request.files} files",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (request.firstFile.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        request.firstFile + if (request.bytes > 0) " · ${formatBytes(request.bytes)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NdButton(
                        onClick = { AndroidReceiver.resolveRequest(request.id, "once") },
                        style = NdButtonStyle.Primary,
                        height = 44.dp,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Allow once", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    NdButton(
                        onClick = { AndroidReceiver.resolveRequest(request.id, "trust") },
                        style = NdButtonStyle.Tonal,
                        height = 44.dp,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Always trust", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    NdButton(
                        onClick = { AndroidReceiver.resolveRequest(request.id, "deny") },
                        style = NdButtonStyle.Outlined,
                        height = 44.dp,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Deny", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                // Block is only offered after more than 3 requests from the same device in 5 minutes.
                if (request.canBlock) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Sent ${request.recent} requests in 5 minutes.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    NdButton(
                        onClick = { AndroidReceiver.resolveRequest(request.id, "block") },
                        style = NdButtonStyle.Outlined,
                        height = 44.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Block this device",
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                        )
                    }
                }
            }
        }

        if (receiving.active) {
            val percent = receiving.percent.toInt().coerceIn(0, 100)
            NdCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Receiving… $percent%",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        modifier = Modifier.weight(1f),
                    )
                    val speed = formatSpeed(receiving.speed)
                    if (speed.isNotEmpty()) {
                        NdTag(
                            text = speed,
                            containerColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    receiving.file.ifBlank { "Incoming file" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                NdProgress(
                    progress = { (receiving.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (receiving.size > 0) {
                        "${formatBytes(receiving.received)} / ${formatBytes(receiving.size)}" +
                            if (receiving.from.isNotBlank()) " · from ${receiving.from}" else ""
                    } else {
                        formatBytes(receiving.received) +
                            if (receiving.from.isNotBlank()) " · from ${receiving.from}" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (received.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 30.dp)
                    .rememberEnter(delayMillis = 60),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark(modifier = Modifier, size = 76.dp)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Waiting to receive",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Files and photos sent from your PC or another Android phone appear here. On Android, tap phones with NFC or pick this phone in Send.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            NdSectionLabel(text = "Received")
            Spacer(Modifier.height(8.dp))
            received.forEach { item ->
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        item.preview?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(MaterialTheme.shapes.medium),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${formatBytes(item.size)} · from ${item.from}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.savedToGallery) {
                                Text(
                                    "Saved to Gallery",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        NdButton(
                            onClick = { openReceived(context, item) },
                            style = NdButtonStyle.Text,
                            height = 42.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                        NdButton(
                            onClick = { AndroidReceiver.dismiss(item.id) },
                            style = NdButtonStyle.Text,
                            height = 42.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text("Dismiss")
                        }
                        NdButton(
                            onClick = { AndroidReceiver.deleteFromDevice(context, item.id) },
                            style = NdButtonStyle.Text,
                            height = 42.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

private fun openReceived(context: android.content.Context, item: ReceivedItem) {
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
    context: android.content.Context,
    store: DeviceStore,
    devices: List<Device>,
    onDevicesChanged: (List<Device>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(store.thisDeviceName) }
    var nameStatus by remember { mutableStateOf<String?>(null) }
    var showAddDevice by remember { mutableStateOf(false) }
    var deviceTick by remember { mutableIntStateOf(0) }
    var confirmSwitch by remember { mutableStateOf(false) }
    val trustedList = remember(deviceTick) { store.trusted() }
    val blockedList = remember(deviceTick) { store.blocked() }

    // Background mode + update state refreshes when the user comes back.
    val owner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumeTick += 1
                    AndroidReceiver.setDiscoverable(true)
                }
                Lifecycle.Event.ON_PAUSE -> AndroidReceiver.setDiscoverable(false)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var backgroundOn by remember { mutableStateOf(BackgroundMode.isEnabled(context)) }
    LaunchedEffect(resumeTick) { backgroundOn = BackgroundMode.isEnabled(context) }
    // Miscellaneous → Island: Hyper Island switch and personalization.
    val islandXiaomi = remember { IslandSupport.isXiaomiPhone() }
    val islandSupported = remember { IslandSupport.isSupported(context) }
    var islandOn by remember { mutableStateOf(AppSettings.islandEnabled) }
    var islandAccent by remember { mutableStateOf(AppSettings.islandAccent) }
    var islandStyle by remember { mutableStateOf(AppSettings.islandStyle) }
    var islandGlow by remember { mutableStateOf(AppSettings.islandGlow) }
    var islandShowSize by remember { mutableStateOf(AppSettings.islandShowSize) }
    var islandPreviewNote by remember { mutableStateOf<String?>(null) }
    val islandControls = islandXiaomi && islandOn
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

    fun installUpdate(info: UpdateInfo) {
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
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        NdHeader(title = "Settings", subtitle = "NearDrop Lite · V${BuildConfig.VERSION_NAME}")
        Spacer(Modifier.height(18.dp))

        LiteSection("This phone") {
            NdTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = "Phone name",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NdButton(
                    onClick = {
                        store.thisDeviceName = name
                        name = store.thisDeviceName
                        nameStatus = "Saved"
                    },
                    style = NdButtonStyle.Primary,
                    height = 46.dp,
                ) {
                    Text("Save name", style = MaterialTheme.typography.labelMediumEmphasized)
                }
                if (nameStatus != null) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        nameStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }

        LiteSection("Known devices") {
            if (devices.isEmpty()) {
                Text(
                    "No known device yet. Add a nearby PC or phone to send files without scanning again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            devices.forEach { device ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NdIconBadge(
                        size = 38.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        DeviceKindGlyph(
                            kind = if (device.kind == "android") 1 else 0,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            device.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            (if (device.kind == "android") "Android phone · " else "PC · ") + "${device.host}:${device.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    NdButton(
                        onClick = {
                            store.removeDevice(device.id)
                            onDevicesChanged(store.destinations())
                            deviceTick++
                        },
                        style = NdButtonStyle.Text,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (!showAddDevice) {
                NdButton(
                    onClick = { showAddDevice = true },
                    style = NdButtonStyle.Outlined,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add device", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }

        LiteSection("Trusted devices · Whitelist") {
            Text(
                "Trusted devices can send files to this phone without asking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (trustedList.isEmpty()) {
                Text(
                    "No trusted device yet. Tap Always trust on a request, or Trust in Add device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trustedList.forEach { device ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            device.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            (if (device.kind == "android") "Android phone" else "PC") + " · Trusted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    NdButton(
                        onClick = {
                            store.untrust(device.id)
                            deviceTick++
                        },
                        style = NdButtonStyle.Tonal,
                        height = 38.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text("Untrust", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    Spacer(Modifier.width(6.dp))
                    NdButton(
                        onClick = {
                            store.block(device)
                            onDevicesChanged(store.destinations())
                            deviceTick++
                        },
                        style = NdButtonStyle.Outlined,
                        height = 38.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text("Block", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
            }
        }

        LiteSection("Blocked devices · Blacklist") {
            Text(
                "Incoming transfers from blocked devices are refused.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (blockedList.isEmpty()) {
                Text(
                    "No blocked device. Use Block on a request or in Add device to refuse a device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            blockedList.forEach { device ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            device.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            (if (device.kind == "android") "Android phone" else "PC") + " · Blocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    NdButton(
                        onClick = {
                            store.unblock(device.id)
                            deviceTick++
                        },
                        style = NdButtonStyle.Tonal,
                        height = 38.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text("Unblock", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
            }
        }

        LiteSection("Background receive") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Background mode",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Keep ready to receive files from nearby phones while NearDrop Lite is away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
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
            Spacer(Modifier.height(10.dp))
            NdButton(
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
                style = NdButtonStyle.Outlined,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Battery optimization settings", style = MaterialTheme.typography.labelMediumEmphasized)
            }
            Spacer(Modifier.height(8.dp))
            NdButton(
                onClick = { AppUpdater.openInstallPermissionSettings(context) },
                style = NdButtonStyle.Outlined,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Allow installing updates", style = MaterialTheme.typography.labelMediumEmphasized)
            }
        }

        LiteSection("Miscellaneous") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Hyper Island",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (islandXiaomi) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    )
                    Text(
                        when {
                            !islandXiaomi -> "Only on Xiaomi phones with HyperOS 3."
                            !islandSupported -> "Needs HyperOS 3 with Hyper Island and the Show in status bar permission for NearDrop."
                            islandOn -> "Show requests, receive progress and arrivals in the Hyper Island."
                            else -> "Off. NearDrop uses standard Android notifications."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (islandXiaomi) 1f else 0.5f),
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
                    checked = islandXiaomi && islandOn,
                    enabled = islandXiaomi,
                    onCheckedChange = { enabled ->
                        if (islandXiaomi) {
                            islandOn = enabled
                            AppSettings.setIslandEnabled(context, enabled)
                            islandPreviewNote = null
                        }
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            NdButton(
                onClick = {
                    islandPreviewNote = when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED ->
                            "Allow notifications for NearDrop Lite to see the preview."
                        !IslandSupport.canPostNotifications(context) ->
                            "Turn on notifications for NearDrop Lite to see the preview."
                        IslandSupport.showPreview(context) -> "Preview sent. Check the status bar."
                        else -> "Hyper Island is not available on this phone right now."
                    }
                },
                enabled = islandControls && islandSupported,
                style = NdButtonStyle.Tonal,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview island", style = MaterialTheme.typography.labelMediumEmphasized)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                islandPreviewNote
                    ?: "Sends a sample transfer request with these settings that only closes the preview.",
                style = MaterialTheme.typography.bodySmall,
                color = if (islandPreviewNote != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Accent color",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = if (islandControls) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(8.dp))
            IslandAccentRow(
                selectedId = islandAccent,
                enabled = islandControls,
                onSelect = { accent ->
                    islandAccent = accent.id
                    AppSettings.setIslandAccent(context, accent.id)
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                IslandSupport.accent(islandAccent).label,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = if (islandControls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Pill style",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = if (islandControls) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(8.dp))
            IslandStyleGroup(
                selected = islandStyle,
                enabled = islandControls,
                onSelect = { next ->
                    islandStyle = next
                    AppSettings.setIslandStyle(context, next)
                },
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Accent border",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (islandControls) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    )
                    Text(
                        "Colored outline around the island in the accent color.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (islandControls) 1f else 0.5f),
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
                    checked = islandGlow,
                    enabled = islandControls,
                    onCheckedChange = { enabled ->
                        if (islandControls) {
                            islandGlow = enabled
                            AppSettings.setIslandGlow(context, enabled)
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Show file size",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (islandControls) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    )
                    Text(
                        "Add the total size next to the sender name in the island.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (islandControls) 1f else 0.5f),
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
                    checked = islandShowSize,
                    enabled = islandControls,
                    onCheckedChange = { enabled ->
                        if (islandControls) {
                            islandShowSize = enabled
                            AppSettings.setIslandShowSize(context, enabled)
                        }
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "More Island options in NearDrop Settings → Miscellaneous.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LiteSection("Updates") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Receive Beta Version",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Also get beta releases, which may be unstable or crash.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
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
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Update Automatically",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Download new releases in the background and install them next time you open NearDrop Lite.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                NdSwitch(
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
            Spacer(Modifier.height(12.dp))
            NdTag(text = "NearDrop Lite V${BuildConfig.VERSION_NAME}")
            Spacer(Modifier.height(10.dp))
            when (val state = updateState) {
                UpdateState.Idle, UpdateState.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NdLoadingIndicator(modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Checking for updates…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is UpdateState.UpToDate -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "You have the latest version.",
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    NdButton(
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
                        style = NdButtonStyle.Outlined,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check again", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                is UpdateState.Available -> {
                    val size = state.info.downloadLabel?.let { " (Download: $it)" } ?: ""
                    Text(
                        "Update available: V${state.info.version}$size. You have V${BuildConfig.VERSION_NAME}.",
                        style = MaterialTheme.typography.bodyMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.info.notes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            state.info.notes.take(1200),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 12,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    NdButton(
                        onClick = { installUpdate(state.info) },
                        style = NdButtonStyle.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download & Install", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
                is UpdateState.Downloading -> {
                    Text(
                        if (state.progress >= 0f) "Downloading… ${(state.progress * 100).toInt()}%"
                        else "Downloading…",
                        style = MaterialTheme.typography.bodyMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (state.progress >= 0f) {
                        NdProgress(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        NdWavyLoading(modifier = Modifier.fillMaxWidth())
                    }
                }
                is UpdateState.Ready -> {
                    Text(
                        updateNote ?: "Downloaded. Open the installer if it did not open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    NdButton(
                        onClick = {
                            if (AppUpdater.installApk(context, state.file)) {
                                updateNote = null
                            } else {
                                updateNote = "Allow installs from NearDrop Lite, then tap Install again."
                            }
                        },
                        style = NdButtonStyle.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Install", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                    Spacer(Modifier.height(8.dp))
                    NdButton(
                        onClick = { AppUpdater.openInstallPermissionSettings(context) },
                        style = NdButtonStyle.Outlined,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Allow installing updates", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                is UpdateState.Error -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    NdButton(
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
                        style = NdButtonStyle.Outlined,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Try again", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
            }
        }

        LiteSection("About") {
            Text(
                "NearDrop Lite mode · V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Every NearDrop feature in a lighter Material 3 Expressive interface without the extra animations. Same app, same local Wi-Fi transfers, no account, no cloud, no cable.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            NdButton(
                onClick = { confirmSwitch = true },
                style = NdButtonStyle.Outlined,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Switch to NearDrop", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "NearDrop switches to the full Material 3 Expressive interface with animations. Your phone name, trusted devices and settings stay on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showAddDevice) {
        AddDeviceSheet(
            knownDevices = remember(deviceTick, showAddDevice) { store.devices() },
            onDismiss = { showAddDevice = false },
            onAdd = { device ->
                store.saveDestination(device)
                onDevicesChanged(store.destinations())
                deviceTick++
            },
            onTrust = { device ->
                store.trust(device)
                deviceTick++
            },
            onBlock = { device ->
                store.block(device)
                onDevicesChanged(store.destinations())
                deviceTick++
            },
        )
    }

    if (confirmSwitch) {
        AlertDialog(
            onDismissRequest = { confirmSwitch = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                NdIconBadge(
                    size = 44.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            },
            title = {
                Text(
                    "Switch to NearDrop?",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    "The whole app switches to the full Material 3 Expressive interface with animations. Your phone name, trusted devices and settings stay on this phone. You can switch back from Settings → About.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                NdButton(
                    onClick = {
                        confirmSwitch = false
                        LiteMode.apply(context, false)
                    },
                    style = NdButtonStyle.Primary,
                    height = 44.dp,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Text("Switch", style = MaterialTheme.typography.labelMediumEmphasized)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSwitch = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun LiteSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    NdSectionLabel(
        text = title,
        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
    )
    NdCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(16.dp),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        content = content,
    )
}
