package dev.neroxx08.neardrop.ui

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.nfc.NfcPhone
import dev.neroxx08.neardrop.nfc.NfcPhoneReader
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.ShareNight
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.WarmWhite
import dev.neroxx08.neardrop.util.ImageLoader
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class SendPhase { Idle, Flying, Sending, Sent }

private data class SharedFileMeta(val name: String, val size: Long, val mime: String)

/** How many photos of a batch are shown as a fanned stack; the rest fold into a +X badge. */
private const val FAN_MAX = 6
private const val FAN_STAGGER = 0.24f

/**
 * Full-screen share UI (opened from every share menu):
 * - files: photo preview or file card, swipe up to send to the PC, or tap an
 *   Android phone with NFC and the photos fly over by themselves;
 * - several photos: a fanned stack that turns gently, +X badge when there are
 *   more than six, and each card is pulled into the light one by one;
 * - text: preview card, swipe up to copy the text to the PC clipboard.
 */
@Composable
fun ShareScreen(
    uris: List<Uri>,
    text: String?,
    previews: List<ImageBitmap?>,
    isDemo: Boolean,
    inApp: Boolean = false,
    initialMode: SendMode = SendMode.TapToShare,
    demoCount: Int = 1,
    testTarget: NfcPhone? = null,
    store: DeviceStore,
    transfer: TransferService,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val density = LocalDensity.current

    // Files can be added from the in-app share screen when one was forgotten.
    var extraUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var extraPreviews by remember { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    val allUris = remember(uris, extraUris) { uris + extraUris }
    val allPreviews = remember(uris, previews, extraUris, extraPreviews) {
        List(minOf(allUris.size, FAN_MAX)) { index ->
            if (index < uris.size) previews.getOrNull(index) else extraPreviews.getOrNull(index - uris.size)
        }
    }
    LaunchedEffect(extraUris) {
        if (extraUris.isNotEmpty()) {
            extraPreviews = withContext(Dispatchers.IO) {
                extraUris.map { uri -> ImageLoader.loadPreview(context, uri, 900) }
            }
        }
    }
    val addFilesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { picked ->
        if (picked.isNotEmpty()) {
            haptics.select()
            val existing = allUris.toSet()
            extraUris = extraUris + picked.filter { it !in existing }
        }
    }

    val textMode = !isDemo && allUris.isEmpty() && !text.isNullOrBlank()
    val photoCount = if (isDemo) demoCount.coerceAtLeast(1) else maxOf(allUris.size, 1)
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.devices()) } }
    var destination by remember { mutableStateOf(store.destination()) }
    var nfcPhone by remember { mutableStateOf<NfcPhone?>(null) }
    var pendingNfc by remember { mutableStateOf<NfcPhone?>(null) }
    var pendingStart by remember { mutableStateOf<NfcPhone?>(null) }
    var nfcMessage by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showPair by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(initialMode) }
    var showLocalDevices by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(SendPhase.Idle) }
    var nfcSend by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var metas by remember { mutableStateOf<List<SharedFileMeta>>(emptyList()) }

    val stageOffset = remember { Animatable(0f) }
    var flightOrigin by remember { mutableStateOf(0f) }
    val flightMaster = remember { Animatable(0f) }
    val nfcBurst = remember { Animatable(0f) }
    val nfcFlash = remember { Animatable(0f) }

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "appear",
    )

    LaunchedEffect(allUris) {
        if (allUris.isNotEmpty()) {
            metas = withContext(Dispatchers.IO) {
                allUris.map { uri -> readMeta(context, uri) }
            }
        }
    }

    // NFC reader (sender side): a tap on another NearDrop phone starts the send by itself.
    val activity = context as? Activity
    val hasNfcHardware = remember {
        runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC) }
            .getOrDefault(false)
    }
    val nfcReader = remember(activity, hasNfcHardware) {
        if (activity != null && hasNfcHardware) {
            NfcPhoneReader(
                activity = activity,
                onPhone = { phone ->
                    pendingNfc = phone
                    nfcMessage = null
                },
                onFail = {
                    nfcMessage = "Not a NearDrop phone. Try again."
                },
            )
        } else {
            null
        }
    }
    val readerAvailable = nfcReader?.available == true
    DisposableEffect(nfcReader, phase, textMode, isDemo) {
        val active = nfcReader != null && phase == SendPhase.Idle && !textMode && !isDemo
        if (active) nfcReader?.enable()
        onDispose {
            if (active) nfcReader?.disable()
        }
    }
    LaunchedEffect(nfcMessage) {
        val message = nfcMessage ?: return@LaunchedEffect
        delay(2600)
        if (nfcMessage == message) nfcMessage = null
    }
    LaunchedEffect(pendingNfc) {
        val phone = pendingNfc ?: return@LaunchedEffect
        if (phase != SendPhase.Idle) {
            pendingNfc = null
            return@LaunchedEffect
        }
        nfcPhone = phone
        nfcMessage = null
        haptics.success()
        haptics.proximityBump()
        scope.launch {
            nfcBurst.snapTo(0f)
            nfcBurst.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
        }
        scope.launch {
            nfcFlash.snapTo(1f)
            nfcFlash.animateTo(0f, tween(durationMillis = 950, easing = LinearEasing))
        }
        // Let the tap ripple show for a moment, then the photos fly by themselves.
        // Keep pendingNfc until the end: clearing it earlier would cancel this effect.
        delay(300)
        pendingNfc = null
        pendingStart = phone
    }
    if (testTarget != null) {
        // Debug builds only: simulate an NFC tap to test the auto-send on the emulator.
        LaunchedEffect(Unit) {
            delay(800)
            pendingNfc = testTarget
        }
    }

    BackHandler(enabled = phase == SendPhase.Idle) { onFinished() }

    fun selectDevice(device: Device) {
        destination = device
        store.destinationId = device.id
        showPicker = false
    }

    fun deleteDevice(device: Device) {
        devices.removeAll { it.id == device.id }
        store.saveDevices(devices.toList())
        if (destination?.id == device.id) {
            destination = devices.firstOrNull()
            store.destinationId = destination?.id
        }
    }

    fun addPairedDevice(device: Device) {
        devices.removeAll { it.id == device.id }
        devices.add(device)
        store.saveDevices(devices.toList())
        selectDevice(device)
        showPair = false
    }

    fun startSend(flightDistance: Float, phone: NfcPhone? = null, localDevice: Device? = null) {
        if (phase != SendPhase.Idle) return
        if (isDemo) {
            // Preview: play the full suction animation without sending anything.
            nfcSend = false
            flightOrigin = stageOffset.value
            phase = SendPhase.Flying
            errorMessage = null
            haptics.proximityBump()
            val shownCards = minOf(photoCount, FAN_MAX)
            val steps = 1f + (shownCards - 1) * FAN_STAGGER
            scope.launch {
                val exponent = AppSettings.sendSuctionExponent
                stageOffset.snapTo(0f)
                flightMaster.snapTo(0f)
                flightMaster.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = (AppSettings.sendFlightMillis * steps).roundToInt(),
                        easing = Easing { t -> t.pow(exponent) },
                    ),
                )
                phase = SendPhase.Sent
                haptics.success()
                delay(1500)
                onFinished()
            }
            return
        }
        val target = localDevice ?: phone?.toDevice() ?: destination
        if (phone == null && localDevice == null && (target == null || !target.isPaired)) {
            haptics.click()
            showPicker = true
            return
        }
        if (target == null) return
        nfcSend = phone != null
        if (localDevice != null) destination = localDevice
        // Where the card sits when the flight starts: the drag offset for a
        // swipe, 0 for an automatic NFC send, so the cards never jump.
        flightOrigin = stageOffset.value
        phase = SendPhase.Flying
        errorMessage = null
        haptics.proximityBump()
        val shownCards = if (textMode) 1 else minOf(photoCount, FAN_MAX)
        val steps = 1f + (shownCards - 1) * FAN_STAGGER
        scope.launch {
            // Sucked up into the top light: starts slow, then accelerates like the stars.
            val exponent = AppSettings.sendSuctionExponent
            stageOffset.snapTo(0f)
            flightMaster.snapTo(0f)
            flightMaster.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (AppSettings.sendFlightMillis * steps).roundToInt(),
                    easing = Easing { t -> t.pow(exponent) },
                ),
            )
            phase = SendPhase.Sending
            try {
                if (textMode) {
                    val body = text.orEmpty()
                    withContext(Dispatchers.IO) {
                        NearDropClient.sendClipboard(target, store.phoneId, body)
                    }
                } else {
                    transfer.send(allUris, target)
                }
                phase = SendPhase.Sent
                haptics.success()
                delay(1500)
                onFinished()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (t: Throwable) {
                stageOffset.snapTo(0f)
                flightMaster.snapTo(0f)
                flightOrigin = 0f
                nfcPhone = null
                errorMessage = t.message?.takeIf { it.isNotBlank() } ?: if (textMode) {
                    "Could not send the text. Swipe up to try again."
                } else {
                    "Could not send. Swipe up to try again."
                }
                phase = SendPhase.Idle
                nfcSend = false
                haptics.error()
            }
        }
    }

    val shareNight = ShareNight
    val backdrop = rememberLayerBackdrop {
        drawRect(if (inApp) Color.Black else shareNight)
        drawContent()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val thresholdPx = with(density) { screenHeight.toPx() * 0.14f }
            .coerceAtLeast(with(density) { 96.dp.toPx() })
        val flightPx = with(density) { screenHeight.toPx() * 0.58f }
        val dragProgress = if (phase == SendPhase.Idle) {
            (-stageOffset.value / thresholdPx).coerceIn(0f, 1f)
        } else {
            0f
        }
        val suctionForce by animateFloatAsState(
            targetValue = when (phase) {
                SendPhase.Idle -> 0.42f + 0.58f * dragProgress
                SendPhase.Flying -> 1f
                SendPhase.Sending -> 0.78f
                SendPhase.Sent -> 1f
            },
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            label = "suction-force",
        )
        val topGap = (screenHeight * 0.055f).coerceIn(12.dp, 44.dp)
        val promptGap = (screenHeight * 0.02f).coerceIn(6.dp, 20.dp)
        val bottomGap = (screenHeight * 0.028f).coerceIn(10.dp, 26.dp)
        val buttonAlpha by animateFloatAsState(
            targetValue = if (phase == SendPhase.Idle) 1f else 0f,
            animationSpec = tween(durationMillis = if (phase == SendPhase.Idle) 220 else 120),
            label = "button-alpha",
        )
        val activeDestination = remember(nfcPhone, destination) {
            nfcPhone?.toDevice() ?: destination
        }
        val nfcGlow by animateFloatAsState(
            targetValue = nfcPhone?.takeIf { phase == SendPhase.Idle }?.let { 0.55f } ?: 0f,
            animationSpec = tween(durationMillis = 220),
            label = "nfc-glow",
        )
        val showNfcHint = readerAvailable && !textMode && !isDemo && phase == SendPhase.Idle &&
            mode == SendMode.TapToShare && !inApp

        LaunchedEffect(pendingStart) {
            val phone = pendingStart ?: return@LaunchedEffect
            startSend(flightPx, phone)
            pendingStart = null
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop),
            ) {
                if (inApp) {
                    // In-app send: a solid black screen with the star animation.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                    )
                } else {
                    // Share from other apps: dimmed base, not opaque, so the app underneath stays visible.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                ShareNight.copy(alpha = if (AppSettings.isDark) 0.76f else 0.94f),
                            ),
                    )
                }
                TopSuctionLight(
                    intensity = ((if (inApp) 0.82f else 0.55f) + suctionForce + nfcGlow).coerceAtMost(1.35f),
                    extraFlash = { nfcFlash.value },
                    modifier = Modifier.fillMaxSize(),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .pointerInput(phase, thresholdPx, flightPx, textMode, destination?.id, nfcPhone?.name, inApp, isDemo) {
                            if (phase != SendPhase.Idle || inApp || isDemo) return@pointerInput
                            var armed = false
                            var pulseIndex = 0
                            val pulses = floatArrayOf(0.20f, 0.42f, 0.64f, 0.85f)
                            detectDragGestures(
                                onDragStart = {
                                    errorMessage = null
                                    armed = false
                                    pulseIndex = 0
                                    haptics.tick()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (stageOffset.value + dragAmount.y * 1.05f)
                                        .coerceIn(-thresholdPx * 1.25f, 0f)
                                    scope.launch { stageOffset.snapTo(next) }
                                    val progress = -next / thresholdPx
                                    // Soft proximity pulses that build up with the swipe.
                                    while (pulseIndex < pulses.size && progress >= pulses[pulseIndex]) {
                                        haptics.approach(pulses[pulseIndex])
                                        pulseIndex++
                                    }
                                    while (pulseIndex > 0 && progress < pulses[pulseIndex - 1] - 0.08f) {
                                        pulseIndex--
                                    }
                                    if (progress >= 1f && !armed) {
                                        armed = true
                                        haptics.threshold()
                                    } else if (progress < 0.9f) {
                                        armed = false
                                    }
                                },
                                onDragEnd = {
                                    val progress = -stageOffset.value / thresholdPx
                                    if (progress >= 1f) {
                                        startSend(flightPx)
                                    } else {
                                        scope.launch {
                                            stageOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.62f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { stageOffset.animateTo(0f) }
                                },
                            )
                        }
                        .padding(top = topGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (errorMessage != null || (phase != SendPhase.Idle && !nfcSend)) {
                        PromptText(
                            phase = phase,
                            destination = activeDestination,
                            errorMessage = errorMessage,
                            screenWidth = screenWidth,
                            textMode = textMode,
                            isDemo = isDemo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = promptGap, bottom = promptGap),
                        contentAlignment = Alignment.Center,
                    ) {
                        PhotoStage(
                            previews = allPreviews,
                            isDemo = isDemo,
                            metas = metas,
                            text = text,
                            textMode = textMode,
                            photoCount = photoCount,
                            dragOffsetY = stageOffset.value,
                            flightOrigin = flightOrigin,
                            thresholdPx = thresholdPx,
                            flightPx = flightPx,
                            flightMaster = flightMaster.value,
                            phase = phase,
                        )
                    }
                    Spacer(Modifier.height(if (inApp) 54.dp else 150.dp))
                    Spacer(Modifier.height(bottomGap))
                }
            }
            // In-app tap-to-share and Preview: a Cancel pill at the top left, before sending.
            if ((inApp || isDemo) && !textMode && phase == SendPhase.Idle) {
                LiquidButton(
                    onClick = {
                        haptics.click()
                        onFinished()
                    },
                    backdrop = backdrop,
                    height = 44.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 18.dp, top = 12.dp),
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                        maxLines = 1,
                    )
                }
            }
            // The glass button samples the layer behind it, so it must stay
            // outside that layer to avoid a render loop.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = bottomGap)
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = buttonAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isDemo) {
                    // Preview: the Send button sucks the sample photo into the light.
                    if (phase == SendPhase.Idle) {
                        LiquidButton(
                            onClick = {
                                haptics.select()
                                startSend(flightPx)
                            },
                            backdrop = backdrop,
                            tint = AppSettings.theme.buttonTint,
                            height = 52.dp,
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
                    }
                } else if (inApp) {
                    // Forgot a file? Pick more right here before sending.
                    if (!isDemo && !textMode && phase == SendPhase.Idle) {
                        LiquidButton(
                            onClick = {
                                haptics.click()
                                addFilesPicker.launch(arrayOf("*/*"))
                            },
                            backdrop = backdrop,
                            height = 48.dp,
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                        ) {
                            Text(
                                text = "Add other files",
                                style = MaterialTheme.typography.labelLarge,
                                color = Starlight,
                                maxLines = 1,
                            )
                        }
                    }
                    // In-app tap-to-share: just one small hint at the bottom on the black screen.
                    Text(
                        text = if (!isDemo && !textMode && !readerAvailable) {
                            "NFC is off or not available on this phone. Turn it on or use Local."
                        } else {
                            "Simply bring the 2 devices close together"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp,
                        ),
                        color = WarmWhite.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 26.dp, start = 12.dp, end = 12.dp),
                    )
                } else {
                    if (showNfcHint) {
                        NfcTapHint(
                            burst = { nfcBurst.value },
                            enabled = nfcReader?.isEnabled == true,
                            message = nfcMessage,
                            backdrop = backdrop,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    val nfcMessageShown = nfcMessage != null
                    if (!nfcMessageShown && mode == SendMode.TapToShare && !readerAvailable && !textMode && !isDemo) {
                        Text(
                            text = "NFC is not available on this phone. Switch to Local.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HaloGold.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 8.dp, start = 12.dp, end = 12.dp),
                        )
                    }
                    if (!nfcMessageShown) {
                        Text(
                            text = "Ready to send",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.2.sp,
                            ),
                            color = WarmWhite.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    // Local mode: a liquid Choose device button fades in quickly above the tabs.
                    AnimatedVisibility(
                        visible = mode == SendMode.Local,
                        enter = fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(190, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(190, easing = FastOutSlowInEasing)) { it / 3 },
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LiquidButton(
                                onClick = {
                                    haptics.click()
                                    showLocalDevices = true
                                },
                                backdrop = backdrop,
                                tint = AppSettings.theme.buttonTint,
                                height = 52.dp,
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Choose device",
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
                            if (next != null && next != mode) mode = next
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
                                        mode = entry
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

        if (showLocalDevices) {
            LocalDeviceSheet(
                backdrop = backdrop,
                pcs = devices.toList(),
                haptics = haptics,
                onDismiss = { showLocalDevices = false },
                onPick = { choice ->
                    showLocalDevices = false
                    when (choice) {
                        is LocalChoice.Pc -> startSend(flightPx, localDevice = choice.device)
                        is LocalChoice.Android -> {
                            val device = choice.phone.toAndroidDevice()
                            if (device != null) startSend(flightPx, localDevice = device)
                        }
                    }
                },
            )
        }

        if (showPicker) {
            DevicePickerSheet(
                backdrop = backdrop,
                devices = devices,
                destinationId = destination?.id,
                onSelect = { device ->
                    selectDevice(device)
                },
                onDelete = { device -> deleteDevice(device) },
                onPair = {
                    showPicker = false
                    showPair = true
                },
                onDismiss = { showPicker = false },
            )
        }

        if (showPair) {
            PairDeviceSheet(
                backdrop = backdrop,
                phoneId = store.phoneId,
                phoneName = store.thisDeviceName,
                onDismiss = { showPair = false },
                onPaired = { device -> addPairedDevice(device) },
            )
        }
    }
}

@Composable
private fun PromptText(
    phase: SendPhase,
    destination: Device?,
    errorMessage: String?,
    screenWidth: Dp,
    textMode: Boolean,
    isDemo: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val prefixSp = (0.052f * screenWidth.value).coerceIn(15f, 22f).sp
    val baseNameSp = (0.105f * screenWidth.value).coerceIn(32f, 60f)
    val errorSp = (0.058f * screenWidth.value).coerceIn(16f, 24f).sp
    val name = destination?.name
    val prefix = when {
        errorMessage != null -> null
        phase == SendPhase.Sent -> "Sent to"
        phase == SendPhase.Sending || phase == SendPhase.Flying -> "Sending to"
        else -> if (name == null) "Swipe up to choose" else "Swipe up to send to"
    }
    val target = if (name == null) "a device" else name
    val estimatedWidth = target.length * baseNameSp * 0.58f
    val fit = minOf((0.84f * screenWidth.value) / estimatedWidth.coerceAtLeast(1f), 1f)
    val nameSp = (baseNameSp * fit).coerceIn(18f, 60f).sp

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = Danger,
                fontSize = errorSp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                lineHeight = errorSp * 1.3f,
            )
        } else if (isDemo) {
            val label = when (phase) {
                SendPhase.Flying, SendPhase.Sending -> "Sending"
                SendPhase.Sent -> "Sent"
                else -> ""
            }
            if (label.isNotEmpty()) {
                Crossfade(
                    targetState = label,
                    animationSpec = tween(durationMillis = 180),
                    label = "demo-prompt",
                ) { value ->
                    Text(
                        text = value,
                        color = WarmWhite,
                        fontSize = (baseNameSp * 0.62f).coerceIn(22f, 38f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Crossfade(
                targetState = prefix to target,
                animationSpec = tween(durationMillis = 180),
                label = "prompt",
            ) { state ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.first.orEmpty(),
                        color = WarmWhite.copy(alpha = 0.84f),
                        fontSize = prefixSp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = prefixSp * 1.25f,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.second,
                        color = WarmWhite,
                        fontSize = nameSp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        textAlign = TextAlign.Center,
                        lineHeight = nameSp * 1.1f,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!isDemo && textMode && phase == SendPhase.Idle && errorMessage == null) {
            Text(
                text = "Goes to the PC clipboard",
                color = HaloBlue.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        AnimatedVisibility(visible = phase == SendPhase.Sending) {
            SendingDots(modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun SendingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "sending-dots")
    // Read the time inside graphicsLayer: the dots animate without recomposing.
    val timeState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sending-dots-time",
    )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer {
                        val wave = (sin((timeState.value - index * 0.16f) * 2f * PI.toFloat()) + 1f) / 2f
                        alpha = 0.25f + 0.75f * wave
                        scaleX = 0.8f + 0.3f * wave
                        scaleY = 0.8f + 0.3f * wave
                    }
                    .background(HaloGold, CircleShape),
            )
        }
    }
}

@Composable
private fun ChangeDeviceButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    LiquidButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier,
    ) {
        Text(
            text = "Change destination device",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
            color = WarmWhite.copy(alpha = 0.92f),
        )
    }
}

/**
 * Centre of the share screen: one big card for a single file or text, or a
 * fanned stack of up to six photos that turns gently and gets pulled into the
 * light one card at a time.
 */
@Composable
private fun PhotoStage(
    previews: List<ImageBitmap?>,
    isDemo: Boolean,
    metas: List<SharedFileMeta>,
    text: String?,
    textMode: Boolean,
    photoCount: Int,
    dragOffsetY: Float,
    flightOrigin: Float,
    thresholdPx: Float,
    flightPx: Float,
    flightMaster: Float,
    phase: SendPhase,
) {
    val dark = AppSettings.isDark
    val cardColor = if (dark) Color(0xFF050505) else Color.White
    val shape = RoundedCornerShape(26.dp)
    val dragFraction = (-dragOffsetY / thresholdPx).coerceIn(0f, 1.3f)

    if (textMode) {
        val flight = when (phase) {
            SendPhase.Idle -> 0f
            SendPhase.Flying -> flightMaster
            else -> 1f
        }
        val sucked = flight.pow(1.25f)
        val cardScale = when (phase) {
            SendPhase.Idle -> 1f - dragFraction.coerceAtMost(1f) * 0.06f
            SendPhase.Flying -> (1f - dragFraction.coerceAtMost(1f) * 0.06f) * (1f - 0.93f * sucked)
            else -> 0.05f
        }
        val cardAlpha = when (phase) {
            SendPhase.Idle -> 1f
            SendPhase.Flying -> 1f - smoothRamp(flight, 0.45f, 0.96f)
            else -> 0f
        }
        val translation = when (phase) {
            SendPhase.Idle -> dragOffsetY
            SendPhase.Flying -> flightOrigin + (-flightPx - flightOrigin) * flight
            else -> -flightPx
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = translation
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = cardAlpha
                    rotationZ = if (phase == SendPhase.Idle) -1.8f * dragFraction else 0f
                },
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val cardWidth = minOf(maxWidth * 0.82f, 340.dp)
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .heightIn(max = maxHeight * 0.8f)
                        .shadow(
                            elevation = 28.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = HaloGold.copy(alpha = 0.3f),
                            spotColor = Color.Black,
                        )
                        .clip(shape)
                        .background(cardColor)
                        .padding(20.dp),
                ) {
                    Text(
                        text = "“",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp),
                        color = HaloGold,
                    )
                    Text(
                        text = text.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        color = WarmWhite,
                        maxLines = 9,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "TEXT",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            ),
                            color = HaloGold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${text.orEmpty().length} characters",
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
        return
    }

    if (photoCount <= 1) {
        val preview = previews.firstOrNull()
        val meta = metas.firstOrNull()
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            enter.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 280f))
        }
        val flight = when (phase) {
            SendPhase.Idle -> 0f
            SendPhase.Flying -> flightMaster
            else -> 1f
        }
        val sucked = flight.pow(1.25f)
        val baseScale = when (phase) {
            SendPhase.Idle -> 1f - dragFraction.coerceAtMost(1f) * 0.06f
            SendPhase.Flying -> (1f - dragFraction.coerceAtMost(1f) * 0.06f) * (1f - 0.93f * sucked)
            else -> 0.05f
        }
        val photoScale = baseScale * (0.86f + 0.14f * enter.value.coerceIn(0f, 1f))
        val photoAlpha = when (phase) {
            SendPhase.Idle -> enter.value.coerceIn(0f, 1f)
            SendPhase.Flying -> 1f - smoothRamp(flight, 0.45f, 0.96f)
            else -> 0f
        }
        val translation = when (phase) {
            SendPhase.Idle -> dragOffsetY
            SendPhase.Flying -> flightOrigin + (-flightPx - flightOrigin) * flight
            else -> -flightPx
        }
        val rotation = if (phase == SendPhase.Idle) {
            -1.8f * dragFraction
        } else {
            -1.8f * (1f - flight).coerceIn(0f, 1f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = translation
                    scaleX = photoScale
                    scaleY = photoScale
                    alpha = photoAlpha
                    rotationZ = rotation
                },
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val isImage = isDemo || preview != null
                val aspect = if (!isDemo && preview != null && preview.height > 0) {
                    (preview.width.toFloat() / preview.height.toFloat()).coerceIn(0.66f, 1.35f)
                } else {
                    0.8f
                }
                val cardWidth = minOf(maxWidth * 0.66f, 330.dp)
                val cardHeight = if (isImage) {
                    minOf(cardWidth / aspect, maxHeight * 0.8f)
                } else {
                    minOf(cardWidth * 1.12f, maxHeight * 0.8f)
                }
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .shadow(
                            elevation = 28.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = HaloGold.copy(alpha = 0.3f),
                            spotColor = Color.Black,
                        )
                        .clip(shape)
                        .background(cardColor),
                ) {
                    if (isImage) {
                        if (isDemo) {
                            SamplePhoto(modifier = Modifier.fillMaxSize())
                        } else if (preview != null) {
                            Image(
                                bitmap = preview,
                                contentDescription = "Photo to send",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No preview available",
                                    color = Starlight.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.06f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.18f),
                                        ),
                                    ),
                                ),
                        )
                    } else {
                        val ext = meta?.name?.substringAfterLast('.', "")?.uppercase()?.take(4)
                            .orEmpty().ifBlank { "FILE" }
                        val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            FileBadge(text = ext, size = 96.dp, fontSize = 24.sp)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = meta?.name ?: "File",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (dark) Starlight else WarmWhite,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (totalSize > 0L) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatBytes(totalSize),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Starlight.copy(alpha = 0.52f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Several photos or files: fanned stack of up to FAN_MAX cards.
    val cardCount = minOf(photoCount, FAN_MAX)
    val firstPreview = previews.firstOrNull()
    val rawAspect = if (!isDemo && firstPreview != null && firstPreview.height > 0) {
        (firstPreview.width.toFloat() / firstPreview.height.toFloat()).coerceIn(0.66f, 1.35f)
    } else {
        0.8f
    }
    // Smooth the card resize when previews finish loading instead of jumping.
    val aspect by animateFloatAsState(
        targetValue = rawAspect,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 220f),
        label = "fan-aspect",
    )
    val fanIn = remember { Animatable(0f) }
    LaunchedEffect(cardCount) {
        fanIn.snapTo(0f)
        delay(40)
        fanIn.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 270f))
    }
    val swayTransition = rememberInfiniteTransition(label = "fan-sway")
    val swayTime = swayTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fan-sway-time",
    )
    val fanShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            // Shrink the cards and clamp the fan spread so every card stays
            // inside the screen, even with the maximum of 6 cards.
            val fit = when (cardCount) {
                2 -> 0.98f
                3 -> 0.93f
                4 -> 0.88f
                5 -> 0.83f
                else -> 0.79f
            }
            val cardWidth = minOf(maxWidth * 0.52f, 250.dp) * fit
            val cardHeight = minOf(cardWidth / aspect, maxHeight * 0.62f)
            val center = (cardCount - 1) / 2f
            val maxSide = center.coerceAtLeast(1f)
            val spread = when (cardCount) {
                2 -> 5.2f
                3 -> 5.8f
                4 -> 5.3f
                5 -> 4.8f
                else -> 4.3f
            }
            val steps = 1f + (cardCount - 1) * FAN_STAGGER
            val delays = remember(cardCount) {
                val ranks = IntArray(cardCount)
                (0 until cardCount)
                    .sortedWith(compareBy({ abs(it - center) }, { it }))
                    .forEachIndexed { rank, index -> ranks[index] = rank }
                ranks
            }
            val drawOrder = remember(cardCount) {
                (0 until cardCount).sortedByDescending { abs(it - center) }
            }
            val density = LocalDensity.current
            val padPx = with(density) { 12.dp.toPx() }
            val availHalf = with(density) { maxWidth.toPx() } / 2f - padPx
            val cwPx = with(density) { cardWidth.toPx() }
            val chPx = with(density) { cardHeight.toPx() }
            val maxRad = Math.toRadians((maxSide * spread).toDouble())
            val tiltedHalfWidth = cwPx / 2f * kotlin.math.cos(maxRad).toFloat() +
                chPx / 2f * kotlin.math.sin(maxRad).toFloat()
            val xStep = minOf(cwPx * 0.18f, ((availHalf - tiltedHalfWidth) / maxSide).coerceAtLeast(0f))
            val yStep = with(density) { 6.dp.toPx() }
            drawOrder.forEach { index ->
                val side = index - center
                val angle = side * spread
                val xBase = xStep * side
                val yBase = yStep * abs(side)
                val localFlight = ((flightMaster * steps) - delays[index] * FAN_STAGGER)
                    .coerceIn(0f, 1f)
                val spinDir = if (side < 0f) -1f else if (side > 0f) 1f else 0.35f
                val scaleBase = 0.94f + 0.06f * (1f - abs(side) * 0.04f)
                val bitmap = previews.getOrNull(index)
                val meta = metas.getOrNull(index)
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .graphicsLayer {
                            val appear = ((fanIn.value - index * 0.045f) / 0.76f).coerceIn(0f, 1.15f)
                            val appearAlpha = appear.coerceIn(0f, 1f)
                            val sway = swayTime.value
                            // Both terms must repeat exactly with the 7 s loop (integer
                            // multipliers of sway): otherwise the cards snap on each wrap.
                            val swayAngle = sin((sway + index * 0.07f) * 2f * PI.toFloat()) * 0.9f
                            val swayY = sin((sway * 2f + index * 0.11f) * 2f * PI.toFloat()) * 2.4.dp.toPx()
                            val stalled = phase == SendPhase.Sending || phase == SendPhase.Sent
                            if (stalled) {
                                alpha = 0f
                                scaleX = 0.3f
                                scaleY = 0.3f
                                translationY = -flightPx
                                return@graphicsLayer
                            }
                            if (phase == SendPhase.Idle) {
                                val flight = 0f
                                val fade = appearAlpha
                                translationX = xBase * appear
                                translationY = dragOffsetY + yBase * appear + swayY * appearAlpha
                                rotationZ = angle * appear + (swayAngle - 2.2f * dragFraction) * appearAlpha
                                val s = scaleBase * (0.84f + 0.16f * appearAlpha) *
                                    (1f - 0.05f * dragFraction.coerceAtMost(1f))
                                scaleX = s
                                scaleY = s
                                alpha = fade
                            } else {
                                val sucked = localFlight.pow(1.25f)
                                translationX = xBase * (1f - localFlight)
                                translationY = yBase * (1f - localFlight) +
                                    flightOrigin + (-flightPx - flightOrigin) * localFlight +
                                    swayY * (1f - localFlight)
                                rotationZ = (angle - 2.2f * dragFraction) * (1f - localFlight) +
                                    spinDir * 85f * localFlight
                                val s = scaleBase * (1f - 0.93f * sucked)
                                scaleX = s
                                scaleY = s
                                alpha = appearAlpha * (1f - smoothRamp(localFlight, 0.45f, 0.96f))
                            }
                        }
                        .shadow(
                            elevation = 18.dp,
                            shape = fanShape,
                            clip = false,
                            ambientColor = HaloGold.copy(alpha = 0.24f),
                            spotColor = Color.Black,
                        )
                        .clip(fanShape)
                        .background(cardColor)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), fanShape),
                ) {
                    when {
                        isDemo -> SamplePhoto(variant = index, modifier = Modifier.fillMaxSize())
                        bitmap != null -> Image(
                            bitmap = bitmap,
                            contentDescription = "Photo ${index + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        else -> {
                            val ext = meta?.name?.substringAfterLast('.', "")?.uppercase()?.take(4)
                                .orEmpty().ifBlank { "FILE" }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                FileBadge(text = ext, size = 58.dp, fontSize = 15.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = meta?.name ?: "File ${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dark) Starlight else WarmWhite,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.05f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.16f),
                                    ),
                                ),
                            ),
                    )
                }
            }
            val extra = photoCount - FAN_MAX
            if (extra > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = cardWidth * 0.46f, y = cardHeight * 0.36f)
                        .graphicsLayer {
                            val appear = ((fanIn.value - 0.25f) / 0.5f).coerceIn(0f, 1f)
                            val centerFlight = (flightMaster * steps).coerceIn(0f, 1f)
                            val flying = phase != SendPhase.Idle
                            val fade = if (!flying) 1f else 1f - smoothRamp(flightMaster, 0f, 0.4f)
                            alpha = appear * fade
                            translationY = if (flying) {
                                flightOrigin + (-flightPx - flightOrigin) * centerFlight
                            } else {
                                0f
                            }
                            val s = (0.7f + 0.3f * appear) * (1f - 0.45f * centerFlight)
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "+$extra",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FileBadge(text: String, size: Dp, fontSize: androidx.compose.ui.unit.TextUnit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.25f))
            .background(
                Brush.linearGradient(
                    listOf(HaloBlue.copy(alpha = 0.24f), HaloGold.copy(alpha = 0.12f)),
                ),
            )
            .border(1.dp, Starlight.copy(alpha = 0.18f), RoundedCornerShape(size * 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
            ),
            color = WarmWhite,
        )
    }
}

private fun smoothRamp(x: Float, edge0: Float, edge1: Float): Float {
    val v = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

private fun readMeta(context: Context, uri: Uri): SharedFileMeta {
    var name: String? = null
    var size = -1L
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
    } catch (_: Throwable) {
    }
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    val fallback = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "file"
    return SharedFileMeta(name?.takeIf { it.isNotBlank() } ?: fallback, size, mime)
}
