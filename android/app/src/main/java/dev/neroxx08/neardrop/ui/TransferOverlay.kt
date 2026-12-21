package dev.neroxx08.neardrop.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import dev.neroxx08.neardrop.R
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.net.BackgroundReceiveService
import dev.neroxx08.neardrop.net.IncomingRequest
import dev.neroxx08.neardrop.net.ReceivedItem
import dev.neroxx08.neardrop.net.TransferProgress
import dev.neroxx08.neardrop.net.TransferSummary
import dev.neroxx08.neardrop.net.TransferText
import kotlin.math.max

/**
 * Compact card drawn over other apps when the phone has no Hyper Island (or the Island is
 * turned off). One card at a time: request -> transfer -> file received. The card is not
 * focusable and only takes touches inside its small area, so other apps stay usable.
 */
object TransferOverlay {
    private val main = Handler(Looper.getMainLooper())
    private var manager: WindowManager? = null
    private var view: TransferCardView? = null
    private var params: WindowManager.LayoutParams? = null
    private var state: CardState? = null

    private val autoHide = Runnable {
        val current = state
        if (current is CardState.Done && !current.expanded) hide()
    }
    private val progressEnd = Runnable {
        if (state is CardState.Progress) hide()
    }

    fun canShow(context: Context): Boolean = runCatching {
        Settings.canDrawOverlays(context.applicationContext)
    }.getOrDefault(false)

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    fun showRequest(context: Context, request: IncomingRequest) = onMain {
        show(context, CardState.Request(request))
    }

    fun showProgress(context: Context, progress: TransferProgress) = onMain {
        if (!progress.active) return@onMain
        main.removeCallbacks(progressEnd)
        show(context, CardState.Progress(progress))
    }

    fun showDone(context: Context, item: ReceivedItem, summary: TransferSummary) = onMain {
        main.removeCallbacks(progressEnd)
        show(context, CardState.Done(item, summary, expanded = false))
    }

    fun dismissRequest(id: String) = onMain {
        val current = state
        if (current is CardState.Request && current.request.id == id) hide()
    }

    fun dismissDone() = onMain {
        if (state is CardState.Done) hide()
    }

    /** Called when the progress notification ends: gives showDone() time to replace the card. */
    fun onProgressEnded() = onMain {
        if (state is CardState.Progress) {
            main.removeCallbacks(progressEnd)
            main.postDelayed(progressEnd, 1_500L)
        }
    }

    fun hideAll() = onMain { hide() }

    private fun hide() {
        main.removeCallbacks(autoHide)
        main.removeCallbacks(progressEnd)
        val v = view
        val wm = manager
        view = null
        manager = null
        params = null
        state = null
        if (v != null && wm != null) runCatching { wm.removeViewImmediate(v) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show(context: Context, next: CardState) {
        val app = context.applicationContext
        if (!canShow(app)) return
        main.removeCallbacks(autoHide)
        if (view == null) {
            val wm = app.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
            val v = TransferCardView(app)
            val p = buildParams(app)
            v.onAccept = {
                val current = state
                if (current is CardState.Request) {
                    val id = current.request.id
                    hide()
                    sendAction(app, BackgroundReceiveService.ACTION_REQUEST_ALLOW, id)
                }
            }
            v.onDeny = {
                val current = state
                if (current is CardState.Request) {
                    val id = current.request.id
                    hide()
                    sendAction(app, BackgroundReceiveService.ACTION_REQUEST_DENY, id)
                }
            }
            v.onDismissDone = {
                hide()
                sendAction(app, BackgroundReceiveService.ACTION_DISMISS_RECEIVED, null)
            }
            v.onDoneExpandChanged = { expanded ->
                main.removeCallbacks(autoHide)
                if (!expanded) main.postDelayed(autoHide, DONE_HIDE_MS)
            }
            val added = runCatching { wm.addView(v, p) }.isSuccess
            if (!added) return
            manager = wm
            view = v
            params = p
        }
        state = next
        val v = view ?: return
        val p = params ?: return
        v.bind(next)
        val height = v.heightFor(p.width)
        if (p.height != height) {
            p.height = height
            runCatching { manager?.updateViewLayout(v, p) }
        }
        v.invalidate()
        if (next is CardState.Done && !next.expanded) {
            main.removeCallbacks(autoHide)
            main.postDelayed(autoHide, DONE_HIDE_MS)
        }
    }

    private fun sendAction(app: Context, action: String, requestId: String?) {
        val intent = Intent(app, BackgroundReceiveService::class.java).setAction(action)
        if (requestId != null) intent.putExtra(BackgroundReceiveService.EXTRA_REQUEST_ID, requestId)
        runCatching { app.startService(intent) }
    }

    private fun buildParams(context: Context): WindowManager.LayoutParams {
        val dm = context.resources.displayMetrics
        val width = minOf(dm.widthPixels - dp(context, 20), dp(context, 380))
            .coerceAtLeast(dp(context, 220))
        val statusBar = statusBarHeight(context)
        return WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBar + dp(context, 8)
        }
    }

    private fun statusBarHeight(context: Context): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else dp(context, 28)
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private const val DONE_HIDE_MS = 10_000L
}

private sealed class CardState {
    data class Request(val request: IncomingRequest) : CardState()
    data class Progress(val progress: TransferProgress) : CardState()
    data class Done(val item: ReceivedItem, val summary: TransferSummary, val expanded: Boolean) : CardState()
}

private class TransferCardView(context: Context) : View(context) {
    var onAccept: (() -> Unit)? = null
    var onDeny: (() -> Unit)? = null
    var onDismissDone: (() -> Unit)? = null
    var onDoneExpandChanged: ((Boolean) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val scaled = resources.displayMetrics.scaledDensity
    private val accent = runCatching { AppSettings.theme.tabAccent.toArgb() }.getOrDefault(0xFF4CC5F2.toInt())
    private val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.55) 0xFF0B0F17.toInt() else Color.WHITE
    private val green = 0xFF22C55E.toInt()

    private val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2171B22.toInt() }
    private val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = 0x33FFFFFF
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = sp(15f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD6DCE5.toInt()
        textSize = sp(13f)
    }
    private val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9AA4B2.toInt()
        textSize = sp(12f)
    }
    private val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9AA4B2.toInt()
        textSize = sp(11f)
    }
    private val accentTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        textSize = sp(13f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val acceptBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val acceptText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onAccent
        textSize = sp(13f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val tonalBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A303B.toInt() }
    private val tonalText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = sp(13f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val barBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A303B.toInt() }
    private val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val checkCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green }
    private val checkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = dp(2.6f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val icon by lazy { ContextCompat.getDrawable(context, R.drawable.ic_island_icon) }

    private var current: CardState? = null
    private val acceptRect = RectF()
    private val denyRect = RectF()
    private val dismissRect = RectF()

    fun bind(state: CardState) {
        current = state
        contentDescription = when (state) {
            is CardState.Request -> "NearDrop request"
            is CardState.Progress -> "Receiving"
            is CardState.Done -> "File received"
        }
        requestLayout()
        invalidate()
    }

    fun heightFor(width: Int): Int {
        val state = current ?: return dp(72f).toInt()
        return when (state) {
            is CardState.Request -> {
                val p = dp(16f)
                val textW = (width - p * 2 - dp(40f) - dp(12f)).toInt().coerceAtLeast(dp(80f).toInt())
                val phrasePaint = TextPaint(titlePaint).apply { textSize = sp(14f) }
                val phraseH = layoutHeight(requestPhrase(state.request), phrasePaint, textW, 3).toFloat()
                val textH = phraseH + dp(4f) + lineHeight(subPaint)
                (p + max(dp(40f), textH) + dp(12f) + dp(38f) + p).toInt()
            }
            is CardState.Progress -> {
                val p = dp(16f)
                (p + dp(40f) + dp(12f) + dp(6f) + dp(10f) + lineHeight(subPaint) + p).toInt()
            }
            is CardState.Done -> doneHeight(width, state)
        }
    }

    private fun doneHeight(width: Int, state: CardState.Done): Int {
        val p = dp(16f)
        if (!state.expanded) return (p + dp(36f) + p).toInt()
        val textW = (width - p * 2).toInt().coerceAtLeast(dp(120f).toInt())
        val donePaint = TextPaint(titlePaint).apply { textSize = sp(14f) }
        val titleH = layoutHeight("Transfer finished successfully", donePaint, textW, 2)
        val rows = doneRows(state.summary).size
        return (p + dp(36f) + dp(12f) + titleH + dp(8f) + rows * dp(24f) + dp(12f) + dp(38f) + p).toInt()
    }

    private fun doneRows(summary: TransferSummary): List<Pair<String, String>> {
        val rows = ArrayList<Pair<String, String>>(4)
        if (summary.files > 1) rows.add("Files" to summary.files.toString())
        rows.add("Average speed" to TransferText.speed(summary.averageSpeed).ifBlank { "—" })
        rows.add("Time" to TransferText.duration(summary.durationMs))
        rows.add("Method" to summary.method.ifBlank { "Wi-Fi" })
        return rows
    }

    private fun requestPhrase(request: IncomingRequest): String =
        request.fromName + " wants to send you " + request.summaryText()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            dp(340f).toInt()
        } else {
            MeasureSpec.getSize(widthMeasureSpec)
        }
        setMeasuredDimension(w, heightFor(w))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = dp(22f)
        val card = RectF(0f, 0f, w, h)
        canvas.drawRoundRect(card, radius, radius, cardBg)
        canvas.drawRoundRect(card, radius, radius, cardStroke)
        when (val state = current) {
            is CardState.Request -> drawRequest(canvas, state.request)
            is CardState.Progress -> drawProgress(canvas, state.progress)
            is CardState.Done -> drawDone(canvas, state)
            null -> Unit
        }
    }

    private fun drawRequest(canvas: Canvas, request: IncomingRequest) {
        val p = dp(16f)
        drawAppIcon(canvas, p, p, dp(40f))
        val left = p + dp(40f) + dp(12f)
        val textW = (width - left - p).toInt().coerceAtLeast(dp(80f).toInt())
        val phrasePaint = TextPaint(titlePaint).apply { textSize = sp(14f) }
        var y = p
        y += drawWrapped(canvas, requestPhrase(request), phrasePaint, left, y, textW, 3).toFloat()
        val sizeLabel = if (request.bytes > 0L) TransferText.bytes(request.bytes) else ""
        if (sizeLabel.isNotBlank()) {
            y += dp(4f)
            val sub = TextPaint(accentTextPaint).apply { textSize = sp(12f) }
            canvas.drawText(sizeLabel, left, y + baseline(sub), sub)
        }
        val top = height - p - dp(38f)
        val gap = dp(10f)
        val btnW = (width - p * 2 - gap) / 2f
        acceptRect.set(p, top, p + btnW, top + dp(38f))
        denyRect.set(p + btnW + gap, top, width - p, top + dp(38f))
        canvas.drawRoundRect(acceptRect, dp(19f), dp(19f), acceptBg)
        canvas.drawRoundRect(denyRect, dp(19f), dp(19f), tonalBg)
        val center1 = acceptRect.centerY() + baseline(acceptText) - acceptText.textSize * 0.36f
        canvas.drawText("Accept", acceptRect.centerX(), center1, acceptText)
        val center2 = denyRect.centerY() + baseline(tonalText) - tonalText.textSize * 0.36f
        canvas.drawText("Deny", denyRect.centerX(), center2, tonalText)
    }

    private fun drawProgress(canvas: Canvas, progress: TransferProgress) {
        val p = dp(16f)
        val percent = progress.percent.toInt().coerceIn(0, 100)
        drawAppIcon(canvas, p, p, dp(40f))
        val left = p + dp(40f) + dp(12f)
        val right = width - p
        val title = "Receiving $percent%"
        canvas.drawText(title, left, p + baseline(titlePaint), titlePaint)
        val file = TextUtils.ellipsize(
            progress.file.ifBlank { "Incoming file" },
            subPaint,
            (right - left).coerceAtLeast(dp(60f)),
            TextUtils.TruncateAt.END,
        ).toString()
        canvas.drawText(file, left, p + dp(20f) + baseline(subPaint), subPaint)
        val barTop = p + dp(40f) + dp(12f)
        val barH = dp(6f)
        val barRect = RectF(p, barTop, width - p, barTop + barH)
        canvas.drawRoundRect(barRect, dp(3f), dp(3f), barBg)
        val fillW = (width - p * 2) * (percent / 100f)
        if (fillW > 0f) {
            canvas.drawRoundRect(RectF(p, barTop, p + fillW.coerceAtLeast(dp(3f)), barTop + barH), dp(3f), dp(3f), barFill)
        }
        val detail = TransferText.progressDetail(progress.speed, progress.etaSec)
        if (detail.isNotBlank()) {
            canvas.drawText(detail, p, barTop + barH + dp(10f) + baseline(subPaint), subPaint)
        }
    }

    private fun drawDone(canvas: Canvas, state: CardState.Done) {
        val p = dp(16f)
        drawCheck(canvas, p, p, dp(36f))
        val left = p + dp(36f) + dp(12f)
        val title = "File received"
        canvas.drawText(title, left, p + dp(24f), titlePaint)
        if (!state.expanded) {
            val hint = "Tap for details"
            val hintW = smallPaint.measureText(hint)
            canvas.drawText(hint, width - p - hintW, p + dp(23f), smallPaint)
            return
        }
        val textW = (width - p * 2).toInt().coerceAtLeast(dp(120f).toInt())
        var y = p + dp(36f) + dp(12f)
        val donePaint = TextPaint(titlePaint).apply { textSize = sp(14f) }
        y += drawWrapped(canvas, "Transfer finished successfully", donePaint, p, y, textW, 2).toFloat()
        y += dp(8f)
        for ((label, value) in doneRows(state.summary)) {
            canvas.drawText(label, p, y + dp(16f), subPaint)
            val valueW = bodyPaint.measureText(value)
            canvas.drawText(value, width - p - valueW, y + dp(16f), bodyPaint)
            y += dp(24f)
        }
        y += dp(12f)
        dismissRect.set(p, y.toFloat(), width - p, y + dp(38f))
        canvas.drawRoundRect(dismissRect, dp(19f), dp(19f), tonalBg)
        canvas.drawText("Dismiss", dismissRect.centerX(), dismissRect.centerY() + baseline(tonalText) - tonalText.textSize * 0.36f, tonalText)
    }

    private fun drawAppIcon(canvas: Canvas, x: Float, y: Float, size: Float) {
        val drawable = icon ?: return
        drawable.setBounds(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
        drawable.draw(canvas)
    }

    private fun drawCheck(canvas: Canvas, x: Float, y: Float, size: Float) {
        val cx = x + size / 2f
        val cy = y + size / 2f
        val r = size / 2f
        canvas.drawCircle(cx, cy, r, checkCircle)
        val path = Path()
        path.moveTo(cx - r * 0.42f, cy + r * 0.02f)
        path.lineTo(cx - r * 0.10f, cy + r * 0.34f)
        path.lineTo(cx + r * 0.46f, cy - r * 0.30f)
        canvas.drawPath(path, checkStroke)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                val x = event.x
                val y = event.y
                when (val state = current) {
                    is CardState.Request -> when {
                        acceptRect.contains(x, y) -> {
                            performClick()
                            onAccept?.invoke()
                        }
                        denyRect.contains(x, y) -> {
                            performClick()
                            onDeny?.invoke()
                        }
                    }
                    is CardState.Done -> when {
                        state.expanded && dismissRect.contains(x, y) -> {
                            performClick()
                            onDismissDone?.invoke()
                        }
                        else -> {
                            performClick()
                            val expanded = !state.expanded
                            current = state.copy(expanded = expanded)
                            onDoneExpandChanged?.invoke(expanded)
                            requestLayout()
                            invalidate()
                        }
                    }
                    else -> Unit
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun drawWrapped(canvas: Canvas, text: CharSequence, paint: TextPaint, left: Float, top: Float, width: Int, maxLines: Int): Int {
        if (width <= 0) return 0
        val layout = buildLayout(text, paint, width, maxLines)
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    private fun layoutHeight(text: CharSequence, paint: TextPaint, width: Int, maxLines: Int): Int =
        if (width <= 0) 0 else buildLayout(text, paint, width, maxLines).height

    private fun buildLayout(text: CharSequence, paint: TextPaint, width: Int, maxLines: Int): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.0f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            builder.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
        }
        return builder.build()
    }

    private fun baseline(paint: Paint): Float = -paint.ascent()
    private fun lineHeight(paint: Paint): Float = paint.descent() - paint.ascent()
    private fun dp(value: Float): Float = value * density
    private fun dp(value: Int): Int = (value * density).toInt()
    private fun sp(value: Float): Float = value * scaled
}
