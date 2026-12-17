package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.ThemeMode
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTab
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidBottomTabs
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.applyHighRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings, rebuilt from scratch on a black canvas with liquid glass cards.
 * Everything lives on this page: accent color and mode (previewed live, saved
 * with Apply changes), liquid glass, send animation, haptics, refresh rate,
 * devices, permissions, updates and about. A liquid search bar filters the
 * page as you type.
 */
@Composable
fun SettingsTab(
    backdrop: Backdrop,
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
    onOpenGlassSettings: () -> Unit = {},
    onPreviewAnimation: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var speedValue by remember { mutableFloatStateOf(AppSettings.animSpeed) }
    var starsValue by remember { mutableFloatStateOf(AppSettings.animStars) }
    var suctionValue by remember { mutableFloatStateOf(AppSettings.animSuction) }
    var hapticStrength by remember { mutableFloatStateOf(AppSettings.hapticStrength) }
    val pending = AppSettings.theme != AppSettings.appliedTheme ||
        AppSettings.themeMode != AppSettings.appliedThemeMode

    DisposableEffect(Unit) {
        onDispose { AppSettings.cancelThemePreview() }
    }

    val q = query.trim().lowercase()

    // ---- What each block answers to in the search bar ----
    val showAccent = matches(q, "Accent color", "ocean violet emerald sunset theme colour color")
    val showMode = matches(q, "Mode dark light system", "theme appearance")
    val showGlass = matches(q, "Liquid glass", "blur lens transparency effects")
    val showGlassStyle = matches(q, "Glass style", "tint style smoke blue violet rose mint amber strength opacity")
    val lookVisible = showAccent || showMode || showGlass || showGlassStyle

    val showSpeed = matches(q, "Speed", "send animation slow normal fast motion")
    val showStars = matches(q, "Stars", "send animation star count amount")
    val showSuction = matches(q, "Suction force", "send animation pull gentle strong")
    val showPreview = matches(q, "Preview animation", "send animation sample test")
    val animVisible = showSpeed || showStars || showSuction || showPreview

    val showHaptics = matches(q, "Haptics", "vibration feedback touch buzz")
    val showHapticStrength = matches(q, "Haptic strength", "vibration vibrator intensity")
    val showRefresh = matches(q, "120 Hz", "refresh rate screen smooth display")
    val touchVisible = showHaptics || showHapticStrength || showRefresh

    val showDevices = matches(q, "Devices", "phone name paired pcs pair pairing computer")
    val showPermissions = matches(q, "Permissions", "background nfc clipboard wifi notifications battery install")
    val deviceVisible = showDevices || showPermissions

    val showUpdates = matches(q, "Updates", "update version what's new changelog release")
    val showAbout = matches(q, "About", "version credits setup info")
    val appVisible = showUpdates || showAbout

    val anything = lookVisible || animVisible || touchVisible || deviceVisible || appVisible

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft accent light at the top of the black canvas.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.width * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TabAccent.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.5f, 0f),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(size.width * 0.5f, 0f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 16.dp, bottom = 220.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                GlassHeader(title = "Settings", subtitle = "Glass, simple, yours.", center = true)
            }
            Spacer(Modifier.height(18.dp))
            LiquidSearchBar(
                value = query,
                onValueChange = { query = it },
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 50),
            )
            Spacer(Modifier.height(22.dp))

            if (!anything) {
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 40),
                ) {
                    Text(
                        text = "No settings match “${query.trim()}”.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.6f),
                    )
                }
            }

            if (lookVisible) {
                SettingsSectionLabel("Personalization")
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 60),
                ) {
                    if (showAccent) {
                        AccentBlock(haptics = haptics)
                        if (showMode || showGlass || showGlassStyle) SettingsDivider()
                    }
                    if (showMode) {
                        ModeBlock(backdrop = backdrop, haptics = haptics)
                        if (showGlass || showGlassStyle) SettingsDivider()
                    }
                    if (showGlass) {
                        SettingsToggleRow(
                            title = "Liquid glass",
                            subtitle = "Blur, lens and reflections across the app",
                            selected = AppSettings.liquidGlass,
                            backdrop = backdrop,
                            onSelect = { enabled ->
                                if (enabled) haptics.select() else haptics.tick()
                                AppSettings.setLiquidGlass(context, enabled)
                            },
                        )
                        if (showGlassStyle) SettingsDivider()
                    }
                    if (showGlassStyle) {
                        SettingsOpenRow(
                            title = "Glass style",
                            subtitle = "${AppSettings.glassTint.label} tint · ${(AppSettings.glassTintStrength * 100).toInt()}% strength",
                            glyph = GLYPH_GLASS,
                            haptics = haptics,
                            onClick = {
                                keyboard?.hide()
                                focus.clearFocus()
                                onOpenGlassSettings()
                            },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (animVisible) {
                SettingsSectionLabel("Send animation")
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 80),
                ) {
                    if (showSpeed) {
                        SettingsSliderBlock(
                            title = "Speed",
                            valueText = when {
                                speedValue < 0.34f -> "Slow"
                                speedValue < 0.67f -> "Normal"
                                else -> "Fast"
                            },
                            subtitle = "How fast the photo is pulled into the light.",
                            value = { speedValue },
                            onValueChange = { v ->
                                speedValue = v
                                AppSettings.setAnimSpeed(context, v)
                            },
                            startLabel = "Slow",
                            endLabel = "Fast",
                            backdrop = backdrop,
                        )
                        if (showStars || showSuction || showPreview) SettingsDivider()
                    }
                    if (showStars) {
                        SettingsSliderBlock(
                            title = "Stars",
                            valueText = "${AppSettings.sendStarCount}",
                            subtitle = "How many stars are pulled up across the whole width.",
                            value = { starsValue },
                            onValueChange = { v ->
                                starsValue = v
                                AppSettings.setAnimStars(context, v)
                            },
                            startLabel = "Few",
                            endLabel = "Many",
                            backdrop = backdrop,
                        )
                        if (showSuction || showPreview) SettingsDivider()
                    }
                    if (showSuction) {
                        SettingsSliderBlock(
                            title = "Suction force",
                            valueText = when {
                                suctionValue < 0.34f -> "Gentle"
                                suctionValue < 0.67f -> "Normal"
                                else -> "Strong"
                            },
                            subtitle = "How hard the light pulls the stars and the photo.",
                            value = { suctionValue },
                            onValueChange = { v ->
                                suctionValue = v
                                AppSettings.setAnimSuction(context, v)
                            },
                            startLabel = "Gentle",
                            endLabel = "Strong",
                            backdrop = backdrop,
                        )
                        if (showPreview) SettingsDivider()
                    }
                    if (showPreview) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            LiquidButton(
                                onClick = {
                                    haptics.click()
                                    keyboard?.hide()
                                    focus.clearFocus()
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
                                text = "Opens a sample photo. Swipe up to try the send animation with these settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Starlight.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (touchVisible) {
                SettingsSectionLabel("Touch & motion")
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 100),
                ) {
                    if (showHaptics) {
                        SettingsToggleRow(
                            title = "Haptics",
                            subtitle = if (AppSettings.hapticsSupported) {
                                "Light ticks and soft vibrations for taps, sends and copies"
                            } else {
                                "Off on this phone: its classic vibrator cannot play soft haptics"
                            },
                            selected = AppSettings.hapticsSupported && AppSettings.haptics,
                            enabled = AppSettings.hapticsSupported,
                            backdrop = backdrop,
                            onSelect = { enabled ->
                                if (!AppSettings.hapticsSupported) return@SettingsToggleRow
                                if (enabled) {
                                    AppSettings.setHaptics(context, true)
                                    haptics.select()
                                } else {
                                    haptics.tick()
                                    AppSettings.setHaptics(context, false)
                                }
                            },
                        )
                        if (showHapticStrength || showRefresh) SettingsDivider()
                    }
                    if (showHapticStrength) {
                        val enabled = AppSettings.hapticsSupported && AppSettings.haptics
                        SettingsSliderBlock(
                            title = "Haptic strength",
                            valueText = when {
                                !AppSettings.hapticsSupported -> "—"
                                !AppSettings.haptics -> "Off"
                                hapticStrength < 0.34f -> "Light"
                                hapticStrength < 0.67f -> "Medium"
                                else -> "Strong"
                            },
                            subtitle = if (AppSettings.hapticsSupported) {
                                "Light on the left, strong on the right."
                            } else {
                                "Not available on this phone."
                            },
                            value = { hapticStrength },
                            onValueChange = { v ->
                                hapticStrength = v
                                AppSettings.setHapticStrength(context, v)
                            },
                            startLabel = "Light",
                            endLabel = "Strong",
                            backdrop = backdrop,
                            enabled = enabled,
                        )
                        if (showRefresh) SettingsDivider()
                    }
                    if (showRefresh) {
                        SettingsToggleRow(
                            title = "120 Hz",
                            subtitle = "Ask the screen for its highest refresh rate",
                            selected = AppSettings.highRefreshRate,
                            backdrop = backdrop,
                            onSelect = { enabled ->
                                if (enabled) haptics.select() else haptics.tick()
                                AppSettings.setHighRefreshRate(context, enabled)
                                applyHighRefreshRate(context.findActivity(), enabled)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (deviceVisible) {
                SettingsSectionLabel("Device")
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 120),
                ) {
                    if (showDevices) {
                        SettingsOpenRow(
                            title = "Devices",
                            subtitle = "Phone name and paired PCs",
                            glyph = GLYPH_DEVICES,
                            haptics = haptics,
                            onClick = {
                                keyboard?.hide()
                                focus.clearFocus()
                                onOpenDevices()
                            },
                        )
                        if (showPermissions) SettingsDivider()
                    }
                    if (showPermissions) {
                        SettingsOpenRow(
                            title = "Permissions",
                            subtitle = "Background, NFC, clipboard, Wi-Fi, notifications",
                            glyph = GLYPH_PERMISSIONS,
                            haptics = haptics,
                            onClick = {
                                keyboard?.hide()
                                focus.clearFocus()
                                onOpenPanel(SettingsPanel.Permissions)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (appVisible) {
                SettingsSectionLabel("App")
                GlassCard(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.rememberEnter(delayMillis = 140),
                ) {
                    if (showUpdates) {
                        SettingsOpenRow(
                            title = "Updates",
                            subtitle = "Updates and what's new",
                            glyph = GLYPH_UPDATES,
                            haptics = haptics,
                            onClick = {
                                keyboard?.hide()
                                focus.clearFocus()
                                onOpenPanel(SettingsPanel.Updates)
                            },
                        )
                        if (showAbout) SettingsDivider()
                    }
                    if (showAbout) {
                        SettingsOpenRow(
                            title = "About",
                            subtitle = "Version, credits and setup",
                            glyph = GLYPH_ABOUT,
                            haptics = haptics,
                            onClick = {
                                keyboard?.hide()
                                focus.clearFocus()
                                onOpenPanel(SettingsPanel.About)
                            },
                        )
                    }
                }
            }
        }

        // Apply dock: slides up as soon as the accent color or the mode is previewed.
        AnimatedVisibility(
            visible = pending && openPanel == null,
            enter = fadeIn(tween(180)) +
                slideInVertically(spring(dampingRatio = 0.78f, stiffness = 420f)) { it } +
                scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)),
            exit = fadeOut(tween(140)) +
                slideOutVertically(tween(170)) { it / 2 } +
                scaleOut(targetScale = 0.94f, animationSpec = tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.82f),
                                Color.Black,
                            ),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(top = 22.dp, bottom = 86.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidButton(
                    onClick = {
                        haptics.select()
                        AppSettings.applyTheme(context)
                    },
                    backdrop = backdrop,
                    tint = AppSettings.theme.buttonTint,
                    height = 54.dp,
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = "Apply changes",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

// ---- Glyph ids for the open rows ----
private const val GLYPH_DEVICES = 2
private const val GLYPH_UPDATES = 4
private const val GLYPH_ABOUT = 5
private const val GLYPH_PERMISSIONS = 6
private const val GLYPH_GLASS = 7

/** True when [query] is empty or matches one of the keys. */
private fun matches(query: String, vararg keys: String): Boolean {
    if (query.isEmpty()) return true
    return keys.any { key ->
        val lower = key.lowercase()
        lower.contains(query) ||
            lower.split(' ', '/', ',', '&').any { word -> word.isNotEmpty() && word.startsWith(query) }
    }
}

/** Liquid glass search field, built on the same glass recipe as the other pills. */
@Composable
private fun LiquidSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val shape = Capsule()
    val dark = AppSettings.isDark
    val glassEnabled = AppSettings.liquidGlass
    val surface = if (glassEnabled) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = if (dark) Color(0x660A101C) else Color.White.copy(alpha = 0.8f),
            blurRadius = 14.dp,
            lensHeight = 10.dp,
            lensAmount = 18.dp,
        )
    } else {
        Modifier
            .background(if (dark) Color(0xFF0E1014) else Color.White, shape)
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                shape,
            )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(surface)
            .clip(shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val color = Starlight.copy(alpha = 0.55f)
            val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
            val r = size.minDimension * 0.34f
            drawCircle(
                color = color,
                radius = r,
                center = Offset(size.width * 0.44f, size.height * 0.44f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(size.width * 0.70f, size.height * 0.70f),
                end = Offset(size.width * 0.92f, size.height * 0.92f),
                strokeWidth = size.minDimension * 0.11f,
                cap = StrokeCap.Round,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = "Search settings",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Starlight.copy(alpha = 0.38f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(
                    color = Starlight,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(HaloGold),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { }),
            )
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium,
                color = HaloGold,
                modifier = Modifier
                    .clip(Capsule())
                    .clickable(interactionSource = null, indication = null) {
                        onValueChange("")
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
        ),
        color = HaloGold.copy(alpha = 0.9f),
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(Starlight.copy(alpha = 0.07f)),
    )
}

/** Four liquid swatches for the accent color; tapping previews the color live. */
@Composable
private fun AccentBlock(haptics: Haptics) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Accent color",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Starlight,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tap a color to preview it, then Apply changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
            Text(
                text = AppSettings.theme.label,
                style = MaterialTheme.typography.labelMedium,
                color = HaloGold,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppTheme.entries.forEach { theme ->
                val selected = theme == AppSettings.theme
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
                    label = "swatch-scale-${theme.id}",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (theme != AppSettings.theme) {
                                haptics.select()
                                AppSettings.previewTheme(theme)
                            }
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(theme.tabAccent, theme.buttonTint)),
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Starlight else Color.White.copy(alpha = 0.18f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val path = Path().apply {
                                    moveTo(size.width * 0.14f, size.height * 0.52f)
                                    lineTo(size.width * 0.40f, size.height * 0.78f)
                                    lineTo(size.width * 0.88f, size.height * 0.24f)
                                }
                                drawPath(
                                    path = path,
                                    color = Color.White,
                                    style = Stroke(
                                        width = size.minDimension * 0.14f,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = theme.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) HaloGold else Starlight.copy(alpha = 0.5f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Dark / Light / System segmented liquid tabs; previews the mode until Apply. */
@Composable
private fun ModeBlock(backdrop: Backdrop, haptics: Haptics) {
    val modes = ThemeMode.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "Mode",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Starlight,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = when (AppSettings.themeMode) {
                ThemeMode.Dark -> "Dark — always a black background."
                ThemeMode.Light -> "Light — always a white background."
                ThemeMode.System -> "System — follows your phone's dark or light mode."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
        )
        Spacer(Modifier.height(10.dp))
        LiquidBottomTabs(
            selectedTabIndex = { modes.indexOf(AppSettings.themeMode).coerceAtLeast(0) },
            onTabSelected = { index ->
                val picked = modes.getOrNull(index)
                if (picked != null && picked != AppSettings.themeMode) {
                    haptics.select()
                    AppSettings.previewThemeMode(picked)
                }
            },
            backdrop = backdrop,
            tabsCount = modes.size,
            modifier = Modifier.fillMaxWidth(),
        ) {
            modes.forEach { mode ->
                val selected = mode == AppSettings.themeMode
                LiquidBottomTab(
                    onClick = {
                        if (mode != AppSettings.themeMode) {
                            haptics.select()
                            AppSettings.previewThemeMode(mode)
                        }
                    },
                ) {
                    val color = if (!AppSettings.liquidGlass && selected) TabAccent else Starlight
                    Text(
                        text = mode.label,
                        style = TextStyle(
                            color = color,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    backdrop: Backdrop,
    onSelect: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) Starlight else Starlight.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = if (enabled) 0.55f else 0.35f),
            )
        }
        Spacer(Modifier.width(12.dp))
        LiquidToggle(
            selected = { selected },
            onSelect = onSelect,
            backdrop = backdrop,
            enabled = enabled,
        )
    }
}

@Composable
private fun SettingsOpenRow(
    title: String,
    subtitle: String,
    glyph: Int,
    haptics: Haptics,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.click()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsRowGlyph(glyph)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Starlight,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
        }
        Spacer(Modifier.width(8.dp))
        Canvas(modifier = Modifier.size(14.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val path = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.16f)
                lineTo(size.width * 0.68f, size.height * 0.50f)
                lineTo(size.width * 0.30f, size.height * 0.84f)
            }
            drawPath(path, Starlight.copy(alpha = 0.35f), style = stroke)
        }
    }
}

@Composable
private fun SettingsSliderBlock(
    title: String,
    valueText: String,
    subtitle: String,
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    startLabel: String,
    endLabel: String,
    backdrop: Backdrop,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) Starlight else Starlight.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) HaloGold else Starlight.copy(alpha = 0.35f),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = if (enabled) 0.55f else 0.35f),
        )
        Spacer(Modifier.height(8.dp))
        LiquidSlider(
            value = value,
            onValueChange = { if (enabled) onValueChange(it) },
            valueRange = 0f..1f,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        )
        Spacer(Modifier.height(8.dp))
        val nearStart = value() < 0.5f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = startLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (nearStart) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (nearStart && enabled) HaloGold else Starlight.copy(alpha = 0.45f),
            )
            Text(
                text = endLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (!nearStart) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (!nearStart && enabled) HaloGold else Starlight.copy(alpha = 0.45f),
            )
        }
    }
}

/** Small glass bubble with a line glyph at the start of an open row. */
@Composable
private fun SettingsRowGlyph(kind: Int) {
    val accent = HaloGold
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.24f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            val s = minOf(w, h)
            val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val cx = w * 0.5f
            val cy = h * 0.5f
            when (kind) {
                GLYPH_DEVICES -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.10f, h * 0.18f),
                        size = Size(w * 0.28f, h * 0.56f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.07f),
                        style = stroke,
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.44f, h * 0.26f),
                        size = Size(w * 0.46f, h * 0.34f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.06f),
                        style = stroke,
                    )
                    drawLine(accent, Offset(w * 0.67f, h * 0.60f), Offset(w * 0.67f, h * 0.78f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.52f, h * 0.80f), Offset(w * 0.82f, h * 0.80f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                }
                GLYPH_UPDATES -> {
                    drawLine(accent, Offset(cx, h * 0.12f), Offset(cx, h * 0.58f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
                    val chevron = Path().apply {
                        moveTo(w * 0.28f, h * 0.40f)
                        lineTo(cx, h * 0.64f)
                        lineTo(w * 0.72f, h * 0.40f)
                    }
                    drawPath(chevron, accent, style = stroke)
                    drawLine(accent, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
                }
                GLYPH_ABOUT -> {
                    drawCircle(color = accent, radius = s * 0.40f, center = Offset(cx, cy), style = stroke)
                    drawCircle(color = accent, radius = s * 0.055f, center = Offset(cx, h * 0.31f))
                    drawLine(accent, Offset(cx, h * 0.46f), Offset(cx, h * 0.70f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                }
                GLYPH_GLASS -> {
                    val drop = Path().apply {
                        moveTo(cx, h * 0.08f)
                        cubicTo(w * 0.74f, h * 0.38f, w * 0.84f, h * 0.54f, w * 0.84f, h * 0.66f)
                        cubicTo(w * 0.84f, h * 0.86f, w * 0.68f, h * 0.94f, cx, h * 0.94f)
                        cubicTo(w * 0.32f, h * 0.94f, w * 0.16f, h * 0.86f, w * 0.16f, h * 0.66f)
                        cubicTo(w * 0.16f, h * 0.54f, w * 0.26f, h * 0.38f, cx, h * 0.08f)
                        close()
                    }
                    drawPath(drop, accent, style = stroke)
                    drawLine(
                        color = accent.copy(alpha = 0.55f),
                        start = Offset(w * 0.34f, h * 0.62f),
                        end = Offset(w * 0.46f, h * 0.50f),
                        strokeWidth = s * 0.08f,
                        cap = StrokeCap.Round,
                    )
                }
                else -> {
                    val shield = Path().apply {
                        moveTo(cx, h * 0.08f)
                        lineTo(w * 0.84f, h * 0.22f)
                        lineTo(w * 0.84f, h * 0.50f)
                        cubicTo(w * 0.84f, h * 0.72f, w * 0.66f, h * 0.87f, cx, h * 0.94f)
                        cubicTo(w * 0.34f, h * 0.87f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
                        lineTo(w * 0.16f, h * 0.22f)
                        close()
                    }
                    drawPath(shield, accent, style = stroke)
                    val check = Path().apply {
                        moveTo(w * 0.34f, h * 0.48f)
                        lineTo(w * 0.46f, h * 0.61f)
                        lineTo(w * 0.68f, h * 0.37f)
                    }
                    drawPath(check, accent, style = stroke)
                }
            }
        }
    }
}
