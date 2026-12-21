package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.Experiment
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdSwitch
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Settings → Experimental features (Labs) page: master switch, warning,
 * per-feature switches, known bugs and Report a bug. Off by default; the
 * remote kill switch (experiments.json) and the startup crash guard still
 * apply.
 */
@Composable
fun ExperimentalSettingsPage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var experimentalOn by remember { mutableStateOf(Experiments.enabled) }
    var feedbackExperiment by remember { mutableStateOf<Experiment?>(null) }

    SettingsPage(
        title = "Experimental features",
        subtitle = "Try unfinished features before everyone else.",
        onBack = onBack,
    ) {
        SheetCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Use at your own risk",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "These features may be unstable or cause crashes. They are off by default and can be turned off remotely at any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SheetCard {
            SheetToggleRow(
                title = "Enable experimental features",
                subtitle = "Turn on Labs to try the unfinished features below.",
                selected = experimentalOn,
                onSelect = { enabled ->
                    if (enabled) haptics.select() else haptics.tick()
                    experimentalOn = enabled
                    Experiments.setEnabled(context, enabled)
                },
            )
        }

        Experiments.notice?.let { message ->
            Spacer(Modifier.height(10.dp))
            SheetCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (experimentalOn) {
            Experiments.ALL.forEach { experiment ->
                val on = Experiments.isOn(experiment.id)
                val remotelyOff = experiment.id in Experiments.remoteDisabled
                Spacer(Modifier.height(10.dp))
                SheetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = experiment.name,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (experiment.addsTab != null && on) {
                                    Spacer(Modifier.width(8.dp))
                                    NdTag(
                                        text = "+${experiment.addsTab} tab",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (remotelyOff) {
                                    "Turned off remotely for now."
                                } else {
                                    experiment.description
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (remotelyOff) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        NdSwitch(
                            checked = on,
                            enabled = !remotelyOff,
                            onCheckedChange = { enabled ->
                                if (remotelyOff) return@NdSwitch
                                if (enabled) haptics.select() else haptics.tick()
                                Experiments.setFlag(context, experiment.id, enabled)
                            },
                        )
                    }
                    SheetDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 12.dp, bottom = 4.dp),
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
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        NdButton(
                            onClick = {
                                haptics.click()
                                feedbackExperiment = experiment
                            },
                            style = NdButtonStyle.Tonal,
                            height = 44.dp,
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
        Spacer(Modifier.height(12.dp))
    }

    feedbackExperiment?.let { experiment ->
        FeedbackDialog(experiment = experiment, onDismiss = { feedbackExperiment = null })
    }
}
