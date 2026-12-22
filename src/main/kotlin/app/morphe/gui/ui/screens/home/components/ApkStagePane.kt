/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.components.DropPromptContent
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DropPromptSection(
    isDragHovering: Boolean,
    onBrowseClick: () -> Unit,
) {
    val accents = MorpheTheme.colors
    val bracketColor = if (isDragHovering) accents.primary.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val targetBgColor = if (isDragHovering) accents.primary.copy(alpha = MorpheTheme.alphas.hover) else Color.Transparent
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = MorpheMotion.fastTween())

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
    ) {
        val mediumDp = MorpheTheme.shapes.mediumDp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(MorpheTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .background(animatedBgColor)
                .clickable { onBrowseClick() }
                .handCursor()
                .drawBehind {
                    drawRoundRect(
                        color = bracketColor,
                        cornerRadius = CornerRadius(mediumDp.toPx()),
                        style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 24f), 0f))
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            DropPromptContent(isDragHovering = isDragHovering)
        }
    }
}

/** Full-window translucent overlay shown while dragging APK file(s) over the Apps tab. */
@Composable
internal fun FullWindowDropOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MorpheMotion.fastTween()),
        exit = fadeOut(MorpheMotion.fastTween()),
        modifier = modifier,
    ) {
        val primary = MorpheTheme.colors.primary
        val shape = MorpheTheme.shapes.large
        val cornerPx = MorpheTheme.shapes.largeDp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.86f))
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(primary.copy(alpha = 0.10f))
                    .drawBehind {
                        drawRoundRect(
                            color = primary.copy(alpha = 0.85f),
                            cornerRadius = CornerRadius(cornerPx.toPx()),
                            style = Stroke(
                                width = 4f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 18f), 0f),
                            ),
                        )
                    }
                    .padding(horizontal = 36.dp, vertical = 44.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.home_drag_overlay_title),
                        style = MorpheTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.home_drag_overlay_subtitle),
                        style = MorpheTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.app_info_extensions_label),
                        style = MorpheTheme.typography.labelSmall,
                        color = primary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AnalyzingSection() {
    val accents = MorpheTheme.colors

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 32.dp)
    ) {
        LoadingIndicator(
            modifier = Modifier.size(48.dp),
            color = accents.primary,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(Res.string.home_stage_analyzing_title),
            style = MorpheTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(Res.string.home_stage_reading_metadata),
            style = MorpheTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
