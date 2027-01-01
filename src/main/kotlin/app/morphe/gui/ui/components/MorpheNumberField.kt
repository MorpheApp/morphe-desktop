/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import java.util.Locale
import kotlinx.coroutines.flow.drop

@Composable
fun MorpheNumberField(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    decimals: Int = 0,
    onValue: (Float) -> Unit,
) {
    val colors = MorpheTheme.colors
    val shapes = MorpheTheme.shapes
    val step = when (decimals) {
        0 -> 1f
        1 -> 0.1f
        2 -> 0.05f
        else -> 0.005f
    }
    fun fmt(v: Float) = "%.${decimals}f".format(Locale.US, v)
    val textState = rememberTextFieldState(fmt(value))
    val currentValue by rememberUpdatedState(value)
    val currentRange by rememberUpdatedState(range)
    val currentOnValue by rememberUpdatedState(onValue)

    LaunchedEffect(value, decimals) {
        if (parseNumber(textState.text)?.coerceIn(range) != value) {
            textState.setTextAndPlaceCursorAtEnd(fmt(value))
        }
    }

    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .drop(1)
            .collect { entered ->
                parseNumber(entered)?.let { parsed ->
                    val coerced = parsed.coerceIn(currentRange)
                    if (coerced != currentValue) currentOnValue(coerced)
                }
            }
    }

    Row(
        modifier = modifier
            .width(66.dp)
            .height(26.dp)
            .clip(shapes.small)
            .border(1.dp, colors.primary.copy(alpha = 0.25f), shapes.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            state = textState,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MorpheTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp)
                .onFocusChanged {
                    if (!it.isFocused && parseNumber(textState.text) != value) {
                        textState.setTextAndPlaceCursorAtEnd(fmt(value))
                    }
                },
        )
        Column(Modifier.fillMaxHeight().width(18.dp)) {
            Box(
                Modifier.weight(1f).fillMaxWidth().handCursor()
                    .clickable { onValue((value + step).coerceIn(range)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MorpheIcons.ArrowDropUp,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp).offset(y = 2.dp, x = (-1).dp),
                )
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().handCursor()
                    .clickable { onValue((value - step).coerceIn(range)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MorpheIcons.ArrowDropDown,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp).offset(y = (-2).dp, x = (-1).dp),
                )
            }
        }
    }
}

/** Reads a typed number, with either a dot or a comma as the decimal separator. */
private fun parseNumber(text: CharSequence): Float? =
    text.toString().trim().replace(',', '.').toFloatOrNull()

@Composable
fun MorpheAdjustRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    decimals: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(modifier) {
        Text(
            text = label,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val sliderState = remember(range) {
                SliderState(value = value.coerceIn(range), trackRange = range)
            }
            sliderState.value = value.coerceIn(range)
            Slider(
                state = sliderState,
                onValueChange = onChange,
                modifier = Modifier.weight(1f).height(22.dp),
            )
            MorpheNumberField(value = value, range = range, decimals = decimals, onValue = onChange)
        }
    }
}
