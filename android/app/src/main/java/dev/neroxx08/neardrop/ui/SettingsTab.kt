package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdHeader
import dev.neroxx08.neardrop.ui.m3.NdIconBadge
import dev.neroxx08.neardrop.ui.m3.NdSearchField
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings home: categories grouped by topic (sharing, appearance, system, app)
 * with a search field that filters both category names and the settings inside
 * them. Each category opens a focused sheet.
 */
@Composable
fun SettingsTab(
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
    onPreviewAnimation: () -> Unit = {},
    onOpenSetup: () -> Unit = {},
    availableUpdateVersion: String? = null,
) {
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val showSetup = matches(
        q,
        "Setup guide Get started onboarding first run name background battery notifications Wi-Fi ready help",
    )
    val showDevices = matches(
        q,
        "Devices phone name trusted blocked whitelist blacklist pair computer nearby add device",
    )
    val showPermissions = matches(
        q,
        "Permissions background mode notifications overlay battery optimization NFC Wi-Fi network vibrate install updates accessibility",
    )
    val showPersonalization = matches(
        q,
        "Personalization animations appearance accent color spectrum rainbow hue theme mode dark background colour color slider send animation speed stars suction force preview expressive material you presets corner roundness shape square round glow background glow effects reduce motion tab transitions",
    )
    val showMotion = matches(
        q,
        "Motion haptics vibration vibrator strength feedback touch buzz motor amplitude capabilities",
    )
    val showPerformance = matches(
        q,
        "Performance auto detection detect hardware device profile profiles tier refresh rate screen smoothness",
    )
    val showMiscellaneous = matches(
        q,
        "Miscellaneous misc island hyper island hyperisland super island hyperos xiaomi redmi poco samsung now bar live alerts preview accent color colour style tonal solid border glow timeout duration file size extras experimental features labs test tests beta preview bug bugs",
    )
    val showUpdates = matches(
        q,
        "Updates update check updates upgrade version beta channel receive beta versions automatic update install what's new changelog",
    )
    val showAbout = matches(
        q,
        "About version build lite low-end mode switch feedback review bug report credits info",
    )
    val anything = showSetup || showDevices || showPermissions || showPersonalization || showMotion ||
        showPerformance || showMiscellaneous || showUpdates || showAbout

    fun closeAnd(action: () -> Unit) {
        keyboard?.hide()
        focus.clearFocus()
        haptics.click()
        action()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 148.dp),
        ) {
            Box(modifier = Modifier.rememberEnter()) {
                NdHeader(
                    title = "Settings",
                    subtitle = "Make NearDrop yours.",
                    center = true,
                )
            }
            Spacer(Modifier.height(20.dp))
            Box(modifier = Modifier.rememberEnter(delayMillis = 50)) {
                NdSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search settings",
                    trailing = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    } else null,
                )
            }
            Spacer(Modifier.height(22.dp))

            if (!anything) {
                NdCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rememberEnter(delayMillis = 40),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.extraLargeIncreased,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "No settings match “${query.trim()}”.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Try: updates, beta, permissions, background, accent, devices, experimental.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // SHARING: everything needed to send and receive.
            if (showSetup || showDevices || showPermissions) {
                SettingsSection("SHARING")
                if (showSetup) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Setup guide",
                        subtitle = "Phone name, background receiving, battery and Wi-Fi",
                        icon = Icons.Rounded.Shield,
                        delay = 55,
                    ) {
                        closeAnd { onOpenSetup() }
                    }
                }
                if (showDevices) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Devices",
                        subtitle = "Phone name, trusted and blocked devices",
                        icon = Icons.Rounded.Devices,
                        delay = 70,
                    ) {
                        closeAnd { onOpenDevices() }
                    }
                }
                if (showPermissions) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Permissions",
                        subtitle = "Background mode, notifications, NFC, Wi-Fi and battery",
                        icon = Icons.Rounded.Shield,
                        delay = 85,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Permissions) }
                    }
                }
            }

            // LOOK AND FEEL: appearance and haptics.
            if (showPersonalization || showMotion) {
                SettingsSection("LOOK AND FEEL")
                if (showPersonalization) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Personalization",
                        subtitle = "Animations, theme and accent color",
                        icon = Icons.Rounded.AutoAwesome,
                        delay = 100,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Personalization) }
                    }
                }
                if (showMotion) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Motion",
                        subtitle = if (AppSettings.hapticsSupported) {
                            "Haptics and vibrator strength"
                        } else {
                            "Haptics not supported on this phone"
                        },
                        icon = Icons.Rounded.Vibration,
                        delay = 115,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Motion) }
                    }
                }
            }

            // SYSTEM: performance and extra phone features.
            if (showPerformance || showMiscellaneous) {
                SettingsSection("SYSTEM")
                if (showPerformance) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Performance",
                        subtitle = "Auto-detection, profiles and refresh rate",
                        icon = Icons.Rounded.Speed,
                        delay = 130,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Performance) }
                    }
                }
                if (showMiscellaneous) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Miscellaneous",
                        subtitle = "Hyper Island, experimental features and extras",
                        icon = Icons.Rounded.Widgets,
                        delay = 145,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Miscellaneous) }
                    }
                }
            }

            // APP: updates and about.
            if (showUpdates || showAbout) {
                SettingsSection("APP")
                if (showUpdates) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Updates",
                        subtitle = if (availableUpdateVersion != null) {
                            "Update available · $availableUpdateVersion · V${BuildConfig.VERSION_NAME}"
                        } else {
                            "Check updates, beta channel · V${BuildConfig.VERSION_NAME}"
                        },
                        icon = Icons.Rounded.Info,
                        delay = 155,
                        dot = availableUpdateVersion != null,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Updates) }
                    }
                }
                if (showAbout) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "About",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}, What's new, Lite mode and feedback",
                        icon = Icons.Rounded.Info,
                        delay = 170,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.About) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(label: String) {
    NdSectionLabel(
        text = label,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp, top = 4.dp),
    )
}

@Composable
private fun SettingsCategoryRow(
    haptics: Haptics,
    title: String,
    subtitle: String,
    icon: ImageVector,
    delay: Int,
    dot: Boolean = false,
    onClick: () -> Unit,
) {
    val categoryColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = MaterialTheme.colorScheme.onSurface,
        supportingColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        trailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NdCard(
        modifier = Modifier
            .fillMaxWidth()
            .rememberEnter(delayMillis = delay),
        onClick = {
            haptics.click()
            onClick()
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentPadding = PaddingValues(0.dp),
    ) {
        ListItem(
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (dot) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                    }
                }
            },
            supportingContent = {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                )
            },
            leadingContent = {
                NdIconBadge(size = 44.dp) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                )
            },
            colors = categoryColors,
        )
    }
    Spacer(Modifier.height(10.dp))
}

/** True when [query] is empty or matches one of the keys. */
private fun matches(query: String, vararg keys: String): Boolean {
    if (query.isEmpty()) return true
    return keys.any { key ->
        val lower = key.lowercase()
        lower.contains(query) ||
            lower.split(' ', '/', ',', '&').any { word -> word.isNotEmpty() && word.startsWith(query) }
    }
}
