package dev.neroxx08.neardrop.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.theme.Night
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Slow soft colour clouds drifting behind every screen. They are drawn inside
 * the glass backdrop, so blurred and lensed glass surfaces pick them up and
 * look like real liquid instead of flat dark panels.
 */
@Composable
fun AmbientAura(modifier: Modifier = Modifier) {
    val dark = AppSettings.isDark
    val theme = AppSettings.theme
    val c1 = theme.tabAccent
    val c2 = theme.accent2
    val c3 = theme.buttonTint
    val c4 = if (dark) Color(0xFFE9B8FF) else Color(0xFFFFB38A)
    val transition = rememberInfiniteTransition(label = "aura")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 48000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aura-time",
    )
    val twinkle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aura-twinkle",
    )
    val stars = remember {
        val rnd = Random(412)
        List(20) { Triple(rnd.nextFloat(), rnd.nextFloat() * 0.72f, rnd.nextFloat()) }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = time.value
        fun orb(cx: Float, cy: Float, r: Float, color: Color, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = alpha),
                        color.copy(alpha = alpha * 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r,
                ),
                radius = r,
                center = Offset(cx, cy),
            )
        }
        orb(
            cx = w * (0.16f + 0.12f * sin(2f * PI.toFloat() * (t + 0.05f))),
            cy = h * (0.13f + 0.05f * cos(2f * PI.toFloat() * (t + 0.15f))),
            r = w * 0.72f,
            color = c1,
            alpha = if (dark) 0.26f else 0.40f,
        )
        orb(
            cx = w * (0.88f + 0.10f * sin(2f * PI.toFloat() * (t * 0.8f + 0.45f))),
            cy = h * (0.40f + 0.09f * cos(2f * PI.toFloat() * (t * 0.9f + 0.2f))),
            r = w * 0.62f,
            color = c2,
            alpha = if (dark) 0.20f else 0.32f,
        )
        orb(
            cx = w * (0.34f + 0.16f * sin(2f * PI.toFloat() * (t * 0.7f + 0.7f))),
            cy = h * (0.80f + 0.07f * cos(2f * PI.toFloat() * (t * 0.6f + 0.5f))),
            r = w * 0.70f,
            color = c3,
            alpha = if (dark) 0.20f else 0.26f,
        )
        orb(
            cx = w * (0.72f + 0.12f * sin(2f * PI.toFloat() * (t * 0.55f + 0.9f))),
            cy = h * (0.05f + 0.04f * cos(2f * PI.toFloat() * (t * 0.5f + 0.3f))),
            r = w * 0.50f,
            color = c4,
            alpha = if (dark) 0.10f else 0.18f,
        )
        // Twinkling specks, mostly near the top like far stars.
        val tw = twinkle.value
        val specColor = if (dark) Color.White else theme.tabAccentLight
        stars.forEachIndexed { index, star ->
            val pulse = 0.5f + 0.5f * sin(2f * PI.toFloat() * (tw + star.third))
            val alpha = (0.10f + 0.45f * pulse) * if (dark) 1f else 0.55f
            val radius = w * (0.0024f + 0.0016f * (index % 3)) * (1f + 0.3f * pulse)
            drawCircle(
                color = specColor.copy(alpha = alpha),
                radius = radius,
                center = Offset(star.first * w, star.second * h),
            )
        }
    }
}

/**
 * Opaque animated surface for full-screen overlays that must cover what is
 * underneath (Send flow, Devices, Setup, What's new).
 */
@Composable
fun AuraSurface(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Night)) {
        // Dark mode keeps a flat black background; the aura only shows in light mode.
        if (!AppSettings.isDark) AmbientAura(Modifier.fillMaxSize())
        content()
    }
}

/**
 * One-shot entrance animation: fades in while sliding up and gently popping
 * from [startScale] to 1. Use [delayMillis] to stagger a list of blocks.
 */
@Composable
fun Modifier.rememberEnter(
    delayMillis: Int = 0,
    slide: Dp = 20.dp,
    startScale: Float = 0.95f,
    fromX: Dp = 0.dp,
): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 320f,
            visibilityThreshold = 0.001f,
        ),
        label = "enter",
    )
    return graphicsLayer {
        val p = progress.coerceIn(0f, 1.15f)
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * slide.toPx()
        translationX = (1f - p) * fromX.toPx()
        val s = startScale + (1f - startScale) * p
        scaleX = s
        scaleY = s
    }
}

/** Status dot with a soft ring pulsing outward, used for live states. */
@Composable
fun PulsingDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp, active: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "pulse-dot")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse-dot-time",
    )
    Canvas(modifier) {
        val s = this.size.minDimension
        val c = center
        val t = time.value
        if (active) {
            for (ring in 0..1) {
                val wave = (t + ring * 0.5f) % 1f
                drawCircle(
                    color = color.copy(alpha = 0.42f * (1f - wave)),
                    radius = s * (0.22f + 0.28f * wave),
                    center = c,
                    style = Stroke(width = s * 0.07f),
                )
            }
        }
        drawCircle(color.copy(alpha = 0.22f), radius = s * 0.48f)
        drawCircle(color, radius = size.toPx() * 0.5f)
    }
}

/** Three dots that ripple while something loads or scans. */
@Composable
fun RippleDots(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ripple-dots")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple-dots-time",
    )
    Canvas(modifier) {
        val t = time.value
        val s = size.height
        val r = s * 0.16f
        for (i in 0..2) {
            val phase = (t + i * 0.16f) % 1f
            val wave = (sin(phase * 2f * PI.toFloat()) + 1f) / 2f
            val cx = s * 0.3f + i * s * 0.55f
            drawCircle(
                color = color.copy(alpha = 0.25f + 0.75f * wave),
                radius = r * (0.75f + 0.35f * wave),
                center = Offset(cx, s * 0.5f),
            )
        }
    }
}

/** Radar-like icon: a core dot and rings that pulse out while scanning. */
@Composable
fun RadarGlyph(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar-time",
    )
    Canvas(modifier) {
        val s = size.minDimension
        if (s <= 0f) return@Canvas
        val c = center
        val stroke = Stroke(width = s * 0.065f, cap = StrokeCap.Round)
        drawCircle(color = color.copy(alpha = 0.20f), radius = s * 0.42f, center = c)
        if (active) {
            val t = time.value
            repeat(3) { ring ->
                val wave = (t + ring / 3f) % 1f
                drawCircle(
                    color = color.copy(alpha = (1f - wave) * 0.75f),
                    radius = s * (0.10f + 0.36f * wave),
                    center = c,
                    style = stroke,
                )
            }
        } else {
            drawCircle(
                color = color.copy(alpha = 0.45f),
                radius = s * 0.32f,
                center = c,
                style = stroke,
            )
        }
        drawCircle(color = color, radius = s * 0.10f, center = c)
    }
}

/** Tiny PC screen (kind 0) or phone (kind 1) glyph for device rows and tabs. */
@Composable
fun DeviceKindGlyph(kind: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        if (kind == 0) {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.08f, h * 0.12f),
                size = Size(w * 0.84f, h * 0.58f),
                cornerRadius = CornerRadius(w * 0.12f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(w * 0.5f, h * 0.70f),
                end = Offset(w * 0.5f, h * 0.88f),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(w * 0.30f, h * 0.88f),
                end = Offset(w * 0.70f, h * 0.88f),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round,
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.24f, h * 0.08f),
                size = Size(w * 0.52f, h * 0.84f),
                cornerRadius = CornerRadius(w * 0.12f),
                style = stroke,
            )
            drawCircle(
                color = color,
                radius = w * 0.045f,
                center = Offset(w * 0.5f, h * 0.80f),
            )
        }
    }
}

/** Small springy press scale for clickable rows. */
@Composable
fun rememberPressScale(pressed: Boolean): Float {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press-scale",
    )
    return scale
}
