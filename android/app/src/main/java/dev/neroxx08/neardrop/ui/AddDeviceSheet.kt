package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.ui.m3.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.ui.m3.RadarGlyph
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Add device" sheet: scans nearby PCs and Android phones and offers Add
 * (known destination), Trust (incoming whitelist) and Block (incoming
 * blacklist). There is no pairing code: access is granted on the receiver.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddDeviceSheet(
    knownDevices: List<Device>,
    onDismiss: () -> Unit,
    onAdd: (Device) -> Unit,
    onTrust: (Device) -> Unit,
    onBlock: (Device) -> Unit,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var scanRound by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(true) }
    var found by remember { mutableStateOf<List<DiscoveredPc>>(emptyList()) }
    var manualOpen by remember { mutableStateOf(false) }
    var manualAddress by remember { mutableStateOf("") }
    var manualBusy by remember { mutableStateOf(false) }
    var manualPc by remember { mutableStateOf<DiscoveredPc?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scanRound) {
        scanning = true
        found = withContext(Dispatchers.IO) {
            runCatching {
                NearDropClient.discover(4000)
                    .filter { !it.isAndroid || it.token != null }
                    .sortedBy { it.name.lowercase() }
            }.getOrDefault(emptyList())
        }
        scanning = false
    }

    fun submitManual() {
        val address = manualAddress.trim()
        if (address.isEmpty() || manualBusy) return
        haptics.click()
        scope.launch {
            manualBusy = true
            error = null
            manualPc = null
            try {
                manualPc = withContext(Dispatchers.IO) { NearDropClient.info(address) }
                haptics.success()
            } catch (e: NearDropException) {
                haptics.error()
                error = e.message ?: "Can't reach this address."
            } catch (_: Throwable) {
                haptics.error()
                error = "Can't reach this address. Check the IP and the Wi-Fi."
            } finally {
                manualBusy = false
            }
        }
    }

    NdBottomSheet(onDismiss = onDismiss) {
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
                        title = "Add device",
                        subtitle = "Nearby PCs and phones on the same Wi-Fi. Trust lets a device send without asking; Block refuses its transfers.",
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 330.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                            text = "Looking for devices on your Wi-Fi…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    found.isEmpty() -> NdCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.largeIncreased,
                    ) {
                        Text(
                            text = "No device found. Open NearDrop on the PC or on the other phone (Receive tab), on the same Wi-Fi, or enter a PC address below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> found.forEachIndexed { index, pc ->
                        key(pc.id) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .rememberEnter(delayMillis = index * 50, slide = 10.dp),
                            ) {
                                AddFoundCard(
                                    pc = pc,
                                    known = knownDevices.firstOrNull { it.id == pc.id },
                                    haptics = haptics,
                                    onAdd = {
                                        val device = pc.toDevice()
                                        onAdd(device)
                                        onDismiss()
                                    },
                                    onTrust = {
                                        haptics.select()
                                        onTrust(pc.toDevice())
                                    },
                                    onBlock = {
                                        haptics.longPress()
                                        onBlock(pc.toDevice())
                                    },
                                )
                            }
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
                        error = null
                    }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Enter a PC address manually",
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
                            keyboardActions = KeyboardActions(onDone = { submitManual() }),
                        )
                        NdButton(
                            onClick = { submitManual() },
                            enabled = manualAddress.isNotBlank() && !manualBusy,
                            style = NdButtonStyle.Tonal,
                            height = 52.dp,
                        ) {
                            if (manualBusy) {
                                NdLoadingIndicator(modifier = Modifier.size(22.dp))
                            } else {
                                Text("Find", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    manualPc?.let { pc ->
                        Spacer(Modifier.height(10.dp))
                        AddFoundCard(
                            pc = pc,
                            known = knownDevices.firstOrNull { it.id == pc.id },
                            haptics = haptics,
                            onAdd = {
                                onAdd(pc.toDevice())
                                onDismiss()
                            },
                            onTrust = {
                                haptics.select()
                                onTrust(pc.toDevice())
                            },
                            onBlock = {
                                haptics.longPress()
                                onBlock(pc.toDevice())
                            },
                        )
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
                    if (scanning) NdLoadingIndicator(modifier = Modifier.size(20.dp))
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
                    Text("Close", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AddFoundCard(
    pc: DiscoveredPc,
    known: Device?,
    haptics: dev.neroxx08.neardrop.util.Haptics,
    onAdd: () -> Unit,
    onTrust: () -> Unit,
    onBlock: () -> Unit,
) {
    val trusted = known?.isTrusted == true
    val blocked = known?.isBlocked == true
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val glyphColor = MaterialTheme.colorScheme.onSecondaryContainer
            NdIconBadge(
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = glyphColor,
            ) {
                DeviceKindGlyph(
                    kind = if (pc.isAndroid) 1 else 0,
                    color = glyphColor,
                    modifier = Modifier.size(22.dp),
                )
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
                    text = (if (pc.isAndroid) "Android phone · " else "PC · ") + "${pc.host}:${pc.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                blocked -> NdTag(
                    text = "Blocked",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
                trusted -> NdTag(
                    text = "Trusted",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onAdd()
                },
                style = NdButtonStyle.Tonal,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Add", style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
            }
            NdButton(
                onClick = onTrust,
                style = NdButtonStyle.Tonal,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Trust", style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
            }
            NdButton(
                onClick = onBlock,
                style = NdButtonStyle.Outlined,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 6.dp),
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
