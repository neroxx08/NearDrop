package dev.neroxx08.neardrop.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.ThemeMode
import dev.neroxx08.neardrop.ui.glass.BrandMark
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassTextField
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.applyHighRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlin.math.roundToInt

/**
 * First-run setup: phone name, accent color, light/dark mode and the main
 * options. Shown once on first launch, and again from Settings on demand.
 */
@Composable
fun SetupScreen(
    backdrop: Backdrop,
    store: DeviceStore,
    canClose: Boolean,
    onClose: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var deviceName by remember { mutableStateOf(store.thisDeviceName) }
    val themes = AppTheme.entries
    val current = AppSettings.theme
    val themeIndex = themes.indexOf(current).coerceAtLeast(0)
    var sliderValue by remember { mutableFloatStateOf(themeIndex.toFloat()) }
    val modes = ThemeMode.entries
    val currentMode = AppSettings.themeMode
    val hapticsSupported = AppSettings.hapticsSupported

    fun close() {
        AppSettings.cancelThemePreview()
        onClose()
    }

    BackHandler(enabled = canClose) { close() }

    DisposableEffect(Unit) {
        onDispose { AppSettings.cancelThemePreview() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp, bottom = 24.dp),
        ) {
            Row(modifier = Modifier.rememberEnter(), verticalAlignment = Alignment.CenterVertically) {
                BrandMark(Modifier.size(56.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome to NearDrop",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                    )
                    Text(
                        text = "Set up your phone in a few taps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.58f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            GlassCard(
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 60),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text("Your device", style = MaterialTheme.typography.titleMedium, color = Starlight)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "The name your PC shows for this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.58f),
                )
                Spacer(Modifier.height(12.dp))
                GlassTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it.take(32) },
                    backdrop = backdrop,
                    label = "This phone",
                    placeholder = "My phone",
                )
            }

            Spacer(Modifier.height(12.dp))

            GlassCard(
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 110),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Accent color", style = MaterialTheme.typography.titleMedium, color = Starlight)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${current.label} — pick your color.",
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
                Spacer(Modifier.height(16.dp))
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
            }

            Spacer(Modifier.height(12.dp))

            GlassCard(
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 160),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column {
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
                }
                Spacer(Modifier.height(12.dp))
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
            }

            if (AppSettings.isDark) {
                Spacer(Modifier.height(12.dp))
                var bgValue by remember { mutableFloatStateOf(AppSettings.darkBackground) }
                GlassCard(
                    backdrop = backdrop,
                    modifier = Modifier.rememberEnter(delayMillis = 200),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    DarkBackgroundSlider(
                        backdrop = backdrop,
                        value = { bgValue },
                        onValueChange = { v ->
                            bgValue = v
                            AppSettings.setDarkBackground(context, v)
                        },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            GlassCard(
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 240),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text("Options", style = MaterialTheme.typography.titleMedium, color = Starlight)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "You can change these later in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.58f),
                )
                Spacer(Modifier.height(12.dp))
                SetupToggleRow(
                    title = "Liquid glass",
                    subtitle = "Blur, lens and reflections everywhere in the app.",
                    selected = AppSettings.liquidGlass,
                    onSelect = { enabled ->
                        if (enabled) haptics.select() else haptics.tick()
                        AppSettings.setLiquidGlass(context, enabled)
                    },
                    backdrop = backdrop,
                )
                Spacer(Modifier.height(12.dp))
                SetupToggleRow(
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
                Spacer(Modifier.height(12.dp))
                SetupToggleRow(
                    title = "Haptics",
                    subtitle = if (hapticsSupported) {
                        "Light ticks and soft vibrations for taps, sends and copies."
                    } else {
                        "Off on this phone: its classic vibrator cannot play soft haptics."
                    },
                    selected = hapticsSupported && AppSettings.haptics,
                    onSelect = { enabled ->
                        if (hapticsSupported) {
                            if (enabled) {
                                AppSettings.setHaptics(context, true)
                                haptics.select()
                            } else {
                                haptics.tick()
                                AppSettings.setHaptics(context, false)
                            }
                        }
                    },
                    backdrop = backdrop,
                    enabled = hapticsSupported,
                )
            }

            Spacer(Modifier.height(16.dp))

            LiquidButton(
                onClick = {
                    store.thisDeviceName = deviceName
                    AppSettings.applyTheme(context)
                    AppSettings.setSetupDone(context, true)
                    if (!canClose) AppSettings.markVersionSeen(context)
                    haptics.select()
                    onDone()
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 300),
            ) {
                Text(
                    text = if (canClose) "Save and close" else "Get started",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
            if (canClose) {
                Spacer(Modifier.height(10.dp))
                LiquidButton(
                    onClick = {
                        haptics.click()
                        close()
                    },
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(delayMillis = 340),
                ) {
                    Text(
                        text = "Close without saving",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "You can change all of this later in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 380, slide = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SetupToggleRow(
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
            selected = { enabled && selected },
            onSelect = { if (enabled) onSelect(it) },
            backdrop = backdrop,
            enabled = enabled,
        )
    }
}
