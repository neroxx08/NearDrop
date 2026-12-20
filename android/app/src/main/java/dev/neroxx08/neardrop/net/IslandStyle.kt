package dev.neroxx08.neardrop.net

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.MainActivity
import dev.neroxx08.neardrop.R
import dev.neroxx08.neardrop.data.AppSettings
import io.github.d4viddf.hyperisland_kit.HyperAction
import io.github.d4viddf.hyperisland_kit.HyperIslandNotification
import io.github.d4viddf.hyperisland_kit.HyperPicture
import io.github.d4viddf.hyperisland_kit.models.CircularProgressInfo
import io.github.d4viddf.hyperisland_kit.models.ImageTextInfoLeft
import io.github.d4viddf.hyperisland_kit.models.ImageTextInfoRight
import io.github.d4viddf.hyperisland_kit.models.PicInfo
import io.github.d4viddf.hyperisland_kit.models.ProgressTextInfo
import io.github.d4viddf.hyperisland_kit.models.TextInfo

/** One selectable accent palette for the Hyper Island (light and dark color roles). */
data class IslandAccent(
    val id: String,
    val label: String,
    val accent: String,
    val primary: String,
    val onPrimary: String,
    val primaryDark: String,
    val onPrimaryDark: String,
    val container: String,
    val onContainer: String,
    val containerDark: String,
    val onContainerDark: String,
)

/**
 * Hyper Island support and builders shared by the background receiver and the
 * Preview button in Settings → Miscellaneous → Island.
 */
object IslandSupport {
    const val PREVIEW_NOTIF_ID = 1103
    const val ACTION_PREVIEW = "dev.neroxx08.neardrop.action.ISLAND_PREVIEW"

    private const val CHANNEL_REQUEST = "transfer_requests"
    private const val ISLAND_PIC = "neardrop_icon"

    // Material 3 color roles for the request pills that do not depend on the accent.
    private const val M3_ERROR_CONTAINER = "#FFDAD6"
    private const val M3_ON_ERROR_CONTAINER = "#93000A"
    private const val M3_ERROR_CONTAINER_DARK = "#93000A"
    private const val M3_ON_ERROR_CONTAINER_DARK = "#FFDAD6"
    private const val DENY_TONAL = "#E6E0E9"
    private const val DENY_ON_TONAL = "#1D1B20"
    private const val DENY_TONAL_DARK = "#36343B"
    private const val DENY_ON_TONAL_DARK = "#E6E0E9"
    private const val SOLID_DENY = "#475569"
    private const val SOLID_DENY_DARK = "#64748B"
    private const val SOLID_BLOCK = "#DC2626"
    private const val SOLID_BLOCK_DARK = "#EF4444"
    private const val SOLID_ON = "#FFFFFF"

    val ACCENTS: List<IslandAccent> = listOf(
        IslandAccent(
            id = "blue", label = "Blue", accent = "#3B82F6",
            primary = "#2563EB", onPrimary = "#FFFFFF",
            primaryDark = "#A8C7FA", onPrimaryDark = "#062E6F",
            container = "#D7E3FF", onContainer = "#0B2E6B",
            containerDark = "#2F4567", onContainerDark = "#D7E3FF",
        ),
        IslandAccent(
            id = "violet", label = "Violet", accent = "#8B5CF6",
            primary = "#6750A4", onPrimary = "#FFFFFF",
            primaryDark = "#D0BCFF", onPrimaryDark = "#381E72",
            container = "#E8DEF8", onContainer = "#2B1D47",
            containerDark = "#4A3A66", onContainerDark = "#E8DEF8",
        ),
        IslandAccent(
            id = "green", label = "Green", accent = "#22C55E",
            primary = "#146C2E", onPrimary = "#FFFFFF",
            primaryDark = "#7DDB8E", onPrimaryDark = "#00210A",
            container = "#C5EFCC", onContainer = "#0B3B18",
            containerDark = "#24522F", onContainerDark = "#C5EFCC",
        ),
        IslandAccent(
            id = "orange", label = "Orange", accent = "#F59E0B",
            primary = "#8B5000", onPrimary = "#FFFFFF",
            primaryDark = "#FFB870", onPrimaryDark = "#2D1600",
            container = "#FFDDB8", onContainer = "#2D1600",
            containerDark = "#5E3C0E", onContainerDark = "#FFDDB8",
        ),
        IslandAccent(
            id = "pink", label = "Pink", accent = "#EC4899",
            primary = "#A82C73", onPrimary = "#FFFFFF",
            primaryDark = "#FFB0D0", onPrimaryDark = "#3E0021",
            container = "#FFD8E7", onContainer = "#3E0021",
            containerDark = "#5E2146", onContainerDark = "#FFD8E7",
        ),
        IslandAccent(
            id = "teal", label = "Teal", accent = "#14B8A6",
            primary = "#006A60", onPrimary = "#FFFFFF",
            primaryDark = "#4FD8C4", onPrimaryDark = "#00201C",
            container = "#B8F0E4", onContainer = "#00201C",
            containerDark = "#0E4D45", onContainerDark = "#B8F0E4",
        ),
    )

    fun accent(id: String?): IslandAccent =
        ACCENTS.firstOrNull { it.id == id } ?: ACCENTS.first()

    /** True on Xiaomi, Redmi and POCO phones (they all report their brand as Xiaomi). */
    fun isXiaomiPhone(): Boolean =
        Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    /** True when this phone has HyperOS 3 Hyper Island and NearDrop may show in the status bar. */
    fun isSupported(context: Context): Boolean =
        runCatching { HyperIslandNotification.isSupported(context) }.getOrDefault(false)

    /** True when the Hyper Island is available on this phone and turned on in settings. */
    fun isActive(context: Context): Boolean {
        AppSettings.load(context)
        return isXiaomiPhone() && AppSettings.islandEnabled && isSupported(context)
    }

    /** Adds Hyper Island extras and JSON when supported; returns the plain notification otherwise. */
    fun withIsland(builder: NotificationCompat.Builder, island: HyperIslandNotification?): Notification {
        if (island != null) {
            runCatching { builder.addExtras(island.buildResourceBundle()) }
        }
        val notification = builder.build()
        if (island != null) {
            runCatching { notification.extras?.putString("miui.focus.param", island.buildJsonParam()) }
        }
        return notification
    }

    private fun islandBuilder(context: Context, ticker: String): HyperIslandNotification =
        HyperIslandNotification.Builder(context.applicationContext, "neardrop", ticker)
            .addPicture(HyperPicture(ISLAND_PIC, context.applicationContext, R.drawable.ic_island_icon))
            .setSmallWindowTarget("${context.packageName}.MainActivity")

    private fun glowColor(): String? {
        return if (AppSettings.islandGlow) accent(AppSettings.islandAccent).accent else null
    }

    /**
     * Incoming request: collapsed island shows the white NearDrop mark with "NearDrop request",
     * expanded island puts the sender and file count on the left and the size on the right,
     * with Allow once / Always trust and Deny (or Block after repeated requests).
     */
    fun request(
        context: Context,
        fromName: String,
        count: String,
        size: String,
        allowOnce: PendingIntent,
        alwaysTrust: PendingIntent,
        deny: PendingIntent,
        block: PendingIntent?,
    ): HyperIslandNotification? {
        val app = context.applicationContext
        AppSettings.load(app)
        if (!isActive(app)) return null
        val accent = accent(AppSettings.islandAccent)
        val solid = AppSettings.islandStyle == "solid"
        // Material 3 Expressive pills: filled primary, tonal secondary and a neutral tonal
        // Deny (or tonal error Block when the same device keeps asking), with separate light
        // and dark color roles. The Solid style fills the buttons with strong colors.
        val allowAction = HyperAction(
            key = "allow_once", title = "Allow once", pendingIntent = allowOnce, actionIntentType = 3,
            bgColor = accent.primary, bgColorDark = accent.primaryDark,
            titleColor = accent.onPrimary, titleColorDark = accent.onPrimaryDark,
        )
        val trustAction = if (solid) {
            HyperAction(
                key = "always_trust", title = "Always trust", pendingIntent = alwaysTrust, actionIntentType = 3,
                bgColor = accent.accent, bgColorDark = accent.accent,
                titleColor = accent.onPrimary, titleColorDark = accent.onPrimaryDark,
            )
        } else {
            HyperAction(
                key = "always_trust", title = "Always trust", pendingIntent = alwaysTrust, actionIntentType = 3,
                bgColor = accent.container, bgColorDark = accent.containerDark,
                titleColor = accent.onContainer, titleColorDark = accent.onContainerDark,
            )
        }
        // Block is only offered when this device sent more than 3 requests in 5 minutes.
        val guardAction = if (block != null) {
            if (solid) {
                HyperAction(
                    key = "block", title = "Block", pendingIntent = block, actionIntentType = 3,
                    bgColor = SOLID_BLOCK, bgColorDark = SOLID_BLOCK_DARK,
                    titleColor = SOLID_ON, titleColorDark = SOLID_ON,
                )
            } else {
                HyperAction(
                    key = "block", title = "Block", pendingIntent = block, actionIntentType = 3,
                    bgColor = M3_ERROR_CONTAINER, bgColorDark = M3_ERROR_CONTAINER_DARK,
                    titleColor = M3_ON_ERROR_CONTAINER, titleColorDark = M3_ON_ERROR_CONTAINER_DARK,
                )
            }
        } else if (solid) {
            HyperAction(
                key = "deny", title = "Deny", pendingIntent = deny, actionIntentType = 3,
                bgColor = SOLID_DENY, bgColorDark = SOLID_DENY_DARK,
                titleColor = SOLID_ON, titleColorDark = SOLID_ON,
            )
        } else {
            HyperAction(
                key = "deny", title = "Deny", pendingIntent = deny, actionIntentType = 3,
                bgColor = DENY_TONAL, bgColorDark = DENY_TONAL_DARK,
                titleColor = DENY_ON_TONAL, titleColorDark = DENY_ON_TONAL_DARK,
            )
        }
        val ask = "NearDrop request"
        val sender = fromName.ifBlank { "NearDrop device" }
        val sizeLabel = size.trim().removePrefix("·").trim()
        val showSize = AppSettings.islandShowSize && sizeLabel.isNotBlank()
        val from = buildString {
            append(count)
            append(" · ")
            append(sender)
            if (showSize) append(" · ").append(sizeLabel)
        }
        val right = if (showSize) {
            ImageTextInfoRight(type = 2, textInfo = TextInfo(title = sizeLabel))
        } else null
        // Collapsed island: white NearDrop mark plus the short ticker text "NearDrop request".
        // Hidden actions register the PendingIntents in the bundle used by the island text buttons.
        return islandBuilder(app, ask)
            .addHiddenAction(allowAction)
            .addHiddenAction(trustAction)
            .addHiddenAction(guardAction)
            .setBaseInfo(title = ask, content = from, pictureKey = ISLAND_PIC, type = 2)
            .setTextButtons(allowAction, trustAction, guardAction)
            .setSmallIsland(ISLAND_PIC)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = sender.take(22), content = count),
                ),
                right = right,
            )
            .setIslandConfig(
                priority = 2,
                timeout = AppSettings.islandTimeoutMs.coerceIn(5000, 60000),
                dismissible = true,
                highlightColor = glowColor(),
                needCloseAnimation = true,
            )
            .setEnableFloat(true)
    }

    fun progress(context: Context, percent: Int, title: String, detail: String): HyperIslandNotification? {
        val app = context.applicationContext
        AppSettings.load(app)
        if (!isActive(app)) return null
        val accent = accent(AppSettings.islandAccent)
        val shortDetail = detail.take(60)
        return islandBuilder(app, "NearDrop · $title")
            .setBaseInfo(title = title, content = shortDetail, pictureKey = ISLAND_PIC, type = 2)
            .setProgressBar(progress = percent, color = accent.accent)
            .setSmallIslandCircularProgress(pictureKey = ISLAND_PIC, progress = percent, color = accent.accent)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = title, content = shortDetail),
                ),
                progressText = ProgressTextInfo(
                    progressInfo = CircularProgressInfo(progress = percent, colorReach = accent.accent),
                ),
            )
            .setIslandConfig(
                priority = 2,
                dismissible = false,
                highlightColor = glowColor(),
                needCloseAnimation = true,
            )
    }

    fun received(context: Context, title: String, text: String): HyperIslandNotification? {
        val app = context.applicationContext
        AppSettings.load(app)
        if (!isActive(app)) return null
        return islandBuilder(app, "NearDrop · $title")
            .setBaseInfo(title = title, content = text, pictureKey = ISLAND_PIC, type = 2)
            .setSmallIsland(ISLAND_PIC)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = ISLAND_PIC),
                    textInfo = TextInfo(title = title, content = text.take(60)),
                ),
            )
            .setIslandConfig(
                priority = 2,
                timeout = 6000,
                dismissible = true,
                highlightColor = glowColor(),
                needCloseAnimation = true,
            )
    }

    /** True when NearDrop may post notifications right now. */
    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureRequestChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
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

    /**
     * Posts a sample transfer request in the Hyper Island with the current
     * personalization. Its buttons only dismiss the preview notification.
     */
    fun showPreview(context: Context): Boolean {
        val app = context.applicationContext
        AppSettings.load(app)
        if (!isXiaomiPhone() || !AppSettings.islandEnabled || !isSupported(app)) return false
        if (!canPostNotifications(app)) return false
        ensureRequestChannel(app)
        val count = "2 files"
        val size = " · 12.4 MB"
        val fromName = "NearDrop Test"
        val ask = "NearDrop request"
        val from = "$count · " + fromName + if (AppSettings.islandShowSize) " · 12.4 MB" else ""
        fun actionIntent(offset: Int): PendingIntent = PendingIntent.getBroadcast(
            app,
            9000 + offset,
            Intent(app, IslandPreviewReceiver::class.java).setAction(ACTION_PREVIEW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val allowOnce = actionIntent(0)
        val alwaysTrust = actionIntent(1)
        val deny = actionIntent(2)
        val island = request(app, fromName, count, size, allowOnce, alwaysTrust, deny, block = null)
        val open = PendingIntent.getActivity(
            app,
            1,
            Intent(app, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                putExtra(MainActivity.EXTRA_OPEN_RECEIVE, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(app, CHANNEL_REQUEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ask)
            .setContentText(from)
            .setStyle(NotificationCompat.BigTextStyle().bigText(from))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        return runCatching {
            NotificationManagerCompat.from(app).notify(PREVIEW_NOTIF_ID, withIsland(builder, island))
        }.isSuccess
    }
}

/** Dismisses the sample Hyper Island request posted by the Preview button. */
class IslandPreviewReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(IslandSupport.PREVIEW_NOTIF_ID)
        }
    }
}
