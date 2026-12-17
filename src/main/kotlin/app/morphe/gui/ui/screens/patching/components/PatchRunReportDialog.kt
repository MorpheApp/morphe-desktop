/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.patching.PatchRunReport
import app.morphe.gui.ui.screens.patching.PatchingStatus
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.panelFill
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.Res
import app.morphe.morphe_desktop.generated.resources.close
import app.morphe.morphe_desktop.generated.resources.copied
import app.morphe.morphe_desktop.generated.resources.copy
import app.morphe.morphe_desktop.generated.resources.patcher_report_logs
import app.morphe.morphe_desktop.generated.resources.patcher_report_title
import app.morphe.morphe_desktop.generated.resources.patcher_report_warnings
import app.morphe.morphe_desktop.generated.resources.patcher_warning_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Outlined button opening [PatchRunReportDialog], showing an inline warning badge when
 * [warningCount] > 0.
 */
@Composable
fun PatchingReportButton(
    warningCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: MorpheButtonSize = MorpheButtonSize.DEFAULT,
    fullWarningLabel: Boolean = true,
) {
    MorpheButton(
        onClick = onClick,
        modifier = modifier,
        variant = MorpheButtonVariant.OUTLINED,
        size = size,
    ) {
        Icon(
            imageVector = MorpheIcons.Article,
            contentDescription = null,
            modifier = Modifier.size(size.iconSize),
        )
        Text(text = stringResource(Res.string.patcher_report_title))
        if (warningCount > 0) {
            MorpheBadge(
                text = if (fullWarningLabel) {
                    pluralStringResource(Res.plurals.patcher_warning_count, warningCount, warningCount)
                } else {
                    warningCount.toString()
                },
                icon = MorpheIcons.Warning,
                tone = MorpheBadgeTone.Warning,
            )
        }
    }
}

/**
 * Displays a finished patching run's report: warnings surfaced first in a collapsible section when
 * present, followed by the full patching banner cards and log output.
 */
@Composable
fun PatchRunReportDialog(
    appName: String,
    report: PatchRunReport,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val windowHeight = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }
    val reportHeight = (windowHeight * 0.65f).coerceIn(340.dp, 560.dp)
    val hasWarnings = report.warnings.isNotEmpty()
    val locale = currentLocale()
    val warningsScrollState = rememberScrollState()
    val logsScrollState = rememberScrollState()
    val warningsExpanded = remember(report) { MutableTransitionState(true) }
    val logsExpanded = remember(report) { MutableTransitionState(true) }
    var copied by remember(report) { mutableStateOf(false) }

    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.patcher_report_title),
        subtitle = appName,
        icon = MorpheIcons.Article,
        maxWidth = 720.dp,
        actions = {
            MorpheButton(
                label = stringResource(Res.string.close),
                variant = MorpheButtonVariant.GHOST,
                size = MorpheButtonSize.COMPACT,
                onClick = onDismiss,
            )
            MorpheButton(
                label = stringResource(if (copied) Res.string.copied else Res.string.copy),
                icon = if (copied) MorpheIcons.Check else MorpheIcons.ContentCopy,
                variant = if (copied) MorpheButtonVariant.SECONDARY else MorpheButtonVariant.PRIMARY,
                size = MorpheButtonSize.COMPACT,
                onClick = {
                    onCopy(report.toCopyText(locale))
                    copied = true
                },
            )
        },
    ) {
        FoldingCardStack(
            fillExpanded = logsExpanded,
            upperShare = 0.42f,
            modifier = Modifier
                .fillMaxWidth()
                .height(reportHeight),
        ) {
            if (hasWarnings) {
                ReportSectionCard(
                    title = stringResource(Res.string.patcher_report_warnings),
                    icon = MorpheIcons.Warning,
                    iconTint = MorpheTheme.colors.warning,
                    expandedState = warningsExpanded,
                    foldable = true,
                    trailing = {
                        MorpheBadge(
                            text = report.warnings.size.toString(),
                            tone = MorpheBadgeTone.Warning,
                        )
                    },
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(warningsScrollState)
                                    .padding(
                                        top = 8.dp,
                                        bottom = 8.dp,
                                        end = if (warningsScrollState.maxValue > 0) 12.dp else 0.dp,
                                    ),
                            ) {
                                val widestNumber = report.warnings.size.toString()
                                report.warnings.forEachIndexed { index, warning ->
                                    WarningReportRow(
                                        number = (index + 1).toString(),
                                        widestNumber = widestNumber,
                                        message = warning,
                                    )
                                }
                            }
                        }
                        if (warningsScrollState.maxValue > 0) {
                            Box(
                                modifier = Modifier.matchParentSize(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                VerticalScrollbar(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    adapter = rememberScrollbarAdapter(warningsScrollState),
                                    style = MorpheScrollbarStyle(),
                                )
                            }
                        }
                    }
                }
            }

            ReportSectionCard(
                title = stringResource(Res.string.patcher_report_logs),
                icon = MorpheIcons.Article,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                expandedState = logsExpanded,
                foldable = hasWarnings,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SelectionContainer(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(logsScrollState)
                                .padding(start = 12.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StartBannerCard(report.uiState)
                            Spacer(Modifier.height(8.dp))
                            report.uiState.logs.forEach { entry ->
                                LogEntryRow(entry)
                            }
                            if (report.uiState.status == PatchingStatus.COMPLETED) {
                                Spacer(Modifier.height(8.dp))
                                SuccessSummaryCard(report.uiState)
                            }
                        }
                    }
                    VerticalScrollbar(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        adapter = rememberScrollbarAdapter(logsScrollState),
                        style = MorpheScrollbarStyle(),
                    )
                }
            }
        }
    }
}

private object FoldsToNothing : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = 0
}

/**
 * Lays out one or two [ReportSectionCard]s within a bounded height so folding or unfolding the
 * lower card animates both the card container and its contents in lockstep while the upper card
 * smoothly yields or reclaims room.
 */
@Composable
internal fun FoldingCardStack(
    fillExpanded: MutableTransitionState<Boolean>,
    upperShare: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fills = fillExpanded.targetState
    val fillOpen by animateFloatAsState(
        targetValue = if (fills) 1f else 0f,
        animationSpec = MorpheMotion.mediumTween(),
    )

    Layout(content = content, modifier = modifier) { measurables, constraints ->
        require(measurables.size in 1..2) { "FoldingCardStack expects 1 or 2 cards" }
        val fill = measurables.last()
        val upper = measurables.first().takeIf { measurables.size == 2 }
        val height = constraints.maxHeight
        val gap = 10.dp.roundToPx()
        val cards = constraints.copy(minHeight = 0)

        val upperPlaceable = upper?.let {
            val folded = fill.minIntrinsicHeight(constraints.maxWidth)
            val closedLimit = (height - gap - folded).coerceAtLeast(0).toFloat()
            val openLimit = height * upperShare
            val limit = lerp(closedLimit, openLimit, fillOpen).toInt().coerceAtLeast(0)
            it.measure(cards.copy(maxHeight = limit))
        }
        val fillTop = upperPlaceable?.let { it.height + gap } ?: 0
        val room = (height - fillTop).coerceAtLeast(0)
        val fillPlaceable = fill.measure(cards.copy(minHeight = 0, maxHeight = room))

        layout(constraints.maxWidth, height) {
            upperPlaceable?.place(0, 0)
            fillPlaceable.place(0, fillTop)
        }
    }
}

@Composable
internal fun ReportSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    expandedState: MutableTransitionState<Boolean>,
    foldable: Boolean,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val expanded = expandedState.targetState
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MorpheMotion.fastTween(),
    )
    MorphePanel(
        modifier = modifier,
        color = panelFill,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val headerModifier = Modifier
                .fillMaxWidth()
                .then(
                    if (foldable) {
                        Modifier.clickable(role = Role.Button) {
                            expandedState.targetState = !expanded
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
            Row(
                modifier = headerModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title,
                    style = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) {
                    trailing()
                }
                if (foldable) {
                    Icon(
                        imageVector = MorpheIcons.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
            AnimatedVisibility(
                visibleState = expandedState,
                modifier = FoldsToNothing,
                enter = expandVertically(animationSpec = MorpheMotion.mediumTween()) +
                    fadeIn(animationSpec = MorpheMotion.mediumTween()),
                exit = shrinkVertically(animationSpec = MorpheMotion.mediumTween()) +
                    fadeOut(animationSpec = MorpheMotion.fastTween()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        thickness = 1.dp,
                    )
                    content()
                }
            }
        }
    }
}

@Composable
private fun WarningReportRow(
    number: String,
    widestNumber: String,
    message: String,
) {
    val warn = MorpheTheme.colors.warning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(warn.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = MorpheTheme.shapes.extraSmall,
            color = warn.copy(alpha = 0.25f),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (widestNumber != number) {
                    Text(
                        text = widestNumber,
                        style = MorpheTheme.typography.codeSmall.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.alpha(0f).clearAndSetSemantics { },
                    )
                }
                Text(
                    text = number,
                    style = MorpheTheme.typography.codeSmall.copy(fontWeight = FontWeight.Medium),
                    color = warn,
                )
            }
        }
        Text(
            text = message,
            style = MorpheTheme.typography.codeSmall,
            color = warn,
            modifier = Modifier.weight(1f),
        )
    }
}
