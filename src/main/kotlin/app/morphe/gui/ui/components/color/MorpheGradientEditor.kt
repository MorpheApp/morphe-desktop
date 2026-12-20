/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.color

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.GradientType
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.MorpheAdjustRow
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private const val MIN_STOPS = 2

@Composable
fun MorpheGradientEditor(
    gradient: MorpheFill.Gradient,
    modifier: Modifier = Modifier,
    onChange: (MorpheFill.Gradient) -> Unit,
) {
    val colors = MorpheTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GradientType.entries.forEach { type ->
                MorpheChoiceChip(
                    text = type.label,
                    active = gradient.type == type,
                ) { onChange(gradient.copy(type = type)) }
            }
        }

        gradient.stops.forEachIndexed { index, (val position, val argb) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MorpheColorChip(argb) { picked ->
                    onChange(gradient.mapStop(index) { it.copy(argb = picked) })
                }
                val sliderState = remember {
                    SliderState(value = position.coerceIn(0f, 1f), trackRange = 0f..1f)
                }
                sliderState.value = position.coerceIn(0f, 1f)
                Slider(
                    state = sliderState,
                    onValueChange = { at -> onChange(gradient.mapStop(index) { it.copy(position = at) }) },
                    modifier = Modifier.weight(1f).height(20.dp),
                )
                if (gradient.stops.size > MIN_STOPS) {
                    MorpheIconButton(
                        icon = MorpheIcons.Delete,
                        contentDescription = stringResource(Res.string.gradient_remove_stop_description),
                        onClick = {
                            onChange(gradient.copy(stops = gradient.stops.filterIndexed { i, _ -> i != index }))
                        },
                        size = MorpheIconButtonSize.COMPACT,
                        variant = MorpheIconButtonVariant.GHOST,
                        tint = colors.primary,
                    )
                }
            }
        }

        MorpheChoiceChip(text = stringResource(Res.string.gradient_add_stop), active = false) {
            onChange(gradient.copy(stops = gradient.stops + MorpheFill.Stop(0.5f, 0xFFFFFFFF.toInt())))
        }

        if (gradient.type != GradientType.RADIAL) {
            MorpheAdjustRow(
                label = stringResource(Res.string.gradient_angle),
                value = gradient.angleDeg,
                range = 0f..360f,
            ) { onChange(gradient.copy(angleDeg = it)) }
        }
    }
}

private val GradientType.label: String
    @Composable
    get() = when (this) {
        GradientType.LINEAR -> stringResource(Res.string.gradient_linear)
        GradientType.RADIAL -> stringResource(Res.string.gradient_radial)
        GradientType.CONIC -> stringResource(Res.string.gradient_conic)
    }

private fun MorpheFill.Gradient.mapStop(
    index: Int,
    transform: (MorpheFill.Stop) -> MorpheFill.Stop,
) = copy(stops = stops.mapIndexed { i, stop -> if (i == index) transform(stop) else stop })
