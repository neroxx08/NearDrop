package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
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

/** Material 3 supportive pill shown on the share screen while the NFC reader waits for a tap. */
@Composable
fun NfcTapHint(
    burst: () -> Float,
    enabled: Boolean,
    message: String?,
    modifier: Modifier = Modifier,
) {
    val accent = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NfcGlyph(
                color = accent,
                modifier = Modifier.size(28.dp),
                burst = burst,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = message ?: if (enabled) {
                        "Tap phones to send"
                    } else {
                        "Turn on NFC to tap and send"
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Hold the two phones together · files fly over Wi-Fi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
