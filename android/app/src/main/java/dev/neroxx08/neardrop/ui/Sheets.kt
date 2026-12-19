package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.ui.m3.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdEmptyHint
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.ui.m3.PulsingDot
import dev.neroxx08.neardrop.ui.m3.RadarGlyph
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets any button inside a Material bottom sheet close it with the sheet animation. */
val LocalSheetDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Official Material 3 Expressive modal bottom sheet used by every NearDrop
 * sheet. The content scrolls inside a bounded column so long settings sheets
 * stay comfortable on every screen size.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NdBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var closing by remember { mutableStateOf(false) }
    val dismissSheet: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                runCatching { sheetState.hide() }
                onDismiss()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = {
            if (!closing) {
                closing = true
                onDismiss()
            }
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        CompositionLocalProvider(LocalSheetDismiss provides dismissSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 20.dp)
                    .navigationBarsPadding(),
                content = content,
            )
        }
    }
}

/** Full settings panel: expressive title, optional subtitle and scrollable content. */
@Composable
fun SettingsPanelSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle(title = title, subtitle = subtitle)
        Spacer(Modifier.height(16.dp))
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (subtitle != null) {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
fun DevicePickerSheet(
    devices: List<Device>,
    destinationId: String?,
    onSelect: (Device) -> Unit,
    onDelete: (Device) -> Unit,
    onPair: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle("Destination device", "Files, photos and text go to the selected device.")
        Spacer(Modifier.height(16.dp))
        if (devices.isEmpty()) {
            NdCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NdEmptyHint("No PC paired yet. Pair your PC once to start sending.")
            }
            Spacer(Modifier.height(14.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                devices.forEachIndexed { index, device ->
                    Box(Modifier.fillMaxWidth().rememberEnter(delayMillis = index * 50, slide = 10.dp)) {
                        DevicePickCard(
                            device = device,
                            selected = device.id == destinationId,
                            haptics = haptics,
                            onSelect = { onSelect(device) },
                            onDelete = { onDelete(device) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onPair()
                },
                modifier = Modifier.weight(1f),
                style = NdButtonStyle.Tonal,
            ) {
                Text("Pair a PC", style = MaterialTheme.typography.labelLarge)
            }
            NdButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                style = NdButtonStyle.Outlined,
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DevicePickCard(
    device: Device,
    selected: Boolean,
    haptics: Haptics,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    NdCard(
        onClick = {
            haptics.select()
            onSelect()
        },
        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                PulsingDot(MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(20.dp), active = false)
            }
            Spacer(Modifier.width(10.dp))
            val glyphColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            NdIconBadge(
                size = 38.dp,
                containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = glyphColor,
            ) {
                DeviceKindGlyph(kind = 0, color = glyphColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${device.host}:${device.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Spacer(Modifier.width(6.dp))
                NdTag(
                    text = "Selected",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
            IconButton(
                onClick = {
                    haptics.longPress()
                    onDelete()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${device.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PairDeviceSheet(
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

    NdBottomSheet(onDismiss = onDismiss) {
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
                        NdIconBadge(
                            size = 64.dp,
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            RadarGlyph(
                                active = scanning,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SheetTitle(
                                title = "Pair a PC",
                                subtitle = "Same Wi-Fi as your PC. Open the NearDrop capsule in DMS and check the Pair tab, or run neardropctl code on the PC.",
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    when {
                        scanning -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            NdLoadingIndicator(modifier = Modifier.size(28.dp))
                            Text(
                                text = "Looking for a PC on your Wi-Fi…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        found.isEmpty() -> NdCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.largeIncreased,
                        ) {
                            Text(
                                text = "No PC found. Check the Wi-Fi, or enter the PC address below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            found.forEachIndexed { index, pc ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .rememberEnter(delayMillis = index * 50, slide = 10.dp),
                                ) {
                                    PcFoundCard(pc = pc, onClick = { startPairing(pc) })
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptics.tick()
                                manualOpen = !manualOpen
                            }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Enter the PC address manually",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        val chevron by animateFloatAsState(
                            targetValue = if (manualOpen) 180f else 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                            label = "manual-chevron",
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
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
                                NdTextField(
                                    value = manualAddress,
                                    onValueChange = { manualAddress = it.take(40) },
                                    modifier = Modifier.weight(1f),
                                    placeholder = "192.168.1.20",
                                    label = "PC address",
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { connectManual() }),
                                )
                                NdButton(
                                    onClick = { connectManual() },
                                    enabled = manualAddress.isNotBlank() && !manualBusy,
                                    style = NdButtonStyle.Tonal,
                                    height = 52.dp,
                                ) {
                                    if (manualBusy) {
                                        NdLoadingIndicator(modifier = Modifier.size(22.dp))
                                    } else {
                                        Text("Connect", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = error != null) {
                        Text(
                            text = error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NdButton(
                            onClick = {
                                haptics.click()
                                scanRound++
                            },
                            enabled = !scanning,
                            style = NdButtonStyle.Tonal,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (scanning) {
                                NdLoadingIndicator(modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = if (scanning) "Scanning…" else "Scan again",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                        NdButton(
                            onClick = {
                                haptics.tick()
                                onDismiss()
                            },
                            style = NdButtonStyle.Outlined,
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge)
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
                        NdIconBadge(
                            size = 64.dp,
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            RadarGlyph(
                                active = pairing,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SheetTitle(
                                title = "Enter the pair code",
                                subtitle = "Type the 6-digit code shown in the NearDrop Pair tab (or by neardropctl code) on ${pc?.name ?: "your PC"}.",
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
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
                                        val boxShape = MaterialTheme.shapes.large
                                        val fill by animateColorAsState(
                                            targetValue = if (filled) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            animationSpec = tween(180),
                                            label = "code-fill",
                                        )
                                        val stroke by animateColorAsState(
                                            targetValue = when {
                                                error != null -> MaterialTheme.colorScheme.error
                                                filled -> MaterialTheme.colorScheme.primary
                                                active -> MaterialTheme.colorScheme.outline
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            },
                                            animationSpec = tween(180),
                                            label = "code-border",
                                        )
                                        val pop by animateFloatAsState(
                                            targetValue = if (filled) 1f else 0.94f,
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
                                                .border(if (active) 2.dp else 1.dp, stroke, boxShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (ch != null) {
                                                Text(
                                                    text = ch.toString(),
                                                    style = MaterialTheme.typography.headlineMediumEmphasized,
                                                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            } else if (active) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .graphicsLayer { alpha = cursorAlpha }
                                                        .background(MaterialTheme.colorScheme.primary),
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
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    val canPair = pc != null && code.length == 6 && !pairing
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NdButton(
                            onClick = {
                                haptics.tick()
                                step = 0
                                code = ""
                                error = null
                            },
                            enabled = !pairing,
                            style = NdButtonStyle.Outlined,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                        NdButton(
                            onClick = { submitPair() },
                            enabled = canPair,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (pairing) {
                                NdLoadingIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = if (pairing) "Pairing…" else "Pair",
                                style = MaterialTheme.typography.labelLarge,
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
    pc: DiscoveredPc,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    NdCard(
        onClick = {
            haptics.click()
            onClick()
        },
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val glyphColor = MaterialTheme.colorScheme.onSecondaryContainer
            NdIconBadge(
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = glyphColor,
            ) {
                DeviceKindGlyph(kind = 0, color = glyphColor, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pc.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${pc.host}:${pc.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NdTag(
                text = "Pair",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
fun RenameDeviceSheet(
    device: Device,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    var name by remember { mutableStateOf(device.name) }
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle("Rename device", "This name is shown on this phone only.")
        Spacer(Modifier.height(16.dp))
        NdTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            modifier = Modifier.fillMaxWidth(),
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
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                style = NdButtonStyle.Outlined,
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
            NdButton(
                onClick = {
                    haptics.select()
                    onRename(name.trim())
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                Text("Save name", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconContentColor = MaterialTheme.colorScheme.error,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            NdButton(
                onClick = {
                    haptics.longPress()
                    onConfirm()
                },
                style = NdButtonStyle.Danger,
                height = 44.dp,
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
