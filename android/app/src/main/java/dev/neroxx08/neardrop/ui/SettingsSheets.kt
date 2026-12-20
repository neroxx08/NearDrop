package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.util.LiteMode
import dev.neroxx08.neardrop.util.rememberHaptics

/** Menus opened from the Settings categories. */
enum class SettingsPanel { Personalization, Performance, Motion, Permissions, Miscellaneous, About, Updates }

/** About sheet: version, link to the Updates screen, NearDrop Lite switch and beta feedback. */
@Composable
fun AboutSettingsSheet(
    onDismiss: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenUpdates: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var confirmLite by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var receiveBeta by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { receiveBeta = AppSettings.updateBeta }

    SettingsPanelSheet(
        title = "About",
        subtitle = "About & version · NearDrop V${BuildConfig.VERSION_NAME} for Android.",
        onDismiss = onDismiss,
    ) {
        val dismissSheet = LocalSheetDismiss.current
        // About and version merged in one card: logo, name, version, channel and update buttons.
        SheetCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 20.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedBrandMark(size = 64.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "NearDrop",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} · build ${BuildConfig.VERSION_CODE}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NdTag(
                        text = when {
                            Experiments.isBetaVersion() -> "Beta build"
                            receiveBeta -> "Beta channel"
                            else -> "Stable channel"
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    NdTag(text = "Android")
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            onOpenUpdates()
                        },
                        style = NdButtonStyle.Primary,
                        height = 52.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Open updates",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                    WhatsNewButton(onClick = {
                        haptics.click()
                        onOpenWhatsNew()
                    })
                }
            }
        }
        if (Experiments.isBetaVersion() || receiveBeta) {
            Spacer(Modifier.height(12.dp))
            SheetCard {
                SheetCardTitle("Beta feedback", "You are testing beta releases. Tell us what works and what breaks.")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp),
                ) {
                    NdButton(
                        onClick = {
                            haptics.click()
                            showFeedback = true
                        },
                        style = NdButtonStyle.Tonal,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Send beta feedback",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Your message opens as a GitHub issue with app version, channel and device info filled in. Nothing is sent without your confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SheetCard {
            SheetCardTitle("NearDrop Lite", "A lighter mode for low-end phones.")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 8.dp, bottom = 16.dp),
            ) {
                NdButton(
                    onClick = {
                        haptics.select()
                        confirmLite = true
                    },
                    style = NdButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Switch to NearDrop Lite",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NearDrop Lite is a mode of this app: every feature in a lighter Material interface, without the send animations. You can switch back from its Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SheetNote("Share files, photos and text in a tap, on Wi-Fi or with NFC.")
        Spacer(Modifier.height(12.dp))
        NdButton(
            onClick = {
                haptics.click()
                dismissSheet()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (confirmLite) {
        AlertDialog(
            onDismissRequest = { confirmLite = false },
            shape = MaterialTheme.shapes.extraLargeIncreased,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Switch to NearDrop Lite?",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "The whole app switches to the lighter Material interface without the send animations. Your phone name, trusted devices and settings stay on this phone. You can switch back from Lite Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                NdButton(
                    onClick = {
                        confirmLite = false
                        haptics.select()
                        LiteMode.apply(context, true)
                    },
                    height = 44.dp,
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                ) {
                    Text("Switch", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLite = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showFeedback) {
        FeedbackDialog(experiment = null, onDismiss = { showFeedback = false })
    }
}

@Composable
internal fun WhatsNewButton(onClick: () -> Unit) {
    NdButton(
        onClick = onClick,
        style = NdButtonStyle.Outlined,
        height = 54.dp,
    ) {
        Text(
            text = "What's new",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}
