package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.rememberHaptics

/** Performance sheet: detected hardware, applied profile, tune again or switch to Lite mode. */
@Composable
fun PerformanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    var confirmLite by remember { mutableStateOf(false) }
    val customized = AppSettings.liquidGlass != profile.presetGlass ||
        AppSettings.animStars != profile.presetStars ||
        AppSettings.animSpeed != profile.presetSpeed ||
        AppSettings.animSuction != profile.presetSuction ||
        AppSettings.highRefreshRate != profile.presetHighRefresh

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Performance",
            subtitle = "NearDrop checks memory, graphics, processor and screen at first start, then picks the best settings for this phone.",
        )
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Starlight.copy(alpha = 0.06f))
                .padding(14.dp),
        ) {
            Text("Detected device", style = MaterialTheme.typography.titleSmall, color = Starlight)
            Spacer(Modifier.height(6.dp))
            PerfRow("Profile", profile.tier.label)
            PerfRow("Memory", profile.ramLabel + if (profile.lowRamDevice) " · low-RAM phone" else "")
            PerfRow("Processor", profile.coresLabel)
            PerfRow("Graphics", profile.gpuLabel)
            PerfRow("Screen", "Up to ${profile.refreshLabel}")
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Starlight.copy(alpha = 0.06f))
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Applied profile",
                    style = MaterialTheme.typography.titleSmall,
                    color = Starlight,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (customized) "Customized" else "Automatic",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (customized) Starlight.copy(alpha = 0.6f) else TabAccent,
                )
            }
            Spacer(Modifier.height(6.dp))
            PerfRow("Liquid glass", if (AppSettings.liquidGlass) "On" else "Off")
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
                    onClick = {
                        haptics.select()
                        confirmLite = true
                    },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Switch to NearDrop Lite", style = MaterialTheme.typography.labelLarge, color = Starlight)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        LiquidButton(
            onClick = {
                haptics.select()
                DeviceProfiler.applyPreset(context, profile)
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Auto-configure again", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }

        if (profile.tier != DeviceTier.LOW) {
            Spacer(Modifier.height(8.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    confirmLite = true
                },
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
