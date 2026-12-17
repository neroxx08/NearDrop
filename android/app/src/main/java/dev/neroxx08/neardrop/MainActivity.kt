package dev.neroxx08.neardrop

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.AndroidReceiver
import dev.neroxx08.neardrop.ui.AppScreen
import dev.neroxx08.neardrop.ui.theme.NearDropTheme
import dev.neroxx08.neardrop.util.applyHighRefreshRate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        AndroidReceiver.ensureStarted(applicationContext)
        applyHighRefreshRate(this, AppSettings.highRefreshRate)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(transparent, transparent),
            navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
        )
        val store = DeviceStore(applicationContext)
        val airDropDemo = BuildConfig.DEBUG &&
            intent.getBooleanExtra(EXTRA_AIRDROP_DEMO, false)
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
                    airDropDemo = airDropDemo,
                )
            }
        }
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

    companion object {
        /** Debug-only: show fake AirDrop devices to check the Nearby AirDrop UI. */
        const val EXTRA_AIRDROP_DEMO = "dev.neroxx08.neardrop.extra.AIRDROP_DEMO"
    }
}
