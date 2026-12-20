package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.util.AppUpdater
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

/**
 * About sheet: one merged About + Version card (animated logo, name, version,
 * build, channel, big "Check updates" button), then a collapsible
 * "Update and version settings" dropdown (beta channel, automatic updates,
 * What's new), beta feedback and NearDrop Lite.
 */
@Composable
fun AboutSettingsSheet(
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenDeviceCheck: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var confirmLite by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showVersionSettings by remember { mutableStateOf(false) }
    var receiveBeta by remember { mutableStateOf(false) }
    var updateAuto by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    LaunchedEffect(Unit) {
        receiveBeta = AppSettings.updateBeta
        updateAuto = AppSettings.updateAuto
        updateState = AppUpdater.checkForUpdates(
            BuildConfig.VERSION_NAME,
            includePrerelease = AppSettings.updateBeta,
        )
    }

    fun startUpdate(info: UpdateInfo) {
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
        UpdateState.Idle -> "Tap Check updates to ask GitHub for the latest release."
        UpdateState.Checking -> "Checking GitHub releases…"
        is UpdateState.UpToDate -> "You're up to date (V${state.version})."
        is UpdateState.Available -> if (pendingReady) {
            "Update V${state.info.version} is downloaded and will install the next time you open NearDrop."
        } else {
            val tag = if (state.info.prerelease) " (beta)" else ""
            val size = state.info.downloadLabel?.let { " (download: $it)" } ?: ""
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
        label = "about-update-state-color",
    )
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading

    SettingsPanelSheet(
        title = "About",
        subtitle = "About & version · NearDrop V${BuildConfig.VERSION_NAME} for Android.",
        onDismiss = onDismiss,
    ) {
        val dismissSheet = LocalSheetDismiss.current
        // About and Version merged: animated logo, name, version, channel and the big Check updates button.
        SheetCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 20.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (AppSettings.reduceMotion) {
                    dev.neroxx08.neardrop.ui.m3.BrandMark(size = 64.dp)
                } else {
                    val logoPulse = rememberInfiniteTransition(label = "about-logo")
                    val logoScale by logoPulse.animateFloat(
                        initialValue = 1f,
                        targetValue = if (busy) 1.08f else 1.045f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = if (busy) 700 else 1800,
                                easing = FastOutSlowInEasing,
                            ),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "about-logo-scale",
                    )
                    dev.neroxx08.neardrop.ui.m3.BrandMark(
                        size = 64.dp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = logoScale
                            scaleY = logoScale
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "NearDrop",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} · build ${BuildConfig.VERSION_CODE}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NdTag(
                        text = when {
                            Experiments.isBetaVersion() -> "Beta build"
                            receiveBeta -> "Beta channel"
                            else -> "Stable channel"
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    NdTag(text = "Android")
                }
                Spacer(Modifier.height(16.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        updateState = UpdateState.Checking
                        scope.launch {
                            updateState = AppUpdater.checkForUpdates(
                                BuildConfig.VERSION_NAME,
                                force = true,
                                includePrerelease = AppSettings.updateBeta,
                            )
                        }
                    },
                    style = NdButtonStyle.Primary,
                    height = 56.dp,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Check updates",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Crossfade(
                    targetState = stateText,
                    animationSpec = tween(durationMillis = 220),
                    label = "about-update-state-text",
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = animatedStateColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state is UpdateState.Checking) {
                    Spacer(Modifier.height(10.dp))
                    NdWavyLoading(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
                if (state is UpdateState.Downloading) {
                    Spacer(Modifier.height(10.dp))
                    val progress = state.progress
                    if (progress >= 0f) {
                        NdProgress(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        )
                    } else {
                        NdWavyLoading(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        )
                    }
                }
                if (state is UpdateState.Available || state is UpdateState.Ready) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NdButton(
                            onClick = {
                                haptics.click()
                                when (state) {
                                    is UpdateState.Available -> startUpdate(state.info)
                                    is UpdateState.Ready -> {
                                        if (AppUpdater.installApk(context, state.file)) {
                                            AppSettings.clearPendingUpdate(context)
                                            updateState = UpdateState.Ready(state.file)
                                        } else {
                                            updateState = UpdateState.Ready(
                                                state.file,
                                                "Allow installs from NearDrop, then tap Install again.",
                                            )
                                        }
                                    }
                                    else -> Unit
                                }
                            },
                            style = NdButtonStyle.Primary,
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (state is UpdateState.Available) "Install update" else "Install",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                            )
                        }
                        WhatsNewButton(onClick = {
                            haptics.click()
                            onOpenWhatsNew()
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
                NdButton(
                    onClick = {
                        haptics.click()
                        onOpenDeviceCheck()
                    },
                    style = NdButtonStyle.Outlined,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FactCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Device capabilities",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Collapsible dropdown: Update and version settings (collapsed by default).
        SheetCard {
            val chevronAngle by animateFloatAsState(
                targetValue = if (showVersionSettings) 90f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "version-settings-chevron",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.click()
                        showVersionSettings = !showVersionSettings
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update and version settings",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Beta channel, automatic updates and release notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = if (showVersionSettings) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronAngle },
                )
            }
            AnimatedVisibility(visible = showVersionSettings) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SheetDivider()
                    SheetToggleRow(
                        title = "Receive beta versions",
                        subtitle = "Beta builds may be unstable or crash (pre-release or -beta / -rc tags). Off: only stable releases.",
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
                        title = "Update automatically",
                        subtitle = "Downloads new versions in the background and installs them at the next app start.",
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
                    SheetDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        NdButton(
                            onClick = {
                                haptics.click()
                                onOpenWhatsNew()
                            },
                            style = NdButtonStyle.Outlined,
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "What's new",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                            )
                        }
                    }
                    SheetNote("Updates come from GitHub releases. Nothing is downloaded until you tap Install update or turn on Update automatically. Android always asks you to confirm the install.")
                }
            }
        }

        if (Experiments.isBetaVersion() || receiveBeta) {
            Spacer(Modifier.height(10.dp))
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
        Spacer(Modifier.height(10.dp))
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
internal fun WhatsNewButton(onClick: () -> Unit) {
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
