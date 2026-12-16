package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import dev.neroxx08.neardrop.data.ThemeMode
import dev.neroxx08.neardrop.ui.glass.GlassCardTint
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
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
import dev.neroxx08.neardrop.util.UpdateInfo
import dev.neroxx08.neardrop.util.UpdateState
import dev.neroxx08.neardrop.util.applyHighRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsTab(
    backdrop: Backdrop,
    onOpenSetup: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    onOpenGlassSettings: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val themes = AppTheme.entries
    val current = AppSettings.theme
    val themeIndex = themes.indexOf(current).coerceAtLeast(0)
    var sliderValue by remember { mutableFloatStateOf(themeIndex.toFloat()) }
    val modes = ThemeMode.entries
    val currentMode = AppSettings.themeMode
    val hasPendingColor = AppSettings.theme != AppSettings.appliedTheme

    DisposableEffect(Unit) {
        onDispose { AppSettings.cancelThemePreview() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 128.dp),
        ) {
            GlassHeader(title = "Settings", subtitle = "Simple, clean, yours.")
            Spacer(Modifier.height(22.dp))

            SettingsSectionLabel("DEVICES")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "This phone's name, paired PCs and pairing.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.58f),
            )
            Spacer(Modifier.height(12.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    onOpenDevices()
                },
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Manage devices",
                    style = MaterialTheme.typography.labelLarge,
                    color = Starlight,
                )
            }

            Spacer(Modifier.height(26.dp))
            SettingsSectionLabel("EXPERIENCE")
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Liquid glass", style = MaterialTheme.typography.titleMedium, color = Starlight)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Blur, lens and reflections everywhere in the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.58f),
                    )
                }
                Spacer(Modifier.size(12.dp))
                LiquidToggle(
                    selected = { AppSettings.liquidGlass },
                    onSelect = { enabled ->
                        if (enabled) haptics.select() else haptics.tick()
                        AppSettings.setLiquidGlass(context, enabled)
                    },
                    backdrop = backdrop,
                )
            }
            if (AppSettings.liquidGlass) {
                Spacer(Modifier.height(12.dp))
                LiquidButton(
                    onClick = {
                        haptics.click()
                        onOpenGlassSettings()
                    },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Liquid glass settings",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("120 Hz", style = MaterialTheme.typography.titleMedium, color = Starlight)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Ask the screen for its highest refresh rate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.58f),
                    )
                }
                Spacer(Modifier.size(12.dp))
                LiquidToggle(
                    selected = { AppSettings.highRefreshRate },
                    onSelect = { enabled ->
                        if (enabled) haptics.select() else haptics.tick()
                        AppSettings.setHighRefreshRate(context, enabled)
                        applyHighRefreshRate(context.findActivity(), enabled)
                    },
                    backdrop = backdrop,
                )
            }

            Spacer(Modifier.height(24.dp))

            val hapticsSupported = AppSettings.hapticsSupported
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Haptics",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hapticsSupported) Starlight else Starlight.copy(alpha = 0.35f),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hapticsSupported) {
                            "Light ticks and soft vibrations for taps, sends and copies."
                        } else {
                            "Off on this phone: its classic vibrator cannot play soft haptics."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = if (hapticsSupported) 0.58f else 0.35f),
                    )
                }
                Spacer(Modifier.size(12.dp))
                LiquidToggle(
                    selected = { hapticsSupported && AppSettings.haptics },
                    onSelect = { enabled ->
                        if (!hapticsSupported) return@LiquidToggle
                        if (enabled) {
                            AppSettings.setHaptics(context, true)
                            haptics.select()
                        } else {
                            haptics.tick()
                            AppSettings.setHaptics(context, false)
                        }
                    },
                    backdrop = backdrop,
                    enabled = hapticsSupported,
                )
            }

            Spacer(Modifier.height(26.dp))
            SettingsSectionLabel("APPEARANCE")
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Accent color", style = MaterialTheme.typography.titleMedium, color = Starlight)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${current.label} — tap Apply to keep this color.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.58f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    themes.forEach { theme ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(theme.tabAccent)
                                .border(
                                    1.dp,
                                    if (theme == current) Starlight else Starlight.copy(alpha = 0.2f),
                                    CircleShape,
                                ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LiquidSlider(
                value = { sliderValue },
                onValueChange = { raw ->
                    val index = raw.roundToInt().coerceIn(0, themes.lastIndex)
                    sliderValue = index.toFloat()
                    val picked = themes[index]
                    if (picked != AppSettings.theme) {
                        haptics.select()
                        AppSettings.previewTheme(picked)
                    }
                },
                valueRange = 0f..themes.lastIndex.toFloat(),
                visibilityThreshold = 0.01f,
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                steps = themes.lastIndex,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                themes.forEachIndexed { index, theme ->
                    Text(
                        text = theme.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (index == themeIndex) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (index == themeIndex) HaloGold else Starlight.copy(alpha = 0.45f),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Text("Mode", style = MaterialTheme.typography.titleMedium, color = Starlight)
            Spacer(Modifier.height(2.dp))
            Text(
                text = when (currentMode) {
                    ThemeMode.Dark -> "Dark — always a black background."
                    ThemeMode.Light -> "Light — always a white background."
                    ThemeMode.System -> "System — follows your phone's dark or light mode."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.58f),
            )
            Spacer(Modifier.height(10.dp))
            LiquidBottomTabs(
                selectedTabIndex = { modes.indexOf(AppSettings.themeMode).coerceAtLeast(0) },
                onTabSelected = { index ->
                    val picked = modes.getOrNull(index)
                    if (picked != null && picked != AppSettings.themeMode) {
                        haptics.select()
                        AppSettings.setThemeMode(context, picked)
                    }
                },
                backdrop = backdrop,
                tabsCount = modes.size,
                modifier = Modifier.fillMaxWidth(),
            ) {
                modes.forEach { mode ->
                    val selected = mode == AppSettings.themeMode
                    LiquidBottomTab(
                        onClick = {
                            if (mode != AppSettings.themeMode) {
                                haptics.select()
                                AppSettings.setThemeMode(context, mode)
                            }
                        },
                    ) {
                        val color = if (!AppSettings.liquidGlass && selected) TabAccent else Starlight
                        Text(
                            text = mode.label,
                            style = TextStyle(
                                color = color,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (AppSettings.isDark) {
                Spacer(Modifier.height(24.dp))
                var bgValue by remember { mutableFloatStateOf(AppSettings.darkBackground) }
                DarkBackgroundSlider(
                    backdrop = backdrop,
                    value = { bgValue },
                    onValueChange = { v ->
                        bgValue = v
                        AppSettings.setDarkBackground(context, v)
                    },
                )
            }

            Spacer(Modifier.height(24.dp))

            UpdatesSection(
                backdrop = backdrop,
                haptics = haptics,
                onOpenWhatsNew = onOpenWhatsNew,
            )

            Spacer(Modifier.height(24.dp))

            Text("Setup", style = MaterialTheme.typography.titleMedium, color = Starlight)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Choose your device, accent color, mode and options again.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.58f),
            )
            Spacer(Modifier.height(12.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    onOpenSetup()
                },
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Open setup",
                    style = MaterialTheme.typography.labelLarge,
                    color = Starlight,
                )
            }

            Spacer(Modifier.height(24.dp))

            Text("About", style = MaterialTheme.typography.titleMedium, color = Starlight)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "NearDrop V${BuildConfig.VERSION_NAME} for Android.\nLiquid glass components from AndroidLiquidGlass (Kyant0).",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
        }
        if (hasPendingColor) {
            LiquidButton(
                onClick = {
                    haptics.select()
                    AppSettings.applyTheme(context)
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 86.dp)
                    .fillMaxWidth(),
            ) {
                Text(
                    text = "Apply",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * Updates block. It keeps its own state so download progress only redraws
 * this section, not the whole Settings screen.
 */
@Composable
private fun UpdatesSection(
    backdrop: Backdrop,
    haptics: Haptics,
    onOpenWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }

    LaunchedEffect(Unit) {
        updateState = AppUpdater.checkForUpdates(BuildConfig.VERSION_NAME)
    }

    fun startUpdate(info: UpdateInfo) {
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
    Text("Updates", style = MaterialTheme.typography.titleMedium, color = Starlight)
    Spacer(Modifier.height(2.dp))
    Text(
        text = when (state) {
            UpdateState.Idle -> "Check GitHub for the latest version."
            UpdateState.Checking -> "Checking GitHub releases…"
            is UpdateState.UpToDate -> "You're up to date (V${state.version})."
            is UpdateState.Available ->
                "Update available: V${state.info.version}. You have V${BuildConfig.VERSION_NAME}."
            is UpdateState.Downloading -> if (state.progress >= 0f) {
                "Downloading the update… ${(state.progress * 100).roundToInt()}%"
            } else {
                "Downloading the update…"
            }
            is UpdateState.Ready ->
                state.message ?: "Update downloaded. Tap Install to open the installer."
            is UpdateState.Error -> state.message
        },
        style = MaterialTheme.typography.bodySmall,
        color = when (state) {
            is UpdateState.Error -> Danger
            is UpdateState.Available, is UpdateState.Downloading -> HaloGold
            else -> Starlight.copy(alpha = 0.58f)
        },
    )
    Spacer(Modifier.height(12.dp))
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

/**
 * Liquid glass progress bar for the update download. Shows the real progress
 * when the size is known, and a sliding segment while it is unknown.
 */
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
                    repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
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

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.3.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = Starlight.copy(alpha = 0.5f),
    )
}

/**
 * Third slider: continuous, dark mode only. 0 = AMOLED black, 1 = soft dark
 * grey. Changing it updates the app background right away.
 */
@Composable
fun DarkBackgroundSlider(
    backdrop: Backdrop,
    value: () -> Float,
    onValueChange: (Float) -> Unit,
) {
    val nearAmoled = value() < 0.5f
    Text("Background", style = MaterialTheme.typography.titleMedium, color = Starlight)
    Spacer(Modifier.height(2.dp))
    Text(
        text = "AMOLED black on the left, soft dark grey on the right. Dark mode only.",
        style = MaterialTheme.typography.bodySmall,
        color = Starlight.copy(alpha = 0.58f),
    )
    Spacer(Modifier.height(12.dp))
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "AMOLED",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (nearAmoled) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (nearAmoled) HaloGold else Starlight.copy(alpha = 0.45f),
        )
        Text(
            text = "Dark grey",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (!nearAmoled) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (!nearAmoled) HaloGold else Starlight.copy(alpha = 0.45f),
        )
    }
}
