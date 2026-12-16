package dev.neroxx08.neardrop.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.ShareNight
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.WarmWhite
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private enum class SendPhase { Idle, Flying, Sending, Sent }

private data class SharedFileMeta(val name: String, val size: Long, val mime: String)

/**
 * Full-screen share UI (opened from every share menu):
 * - files: photo preview or file card, swipe up to send to the PC;
 * - text: preview card, swipe up to copy the text to the PC clipboard.
 * Uses the original halo design (big prompt, photo card, outlined button) with rich haptics.
 */
@Composable
fun ShareScreen(
    uris: List<Uri>,
    text: String?,
    preview: ImageBitmap?,
    isDemo: Boolean,
    store: DeviceStore,
    transfer: TransferService,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val density = LocalDensity.current

    val textMode = !isDemo && uris.isEmpty() && !text.isNullOrBlank()
    val devices = remember { mutableStateListOf<Device>().apply { addAll(store.devices()) } }
    var destination by remember { mutableStateOf(store.destination()) }
    var showPicker by remember { mutableStateOf(false) }
    var showPair by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(SendPhase.Idle) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var metas by remember { mutableStateOf<List<SharedFileMeta>>(emptyList()) }

    val stageOffset = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val shock = remember { Animatable(0f) }
    val rippleTime = rememberNameDropRippleTime()
    val rippleShader = rememberNameDropRippleShader()
    val rippleTint = if (AppSettings.isDark) Color(0xFFFFF4E2) else HaloGold
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "appear",
    )

    LaunchedEffect(uris) {
        if (uris.isNotEmpty()) {
            metas = withContext(Dispatchers.IO) {
                uris.map { uri -> readMeta(context, uri) }
            }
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

    fun startSend(flightDistance: Float) {
        val target = destination
        if (target == null || !target.isPaired) {
            haptics.click()
            showPicker = true
            return
        }
        if (phase != SendPhase.Idle) return
        phase = SendPhase.Flying
        errorMessage = null
        haptics.proximityBump()
        scope.launch {
            shock.snapTo(0f)
            shock.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing),
            )
        }
        scope.launch {
            stageOffset.animateTo(
                targetValue = -flightDistance,
                animationSpec = tween(durationMillis = 430, easing = FastOutSlowInEasing),
            )
            phase = SendPhase.Sending
            try {
                if (textMode) {
                    val body = text.orEmpty()
                    withContext(Dispatchers.IO) {
                        NearDropClient.sendClipboard(target, store.phoneId, body)
                    }
                } else {
                    transfer.send(uris, target)
                }
                phase = SendPhase.Sent
                haptics.success()
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    )
                }
                delay(1500)
                onFinished()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (t: Throwable) {
                stageOffset.snapTo(0f)
                shock.snapTo(0f)
                errorMessage = t.message?.takeIf { it.isNotBlank() } ?: if (textMode) {
                    "Could not send the text. Swipe up to try again."
                } else {
                    "Could not send. Swipe up to try again."
                }
                phase = SendPhase.Idle
                haptics.error()
            }
        }
    }

    val shareNight = ShareNight
    val backdrop = rememberLayerBackdrop {
        drawRect(shareNight)
        drawContent()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val thresholdPx = with(density) { screenHeight.toPx() * 0.14f }
            .coerceAtLeast(with(density) { 96.dp.toPx() })
        val flightPx = with(density) { screenHeight.toPx() * 0.32f }
        val dragProgress = if (phase == SendPhase.Idle) {
            (-stageOffset.value / thresholdPx).coerceIn(0f, 1f)
        } else {
            0f
        }
        val haloIntensity by animateFloatAsState(
            targetValue = when (phase) {
                SendPhase.Idle -> dragProgress
                SendPhase.Flying -> 1f
                SendPhase.Sending -> 0.72f
                SendPhase.Sent -> 1.25f
            },
            animationSpec = tween(durationMillis = 240),
            label = "halo-intensity",
        )
        val ripplePull = animateFloatAsState(
            targetValue = when (phase) {
                SendPhase.Idle -> dragProgress
                SendPhase.Flying, SendPhase.Sending, SendPhase.Sent -> 1f
            },
            animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
            label = "ripple-pull",
        )
        val rippleGlow = animateFloatAsState(
            targetValue = when (phase) {
                SendPhase.Idle -> dragProgress.pow(0.65f)
                SendPhase.Flying -> 1.3f
                SendPhase.Sending -> 0.62f
                SendPhase.Sent -> 0f
            },
            animationSpec = tween(
                durationMillis = when (phase) {
                    SendPhase.Idle -> 90
                    SendPhase.Flying -> 120
                    else -> 420
                },
                easing = FastOutSlowInEasing,
            ),
            label = "ripple-glow",
        )
        val photoCount = if (isDemo) 1 else maxOf(uris.size, 1)
        val topGap = (screenHeight * 0.055f).coerceIn(12.dp, 44.dp)
        val promptGap = (screenHeight * 0.02f).coerceIn(6.dp, 20.dp)
        val bottomGap = (screenHeight * 0.028f).coerceIn(10.dp, 26.dp)
        val buttonAlpha by animateFloatAsState(
            targetValue = if (phase == SendPhase.Idle) 1f else 0f,
            animationSpec = tween(durationMillis = if (phase == SendPhase.Idle) 220 else 120),
            label = "button-alpha",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val glowNow = rippleGlow.value
                        val shockNow = shock.value
                        val shader = rippleShader
                        if (shader != null && (glowNow > 0.002f || shockNow > 0.002f)) {
                            val t = rippleTime.value
                            val pullNow = ripplePull.value
                            shader.update(
                                width = size.width,
                                height = size.height,
                                time = t,
                                pull = pullNow,
                                shock = shockNow,
                                glow = glowNow,
                                tint = rippleTint,
                            )
                            renderEffect = shader.effect
                            // Faint physical tremble while the swipe is held.
                            val hold = (pullNow * 0.8f).coerceIn(0f, 0.8f) * (1f - shockNow)
                            translationX = sin(t * 173f) * 1.2.dp.toPx() * hold
                            translationY = cos(t * 149f) * 1.2.dp.toPx() * hold
                        } else {
                            renderEffect = null
                            translationX = 0f
                            translationY = 0f
                        }
                    }
                    .layerBackdrop(backdrop),
            ) {
                HaloBackground(
                    intensity = haloIntensity,
                    burst = burst.value,
                    modifier = Modifier.fillMaxSize(),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .pointerInput(phase, thresholdPx, flightPx, textMode, destination?.id) {
                            if (phase != SendPhase.Idle) return@pointerInput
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
                    PromptText(
                        phase = phase,
                        destination = destination,
                        errorMessage = errorMessage,
                        screenWidth = screenWidth,
                        textMode = textMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = promptGap, bottom = promptGap),
                        contentAlignment = Alignment.Center,
                    ) {
                        PhotoStage(
                            preview = preview,
                            isDemo = isDemo,
                            photoCount = photoCount,
                            meta = metas.firstOrNull(),
                            metas = metas,
                            text = text,
                            textMode = textMode,
                            offsetY = stageOffset.value,
                            thresholdPx = thresholdPx,
                            flightPx = flightPx,
                            phase = phase,
                        )
                    }
                    Spacer(Modifier.height(54.dp))
                    Spacer(Modifier.height(bottomGap))
                }
            }
            NameDropRippleOverlay(
                time = rippleTime,
                pull = ripplePull,
                shock = shock.asState(),
                glow = rippleGlow,
                burst = burst.asState(),
                shaderActive = rippleShader != null,
                modifier = Modifier.fillMaxSize(),
            )
            // The glass button samples the layer behind it, so it must stay
            // outside that layer to avoid a render loop.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = bottomGap)
                    .height(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (buttonAlpha > 0.01f) {
                    ChangeDeviceButton(
                        onClick = {
                            if (phase == SendPhase.Idle) {
                                haptics.click()
                                showPicker = true
                            }
                        },
                        backdrop = backdrop,
                        modifier = Modifier.graphicsLayer { alpha = buttonAlpha },
                    )
                }
            }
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
        if (textMode && phase == SendPhase.Idle && errorMessage == null) {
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

@Composable
private fun PhotoStage(
    preview: ImageBitmap?,
    isDemo: Boolean,
    photoCount: Int,
    meta: SharedFileMeta?,
    metas: List<SharedFileMeta>,
    text: String?,
    textMode: Boolean,
    offsetY: Float,
    thresholdPx: Float,
    flightPx: Float,
    phase: SendPhase,
) {
    val up = -offsetY
    val dragFraction = (up / thresholdPx).coerceIn(0f, 1.3f)
    val flight = ((up - thresholdPx) / (flightPx - thresholdPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val photoScale = when (phase) {
        SendPhase.Idle -> 1f - dragFraction.coerceAtMost(1f) * 0.06f
        SendPhase.Flying -> 0.94f - 0.76f * flight
        else -> 0.18f
    }
    val photoAlpha = when (phase) {
        SendPhase.Idle -> 1f
        SendPhase.Flying -> 1f - 0.95f * flight
        else -> 0f
    }
    val photoRotation = if (phase == SendPhase.Idle) -1.8f * dragFraction else 0f
    val dark = AppSettings.isDark
    val cardColor = if (dark) Color(0xFF050505) else Color.White
    val backCardFar = if (dark) Color(0xFF0C0C0C) else Color(0xFFE2E2E8)
    val backCardNear = if (dark) Color(0xFF161616) else Color(0xFFEDEDF2)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = offsetY
                scaleX = photoScale
                scaleY = photoScale
                alpha = photoAlpha
                rotationZ = photoRotation
            },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(26.dp)
            if (textMode) {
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
                return@BoxWithConstraints
            }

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

            if (photoCount > 1) {
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .graphicsLayer {
                            translationY = 16.dp.toPx()
                            scaleX = 0.93f
                            scaleY = 0.93f
                        }
                        .alpha(0.75f)
                        .clip(shape)
                        .background(backCardFar),
                )
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .graphicsLayer {
                            translationY = 8.dp.toPx()
                            scaleX = 0.965f
                            scaleY = 0.965f
                        }
                        .alpha(0.9f)
                        .clip(shape)
                        .background(backCardNear),
                )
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
                    val first = meta
                    val ext = first?.name?.substringAfterLast('.', "")?.uppercase()?.take(4).orEmpty().ifBlank { "FILE" }
                    val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(HaloBlue.copy(alpha = 0.24f), HaloGold.copy(alpha = 0.12f)),
                                    ),
                                )
                                .border(1.dp, Starlight.copy(alpha = 0.18f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (metas.size > 1) "${metas.size}×" else ext,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (ext.length > 3) 20.sp else 24.sp,
                                ),
                                color = WarmWhite,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (metas.size > 1) "${metas.size} files" else (first?.name ?: "File"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Starlight,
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
                if (photoCount > 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "+${photoCount - 1} more",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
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
