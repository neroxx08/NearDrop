package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.applyRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlin.math.roundToInt

/**
 * Settings → Performance page: just the high refresh rate switch (with a
 * warning before enabling), plus the Device capabilities entry. NearDrop
 * picks the best profile by itself at first start.
 */
@Composable
fun PerformanceSettingsPage(
    onBack: () -> Unit,
    onOpenDeviceCapabilities: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    val highRate = remember(profile) {
        profile.refreshRates.lastOrNull()?.takeIf { it > 60 }
            ?: profile.maxRefreshRate.roundToInt().takeIf { it > 60 }
    }
    var savedRate by remember { mutableIntStateOf(AppSettings.refreshRateHz) }
    val highOn = savedRate > 60
    var showWarning by remember { mutableStateOf(false) }

    fun applyRate(hz: Int) {
        savedRate = hz
        AppSettings.setRefreshRate(context, hz)
        applyRefreshRate(context.findActivity(), hz)
    }

    SettingsPage(
        title = "Performance",
        subtitle = "NearDrop already picked the best settings for this phone.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetToggleRow(
                title = "Use high refresh rate",
                subtitle = if (highRate == null) {
                    "This screen does not support a higher refresh rate."
                } else {
                    "May use more battery than usual."
                },
                selected = highOn,
                enabled = highRate != null,
                onSelect = { enabled ->
                    if (highRate == null) return@SheetToggleRow
                    if (enabled) {
                        haptics.tick()
                        showWarning = true
                    } else {
                        haptics.tick()
                        applyRate(0)
                    }
                },
            )
        }

        Spacer(Modifier.height(10.dp))

        SettingsNavCard(
            title = "Device capabilities",
            subtitle = "Check what this phone supports",
            icon = Icons.Rounded.FactCheck,
            onClick = {
                haptics.click()
                onOpenDeviceCapabilities()
            },
        )
        Spacer(Modifier.height(10.dp))
    }

    if (showWarning && highRate != null) {
        PerformanceWarningDialog(
            onConfirm = {
                showWarning = false
                haptics.select()
                applyRate(highRate)
            },
            onDismiss = { showWarning = false },
            title = "Use high refresh rate?",
            text = "High refresh rate may use more battery than usual and can make NearDrop lag on some phones. Continue?",
        )
    }
}

/** Confirmation dialog shown before a performance setting that can use more battery or lag. */
@Composable
fun PerformanceWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String = "Change performance settings?",
    text: String = "Send animation and refresh rate can make NearDrop lag on this phone. Continue only if you want to tune performance.",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = text,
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
