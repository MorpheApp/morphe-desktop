/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion

/** Wavy progress ring with [content] in its middle; spins without an end when [progress] is null. */
@Composable
fun MorpheProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    size: Dp = MorpheBannerDefaults.LeadingSize,
    strokeWidth: Dp = 3.5.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit = {},
) {
    val reducedMotion = LocalReducedMotion.current
    // Once a determinate value has been shown at least once, keep showing a determinate ring even if
    // progress later reports null (e.g. completion fraction excluded, or between sources) — switching
    // to the indeterminate indicator mid-flight swaps the whole composable out from under the animation
    // instead of transitioning smoothly, which reads as a snap right when the ring should be settling.
    var everDeterminate by remember { mutableStateOf(progress != null) }
    if (progress != null) everDeterminate = true

    val animated by animateFloatAsState(
        targetValue = progress ?: 1f,
        animationSpec = MorpheMotion.mediumTween(),
        label = "progressRing",
    )
    val stroke = with(LocalDensity.current) { Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round) }
    val wavelength = (size / 4).coerceIn(10.dp, 24.dp)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (everDeterminate) {
            CircularWavyProgressIndicator(
                progress = { animated },
                modifier = Modifier.fillMaxSize(),
                color = color,
                trackColor = trackColor,
                stroke = stroke,
                trackStroke = stroke,
                wavelength = wavelength,
                amplitude = { if (reducedMotion) 0f else WavyProgressIndicatorDefaults.indicatorAmplitude(it) },
            )
        } else {
            CircularWavyProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = color,
                trackColor = trackColor,
                stroke = stroke,
                trackStroke = stroke,
                wavelength = wavelength,
                amplitude = if (reducedMotion) 0f else 1f,
            )
        }
        content()
    }
}
