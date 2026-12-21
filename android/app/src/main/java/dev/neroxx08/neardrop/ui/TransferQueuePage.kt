package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.transfer.TransferItem
import dev.neroxx08.neardrop.transfer.TransferManager
import dev.neroxx08.neardrop.transfer.TransferStatus
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdProgress
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.m3.formatBytes
import dev.neroxx08.neardrop.util.rememberHaptics
import java.util.Locale

/** Send queue: every outgoing transfer with pause, resume, cancel and retry. */
@Composable
fun TransferQueuePage(onBack: () -> Unit) {
    val haptics = rememberHaptics()
    val items = TransferManager.items.toList()
    val finished = items.count { it.isFinished }
    SettingsPage(
        title = "Transfers",
        subtitle = "Send queue, speed, time left and resume after a Wi-Fi cut.",
        onBack = onBack,
        bottomBar = if (finished > 0) {
            {
                NdButton(
                    onClick = {
                        haptics.click()
                        TransferManager.clearFinished()
                    },
                    style = NdButtonStyle.Tonal,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Clear finished ($finished)", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        } else {
            null
        },
    ) {
        if (items.isEmpty()) {
            SheetCard {
                SheetCardTitle(
                    title = "No transfers yet",
                    subtitle = "Files you send appear here, with pause, resume and cancel controls.",
                )
            }
            Spacer(Modifier.height(8.dp))
        } else {
            items.forEachIndexed { index, item ->
                TransferQueueCard(
                    item = item,
                    onPause = { haptics.tick(); TransferManager.pause(item.id) },
                    onResume = { haptics.select(); TransferManager.resume(item.id) },
                    onCancel = { haptics.tick(); TransferManager.cancel(item.id) },
                    onRemove = { haptics.tick(); TransferManager.remove(item.id) },
                )
                if (index < items.lastIndex) Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun TransferQueueCard(
    item: TransferItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    SheetCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${item.destinationName} · ${item.protocol}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val denied = item.status == TransferStatus.Failed &&
                (item.error.orEmpty().contains("denied", ignoreCase = true) ||
                    item.error.orEmpty().contains("declined", ignoreCase = true))
            NdTag(
                text = when (item.status) {
                    TransferStatus.Queued -> "Queued"
                    TransferStatus.Running -> "Sending"
                    TransferStatus.Paused -> "Paused"
                    TransferStatus.Completed -> "Sent"
                    TransferStatus.Failed -> if (denied) "Denied" else "Failed"
                    TransferStatus.Cancelled -> "Cancelled"
                },
                containerColor = when (item.status) {
                    TransferStatus.Completed -> MaterialTheme.colorScheme.primaryContainer
                    TransferStatus.Failed -> MaterialTheme.colorScheme.errorContainer
                    TransferStatus.Paused, TransferStatus.Queued -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = when (item.status) {
                    TransferStatus.Completed -> MaterialTheme.colorScheme.onPrimaryContainer
                    TransferStatus.Failed -> MaterialTheme.colorScheme.onErrorContainer
                    TransferStatus.Paused, TransferStatus.Queued -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            if (item.status == TransferStatus.Running || item.status == TransferStatus.Paused) {
                NdProgress(
                    progress = { item.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = buildString {
                        val sent = item.sentBytes
                        val total = item.totalBytes
                        if (total > 0L) append("${formatBytes(sent)} / ${formatBytes(total)}")
                        else if (sent > 0L) append(formatBytes(sent))
                        if (item.speedBytesPerSec > 0.0) {
                            if (isNotEmpty()) append(" · ")
                            append(String.format(Locale.US, "%.1f MB/s", item.speedBytesPerSec / (1024.0 * 1024.0)))
                        }
                        val eta = item.etaSeconds
                        if (eta != null && eta > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append("${eta}s left")
                        }
                    }.ifBlank { if (item.status == TransferStatus.Paused) "Paused" else "Waiting…" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.status == TransferStatus.Failed && !item.error.isNullOrBlank()) {
                Text(
                    text = item.error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (item.status == TransferStatus.Queued) {
                Text(
                    text = "Waiting for the current transfer to finish.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (item.status) {
                TransferStatus.Running -> {
                    NdButton(
                        onClick = onPause,
                        style = NdButtonStyle.Tonal,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pause", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    NdButton(
                        onClick = onCancel,
                        style = NdButtonStyle.Outlined,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                TransferStatus.Queued -> {
                    NdButton(
                        onClick = onCancel,
                        style = NdButtonStyle.Outlined,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                TransferStatus.Paused -> {
                    NdButton(
                        onClick = onResume,
                        style = NdButtonStyle.Primary,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    NdButton(
                        onClick = onCancel,
                        style = NdButtonStyle.Outlined,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                TransferStatus.Failed -> {
                    NdButton(
                        onClick = onResume,
                        style = NdButtonStyle.Primary,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                    NdButton(
                        onClick = onRemove,
                        style = NdButtonStyle.Text,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Text("Remove", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
                TransferStatus.Completed, TransferStatus.Cancelled -> {
                    NdButton(
                        onClick = onRemove,
                        style = NdButtonStyle.Text,
                        height = 40.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Text("Remove", style = MaterialTheme.typography.labelMediumEmphasized)
                    }
                }
            }
        }
    }
}
