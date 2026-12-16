package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * Painted sample shown when the share screen is previewed from the app.
 * It lets the user try the swipe and the animation without picking a photo.
 */
@Composable
fun SamplePhoto(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Dusk sky.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF1C1747),
                    0.42f to Color(0xFF7B3FA0),
                    0.70f to Color(0xFFFF7E6B),
                    1f to Color(0xFFFFC17A),
                ),
                startY = 0f,
                endY = h,
            ),
        )

        // Small stars high in the sky.
        val stars = listOf(
            0.18f to 0.12f,
            0.72f to 0.09f,
            0.42f to 0.18f,
            0.86f to 0.22f,
            0.10f to 0.30f,
            0.60f to 0.27f,
        )
        stars.forEachIndexed { index, (fx, fy) ->
            drawCircle(
                color = Color.White.copy(alpha = 0.55f + 0.12f * (index % 3)),
                radius = (1.2f + (index % 3) * 0.6f).dp.toPx(),
                center = Offset(w * fx, h * fy),
            )
        }

        // Sun glow near the horizon.
        val sun = Offset(w * 0.62f, h * 0.68f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF0C2), Color(0xFFFFB56B).copy(alpha = 0.75f), Color.Transparent),
                center = sun,
                radius = w * 0.34f,
            ),
            radius = w * 0.34f,
            center = sun,
        )
        drawCircle(color = Color(0xFFFFF4D0), radius = w * 0.075f, center = sun)

        // Far mountains.
        val far = Path().apply {
            moveTo(0f, h * 0.72f)
            lineTo(w * 0.20f, h * 0.60f)
            lineTo(w * 0.36f, h * 0.69f)
            lineTo(w * 0.55f, h * 0.56f)
            lineTo(w * 0.74f, h * 0.68f)
            lineTo(w * 0.90f, h * 0.60f)
            lineTo(w, h * 0.67f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(far, color = Color(0xFF4A2A78))

        // Near mountains.
        val near = Path().apply {
            moveTo(0f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.70f)
            lineTo(w * 0.44f, h * 0.80f)
            lineTo(w * 0.66f, h * 0.69f)
            lineTo(w * 0.84f, h * 0.79f)
            lineTo(w, h * 0.73f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(near, color = Color(0xFF1E1546))

        // Calm lake at the bottom.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF3B2A6E), Color(0xFF120E2E)),
                startY = h * 0.86f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.86f),
            size = size.copy(height = h * 0.14f),
        )

        // Reflection of the sun.
        drawLine(
            color = Color(0xFFFFD9A0).copy(alpha = 0.55f),
            start = Offset(w * 0.62f, h * 0.88f),
            end = Offset(w * 0.62f, h * 0.97f),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFFFD9A0).copy(alpha = 0.30f),
            start = Offset(w * 0.50f, h * 0.905f),
            end = Offset(w * 0.74f, h * 0.905f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
