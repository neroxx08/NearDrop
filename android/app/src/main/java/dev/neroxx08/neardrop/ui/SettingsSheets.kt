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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import dev.neroxx08.neardrop.data.ThemeMode
import dev.neroxx08.neardrop.ui.glass.GlassCardTint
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

/** Menus opened from the Settings grid tiles. */
enum class SettingsPanel { Appearance, Animation, Experience, Updates, About, Permissions }

/** Appearance sheet: accent color, light/dark mode, background and liquid glass. */
@Composable
fun AppearanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onOpenGlassSettings: () -> Unit,
    onPreview: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var speedValue by remember { mutableFloatStateOf(AppSettings.animSpeed) }
    var starsValue by remember { mutableFloatStateOf(AppSettings.animStars) }
    var suctionValue by remember { mutableFloatStateOf(AppSettings.animSuction) }
    var hapticStrength by remember { mutableFloatStateOf(AppSettings.hapticStrength) }
    val themes = AppTheme.entries
    val current = AppSettings.theme
    val themeIndex = themes.indexOf(current).coerceAtLeast(0)
    var sliderValue by remember { mutableFloatStateOf(themeIndex.toFloat()) }
    val modes = ThemeMode.entries
    val currentMode = AppSettings.themeMode
    val hasPendingColor = AppSettings.theme != AppSettings.appliedTheme
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("Personalization", "Accent color, mode, background, liquid glass and send animation.")
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Accent color", style = MaterialTheme.typography.titleMedium, color = Starlight)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${current.label} — tap Apply color to keep it.",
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
        if (hasPendingColor) {
            Spacer(Modifier.height(12.dp))
            LiquidButton(
                onClick = {
                    haptics.select()
                    AppSettings.applyTheme(context)
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Apply color",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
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
            Spacer(Modifier.height(22.dp))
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

        Spacer(Modifier.height(22.dp))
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

        Spacer(Modifier.height(26.dp))
        Text("Send animation", style = MaterialTheme.typography.titleMedium, color = Starlight)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Tune the top light, the stars and the pull when you send.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.58f),
        )
        Spacer(Modifier.height(16.dp))
        SheetAnimationSlider(
            title = "Speed",
            valueText = when {
                speedValue < 0.34f -> "Slow"
                speedValue < 0.67f -> "Normal"
                else -> "Fast"
            },
            subtitle = "How fast the photo is pulled into the light.",
            value = { speedValue },
            onValueChange = { v ->
                speedValue = v
                AppSettings.setAnimSpeed(context, v)
            },
            startLabel = "Slow",
            endLabel = "Fast",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(18.dp))
        SheetAnimationSlider(
            title = "Stars",
            valueText = "${AppSettings.sendStarCount}",
            subtitle = "How many stars are pulled up across the whole width.",
            value = { starsValue },
            onValueChange = { v ->
                starsValue = v
                AppSettings.setAnimStars(context, v)
            },
            startLabel = "Few",
            endLabel = "Many",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(18.dp))
        SheetAnimationSlider(
            title = "Suction force",
            valueText = when {
                suctionValue < 0.34f -> "Gentle"
                suctionValue < 0.67f -> "Normal"
                else -> "Strong"
            },
            subtitle = "How hard the light pulls the stars and the photo.",
            value = { suctionValue },
            onValueChange = { v ->
                suctionValue = v
                AppSettings.setAnimSuction(context, v)
            },
            startLabel = "Gentle",
            endLabel = "Strong",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(18.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                onPreview()
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Preview",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Opens a sample photo. Swipe up to try the animation with these settings.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
        )

        Spacer(Modifier.height(24.dp))
        Text("Haptics", style = MaterialTheme.typography.titleMedium, color = Starlight)
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (AppSettings.hapticsSupported) {
                "Strength of the vibration feedback. Light on the left, strong on the right."
            } else {
                "Not available on this phone: its classic vibrator cannot play soft haptics."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.58f),
        )
        Spacer(Modifier.height(12.dp))
        LiquidSlider(
            value = { hapticStrength },
            onValueChange = { v ->
                if (!AppSettings.hapticsSupported) return@LiquidSlider
                hapticStrength = v
                AppSettings.setHapticStrength(context, v)
            },
            valueRange = 0f..1f,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Light",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Starlight.copy(alpha = 0.45f),
            )
            Text(
                text = "Strong",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Starlight.copy(alpha = 0.45f),
            )
        }

        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
    }
}

/** Send animation sheet: speed, star count, suction force and the Preview button. */
@Composable
fun AnimationSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var speedValue by remember { mutableFloatStateOf(AppSettings.animSpeed) }
    var starsValue by remember { mutableFloatStateOf(AppSettings.animStars) }
    var suctionValue by remember { mutableFloatStateOf(AppSettings.animSuction) }
    val speedLabel = when {
        speedValue < 0.34f -> "Slow"
        speedValue < 0.67f -> "Normal"
        else -> "Fast"
    }
    val suctionLabel = when {
        suctionValue < 0.34f -> "Gentle"
        suctionValue < 0.67f -> "Normal"
        else -> "Strong"
    }
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("Send animation", "Tune the top light, the stars and the pull when you swipe up to send.")
        Spacer(Modifier.height(18.dp))
        SheetAnimationSlider(
            title = "Speed",
            valueText = speedLabel,
            subtitle = "How fast the photo is pulled into the light.",
            value = { speedValue },
            onValueChange = { v ->
                speedValue = v
                AppSettings.setAnimSpeed(context, v)
            },
            startLabel = "Slow",
            endLabel = "Fast",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(20.dp))
        SheetAnimationSlider(
            title = "Stars",
            valueText = "${AppSettings.sendStarCount}",
            subtitle = "How many stars are pulled up across the whole width.",
            value = { starsValue },
            onValueChange = { v ->
                starsValue = v
                AppSettings.setAnimStars(context, v)
            },
            startLabel = "Few",
            endLabel = "Many",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(20.dp))
        SheetAnimationSlider(
            title = "Suction force",
            valueText = suctionLabel,
            subtitle = "How hard the light pulls the stars and the photo.",
            value = { suctionValue },
            onValueChange = { v ->
                suctionValue = v
                AppSettings.setAnimSuction(context, v)
            },
            startLabel = "Gentle",
            endLabel = "Strong",
            backdrop = backdrop,
        )
        Spacer(Modifier.height(20.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                onPreview()
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Preview",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Opens a sample photo. Swipe up to try the animation with these settings.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
        )
        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
    }
}

/** Experience sheet: 120 Hz and haptics. */
@Composable
fun ExperienceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val hapticsSupported = AppSettings.hapticsSupported
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("Experience", "Refresh rate and touch feedback.")
        Spacer(Modifier.height(18.dp))
        SheetToggleRow(
            title = "120 Hz",
            subtitle = "Ask the screen for its highest refresh rate.",
            selected = AppSettings.highRefreshRate,
            onSelect = { enabled ->
                if (enabled) haptics.select() else haptics.tick()
                AppSettings.setHighRefreshRate(context, enabled)
                applyHighRefreshRate(context.findActivity(), enabled)
            },
            backdrop = backdrop,
        )
        Spacer(Modifier.height(20.dp))
        SheetToggleRow(
            title = "Haptics",
            subtitle = if (hapticsSupported) {
                "Light ticks and soft vibrations for taps, sends and copies."
            } else {
                "Off on this phone: its classic vibrator cannot play soft haptics."
            },
            selected = hapticsSupported && AppSettings.haptics,
            onSelect = { enabled ->
                if (!hapticsSupported) return@SheetToggleRow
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
        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
    }
}

/** Updates sheet: checks GitHub, downloads and installs updates, opens What's new. */
@Composable
fun UpdatesSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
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
    val stateText = when (state) {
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
        SheetTitle("Updates")
        Spacer(Modifier.height(5.dp))
        Crossfade(
            targetState = stateText,
            animationSpec = tween(durationMillis = 220),
            label = "update-state-text",
        ) { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = animatedStateColor,
            )
        }
        Spacer(Modifier.height(14.dp))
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
        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
    }
}

/** About sheet: version, credits and the setup shortcut. */
@Composable
fun AboutSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val haptics = rememberHaptics()
    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        SheetTitle("About", "NearDrop V${BuildConfig.VERSION_NAME} for Android.")
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Share files, photos and text from any app with a swipe.\nLiquid glass components from AndroidLiquidGlass (Kyant0).",
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight.copy(alpha = 0.62f),
        )
        Spacer(Modifier.height(18.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                onDismiss()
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
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Choose your device, accent color, mode and options again.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
        )
        SheetDoneButton(backdrop = backdrop, haptics = haptics, onDismiss = dismissSheet)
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
private fun SheetToggleRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: (Boolean) -> Unit,
    backdrop: Backdrop,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) Starlight else Starlight.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = if (enabled) 0.58f else 0.35f),
            )
        }
        Spacer(Modifier.size(12.dp))
        LiquidToggle(
            selected = { selected },
            onSelect = onSelect,
            backdrop = backdrop,
            enabled = enabled,
        )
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
