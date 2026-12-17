package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.GlassCardTint
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.WarmWhite
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Contactless waves for NFC. The arcs pulse outward all the time; [burst]
 * (0..1) adds expanding rings when two phones touch.
 */
@Composable
fun NfcGlyph(
    color: Color,
    modifier: Modifier = Modifier,
    burst: () -> Float = { 0f },
) {
    val transition = rememberInfiniteTransition(label = "nfc-glyph")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "nfc-glyph-time",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val s = min(w, h)
        val cx = w * 0.20f
        val cy = h * 0.5f
        drawCircle(color = color, radius = s * 0.075f, center = Offset(cx, cy))
        val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round)
        val t = time.value
        for (i in 0 until 3) {
            val wave = (t + i * 0.24f) % 1f
            val alpha = (0.28f + 0.72f * sin(PI.toFloat() * wave)).coerceIn(0f, 1f)
            val radius = s * (0.24f + 0.17f * i)
            drawArc(
                color = color.copy(alpha = alpha),
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = stroke,
            )
        }
        val b = burst().coerceIn(0f, 1f)
        if (b > 0f && b < 1f) {
            val ringCenter = Offset(w * 0.5f, cy)
            for (k in 0..1) {
                val local = ((b - k * 0.18f) / 0.82f).coerceIn(0f, 1f)
                if (local <= 0f) continue
                drawCircle(
                    color = color.copy(alpha = (1f - local) * 0.55f),
                    radius = s * (0.25f + 0.95f * local),
                    center = ringCenter,
                    style = Stroke(width = s * 0.06f),
                )
            }
        }
    }
}

/** Glass pill shown on the share screen while the NFC reader waits for a tap. */
@Composable
fun NfcTapHint(
    burst: () -> Float,
    enabled: Boolean,
    message: String?,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val surface = if (AppSettings.liquidGlass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = GlassCardTint,
            blurRadius = 14.dp,
            lensHeight = 10.dp,
            lensAmount = 16.dp,
        )
    } else {
        val dark = AppSettings.isDark
        Modifier
            .background(if (dark) Color(0xFF0D0E12) else Color.White, shape)
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f),
                shape,
            )
    }
    Row(
        modifier = modifier
            .then(surface)
            .clip(shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NfcGlyph(
            color = if (enabled) HaloGold else Starlight.copy(alpha = 0.5f),
            modifier = Modifier.size(26.dp),
            burst = burst,
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = message ?: if (enabled) {
                    "Tap phones to send"
                } else {
                    "Turn on NFC to tap and send"
                },
                style = MaterialTheme.typography.labelMedium,
                color = WarmWhite,
            )
            Text(
                text = "Hold the two phones together · files fly over Wi-Fi",
                style = MaterialTheme.typography.labelSmall,
                color = Starlight.copy(alpha = 0.55f),
            )
        }
    }
}
