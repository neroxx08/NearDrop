package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.DeviceProfile
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale
import kotlin.math.roundToInt

private val PERF_TABS = listOf("Performance", "Appearance")

/**
 * Performance sheet with a liquid tab switch: Performance (detected hardware,
 * applied profile, auto-configure, Lite mode) and Appearance (profiles and the
 * Liquid glass slider). Only the active tab is composed.
 */
@Composable
fun PerformanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    var tab by remember { mutableIntStateOf(0) }
    var confirmLite by remember { mutableStateOf(false) }
    val chosenTier = DeviceTier.entries.firstOrNull {
        it.name.lowercase(Locale.US) == AppSettings.profileTier
    } ?: profile.tier
    val activeProfile = remember(profile, chosenTier) { profile.copy(tier = chosenTier) }
    val customized = AppSettings.liquidGlass != activeProfile.presetGlass ||
        (AppSettings.liquidGlass && AppSettings.glassStrength != activeProfile.presetGlassStrength) ||
        AppSettings.animStars != activeProfile.presetStars ||
        AppSettings.animSpeed != activeProfile.presetSpeed ||
        AppSettings.animSuction != activeProfile.presetSuction ||
        AppSettings.highRefreshRate != activeProfile.presetHighRefresh

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Performance",
            subtitle = "NearDrop checks memory, graphics, processor and screen, then picks the best settings for this phone.",
        )
        Spacer(Modifier.height(12.dp))

        LiquidBottomTabs(
            selectedTabIndex = { tab },
            onTabSelected = { index ->
                val next = index.coerceIn(0, PERF_TABS.lastIndex)
                if (next != tab) {
                    haptics.select()
                    tab = next
                }
            },
            backdrop = backdrop,
            tabsCount = PERF_TABS.size,
            modifier = Modifier.fillMaxWidth(),
        ) {
            PERF_TABS.forEachIndexed { index, label ->
                LiquidBottomTab(
                    onClick = {
                        if (index != tab) {
                            haptics.select()
                            tab = index
                        }
                    },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Starlight,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Crossfade(
            targetState = tab,
            animationSpec = tween(durationMillis = 200),
            label = "performance-tabs",
        ) { page ->
            if (page == 0) {
                PerformancePage(
                    backdrop = backdrop,
                    profile = profile,
                    activeProfile = activeProfile,
                    customized = customized,
                    haptics = haptics,
                    onAutoConfigure = {
                        haptics.select()
                        DeviceProfiler.applyPreset(context, profile)
                    },
                    onSwitchLite = {
                        haptics.select()
                        confirmLite = true
                    },
                )
            } else {
                AppearancePage(
                    backdrop = backdrop,
                    profile = profile,
                    activeTier = chosenTier,
                    haptics = haptics,
                    onSelectTier = { tier ->
                        if (tier != chosenTier) {
                            haptics.select()
                            DeviceProfiler.applyTierPreset(context, profile, tier)
                        }
                    },
                )
            }
        }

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
private fun PerformancePage(
    backdrop: Backdrop,
    profile: DeviceProfile,
    activeProfile: DeviceProfile,
    customized: Boolean,
    haptics: Haptics,
    onAutoConfigure: () -> Unit,
    onSwitchLite: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        PerfCard {
            Text("Detected device", style = MaterialTheme.typography.titleSmall, color = Starlight)
            Spacer(Modifier.height(6.dp))
            PerfRow("Profile", profile.tier.label)
            PerfRow("Memory", profile.ramLabel + if (profile.lowRamDevice) " · low-RAM phone" else "")
            PerfRow("Processor", profile.coresLabel)
            PerfRow("Graphics", profile.gpuLabel)
            PerfRow("Screen", "Up to ${profile.refreshLabel}")
        }

        Spacer(Modifier.height(10.dp))

        PerfCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Applied profile",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (customized) "Customized" else activeProfile.tier.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (customized) Starlight.copy(alpha = 0.6f) else TabAccent,
                )
            }
            Spacer(Modifier.height(6.dp))
            PerfRow("Liquid glass", if (AppSettings.liquidGlass) "On · ${(AppSettings.glassStrength * 100).roundToInt()}%" else "Off")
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
                    text = "Same app, same features, with no liquid glass and no animations. It stays smooth on low-end hardware.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(10.dp))
                LiquidButton(
                    onClick = onSwitchLite,
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Switch to NearDrop Lite", style = MaterialTheme.typography.labelLarge, color = Starlight)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        LiquidButton(
            onClick = onAutoConfigure,
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Auto-configure again", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }

        if (profile.tier != DeviceTier.LOW) {
            Spacer(Modifier.height(8.dp))
            LiquidButton(
                onClick = onSwitchLite,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Switch to NearDrop Lite", style = MaterialTheme.typography.labelLarge, color = Starlight)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "NearDrop Lite is a mode of this app: every feature, no liquid glass or animations. You can switch back from its Settings.",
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
    }
}

@Composable
private fun AppearancePage(
    backdrop: Backdrop,
    profile: DeviceProfile,
    activeTier: DeviceTier,
    haptics: Haptics,
    onSelectTier: (DeviceTier) -> Unit,
) {
    val context = LocalContext.current
    // Local slider state: only the slider, its value text and its labels read it,
    // so dragging never recomposes the whole sheet.
    var glassValue by remember {
        mutableFloatStateOf(if (AppSettings.liquidGlass) AppSettings.glassStrength.coerceIn(0f, 1f) else 0f)
    }
    val latestGlass by rememberUpdatedState(glassValue)
    // Persist 150 ms after the drag stops instead of on every frame.
    LaunchedEffect(Unit) {
        snapshotFlow { glassValue }.collectLatest { value ->
            delay(150)
            AppSettings.setGlassStrength(context, value)
        }
    }
    DisposableEffect(Unit) {
        onDispose { AppSettings.setGlassStrength(context, latestGlass) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        PerfCard {
            Text("Profiles", style = MaterialTheme.typography.titleSmall, color = Starlight)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Pick how NearDrop balances effects and smoothness on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(4.dp))
            DeviceTier.entries.forEachIndexed { index, tier ->
                if (index > 0) PerfDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = Starlight,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tierDescription(tier),
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.55f),
                        )
                    }
                    Spacer(Modifier.height(0.dp))
                    LiquidToggle(
                        selected = { activeTier == tier },
                        onSelect = {
                            if (activeTier != tier) {
                                glassValue = if (tier == DeviceTier.LOW) 0f else profile.copy(tier = tier).presetGlassStrength
                                onSelectTier(tier)
                            }
                        },
                        backdrop = backdrop,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PerfCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Liquid glass",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                    modifier = Modifier.weight(1f),
                )
                GlassStrengthValue(value = { glassValue })
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Slide from Off to Strong. Controls the blur and lens depth of the glass across the app.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(10.dp))
            LiquidSlider(
                value = { glassValue },
                onValueChange = { raw ->
                    // A small zone at the left end turns Liquid glass fully Off,
                    // so Off is easy to reach with a tap or a short drag.
                    val next = if (raw < 0.05f) 0f else raw.coerceIn(0f, 1f)
                    glassValue = next
                    // In-memory preview only: instant frames, no disk writes while dragging.
                    AppSettings.previewGlassStrength(next)
                },
                valueRange = 0f..1f,
                visibilityThreshold = 0.01f,
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassStrengthEdgeLabel(label = "Off", value = { glassValue }, start = true)
                GlassStrengthEdgeLabel(label = "Strong", value = { glassValue }, start = false)
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Off removes the liquid glass everywhere, like Lite mode but with animations. Strong gives the deepest blur and lens.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.45f),
        )
    }
}

/** Reads the slider value in its own scope so drags never recompose the page. */
@Composable
private fun GlassStrengthValue(value: () -> Float) {
    val v = value().coerceIn(0f, 1f)
    Text(
        text = if (v <= 0.001f) "Off" else "${(v * 100).roundToInt()}%",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (v <= 0.001f) Starlight.copy(alpha = 0.55f) else HaloGold,
    )
}

@Composable
private fun GlassStrengthEdgeLabel(label: String, value: () -> Float, start: Boolean) {
    val v = value().coerceIn(0f, 1f)
    val active = if (start) v <= 0.001f else v >= 0.5f
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (active) HaloGold else Starlight.copy(alpha = 0.45f),
    )
}

private fun tierDescription(tier: DeviceTier): String = when (tier) {
    DeviceTier.HIGH -> "Liquid glass, rich Send animation, 120 Hz on capable screens."
    DeviceTier.BALANCED -> "Liquid glass, lighter Send animation, slower effects."
    DeviceTier.LOW -> "No liquid glass, fewer effects, best for smoothness."
}

@Composable
private fun PerfCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Starlight.copy(alpha = 0.06f))
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun PerfDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Starlight.copy(alpha = 0.08f)),
    )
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

/** Confirmation dialog shown before a performance setting that can lag. */
@Composable
fun PerformanceWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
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
