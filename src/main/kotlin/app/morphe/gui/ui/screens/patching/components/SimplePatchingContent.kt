/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.PatchEngine.PatchStep
import app.morphe.gui.ui.components.*
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.*
import app.morphe.gui.util.label
import app.morphe.gui.util.rememberEasedProgress
import app.morphe.morphe_desktop.generated.resources.*
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SimplePatchingContent(
    progress: Float,
    completedPatches: Int,
    totalPatches: Int,
    step: PatchStep?,
    isCompleted: Boolean,
    isActive: Boolean = true,
    onCancel: (() -> Unit)? = null,
    cancelLabel: String = stringResource(Res.string.cancel),
) {
    val reducedMotion = LocalReducedMotion.current
    var currentMessage by remember { mutableStateOf(PatcherMessageSession.next()) }
    LaunchedEffect(isActive, isCompleted) {
        if (!isActive || isCompleted) return@LaunchedEffect
        while (true) {
            delay(10.seconds)
            currentMessage = PatcherMessageSession.next()
        }
    }

    var showSlowWarning by remember { mutableStateOf(false) }
    LaunchedEffect(step) {
        showSlowWarning = false
        delay(60.seconds)
        showSlowWarning = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 520.dp
        val ringSize = if (isCompact) 216.dp else 280.dp
        val messageToRingGap = if (isCompact) 12.dp else 28.dp
        val cancelTopGap = if (isCompact) 16.dp else 32.dp
        val heroStyle = if (isCompact) {
            MorpheTheme.typography.heroProgress.copy(fontSize = 44.sp, lineHeight = 52.sp)
        } else {
            MorpheTheme.typography.heroProgress
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentMessage,
                    label = "patcherMessageAnim",
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(1000)) togetherWith fadeOut(tween(1000))
                        }
                    }
                ) { messageRes ->
                    Text(
                        text = stringResource(messageRes),
                        style = MorpheTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(messageToRingGap))

            val smoothProgress = rememberEasedProgress(progress)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(ringSize)
            ) {
                val stroke = with(LocalDensity.current) { Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round) }

                CircularWavyProgressIndicator(
                    progress = { smoothProgress },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f),
                    stroke = stroke,
                    trackStroke = stroke,
                    wavelength = 40.dp,
                    amplitude = { WavyProgressIndicatorDefaults.indicatorAmplitude(it) * 0.6f }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${(smoothProgress * 100).toInt()}%",
                        style = heroStyle,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (totalPatches > 0) {
                        Text(
                            text = stringResource(Res.string.patching_patches_count, completedPatches, totalPatches),
                            style = MorpheTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = showSlowWarning,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(MorpheTheme.shapes.small)
                            .background(MorpheTheme.colors.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = MorpheIcons.Info,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MorpheTheme.colors.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.patching_slow_warning),
                            style = MorpheTheme.typography.bodySmall,
                            color = MorpheTheme.colors.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            val statusMessage = if (isCompleted) stringResource(Res.string.status_patching_completed) else step?.label().orEmpty()
            AnimatedContent(
                targetState = statusMessage,
                transitionSpec = { Animations.screenEnter togetherWith Animations.screenExit },
                label = "statusMessageAnim"
            ) { targetMessage ->
                Text(
                    text = targetMessage,
                    style = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }

            if (onCancel != null) {
                Spacer(modifier = Modifier.height(cancelTopGap))

                val isWrappingUp = progress >= 1f

                MorpheButton(
                    label = cancelLabel,
                    variant = MorpheButtonVariant.DANGER,
                    size = MorpheButtonSize.LARGE,
                    enabled = isActive && !isWrappingUp,
                    modifier = Modifier.widthIn(min = 160.dp),
                    onClick = onCancel
                )
            }
        }
    }
}
