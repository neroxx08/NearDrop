@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package dev.neroxx08.neardrop.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.transfer.Preflight
import dev.neroxx08.neardrop.transfer.PreflightResult
import dev.neroxx08.neardrop.transfer.SendProgress
import dev.neroxx08.neardrop.transfer.TransferManager
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.transfer.TransferStatus
import dev.neroxx08.neardrop.ui.m3.BrandMark
import dev.neroxx08.neardrop.ui.m3.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdEmptyHint
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.ui.m3.formatBytes
import dev.neroxx08.neardrop.ui.m3.rememberEnter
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
 * In-app send flow, fully Material 3 Expressive.
 *
 * 1. Choose: the selected files on a large expressive card, then a device dock
 *    with an expressive ToggleButton group (PC / Android), a device list built
 *    with Material 3 ListItems and a SplitButtonLayout to send.
 * 2. Sending: real progress with the official wavy progress indicators,
 *    including the `? · Allow on PC/phone` state while an unknown device asks for access.
 * 3. Success / Error: expressive result cards with MaterialShapes badges.
 */
@Composable
fun SendFlowScreen(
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
            addAll(devices.filter { it.canSend })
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
    var showAddDevice by remember { mutableStateOf(false) }
    var deviceTick by remember { mutableIntStateOf(0) }

    var speedBytesPerSec by remember { mutableStateOf(0.0) }
    var etaSeconds by remember { mutableStateOf<Long?>(null) }
    var awaitingApproval by remember { mutableStateOf(false) }
    var pausedByUser by remember { mutableStateOf(false) }
    var preflight by remember { mutableStateOf<PreflightResult?>(null) }
    var checkingPreflight by remember { mutableStateOf(false) }
    var activeJobId by remember { mutableStateOf<String?>(null) }
    var failedJobId by remember { mutableStateOf<String?>(null) }
    var errorDenied by remember { mutableStateOf(false) }
    val trackedItem = activeJobId?.let { id -> TransferManager.items.firstOrNull { it.id == id } }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(
            1f,
            spring(dampingRatio = 0.82f, stiffness = 320f, visibilityThreshold = 0.001f),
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

    // Check the connection, free space and protocol whenever the target changes.
    LaunchedEffect(kind, target?.id, target?.host, target?.port, files.size, scanRound, deviceTick, phase) {
        if (phase != FlowPhase.Choose) return@LaunchedEffect
        val dest = target
        if (dest == null) {
            preflight = null
            checkingPreflight = false
            return@LaunchedEffect
        }
        checkingPreflight = true
        preflight = null
        val result = withContext(Dispatchers.IO) { Preflight.check(context, files, dest) }
        preflight = result
        checkingPreflight = false
    }

    // Follow the job in the shared queue: progress, pause and result.
    LaunchedEffect(trackedItem?.status, trackedItem?.progress?.sent, trackedItem?.progress?.fileIndex) {
        val item = trackedItem ?: return@LaunchedEffect
        if (item.progress != null) awaitingApproval = false
        progressFlow.value = item.progress
        speedBytesPerSec = item.speedBytesPerSec
        etaSeconds = item.etaSeconds
        pausedByUser = item.status == TransferStatus.Paused
        when (item.status) {
            TransferStatus.Completed -> {
                awaitingApproval = false
                val names = if (metas.isNotEmpty()) metas.map { it.name } else item.fileNames.ifEmpty { files.map { "file" } }
                sentNames = names
                val now = System.currentTimeMillis()
                val totalSize = if (item.totalBytes > 0L) item.totalBytes else item.sentBytes
                store.addSent(
                    names.map { name ->
                        DeviceStore.SentEntry(
                            name = name,
                            to = item.destinationName,
                            size = if (names.size == 1) totalSize else 0L,
                            at = now,
                        )
                    },
                )
                phase = FlowPhase.Success
                haptics.success()
                onSent()
                failedJobId = null
                activeJobId = null
                errorDenied = false
            }
            TransferStatus.Failed -> {
                awaitingApproval = false
                pausedByUser = false
                errorMessage = item.error?.takeIf { it.isNotBlank() }
                    ?: "Could not send. Check the Wi-Fi and try again."
                errorDenied = item.error.orEmpty().let { err ->
                    err.contains("denied", ignoreCase = true) || err.contains("declined", ignoreCase = true)
                }
                phase = FlowPhase.Error
                haptics.error()
                failedJobId = item.id
            }
            TransferStatus.Cancelled -> {
                awaitingApproval = false
                pausedByUser = false
                errorMessage = "Transfer cancelled."
                errorDenied = false
                phase = FlowPhase.Error
                haptics.error()
                failedJobId = null
                activeJobId = null
            }
            else -> Unit
        }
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
        speedBytesPerSec = 0.0
        etaSeconds = null
        awaitingApproval = false
        pausedByUser = false
        failedJobId = null
        activeJobId = null
        scope.launch {
            haptics.sendStart()
            val check = withContext(Dispatchers.IO) { Preflight.check(context, files, dest) }
            preflight = check
            errorDenied = false
            if (!check.ok) {
                errorMessage = check.problems.joinToString("\n").ifBlank {
                    "Check the Wi-Fi and try again."
                }
                phase = FlowPhase.Error
                haptics.error()
                return@launch
            }
            awaitingApproval = dest.token.isNullOrBlank()
            activeJobId = TransferManager.enqueue(context, files, dest, check.protocol)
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

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = appear.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 36.dp.toPx()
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
                        fadeIn(tween(240)) +
                            slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 14 } +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(340))
                        ) togetherWith (
                        fadeOut(tween(170)) +
                            slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 20 }
                        )
                },
                label = "send-phase",
                modifier = Modifier.fillMaxSize(),
            ) { current ->
                when (current) {
                    FlowPhase.Choose -> ChooseContent(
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
                        onAddDevice = { showAddDevice = true },
                        targetName = target?.name,
                        preflight = preflight,
                        checkingPreflight = checkingPreflight,
                        onSend = { startSend() },
                        onClose = onClose,
                    )

                    FlowPhase.Sending -> SendingContent(
                        files = files,
                        metas = metas,
                        destinationName = activeName,
                        progress = progress,
                        speedBytesPerSec = speedBytesPerSec,
                        etaSeconds = etaSeconds,
                        awaitingApproval = awaitingApproval,
                        paused = pausedByUser,
                        protocol = preflight?.protocol ?: trackedItem?.protocol ?: "Wi-Fi local",
                        targetName = target?.name,
                        onPause = { activeJobId?.let { TransferManager.pause(it) } },
                        onResume = { activeJobId?.let { TransferManager.resume(it) } },
                        onCancel = { activeJobId?.let { TransferManager.cancel(it) } },
                    )

                    FlowPhase.Success -> SuccessContent(
                        files = files,
                        metas = metas,
                        sentNames = sentNames,
                        destinationName = activeName,
                        haptics = haptics,
                        onClose = onClose,
                    )

                    FlowPhase.Error -> ErrorContent(
                        message = errorMessage,
                        denied = errorDenied,
                        canRetry = target != null,
                        onClose = onClose,
                        onRetry = {
                            val failed = failedJobId
                            if (failed != null) {
                                failedJobId = null
                                errorMessage = null
                                errorDenied = false
                                progressFlow.value = null
                                speedBytesPerSec = 0.0
                                etaSeconds = null
                                awaitingApproval = false
                                pausedByUser = false
                                phase = FlowPhase.Sending
                                TransferManager.resume(failed)
                            } else {
                                startSend()
                            }
                        },
                    )
                }
            }

            if (showAddDevice) {
                val known = remember(deviceTick, showAddDevice) { store.devices() }
                AddDeviceSheet(
                    knownDevices = known,
                    onDismiss = { showAddDevice = false },
                    onAdd = { device ->
                        onChoosePc(device)
                        pcDevices.removeAll { it.id == device.id }
                        pcDevices.add(device)
                        selectedPcId = device.id
                        deviceTick++
                    },
                    onTrust = { device ->
                        store.trust(device)
                        deviceTick++
                    },
                    onBlock = { device ->
                        store.block(device)
                        deviceTick++
                    },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Step 1: Choose the destination
// ---------------------------------------------------------------------------

@Composable
private fun ChooseContent(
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
    onAddDevice: () -> Unit,
    targetName: String?,
    preflight: PreflightResult?,
    checkingPreflight: Boolean,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    haptics.click()
                    onClose()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (files.size == 1) "Send 1 file" else "Send ${files.size} files",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Pick a device, then send.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        FilesCard(
            files = files,
            metas = metas,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        Spacer(Modifier.height(12.dp))

        DeviceDock(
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
            onAddDevice = onAddDevice,
            targetName = targetName,
            preflight = preflight,
            checkingPreflight = checkingPreflight,
            onSend = onSend,
            onClose = onClose,
        )
    }
}

@Composable
private fun FilesCard(
    files: List<Uri>,
    metas: List<FileMeta>,
    modifier: Modifier = Modifier,
) {
    val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
    NdCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NdSectionLabel(
                text = "Selected",
                modifier = Modifier.weight(1f),
            )
            NdTag(
                text = buildString {
                    append(files.size)
                    append(if (files.size == 1) " file" else " files")
                    if (totalSize > 0L) append(" · ${formatBytes(totalSize)}")
                },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                            delayMillis = minOf(index, 8) * 28,
                            slide = 8.dp,
                            startScale = 0.98f,
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NdIconBadge(
                        size = 42.dp,
                        shape = MaterialTheme.shapes.medium,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (size > 0L) {
                            Text(
                                text = formatBytes(size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (metas.isEmpty() && files.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NdLoadingIndicator(modifier = Modifier.size(22.dp))
                        Text(
                            text = "Reading file details…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceDock(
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
    onAddDevice: () -> Unit,
    targetName: String?,
    preflight: PreflightResult?,
    checkingPreflight: Boolean,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NdSectionLabel(text = "Choose a device", modifier = Modifier.weight(1f))
            when (kind) {
                TargetKind.Pc -> NdButton(
                    onClick = {
                        haptics.click()
                        onAddDevice()
                    },
                    style = NdButtonStyle.Text,
                    height = 36.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add device", style = MaterialTheme.typography.labelMediumEmphasized)
                }
                TargetKind.Android -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (scanningAndroid) {
                        NdLoadingIndicator(modifier = Modifier.size(22.dp))
                    }
                    NdButton(
                        onClick = {
                            haptics.click()
                            onScanAndroid()
                        },
                        enabled = !scanningAndroid,
                        style = NdButtonStyle.Text,
                        height = 36.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Scan again", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Official expressive ToggleButton group for the target kind.
        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState = menuState) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            TargetKind.entries.forEach { entry ->
                toggleableItem(
                    checked = entry == kind,
                    label = entry.label,
                    onCheckedChange = { checked ->
                        if (checked && entry != kind) {
                            haptics.tick()
                            onKindChange(entry)
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = if (entry == TargetKind.Pc) Icons.Rounded.Computer else Icons.Rounded.Smartphone,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    weight = 1f,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = kind,
            transitionSpec = {
                val dir = if (targetState == TargetKind.Android) 1 else -1
                (
                    fadeIn(tween(180)) + slideInVertically(tween(240)) { it / 10 * dir }
                    ) togetherWith fadeOut(tween(130))
            },
            label = "target-kind",
        ) { activeKind ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 172.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (activeKind) {
                    TargetKind.Pc -> {
                        if (pcDevices.isEmpty()) {
                            NdEmptyHint(
                                text = "No known PC yet. Tap “Add device” above, or switch to Android.",
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        } else {
                            pcDevices.forEachIndexed { index, device ->
                                key(device.id) {
                                    DeviceChoiceRow(
                                        selected = device.id == (selectedPcId ?: pcDevices.firstOrNull()?.id),
                                        title = device.name,
                                        subtitle = "${device.host}:${device.port}" +
                                            if (device.token.isNullOrBlank()) " · Ask on PC" else "",
                                        glyphKind = 0,
                                        badge = "Ask on PC".takeIf { device.token.isNullOrBlank() },
                                        haptics = haptics,
                                        onClick = { onSelectPc(device) },
                                        modifier = Modifier.rememberEnter(
                                            delayMillis = minOf(index, 6) * 40,
                                            slide = 8.dp,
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
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NdLoadingIndicator(modifier = Modifier.size(28.dp))
                                Text(
                                    text = "Looking for NearDrop phones on this Wi-Fi…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (androidDevices.isEmpty()) {
                            Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)) {
                                Text(
                                    text = "No Android phone found. Open NearDrop on the other phone and stay on its Receive tab, on the same Wi-Fi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Or share from Gallery → NearDrop and tap the two phones together.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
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
                                        badge = null,
                                        haptics = haptics,
                                        onClick = { onSelectAndroid(pc) },
                                        modifier = Modifier.rememberEnter(
                                            delayMillis = minOf(index, 6) * 40,
                                            slide = 8.dp,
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

        Spacer(Modifier.height(12.dp))

        if (targetName != null) {
            val pf = preflight
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    checkingPreflight -> {
                        NdLoadingIndicator(modifier = Modifier.size(16.dp))
                        Text(
                            text = "Checking connection, space and protocol…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    pf != null -> {
                        NdTag(
                            text = pf.protocol,
                            containerColor = if (pf.ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                            contentColor = if (pf.ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = if (pf.ok) pf.reason else (pf.problems.firstOrNull() ?: pf.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pf.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    else -> {
                        Text(
                            text = "NearDrop checks the connection before sending.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Expressive split button: primary Send + trailing quick action.
        SplitButtonLayout(
            modifier = Modifier.fillMaxWidth(),
            leadingButton = {
                NdButton(
                    onClick = { onSend() },
                    enabled = targetName != null && !checkingPreflight && (preflight?.ok == true),
                    style = NdButtonStyle.Primary,
                    height = 56.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (targetName != null) "Send to $targetName" else "Choose a device first",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            trailingButton = {
                FilledTonalIconButton(
                    onClick = {
                        haptics.click()
                        if (kind == TargetKind.Pc) onAddDevice() else onScanAndroid()
                    },
                    modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = if (kind == TargetKind.Pc) Icons.Rounded.Add else Icons.Rounded.Refresh,
                        contentDescription = if (kind == TargetKind.Pc) "Add device" else "Scan again",
                    )
                }
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onClose()
                },
                style = NdButtonStyle.Text,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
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
    badge: String?,
    haptics: Haptics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    val container by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(200),
        label = "choice-bg",
    )
    val border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = (if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            NdIconBadge(
                size = 40.dp,
                containerColor = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                DeviceKindGlyph(
                    kind = glyphKind,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (badge != null) {
                    NdTag(
                        text = badge,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                RadioButton(selected = selected, onClick = null)
            }
        },
        colors = ListItemDefaults.colors(containerColor = container),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(border, shape)
            .clickable {
                haptics.tick()
                onClick()
            },
    )
}

// ---------------------------------------------------------------------------
// Step 2: Sending
// ---------------------------------------------------------------------------

@Composable
private fun SendingContent(
    files: List<Uri>,
    metas: List<FileMeta>,
    destinationName: String?,
    progress: SendProgress?,
    speedBytesPerSec: Double,
    etaSeconds: Long? = null,
    awaitingApproval: Boolean,
    paused: Boolean = false,
    protocol: String = "Wi-Fi local",
    targetName: String?,
    onPause: (() -> Unit)? = null,
    onResume: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
) {
    val p = progress
    val total = p?.total ?: -1L
    val sent = p?.sent ?: -1L
    val fraction = when {
        total > 0L && sent >= 0L -> (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        p != null && p.fileSize > 0L -> {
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
            .padding(top = 10.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {}, enabled = false) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        paused -> "Paused"
                        awaitingApproval -> "Waiting for approval"
                        else -> "Sending"
                    },
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = destinationName?.let { "to $it · $protocol" } ?: protocol,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NdTag(
                text = when {
                    paused -> "Paused"
                    awaitingApproval -> "?"
                    else -> targetName ?: "Sending"
                },
                containerColor = if (awaitingApproval) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (awaitingApproval) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }

        Spacer(Modifier.height(18.dp))

        Box(modifier = Modifier.rememberEnter(delayMillis = 50)) {
            NdCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(176.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (awaitingApproval) {
                            Box(
                                modifier = Modifier
                                    .size(132.dp)
                                    .clip(MaterialShapes.Sunny.toShape())
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "?",
                                    style = MaterialTheme.typography.displayMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        } else if (p != null) {
                            CircularWavyProgressIndicator(
                                progress = { animated },
                                modifier = Modifier.size(168.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${(animated * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.displaySmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${p.fileIndex} of ${p.fileCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(132.dp)
                                    .clip(MaterialShapes.Sunny.toShape())
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                BrandMark(size = 64.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = p?.fileName ?: (metas.firstOrNull()?.name ?: "Preparing files…"),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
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
                                paused -> "Paused — tap Resume to continue"
                                awaitingApproval -> "Waiting for approval on the device…"
                                total > 0L && sent >= 0L -> "${formatBytes(sent)} / ${formatBytes(total)}"
                                sent > 0L -> formatBytes(sent)
                                else -> "Waiting for the device…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (awaitingApproval) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (speedBytesPerSec > 0.0 && !awaitingApproval && !paused) {
                            Text(
                                text = "· " + String.format(Locale.US, "%.1f MB/s", speedBytesPerSec / (1024.0 * 1024.0)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (etaSeconds != null && etaSeconds > 0L && !awaitingApproval && !paused) {
                            Text(
                                text = "· ${etaSeconds}s left",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (awaitingApproval) {
                        NdWavyLoading(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HelpOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "Allow the transfer on the PC widget to continue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        NdProgress(
                            progress = { animated },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                        )
                    }
                    if (metas.isEmpty() && files.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Reading file details…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .rememberEnter(delayMillis = 130)
                .fillMaxWidth(),
        ) {
            FileListCard(files, metas, limit = 5, title = "In this send")
        }
        if (onPause != null || onResume != null || onCancel != null) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (paused) {
                    NdButton(
                        onClick = { onResume?.invoke() },
                        style = NdButtonStyle.Primary,
                        height = 48.dp,
                        enabled = onResume != null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Resume", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                } else {
                    NdButton(
                        onClick = { onPause?.invoke() },
                        style = NdButtonStyle.Tonal,
                        height = 48.dp,
                        enabled = onPause != null && !awaitingApproval,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pause", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
                NdButton(
                    onClick = { onCancel?.invoke() },
                    style = NdButtonStyle.Outlined,
                    height = 48.dp,
                    enabled = onCancel != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Cancel", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = "Pause, resume or cancel here or from Transfers. A cut Wi-Fi resumes where it stopped.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.rememberEnter(delayMillis = 30)) {
            NdCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .graphicsLayer {
                                val s = (0.65f + 0.35f * burst.value).coerceIn(0f, 1.12f)
                                scaleX = s
                                scaleY = s
                            }
                            .clip(MaterialShapes.Burst.toShape())
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(58.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Sent to ${destinationName ?: "your device"}",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
                    NdTag(
                        text = buildString {
                            append("${files.size} file${if (files.size > 1) "s" else ""}")
                            if (totalSize > 0L) append(" · ${formatBytes(totalSize)}")
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (sentNames.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            sentNames.take(6).forEachIndexed { index, name ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .rememberEnter(
                                            delayMillis = 160 + index * 40,
                                            slide = 8.dp,
                                            startScale = 0.98f,
                                        )
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (sentNames.size > 6) {
                                Text(
                                    text = "+ ${sentNames.size - 6} more",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        NdButton(
            onClick = {
                haptics.click()
                onClose()
            },
            modifier = Modifier
                .fillMaxWidth()
                .rememberEnter(delayMillis = 110),
            style = NdButtonStyle.Primary,
        ) {
            Text("Done", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

@Composable
private fun ErrorContent(
    message: String?,
    denied: Boolean,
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
            NdCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(MaterialTheme.colorScheme.error),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onError,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (denied) "Denied" else "Send failed",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message ?: "Could not send. Check the Wi-Fi and try again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rememberEnter(delayMillis = 100),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = onClose,
                modifier = Modifier.weight(1f),
                style = NdButtonStyle.Outlined,
            ) {
                Text("Close", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            if (canRetry) {
                NdButton(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    style = NdButtonStyle.Primary,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Try again", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

@Composable
private fun FileListCard(
    files: List<Uri>,
    metas: List<FileMeta>,
    limit: Int,
    title: String,
) {
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        NdSectionLabel(text = title)
        Spacer(Modifier.height(8.dp))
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
                NdIconBadge(
                    size = 34.dp,
                    shape = MaterialTheme.shapes.small,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (meta != null && meta.size > 0L) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatBytes(meta.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (count > limit) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "+ ${count - limit} more file${if (count - limit > 1) "s" else ""}",
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.primary,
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
