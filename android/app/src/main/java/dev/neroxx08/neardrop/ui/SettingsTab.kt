package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassHeader
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private class SettingsTileData(
    val title: String,
    val subtitle: String,
    val glyph: Int,
    val onClick: () -> Unit,
)

/**
 * Settings home: a grid of square liquid glass tiles, two per row. Each tile
 * opens its own sheet (or the Devices screen). New tiles can be added to the
 * list below and they fall into the same grid.
 */
@Composable
fun SettingsTab(
    backdrop: Backdrop,
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val hasPendingColor = AppSettings.theme != AppSettings.appliedTheme

    DisposableEffect(Unit) {
        onDispose { AppSettings.cancelThemePreview() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp, bottom = 128.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                GlassHeader(title = "Settings", subtitle = "Simple, clean, yours.")
            }
            Spacer(Modifier.height(18.dp))

            val tiles = listOf(
                SettingsTileData("Appearance", "Color, mode, background", 0) {
                    onOpenPanel(SettingsPanel.Appearance)
                },
                SettingsTileData("Send animation", "Speed, stars, suction", 1) {
                    onOpenPanel(SettingsPanel.Animation)
                },
                SettingsTileData("Devices", "Phone name and paired PCs", 2) {
                    onOpenDevices()
                },
                SettingsTileData("Experience", "120 Hz and haptics", 3) {
                    onOpenPanel(SettingsPanel.Experience)
                },
                SettingsTileData("Updates", "Updates and what's new", 4) {
                    onOpenPanel(SettingsPanel.Updates)
                },
                SettingsTileData("About", "Version, credits and setup", 5) {
                    onOpenPanel(SettingsPanel.About)
                },
                SettingsTileData("Permissions", "Background, NFC, clipboard, Wi-Fi", 6) {
                    onOpenPanel(SettingsPanel.Permissions)
                },
            )
            tiles.chunked(2).forEachIndexed { rowIndex, rowTiles ->
                if (rowIndex > 0) Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowTiles.forEachIndexed { columnIndex, tile ->
                        val index = rowIndex * 2 + columnIndex
                        AnimatedSettingsTile(
                            index = index,
                            tile = tile,
                            backdrop = backdrop,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics.click()
                                tile.onClick()
                            },
                        )
                    }
                    if (rowTiles.size == 1) {
                        // Keep a lone last tile half-width so the grid stays even.
                        Spacer(Modifier.weight(1f))
                    }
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

/** Grid tile that fades and pops up in a short stagger when Settings opens. */
@Composable
private fun AnimatedSettingsTile(
    index: Int,
    tile: SettingsTileData,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        shown = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "tile-alpha",
    )
    val slide by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "tile-slide",
    )
    val pop by animateFloatAsState(
        targetValue = if (shown) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 300f),
        label = "tile-pop",
    )
    SettingsTile(
        tile = tile,
        index = index,
        backdrop = backdrop,
        modifier = modifier
            .graphicsLayer {
                translationY = slide * 38.dp.toPx()
                this.alpha = alpha
                val s = pop * (1f - 0.04f * slide)
                scaleX = s
                scaleY = s
            }
            .aspectRatio(1.16f),
        onClick = onClick,
    )
}

/** Square liquid glass tile: breathing glyph bubble, title and hint. */
@Composable
private fun SettingsTile(
    tile: SettingsTileData,
    index: Int,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = tileAccent(index)
    val transition = rememberInfiniteTransition(label = "tile-breathe-$index")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4600 + index * 260, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "tile-breathe-time-$index",
    )
    GlassCard(
        backdrop = backdrop,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Soft light cloud behind the glyph and a second one in the corner.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * time.value)
                val a = 0.20f + 0.14f * wave
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = a), accent.copy(alpha = a * 0.35f), Color.Transparent),
                        center = Offset(w * 0.18f, h * 0.18f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.18f, h * 0.18f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.10f + 0.06f * (1f - wave)), Color.Transparent),
                        center = Offset(w * 0.90f, h * 0.86f),
                        radius = w * 0.60f,
                    ),
                    radius = w * 0.60f,
                    center = Offset(w * 0.90f, h * 0.86f),
                )
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val float = sin(2f * PI.toFloat() * (time.value + index * 0.13f))
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .graphicsLayer {
                            translationY = float * 2.5.dp.toPx()
                            val s = 1f + 0.045f * float
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.30f),
                                    accent.copy(alpha = 0.08f),
                                ),
                            ),
                        )
                        .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsTileGlyph(
                        kind = tile.glyph,
                        color = accent,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Column {
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Starlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tile.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.55f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun tileAccent(index: Int): Color = when (index % 3) {
    0 -> TabAccent
    1 -> HaloGold
    else -> HaloBlue
}

/** Simple line glyphs for the Settings tiles. */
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
