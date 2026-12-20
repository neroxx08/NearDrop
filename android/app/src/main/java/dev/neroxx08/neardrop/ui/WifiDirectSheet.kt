package dev.neroxx08.neardrop.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.net.WifiDirect
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Experimental Wi-Fi Direct screen (Labs). Finds nearby Android phones with
 * Wi-Fi Direct, forms a direct group and shows the direct-link addresses.
 * Sending then uses the normal NearDrop flow over that link.
 */
@Composable
fun WifiDirectSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { allowed ->
        granted = allowed
        val action = pendingAction
        pendingAction = null
        if (allowed) {
            haptics.select()
            action?.invoke()
        } else {
            haptics.tick()
        }
    }
    fun withPermission(action: () -> Unit) {
        if (granted) {
            action()
        } else {
            pendingAction = action
            permissionLauncher.launch(permission)
        }
    }

    DisposableEffect(Unit) {
        WifiDirect.start(context)
        onDispose { WifiDirect.stop() }
    }

    val supported = WifiDirect.supported
    val wifiEnabled = WifiDirect.wifiEnabled
    val discovering = WifiDirect.discovering
    val connecting = WifiDirect.connecting
    val group = WifiDirect.group
    val error = WifiDirect.error
    val peers = WifiDirect.peers.toList()

    SettingsPanelSheet(
        title = "Wi-Fi Direct",
        subtitle = "Experimental · connect two Android phones directly, without a shared Wi-Fi.",
        onDismiss = onDismiss,
    ) {
        SheetCard {
            SheetCardTitle(
                "Connection",
                if (!supported) {
                    "Wi-Fi Direct is not available on this phone."
                } else if (!wifiEnabled) {
                    "Turn Wi-Fi on to use Wi-Fi Direct."
                } else {
                    WifiDirect.statusText
                },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (supported && !granted) {
                    Text(
                        text = "NearDrop needs the Nearby devices permission to search and connect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            withPermission { WifiDirect.discover() }
                        },
                        style = NdButtonStyle.Primary,
                        height = 48.dp,
                        enabled = supported && wifiEnabled && !discovering && !connecting,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (discovering) "Searching…" else "Discover",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                    if (group != null) {
                        NdButton(
                            onClick = {
                                haptics.tick()
                                WifiDirect.disconnect()
                            },
                            style = NdButtonStyle.Outlined,
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Disconnect",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (group != null) {
            Spacer(Modifier.height(10.dp))
            SheetCard {
                SheetCardTitle(
                    if (group.isOwner) "Direct link · group owner" else "Direct link · client",
                    "The two phones can now reach each other over Wi-Fi Direct.",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SheetInfoRow("Group owner IP", group.ownerAddress ?: "—")
                    SheetInfoRow("This phone IP", group.thisAddress ?: "—")
                    if (!group.networkName.isNullOrBlank()) {
                        SheetInfoRow("Network", group.networkName ?: "—")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Open Receive on the other phone, then go to Send → Nearby devices here. NearDrop finds the other phone over the direct link and sends files or text normally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SheetCard {
            SheetCardTitle(
                "Nearby devices",
                if (group != null) {
                    "Connected. You can still search for other devices."
                } else {
                    "Tap Discover, then connect to the other Android phone."
                },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (peers.isEmpty()) {
                    Text(
                        text = if (discovering) {
                            "Looking for nearby Wi-Fi Direct devices…"
                        } else {
                            "No device listed yet. Both phones must have Wi-Fi on and NearDrop open."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    peers.forEach { peer ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${peer.address} · ${WifiDirect.peerStatusLabel(peer.status)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            NdButton(
                                onClick = {
                                    haptics.select()
                                    withPermission { WifiDirect.connect(peer) }
                                },
                                style = NdButtonStyle.Tonal,
                                height = 38.dp,
                                enabled = !connecting && !discovering,
                            ) {
                                Text(
                                    text = if (connecting) "Connecting…" else "Connect",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SheetCard {
            SheetCardTitle("Experimental", "This Labs feature may not work on every phone.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NdTag(text = "Android only", containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    NdTag(text = "Labs")
                }
                Text(
                    text = "Wi-Fi chips differ: on some phones connecting briefly interrupts the current Wi-Fi, and some phones do not see each other. Works between two Android phones with NearDrop open and the Wi-Fi Direct experiment on. The PC keeps using normal Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        NdButton(
            onClick = {
                haptics.click()
                onDismiss()
            },
            style = NdButtonStyle.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}
