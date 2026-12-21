package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdHeader
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.util.Haptics

/**
 * Experimental Device tab preview: trusted and blocked devices with quick
 * actions. Only shown when the "device_tab" experiment is on.
 */
@Composable
internal fun DevicePreviewTab(
    trustedDevices: List<Device>,
    blockedDevices: List<Device>,
    haptics: Haptics,
    onUntrust: (Device) -> Unit,
    onBlock: (Device) -> Unit,
    onUnblock: (Device) -> Unit,
) {
    var confirmBlockId by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 160.dp),
    ) {
        NdHeader(
            title = "Device",
            subtitle = "Early preview of the Device tab. Battery level, notifications and more devices arrive in a later version.",
        )
        Spacer(Modifier.height(18.dp))
        NdCard(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Experimental preview — things here may change or break.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(22.dp))
        DeviceSectionHeader("TRUSTED DEVICES", trustedDevices.size)
        Spacer(Modifier.height(10.dp))
        if (trustedDevices.isEmpty()) {
            DeviceEmptyCard("No trusted device yet. Always trust a request to add one.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                trustedDevices.forEach { device ->
                    DevicePreviewCard(
                        device = device,
                        status = "Trusted — can send without asking",
                        primaryLabel = "Untrust",
                        primaryStyle = NdButtonStyle.Tonal,
                        onPrimary = {
                            haptics.tick()
                            onUntrust(device)
                        },
                        secondaryLabel = if (confirmBlockId == device.id) "Confirm block" else "Block",
                        dangerSecondary = true,
                        onSecondary = {
                            haptics.error()
                            if (confirmBlockId == device.id) {
                                confirmBlockId = null
                                haptics.error()
                                onBlock(device)
                            } else {
                                confirmBlockId = device.id
                                haptics.tick()
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        DeviceSectionHeader("BLOCKED DEVICES", blockedDevices.size)
        Spacer(Modifier.height(10.dp))
        if (blockedDevices.isEmpty()) {
            DeviceEmptyCard("No blocked device. Blocked devices cannot send anything to this phone.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                blockedDevices.forEach { device ->
                    DevicePreviewCard(
                        device = device,
                        status = "Blocked — every transfer is refused",
                        primaryLabel = "Unblock",
                        primaryStyle = NdButtonStyle.Tonal,
                        onPrimary = {
                            haptics.select()
                            onUnblock(device)
                        },
                        secondaryLabel = null,
                        dangerSecondary = false,
                        onSecondary = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceSectionHeader(label: String, count: Int) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NdSectionLabel(text = label, modifier = Modifier.weight(1f))
        if (count > 0) {
            NdTag(
                text = "$count",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun DeviceEmptyCard(text: String) {
    NdCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DevicePreviewCard(
    device: Device,
    status: String,
    primaryLabel: String,
    primaryStyle: NdButtonStyle,
    onPrimary: () -> Unit,
    secondaryLabel: String?,
    dangerSecondary: Boolean,
    onSecondary: () -> Unit,
) {
    NdCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NdIconBadge(
                size = 40.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NdButton(
                onClick = onPrimary,
                style = primaryStyle,
                height = 40.dp,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(primaryLabel, maxLines = 1, style = MaterialTheme.typography.labelMediumEmphasized)
            }
            if (secondaryLabel != null) {
                NdButton(
                    onClick = onSecondary,
                    style = NdButtonStyle.Outlined,
                    height = 40.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = secondaryLabel,
                        maxLines = 1,
                        color = if (dangerSecondary) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                    )
                }
            }
        }
    }
}
