/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion
import java.awt.Cursor
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val dragPointerIcon: PointerIcon by lazy {
    PointerIcon(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR))
}

fun Modifier.handCursor(enabled: Boolean = true): Modifier =
    if (enabled) pointerHoverIcon(PointerIcon.Hand) else this

/** Switches the pointer to a move/drag cursor while [active] without detaching the hover node. */
fun Modifier.dragCursor(active: Boolean): Modifier =
    pointerHoverIcon(
        icon = if (active) dragPointerIcon else PointerIcon.Default,
        overrideDescendants = active,
    )

/**
 * Caps width to [max], including during `IntrinsicSize` measurement (`widthIn` does not clamp
 * width for intrinsic height queries, under-measuring wrapped text).
 */
fun Modifier.maxWidth(max: Dp): Modifier = layout { measurable, constraints ->
    val limit = max.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth.coerceAtMost(limit),
            maxWidth = constraints.maxWidth.coerceAtMost(limit),
        ),
    )
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

/** Fades and lifts the element in when first shown, [index] steps after the first one. Only fades with reduced motion. Does nothing unless [play]. */
fun Modifier.staggeredEntrance(index: Int, stepMillis: Long = 40L, startMillis: Long = 80L, play: Boolean = true): Modifier = if (!play) this else composed {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((startMillis + index * stepMillis).milliseconds)
        if (reducedMotion) {
            progress.animateTo(1f, MorpheMotion.mediumTween())
        } else {
            progress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        if (!reducedMotion) {
            translationY = (1f - p) * 10.dp.toPx()
            val scale = 0.98f + 0.02f * p
            scaleX = scale
            scaleY = scale
        }
    }
}
