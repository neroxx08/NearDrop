package dev.neroxx08.neardrop.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.ConfigMigration
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.launch
import java.io.File

/** Performance sheet: detected hardware, applied profile, tune again or switch to Lite. */
@Composable
fun PerformanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onOpenLiteSwitch: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    val customized = AppSettings.liquidGlass != profile.presetGlass ||
        AppSettings.animStars != profile.presetStars ||
        AppSettings.animSpeed != profile.presetSpeed ||
        AppSettings.animSuction != profile.presetSuction ||
        AppSettings.highRefreshRate != profile.presetHighRefresh

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Performance",
            subtitle = "NearDrop checks memory, graphics, processor and screen at first start, then picks the best settings for this phone.",
        )
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Starlight.copy(alpha = 0.06f))
                .padding(14.dp),
        ) {
            Text("Detected device", style = MaterialTheme.typography.titleSmall, color = Starlight)
            Spacer(Modifier.height(6.dp))
            PerfRow("Profile", profile.tier.label)
            PerfRow("Memory", profile.ramLabel + if (profile.lowRamDevice) " · low-RAM phone" else "")
            PerfRow("Processor", profile.coresLabel)
            PerfRow("Graphics", profile.gpuLabel)
            PerfRow("Screen", "Up to ${profile.refreshLabel}")
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Starlight.copy(alpha = 0.06f))
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Applied profile",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (customized) "Customized" else "Automatic",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (customized) Starlight.copy(alpha = 0.6f) else TabAccent,
                )
            }
            Spacer(Modifier.height(6.dp))
            PerfRow("Liquid glass", if (AppSettings.liquidGlass) "On" else "Off")
            PerfRow("Send animation", "${AppSettings.sendStarCount} stars · ${AppSettings.sendFlightMillis} ms")
            PerfRow("120 Hz", if (AppSettings.highRefreshRate) "On" else "Off")
            if (customized) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "You changed some settings by hand. Auto-configure brings back the recommended profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (profile.tier == DeviceTier.LOW) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(TabAccent.copy(alpha = 0.12f))
                    .padding(14.dp),
            ) {
                Text(
                    "NearDrop Lite is recommended for this phone",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Same features as NearDrop, with no liquid glass and no animations. It stays smooth on low-end hardware.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(10.dp))
                LiquidButton(
                    onClick = {
                        haptics.select()
                        onOpenLiteSwitch()
                    },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Switch to NearDrop Lite", style = MaterialTheme.typography.labelLarge, color = Starlight)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        LiquidButton(
            onClick = {
                haptics.select()
                DeviceProfiler.applyPreset(context, profile)
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Auto-configure again", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }

        if (profile.tier != DeviceTier.LOW) {
            Spacer(Modifier.height(8.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    onOpenLiteSwitch()
                },
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Switch to NearDrop Lite", style = MaterialTheme.typography.labelLarge, color = Starlight)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "NearDrop Lite has every feature, without liquid glass or animations.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.5f),
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Changing Liquid glass, Send animation sliders or 120 Hz in Settings can make NearDrop lag. NearDrop asks before applying them.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.45f),
        )
        Spacer(Modifier.height(14.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                onDismiss()
            },
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = Starlight)
        }
    }
}

@Composable
private fun PerfRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
            modifier = Modifier.weight(0.38f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight,
            modifier = Modifier.weight(0.62f),
        )
    }
}

private enum class SwitchPhase { Idle, Busy, Downloading, Ready, Installed, Failed }

/**
 * Guided switch between NearDrop and NearDrop Lite: downloads the other
 * APK, opens Android's installer, waits until it is installed, opens it
 * (it copies the config) and asks Android to uninstall this app.
 * Works in both apps, with a flat Material look.
 */
@Composable
fun LiteSwitchDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val goingFull = BuildConfig.IS_LITE
    val targetPackage = if (goingFull) ConfigMigration.FULL_PACKAGE else ConfigMigration.LITE_PACKAGE
    val targetName = if (goingFull) "NearDrop" else "NearDrop Lite"
    val sourceName = if (goingFull) "NearDrop Lite" else "NearDrop"
    val targetFile = if (goingFull) "NearDrop-full.apk" else "NearDrop-lite.apk"

    var phase by remember {
        mutableStateOf(
            if (AppUpdater.isPackageInstalled(context, targetPackage)) SwitchPhase.Installed else SwitchPhase.Idle,
        )
    }
    var progress by remember { mutableFloatStateOf(-1f) }
    var note by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }

    // Re-check when the user comes back from the installer or from settings.
    val owner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumeTick) {
        if (AppUpdater.isPackageInstalled(context, targetPackage)) {
            phase = SwitchPhase.Installed
            note = null
        }
    }

    fun startDownload() {
        scope.launch {
            phase = SwitchPhase.Busy
            error = null
            note = null
            progress = -1f
            try {
                val info = AppUpdater.fetchLatestRelease(includePrerelease = AppSettings.updateBeta) ?: run {
                    phase = SwitchPhase.Failed
                    error = "Could not read the latest release. Check your connection and try again."
                    return@launch
                }
                val url = if (goingFull) {
                    info.fullApkUrl ?: info.apkUrl.takeIf { !it.orEmpty().contains("lite", true) }
                } else {
                    info.liteApkUrl
                }
                if (url.isNullOrBlank()) {
                    phase = SwitchPhase.Failed
                    error = "The latest release does not include $targetName yet. Try again later."
                    return@launch
                }
                phase = SwitchPhase.Downloading
                val file = AppUpdater.downloadApk(context, url, targetFile) { value ->
                    if (phase == SwitchPhase.Downloading) progress = value
                }
                downloadedFile = file
                phase = SwitchPhase.Ready
            } catch (t: Throwable) {
                phase = SwitchPhase.Failed
                error = t.message?.takeIf { it.isNotBlank() } ?: "Could not download $targetName."
            }
        }
    }

    fun install() {
        val file = downloadedFile ?: return
        note = null
        if (AppUpdater.installApk(context, file)) {
            note = "Tap Install in the Android screen, then come back here."
            phase = SwitchPhase.Ready
        } else {
            note = "Allow installs from $sourceName in Android settings, then come back and tap Install again."
        }
    }

    fun switchNow() {
        val launched = AppUpdater.launchApp(context, targetPackage)
        if (!launched) {
            error = "Could not open $targetName. Open it from your app list."
            return
        }
        // Ask Android to uninstall this app right away: the target already
        // started and copies the config while this app is still installed.
        AppUpdater.requestUninstallSelf(context)
        onDismiss()
    }

    Dialog(onDismissRequest = {
        if (phase != SwitchPhase.Busy && phase != SwitchPhase.Downloading) onDismiss()
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF111722))
                .padding(22.dp),
        ) {
            Text(
                text = if (goingFull) "Switch to NearDrop" else "Switch to NearDrop Lite",
                style = MaterialTheme.typography.titleLarge,
                color = Starlight,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            when (phase) {
                SwitchPhase.Idle -> {
                    Text(
                        text = if (goingFull) {
                            "NearDrop has liquid glass and animations. Your phone name, paired PCs and settings move to it. Android will ask you to uninstall NearDrop Lite after the switch."
                        } else {
                            "NearDrop Lite has every feature with no liquid glass and no animations, so it stays smooth on low-end phones. Your phone name, paired PCs and settings move to it. Android will ask you to uninstall NearDrop after the switch."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { startDownload() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                    ) {
                        Text("Download $targetName")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Cancel", color = Starlight.copy(alpha = 0.75f))
                    }
                }
                SwitchPhase.Busy, SwitchPhase.Downloading -> {
                    val label = if (phase == SwitchPhase.Busy) {
                        "Checking the latest release…"
                    } else if (progress >= 0f) {
                        "Downloading $targetName… ${(progress * 100).toInt()}%"
                    } else {
                        "Downloading $targetName…"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Keep the app open during the download.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.5f),
                    )
                }
                SwitchPhase.Ready -> {
                    Text(
                        text = "$targetName is downloaded. Android will open its installer. When it is installed, come back here to continue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.7f),
                    )
                    if (note != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = note.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.85f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { install() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                    ) {
                        Text("Install $targetName")
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            if (AppUpdater.isPackageInstalled(context, targetPackage)) {
                                phase = SwitchPhase.Installed
                            } else {
                                note = "Still not installed. Finish the Android installer, then tap this again."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("I installed it — continue", color = TabAccent)
                    }
                    if (note != null && note.orEmpty().startsWith("Allow installs")) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:${context.packageName}"),
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open install permission", color = Starlight.copy(alpha = 0.8f))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Cancel", color = Starlight.copy(alpha = 0.75f))
                    }
                }
                SwitchPhase.Installed -> {
                    Text(
                        text = "$targetName is installed on this phone. Tap Continue: $targetName opens and copies your phone name, paired PCs and settings. Android then asks you to uninstall $sourceName.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Keep only one version after the switch to avoid two receivers answering nearby phones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.5f),
                    )
                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF8A8A),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { switchNow() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                    ) {
                        Text(if (goingFull) "Open NearDrop & remove Lite" else "Open NearDrop Lite & remove this app")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Not now", color = Starlight.copy(alpha = 0.75f))
                    }
                }
                SwitchPhase.Failed -> {
                    Text(
                        text = error ?: "Something went wrong.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFF8A8A),
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { startDownload() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TabAccent, contentColor = Color.White),
                    ) {
                        Text("Try again")
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Cancel", color = Starlight.copy(alpha = 0.75f))
                    }
                }
            }
        }
    }
}

/** Confirmation dialog shown before a performance setting that can lag. */
@Composable
fun PerformanceWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF111722),
        title = {
            Text("Change performance settings?", color = Starlight, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(
                "Liquid glass, Send animation and 120 Hz can make NearDrop lag on this phone. Continue only if you want to tune performance.",
                color = Starlight.copy(alpha = 0.7f),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Continue", color = TabAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Starlight.copy(alpha = 0.7f))
            }
        },
    )
}
