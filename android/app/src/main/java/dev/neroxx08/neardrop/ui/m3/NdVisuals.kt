package dev.neroxx08.neardrop.ui.m3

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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import dev.neroxx08.neardrop.data.AppSettings
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One-shot entrance animation: fades in while sliding up and gently popping
 * from [startScale] to 1. Use [delayMillis] to stagger a list of blocks.
 */
@Composable
fun Modifier.rememberEnter(
    delayMillis: Int = 0,
    slide: Dp = 16.dp,
    startScale: Float = 0.96f,
    fromX: Dp = 0.dp,
): Modifier {
    val calm = AppSettings.reduceMotion
    val effectiveDelay = if (calm) 0 else delayMillis
    val effectiveSlide = if (calm) 0.dp else slide
    val effectiveScale = if (calm) 1f else startScale
    val effectiveFromX = if (calm) 0.dp else fromX
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(effectiveDelay) {
        if (effectiveDelay > 0) delay(effectiveDelay.toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 360f,
            visibilityThreshold = 0.001f,
        ),
        label = "enter",
    )
    return graphicsLayer {
        val p = progress.coerceIn(0f, 1.15f)
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * effectiveSlide.toPx()
        translationX = (1f - p) * effectiveFromX.toPx()
        val s = effectiveScale + (1f - effectiveScale) * p
        scaleX = s
        scaleY = s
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
    Canvas(modifier.size(size + 10.dp)) {
        val s = this.size.minDimension
        val c = center
        val t = if (AppSettings.reduceMotion) 0f else time.value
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

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Canvas(modifier.size(size + 8.dp)) {
        drawCircle(color.copy(alpha = 0.22f), radius = this.size.minDimension / 2f)
        drawCircle(color, radius = size.toPx() / 2f)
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

/** Radar-like icon: a core dot and rings that pulse outward. */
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
            drawLine(color, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.88f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.30f, h * 0.88f), Offset(w * 0.70f, h * 0.88f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.24f, h * 0.08f),
                size = Size(w * 0.52f, h * 0.84f),
                cornerRadius = CornerRadius(w * 0.12f),
                style = stroke,
            )
            drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.80f))
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "—"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun formatRelativeTime(atMs: Long): String {
    if (atMs <= 0L) return ""
    val diff = System.currentTimeMillis() - atMs
    return when {
        diff < 45_000 -> "just now"
        diff < 3_600_000 -> "${(diff / 60_000).coerceAtLeast(1)} min ago"
        diff < 86_400_000 -> "${diff / 3_600_000} h ago"
        else -> "${diff / 86_400_000} d ago"
    }
}

fun formatDuration(ms: Long): String {
    val seconds = (ms / 1000.0).coerceAtLeast(0.0)
    if (seconds < 60) return String.format(Locale.US, "%.1fs", seconds)
    val minutes = (seconds / 60).toInt()
    return "${minutes}m ${(seconds % 60).roundToInt()}s"
}
