/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import kotlin.math.ceil

/** Returns the widest word width across [labels] (at least [min]) so labels wrap only at word boundaries. */
@Composable
internal fun rememberLabelColumnWidth(labels: List<String>, style: TextStyle, min: Dp): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, style, min, density) {
        val widestWord = labels.maxOfOrNull { measurer.measure(it, style).multiParagraph.intrinsics.minIntrinsicWidth } ?: 0f
        with(density) { ceil(widestWord).toDp() }.coerceAtLeast(min)
    }
}

/** End-aligned column header of nominal [width]; allows wider words to overflow leftward without shifting columns. */
@Composable
internal fun EndColumnLabel(text: String, style: TextStyle, color: Color, width: Dp) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = TextAlign.End,
        modifier = Modifier
            .width(width)
            .wrapContentWidth(Alignment.End, unbounded = true)
            .width(rememberLabelColumnWidth(listOf(text), style, width)),
    )
}
