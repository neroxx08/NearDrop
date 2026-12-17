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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.ThemeMode
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.applyHighRefreshRate
import dev.neroxx08.neardrop.util.findActivity
import dev.neroxx08.neardrop.util.rememberHaptics

/** One searchable settings row shown on the Settings page and in search results. */
private data class SettingsEntry(
    val id: String,
    val section: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val glyph: Int,
    val control: EntryControl,
)

private sealed interface EntryControl {
    data class Open(val onClick: () -> Unit) : EntryControl
    data class Toggle(val selected: Boolean, val enabled: Boolean = true, val onSelect: (Boolean) -> Unit) : EntryControl
    data class Slider(val value: Float, val onValueChange: (Float) -> Unit) : EntryControl
}

/** Label of the current dark background choice. */
private fun backgroundLabel(): String =
    if (AppSettings.darkBackground < 0.34f) "AMOLED black"
    else if (AppSettings.darkBackground < 0.67f) "Balanced"
    else "Soft dark grey"

private fun modeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.Dark -> "Dark"
    ThemeMode.Light -> "Light"
    ThemeMode.System -> "System"
}

private fun speedLabel(value: Float): String = when {
    value < 0.34f -> "Slow"
    value < 0.67f -> "Normal"
    else -> "Fast"
}

private fun suctionLabel(value: Float): String = when {
    value < 0.34f -> "Gentle"
    value < 0.67f -> "Normal"
    else -> "Strong"
}

/**
 * Settings home: a liquid search bar and grouped, compact rows. Personalization
 * holds the most used options right here (mode, background, liquid glass,
 * glass style, send animation and haptic strength); devices, permissions,
 * refresh rate, updates and about sit in their own groups below.
 */
@Composable
fun SettingsTab(
    backdrop: Backdrop,
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
    onOpenGlassSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = rememberHaptics()
    val hasPendingColor = AppSettings.theme != AppSettings.appliedTheme
    var query by remember { mutableStateOf("") }
    var glassStrength by remember { mutableFloatStateOf(AppSettings.glassTintStrength) }
    var hapticStrengthValue by remember { mutableFloatStateOf(AppSettings.hapticStrength) }
    val normalized = query.trim().lowercase()

    DisposableEffect(Unit) {
        onDispose { AppSettings.cancelThemePreview() }
    }

    val entries = listOf(
        // Personalization
        SettingsEntry(
            id = "theme",
            section = "Personalization",
            title = "Theme & accent",
            subtitle = "${AppSettings.theme.label} · ${modeLabel(AppSettings.themeMode)} mode",
            keywords = "color colour accent mode dark light system appearance theme ocean violet emerald sunset",
            glyph = 0,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.Appearance) },
        ),
        SettingsEntry(
            id = "background",
            section = "Personalization",
            title = "Background",
            subtitle = if (AppSettings.isDark) backgroundLabel() else "Dark mode only",
            keywords = "background amoled black dark grey grey level brightness wallpaper",
            glyph = 0,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.Appearance) },
        ),
        SettingsEntry(
            id = "glass",
            section = "Personalization",
            title = "Liquid glass",
            subtitle = "Blur, lens and reflections across the app",
            keywords = "liquid glass blur lens transparency effects",
            glyph = 7,
            control = EntryControl.Toggle(
                selected = AppSettings.liquidGlass,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setLiquidGlass(context, enabled)
                },
            ),
        ),
        SettingsEntry(
            id = "glass_style",
            section = "Personalization",
            title = "Glass style",
            subtitle = "${AppSettings.glassTint.label} tint · ${(glassStrength * 100).toInt()}% strength",
            keywords = "glass tint style colour color smoke blue violet rose mint amber strength opacity",
            glyph = 7,
            control = EntryControl.Open {
                haptics.click()
                onOpenGlassSettings()
            },
        ),
        SettingsEntry(
            id = "animation",
            section = "Personalization",
            title = "Send animation",
            subtitle = "${speedLabel(AppSettings.animSpeed)} · ${AppSettings.sendStarCount} stars · ${suctionLabel(AppSettings.animSuction)}",
            keywords = "send animation speed stars suction light preview motion",
            glyph = 1,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.Appearance) },
        ),
        SettingsEntry(
            id = "haptic_strength",
            section = "Personalization",
            title = "Haptic strength",
            subtitle = if (AppSettings.hapticsSupported) {
                "Light on the left, strong on the right"
            } else {
                "Not available on this phone"
            },
            keywords = "haptic vibration strength vibrator feedback intensity",
            glyph = 3,
            control = EntryControl.Slider(
                value = hapticStrengthValue,
                onValueChange = { v ->
                    hapticStrengthValue = v
                    AppSettings.setHapticStrength(context, v)
                },
            ),
        ),
        // Devices and permissions
        SettingsEntry(
            id = "devices",
            section = "Devices & permissions",
            title = "Devices",
            subtitle = "Phone name and paired PCs",
            keywords = "devices phone name pc pair pairing code computer",
            glyph = 2,
            control = EntryControl.Open {
                haptics.click()
                onOpenDevices()
            },
        ),
        SettingsEntry(
            id = "permissions",
            section = "Devices & permissions",
            title = "Permissions",
            subtitle = "Background, NFC, clipboard, Wi-Fi, notifications",
            keywords = "permissions background nfc clipboard wifi wi-fi notifications battery install",
            glyph = 6,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.Permissions) },
        ),
        // App
        SettingsEntry(
            id = "refresh",
            section = "App",
            title = "120 Hz",
            subtitle = "Ask the screen for its highest refresh rate",
            keywords = "120 hz refresh rate smooth screen display",
            glyph = 3,
            control = EntryControl.Toggle(
                selected = AppSettings.highRefreshRate,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    AppSettings.setHighRefreshRate(context, enabled)
                    applyHighRefreshRate(context.findActivity(), enabled)
                },
            ),
        ),
        SettingsEntry(
            id = "haptics",
            section = "App",
            title = "Haptics",
            subtitle = if (AppSettings.hapticsSupported) {
                "Light ticks and soft vibrations for taps, sends and copies"
            } else {
                "Off on this phone: its classic vibrator cannot play soft haptics"
            },
            keywords = "haptics vibration feedback buzz touch",
            glyph = 3,
            control = EntryControl.Toggle(
                selected = AppSettings.hapticsSupported && AppSettings.haptics,
                enabled = AppSettings.hapticsSupported,
                onSelect = { enabled ->
                    if (!AppSettings.hapticsSupported) return@Toggle
                    if (enabled) {
                        AppSettings.setHaptics(context, true)
                        haptics.select()
                    } else {
                        haptics.tick()
                        AppSettings.setHaptics(context, false)
                    }
                },
            ),
        ),
        SettingsEntry(
            id = "updates",
            section = "App",
            title = "Updates",
            subtitle = "Updates and what's new",
            keywords = "updates update version what's new changelog install release",
            glyph = 4,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.Updates) },
        ),
        SettingsEntry(
            id = "about",
            section = "App",
            title = "About",
            subtitle = "Version, credits and setup",
            keywords = "about version credits setup info",
            glyph = 5,
            control = EntryControl.Open { onOpenPanel(SettingsPanel.About) },
        ),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp, bottom = 140.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                GlassHeader(title = "Settings", subtitle = "Simple, clean, yours.", center = true)
            }
            Spacer(Modifier.height(18.dp))
            LiquidSearchBar(
                value = query,
                onValueChange = { query = it },
                backdrop = backdrop,
                modifier = Modifier.rememberEnter(delayMillis = 50),
            )
            Spacer(Modifier.height(20.dp))

            if (normalized.isNotEmpty()) {
                val results = entries.filter { entry ->
                    entry.title.lowercase().contains(normalized) ||
                        entry.subtitle.lowercase().contains(normalized) ||
                        entry.section.lowercase().contains(normalized) ||
                        entry.keywords.split(' ').any { word -> word.startsWith(normalized) }
                }
                if (results.isEmpty()) {
                    GlassCard(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.rememberEnter(delayMillis = 40),
                    ) {
                        Text(
                            text = "No settings match “${query.trim()}”.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Starlight.copy(alpha = 0.6f),
                        )
                    }
                } else {
                    results.groupBy { it.section }.forEach { (section, sectionEntries) ->
                        SettingsSectionLabel(section)
                        SettingsGroupCard(backdrop) {
                            sectionEntries.forEachIndexed { index, entry ->
                                if (index > 0) SettingsDivider()
                                SettingsEntryRow(
                                    entry = entry,
                                    backdrop = backdrop,
                                    haptics = haptics,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            } else {
                listOf("Personalization", "Devices & permissions", "App").forEach { section ->
                    SettingsSectionLabel(section)
                    SettingsGroupCard(backdrop) {
                        val sectionEntries = entries.filter { it.section == section }
                        sectionEntries.forEachIndexed { index, entry ->
                            if (index > 0) SettingsDivider()
                            SettingsEntryRow(
                                entry = entry,
                                backdrop = backdrop,
                                haptics = haptics,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        // Apply button slides up when a new accent color waits to be applied.
        AnimatedVisibility(
            visible = hasPendingColor && openPanel == null,
            enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.75f, stiffness = 360f)) { it } +
                scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f)),
            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 2 } +
                scaleOut(targetScale = 0.94f, animationSpec = tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            LiquidButton(
                onClick = {
                    haptics.select()
                    AppSettings.applyTheme(context)
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 86.dp)
                    .fillMaxWidth(),
            ) {
                Text(
                    text = "Apply",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

/** Liquid glass search field built on the same glass recipe as the other pills. */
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
            letterSpacing = 1.3.sp,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
        ),
        color = HaloGold.copy(alpha = 0.85f),
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroupCard(
    backdrop: Backdrop,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    GlassCard(
        backdrop = backdrop,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier,
        content = content,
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

@Composable
private fun SettingsEntryRow(
    entry: SettingsEntry,
    backdrop: Backdrop,
    haptics: dev.neroxx08.neardrop.util.Haptics,
) {
    when (val control = entry.control) {
        is EntryControl.Open -> SettingsOpenRow(entry, haptics, control.onClick)
        is EntryControl.Toggle -> SettingsToggleRow(entry, backdrop, control)
        is EntryControl.Slider -> SettingsSliderRow(entry, backdrop, control)
    }
}

@Composable
private fun SettingsOpenRow(entry: SettingsEntry, haptics: dev.neroxx08.neardrop.util.Haptics, onClick: () -> Unit) {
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
        SettingsRowGlyph(entry.glyph)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
private fun SettingsToggleRow(entry: SettingsEntry, backdrop: Backdrop, control: EntryControl.Toggle) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsRowGlyph(entry.glyph, enabled = control.enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (control.enabled) Starlight else Starlight.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = if (control.enabled) 0.55f else 0.35f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        LiquidToggle(
            selected = { control.selected },
            onSelect = control.onSelect,
            backdrop = backdrop,
            enabled = control.enabled,
        )
    }
}

@Composable
private fun SettingsSliderRow(entry: SettingsEntry, backdrop: Backdrop, control: EntryControl.Slider) {
    val enabled = AppSettings.hapticsSupported && AppSettings.haptics
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsRowGlyph(entry.glyph, enabled = enabled)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) Starlight else Starlight.copy(alpha = 0.4f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = if (enabled) 0.55f else 0.35f),
                )
            }
            Text(
                text = when {
                    !AppSettings.hapticsSupported -> "—"
                    control.value < 0.34f -> "Light"
                    control.value < 0.67f -> "Medium"
                    else -> "Strong"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) HaloGold else Starlight.copy(alpha = 0.35f),
            )
        }
        Spacer(Modifier.height(6.dp))
        LiquidSlider(
            value = { control.value },
            onValueChange = { if (enabled) control.onValueChange(it) },
            valueRange = 0f..1f,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        )
    }
}

/** Small glyph bubble at the start of each settings row. */
@Composable
private fun SettingsRowGlyph(kind: Int, enabled: Boolean = true) {
    val accent = if (enabled) HaloGold else Starlight.copy(alpha = 0.4f)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.24f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        SettingsTileGlyph(
            kind = kind,
            color = accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Simple line glyphs for the settings rows. */
@Composable
private fun SettingsTileGlyph(kind: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (kind) {
            0 -> {
                // Appearance: two overlapping colour swatches.
                drawCircle(
                    color = color,
                    radius = s * 0.28f,
                    center = Offset(w * 0.40f, h * 0.44f),
                    style = Stroke(width = s * 0.075f),
                )
                drawCircle(
                    color = color.copy(alpha = 0.55f),
                    radius = s * 0.21f,
                    center = Offset(w * 0.62f, h * 0.60f),
                )
            }
            1 -> {
                // Send animation: four-point sparkle and a small star.
                val star = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.59f, h * 0.41f)
                    lineTo(w * 0.90f, cy)
                    lineTo(w * 0.59f, h * 0.59f)
                    lineTo(cx, h * 0.92f)
                    lineTo(w * 0.41f, h * 0.59f)
                    lineTo(w * 0.10f, cy)
                    lineTo(w * 0.41f, h * 0.41f)
                    close()
                }
                drawPath(star, color)
                drawCircle(color = color.copy(alpha = 0.6f), radius = s * 0.07f, center = Offset(w * 0.86f, h * 0.16f))
            }
            2 -> {
                // Devices: phone next to a computer screen.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.10f, h * 0.18f),
                    size = Size(w * 0.28f, h * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.07f),
                    style = stroke,
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.44f, h * 0.26f),
                    size = Size(w * 0.46f, h * 0.34f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.06f),
                    style = stroke,
                )
                drawLine(color, Offset(w * 0.67f, h * 0.60f), Offset(w * 0.67f, h * 0.78f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.52f, h * 0.80f), Offset(w * 0.82f, h * 0.80f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
            }
            3 -> {
                // Experience: three sliders.
                val ys = floatArrayOf(h * 0.26f, h * 0.50f, h * 0.74f)
                val knobs = floatArrayOf(w * 0.64f, w * 0.36f, w * 0.58f)
                for (i in 0..2) {
                    drawLine(
                        color = color.copy(alpha = 0.75f),
                        start = Offset(w * 0.10f, ys[i]),
                        end = Offset(w * 0.90f, ys[i]),
                        strokeWidth = s * 0.075f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = color, radius = s * 0.10f, center = Offset(knobs[i], ys[i]))
                }
            }
            4 -> {
                // Updates: download arrow into a tray.
                drawLine(color, Offset(cx, h * 0.12f), Offset(cx, h * 0.58f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
                val chevron = Path().apply {
                    moveTo(w * 0.28f, h * 0.40f)
                    lineTo(cx, h * 0.64f)
                    lineTo(w * 0.72f, h * 0.40f)
                }
                drawPath(chevron, color, style = stroke)
                drawLine(color, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
            }
            5 -> {
                // About: info "i" in a circle.
                drawCircle(
                    color = color,
                    radius = s * 0.40f,
                    center = Offset(cx, cy),
                    style = stroke,
                )
                drawCircle(color = color, radius = s * 0.055f, center = Offset(cx, h * 0.31f))
                drawLine(color, Offset(cx, h * 0.46f), Offset(cx, h * 0.70f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
            }
            7 -> {
                // Liquid glass: a rounded drop with a shine.
                val drop = Path().apply {
                    moveTo(cx, h * 0.08f)
                    cubicTo(w * 0.74f, h * 0.38f, w * 0.84f, h * 0.54f, w * 0.84f, h * 0.66f)
                    cubicTo(w * 0.84f, h * 0.86f, w * 0.68f, h * 0.94f, cx, h * 0.94f)
                    cubicTo(w * 0.32f, h * 0.94f, w * 0.16f, h * 0.86f, w * 0.16f, h * 0.66f)
                    cubicTo(w * 0.16f, h * 0.54f, w * 0.26f, h * 0.38f, cx, h * 0.08f)
                    close()
                }
                drawPath(drop, color, style = stroke)
                drawLine(
                    color = color.copy(alpha = 0.55f),
                    start = Offset(w * 0.34f, h * 0.62f),
                    end = Offset(w * 0.46f, h * 0.50f),
                    strokeWidth = s * 0.08f,
                    cap = StrokeCap.Round,
                )
            }
            else -> {
                // Permissions: shield with a check mark.
                val shield = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.84f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.50f)
                    cubicTo(w * 0.84f, h * 0.72f, w * 0.66f, h * 0.87f, cx, h * 0.94f)
                    cubicTo(w * 0.34f, h * 0.87f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
                    lineTo(w * 0.16f, h * 0.22f)
                    close()
                }
                drawPath(shield, color, style = stroke)
                val check = Path().apply {
                    moveTo(w * 0.34f, h * 0.48f)
                    lineTo(w * 0.46f, h * 0.61f)
                    lineTo(w * 0.68f, h * 0.37f)
                }
                drawPath(check, color, style = stroke)
            }
        }
    }
}
