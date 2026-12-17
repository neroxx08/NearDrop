package dev.neroxx08.neardrop.ui

import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.ShareActivity
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.GlassTextField
import dev.neroxx08.neardrop.ui.glass.LiquidBackdrop
import dev.neroxx08.neardrop.ui.glass.StatusDot
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.glass.formatRelativeTime
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Night
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.Changelog
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay

private const val TAB_SEND = 0
private const val TAB_RECEIVE = 1
private const val TAB_SETTINGS = 2
private val TAB_LABELS = listOf("Send", "Receive", "Settings")
private const val TAB_COUNT = 3

/**
 * Main app: liquid glass shell with three tabs (Send, Receive, Settings),
 * direct in-app file sending. Device management lives inside Settings.
 */
@Composable
fun AppScreen(
    store: DeviceStore,
    onPreview: () -> Unit,
    airDropDemo: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(TAB_SEND) }
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.devices()) } }
    var destinationId by remember {
        mutableStateOf(store.destinationId ?: store.devices().firstOrNull()?.id)
    }
    val destination = devices.firstOrNull { it.id == destinationId } ?: devices.firstOrNull()
    var history by remember { mutableStateOf(store.sentHistory()) }
    var deviceName by remember { mutableStateOf(store.thisDeviceName) }
    var showPicker by remember { mutableStateOf(false) }
    var showPair by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Device?>(null) }
    var deleteTarget by remember { mutableStateOf<Device?>(null) }
    var sendFiles by remember { mutableStateOf<List<Uri>?>(null) }
    var showSetup by remember { mutableStateOf(!AppSettings.setupDone) }
    var showWhatsNew by remember { mutableStateOf(AppSettings.shouldShowWhatsNew()) }
    var showGlassSettings by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }
    var settingsPanel by remember { mutableStateOf<SettingsPanel?>(null) }
    val transfer = remember { HttpTransferService(context.applicationContext) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            haptics.select()
            sendFiles = uris
        }
    }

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

    LiquidBackdrop { backdrop ->
        Box(modifier = Modifier.fillMaxSize()) {
            BackHandler(enabled = settingsPanel != null) { settingsPanel = null }
            when (tab) {
                TAB_SEND -> SendTab(
                    backdrop = backdrop,
                    destination = destination,
                    haptics = haptics,
                    history = history,
                    onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                    onOpenPicker = { showPicker = true },
                    onPair = { showPair = true },
                    airDropDemo = airDropDemo,
                )
                TAB_RECEIVE -> ReceiveTab()
                else -> SettingsTab(
                    backdrop = backdrop,
                    openPanel = settingsPanel,
                    onOpenPanel = { settingsPanel = it },
                    onOpenDevices = { showDevices = true },
                )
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
                                    tabBarFade.copy(alpha = 0.86f),
                                    tabBarFade,
                                ),
                            ),
                        ),
                ) {
                    val glassEnabled = AppSettings.liquidGlass
                    LiquidBottomTabs(
                        selectedTabIndex = { tab },
                        onTabSelected = { index ->
                            if (index != tab) {
                                haptics.select()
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
                                        haptics.tick()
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

            // Devices management moved out of the tab bar: opened from Settings.
            if (showDevices) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Night),
                ) {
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
                        onRename = { device ->
                            renameTarget = device
                        },
                        onDelete = { device ->
                            deleteTarget = device
                        },
                        onPair = { showPair = true },
                        onBack = { showDevices = false },
                    )
                }
            }

            // Settings tile sheets sit above the tab bar, like the other app sheets.
            settingsPanel?.let { panel ->
                when (panel) {
                    SettingsPanel.Appearance -> AppearanceSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onOpenGlassSettings = { showGlassSettings = true },
                    )
                    SettingsPanel.Animation -> AnimationSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onPreview = {
                            context.startActivity(
                                Intent(context, ShareActivity::class.java)
                                    .putExtra(ShareActivity.EXTRA_DEMO, true),
                            )
                        },
                    )
                    SettingsPanel.Experience -> ExperienceSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                    )
                    SettingsPanel.Updates -> UpdatesSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onOpenWhatsNew = {
                            settingsPanel = null
                            showWhatsNew = true
                        },
                    )
                    SettingsPanel.About -> AboutSettingsSheet(
                        backdrop = backdrop,
                        onDismiss = { settingsPanel = null },
                        onOpenSetup = {
                            settingsPanel = null
                            showSetup = true
                        },
                    )
                }
            }

            if (showPicker) {
                DevicePickerSheet(
                    backdrop = backdrop,
                    devices = devices,
                    destinationId = destination?.id,
                    onSelect = { device ->
                        chooseDestination(device)
                        showPicker = false
                    },
                    onDelete = { device -> deleteTarget = device },
                    onPair = {
                        showPicker = false
                        showPair = true
                    },
                    onDismiss = { showPicker = false },
                )
            }

            if (showGlassSettings) {
                LiquidGlassSheet(
                    backdrop = backdrop,
                    onDismiss = { showGlassSettings = false },
                )
            }

            if (showPair) {
                PairDeviceSheet(
                    backdrop = backdrop,
                    phoneId = store.phoneId,
                    phoneName = store.thisDeviceName,
                    onDismiss = { showPair = false },
                    onPaired = { device ->
                        chooseDestination(device)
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

            sendFiles?.let { files ->
                SendFlowScreen(
                    backdrop = backdrop,
                    files = files,
                    destination = destination,
                    store = store,
                    transfer = transfer,
                    haptics = haptics,
                    onClose = { sendFiles = null },
                    onSent = { history = store.sentHistory() },
                )
            }

            if (showSetup) {
                SetupScreen(
                    backdrop = backdrop,
                    store = store,
                    canClose = AppSettings.setupDone,
                    onClose = { showSetup = false },
                    onDone = { showSetup = false },
                )
            }

            if (showWhatsNew) {
                val note = Changelog.current() ?: Changelog.releases.first()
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
private fun ReceiveTab() {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { AndroidReceiver.ensureStarted(context) }
    val received = AndroidReceiver.received
    val listening = AndroidReceiver.listening
    val nfcAdapter = remember {
        runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    }
    val hasNfc = nfcAdapter != null
    val nfcOn = runCatching { nfcAdapter?.isEnabled == true }.getOrDefault(false)
    var flashOn by remember { mutableStateOf(false) }
    var lastCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(received.size) {
        if (received.size > lastCount) {
            lastCount = received.size
            haptics.success()
            flashOn = true
            delay(420)
            flashOn = false
        } else if (received.size < lastCount) {
            lastCount = received.size
        }
    }
    val flash by animateFloatAsState(
        targetValue = if (flashOn) 0.55f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "receive-flash",
    )
    val newestId = received.firstOrNull()?.id
    Box(modifier = Modifier.fillMaxSize()) {
        TopSuctionLight(
            intensity = 0.6f + flash,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 124.dp),
        ) {
            GlassHeader(title = "Receive", subtitle = "Get files from your PC or another Android phone.")
            Spacer(Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NfcGlyph(
                    color = if (hasNfc && nfcOn) HaloGold else Starlight.copy(alpha = 0.45f),
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !hasNfc -> "Waiting to receive"
                            !nfcOn -> "Turn on NFC to receive by tap"
                            else -> "Tap phones to receive"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = when {
                            !hasNfc -> "Files sent from your PC or another phone appear here."
                            !nfcOn -> "NearDrop needs NFC on this phone to read the other phone's tag."
                            else -> "Open Share on the other phone, then hold the two phones together. The photos fly in over Wi-Fi."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.6f),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusDot(if (listening) HaloGold else Starlight.copy(alpha = 0.4f))
                Text(
                    text = if (listening) "Listening on Wi-Fi" else "Starting receiver…",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 0.4.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = Starlight.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.height(8.dp))
            if (received.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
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
                        text = "Files and photos sent from your PC or another Android phone will appear here. Keep both devices on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.64f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(14.dp))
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
                            fresh = item.id == newestId,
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
private fun ReceivedCard(item: ReceivedItem, fresh: Boolean, modifier: Modifier = Modifier) {
    val enter = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (fresh) enter.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = 260f))
    }
    Row(
        modifier = modifier
            .graphicsLayer {
                val p = enter.value.coerceIn(0f, 1f)
                translationY = (1f - p) * -46.dp.toPx()
                alpha = p
                val s = 0.86f + 0.14f * p
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (AppSettings.isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
            )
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

@Composable
private fun SendTab(
    backdrop: Backdrop,
    destination: Device?,
    haptics: dev.neroxx08.neardrop.util.Haptics,
    history: List<DeviceStore.SentEntry>,
    onPickFiles: () -> Unit,
    onOpenPicker: () -> Unit,
    onPair: () -> Unit,
    airDropDemo: Boolean = false,
) {
    val paired = destination?.isPaired == true
    val accentTint = AppSettings.theme.buttonTint
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 214.dp),
        ) {
            GlassHeader(title = "NearDrop", subtitle = "Share in a swipe.")
            Spacer(Modifier.height(32.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "SENDING TO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusDot(if (paired) HaloGold else Starlight.copy(alpha = 0.4f))
                    Text(
                        text = destination?.name ?: "No PC paired yet",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (destination != null) {
                        "${destination.host}:${destination.port}"
                    } else {
                        "Pair your PC to start sending."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(36.dp))
                LiquidButton(
                    onClick = {
                        haptics.click()
                        if (paired) onPickFiles() else onPair()
                    },
                    backdrop = backdrop,
                    tint = accentTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (paired) "Choose files" else "Pair a PC",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (paired) {
                        "Pick photos, videos, PDFs, zips — any file. It goes straight to ${destination?.name} over Wi-Fi."
                    } else {
                        "Pair your PC once, then pick any files and send them straight from this app."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            Spacer(Modifier.height(28.dp))
            AirDropNearbySection(demo = airDropDemo)

            if (history.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "RECENT SENDS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(4.dp))
                history.take(5).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("✓", style = MaterialTheme.typography.bodyMedium, color = HaloGold)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Starlight.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(
                                    entry.to.takeIf { it.isNotBlank() }?.let { "to $it" },
                                    entry.size.takeIf { it > 0L }?.let { formatBytes(it) },
                                    formatRelativeTime(entry.at).takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Starlight.copy(alpha = 0.45f),
                            )
                        }
                    }
                }
            }
        }

        // Liquid glass button at the bottom: pick the destination device.
        LiquidButton(
            onClick = {
                haptics.click()
                onOpenPicker()
            },
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 88.dp)
                .fillMaxWidth(),
        ) {
            Text(
                text = "Destination device",
                style = MaterialTheme.typography.labelLarge,
                color = Starlight,
            )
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
    haptics: dev.neroxx08.neardrop.util.Haptics,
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
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 124.dp),
        ) {
            LiquidButton(
                onClick = {
                    haptics.click()
                    onBack()
                },
                backdrop = backdrop,
            ) {
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.labelLarge,
                    color = Starlight,
                )
            }
            Spacer(Modifier.height(14.dp))
            GlassHeader(title = "Devices", subtitle = "This phone and the PCs it can send to.")
            Spacer(Modifier.height(28.dp))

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

            Spacer(Modifier.height(28.dp))

            Text(
                text = "PAIRED PCS",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Starlight.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(6.dp))
            if (devices.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "No PC paired yet. Tap Pair device to connect your PC once.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.55f),
                )
            } else {
                devices.forEach { device ->
                    val selected = device.id == destinationId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !selected) { onSelect(device) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDot(if (selected) HaloGold else Starlight.copy(alpha = 0.4f))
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
                                color = if (selected) HaloGold.copy(alpha = 0.85f) else Starlight.copy(alpha = 0.45f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "✎",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Starlight.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptics.click()
                                    onRename(device)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                        Text(
                            text = "×",
                            style = MaterialTheme.typography.titleLarge,
                            color = Starlight.copy(alpha = 0.55f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptics.longPress()
                                    onDelete(device)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Liquid glass button at the bottom: pair a new device.
        LiquidButton(
            onClick = {
                haptics.click()
                onPair()
            },
            backdrop = backdrop,
            tint = if (devices.isEmpty()) AppSettings.theme.buttonTint else Color.Unspecified,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .fillMaxWidth(),
        ) {
            Text(
                text = "Pair device",
                style = MaterialTheme.typography.labelLarge,
                color = if (devices.isEmpty()) Color.White else Starlight,
            )
        }
    }
}
