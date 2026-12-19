package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.applyRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Settings → Performance sheet: auto-detection, applied profile, profiles as
 * liquid tabs, the Liquid glass slider and a picker for every refresh rate
 * the screen reports.
 */
@Composable
fun PerformanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    val rates = remember(profile) { profile.refreshRates.ifEmpty { listOf(60) } }
    var perfWarned by remember { mutableStateOf(false) }
    var pendingPerf by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun guardPerf(apply: () -> Unit) {
        if (perfWarned) {
            apply()
        } else {
            pendingPerf = {
                perfWarned = true
                apply()
            }
        }
    }
    val chosenTier = DeviceTier.entries.firstOrNull {
        it.name.lowercase(Locale.US) == AppSettings.profileTier
    } ?: profile.tier
    val activeProfile = remember(profile, chosenTier) { profile.copy(tier = chosenTier) }
    val savedRate = AppSettings.refreshRateHz
    val selectedRate = savedRate.takeIf { it in rates } ?: activeProfile.presetRefreshHz
    val customized = AppSettings.liquidGlass != activeProfile.presetGlass ||
        (AppSettings.liquidGlass && AppSettings.glassStrength != activeProfile.presetGlassStrength) ||
        AppSettings.animStars != activeProfile.presetStars ||
        AppSettings.animSpeed != activeProfile.presetSpeed ||
        AppSettings.animSuction != activeProfile.presetSuction ||
        (savedRate > 0 && savedRate != activeProfile.presetRefreshHz)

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

    fun selectTier(tier: DeviceTier) {
        if (chosenTier == tier) return
        haptics.select()
        val next = profile.copy(tier = tier)
        glassValue = next.presetGlassStrength
        DeviceProfiler.applyTierPreset(context, profile, tier)
        applyRefreshRate(context.findActivity(), next.presetRefreshHz)
    }

    fun selectRate(hz: Int) {
        if (hz == savedRate) return
        haptics.select()
        guardPerf {
            AppSettings.setRefreshRate(context, hz)
            applyRefreshRate(context.findActivity(), hz)
        }
    }

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Performance",
            subtitle = "NearDrop checks memory, graphics, processor and screen, then picks the best settings for this phone.",
        )
        Spacer(Modifier.height(14.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            // ---- Auto-detection ----
            SheetCard {
                SheetCardTitle(
                    title = "Detected device",
                    subtitle = "Checked from memory, graphics, processor and screen. No benchmark is run.",
                )
                Spacer(Modifier.height(4.dp))
                SheetInfoRow("Profile", profile.tier.label)
                SheetInfoRow("Memory", profile.ramLabel + if (profile.lowRamDevice) " · low-RAM phone" else "")
                SheetInfoRow("Processor", profile.coresLabel)
                SheetInfoRow("Graphics", profile.gpuLabel)
                SheetInfoRow("Screen", "Up to ${profile.refreshLabel}")
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(10.dp))

            SheetCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Applied profile",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Starlight,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "What NearDrop uses right now on this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Starlight.copy(alpha = 0.55f),
                        )
                    }
                    Spacer(Modifier.height(0.dp))
                    Text(
                        text = if (customized) "Customized" else activeProfile.tier.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (customized) Starlight.copy(alpha = 0.6f) else TabAccent,
                    )
                }
                Spacer(Modifier.height(4.dp))
                SheetInfoRow(
                    "Liquid glass",
                    if (AppSettings.liquidGlass) "On · ${(AppSettings.glassStrength * 100).roundToInt()}%" else "Off",
                )
                SheetInfoRow("Send animation", "${AppSettings.sendStarCount} stars · ${AppSettings.sendFlightMillis} ms")
                SheetInfoRow(
                    "Refresh rate",
                    if (savedRate > 0) "$savedRate Hz" else "Default",
                )
                if (customized) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Some settings were changed by hand. Pick a profile below to reset them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(12.dp))

            // ---- Profiles as liquid tabs ----
            SheetCard {
                SheetCardTitle(
                    title = "Profiles",
                    subtitle = "Pick how NearDrop balances effects and smoothness on this phone.",
                )
                Spacer(Modifier.height(10.dp))
                LiquidBottomTabs(
                    selectedTabIndex = { chosenTier.ordinal },
                    onTabSelected = { index ->
                        DeviceTier.entries.getOrNull(index)?.let { selectTier(it) }
                    },
                    backdrop = backdrop,
                    tabsCount = DeviceTier.entries.size,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    DeviceTier.entries.forEach { tier ->
                        LiquidBottomTab(onClick = { selectTier(tier) }) {
                            Text(
                                text = tier.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Starlight,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Text(
                        text = activeProfile.tier.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tierDescription(activeProfile.tier),
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---- Liquid glass slider ----
            SheetCard {
                SheetSliderBlock(
                    title = "Liquid glass",
                    valueText = {
                        val v = glassValue.coerceIn(0f, 1f)
                        if (v <= 0.001f) "Off" else "${(v * 100).roundToInt()}%"
                    },
                    subtitle = "Slide from Off to Strong. Controls the blur and lens depth of the glass across the app.",
                    value = { glassValue },
                    onValueChange = { raw ->
                        // A small zone at the left end turns Liquid glass fully Off,
                        // so Off is easy to reach with a tap or a short drag.
                        val next = if (raw < 0.05f) 0f else raw.coerceIn(0f, 1f)
                        glassValue = next
                        // In-memory preview only: instant frames, no disk writes while dragging.
                        AppSettings.previewGlassStrength(next)
                    },
                    startLabel = "Off",
                    endLabel = "Strong",
                    backdrop = backdrop,
                )
                SheetDivider()
                SheetNote(
                    text = "Off removes the liquid glass everywhere, like Lite mode but with animations. Strong gives the deepest blur and lens.",
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            // ---- Refresh rate picker ----
            SheetCard {
                SheetCardTitle(
                    title = "Refresh rate",
                    subtitle = "Pick from the rates this screen reports. High uses the highest; Balanced and Low-end use the lowest.",
                )
                Spacer(Modifier.height(10.dp))
                RefreshRateTabs(
                    rates = rates,
                    selectedRate = selectedRate,
                    backdrop = backdrop,
                    onSelect = { hz -> selectRate(hz) },
                )
                Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(10.dp))
            SheetNote(
                "Changing Liquid glass, Send animation sliders or refresh rate can make NearDrop lag. NearDrop asks before applying them.",
            )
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

    pendingPerf?.let { action ->
        PerformanceWarningDialog(
            onConfirm = {
                val run = pendingPerf
                pendingPerf = null
                run?.invoke()
            },
            onDismiss = { pendingPerf = null },
        )
    }
}

@Composable
private fun RefreshRateTabs(
    rates: List<Int>,
    selectedRate: Int,
    backdrop: Backdrop,
    onSelect: (Int) -> Unit,
) {
    val selectedIndex = rates.indexOf(selectedRate).takeIf { it >= 0 }
        ?: rates.indices.minByOrNull { abs(rates[it] - selectedRate) }
        ?: 0
    LiquidBottomTabs(
        selectedTabIndex = { selectedIndex },
        onTabSelected = { index -> rates.getOrNull(index)?.let(onSelect) },
        backdrop = backdrop,
        tabsCount = rates.size,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        rates.forEach { hz ->
            LiquidBottomTab(onClick = { onSelect(hz) }) {
                Text(
                    text = if (rates.size <= 4) "$hz Hz" else "$hz",
                    style = MaterialTheme.typography.labelMedium,
                    color = Starlight,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun tierDescription(tier: DeviceTier): String = when (tier) {
    DeviceTier.HIGH -> "Liquid glass, rich Send animation, high refresh rate on capable screens."
    DeviceTier.BALANCED -> "Liquid glass, lighter Send animation, slower effects."
    DeviceTier.LOW -> "No liquid glass, fewer effects, best for smoothness."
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
                "Liquid glass, Send animation and refresh rate can make NearDrop lag on this phone. Continue only if you want to tune performance.",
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
