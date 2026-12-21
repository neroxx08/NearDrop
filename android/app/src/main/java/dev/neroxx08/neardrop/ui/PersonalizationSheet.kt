package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.theme.hsvColor
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlin.math.abs

private enum class PersonalizationRoute {
    Home, Appearance, Colors, Haptics, Animations, StarRendering, OtherAnimations, Effects
}

private val ACCENT_PRESETS = listOf(
    "Ocean" to 197f,
    "Violet" to 272f,
    "Emerald" to 160f,
    "Sunset" to 26f,
    "Rose" to 334f,
    "Amber" to 38f,
    "Mint" to 173f,
    "Indigo" to 235f,
    "Crimson" to 355f,
    "Lime" to 95f,
)

private val ANIMATION_PRESETS = listOf("Expressive", "Calm", "Instant")

/**
 * Settings → Personalization: a sub-menu list (Colors, Haptics, Animations,
 * Effects) where each entry opens its own full page. Haptics is hidden when
 * the phone does not support it.
 */
@Composable
fun PersonalizationSettingsPage(
    onBack: () -> Unit,
    onPreviewAnimation: () -> Unit,
) {
    var route by remember { mutableStateOf(PersonalizationRoute.Home) }
    when (route) {
        PersonalizationRoute.Home -> PersonalizationHomePage(
            onBack = onBack,
            onOpen = { route = it },
        )
        PersonalizationRoute.Appearance -> AppearanceSettingsPage(
            onBack = { route = PersonalizationRoute.Home },
        )
        PersonalizationRoute.Colors -> ColorsSettingsPage(
            onBack = { route = PersonalizationRoute.Home },
        )
        PersonalizationRoute.Haptics -> HapticsSettingsPage(
            onBack = { route = PersonalizationRoute.Home },
        )
        PersonalizationRoute.Animations -> AnimationsSettingsPage(
            onBack = { route = PersonalizationRoute.Home },
            onOpen = { route = it },
        )
        PersonalizationRoute.StarRendering -> StarRenderingSettingsPage(
            onBack = { route = PersonalizationRoute.Animations },
        )
        PersonalizationRoute.OtherAnimations -> OtherAnimationsSettingsPage(
            onBack = { route = PersonalizationRoute.Animations },
            onPreviewAnimation = onPreviewAnimation,
        )
        PersonalizationRoute.Effects -> EffectsSettingsPage(
            onBack = { route = PersonalizationRoute.Home },
        )
    }
}

@Composable
private fun PersonalizationHomePage(
    onBack: () -> Unit,
    onOpen: (PersonalizationRoute) -> Unit,
) {
    val haptics = rememberHaptics()
    val hapticsSupported = remember { AppSettings.hapticsSupported }
    SettingsPage(
        title = "Personalization",
        subtitle = "Appearance, colors, haptics, animations and effects.",
        onBack = onBack,
    ) {
        SettingsNavCard(
            title = "Appearance",
            subtitle = "Theme, contrast and text size",
            icon = Icons.Rounded.Palette,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.Appearance)
            },
        )
        Spacer(Modifier.height(10.dp))
        SettingsNavCard(
            title = "Colors",
            subtitle = "Accent color, background and corner roundness",
            icon = Icons.Rounded.Palette,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.Colors)
            },
        )
        Spacer(Modifier.height(10.dp))
        if (hapticsSupported) {
            SettingsNavCard(
                title = "Haptics",
                subtitle = "Vibration strength and test",
                icon = Icons.Rounded.Vibration,
                onClick = {
                    haptics.click()
                    onOpen(PersonalizationRoute.Haptics)
                },
            )
            Spacer(Modifier.height(10.dp))
        }
        SettingsNavCard(
            title = "Animations",
            subtitle = "Star rendering, speed and presets",
            icon = Icons.Rounded.Animation,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.Animations)
            },
        )
        Spacer(Modifier.height(10.dp))
        SettingsNavCard(
            title = "Effects",
            subtitle = "Glow, background light, tab transitions and reduce motion",
            icon = Icons.Rounded.AutoAwesome,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.Effects)
            },
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AppearanceSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val modes = listOf("system" to "System", "dark" to "Dark", "light" to "Light")
    SettingsPage(
        title = "Appearance",
        subtitle = "Theme, contrast and text size.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetCardTitle("Theme", "System follows your phone. Dark keeps the classic NearDrop look.")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEach { (id, label) ->
                    val active = AppSettings.themeMode == id
                    NdButton(
                        onClick = {
                            haptics.select()
                            AppSettings.setThemeMode(context, id)
                        },
                        style = if (active) NdButtonStyle.Primary else NdButtonStyle.Outlined,
                        height = 40.dp,
                        contentPadding = androidx.compose.material3.ButtonDefaults.TextButtonContentPadding,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(10.dp))

        SheetCard {
            SheetToggleRow(
                title = "High contrast",
                subtitle = "Stronger outlines and clearer secondary text in both themes.",
                selected = AppSettings.highContrast,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setHighContrast(context, enabled)
                },
            )
        }

        Spacer(Modifier.height(10.dp))
        SheetNote(
            "Text size follows your Android font size setting. Change it in Android Settings, Display, Font size. NearDrop layouts grow with it.",
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ColorsSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var bgValue by remember { mutableFloatStateOf(AppSettings.darkBackground) }
    var cornerValue by remember { mutableFloatStateOf(AppSettings.cornerRoundness) }
    LaunchedEffect(Unit) {
        bgValue = AppSettings.darkBackground
        cornerValue = AppSettings.cornerRoundness
    }
    SettingsPage(
        title = "Colors",
        subtitle = "Accent color, background and corner shape.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetCardTitle("Accent presets", "Tap a color, or fine-tune it with the spectrum below.")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ACCENT_PRESETS.forEach { (name, hue) ->
                    val selected = abs(AppSettings.theme.hue - hue) <= 4f
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(hsvColor(hue, 0.72f, 0.95f))
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                haptics.select()
                                AppSettings.setAccentHue(context, hue)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Text(
                                text = name.take(1),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = androidx.compose.ui.graphics.Color(0xFF101216),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(10.dp))

        SheetCard {
            AccentColorPicker(
                hue = AppSettings.theme.hue,
                onApply = { hue -> AppSettings.setAccentHue(context, hue) },
                haptics = haptics,
                subtitle = "Slide across the spectrum, then tap Apply.",
            )
        }

        Spacer(Modifier.height(10.dp))

        SheetCard {
            SheetSliderBlock(
                title = "Background",
                valueText = {
                    when {
                        bgValue < 0.34f -> "AMOLED"
                        bgValue < 0.67f -> "Charcoal"
                        else -> "Soft"
                    }
                },
                subtitle = "Black saves battery on AMOLED screens; lighter greys soften the contrast.",
                value = { bgValue },
                onValueChange = { v ->
                    bgValue = v
                    AppSettings.setDarkBackground(context, v)
                },
                startLabel = "AMOLED",
                endLabel = "Soft",
            )
            SheetDivider()
            SheetSliderBlock(
                title = "Corner roundness",
                valueText = {
                    when {
                        cornerValue < 0.34f -> "Square"
                        cornerValue < 0.67f -> "Default"
                        else -> "Round"
                    }
                },
                subtitle = "Shape of cards, buttons and sheets across the app.",
                value = { cornerValue },
                onValueChange = { v ->
                    cornerValue = v
                    AppSettings.setCornerRoundness(context, v)
                },
                startLabel = "Square",
                endLabel = "Round",
            )
        }

        Spacer(Modifier.height(10.dp))
        SheetNote(
            "The accent color drives the Material 3 Expressive color roles across the whole app: buttons, cards, highlights, animations and the navigation bar.",
        )
    }
}

@Composable
private fun AnimationsSettingsPage(
    onBack: () -> Unit,
    onOpen: (PersonalizationRoute) -> Unit,
) {
    val haptics = rememberHaptics()
    SettingsPage(
        title = "Animations",
        subtitle = "Star rendering and the other send animations.",
        onBack = onBack,
    ) {
        SettingsNavCard(
            title = "Star rendering",
            subtitle = "Stars and suction force on the send animation",
            icon = Icons.Rounded.Star,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.StarRendering)
            },
        )
        Spacer(Modifier.height(10.dp))
        SettingsNavCard(
            title = "Other animations",
            subtitle = "Presets, speed and preview",
            icon = Icons.Rounded.Speed,
            onClick = {
                haptics.click()
                onOpen(PersonalizationRoute.OtherAnimations)
            },
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StarRenderingSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var starsValue by remember { mutableFloatStateOf(AppSettings.animStars) }
    var suctionValue by remember { mutableFloatStateOf(AppSettings.animSuction) }
    LaunchedEffect(Unit) {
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
    SettingsPage(
        title = "Star rendering",
        subtitle = "How the stars and the photo are pulled into the light.",
        onBack = onBack,
    ) {
        SheetCard {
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
        Spacer(Modifier.height(6.dp))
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
private fun OtherAnimationsSettingsPage(
    onBack: () -> Unit,
    onPreviewAnimation: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var speedValue by remember { mutableFloatStateOf(AppSettings.animSpeed) }
    LaunchedEffect(Unit) {
        speedValue = AppSettings.animSpeed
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
    fun applyPreset(apply: () -> Unit) {
        haptics.select()
        apply()
    }
    SettingsPage(
        title = "Other animations",
        subtitle = "Speed, presets and a live preview.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetCardTitle("Presets", "One tap sets speed, stars, suction, glow and motion.")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ANIMATION_PRESETS.forEachIndexed { index, name ->
                    val active = when (index) {
                        0 -> !AppSettings.reduceMotion && AppSettings.animSpeed >= 0.65f &&
                            AppSettings.animStars >= 0.55f
                        1 -> !AppSettings.reduceMotion && AppSettings.animSpeed < 0.65f &&
                            AppSettings.animStars < 0.55f
                        else -> AppSettings.reduceMotion
                    }
                    NdButton(
                        onClick = {
                            applyPreset {
                                when (index) {
                                    0 -> {
                                        AppSettings.setAnimSpeed(context, 0.8f)
                                        AppSettings.setAnimStars(context, 0.7f)
                                        AppSettings.setAnimSuction(context, 0.8f)
                                        AppSettings.setReduceMotion(context, false)
                                        AppSettings.setGlowEffects(context, true)
                                    }
                                    1 -> {
                                        AppSettings.setAnimSpeed(context, 0.35f)
                                        AppSettings.setAnimStars(context, 0.25f)
                                        AppSettings.setAnimSuction(context, 0.4f)
                                        AppSettings.setReduceMotion(context, false)
                                        AppSettings.setGlowEffects(context, true)
                                    }
                                    else -> {
                                        AppSettings.setAnimSpeed(context, 0.2f)
                                        AppSettings.setAnimStars(context, 0.1f)
                                        AppSettings.setAnimSuction(context, 0.2f)
                                        AppSettings.setReduceMotion(context, true)
                                        AppSettings.setGlowEffects(context, false)
                                    }
                                }
                                speedValue = AppSettings.animSpeed
                            }
                        },
                        style = if (active) NdButtonStyle.Primary else NdButtonStyle.Outlined,
                        height = 40.dp,
                        contentPadding = androidx.compose.material3.ButtonDefaults.TextButtonContentPadding,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(10.dp))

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
                        onPreviewAnimation()
                    },
                    style = NdButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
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
        Spacer(Modifier.height(6.dp))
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
private fun EffectsSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    SettingsPage(
        title = "Effects",
        subtitle = "Light, glow and motion across the whole app.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetToggleRow(
                title = "Glow and light",
                subtitle = "Star trails, halos and light bloom on the send and receive screens.",
                selected = AppSettings.glowEffects,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setGlowEffects(context, enabled)
                },
            )
            SheetDivider()
            SheetToggleRow(
                title = "Background glow",
                subtitle = "Soft moving color light behind the app, in your accent color.",
                selected = AppSettings.backgroundFx,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setBackgroundFx(context, enabled)
                },
            )
            SheetDivider()
            SheetToggleRow(
                title = "Tab transitions",
                subtitle = "Slide and scale animation when switching between tabs.",
                selected = AppSettings.tabAnimations,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setTabAnimations(context, enabled)
                },
            )
            SheetDivider()
            SheetToggleRow(
                title = "Reduce motion",
                subtitle = "Short, calm transitions and no drifting stars.",
                selected = AppSettings.reduceMotion,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setReduceMotion(context, enabled)
                },
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}
