package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import dev.neroxx08.neardrop.util.rememberHaptics

private val PERSONALIZATION_TABS = listOf("Animations", "Appearance")

/**
 * Settings → Personalization sheet: Animations (Speed, Stars, Suction force,
 * Preview) and Appearance (Accent color), switched with an official Material 3
 * Expressive ButtonGroup.
 */
@Composable
fun PersonalizationSettingsSheet(
    onDismiss: () -> Unit,
    onPreviewAnimation: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(0) }
    var speedValue by remember { mutableFloatStateOf(0f) }
    var starsValue by remember { mutableFloatStateOf(0f) }
    var suctionValue by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        speedValue = AppSettings.animSpeed
        starsValue = AppSettings.animStars
        suctionValue = AppSettings.animSuction
    }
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

    SettingsPanelSheet(
        title = "Personalization",
        subtitle = "Tune the send animation and the look of the app.",
        onDismiss = onDismiss,
    ) {
        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            PERSONALIZATION_TABS.forEachIndexed { index, label ->
                toggleableItem(
                    checked = tab == index,
                    label = label,
                    onCheckedChange = {
                        if (tab != index) {
                            haptics.select()
                            tab = index
                        }
                    },
                    weight = 1f,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Crossfade(
            targetState = tab,
            animationSpec = tween(durationMillis = 220),
            label = "personalization-tabs",
        ) { page ->
            if (page == 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SheetCard {
                        SheetSliderBlock(
                            title = "Speed",
                            valueText = {
                                when {
                                    speedValue < 0.34f -> "Slow"
                                    speedValue < 0.67f -> "Normal"
                                    else -> "Fast"
                                }
                            },
                            subtitle = "How fast the photo is pulled into the light.",
                            value = { speedValue },
                            onValueChange = { v ->
                                guardPerf {
                                    speedValue = v
                                    AppSettings.setAnimSpeed(context, v)
                                }
                            },
                            startLabel = "Slow",
                            endLabel = "Fast",
                        )
                        SheetDivider()
                        SheetSliderBlock(
                            title = "Stars",
                            valueText = { "${AppSettings.sendStarCount}" },
                            subtitle = "How many stars are pulled up across the whole width.",
                            value = { starsValue },
                            onValueChange = { v ->
                                guardPerf {
                                    starsValue = v
                                    AppSettings.setAnimStars(context, v)
                                }
                            },
                            startLabel = "Few",
                            endLabel = "Many",
                        )
                        SheetDivider()
                        SheetSliderBlock(
                            title = "Suction force",
                            valueText = {
                                when {
                                    suctionValue < 0.34f -> "Gentle"
                                    suctionValue < 0.67f -> "Normal"
                                    else -> "Strong"
                                }
                            },
                            subtitle = "How hard the light pulls the stars and the photo.",
                            value = { suctionValue },
                            onValueChange = { v ->
                                guardPerf {
                                    suctionValue = v
                                    AppSettings.setAnimSuction(context, v)
                                }
                            },
                            startLabel = "Gentle",
                            endLabel = "Strong",
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    SheetCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            NdButton(
                                onClick = {
                                    haptics.click()
                                    onDismiss()
                                    onPreviewAnimation()
                                },
                                style = NdButtonStyle.Tonal,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Preview animation",
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Opens a sample photo. Tap Send to watch the suction animation with these settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SheetCard {
                        AccentColorPicker(
                            hue = AppSettings.theme.hue,
                            onApply = { hue ->
                                AppSettings.setAccentHue(context, hue)
                            },
                            haptics = haptics,
                            subtitle = "Slide across the spectrum, then tap Apply.",
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    SheetNote(
                        "The accent color drives the Material 3 Expressive color roles across the whole app: buttons, cards, highlights and the navigation bar.",
                    )
                }
            }
        }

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
