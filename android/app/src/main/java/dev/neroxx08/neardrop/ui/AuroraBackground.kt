package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.BrandMark
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold

/** NearDrop mark with a gentle breathing scale; static with reduced motion. */
@Composable
fun AnimatedBrandMark(size: Dp = 72.dp, modifier: Modifier = Modifier) {
    if (AppSettings.reduceMotion) {
        BrandMark(modifier = modifier, size = size)
        return
    }
    val transition = rememberInfiniteTransition(label = "brand-mark")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "brand-mark-scale",
    )
    BrandMark(
        size = size,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    )
}

/**
 * Slow drifting color glow behind the app content. Follows the accent color
 * and stays off with "Background glow" off or reduced motion on.
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    if (AppSettings.reduceMotion || !AppSettings.backgroundFx) return
    val gold = HaloGold
    val blue = HaloBlue
    val transition = rememberInfiniteTransition(label = "aurora")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora-time",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val angle = t * 2f * Math.PI.toFloat()
        val radius = maxOf(w, h) * 0.62f
        // Light surfaces need a touch less color so text stays readable.
        val alphaScale = if (AppSettings.isDark) 1f else 0.65f
        val c1 = Offset(
            w * (0.18f + 0.10f * kotlin.math.cos(angle)),
            h * (0.15f + 0.06f * kotlin.math.sin(angle)),
        )
        val c2 = Offset(
            w * (0.86f + 0.08f * kotlin.math.cos(angle + 2f)),
            h * (0.30f + 0.08f * kotlin.math.sin(angle + 2f)),
        )
        val c3 = Offset(
            w * (0.50f + 0.12f * kotlin.math.sin(angle)),
            h * (0.92f + 0.04f * kotlin.math.cos(angle)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gold.copy(alpha = 0.13f * alphaScale), Color.Transparent),
                center = c1,
                radius = radius,
            ),
            radius = radius,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blue.copy(alpha = 0.10f * alphaScale), Color.Transparent),
                center = c2,
                radius = radius * 0.9f,
            ),
            radius = radius * 0.9f,
            center = c2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gold.copy(alpha = 0.07f * alphaScale), Color.Transparent),
                center = c3,
                radius = radius * 0.8f,
            ),
            radius = radius * 0.8f,
            center = c3,
        )
    }
}
