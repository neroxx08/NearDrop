package dev.neroxx08.neardrop.ui

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.net.BackgroundReceiveService
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.NdSwitch
import dev.neroxx08.neardrop.ui.m3.PulsingDot
import dev.neroxx08.neardrop.ui.m3.StatusDot
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Success
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics

private enum class PermissionTone { Ok, Attention, Neutral }

private data class PermissionItem(
    val key: String,
    val title: String,
    val detail: String,
    val status: String,
    val tone: PermissionTone,
    val glyph: Int,
    val actionLabel: String = "Open",
    val onAction: (() -> Unit)? = null,
    val toggleValue: Boolean? = null,
    val onToggle: ((Boolean) -> Unit)? = null,
)

/**
 * Settings → Permissions: background mode and every capability of the app with
 * its live status and a shortcut to the right Android settings screen.
 * Statuses refresh whenever the app comes back to the foreground.
 */
@Composable
fun PermissionsSettingsSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var refreshKey by remember { mutableIntStateOf(0) }
    var askedNotifications by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                // Show the ongoing notification again if it was hidden while
                // notifications were not allowed yet.
                BackgroundMode.refreshNotification(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        askedNotifications = true
        refreshKey++
        if (granted) {
            haptics.select()
            BackgroundMode.refreshNotification(context)
        } else {
            haptics.tick()
        }
    }

    val nfcAdapter = remember { runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() }
    val hasNfc = nfcAdapter != null
    val nfcOn = remember(refreshKey) { runCatching { nfcAdapter?.isEnabled == true }.getOrDefault(false) }
    val canInstall = remember(refreshKey) {
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }
    val clipboardOn = remember(refreshKey) { clipboardSyncEnabled(context) }
    val backgroundOn = BackgroundReceiveService.running
    val notificationsOn = remember(refreshKey) {
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(false)
    }
    val notificationsRuntimeGranted = remember(refreshKey) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val overlayAllowed = remember(refreshKey) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    }
    val batteryUnrestricted = remember(refreshKey) {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    val backgroundItems = listOf(
        PermissionItem(
            key = "background",
            title = "Background mode",
            detail = "Keep NearDrop ready to receive files from nearby phones while it is in the background.",
            status = if (backgroundOn) "On" else "Off",
            tone = if (backgroundOn) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 5,
            toggleValue = backgroundOn,
            onToggle = { enabled ->
                if (enabled) {
                    haptics.select()
                    BackgroundMode.enable(context)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !notificationsRuntimeGranted && !askedNotifications
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    haptics.tick()
                    BackgroundMode.disable(context)
                }
            },
        ),
        PermissionItem(
            key = "notifications",
            title = "Notifications",
            detail = "Show the background status, file arrivals and transfer requests with Allow once / Always trust / Block.",
            status = if (notificationsOn) "Allowed" else "Not allowed",
            tone = if (notificationsOn) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 6,
            actionLabel = if (notificationsOn) "Open" else "Allow",
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !notificationsRuntimeGranted && !askedNotifications
                ) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openSystemSettings(
                        context,
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }
            },
        ),
        PermissionItem(
            key = "overlay",
            title = "Receive animation",
            detail = "Show the star animation over other apps when a file arrives in the background.",
            status = if (overlayAllowed) "Allowed" else "Not allowed",
            tone = if (overlayAllowed) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 3,
            actionLabel = if (overlayAllowed) "Open" else "Allow",
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
        PermissionItem(
            key = "battery",
            title = "Battery optimization",
            detail = "Stop Android from pausing background work. Set NearDrop to Unrestricted.",
            status = if (batteryUnrestricted) "Unrestricted" else "Optimized",
            tone = if (batteryUnrestricted) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 7,
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
    )

    val items = listOf(
        PermissionItem(
            key = "nfc",
            title = "NFC tap",
            detail = "Read this phone's address when two phones touch.",
            status = when {
                !hasNfc -> "Not on this phone"
                nfcOn -> "On"
                else -> "Off"
            },
            tone = when {
                !hasNfc -> PermissionTone.Neutral
                nfcOn -> PermissionTone.Ok
                else -> PermissionTone.Attention
            },
            glyph = 0,
            onAction = if (hasNfc) {
                {
                    openSystemSettings(
                        context,
                        Intent(Settings.ACTION_NFC_SETTINGS),
                        Intent(Settings.ACTION_WIRELESS_SETTINGS),
                    )
                }
            } else {
                null
            },
        ),
        PermissionItem(
            key = "install",
            title = "Install updates",
            detail = "Open the Android installer for NearDrop updates.",
            status = if (canInstall) "Allowed" else "Not allowed",
            tone = if (canInstall) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 1,
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
        PermissionItem(
            key = "clipboard",
            title = "Clipboard sync",
            detail = "Optional background sync of copied text with your PC.",
            status = if (clipboardOn) "On" else "Off",
            tone = if (clipboardOn) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 2,
            onAction = {
                openSystemSettings(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
        ),
        PermissionItem(
            key = "wifi",
            title = "Wi-Fi and network",
            detail = "Find devices and send files on your local Wi-Fi. Granted at install.",
            status = "Allowed",
            tone = PermissionTone.Ok,
            glyph = 3,
        ),
        PermissionItem(
            key = "vibrate",
            title = "Vibration",
            detail = "Light haptic feedback for taps and sends. Switch it in Motion.",
            status = "Allowed",
            tone = PermissionTone.Ok,
            glyph = 4,
        ),
    )
    val allItems = backgroundItems + items
    val needsAttention = allItems.count { it.tone == PermissionTone.Attention }

    SettingsPanelSheet(
        title = "Permissions",
        subtitle = "Background mode, every capability NearDrop uses, live status and shortcuts to Android settings.",
        onDismiss = onDismiss,
    ) {
        NdCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NdIconBadge(
                    size = 46.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingDot(
                            color = if (needsAttention == 0) Success else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                            active = true,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (needsAttention == 0) {
                                "Everything is ready"
                            } else {
                                "$needsAttention ${if (needsAttention == 1) "permission needs" else "permissions need"} attention"
                            },
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Statuses refresh when you come back from Android settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        NdSectionLabel("BACKGROUND")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            backgroundItems.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(delayMillis = 40 + index * 45, slide = 12.dp),
                ) {
                    PermissionCard(item = item, haptics = haptics)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        NdSectionLabel("PERMISSIONS")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(
                            delayMillis = 40 + (backgroundItems.size + index) * 45,
                            slide = 12.dp,
                        ),
                ) {
                    PermissionCard(item = item, haptics = haptics)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Open a shortcut to change a permission in Android. Statuses refresh when you come back. Background mode keeps receiving over Wi-Fi while NearDrop is away. NearDrop asks for no Bluetooth or location permission.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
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

private fun permissionIcon(kind: Int): androidx.compose.ui.graphics.vector.ImageVector = when (kind) {
    0 -> Icons.Rounded.Nfc
    1 -> Icons.Rounded.Download
    2 -> Icons.Rounded.ContentPaste
    3 -> Icons.Rounded.Wifi
    4 -> Icons.Rounded.Vibration
    5 -> Icons.Rounded.PowerSettingsNew
    6 -> Icons.Rounded.Notifications
    else -> Icons.Rounded.BatteryChargingFull
}

@Composable
private fun PermissionCard(
    item: PermissionItem,
    haptics: Haptics,
) {
    val targetTone = when (item.tone) {
        PermissionTone.Ok -> Success
        PermissionTone.Attention -> MaterialTheme.colorScheme.primary
        PermissionTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tone by animateColorAsState(
        targetValue = targetTone,
        animationSpec = tween(durationMillis = 260),
        label = "permission-tone",
    )
    NdCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NdIconBadge(
                size = 42.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = tone,
            ) {
                Icon(
                    imageVector = permissionIcon(item.glyph),
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.tone == PermissionTone.Ok) {
                        PulsingDot(color = tone, modifier = Modifier.size(14.dp), active = true)
                    } else {
                        StatusDot(tone, size = 7.dp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.status,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = tone,
                    )
                }
            }
            val toggle = item.onToggle
            val action = item.onAction
            if (toggle != null) {
                Spacer(Modifier.width(8.dp))
                NdSwitch(
                    checked = item.toggleValue == true,
                    onCheckedChange = toggle,
                )
            } else if (action != null) {
                Spacer(Modifier.width(8.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        action.invoke()
                    },
                    style = NdButtonStyle.Outlined,
                    height = 40.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = Color.Unspecified,
                    )
                }
            }
        }
    }
}

/** True when the NearDrop clipboard accessibility service is enabled. */
private fun clipboardSyncEnabled(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        ?: return false
    manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { info ->
        val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
        serviceInfo.packageName == context.packageName &&
            serviceInfo.name?.endsWith("ClipboardAccessibilityService") == true
    }
}.getOrDefault(false)

/** Opens the first system screen that this phone accepts. */
private fun openSystemSettings(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        val safe = if (context is Activity) intent else intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(safe) }.isSuccess) return
    }
}
