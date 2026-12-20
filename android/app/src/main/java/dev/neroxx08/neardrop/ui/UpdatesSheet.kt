package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.ui.m3.BrandMark
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdWavyLoading
import dev.neroxx08.neardrop.util.AppUpdater
import dev.neroxx08.neardrop.util.UpdateInfo
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Dedicated Updates screen: NearDrop logo, current version, one big
 * "Check updates" button, the beta channel toggle and the install action.
 */
@Composable
fun UpdateSettingsSheet(
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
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
        label = "update-screen-state-color",
    )
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading

    SettingsPanelSheet(
        title = "Updates",
        subtitle = "NearDrop V${BuildConfig.VERSION_NAME} for Android.",
        onDismiss = onDismiss,
    ) {
        SheetCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (AppSettings.reduceMotion) {
                    BrandMark(size = 84.dp)
                } else {
                    val logoPulse = rememberInfiniteTransition(label = "update-logo")
                    val logoScale by logoPulse.animateFloat(
                        initialValue = 1f,
                        targetValue = if (busy) 1.08f else 1.045f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = if (busy) 700 else 1800, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "update-logo-scale",
                    )
                    BrandMark(
                        size = 84.dp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = logoScale
                            scaleY = logoScale
                        },
                    )
                }
                Spacer(Modifier.height(14.dp))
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
                NdTag(
                    text = when {
                        Experiments.isBetaVersion() -> "Beta build"
                        receiveBeta -> "Beta channel"
                        else -> "Stable channel"
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(18.dp))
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
                    height = 58.dp,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Check updates",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Crossfade(
                    targetState = stateText,
                    animationSpec = tween(durationMillis = 220),
                    label = "update-screen-state-text",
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
                    Spacer(Modifier.height(12.dp))
                    NdWavyLoading(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
                if (state is UpdateState.Downloading) {
                    Spacer(Modifier.height(12.dp))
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
                    Spacer(Modifier.height(16.dp))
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
                } else if (state !is UpdateState.Checking && state !is UpdateState.Downloading) {
                    Spacer(Modifier.height(14.dp))
                    WhatsNewButton(onClick = {
                        haptics.click()
                        onOpenWhatsNew()
                    })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("Update options", "Choose which versions NearDrop offers you.")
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
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        SheetNote("Updates come from GitHub releases. Nothing is downloaded until you tap Install update or turn on Update automatically. Android always asks you to confirm the install.")
    }
}
