package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.applyRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import java.util.Locale
import kotlin.math.abs

/**
 * Settings → Performance sheet: detected hardware, applied profile, profile
 * tiers and a picker for every refresh rate the screen reports.
 */
@Composable
fun PerformanceSettingsSheet(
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
    val customized = AppSettings.animStars != activeProfile.presetStars ||
        AppSettings.animSpeed != activeProfile.presetSpeed ||
        AppSettings.animSuction != activeProfile.presetSuction ||
        (savedRate > 0 && savedRate != activeProfile.presetRefreshHz)

    fun selectTier(tier: DeviceTier) {
        if (chosenTier == tier) return
        haptics.select()
        val next = profile.copy(tier = tier)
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

    SettingsPanelSheet(
        title = "Performance",
        subtitle = "NearDrop checks memory, graphics, processor and screen, then picks the best settings for this phone.",
        onDismiss = onDismiss,
    ) {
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
                        text = "Applied profile",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "What NearDrop uses right now on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                NdTag(
                    text = if (customized) "Customized" else activeProfile.tier.label,
                    containerColor = if (customized) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (customized) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            SheetInfoRow(
                "Send animation",
                "${AppSettings.sendStarCount} stars · ${AppSettings.sendFlightMillis} ms",
            )
            SheetInfoRow(
                "Refresh rate",
                if (savedRate > 0) "$savedRate Hz" else "Default",
            )
            if (customized) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Some settings were changed by hand. Pick a profile below to reset them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))

        // ---- Profiles ----
        SheetCard {
            SheetCardTitle(
                title = "Profiles",
                subtitle = "Pick how NearDrop balances effects and smoothness on this phone.",
            )
            Spacer(Modifier.height(10.dp))
            ButtonGroup(
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
            ) {
                DeviceTier.entries.forEach { tier ->
                    toggleableItem(
                        checked = chosenTier == tier,
                        label = tier.shortLabel,
                        onCheckedChange = { selectTier(tier) },
                        weight = 1f,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = activeProfile.tier.label,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tierDescription(activeProfile.tier),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Refresh rate picker ----
        SheetCard {
            SheetCardTitle(
                title = "Refresh rate",
                subtitle = "Pick from the rates this screen reports. High uses the highest; Balanced and Low-end use the lowest.",
            )
            Spacer(Modifier.height(10.dp))
            RefreshRateSelector(
                rates = rates,
                selectedRate = selectedRate,
                onSelect = { hz -> selectRate(hz) },
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(10.dp))
        SheetNote(
            "Changing Send animation sliders or refresh rate can make NearDrop lag. NearDrop asks before applying them.",
        )

        Spacer(Modifier.height(14.dp))
        NdButton(
            onClick = {
                haptics.click()
                onDismiss()
            },
            style = NdButtonStyle.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLargeEmphasized)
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
private fun RefreshRateSelector(
    rates: List<Int>,
    selectedRate: Int,
    onSelect: (Int) -> Unit,
) {
    val selectedIndex = rates.indexOf(selectedRate).takeIf { it >= 0 }
        ?: rates.indices.minByOrNull { abs(rates[it] - selectedRate) }
        ?: 0
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
    ) {
        rates.forEachIndexed { index, hz ->
            toggleableItem(
                checked = index == selectedIndex,
                label = if (rates.size <= 4) "$hz Hz" else "$hz",
                onCheckedChange = { onSelect(hz) },
                weight = 1f,
            )
        }
    }
}

private fun tierDescription(tier: DeviceTier): String = when (tier) {
    DeviceTier.HIGH -> "Rich Send animation and the highest refresh rate on capable screens."
    DeviceTier.BALANCED -> "Lighter Send animation and balanced effects."
    DeviceTier.LOW -> "Fewest effects, best for smoothness."
}

/** Confirmation dialog shown before a performance setting that can lag. */
@Composable
fun PerformanceWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = "Change performance settings?",
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = "Send animation and refresh rate can make NearDrop lag on this phone. Continue only if you want to tune performance.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            NdButton(
                onClick = onConfirm,
                style = NdButtonStyle.Primary,
                height = 44.dp,
            ) {
                Text("Continue", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}
