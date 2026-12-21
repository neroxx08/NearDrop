package dev.neroxx08.neardrop

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.data.Experiments
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.ui.AppScreen
import dev.neroxx08.neardrop.ui.lite.LiteApp
import dev.neroxx08.neardrop.ui.lite.LiteShare
import dev.neroxx08.neardrop.ui.theme.NearDropTheme
import dev.neroxx08.neardrop.util.DeviceProfiler
import dev.neroxx08.neardrop.util.applyConfiguredRefreshRate

class MainActivity : ComponentActivity() {
    // Bumped by notification taps so AppScreen switches to the Receive tab.
    private val receiveSignal = mutableIntStateOf(0)
    // Lite mode: files or text forwarded from ShareActivity.
    private val liteShare = mutableStateOf<LiteShare?>(null)
    private var liteShareId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        // Experimental features: load flags and run the startup crash guard before any UI.
        Experiments.load(applicationContext)
        Experiments.onStartup(applicationContext)
        // First start: detect the hardware once and apply a profile.
        // Pass the activity so the display refresh rate can be read.
        DeviceProfiler.ensureAutoProfile(this)
        AndroidReceiver.ensureStarted(applicationContext)
        BackgroundMode.resumeIfEnabled(applicationContext)
        handleOpenIntent(intent)
        applyConfiguredRefreshRate(this)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(transparent, transparent),
            navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
        )
        val store = DeviceStore(applicationContext)
        setContent {
            NearDropTheme {
                if (AppSettings.liteMode) {
                    LiteApp(
                        store = store,
                        share = liteShare.value,
                        openReceiveSignal = receiveSignal.intValue,
                        onShareConsumed = { liteShare.value = null },
                    )
                } else {
                    AppScreen(
                        store = store,
                        onPreview = {
                            startActivity(
                                Intent(this, ShareActivity::class.java)
                                    .putExtra(ShareActivity.EXTRA_DEMO, true),
                            )
                        },
                        openReceiveSignal = receiveSignal.intValue,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AndroidReceiver.setUiVisible(true)
        applyConfiguredRefreshRate(this)
    }

    override fun onPause() {
        AndroidReceiver.setUiVisible(false)
        super.onPause()
    }

    private fun handleOpenIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_RECEIVE, false) == true) {
            intent.removeExtra(EXTRA_OPEN_RECEIVE)
            receiveSignal.intValue += 1
        }
        if (AppSettings.liteMode) {
            val uris = intent.sharedUris()
            val text = intent.sharedText()
            if (uris.isNotEmpty() || !text.isNullOrBlank()) {
                liteShareId += 1
                liteShare.value = LiteShare(liteShareId, uris, text)
                // Do not process the same share again on config change.
                intent.action = Intent.ACTION_MAIN
                intent.removeExtra(Intent.EXTRA_STREAM)
                intent.removeExtra(Intent.EXTRA_TEXT)
                intent.removeExtra(Intent.EXTRA_SUBJECT)
                intent.removeExtra(Intent.EXTRA_PROCESS_TEXT)
                intent.removeExtra(Intent.EXTRA_PROCESS_TEXT_READONLY)
                intent.clipData = null
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_RECEIVE = "open_receive"
    }
}
