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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.DeviceProfile
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.applyHighRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Settings → Performance sheet: auto-detection, applied profile, profiles,
 * the Liquid glass slider and 120 Hz. Everything fits in one clean column.
 */
@Composable
fun PerformanceSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = remember { DeviceProfiler.detect(context) }
    var confirmLite by remember { mutableStateOf(false) }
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
    val customized = AppSettings.liquidGlass != activeProfile.presetGlass ||
        (AppSettings.liquidGlass && AppSettings.glassStrength != activeProfile.presetGlassStrength) ||
        AppSettings.animStars != activeProfile.presetStars ||
        AppSettings.animSpeed != activeProfile.presetSpeed ||
        AppSettings.animSuction != activeProfile.presetSuction ||
        AppSettings.highRefreshRate != activeProfile.presetHighRefresh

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
                SheetInfoRow("120 Hz", if (AppSettings.highRefreshRate) "On" else "Off")
                if (customized) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "You changed some settings by hand. Auto-configure brings back the recommended profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(10.dp))

            LiquidButton(
                onClick = {
                    haptics.select()
                    DeviceProfiler.applyPreset(context, profile)
                    glassValue = if (profile.presetGlass) profile.presetGlassStrength else 0f
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Auto-configure again", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }

            Spacer(Modifier.height(12.dp))

            // ---- Profiles ----
            SheetCard {
                SheetCardTitle(
                    title = "Profiles",
                    subtitle = "Pick how NearDrop balances effects and smoothness on this phone.",
                )
                DeviceTier.entries.forEachIndexed { index, tier ->
                    if (index > 0) SheetDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        LiquidToggle(
                            selected = { chosenTier == tier },
                            onSelect = {
                                if (chosenTier != tier) {
                                    haptics.select()
                                    glassValue = profile.copy(tier = tier).presetGlassStrength
                                    DeviceProfiler.applyTierPreset(context, profile, tier)
                                }
                            },
                            backdrop = backdrop,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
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

            SheetCard {
                SheetToggleRow(
                    title = "120 Hz",
                    subtitle = "Ask the screen for its highest refresh rate",
                    selected = AppSettings.highRefreshRate,
                    backdrop = backdrop,
                    onSelect = { enabled ->
                        if (enabled) haptics.select() else haptics.tick()
                        guardPerf {
                            AppSettings.setHighRefreshRate(context, enabled)
                            applyHighRefreshRate(context.findActivity(), enabled)
                        }
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            // ---- Lite mode ----
            if (profile.tier == DeviceTier.LOW) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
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
            } else {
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
                Spacer(Modifier.height(6.dp))
                SheetNote(
                    "NearDrop Lite is a mode of this app: every feature, no liquid glass or animations. You can switch back from its Settings.",
                )
            }

            Spacer(Modifier.height(10.dp))
            SheetNote(
                "Changing Liquid glass, Send animation sliders or 120 Hz can make NearDrop lag. NearDrop asks before applying them.",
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

private fun tierDescription(tier: DeviceTier): String = when (tier) {
    DeviceTier.HIGH -> "Liquid glass, rich Send animation, 120 Hz on capable screens."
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
