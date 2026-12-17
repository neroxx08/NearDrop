package dev.neroxx08.neardrop.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.neroxx08.neardrop.airdrop.AirDropDevice
import dev.neroxx08.neardrop.airdrop.AirDropScanner
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * "Nearby AirDrop" card on the Send tab. Scans Bluetooth Low Energy for Apple
 * Continuity adverts and lists the Apple devices around, with their AirDrop
 * state. Read-only: NearDrop cannot send to AirDrop.
 */
@Composable
fun AirDropNearbySection(
    modifier: Modifier = Modifier,
    demo: Boolean = false,
) {
    val context = LocalContext.current
    val scanner = remember { AirDropScanner(context) }
    var permissionsGranted by remember { mutableStateOf(demo || scanner.hasPermission()) }
    var bluetoothOn by remember { mutableStateOf(scanner.enabled) }
    var resumed by remember { mutableStateOf(true) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionsGranted = scanner.hasPermission()
    }

    // Refresh permission / Bluetooth state and clear stale devices once a second.
    LaunchedEffect(demo) {
        while (true) {
            if (!demo) {
                val granted = scanner.hasPermission()
                if (granted != permissionsGranted) permissionsGranted = granted
                val on = scanner.enabled
                if (on != bluetoothOn) bluetoothOn = on
                scanner.prune()
            }
            delay(1000)
        }
    }

    // Emulator / preview demo: feed real Apple Continuity advert bytes into the
    // same parser so the whole list can be checked without Bluetooth hardware.
    LaunchedEffect(demo) {
        if (!demo) return@LaunchedEffect
        val active = byteArrayOf(0x10, 0x05, 0x47, 0x1C, 0x11, 0x22, 0x33)
        val sharing = byteArrayOf(
            0x05, 0x12, 0x40, 0x01, 0x02, 0x03, 0x00, 0x00, 0x00, 0x00, 0x03,
            0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x88.toByte(), 0x00,
        )
        val idle = byteArrayOf(0x10, 0x05, 0x03, 0x1C, 0x0A, 0x0B, 0x0C)
        while (true) {
            scanner.ingest("demo-active", active, -46)
            scanner.ingest("demo-sharing", sharing, -61)
            scanner.ingest("demo-idle", idle, -73)
            delay(1500)
        }
    }

    val active = demo || (resumed && scanner.supported && permissionsGranted && bluetoothOn)
    DisposableEffect(demo, active) {
        if (!demo && active) scanner.start()
        onDispose { if (!demo) scanner.stop() }
    }

    val devices = scanner.devices
    val scanError = scanner.scanError
    val supported = scanner.supported
    val shape = RoundedCornerShape(24.dp)
    val glyphColor = if (active && !scanError) HaloGold else Starlight.copy(alpha = 0.45f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (AppSettings.isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.035f),
            )
            .border(1.dp, Starlight.copy(alpha = 0.08f), shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AirDropGlyph(color = glyphColor, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEARBY AIRDROP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Starlight.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        demo -> if (devices.isEmpty()) "Scanning…" else "${devices.size} Apple devices nearby"
                        !supported -> "Bluetooth LE not available on this phone."
                        !permissionsGranted -> "Allow Nearby devices to look for AirDrop."
                        !bluetoothOn -> "Bluetooth is off."
                        scanError -> "Bluetooth scan failed. Try again."
                        devices.isEmpty() -> "Scanning for Apple devices…"
                        else -> "${devices.size} Apple ${if (devices.size == 1) "device" else "devices"} nearby"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Starlight.copy(alpha = 0.78f),
                )
            }
            if (active && !scanError) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(HaloGold.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = HaloGold,
                    )
                }
            }
        }

        when {
            !demo && !supported -> {
                Spacer(Modifier.height(10.dp))
                HintText("This phone has no Bluetooth Low Energy, so nearby AirDrop devices can't be listed.")
            }
            !demo && !permissionsGranted -> {
                Spacer(Modifier.height(10.dp))
                HintText("NearDrop reads Bluetooth advertisements around you to find Apple devices with AirDrop.")
                Spacer(Modifier.height(10.dp))
                ActionPill("Allow", onClick = { permissionLauncher.launch(scanner.requiredPermissions()) })
            }
            !demo && !bluetoothOn -> {
                Spacer(Modifier.height(10.dp))
                HintText("Turn on Bluetooth to see nearby AirDrop devices.")
                Spacer(Modifier.height(10.dp))
                ActionPill("Bluetooth settings", onClick = { openBluetoothSettings(context) })
            }
            else -> {
                Spacer(Modifier.height(12.dp))
                if (devices.isEmpty()) {
                    HintText(
                        "No Apple device yet. On iPhone, open Control Center → AirDrop → " +
                            "Everyone for 10 minutes, then keep the iPhone close.",
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        devices.take(6).forEach { device ->
                            AirDropRow(device)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Shows nearby Apple devices and their AirDrop state. Sending to AirDrop is not supported yet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Starlight.copy(alpha = 0.42f),
                )
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Starlight.copy(alpha = 0.56f),
        textAlign = TextAlign.Start,
    )
}

@Composable
private fun ActionPill(text: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(HaloGold.copy(alpha = 0.16f))
            .border(1.dp, HaloGold.copy(alpha = 0.4f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = HaloGold,
        )
    }
}

@Composable
private fun AirDropRow(device: AirDropDevice) {
    val visible = device.visible
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (visible) HaloGold.copy(alpha = 0.08f) else Starlight.copy(alpha = 0.04f))
            .border(
                1.dp,
                if (visible) HaloGold.copy(alpha = 0.26f) else Starlight.copy(alpha = 0.07f),
                shape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AirDropGlyph(
            color = if (visible) HaloGold else Starlight.copy(alpha = 0.5f),
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Apple device",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Starlight,
            )
            val subtitle = listOfNotNull(
                when (device.proximity) {
                    0 -> "Very close"
                    1 -> "Close"
                    else -> "Nearby"
                },
                if (device.airDropSharing) "Sharing now" else device.activityLabel,
                if (device.wifiOn == true) "Wi-Fi on" else null,
            ).joinToString(" · ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.5f),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        val tagShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier
                .clip(tagShape)
                .background(if (visible) HaloGold.copy(alpha = 0.16f) else Starlight.copy(alpha = 0.07f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = if (visible) "AirDrop on" else "AirDrop off",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (visible) HaloGold else Starlight.copy(alpha = 0.5f),
            )
        }
    }
}

/** Radar-like waves used for the AirDrop section. */
@Composable
private fun AirDropGlyph(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "airdrop-glyph")
    val time = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 2000,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "airdrop-glyph-time",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val s = min(w, h)
        val center = Offset(w * 0.5f, h * 0.5f)
        drawCircle(color = color, radius = s * 0.09f, center = center)
        val t = time.value
        for (ring in 0..2) {
            val wave = (t + ring * 0.28f) % 1f
            val alpha = (0.22f + 0.7f * sin(PI * wave.toDouble()).toFloat()).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = s * (0.2f + 0.22f * ring + 0.08f * wave),
                center = center,
                style = Stroke(width = s * 0.075f, cap = StrokeCap.Round),
            )
        }
    }
}

private fun openBluetoothSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
