package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.ShareNight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.ui.theme.WarmWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private class SuctionParticle(
    val baseAngle: Float,
    val speed: Float,
    val phase: Float,
    val spiral: Float,
    val colorPick: Float,
    val sizePick: Float,
)

/**
 * Simple halo with a suction motion: light particles and three faint rings
 * spiral and contract into a bright core. [intensity] (0..1.4) brightens the
 * light. [burst] (0..1) pops a short burst out of the core on a send.
 */
@Composable
fun HaloBackground(
    intensity: Float,
    burst: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "halo")
    // Read the time inside the draw lambda: the halo redraws every frame
    // without recomposing the screen around it.
    val timeState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo-time",
    )
    val particles = remember {
        List(40) { i ->
            val random = Random(i * 7919 + 17)
            SuctionParticle(
                baseAngle = random.nextFloat() * 2f * PI.toFloat(),
                speed = 1.6f + random.nextFloat() * 1.4f,
                phase = random.nextFloat(),
                spiral = 0.9f + random.nextFloat() * 1.1f,
                colorPick = random.nextFloat(),
                sizePick = random.nextFloat(),
            )
        }
    }
    val burstParticles = remember {
        List(18) { i ->
            val random = Random(i * 104729 + 7)
            SuctionParticle(
                baseAngle = (i / 18f) * 2f * PI.toFloat() + random.nextFloat() * 0.3f,
                speed = 0.6f + random.nextFloat() * 0.6f,
                phase = 0f,
                spiral = 0f,
                colorPick = random.nextFloat(),
                sizePick = random.nextFloat(),
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = timeState.value
        val full = 2f * PI.toFloat()
        val strength = intensity.coerceIn(0f, 1.4f)
        val dark = AppSettings.isDark
        val halo = if (dark) Color.White else TabAccent
        val secondary = HaloGold
        val spark = if (dark) WarmWhite else HaloGold

        // Dimmed base, not opaque: the app under Share NearDrop stays visible.
        drawRect(color = ShareNight.copy(alpha = if (dark) 0.76f else 0.94f))

        val center = Offset(w * 0.5f, h * 0.24f)
        val core = w * 0.075f
        val reach = w * 0.72f
        val breath = 0.5f + 0.5f * sin(full * t)
        val glow = (0.9f + 0.1f * breath) * (1f + 0.18f * strength)

        // Wide soft light behind the core.
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to halo.copy(alpha = (0.30f * glow).coerceAtMost(1f)),
                    0.30f to halo.copy(alpha = (0.16f * glow).coerceAtMost(1f)),
                    0.62f to halo.copy(alpha = (0.05f * glow).coerceAtMost(1f)),
                    1.00f to Color.Transparent,
                ),
                center = center,
                radius = reach,
            ),
            radius = reach,
            center = center,
        )

        // Faint rings pulled toward the core.
        for (i in 0 until 3) {
            val p = (t * 2f + i / 3f) % 1f
            val radius = core + (reach * 0.86f - core) * (1f - p) * (1f - p)
            val alpha = (sin(p * PI.toFloat()).coerceIn(0f, 1f) * 0.22f * glow).coerceIn(0f, 0.3f)
            drawCircle(
                color = halo.copy(alpha = alpha),
                radius = radius,
                center = center,
                style = Stroke(width = (1.2f + 1.2f * (1f - p)).dp.toPx()),
            )
        }

        // Particles spiralling into the core.
        for (particle in particles) {
            val p = (t * particle.speed + particle.phase) % 1f
            val angle = particle.baseAngle + particle.spiral * p
            val radius = core + (reach * 0.82f - core) * (1f - p).pow(1.7f)
            val x = center.x + cos(angle) * radius
            val y = center.y + sin(angle) * radius * 0.82f
            val fadeIn = (p / 0.18f).coerceAtMost(1f)
            val fadeOut = (1f - (p - 0.72f) / 0.28f).coerceIn(0f, 1f)
            val alpha = (fadeIn * fadeOut * (0.55f + 0.25f * strength)).coerceIn(0f, 1f)
            val dot = (0.7f + 2.4f * (1f - p)).dp.toPx() * (0.7f + 0.5f * particle.sizePick)
            val color = when {
                particle.colorPick < 0.5f -> spark
                particle.colorPick < 0.78f -> halo
                else -> secondary
            }
            drawCircle(color = color.copy(alpha = alpha), radius = dot, center = Offset(x, y))
        }

        // Bright core: light being pulled in.
        val coreAlpha = ((0.55f + 0.12f * breath) * (1f + 0.2f * strength)).coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = coreAlpha),
                    0.35f to halo.copy(alpha = (coreAlpha * 0.7f).coerceAtMost(1f)),
                    0.70f to secondary.copy(alpha = (coreAlpha * 0.28f).coerceAtMost(1f)),
                    1.00f to Color.Transparent,
                ),
                center = center,
                radius = core * 2.2f,
            ),
            radius = core * 2.2f,
            center = center,
        )
        drawCircle(
            color = halo.copy(alpha = (0.28f * glow).coerceIn(0f, 0.5f)),
            radius = core,
            center = center,
            style = Stroke(width = 1.6.dp.toPx()),
        )

        // Short burst out of the core when the send completes.
        if (burst > 0f && burst < 1f) {
            val fade = (1f - burst).coerceIn(0f, 1f)
            drawCircle(
                color = halo.copy(alpha = fade * 0.22f),
                radius = core + reach * 0.5f * burst,
                center = center,
                style = Stroke(width = (2f * fade).dp.toPx()),
            )
            for (particle in burstParticles) {
                val distance = (core + reach * 0.55f * burst) * particle.speed
                val x = center.x + cos(particle.baseAngle) * distance
                val y = center.y + sin(particle.baseAngle) * distance * 0.82f
                val dot = (1.5f + 1.8f * particle.sizePick).dp.toPx() * (0.5f + 0.6f * fade)
                val color = if (particle.colorPick < 0.5f) spark else secondary
                drawCircle(
                    color = color.copy(alpha = (fade * 0.9f).coerceIn(0f, 1f)),
                    radius = dot,
                    center = Offset(x, y),
                )
            }
        }
    }
}
