package dev.neroxx08.neardrop.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.findActivity
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * In-app arrival animation: the file is shot out of the top light and its
 * stars, grows in the middle of the screen, then fades away.
 */
@Composable
fun ReceiveArrivalOverlay(itemId: String, onDone: () -> Unit) {
    val received = AndroidReceiver.received
    val item = received.firstOrNull { it.id == itemId } ?: return
    val view = LocalView.current
    val activity = LocalContext.current.findActivity()
    // True full screen: hide the status bar and the navigation bar while the animation plays.
    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val progress = remember(itemId) { Animatable(0f) }
    LaunchedEffect(itemId) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 2500, easing = LinearEasing))
        onDone()
    }
    val p = progress.value
    val enter = (p / 0.10f).coerceIn(0f, 1f)
    val eject = FastOutSlowInEasing.transform(((p - 0.06f) / 0.40f).coerceIn(0f, 1f))
    val exit = ((p - 0.84f) / 0.16f).coerceIn(0f, 1f)
    val flash = if (p > 0.04f && p < 0.45f) {
        sin(((p - 0.04f) / 0.41f) * PI).toFloat()
    } else {
        0f
    }
    val accent = AppSettings.theme.tabAccent
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val h = maxHeight
        val cardWidth = minOf(maxWidth * 0.56f, 260.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f * enter * (1f - exit))),
        )
        TopSuctionLight(
            intensity = 0.75f + 0.35f * flash,
            extraFlash = { 0.75f * flash },
            reverse = true,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (-h.toPx() * 0.40f) * (1f - eject) + exit * 24.dp.toPx()
                    val s = 0.10f + 0.90f * eject
                    scaleX = s
                    scaleY = s
                    alpha = (eject * (1f - exit)).coerceIn(0f, 1f)
                    rotationZ = -10f * (1f - eject)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(cardWidth * 1.15f)
                        .background(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.38f), Color.Transparent),
                            ),
                            CircleShape,
                        ),
                )
                ArrivalCard(item = item, width = cardWidth, accent = accent)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Received",
                style = MaterialTheme.typography.titleLarge,
                color = Starlight,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = Starlight.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            if (item.from.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "from ${item.from}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
private fun ArrivalCard(item: ReceivedItem, width: Dp, accent: Color) {
    val preview = item.preview
    val ratio = preview?.let {
        (it.width.toFloat() / it.height.coerceAtLeast(1)).coerceIn(0.62f, 1.5f)
    } ?: 0.82f
    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (preview != null) {
                    Brush.linearGradient(listOf(Color(0xFF101216), Color(0xFF101216)))
                } else {
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.72f), Color(0xFF101216)))
                },
            )
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 14.dp),
            ) {
                Text(
                    text = item.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = HaloGold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Background arrival animation drawn over other apps (needs the "Display over
 * other apps" permission). It mirrors the in-app overlay: stars fall from the
 * top light and the received file is ejected out of it.
 */
object ReceiveOverlay {
    fun canShow(context: Context): Boolean = runCatching {
        Settings.canDrawOverlays(context.applicationContext)
    }.getOrDefault(false)

    fun show(context: Context, item: ReceivedItem, preview: Bitmap?) {
        val app = context.applicationContext
        if (!canShow(app)) return
        val main = Handler(Looper.getMainLooper())
        main.post {
            val manager = app.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val view = ReceiveArrivalView(app, item, preview)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    // Let the overlay draw behind the status and navigation bars.
                    fitInsetsTypes = 0
                }
                @Suppress("DEPRECATION")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val added = runCatching { manager.addView(view, params) }.isSuccess
            if (!added) return@post
            view.start {
                runCatching { manager.removeViewImmediate(view) }
            }
        }
    }
}

private class OverlayStar(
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

private class ReceiveArrivalView(
    context: Context,
    private val item: ReceivedItem,
    private val preview: Bitmap?,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val accentArgb = AppSettings.theme.tabAccent.toArgb()
    private val stars = List(72) {
        OverlayStar(
            x = Random.nextFloat(),
            spawnY = 0.035f + Random.nextFloat() * 0.30f,
            cycles = 0.45f + Random.nextFloat() * 1.15f,
            phase = Random.nextFloat(),
            sizeDp = 1.1f + Random.nextFloat() * 2.6f,
            brightness = 0.4f + Random.nextFloat() * 0.6f,
            sway = 4f + Random.nextFloat() * 14f,
            swayPhase = Random.nextFloat() * 6.28f,
            colorPick = Random.nextFloat(),
            trail = Random.nextFloat() < 0.35f,
        )
    }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        setWillNotDraw(false)
    }

    fun start(onEnd: () -> Unit) {
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2500L
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = progress
        val enter = (t / 0.10f).coerceIn(0f, 1f)
        val eject = easeOutCubic(((t - 0.06f) / 0.40f).coerceIn(0f, 1f))
        val exit = ((t - 0.84f) / 0.16f).coerceIn(0f, 1f)
        val flash = if (t > 0.04f && t < 0.45f) {
            sin(((t - 0.04f) / 0.41f) * PI).toFloat()
        } else {
            0f
        }
        val fade = (enter * (1f - exit)).coerceIn(0f, 1f)

        // Dim the app behind the animation.
        canvas.drawColor(withAlpha(AndroidColor.BLACK, 0.58f * fade))

        // Top light and its soft band.
        val light = Paint(Paint.ANTI_ALIAS_FLAG)
        light.shader = RadialGradient(
            w / 2f,
            -h * 0.02f,
            w * 0.95f,
            intArrayOf(
                withAlpha(accentArgb, 0.34f + 0.34f * flash),
                withAlpha(accentArgb, 0.10f + 0.12f * flash),
                AndroidColor.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(w / 2f, -h * 0.02f, w * 0.95f, light)
        val band = Paint(Paint.ANTI_ALIAS_FLAG)
        band.shader = LinearGradient(
            0f,
            0f,
            0f,
            h * 0.30f,
            withAlpha(accentArgb, 0.22f + 0.20f * flash),
            AndroidColor.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h * 0.30f, band)

        // Stars shot out of the light and falling down the screen.
        val time = t * 2.6f
        val speedFactor = 0.55f + 0.9f * AppSettings.animSpeed
        val pullExponent = AppSettings.sendSuctionExponent
        val force = 0.75f + 0.35f * flash
        val bright = 0.55f + 0.45f * force
        val full = 2f * PI.toFloat()
        for (star in stars) {
            val p = (time * star.cycles * speedFactor + star.phase) % 1f
            val absorb = 1f - (1f - p).pow(pullExponent)
            val depthFrac = 0.52f + 0.44f * ((star.spawnY - 0.035f) / 0.30f).coerceIn(0f, 1f)
            val y = h * 0.02f + (h * depthFrac - h * 0.02f) * absorb
            val fadeIn = (p / 0.14f).coerceAtMost(1f)
            val fadeOut = 1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
            val twinkle = 0.75f + 0.25f * sin(time * full * (4f + 3f * star.brightness) + star.swayPhase).toFloat()
            val alpha = (fadeIn * fadeOut * twinkle * star.brightness * bright * fade).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue
            val sway = sin(p * 5.5f + star.swayPhase) * star.sway * density * (1f - absorb) * 0.45f
            val x = star.x * w + sway
            val radius = star.sizeDp * density * 0.5f * (1f - 0.45f * absorb)
            val color = when {
                star.colorPick < 0.55f -> AndroidColor.WHITE
                star.colorPick < 0.8f -> accentArgb
                else -> 0xFF8FC7FF.toInt()
            }
            if (star.trail) {
                val trailLen = (2f + 16f * absorb * (0.5f + 0.5f * force)) * density
                starPaint.style = Paint.Style.STROKE
                starPaint.strokeCap = Paint.Cap.ROUND
                starPaint.strokeWidth = radius * 0.9f
                starPaint.color = withAlpha(color, (alpha * 0.35f).coerceIn(0f, 1f))
                canvas.drawLine(x, y - radius, x, y - radius - trailLen, starPaint)
            }
            starPaint.style = Paint.Style.FILL
            starPaint.color = withAlpha(color, (alpha * 0.22f).coerceIn(0f, 1f))
            canvas.drawCircle(x, y, radius * 3.2f, starPaint)
            starPaint.color = withAlpha(color, alpha)
            canvas.drawCircle(x, y, radius, starPaint)
        }

        // The received file is ejected from the light and grows in the middle.
        val cardW = minOf(w * 0.56f, 260f * density)
        val ratio = preview?.let {
            (it.width.toFloat() / it.height.coerceAtLeast(1)).coerceIn(0.62f, 1.5f)
        } ?: 0.82f
        val cardH = cardW / ratio
        val cx = w / 2f
        val cy = h * 0.06f + (h * 0.46f - h * 0.06f) * eject
        val scale = 0.10f + 0.90f * eject
        val cardAlpha = (eject * (1f - exit)).coerceIn(0f, 1f)
        if (cardAlpha <= 0.01f) return

        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(
            cx,
            cy,
            cardW * 1.05f,
            withAlpha(accentArgb, 0.38f * cardAlpha),
            AndroidColor.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, cardW * 1.05f, glow)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-10f * (1f - eject))
        canvas.scale(scale, scale)
        val rect = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
        val corner = 26f * density
        val path = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }
        if (preview != null) {
            canvas.save()
            canvas.clipPath(path)
            val bw = preview.width.toFloat()
            val bh = preview.height.toFloat()
            val cropScale = maxOf(cardW / bw, cardH / bh)
            val sw = cardW / cropScale
            val sh = cardH / cropScale
            val sx = (bw - sw) / 2f
            val sy = (bh - sh) / 2f
            val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            bitmapPaint.alpha = (cardAlpha * 255).toInt()
            val src = Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt(), (sy + sh).toInt())
            val dst = Rect((-cardW / 2f).toInt(), (-cardH / 2f).toInt(), (cardW / 2f).toInt(), (cardH / 2f).toInt())
            canvas.drawBitmap(preview, src, dst, bitmapPaint)
            canvas.restore()
        } else {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.shader = LinearGradient(
                -cardW / 2f,
                -cardH / 2f,
                cardW / 2f,
                cardH / 2f,
                withAlpha(accentArgb, 0.75f * cardAlpha),
                withAlpha(0xFF101216.toInt(), cardAlpha),
                Shader.TileMode.CLAMP,
            )
            canvas.drawPath(path, fill)
            val ext = item.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
            val extPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(0xFFFFD27A.toInt(), cardAlpha)
                textAlign = Paint.Align.CENTER
                textSize = 34f * density
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(ext, 0f, 8f * density, extPaint)
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(AndroidColor.WHITE, 0.75f * cardAlpha)
                textAlign = Paint.Align.CENTER
                textSize = 12f * density
            }
            canvas.drawText(ellipsize(item.name, namePaint, cardW * 0.8f), 0f, 30f * density, namePaint)
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
            color = withAlpha(AndroidColor.WHITE, 0.20f * cardAlpha)
        }
        canvas.drawPath(path, border)
        canvas.restore()

        val baseY = cy + cardH * scale / 2f + 30f * density
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(AndroidColor.WHITE, cardAlpha)
            textAlign = Paint.Align.CENTER
            textSize = 22f * scaledDensity
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Received", cx, baseY, titlePaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(AndroidColor.WHITE, 0.72f * cardAlpha)
            textAlign = Paint.Align.CENTER
            textSize = 14f * scaledDensity
        }
        canvas.drawText(ellipsize(item.name, subPaint, w * 0.8f), cx, baseY + 22f * density, subPaint)
        if (item.from.isNotBlank()) {
            val fromPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(AndroidColor.WHITE, 0.5f * cardAlpha)
                textAlign = Paint.Align.CENTER
                textSize = 12f * scaledDensity
            }
            canvas.drawText("from ${item.from}", cx, baseY + 42f * density, fromPaint)
        }
    }
}

private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)

private fun withAlpha(color: Int, alpha: Float): Int = AndroidColor.argb(
    (alpha.coerceIn(0f, 1f) * 255f).toInt(),
    AndroidColor.red(color),
    AndroidColor.green(color),
    AndroidColor.blue(color),
)

private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var cut = text
    while (cut.length > 1 && paint.measureText("$cut…") > maxWidth) {
        cut = cut.dropLast(1)
    }
    return "$cut…"
}
