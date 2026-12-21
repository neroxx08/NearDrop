package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.data.Experiment
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTextField
import dev.neroxx08.neardrop.util.AppFeedback
import dev.neroxx08.neardrop.util.rememberHaptics

/**
 * Test review / bug report dialog. Used from an experiment ("Report a bug") and
 * from About → Beta feedback on beta builds. Nothing is sent without the person
 * confirming the prefilled GitHub issue, and the report can be copied instead.
 */
@Composable
fun FeedbackDialog(
    experiment: Experiment?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var message by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf("Bug") }
    var note by remember { mutableStateOf<String?>(null) }
    val severities = listOf("Bug", "Crash", "Visual")
    val report = AppFeedback.buildReport(experiment, severity, message)
    val title = if (experiment != null) "Report a bug" else "Send beta feedback"
    val subtitle = if (experiment != null) {
        "Experimental feature: ${experiment.name}"
    } else {
        "Beta test review for NearDrop ${dev.neroxx08.neardrop.BuildConfig.VERSION_NAME}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                NdTextField(
                    value = message,
                    onValueChange = { message = it.take(1500) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "What worked, what broke, or what should change?",
                    singleLine = false,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Severity",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    severities.forEach { item ->
                        NdButton(
                            onClick = {
                                haptics.tick()
                                severity = item
                            },
                            style = if (severity == item) NdButtonStyle.Tonal else NdButtonStyle.Outlined,
                            height = 36.dp,
                            contentPadding = ButtonDefaults.TextButtonContentPadding,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(item, style = MaterialTheme.typography.labelMediumEmphasized, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = note ?: "App version, channel, device and experiment are added automatically. Nothing is sent until you confirm the GitHub issue, or you can copy the report.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (note != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                NdButton(
                    onClick = {
                        haptics.tick()
                        val copied = AppFeedback.copyReport(context, report)
                        note = if (copied) "Report copied to the clipboard." else "Could not copy the report."
                    },
                    style = NdButtonStyle.Outlined,
                    height = 42.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Copy report", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = {
            NdButton(
                onClick = {
                    haptics.click()
                    val opened = AppFeedback.openIssue(context, AppFeedback.issueUrl(experiment, report))
                    note = if (opened) {
                        "Opening GitHub in your browser. Review the issue before submitting."
                    } else {
                        "Could not open a browser. Copy the report instead."
                    }
                },
                height = 44.dp,
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text("Open GitHub issue", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            ) {
                Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
