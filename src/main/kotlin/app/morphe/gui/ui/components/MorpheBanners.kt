/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.gui.ui.theme.rememberLatest
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

object MorpheBannerDefaults {
    val Inset: Dp = 10.dp
    val Spacing: Dp = 8.dp
    val LeadingSize: Dp = 40.dp
}

private const val BANNER_DETAIL_SEPARATOR = " · "
private val BannerTextMinWidth = 260.dp

enum class MorpheBannerTone {
    Neutral,
    Info,
    Success,
    Warning,
    Error;

    val container: Color
        @Composable get() {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            return when (this) {
                Neutral -> MaterialTheme.colorScheme.surfaceVariant
                Info -> MaterialTheme.colorScheme.primaryContainer
                Success -> if (isDark) Color(0xFF0D5316) else Color(0xFFABF5A3)
                Warning -> if (isDark) Color(0xFF5F4100) else Color(0xFFFFDEA8)
                Error -> MaterialTheme.colorScheme.errorContainer
            }
        }

    val content: Color
        @Composable get() {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            return when (this) {
                Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
                Info -> MaterialTheme.colorScheme.onPrimaryContainer
                Success -> if (isDark) Color(0xFFABF5A3) else Color(0xFF002204)
                Warning -> if (isDark) Color(0xFFFFDEA8) else Color(0xFF271900)
                Error -> MaterialTheme.colorScheme.onErrorContainer
            }
        }

    val accent: Color
        @Composable get() {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            return when (this) {
                Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
                Info -> MorpheTheme.colors.primary
                Success -> if (isDark) Color(0xFF90D889) else Color(0xFF286C2A)
                Warning -> if (isDark) Color(0xFFF5BD48) else Color(0xFF7C5800)
                Error -> MaterialTheme.colorScheme.error
            }
        }
}

@Composable
private fun statusContainerColor(tone: MorpheBannerTone): Color {
    val surface = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
    return if (tone == MorpheBannerTone.Neutral) surface else tone.container.copy(alpha = 0.35f).compositeOver(surface)
}

@Composable
private fun statusBorderColor(tone: MorpheBannerTone): Color =
    if (tone == MorpheBannerTone.Neutral) MaterialTheme.colorScheme.outlineVariant else tone.accent.copy(alpha = 0.35f)

internal fun foldColumnLayout(heights: IntArray, gap: Int): Pair<IntArray, Int> {
    val tops = IntArray(heights.size)
    var height = 0
    heights.forEachIndexed { index, childHeight ->
        height += minOf(gap, childHeight, height)
        tops[index] = height
        height += childHeight
    }
    return tops to height
}

/** Container for alert banners with consistent insets and proportional gap folding. */
@Composable
fun MorpheBanners(
    modifier: Modifier = Modifier,
    inset: Dp = MorpheBannerDefaults.Inset,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = inset, end = inset, top = MorpheBannerDefaults.Spacing),
    ) { measurables, constraints ->
        val gap = MorpheBannerDefaults.Spacing.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val [tops, totalHeight] = foldColumnLayout(IntArray(placeables.size) { placeables[it].height }, gap)
        val width = constraints.constrainWidth(placeables.maxOfOrNull { it.width } ?: 0)
        layout(width, constraints.constrainHeight(totalHeight)) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(0, tops[index])
            }
        }
    }
}

/** Card-style alert banner styled by [tone] with leading status indicator, badge, actions, and dismiss control. */
@Composable
fun MorpheBanner(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleKey: (String) -> Any? = { it.substringBefore(BANNER_DETAIL_SEPARATOR) },
    tone: MorpheBannerTone = MorpheBannerTone.Info,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    badge: String? = null,
    badgeKey: (String) -> Any? = { it },
    onDismiss: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val colorSpec = tween<Color>(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION)
    val containerColor by animateColorAsState(
        targetValue = statusContainerColor(tone),
        animationSpec = colorSpec,
        label = "bannerContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = statusBorderColor(tone),
        animationSpec = colorSpec,
        label = "bannerBorder",
    )
    val inlineEnter = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(tween(Defaults.ANIMATION_DURATION)) +
            expandHorizontally(tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing), clip = false)
    }
    val inlineExit = if (reducedMotion) {
        ExitTransition.None
    } else {
        fadeOut(tween(Defaults.ANIMATION_DURATION)) +
            shrinkHorizontally(tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing), clip = false)
    }
    val latestBadge = rememberLatest(badge)
    val latestActions = rememberLatest(actions)
    val latestDismiss = rememberLatest(onDismiss)
    val latestSubtitle = rememberLatest(subtitle?.takeIf { it.isNotEmpty() })

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MorpheTheme.shapes.medium,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = outlineStroke(borderColor),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (reducedMotion) Modifier
                    else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                leading != null -> {
                    leading()
                    Spacer(Modifier.width(12.dp))
                }
                icon != null -> {
                    MorpheBannerDisc(icon = icon, tone = tone)
                    Spacer(Modifier.width(12.dp))
                }
            }

            ContentWithTrailing(
                minContentWidth = BannerTextMinWidth,
                gap = 12.dp,
                modifier = Modifier.weight(1f),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(
                            visible = badge != null,
                            enter = inlineEnter,
                            exit = inlineExit,
                        ) {
                            latestBadge?.let { shown ->
                                MorpheBannerCounterBadge(
                                    text = shown,
                                    tone = if (tone == MorpheBannerTone.Neutral) MorpheBannerTone.Info else tone,
                                    contentKey = badgeKey,
                                    modifier = Modifier.padding(end = if (actions != null) 12.dp else 0.dp),
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = actions != null,
                            enter = inlineEnter,
                            exit = inlineExit,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                latestActions?.invoke(this)
                            }
                        }
                    }
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val titleStyle = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    if (reducedMotion) {
                        Text(
                            text = title,
                            style = titleStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Crossfade(
                            targetState = title,
                            animationSpec = tween(Defaults.ANIMATION_DURATION),
                            label = "bannerTitle",
                        ) { shownTitle ->
                            Text(
                                text = shownTitle,
                                style = titleStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = !subtitle.isNullOrEmpty(),
                        enter = if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(tween(Defaults.ANIMATION_DURATION)) +
                                expandVertically(
                                    tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing),
                                    expandFrom = Alignment.Top,
                                )
                        },
                        exit = if (reducedMotion) {
                            ExitTransition.None
                        } else {
                            fadeOut(tween(Defaults.ANIMATION_DURATION)) +
                                shrinkVertically(
                                    tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing),
                                    shrinkTowards = Alignment.Top,
                                )
                        },
                    ) {
                        latestSubtitle?.let { targetSubtitle ->
                            if (reducedMotion) {
                                Text(
                                    text = targetSubtitle,
                                    style = MorpheTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                AnimatedContent(
                                    targetState = targetSubtitle,
                                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
                                    contentKey = subtitleKey,
                                    label = "bannerSubtitle",
                                ) { shownSubtitle ->
                                    Text(
                                        text = shownSubtitle,
                                        style = MorpheTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = onDismiss != null,
                enter = inlineEnter,
                exit = inlineExit,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(12.dp))
                    MorpheBannerDismiss(onClick = { if (onDismiss != null) latestDismiss?.invoke() })
                }
            }
        }
    }
}

/** Circular tonal icon disc leading a [MorpheBanner]. */
@Composable
fun MorpheBannerDisc(
    icon: ImageVector,
    tone: MorpheBannerTone,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val colorSpec = tween<Color>(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION)
    val containerColor by animateColorAsState(tone.container, colorSpec, label = "bannerDiscContainer")
    val contentColor by animateColorAsState(tone.content, colorSpec, label = "bannerDiscContent")
    Box(
        modifier = modifier
            .size(MorpheBannerDefaults.LeadingSize)
            .background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Expressive wavy progress ring leading an active [MorpheBanner]. */
@Composable
fun MorpheBannerProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    MorpheProgressRing(progress = progress, modifier = modifier, content = content)
}

/** Fallback icon sized to sit inside a [MorpheBannerProgressRing]. */
@Composable
fun MorpheBannerRingIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Pill badge inside a [MorpheBanner] with a stationary pill and animated count text. */
@Composable
fun MorpheBannerCounterBadge(
    text: String,
    tone: MorpheBannerTone,
    modifier: Modifier = Modifier,
    contentKey: (String) -> Any? = { it },
) {
    val reducedMotion = LocalReducedMotion.current
    val isSharp = MorpheTheme.corners.isSharp
    val badgeShape = if (isSharp) MorpheTheme.shapes.extraSmall else RoundedCornerShape(percent = 50)
    val colorSpec = tween<Color>(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION)
    val containerColor by animateColorAsState(tone.container, colorSpec, label = "bannerBadgeContainer")
    val contentColor by animateColorAsState(tone.content, colorSpec, label = "bannerBadgeContent")
    val textStyle = MorpheTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )

    Box(
        modifier = modifier
            .clip(badgeShape)
            .background(containerColor)
            .then(
                if (reducedMotion) Modifier
                else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (reducedMotion) {
            Text(
                text = text,
                style = textStyle,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (fadeIn(tween(150)) + slideInVertically(tween(150)) { -it })
                        .togetherWith(fadeOut(tween(100)) + slideOutVertically(tween(100)) { it })
                },
                contentAlignment = Alignment.Center,
                contentKey = contentKey,
                label = "bannerCounterBadge",
            ) { shown ->
                Text(
                    text = shown,
                    style = textStyle,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun MorpheBannerAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    hoverAccent: Color? = null,
) = MorpheChoiceChip(
    text = label,
    active = false,
    dense = true,
    enabled = enabled,
    modifier = modifier,
    icon = icon,
    accent = hoverAccent ?: MorpheTheme.colors.primary,
    onClick = onClick,
)

@Composable
fun MorpheBannerDismiss(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hover = remember { MutableInteractionSource() }
    val isHovered by hover.collectIsHoveredAsState()
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(MorpheTheme.shapes.small)
            .hoverable(hover)
            .handCursor()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MorpheIcons.Clear,
            contentDescription = stringResource(Res.string.dismiss),
            tint = LocalContentColor.current.copy(alpha = if (isHovered) 1f else 0.7f),
            modifier = Modifier.size(14.dp),
        )
    }
}
