/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.contrastingForeground
import app.morphe.gui.ui.theme.outlineBorder
import kotlin.math.floor

private val ControlHeight = 32.dp
private val ControlPadding = 3.dp
private val SegmentHorizontalPadding = 14.dp
private val HairlineWidth = 1.dp
private val LabelGap = 6.dp
private const val PILL_PERCENT = 50
private const val TRACK_ALPHA = 0.6f
private const val SEGMENT_HOVER_ALPHA = 0.05f
private const val THUMB_DAMPING = 0.62f

/** One choice of a [MorpheSegmentedControl]; [color] tints the thumb while it's selected. */
@Immutable
data class MorpheSegment<T>(
    val value: T,
    val label: String,
    val count: Int? = null,
    val color: Color? = null,
)

/**
 * A row of mutually exclusive choices with a sliding thumb. Segments share one width: the widest
 * label's, or an equal split of the available width with [fillWidth]. When that would cut a label
 * off, each segment gets the width of its own label instead, and only the longest ones give way.
 */
@Composable
fun <T> MorpheSegmentedControl(
    segments: List<MorpheSegment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = if (MorpheTheme.corners.isSharp) MorpheTheme.shapes.extraSmall else RoundedCornerShape(PILL_PERCENT)
    val selectedIndex = segments.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (LocalReducedMotion.current) snap() else spring(dampingRatio = THUMB_DAMPING, stiffness = Spring.StiffnessMediumLow),
        label = "segmentThumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = segments.getOrNull(selectedIndex)?.color ?: MorpheTheme.colors.primary,
        label = "segmentThumbColor",
    )
    Box(
        modifier = modifier
            .height(ControlHeight)
            .clip(shape)
            .background(scheme.surfaceContainerLowest.copy(alpha = TRACK_ALPHA))
            .outlineBorder(scheme.outlineVariant, shape, HairlineWidth)
            .padding(ControlPadding)
            .alpha(if (enabled) 1f else MorpheTheme.alphas.disabled),
    ) {
        Layout(
            content = {
                Box(Modifier.clip(shape).background(thumbColor))
                segments.forEachIndexed { index, segment ->
                    SegmentCell(
                        segment = segment,
                        selected = index == selectedIndex,
                        enabled = enabled,
                        thumbColor = thumbColor,
                        shape = shape,
                        onSelect = onSelect,
                    )
                }
            },
            modifier = Modifier.fillMaxHeight(),
        ) { measurables, constraints ->
            val thumb = measurables.first()
            val cells = measurables.drop(1)
            val count = cells.size.coerceAtLeast(1)
            val labelWidths = cells.map { it.maxIntrinsicWidth(constraints.maxHeight) }
            val widest = labelWidths.maxOrNull() ?: 0
            val share = if (constraints.hasBoundedWidth) constraints.maxWidth / count else widest
            val spare = share * count - labelWidths.sum()
            val widths = when {
                widest <= share -> List(cells.size) { if (fillWidth) share else widest }
                spare >= 0 -> labelWidths.map { if (fillWidth) it + spare / count else it }
                else -> {
                    val [short, long] = labelWidths.partition { it <= share }
                    val rest = (share * count - short.sum()) / long.size
                    labelWidths.map { minOf(it, rest) }
                }
            }
            val starts = widths.runningFold(0, Int::plus)
            val placeables = cells.mapIndexed { index, cell -> cell.measure(Constraints.fixed(widths[index], constraints.maxHeight)) }
            // Clamp because the spring animation can overshoot outside 0..lastIndex.
            val from = floor(position).toInt().coerceIn(0, (cells.size - 2).coerceAtLeast(0))
            val to = (from + 1).coerceAtMost(cells.lastIndex)
            val progress = position - from
            val thumbWidth = lerp(widths[from], widths[to], progress).coerceAtLeast(0)
            val thumbPlaceable = thumb.measure(Constraints.fixed(thumbWidth, constraints.maxHeight))
            layout(starts.last(), constraints.maxHeight) {
                thumbPlaceable.place(lerp(starts[from], starts[to], progress), 0)
                placeables.forEachIndexed { index, placeable -> placeable.place(starts[index], 0) }
            }
        }
    }
}

@Composable
private fun <T> SegmentCell(
    segment: MorpheSegment<T>,
    selected: Boolean,
    enabled: Boolean,
    thumbColor: Color,
    shape: Shape,
    onSelect: (T) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val textColor by animateColorAsState(
        targetValue = when {
            selected -> thumbColor.contrastingForeground()
            hovered && enabled -> scheme.onSurface
            else -> scheme.onSurfaceVariant
        },
        label = "segmentText",
    )
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(shape)
            .background(if (hovered && !selected && enabled) scheme.onSurface.copy(alpha = SEGMENT_HOVER_ALPHA) else Color.Transparent)
            .hoverable(hover)
            .then(
                if (enabled && !selected) {
                    Modifier.handCursor().clickable(role = Role.RadioButton) { onSelect(segment.value) }
                } else {
                    Modifier
                }
            )
            .semantics { this.selected = selected }
            .padding(horizontal = SegmentHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LabelGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = segment.label,
                style = MorpheTheme.typography.bodySmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (segment.count != null) {
                Text(
                    text = "${segment.count}",
                    style = MorpheTheme.typography.labelExtraSmall.copy(fontWeight = FontWeight.Medium),
                    color = textColor.copy(alpha = MorpheTheme.alphas.secondaryText),
                )
            }
        }
    }
}
