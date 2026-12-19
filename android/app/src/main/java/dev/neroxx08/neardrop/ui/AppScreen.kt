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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.R
import dev.neroxx08.neardrop.ShareActivity
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.IncomingRequest
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.TransferProgress
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.ui.glass.AuraSurface
import dev.neroxx08.neardrop.ui.glass.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.GlassTag
import dev.neroxx08.neardrop.ui.glass.GlassTextField
import dev.neroxx08.neardrop.ui.glass.LiquidBackdrop
import dev.neroxx08.neardrop.ui.glass.PulsingDot
import dev.neroxx08.neardrop.ui.glass.RippleDots
import dev.neroxx08.neardrop.ui.glass.StatusDot
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.glass.formatRelativeTime
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Night
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.Changelog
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
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAB_SEND = 0
private const val TAB_RECEIVE = 1
private const val TAB_SETTINGS = 2
private val TAB_LABELS = listOf("Send", "Receive", "Settings")
private const val TAB_COUNT = 3

/** How the Send tab hands files over: NFC tap between phones, or local Wi-Fi / PC. */
enum class SendMode(val id: String, val label: String) {
    TapToShare("tap", "Tap-to-share"),
    Local("local", "Local");

    companion object {
        fun fromId(id: String?): SendMode = entries.firstOrNull { it.id == id } ?: TapToShare
    }
}

/** Device picked from the Local device menu: a paired PC or a nearby Android phone. */
sealed interface LocalChoice {
    data class Pc(val device: Device) : LocalChoice
    data class Android(val phone: DiscoveredPc) : LocalChoice
}

/**
 * Main app: liquid glass shell with three tabs (Send, Receive, Settings),
 * direct in-app file sending. Device management lives inside Settings.
 */
@Composable
fun AppScreen(
    store: DeviceStore,
    onPreview: () -> Unit,
    openReceiveSignal: Int = 0,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(TAB_SEND) }
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.devices()) } }
    var destinationId by remember {
        mutableStateOf(store.destinationId ?: store.devices().firstOrNull()?.id)
    }
    val destination = devices.firstOrNull { it.id == destinationId } ?: devices.firstOrNull()
    var deviceName by remember { mutableStateOf(store.thisDeviceName) }
    var showPair by remember { mutableStateOf(false) }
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
    var showDevices by remember { mutableStateOf(false) }
    var settingsPanel by remember { mutableStateOf<SettingsPanel?>(null) }
    val transfer = remember { HttpTransferService(context.applicationContext) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    // Arrival feedback lives here, not in the Receive tab: switching tabs must
    // never replay the vibration or the animation for an old file.
    val appLifecycleOwner = LocalLifecycleOwner.current
    var appResumed by remember {
        mutableStateOf(appLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(appLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> appResumed = true
                Lifecycle.Event.ON_PAUSE -> appResumed = false
                else -> Unit
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // "Ready to receive…" on the PC: while this phone is on Send -> Local with
    // a PC selected, send a heartbeat every 2 s; stop when the PC is
    // deselected, another target is used, the app is paused or the send starts.
    LaunchedEffect(tab, sendMode) {
        if (tab == TAB_SEND && sendMode == SendMode.Local) prepareArmed = true
    }
    val prepareOn = tab == TAB_SEND && sendMode == SendMode.Local && destination != null &&
        prepareArmed && appResumed && sendFiles == null && !shareBurst && flowAndroid == null &&
        !showLocalDevices && !showWhatsNew && !showDevices && settingsPanel == null &&
        !showPair && renameTarget == null && deleteTarget == null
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
            showPair = false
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

    // Automatic updates: download a found update in the background and keep it
    // for the next app start.
    LaunchedEffect(availableUpdate, AppSettings.updateAuto) {
        val info = availableUpdate ?: return@LaunchedEffect
        if (!AppSettings.updateAuto) return@LaunchedEffect
        AppUpdater.prepareInstall(context, info)
    }

    // A downloaded update installs when the app starts again.
    LaunchedEffect(Unit) {
        val path = AppSettings.pendingUpdatePath
        val version = AppSettings.pendingUpdateVersion
        val file = path?.let { File(it) }
        if (file == null || !file.exists() || version.isNullOrBlank() ||
            !AppUpdater.isNewer(version, BuildConfig.VERSION_NAME)
        ) {
            if (path != null || version != null) AppSettings.clearPendingUpdate(context)
            return@LaunchedEffect
        }
        if (!AppSettings.updateAuto) return@LaunchedEffect
        while (showWhatsNew) delay(300)
        delay(700)
        if (AppUpdater.canInstall(context) && AppUpdater.installApk(context, file)) {
            AppSettings.clearPendingUpdate(context)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            haptics.select()
            pickedFiles = uris
        }
    }

    val tapShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { pickedFiles = emptyList() }

    fun chooseDestination(device: Device) {
        devices.removeAll { it.id == device.id }
        devices.add(device)
        store.saveDevices(devices.toList())
        destinationId = device.id
        store.destinationId = device.id
    }

    fun removeDevice(device: Device) {
        devices.removeAll { it.id == device.id }
        store.saveDevices(devices.toList())
        if (destinationId == device.id) {
            val next = devices.firstOrNull()
            destinationId = next?.id
            store.destinationId = next?.id
        }
        deleteTarget = null
    }

    fun renameDevice(device: Device, name: String) {
        val next = device.copy(name = name.take(32))
        devices.removeAll { it.id == device.id }
        devices.add(next)
        store.saveDevices(devices.toList())
        renameTarget = null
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
                    if (choice.device.isPaired) {
                        chooseDestination(choice.device)
                        flowUnpairedPc = null
                    } else {
                        flowUnpairedPc = choice.device
                    }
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

    val overlayOpen = showWhatsNew || showDevices || sendFiles != null ||
        showLocalDevices || settingsPanel != null || showPair ||
        renameTarget != null || deleteTarget != null

    LiquidBackdrop { backdrop ->
        Box(modifier = Modifier.fillMaxSize()) {
            BackHandler(enabled = settingsPanel != null) { settingsPanel = null }

            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (
                        fadeIn(tween(260)) +
                            slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { it / 12 * dir } +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(340))
                        ) togetherWith (
                        fadeOut(tween(190)) +
                            slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 16 * dir } +
                            scaleOut(targetScale = 0.985f, animationSpec = tween(240))
                        )
                },
                label = "tab-content",
                modifier = Modifier.fillMaxSize(),
            ) { currentTab ->
                when (currentTab) {
                    TAB_SEND -> SendTab(
                        backdrop = backdrop,
                        mode = sendMode,
                        onModeChange = { sendMode = it },
                        files = pickedFiles,
                        destination = destination,
                        haptics = haptics,
                        onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                        onOpenDevices = { showLocalDevices = true },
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
                    TAB_RECEIVE -> ReceiveTab(freshId = freshReceivedId)
                    else -> SettingsTab(
                        backdrop = backdrop,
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

            // Floating glass tab bar; content scrolls underneath for real refraction.
            // A fade in the background colour covers the system navigation area.
            if (!showDevices) {
                val tabBarFade = Night
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    tabBarFade.copy(alpha = 0.80f),
                                    tabBarFade,
                                ),
                            ),
                        ),
                ) {
                    val glassEnabled = AppSettings.liquidGlass
                    LiquidBottomTabs(
                        selectedTabIndex = { tab },
                        onTabSelected = { index ->
                            haptics.select()
                            if (index != tab) {
                                tab = index
                            }
                        },
                        backdrop = backdrop,
                        tabsCount = TAB_COUNT,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 10.dp),
                    ) {
                        repeat(TAB_COUNT) { index ->
                            LiquidBottomTab(
                                onClick = {
                                    if (index != tab) {
                                        haptics.select()
                                        tab = index
                                    }
                                },
                            ) {
                                val color = if (!glassEnabled && index == tab) {
                                    TabAccent
                                } else {
                                    Starlight
                                }
                                TabGlyph(
                                    index = index,
                                    color = color,
                                    modifier = Modifier.size(28.dp),
                                )
                                BasicText(
                                    text = TAB_LABELS[index],
                                    style = TextStyle(color, 12.sp),
                                )
                            }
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
                AuraSurface {
                    DevicesTab(
                        backdrop = backdrop,
                        deviceName = deviceName,
                        onDeviceNameChange = {
                            deviceName = it.take(32)
                            store.thisDeviceName = it
                        },
                        devices = devices,
                        destinationId = destination?.id,
                        haptics = haptics,
                        onSelect = { device ->
                            haptics.select()
                            chooseDestination(device)
                        },
                        onRename = { device -> renameTarget = device },
                        onDelete = { device -> deleteTarget = device },
                        onPair = { showPair = true },
                        onBack = { showDevices = false },
                    )
                }
            }

            // Settings tile sheets sit above the tab bar, like the other app sheets.
            settingsPanel?.let { panel ->
                when (panel) {
                    SettingsPanel.Personalization -> PersonalizationSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onPreviewAnimation = {
                            context.startActivity(
                                Intent(context, ShareActivity::class.java)
                                    .putExtra(ShareActivity.EXTRA_DEMO, true),
                            )
                        },
                    )
                    SettingsPanel.Performance -> PerformanceSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                    )
                    SettingsPanel.Motion -> MotionSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                    )
                    SettingsPanel.Permissions -> PermissionsSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                    )
                    SettingsPanel.About -> AboutSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onOpenWhatsNew = {
                            settingsPanel = null
                            showWhatsNew = true
                        },
                    )
                }
            }

            if (showPair) {
                PairDeviceSheet(
                    backdrop = backdrop,
                    phoneId = store.phoneId,
                    phoneName = store.thisDeviceName,
                    onDismiss = { showPair = false },
                    onPaired = { device ->
                        chooseDestination(device)
                        prepareArmed = true
                        showPair = false
                    },
                )
            }

            renameTarget?.let { device ->
                RenameDeviceSheet(
                    backdrop = backdrop,
                    device = device,
                    onRename = { name -> renameDevice(device, name) },
                    onDismiss = { renameTarget = null },
                )
            }

            deleteTarget?.let { device ->
                ConfirmSheet(
                    backdrop = backdrop,
                    title = "Remove device?",
                    text = "“${device.name}” will be removed from this phone. You can pair it again later with a new code.",
                    confirmLabel = "Remove",
                    onConfirm = { removeDevice(device) },
                    onDismiss = { deleteTarget = null },
                )
            }

            if (showLocalDevices) {
                LocalDeviceSheet(
                    backdrop = backdrop,
                    pcs = devices,
                    haptics = haptics,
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
                AuraSurface {
                    SendFlowScreen(
                        backdrop = backdrop,
                        files = files,
                        destination = flowUnpairedPc ?: destination,
                        devices = devices,
                        store = store,
                        transfer = transfer,
                        haptics = haptics,
                        initialAndroid = flowAndroid,
                        autoStart = true,
                        onChoosePc = { device -> if (device.isPaired) chooseDestination(device) },
                        onClose = {
                            sendFiles = null
                            flowAndroid = null
                            flowUnpairedPc = null
                            pickedFiles = emptyList()
                        },
                        onSent = { },
                    )
                }
            }

            AnimatedVisibility(
                visible = showWhatsNew,
                enter = fadeIn(tween(260)) + slideInVertically(tween(340)) { it / 12 },
                exit = fadeOut(tween(180)),
            ) {
                val note = Changelog.current() ?: Changelog.releases.first()
                AuraSurface {
                    WhatsNewScreen(
                        backdrop = backdrop,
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
private fun TabGlyph(index: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(28.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 1.8.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (index) {
            0 -> {
                drawLine(
                    color = color,
                    start = Offset(w * 0.5f, h * 0.86f),
                    end = Offset(w * 0.5f, h * 0.2f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.46f)
                    lineTo(w * 0.5f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.46f)
                }
                drawPath(path, color, style = stroke)
            }
            1 -> {
                // Receive: down arrow into a tray.
                drawLine(
                    color = color,
                    start = Offset(w * 0.5f, h * 0.12f),
                    end = Offset(w * 0.5f, h * 0.62f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                val path = Path().apply {
                    moveTo(w * 0.24f, h * 0.42f)
                    lineTo(w * 0.5f, h * 0.68f)
                    lineTo(w * 0.76f, h * 0.42f)
                }
                drawPath(path, color, style = stroke)
                drawLine(
                    color = color,
                    start = Offset(w * 0.2f, h * 0.86f),
                    end = Offset(w * 0.8f, h * 0.86f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
            else -> {
                // Settings: three slider lines with knobs.
                val ys = listOf(h * 0.26f, h * 0.5f, h * 0.74f)
                val knobs = listOf(w * 0.66f, w * 0.34f, w * 0.60f)
                for (i in 0..2) {
                    drawLine(
                        color = color,
                        start = Offset(w * 0.14f, ys[i]),
                        end = Offset(w * 0.86f, ys[i]),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    val cx = knobs[i]
                    val cy = ys[i]
                    drawCircle(
                        color = color,
                        radius = w * 0.09f,
                        center = Offset(cx, cy),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiveTab(freshId: String? = null) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> AndroidReceiver.setDiscoverable(true)
                Lifecycle.Event.ON_PAUSE -> AndroidReceiver.setDiscoverable(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            AndroidReceiver.setDiscoverable(true)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            AndroidReceiver.setDiscoverable(false)
        }
    }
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
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 124.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().rememberEnter()) {
                GlassHeader(
                    title = "Receive",
                    subtitle = "Get files from your PC or another Android phone.",
                    center = true,
                )
            }
            pending.forEach { request ->
                key(request.id) {
                    PendingRequestCard(
                        request = request,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                            .rememberEnter(slide = 10.dp, startScale = 0.98f),
                    )
                }
            }
            if (receiving.active) {
                ReceivingCard(
                    progress = receiving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp),
                )
            }
            if (received.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(delayMillis = 130)
                        .padding(top = if (pending.isEmpty() && !receiving.active) 96.dp else 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Waiting to receive",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Files and photos sent from your PC or another NearDrop phone will appear here. Keep both devices on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.64f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "RECEIVED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(10.dp))
                received.forEach { item ->
                    key(item.id) {
                        ReceivedCard(
                            item = item,
                            fresh = item.id == freshId,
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
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (AppSettings.isDark) Color(0xFF0D0E12) else Color.White)
            .border(
                1.dp,
                if (AppSettings.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                shape,
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(HaloGold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = HaloGold,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Transfer request",
                    style = MaterialTheme.typography.titleMedium,
                    color = Starlight,
                )
                Text(
                    text = request.fromName + " wants to send " +
                        if (request.files == 1) "1 file" else "${request.files} files",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.68f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildString {
                if (request.firstFile.isNotBlank()) append(request.firstFile)
                if (request.bytes > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(formatBytes(request.bytes))
                }
            }.ifBlank { "Not paired with this phone" },
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.52f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RequestActionButton(
                label = "Deny",
                primary = false,
                onClick = {
                    haptics.error()
                    AndroidReceiver.resolveRequest(request.id, false)
                },
                modifier = Modifier.weight(1f),
            )
            RequestActionButton(
                label = "Allow",
                primary = true,
                onClick = {
                    haptics.success()
                    AndroidReceiver.resolveRequest(request.id, true)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RequestActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (primary) TabAccent else Starlight.copy(alpha = 0.08f))
            .border(1.dp, if (primary) Color.Transparent else Starlight.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) Color.White else Starlight,
        )
    }
}

@Composable
private fun ReceivingCard(
    progress: TransferProgress,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    val percent = progress.percent.roundToInt().coerceIn(0, 100)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (AppSettings.isDark) Color(0xFF0D0E12) else Color.White)
            .border(
                1.dp,
                if (AppSettings.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                shape,
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Receiving… $percent%",
                style = MaterialTheme.typography.titleMedium,
                color = Starlight,
                modifier = Modifier.weight(1f),
            )
            if (progress.speed > 0) {
                Text(
                    text = formatSpeedText(progress.speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = HaloGold,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = progress.file.ifBlank { "Incoming file" },
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Starlight.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.percent.coerceIn(0f, 100f) / 100f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(TabAccent),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (progress.size > 0) {
                    "${formatBytes(progress.received)} / ${formatBytes(progress.size)}"
                } else {
                    formatBytes(progress.received)
                },
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
                modifier = Modifier.weight(1f),
            )
            if (progress.from.isNotBlank()) {
                Text(
                    text = "from ${progress.from}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
        }
    }
}

private fun formatSpeedText(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val kb = bytesPerSec / 1024.0
    return when {
        kb >= 1024 -> String.format(java.util.Locale.US, "%.1f MB/s", kb / 1024.0)
        kb >= 1 -> String.format(java.util.Locale.US, "%.0f KB/s", kb)
        else -> "$bytesPerSec B/s"
    }
}

@Composable
private fun ReceivedCard(
    item: ReceivedItem,
    fresh: Boolean,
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
    Box(
        modifier = modifier
            .graphicsLayer {
                val p = enter.value.coerceIn(0f, 1f)
                translationY = (1f - p) * -46.dp.toPx()
                alpha = p
                val s = 0.86f + 0.14f * p
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(22.dp)),
    ) {
        // Icon actions behind the card: swipe left or right to reveal them.
        if (open) {
            val direction = if (offset.value < 0f) 1f else -1f
            val reveal = (abs(offset.value) / trayPx).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = if (direction > 0f) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.graphicsLayer { alpha = reveal },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SwipeActionButton(
                        kind = 0,
                        tint = HaloGold,
                        onClick = {
                            haptics.select()
                            onDismiss()
                        },
                    )
                    SwipeActionButton(
                        kind = 1,
                        tint = Danger,
                        onClick = {
                            haptics.longPress()
                            onDelete()
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offset.value }
                .background(if (AppSettings.isDark) Color(0xFF0D0E12) else Color.White)
                .border(
                    1.dp,
                    if (AppSettings.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                    RoundedCornerShape(22.dp),
                )
                .pointerInput(item.id, trayPx) {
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
                                offset.animateTo(
                                    target,
                                    spring(dampingRatio = 0.78f, stiffness = 520f),
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch { offset.animateTo(0f) }
                        },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (offset.value != 0f) {
                        haptics.tick()
                        scope.launch { offset.animateTo(0f) }
                    }
                }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (AppSettings.isDark) Color(0xFF101216) else Color(0xFFE7E8EC)),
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
                        style = MaterialTheme.typography.titleMedium,
                        color = HaloGold,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Starlight,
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
                    color = Starlight.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.savedToGallery) {
                    Text(
                        text = "Saved to Gallery",
                        style = MaterialTheme.typography.labelSmall,
                        color = HaloGold.copy(alpha = 0.85f),
                    )
                }
            }
        }
    }
}

/** Round icon-only action revealed when a received file is swiped. 0 = dismiss, 1 = delete. */
@Composable
private fun SwipeActionButton(kind: Int, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.38f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (kind == 0) {
                // Dismiss: check mark.
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.54f)
                    lineTo(w * 0.40f, h * 0.78f)
                    lineTo(w * 0.86f, h * 0.24f)
                }
                drawPath(path, tint, style = stroke)
            } else {
                // Delete from device: trash can.
                drawLine(tint, Offset(w * 0.14f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.26f), Offset(w * 0.38f, h * 0.12f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.26f), Offset(w * 0.62f, h * 0.12f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.12f), Offset(w * 0.62f, h * 0.12f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                val body = Path().apply {
                    moveTo(w * 0.25f, h * 0.36f)
                    lineTo(w * 0.31f, h * 0.88f)
                    lineTo(w * 0.69f, h * 0.88f)
                    lineTo(w * 0.75f, h * 0.36f)
                }
                drawPath(body, tint, style = stroke)
                drawLine(tint, Offset(w * 0.43f, h * 0.49f), Offset(w * 0.45f, h * 0.74f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.57f, h * 0.49f), Offset(w * 0.55f, h * 0.74f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun SendTab(
    backdrop: Backdrop,
    mode: SendMode,
    onModeChange: (SendMode) -> Unit,
    files: List<Uri>,
    destination: Device?,
    haptics: Haptics,
    onPickFiles: () -> Unit,
    onOpenDevices: () -> Unit,
    onSend: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val accentTint = AppSettings.theme.buttonTint
    var metas by remember(files) { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var previews by remember(files) { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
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
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 260.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth().rememberEnter()) {
                GlassHeader(
                    title = if (localReady) "Ready to send" else "Send",
                    subtitle = when {
                        localReady && destination != null -> "Tap Send to send to ${destination.name}."
                        localReady -> "Pick a PC, then tap Send."
                        else -> "Pick files, then share."
                    },
                    center = true,
                )
            }
            Spacer(Modifier.height(34.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 70),
                contentAlignment = Alignment.Center,
            ) {
                LiquidButton(
                    onClick = {
                        haptics.click()
                        onPickFiles()
                    },
                    backdrop = backdrop,
                    tint = if (files.isEmpty()) accentTint else Color.Unspecified,
                    height = 54.dp,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = "Pick Files",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (files.isEmpty()) Color.White else Starlight,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }

            if (files.isNotEmpty()) {
                Spacer(Modifier.height(if (localReady) 22.dp else 30.dp))
                if (localReady) {
                    Row(
                        modifier = Modifier.rememberEnter(delayMillis = 30, slide = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(HaloGold),
                        )
                        Text(
                            text = "Ready to send",
                            style = MaterialTheme.typography.labelLarge,
                            color = HaloGold,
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
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "${files.size} ${if (files.size == 1) "file" else "files"} · ${formatBytes(totalSize)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Starlight.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                    )
                }
                if (mode == SendMode.TapToShare) {
                    Spacer(Modifier.height(22.dp))
                    Box(modifier = Modifier.rememberEnter(delayMillis = 90, slide = 14.dp)) {
                        LiquidButton(
                            onClick = {
                                haptics.select()
                                onShare()
                            },
                            backdrop = backdrop,
                            tint = accentTint,
                            height = 54.dp,
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .fillMaxWidth(),
                        ) {
                            Text(
                                text = "Share",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Mode switch: Tap-to-share (NFC) or Local (Wi-Fi / PC), above the app tab bar.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 88.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = mode == SendMode.Local && files.isNotEmpty(),
                enter = fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.94f, animationSpec = tween(190, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(190, easing = FastOutSlowInEasing)) { it / 3 },
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LiquidButton(
                        onClick = {
                            haptics.click()
                            onOpenDevices()
                        },
                        backdrop = backdrop,
                        height = 40.dp,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth(),
                    ) {
                        Text(
                            text = destination?.let { "To ${it.name} · Change" } ?: "Choose a PC",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (destination != null) HaloGold else Starlight.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LiquidButton(
                        onClick = {
                            haptics.select()
                            onSend()
                        },
                        backdrop = backdrop,
                        tint = accentTint,
                        height = 58.dp,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth(),
                    ) {
                        Text(
                            text = "Send",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            LiquidBottomTabs(
                selectedTabIndex = { mode.ordinal },
                onTabSelected = { index ->
                    val next = SendMode.entries.getOrNull(index)
                    haptics.select()
                    if (next != null && next != mode) {
                        onModeChange(next)
                    }
                },
                backdrop = backdrop,
                tabsCount = SendMode.entries.size,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SendMode.entries.forEach { entry ->
                    LiquidBottomTab(
                        onClick = {
                            if (entry != mode) {
                                haptics.select()
                                onModeChange(entry)
                            }
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            when (entry) {
                                SendMode.TapToShare -> NfcLogoGlyph(
                                    color = Starlight,
                                    modifier = Modifier.size(20.dp),
                                )
                                SendMode.Local -> WifiGlyph(
                                    color = Starlight,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Starlight,
                                maxLines = 1,
                            )
                        }
                    }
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
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (AppSettings.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
            ),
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
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(HaloGold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ext,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = HaloGold,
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
            .clip(RoundedCornerShape(24.dp))
            .background(HaloGold.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium,
            color = HaloGold,
        )
    }
}

/** Bottom sheet listing paired PCs and nearby NearDrop phones on this Wi-Fi. */
@Composable
fun LocalDeviceSheet(
    backdrop: Backdrop,
    pcs: List<Device>,
    haptics: Haptics,
    onDismiss: () -> Unit,
    onPick: (LocalChoice) -> Unit,
) {
    var phones by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }
    var round by remember { mutableIntStateOf(0) }
    var unpairedPcs by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    LaunchedEffect(round) {
        scanning = true
        val found = withContext(Dispatchers.IO) { NearDropClient.discover(2500) }
        phones = found.filter { it.isAndroid && it.token != null }
        val pairedIds = pcs.map { it.id }.toSet()
        unpairedPcs = found.filter { !it.isAndroid && it.id !in pairedIds }
        scanning = false
    }
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Night.copy(alpha = 0.55f))
            .clickable(interactionSource = null, indication = null) {
                haptics.tick()
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .clickable(interactionSource = null, indication = null) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassCard(
                backdrop = backdrop,
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Choose device",
                            style = MaterialTheme.typography.titleLarge,
                            color = Starlight,
                        )
                        Text(
                            text = if (scanning) "Looking for devices on this Wi-Fi…" else "PCs and phones on this Wi-Fi",
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.55f),
                        )
                    }
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelMedium,
                        color = HaloGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                haptics.click()
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (pcs.isEmpty() && phones.isEmpty() && unpairedPcs.isEmpty() && !scanning) {
                    Text(
                        text = "No device found. Open NearDrop on the PC or on the other phone's Receive tab, on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.6f),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pcs.forEachIndexed { index, device ->
                        key("pc-${device.id}") {
                            LocalDeviceRow(
                                glyphKind = 0,
                                title = device.name,
                                subtitle = "PC · ${device.host}:${device.port}",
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
                    unpairedPcs.forEachIndexed { index, pc ->
                        key("nearby-pc-${pc.id}") {
                            LocalDeviceRow(
                                glyphKind = 0,
                                title = pc.name,
                                subtitle = "PC · ${pc.host}:${pc.port} · Allow on PC",
                                haptics = haptics,
                                onClick = {
                                    onPick(
                                        LocalChoice.Pc(
                                            Device(
                                                id = pc.id,
                                                name = pc.name,
                                                host = pc.host,
                                                port = pc.port,
                                                token = null,
                                            ),
                                        ),
                                    )
                                },
                                modifier = Modifier.rememberEnter(
                                    delayMillis = (pcs.size + index) * 40,
                                    slide = 10.dp,
                                    startScale = 0.98f,
                                ),
                            )
                        }
                    }
                    phones.forEachIndexed { index, phone ->
                        key("android-${phone.host}:${phone.port}") {
                            LocalDeviceRow(
                                glyphKind = 1,
                                title = phone.name,
                                subtitle = "Android phone · ${phone.host}",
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
                    if (scanning) {
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RippleDots(
                                color = HaloGold,
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(10.dp),
                            )
                            Text(
                                text = "Looking for devices on this Wi-Fi…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.6f),
                            )
                        }
                    } else if (phones.isEmpty() && (pcs.isNotEmpty() || unpairedPcs.isNotEmpty())) {
                        Text(
                            text = "No phone found. Open NearDrop on the other phone's Receive tab, on the same Wi-Fi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Starlight.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                        )
                    }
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
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Starlight.copy(alpha = 0.05f))
            .clickable {
                haptics.select()
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeviceKindGlyph(
            kind = glyphKind,
            color = HaloGold,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Starlight.copy(alpha = 0.48f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
                style = MaterialTheme.typography.headlineMedium,
                color = Starlight,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = destination?.let { "to $it" } ?: "Sending out…",
                style = MaterialTheme.typography.bodyMedium,
                color = Starlight.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Starlight.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(p.coerceIn(0.02f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(HaloGold),
                )
            }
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
    backdrop: Backdrop,
    deviceName: String,
    onDeviceNameChange: (String) -> Unit,
    devices: List<Device>,
    destinationId: String?,
    haptics: Haptics,
    onSelect: (Device) -> Unit,
    onRename: (Device) -> Unit,
    onDelete: (Device) -> Unit,
    onPair: () -> Unit,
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
                .padding(top = 14.dp, bottom = 130.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                LiquidButton(
                    onClick = {
                        haptics.click()
                        onBack()
                    },
                    backdrop = backdrop,
                    height = 42.dp,
                ) {
                    Text(
                        text = "←  Back",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(modifier = Modifier.rememberEnter(delayMillis = 50)) {
                GlassHeader(title = "Devices", subtitle = "This phone and the PCs it can send to.")
            }
            Spacer(Modifier.height(26.dp))

            Box(modifier = Modifier.rememberEnter(delayMillis = 100)) {
                Column {
                    Text(
                        text = "THIS PHONE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.3.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Starlight.copy(alpha = 0.5f),
                    )
                    Spacer(Modifier.height(10.dp))
                    GlassTextField(
                        value = deviceName,
                        onValueChange = onDeviceNameChange,
                        backdrop = backdrop,
                        placeholder = "My phone",
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 150),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PAIRED PCS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f),
                )
                if (devices.isNotEmpty()) {
                    GlassTag("${devices.size}", color = HaloGold)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (devices.isEmpty()) {
                Box(modifier = Modifier.rememberEnter(delayMillis = 200)) {
                    GlassCard(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Text(
                            text = "No PC paired yet. Tap Pair device to connect your PC once.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Starlight.copy(alpha = 0.62f),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    devices.forEachIndexed { index, device ->
                        val selected = device.id == destinationId
                        key(device.id) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .rememberEnter(delayMillis = 190 + index * 55, slide = 14.dp),
                            ) {
                                DeviceRow(
                                    backdrop = backdrop,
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
        }

        // Floating liquid button: pair a new PC.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Night.copy(alpha = 0.78f), Night),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 22.dp, bottom = 20.dp),
        ) {
            LiquidButton(
                onClick = {
                    haptics.click()
                    onPair()
                },
                backdrop = backdrop,
                tint = if (devices.isEmpty()) AppSettings.theme.buttonTint else Color.Unspecified,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Pair device",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (devices.isEmpty()) Color.White else Starlight,
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    backdrop: Backdrop,
    device: Device,
    selected: Boolean,
    haptics: Haptics,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassCard(
        backdrop = backdrop,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = {
            if (!selected) {
                haptics.tick()
                onSelect()
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                PulsingDot(
                    color = HaloGold,
                    modifier = Modifier.size(20.dp),
                    active = true,
                )
            } else {
                StatusDot(Starlight.copy(alpha = 0.4f), size = 9.dp)
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Starlight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${device.host}:${device.port}" + if (selected) " · Destination" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) HaloGold.copy(alpha = 0.9f) else Starlight.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            RoundGlyphButton(glyph = "✎", haptics = haptics, onClick = onRename)
            Spacer(Modifier.width(6.dp))
            RoundGlyphButton(glyph = "×", haptics = haptics, onClick = onDelete, long = true)
        }
    }
}

@Composable
private fun RoundGlyphButton(
    glyph: String,
    haptics: Haptics,
    onClick: () -> Unit,
    long: Boolean = false,
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(shape)
            .background(
                if (AppSettings.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f),
            )
            .clickable {
                if (long) haptics.longPress() else haptics.click()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            style = if (long) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.68f),
        )
    }
}
