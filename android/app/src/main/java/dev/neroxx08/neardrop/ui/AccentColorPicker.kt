package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.DampedDragAnimation
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.Haptics
import kotlinx.coroutines.flow.collectLatest

/**
 * Accent color selector shared by Settings and Setup: a liquid glass panel
 * filled with the palette and a round glass lens that slides over it. Picking
 * a color never changes the active theme by itself; the caller saves it for
 * the next app start.
 */
@Composable
fun AccentColorPicker(
    selected: AppTheme,
    onSelect: (AppTheme) -> Unit,
    backdrop: Backdrop,
    haptics: Haptics,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val themes = AppTheme.entries
    val selectedIndex = themes.indexOf(selected).coerceIn(0, themes.lastIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    Column(
        modifier = modifier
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
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .drawBehind {
                            drawRect(
                                brush = Brush.linearGradient(
                                    listOf(selected.tabAccent, selected.buttonTint),
                                ),
                            )
                        },
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = selected.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = HaloGold,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        LiquidColorSlider(
            selectedIndex = selectedIndex,
            onSelectIndex = { index ->
                val theme = themes.getOrNull(index) ?: return@LiquidColorSlider
                if (theme != selected) {
                    currentOnSelect(theme)
                }
            },
            backdrop = backdrop,
            haptics = haptics,
        )
        Spacer(Modifier.height(10.dp))
        val saved = AppSettings.nextTheme
        Text(
            text = if (saved != AppSettings.theme) {
                "Restart NearDrop to use ${saved.label}."
            } else {
                "${AppSettings.theme.label} is active."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (saved != AppSettings.theme) HaloGold else Starlight.copy(alpha = 0.45f),
        )
    }
}

/**
 * Horizontal color panel drawn as a capsule gradient, with a round liquid
 * glass lens that magnifies the color under it. Drag the lens or tap a color
 * to snap it to the nearest stop.
 */
@Composable
private fun LiquidColorSlider(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    backdrop: Backdrop,
    haptics: Haptics,
    modifier: Modifier = Modifier,
) {
    val themes = AppTheme.entries
    val lastIndex = themes.lastIndex
    val glassEnabled = AppSettings.liquidGlass
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val panelBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()
    val latestOnSelect by rememberUpdatedState(onSelectIndex)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestHaptics by rememberUpdatedState(haptics)

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    var travelPx by remember { mutableFloatStateOf(1f) }
    var lensRadiusPx by remember { mutableFloatStateOf(1f) }

    val damped = remember(animationScope, lastIndex) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = currentIndex.toFloat(),
            valueRange = 0f..lastIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.12f,
            onDragStarted = {},
            onDragStopped = {
                val target = targetValue.fastRoundToInt().fastCoerceIn(0, lastIndex)
                val changed = target != currentIndex
                currentIndex = target
                animateToValue(target.toFloat())
                if (changed) {
                    latestHaptics.select()
                    latestOnSelect(target)
                }
            },
            onDrag = { _, dragAmount ->
                val travel = travelPx.fastCoerceIn(1f, Float.MAX_VALUE)
                val delta = dragAmount.x / travel * lastIndex * if (isLtr) 1f else -1f
                val next = (targetValue + delta).fastCoerceIn(0f, lastIndex.toFloat())
                updateValue(next)
                val near = next.fastRoundToInt().fastCoerceIn(0, lastIndex)
                if (near != currentIndex) {
                    currentIndex = near
                    latestHaptics.select()
                    latestOnSelect(near)
                }
            },
        )
    }
    LaunchedEffect(damped, lastIndex) {
        snapshotFlow { latestSelectedIndex }
            .collectLatest { rawIndex ->
                val index = rawIndex.fastCoerceIn(0, lastIndex)
                if (currentIndex != index || damped.targetValue.fastRoundToInt() != index) {
                    currentIndex = index
                    damped.animateToValue(index.toFloat())
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val lensRadius = with(density) { 24.dp.toPx() }
        val travel = (constraints.maxWidth - 2f * lensRadius).coerceAtLeast(1f)
        if (lensRadiusPx != lensRadius) lensRadiusPx = lensRadius
        if (travelPx != travel) travelPx = travel

        // Color panel: palette stops line up with where the lens center stops.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .layerBackdrop(panelBackdrop)
                .clip(Capsule())
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val r = lensRadiusPx
                    val t = (w - 2f * r).coerceAtLeast(1f)
                    val stops = themes.mapIndexed { index, theme ->
                        val x = r + t * index / lastIndex.toFloat()
                        (x / w).coerceIn(0f, 1f) to theme.tabAccent
                    }
                    val colorStops = buildList {
                        if (stops.first().first > 0f) add(0f to themes.first().tabAccent)
                        addAll(stops)
                        if (stops.last().first < 1f) add(1f to themes.last().tabAccent)
                    }.toTypedArray()
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colorStops = colorStops,
                            startX = 0f,
                            endX = w,
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f),
                    )
                    // Soft glass sheen over the colors.
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.18f),
                            ),
                            startY = 0f,
                            endY = h,
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f),
                    )
                }
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = Capsule(),
                )
                .pointerInput(animationScope, lastIndex) {
                    detectTapGestures { position ->
                        val frac = if (isLtr) {
                            (position.x - lensRadiusPx) / travelPx.fastCoerceIn(1f, Float.MAX_VALUE)
                        } else {
                            1f - (position.x - lensRadiusPx) / travelPx.fastCoerceIn(1f, Float.MAX_VALUE)
                        }
                        val target = (frac.fastCoerceIn(0f, 1f) * lastIndex)
                            .fastRoundToInt()
                            .fastCoerceIn(0, lastIndex)
                        val changed = target != currentIndex
                        currentIndex = target
                        damped.animateToValue(target.toFloat())
                        if (changed) {
                            latestHaptics.select()
                            latestOnSelect(target)
                        }
                    }
                },
        )

        // Round liquid glass lens that slides over the panel.
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val progress = if (lastIndex > 0) {
                        damped.value / lastIndex.toFloat()
                    } else {
                        0f
                    }
                    translationX = lensRadiusPx + travelPx * progress.fastCoerceIn(0f, 1f) - size.width / 2f
                }
                .then(damped.modifier)
                .then(
                    if (glassEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = rememberCombinedBackdrop(
                                backdrop,
                                rememberBackdrop(panelBackdrop) { drawBackdrop ->
                                    val progress = damped.pressProgress
                                    val magnification = lerp(1.10f, 1.30f, progress)
                                    scale(magnification, magnification) { drawBackdrop() }
                                },
                            ),
                            shape = { CircleShape },
                            effects = {
                                val progress = damped.pressProgress
                                blur(2f.dp.toPx() * (1f - progress))
                                lens(
                                    14f.dp.toPx() * (0.45f + 0.55f * progress),
                                    16f.dp.toPx() * (0.45f + 0.55f * progress),
                                    chromaticAberration = true,
                                )
                            },
                            highlight = {
                                val progress = damped.pressProgress
                                Highlight.Default.copy(alpha = lerp(0.65f, 1f, progress))
                            },
                            shadow = {
                                Shadow(
                                    radius = 8f.dp,
                                    color = Color.Black.copy(alpha = 0.28f),
                                )
                            },
                            innerShadow = {
                                val progress = damped.pressProgress
                                InnerShadow(
                                    radius = 8f.dp * progress,
                                    alpha = progress,
                                )
                            },
                            layerBlock = {
                                scaleX = damped.scaleX
                                scaleY = damped.scaleY
                                val velocity = damped.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            },
                            onDrawSurface = {
                                val progress = damped.pressProgress
                                drawRect(
                                    Color.White.copy(alpha = lerp(0.14f, 0.05f, progress)),
                                )
                            },
                        )
                    } else {
                        Modifier
                            .drawBehind {
                                drawCircle(color = themes[selectedIndex].tabAccent)
                            }
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    },
                )
                .size(48.dp),
        )
    }
}
