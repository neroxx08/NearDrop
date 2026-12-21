package dev.neroxx08.neardrop.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.R
import dev.neroxx08.neardrop.ShareActivity
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.IncomingRequest
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.net.TransferProgress
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.transfer.TransferManager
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
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.ui.m3.PulsingDot
import dev.neroxx08.neardrop.ui.m3.RippleDots
import dev.neroxx08.neardrop.ui.m3.formatBytes
import dev.neroxx08.neardrop.ui.m3.formatRelativeTime
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.Changelog
import dev.neroxx08.neardrop.util.DeviceCapabilitiesDetector
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.ImageLoader
import dev.neroxx08.neardrop.util.UpdateInfo
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAB_SEND = 0
private const val TAB_RECEIVE = 1
private const val TAB_DEVICE = 2
private const val TAB_SETTINGS = 3
private data class AppTab(val index: Int, val label: String, val icon: ImageVector)

private val APP_TABS = listOf(
    AppTab(TAB_SEND, "Send", Icons.Rounded.Upload),
    AppTab(TAB_RECEIVE, "Receive", Icons.Rounded.Download),
    AppTab(TAB_SETTINGS, "Settings", Icons.Rounded.Settings),
)

// Experimental tab: only added to the bar when the "device_tab" experiment is on.
private val DEVICE_TAB = AppTab(TAB_DEVICE, "Device", Icons.Rounded.Devices)

/** How the Send tab hands files over: NFC tap between phones, or local Wi-Fi / PC. */
enum class SendMode(val id: String, val label: String) {
    TapToShare("tap", "Tap-to-share"),
    Local("local", "Local");

    companion object {
        fun fromId(id: String?): SendMode = entries.firstOrNull { it.id == id } ?: TapToShare
    }
}

/** Device picked from the Local device menu: a known/trusted PC or a nearby phone. */
sealed interface LocalChoice {
    data class Pc(val device: Device) : LocalChoice
    data class Android(val phone: DiscoveredPc) : LocalChoice
}

/**
 * Main app: Material 3 Expressive shell with three tabs (Send, Receive, Settings)
 * and direct in-app file sending. Device management lives inside Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    store: DeviceStore,
    onPreview: () -> Unit,
    openReceiveSignal: Int = 0,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(TAB_SEND) }
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.destinations()) } }
    val trustedDevices = remember { mutableStateListOf<Device>().apply { addAll(store.trusted()) } }
    val blockedDevices = remember { mutableStateListOf<Device>().apply { addAll(store.blocked()) } }
    var destinationId by remember {
        mutableStateOf(store.destinationId ?: store.destinations().firstOrNull()?.id)
    }
    val destination = devices.firstOrNull { it.id == destinationId } ?: devices.firstOrNull()

    fun refreshDeviceLists() {
        devices.clear()
        devices.addAll(store.destinations())
        trustedDevices.clear()
        trustedDevices.addAll(store.trusted())
        blockedDevices.clear()
        blockedDevices.addAll(store.blocked())
        if (destinationId != null && devices.none { it.id == destinationId }) {
            destinationId = devices.firstOrNull()?.id
            store.destinationId = destinationId
        }
    }

    var deviceName by remember { mutableStateOf(store.thisDeviceName) }
    var showAddDevice by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Device?>(null) }
    var deleteTarget by remember { mutableStateOf<Device?>(null) }
    var sendFiles by remember { mutableStateOf<List<Uri>?>(null) }
    var pickedFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var sendMode by remember { mutableStateOf(SendMode.Local) }
    var prepareArmed by remember { mutableStateOf(true) }
    var shareBurst by remember { mutableStateOf(false) }
    var burstUp by remember { mutableStateOf(false) }
    var burstDestination by remember { mutableStateOf<String?>(null) }
    var burstFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showLocalDevices by remember { mutableStateOf(false) }
    var flowAndroid by remember { mutableStateOf<DiscoveredPc?>(null) }
    var flowUnpairedPc by remember { mutableStateOf<Device?>(null) }
    val burstProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var showWhatsNew by remember { mutableStateOf(AppSettings.shouldShowWhatsNew()) }
    var showGetStarted by remember { mutableStateOf(false) }
    var showDeviceCheck by remember { mutableStateOf(!AppSettings.deviceCheckDone) }
    var showWifiDirect by remember { mutableStateOf(false) }
    var showTransferQueue by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }
    var settingsPanel by remember { mutableStateOf<SettingsPanel?>(null) }
    val transfer = remember { HttpTransferService(context.applicationContext) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    // Experimental features (Labs): first screen composed -> clear the crash guard,
    // then refresh the remote kill switch (experiments.json) in the background.
    LaunchedEffect(Unit) {
        TransferManager.init(context)
        Experiments.markHealthy(context)
        Experiments.refreshRemote(context)
    }
    val queueCount = TransferManager.items.size
    val deviceTabOn = Experiments.isOn(Experiments.DEVICE_TAB)
    val appTabs = if (deviceTabOn) {
        listOf(APP_TABS[0], APP_TABS[1], DEVICE_TAB, APP_TABS[2])
    } else {
        APP_TABS
    }
    LaunchedEffect(deviceTabOn) {
        if (!deviceTabOn && tab == TAB_DEVICE) tab = TAB_SETTINGS
    }

    // Arrival feedback lives here, not in the Receive tab: switching tabs must
    // never replay the vibration or the animation for an old file.
    val appLifecycleOwner = LocalLifecycleOwner.current
    var appResumed by remember {
        mutableStateOf(appLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(appLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    appResumed = true
                    AndroidReceiver.setDiscoverable(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    appResumed = false
                    AndroidReceiver.setDiscoverable(false)
                }
                else -> Unit
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        // Discoverable as soon as NearDrop is open, on any tab (not only Receive).
        AndroidReceiver.setDiscoverable(
            appLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
        )
        onDispose {
            appLifecycleOwner.lifecycle.removeObserver(observer)
            AndroidReceiver.setDiscoverable(false)
        }
    }
    // Start the local receiver at app open so other devices can see this phone right away.
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context) }

    // "Ready to receive…" on the PC: while this phone is on Send -> Local with
    // a PC selected, send a heartbeat every 2 s; stop when the PC is
    // deselected, another target is used, the app is paused or the send starts.
    LaunchedEffect(tab, sendMode) {
        if (tab == TAB_SEND && sendMode == SendMode.Local) prepareArmed = true
    }
    val prepareOn = tab == TAB_SEND && sendMode == SendMode.Local && destination != null &&
        prepareArmed && appResumed && sendFiles == null && !shareBurst && flowAndroid == null &&
        !showLocalDevices && !showWhatsNew && !showDevices && settingsPanel == null &&
        !showAddDevice && renameTarget == null && deleteTarget == null
    val prepareDevice = destination
    LaunchedEffect(prepareOn, prepareDevice?.id, prepareDevice?.host, prepareDevice?.port, prepareDevice?.token) {
        val dev = prepareDevice
        if (!prepareOn || dev == null) return@LaunchedEffect
        val phoneId = store.phoneId
        withContext(Dispatchers.IO) { NearDropClient.prepare(dev, phoneId, true) }
        try {
            while (true) {
                delay(2000)
                withContext(Dispatchers.IO) { NearDropClient.prepare(dev, phoneId, true) }
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { NearDropClient.prepare(dev, phoneId, false) }
        }
    }

    val receivedList = AndroidReceiver.received
    var lastReceivedCount by remember { mutableIntStateOf(receivedList.size) }
    var freshReceivedId by remember { mutableStateOf<String?>(null) }
    var arrivalId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(receivedList.size) {
        val size = receivedList.size
        if (size > lastReceivedCount) {
            lastReceivedCount = size
            if (appResumed) {
                val newest = receivedList.firstOrNull()
                if (newest != null) {
                    freshReceivedId = newest.id
                    arrivalId = newest.id
                    haptics.success()
                }
            }
        } else if (size < lastReceivedCount) {
            lastReceivedCount = size
        }
    }
    LaunchedEffect(freshReceivedId) {
        val id = freshReceivedId ?: return@LaunchedEffect
        delay(1500)
        if (freshReceivedId == id) freshReceivedId = null
    }

    // A tap on a file-received or background notification opens the Receive tab.
    LaunchedEffect(openReceiveSignal) {
        if (openReceiveSignal > 0) {
            tab = TAB_RECEIVE
            settingsPanel = null
            showDevices = false
            showAddDevice = false
            renameTarget = null
            deleteTarget = null
            sendFiles = null
        }
    }

    // Check GitHub at app open and when the beta channel changes: no toast,
    // Settings shows a red dot when a newer release exists.
    LaunchedEffect(AppSettings.updateBeta) {
        while (showWhatsNew) delay(200)
        delay(600)
        val result = AppUpdater.checkForUpdates(
            BuildConfig.VERSION_NAME,
            includePrerelease = AppSettings.updateBeta,
        )
        availableUpdate = (result as? UpdateState.Available)?.info
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            haptics.select()
            // "Add more files" adds to the selection instead of replacing it.
            pickedFiles = (pickedFiles + uris).distinct()
        }
    }

    val tapShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        // Backing out of tap-to-share keeps the picked files; a sent share clears them.
        if (result.resultCode == android.app.Activity.RESULT_OK) pickedFiles = emptyList()
    }

    fun chooseDestination(device: Device) {
        store.saveDestination(device)
        destinationId = device.id
        refreshDeviceLists()
    }

    fun removeDevice(device: Device) {
        store.removeDevice(device.id)
        refreshDeviceLists()
        deleteTarget = null
    }

    fun renameDevice(device: Device, name: String) {
        store.rename(device.id, name.take(32))
        refreshDeviceLists()
        renameTarget = null
    }

    fun trustDevice(device: Device) {
        store.trust(device)
        refreshDeviceLists()
    }

    fun blockDevice(device: Device) {
        store.block(device)
        refreshDeviceLists()
    }

    fun untrustDevice(device: Device) {
        store.untrust(device.id)
        refreshDeviceLists()
    }

    fun unblockDevice(device: Device) {
        store.unblock(device.id)
        refreshDeviceLists()
    }

    fun startLocalSend(choice: LocalChoice) {
        if (pickedFiles.isEmpty() || shareBurst) return
        prepareArmed = false
        val filesToShare = pickedFiles
        val targetName = when (choice) {
            is LocalChoice.Pc -> choice.device.name
            is LocalChoice.Android -> choice.phone.name
        }
        haptics.select()
        burstUp = true
        burstDestination = targetName
        burstFiles = filesToShare
        shareBurst = true
        scope.launch {
            haptics.sendStart()
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            )
            shareBurst = false
            burstUp = false
            burstDestination = null
            when (choice) {
                is LocalChoice.Pc -> {
                    chooseDestination(choice.device)
                    flowUnpairedPc = choice.device
                    flowAndroid = null
                }
                is LocalChoice.Android -> {
                    flowUnpairedPc = null
                    flowAndroid = choice.phone
                }
            }
            sendFiles = filesToShare
        }
    }

    LaunchedEffect(showDevices, showLocalDevices, showAddDevice, sendFiles, AndroidReceiver.pendingRequests.size) {
        refreshDeviceLists()
    }

    val wifiDirectHardware = remember { DeviceCapabilitiesDetector.hasWifiDirect(context) }
    val overlayOpen = showWhatsNew || showGetStarted || showDeviceCheck || showWifiDirect || showDevices || sendFiles != null ||
        showLocalDevices || settingsPanel != null || showAddDevice || showTransferQueue ||
        renameTarget != null || deleteTarget != null

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuroraBackground(modifier = Modifier.fillMaxSize())
            BackHandler(enabled = settingsPanel != null) { settingsPanel = null }
            BackHandler(enabled = showTransferQueue) { showTransferQueue = false }

            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    if (!AppSettings.tabAnimations || AppSettings.reduceMotion) {
                        fadeIn(tween(130)) togetherWith fadeOut(tween(100))
                    } else {
                        (
                            fadeIn(tween(240)) +
                                slideInHorizontally(tween(320)) { it / 10 * dir } +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(320))
                            ) togetherWith (
                            fadeOut(tween(180)) +
                                slideOutHorizontally(tween(220)) { -it / 14 * dir } +
                                scaleOut(targetScale = 0.985f, animationSpec = tween(220))
                            )
                    }
                },
                label = "tab-content",
                modifier = Modifier.fillMaxSize(),
            ) { currentTab ->
                when (currentTab) {
                    TAB_SEND -> SendTab(
                        mode = sendMode,
                        onModeChange = { sendMode = it },
                        files = pickedFiles,
                        destination = destination,
                        haptics = haptics,
                        onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                        onClearFiles = { pickedFiles = emptyList() },
                        onOpenDevices = { showLocalDevices = true },
                        wifiDirectOn = Experiments.isOn(Experiments.WIFI_DIRECT) && wifiDirectHardware,
                        onOpenWifiDirect = { showWifiDirect = true },
                        queueCount = queueCount,
                        onOpenQueue = { showTransferQueue = true },
                        onSend = {
                            val dest = destination
                            if (pickedFiles.isNotEmpty() && !shareBurst) {
                                if (dest != null) {
                                    startLocalSend(LocalChoice.Pc(dest))
                                } else {
                                    haptics.click()
                                    showLocalDevices = true
                                }
                            }
                        },
                        onShare = {
                            if (pickedFiles.isNotEmpty() && !shareBurst) {
                                haptics.select()
                                val intent = Intent(context, ShareActivity::class.java).apply {
                                    action = Intent.ACTION_SEND_MULTIPLE
                                    type = "*/*"
                                    putParcelableArrayListExtra(
                                        Intent.EXTRA_STREAM,
                                        ArrayList(pickedFiles),
                                    )
                                    putExtra(ShareActivity.EXTRA_IN_APP, true)
                                    putExtra(ShareActivity.EXTRA_MODE, SendMode.TapToShare.id)
                                }
                                tapShareLauncher.launch(intent)
                            }
                        },
                    )
                    TAB_RECEIVE -> ReceiveTab(
                        freshId = freshReceivedId,
                        onRequestsChanged = { refreshDeviceLists() },
                    )
                    TAB_DEVICE -> DevicePreviewTab(
                        trustedDevices = trustedDevices,
                        blockedDevices = blockedDevices,
                        haptics = haptics,
                        onUntrust = { device -> untrustDevice(device) },
                        onBlock = { device -> blockDevice(device) },
                        onUnblock = { device -> unblockDevice(device) },
                    )
                    else -> SettingsTab(
                        openPanel = settingsPanel,
                        onOpenPanel = { settingsPanel = it },
                        onOpenDevices = { showDevices = true },
                        onPreviewAnimation = {
                            context.startActivity(
                                Intent(context, ShareActivity::class.java)
                                    .putExtra(ShareActivity.EXTRA_DEMO, true),
                            )
                        },
                        availableUpdateVersion = availableUpdate?.let { info ->
                            val size = info.downloadLabel
                            if (size != null) "V${info.version} · $size" else "V${info.version}"
                        },
                    )
                }
            }

            // Material 3 Expressive navigation bar. A soft scrim keeps the bar
            // readable over the scrolling content.
            if (!showDevices) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.82f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(top = 14.dp, bottom = 10.dp),
                ) {
                    // Draggable Material 3 Expressive tab selector: drag the pill
                    // or tap a tab. Replaces the old navigation bar.
                    NdSwipeTabs(
                        options = appTabs,
                        selected = appTabs.firstOrNull { it.index == tab } ?: appTabs.last(),
                        onSelected = { target -> tab = target.index },
                        modifier = Modifier.fillMaxWidth(),
                        height = 72.dp,
                        inset = 6.dp,
                        showIndicator = false,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        onTick = { haptics.tick() },
                        onConfirm = { haptics.select() },
                    ) { item, _ ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Devices management: opened from Settings.
            AnimatedVisibility(
                visible = showDevices,
                enter = fadeIn(tween(220)) +
                    slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 10 } +
                    scaleIn(initialScale = 0.97f, animationSpec = tween(360)),
                exit = fadeOut(tween(170)) +
                    slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 14 } +
                    scaleOut(targetScale = 0.97f, animationSpec = tween(220)),
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DevicesTab(
                        deviceName = deviceName,
                        onDeviceNameChange = {
                            deviceName = it.take(32)
                            store.thisDeviceName = it
                        },
                        devices = devices,
                        trustedDevices = trustedDevices,
                        blockedDevices = blockedDevices,
                        destinationId = destination?.id,
                        haptics = haptics,
                        onSelect = { device ->
                            haptics.select()
                            chooseDestination(device)
                        },
                        onRename = { device -> renameTarget = device },
                        onDelete = { device -> deleteTarget = device },
                        onTrust = { device -> trustDevice(device) },
                        onBlock = { device -> blockDevice(device) },
                        onUntrust = { device -> untrustDevice(device) },
                        onUnblock = { device -> unblockDevice(device) },
                        onAddDevice = { showAddDevice = true },
                        onBack = { showDevices = false },
                    )
                }
            }

            // Settings pages: full pages above the tab bar, with a back button.
            settingsPanel?.let { panel ->
                when (panel) {
                    SettingsPanel.Personalization -> PersonalizationSettingsPage(
                        onBack = { settingsPanel = null },
                        onPreviewAnimation = {
                            context.startActivity(
                                Intent(context, ShareActivity::class.java)
                                    .putExtra(ShareActivity.EXTRA_DEMO, true),
                            )
                        },
                    )
                    SettingsPanel.Performance -> PerformanceSettingsPage(
                        onBack = { settingsPanel = null },
                    )
                    SettingsPanel.StatusCapabilities -> StatusCapabilitiesPage(
                        onBack = { settingsPanel = null },
                    )
                    SettingsPanel.Island -> IslandSettingsPage(
                        onBack = { settingsPanel = null },
                    )
                    SettingsPanel.Experimental -> ExperimentalSettingsPage(
                        onBack = { settingsPanel = null },
                    )
                    SettingsPanel.Data -> DataSettingsPage(
                        onBack = {
                            settingsPanel = null
                            refreshDeviceLists()
                        },
                    )
                    SettingsPanel.About -> AboutSettingsPage(
                        onBack = { settingsPanel = null },
                    )
                }
            }

            if (showDeviceCheck) {
                DeviceCheckSheet(
                    onDone = {
                        showDeviceCheck = false
                        if (!AppSettings.onboarded) showGetStarted = true
                    },
                )
            }

            if (showGetStarted) {
                GetStartedSheet(onDismiss = { showGetStarted = false })
            }

            if (showWifiDirect) {
                WifiDirectSheet(onDismiss = { showWifiDirect = false })
            }

            if (showTransferQueue) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TransferQueuePage(onBack = { showTransferQueue = false })
                }
            }

            if (showAddDevice) {
                AddDeviceSheet(
                    knownDevices = (devices + trustedDevices + blockedDevices).distinctBy { it.id },
                    onDismiss = { showAddDevice = false },
                    onAdd = { device ->
                        chooseDestination(device)
                        prepareArmed = true
                        refreshDeviceLists()
                    },
                    onTrust = { device -> trustDevice(device) },
                    onBlock = { device -> blockDevice(device) },
                )
            }

            renameTarget?.let { device ->
                RenameDeviceSheet(
                    device = device,
                    onRename = { name -> renameDevice(device, name) },
                    onDismiss = { renameTarget = null },
                )
            }

            deleteTarget?.let { device ->
                ConfirmSheet(
                    title = "Remove device?",
                    text = "“${device.name}” will be forgotten on this phone. You can add or trust it again later.",
                    confirmLabel = "Remove",
                    onConfirm = { removeDevice(device) },
                    onDismiss = { deleteTarget = null },
                )
            }

            if (showLocalDevices) {
                LocalDeviceSheet(
                    pcs = devices,
                    blockedIds = blockedDevices.map { it.id }.toSet(),
                    haptics = haptics,
                    onRefreshKnown = { fresh ->
                        fresh.forEach { pc -> store.remember(pc.toDevice()) }
                        refreshDeviceLists()
                    },
                    onDismiss = { showLocalDevices = false },
                    onPick = { choice ->
                        showLocalDevices = false
                        when (choice) {
                            is LocalChoice.Pc -> {
                                chooseDestination(choice.device)
                                prepareArmed = true
                            }
                            is LocalChoice.Android -> prepareArmed = false
                        }
                        startLocalSend(choice)
                    },
                )
            }

            sendFiles?.let { files ->
                SendFlowScreen(
                    files = files,
                    destination = flowUnpairedPc ?: destination,
                    devices = devices,
                    store = store,
                    transfer = transfer,
                    haptics = haptics,
                    initialAndroid = flowAndroid,
                    autoStart = true,
                    onChoosePc = { device -> chooseDestination(device) },
                    onClose = {
                        sendFiles = null
                        flowAndroid = null
                        flowUnpairedPc = null
                        pickedFiles = emptyList()
                    },
                    onSent = { },
                )
            }

            AnimatedVisibility(
                visible = showWhatsNew,
                enter = fadeIn(tween(260)) + slideInVertically(tween(340)) { it / 12 },
                exit = fadeOut(tween(180)),
            ) {
                val note = Changelog.current() ?: Changelog.releases.first()
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    WhatsNewScreen(
                        note = note,
                        onOk = {
                            AppSettings.markVersionSeen(context)
                            showWhatsNew = false
                        },
                    )
                }
            }

            // When files are sent, stars and light fill the screen while the files leave.
            if (shareBurst) {
                ShareBurstOverlay(
                    progress = burstProgress.value,
                    files = burstFiles,
                    fileCount = burstFiles.size,
                    destination = burstDestination,
                    up = burstUp,
                )
            }

            // A file just landed: it is ejected from the top light and its stars.
            val arrival = arrivalId?.let { id -> receivedList.firstOrNull { it.id == id } }
            if (arrival != null) {
                key(arrival.id) {
                    ReceiveArrivalOverlay(
                        itemId = arrival.id,
                        onDone = { if (arrivalId == arrival.id) arrivalId = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiveTab(freshId: String? = null, onRequestsChanged: () -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context) }
    val received = AndroidReceiver.received
    val pending = AndroidReceiver.pendingRequests
    val receiving = AndroidReceiver.transfer
    val flash by animateFloatAsState(
        targetValue = if (freshId != null) 0.55f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "receive-flash",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        // Stars leave the top light and fall toward the bottom, as if coming into the phone.
        TopSuctionLight(
            intensity = 0.6f + flash,
            modifier = Modifier.fillMaxSize(),
            reverse = true,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 132.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().rememberEnter()) {
                NdHeader(
                    title = "Receive",
                    subtitle = "Get files from your PC or another Android phone.",
                    center = true,
                )
            }
            pending.forEach { request ->
                key(request.id) {
                    PendingRequestCard(
                        request = request,
                        onResolved = onRequestsChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                            .rememberEnter(slide = 12.dp, startScale = 0.98f),
                    )
                }
            }
            if (receiving.active) {
                ReceivingCard(
                    progress = receiving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .rememberEnter(slide = 12.dp, startScale = 0.98f),
                )
            }
            if (received.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp)
                        .rememberEnter(delayMillis = 130),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BrandMark(size = 96.dp)
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = "Waiting to receive",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Files and photos sent from your PC or another NearDrop phone will appear here. Keep both devices on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(18.dp))
                    val receiverReady = AndroidReceiver.listening
                    val nfcReady = remember {
                        runCatching { android.nfc.NfcAdapter.getDefaultAdapter(context)?.isEnabled == true }
                            .getOrDefault(false)
                    }
                    Row(
                        modifier = Modifier.rememberEnter(delayMillis = 220),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NdTag(
                            text = if (receiverReady) "Visible on Wi-Fi" else "Receiver starting…",
                            containerColor = if (receiverReady) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (receiverReady) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        NdTag(text = if (nfcReady) "NFC tap ready" else "NFC off")
                    }
                }
            } else {
                Spacer(Modifier.height(26.dp))
                NdSectionLabel("RECEIVED")
                Spacer(Modifier.height(10.dp))
                received.forEach { item ->
                    key(item.id) {
                        ReceivedCard(
                            item = item,
                            fresh = item.id == freshId,
                            onOpen = { openReceivedItem(context, item) },
                            onDismiss = { AndroidReceiver.dismiss(item.id) },
                            onDelete = { AndroidReceiver.deleteFromDevice(context, item.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    request: IncomingRequest,
    onResolved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    NdCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ) {
                Text(
                    text = "?",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NearDrop request",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    text = request.fromName + " wants to send " +
                        if (request.files == 1) "1 file" else "${request.files} files",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = buildString {
                if (request.firstFile.isNotBlank()) append(request.firstFile)
                if (request.bytes > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(formatBytes(request.bytes))
                }
            }.ifBlank { "New device" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.success()
                    AndroidReceiver.resolveRequest(request.id, "once")
                    onResolved()
                },
                style = NdButtonStyle.Primary,
                height = 46.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Allow once", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
            }
            NdButton(
                onClick = {
                    haptics.select()
                    AndroidReceiver.resolveRequest(request.id, "trust")
                    onResolved()
                },
                style = NdButtonStyle.Tonal,
                height = 46.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Always trust", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
            }
            NdButton(
                onClick = {
                    haptics.tick()
                    AndroidReceiver.resolveRequest(request.id, "deny")
                    onResolved()
                },
                style = NdButtonStyle.Outlined,
                height = 46.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Deny", maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
            }
        }
        // Block is only offered after more than 3 requests from the same device in 5 minutes.
        if (request.canBlock) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Sent ${request.recent} requests in 5 minutes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(8.dp))
            NdButton(
                onClick = {
                    haptics.error()
                    AndroidReceiver.resolveRequest(request.id, "block")
                    onResolved()
                },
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

@Composable
private fun ReceivingCard(
    progress: TransferProgress,
    modifier: Modifier = Modifier,
) {
    val percent = progress.percent.roundToInt().coerceIn(0, 100)
    NdCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Receiving… $percent%",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    text = progress.file.ifBlank { "Incoming file" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (progress.speed > 0) {
                NdTag(
                    text = formatSpeedText(progress.speed),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        NdProgress(
            progress = { progress.percent.coerceIn(0f, 100f) / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (progress.size > 0) {
                    "${formatBytes(progress.received)} / ${formatBytes(progress.size)}"
                } else {
                    formatBytes(progress.received)
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (progress.from.isNotBlank()) {
                Text(
                    text = "from ${progress.from}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun formatSpeedText(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val kb = bytesPerSec / 1024.0
    return when {
        kb >= 1024 -> String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
        kb >= 1 -> String.format(Locale.US, "%.0f KB/s", kb)
        else -> "$bytesPerSec B/s"
    }
}

@Composable
private fun ReceivedCard(
    item: ReceivedItem,
    fresh: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val trayPx = with(density) { 116.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val enter = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (fresh) enter.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = 260f))
    }
    val open = offset.value != 0f
    val shape = MaterialTheme.shapes.largeIncreased
    Box(
        modifier = modifier
            .graphicsLayer {
                val p = enter.value.coerceIn(0f, 1f)
                translationY = (1f - p) * -40.dp.toPx()
                alpha = p
                val s = 0.90f + 0.10f * p
                scaleX = s
                scaleY = s
            }
            .clip(shape),
    ) {
        // Icon actions behind the card: swipe left or right to reveal them.
        if (open) {
            val direction = if (offset.value < 0f) 1f else -1f
            val reveal = (abs(offset.value) / trayPx).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = if (direction > 0f) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.graphicsLayer { alpha = reveal },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.select()
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Dismiss")
                    }
                    FilledTonalIconButton(
                        onClick = {
                            haptics.longPress()
                            onDelete()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete from device",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offset.value }
                .clip(shape)
                .then(
                    Modifier.androidxPointerDrag(item.id, trayPx, offset, scope, haptics),
                ),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    val preview = item.preview
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Text(
                            text = item.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOfNotNull(
                            formatBytes(item.size),
                            item.from.takeIf { it.isNotBlank() }?.let { "from $it" },
                            formatRelativeTime(item.at).takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (item.savedToGallery) "Saved on this phone (Gallery or Downloads/NearDrop)" else "Saved to Downloads/NearDrop",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        onOpen()
                    },
                    style = NdButtonStyle.Tonal,
                    height = 38.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text("Open", style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
                }
            }
        }
    }
}

/** Opens a received file with the app that handles its type. */
private fun openReceivedItem(context: android.content.Context, item: ReceivedItem) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mime.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/** Swipe gesture helper for received cards. */
private fun Modifier.androidxPointerDrag(
    id: String,
    trayPx: Float,
    offset: Animatable<Float, *>,
    scope: kotlinx.coroutines.CoroutineScope,
    haptics: Haptics,
): Modifier = this.then(
    Modifier.run {
        pointerInputDrag(id, trayPx, offset, scope, haptics)
    },
)

private fun Modifier.pointerInputDrag(
    id: String,
    trayPx: Float,
    offset: Animatable<Float, *>,
    scope: kotlinx.coroutines.CoroutineScope,
    haptics: Haptics,
): Modifier = this.then(
    pointerInput(id, trayPx) {
        detectHorizontalDragGestures(
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                val next = (offset.value + dragAmount).coerceIn(-trayPx, trayPx)
                scope.launch { offset.snapTo(next) }
            },
            onDragEnd = {
                val target = when {
                    offset.value <= -trayPx * 0.36f -> -trayPx
                    offset.value >= trayPx * 0.36f -> trayPx
                    else -> 0f
                }
                if (target != 0f) haptics.tick()
                scope.launch {
                    offset.animateTo(target, spring(dampingRatio = 0.78f, stiffness = 520f))
                }
            },
            onDragCancel = {
                scope.launch { offset.animateTo(0f) }
            },
        )
    },
)

@Composable
private fun SendTab(
    mode: SendMode,
    onModeChange: (SendMode) -> Unit,
    files: List<Uri>,
    destination: Device?,
    haptics: Haptics,
    onPickFiles: () -> Unit,
    onClearFiles: () -> Unit,
    onOpenDevices: () -> Unit,
    wifiDirectOn: Boolean = false,
    onOpenWifiDirect: () -> Unit = {},
    queueCount: Int = 0,
    onOpenQueue: () -> Unit = {},
    onSend: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    var metas by remember(files) { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var previews by remember(files) { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(files) {
        metas = if (files.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                files.map { uri -> displayName(context, uri) to fileSize(context, uri) }
            }
        }
        previews = if (files.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                files.take(4).map { uri -> ImageLoader.loadPreview(context, uri, 360) }
            }
        }
    }
    val totalSize = metas.sumOf { it.second.coerceAtLeast(0L) }
    val localReady = mode == SendMode.Local && files.isNotEmpty()
    Box(modifier = Modifier.fillMaxSize()) {
        // Once files are picked, stars rush up into the top light to show they will leave.
        if (files.isNotEmpty()) {
            TopSuctionLight(
                intensity = if (localReady) 0.85f else if (mode == SendMode.Local) 0.62f else 0.5f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 270.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth().rememberEnter()) {
                NdHeader(
                    title = if (localReady) "Ready to send" else "Send",
                    subtitle = when {
                        localReady && destination != null -> "Tap Send to send to ${destination.name}."
                        localReady -> "Pick a device, then tap Send."
                        else -> "Pick files, then share."
                    },
                    center = true,
                )
            }
            if (queueCount > 0) {
                Spacer(Modifier.height(12.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        onOpenQueue()
                    },
                    style = NdButtonStyle.Tonal,
                    height = 40.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Transfers · $queueCount",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
            Spacer(Modifier.height(30.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 70),
                contentAlignment = Alignment.Center,
            ) {
                // Official Material 3 Expressive SplitButtonLayout: Pick Files + more actions.
                Box {
                    SplitButtonLayout(
                        modifier = Modifier.widthIn(max = 340.dp),
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = {
                                    haptics.click()
                                    onPickFiles()
                                },
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pick Files", maxLines = 1)
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TrailingButton(
                                onClick = { menuOpen = true },
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More file actions")
                            }
                        },
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Add more files") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onPickFiles()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Clear files") },
                            leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                            enabled = files.isNotEmpty(),
                            onClick = {
                                menuOpen = false
                                haptics.click()
                                onClearFiles()
                            },
                        )
                    }
                }
            }

            if (files.isEmpty()) {
                Spacer(Modifier.height(26.dp))
                SendEmptyHero(
                    mode = mode,
                    modifier = Modifier.rememberEnter(delayMillis = 120, slide = 14.dp),
                )
            }

            if (files.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                if (localReady) {
                    Row(
                        modifier = Modifier.rememberEnter(delayMillis = 30, slide = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PulsingDot(
                            color = MaterialTheme.colorScheme.primary,
                            size = 8.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Ready to send",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Box(modifier = Modifier.rememberEnter(delayMillis = 40, slide = 14.dp)) {
                    SelectedFilesPreview(
                        files = files,
                        previews = previews,
                        names = if (metas.isNotEmpty()) {
                            metas.map { it.first }
                        } else {
                            files.map { it.lastPathSegment?.substringAfterLast('/') ?: "file" }
                        },
                    )
                }
                if (totalSize > 0L) {
                    Spacer(Modifier.height(14.dp))
                    NdTag(
                        text = "${files.size} ${if (files.size == 1) "file" else "files"} · ${formatBytes(totalSize)}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (mode == SendMode.TapToShare) {
                    Spacer(Modifier.height(22.dp))
                    NdButton(
                        onClick = {
                            haptics.select()
                            onShare()
                        },
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .fillMaxWidth()
                            .rememberEnter(delayMillis = 90, slide = 14.dp),
                    ) {
                        Icon(Icons.Rounded.Nfc, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share")
                    }
                }
            }
        }

        // Bottom controls: destination, Send and the Tap-to-share / Local mode switch.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 92.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = localReady,
                enter = fadeIn(tween(170)) + scaleIn(initialScale = 0.94f) + slideInVertically { it / 3 },
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.96f),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            onOpenDevices()
                        },
                        style = NdButtonStyle.Tonal,
                        height = 44.dp,
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = destination?.let { "To ${it.name} · Change" } ?: "Choose a PC",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    NdButton(
                        onClick = {
                            haptics.select()
                            onSend()
                        },
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send", maxLines = 1)
                    }
                }
            }
            if (wifiDirectOn) {
                Spacer(Modifier.height(8.dp))
                NdButton(
                    onClick = {
                        haptics.tick()
                        onOpenWifiDirect()
                    },
                    style = NdButtonStyle.Outlined,
                    height = 40.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Wi-Fi Direct (Experimental)",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            // Draggable Material 3 Expressive pill selector: drag or tap.
            NdSwipeTabs(
                options = SendMode.entries,
                selected = mode,
                onSelected = onModeChange,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
                onTick = { haptics.tick() },
                onConfirm = { haptics.select() },
            ) { option, _ ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (option == SendMode.TapToShare) Icons.Rounded.Nfc else Icons.Rounded.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Expressive empty state shown before any file is picked. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SendEmptyHero(
    mode: SendMode,
    modifier: Modifier = Modifier,
) {
    val isTap = mode == SendMode.TapToShare
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    NdCard(
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(108.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(108.dp)
                        .clip(MaterialShapes.Sunny.toShape())
                        .background(primaryContainer.copy(alpha = 0.45f)),
                )
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isTap) Icons.Rounded.Nfc else Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isTap) "Tap two phones together" else "Send over Wi-Fi",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isTap) {
                    "Pick your files, then hold the two phones back to back. NFC shares the link and the files travel over Wi-Fi."
                } else {
                    "Pick your files, choose a known PC/trusted device or a nearby Android phone, then tap Send. Nothing leaves your local network."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NdTag(
                    text = if (isTap) "NFC" else "Wi-Fi",
                    containerColor = primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                NdTag(
                    text = if (isTap) "Wi-Fi transfer" else "Nearby phones",
                    containerColor = secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (!isTap) {
                    NdTag(
                        text = "Known devices",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

/** Centred preview of the picked files: up to 3 thumbnails and a +N tile when there are more. */
@Composable
private fun SelectedFilesPreview(
    files: List<Uri>,
    previews: List<ImageBitmap?>,
    names: List<String>,
) {
    val gap = 10.dp
    val total = files.size
    val previewCount = minOf(total, 3)
    if (total <= 3) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(total) { index ->
                FileTile(
                    name = names.getOrNull(index) ?: "file",
                    preview = previews.getOrNull(index),
                )
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(2) { index ->
                    FileTile(
                        name = names.getOrNull(index) ?: "file",
                        preview = previews.getOrNull(index),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                FileTile(
                    name = names.getOrNull(2) ?: "file",
                    preview = previews.getOrNull(2),
                )
                MoreTile(label = "+${total - previewCount}")
            }
        }
    }
}

@Composable
private fun FileTile(name: String, preview: ImageBitmap?) {
    Box(
        modifier = Modifier
            .size(98.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            val ext = name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ext,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MoreTile(label: String) {
    Box(
        modifier = Modifier
            .size(98.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

/** Material 3 bottom sheet listing known destinations and nearby NearDrop devices on this Wi-Fi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalDeviceSheet(
    pcs: List<Device>,
    haptics: Haptics,
    onDismiss: () -> Unit,
    onPick: (LocalChoice) -> Unit,
    blockedIds: Set<String> = emptySet(),
    onRefreshKnown: (List<DiscoveredPc>) -> Unit = {},
) {
    var phones by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }
    var round by remember { mutableIntStateOf(0) }
    var unpairedPcs by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    LaunchedEffect(round) {
        scanning = true
        val found = withContext(Dispatchers.IO) { NearDropClient.discover(2500) }
        val knownIds = (pcs.map { it.id } + pcs.map { "android:${it.host}:${it.port}" } + blockedIds).toSet()
        // Android sessions change on every restart: refresh known phones with their fresh port and token.
        val knownAndroid = found.filter {
            it.isAndroid && it.token != null && it.id in knownIds && it.id !in blockedIds
        }
        if (knownAndroid.isNotEmpty()) onRefreshKnown(knownAndroid)
        phones = found.filter { it.isAndroid && it.token != null && it.id !in knownIds && it.id !in blockedIds }
        unpairedPcs = found.filter { !it.isAndroid && it.id !in knownIds }
        scanning = false
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose device",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(
                        text = if (scanning) "Looking for devices on this Wi-Fi…" else "PCs and phones on this Wi-Fi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                ) { Text("Close") }
            }
            Spacer(Modifier.height(8.dp))
            if (scanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NdLoadingIndicator(modifier = Modifier.size(30.dp))
                    Text(
                        text = "Looking for devices on this Wi-Fi…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { round += 1 }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan again")
                    }
                }
            }
            if (pcs.none { it.id !in blockedIds } && phones.isEmpty() && unpairedPcs.isEmpty() && !scanning) {
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        text = "No device found. Open NearDrop on the PC or on the other phone's Receive tab, on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val visiblePcs = pcs.filter { it.id !in blockedIds }
                if (visiblePcs.isNotEmpty()) {
                    NdSectionLabel("KNOWN DEVICES", modifier = Modifier.padding(top = 6.dp))
                }
                visiblePcs.forEachIndexed { index, device ->
                    key("pc-${device.id}") {
                        LocalDeviceRow(
                            glyphKind = if (device.kind == "android") 1 else 0,
                            title = device.name,
                            subtitle = (if (device.kind == "android") "Android phone · " else "PC · ") + "${device.host}:${device.port}",
                            haptics = haptics,
                            onClick = { onPick(LocalChoice.Pc(device)) },
                            modifier = Modifier.rememberEnter(
                                delayMillis = index * 40,
                                slide = 10.dp,
                                startScale = 0.98f,
                            ),
                        )
                    }
                }
                if (unpairedPcs.isNotEmpty()) {
                    NdSectionLabel("NEARBY PCS · ASK ON PC", modifier = Modifier.padding(top = 8.dp))
                }
                unpairedPcs.forEachIndexed { index, pc ->
                    key("nearby-pc-${pc.id}") {
                        LocalDeviceRow(
                            glyphKind = 0,
                            title = pc.name,
                            subtitle = "PC · ${pc.host}:${pc.port} · Ask on PC",
                            haptics = haptics,
                            onClick = {
                                onPick(LocalChoice.Pc(pc.toDevice()))
                            },
                            modifier = Modifier.rememberEnter(
                                delayMillis = (visiblePcs.size + index) * 40,
                                slide = 10.dp,
                                startScale = 0.98f,
                            ),
                        )
                    }
                }
                if (phones.isNotEmpty()) {
                    NdSectionLabel("ANDROID PHONES", modifier = Modifier.padding(top = 8.dp))
                }
                phones.forEachIndexed { index, phone ->
                    key("android-${phone.host}:${phone.port}") {
                        LocalDeviceRow(
                            glyphKind = 1,
                            title = phone.name,
                            subtitle = "Android phone · ${phone.host} · Ask on phone",
                            haptics = haptics,
                            onClick = { onPick(LocalChoice.Android(phone)) },
                            modifier = Modifier.rememberEnter(
                                delayMillis = index * 40,
                                slide = 10.dp,
                                startScale = 0.98f,
                            ),
                        )
                    }
                }
                if (!scanning && phones.isEmpty() && (pcs.any { it.id !in blockedIds } || unpairedPcs.isNotEmpty())) {
                    Text(
                        text = "No phone found. Open NearDrop on the other phone (any tab), on the same Wi-Fi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                }
            }
            if (!scanning) {
                Spacer(Modifier.height(6.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        round += 1
                    },
                    style = NdButtonStyle.Tonal,
                    height = 46.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan again")
                }
            }
        }
    }
}

@Composable
fun LocalDeviceRow(
    glyphKind: Int,
    title: String,
    subtitle: String,
    haptics: Haptics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NdCard(
        modifier = modifier,
        onClick = {
            haptics.select()
            onClick()
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                DeviceKindGlyph(
                    kind = glyphKind,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Official NFC Forum N-Mark for the Tap-to-share mode. */
@Composable
fun NfcLogoGlyph(color: Color, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_nfc_n_mark),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color, BlendMode.SrcIn),
        modifier = modifier,
    )
}

/** Small Wi-Fi arcs for the Local share mode. */
@Composable
fun WifiGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val c = Offset(w * 0.5f, h * 0.80f)
        drawCircle(color = color, radius = stroke * 0.8f, center = c)
        for (i in 0..1) {
            val r = w * (0.30f + 0.22f * i)
            drawArc(
                color = color,
                startAngle = -130f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** Outgoing animation when a send starts: light flares and stars rush through the screen. */
@Composable
private fun ShareBurstOverlay(
    progress: Float,
    files: List<Uri>,
    fileCount: Int,
    destination: String?,
    up: Boolean,
) {
    val context = LocalContext.current
    var burstNames by remember(files) { mutableStateOf<List<String>>(emptyList()) }
    var burstPreviews by remember(files) { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    LaunchedEffect(files) {
        if (files.isEmpty()) return@LaunchedEffect
        burstNames = withContext(Dispatchers.IO) { files.take(3).map { displayName(context, it) } }
        burstPreviews = withContext(Dispatchers.IO) {
            files.take(3).map { ImageLoader.loadPreview(context, it, 240) }
        }
    }
    val p = progress.coerceIn(0f, 1f)
    val enter = (p / 0.16f).coerceIn(0f, 1f)
    val exit = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
    val contentAlpha = enter * (1f - exit)
    val bell = (1f - (2f * p - 1f) * (2f * p - 1f)).coerceIn(0f, 1f)
    val scale = 0.90f + 0.10f * FastOutSlowInEasing.transform(enter)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = contentAlpha }
            .background(Color.Black),
    ) {
        TopSuctionLight(
            intensity = 0.85f + 0.45f * bell,
            extraFlash = { 0.55f * bell },
            reverse = !up,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = when {
                    up && fileCount == 1 -> "Sending 1 file"
                    up -> "Sending $fileCount files"
                    fileCount == 1 -> "Sharing 1 file"
                    else -> "Sharing $fileCount files"
                },
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = destination?.let { "to $it" } ?: "Sending out…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            NdProgress(
                progress = { p.coerceIn(0.02f, 1f) },
                modifier = Modifier.width(190.dp),
            )
            if (files.isNotEmpty()) {
                Spacer(Modifier.height(30.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val count = minOf(files.size, 3)
                    repeat(count) { index ->
                        val local = ((p - index * 0.05f) / 0.90f).coerceIn(0f, 1f)
                        val lift = FastOutSlowInEasing.transform(local)
                        Box(
                            modifier = Modifier.graphicsLayer {
                                translationY = -lift * 430.dp.toPx()
                                val s = 1f - 0.82f * lift
                                scaleX = s
                                scaleY = s
                                rotationZ = (if (index % 2 == 0) -12f else 12f) * lift
                                alpha = 1f - ((local - 0.66f) / 0.34f).coerceIn(0f, 1f)
                            },
                        ) {
                            FileTile(
                                name = burstNames.getOrNull(index) ?: "file_${index + 1}",
                                preview = burstPreviews.getOrNull(index),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicesTab(
    deviceName: String,
    onDeviceNameChange: (String) -> Unit,
    devices: List<Device>,
    trustedDevices: List<Device>,
    blockedDevices: List<Device>,
    destinationId: String?,
    haptics: Haptics,
    onSelect: (Device) -> Unit,
    onRename: (Device) -> Unit,
    onDelete: (Device) -> Unit,
    onTrust: (Device) -> Unit,
    onBlock: (Device) -> Unit,
    onUntrust: (Device) -> Unit,
    onUnblock: (Device) -> Unit,
    onAddDevice: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 160.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                FilledTonalIconButton(
                    onClick = {
                        haptics.click()
                        onBack()
                    },
                ) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(modifier = Modifier.rememberEnter(delayMillis = 50)) {
                NdHeader(
                    title = "Devices",
                    subtitle = "This phone, trusted devices (whitelist) and blocked devices (blacklist).",
                )
            }
            Spacer(Modifier.height(26.dp))

            Box(modifier = Modifier.rememberEnter(delayMillis = 100)) {
                Column {
                    NdSectionLabel("THIS PHONE")
                    Spacer(Modifier.height(10.dp))
                    NdTextField(
                        value = deviceName,
                        onValueChange = onDeviceNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "My phone",
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            // Known send destinations.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 150),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NdSectionLabel(text = "KNOWN DEVICES", modifier = Modifier.weight(1f))
                if (devices.isNotEmpty()) {
                    NdTag(
                        text = "${devices.size}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (devices.isEmpty()) {
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        text = "No known device yet. Tap Add device to pick a nearby PC or phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    devices.forEachIndexed { index, device ->
                        val selected = device.id == destinationId
                        key("known-${device.id}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .rememberEnter(delayMillis = 190 + index * 55, slide = 14.dp),
                            ) {
                                DeviceRow(
                                    device = device,
                                    selected = selected,
                                    haptics = haptics,
                                    onSelect = { onSelect(device) },
                                    onRename = { onRename(device) },
                                    onDelete = { onDelete(device) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // Incoming whitelist.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NdSectionLabel(text = "TRUSTED DEVICES · WHITELIST", modifier = Modifier.weight(1f))
                if (trustedDevices.isNotEmpty()) {
                    NdTag(
                        text = "${trustedDevices.size}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Trusted devices can send files to this phone without asking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            if (trustedDevices.isEmpty()) {
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        text = "No trusted device yet. Tap Always trust on a request, or Trust in Add device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    trustedDevices.forEachIndexed { index, device ->
                        key("trusted-${device.id}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .rememberEnter(delayMillis = 220 + index * 55, slide = 14.dp),
                            ) {
                                TrustedDeviceRow(
                                    device = device,
                                    haptics = haptics,
                                    onUntrust = { onUntrust(device) },
                                    onBlock = { onBlock(device) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // Incoming blacklist.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NdSectionLabel(text = "BLOCKED DEVICES · BLACKLIST", modifier = Modifier.weight(1f))
                if (blockedDevices.isNotEmpty()) {
                    NdTag(
                        text = "${blockedDevices.size}",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Incoming transfers from blocked devices are refused.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            if (blockedDevices.isEmpty()) {
                NdCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        text = "No blocked device. Use Block on a request or in Add device to refuse a device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    blockedDevices.forEachIndexed { index, device ->
                        key("blocked-${device.id}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .rememberEnter(delayMillis = 250 + index * 55, slide = 14.dp),
                            ) {
                                BlockedDeviceRow(
                                    device = device,
                                    haptics = haptics,
                                    onUnblock = { onUnblock(device) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom action: add a nearby PC or phone.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 22.dp, bottom = 20.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onAddDevice()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add device")
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: Device,
    selected: Boolean,
    haptics: Haptics,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            if (!selected) {
                haptics.tick()
                onSelect()
            }
        },
        containerColor = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                PulsingDot(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                    active = true,
                )
            } else {
                NdIconBadge(
                    size = 42.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    DeviceKindGlyph(
                        kind = if (device.kind == "android") 1 else 0,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (device.host?.takeIf { it.isNotBlank() }?.let { "$it:${device.port}" }
                        ?: if (device.kind == "android") "Android" else "PC") +
                        if (selected) " · Destination" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = {
                haptics.click()
                onRename()
            }) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename ${device.name}")
            }
            IconButton(onClick = {
                haptics.longPress()
                onDelete()
            }) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${device.name}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun TrustedDeviceRow(
    device: Device,
    haptics: Haptics,
    onUntrust: () -> Unit,
    onBlock: () -> Unit,
) {
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                size = 42.dp,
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
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (if (device.kind == "android") "Android phone" else "PC") +
                        " · Trusted · can send without asking",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onUntrust()
                },
                style = NdButtonStyle.Tonal,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Untrust", style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
            }
            NdButton(
                onClick = {
                    haptics.longPress()
                    onBlock()
                },
                style = NdButtonStyle.Outlined,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    "Block",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BlockedDeviceRow(
    device: Device,
    haptics: Haptics,
    onUnblock: () -> Unit,
) {
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                DeviceKindGlyph(
                    kind = if (device.kind == "android") 1 else 0,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (if (device.kind == "android") "Android phone" else "PC") +
                        " · Blocked · incoming transfers refused",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            NdButton(
                onClick = {
                    haptics.click()
                    onUnblock()
                },
                style = NdButtonStyle.Tonal,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text("Unblock", style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
            }
        }
    }
}
