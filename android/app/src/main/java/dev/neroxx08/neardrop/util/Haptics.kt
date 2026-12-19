package dev.neroxx08.neardrop.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import dev.neroxx08.neardrop.BuildConfig
import dev.neroxx08.neardrop.data.AppSettings

private fun defaultVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
}.getOrNull()

/** True when the phone has a vibrator with amplitude control (not a classic on/off motor). */
fun hasPreciseHaptics(context: Context): Boolean = runCatching {
    val vibrator = defaultVibrator(context)
    vibrator != null && vibrator.hasVibrator() && vibrator.hasAmplitudeControl()
}.getOrDefault(false)

/** What this phone's vibrator motor can do, read from the hardware. */
data class VibratorCapabilities(
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val preciseHaptics: Boolean,
    val primitives: List<String>,
    val effects: List<String>,
) {
    val strengthAdjustable: Boolean get() = hasVibrator && hasAmplitudeControl
}

/** Probes the default vibrator for amplitude control, primitives and effects. */
fun vibratorCapabilities(context: Context): VibratorCapabilities = runCatching {
    val vibrator = defaultVibrator(context)
    if (vibrator == null) {
        VibratorCapabilities(false, false, false, emptyList(), emptyList())
    } else {
        val has = vibrator.hasVibrator()
        val amplitude = has && vibrator.hasAmplitudeControl()
        val primitives = if (has && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                "Click" to VibrationEffect.Composition.PRIMITIVE_CLICK,
                "Tick" to VibrationEffect.Composition.PRIMITIVE_TICK,
                "Low tick" to VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                "Thud" to VibrationEffect.Composition.PRIMITIVE_THUD,
                "Spin" to VibrationEffect.Composition.PRIMITIVE_SPIN,
                "Quick rise" to VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                "Quick fall" to VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
            ).filter { (_, primitive) ->
                runCatching { vibrator.areAllPrimitivesSupported(primitive) }.getOrNull() == true
            }.map { it.first }
        } else {
            emptyList()
        }
        val effects = if (has && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                "Click" to VibrationEffect.EFFECT_CLICK,
                "Double click" to VibrationEffect.EFFECT_DOUBLE_CLICK,
                "Heavy click" to VibrationEffect.EFFECT_HEAVY_CLICK,
                "Tick" to VibrationEffect.EFFECT_TICK,
            ).filter { (_, effect) ->
                runCatching { vibrator.areAllEffectsSupported(effect) }.getOrNull() == 1
            }.map { it.first }
        } else {
            emptyList()
        }
        VibratorCapabilities(
            hasVibrator = has,
            hasAmplitudeControl = amplitude,
            preciseHaptics = has && amplitude,
            primitives = primitives,
            effects = effects,
        )
    }
}.getOrDefault(VibratorCapabilities(false, false, false, emptyList(), emptyList()))

/**
 * Central haptics: light ticks for UI, richer vibration patterns for
 * sending, reception, copy and errors. All calls are safe on every API level.
 */
class Haptics(private val view: View) {
    private val vibrator: Vibrator? = runCatching {
        val ctx = view.context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }.getOrNull()

    private fun perf(constant: Int) {
        if (!AppSettings.hapticsActive) return
        runCatching { view.performHapticFeedback(constant) }
    }

    /** Scales a 0..1 primitive strength with the user's Haptic strength setting. */
    private fun s(base: Float): Float =
        (base * (0.45f + 0.9f * AppSettings.hapticStrength)).coerceIn(0.05f, 1f)

    /** Scales an 1..255 amplitude with the user's Haptic strength setting. */
    private fun amp(base: Int): Int =
        (base * (0.45f + 0.9f * AppSettings.hapticStrength)).toInt().coerceIn(1, 255)

    private fun effect(effect: VibrationEffect?) {
        if (!AppSettings.hapticsActive) return
        if (effect == null) return
        val vibrator = vibrator ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(effect) }
    }

    /** True when the vibrator can play the given Android 12+ primitives. */
    private fun supports(vararg primitives: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val vibrator = vibrator ?: return false
        return runCatching { vibrator.areAllPrimitivesSupported(*primitives) }.getOrDefault(false)
    }

    /** Very light tick: toggle, chip. */
    fun tick() {
        perf(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Normal click: glass buttons, rows. */
    fun click() {
        perf(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Selection confirmed: device picked, tab confirmed, pair code digit. */
    fun select() {
        perf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            },
        )
    }

    /** Longer press: drag start, picker opened. */
    fun longPress() {
        perf(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Swipe threshold reached. */
    fun threshold() {
        perf(HapticFeedbackConstants.LONG_PRESS)
        effect(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                VibrationEffect.createOneShot(18, amp(150))
            } else {
                null
            },
        )
    }

    /** Soft proximity pulse while swiping toward send; [progress] 0..1. */
    fun approach(progress: Float) {
        val p = progress.coerceIn(0f, 1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            )
        ) {
            val strength = (0.28f + 0.55f * p).coerceIn(0.05f, 1f)
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, s(strength))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, s(strength * 0.8f), 24)
                .compose()
            effect(composition)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val duration = (9f + 8f * p).toLong()
            val amplitude = amp((60f + 110f * p).toInt())
            effect(VibrationEffect.createOneShot(duration, amplitude))
        } else {
            tick()
        }
    }

    /** Swipe send triggered: one clean bump, like two phones touching. */
    fun proximityBump() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_THUD,
            )
        ) {
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, s(0.95f))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, s(0.9f), 18)
                .compose()
            effect(composition)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            effect(VibrationEffect.createOneShot(34, amp(230)))
        } else {
            perf(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    /** Sending started: two-stage pulse. */
    fun sendStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK,
            )
        ) {
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, s(0.8f))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, s(0.75f), 45)
                .compose()
            effect(composition)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            effect(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 16, 40, 28),
                    intArrayOf(0, amp(150), 0, amp(210)),
                    -1,
                ),
            )
        } else {
            perf(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    /** File or batch sent: warm confirm pattern. */
    fun success() {
        if (BuildConfig.DEBUG) android.util.Log.d("NearDropHaptics", "success")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            )
        ) {
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, s(0.7f))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, s(0.9f), 40)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, s(0.6f), 40)
                .compose()
            effect(composition)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            effect(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 20, 45, 22, 45, 35),
                    intArrayOf(0, amp(170), 0, amp(220), 0, amp(140)),
                    -1,
                ),
            )
        } else {
            perf(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    /** Clipboard copied / synced. */
    fun copy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK,
            )
        ) {
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, s(0.9f))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, s(0.5f), 28)
                .compose()
            effect(composition)
        } else {
            tick()
        }
    }

    /** Error / rejected. */
    fun error() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            perf(HapticFeedbackConstants.REJECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            effect(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            effect(VibrationEffect.createOneShot(60, amp(180)))
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
