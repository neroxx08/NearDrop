package dev.neroxx08.neardrop.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.transfer.SendProgress
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.glass.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassStrongTint
import dev.neroxx08.neardrop.ui.glass.GlassTag
import dev.neroxx08.neardrop.ui.glass.RadarGlyph
import dev.neroxx08.neardrop.ui.glass.RippleDots
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.Success
import dev.neroxx08.neardrop.util.Haptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private enum class FlowPhase { Choose, Sending, Success, Error }

private enum class TargetKind(val label: String) {
    Pc("PC"),
    Android("Android"),
}

private data class FileMeta(val name: String, val size: Long)

private fun androidKey(pc: DiscoveredPc): String = "${pc.host}:${pc.port}"

/**
 * In-app send flow.
 * 1. Choose: the selected files on top, then a liquid dock to pick the kind of
 *    device (PC or Android) and the exact device, with the tabs and Cancel side
 *    by side.
 * 2. Sending: real progress (bytes, percent, speed).
 * 3. Success / Error.
 */
@Composable
fun SendFlowScreen(
    backdrop: Backdrop,
    files: List<Uri>,
    destination: Device?,
    devices: List<Device>,
    store: DeviceStore,
    transfer: TransferService,
    haptics: Haptics,
    initialAndroid: DiscoveredPc? = null,
    autoStart: Boolean = false,
    onChoosePc: (Device) -> Unit,
    onClose: () -> Unit,
    onSent: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(FlowPhase.Choose) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var metas by remember { mutableStateOf<List<FileMeta>>(emptyList()) }
    var sentNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeName by remember { mutableStateOf<String?>(null) }
    val progressFlow = remember { MutableStateFlow<SendProgress?>(null) }
    val progress by progressFlow.collectAsState()

    var kind by remember {
        mutableStateOf(if (initialAndroid != null) TargetKind.Android else TargetKind.Pc)
    }
    val pcDevices = remember {
        mutableStateListOf<Device>().apply {
            addAll(devices)
            val initial = destination
            if (initial != null && none { it.id == initial.id }) add(initial)
        }
    }
    var selectedPcId by remember {
        mutableStateOf(destination?.id ?: devices.firstOrNull()?.id)
    }
    val androidDevices = remember {
        mutableStateListOf<DiscoveredPc>().apply { initialAndroid?.let { add(it) } }
    }
    var selectedAndroidKey by remember {
        mutableStateOf(initialAndroid?.let { androidKey(it) })
    }
    var scanningAndroid by remember { mutableStateOf(false) }
    var scanRound by remember { mutableIntStateOf(0) }
    var showPair by remember { mutableStateOf(false) }

    var lastBytes by remember { mutableStateOf(0L) }
    var lastTime by remember { mutableStateOf(0L) }
    var speedBytesPerSec by remember { mutableStateOf(0.0) }
    var awaitingApproval by remember { mutableStateOf(false) }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(
            1f,
            spring(dampingRatio = 0.86f, stiffness = 300f, visibilityThreshold = 0.001f),
        )
    }

    LaunchedEffect(files) {
        metas = withContext(Dispatchers.IO) {
            files.map { uri -> FileMeta(displayName(context, uri), fileSize(context, uri)) }
        }
    }

    // Android phones on the same Wi-Fi answer discovery while their Receive tab is open.
    LaunchedEffect(kind, scanRound) {
        if (kind != TargetKind.Android || phase != FlowPhase.Choose || autoStart) return@LaunchedEffect
        scanningAndroid = true
        val found = withContext(Dispatchers.IO) { NearDropClient.discover(3500) }
            .filter { it.isAndroid && it.token != null }
        androidDevices.clear()
        androidDevices.addAll(found)
        if (androidDevices.none { androidKey(it) == selectedAndroidKey }) {
            selectedAndroidKey = androidDevices.firstOrNull()?.let { androidKey(it) }
        }
        scanningAndroid = false
    }

    val pcTarget = pcDevices.firstOrNull { it.id == selectedPcId } ?: pcDevices.firstOrNull()
    val androidTarget = androidDevices.firstOrNull { androidKey(it) == selectedAndroidKey }?.toAndroidDevice()
    val target: Device? = when (kind) {
        TargetKind.Pc -> pcTarget
        TargetKind.Android -> androidTarget
    }

    // Smooth speed estimate from progress updates.
    LaunchedEffect(progress) {
        val p = progress ?: return@LaunchedEffect
        val now = SystemClock.elapsedRealtime()
        val sent = p.sent.takeIf { it >= 0 } ?: p.fileSent
        if (lastTime > 0L && now > lastTime) {
            val dt = (now - lastTime) / 1000.0
            val db = (sent - lastBytes).coerceAtLeast(0L).toDouble()
            val instant = db / dt
            speedBytesPerSec = if (speedBytesPerSec <= 0.0) instant else speedBytesPerSec * 0.65 + instant * 0.35
        }
        lastBytes = sent
        lastTime = now
    }

    fun startSend() {
        if (phase == FlowPhase.Sending) return
        val dest = target
        if (dest == null) {
            haptics.error()
            return
        }
        haptics.click()
        if (kind == TargetKind.Pc) onChoosePc(dest)
        activeName = dest.name
        phase = FlowPhase.Sending
        errorMessage = null
        progressFlow.value = null
        lastBytes = 0L
        lastTime = 0L
        speedBytesPerSec = 0.0
        awaitingApproval = kind == TargetKind.Pc && dest.token.isNullOrBlank()
        scope.launch {
            haptics.sendStart()
            try {
                transfer.send(files, dest) { p ->
                    awaitingApproval = false
                    progressFlow.value = p
                }
                awaitingApproval = false
                val names = if (metas.isNotEmpty()) metas.map { it.name } else files.map { "file" }
                sentNames = names
                val now = System.currentTimeMillis()
                val totalKnown = metas.all { it.size > 0 }
                val totalSize = if (totalKnown) metas.sumOf { it.size } else (progressFlow.value?.total ?: 0L)
                store.addSent(
                    names.map { name ->
                        DeviceStore.SentEntry(
                            name = name,
                            to = dest.name,
                            size = if (names.size == 1) totalSize else 0L,
                            at = now,
                        )
                    },
                )
                phase = FlowPhase.Success
                haptics.success()
                onSent()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                awaitingApproval = false
                errorMessage = t.message?.takeIf { it.isNotBlank() }
                    ?: "Could not send. Check the Wi-Fi and try again."
                phase = FlowPhase.Error
                haptics.error()
            }
        }
    }

    // The device was picked from the Send tab menu: start right away.
    LaunchedEffect(Unit) {
        if (autoStart) {
            activeName = target?.name
            delay(60)
            startSend()
        }
    }

    BackHandler {
        when (phase) {
            FlowPhase.Choose, FlowPhase.Success, FlowPhase.Error -> {
                haptics.tick()
                onClose()
            }
            FlowPhase.Sending -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = appear.value.coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 44.dp.toPx()
                val s = 0.975f + 0.025f * p
                scaleX = s
                scaleY = s
            },
    ) {
        val displayPhase = if (autoStart && target != null && phase == FlowPhase.Choose) {
            FlowPhase.Sending
        } else {
            phase
        }
        AnimatedContent(
            targetState = displayPhase,
            transitionSpec = {
                (
                    fadeIn(tween(260)) +
                        slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 12 } +
                        scaleIn(initialScale = 0.975f, animationSpec = tween(360))
                    ) togetherWith (
                    fadeOut(tween(180)) +
                        slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 18 }
                    )
            },
            label = "send-phase",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                FlowPhase.Choose -> ChooseContent(
                    backdrop = backdrop,
                    files = files,
                    metas = metas,
                    kind = kind,
                    onKindChange = { next ->
                        if (next != kind) {
                            kind = next
                            if (next == TargetKind.Android) scanRound++
                        }
                    },
                    haptics = haptics,
                    pcDevices = pcDevices,
                    selectedPcId = selectedPcId,
                    onSelectPc = { device ->
                        selectedPcId = device.id
                        onChoosePc(device)
                    },
                    androidDevices = androidDevices,
                    selectedAndroidKey = selectedAndroidKey,
                    onSelectAndroid = { pc -> selectedAndroidKey = androidKey(pc) },
                    scanningAndroid = scanningAndroid,
                    onScanAndroid = { scanRound++ },
                    onPair = { showPair = true },
                    targetName = target?.name,
                    onSend = { startSend() },
                    onClose = onClose,
                )

                FlowPhase.Sending -> SendingContent(
                    backdrop = backdrop,
                    files = files,
                    metas = metas,
                    destinationName = activeName,
                    progress = progress,
                    speedBytesPerSec = speedBytesPerSec,
                    awaitingApproval = awaitingApproval,
                )

                FlowPhase.Success -> SuccessContent(
                    backdrop = backdrop,
                    files = files,
                    metas = metas,
                    sentNames = sentNames,
                    destinationName = activeName,
                    haptics = haptics,
                    onClose = onClose,
                )

                FlowPhase.Error -> ErrorContent(
                    backdrop = backdrop,
                    message = errorMessage,
                    canRetry = target != null,
                    onClose = onClose,
                    onRetry = { startSend() },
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
                    onChoosePc(device)
                    pcDevices.removeAll { it.id == device.id }
                    pcDevices.add(device)
                    selectedPcId = device.id
                    showPair = false
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Step 1: Choose the destination
// ---------------------------------------------------------------------------

@Composable
private fun ChooseContent(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    kind: TargetKind,
    onKindChange: (TargetKind) -> Unit,
    haptics: Haptics,
    pcDevices: List<Device>,
    selectedPcId: String?,
    onSelectPc: (Device) -> Unit,
    androidDevices: List<DiscoveredPc>,
    selectedAndroidKey: String?,
    onSelectAndroid: (DiscoveredPc) -> Unit,
    scanningAndroid: Boolean,
    onScanAndroid: () -> Unit,
    onPair: () -> Unit,
    targetName: String?,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = {
                    haptics.click()
                    onClose()
                },
                backdrop = backdrop,
                height = 42.dp,
            ) {
                Text("←", style = MaterialTheme.typography.titleMedium, color = Starlight)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (files.size == 1) "Send 1 file" else "Send ${files.size} files",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Starlight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Pick a device, then send.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.56f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        FilesCard(
            backdrop = backdrop,
            files = files,
            metas = metas,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        Spacer(Modifier.height(12.dp))

        DeviceDock(
            backdrop = backdrop,
            kind = kind,
            onKindChange = onKindChange,
            haptics = haptics,
            pcDevices = pcDevices,
            selectedPcId = selectedPcId,
            onSelectPc = onSelectPc,
            androidDevices = androidDevices,
            selectedAndroidKey = selectedAndroidKey,
            onSelectAndroid = onSelectAndroid,
            scanningAndroid = scanningAndroid,
            onScanAndroid = onScanAndroid,
            onPair = onPair,
            targetName = targetName,
            onSend = onSend,
            onClose = onClose,
        )
    }
}

@Composable
private fun FilesCard(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    modifier: Modifier = Modifier,
) {
    val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
    GlassCard(
        backdrop = backdrop,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SELECTED",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Starlight.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = buildString {
                    append(files.size)
                    append(if (files.size == 1) " file" else " files")
                    if (totalSize > 0L) append(" · ${formatBytes(totalSize)}")
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = HaloGold,
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(files, key = { index, uri -> "$index:$uri" }) { index, _ ->
                val meta = metas.getOrNull(index)
                val name = meta?.name ?: "file_${index + 1}"
                val size = meta?.size ?: -1L
                val ext = name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(
                            delayMillis = minOf(index, 8) * 32,
                            slide = 10.dp,
                            startScale = 0.98f,
                        )
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        HaloBlue.copy(alpha = 0.22f),
                                        HaloGold.copy(alpha = 0.10f),
                                    ),
                                ),
                            )
                            .border(1.dp, Starlight.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                            ),
                            color = HaloGold,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Starlight.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (size > 0L) {
                            Text(
                                text = formatBytes(size),
                                style = MaterialTheme.typography.labelSmall,
                                color = Starlight.copy(alpha = 0.45f),
                            )
                        }
                    }
                }
            }
            if (metas.isEmpty() && files.isNotEmpty()) {
                item {
                    Text(
                        text = "Reading file details…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.45f),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceDock(
    backdrop: Backdrop,
    kind: TargetKind,
    onKindChange: (TargetKind) -> Unit,
    haptics: Haptics,
    pcDevices: List<Device>,
    selectedPcId: String?,
    onSelectPc: (Device) -> Unit,
    androidDevices: List<DiscoveredPc>,
    selectedAndroidKey: String?,
    onSelectAndroid: (DiscoveredPc) -> Unit,
    scanningAndroid: Boolean,
    onScanAndroid: () -> Unit,
    onPair: () -> Unit,
    targetName: String?,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    val panelShape = RoundedCornerShape(28.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val panelModifier = if (AppSettings.liquidGlass) {
            Modifier.liquidGlass(
                backdrop = backdrop,
                shape = panelShape,
                tint = GlassStrongTint,
                blurRadius = 20.dp,
                lensHeight = 12.dp,
                lensAmount = 20.dp,
            )
        } else {
            Modifier
                .background(
                    if (AppSettings.isDark) Color(0xFF0E1014) else Color.White,
                    panelShape,
                )
                .border(
                    1.dp,
                    if (AppSettings.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                    panelShape,
                )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(panelModifier)
                .clip(panelShape)
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CHOOSE A DEVICE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f),
                )
                when (kind) {
                    TargetKind.Pc -> Text(
                        text = "+ Pair a PC",
                        style = MaterialTheme.typography.labelMedium,
                        color = HaloGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                haptics.click()
                                onPair()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    TargetKind.Android -> Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !scanningAndroid) {
                                haptics.click()
                                onScanAndroid()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (scanningAndroid) "Scanning" else "Scan again",
                            style = MaterialTheme.typography.labelMedium,
                            color = HaloGold,
                        )
                        if (scanningAndroid) {
                            RippleDots(
                                color = HaloGold,
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(10.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            AnimatedContent(
                targetState = kind,
                transitionSpec = {
                    val dir = if (targetState == TargetKind.Android) 1 else -1
                    (
                        fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 8 * dir }
                        ) togetherWith fadeOut(tween(140))
                },
                label = "target-kind",
            ) { activeKind ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (activeKind) {
                        TargetKind.Pc -> {
                            if (pcDevices.isEmpty()) {
                                Text(
                                    text = "No PC paired yet. Tap “+ Pair a PC” above, or switch to Android.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Starlight.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                )
                            } else {
                                pcDevices.forEachIndexed { index, device ->
                                    key(device.id) {
                                        DeviceChoiceRow(
                                            selected = device.id == (selectedPcId ?: pcDevices.firstOrNull()?.id),
                                            title = device.name,
                                            subtitle = "${device.host}:${device.port}",
                                            glyphKind = 0,
                                            haptics = haptics,
                                            onClick = { onSelectPc(device) },
                                            modifier = Modifier.rememberEnter(
                                                delayMillis = index * 45,
                                                slide = 10.dp,
                                                startScale = 0.98f,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        TargetKind.Android -> {
                            if (scanningAndroid && androidDevices.isEmpty()) {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RadarGlyph(
                                        active = true,
                                        color = HaloGold,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = "Looking for NearDrop phones on this Wi-Fi…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Starlight.copy(alpha = 0.64f),
                                    )
                                }
                            } else if (androidDevices.isEmpty()) {
                                Column(modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)) {
                                    Text(
                                        text = "No Android phone found. Open NearDrop on the other phone and stay on its Receive tab, on the same Wi-Fi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Starlight.copy(alpha = 0.62f),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Or share from Gallery → NearDrop and tap the two phones together.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Starlight.copy(alpha = 0.45f),
                                    )
                                }
                            } else {
                                androidDevices.forEachIndexed { index, pc ->
                                    key(androidKey(pc)) {
                                        DeviceChoiceRow(
                                            selected = androidKey(pc) == (selectedAndroidKey ?: androidDevices.firstOrNull()?.let { androidKey(it) }),
                                            title = pc.name,
                                            subtitle = "Android phone · ${pc.host}",
                                            glyphKind = 1,
                                            haptics = haptics,
                                            onClick = { onSelectAndroid(pc) },
                                            modifier = Modifier.rememberEnter(
                                                delayMillis = index * 45,
                                                slide = 10.dp,
                                                startScale = 0.98f,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        LiquidButton(
            onClick = { onSend() },
            backdrop = backdrop,
            enabled = targetName != null,
            tint = if (targetName != null) AppSettings.theme.buttonTint else Color.Unspecified,
            height = 54.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (targetName != null) "Send to $targetName" else "Choose a device first",
                style = MaterialTheme.typography.labelLarge,
                color = if (targetName != null) Color.White else Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidBottomTabs(
                selectedTabIndex = { kind.ordinal },
                onTabSelected = { index ->
                    val next = TargetKind.entries.getOrNull(index)
                    if (next != null && next != kind) {
                        haptics.select()
                        onKindChange(next)
                    }
                },
                backdrop = backdrop,
                tabsCount = TargetKind.entries.size,
                modifier = Modifier.weight(1f),
            ) {
                TargetKind.entries.forEach { entry ->
                    LiquidBottomTab(
                        onClick = {
                            if (entry != kind) {
                                haptics.tick()
                                onKindChange(entry)
                            }
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DeviceKindGlyph(kind = entry.ordinal, color = Starlight, modifier = Modifier.size(18.dp))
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
            LiquidButton(
                onClick = {
                    haptics.click()
                    onClose()
                },
                backdrop = backdrop,
                height = 64.dp,
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight)
            }
        }
    }
}

@Composable
private fun DeviceChoiceRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    glyphKind: Int,
    haptics: Haptics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) HaloGold.copy(alpha = 0.15f) else Starlight.copy(alpha = 0.045f),
        animationSpec = tween(220),
        label = "choice-bg",
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) HaloGold.copy(alpha = 0.5f) else Starlight.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "choice-border",
    )
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 420f),
        label = "choice-dot",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(1.5.dp, if (selected) HaloGold else Starlight.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = dotScale
                    }
                    .clip(CircleShape)
                    .background(HaloGold),
            )
        }
        Spacer(Modifier.width(10.dp))
        DeviceKindGlyph(
            kind = glyphKind,
            color = if (selected) HaloGold else Starlight.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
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
        if (selected) {
            Spacer(Modifier.width(6.dp))
            GlassTag("Selected", color = HaloGold)
        }
    }
}

// ---------------------------------------------------------------------------
// Step 2: Sending
// ---------------------------------------------------------------------------

@Composable
private fun SendingContent(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    destinationName: String?,
    progress: SendProgress?,
    speedBytesPerSec: Double,
    awaitingApproval: Boolean,
) {
    val p = progress
    val total = p?.total ?: -1L
    val sent = p?.sent ?: -1L
    val fraction = when {
        total > 0L && sent >= 0L -> (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        p != null && p.fileSize > 0L -> {
            // Unknown total: show progress of the current file only.
            val base = p.fileIndex - 1
            ((base + (p.fileSent.toFloat() / p.fileSize)).toFloat() / p.fileCount)
                .coerceIn(0f, 1f)
        }
        else -> 0f
    }
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(240),
        label = "send-fraction",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiquidButton(
                onClick = {},
                backdrop = backdrop,
                enabled = false,
                height = 42.dp,
            ) {
                Text("←", style = MaterialTheme.typography.titleMedium, color = Starlight)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sending",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Starlight,
                )
                Text(
                    text = destinationName?.let { "to $it" } ?: "to your device",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.58f),
                )
            }
            GlassTag(AppSettings.theme.label, color = HaloGold)
        }

        Spacer(Modifier.height(18.dp))

        Box(modifier = Modifier.rememberEnter(delayMillis = 60)) {
            GlassCard(
                backdrop = backdrop,
                shape = RoundedCornerShape(32.dp),
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(178.dp)) {
                        ProgressRing(fraction = animated, modifier = Modifier.fillMaxSize())
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when {
                                    awaitingApproval -> "?"
                                    p != null && (total > 0L || p.fileSize > 0L) -> "${(fraction * 100).roundToInt()}%"
                                    else -> "…"
                                },
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp),
                                color = if (awaitingApproval) HaloGold else Starlight,
                            )
                            Text(
                                text = when {
                                    awaitingApproval -> "Allow on PC"
                                    p != null -> "${p.fileIndex} of ${p.fileCount}"
                                    else -> "Preparing"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = p?.fileName ?: (metas.firstOrNull()?.name ?: "Preparing files…"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Starlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                awaitingApproval -> "Waiting for approval on the PC…"
                                total > 0L && sent >= 0L -> "${formatBytes(sent)} / ${formatBytes(total)}"
                                sent > 0L -> formatBytes(sent)
                                else -> "Waiting for the device…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (awaitingApproval) HaloGold else Starlight.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                        if (speedBytesPerSec > 0.0 && !awaitingApproval) {
                            Text(
                                text = "· " + String.format(Locale.US, "%.1f MB/s", speedBytesPerSec / (1024.0 * 1024.0)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HaloGold,
                            )
                        }
                    }
                    if (metas.isEmpty() && files.isNotEmpty()) {
                        Text(
                            text = "Reading file details…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.45f),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .rememberEnter(delayMillis = 140)
                .fillMaxWidth(),
        ) {
            FileListCard(backdrop, files, metas, limit = 5, title = "In this send")
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Keep NearDrop open until the send finishes.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------
// Step 3: Success and error
// ---------------------------------------------------------------------------

@Composable
private fun SuccessContent(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    sentNames: List<String>,
    destinationName: String?,
    haptics: Haptics,
    onClose: () -> Unit,
) {
    val burst = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        burst.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 240f))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.rememberEnter(delayMillis = 30)) {
            GlassCard(
                backdrop = backdrop,
                shape = RoundedCornerShape(32.dp),
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SuccessBurst(
                            progress = burst.value,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .graphicsLayer {
                                    val s = (0.5f + 0.5f * burst.value).coerceIn(0f, 1.15f)
                                    scaleX = s
                                    scaleY = s
                                }
                                .background(Success.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "✓",
                                style = MaterialTheme.typography.displaySmall,
                                color = Success,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Sent to ${destinationName ?: "your device"}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
                    Text(
                        text = buildString {
                            append("${files.size} file${if (files.size > 1) "s" else ""}")
                            if (totalSize > 0L) append(" · ${formatBytes(totalSize)}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.65f),
                    )
                    if (sentNames.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            sentNames.take(6).forEachIndexed { index, name ->
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Starlight.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.rememberEnter(
                                        delayMillis = 180 + index * 45,
                                        slide = 8.dp,
                                        startScale = 0.98f,
                                    ),
                                )
                            }
                            if (sentNames.size > 6) {
                                Text(
                                    text = "+ ${sentNames.size - 6} more",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HaloGold,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                onClose()
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier
                .fillMaxWidth()
                .rememberEnter(delayMillis = 120),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun SuccessBurst(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val p = progress.coerceIn(0f, 1.2f)
        if (p <= 0.01f) return@Canvas
        val c = center
        val base = size.minDimension * 0.34f
        for (ring in 0..2) {
            val t = (p - ring * 0.10f).coerceIn(0f, 1f)
            if (t <= 0f) continue
            drawCircle(
                color = Success.copy(alpha = (1f - t) * 0.55f),
                radius = base * (0.75f + 0.65f * t + ring * 0.16f),
                center = c,
                style = Stroke(width = 2.dp.toPx() * (1f - 0.4f * t), cap = StrokeCap.Round),
            )
        }
        // Little sparkles around the badge.
        val angles = floatArrayOf(-150f, -35f, 20f, 110f, 205f)
        angles.forEachIndexed { i, deg ->
            val a = Math.toRadians(deg.toDouble())
            val dist = base * (1.0f + 0.55f * p + (i % 2) * 0.16f)
            val x = c.x + (dist * Math.cos(a)).toFloat()
            val y = c.y + (dist * Math.sin(a)).toFloat()
            val alpha = (1f - (p - 0.2f).coerceIn(0f, 1f)) * 0.9f
            if (alpha > 0.01f) {
                drawCircle(
                    color = HaloGold.copy(alpha = alpha * 0.85f),
                    radius = (2.2f + (i % 2)) * density,
                    center = Offset(x, y),
                )
            }
        }
    }
}

@Composable
private fun ErrorContent(
    backdrop: Backdrop,
    message: String?,
    canRetry: Boolean,
    onClose: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.rememberEnter(delayMillis = 30)) {
            GlassCard(
                backdrop = backdrop,
                shape = RoundedCornerShape(32.dp),
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .background(Danger.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "!",
                            style = MaterialTheme.typography.displaySmall,
                            color = Danger,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Send failed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message ?: "Could not send. Check the Wi-Fi and try again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.rememberEnter(delayMillis = 110),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidButton(
                onClick = onClose,
                backdrop = backdrop,
                modifier = Modifier.weight(1f),
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge, color = Starlight)
            }
            if (canRetry) {
                LiquidButton(
                    onClick = onRetry,
                    backdrop = backdrop,
                    tint = AppSettings.theme.buttonTint,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Try again", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 11.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = Starlight.copy(alpha = 0.10f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (fraction > 0.001f) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(HaloBlue, HaloGold, HaloBlue),
                    center = center,
                ),
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Small bright bead at the tip of the arc.
            val angle = Math.toRadians((-90f + 360f * fraction).toDouble())
            val radius = (size.minDimension - stroke) / 2f
            val cx = center.x + (radius * Math.cos(angle)).toFloat()
            val cy = center.y + (radius * Math.sin(angle)).toFloat()
            drawCircle(HaloGold.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = Offset(cx, cy))
            drawCircle(Starlight, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
private fun FileListCard(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    limit: Int,
    title: String,
) {
    GlassCard(
        backdrop = backdrop,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.3.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = Starlight.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(10.dp))
        val count = maxOf(files.size, metas.size)
        for (index in 0 until minOf(count, limit)) {
            val meta = metas.getOrNull(index)
            val name = meta?.name ?: "file_${index + 1}"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Starlight.copy(alpha = 0.07f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "▤",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HaloBlue,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (meta != null && meta.size > 0L) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatBytes(meta.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.45f),
                    )
                }
            }
        }
        if (count > limit) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "+ ${count - limit} more file${if (count - limit > 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = HaloGold,
            )
        }
    }
}

internal fun displayName(context: Context, uri: Uri): String = try {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
        ?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "file"
} catch (_: Throwable) {
    "file"
}

internal fun fileSize(context: Context, uri: Uri): Long = try {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } ?: -1L
} catch (_: Throwable) {
    -1L
}
