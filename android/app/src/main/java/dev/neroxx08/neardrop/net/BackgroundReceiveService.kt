package dev.neroxx08.neardrop.net

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.asAndroidBitmap
import dev.neroxx08.neardrop.ui.ReceiveOverlay
import dev.neroxx08.neardrop.util.ImageLoader
import kotlinx.coroutines.runBlocking
import dev.neroxx08.neardrop.MainActivity
import dev.neroxx08.neardrop.R

/**
 * Background mode: keeps [AndroidReceiver] alive while NearDrop is away so
 * nearby NearDrop phones still see this phone on Wi-Fi and can send files to
 * it. It runs as a foreground service with a small ongoing notification.
 * When a file lands while the app is not visible, a second notification tells
 * the user and opens the Receive tab.
 */
class BackgroundReceiveService : Service() {
    private var receivedCount = 0

    override fun onCreate() {
        super.onCreate()
        AndroidReceiver.ensureStarted(applicationContext)
        AndroidReceiver.setBackgroundActive(true)
        AndroidReceiver.onArrival = { item -> onArrival(item) }
        createChannels()
        running = true
        val started = runCatching { startInForeground() }.isSuccess
        if (!started) {
            running = false
            BackgroundMode.markEnabled(applicationContext, false)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            BackgroundMode.markEnabled(applicationContext, false)
            stopSelf()
            return START_NOT_STICKY
        }
        // ACTION_START or a system restart: make sure the notification is up.
        if (!runCatching { startInForeground() }.isSuccess) {
            BackgroundMode.markEnabled(applicationContext, false)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        AndroidReceiver.onArrival = null
        AndroidReceiver.setBackgroundActive(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground() {
        val notification = buildStatusNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_STATUS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIF_STATUS, notification)
        }
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STATUS,
                "Background mode",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shown while NearDrop can receive files in the background."
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RECEIVED,
                "Received files",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Alerts when a file arrives while NearDrop is in the background."
            },
        )
    }

    private fun buildStatusNotification(): Notification {
        val open = openAppIntent()
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, BackgroundReceiveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("NearDrop is ready")
            .setContentText("Receiving files in the background")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_notification, "Turn off", stop)
            .build()
    }

    private fun onArrival(item: ReceivedItem) {
        if (isAppInForeground()) return
        receivedCount++
        // Star animation over the current app, when the overlay permission is on.
        if (ReceiveOverlay.canShow(this)) {
            Thread {
                val preview = if (item.mime.startsWith("image/")) {
                    runCatching {
                        runBlocking {
                            ImageLoader.loadPreview(applicationContext, item.uri, 700)?.asAndroidBitmap()
                        }
                    }.getOrNull()
                } else {
                    null
                }
                ReceiveOverlay.show(applicationContext, item, preview)
            }.start()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) return
        val sender = item.from.ifBlank { null }
        val title = if (receivedCount == 1) "File received" else "$receivedCount files received"
        val text = if (sender == null) "${item.name} saved" else "${item.name} from $sender"
        val notification = NotificationCompat.Builder(this, CHANNEL_RECEIVED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { manager.notify(NOTIF_RECEIVED, notification) }
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_OPEN_RECEIVE, true)
        }
        return PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun isAppInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    companion object {
        const val ACTION_START = "dev.neroxx08.neardrop.action.START_BACKGROUND"
        const val ACTION_STOP = "dev.neroxx08.neardrop.action.STOP_BACKGROUND"
        const val ACTION_REFRESH = "dev.neroxx08.neardrop.action.REFRESH_BACKGROUND"
        private const val CHANNEL_STATUS = "background_mode"
        private const val CHANNEL_RECEIVED = "received_files"
        private const val NOTIF_STATUS = 1101
        private const val NOTIF_RECEIVED = 1102

        /** True while the foreground service is alive; the UI observes it. */
        var running by mutableStateOf(false)
            private set
    }
}

/** Saved choice and start/stop commands for the background receiver. */
object BackgroundMode {
    private const val PREFS = "neardrop"
    private const val KEY_ENABLED = "background_mode"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    internal fun markEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Turns background mode on and starts the foreground service. Call from the foreground. */
    fun enable(context: Context) {
        val app = context.applicationContext
        markEnabled(app, true)
        val intent = Intent(app, BackgroundReceiveService::class.java)
            .setAction(BackgroundReceiveService.ACTION_START)
        runCatching { ContextCompat.startForegroundService(app, intent) }
            .onFailure { markEnabled(app, false) }
    }

    /** Re-posts the ongoing notification, e.g. after notifications were allowed. */
    fun refreshNotification(context: Context) {
        val app = context.applicationContext
        if (!BackgroundReceiveService.running) return
        runCatching {
            app.startService(
                Intent(app, BackgroundReceiveService::class.java)
                    .setAction(BackgroundReceiveService.ACTION_REFRESH),
            )
        }
    }

    /** Turns background mode off and stops the foreground service. */
    fun disable(context: Context) {
        val app = context.applicationContext
        markEnabled(app, false)
        runCatching {
            app.stopService(Intent(app, BackgroundReceiveService::class.java))
        }
    }

    /** Starts the service at app open when the user left background mode on. */
    fun resumeIfEnabled(context: Context) {
        if (isEnabled(context)) enable(context)
    }
}
