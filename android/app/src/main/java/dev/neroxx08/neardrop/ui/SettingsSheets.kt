package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.GlassCardTint
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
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

/** Menus opened from the Settings grid tiles. */
enum class SettingsPanel { Personalization, Performance, Motion, Permissions, About }

/** About sheet: version, updates, NearDrop Lite switch and credits. */
@Composable
fun AboutSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var confirmLite by remember { mutableStateOf(false) }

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
        is UpdateState.Error -> Danger
        is UpdateState.Available, is UpdateState.Downloading -> HaloGold
        else -> Starlight.copy(alpha = 0.62f)
    }
    val animatedStateColor by animateColorAsState(
        targetValue = stateColor,
        animationSpec = tween(durationMillis = 240),
        label = "update-state-color",
    )
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("About", "NearDrop V${BuildConfig.VERSION_NAME} for Android.")
        Spacer(Modifier.height(12.dp))
        SheetCard {
            SheetCardTitle("Version", "Installed on this phone.")
            Spacer(Modifier.height(4.dp))
            SheetInfoRow("Version", "V${BuildConfig.VERSION_NAME}")
            SheetInfoRow("Build", "${BuildConfig.VERSION_CODE}")
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(10.dp))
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
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        when (state) {
            UpdateState.Checking -> Unit
            is UpdateState.Downloading -> UpdateProgressBar(
                progress = state.progress,
                backdrop = backdrop,
            )
            is UpdateState.Available -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidButton(
                        onClick = {
                            haptics.click()
                            startUpdate(state.info)
                        },
                        backdrop = backdrop,
                        tint = AppSettings.theme.buttonTint,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Install update",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                    WhatsNewButton(
                        backdrop = backdrop,
                        onClick = {
                            haptics.click()
                            onOpenWhatsNew()
                        },
                    )
                }
            }
            is UpdateState.Ready -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidButton(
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
                        backdrop = backdrop,
                        tint = AppSettings.theme.buttonTint,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Install",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                    WhatsNewButton(
                        backdrop = backdrop,
                        onClick = {
                            haptics.click()
                            onOpenWhatsNew()
                        },
                    )
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidButton(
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
                        backdrop = backdrop,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Check for updates",
                            style = MaterialTheme.typography.labelLarge,
                            color = Starlight,
                            maxLines = 1,
                        )
                    }
                    WhatsNewButton(
                        backdrop = backdrop,
                        onClick = {
                            haptics.click()
                            onOpenWhatsNew()
                        },
                    )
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
            backdrop = backdrop,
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
            backdrop = backdrop,
        )
        Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        SheetCard {
            SheetCardTitle("NearDrop Lite", "A lighter mode for low-end phones.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 14.dp),
            ) {
                LiquidButton(
                    onClick = {
                        haptics.select()
                        confirmLite = true
                    },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Switch to NearDrop Lite",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "NearDrop Lite is a mode of this app: every feature, no liquid glass or animations. You can switch back from its Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        SheetNote("Share files, photos and text in a tap, on Wi-Fi or with NFC.\nLiquid glass components from AndroidLiquidGlass (Kyant0).")
        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
    }

    if (confirmLite) {
        AlertDialog(
            onDismissRequest = { confirmLite = false },
            containerColor = Color(0xFF111722),
            title = {
                Text("Switch to NearDrop Lite?", color = Starlight, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "The whole app switches to the flat interface with no liquid glass and no animations. Your phone name, paired PCs and settings stay on this phone. You can switch back from Lite Settings.",
                    color = Starlight.copy(alpha = 0.7f),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLite = false
                        haptics.select()
                        LiteMode.apply(context, true)
                    },
                ) {
                    Text("Switch", color = TabAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLite = false }) {
                    Text("Cancel", color = Starlight.copy(alpha = 0.7f))
                }
            },
        )
    }
}

@Composable
private fun SheetDoneButton(backdrop: Backdrop, haptics: Haptics, onDismiss: () -> Unit) {
    Spacer(Modifier.height(18.dp))
    LiquidButton(
        onClick = {
            haptics.click()
            onDismiss()
        },
        backdrop = backdrop,
        tint = AppSettings.theme.buttonTint,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun SheetAnimationSlider(
    title: String,
    valueText: String,
    subtitle: String,
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    startLabel: String,
    endLabel: String,
    backdrop: Backdrop,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Starlight,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = HaloGold,
        )
    }
    Spacer(Modifier.height(2.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = Starlight.copy(alpha = 0.58f),
    )
    Spacer(Modifier.height(10.dp))
    LiquidSlider(
        value = value,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        visibilityThreshold = 0.01f,
        backdrop = backdrop,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    )
    Spacer(Modifier.height(10.dp))
    val nearStart = value() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = startLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (nearStart) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (nearStart) HaloGold else Starlight.copy(alpha = 0.45f),
        )
        Text(
            text = endLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (!nearStart) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (!nearStart) HaloGold else Starlight.copy(alpha = 0.45f),
        )
    }
}

/** Liquid glass progress bar for the update download. */
@Composable
private fun UpdateProgressBar(progress: Float, backdrop: Backdrop) {
    val shape = Capsule()
    val trackModifier = if (AppSettings.liquidGlass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = GlassCardTint,
            blurRadius = 8.dp,
            lensHeight = 6.dp,
            lensAmount = 10.dp,
        )
    } else {
        Modifier.background(
            if (AppSettings.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
            shape,
        )
    }
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "update-progress",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .then(trackModifier)
            .clip(shape)
            .padding(3.dp),
    ) {
        if (progress < 0f) {
            val transition = rememberInfiniteTransition(label = "update-indeterminate")
            val shift by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "update-shift",
            )
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val segment = maxWidth * 0.3f
                Box(
                    modifier = Modifier
                        .offset(x = (maxWidth - segment) * shift)
                        .width(segment)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(TabAccent),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .clip(shape)
                    .background(TabAccent),
            )
        }
    }
}

@Composable
private fun WhatsNewButton(backdrop: Backdrop, onClick: () -> Unit) {
    LiquidButton(
        onClick = onClick,
        backdrop = backdrop,
    ) {
        Text(
            text = "What's new",
            style = MaterialTheme.typography.labelLarge,
            color = Starlight,
            maxLines = 1,
        )
    }
}
