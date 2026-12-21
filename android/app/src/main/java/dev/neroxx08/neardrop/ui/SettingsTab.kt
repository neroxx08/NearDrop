package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.net.IslandSupport
import dev.neroxx08.neardrop.ui.m3.NdCard
import dev.neroxx08.neardrop.ui.m3.NdHeader
import dev.neroxx08.neardrop.ui.m3.NdSearchField
import dev.neroxx08.neardrop.ui.m3.NdSectionLabel
import dev.neroxx08.neardrop.ui.m3.rememberEnter
import dev.neroxx08.neardrop.util.Haptics
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings home: categories grouped by topic (sharing, appearance, system, app)
 * with a search field that filters both category names and the settings inside
 * them. Each category opens a full settings page.
 */
@Composable
fun SettingsTab(
    openPanel: SettingsPanel?,
    onOpenPanel: (SettingsPanel?) -> Unit,
    onOpenDevices: () -> Unit = {},
    onPreviewAnimation: () -> Unit = {},
    availableUpdateVersion: String? = null,
) {
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val xiaomi = remember { IslandSupport.isXiaomiPhone() }
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val showDevices = matches(
        q,
        "Devices phone name trusted blocked whitelist blacklist pair computer nearby add device",
    )
    val showStatus = matches(
        q,
        "Status capabilities permissions background mode notifications overlay battery optimization NFC Wi-Fi network vibrate install updates accessibility device capabilities compatibility check wifi direct haptics protocols hardware detect detection",
    )
    val showPersonalization = matches(
        q,
        "Personalization appearance theme light dark system contrast high contrast amoled black colors colour accent spectrum rainbow hue theme dark background background glow corner roundness shape square round animations stars suction force speed presets expressive material you reduce motion tab transitions effects glow haptics vibration vibrator strength feedback touch buzz motor amplitude preview",
    )
    val showPerformance = matches(
        q,
        "Performance high refresh rate screen smoothness battery",
    )
    val showIsland = matches(
        q,
        "Island hyper island hyperisland super island hyperos xiaomi redmi poco live alerts preview accent color colour style tonal solid border glow timeout duration file size now bar",
    )
    val showExperimental = matches(
        q,
        "Experimental features labs experiment unfinished test tests beta preview bug bugs wifi direct device tab",
    )
    val showData = matches(
        q,
        "Your data data storage clear delete erase received files history cache temporary clipboard devices privacy what is stored",
    )
    val showAbout = matches(
        q,
        "About version build updates update check update upgrade what's new changelog info",
    )
    val anything = showDevices || showStatus || showPersonalization || showPerformance ||
        showIsland || showExperimental || showData || showAbout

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
                            text = "Try: updates, permissions, background, accent, devices, experimental.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // SHARING: everything needed to send and receive.
            if (showDevices || showStatus) {
                SettingsSection("SHARING")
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
                if (showStatus) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Status and capabilities",
                        subtitle = "Permissions, device capabilities and protocols",
                        icon = Icons.Rounded.Shield,
                        delay = 85,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.StatusCapabilities) }
                    }
                }
            }

            // LOOK AND FEEL: personalization.
            if (showPersonalization) {
                SettingsSection("LOOK AND FEEL")
                SettingsCategoryRow(
                    haptics = haptics,
                    title = "Personalization",
                                            subtitle = "Appearance, haptics, animations and effects",
                    icon = Icons.Rounded.AutoAwesome,
                    delay = 100,
                ) {
                    closeAnd { onOpenPanel(SettingsPanel.Personalization) }
                }
            }

            // SYSTEM: performance, island, experimental features and data.
            if (showPerformance || showIsland || showExperimental || showData) {
                SettingsSection("SYSTEM")
                if (showPerformance) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Performance",
                        subtitle = "High refresh rate for the screen",
                        icon = Icons.Rounded.Speed,
                        delay = 130,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Performance) }
                    }
                }
                if (showIsland) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Island",
                        subtitle = if (xiaomi) {
                            "Live updates in the system island"
                        } else {
                            "Not supported on this phone"
                        },
                        icon = Icons.Rounded.Widgets,
                        delay = 145,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Island) }
                    }
                }
                if (showExperimental) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Experimental features",
                        subtitle = "Try unfinished features before everyone else",
                        icon = Icons.Rounded.Science,
                        delay = 160,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Experimental) }
                    }
                }
                if (showData) {
                    SettingsCategoryRow(
                        haptics = haptics,
                        title = "Your data",
                        subtitle = "Stored files, history, cache and what to clear",
                        icon = Icons.Rounded.Storage,
                        delay = 170,
                    ) {
                        closeAnd { onOpenPanel(SettingsPanel.Data) }
                    }
                }
            }

            // APP: About (logo, version and Check update).
            if (showAbout) {
                SettingsSection("APP")
                SettingsCategoryRow(
                    haptics = haptics,
                    title = "About",
                    subtitle = if (availableUpdateVersion != null) {
                        "Version ${BuildConfig.VERSION_NAME} · update available · $availableUpdateVersion"
                    } else {
                        "Version ${BuildConfig.VERSION_NAME}"
                    },
                    icon = Icons.Rounded.Info,
                    delay = 175,
                    dot = availableUpdateVersion != null,
                ) {
                    closeAnd { onOpenPanel(SettingsPanel.About) }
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    delay: Int,
    dot: Boolean = false,
    onClick: () -> Unit,
) {
    SettingsNavCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = {
            haptics.click()
            onClick()
        },
        modifier = Modifier.rememberEnter(delayMillis = delay),
        dot = dot,
    )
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
