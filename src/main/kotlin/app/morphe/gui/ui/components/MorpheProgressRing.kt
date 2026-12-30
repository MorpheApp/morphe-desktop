/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.theme.LocalReducedMotion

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
    val animated by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)
        },
        label = "progressRing",
    )
    val stroke = with(LocalDensity.current) { Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round) }
    val wavelength = (size / 4).coerceIn(10.dp, 24.dp)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (progress != null) {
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
