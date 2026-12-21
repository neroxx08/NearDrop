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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** Menus opened from the Settings categories. */
enum class SettingsPanel {
    Personalization, Performance, StatusCapabilities, Island, Experimental, Data, About
}

/**
 * About page: big NearDrop logo, app name, version and build, then only the
 * Check update button. When an update exists, a bottom panel shows Update
 * available with What's new and two buttons: Update now and Update later.
 */
@Composable
fun AboutSettingsPage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var panelInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdatePanel by remember { mutableStateOf(false) }

    fun installReady(file: File) {
        if (AppUpdater.installApk(context, file)) {
            AppSettings.clearPendingUpdate(context)
            updateState = UpdateState.Ready(file)
        } else {
            updateState = UpdateState.Ready(
                file,
                "Allow installs from NearDrop, then tap Install again.",
            )
        }
    }

    fun startUpdate(info: UpdateInfo) {
        val pendingPath = AppSettings.pendingUpdatePath
        if (AppSettings.pendingUpdateVersion == info.version && pendingPath != null) {
            val pendingFile = File(pendingPath)
            if (pendingFile.exists()) {
                installReady(pendingFile)
                return
            }
        }
        val url = info.apkUrl
        if (url == null) {
            updateState = UpdateState.Error("No APK found in the latest release.")
            showUpdatePanel = false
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
                showUpdatePanel = false
            }
        }
    }

    fun checkUpdates() {
        haptics.click()
        updateState = UpdateState.Checking
        scope.launch {
            val result = AppUpdater.checkForUpdates(
                BuildConfig.VERSION_NAME,
                force = true,
                includePrerelease = AppSettings.updateBeta,
            )
            updateState = result
            if (result is UpdateState.Available) {
                panelInfo = result.info
                showUpdatePanel = true
            }
        }
    }

    val state = updateState
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading
    val statusText = when (state) {
        UpdateState.Idle, is UpdateState.Available -> null
        UpdateState.Checking -> "Checking GitHub releases…"
        is UpdateState.UpToDate -> "You're up to date (V${state.version})."
        is UpdateState.Downloading -> if (state.progress >= 0f) {
            "Downloading the update… ${(state.progress * 100).roundToInt()}%"
        } else {
            "Downloading the update…"
        }
        is UpdateState.Ready -> state.message ?: "Update downloaded."
        is UpdateState.Error -> state.message
    }
    val statusColor = when (state) {
        is UpdateState.Error -> MaterialTheme.colorScheme.error
        is UpdateState.UpToDate, is UpdateState.Ready -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val animatedStateColor by animateColorAsState(
        targetValue = statusColor,
        animationSpec = tween(durationMillis = 240),
        label = "about-update-state-color",
    )

    SettingsPage(
        title = "About",
        onBack = onBack,
        bottomBar = {
            Column {
                if (state is UpdateState.Ready) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            installReady(state.file)
                        },
                        style = NdButtonStyle.Tonal,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Install",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                NdButton(
                    onClick = { checkUpdates() },
                    style = NdButtonStyle.Primary,
                    height = 56.dp,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Check update",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (AppSettings.reduceMotion) {
                BrandMark(size = 112.dp)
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
                BrandMark(
                    size = 112.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    },
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "NearDrop",
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} · build ${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(40.dp))

            if (state is UpdateState.Checking) {
                NdWavyLoading(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
            }
            if (state is UpdateState.Downloading) {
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
                Spacer(Modifier.height(12.dp))
            }
            if (statusText != null) {
                Crossfade(
                    targetState = statusText,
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
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    val info = panelInfo
    if (showUpdatePanel && info != null &&
        (state is UpdateState.Available || state is UpdateState.Downloading || state is UpdateState.Ready)
    ) {
        UpdateAvailablePanel(
            state = state,
            info = info,
            onLater = {
                haptics.tick()
                showUpdatePanel = false
            },
            onUpdateNow = { selected -> startUpdate(selected) },
            onInstall = { file -> installReady(file) },
        )
    }
}

@Composable
private fun UpdateAvailablePanel(
    state: UpdateState,
    info: UpdateInfo,
    onLater: () -> Unit,
    onUpdateNow: (UpdateInfo) -> Unit,
    onInstall: (File) -> Unit,
) {
    val haptics = rememberHaptics()
    val notes = remember(info.notes) { formatUpdateNotes(info.notes) }
    NdBottomSheet(onDismiss = onLater) {
        SheetTitle("Update available")
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NdTag(
                text = "V${info.version}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (info.prerelease) {
                NdTag(text = "Beta")
            }
            info.downloadLabel?.let { size ->
                Text(
                    text = size,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "What's new",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (state) {
            is UpdateState.Downloading -> {
                Spacer(Modifier.height(16.dp))
                val progress = state.progress
                if (progress >= 0f) {
                    NdProgress(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    NdWavyLoading(modifier = Modifier.fillMaxWidth())
                }
            }
            is UpdateState.Ready -> {
                state.message?.let { message ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            else -> Unit
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.tick()
                    onLater()
                },
                style = NdButtonStyle.Outlined,
                height = 50.dp,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "Update later",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
            when (state) {
                is UpdateState.Ready -> {
                    NdButton(
                        onClick = {
                            haptics.click()
                            onInstall(state.file)
                        },
                        style = NdButtonStyle.Primary,
                        height = 50.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Install",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
                is UpdateState.Downloading -> {
                    NdButton(
                        onClick = {},
                        enabled = false,
                        style = NdButtonStyle.Primary,
                        height = 50.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Downloading…",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
                else -> {
                    NdButton(
                        onClick = {
                            haptics.click()
                            onUpdateNow(info)
                        },
                        style = NdButtonStyle.Primary,
                        height = 50.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Update now",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Turns GitHub release markdown into short readable text for the update panel. */
private fun formatUpdateNotes(raw: String): String {
    return raw.lineSequence()
        .map { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> ""
                trimmed.startsWith("#") -> trimmed.trimStart('#').trim()
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> "• " + trimmed.drop(2)
                else -> trimmed
            }
        }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
