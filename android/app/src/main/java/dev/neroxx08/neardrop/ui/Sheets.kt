package dev.neroxx08.neardrop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.net.DiscoveredPc
import dev.neroxx08.neardrop.net.NearDropClient
import dev.neroxx08.neardrop.net.NearDropException
import dev.neroxx08.neardrop.ui.m3.DeviceKindGlyph
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdEmptyHint
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdLoadingIndicator
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.ui.m3.PulsingDot
import dev.neroxx08.neardrop.ui.m3.RadarGlyph
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.ui.theme.Danger
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets any button inside a Material bottom sheet close it with the sheet animation. */
val LocalSheetDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Official Material 3 Expressive modal bottom sheet used by every NearDrop
 * sheet. The content scrolls inside a bounded column so long settings sheets
 * stay comfortable on every screen size.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NdBottomSheet(
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var closing by remember { mutableStateOf(false) }
    val dismissSheet: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                runCatching { sheetState.hide() }
                onDismiss()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = {
            if (!closing) {
                closing = true
                onDismiss()
            }
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        CompositionLocalProvider(LocalSheetDismiss provides dismissSheet) {
            if (footer != null) {
                // Pinned footer: the content scrolls on its own, actions stay visible.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .padding(horizontal = 20.dp)
                        .padding(top = 4.dp, bottom = 20.dp)
                        .navigationBarsPadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        content = content,
                    )
                    Spacer(Modifier.height(10.dp))
                    footer()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 4.dp, bottom = 20.dp)
                        .navigationBarsPadding(),
                    content = content,
                )
            }
        }
    }
}

/** Full settings panel: expressive title, optional subtitle and scrollable content. */
@Composable
fun SettingsPanelSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle(title = title, subtitle = subtitle)
        Spacer(Modifier.height(16.dp))
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (subtitle != null) {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
fun DevicePickerSheet(
    devices: List<Device>,
    destinationId: String?,
    onSelect: (Device) -> Unit,
    onDelete: (Device) -> Unit,
    onAddDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle("Destination device", "Files, photos and text go to the selected device.")
        Spacer(Modifier.height(16.dp))
        if (devices.isEmpty()) {
            NdCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NdEmptyHint("No device yet. Add a nearby PC or phone to start sending.")
            }
            Spacer(Modifier.height(14.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                devices.forEachIndexed { index, device ->
                    Box(Modifier.fillMaxWidth().rememberEnter(delayMillis = index * 50, slide = 10.dp)) {
                        DevicePickCard(
                            device = device,
                            selected = device.id == destinationId,
                            haptics = haptics,
                            onSelect = { onSelect(device) },
                            onDelete = { onDelete(device) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.click()
                    onAddDevice()
                },
                modifier = Modifier.weight(1f),
                style = NdButtonStyle.Tonal,
            ) {
                Text("Add device", style = MaterialTheme.typography.labelLarge)
            }
            NdButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                style = NdButtonStyle.Outlined,
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DevicePickCard(
    device: Device,
    selected: Boolean,
    haptics: Haptics,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    NdCard(
        onClick = {
            haptics.select()
            onSelect()
        },
        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.largeIncreased,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                PulsingDot(MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(20.dp), active = false)
            }
            Spacer(Modifier.width(10.dp))
            val glyphColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            NdIconBadge(
                size = 38.dp,
                containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = glyphColor,
            ) {
                DeviceKindGlyph(kind = if (device.kind == "android") 1 else 0, color = glyphColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${device.host}:${device.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Spacer(Modifier.width(6.dp))
                NdTag(
                    text = "Selected",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
            IconButton(
                onClick = {
                    haptics.longPress()
                    onDelete()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${device.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun RenameDeviceSheet(
    device: Device,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    var name by remember { mutableStateOf(device.name) }
    NdBottomSheet(onDismiss = onDismiss) {
        SheetTitle("Rename device", "This name is shown on this phone only.")
        Spacer(Modifier.height(16.dp))
        NdTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            modifier = Modifier.fillMaxWidth(),
            label = "Device name",
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (name.isNotBlank()) {
                    haptics.select()
                    onRename(name.trim())
                }
            }),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NdButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                style = NdButtonStyle.Outlined,
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
            NdButton(
                onClick = {
                    haptics.select()
                    onRename(name.trim())
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                Text("Save name", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconContentColor = MaterialTheme.colorScheme.error,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            NdButton(
                onClick = {
                    haptics.longPress()
                    onConfirm()
                },
                style = NdButtonStyle.Danger,
                height = 44.dp,
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
