package dev.neroxx08.neardrop.ui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.util.AppFeedback
import dev.neroxx08.neardrop.util.CapabilityCheck
import dev.neroxx08.neardrop.util.DeviceCapabilitiesDetector
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** State of the device capability scan shared by Device check and Status and capabilities. */
class DeviceCapabilitiesScan {
    var items by mutableStateOf(emptyList<CapabilityCheck>())
    var protocols by mutableStateOf(emptyList<String>())
    var scanning by mutableStateOf(false)
    var started by mutableStateOf(false)
    var runId by mutableIntStateOf(0)

    /** Starts a new capability check run. */
    fun start() {
        runId++
    }
}

private fun capabilityLabel(id: String): String = when (id) {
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

/**
 * Runs the capability checks and exposes the results as Compose state. With
 * autoStart = false the checks wait until start() is called.
 */
@Composable
fun rememberDeviceCapabilitiesScan(autoStart: Boolean = true): DeviceCapabilitiesScan {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val checkIds = DeviceCapabilitiesDetector.checkIds
    val scan = remember {
        DeviceCapabilitiesScan().apply {
            if (autoStart) {
                scanning = true
                started = true
            }
        }
    }
    LaunchedEffect(scan.runId) {
        if (!autoStart && scan.runId == 0) return@LaunchedEffect
        scan.started = true
        scan.items = emptyList()
        scan.protocols = emptyList()
        scan.scanning = true
        val pause = if (AppSettings.reduceMotion) 60L else 300L
        for (id in checkIds) {
            delay(pause)
            val item = withContext(Dispatchers.Default) {
                DeviceCapabilitiesDetector.check(context, id)
            }
            scan.items = scan.items + item
            if (!AppSettings.reduceMotion) haptics.tick()
        }
        scan.protocols = DeviceCapabilitiesDetector.protocols(scan.items)
        scan.scanning = false
        if (!AppSettings.reduceMotion) haptics.select()
    }
    return scan
}

/**
 * First-run Device check: the same capability cards as Status and capabilities,
 * with Continue pinned at the bottom to go on to the next first-run step.
 */
@Composable
fun DeviceCheckSheet(onDone: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scan = rememberDeviceCapabilitiesScan()
    SettingsPage(
        title = "Device check",
        subtitle = "What this phone supports and which protocols NearDrop uses.",
        bottomBar = {
            NdButton(
                onClick = {
                    haptics.select()
                    AppSettings.setDeviceCheckDone(context, true)
                    onDone()
                },
                style = NdButtonStyle.Primary,
                height = 54.dp,
                enabled = !scan.scanning,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (scan.scanning) "Checking…" else "Continue",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        },
    ) {
        CapabilityChecksCard(scan)
        Spacer(Modifier.height(10.dp))
        CapabilityProtocolsCard(scan)
        Spacer(Modifier.height(10.dp))
    }
}

/** Device capabilities card: progress while scanning, then each check result. */
@Composable
internal fun CapabilityChecksCard(
    scan: DeviceCapabilitiesScan,
    onCheck: (() -> Unit)? = null,
) {
    val total = DeviceCapabilitiesDetector.checkIds.size
    val count = scan.items.size
    val targetProgress = if (total == 0) 1f else count.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        label = "device-check-progress",
    )
    val nextLabel = DeviceCapabilitiesDetector.checkIds.getOrNull(count)?.let(::capabilityLabel)
    SheetCard {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            SheetCardTitle(
                title = "Device capabilities",
                subtitle = when {
                    scan.scanning -> "Checking this phone… $count of $total checks"
                    !scan.started -> "Check what this phone supports and which protocols NearDrop uses."
                    else -> "$count checks on this phone."
                },
            )
            if (scan.scanning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 10.dp),
                ) {
                    NdProgress(
                        progress = { animatedProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        NdLoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = nextLabel?.let { "Checking $it…" } ?: "Finishing…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            scan.items.forEach { item ->
                CapabilityRow(item = item)
            }
            if (!scan.scanning && onCheck == null) Spacer(Modifier.height(8.dp))
            if (!scan.scanning && onCheck != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 6.dp, bottom = 12.dp),
                ) {
                    NdButton(
                        onClick = onCheck,
                        style = NdButtonStyle.Tonal,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Check device capabilities",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Protocols NearDrop will use, shown once the capability scan is finished. */
@Composable
internal fun CapabilityProtocolsCard(scan: DeviceCapabilitiesScan) {
    if (scan.scanning || scan.protocols.isEmpty()) return
    SheetCard {
        SheetCardTitle(
            title = "Protocols NearDrop uses",
            subtitle = "Only the protocols this phone supports are enabled.",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            scan.protocols.forEach { protocol ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = protocol,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** Report a wrong capability detection: opens a prefilled GitHub issue or copies the report. */
@Composable
internal fun CapabilityReportDialog(
    items: List<CapabilityCheck>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var message by remember { mutableStateOf("") }
    var phoneModel by remember {
        mutableStateOf("${Build.MANUFACTURER} ${Build.MODEL}".trim())
    }
    var note by remember { mutableStateOf<String?>(null) }
    val report = AppFeedback.buildCapabilitiesReport(items, message, phoneModel)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = "Report a problem",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Tell us if a capability was detected wrong.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                NdTextField(
                    value = message,
                    onValueChange = { message = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "For example: NFC is present but shown as unsupported",
                    singleLine = false,
                )
                Spacer(Modifier.height(12.dp))
                NdTextField(
                    value = phoneModel,
                    onValueChange = { phoneModel = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Phone model",
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = note ?: "App version, Android version, phone model and the detected checks are added automatically. Nothing is sent until you confirm the GitHub issue, or you can copy the report.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (note != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                NdButton(
                    onClick = {
                        haptics.tick()
                        val copied = AppFeedback.copyReport(context, report)
                        note = if (copied) "Report copied to the clipboard." else "Could not copy the report."
                    },
                    style = NdButtonStyle.Outlined,
                    height = 42.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Copy report", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = {
            NdButton(
                onClick = {
                    haptics.click()
                    val opened = AppFeedback.openIssue(context, AppFeedback.capabilitiesIssueUrl(report))
                    note = if (opened) {
                        "Opening GitHub in your browser. Review the issue before submitting."
                    } else {
                        "Could not open a browser. Copy the report instead."
                    }
                },
                height = 44.dp,
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text("Open GitHub issue", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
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
