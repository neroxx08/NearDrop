package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.GlassStrongTint
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.UpdateInfo
import kotlin.math.PI
import kotlin.math.sin

/**
 * Small liquid glass toast that slides in at the top when a newer release is
 * on GitHub. It has a bouncing download badge, a soft shine sweep and a thin
 * line that drains while the toast waits, then it hides by itself. Tap it to
 * open the Updates sheet.
 */
@Composable
fun UpdateAvailableToast(
    info: UpdateInfo,
    backdrop: Backdrop,
    haptics: Haptics,
    onOpen: () -> Unit,
    onTimeout: () -> Unit,
    modifier: Modifier = Modifier,
    autoHideMillis: Int = 9000,
) {
    val shape = RoundedCornerShape(24.dp)
    val remaining = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        remaining.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = autoHideMillis, easing = LinearEasing),
        )
        onTimeout()
    }
    val glass = AppSettings.liquidGlass
    val surface = if (glass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = GlassStrongTint,
            blurRadius = 22.dp,
            lensHeight = 12.dp,
            lensAmount = 20.dp,
        )
    } else {
        Modifier
            .background(if (AppSettings.isDark) Color(0xFF10131A) else Color.White, shape)
            .border(
                1.dp,
                if (AppSettings.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                shape,
            )
    }
    val sweep = rememberInfiniteTransition(label = "update-sweep")
    val sweepTime = sweep.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "update-sweep-time",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(surface)
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.click()
                onOpen()
            },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UpdateBadgeGlyph(modifier = Modifier.size(42.dp))
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update Available",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Starlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "NearDrop V${info.version} is ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AppSettings.theme.buttonTint)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Update",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
            // Soft light that sweeps across the glass once in a while.
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                val x = -w * 0.35f + w * 1.7f * sweepTime.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                        start = Offset(x - w * 0.12f, 0f),
                        end = Offset(x + w * 0.12f, h),
                    ),
                )
            }
        }
        // Thin line that drains while the toast waits.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Starlight.copy(alpha = 0.06f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(remaining.value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(TabAccent, HaloGold))),
            )
        }
    }
}

/** Round breathing badge with a bouncing download arrow and a twinkle. */
@Composable
private fun UpdateBadgeGlyph(modifier: Modifier = Modifier) {
    val accent = TabAccent
    val gold = HaloGold
    val transition = rememberInfiniteTransition(label = "update-badge")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "update-badge-time",
    )
    val ring = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "update-ring-time",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            val c = center
            val rp = ring.value
            drawCircle(
                color = accent.copy(alpha = 0.30f * (1f - rp)),
                radius = s * (0.44f + 0.08f * rp),
                center = c,
                style = Stroke(width = s * 0.045f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.34f), gold.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(s * 0.38f, s * 0.32f),
                    radius = s * 0.62f,
                ),
                radius = s * 0.5f,
                center = c,
            )
            drawCircle(color = accent.copy(alpha = 0.08f), radius = s * 0.5f, center = c)
            drawCircle(
                color = accent.copy(alpha = 0.36f),
                radius = s * 0.5f,
                center = c,
                style = Stroke(width = s * 0.035f),
            )
        }
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val t = time.value
            val bob = (sin(2f * PI.toFloat() * t - PI.toFloat() / 2f) + 1f) / 2f
            val dy = (bob - 0.5f) * h * 0.14f
            val stroke = w * 0.10f
            val cx = w * 0.5f
            drawLine(
                color = Starlight,
                start = Offset(cx, h * 0.20f + dy),
                end = Offset(cx, h * 0.66f + dy),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val chevron = Path().apply {
                moveTo(w * 0.24f, h * 0.50f + dy)
                lineTo(cx, h * 0.76f + dy)
                lineTo(w * 0.76f, h * 0.50f + dy)
            }
            drawPath(
                chevron,
                Starlight,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(
                color = Starlight.copy(alpha = 0.55f),
                start = Offset(w * 0.16f, h * 0.94f),
                end = Offset(w * 0.84f, h * 0.94f),
                strokeWidth = stroke * 0.8f,
                cap = StrokeCap.Round,
            )
            val twinkle = 0.5f + 0.5f * sin(2f * PI.toFloat() * t * 2f)
            drawCircle(
                color = gold.copy(alpha = 0.35f + 0.6f * twinkle),
                radius = w * 0.055f,
                center = Offset(w * 0.88f, h * 0.10f),
            )
        }
    }
}
