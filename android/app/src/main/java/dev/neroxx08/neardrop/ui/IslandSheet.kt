package dev.neroxx08.neardrop.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.net.IslandAccent
import dev.neroxx08.neardrop.net.IslandSupport
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlin.math.roundToInt

/**
 * Settings → Island page: Hyper Island switch, preview and personalization.
 * Island is only available on Xiaomi phones for now: other phones see a
 * clear unsupported message instead of the controls.
 */
@Composable
fun IslandSettingsPage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val xiaomi = remember { IslandSupport.isXiaomiPhone() }
    val supported = remember { IslandSupport.isSupported(context) }
    var islandOn by remember { mutableStateOf(AppSettings.islandEnabled) }
    var accentId by remember { mutableStateOf(AppSettings.islandAccent) }
    var style by remember { mutableStateOf(AppSettings.islandStyle) }
    var glow by remember { mutableStateOf(AppSettings.islandGlow) }
    var showSize by remember { mutableStateOf(AppSettings.islandShowSize) }
    var timeoutValue by remember { mutableFloatStateOf(0f) }
    var previewNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        timeoutValue = ((AppSettings.islandTimeoutMs - 5000) / 25000f).coerceIn(0f, 1f)
    }
    val timeoutSeconds = 5 + (timeoutValue * 25f).roundToInt()

    if (!xiaomi) {
        SettingsPage(
            title = "Island",
            subtitle = "Live updates in the system island.",
            onBack = onBack,
        ) {
            SheetCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "This phone doesn't support Island",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Island is only available on Xiaomi phones with HyperOS 3 for now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        return
    }

    // Personalization only applies to an active Hyper Island on a Xiaomi phone.
    val controlsEnabled = islandOn
    val previewEnabled = controlsEnabled && supported

    fun preview() {
        haptics.click()
        previewNote = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED ->
                "Allow notifications for NearDrop to see the preview."
            !IslandSupport.canPostNotifications(context) ->
                "Turn on notifications for NearDrop to see the preview."
            IslandSupport.showPreview(context) -> {
                haptics.success()
                "Preview sent. Check the status bar."
            }
            else -> "Hyper Island is not available on this phone right now."
        }
    }

    SettingsPage(
        title = "Island",
        subtitle = "Live updates in the system island.",
        onBack = onBack,
    ) {
        SheetCard {
            SheetToggleRow(
                title = "Hyper Island",
                subtitle = when {
                    !supported -> "Needs HyperOS 3 with Hyper Island and the Show in status bar permission for NearDrop."
                    islandOn -> "Show requests, receive progress and arrivals in the Hyper Island."
                    else -> "Off. NearDrop uses standard Android notifications."
                },
                selected = islandOn,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    islandOn = enabled
                    AppSettings.setIslandEnabled(context, enabled)
                    previewNote = null
                },
            )
            SheetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                NdButton(
                    onClick = { preview() },
                    enabled = previewEnabled,
                    style = NdButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Preview island",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = previewNote
                        ?: "Sends a sample transfer request with these settings, with Allow once / Always trust / Deny buttons that only close the preview. Block appears only after a device keeps asking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (previewNote != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SheetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "Accent color",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Used for the island border, the Allow once button and the progress bar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (controlsEnabled) 1f else 0.5f),
                )
                Spacer(Modifier.height(12.dp))
                IslandAccentRow(
                    selectedId = accentId,
                    enabled = controlsEnabled,
                    onSelect = { accent ->
                        haptics.tick()
                        accentId = accent.id
                        AppSettings.setIslandAccent(context, accent.id)
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = IslandSupport.accent(accentId).label,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = if (controlsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
            SheetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "Pill style",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tonal follows Material 3: one filled button and soft tonal buttons. Solid fills the buttons with strong colors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (controlsEnabled) 1f else 0.5f),
                )
                Spacer(Modifier.height(10.dp))
                IslandStyleGroup(
                    selected = style,
                    enabled = controlsEnabled,
                    onSelect = { next ->
                        if (style != next) {
                            haptics.select()
                            style = next
                            AppSettings.setIslandStyle(context, next)
                        }
                    },
                )
            }
            SheetDivider()
            SheetToggleRow(
                title = "Accent border",
                subtitle = "Colored outline around the island in the accent color.",
                selected = glow,
                enabled = controlsEnabled,
                onSelect = { enabled ->
                    if (!controlsEnabled) return@SheetToggleRow
                    if (enabled) haptics.select() else haptics.tick()
                    glow = enabled
                    AppSettings.setIslandGlow(context, enabled)
                },
            )
            SheetDivider()
            SheetToggleRow(
                title = "Show file size",
                subtitle = "Add the total size next to the sender name in the island.",
                selected = showSize,
                enabled = controlsEnabled,
                onSelect = { enabled ->
                    if (!controlsEnabled) return@SheetToggleRow
                    if (enabled) haptics.select() else haptics.tick()
                    showSize = enabled
                    AppSettings.setIslandShowSize(context, enabled)
                },
            )
            SheetDivider()
            SheetSliderBlock(
                title = "Visible for",
                valueText = { "$timeoutSeconds s" },
                subtitle = "How long a request stays expanded in the island before it folds back.",
                value = { timeoutValue },
                onValueChange = { v ->
                    timeoutValue = v
                    val seconds = 5 + (v * 25f).roundToInt()
                    AppSettings.setIslandTimeout(context, seconds * 1000)
                },
                startLabel = "5 s",
                endLabel = "30 s",
                enabled = controlsEnabled,
            )
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** Row of accent swatches for the Hyper Island. */
@Composable
internal fun IslandAccentRow(
    selectedId: String,
    enabled: Boolean,
    onSelect: (IslandAccent) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IslandSupport.ACCENTS.forEach { accent ->
            val selected = accent.id == selectedId
            val swatch = Color(android.graphics.Color.parseColor(accent.accent))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = when {
                            !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            selected -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape,
                    )
                    .clickable(enabled = enabled) { onSelect(accent) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (enabled) swatch else swatch.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

/** Tonal / Solid picker for the Hyper Island action pills. */
@Composable
internal fun IslandStyleGroup(
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        toggleableItem(
            checked = selected == "tonal",
            label = "Tonal",
            onCheckedChange = { if (enabled) onSelect("tonal") },
            weight = 1f,
            enabled = enabled,
        )
        toggleableItem(
            checked = selected == "solid",
            label = "Solid",
            onCheckedChange = { if (enabled) onSelect("solid") },
            weight = 1f,
            enabled = enabled,
        )
    }
}
