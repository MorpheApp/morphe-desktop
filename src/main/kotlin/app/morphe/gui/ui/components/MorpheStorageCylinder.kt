/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.theme.LocalReducedMotion
import kotlin.math.sqrt

private const val FILL_DURATION_MS = 750
private const val CAPACITY_HEADROOM = 1.15f
private const val DIMMED_ALPHA = 0.3f
private const val MIN_SEGMENT_PX = 0.3f
private const val HIGHLIGHT_LIFT = 0.12f
private val HIGHLIGHT_STROKE = 1.5.dp

/** One stacked part of a [MorpheStorageCylinder]. */
@Immutable
data class MorpheStorageSegment(
    val value: Float,
    val color: Color,
)

/**
 * A 3D cylinder filled from the bottom with [segments], in order. It fills up when first shown and
 * eases to new values. Hovering a segment reports its index through [onHover] and dims the others,
 * as does a [highlighted] index set from elsewhere (a legend, say).
 */
@Composable
fun MorpheStorageCylinder(
    segments: List<MorpheStorageSegment>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    width: Dp = 170.dp,
    height: Dp = 270.dp,
    ellipseHeight: Dp = 22.dp,
    highlighted: Int? = null,
    onHover: (index: Int?, position: Offset) -> Unit = { _, _ -> },
) {
    val reduced = LocalReducedMotion.current
    val capacity = (segments.sumOf { it.value.toDouble() }.toFloat() * CAPACITY_HEADROOM).coerceAtLeast(1f)
    val fills = remember(segments.size) { segments.map { Animatable(0f) } }
    segments.forEachIndexed { index, segment ->
        LaunchedEffect(segment.value, capacity) {
            val target = segment.value / capacity
            if (reduced) fills[index].snapTo(target)
            else fills[index].animateTo(target, tween(FILL_DURATION_MS, easing = FastOutSlowInEasing))
        }
    }
    val glass = MaterialTheme.colorScheme.onSurface
    val pad = 8.dp

    Canvas(
        modifier = modifier
            .size(width + pad * 2, height + ellipseHeight * 2 + pad * 2 + 12.dp)
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(segments.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val position = event.changes.first().position
                        if (event.type == PointerEventType.Exit) {
                            onHover(null, position)
                            continue
                        }
                        val geometry = CylinderGeometry(size.width.toFloat(), pad.toPx(), width.toPx(), height.toPx(), ellipseHeight.toPx())
                        onHover(geometry.segmentAt(position, fills.map { it.value }), position)
                    }
                }
            },
    ) {
        val geometry = CylinderGeometry(size.width, pad.toPx(), width.toPx(), height.toPx(), ellipseHeight.toPx())
        drawCylinder(geometry, segments, fills.map { it.value }, highlighted, glass)
    }
}

private class CylinderGeometry(canvasWidth: Float, pad: Float, val w: Float, val h: Float, val ry: Float) {
    val rx = w / 2
    val x0 = (canvasWidth - w) / 2
    val x1 = x0 + w
    val cx = x0 + rx
    val top = ry + pad
    val bottom = top + h

    fun ellipse(y: Float) = Rect(x0, y - ry, x1, y + ry)

    fun band(yTop: Float, yBottom: Float) = Path().apply {
        moveTo(x0, yTop)
        lineTo(x0, yBottom)
        arcTo(ellipse(yBottom), 180f, -180f, false)
        lineTo(x1, yTop)
        arcTo(ellipse(yTop), 0f, 180f, false)
        close()
    }

    fun stack(fractions: List<Float>): List<Triple<Int, Float, Float>> {
        var y = bottom
        return fractions.mapIndexedNotNull { index, fraction ->
            val segmentHeight = h * fraction
            if (segmentHeight < MIN_SEGMENT_PX) return@mapIndexedNotNull null
            Triple(index, y - segmentHeight, y).also { y -= segmentHeight }
        }
    }

    fun segmentAt(position: Offset, fractions: List<Float>): Int? {
        if (position.x !in x0..x1) return null
        val stack = stack(fractions)
        val (topIndex, lidY, _) = stack.lastOrNull() ?: return null
        val nx = (position.x - cx) / rx
        val ny = (position.y - lidY) / ry
        if (nx * nx + ny * ny <= 1f) return topIndex
        val curve = ry * sqrt((1f - nx * nx).coerceAtLeast(0f))
        return stack.firstOrNull { (_, yTop, yBottom) -> position.y in (yTop + curve)..(yBottom + curve) }?.first
    }
}

private fun DrawScope.drawCylinder(
    g: CylinderGeometry,
    segments: List<MorpheStorageSegment>,
    fractions: List<Float>,
    highlighted: Int?,
    glass: Color,
) {
    val shade = Brush.horizontalGradient(
        0f to Color.Black.copy(alpha = 0.5f),
        0.16f to Color.Black.copy(alpha = 0.08f),
        0.34f to Color.White.copy(alpha = 0.26f),
        0.5f to Color.White.copy(alpha = 0.06f),
        0.82f to Color.Black.copy(alpha = 0.22f),
        1f to Color.Black.copy(alpha = 0.55f),
        startX = g.x0,
        endX = g.x1,
    )
    fun alphaOf(index: Int) = if (highlighted != null && highlighted != index) DIMMED_ALPHA else 1f

    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
            center = Offset(g.cx, g.bottom + g.ry + 4f),
            radius = g.rx * 1.15f,
        ),
        topLeft = Offset(g.cx - g.rx * 1.15f, g.bottom + 4f + g.ry * 0.1f),
        size = Size(g.rx * 2.3f, g.ry * 1.8f),
    )
    drawPath(g.band(g.top, g.bottom), glass.copy(alpha = 0.035f))
    drawOval(glass.copy(alpha = 0.04f), topLeft = g.ellipse(g.top).topLeft, size = g.ellipse(g.top).size)
    drawOval(glass.copy(alpha = 0.16f), topLeft = g.ellipse(g.top).topLeft, size = g.ellipse(g.top).size, style = Stroke(1f))

    val stack = g.stack(fractions)
    stack.forEach { (index, yTop, yBottom) ->
        val alpha = alphaOf(index)
        val band = g.band(yTop, yBottom)
        drawPath(band, segments[index].color, alpha = alpha)
        drawPath(band, shade, alpha = alpha)
        drawArc(
            color = Color.White.copy(alpha = 0.3f * alpha),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = g.ellipse(yTop).topLeft,
            size = g.ellipse(yTop).size,
            style = Stroke(1f),
        )
    }
    stack.firstOrNull { it.first == highlighted }?.let { (index, yTop, yBottom) ->
        val band = g.band(yTop, yBottom)
        drawPath(band, Color.White, alpha = HIGHLIGHT_LIFT)
        drawPath(band, lerp(segments[index].color, Color.White, 0.45f), style = Stroke(HIGHLIGHT_STROKE.toPx()))
    }
    stack.lastOrNull()?.let { (index, yTop, _) ->
        val alpha = alphaOf(index)
        val lid = g.ellipse(yTop)
        drawOval(lerp(segments[index].color, Color.White, 0.28f), lid.topLeft, lid.size, alpha = alpha)
        drawOval(shade, lid.topLeft, lid.size, alpha = 0.6f * alpha)
        drawOval(
            Color.White,
            topLeft = Offset(g.cx - g.rx * 0.18f - g.rx * 0.5f, yTop - g.ry * 0.12f - g.ry * 0.38f),
            size = Size(g.rx, g.ry * 0.76f),
            alpha = 0.14f * alpha,
        )
    }

    val edge = glass.copy(alpha = 0.24f)
    drawLine(edge, Offset(g.x0, g.top), Offset(g.x0, g.bottom))
    drawLine(edge, Offset(g.x1, g.top), Offset(g.x1, g.bottom))
    drawArc(edge, 0f, 180f, false, g.ellipse(g.bottom).topLeft, g.ellipse(g.bottom).size, style = Stroke(1f))
    drawArc(glass.copy(alpha = 0.38f), 0f, 180f, false, g.ellipse(g.top).topLeft, g.ellipse(g.top).size, style = Stroke(1f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), startY = g.top, endY = g.bottom),
        topLeft = Offset(g.x0 + g.w * 0.12f, g.top + g.ry * 0.4f),
        size = Size(g.w * 0.08f, g.h * 0.92f),
        cornerRadius = CornerRadius(g.w * 0.04f),
    )
}
