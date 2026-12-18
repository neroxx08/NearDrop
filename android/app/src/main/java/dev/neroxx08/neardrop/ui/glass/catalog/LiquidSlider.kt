package dev.neroxx08.neardrop.ui.glass.catalog

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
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
import dev.neroxx08.neardrop.ui.theme.TabAccent
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Copied from AndroidLiquidGlass (kmp branch), catalog/components/LiquidSlider.kt.
// Changes: light/dark follows the app Mode setting, the accent follows the app
// theme, a flat knob is drawn when Liquid glass is off, an optional step
// count snaps the knob to fixed stops, and the knob stretches toward the pull
// direction while dragged, then wobbles back with a spring.
@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    steps: Int = 0
) {
    fun snap(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange)
        if (steps <= 0) return clamped
        val span = valueRange.endInclusive - valueRange.start
        if (span <= 0f) return valueRange.start
        val stepSize = span / steps
        val index = ((clamped - valueRange.start) / stepSize).roundToInt().coerceIn(0, steps)
        return valueRange.start + index * stepSize
    }
    val glassEnabled = AppSettings.liquidGlass
    val isLightTheme = !AppSettings.isDark
    val accentColor = TabAccent
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.2f)
        else Color(0xFF787880).copy(0.36f)

    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }
        val dragRaw = remember { mutableFloatStateOf(valueRange.start) }
        // Signed stretch of the knob: -1 = pulled left, +1 = pulled right.
        val stretch = remember { Animatable(0f) }
        val pullSpring = remember { spring<Float>(dampingRatio = 0.60f, stiffness = 900f) }
        val releaseSpring = remember { spring<Float>(dampingRatio = 0.30f, stiffness = 230f) }
        val latestValue by rememberUpdatedState(value)
        // No value() read during composition: drags must not recompose the slider
        // (that would rebuild its glass effects on every frame).
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = valueRange.start,
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {
                    dragRaw.floatValue = latestValue()
                    animationScope.launch { stretch.snapTo(0f) }
                },
                onDragStopped = {
                    if (didDrag) {
                        onValueChange(snap(dragRaw.floatValue))
                    }
                    didDrag = false
                    animationScope.launch { stretch.animateTo(0f, releaseSpring) }
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag) {
                        didDrag = dragAmount.x != 0f
                    }
                    val delta =
                        (valueRange.endInclusive - valueRange.start) * (dragAmount.x / trackWidth)
                    val raw = if (isLtr) dragRaw.floatValue + delta else dragRaw.floatValue - delta
                    dragRaw.floatValue = raw.coerceIn(valueRange)
                    onValueChange(snap(dragRaw.floatValue))
                    // Pull physics: the faster the finger moves, the more the knob stretches.
                    val pull =
                        (dragAmount.x / trackWidth.coerceAtLeast(1) * 20f).coerceIn(-1f, 1f)
                    animationScope.launch { stretch.animateTo(pull, pullSpring) }
                }
            )
        }
        LaunchedEffect(dampedDragAnimation) {
            var first = true
            snapshotFlow { latestValue() }
                .collectLatest { raw ->
                    val value = raw.coerceIn(valueRange)
                    if (first) {
                        first = false
                        dampedDragAnimation.snapToValue(value)
                    } else if (abs(dampedDragAnimation.targetValue - value) > 0.0005f) {
                        dampedDragAnimation.updateValue(value)
                    }
                }
        }
        Box(Modifier.layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(trackColor)
                    .pointerInput(animationScope) {
                        detectTapGestures { position ->
                            val delta = (valueRange.endInclusive - valueRange.start) * (position.x / trackWidth)
                            val targetValue =
                                (if (isLtr) valueRange.start + delta
                                else valueRange.endInclusive - delta)
                                    .coerceIn(valueRange)
                            val snapped = snap(targetValue)
                            dampedDragAnimation.animateToValue(snapped)
                            onValueChange(snapped)
                        }
                    }
                    .height(6f.dp)
                    .fillMaxWidth()
            )

            Box(
                Modifier
                    .clip(Capsule())
                    .background(accentColor)
                    .height(6f.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                        layout(width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                            .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) * if (isLtr) 1f else -1f
                    // Elastic taffy stretch: anchored on the back edge and stretched
                    // toward the finger, thinner in the middle, like pulling a drop.
                    val pull = stretch.value.coerceIn(-1f, 1f)
                    val pullAmount = abs(pull)
                    transformOrigin = TransformOrigin(if (pull >= 0f) 0f else 1f, 0.5f)
                    val dragStretchX = 1f + 0.55f * pullAmount
                    val dragStretchY = 1f - 0.24f * pullAmount
                    scaleX = dragStretchX
                    scaleY = dragStretchY
                }
                .then(dampedDragAnimation.modifier)
                .then(
                    if (glassEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = rememberCombinedBackdrop(
                                backdrop,
                                rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                    val progress = dampedDragAnimation.pressProgress
                                    val scaleX = lerp(2f / 3f, 1f, progress)
                                    val scaleY = lerp(0f, 1f, progress)
                                    scale(scaleX, scaleY) {
                                        drawBackdrop()
                                    }
                                }
                            ),
                            shape = { Capsule() },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                blur(8f.dp.toPx() * (1f - progress))
                                lens(
                                    10f.dp.toPx() * progress,
                                    14f.dp.toPx() * progress,
                                    chromaticAberration = true
                                )
                            },
                            highlight = {
                                val progress = dampedDragAnimation.pressProgress
                                Highlight.Ambient.copy(
                                    width = Highlight.Ambient.width / 1.5f,
                                    blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                    alpha = progress
                                )
                            },
                            shadow = {
                                Shadow(
                                    radius = 4f.dp,
                                    color = Color.Black.copy(alpha = 0.05f)
                                )
                            },
                            innerShadow = {
                                val progress = dampedDragAnimation.pressProgress
                                InnerShadow(
                                    radius = 4f.dp * progress,
                                    alpha = progress
                                )
                            },
                            layerBlock = {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                drawRect(Color.White.copy(alpha = 1f - progress))
                            }
                        )
                    } else {
                        Modifier.background(
                            if (isLightTheme) Color(0xFF1C1C1E) else Color.White,
                            Capsule()
                        )
                    }
                )
                .size(40f.dp, 24f.dp)
        )
    }
}
