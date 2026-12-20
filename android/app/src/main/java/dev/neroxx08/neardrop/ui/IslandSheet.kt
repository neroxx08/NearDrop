package dev.neroxx08.neardrop.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Science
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiment
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.net.IslandAccent
import dev.neroxx08.neardrop.net.IslandSupport
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlin.math.roundToInt

/**
 * Settings → Miscellaneous sheet: phone-specific extras. The Island section
 * holds the Hyper Island switch (greyed out on phones that are not Xiaomi),
 * a Preview button and the Hyper Island personalization.
 */
@Composable
fun MiscellaneousSettingsSheet(
    onDismiss: () -> Unit,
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
    // Experimental features (Labs): master switch, per-feature flags, collapsible details.
    var experimentalOn by remember { mutableStateOf(Experiments.enabled) }
    var expandedExperiment by remember { mutableStateOf<String?>(null) }
    var feedbackExperiment by remember { mutableStateOf<Experiment?>(null) }
    LaunchedEffect(Unit) {
        timeoutValue = ((AppSettings.islandTimeoutMs - 5000) / 25000f).coerceIn(0f, 1f)
    }
    // Personalization only applies to an active Hyper Island on a Xiaomi phone.
    val controlsEnabled = xiaomi && islandOn
    val previewEnabled = controlsEnabled && supported
    val timeoutSeconds = 5 + (timeoutValue * 25f).roundToInt()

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

    SettingsPanelSheet(
        title = "Miscellaneous",
        subtitle = "Island and other extras for this phone.",
        onDismiss = onDismiss,
    ) {
        SheetCard {
            SheetCardTitle(
                title = "Island",
                subtitle = "Live updates in the system island.",
            )
            SheetDivider()
            SheetToggleRow(
                title = "Hyper Island",
                subtitle = when {
                    !xiaomi -> "Only on Xiaomi phones with HyperOS 3."
                    !supported -> "Needs HyperOS 3 with Hyper Island and the Show in status bar permission for NearDrop."
                    islandOn -> "Show requests, receive progress and arrivals in the Hyper Island."
                    else -> "Off. NearDrop uses standard Android notifications."
                },
                selected = xiaomi && islandOn,
                enabled = xiaomi,
                onSelect = { enabled ->
                    if (!xiaomi) return@SheetToggleRow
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
        Spacer(Modifier.height(12.dp))
        // Experimental Features: hidden features and tabs, off by default.
        SheetCard {
            SheetCardTitle(
                title = "Experimental Features",
                subtitle = "Try unfinished features before everyone else.",
            )
            SheetDivider()
            SheetToggleRow(
                title = "Enable experimental features",
                subtitle = "These features may be unstable and cause crashes. Off by default.",
                selected = experimentalOn,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    experimentalOn = enabled
                    expandedExperiment = null
                    Experiments.setEnabled(context, enabled)
                },
            )
            if (experimentalOn) {
                Experiments.notice?.let { message ->
                    SheetDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Experiments.ALL.forEach { experiment ->
                    val on = Experiments.isOn(experiment.id)
                    val remotelyOff = experiment.id in Experiments.remoteDisabled
                    val open = expandedExperiment == experiment.id
                    SheetDivider()
                    SheetToggleRow(
                        title = experiment.name,
                        subtitle = if (remotelyOff) {
                            "Turned off remotely for now."
                        } else {
                            experiment.description
                        },
                        selected = on,
                        enabled = !remotelyOff,
                        onSelect = { enabled ->
                            if (remotelyOff) return@SheetToggleRow
                            if (enabled) haptics.select() else haptics.tick()
                            Experiments.setFlag(context, experiment.id, enabled)
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.tick()
                                expandedExperiment = if (open) null else experiment.id
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Known bugs and feedback",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (open) "Hide details" else "Show details",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    AnimatedVisibility(visible = open) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = "Known bugs",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            experiment.knownBugs.forEach { bug ->
                                Text(
                                    text = "• $bug",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            NdButton(
                                onClick = {
                                    haptics.click()
                                    feedbackExperiment = experiment
                                },
                                style = NdButtonStyle.Tonal,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Report a bug",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SheetNote(
            "More phone extras, like a Samsung Now Bar mode, will join this Island section later.",
        )
        Spacer(Modifier.height(12.dp))
        NdButton(
            onClick = {
                haptics.click()
                onDismiss()
            },
            style = NdButtonStyle.Primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Done", style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }

    feedbackExperiment?.let { experiment ->
        FeedbackDialog(experiment = experiment, onDismiss = { feedbackExperiment = null })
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
