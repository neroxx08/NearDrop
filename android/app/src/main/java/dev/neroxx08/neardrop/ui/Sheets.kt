package dev.neroxx08.neardrop.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.GlassTint
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.ui.glass.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.glass.EmptyHint
import dev.neroxx08.neardrop.ui.glass.GlassStrongTint
import dev.neroxx08.neardrop.ui.glass.GlassTag
import dev.neroxx08.neardrop.ui.glass.GlassTextField
import dev.neroxx08.neardrop.ui.glass.PulsingDot
import dev.neroxx08.neardrop.ui.glass.RadarGlyph
import dev.neroxx08.neardrop.ui.glass.RippleDots
import dev.neroxx08.neardrop.ui.glass.StatusDot
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.glassTintBase
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets any button inside a [GlassSheet] close it with the slide-down animation. */
val LocalSheetDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/** Bottom sheet made of dark liquid glass over the app backdrop. */
@Composable
fun GlassSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    // Slide and fade in on open; the scrim fades with the sheet.
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = 420f,
                visibilityThreshold = 0.001f,
            ),
        )
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
        )
    }
    val dismissAnimated: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                )
                latestOnDismiss()
            }
        }
    }
    BackHandler(onBack = dismissAnimated)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = if (AppSettings.isDark) 0.52f else 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismissAnimated,
                ),
        )
        val shape = RoundedCornerShape(34.dp)
        val surfaceModifier = if (AppSettings.liquidGlass) {
            Modifier.liquidGlass(
                backdrop = backdrop,
                shape = shape,
                tint = GlassStrongTint,
                blurRadius = 24.dp,
                lensHeight = 14.dp,
                lensAmount = 22.dp,
            )
        } else {
            val dark = AppSettings.isDark
            Modifier
                .background(if (dark) Color(0xFF0E1014) else Color.White, shape)
                .border(
                    1.dp,
                    if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                    shape,
                )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    translationY = (1f - p) * 140.dp.toPx()
                    alpha = p
                    val scale = 0.94f + 0.06f * p
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .then(surfaceModifier)
                .clip(shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 18.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Starlight.copy(alpha = 0.28f)),
            )
            Spacer(Modifier.height(16.dp))
            CompositionLocalProvider(LocalSheetDismiss provides dismissAnimated) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val r = reveal.value.coerceIn(0f, 1f)
                            alpha = r
                            translationY = (1f - r) * 18.dp.toPx()
                        },
                    content = content,
                )
            }
        }
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = Starlight,
    )
    if (subtitle != null) {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.62f),
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

@Composable
fun DevicePickerSheet(
    backdrop: Backdrop,
    devices: List<Device>,
    destinationId: String?,
    onSelect: (Device) -> Unit,
    onDelete: (Device) -> Unit,
    onPair: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle("Destination device", "Files, photos and text go to the selected device.")
        Spacer(Modifier.height(14.dp))
        if (devices.isEmpty()) {
            EmptyHint("No PC paired yet. Pair your PC once to start sending.")
            Spacer(Modifier.height(12.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                devices.forEachIndexed { index, device ->
                    val selected = device.id == destinationId
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rememberEnter(delayMillis = index * 55, slide = 12.dp),
                    ) {
                        DevicePickCard(
                            backdrop = backdrop,
                            device = device,
                            selected = selected,
                            haptics = haptics,
                            onSelect = { onSelect(device) },
                            onDelete = { onDelete(device) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                onClick = {
                    haptics.click()
                    onPair()
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier.weight(1f),
            ) {
                Text("Pair a PC", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            LiquidButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                backdrop = backdrop,
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun DevicePickCard(
    backdrop: Backdrop,
    device: Device,
    selected: Boolean,
    haptics: Haptics,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val glass = AppSettings.liquidGlass
    val surface = if (glass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = if (selected) {
                HaloBlue.copy(alpha = 0.16f)
            } else {
                if (AppSettings.isDark) Color(0x59070C18) else Color.White.copy(alpha = 0.72f)
            },
            blurRadius = 14.dp,
            lensHeight = 10.dp,
            lensAmount = 14.dp,
        )
    } else {
        Modifier
            .background(
                if (selected) HaloBlue.copy(alpha = 0.13f) else Starlight.copy(alpha = 0.05f),
                shape,
            )
            .border(
                1.dp,
                if (selected) HaloGold.copy(alpha = 0.42f) else Starlight.copy(alpha = 0.09f),
                shape,
            )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(surface)
            .clip(shape)
            .clickable {
                haptics.select()
                onSelect()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            PulsingDot(HaloGold, Modifier.size(20.dp), active = true)
        } else {
            StatusDot(Starlight.copy(alpha = 0.4f))
        }
        Spacer(Modifier.width(10.dp))
        DeviceKindGlyph(
            kind = 0,
            color = if (selected) HaloGold else Starlight.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                color = Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${device.host}:${device.port}",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedVisibility(visible = selected) {
            Row {
                Spacer(Modifier.width(6.dp))
                GlassTag("Selected", color = HaloGold)
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Starlight.copy(alpha = 0.06f))
                .clickable {
                    haptics.longPress()
                    onDelete()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "×",
                style = MaterialTheme.typography.titleLarge,
                color = Starlight.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
fun PairDeviceSheet(
    backdrop: Backdrop,
    phoneId: String,
    phoneName: String,
    onDismiss: () -> Unit,
    onPaired: (Device) -> Unit,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var scanRound by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(true) }
    var found by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var target by remember { mutableStateOf<DiscoveredPc?>(null) }
    var code by remember { mutableStateOf("") }
    var pairing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var manualAddress by remember { mutableStateOf("") }
    var manualBusy by remember { mutableStateOf(false) }
    var manualOpen by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(scanRound) {
        scanning = true
        found = withContext(Dispatchers.IO) {
            NearDropClient.discover(4000).filter { !it.isAndroid }
        }
        scanning = false
    }

    fun flashError(message: String) {
        error = message
        scope.launch {
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    0f at 0
                    1f at 55
                    -1f at 110
                    1f at 165
                    -0.7f at 220
                    0.4f at 275
                    -0.2f at 330
                    0f at 420
                },
            )
        }
    }

    fun startPairing(pc: DiscoveredPc) {
        haptics.select()
        target = pc
        code = ""
        error = null
        step = 1
    }

    fun connectManual() {
        val address = manualAddress.trim()
        if (address.isEmpty() || manualBusy) return
        haptics.click()
        scope.launch {
            manualBusy = true
            error = null
            try {
                val pc = withContext(Dispatchers.IO) { NearDropClient.info(address) }
                manualBusy = false
                startPairing(pc)
            } catch (e: NearDropException) {
                manualBusy = false
                haptics.error()
                flashError(e.message ?: "Can't reach this address.")
            } catch (t: Throwable) {
                manualBusy = false
                haptics.error()
                flashError("Can't reach this address.")
            }
        }
    }

    fun submitPair() {
        val pc = target ?: return
        if (code.length != 6 || pairing) return
        haptics.click()
        scope.launch {
            pairing = true
            error = null
            try {
                val device = withContext(Dispatchers.IO) {
                    NearDropClient.pair(pc.host, pc.port, code, phoneName, phoneId)
                }
                haptics.success()
                onPaired(device)
            } catch (e: NearDropException) {
                haptics.error()
                flashError(e.message ?: "Pairing failed.")
            } catch (t: Throwable) {
                haptics.error()
                flashError("Pairing failed. Check the code and the Wi-Fi.")
            } finally {
                pairing = false
            }
        }
    }

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState > initialState) {
                    (
                        fadeIn(tween(240)) + slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { it / 3 }
                        ) togetherWith (
                        fadeOut(tween(150)) + slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 3 }
                        )
                } else {
                    (
                        fadeIn(tween(240)) + slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it / 3 }
                        ) togetherWith (
                        fadeOut(tween(150)) + slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 3 }
                        )
                }
            },
            label = "pair-step",
        ) { currentStep ->
            if (currentStep == 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(62.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            RadarGlyph(
                                active = scanning,
                                color = HaloGold,
                                modifier = Modifier.size(56.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SheetTitle(
                                title = "Pair a PC",
                                subtitle = "Same Wi-Fi as your PC. Open the NearDrop capsule in DMS and check the Pair tab, or run neardropctl code on the PC.",
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    when {
                        scanning -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RippleDots(
                                color = HaloGold,
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(12.dp),
                            )
                            Text(
                                text = "Looking for a PC on your Wi-Fi…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Starlight.copy(alpha = 0.8f),
                            )
                        }
                        found.isEmpty() -> Text(
                            text = "No PC found. Check the Wi-Fi, or enter the PC address below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Starlight.copy(alpha = 0.7f),
                        )
                        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            found.forEachIndexed { index, pc ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .rememberEnter(delayMillis = index * 55, slide = 12.dp),
                                ) {
                                    PcFoundCard(
                                        backdrop = backdrop,
                                        pc = pc,
                                        onClick = { startPairing(pc) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // Manual address, hidden by default to keep the sheet light.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptics.tick()
                                manualOpen = !manualOpen
                            }
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Enter the PC address manually",
                            style = MaterialTheme.typography.labelMedium,
                            color = HaloGold,
                            modifier = Modifier.weight(1f),
                        )
                        val chevron by animateFloatAsState(
                            targetValue = if (manualOpen) 180f else 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                            label = "manual-chevron",
                        )
                        Text(
                            text = "⌄",
                            style = MaterialTheme.typography.titleMedium,
                            color = HaloGold,
                            modifier = Modifier.graphicsLayer { rotationZ = chevron },
                        )
                    }
                    AnimatedVisibility(
                        visible = manualOpen,
                        enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { -it / 3 },
                        exit = fadeOut(tween(140)),
                    ) {
                        Column(modifier = Modifier.padding(top = 4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassTextField(
                                    value = manualAddress,
                                    onValueChange = { manualAddress = it.take(40) },
                                    backdrop = backdrop,
                                    modifier = Modifier.weight(1f),
                                    placeholder = "192.168.1.20",
                                    label = "PC address",
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { connectManual() }),
                                )
                                LiquidButton(
                                    onClick = { connectManual() },
                                    backdrop = backdrop,
                                    enabled = manualAddress.isNotBlank() && !manualBusy,
                                    modifier = Modifier.padding(top = 20.dp),
                                ) {
                                    Text(
                                        text = if (manualBusy) "…" else "Connect",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Starlight,
                                    )
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = error != null) {
                        Text(
                            text = error.orEmpty(),
                            color = Danger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidButton(
                            onClick = {
                                haptics.click()
                                scanRound++
                            },
                            backdrop = backdrop,
                            enabled = !scanning,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (scanning) "Scanning…" else "Scan again",
                                style = MaterialTheme.typography.labelLarge,
                                color = Starlight,
                            )
                        }
                        LiquidButton(
                            onClick = {
                                haptics.tick()
                                onDismiss()
                            },
                            backdrop = backdrop,
                        ) {
                            Text(
                                "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = Starlight.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            } else {
                val pc = target
                val blink = rememberInfiniteTransition(label = "code-cursor")
                val cursorAlpha by blink.animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 540),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "code-cursor-alpha",
                )
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    delay(320)
                    runCatching { focusRequester.requestFocus() }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(62.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            RadarGlyph(
                                active = pairing,
                                color = HaloGold,
                                modifier = Modifier.size(56.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SheetTitle(
                                title = "Enter the pair code",
                                subtitle = "Type the 6-digit code shown in the NearDrop Pair tab (or by neardropctl code) on ${pc?.name ?: "your PC"}.",
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    BasicTextField(
                        value = code,
                        onValueChange = { value ->
                            val next = value.filter { it.isDigit() }.take(6)
                            if (next.length > code.length) haptics.tick()
                            code = next
                            error = null
                        },
                        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                        cursorBrush = SolidColor(Color.Transparent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitPair() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        decorationBox = { innerTextField ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { translationX = shake.value * 9.dp.toPx() },
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    repeat(6) { index ->
                                        val ch = code.getOrNull(index)
                                        val filled = ch != null
                                        val active = index == code.length && !pairing
                                        val boxShape = RoundedCornerShape(16.dp)
                                        val fill by androidx.compose.animation.animateColorAsState(
                                            targetValue = if (filled) {
                                                HaloGold.copy(alpha = 0.16f)
                                            } else {
                                                Starlight.copy(alpha = 0.045f)
                                            },
                                            animationSpec = tween(180),
                                            label = "code-fill",
                                        )
                                        val stroke by androidx.compose.animation.animateColorAsState(
                                            targetValue = when {
                                                error != null -> Danger.copy(alpha = 0.6f)
                                                filled -> HaloGold.copy(alpha = 0.55f)
                                                active -> Starlight.copy(alpha = 0.38f)
                                                else -> Starlight.copy(alpha = 0.10f)
                                            },
                                            animationSpec = tween(180),
                                            label = "code-border",
                                        )
                                        val pop by animateFloatAsState(
                                            targetValue = if (filled) 1f else 0.93f,
                                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
                                            label = "code-pop",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(58.dp)
                                                .graphicsLayer {
                                                    scaleX = pop
                                                    scaleY = pop
                                                }
                                                .clip(boxShape)
                                                .background(fill)
                                                .border(if (active) 1.5.dp else 1.dp, stroke, boxShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (ch != null) {
                                                Text(
                                                    text = ch.toString(),
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = Starlight,
                                                )
                                            } else if (active) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .graphicsLayer { alpha = cursorAlpha }
                                                        .background(HaloGold),
                                                )
                                            }
                                        }
                                    }
                                }
                                Box(modifier = Modifier.matchParentSize()) {
                                    innerTextField()
                                }
                            }
                        },
                    )
                    AnimatedVisibility(visible = error != null) {
                        Text(
                            text = error.orEmpty(),
                            color = Danger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    val canPair = pc != null && code.length == 6 && !pairing
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidButton(
                            onClick = {
                                haptics.tick()
                                step = 0
                                code = ""
                                error = null
                            },
                            backdrop = backdrop,
                            enabled = !pairing,
                        ) {
                            Text(
                                "Back",
                                style = MaterialTheme.typography.labelLarge,
                                color = Starlight.copy(alpha = 0.85f),
                            )
                        }
                        LiquidButton(
                            onClick = { submitPair() },
                            backdrop = backdrop,
                            enabled = canPair,
                            tint = AppSettings.theme.buttonTint,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (pairing) {
                                RippleDots(
                                    color = Color.White,
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(10.dp),
                                )
                            }
                            Text(
                                text = if (pairing) "Pairing…" else "Pair",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PcFoundCard(
    backdrop: Backdrop,
    pc: DiscoveredPc,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(20.dp)
    val glass = AppSettings.liquidGlass
    val surface = if (glass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = if (AppSettings.isDark) Color(0x59070C18) else Color.White.copy(alpha = 0.72f),
            blurRadius = 14.dp,
            lensHeight = 10.dp,
            lensAmount = 14.dp,
        )
    } else {
        Modifier
            .background(Starlight.copy(alpha = 0.05f), shape)
            .border(1.dp, Starlight.copy(alpha = 0.09f), shape)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(surface)
            .clip(shape)
            .clickable {
                haptics.click()
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(HaloBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            DeviceKindGlyph(kind = 0, color = HaloBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pc.name,
                style = MaterialTheme.typography.titleMedium,
                color = Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${pc.host}:${pc.port}",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(HaloGold.copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = "Pair",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = HaloGold,
            )
        }
    }
}

@Composable
fun RenameDeviceSheet(
    backdrop: Backdrop,
    device: Device,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    var name by remember { mutableStateOf(device.name) }
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle("Rename device", "This name is shown on this phone only.")
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            backdrop = backdrop,
            label = "Device name",
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (name.isNotBlank()) {
                    haptics.select()
                    onRename(name.trim())
                }
            }),
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                backdrop = backdrop,
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
            }
            LiquidButton(
                onClick = {
                    haptics.select()
                    onRename(name.trim())
                },
                backdrop = backdrop,
                enabled = name.isNotBlank(),
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier.weight(1f),
            ) {
                Text("Save name", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

/** Liquid glass settings: tint colour and strength of the glass surfaces. */
@Composable
fun LiquidGlassSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val tint = AppSettings.glassTint
    // Loaded after composition so drags never recompose the whole sheet.
    var strength by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(Unit) { strength = AppSettings.glassTintStrength }
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("Liquid glass settings", "Pick the tint of the glass and how strong it is.")
        Spacer(Modifier.height(16.dp))
        Text("Tint", style = MaterialTheme.typography.titleMedium, color = Starlight)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            GlassTint.entries.forEach { option ->
                val selected = option == tint
                val dotSize by animateDpAsState(
                    targetValue = if (selected) 38.dp else 30.dp,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
                    label = "tint-dot-size",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!selected) {
                                haptics.select()
                                AppSettings.setGlassTint(context, option)
                            }
                        }
                        .padding(vertical = 2.dp),
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(glassTintPreview(option))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Starlight else Starlight.copy(alpha = 0.24f),
                                    shape = CircleShape,
                                ),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) Starlight else Starlight.copy(alpha = 0.5f),
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Tint strength", style = MaterialTheme.typography.titleMedium, color = Starlight)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Clear keeps the glass almost invisible. Strong gives it a deeper colour.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.58f),
        )
        Spacer(Modifier.height(12.dp))
        LiquidSlider(
            value = { strength },
            onValueChange = { raw ->
                strength = raw.coerceIn(0f, 1f)
                AppSettings.setGlassTintStrength(context, strength)
            },
            valueRange = 0f..1f,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(10.dp))
        GlassStrengthLabels(value = { strength })
        Spacer(Modifier.height(20.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                dismissSheet()
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

/** Clear / Strong labels that read the slider value in their own scope. */
@Composable
private fun GlassStrengthLabels(value: () -> Float) {
    val nearClear = value() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Clear",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (nearClear) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (nearClear) HaloGold else Starlight.copy(alpha = 0.45f),
        )
        Text(
            text = "Strong",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (!nearClear) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (!nearClear) HaloGold else Starlight.copy(alpha = 0.45f),
        )
    }
}

/** Colour shown on a tint swatch: the glass colour as it looks over the app surface. */
private fun glassTintPreview(tint: GlassTint): Color {
    val base = glassTintBase(tint)
    return if (AppSettings.isDark) lerp(Color(0xFF14171E), base, 0.8f) else base
}

@Composable
fun ConfirmSheet(
    backdrop: Backdrop,
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(title)
        Spacer(Modifier.height(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.75f),
            textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                backdrop = backdrop,
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
            }
            LiquidButton(
                onClick = {
                    haptics.longPress()
                    onConfirm()
                },
                backdrop = backdrop,
                tint = if (AppSettings.isDark) Color(0xFFA1362F) else Color(0xFFB3261E),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (AppSettings.isDark) Color(0xFFFFDAD6) else Color.White,
                )
            }
        }
    }
}
