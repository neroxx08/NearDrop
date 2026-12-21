package dev.neroxx08.neardrop.net

import android.Manifest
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
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.asAndroidBitmap
import dev.neroxx08.neardrop.ui.ReceiveOverlay
import dev.neroxx08.neardrop.util.ImageLoader
import io.github.d4viddf.hyperisland_kit.HyperIslandNotification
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
    private var lastProgressNotify = 0L

    override fun onCreate() {
        super.onCreate()
        AndroidReceiver.ensureStarted(applicationContext)
        AndroidReceiver.setBackgroundActive(true)
        AndroidReceiver.onArrival = { item, summary -> onArrival(item, summary) }
        AndroidReceiver.onRequest = { request -> onRequest(request) }
        AndroidReceiver.onRequestResolved = { id -> onRequestResolved(id) }
        AndroidReceiver.onTransferUpdate = { progress -> updateTransferNotification(progress) }
        AndroidReceiver.onTransferFinished = { progress ->
            updateStatusNotification(progress)
        }
        // A request that arrived while the app was open must still show in the island
        // (and as a notification) when the user leaves the app before answering it.
        AndroidReceiver.onUiHidden = {
            AndroidReceiver.pendingRequests.toList().forEach { request -> onRequest(request) }
        }
        AndroidReceiver.onUiShown = {
            cancelAllRequestNotifications()
        }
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
        if (intent?.action == ACTION_DISMISS_RECEIVED) {
            runCatching { NotificationManagerCompat.from(this).cancel(NOTIF_RECEIVED) }
            return START_STICKY
        }
        when (intent?.action) {
            ACTION_REQUEST_ALLOW, ACTION_REQUEST_DENY -> {
                val id = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
                val decision = if (intent.action == ACTION_REQUEST_DENY) "deny" else "once"
                AndroidReceiver.resolveRequest(id, decision)
                onRequestResolved(id)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        AndroidReceiver.onArrival = null
        AndroidReceiver.onRequest = null
        AndroidReceiver.onRequestResolved = null
        AndroidReceiver.onTransferUpdate = null
        AndroidReceiver.onTransferFinished = null
        AndroidReceiver.onUiHidden = null
        AndroidReceiver.onUiShown = null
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
                description = "Allow once, always trust or deny incoming devices, with Block after repeated requests."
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
            val title = "Receiving… $percent%"
            val progressDetail = TransferText.progressDetail(progress.speed, progress.etaSec)
            val detail = buildString {
                if (progress.file.isNotBlank()) append(progress.file)
                if (progressDetail.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(progressDetail)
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
                .setStyle(NotificationCompat.BigTextStyle().bigText(detailText))
            island = IslandSupport.progress(
                this,
                percent,
                title,
                progressDetail.ifBlank { progress.file.ifBlank { "Incoming file" } },
            )
        } else {
            builder.setContentTitle("NearDrop is ready")
                .setContentText("Receiving files in the background")
        }
        return IslandSupport.withIsland(builder, island)
    }

    private fun updateStatusNotification(progress: TransferProgress) {
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIF_STATUS, buildStatusNotification(progress))
        }
    }

    private fun updateTransferNotification(progress: TransferProgress) {
        if (!progress.active) return
        // Hyper Island / notification fallback: throttle updates to a few per second.
        val now = SystemClock.elapsedRealtime()
        if (now - lastProgressNotify < 350L) return
        lastProgressNotify = now
        updateStatusNotification(progress)
    }

    private fun onRequest(request: IncomingRequest) {
        if (isAppInForeground()) return
        showRequestNotification(request)
    }

    private fun onRequestResolved(id: String) {
        cancelRequestNotification(id)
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
        val deny = actionIntent(ACTION_REQUEST_DENY, 3)
        val summary = request.summaryText()
        val sizeLabel = if (request.bytes > 0) TransferText.bytes(request.bytes) else ""
        val text = buildString {
            append(request.fromName)
            append(" wants to send you ")
            append(summary)
            if (sizeLabel.isNotBlank()) append(" · ").append(sizeLabel)
        }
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
            .addAction(R.drawable.ic_notification, "Accept", allowOnce)
            .addAction(R.drawable.ic_notification, "Deny", deny)
        val island = IslandSupport.request(this, summary, sizeLabel, allowOnce, deny)
        runCatching { manager.notify(requestNotificationId(request.id), IslandSupport.withIsland(builder, island)) }
    }

    private fun cancelRequestNotification(id: String) {
        if (id.isBlank()) return
        val notifId = synchronized(requestNotificationIds) { requestNotificationIds.remove(id) } ?: return
        runCatching { NotificationManagerCompat.from(this).cancel(notifId) }
    }

    // Stable per-request ids: a hash collision used to let one request replace another's notification.
    private val requestNotificationIds = HashMap<String, Int>()
    private var nextRequestNotificationId = NOTIF_REQUEST_BASE

    private fun requestNotificationId(id: String): Int = synchronized(requestNotificationIds) {
        requestNotificationIds.getOrPut(id) {
            nextRequestNotificationId++
            if (nextRequestNotificationId > NOTIF_REQUEST_BASE + 0x0FFF) {
                nextRequestNotificationId = NOTIF_REQUEST_BASE + 1
            }
            if (requestNotificationIds.values.contains(nextRequestNotificationId)) {
                synchronized(requestNotificationIds) { requestNotificationIds.clear() }
                nextRequestNotificationId = NOTIF_REQUEST_BASE + 1
            }
            nextRequestNotificationId
        }
    }

    private fun cancelAllRequestNotifications() {
        val ids = synchronized(requestNotificationIds) {
            val list = requestNotificationIds.values.toList()
            requestNotificationIds.clear()
            list
        }
        val manager = NotificationManagerCompat.from(this)
        ids.forEach { id -> runCatching { manager.cancel(id) } }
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

    private fun onArrival(items: List<ReceivedItem>, summary: TransferSummary) {
        if (isAppInForeground() || items.isEmpty()) return
        val first = items.first()
        val fileCount = maxOf(summary.files, items.size)
        receivedCount += fileCount
        // Star animation over the current app, once per batch, when the overlay permission is on.
        if (ReceiveOverlay.canShow(this)) {
            Thread {
                val preview = if (first.mime.startsWith("image/")) {
                    runCatching {
                        runBlocking {
                            ImageLoader.loadPreview(applicationContext, first.uri, 700)?.asAndroidBitmap()
                        }
                    }.getOrNull()
                } else {
                    null
                }
                ReceiveOverlay.show(applicationContext, first, preview)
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
        val sender = items.firstNotNullOfOrNull { it.from.ifBlank { null } }
        val multi = fileCount > 1
        val title = if (multi) "$fileCount files received" else "File received"
        val size = TransferText.bytes(summary.bytes)
        val details = TransferText.summaryDetail(summary)
        val names = items.map { it.name }
        val totalLine = buildString {
            if (size.isNotBlank()) append(size)
            if (sender != null) {
                if (isNotEmpty()) append(" · ")
                append("from $sender")
            }
        }
        val text = if (multi) {
            buildString {
                append("$fileCount files")
                if (size.isNotBlank()) append(" · $size")
                if (sender != null) append(" · from $sender")
            }
        } else {
            buildString {
                append(names.firstOrNull()?.take(60).orEmpty())
                if (size.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(size)
                }
                if (sender != null) append(" · from $sender")
            }
        }
        val nameList = when {
            names.size <= 4 -> names.joinToString("\n")
            else -> names.take(4).joinToString("\n") + "\n+" + (names.size - 4) + " more"
        }
        val bigText = if (multi) {
            "Transfer finished successfully\n$details\n$nameList\n$totalLine".trim()
        } else {
            "Transfer finished successfully\n$details\n$text"
        }
        val open = openAppIntent()
        val dismiss = PendingIntent.getService(
            this,
            3,
            Intent(this, BackgroundReceiveService::class.java).setAction(ACTION_DISMISS_RECEIVED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_RECEIVED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(open)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(R.drawable.ic_notification, "Open", open)
            .addAction(R.drawable.ic_notification, "Dismiss", dismiss)
        val island = IslandSupport.received(this, summary, dismiss)
        runCatching { manager.notify(NOTIF_RECEIVED, IslandSupport.withIsland(builder, island)) }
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

    private fun isAppInForeground(): Boolean = AndroidReceiver.isUiVisible()

    companion object {
        const val ACTION_START = "dev.neroxx08.neardrop.action.START_BACKGROUND"
        const val ACTION_STOP = "dev.neroxx08.neardrop.action.STOP_BACKGROUND"
        const val ACTION_REFRESH = "dev.neroxx08.neardrop.action.REFRESH_BACKGROUND"
        const val ACTION_REQUEST_ALLOW = "dev.neroxx08.neardrop.action.REQUEST_ALLOW"
        const val ACTION_REQUEST_DENY = "dev.neroxx08.neardrop.action.REQUEST_DENY"
        const val ACTION_DISMISS_RECEIVED = "dev.neroxx08.neardrop.action.DISMISS_RECEIVED"
        const val EXTRA_REQUEST_ID = "request_id"
        private const val CHANNEL_STATUS = "background_mode"
        private const val CHANNEL_RECEIVED = "received_files"
        private const val CHANNEL_REQUEST = "transfer_requests"
        private const val NOTIF_STATUS = 1101
        private const val NOTIF_RECEIVED = 1102
        private const val NOTIF_REQUEST_BASE = 1200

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
