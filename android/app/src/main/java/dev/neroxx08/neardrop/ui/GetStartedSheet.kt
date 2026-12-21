package dev.neroxx08.neardrop.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.net.BackgroundReceiveService
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Short first-run setup: name the phone, turn on background receiving and
 * make sure Android lets NearDrop stay ready on Wi-Fi. Opened once on a fresh
 * install and any time from Settings → Setup guide.
 */
@Composable
fun GetStartedSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val store = remember { DeviceStore(context.applicationContext) }
    var deviceName by remember { mutableStateOf(store.thisDeviceName) }
    var backgroundOn by remember {
        mutableStateOf(BackgroundReceiveService.running || BackgroundMode.isEnabled(context))
    }
    var askedNotifications by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                backgroundOn = BackgroundReceiveService.running || BackgroundMode.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationsGranted = remember(refreshKey) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        askedNotifications = true
        refreshKey++
        if (granted) haptics.select() else haptics.tick()
    }
    val batteryUnrestricted = remember(refreshKey) {
        val power = context.getSystemService(PowerManager::class.java)
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val receiverReady = AndroidReceiver.listening

    fun finish() {
        store.thisDeviceName = deviceName.trim().take(32)
        AppSettings.setOnboarded(context, true)
        onDismiss()
    }

    SettingsPanelSheet(
        title = "Get started",
        subtitle = "Three quick steps so NearDrop just works: send, receive and stay ready on your Wi-Fi.",
        onDismiss = { finish() },
    ) {
        SheetCard {
            SheetCardTitle("1. Name this phone", "Other devices show this name.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 4.dp, bottom = 14.dp),
            ) {
                NdTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it.take(32) },
                    placeholder = "My phone",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("2. Receive in the background", "Keep NearDrop ready when the app is closed.")
            SheetDivider()
            SheetToggleRow(
                title = if (backgroundOn) "Background mode is on" else "Background mode is off",
                subtitle = "Uses an ongoing notification. Allow notifications so transfer requests can show Allow once / Always trust / Deny.",
                selected = backgroundOn,
                onSelect = { enabled ->
                    if (enabled) {
                        haptics.select()
                        BackgroundMode.enable(context)
                        backgroundOn = true
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !notificationsGranted && !askedNotifications
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        haptics.tick()
                        BackgroundMode.disable(context)
                        backgroundOn = false
                    }
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("3. Battery and Wi-Fi", "Make sure Android does not pause NearDrop.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (receiverReady) {
                        "Ready to receive on Wi-Fi. Other devices on the same Wi-Fi see this phone while NearDrop is open."
                    } else {
                        "Starting the Wi-Fi receiver…"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (receiverReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (batteryUnrestricted) {
                        "Battery: Unrestricted. Android will not pause NearDrop in the background."
                    } else {
                        "Battery: Optimized. Set NearDrop to Unrestricted for reliable background receiving."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!batteryUnrestricted) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            )
                            runCatching { context.startActivity(intent) }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        },
                        style = NdButtonStyle.Tonal,
                        height = 44.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Allow background battery", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetNote("You can change these later in Settings → Permissions.")
        Spacer(Modifier.height(12.dp))
        NdButton(
            onClick = {
                haptics.click()
                finish()
            },
            style = NdButtonStyle.Primary,
            height = 54.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Start using NearDrop", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}
