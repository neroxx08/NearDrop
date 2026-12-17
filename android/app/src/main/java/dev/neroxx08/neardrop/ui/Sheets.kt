package dev.neroxx08.neardrop.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.GlassTint
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.ui.glass.EmptyHint
import dev.neroxx08.neardrop.ui.glass.GlassButton
import dev.neroxx08.neardrop.ui.glass.GlassStrongTint
import dev.neroxx08.neardrop.ui.glass.GlassTag
import dev.neroxx08.neardrop.ui.glass.GlassTextField
import dev.neroxx08.neardrop.ui.glass.StatusDot
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.glassTintBase
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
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
                content()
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
        SheetTitle("Destination device", "Files, photos and text go to the selected PC.")
        Spacer(Modifier.height(14.dp))
        if (devices.isEmpty()) {
            EmptyHint("No PC paired yet. Pair your PC once to start sending.")
            Spacer(Modifier.height(12.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                devices.forEach { device ->
                    val selected = device.id == destinationId
                    val rowShape = RoundedCornerShape(20.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(
                                if (selected) HaloBlue.copy(alpha = 0.13f) else Starlight.copy(alpha = 0.05f),
                            )
                            .border(
                                1.dp,
                                if (selected) HaloGold.copy(alpha = 0.42f) else Starlight.copy(alpha = 0.09f),
                                rowShape,
                            )
                            .clickable {
                                haptics.select()
                                onSelect(device)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDot(if (selected) HaloGold else Starlight.copy(alpha = 0.4f))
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
                            )
                        }
                        if (selected) {
                            GlassTag("Selected", color = HaloGold)
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Starlight.copy(alpha = 0.06f))
                                .clickable {
                                    haptics.longPress()
                                    onDelete(device)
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
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.click()
                    onPair()
                },
                primary = true,
                modifier = Modifier.weight(1f),
            ) {
                Text("Pair a PC", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.8f))
            }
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
    var step by remember { mutableStateOf(0) }
    var scanRound by remember { mutableStateOf(0) }
    var scanning by remember { mutableStateOf(true) }
    var found by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var target by remember { mutableStateOf<DiscoveredPc?>(null) }
    var code by remember { mutableStateOf("") }
    var pairing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var manualAddress by remember { mutableStateOf("") }
    var manualBusy by remember { mutableStateOf(false) }

    LaunchedEffect(scanRound) {
        scanning = true
        found = withContext(Dispatchers.IO) { NearDropClient.discover(4000) }
        scanning = false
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
                error = e.message ?: "Can't reach this address."
            } catch (t: Throwable) {
                manualBusy = false
                haptics.error()
                error = "Can't reach this address."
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
                error = e.message ?: "Pairing failed."
            } catch (t: Throwable) {
                haptics.error()
                error = "Pairing failed. Check the code and the Wi-Fi."
            } finally {
                pairing = false
            }
        }
    }

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        if (step == 0) {
            SheetTitle(
                title = "Pair a PC",
                subtitle = "Be on the same Wi-Fi as your PC. Open the NearDrop capsule in DMS and check the Pair tab, or run neardropctl code on the PC.",
            )
            Spacer(Modifier.height(14.dp))
            if (scanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = HaloGold,
                    )
                    Text(
                        text = "Looking for a PC on your Wi-Fi…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.8f),
                    )
                }
            } else if (found.isEmpty()) {
                Text(
                    text = "No PC found. Check the Wi-Fi, or type the PC address below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.7f),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    found.forEach { pc ->
                        val rowShape = RoundedCornerShape(18.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(Starlight.copy(alpha = 0.05f))
                                .border(1.dp, Starlight.copy(alpha = 0.09f), rowShape)
                                .clickable { startPairing(pc) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusDot(HaloBlue)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pc.name, style = MaterialTheme.typography.titleMedium, color = Starlight)
                                Text(
                                    text = "${pc.host}:${pc.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Starlight.copy(alpha = 0.5f),
                                )
                            }
                            Text("Pair", style = MaterialTheme.typography.labelLarge, color = HaloGold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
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
                Spacer(Modifier.height(18.dp))
                GlassButton(
                    backdrop = backdrop,
                    onClick = { connectManual() },
                    enabled = manualAddress.isNotBlank() && !manualBusy,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                    modifier = Modifier.padding(top = 20.dp),
                ) {
                    Text(
                        text = if (manualBusy) "…" else "Connect",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                    )
                }
            }
            error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    color = Danger,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    backdrop = backdrop,
                    onClick = {
                        haptics.click()
                        scanRound++
                    },
                    enabled = !scanning,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Scan again", style = MaterialTheme.typography.labelLarge, color = Starlight)
                }
                GlassButton(
                    backdrop = backdrop,
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.8f))
                }
            }
        } else {
            val pc = target
            SheetTitle(
                title = "Enter the pair code",
                subtitle = "Type the 6-digit code shown in the NearDrop Pair tab (or by neardropctl code) on ${pc?.name ?: "your PC"}.",
            )
            Spacer(Modifier.height(14.dp))
            GlassTextField(
                value = code,
                onValueChange = { value ->
                    val next = value.filter { it.isDigit() }.take(6)
                    if (next.length > code.length) haptics.tick()
                    code = next
                    error = null
                },
                backdrop = backdrop,
                placeholder = "123456",
                label = "6-digit code",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submitPair() }),
            )
            error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    color = Danger,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    backdrop = backdrop,
                    onClick = {
                        haptics.tick()
                        step = 0
                        code = ""
                        error = null
                    },
                ) {
                    Text("Back", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
                }
                GlassButton(
                    backdrop = backdrop,
                    onClick = { submitPair() },
                    enabled = pc != null && code.length == 6 && !pairing,
                    primary = true,
                    modifier = Modifier.weight(1f),
                ) {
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
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
            }
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.select()
                    onRename(name.trim())
                },
                enabled = name.isNotBlank(),
                primary = true,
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
    var strength by remember { mutableFloatStateOf(AppSettings.glassTintStrength) }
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
                        modifier = Modifier
                            .size(if (selected) 36.dp else 32.dp)
                            .clip(CircleShape)
                            .background(glassTintPreview(option))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Starlight else Starlight.copy(alpha = 0.24f),
                                shape = CircleShape,
                            ),
                    )
                    Spacer(Modifier.height(6.dp))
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
        val nearClear = strength < 0.5f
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
        Spacer(Modifier.height(20.dp))
        GlassButton(
            backdrop = backdrop,
            onClick = {
                haptics.click()
                dismissSheet()
            },
            primary = true,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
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
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Starlight.copy(alpha = 0.85f))
            }
            GlassButton(
                backdrop = backdrop,
                onClick = {
                    haptics.longPress()
                    onConfirm()
                },
                tint = if (AppSettings.isDark) Color(0x73A1362F) else Color(0xFFB3261E),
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
