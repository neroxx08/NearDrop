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
import dev.neroxx08.neardrop.ui.theme.hsvColor
import dev.neroxx08.neardrop.util.Haptics
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

/**
 * Accent color selector shared by Settings and Setup: a liquid glass spectrum
 * panel with a round glass lens that slides over it. Any hue can be picked and
 * the color applies right away; [onHueChange] receives `save = true` once at
 * the end of a drag or on a tap so the choice is written to disk.
 */
@Composable
fun AccentColorPicker(
    hue: Float,
    onHueChange: (hue: Float, save: Boolean) -> Unit,
    backdrop: Backdrop,
    haptics: Haptics,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val selected = AppTheme.fromHue(hue)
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
        Spacer(Modifier.height(12.dp))
        LiquidColorSlider(
            hue = hue,
            onHueChange = onHueChange,
            backdrop = backdrop,
            haptics = haptics,
        )
    }
}

/**
 * Full-spectrum color panel drawn as a capsule gradient, with a round liquid
 * glass lens that magnifies the color under it. The panel is as thin as the
 * lens. Drag the lens or tap the spectrum to pick any hue right away.
 */
@Composable
private fun LiquidColorSlider(
    hue: Float,
    onHueChange: (hue: Float, save: Boolean) -> Unit,
    backdrop: Backdrop,
    haptics: Haptics,
    modifier: Modifier = Modifier,
) {
    val glassEnabled = AppSettings.liquidGlass
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val panelBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()
    val latestOnHueChange by rememberUpdatedState(onHueChange)
    val latestHue by rememberUpdatedState(hue)
    val latestHaptics by rememberUpdatedState(haptics)

    var currentHue by remember { mutableFloatStateOf(AppTheme.normalizeHue(hue)) }
    var tickStep by remember { mutableFloatStateOf(currentHue / 30f) }
    var travelPx by remember { mutableFloatStateOf(1f) }
    var lensRadiusPx by remember { mutableFloatStateOf(1f) }

    val damped = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = AppTheme.normalizeHue(hue),
            valueRange = 0f..360f,
            visibilityThreshold = 0.01f,
            initialScale = 1f,
            pressedScale = 1.12f,
            onDragStarted = {},
            onDragStopped = {
                val finalHue = AppTheme.normalizeHue(targetValue)
                currentHue = finalHue
                latestHaptics.select()
                latestOnHueChange(finalHue, true)
            },
            onDrag = { _, dragAmount ->
                val travel = travelPx.fastCoerceIn(1f, Float.MAX_VALUE)
                val direction = if (isLtr) 1f else -1f
                val next = (targetValue + dragAmount.x / travel * 360f * direction)
                    .fastCoerceIn(0f, 360f)
                updateValue(next)
                currentHue = next
                latestOnHueChange(next, false)
                val step = (next / 30f).toInt()
                if (step != tickStep.toInt()) {
                    tickStep = step.toFloat()
                    latestHaptics.tick()

                }
            },
        )
    }
    LaunchedEffect(damped) {
        snapshotFlow { latestHue }
            .collectLatest { rawHue ->
                val target = AppTheme.normalizeHue(rawHue).fastCoerceIn(0f, 360f)
                if (abs(target - currentHue) > 0.05f) {
                    currentHue = target
                    tickStep = target / 30f
                    damped.animateToValue(target)
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val lensRadius = with(density) { 24.dp.toPx() }
        val travel = (constraints.maxWidth - 2f * lensRadius).coerceAtLeast(1f)
        if (lensRadiusPx != lensRadius) lensRadiusPx = lensRadius
        if (travelPx != travel) travelPx = travel

        // Spectrum panel: the panel is as tall as the lens, and the hue stops
        // line up with where the lens center sits for that hue.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .layerBackdrop(panelBackdrop)
                .clip(Capsule())
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val r = lensRadiusPx
                    val t = (w - 2f * r).coerceAtLeast(1f)
                    val stops = (0..36).map { i ->
                        val deg = i * 10f
                        val x = r + t * (deg / 360f)
                        (x / w).coerceIn(0f, 1f) to hsvColor(deg, 0.72f, 0.95f)
                    }
                    val first = hsvColor(0f, 0.72f, 0.95f)
                    val colorStops = buildList {
                        if (stops.first().first > 0f) add(0f to first)
                        addAll(stops)
                        if (stops.last().first < 1f) add(1f to first)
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
                    // Soft glass sheen over the spectrum.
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
                .pointerInput(animationScope) {
                    detectTapGestures { position ->
                        val travelNow = travelPx.fastCoerceIn(1f, Float.MAX_VALUE)
                        val raw = (position.x - lensRadiusPx) / travelNow
                        val frac = if (isLtr) raw else 1f - raw
                        val target = (frac.fastCoerceIn(0f, 1f) * 360f)
                        currentHue = target
                        tickStep = target / 30f
                        damped.animateToValue(target)
                        latestHaptics.select()
                        latestOnHueChange(target, true)
                    }
                },
        )

        // Round liquid glass lens, as tall as the panel, that slides over it.
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val progress = (damped.value / 360f).fastCoerceIn(0f, 1f)
                    translationX = lensRadiusPx + travelPx * progress - size.width / 2f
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
                                drawCircle(color = hsvColor(currentHue, 0.72f, 0.95f))
                            }
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    },
                )
                .size(48.dp),
        )
    }
}
