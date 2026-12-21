package dev.neroxx08.neardrop.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.Experiment
import dev.neroxx08.neardrop.data.Experiments
import java.net.URLEncoder
import java.util.Locale

/**
 * Test reviews and bug reports. The report is always shown and confirmed by the
 * person before anything leaves the phone: it opens a prefilled GitHub issue or
 * is copied to the clipboard. No log or personal data is added automatically.
 */
object AppFeedback {
    private const val ISSUES_URL = "https://github.com/neroxx08/NearDrop/issues/new"

    fun buildReport(experiment: Experiment?, severity: String, message: String): String = buildString {
        appendLine("### What happened")
        appendLine(message.trim().ifBlank { "Describe what worked, what broke, or what should change." })
        appendLine()
        appendLine("### Test details")
        appendLine("- Type: " + if (experiment != null) "Experimental feature feedback" else "Beta feedback")
        appendLine("- Severity: $severity")
        if (experiment != null) {
            appendLine("- Experiment: ${experiment.name} (${experiment.id})")
        }
        appendLine("- Version: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
        appendLine("- Channel: " + if (Experiments.isBetaVersion()) "beta" else "stable")
        appendLine("- Beta channel option: " + if (AppSettings.updateBeta) "on" else "off")
        appendLine("- Experimental features option: " + if (Experiments.enabled) "on" else "off")
        appendLine("- Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    }

    fun issueUrl(experiment: Experiment?, report: String): String {
        val title = if (experiment != null) {
            "[${if (Experiments.isBetaVersion()) "Beta" else "Experimental"}] ${experiment.name}: bug report"
        } else {
            "[Beta] Feedback on NearDrop ${BuildConfig.VERSION_NAME}"
        }
        val labels = if (experiment != null) "beta-review,experimental" else "beta-review"
        return ISSUES_URL +
            "?title=" + encode(title) +
            "&body=" + encode(report) +
            "&labels=" + encode(labels)
    }

    /** Report for a wrong device capability detection (Settings → Status and capabilities). */
    fun buildCapabilitiesReport(
        items: List<CapabilityCheck>,
        message: String,
        phoneModel: String,
    ): String = buildString {
        appendLine("### What was detected wrong")
        appendLine(message.trim().ifBlank { "Describe what this phone can or cannot do." })
        appendLine()
        appendLine("### Detected capabilities")
        items.forEach { item ->
            appendLine("- ${item.label}: ${if (item.ok) "Supported" else "Not supported"} — ${item.detail}")
        }
        appendLine()
        appendLine("### Device")
        appendLine("- Phone model: ${phoneModel.trim().ifBlank { "${Build.MANUFACTURER} ${Build.MODEL}" }}")
        appendLine("- Version: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
        appendLine("- Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }

    fun capabilitiesIssueUrl(report: String): String {
        val title = "[Bug] Device capabilities detection on NearDrop ${BuildConfig.VERSION_NAME}"
        return ISSUES_URL +
            "?title=" + encode(title) +
            "&body=" + encode(report) +
            "&labels=" + encode("bug")
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    fun openIssue(context: Context, url: String): Boolean = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)

    fun copyReport(context: Context, report: String): Boolean = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("NearDrop test review", report))
        true
    }.getOrDefault(false)

    fun isBetaChannelActive(): Boolean =
        Experiments.isBetaVersion() || AppSettings.updateBeta
}
