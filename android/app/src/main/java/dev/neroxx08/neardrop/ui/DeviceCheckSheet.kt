package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.BrandMark
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.util.CapabilityCheck
import dev.neroxx08.neardrop.util.DeviceCapabilitiesDetector
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Device check: an M3 Expressive loading screen that tests what this phone
 * can do (Wi-Fi, Wi-Fi Direct, NFC, haptics, background receiving, battery,
 * storage, display), then shows a full summary and the protocols NearDrop
 * will use. Opens once after install and again from Settings → About.
 */
@Composable
fun DeviceCheckSheet(onDone: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val checkIds = DeviceCapabilitiesDetector.checkIds
    var revealed by remember { mutableStateOf(emptyList<CapabilityCheck>()) }
    var scanning by remember { mutableStateOf(true) }
    var protocols by remember { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(Unit) {
        revealed = emptyList()
        protocols = emptyList()
        scanning = true
        val pause = if (AppSettings.reduceMotion) 60L else 300L
        for (id in checkIds) {
            delay(pause)
            val item = withContext(Dispatchers.Default) {
                DeviceCapabilitiesDetector.check(context, id)
            }
            revealed = revealed + item
            if (!AppSettings.reduceMotion) haptics.tick()
        }
        protocols = DeviceCapabilitiesDetector.protocols(revealed)
        scanning = false
        if (!AppSettings.reduceMotion) haptics.select()
    }

    val total = checkIds.size
    val count = revealed.size
    val targetProgress = if (total == 0) 1f else count.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        label = "device-check-progress",
    )
    val nextLabel = checkIds.getOrNull(count)?.let { id ->
        when (id) {
            "wifi" -> "Wi-Fi"
            "wifi_direct" -> "Wi-Fi Direct"
            "nfc" -> "NFC"
            "haptics" -> "Haptics"
            "background" -> "Background receiving"
            "battery" -> "Battery"
            "storage" -> "Storage"
            "display" -> "Display"
            else -> id
        }
    }

    SettingsPanelSheet(
        title = "Device check",
        subtitle = "NearDrop checks what this phone can do and picks the right protocols.",
        onDismiss = onDone,
    ) {
        SheetCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 20.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark(size = 56.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (scanning) "Checking this phone…" else "Device check complete",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (scanning) {
                        "Finding compatible protocols for this device."
                    } else {
                        "NearDrop will use only what this phone supports."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "$count of $total checks",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                NdProgress(
                    progress = { animatedProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
                if (scanning) {
                    Spacer(Modifier.height(8.dp))
                    NdWavyLoading(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                    if (nextLabel != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NdLoadingIndicator(modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Checking $nextLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SheetCard {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                SheetCardTitle(
                    title = "Capabilities",
                    subtitle = if (scanning) "Results appear as each check finishes." else "$count checks on this phone.",
                )
                revealed.forEach { item ->
                    CapabilityRow(item = item)
                }
                if (scanning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NdLoadingIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = nextLabel?.let { "Checking $it…" } ?: "Finishing…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !scanning,
            enter = fadeIn() + slideInVertically { it / 8 },
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                SheetCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 16.dp, bottom = 16.dp),
                    ) {
                        Text(
                            text = "Protocols NearDrop will use",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Only the protocols this phone supports are enabled. Unsupported ones stay hidden or off.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            protocols.forEach { protocol ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    NdTag(text = protocol)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        NdButton(
            onClick = {
                haptics.select()
                AppSettings.setDeviceCheckDone(context, true)
                onDone()
            },
            style = NdButtonStyle.Primary,
            height = 54.dp,
            enabled = !scanning,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (scanning) "Checking…" else "Done",
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
        Spacer(Modifier.height(6.dp))
        SheetNote("You can run this check again from Settings → About → Device capabilities.")
    }
}

@Composable
private fun CapabilityRow(item: CapabilityCheck) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = when {
                item.ok -> Icons.Rounded.CheckCircle
                item.optional -> Icons.Rounded.Info
                else -> Icons.Rounded.Error
            },
            contentDescription = null,
            tint = when {
                item.ok -> MaterialTheme.colorScheme.primary
                item.optional -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.error
            },
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
