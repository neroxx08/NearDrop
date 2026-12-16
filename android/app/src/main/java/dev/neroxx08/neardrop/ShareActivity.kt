package dev.neroxx08.neardrop

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.IntentCompat
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.transfer.SimulatedTransferService
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.ShareScreen
import dev.neroxx08.neardrop.ui.theme.NearDropTheme
import dev.neroxx08.neardrop.util.ImageLoader
import dev.neroxx08.neardrop.util.applyHighRefreshRate

/**
 * Full-screen share target. Android opens it when the user picks NearDrop
 * in the share sheet of any app: files (photos, videos, documents...), text
 * shared from other apps, or selected text (PROCESS_TEXT).
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        applyHighRefreshRate(this, AppSettings.highRefreshRate)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(transparent, transparent),
            navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
        )

        val isDemo = intent.getBooleanExtra(EXTRA_DEMO, false)
        val uris = if (isDemo) emptyList() else intent.sharedUris()
        val text = if (isDemo) null else intent.sharedText()
        if (!isDemo && uris.isEmpty() && text.isNullOrBlank()) {
            finish()
            return
        }

        val store = DeviceStore(applicationContext)
        val transfer: TransferService = if (isDemo) {
            SimulatedTransferService()
        } else {
            HttpTransferService(applicationContext)
        }

        setContent {
            NearDropTheme {
                val preview by produceState<ImageBitmap?>(initialValue = null, uris) {
                    value = if (isDemo) {
                        null
                    } else {
                        uris.firstOrNull()?.let { ImageLoader.loadPreview(applicationContext, it) }
                    }
                }
                ShareScreen(
                    uris = uris,
                    text = text,
                    preview = preview,
                    isDemo = isDemo,
                    store = store,
                    transfer = transfer,
                    onFinished = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate(this, AppSettings.highRefreshRate)
    }

    companion object {
        const val EXTRA_DEMO = "dev.neroxx08.neardrop.extra.DEMO"
    }
}

private fun Intent.sharedUris(): List<Uri> {
    val result = mutableListOf<Uri>()
    when (action) {
        Intent.ACTION_SEND -> {
            IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)?.let(result::add)
        }
        Intent.ACTION_SEND_MULTIPLE -> {
            IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                ?.let(result::addAll)
        }
    }
    // Some apps send files through ClipData only.
    val clip = clipData
    if (clip != null) {
        for (index in 0 until clip.itemCount) {
            clip.getItemAt(index).uri?.let(result::add)
        }
    }
    if (result.isEmpty()) {
        // Some apps put the file in the intent data instead of EXTRA_STREAM.
        data?.takeIf { it.scheme == "content" || it.scheme == "file" }?.let(result::add)
    }
    return result.distinct()
}

private fun Intent.sharedText(): String? {
    val candidates = mutableListOf<CharSequence?>()
    when (action) {
        Intent.ACTION_PROCESS_TEXT -> {
            candidates.add(getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
            candidates.add(getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT_READONLY))
        }
        Intent.ACTION_SEND -> {
            candidates.add(getCharSequenceExtra(Intent.EXTRA_TEXT))
            candidates.add(getCharSequenceExtra(Intent.EXTRA_SUBJECT))
        }
    }
    clipData?.let { clip ->
        for (index in 0 until clip.itemCount) {
            candidates.add(clip.getItemAt(index).text)
        }
    }
    return candidates
        .mapNotNull { it?.toString()?.trim() }
        .firstOrNull { it.isNotEmpty() }
}
