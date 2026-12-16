package dev.neroxx08.neardrop.clipboard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.content.ContextCompat
import dev.neroxx08.neardrop.data.Device
import dev.neroxx08.neardrop.data.DeviceStore
import dev.neroxx08.neardrop.net.NearDropClient
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Optional helper for the shared clipboard ("Auto in the background").
 *
 * - Reads the phone clipboard about every 2.5 s while the screen is on and
 *   sends new text to the paired PC.
 * - Polls the PC clipboard and writes new PC text into the phone clipboard.
 *
 * On Android 10+ an app without focus cannot read the clipboard. The service
 * therefore shows an invisible 1x1 px accessibility overlay for ~120 ms to
 * gain focus, reads/writes the clipboard, then removes it. Sensitive clips
 * (passwords, OTP) flagged by the source app are ignored.
 */
class ClipboardAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val networkExecutor = Executors.newSingleThreadExecutor()
    private val networkBusy = AtomicBoolean(false)

    private var started = false
    private var currentPackage = ""
    private var focusBusy = false
    private var overlayView: EditText? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var deviceStore: DeviceStore? = null

    private val pollTask = object : Runnable {
        override fun run() {
            if (!started) return
            mainHandler.postDelayed(this, POLL_MS)
            pollOnce()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        started = true
        deviceStore = DeviceStore(this)
        serviceInfo = (serviceInfo ?: AccessibilityServiceInfo()).apply {
            eventTypes = AccessibilityEvent.TYPE_VIEW_CLICKED or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 100
        }
        registerScreenReceiver()
        ClipPrefs.setStatus(this, ClipPrefs.STATE_ON, "Waiting for the PC clipboard")
        mainHandler.removeCallbacks(pollTask)
        mainHandler.postDelayed(pollTask, 700)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !started) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg.isNotBlank()) currentPackage = pkg
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg.isNotEmpty() && pkg != packageName) {
                    val label = buildString {
                        event.text?.forEach { append(it).append(' ') }
                        event.contentDescription?.let { append(it) }
                    }.trim().lowercase()
                    if (looksLikeCopyLabel(label)) {
                        // The app updates its clipboard right after the click.
                        mainHandler.postDelayed({ scheduleExtraPoll(380) }, 380)
                    }
                }
            }
        }
    }

    private fun looksLikeCopyLabel(label: String): Boolean {
        if (label.isEmpty() || label.length > 48) return false
        return label.contains("copi") || label.contains("copy") ||
            label.contains("duplicat") || label.contains("duplicar") ||
            label.contains("clone") || label.contains("clonar")
    }

    private fun scheduleExtraPoll(delayMs: Long) {
        if (!started) return
        mainHandler.postDelayed({ pollOnce() }, delayMs)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (!started && overlayView == null && screenReceiver == null) return
        started = false
        mainHandler.removeCallbacksAndMessages(null)
        removeOverlay()
        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Throwable) {
            }
        }
        screenReceiver = null
        networkExecutor.shutdownNow()
        ClipPrefs.setStatus(this, ClipPrefs.STATE_OFF, "Clipboard sync is off")
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                        mainHandler.removeCallbacks(pollTask)
                        mainHandler.postDelayed(pollTask, 250)
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        if (started) {
                            ClipPrefs.setStatus(
                                this@ClipboardAccessibilityService,
                                ClipPrefs.STATE_SCREEN_OFF,
                                "Sync paused: screen off",
                            )
                        }
                    }
                }
            }
        }
        screenReceiver = receiver
        try {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } catch (_: Throwable) {
            screenReceiver = null
        }
    }

    private fun isInteractive(): Boolean {
        val pm = getSystemService(PowerManager::class.java) ?: return false
        return pm.isInteractive
    }

    private fun isKeyguardLocked(): Boolean {
        val km = getSystemService(KeyguardManager::class.java) ?: return false
        return km.isKeyguardLocked
    }

    private fun isImeVisible(): Boolean = try {
        windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD && it.isActive }
    } catch (_: Throwable) {
        false
    }

    private fun ownAppHasFocus(): Boolean = try {
        windows.any {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive &&
                it.root?.packageName == packageName
        }
    } catch (_: Throwable) {
        false
    }

    // ------------------------------------------------------------------
    // Poll cycle
    // ------------------------------------------------------------------

    private fun pollOnce() {
        if (!started || focusBusy || overlayView != null) return
        if (!isInteractive()) {
            ClipPrefs.setStatus(this, ClipPrefs.STATE_SCREEN_OFF, "Sync paused: screen off")
            return
        }
        if (isKeyguardLocked()) return
        val store = deviceStore ?: DeviceStore(this).also { deviceStore = it }
        val device = store.destination()
        if (device == null || !device.isPaired) {
            ClipPrefs.setStatus(this, ClipPrefs.STATE_NO_DEVICE, "Pair a PC to sync the clipboard")
            return
        }
        if (ClipPrefs.lastDeviceId(this) != device.id) {
            ClipPrefs.resetForDevice(this, device.id)
        }
        if (!networkBusy.compareAndSet(false, true)) return

        val requestedAt = System.currentTimeMillis()
        networkExecutor.execute {
            try {
                val snapshot = NearDropClient.fetchClipboard(device, store.phoneId)
                mainHandler.post {
                    networkBusy.set(false)
                    if (started) handleSnapshot(device, store, snapshot)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    networkBusy.set(false)
                    if (started) {
                        val message = t.message?.takeIf { it.isNotBlank() } ?: "PC unreachable"
                        ClipPrefs.setStatus(this, ClipPrefs.STATE_OFFLINE, message)
                    }
                    // Keep the retry cadence calm when the PC is unreachable.
                    if (System.currentTimeMillis() - requestedAt < POLL_MS) {
                        mainHandler.removeCallbacks(pollTask)
                        mainHandler.postDelayed(pollTask, POLL_MS)
                    }
                }
            }
        }
    }

    private fun handleSnapshot(device: Device, store: DeviceStore, snapshot: NearDropClient.ClipboardSnapshot) {
        val lastSeq = ClipPrefs.lastPcSeq(this)
        val text = snapshot.text.take(MAX_CHARS)
        val lastPhone = ClipPrefs.lastPhoneText(this)

        if (snapshot.seq > lastSeq) {
            if (text.isBlank()) {
                ClipPrefs.setPcCache(this, snapshot.seq, "", snapshot.at, snapshot.from)
                ClipPrefs.setStatus(this, ClipPrefs.STATE_SYNCED, "Synced with ${device.name}", System.currentTimeMillis())
                return
            }
            if (text == lastPhone) {
                // Our own phone copy came back from the PC: just remember it.
                ClipPrefs.markPcApplied(this, snapshot.seq, text, snapshot.at, snapshot.from)
                return
            }
            // New text copied on the PC (or first sync): write it to the phone.
            writePhoneClipboardFromPc(device, snapshot.seq, text, snapshot.at, snapshot.from)
            return
        }

        // PC clipboard did not change: check whether the phone has new text.
        readPhoneClipboard { phoneText ->
            if (!started) return@readPhoneClipboard
            if (phoneText.isNullOrEmpty()) return@readPhoneClipboard
            if (phoneText.length > MAX_CHARS) return@readPhoneClipboard
            if (phoneText == ClipPrefs.lastPhoneText(this) || phoneText == ClipPrefs.lastPcText(this)) {
                ClipPrefs.setStatus(this, ClipPrefs.STATE_SYNCED, "Synced with ${device.name}", System.currentTimeMillis())
                return@readPhoneClipboard
            }
            pushPhoneClipboard(device, store, phoneText)
        }
    }

    private fun writePhoneClipboardFromPc(device: Device, seq: Int, text: String, at: Long, from: String) {
        focusBusy = true
        runWithClipboardAccess {
            val ok = writeClipboardNow(text)
            mainHandler.post {
                focusBusy = false
                if (!started) return@post
                if (ok) {
                    ClipPrefs.markPcApplied(this, seq, text, at, from)
                } else {
                    ClipPrefs.setStatus(this, ClipPrefs.STATE_ERROR, "Could not write the phone clipboard")
                }
            }
        }
    }

    private fun pushPhoneClipboard(device: Device, store: DeviceStore, text: String) {
        if (!networkBusy.compareAndSet(false, true)) return
        networkExecutor.execute {
            try {
                val seq = NearDropClient.sendClipboard(device, store.phoneId, text)
                mainHandler.post {
                    networkBusy.set(false)
                    if (started) ClipPrefs.markPhonePushed(this, seq, text)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    networkBusy.set(false)
                    if (started) {
                        ClipPrefs.setStatus(
                            this,
                            ClipPrefs.STATE_OFFLINE,
                            t.message?.takeIf { it.isNotBlank() } ?: "PC unreachable",
                        )
                    }
                }
            }
        }
    }

    private fun readPhoneClipboard(onDone: (String?) -> Unit) {
        // Never steal focus from an app while the keyboard is open (typing).
        val canUseOwnFocus = ownAppHasFocus()
        if (!canUseOwnFocus && isImeVisible()) return
        focusBusy = true
        runWithClipboardAccess {
            val text = readClipboardNow()
            mainHandler.post {
                focusBusy = false
                if (started) onDone(text)
            }
        }
    }

    // ------------------------------------------------------------------
    // Clipboard access with brief invisible focus overlay
    // ------------------------------------------------------------------

    private fun runWithClipboardAccess(action: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || ownAppHasFocus()) {
            // Android 9 and older: direct access. Our own app focused: direct access too.
            action()
            return
        }
        val wm = getSystemService(WindowManager::class.java)
        if (wm == null) {
            action()
            return
        }
        val edit = EditText(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            showSoftInputOnFocus = false
            isCursorVisible = false
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.TRANSPARENT)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
            layoutParams = ViewGroup.LayoutParams(1, 1)
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSPARENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        try {
            wm.addView(edit, params)
            overlayView = edit
            edit.requestFocus()
        } catch (_: Throwable) {
            removeOverlay()
            action()
            return
        }
        mainHandler.postDelayed({
            if (!started) {
                removeOverlay()
                return@postDelayed
            }
            try {
                action()
            } catch (_: Throwable) {
            } finally {
                removeOverlay()
            }
        }, FOCUS_DELAY_MS)
    }

    private fun removeOverlay() {
        val edit = overlayView ?: return
        overlayView = null
        try {
            getSystemService(WindowManager::class.java)?.removeView(edit)
        } catch (_: Throwable) {
        }
    }

    private fun readClipboardNow(): String? {
        val cm = getSystemService(ClipboardManager::class.java) ?: return null
        val clip = try {
            cm.primaryClip
        } catch (_: Throwable) {
            null
        } ?: return null
        if (clip.itemCount <= 0) return null
        val extras = clip.description?.extras
        if (extras != null && extras.getBoolean(SENSITIVE_EXTRA, false)) return null
        val item = clip.getItemAt(0)
        if (item.text == null) return null
        val text = item.text.toString()
        if (text.isEmpty()) return null
        return text.replace("\r\n", "\n")
    }

    private fun writeClipboardNow(text: String): Boolean {
        val cm = getSystemService(ClipboardManager::class.java) ?: return false
        return try {
            cm.setPrimaryClip(ClipData.newPlainText("NearDrop", text))
            true
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val POLL_MS = 2500L
        private const val FOCUS_DELAY_MS = 120L
        private const val MAX_CHARS = 100_000
        private const val SENSITIVE_EXTRA = "android.content.extra.IS_SENSITIVE"
    }
}
