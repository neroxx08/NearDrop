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

private class SamplePalette(
    val sky: List<Color>,
    val sun: Color,
    val sunHalo: Color,
    val far: Color,
    val near: Color,
    val lake: List<Color>,
)

private val SamplePalettes = listOf(
    SamplePalette(
        sky = listOf(Color(0xFF1C1747), Color(0xFF7B3FA0), Color(0xFFFF7E6B), Color(0xFFFFC17A)),
        sun = Color(0xFFFFF4D0),
        sunHalo = Color(0xFFFFB56B),
        far = Color(0xFF4A2A78),
        near = Color(0xFF1E1546),
        lake = listOf(Color(0xFF3B2A6E), Color(0xFF120E2E)),
    ),
    SamplePalette(
        sky = listOf(Color(0xFF0B2545), Color(0xFF2E6F9E), Color(0xFF4FB3BF), Color(0xFFB8F2E6)),
        sun = Color(0xFFF2FFFB),
        sunHalo = Color(0xFF8FE3D4),
        far = Color(0xFF1E4E6B),
        near = Color(0xFF12304A),
        lake = listOf(Color(0xFF1B4C63), Color(0xFF0A2233)),
    ),
    SamplePalette(
        sky = listOf(Color(0xFF2A1236), Color(0xFF8E3B6E), Color(0xFFFF8E72), Color(0xFFFFD08A)),
        sun = Color(0xFFFFF3D0),
        sunHalo = Color(0xFFFFB37A),
        far = Color(0xFF6B2A5A),
        near = Color(0xFF35163A),
        lake = listOf(Color(0xFF5A2350), Color(0xFF1E0E26)),
    ),
    SamplePalette(
        sky = listOf(Color(0xFF101B3A), Color(0xFF3B4EA0), Color(0xFF6E7BE0), Color(0xFFB7C4FF)),
        sun = Color(0xFFEFF1FF),
        sunHalo = Color(0xFF9AA8FF),
        far = Color(0xFF2E3A82),
        near = Color(0xFF161F4A),
        lake = listOf(Color(0xFF2A3570), Color(0xFF0C1230)),
    ),
    SamplePalette(
        sky = listOf(Color(0xFF132A1E), Color(0xFF2E6B4F), Color(0xFF8FBF6A), Color(0xFFE8E38A)),
        sun = Color(0xFFFAFFE0),
        sunHalo = Color(0xFFC8E37A),
        far = Color(0xFF2C5A44),
        near = Color(0xFF143024),
        lake = listOf(Color(0xFF27503C), Color(0xFF0B1E16)),
    ),
    SamplePalette(
        sky = listOf(Color(0xFF3A1A1A), Color(0xFF9E3B2E), Color(0xFFE07A3F), Color(0xFFFFC46B)),
        sun = Color(0xFFFFF0D0),
        sunHalo = Color(0xFFFFA94D),
        far = Color(0xFF7A3424),
        near = Color(0xFF3A1D16),
        lake = listOf(Color(0xFF5E2C20), Color(0xFF1F0F0C)),
    ),
)

/**
 * Painted sample shown when the share screen is previewed from the app, and
 * on each card of the demo photo stack. [variant] picks the colours.
 */
@Composable
fun SamplePhoto(modifier: Modifier = Modifier, variant: Int = 0) {
    val palette = SamplePalettes[((variant % SamplePalettes.size) + SamplePalettes.size) % SamplePalettes.size]
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Sky.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to palette.sky[0],
                    0.42f to palette.sky[1],
                    0.70f to palette.sky[2],
                    1f to palette.sky[3],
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
                colors = listOf(palette.sun, palette.sunHalo.copy(alpha = 0.75f), Color.Transparent),
                center = sun,
                radius = w * 0.34f,
            ),
            radius = w * 0.34f,
            center = sun,
        )
        drawCircle(color = palette.sun, radius = w * 0.075f, center = sun)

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
        drawPath(far, color = palette.far)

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
        drawPath(near, color = palette.near)

        // Calm lake at the bottom.
        drawRect(
            brush = Brush.verticalGradient(
                colors = palette.lake,
                startY = h * 0.86f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.86f),
            size = size.copy(height = h * 0.14f),
        )

        // Reflection of the sun.
        drawLine(
            color = palette.sunHalo.copy(alpha = 0.65f),
            start = Offset(w * 0.62f, h * 0.88f),
            end = Offset(w * 0.62f, h * 0.97f),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = palette.sunHalo.copy(alpha = 0.38f),
            start = Offset(w * 0.50f, h * 0.905f),
            end = Offset(w * 0.74f, h * 0.905f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
