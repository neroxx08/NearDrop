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
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.DataCategory
import dev.neroxx08.neardrop.data.DataManager
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.formatBytes
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings → Your data: what NearDrop stores on this phone, with a size for
 * each category and a confirmed Clear action. The main action is pinned at
 * the bottom for thumb reach.
 */
@Composable
fun DataSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var refreshKey by remember { mutableIntStateOf(0) }
    var pendingConfirm by remember { mutableStateOf<String?>(null) }
    var resultNote by remember { mutableStateOf<String?>(null) }
    var resultIsError by remember { mutableStateOf(false) }
    val categories = remember(refreshKey) { DataManager.categories(context) }
    val hasData = categories.any { it.clearable && it.itemCount > 0 }

    SettingsPage(
        title = "Your data",
        subtitle = "What NearDrop stores on this phone.",
        onBack = onBack,
        bottomBar = {
            NdButton(
                onClick = {
                    haptics.click()
                    pendingConfirm = "__all__"
                },
                style = NdButtonStyle.Danger,
                height = 52.dp,
                enabled = hasData,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Clear all data",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
    ) {
        SheetCard {
            SheetCardTitle(
                title = "Stored on this phone",
                subtitle = "Nothing is uploaded to a server. Your settings and phone name stay on this phone.",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Clearing data cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "App settings, your phone name and the app version are kept when you clear data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (resultNote != null) {
            Spacer(Modifier.height(10.dp))
            SheetCard {
                Text(
                    text = resultNote.orEmpty(),
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = if (resultIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        NdSectionLabel("DATA ON THIS PHONE")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            categories.forEach { category ->
                DataCategoryCard(
                    category = category,
                    onClear = {
                        haptics.click()
                        pendingConfirm = category.id
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    val confirmId = pendingConfirm
    if (confirmId != null) {
        val confirmAll = confirmId == "__all__"
        val category = categories.firstOrNull { it.id == confirmId }
        val title = if (confirmAll) "Clear all data?" else "Clear ${category?.title?.lowercase() ?: "data"}?"
        val text = if (confirmAll) {
            buildClearAllMessage(categories)
        } else {
            clearMessage(confirmId)
        }
        ConfirmSheet(
            title = title,
            text = text,
            confirmLabel = if (confirmAll) "Clear all" else "Clear",
            onConfirm = {
                val result = if (confirmAll) DataManager.clearAll(context) else DataManager.clear(context, confirmId)
                resultIsError = !result.ok
                resultNote = if (result.ok) {
                    if (confirmAll) "All selected data was cleared." else "Data cleared."
                } else {
                    result.message ?: "Some data could not be cleared."
                }
                refreshKey += 1
                pendingConfirm = null
            },
            onDismiss = {
                haptics.tick()
                pendingConfirm = null
            },
        )
    }
}

@Composable
private fun DataCategoryCard(
    category: DataCategory,
    onClear: () -> Unit,
) {
    SheetCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NdIconBadge(
                    size = 42.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Icon(
                        imageVector = iconFor(category.id),
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = category.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary(category),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (category.id == DataManager.ID_DEVICES) {
                        Text(
                            text = "List only, no file size",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                NdButton(
                    onClick = onClear,
                    style = NdButtonStyle.Outlined,
                    height = 40.dp,
                    enabled = category.clearable && category.itemCount > 0,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                    )
                }
            }
        }
    }
}

private fun summary(category: DataCategory): String {
    val items = when (category.itemCount) {
        0 -> "Empty"
        1 -> "1 item"
        else -> "${category.itemCount} items"
    }
    return if (category.bytes > 0L) "$items · ${formatBytes(category.bytes)}" else items
}

private fun iconFor(id: String) = when (id) {
    DataManager.ID_RECEIVED -> Icons.Rounded.FolderOpen
    DataManager.ID_DEVICES -> Icons.Rounded.Devices
    DataManager.ID_CLIPBOARD -> Icons.Rounded.ContentPaste
    else -> Icons.Rounded.DeleteOutline
}

private fun clearMessage(id: String): String = when (id) {
    DataManager.ID_RECEIVED ->
        "This deletes the files saved in the NearDrop folders (Downloads, Pictures and Movies). They cannot be recovered."
    DataManager.ID_HISTORY ->
        "This removes the list of recent sent and received transfers. Your files stay on the phone."
    DataManager.ID_TEMPORARY ->
        "This deletes partial downloads, folder archives, update files and interrupted transfer data."
    DataManager.ID_DEVICES ->
        "This removes trusted, blocked and known devices. Your phone name and ID stay on this phone."
    DataManager.ID_CLIPBOARD ->
        "This clears the shared clipboard cache and sync status. Clipboard sync settings are kept in Android."
    else -> "This data will be deleted. It cannot be recovered."
}

private fun buildClearAllMessage(categories: List<DataCategory>): String {
    val lines = ArrayList<String>()
    for (category in categories) {
        if (!category.clearable) continue
        if (category.itemCount <= 0) continue
        lines.add("• ${category.title}: ${summary(category)}")
    }
    if (lines.isEmpty()) return "There is no data to clear."
    return "This deletes:\n${lines.joinToString("\n")}\n\nThis cannot be undone. App settings, your phone name and the app version are kept."
}
