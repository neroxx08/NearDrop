package dev.neroxx08.neardrop.ui

import android.annotation.SuppressLint
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader as AndroidRuntimeShader
import android.os.Build
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.theme.HaloGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * AGSL lens ripple inspired by the iOS NameDrop / proximity AirDrop effect:
 * a bright liquid ridge starts under the top edge and travels down the screen,
 * bending the pixels behind it, splitting colours on its front and leaving a
 * warm bloom. A second, stronger ridge runs down the whole screen on send.
 * Requires Android 13 (API 33, runtime shaders).
 */
private const val NEARDROP_RIPPLE_AGSL = """
uniform shader content;
uniform float2 size;
uniform float time;
uniform float pull;
uniform float shock;
uniform float glow;
uniform float3 tint;

half4 main(float2 coord) {
    if (glow <= 0.001 || size.x <= 1.0 || size.y <= 1.0) {
        return content.eval(coord);
    }
    float2 center = float2(size.x * 0.5, size.y * 0.03);
    float2 delta = coord - center;
    // Slightly wider than tall, like a liquid lens.
    float2 scaled = float2(delta.x, delta.y * 1.12);
    float dist = length(scaled);
    float dn = dist / size.y;
    float2 dir = delta / max(length(delta), 1.0);

    float len = clamp(glow, 0.0, 1.4);
    float p = clamp(pull, 0.0, 1.0);
    float s = clamp(shock, 0.0, 1.0);

    // Hint ridge: grows downwards as the swipe moves up.
    float r1 = p * 0.82;
    float w1 = 0.062 + 0.058 * p;
    float d1 = dn - r1;
    float band1 = 1.0 - smoothstep(0.0, w1, abs(d1));
    band1 = band1 * band1;
    float hintScale = (0.40 + 0.60 * p) * (1.0 - 0.85 * s);
    float hint = band1 * hintScale;

    // Trailing liquid wakes behind the hint ridge.
    float wd = 0.055;
    float r1a = max(r1 - 0.095, 0.0);
    float r1b = max(r1 - 0.19, 0.0);
    float d1a = dn - r1a;
    float d1b = dn - r1b;
    float wake1 = 1.0 - smoothstep(0.0, wd, abs(d1a));
    wake1 = wake1 * wake1;
    float wake2 = 1.0 - smoothstep(0.0, wd * 1.2, abs(d1b));
    wake2 = wake2 * wake2;

    // Send shockwave: bright ridge sweeping across the whole screen.
    float r2 = s * 1.35;
    float w2 = 0.078 + 0.05 * s;
    float d2 = dn - r2;
    float band2 = 1.0 - smoothstep(0.0, w2, abs(d2));
    band2 = band2 * band2;
    float shockAmp = sin(s * 3.14159265);
    float ridge = band2 * shockAmp;

    // Lens displacement: pixels slide toward/away from each ridge.
    float lens1 = (d1 / max(w1, 0.001)) * band1;
    float lensWake = (d1a / max(wd, 0.001)) * wake1 * 0.45 + (d1b / max(wd * 1.2, 0.001)) * wake2 * 0.22;
    float lens2 = (d2 / max(w2, 0.001)) * band2;
    float hintAmp = size.y * 0.15 * hint * len;
    float wakeAmp = size.y * 0.095 * hintScale * len;
    float shockDisp = size.y * 0.17 * ridge;
    float2 offset = -dir * (lens1 * 0.8 * hintAmp + lensWake * wakeAmp + lens2 * shockDisp);

    // Fine tremble near the top while holding, like two phones sensing each other.
    float nearTop = exp(-dn * 5.5);
    float2 tremble = float2(
        sin(time * 151.0 + coord.y * 0.06),
        cos(time * 137.0 + coord.x * 0.05)
    ) * (1.5 * p * nearTop * (1.0 - 0.7 * s));

    float2 samplePos = clamp(coord + offset + tremble, float2(0.0), size - 1.0);
    float2 chroma = dir * ((band1 * 7.0 * len) + (wake1 * 3.0 * len) + (band2 * shockAmp * 15.0));
    float2 cPlus = clamp(samplePos + chroma, float2(0.0), size - 1.0);
    float2 cMinus = clamp(samplePos - chroma, float2(0.0), size - 1.0);

    half4 base = content.eval(samplePos);
    half4 cr = content.eval(cPlus);
    half4 cb = content.eval(cMinus);
    float3 src = float3(float(base.r), float(base.g), float(base.b));
    float3 rgb = float3(float(cr.r), float(base.g), float(cb.b));

    // Bloom on the fronts, wakes and soft connection light at the top.
    float halo1 = exp(-abs(d1) * 22.0) * (0.14 + 0.30 * p) * len;
    float wakeLight = (wake1 * 0.45 + wake2 * 0.22) * hintScale * len;
    float halo2 = exp(-abs(d2) * 18.0) * shockAmp;
    float topGlow = exp(-dn * 4.0) * (0.16 + 0.42 * p) * len;
    float light = hint * 0.38 + wakeLight * 0.22 + ridge * 1.05 + halo1 * 0.45 + halo2 * 1.0 + topGlow * 0.55;

    rgb = rgb + tint * light + src * (hint * 0.28 + ridge * 0.65);
    return half4(half3(clamp(rgb, 0.0, 1.0)), base.a);
}
"""

/**
 * Wraps the AGSL shader and its RenderEffect. [create] returns null below
 * Android 13; callers then use the Canvas-only fallback in [NameDropRippleOverlay].
 */
@SuppressLint("NewApi")
internal class NameDropRippleShader private constructor() {
    private var runtimeShader: AndroidRuntimeShader? = null
    var effect: RenderEffect? = null
        private set

    fun update(
        width: Float,
        height: Float,
        time: Float,
        pull: Float,
        shock: Float,
        glow: Float,
        tint: Color,
    ) {
        if (width <= 1f || height <= 1f) return
        val shader = runtimeShader ?: return
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("pull", pull)
        shader.setFloatUniform("shock", shock)
        shader.setFloatUniform("glow", glow)
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue)
    }

    companion object {
        @SuppressLint("NewApi")
        fun create(): NameDropRippleShader? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
            return runCatching {
                val runtime = AndroidRuntimeShader(NEARDROP_RIPPLE_AGSL)
                NameDropRippleShader().apply {
                    runtimeShader = runtime
                    effect = AndroidRenderEffect
                        .createRuntimeShaderEffect(runtime, "content")
                        .asComposeRenderEffect()
                }
            }.onFailure { Log.w("NameDropRipple", "AGSL ripple unavailable, using light-only fallback", it) }.getOrNull()
        }
    }
}

@Composable
internal fun rememberNameDropRippleShader(): NameDropRippleShader? =
    remember { NameDropRippleShader.create() }

private class RippleSparkle(
    val angle: Float,
    val drift: Float,
    val speed: Float,
    val sizeDp: Float,
    val phase: Float,
)

/**
 * Light-only layer drawn above the share screen content: top connection glow,
 * iridescent ridge rings (used as the main effect below Android 13 and as a
 * crisp highlight on top of the shader), drifting sparkles and a soft send flash.
 */
@Composable
internal fun NameDropRippleOverlay(
    time: State<Float>,
    pull: State<Float>,
    shock: State<Float>,
    glow: State<Float>,
    burst: State<Float>,
    shaderActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val sparkles = remember {
        List(26) { i ->
            val random = Random(i * 3571 + 11)
            RippleSparkle(
                angle = random.nextFloat() * 2f * PI.toFloat(),
                drift = random.nextFloat(),
                speed = 0.6f + random.nextFloat() * 1.1f,
                sizeDp = 1.1f + random.nextFloat() * 1.9f,
                phase = random.nextFloat(),
            )
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val g = glow.value.coerceIn(0f, 1.4f)
        val s = shock.value.coerceIn(0f, 1f)
        val b = burst.value
        if (g <= 0.002f && s <= 0.002f && b >= 0.999f) return@Canvas
        val t = time.value
        val p = pull.value.coerceIn(0f, 1f)
        val dark = AppSettings.isDark
        val warm = if (dark) Color(0xFFFFF4E4) else HaloGold
        val cool = if (dark) Color(0xFF9BDCFF) else Color(0xFF38BDF8)
        val fringeWarm = if (dark) Color(0xFFFF8A6B) else Color(0xFFE05252)
        val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
        val cx = w * 0.5f
        val originY = h * 0.03f
        val origin = Offset(cx, originY)
        // Shader distances are in units of screen height with y scaled by 1.12.
        val unitY = h / 1.12f

        fun ring(radiusNorm: Float, alpha: Float, widthDp: Float, color: Color) {
            if (radiusNorm <= 0.008f || alpha <= 0.0015f) return
            val rx = radiusNorm * h
            val ry = radiusNorm * unitY
            drawOval(
                color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                topLeft = Offset(cx - rx, originY - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = widthDp.dp.toPx()),
                blendMode = blend,
            )
        }

        fun pointAt(radiusNorm: Float, angle: Float): Offset =
            Offset(cx + cos(angle) * radiusNorm * h, originY + sin(angle) * radiusNorm * unitY)

        // Connection light glowing under the top edge.
        val topStrength = (g * (0.35f + 0.65f * p)).coerceIn(0f, 1.2f)
        if (topStrength > 0.002f) {
            val topRadius = h * (0.18f + 0.32f * p)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        warm.copy(alpha = 0.26f * topStrength),
                        warm.copy(alpha = 0.08f * topStrength),
                        Color.Transparent,
                    ),
                    center = origin,
                    radius = topRadius,
                ),
                radius = topRadius,
                center = origin,
                blendMode = blend,
            )
        }

        // Hint ridge: light-only fallback below Android 13, subtle trace otherwise.
        val hintStrength = (p * g * (1f - 0.85f * s)).coerceIn(0f, 1.1f)
        val r1 = p * 0.82f
        if (hintStrength > 0.01f) {
            if (!shaderActive) {
                ring(r1, 0.14f * hintStrength, 26f, warm)
                ring(r1, 0.38f * hintStrength, 5f, warm)
                ring(r1 + 0.012f, 0.24f * hintStrength, 2.5f, fringeWarm)
                ring(r1 - 0.012f, 0.24f * hintStrength, 2.5f, cool)
                ring(r1 - 0.095f, 0.14f * hintStrength, 12f, warm)
                ring(r1 - 0.095f, 0.22f * hintStrength, 2.5f, warm)
                ring(r1 - 0.19f, 0.09f * hintStrength, 2f, warm)
            } else {
                ring(r1, 0.16f * hintStrength, 22f, warm)
                ring(r1, 0.34f * hintStrength, 3f, warm)
                ring(r1 - 0.095f, 0.12f * hintStrength, 10f, warm)
                ring(r1 - 0.095f, 0.20f * hintStrength, 1.8f, warm)
                ring(r1 - 0.19f, 0.07f * hintStrength, 1.5f, warm)
            }
        }

        // Send shockwave: bright ridge with chromatic fringes.
        val shockAmp = sin(s * PI.toFloat()).coerceIn(0f, 1f)
        val r2 = s * 1.35f
        if (shockAmp > 0.01f) {
            ring(r2, 0.10f * shockAmp, 44f, warm)
            ring(r2, 0.50f * shockAmp, 7f, warm)
            ring(r2 + 0.016f, 0.32f * shockAmp, 3f, fringeWarm)
            ring(r2 - 0.016f, 0.32f * shockAmp, 3f, cool)
            ring(r2 - 0.075f, 0.16f * shockAmp, 2.2f, warm)
        }

        // Sparkles drifting around the active ridge.
        val front = max(if (hintStrength > 0.05f) r1 else 0f, if (shockAmp > 0.05f) r2 else 0f)
        if (front > 0.03f) {
            val sparkAmp = max(hintStrength * 0.55f, shockAmp * 0.9f)
            sparkles.forEach { sp ->
                val life = ((t * 0.16f * sp.speed + sp.phase) % 1f + 1f) % 1f
                val twinkle = sin(life * PI.toFloat()).coerceIn(0f, 1f)
                val radius = (front + (life - 0.5f) * 0.14f + sp.drift * 0.015f).coerceAtLeast(0.01f)
                val angle = sp.angle + 0.07f * sin(t * 0.9f + sp.phase * 6.28f)
                val pos = pointAt(radius, angle)
                val alpha = (0.55f * sparkAmp * twinkle).coerceIn(0f, 1f)
                if (alpha <= 0.01f) return@forEach
                val core = sp.sizeDp.dp.toPx() * 0.5f
                drawCircle(
                    color = warm.copy(alpha = alpha * 0.35f),
                    radius = core * 2.6f,
                    center = pos,
                    blendMode = blend,
                )
                drawCircle(
                    color = warm.copy(alpha = alpha),
                    radius = core,
                    center = pos,
                    blendMode = blend,
                )
            }
        }

        // Soft flash when the send completes.
        if (b > 0.001f && b < 0.999f) {
            val flash = sin(b * PI.toFloat()) * 0.10f
            drawRect(
                color = warm,
                topLeft = Offset.Zero,
                size = size,
                alpha = flash,
                blendMode = blend,
            )
        }
    }
}

/** Infinite time state shared by the ripple shader and its light overlay. */
@Composable
internal fun rememberNameDropRippleTime(): State<Float> {
    val transition = rememberInfiniteTransition(label = "ripple-time")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_283, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple-time-value",
    )
}
