package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.UpdateInfo
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** Menus opened from the Settings categories. */
enum class SettingsPanel { Personalization, Performance, Motion, Permissions, Miscellaneous, About }

/** About sheet: version, updates, NearDrop Lite switch and app info. */
@Composable
fun AboutSettingsSheet(
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var confirmLite by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }

    // Loaded after composition so toggling a switch never rebuilds the whole sheet.
    var receiveBeta by remember { mutableStateOf(false) }
    var updateAuto by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        receiveBeta = AppSettings.updateBeta
        updateAuto = AppSettings.updateAuto
        updateState = AppUpdater.checkForUpdates(
            BuildConfig.VERSION_NAME,
            includePrerelease = AppSettings.updateBeta,
        )
    }

    fun startUpdate(info: UpdateInfo) {
        // An automatic update may already be downloaded and waiting.
        val pendingPath = AppSettings.pendingUpdatePath
        if (AppSettings.pendingUpdateVersion == info.version && pendingPath != null) {
            val pendingFile = File(pendingPath)
            if (pendingFile.exists()) {
                if (AppUpdater.installApk(context, pendingFile)) {
                    AppSettings.clearPendingUpdate(context)
                    updateState = UpdateState.Ready(pendingFile)
                } else {
                    updateState = UpdateState.Ready(
                        pendingFile,
                        "Allow installs from NearDrop, then tap Install again.",
                    )
                }
                return
            }
        }
        val url = info.apkUrl
        if (url == null) {
            updateState = UpdateState.Error("No APK found in the latest release.")
            return
        }
        scope.launch {
            updateState = UpdateState.Downloading(0f)
            try {
                val file = AppUpdater.downloadApk(context, url) { progress ->
                    scope.launch {
                        if (updateState is UpdateState.Downloading) {
                            updateState = UpdateState.Downloading(progress)
                        }
                    }
                }
                if (AppUpdater.installApk(context, file)) {
                    AppSettings.clearPendingUpdate(context)
                    updateState = UpdateState.Ready(file)
                } else {
                    updateState = UpdateState.Ready(
                        file,
                        "Allow installs from NearDrop, then tap Install again.",
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                updateState = UpdateState.Error(
                    t.message?.takeIf { it.isNotBlank() } ?: "Download failed.",
                )
            }
        }
    }

    val state = updateState
    val pendingReady = state is UpdateState.Available &&
        AppSettings.pendingUpdateVersion == state.info.version &&
        AppSettings.pendingUpdatePath != null
    val stateText = when (state) {
        UpdateState.Idle -> "Check GitHub for the latest version."
        UpdateState.Checking -> "Checking GitHub releases…"
        is UpdateState.UpToDate -> "You're up to date (V${state.version})."
        is UpdateState.Available -> if (pendingReady) {
            "Update V${state.info.version} is downloaded and will install the next time you open NearDrop."
        } else {
            val tag = if (state.info.prerelease) " (beta)" else ""
            val size = state.info.downloadLabel?.let { " (Download: $it)" } ?: ""
            "Update available: V${state.info.version}$tag$size. You have V${BuildConfig.VERSION_NAME}."
        }
        is UpdateState.Downloading -> if (state.progress >= 0f) {
            "Downloading the update… ${(state.progress * 100).roundToInt()}%"
        } else {
            "Downloading the update…"
        }
        is UpdateState.Ready ->
            state.message ?: "Update downloaded. Tap Install to open the installer."
        is UpdateState.Error -> state.message
    }
    val stateColor = when (state) {
        is UpdateState.Error -> MaterialTheme.colorScheme.error
        is UpdateState.Available, is UpdateState.Downloading -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val animatedStateColor by animateColorAsState(
        targetValue = stateColor,
        animationSpec = tween(durationMillis = 240),
        label = "update-state-color",
    )

    SettingsPanelSheet(
        title = "About",
        subtitle = "NearDrop V${BuildConfig.VERSION_NAME} for Android.",
        onDismiss = onDismiss,
    ) {
        val dismissSheet = LocalSheetDismiss.current
        SheetCard {
            SheetCardTitle("Version", "Installed on this phone.")
            Spacer(Modifier.height(4.dp))
            SheetInfoRow("Version", "V${BuildConfig.VERSION_NAME}")
            SheetInfoRow("Build", "${BuildConfig.VERSION_CODE}")
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("Updates", "NearDrop checks GitHub for the latest version.")
            Spacer(Modifier.height(2.dp))
            Crossfade(
                targetState = stateText,
                animationSpec = tween(durationMillis = 220),
                label = "update-state-text",
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = animatedStateColor,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state) {
                    UpdateState.Checking -> {
                        NdWavyLoading(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        )
                    }
                    is UpdateState.Downloading -> {
                        val progress = state.progress
                        if (progress >= 0f) {
                            NdProgress(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            )
                        } else {
                            NdWavyLoading(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                    is UpdateState.Available -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NdButton(
                                onClick = {
                                    haptics.click()
                                    startUpdate(state.info)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Install update",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                            WhatsNewButton(onClick = {
                                haptics.click()
                                onOpenWhatsNew()
                            })
                        }
                    }
                    is UpdateState.Ready -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NdButton(
                                onClick = {
                                    haptics.click()
                                    if (AppUpdater.installApk(context, state.file)) {
                                        AppSettings.clearPendingUpdate(context)
                                        updateState = UpdateState.Ready(state.file)
                                    } else {
                                        updateState = UpdateState.Ready(
                                            state.file,
                                            "Allow installs from NearDrop, then tap Install again.",
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Install",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                            WhatsNewButton(onClick = {
                                haptics.click()
                                onOpenWhatsNew()
                            })
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NdButton(
                                onClick = {
                                    haptics.click()
                                    scope.launch {
                                        updateState = AppUpdater.checkForUpdates(
                                            BuildConfig.VERSION_NAME,
                                            force = true,
                                            includePrerelease = AppSettings.updateBeta,
                                        )
                                    }
                                },
                                style = NdButtonStyle.Tonal,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Check for updates",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                            WhatsNewButton(onClick = {
                                haptics.click()
                                onOpenWhatsNew()
                            })
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SheetDivider()
            SheetToggleRow(
                title = "Receive Beta Version",
                subtitle = "May be unstable / crash",
                selected = receiveBeta,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    receiveBeta = enabled
                    AppSettings.setUpdateBeta(context, enabled)
                    updateState = UpdateState.Checking
                    scope.launch {
                        updateState = AppUpdater.checkForUpdates(
                            BuildConfig.VERSION_NAME,
                            force = true,
                            includePrerelease = enabled,
                        )
                    }
                },
            )
            SheetDivider()
            SheetToggleRow(
                title = "Update Automatically",
                subtitle = "Downloads new versions in the background and installs them at the next app start",
                selected = updateAuto,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    updateAuto = enabled
                    AppSettings.setUpdateAuto(context, enabled)
                    if (enabled) {
                        scope.launch {
                            val info = (updateState as? UpdateState.Available)?.info
                                ?: (AppUpdater.checkForUpdates(
                                    BuildConfig.VERSION_NAME,
                                    includePrerelease = AppSettings.updateBeta,
                                ) as? UpdateState.Available)?.info?.also {
                                    updateState = UpdateState.Available(it)
                                }
                            if (info != null) AppUpdater.prepareInstall(context, info)
                        }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
        }
        if (Experiments.isBetaVersion() || receiveBeta) {
            Spacer(Modifier.height(12.dp))
            SheetCard {
                SheetCardTitle("Beta feedback", "You are testing beta releases. Tell us what works and what breaks.")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp),
                ) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            showFeedback = true
                        },
                        style = NdButtonStyle.Tonal,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Send beta feedback",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Your message opens as a GitHub issue with app version, channel and device info filled in. Nothing is sent without your confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("NearDrop Lite", "A lighter mode for low-end phones.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 8.dp, bottom = 16.dp),
            ) {
                NdButton(
                    onClick = {
                        haptics.select()
                        confirmLite = true
                    },
                    style = NdButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Switch to NearDrop Lite",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NearDrop Lite is a mode of this app: every feature in a lighter Material interface, without the send animations. You can switch back from its Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetNote("Share files, photos and text in a tap, on Wi-Fi or with NFC.")
        Spacer(Modifier.height(12.dp))
        NdButton(
            onClick = {
                haptics.click()
                dismissSheet()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (confirmLite) {
        AlertDialog(
            onDismissRequest = { confirmLite = false },
            shape = MaterialTheme.shapes.extraLargeIncreased,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Switch to NearDrop Lite?",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "The whole app switches to the lighter Material interface without the send animations. Your phone name, trusted devices and settings stay on this phone. You can switch back from Lite Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                NdButton(
                    onClick = {
                        confirmLite = false
                        haptics.select()
                        LiteMode.apply(context, true)
                    },
                    height = 44.dp,
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                ) {
                    Text("Switch", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLite = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showFeedback) {
        FeedbackDialog(experiment = null, onDismiss = { showFeedback = false })
    }
}

@Composable
private fun WhatsNewButton(onClick: () -> Unit) {
    NdButton(
        onClick = onClick,
        style = NdButtonStyle.Outlined,
        height = 54.dp,
    ) {
        Text(
            text = "What's new",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}
