package dev.neroxx08.neardrop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.rememberHaptics

private val PERSONALIZATION_TABS = listOf("Animations", "Appearance")

/**
 * Settings → Personalization sheet with two liquid tabs:
 * Animations (Speed, Stars, Suction force, Preview) and Appearance
 * (Accent color, Liquid glass). Only the active tab is composed.
 */
@Composable
fun PersonalizationSettingsSheet(
    backdrop: Backdrop,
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

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        SheetTitle(
            title = "Personalization",
            subtitle = "Tune the send animation and the look of the app.",
        )
        Spacer(Modifier.height(12.dp))

        LiquidBottomTabs(
            selectedTabIndex = { tab },
            onTabSelected = { index ->
                val next = index.coerceIn(0, PERSONALIZATION_TABS.lastIndex)
                if (next != tab) {
                    haptics.select()
                    tab = next
                }
            },
            backdrop = backdrop,
            tabsCount = PERSONALIZATION_TABS.size,
            modifier = Modifier.fillMaxWidth(),
        ) {
            PERSONALIZATION_TABS.forEachIndexed { index, label ->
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
                            backdrop = backdrop,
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
                            backdrop = backdrop,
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
                            backdrop = backdrop,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    SheetCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            LiquidButton(
                                onClick = {
                                    haptics.click()
                                    onDismiss()
                                    onPreviewAnimation()
                                },
                                backdrop = backdrop,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Preview animation",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Starlight,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Opens a sample photo. Tap Send to watch the suction animation with these settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.5f),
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
                            backdrop = backdrop,
                            haptics = haptics,
                            subtitle = "Slide the lens across the spectrum, then tap Apply.",
                        )
                        SheetDivider()
                        SheetToggleRow(
                            title = "Liquid glass",
                            subtitle = "Blur, lens and reflections across the app",
                            selected = AppSettings.liquidGlass,
                            backdrop = backdrop,
                            onSelect = { enabled ->
                                if (enabled) haptics.select() else haptics.tick()
                                guardPerf { AppSettings.setLiquidGlass(context, enabled) }
                            },
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    SheetNote(
                        "Liquid glass strength is the slider in Performance. Off removes the glass everywhere, like Lite mode but with animations.",
                    )
                }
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
