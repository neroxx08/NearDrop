package dev.neroxx08.neardrop.ui.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import dev.neroxx08.neardrop.data.AppSettings
import kotlinx.coroutines.delay

/**
 * Shared Material 3 Expressive motion helpers.
 *
 * Every helper checks [AppSettings.reduceMotion] and [AppSettings.liteMode],
 * so a page can use the same animation everywhere without breaking the calm
 * and Lite modes.
 */
object NdMotion {
    val calm: Boolean
        get() = AppSettings.reduceMotion || AppSettings.liteMode

    /** Scales a duration for the current motion mode; 0 means no animation. */
    fun duration(ms: Int): Int = when {
        AppSettings.reduceMotion -> 0
        AppSettings.liteMode -> (ms * 0.4f).toInt().coerceAtLeast(1)
        else -> ms
    }
}

/** Expressive spring for movement (position, scale) or a short calm tween. */
@Composable
fun <T> ndSpatialSpec(): FiniteAnimationSpec<T> =
    if (NdMotion.calm) {
        tween(durationMillis = NdMotion.duration(140))
    } else {
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    }

/** Expressive spring for fade and color changes. */
@Composable
fun <T> ndEffectsSpec(): FiniteAnimationSpec<T> =
    if (NdMotion.calm) {
        tween(durationMillis = NdMotion.duration(120))
    } else {
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
    }

/** Staggered delay for a list item at [index], capped so long lists stay quick. */
@Composable
fun ndStaggerDelay(index: Int, stepMillis: Int = 35): Int =
    if (NdMotion.calm) 0 else index.coerceIn(0, 8) * stepMillis

/** Fade + scale (+ optional small rise) used when a page or card appears. */
@Composable
fun ndEnter(slideFromBottom: Boolean = true, slideFraction: Int = 14): EnterTransition {
    if (NdMotion.calm) return fadeIn(tween(durationMillis = NdMotion.duration(140)))
    val base = fadeIn(tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(300))
    return if (slideFromBottom) {
        base + slideInVertically(animationSpec = tween(340)) { it / slideFraction }
    } else {
        base
    }
}

/** Fade + scale (+ optional small fall) used when a page or card leaves. */
@Composable
fun ndExit(slideToBottom: Boolean = true, slideFraction: Int = 16): ExitTransition {
    if (NdMotion.calm) return fadeOut(tween(durationMillis = NdMotion.duration(110)))
    val base = fadeOut(tween(180)) + scaleOut(targetScale = 0.98f, animationSpec = tween(220))
    return if (slideToBottom) {
        base + slideOutVertically(animationSpec = tween(240)) { it / slideFraction }
    } else {
        base
    }
}

/**
 * Drives a 0..1 appear value with a soft spring. Returns 1 immediately when
 * reduced motion or Lite mode is on, so content is visible at once.
 */
@Composable
fun rememberNdAppear(key: Any? = Unit, delayMillis: Int = 0): Float {
    val calm = NdMotion.calm
    val progress = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(key, calm, delayMillis) {
        if (calm) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = 0.001f,
            ),
        )
    }
    return progress.value
}
