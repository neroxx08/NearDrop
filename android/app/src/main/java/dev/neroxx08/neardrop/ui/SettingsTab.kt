package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings home: a clean list of five categories that open a focused sheet.
 * Personalization (Animations / Appearance), Performance (auto-detection,
 * profiles, Liquid glass slider), Motion (haptics and vibrator strength),
 * Permissions (permissions and devices) and About (version, updates and Lite mode).
 * The liquid search bar filters the categories as you type.
 */
@Composable
fun SettingsTab(
    backdrop: Backdrop,
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
    onPreviewAnimation: () -> Unit = {},
    availableUpdateVersion: String? = null,
) {
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val showPersonalization = matches(
        q,
        "Personalization",
        "animations appearance accent color spectrum rainbow hue theme colour color slider liquid glass blur lens transparency send animation speed stars suction force preview",
    )
    val showPerformance = matches(
        q,
        "Performance",
        "auto detection detect hardware device profile profiles liquid glass slider strength lag refresh rate screen",
    )
    val showMotion = matches(
        q,
        "Motion",
        "haptics vibration vibrator strength feedback touch buzz motor amplitude capabilities",
    )
    val showPermissions = matches(
        q,
        "Permissions",
        "background nfc clipboard wifi notifications battery overlay install devices phone name paired pcs pair pairing computer",
    )
    val showDevices = matches(
        q,
        "Devices",
        "phone name paired pcs pair pairing computer bluetooth",
    )
    val showAbout = matches(
        q,
        "About",
        "version update updates available what's new changelog release credits info beta automatic lite low-end mode switch",
    )
    val anything = showPersonalization || showPerformance || showMotion || showPermissions || showAbout

    fun closeAnd(action: () -> Unit) {
        keyboard?.hide()
        focus.clearFocus()
        action()
    }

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
                GlassHeader(title = "Settings", subtitle = "Make NearDrop yours.", center = true)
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

            if (showPersonalization) {
                CategoryCard(backdrop, delay = 60) {
                    SettingsOpenRow(
                        title = "Personalization",
                        subtitle = "Animations and appearance",
                        glyph = GLYPH_PERSONALIZATION,
                        haptics = haptics,
                        onClick = { closeAnd { onOpenPanel(SettingsPanel.Personalization) } },
                    )
                }
            }

            if (showPerformance) {
                CategoryCard(backdrop, delay = 80) {
                    SettingsOpenRow(
                        title = "Performance",
                        subtitle = "Auto-detection, profiles and Liquid glass slider",
                        glyph = GLYPH_PERFORMANCE,
                        haptics = haptics,
                        onClick = { closeAnd { onOpenPanel(SettingsPanel.Performance) } },
                    )
                }
            }

            if (showMotion) {
                CategoryCard(backdrop, delay = 100) {
                    SettingsOpenRow(
                        title = "Motion",
                        subtitle = if (AppSettings.hapticsSupported) {
                            "Haptics and vibrator strength"
                        } else {
                            "Haptics not supported on this phone"
                        },
                        glyph = GLYPH_MOTION,
                        haptics = haptics,
                        onClick = { closeAnd { onOpenPanel(SettingsPanel.Motion) } },
                    )
                }
            }

            if (showPermissions) {
                CategoryCard(backdrop, delay = 120) {
                    if (!q.isEmpty() && !showDevices) {
                        // Search matched a permission, keep only the Permissions row.
                    }
                    SettingsOpenRow(
                        title = "Permissions",
                        subtitle = "Background, NFC, clipboard, Wi-Fi, notifications",
                        glyph = GLYPH_PERMISSIONS,
                        haptics = haptics,
                        onClick = { closeAnd { onOpenPanel(SettingsPanel.Permissions) } },
                    )
                    if (showDevices) {
                        SettingsDivider()
                        SettingsOpenRow(
                            title = "Devices",
                            subtitle = "Phone name and paired PCs",
                            glyph = GLYPH_DEVICES,
                            haptics = haptics,
                            onClick = { closeAnd { onOpenDevices() } },
                        )
                    }
                }
            }

            if (showAbout) {
                CategoryCard(backdrop, delay = 140) {
                    SettingsOpenRow(
                        title = "About",
                        subtitle = if (availableUpdateVersion != null) {
                            "V${BuildConfig.VERSION_NAME} · Update available · $availableUpdateVersion"
                        } else {
                            "Version ${BuildConfig.VERSION_NAME} · updates and Lite mode"
                        },
                        glyph = GLYPH_ABOUT,
                        haptics = haptics,
                        dot = availableUpdateVersion != null,
                        onClick = { closeAnd { onOpenPanel(SettingsPanel.About) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    backdrop: Backdrop,
    delay: Int,
    content: @Composable () -> Unit,
) {
    Column {
        GlassCard(
            backdrop = backdrop,
            shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(vertical = 5.dp),
            modifier = Modifier.rememberEnter(delayMillis = delay),
        ) {
            content()
        }
        Spacer(Modifier.height(12.dp))
    }
}

// ---- Glyph ids for the category rows ----
private const val GLYPH_PERSONALIZATION = 1
private const val GLYPH_DEVICES = 2
private const val GLYPH_MOTION = 3
private const val GLYPH_ABOUT = 5
private const val GLYPH_PERMISSIONS = 6
private const val GLYPH_PERFORMANCE = 8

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
internal fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(Starlight.copy(alpha = 0.07f)),
    )
}

@Composable
private fun SettingsOpenRow(
    title: String,
    subtitle: String,
    glyph: Int,
    haptics: Haptics,
    onClick: () -> Unit,
    dot: Boolean = false,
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsRowGlyph(glyph)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Starlight,
                )
                if (dot) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF453A)),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (dot) Danger else Starlight.copy(alpha = 0.55f),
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

/** Small glass bubble with a line glyph at the start of a category row. */
@Composable
private fun SettingsRowGlyph(kind: Int) {
    val accent = HaloGold
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.24f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(19.dp)) {
            val w = size.width
            val h = size.height
            val s = minOf(w, h)
            val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val cx = w * 0.5f
            val cy = h * 0.5f
            when (kind) {
                GLYPH_PERSONALIZATION -> {
                    // Sparkle star and a small dot: animations and colors.
                    val star = Path().apply {
                        moveTo(cx, h * 0.08f)
                        cubicTo(w * 0.56f, h * 0.38f, w * 0.62f, h * 0.44f, w * 0.92f, cy)
                        cubicTo(w * 0.62f, h * 0.56f, w * 0.56f, h * 0.62f, cx, h * 0.92f)
                        cubicTo(w * 0.44f, h * 0.62f, w * 0.38f, h * 0.56f, w * 0.08f, cy)
                        cubicTo(w * 0.38f, h * 0.44f, w * 0.44f, h * 0.38f, cx, h * 0.08f)
                        close()
                    }
                    drawPath(star, accent, style = stroke)
                    drawCircle(accent, radius = s * 0.075f, center = Offset(w * 0.82f, h * 0.20f))
                }
                GLYPH_PERFORMANCE -> {
                    // Gauge: open arc and needle.
                    val r = s * 0.38f
                    drawArc(
                        color = accent,
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r + s * 0.06f),
                        size = Size(r * 2f, r * 2f),
                        style = stroke,
                    )
                    drawLine(
                        color = accent,
                        start = Offset(cx, cy + s * 0.04f),
                        end = Offset(w * 0.70f, h * 0.30f),
                        strokeWidth = s * 0.09f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(accent, radius = s * 0.085f, center = Offset(cx, cy + s * 0.04f))
                }
                GLYPH_MOTION -> {
                    // Vibrating phone with waves on both sides.
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.34f, h * 0.26f),
                        size = Size(w * 0.32f, h * 0.48f),
                        cornerRadius = CornerRadius(s * 0.08f),
                        style = stroke,
                    )
                    drawLine(accent, Offset(w * 0.07f, h * 0.38f), Offset(w * 0.07f, h * 0.62f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.17f, h * 0.30f), Offset(w * 0.17f, h * 0.70f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.93f, h * 0.38f), Offset(w * 0.93f, h * 0.62f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.83f, h * 0.30f), Offset(w * 0.83f, h * 0.70f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
                }
                GLYPH_DEVICES -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.10f, h * 0.18f),
                        size = Size(w * 0.28f, h * 0.56f),
                        cornerRadius = CornerRadius(s * 0.07f),
                        style = stroke,
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.44f, h * 0.26f),
                        size = Size(w * 0.46f, h * 0.34f),
                        cornerRadius = CornerRadius(s * 0.06f),
                        style = stroke,
                    )
                    drawLine(accent, Offset(w * 0.67f, h * 0.60f), Offset(w * 0.67f, h * 0.78f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.52f, h * 0.80f), Offset(w * 0.82f, h * 0.80f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                }
                GLYPH_ABOUT -> {
                    drawCircle(color = accent, radius = s * 0.40f, center = Offset(cx, cy), style = stroke)
                    drawCircle(color = accent, radius = s * 0.055f, center = Offset(cx, h * 0.31f))
                    drawLine(accent, Offset(cx, h * 0.46f), Offset(cx, h * 0.70f), strokeWidth = s * 0.085f, cap = StrokeCap.Round)
                }
                GLYPH_PERMISSIONS -> {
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
                else -> {
                    drawCircle(color = accent, radius = s * 0.40f, center = Offset(cx, cy), style = stroke)
                }
            }
        }
    }
}
