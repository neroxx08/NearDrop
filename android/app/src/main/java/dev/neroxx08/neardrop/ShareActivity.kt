package dev.neroxx08.neardrop

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.IntentCompat
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.nfc.NfcPhone
import dev.neroxx08.neardrop.transfer.HttpTransferService
import dev.neroxx08.neardrop.transfer.SimulatedTransferService
import dev.neroxx08.neardrop.transfer.TransferService
import dev.neroxx08.neardrop.ui.SendMode
import dev.neroxx08.neardrop.ui.ShareScreen
import dev.neroxx08.neardrop.ui.theme.NearDropTheme
import dev.neroxx08.neardrop.util.ImageLoader
import dev.neroxx08.neardrop.util.applyConfiguredRefreshRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen share target. Android opens it when the user picks NearDrop
 * in the share sheet of any app: files (photos, videos, documents...), text
 * shared from other apps, or selected text (PROCESS_TEXT).
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        // When the share sheet starts this process directly, Labs flags and the crash guard still load.
        Experiments.load(applicationContext)
        Experiments.onStartup(applicationContext)
        if (AppSettings.liteMode) {
            val action = intent.action
            val liteUris = intent.sharedUris()
            val liteText = intent.sharedText()
            if (liteUris.isEmpty() && liteText.isNullOrBlank()) {
                finish()
                return
            }
            val forward = Intent(this, MainActivity::class.java).apply {
                this.action = action
                clipData = intent.clipData
                putExtras(intent)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(forward)
            finish()
            return
        }
        applyConfiguredRefreshRate(this)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(transparent, transparent),
            navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
        )

        val isDemo = intent.getBooleanExtra(EXTRA_DEMO, false)
        val inApp = !isDemo && intent.getBooleanExtra(EXTRA_IN_APP, false)
        val initialMode = SendMode.fromId(intent.getStringExtra(EXTRA_MODE))
        val uris = if (isDemo) emptyList() else intent.sharedUris()
        val text = if (isDemo) null else intent.sharedText()
        if (!isDemo && uris.isEmpty() && text.isNullOrBlank()) {
            finish()
            return
        }
        val demoCount = if (isDemo) intent.getIntExtra(EXTRA_DEMO_COUNT, 1).coerceIn(1, 24) else 1
        // Debug builds only: pretend an NFC tap happened, to test the auto-send on the emulator.
        val testTarget = if (BuildConfig.DEBUG) {
            val host = intent.getStringExtra(EXTRA_TEST_HOST)
            val port = intent.getIntExtra(EXTRA_TEST_PORT, 0)
            if (!host.isNullOrBlank() && port in 1..65535) {
                NfcPhone(
                    name = intent.getStringExtra(EXTRA_TEST_NAME)?.takeIf { it.isNotBlank() }
                        ?: "Another phone",
                    host = host,
                    port = port,
                    token = intent.getStringExtra(EXTRA_TEST_TOKEN) ?: "test",
                )
            } else {
                null
            }
        } else {
            null
        }

        val store = DeviceStore(applicationContext)
        val transfer: TransferService = if (isDemo) {
            SimulatedTransferService()
        } else {
            HttpTransferService(applicationContext)
        }

        setContent {
            NearDropTheme {
                LaunchedEffect(Unit) { Experiments.markHealthy(applicationContext) }
                val previews by produceState<List<ImageBitmap?>>(
                    initialValue = emptyList(),
                    uris,
                    isDemo,
                ) {
                    value = if (isDemo) {
                        emptyList()
                    } else {
                        withContext(Dispatchers.IO) {
                            uris.take(FAN_PREVIEW_LIMIT).map { uri ->
                                ImageLoader.loadPreview(applicationContext, uri, 900)
                            }
                        }
                    }
                }
                ShareScreen(
                    uris = uris,
                    text = text,
                    previews = previews,
                    isDemo = isDemo,
                    inApp = inApp,
                    initialMode = initialMode,
                    demoCount = demoCount,
                    testTarget = testTarget,
                    store = store,
                    transfer = transfer,
                    onSent = { setResult(android.app.Activity.RESULT_OK) },
                    onFinished = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyConfiguredRefreshRate(this)
    }

    companion object {
        const val EXTRA_DEMO = "dev.neroxx08.neardrop.extra.DEMO"
        const val EXTRA_DEMO_COUNT = "dev.neroxx08.neardrop.extra.DEMO_COUNT"
        const val EXTRA_IN_APP = "dev.neroxx08.neardrop.extra.IN_APP"
        const val EXTRA_MODE = "dev.neroxx08.neardrop.extra.MODE"
        private const val EXTRA_TEST_HOST = "dev.neroxx08.neardrop.extra.TEST_HOST"
        private const val EXTRA_TEST_PORT = "dev.neroxx08.neardrop.extra.TEST_PORT"
        private const val EXTRA_TEST_TOKEN = "dev.neroxx08.neardrop.extra.TEST_TOKEN"
        private const val EXTRA_TEST_NAME = "dev.neroxx08.neardrop.extra.TEST_NAME"
        private const val FAN_PREVIEW_LIMIT = 6
    }
}

internal fun Intent.sharedUris(): List<Uri> {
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

internal fun Intent.sharedText(): String? {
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
