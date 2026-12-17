package dev.neroxx08.neardrop.ui

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.net.BackgroundReceiveService
import dev.neroxx08.neardrop.ui.glass.PulsingDot
import dev.neroxx08.neardrop.ui.glass.StatusDot
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.glass.liquidGlass
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.Success
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics

private enum class PermissionTone { Ok, Attention, Neutral }

private data class PermissionItem(
    val key: String,
    val title: String,
    val detail: String,
    val status: String,
    val tone: PermissionTone,
    val glyph: Int,
    val actionLabel: String = "Open",
    val onAction: (() -> Unit)? = null,
    val toggleValue: Boolean? = null,
    val onToggle: ((Boolean) -> Unit)? = null,
)

/**
 * Settings → Permissions: background mode and every capability of the app with
 * its live status and a shortcut to the right Android settings screen.
 * Statuses refresh whenever the app comes back to the foreground.
 */
@Composable
fun PermissionsSettingsSheet(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var refreshKey by remember { mutableIntStateOf(0) }
    var askedNotifications by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                // Show the ongoing notification again if it was hidden while
                // notifications were not allowed yet.
                BackgroundMode.refreshNotification(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        askedNotifications = true
        refreshKey++
        if (granted) {
            haptics.select()
            BackgroundMode.refreshNotification(context)
        } else {
            haptics.tick()
        }
    }

    val nfcAdapter = remember { runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() }
    val hasNfc = nfcAdapter != null
    val nfcOn = remember(refreshKey) { runCatching { nfcAdapter?.isEnabled == true }.getOrDefault(false) }
    val canInstall = remember(refreshKey) {
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }
    val clipboardOn = remember(refreshKey) { clipboardSyncEnabled(context) }
    val backgroundOn = BackgroundReceiveService.running
    val notificationsOn = remember(refreshKey) {
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(false)
    }
    val notificationsRuntimeGranted = remember(refreshKey) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val overlayAllowed = remember(refreshKey) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    }
    val batteryUnrestricted = remember(refreshKey) {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    val backgroundItems = listOf(
        PermissionItem(
            key = "background",
            title = "Background mode",
            detail = "Keep NearDrop ready to receive files from nearby phones while it is in the background.",
            status = if (backgroundOn) "On" else "Off",
            tone = if (backgroundOn) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 5,
            toggleValue = backgroundOn,
            onToggle = { enabled ->
                if (enabled) {
                    haptics.select()
                    BackgroundMode.enable(context)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !notificationsRuntimeGranted && !askedNotifications
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    haptics.tick()
                    BackgroundMode.disable(context)
                }
            },
        ),
        PermissionItem(
            key = "notifications",
            title = "Notifications",
            detail = "Show the background status and alert you when a file arrives.",
            status = if (notificationsOn) "Allowed" else "Not allowed",
            tone = if (notificationsOn) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 6,
            actionLabel = if (notificationsOn) "Open" else "Allow",
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !notificationsRuntimeGranted && !askedNotifications
                ) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openSystemSettings(
                        context,
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }
            },
        ),
        PermissionItem(
            key = "overlay",
            title = "Receive animation",
            detail = "Show the star animation over other apps when a file arrives in the background.",
            status = if (overlayAllowed) "Allowed" else "Not allowed",
            tone = if (overlayAllowed) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 3,
            actionLabel = if (overlayAllowed) "Open" else "Allow",
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
        PermissionItem(
            key = "battery",
            title = "Battery optimization",
            detail = "Stop Android from pausing background work. Set NearDrop to Unrestricted.",
            status = if (batteryUnrestricted) "Unrestricted" else "Optimized",
            tone = if (batteryUnrestricted) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 7,
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
    )

    val items = listOf(
        PermissionItem(
            key = "nfc",
            title = "NFC tap",
            detail = "Read this phone's address when two phones touch.",
            status = when {
                !hasNfc -> "Not on this phone"
                nfcOn -> "On"
                else -> "Off"
            },
            tone = when {
                !hasNfc -> PermissionTone.Neutral
                nfcOn -> PermissionTone.Ok
                else -> PermissionTone.Attention
            },
            glyph = 0,
            onAction = if (hasNfc) {
                {
                    openSystemSettings(
                        context,
                        Intent(Settings.ACTION_NFC_SETTINGS),
                        Intent(Settings.ACTION_WIRELESS_SETTINGS),
                    )
                }
            } else {
                null
            },
        ),
        PermissionItem(
            key = "install",
            title = "Install updates",
            detail = "Open the Android installer for NearDrop updates.",
            status = if (canInstall) "Allowed" else "Not allowed",
            tone = if (canInstall) PermissionTone.Ok else PermissionTone.Attention,
            glyph = 1,
            onAction = {
                openSystemSettings(
                    context,
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        ),
        PermissionItem(
            key = "clipboard",
            title = "Clipboard sync",
            detail = "Optional background sync of copied text with your PC.",
            status = if (clipboardOn) "On" else "Off",
            tone = if (clipboardOn) PermissionTone.Ok else PermissionTone.Neutral,
            glyph = 2,
            onAction = {
                openSystemSettings(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
        ),
        PermissionItem(
            key = "wifi",
            title = "Wi-Fi and network",
            detail = "Find devices and send files on your local Wi-Fi. Granted at install.",
            status = "Allowed",
            tone = PermissionTone.Ok,
            glyph = 3,
        ),
        PermissionItem(
            key = "vibrate",
            title = "Vibration",
            detail = "Light haptic feedback for taps and sends. Switch it in Experience.",
            status = "Allowed",
            tone = PermissionTone.Ok,
            glyph = 4,
        ),
    )
    val allItems = backgroundItems + items
    val needsAttention = allItems.count { it.tone == PermissionTone.Attention }

    GlassSheet(backdrop = backdrop, onDismiss = onDismiss) {
        val dismissSheet = LocalSheetDismiss.current
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(TabAccent.copy(alpha = 0.28f), HaloGold.copy(alpha = 0.10f)),
                        ),
                    )
                    .border(1.dp, TabAccent.copy(alpha = 0.26f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ShieldGlyph(color = TabAccent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                SheetTitle(
                    title = "Permissions",
                    subtitle = "Background mode, every capability NearDrop uses, live status and shortcuts to Android settings.",
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulsingDot(
                color = if (needsAttention == 0) Success else HaloGold,
                modifier = Modifier.size(16.dp),
                active = true,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (needsAttention == 0) {
                    "Everything NearDrop uses is ready."
                } else {
                    "$needsAttention ${if (needsAttention == 1) "permission needs" else "permissions need"} attention."
                },
                style = MaterialTheme.typography.labelMedium,
                color = Starlight.copy(alpha = 0.7f),
            )
        }
        Spacer(Modifier.height(14.dp))
        PermissionSectionLabel("BACKGROUND")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            backgroundItems.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(delayMillis = 40 + index * 55, slide = 14.dp),
                ) {
                    PermissionCard(backdrop = backdrop, item = item, haptics = haptics)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PermissionSectionLabel("PERMISSIONS")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(
                            delayMillis = 40 + (backgroundItems.size + index) * 55,
                            slide = 14.dp,
                        ),
                ) {
                    PermissionCard(backdrop = backdrop, item = item, haptics = haptics)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Open a shortcut to change a permission in Android. Statuses refresh when you come back. Background mode keeps receiving over Wi-Fi while NearDrop is away. NearDrop asks for no Bluetooth or location permission.",
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(16.dp))
        LiquidButton(
            onClick = {
                haptics.click()
                dismissSheet()
            },
            backdrop = backdrop,
            tint = AppSettings.theme.buttonTint,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun PermissionSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.3.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = Starlight.copy(alpha = 0.5f),
    )
}

@Composable
private fun PermissionCard(
    backdrop: Backdrop,
    item: PermissionItem,
    haptics: Haptics,
) {
    val shape = RoundedCornerShape(22.dp)
    val glass = AppSettings.liquidGlass
    val targetTone = when (item.tone) {
        PermissionTone.Ok -> Success
        PermissionTone.Attention -> HaloGold
        PermissionTone.Neutral -> Starlight.copy(alpha = 0.55f)
    }
    val tone by animateColorAsState(
        targetValue = targetTone,
        animationSpec = tween(durationMillis = 260),
        label = "permission-tone",
    )
    val surface = if (glass) {
        Modifier.liquidGlass(
            backdrop = backdrop,
            shape = shape,
            tint = if (AppSettings.isDark) Color(0x59070C18) else Color.White.copy(alpha = 0.72f),
            blurRadius = 14.dp,
            lensHeight = 10.dp,
            lensAmount = 14.dp,
        )
    } else {
        Modifier
            .background(if (AppSettings.isDark) Color(0xFF0E1014) else Color.White, shape)
            .border(
                1.dp,
                if (AppSettings.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
                shape,
            )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(surface)
            .clip(shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(tone.copy(alpha = 0.24f), tone.copy(alpha = 0.06f)),
                    ),
                )
                .border(1.dp, tone.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PermissionGlyph(kind = item.glyph, color = tone, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = Starlight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.tone == PermissionTone.Ok) {
                    PulsingDot(color = tone, modifier = Modifier.size(14.dp), active = true)
                } else {
                    StatusDot(tone, size = 7.dp)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item.status,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                    ),
                    color = tone,
                )
            }
        }
        val toggle = item.onToggle
        val action = item.onAction
        if (toggle != null) {
            Spacer(Modifier.width(8.dp))
            LiquidToggle(
                selected = { item.toggleValue == true },
                onSelect = toggle,
                backdrop = backdrop,
            )
        } else if (action != null) {
            Spacer(Modifier.width(8.dp))
            LiquidButton(
                onClick = {
                    haptics.click()
                    action.invoke()
                },
                backdrop = backdrop,
                height = 40.dp,
            ) {
                Text(
                    text = item.actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Starlight,
                )
            }
        }
    }
}

/** True when the NearDrop clipboard accessibility service is enabled. */
private fun clipboardSyncEnabled(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        ?: return false
    manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { info ->
        val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
        serviceInfo.packageName == context.packageName &&
            serviceInfo.name?.endsWith("ClipboardAccessibilityService") == true
    }
}.getOrDefault(false)

/** Opens the first system screen that this phone accepts. */
private fun openSystemSettings(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        val safe = if (context is Activity) intent else intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(safe) }.isSuccess) return
    }
}

@Composable
private fun ShieldGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = minOf(w, h) * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.84f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.50f)
            cubicTo(w * 0.84f, h * 0.72f, w * 0.66f, h * 0.87f, w * 0.5f, h * 0.94f)
            cubicTo(w * 0.34f, h * 0.87f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
            lineTo(w * 0.16f, h * 0.20f)
            close()
        }
        drawPath(shield, color, style = stroke)
        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.48f)
            lineTo(w * 0.46f, h * 0.61f)
            lineTo(w * 0.68f, h * 0.37f)
        }
        drawPath(check, color, style = stroke)
    }
}

/** Simple line glyphs for the permission rows. */
@Composable
private fun PermissionGlyph(kind: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = w * 0.5f
        when (kind) {
            0 -> {
                // NFC: contactless waves from a small dot.
                drawCircle(color = color, radius = s * 0.075f, center = Offset(w * 0.16f, h * 0.5f))
                for (i in 0..2) {
                    val r = s * (0.20f + i * 0.17f)
                    drawArc(
                        color = color.copy(alpha = 1f - i * 0.2f),
                        startAngle = -45f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f - r, h * 0.5f - r),
                        size = Size(r * 2f, r * 2f),
                        style = stroke,
                    )
                }
            }
            1 -> {
                // Install updates: arrow into a tray.
                drawLine(color, Offset(cx, h * 0.14f), Offset(cx, h * 0.56f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
                val chevron = Path().apply {
                    moveTo(w * 0.28f, h * 0.38f)
                    lineTo(cx, h * 0.62f)
                    lineTo(w * 0.72f, h * 0.38f)
                }
                drawPath(chevron, color, style = stroke)
                drawLine(
                    color,
                    Offset(w * 0.14f, h * 0.84f),
                    Offset(w * 0.86f, h * 0.84f),
                    strokeWidth = s * 0.09f,
                    cap = StrokeCap.Round,
                )
            }
            2 -> {
                // Clipboard sync: board with a clip and two lines.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.22f, h * 0.22f),
                    size = Size(w * 0.56f, h * 0.68f),
                    cornerRadius = CornerRadius(s * 0.09f),
                    style = stroke,
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.36f, h * 0.10f),
                    size = Size(w * 0.28f, h * 0.16f),
                    cornerRadius = CornerRadius(s * 0.05f),
                )
                drawLine(color.copy(alpha = 0.75f), Offset(w * 0.34f, h * 0.50f), Offset(w * 0.66f, h * 0.50f), strokeWidth = s * 0.075f, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.75f), Offset(w * 0.34f, h * 0.68f), Offset(w * 0.58f, h * 0.68f), strokeWidth = s * 0.075f, cap = StrokeCap.Round)
            }
            3 -> {
                // Wi-Fi: dot with three arcs opening upward.
                drawCircle(color = color, radius = s * 0.07f, center = Offset(cx, h * 0.82f))
                for (i in 0..2) {
                    val r = s * (0.22f + i * 0.17f)
                    drawArc(
                        color = color.copy(alpha = 1f - i * 0.16f),
                        startAngle = 222f,
                        sweepAngle = 96f,
                        useCenter = false,
                        topLeft = Offset(cx - r, h * 0.82f - r),
                        size = Size(r * 2f, r * 2f),
                        style = stroke,
                    )
                }
            }
            4 -> {
                // Vibration: phone with waves on both sides.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.34f, h * 0.12f),
                    size = Size(w * 0.32f, h * 0.76f),
                    cornerRadius = CornerRadius(s * 0.07f),
                    style = stroke,
                )
                drawLine(color.copy(alpha = 0.8f), Offset(w * 0.16f, h * 0.34f), Offset(w * 0.16f, h * 0.66f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.8f), Offset(w * 0.84f, h * 0.34f), Offset(w * 0.84f, h * 0.66f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
            }
            5 -> {
                // Background mode: power symbol (stays on).
                drawArc(
                    color = color,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = stroke,
                )
                drawLine(color, Offset(cx, h * 0.08f), Offset(cx, h * 0.48f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
            }
            6 -> {
                // Notifications: bell with a small clapper.
                val bell = Path().apply {
                    moveTo(w * 0.24f, h * 0.68f)
                    lineTo(w * 0.24f, h * 0.46f)
                    cubicTo(w * 0.24f, h * 0.20f, w * 0.76f, h * 0.20f, w * 0.76f, h * 0.46f)
                    lineTo(w * 0.76f, h * 0.68f)
                    lineTo(w * 0.88f, h * 0.76f)
                    lineTo(w * 0.12f, h * 0.76f)
                    close()
                }
                drawPath(bell, color, style = stroke)
                drawLine(color, Offset(w * 0.40f, h * 0.85f), Offset(w * 0.60f, h * 0.85f), strokeWidth = s * 0.10f, cap = StrokeCap.Round)
            }
            else -> {
                // Battery optimization: battery with a charge bar and a nub.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.10f, h * 0.26f),
                    size = Size(w * 0.68f, h * 0.48f),
                    cornerRadius = CornerRadius(s * 0.10f),
                    style = stroke,
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.20f, h * 0.36f),
                    size = Size(w * 0.32f, h * 0.28f),
                    cornerRadius = CornerRadius(s * 0.04f),
                )
                drawLine(color, Offset(w * 0.86f, h * 0.41f), Offset(w * 0.86f, h * 0.59f), strokeWidth = s * 0.12f, cap = StrokeCap.Round)
            }
        }
    }
}
