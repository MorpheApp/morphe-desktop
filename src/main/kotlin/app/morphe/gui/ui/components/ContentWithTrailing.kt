/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Places [content] and [trailing] side by side when remaining width is at least [minContentWidth]
 * (or [content]'s intrinsic width); otherwise stacks [trailing] below, or omits it if [trailingOptional].
 */
@Composable
internal fun ContentWithTrailing(
    minContentWidth: Dp,
    gap: Dp,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingOptional: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(contents = listOf(content, trailing), modifier = modifier) { [contentMeasurables, trailingMeasurables], constraints ->
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        val contentMeasurable = contentMeasurables.first()
        val end = trailingMeasurables.firstOrNull()?.measure(Constraints(maxWidth = width))
        val beside = width - (end?.width ?: 0) - gapPx
        when {
            end == null || end.width == 0 -> {
                val start = contentMeasurable.measure(Constraints(maxWidth = width))
                layout(width, start.height) { start.placeRelative(0, 0) }
            }
            beside >= minOf(minContentWidth.roundToPx(), contentMeasurable.maxIntrinsicWidth(Constraints.Infinity)) -> {
                val start = contentMeasurable.measure(Constraints(maxWidth = beside))
                val height = maxOf(start.height, end.height)
                layout(width, height) {
                    start.placeRelative(0, (height - start.height) / 2)
                    end.placeRelative(width - end.width, (height - end.height) / 2)
                }
            }
            else -> {
                val start = contentMeasurable.measure(Constraints(maxWidth = width))
                layout(width, if (trailingOptional) start.height else start.height + gapPx + end.height) {
                    start.placeRelative(0, 0)
                    if (!trailingOptional) end.placeRelative(0, start.height + gapPx)
                }
            }
        }
    }
}
