/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import app.morphe.gui.LocalSeasonalEvent
import app.morphe.gui.ui.components.MorpheBanner
import app.morphe.gui.ui.components.MorpheBannerAction
import app.morphe.gui.ui.components.MorpheBannerTone
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.NavigationPill
import app.morphe.gui.ui.components.OfflineBadge
import app.morphe.gui.ui.components.TopBarRow
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.autoMirrored
import app.morphe.gui.ui.screens.home.HomePage
import app.morphe.gui.ui.screens.home.HomeUiState
import app.morphe.gui.ui.theme.BrandingDecoration
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.LocalThemeState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HeaderBar(
    uiState: HomeUiState,
    onRetry: () -> Unit,
    selectedPage: HomePage = uiState.selectedPage,
    onSelectPage: (HomePage) -> Unit = {},
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val trailingSpacing = if (MorpheTheme.shapes.smallDp >= 8.dp) 12.dp else 6.dp

    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = borderColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1f
                )
            }
            .padding(vertical = 8.dp),
        content = {
            Box(modifier = Modifier.padding(start = 12.dp)) {
                BrandingSection(isCompact = true)
            }

            NavigationPill(
                selectedPage = selectedPage,
                onSelectPage = onSelectPage,
                enabled = !uiState.isAnalyzing,
            )

            Row(
                modifier = Modifier.padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(trailingSpacing),
            ) {
                if (uiState.isOffline && !uiState.isLoadingPatches) {
                    OfflineBadge(onRetry = onRetry)
                }

                TopBarRow(
                    showSettingsButton = false,
                )
            }
        }
    ) { measurables, constraints ->
        val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
        val leading = measurables[0].measure(relaxed)
        val trailing = measurables[2].measure(relaxed)

        val minGapPx = 16.dp.roundToPx()
        val maxCenterWidth = (constraints.maxWidth - leading.width - trailing.width - minGapPx * 2)
            .coerceAtLeast(0)
        val center = measurables[1].measure(relaxed.copy(maxWidth = maxCenterWidth))

        val width = constraints.maxWidth
        val height = maxOf(leading.height, center.height, trailing.height)
        val idealCenterX = (width - center.width) / 2
        val minCenterX = leading.width + minGapPx
        val maxCenterX = (width - trailing.width - minGapPx - center.width).coerceAtLeast(minCenterX)
        val centerX = idealCenterX.coerceIn(minCenterX, maxCenterX)

        layout(width, height) {
            leading.placeRelative(0, (height - leading.height) / 2)
            center.placeRelative(centerX, (height - center.height) / 2)
            trailing.placeRelative(width - trailing.width, (height - trailing.height) / 2)
        }
    }
}

/** Top bar displayed during patching, results, and pushed Settings with main navigation hidden. */
@Composable
fun SimpleTopBar(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    showSettingsButton: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = borderColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1f
                )
            }
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
        ) {
            if (onBack != null || title != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (onBack != null) {
                        MorpheIconButton(
                            icon = MorpheIcons.ArrowBack,
                            iconModifier = Modifier.autoMirrored(),
                            contentDescription = stringResource(Res.string.back),
                            size = MorpheIconButtonSize.TOP_BAR,
                            variant = MorpheIconButtonVariant.SURFACE,
                            onClick = onBack,
                        )
                    }
                    if (title != null) {
                        Text(
                            text = title,
                            style = MorpheTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                BrandingSection(isCompact = true)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        ) {
            TopBarRow(
                showSettingsButton = showSettingsButton,
            )
        }
    }
}

/** Informational banner displayed when multi-source mode is first encountered. */
@Composable
internal fun MultiSourceHintBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    MorpheBanner(
        title = stringResource(Res.string.home_multi_source_hint_title),
        subtitle = stringResource(Res.string.home_header_multi_source_hint),
        tone = MorpheBannerTone.Info,
        icon = MorpheIcons.Info,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** Non-dismissible error banner displayed when one or more configured patch sources are on the remote blocklist. */
@Composable
internal fun BlockedSourcesBanner(
    count: Int,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MorpheBanner(
        title = stringResource(Res.string.home_blocked_source_title),
        subtitle = pluralStringResource(Res.plurals.home_blocked_source_subtitle, count, count),
        tone = MorpheBannerTone.Error,
        icon = MorpheIcons.Block,
        onDismiss = null,
        modifier = modifier,
    ) {
        MorpheBannerAction(
            label = stringResource(Res.string.home_header_manage_sources_button),
            onClick = onManageSources,
        )
    }
}

/** Warning banner displayed when one or more patch sources fail to load. */
@Composable
internal fun SourcesFailedBanner(
    count: Int,
    onManageSources: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MorpheBanner(
        title = stringResource(Res.string.home_sources_failed_title),
        subtitle = pluralStringResource(Res.plurals.home_header_sources_failed, count, count),
        tone = MorpheBannerTone.Error,
        icon = MorpheIcons.Warning,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        MorpheBannerAction(
            label = stringResource(Res.string.home_header_manage_sources_button),
            onClick = onManageSources,
        )
    }
}

@Composable
internal fun BrandingSection(isCompact: Boolean = false) {
    val themeState = LocalThemeState.current
    val decoration = LocalSeasonalEvent.current?.decoration
    val reducedMotion = LocalReducedMotion.current
    val isDark = when (themeState.current) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        else -> themeState.current.isDark()
    }
    val toss = remember { Animatable(0f) }
    val swing = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = if (decoration != null) {
            Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                if (reducedMotion) return@clickable
                scope.launch {
                    launch {
                        toss.snapTo(0f)
                        toss.animateTo(
                            targetValue = 0f,
                            animationSpec = keyframes {
                                durationMillis = 500
                                0f at 0 using LinearOutSlowInEasing
                                (-0.18f) at 140 using FastOutLinearInEasing
                                0f at 320 using LinearOutSlowInEasing
                                (-0.05f) at 420 using FastOutLinearInEasing
                            },
                        )
                    }
                    launch {
                        swing.snapTo(0f)
                        swing.animateTo(
                            targetValue = 0f,
                            animationSpec = keyframes {
                                durationMillis = 600
                                (-10f) at 150
                                8f at 290
                                (-5f) at 410
                                2f at 510
                            },
                        )
                    }
                }
            }
        } else {
            Modifier
        },
    ) {
        Image(
            painter = painterResource(if (isDark) Res.drawable.morphe_dark else Res.drawable.morphe_light),
            contentDescription = stringResource(Res.string.morphe_logo_content_description),
            modifier = Modifier.height(if (isCompact) 36.dp else 60.dp),
        )
        if (decoration == BrandingDecoration.SANTA_HAT) {
            Image(
                painter = painterResource(Res.drawable.morphe_santa_hat),
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        transformOrigin = SantaHatAnchor
                        translationY = toss.value * size.height
                        rotationZ = swing.value
                    },
            )
        }
    }
}

private val SantaHatAnchor = TransformOrigin(128f / 516f, 65f / 192f)
