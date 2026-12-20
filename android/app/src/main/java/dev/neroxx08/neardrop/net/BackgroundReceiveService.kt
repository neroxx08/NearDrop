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
import io.github.d4viddf.hyperisland_kit.HyperAction
import io.github.d4viddf.hyperisland_kit.HyperIslandNotification
import io.github.d4viddf.hyperisland_kit.HyperPicture
import io.github.d4viddf.hyperisland_kit.models.CircularProgressInfo
import io.github.d4viddf.hyperisland_kit.models.ImageTextInfoLeft
import io.github.d4viddf.hyperisland_kit.models.PicInfo
import io.github.d4viddf.hyperisland_kit.models.ProgressTextInfo
import io.github.d4viddf.hyperisland_kit.models.TextInfo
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
        AndroidReceiver.onRequest = { request -> onRequest(request) }
        AndroidReceiver.onRequestResolved = { id -> cancelRequestNotification(id) }
        AndroidReceiver.onTransferUpdate = { progress -> updateTransferNotification(progress) }
        AndroidReceiver.onTransferFinished = { updateStatusNotification(AndroidReceiver.transfer) }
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
        when (intent?.action) {
            ACTION_REQUEST_ALLOW, ACTION_REQUEST_TRUST, ACTION_REQUEST_BLOCK -> {
                val id = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
                val decision = when (intent.action) {
                    ACTION_REQUEST_TRUST -> "trust"
                    ACTION_REQUEST_BLOCK -> "block"
                    else -> "once"
                }
                AndroidReceiver.resolveRequest(id, decision)
                cancelRequestNotification(id)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        AndroidReceiver.onArrival = null
        AndroidReceiver.onRequest = null
        AndroidReceiver.onRequestResolved = null
        AndroidReceiver.onTransferUpdate = null
        AndroidReceiver.onTransferFinished = null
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
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REQUEST,
                "Transfer requests",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Allow once, always trust or block incoming devices."
            },
        )
    }

    private fun buildStatusNotification(progress: TransferProgress = AndroidReceiver.transfer): Notification {
        var island: HyperIslandNotification? = null
        val open = openAppIntent()
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, BackgroundReceiveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_notification, "Turn off", stop)
        if (progress.active) {
            val percent = progress.percent.toInt().coerceIn(0, 100)
            val speed = formatSpeed(progress.speed)
            val title = "Receiving… $percent%"
            val detail = buildString {
                if (progress.file.isNotBlank()) append(progress.file)
                if (speed.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(speed)
                }
                if (progress.from.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("from ${progress.from}")
                }
            }
            val detailText = detail.ifBlank { "Incoming file" }
            builder.setContentTitle(title)
                .setContentText(detailText)
                .setProgress(100, percent, false)
                .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            island = progressIsland(percent, title, detailText)
        } else {
            builder.setContentTitle("NearDrop is ready")
                .setContentText("Receiving files in the background")
        }
        return buildWithIsland(builder, island)
    }

    private fun updateStatusNotification(progress: TransferProgress) {
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIF_STATUS, buildStatusNotification(progress))
        }
    }

    private fun updateTransferNotification(progress: TransferProgress) {
        if (!progress.active) return
        updateStatusNotification(progress)
    }

    private fun onRequest(request: IncomingRequest) {
        if (isAppInForeground()) return
        showRequestNotification(request)
    }

    private fun showRequestNotification(request: IncomingRequest) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) return
        val requestCode = request.id.hashCode() and 0x7FFFFFFF
        fun actionIntent(action: String, offset: Int): PendingIntent = PendingIntent.getService(
            this,
            requestCode + offset,
            Intent(this, BackgroundReceiveService::class.java)
                .setAction(action)
                .putExtra(EXTRA_REQUEST_ID, request.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val allowOnce = actionIntent(ACTION_REQUEST_ALLOW, 0)
        val alwaysTrust = actionIntent(ACTION_REQUEST_TRUST, 1)
        val block = actionIntent(ACTION_REQUEST_BLOCK, 2)
        val count = if (request.files == 1) "1 file" else "${request.files} files"
        val size = if (request.bytes > 0) " · ${formatBytes(request.bytes)}" else ""
        val text = "${request.fromName} wants to send $count$size"
        val builder = NotificationCompat.Builder(this, CHANNEL_REQUEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("NearDrop request")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_notification, "Allow once", allowOnce)
            .addAction(R.drawable.ic_notification, "Always trust", alwaysTrust)
            .addAction(R.drawable.ic_notification, "Block", block)
        val island = requestIsland(request.fromName, text, allowOnce, alwaysTrust, block)
        runCatching { manager.notify(requestNotificationId(request.id), buildWithIsland(builder, island)) }
    }

    private fun cancelRequestNotification(id: String) {
        if (id.isBlank()) return
        runCatching { NotificationManagerCompat.from(this).cancel(requestNotificationId(id)) }
    }

    private fun requestNotificationId(id: String): Int =
        NOTIF_REQUEST_BASE + (id.hashCode() and 0x0FFF)

    /** True on Xiaomi phones with HyperOS 3 Hyper Island and the status bar permission. */
    private fun islandSupported(): Boolean =
        runCatching { HyperIslandNotification.isSupported(this) }.getOrDefault(false)

    /** Adds Hyper Island extras and JSON when supported; returns the plain notification otherwise. */
    private fun buildWithIsland(
        builder: NotificationCompat.Builder,
        island: HyperIslandNotification?,
    ): Notification {
        if (island != null) {
            runCatching { builder.addExtras(island.buildResourceBundle()) }
        }
        val notification = builder.build()
        if (island != null) {
            runCatching { notification.extras?.putString("miui.focus.param", island.buildJsonParam()) }
        }
        return notification
    }

    private fun islandBuilder(ticker: String): HyperIslandNotification =
        HyperIslandNotification.Builder(this, "neardrop", ticker)
            .addPicture(HyperPicture(ISLAND_PIC, this, R.mipmap.ic_launcher))
            .setSmallWindowTarget("${packageName}.MainActivity")

    private fun requestIsland(
        fromName: String,
        text: String,
        allowOnce: PendingIntent,
        alwaysTrust: PendingIntent,
        block: PendingIntent,
    ): HyperIslandNotification? {
        if (!islandSupported()) return null
        val allowAction = HyperAction(
            key = "allow_once", title = "Allow once", pendingIntent = allowOnce, actionIntentType = 3,
            bgColor = "#34C759", titleColor = "#FFFFFF",
        )
        val trustAction = HyperAction(
            key = "always_trust", title = "Always trust", pendingIntent = alwaysTrust, actionIntentType = 3,
            bgColor = "#3B82F6", titleColor = "#FFFFFF",
        )
        val blockAction = HyperAction(
            key = "block", title = "Block", pendingIntent = block, actionIntentType = 3,
            bgColor = "#EF4444", titleColor = "#FFFFFF",
        )
        // Hidden actions register the PendingIntents in the bundle used by the island text buttons.
        return islandBuilder("NearDrop · ${fromName.ifBlank { "request" }}")
            .addHiddenAction(allowAction)
            .addHiddenAction(trustAction)
            .addHiddenAction(blockAction)
            .setBaseInfo(title = "NearDrop request", content = text, pictureKey = ISLAND_PIC, type = 2)
            .setTextButtons(allowAction, trustAction, blockAction)
            .setSmallIsland(ISLAND_PIC)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = fromName.ifBlank { "NearDrop request" }, content = text.take(60)),
                ),
            )
            .setIslandConfig(priority = 2, timeout = 15000, dismissible = true, needCloseAnimation = true)
            .setEnableFloat(true)
    }

    private fun progressIsland(percent: Int, title: String, detail: String): HyperIslandNotification? {
        if (!islandSupported()) return null
        val shortDetail = detail.take(60)
        return islandBuilder("NearDrop · $title")
            .setBaseInfo(title = title, content = shortDetail, pictureKey = ISLAND_PIC, type = 2)
            .setProgressBar(progress = percent, color = ISLAND_ACCENT)
            .setSmallIslandCircularProgress(pictureKey = ISLAND_PIC, progress = percent, color = ISLAND_ACCENT)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = title, content = shortDetail),
                ),
                progressText = ProgressTextInfo(
                    progressInfo = CircularProgressInfo(progress = percent, colorReach = ISLAND_ACCENT),
                ),
            )
            .setIslandConfig(priority = 2, dismissible = false, needCloseAnimation = true)
    }

    private fun receivedIsland(title: String, text: String): HyperIslandNotification? {
        if (!islandSupported()) return null
        return islandBuilder("NearDrop · $title")
            .setBaseInfo(title = title, content = text, pictureKey = ISLAND_PIC, type = 2)
            .setSmallIsland(ISLAND_PIC)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = title, content = text.take(60)),
                ),
            )
            .setIslandConfig(priority = 2, timeout = 6000, dismissible = true, needCloseAnimation = true)
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val kb = bytesPerSec / 1024.0
        return when {
            kb >= 1024 -> String.format(java.util.Locale.US, "%.1f MB/s", kb / 1024.0)
            kb >= 1 -> String.format(java.util.Locale.US, "%.0f KB/s", kb)
            else -> "$bytesPerSec B/s"
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes >= 1_073_741_824L) return String.format(java.util.Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
        if (bytes >= 1_048_576L) return String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576.0)
        if (bytes >= 1024L) return "${bytes / 1024} KB"
        return "$bytes B"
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
        val builder = NotificationCompat.Builder(this, CHANNEL_RECEIVED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        val island = receivedIsland(title, text)
        runCatching { manager.notify(NOTIF_RECEIVED, buildWithIsland(builder, island)) }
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
        const val ACTION_REQUEST_ALLOW = "dev.neroxx08.neardrop.action.REQUEST_ALLOW"
        const val ACTION_REQUEST_DENY = "dev.neroxx08.neardrop.action.REQUEST_DENY"
        const val ACTION_REQUEST_TRUST = "dev.neroxx08.neardrop.action.REQUEST_TRUST"
        const val ACTION_REQUEST_BLOCK = "dev.neroxx08.neardrop.action.REQUEST_BLOCK"
        const val EXTRA_REQUEST_ID = "request_id"
        private const val CHANNEL_STATUS = "background_mode"
        private const val CHANNEL_RECEIVED = "received_files"
        private const val CHANNEL_REQUEST = "transfer_requests"
        private const val NOTIF_STATUS = 1101
        private const val NOTIF_RECEIVED = 1102
        private const val NOTIF_REQUEST_BASE = 1200
        private const val ISLAND_PIC = "neardrop_icon"
        private const val ISLAND_ACCENT = "#3B82F6"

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
