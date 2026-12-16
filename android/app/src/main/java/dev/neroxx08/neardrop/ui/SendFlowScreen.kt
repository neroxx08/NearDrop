package dev.neroxx08.neardrop.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.transfer.SendProgress
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.glass.GlassButton
import dev.neroxx08.neardrop.ui.glass.GlassCard
import dev.neroxx08.neardrop.ui.glass.GlassTag
import dev.neroxx08.neardrop.ui.glass.formatBytes
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.ui.theme.HaloBlue
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Night
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.Success
import dev.neroxx08.neardrop.util.Haptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private enum class FlowPhase { Sending, Success, Error }

private data class FileMeta(val name: String, val size: Long)

/**
 * Direct in-app file sending: shows file metadata, real progress (bytes,
 * percent, speed) and a success screen. Works for any file type.
 */
@Composable
fun SendFlowScreen(
    backdrop: Backdrop,
    files: List<Uri>,
    destination: Device?,
    store: DeviceStore,
    transfer: TransferService,
    haptics: Haptics,
    onClose: () -> Unit,
    onSent: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(FlowPhase.Sending) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var metas by remember { mutableStateOf<List<FileMeta>>(emptyList()) }
    var sentNames by remember { mutableStateOf<List<String>>(emptyList()) }
    val progressFlow = remember { MutableStateFlow<SendProgress?>(null) }
    val progress by progressFlow.collectAsState()

    var lastBytes by remember { mutableStateOf(0L) }
    var lastTime by remember { mutableStateOf(0L) }
    var speedBytesPerSec by remember { mutableStateOf(0.0) }

    LaunchedEffect(files) {
        metas = withContext(Dispatchers.IO) {
            files.map { uri -> FileMeta(displayName(context, uri), fileSize(context, uri)) }
        }
    }

    LaunchedEffect(attempt) {
        val target = destination
        if (target == null || !target.isPaired) {
            phase = FlowPhase.Error
            errorMessage = "Pair your PC first to send files."
            haptics.error()
            return@LaunchedEffect
        }
        phase = FlowPhase.Sending
        errorMessage = null
        progressFlow.value = null
        lastBytes = 0L
        lastTime = 0L
        speedBytesPerSec = 0.0
        haptics.sendStart()
        try {
            transfer.send(files, target) { p ->
                progressFlow.value = p
            }
            val names = if (metas.isNotEmpty()) metas.map { it.name } else files.map { "file" }
            sentNames = names
            val now = System.currentTimeMillis()
            val totalKnown = metas.all { it.size > 0 }
            val totalSize = if (totalKnown) metas.sumOf { it.size } else (progressFlow.value?.total ?: 0L)
            store.addSent(
                names.map { name ->
                    DeviceStore.SentEntry(
                        name = name,
                        to = target.name,
                        size = if (names.size == 1) totalSize else 0L,
                        at = now,
                    )
                },
            )
            phase = FlowPhase.Success
            haptics.success()
            onSent()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            phase = FlowPhase.Error
            errorMessage = t.message?.takeIf { it.isNotBlank() } ?: "Could not send. Check the Wi-Fi and try again."
            haptics.error()
        }
    }

    // Smooth speed estimate from progress updates.
    LaunchedEffect(progress) {
        val p = progress ?: return@LaunchedEffect
        val now = SystemClock.elapsedRealtime()
        val sent = p.sent.takeIf { it >= 0 } ?: p.fileSent
        if (lastTime > 0L && now > lastTime) {
            val dt = (now - lastTime) / 1000.0
            val db = (sent - lastBytes).coerceAtLeast(0L).toDouble()
            val instant = db / dt
            speedBytesPerSec = if (speedBytesPerSec <= 0.0) instant else speedBytesPerSec * 0.65 + instant * 0.35
        }
        lastBytes = sent
        lastTime = now
    }

    BackHandler {
        if (phase != FlowPhase.Sending) onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Night),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassButton(
                    backdrop = backdrop,
                    onClick = {
                        if (phase != FlowPhase.Sending) {
                            haptics.click()
                            onClose()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    enabled = phase != FlowPhase.Sending,
                ) {
                    Text("←", style = MaterialTheme.typography.titleMedium, color = Starlight)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (phase) {
                            FlowPhase.Sending -> "Sending"
                            FlowPhase.Success -> "Sent"
                            FlowPhase.Error -> "Not sent"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Starlight,
                    )
                    Text(
                        text = destination?.name?.let { "to $it" } ?: "No destination",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.58f),
                    )
                }
                GlassTag(AppSettings.theme.label, color = HaloGold)
            }

            Spacer(Modifier.height(18.dp))

            when (phase) {
                FlowPhase.Sending -> {
                    val p = progress
                    val total = p?.total ?: -1L
                    val sent = p?.sent ?: -1L
                    val fraction = when {
                        total > 0L && sent >= 0L -> (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        p != null && p.fileSize > 0L -> {
                            // Unknown total: show progress of the current file only.
                            val base = p.fileIndex - 1
                            ((base + (p.fileSent.toFloat() / p.fileSize)).toFloat() / p.fileCount)
                                .coerceIn(0f, 1f)
                        }
                        else -> 0f
                    }
                    val animated by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(220),
                        label = "send-fraction",
                    )
                    GlassCard(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(22.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(178.dp)) {
                                ProgressRing(fraction = animated, modifier = Modifier.fillMaxSize())
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (p != null && (total > 0L || p.fileSize > 0L)) {
                                            "${(fraction * 100).roundToInt()}%"
                                        } else {
                                            "…"
                                        },
                                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp),
                                        color = Starlight,
                                    )
                                    Text(
                                        text = p?.let { "${it.fileIndex} of ${it.fileCount}" } ?: "Preparing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Starlight.copy(alpha = 0.55f),
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = p?.fileName ?: (metas.firstOrNull()?.name ?: "Preparing files…"),
                                style = MaterialTheme.typography.titleMedium,
                                color = Starlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (total > 0L && sent >= 0L) {
                                        "${formatBytes(sent)} / ${formatBytes(total)}"
                                    } else if (sent > 0L) {
                                        formatBytes(sent)
                                    } else {
                                        "Waiting for the PC…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Starlight.copy(alpha = 0.72f),
                                )
                                if (speedBytesPerSec > 0.0) {
                                    Text(
                                        text = "· " + String.format(Locale.US, "%.1f MB/s", speedBytesPerSec / (1024.0 * 1024.0)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = HaloGold,
                                    )
                                }
                            }
                            if (metas.isEmpty() && files.isNotEmpty()) {
                                Text(
                                    text = "Reading file details…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Starlight.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    FileListCard(backdrop, files, metas, limit = 6, title = "In this send")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Keep NearDrop open until the send finishes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }

                FlowPhase.Success -> {
                    GlassCard(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(24.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .background(Success.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Success,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Sent to ${destination?.name ?: "your PC"}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Starlight,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            val totalSize = metas.sumOf { it.size.coerceAtLeast(0L) }
                            Text(
                                text = buildString {
                                    append("${files.size} file${if (files.size > 1) "s" else ""}")
                                    if (totalSize > 0L) append(" · ${formatBytes(totalSize)}")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Starlight.copy(alpha = 0.65f),
                            )
                            if (sentNames.isNotEmpty()) {
                                Spacer(Modifier.height(14.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    sentNames.take(8).forEach { name ->
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Starlight.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (sentNames.size > 8) {
                                        Text(
                                            text = "+ ${sentNames.size - 8} more",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HaloGold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    GlassButton(
                        backdrop = backdrop,
                        onClick = {
                            haptics.click()
                            onClose()
                        },
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }

                FlowPhase.Error -> {
                    GlassCard(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(24.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .background(Danger.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "!",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Danger,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Send failed",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Starlight,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = errorMessage ?: "Could not send. Check the Wi-Fi and try again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Starlight.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            backdrop = backdrop,
                            onClick = {
                                haptics.click()
                                onClose()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Close", style = MaterialTheme.typography.labelLarge, color = Starlight)
                        }
                        GlassButton(
                            backdrop = backdrop,
                            onClick = {
                                haptics.click()
                                attempt++
                            },
                            primary = true,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Try again", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 11.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = Starlight.copy(alpha = 0.10f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (fraction > 0.001f) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(HaloBlue, HaloGold, HaloBlue),
                    center = center,
                ),
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Small bright bead at the tip of the arc.
            val angle = Math.toRadians((-90f + 360f * fraction).toDouble())
            val radius = (size.minDimension - stroke) / 2f
            val cx = center.x + (radius * Math.cos(angle)).toFloat()
            val cy = center.y + (radius * Math.sin(angle)).toFloat()
            drawCircle(Starlight, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
private fun FileListCard(
    backdrop: Backdrop,
    files: List<Uri>,
    metas: List<FileMeta>,
    limit: Int,
    title: String,
) {
    GlassCard(
        backdrop = backdrop,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.3.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = Starlight.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(10.dp))
        val count = maxOf(files.size, metas.size)
        for (index in 0 until minOf(count, limit)) {
            val meta = metas.getOrNull(index)
            val name = meta?.name ?: "file_${index + 1}"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Starlight.copy(alpha = 0.07f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "▤",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HaloBlue,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (meta != null && meta.size > 0L) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatBytes(meta.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = Starlight.copy(alpha = 0.45f),
                    )
                }
            }
        }
        if (count > limit) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "+ ${count - limit} more file${if (count - limit > 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = HaloGold,
            )
        }
    }
}

private fun displayName(context: Context, uri: Uri): String = try {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
        ?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "file"
} catch (_: Throwable) {
    "file"
}

private fun fileSize(context: Context, uri: Uri): Long = try {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } ?: -1L
} catch (_: Throwable) {
    -1L
}
