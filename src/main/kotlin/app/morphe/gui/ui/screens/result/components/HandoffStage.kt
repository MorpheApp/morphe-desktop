/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheTheme
import kotlin.math.roundToInt

/** How one lane of the track, or one phone, is doing. */
enum class HandoffLane { IDLE, OFF, RUNNING, DONE, FAILED }

private val FlyEasing = CubicBezierEasing(0.5f, 0f, 0.5f, 1f)
private const val FLY_MILLIS = 1500
private const val RAIL_MILLIS = 500
private const val SLOT_INDEX = 5

/** A small uppercase caption over each end of the handoff, like "On this computer". */
@Composable
internal fun HandoffEndLabel(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text.uppercase(),
            style = MorpheTheme.typography.codeExtraSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.13.em),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
        )
    }
}

/**
 * The dashed track between this computer and the phones, with [content] (the main action) on it.
 * One lane runs straight across, or down when [vertical]; several fork out to their phones. While
 * a lane runs, the app's [icon] flies along it.
 */
@Composable
internal fun HandoffTrack(
    lanes: List<HandoffLane>,
    vertical: Boolean,
    icon: ImageBitmap?,
    iconColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val idle = MaterialTheme.colorScheme.outlineVariant
    val run = MorpheTheme.colors.primary
    val ok = MorpheTheme.colors.secondary
    val bad = MorpheTheme.colors.danger
    val running = lanes.any { it == HandoffLane.RUNNING }
    val forked = lanes.size > 1 && !vertical

    val transition = rememberInfiniteTransition()
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(RAIL_MILLIS, easing = LinearEasing)),
    )
    val fly by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(FLY_MILLIS, easing = LinearEasing)),
    )
    var hole by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = modifier.drawWithContent {
            val inset = 14.dp.toPx()
            val paths = lanePaths(lanes.size, forked, vertical, inset)
            clipRect(hole.left, hole.top, hole.right, hole.bottom, clipOp = ClipOp.Difference) {
                paths.forEachIndexed { index, path ->
                    val lane = lanes.getOrElse(index) { HandoffLane.IDLE }
                    drawLane(path, lane, idle, run, ok, bad, if (reducedMotion) 0f else phase)
                }
                if (!forked) drawArrowHead(lanes.firstOrNull() ?: HandoffLane.IDLE, vertical, inset, idle, run, ok, bad)
                if (running && !reducedMotion) {
                    paths.forEachIndexed { index, path ->
                        if (lanes.getOrNull(index) == HandoffLane.RUNNING) {
                            drawFlyer(path, (fly + index * 0.25f) % 1f, icon, iconColor, if (forked) 24.dp.toPx() else 30.dp.toPx())
                        }
                    }
                }
            }
            drawContent()
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { hole = it.boundsInParent() }
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

private fun DrawScope.lanePaths(count: Int, forked: Boolean, vertical: Boolean, inset: Float): List<Path> {
    val w = size.width
    val h = size.height
    if (vertical) return listOf(Path().apply { moveTo(w / 2, 0f); lineTo(w / 2, h - inset / 2) })
    if (!forked) return listOf(Path().apply { moveTo(inset, h / 2); lineTo(w - inset, h / 2) })
    val top = h * 0.24f
    val bottom = h * 0.76f
    return List(count) { i ->
        val y = if (count == 1) h / 2 else top + (bottom - top) * i / (count - 1)
        Path().apply {
            moveTo(w * 0.02f, h / 2)
            lineTo(w * 0.46f, h / 2)
            cubicTo(w * 0.70f, h / 2, w * 0.74f, y, w, y)
        }
    }
}

private fun DrawScope.drawLane(path: Path, lane: HandoffLane, idle: Color, run: Color, ok: Color, bad: Color, phase: Float) {
    val width = 2.dp.toPx()
    val dash = 8.dp.toPx()
    when (lane) {
        HandoffLane.DONE -> {
            drawPath(path, ok.copy(alpha = 0.25f), style = Stroke(width * 4, cap = StrokeCap.Round))
            drawPath(path, ok, style = Stroke(width))
        }
        HandoffLane.FAILED -> drawPath(
            path,
            bad.copy(alpha = 0.8f),
            style = Stroke(width, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 9.dp.toPx()))),
        )
        HandoffLane.RUNNING -> drawPath(
            path,
            run,
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), -phase * dash * 2)),
        )
        HandoffLane.IDLE, HandoffLane.OFF -> drawPath(
            path,
            if (lane == HandoffLane.OFF) idle.copy(alpha = 0.5f) else idle,
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
        )
    }
}

private fun DrawScope.drawArrowHead(lane: HandoffLane, vertical: Boolean, inset: Float, idle: Color, run: Color, ok: Color, bad: Color) {
    val color = when (lane) {
        HandoffLane.DONE -> ok
        HandoffLane.FAILED -> bad
        HandoffLane.RUNNING -> run
        HandoffLane.OFF -> idle.copy(alpha = 0.5f)
        HandoffLane.IDLE -> idle
    }
    val len = 8.dp.toPx()
    val half = 6.dp.toPx()
    val head = Path().apply {
        if (vertical) {
            val x = size.width / 2
            val y = size.height
            moveTo(x - half, y - len); lineTo(x + half, y - len); lineTo(x, y)
        } else {
            val x = size.width - inset + 2.dp.toPx()
            val y = size.height / 2
            moveTo(x - len, y - half); lineTo(x - len, y + half); lineTo(x, y)
        }
        close()
    }
    drawPath(head, color)
}

private fun DrawScope.drawFlyer(path: Path, t: Float, icon: ImageBitmap?, color: Color, sizePx: Float) {
    val measure = PathMeasure().apply { setPath(path, false) }
    val travel = FlyEasing.transform(t)
    val point = measure.getPosition(measure.length * travel)
    val alpha = when {
        t < 0.15f -> t / 0.15f
        t > 0.85f -> (1f - t) / 0.15f
        else -> 1f
    }.coerceIn(0f, 1f)
    val scale = if (t > 0.85f) 1f - (t - 0.85f) * 2f else 1f
    val s = sizePx * scale
    val topLeft = Offset(point.x - s / 2, point.y - s / 2)
    val corner = CornerRadius(s * 0.27f)
    drawRoundRect(color.copy(alpha = 0.35f * alpha), topLeft - Offset(4f, 4f), Size(s + 8f, s + 8f), CornerRadius(s * 0.4f))
    drawAppTile(icon, color, topLeft, s, corner, alpha)
}

private fun DrawScope.drawAppTile(icon: ImageBitmap?, color: Color, topLeft: Offset, sizePx: Float, corner: CornerRadius, alpha: Float) {
    if (icon == null) {
        drawRoundRect(color, topLeft, Size(sizePx, sizePx), corner, alpha = alpha)
        return
    }
    val clip = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + sizePx, topLeft.y + sizePx, corner)) }
    clipPath(clip) {
        drawImage(
            image = icon,
            dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
            dstSize = IntSize(sizePx.roundToInt(), sizePx.roundToInt()),
            alpha = alpha,
        )
    }
}

/** Phone sizes: the full one, a smaller one when several phones share the column, and one for narrow windows. */
enum class HandoffPhoneSize(val width: Dp, val height: Dp, val corner: Dp, val padX: Dp, val padY: Dp, val gap: Dp) {
    LARGE(150.dp, 270.dp, 26.dp, 13.dp, 20.dp, 10.dp),
    MEDIUM(120.dp, 214.dp, 20.dp, 10.dp, 16.dp, 7.dp),
    SMALL(96.dp, 172.dp, 18.dp, 9.dp, 15.dp, 6.dp),
}

/**
 * A drawn phone with a home screen of icons and one empty slot, where the app lands once it's
 * installed. A phone that isn't there yet ([HandoffLane.OFF]) is a dashed outline with a "?".
 */
@Composable
internal fun HandoffPhone(
    lane: HandoffLane,
    icon: ImageBitmap?,
    iconColor: Color,
    size: HandoffPhoneSize,
    description: String,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val outline = MaterialTheme.colorScheme.outlineVariant
    val run = MorpheTheme.colors.primary
    val ok = MorpheTheme.colors.secondary
    val bad = MorpheTheme.colors.danger
    val body = MaterialTheme.colorScheme.surface
    val tile = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)

    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
    )
    val land = remember { Animatable(if (lane == HandoffLane.DONE) 1f else 0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(lane) {
        when (lane) {
            HandoffLane.DONE -> if (land.value < 1f) {
                if (reducedMotion) land.animateTo(1f, tween(300)) else land.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
            }
            HandoffLane.FAILED -> {
                land.snapTo(0f)
                if (!reducedMotion) {
                    shake.animateTo(0f, keyframes {
                        durationMillis = 400
                        -5f at 100
                        4f at 200
                        -2f at 300
                    })
                }
            }
            else -> land.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .size(size.width, size.height)
            .graphicsLayer {
                translationX = shake.value.dp.toPx()
                alpha = if (lane == HandoffLane.OFF) 0.45f else 1f
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val corner = CornerRadius(size.corner.toPx())
            val border = when (lane) {
                HandoffLane.DONE -> ok.copy(alpha = 0.55f)
                HandoffLane.FAILED -> bad.copy(alpha = 0.6f)
                else -> outline
            }
            val stroke = 2.dp.toPx()
            drawRoundRect(body, cornerRadius = corner)
            drawRoundRect(
                border,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                cornerRadius = corner,
                style = Stroke(stroke, pathEffect = if (lane == HandoffLane.OFF) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null),
            )
            drawRoundRect(
                outline,
                topLeft = Offset(this.size.width / 2 - 17.dp.toPx(), 8.dp.toPx()),
                size = Size(34.dp.toPx(), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
            if (lane == HandoffLane.OFF) return@Canvas

            val padX = size.padX.toPx()
            val gap = size.gap.toPx()
            val cell = (this.size.width - padX * 2 - gap * 3) / 4
            val top = size.padY.toPx() + 6.dp.toPx()
            val tileCorner = CornerRadius(cell * 0.24f)
            for (i in 0 until 16) {
                val origin = Offset(padX + (i % 4) * (cell + gap), top + (i / 4) * (cell + gap))
                if (i != SLOT_INDEX) {
                    drawRoundRect(tile, origin, Size(cell, cell), tileCorner)
                    continue
                }
                drawSlot(lane, origin, cell, tileCorner, outline, run, ok, bad, pulse, land.value, icon, iconColor)
            }
        }
        if (lane == HandoffLane.OFF) {
            Text(
                text = "?",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, fontSize = 34.sp),
                color = outline,
            )
        }
    }
}

private fun DrawScope.drawSlot(
    lane: HandoffLane,
    origin: Offset,
    cell: Float,
    corner: CornerRadius,
    outline: Color,
    run: Color,
    ok: Color,
    bad: Color,
    pulse: Float,
    land: Float,
    icon: ImageBitmap?,
    iconColor: Color,
) {
    val dashed = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
    when (lane) {
        HandoffLane.DONE -> {
            val travel = 1f - land
            val scale = 1f + 0.4f * travel
            val shift = -140.dp.toPx() * travel
            withTransform({
                translate(left = shift)
                scale(scale, scale, pivot = origin + Offset(cell / 2, cell / 2))
            }) {
                val alpha = land.coerceIn(0f, 1f)
                drawRoundRect(ok.copy(alpha = 0.35f * alpha), origin - Offset(6f, 6f), Size(cell + 12f, cell + 12f), CornerRadius(corner.x + 6f))
                drawRoundRect(ok.copy(alpha = 0.9f * alpha), origin - Offset(2.dp.toPx(), 2.dp.toPx()), Size(cell + 4.dp.toPx(), cell + 4.dp.toPx()), CornerRadius(corner.x + 2.dp.toPx()))
                drawAppTile(icon, iconColor, origin, cell, corner, alpha)
            }
        }
        HandoffLane.FAILED -> {
            drawRoundRect(bad, origin, Size(cell, cell), corner, style = dashed)
            clipPath(Path().apply { addRoundRect(RoundRect(origin.x, origin.y, origin.x + cell, origin.y + cell, corner)) }) {
                var x = -cell
                while (x < cell) {
                    drawLine(bad.copy(alpha = 0.25f), Offset(origin.x + x, origin.y + cell), Offset(origin.x + x + cell, origin.y), 1.5.dp.toPx())
                    x += 5.dp.toPx()
                }
            }
        }
        HandoffLane.RUNNING -> drawRoundRect(run.copy(alpha = pulse), origin, Size(cell, cell), corner, style = dashed)
        HandoffLane.IDLE, HandoffLane.OFF -> drawRoundRect(outline, origin, Size(cell, cell), corner, style = dashed)
    }
}
