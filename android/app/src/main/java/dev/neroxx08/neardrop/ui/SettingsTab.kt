package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.delay

private class SettingsTileData(
    val title: String,
    val subtitle: String,
    val glyph: Int,
    val onClick: () -> Unit,
)

/**
 * Settings home: a grid of square tiles, two per row. Each tile opens its own
 * sheet (or the Devices screen). New tiles can be added to the list below and
 * they fall into the same grid.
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
            GlassHeader(title = "Settings", subtitle = "Simple, clean, yours.")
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
            )
            tiles.chunked(2).forEachIndexed { rowIndex, rowTiles ->
                if (rowIndex > 0) Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowTiles.forEachIndexed { columnIndex, tile ->
                        AnimatedSettingsTile(
                            index = rowIndex * 2 + columnIndex,
                            tile = tile,
                            backdrop = backdrop,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics.click()
                                tile.onClick()
                            },
                        )
                    }
                }
            }
        }

        if (hasPendingColor && openPanel == null) {
            LiquidButton(
                onClick = {
                    haptics.select()
                    AppSettings.applyTheme(context)
                },
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
        delay(index * 42L)
        shown = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "tile-alpha",
    )
    val slide by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
        label = "tile-slide",
    )
    val pop by animateFloatAsState(
        targetValue = if (shown) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 320f),
        label = "tile-pop",
    )
    SettingsTile(
        tile = tile,
        backdrop = backdrop,
        modifier = modifier
            .graphicsLayer {
                translationY = slide * 34.dp.toPx()
                this.alpha = alpha
                scaleX = pop
                scaleY = pop
            }
            .aspectRatio(1f),
        onClick = onClick,
    )
}

/** Square glass tile of the Settings grid: glyph on top, title and hint below. */
@Composable
private fun SettingsTile(
    tile: SettingsTileData,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        backdrop = backdrop,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(HaloGold.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                SettingsTileGlyph(
                    kind = tile.glyph,
                    color = HaloGold,
                    modifier = Modifier.size(22.dp),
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
            else -> {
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
        }
    }
}
