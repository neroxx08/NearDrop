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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private class SuctionStar(
    val x: Float,
    val spawnY: Float,
    val cycles: Float,
    val phase: Float,
    val sizeDp: Float,
    val brightness: Float,
    val sway: Float,
    val swayPhase: Float,
    val colorPick: Float,
    val trail: Boolean,
)

/**
 * Full-width light that hangs from the top edge of the screen and fades over
 * the top quarter only. Small stars spread over the whole width drift up and
 * get faster and faster until the light swallows them. [intensity] (0..1.3)
 * brightens the light, the stars and their trails. With [reverse] the same
 * stars leave the light and stream down the screen with their trails behind.
 */
@Composable
fun TopSuctionLight(
    intensity: Float,
    modifier: Modifier = Modifier,
    extraFlash: () -> Float = { 0f },
    reverse: Boolean = false,
) {
    val transition = rememberInfiniteTransition(label = "top-suction")
    // Read the time inside the draw lambda: the light redraws every frame
    // without recomposing the screen around it.
    val timeState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "top-suction-time",
    )
    val starCount = if (AppSettings.reduceMotion) 0 else AppSettings.sendStarCount
    val stars = remember(starCount) {
        List(starCount) { i ->
            val random = Random(i * 7549 + 31)
            SuctionStar(
                x = 0.02f + random.nextFloat() * 0.96f,
                spawnY = 0.035f + random.nextFloat() * 0.30f,
                cycles = 3.6f + random.nextFloat() * 2.8f,
                phase = random.nextFloat(),
                sizeDp = 0.9f + random.nextFloat() * 1.9f,
                brightness = 0.45f + random.nextFloat() * 0.55f,
                sway = 2f + random.nextFloat() * 5f,
                swayPhase = random.nextFloat() * 2f * PI.toFloat(),
                colorPick = random.nextFloat(),
                trail = i % 3 == 0,
            )
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val force = ((intensity + extraFlash()) * (0.75f + 0.5f * AppSettings.animSuction))
            .coerceIn(0f, 1.3f)
        val level = 0.62f + 0.5f * force
        val dark = AppSettings.isDark
        val lightColor = if (dark) Color(0xFFFFF3DF) else HaloGold
        val accent = if (dark) HaloGold else HaloBlue
        val cool = if (dark) HaloBlue else HaloGold
        val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
        val lightScale = if (dark) 1f else 0.55f
        if (!AppSettings.glowEffects) {
            // Glow effects off: keep a quiet, flat light band at the top.
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to lightColor.copy(alpha = 0.14f),
                        0.40f to accent.copy(alpha = if (AppSettings.reduceMotion) 0.02f else 0.05f),
                        1.00f to Color.Transparent,
                    ),
                    startY = 0f,
                    endY = h * 0.20f,
                ),
                topLeft = Offset.Zero,
                size = Size(w, h * 0.20f),
            )
            return@Canvas
        }

        // Linear light from the top edge, fading over the top quarter of the screen.
        val glowH = h * 0.25f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to lightColor.copy(alpha = (0.52f * level * lightScale).coerceIn(0f, 1f)),
                    0.10f to lightColor.copy(alpha = (0.34f * level * lightScale).coerceIn(0f, 1f)),
                    0.30f to accent.copy(alpha = (0.19f * level * lightScale).coerceIn(0f, 1f)),
                    0.60f to accent.copy(alpha = (0.075f * level * lightScale).coerceIn(0f, 1f)),
                    1.00f to Color.Transparent,
                ),
                startY = 0f,
                endY = glowH,
            ),
            topLeft = Offset.Zero,
            size = Size(w, glowH),
            blendMode = blend,
        )
        // Brighter band right under the top edge, where the light comes from.
        val bandH = h * 0.085f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = (0.62f * level * lightScale).coerceIn(0f, 1f)),
                    0.22f to lightColor.copy(alpha = (0.34f * level * lightScale).coerceIn(0f, 1f)),
                    0.55f to accent.copy(alpha = (0.11f * level * lightScale).coerceIn(0f, 1f)),
                    1.00f to Color.Transparent,
                ),
                startY = 0f,
                endY = bandH,
            ),
            topLeft = Offset.Zero,
            size = Size(w, bandH),
            blendMode = blend,
        )

        // Stars spread over the full width, pulled faster and faster into the top light.
        val t = timeState.value
        val speedFactor = 0.55f + 0.9f * AppSettings.animSpeed
        val pullExponent = AppSettings.sendSuctionExponent
        val bright = 0.55f + 0.45f * force
        val full = 2f * PI.toFloat()
        for (star in stars) {
            val p = (t * star.cycles * speedFactor + star.phase) % 1f
            // Normal: pulled into the top light (slow start, fast end).
            // Reverse: the exact opposite, shot out of the light (fast start, slow end)
            // and falling toward the bottom of the screen.
            val absorb = if (reverse) {
                1f - (1f - p).pow(pullExponent)
            } else {
                p.pow(pullExponent)
            }
            val depthFrac = 0.52f + 0.44f * ((star.spawnY - 0.035f) / 0.30f).coerceIn(0f, 1f)
            val y = if (reverse) {
                h * 0.02f + (h * depthFrac - h * 0.02f) * absorb
            } else {
                star.spawnY * h * (1f - absorb)
            }
            val fadeIn = (p / 0.14f).coerceAtMost(1f)
            val fadeOut = 1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
            // Integer twinkle rate so t wrapping from 1 to 0 stays continuous.
            val twinkleRate = kotlin.math.round(4f + 3f * star.brightness)
            val twinkle = 0.75f + 0.25f * sin(t * full * twinkleRate + star.swayPhase)
            val alpha = (fadeIn * fadeOut * twinkle * star.brightness * bright).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue
            val sway = sin(p * 5.5f + star.swayPhase) * star.sway.dp.toPx() * (1f - absorb) * 0.45f
            val x = star.x * w + sway
            val shrink = 1f - 0.45f * absorb
            val radius = star.sizeDp.dp.toPx() * 0.5f * shrink * (if (dark) 1f else 0.8f)
            val color = when {
                star.colorPick < 0.55f -> lightColor
                star.colorPick < 0.8f -> accent
                else -> cool
            }
            // Short trail behind fast stars shows the direction of the pull.
            if (star.trail && !AppSettings.reduceMotion) {
                val trailLen = (2f + 16f * absorb * (0.5f + 0.5f * force)).dp.toPx()
                drawLine(
                    color = color.copy(alpha = (alpha * 0.35f).coerceIn(0f, 1f)),
                    start = if (reverse) Offset(x, y - radius) else Offset(x, y + radius),
                    end = if (reverse) Offset(x, y - radius - trailLen) else Offset(x, y + radius + trailLen),
                    strokeWidth = radius * 0.9f,
                    cap = StrokeCap.Round,
                    blendMode = blend,
                )
            }
            drawCircle(
                color = color.copy(alpha = (alpha * 0.22f).coerceIn(0f, 1f)),
                radius = radius * 3.2f,
                center = Offset(x, y),
                blendMode = blend,
            )
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = Offset(x, y),
                blendMode = blend,
            )
        }
    }
}

