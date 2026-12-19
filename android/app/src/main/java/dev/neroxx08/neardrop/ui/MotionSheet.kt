package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.rememberHaptics
import dev.neroxx08.neardrop.util.vibratorCapabilities

/**
 * Settings → Motion sheet: haptics toggle, strength slider when the vibrator
 * supports amplitude control, and the capabilities read from the phone motor.
 */
@Composable
fun MotionSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val caps = remember { vibratorCapabilities(context) }
    var strengthValue by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        strengthValue = AppSettings.hapticStrength
    }

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Motion",
            subtitle = "Haptics that match this phone's vibrator.",
        )
        Spacer(Modifier.height(14.dp))

        SheetCard {
            SheetToggleRow(
                title = "Haptics",
                subtitle = when {
                    !caps.hasVibrator -> "No vibrator found on this phone"
                    !caps.preciseHaptics -> "Classic vibrator: switches and patterns only, no strength control"
                    else -> "Light ticks and soft vibrations for taps, sends and copies"
                },
                selected = AppSettings.hapticsSupported && AppSettings.haptics,
                enabled = AppSettings.hapticsSupported,
                backdrop = backdrop,
                onSelect = { enabled ->
                    if (!AppSettings.hapticsSupported) return@SheetToggleRow
                    if (enabled) {
                        AppSettings.setHaptics(context, true)
                        haptics.select()
                    } else {
                        haptics.tick()
                        AppSettings.setHaptics(context, false)
                    }
                },
            )
            if (caps.strengthAdjustable) {
                SheetDivider()
                SheetSliderBlock(
                    title = "Haptic strength",
                    valueText = {
                        when {
                            !AppSettings.haptics -> "Off"
                            strengthValue < 0.34f -> "Light"
                            strengthValue < 0.67f -> "Medium"
                            else -> "Strong"
                        }
                    },
                    subtitle = "Light on the left, strong on the right.",
                    value = { strengthValue },
                    onValueChange = { v ->
                        strengthValue = v
                        AppSettings.setHapticStrength(context, v)
                    },
                    startLabel = "Light",
                    endLabel = "Strong",
                    backdrop = backdrop,
                    enabled = AppSettings.hapticsActive,
                )
            }
        }

        if (!caps.strengthAdjustable) {
            Spacer(Modifier.height(10.dp))
            SheetCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = if (caps.hasVibrator) {
                            "Vibration strength is fixed"
                        } else {
                            "No vibration motor"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (caps.hasVibrator) {
                            "This phone has an on/off vibrator motor, so the strength slider is not shown. NearDrop plays simple switches and patterns instead."
                        } else {
                            "This phone has no vibrator, so haptics stay off."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        SheetCard {
            SheetCardTitle(
                title = "Vibrator capabilities",
                subtitle = "Read from this phone's vibrator hardware.",
            )
            Spacer(Modifier.height(4.dp))
            SheetInfoRow("Vibrator", if (caps.hasVibrator) "Present" else "Not found")
            SheetInfoRow(
                "Motor",
                if (caps.hasAmplitudeControl) "Amplitude control" else "On/off only",
            )
            SheetInfoRow(
                "Strength",
                if (caps.strengthAdjustable) "Adjustable" else "Fixed",
            )
            SheetInfoRow(
                "Precise haptics",
                if (caps.preciseHaptics) "Supported" else "Not supported",
            )
            SheetInfoRow(
                "Primitives",
                if (caps.primitives.isEmpty()) "Not available" else caps.primitives.joinToString(", "),
            )
            SheetInfoRow(
                "Effects",
                if (caps.effects.isEmpty()) "Not available" else caps.effects.joinToString(", "),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (AppSettings.hapticsActive) {
            Spacer(Modifier.height(12.dp))
            LiquidButton(
                onClick = {
                    haptics.success()
                },
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Test vibration",
                    style = MaterialTheme.typography.labelLarge,
                    color = Starlight,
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
}
