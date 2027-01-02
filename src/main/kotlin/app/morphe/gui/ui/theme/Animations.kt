/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

object Defaults {
    /** Duration used for screen exit transitions. */
    const val ANIMATION_DURATION = 220
    /** Duration used for screen-level enter transitions (navigation push). */
    const val SCREEN_ENTER_DURATION = 320
    /** Initial/target scale for screen enter/exit scale animation. */
    const val DIALOG_SCALE = 0.92f
}

/** True when the bigger animations should be cut back, from the Motion setting or the OS. */
val LocalReducedMotion = compositionLocalOf { false }

/** Returns [value], or the last non-null value it held so exiting content stays visible while animating out. */
@Composable
fun <T : Any> rememberLatest(value: T?): T? {
    val latest = remember { LatestHolder<T>() }
    if (value != null) latest.value = value
    return value ?: latest.value
}

private class LatestHolder<T : Any> {
    var value: T? = null
}

/** Canonical motion tokens and animation specs. */
object MorpheMotion {
    const val DURATION_FAST = 120
    const val DURATION_MEDIUM = 180

    fun <T> fastTween(easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(durationMillis = DURATION_FAST, easing = easing)

    fun <T> mediumTween(easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(durationMillis = DURATION_MEDIUM, easing = easing)

    const val DURATION_REVEAL = 420
    const val DURATION_REVEAL_SHORT = 350
    const val REVEAL_STAGGER = 30

    /** A long, decelerating ease for content that unfolds, like a list opening under its header. */
    val RevealEasing: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    fun <T> revealTween(durationMillis: Int = DURATION_REVEAL, delayMillis: Int = 0): TweenSpec<T> =
        tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = RevealEasing)
}

/** Screen transition animations for navigation and content. */
object Animations {
    private fun <T> defaultTween(
        duration: Int = Defaults.ANIMATION_DURATION,
        easing: Easing = LinearOutSlowInEasing
    ) = tween<T>(duration, easing = easing)

    val fadeOut = fadeOut(animationSpec = defaultTween())

    val screenEnter = fadeIn(defaultTween(Defaults.SCREEN_ENTER_DURATION)) +
        scaleIn(
            initialScale = Defaults.DIALOG_SCALE,
            animationSpec = defaultTween(Defaults.SCREEN_ENTER_DURATION, FastOutSlowInEasing)
        )

    val screenExit = fadeOut + scaleOut(
        targetScale = Defaults.DIALOG_SCALE,
        animationSpec = defaultTween()
    )

    // Vertical slide transitions
    val pushEnter = slideInVertically(
        animationSpec = defaultTween(Defaults.SCREEN_ENTER_DURATION, FastOutSlowInEasing)
    ) { it } + fadeIn(defaultTween(Defaults.SCREEN_ENTER_DURATION))

    val pushExit = slideOutVertically(
        animationSpec = defaultTween(Defaults.SCREEN_ENTER_DURATION, FastOutSlowInEasing)
    ) { it } + fadeOut(tween(Defaults.SCREEN_ENTER_DURATION, easing = LinearEasing))
}
