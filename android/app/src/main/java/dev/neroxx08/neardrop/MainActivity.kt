package dev.neroxx08.neardrop

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.net.BackgroundMode
import dev.neroxx08.neardrop.ui.AppScreen
import dev.neroxx08.neardrop.ui.theme.NearDropTheme
import dev.neroxx08.neardrop.util.applyHighRefreshRate

class MainActivity : ComponentActivity() {
    // Bumped by notification taps so AppScreen switches to the Receive tab.
    private val receiveSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        AndroidReceiver.ensureStarted(applicationContext)
        BackgroundMode.resumeIfEnabled(applicationContext)
        handleOpenIntent(intent)
        applyHighRefreshRate(this, AppSettings.highRefreshRate)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(transparent, transparent),
            navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
        )
        val store = DeviceStore(applicationContext)
        setContent {
            NearDropTheme {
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate(this, AppSettings.highRefreshRate)
    }

    override fun onStop() {
        // Switching the launcher alias closes the task that started from the old
        // alias, so do it once the app goes to the background.
        AppSettings.syncLauncherIcon(applicationContext)
        super.onStop()
    }

    private fun handleOpenIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_RECEIVE, false) == true) {
            intent.removeExtra(EXTRA_OPEN_RECEIVE)
            receiveSignal.intValue += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_RECEIVE = "open_receive"
    }
}
