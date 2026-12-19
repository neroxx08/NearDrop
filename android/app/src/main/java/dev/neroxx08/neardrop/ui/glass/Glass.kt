package dev.neroxx08.neardrop.ui.glass

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.GlassTint
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Night
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.Success
import dev.neroxx08.neardrop.ui.theme.WarmWhite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Base colour of a glass tint (no alpha), resolved for the current mode. */
fun glassTintBase(tint: GlassTint = AppSettings.glassTint): Color = when (tint) {
    GlassTint.Accent -> if (AppSettings.isDark) {
        lerp(Color(0xFF070C18), AppSettings.theme.buttonTint, 0.60f)
    } else {
        lerp(Color.White, AppSettings.theme.tabAccentLight, 0.16f)
    }
    else -> if (AppSettings.isDark) tint.dark else tint.light
}

private fun glassTintColor(baseAlpha: Float): Color {
    // Strength 0.5 keeps the default glass depth, 0 is clear and 1 is strong.
    val scale = (AppSettings.glassTintStrength * 2f).coerceIn(0f, 1f)
    return glassTintBase().copy(alpha = (baseAlpha * scale).coerceIn(0f, 1f))
}

/** Translucent glass body for cards: smoked glass in dark mode, frosted white in light mode. */
val GlassCardTint: Color
    get() = glassTintColor(if (AppSettings.isDark) 0.44f else 0.66f)
/** Stronger glass body for sheets and floating bars. */
val GlassStrongTint: Color
    get() = glassTintColor(if (AppSettings.isDark) 0.60f else 0.84f)

/**
 * Root background: a plain solid surface, black in dark mode and soft white in
 * light mode. No wallpaper and no animated glow; the accent colour lives in
 * the controls. [content] receives the backdrop recorded from the base layer,
 * so glass elements placed on top can still blur and refract it.
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Backdrop) -> Unit,
) {
    val background = Night
    val backdrop = rememberLayerBackdrop {
        // Read Night inside the draw lambda so the layer follows light / dark changes.
        drawRect(Night)
        drawContent()
    }
    Box(modifier.fillMaxSize().background(background)) {
        // Dark mode stays flat black: no coloured aura behind the screens.
        if (AppSettings.liquidGlass) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                Box(Modifier.fillMaxSize().background(background))
                if (!AppSettings.isDark) AmbientAura(Modifier.fillMaxSize())
            }
        } else if (!AppSettings.isDark) {
            AmbientAura(Modifier.fillMaxSize())
        }
        content(backdrop)
    }
}

/**
 * Finger highlight for liquid glass controls: the surface lights up under the
 * touch, follows the finger and slightly inflates while pressed, like the
 * reference components of AndroidLiquidGlass.
 */
@Stable
class LiquidTouch internal constructor(private val scope: CoroutineScope) {
    private val press = Animatable(0f)
    private val position = Animatable(Offset.Zero, Offset.VectorConverter)
    private val pressSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 320f)

    val progress: Float get() = press.value

    val modifier: Modifier = Modifier
        .drawWithContent {
            val p = press.value
            if (p > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.30f * p),
                            Color.White.copy(alpha = 0.12f * p),
                            Color.Transparent,
                        ),
                        center = position.value,
                        radius = size.minDimension * 1.35f,
                    ),
                    blendMode = BlendMode.Plus,
                )
            }
            drawContent()
        }
        .pointerInput(this) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                scope.launch { position.snapTo(down.position) }
                scope.launch { press.animateTo(1f, pressSpring) }
                drag(down.id) { change ->
                    scope.launch { position.snapTo(change.position) }
                }
                scope.launch { press.animateTo(0f, pressSpring) }
            }
        }
}

@Composable
fun rememberLiquidTouch(): LiquidTouch {
    val scope = rememberCoroutineScope()
    return remember(scope) { LiquidTouch(scope) }
}

/**
 * Liquid glass surface, built on the recipe of AndroidLiquidGlass: blur and a
 * lens over [backdrop], plus the library's specular highlight, drop shadow
 * and inner shadow. Shapes must be rounded (the lens needs a corner-based
 * shape). Large surfaces skip vibrancy and chromatic dispersion: they cost a
 * full extra render pass each, and the glass looks the same on a dark backdrop.
 */
fun Modifier.liquidGlass(
    backdrop: Backdrop,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = GlassCardTint,
    blurRadius: Dp = 14.dp,
    lensHeight: Dp = 10.dp,
    lensAmount: Dp = 16.dp,
    pressProgress: () -> Float = { 0f },
): Modifier = this
    .drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            val press = pressProgress().coerceIn(0f, 1f)
            // Strength slider: 0.08 = light glass, 1 = strong blur and lens.
            val strength = AppSettings.glassStrength.coerceIn(0.08f, 1f)
            val weight = 0.35f + 0.65f * strength
            blur((blurRadius * weight + 4.dp * press).toPx())
            lens(
                refractionHeight = (lensHeight * weight * (1f + 0.45f * press)).toPx(),
                refractionAmount = (lensAmount * weight * (1f + 0.60f * press)).toPx(),
                depthEffect = false,
                chromaticAberration = false,
            )
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        innerShadow = { InnerShadow.Default },
        layerBlock = {
            val press = pressProgress().coerceIn(0f, 1f)
            if (press > 0f) {
                val scale = 1f + 8.dp.toPx() * press / size.minDimension.coerceAtLeast(1f)
                scaleX = scale
                scaleY = scale
            }
        },
        onDrawSurface = { drawRect(tint) },
    )

@Composable
fun GlassCard(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = RoundedCornerShape(28.dp),
    tint: Color = GlassCardTint,
    blurRadius: Dp = 14.dp,
    lensHeight: Dp = 10.dp,
    lensAmount: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val touch = rememberLiquidTouch()
    val tintColor by animateColorAsState(
        targetValue = if (pressed) tint.copy(alpha = (tint.alpha + 0.10f).coerceAtMost(1f)) else tint,
        animationSpec = tween(120),
        label = "glass-card-tint",
    )
    val glassEnabled = AppSettings.liquidGlass
    val clickModifier = if (onClick != null) {
        Modifier
            .then(if (glassEnabled) touch.modifier else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    val surfaceModifier = if (glassEnabled) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = tintColor,
            blurRadius = blurRadius,
            lensHeight = lensHeight,
            lensAmount = lensAmount,
            pressProgress = { if (onClick != null) touch.progress else 0f },
        )
    } else {
        val dark = AppSettings.isDark
        Modifier
            .background(
                if (dark) {
                    if (onClick != null && pressed) Color(0xFF16181E) else Color(0xFF0D0E12)
                } else {
                    if (onClick != null && pressed) Color(0xFFE3E3E9) else Color.White
                },
                shape,
            )
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = if (pressed) 0.16f else 0.08f)
                else Color.Black.copy(alpha = if (pressed) 0.12f else 0.07f),
                shape,
            )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(surfaceModifier)
            .clip(shape)
            .then(clickModifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun GlassButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    shape: Shape = Capsule(),
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 15.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val touch = rememberLiquidTouch()
    val glassEnabled = AppSettings.liquidGlass
    val dark = AppSettings.isDark
    val base = tint ?: if (primary) {
        AppSettings.theme.buttonTint.copy(alpha = if (dark) 0.66f else 0.90f)
    } else {
        GlassStrongTint
    }
    val flatBase = tint ?: if (primary) AppSettings.theme.buttonTint else if (dark) Color(0xFF15171C) else Color.White
    val tintColor by animateColorAsState(
        targetValue = when {
            !enabled -> base.copy(alpha = base.alpha * 0.5f)
            pressed -> base.copy(alpha = (base.alpha + 0.14f).coerceAtMost(1f))
            else -> base
        },
        animationSpec = tween(120),
        label = "glass-button-tint",
    )
    val surfaceModifier = if (glassEnabled) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = tintColor,
            blurRadius = 12.dp,
            lensHeight = 10.dp,
            lensAmount = 16.dp,
            pressProgress = { if (enabled) touch.progress else 0f },
        )
    } else {
        val flatBg = when {
            primary -> flatBase
            pressed && enabled -> if (dark) Color(0xFF15171C) else Color(0xFFE3E3E9)
            else -> if (dark) Color(0xFF0F1014) else Color.White
        }
        Modifier
            .background(flatBg, shape)
            .border(
                1.dp,
                when {
                    primary -> Color.White.copy(alpha = 0.16f)
                    dark -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Black.copy(alpha = 0.08f)
                },
                shape,
            )
    }
    Row(
        modifier = modifier
            .then(surfaceModifier)
            .clip(shape)
            .then(if (enabled && glassEnabled) touch.modifier else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(contentPadding)
            .alpha(if (enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        content = content,
    )
}

@Composable
fun GlassTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HaloGold,
    background: Color = if (AppSettings.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .border(
                1.dp,
                if (AppSettings.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                RoundedCornerShape(50),
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
        ),
        color = color,
    )
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leading: String? = null,
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Starlight.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        BaselineField(
            value = value,
            onValueChange = onValueChange,
            backdrop = backdrop,
            placeholder = placeholder,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            leading = leading,
        )
    }
}

@Composable
private fun BaselineField(
    value: String,
    onValueChange: (String) -> Unit,
    backdrop: Backdrop,
    placeholder: String,
    singleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    leading: String?,
) {
    val shape = RoundedCornerShape(18.dp)
    val glassEnabled = AppSettings.liquidGlass
    val dark = AppSettings.isDark
    val surfaceModifier = if (glassEnabled) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = if (dark) Color(0x59070C18) else Color.White.copy(alpha = 0.78f),
            blurRadius = 10.dp,
            lensHeight = 8.dp,
            lensAmount = 12.dp,
        )
    } else {
        Modifier
            .background(if (dark) Color(0xFF0E1014) else Color.White, shape)
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                shape,
            )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(surfaceModifier)
            .clip(shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Text(
                text = leading,
                style = MaterialTheme.typography.titleMedium,
                color = Starlight.copy(alpha = 0.55f),
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Starlight.copy(alpha = 0.35f),
                    maxLines = if (singleLine) 1 else 4,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = singleLine,
                textStyle = TextStyle(
                    color = WarmWhite,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(HaloGold),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )
        }
    }
}

@Composable
fun GlassHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    center: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = Starlight,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Starlight.copy(alpha = 0.6f),
                textAlign = if (center) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Canvas(modifier.size(size + 10.dp)) {
        drawCircle(color.copy(alpha = 0.22f), radius = this.size.minDimension / 2f)
        drawCircle(
            color.copy(alpha = 0.55f),
            radius = this.size.minDimension / 2f,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(color, radius = size.toPx() / 2f)
    }
}

/** App mark: a halo ring with an up arrow, always drawn in white. */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    val accent = Color.White
    Canvas(modifier = modifier) {
        val c = center
        val r = size.minDimension * 0.34f
        // Soft glow around the ring.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.30f),
                    accent.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = c,
                radius = size.minDimension * 0.58f,
            ),
            radius = size.minDimension * 0.58f,
            center = c,
        )
        drawCircle(
            color = accent.copy(alpha = 0.24f),
            radius = r,
            center = c,
            style = Stroke(width = size.minDimension * 0.10f),
        )
        drawCircle(
            color = accent,
            radius = r,
            center = c,
            style = Stroke(width = size.minDimension * 0.055f),
        )
        val arrow = Path().apply {
            moveTo(c.x, c.y + r * 0.42f)
            lineTo(c.x, c.y - r * 0.38f)
            moveTo(c.x - r * 0.32f, c.y - r * 0.07f)
            lineTo(c.x, c.y - r * 0.38f)
            lineTo(c.x + r * 0.32f, c.y - r * 0.07f)
        }
        drawPath(
            path = arrow,
            color = accent,
            style = Stroke(
                width = size.minDimension * 0.075f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = Starlight.copy(alpha = 0.5f),
        textAlign = TextAlign.Center,
    )
}

/** System clipboard access used by the app UI (the app is in the foreground). */
object PhoneClipboard {
    fun readText(context: Context): String? {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
        val clip = try {
            cm.primaryClip
        } catch (_: Throwable) {
            null
        } ?: return null
        if (clip.itemCount <= 0) return null
        val extras = clip.description?.extras
        if (extras != null && extras.getBoolean("android.content.extra.IS_SENSITIVE", false)) return null
        return clip.getItemAt(0).text?.toString()?.takeIf { it.isNotBlank() }
    }

    fun writeText(context: Context, text: String): Boolean {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
        return try {
            cm.setPrimaryClip(ClipData.newPlainText("NearDrop", text))
            true
        } catch (_: Throwable) {
            false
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
