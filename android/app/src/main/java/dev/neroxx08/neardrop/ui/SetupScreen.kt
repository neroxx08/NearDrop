package dev.neroxx08.neardrop.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.ui.glass.BrandMark
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.DeviceTier
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.launch

/**
 * First-run setup: NearDrop detects the phone's hardware, applies a
 * performance profile and shows what it chose, without asking for any
 * setting. "Change Settings" opens Settings after a lag warning. On
 * low-end phones it also suggests NearDrop Lite.
 */
@Composable
fun SetupScreen(
    backdrop: Backdrop,
    store: DeviceStore,
    canClose: Boolean,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onChangeSettings: () -> Unit = {},
    onOpenLiteSwitch: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val profile = remember { DeviceProfiler.detect(context) }
    var showWarning by remember { mutableStateOf(false) }

    BackHandler(enabled = canClose) { onClose() }

    fun finishSetup() {
        AppSettings.setSetupDone(context, true)
        if (!canClose) AppSettings.markVersionSeen(context)
        haptics.select()
        onDone()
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
                        text = "NearDrop tuned itself for this phone.",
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
                Text("Detected device", style = MaterialTheme.typography.titleMedium, color = Starlight)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Checked from memory, graphics, processor and screen. No benchmark is run.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.58f),
                )
                Spacer(Modifier.height(10.dp))
                SetupInfoRow("Profile", profile.tier.label)
                SetupInfoRow("Memory", profile.ramLabel)
                SetupInfoRow("Processor", profile.coresLabel)
                SetupInfoRow("Graphics", profile.gpuLabel)
                SetupInfoRow("Screen", "Up to ${profile.refreshLabel}")
            }

            Spacer(Modifier.height(12.dp))

            GlassCard(
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 110),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text("Applied automatically", style = MaterialTheme.typography.titleMedium, color = Starlight)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (profile.tier) {
                        DeviceTier.HIGH -> "Effects are on: this phone can handle liquid glass and the full send animation."
                        DeviceTier.BALANCED -> "Effects are on with a lighter send animation to keep the app smooth."
                        DeviceTier.LOW -> "Effects are reduced so the app stays smooth on this phone."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.58f),
                )
                Spacer(Modifier.height(10.dp))
                SetupInfoRow("Liquid glass", if (AppSettings.liquidGlass) "On" else "Off")
                SetupInfoRow(
                    "Send animation",
                    "${AppSettings.sendStarCount} stars · ${AppSettings.sendFlightMillis} ms",
                )
                SetupInfoRow("120 Hz", if (AppSettings.highRefreshRate) "On" else "Off")
            }

            if (profile.tier == DeviceTier.LOW) {
                Spacer(Modifier.height(12.dp))
                GlassCard(
                    backdrop = backdrop,
                    modifier = Modifier.rememberEnter(delayMillis = 160),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Text(
                        "NearDrop Lite is made for this phone",
                        style = MaterialTheme.typography.titleMedium,
                        color = Starlight,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "This phone is low-end. NearDrop Lite is a mode of this app: every feature with no liquid glass and no animations, so it stays smooth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.62f),
                    )
                    Spacer(Modifier.height(12.dp))
                    LiquidButton(
                        onClick = {
                            haptics.click()
                            onOpenLiteSwitch()
                        },
                        backdrop = backdrop,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Switch to NearDrop Lite",
                            style = MaterialTheme.typography.labelLarge,
                            color = Starlight,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Optional. You can keep the standard NearDrop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.45f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            LiquidButton(
                onClick = { finishSetup() },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 220),
            ) {
                Text(
                    text = if (canClose) "Continue" else "Continue",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(10.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    showWarning = true
                },
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 260),
            ) {
                Text(
                    text = "Change Settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = Starlight,
                )
            }
            if (canClose) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        haptics.click()
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelLarge,
                        color = Starlight.copy(alpha = 0.7f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "You can change everything later in Settings. NearDrop warns you before any effect setting that could lag.",
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 300, slide = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            containerColor = Color(0xFF111722),
            title = {
                Text("Change settings?", color = Starlight, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "NearDrop already picked the best settings for this phone. Changing animation, glass or refresh rate settings can make NearDrop lag.",
                    color = Starlight.copy(alpha = 0.7f),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWarning = false
                        finishSetup()
                        scope.launch { onChangeSettings() }
                    },
                ) {
                    Text("Change Settings", color = TabAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) {
                    Text("Keep automatic", color = Starlight.copy(alpha = 0.7f))
                }
            },
        )
    }
}

@Composable
private fun SetupInfoRow(label: String, value: String) {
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
            modifier = Modifier.width(112.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = Starlight,
            modifier = Modifier.weight(1f),
        )
    }
}
