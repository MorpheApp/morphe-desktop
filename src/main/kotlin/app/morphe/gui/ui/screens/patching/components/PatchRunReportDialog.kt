/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    var warningsExpanded by remember(report) { mutableStateOf(true) }
    var logsExpanded by remember(report) { mutableStateOf(true) }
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(reportHeight),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hasWarnings) {
                val warningsModifier = if (!logsExpanded && warningsExpanded) {
                    Modifier.fillMaxWidth().weight(1f)
                } else {
                    Modifier.fillMaxWidth()
                }
                ReportSectionCard(
                    title = stringResource(Res.string.patcher_report_warnings),
                    icon = MorpheIcons.Warning,
                    iconTint = MorpheTheme.colors.warning,
                    expanded = warningsExpanded,
                    foldable = true,
                    onToggle = { warningsExpanded = !warningsExpanded },
                    trailing = {
                        MorpheBadge(
                            text = report.warnings.size.toString(),
                            tone = MorpheBadgeTone.Warning,
                        )
                    },
                    modifier = warningsModifier,
                ) {
                    val bodyModifier = if (logsExpanded) {
                        Modifier.fillMaxWidth().heightIn(max = reportHeight * 0.42f)
                    } else {
                        Modifier.fillMaxSize()
                    }
                    Box(modifier = bodyModifier) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(warningsScrollState)
                                    .padding(vertical = 8.dp),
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
                        VerticalScrollbar(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            adapter = rememberScrollbarAdapter(warningsScrollState),
                            style = MorpheScrollbarStyle(),
                        )
                    }
                }
            }

            val logsModifier = if (logsExpanded) {
                Modifier.fillMaxWidth().weight(1f)
            } else {
                Modifier.fillMaxWidth()
            }
            ReportSectionCard(
                title = stringResource(Res.string.patcher_report_logs),
                icon = MorpheIcons.Article,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                expanded = logsExpanded,
                foldable = hasWarnings,
                onToggle = { logsExpanded = !logsExpanded },
                modifier = logsModifier,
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

            if (!warningsExpanded && !logsExpanded) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReportSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    foldable: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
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
                    if (foldable) Modifier.clickable(role = Role.Button, onClick = onToggle)
                    else Modifier,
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
            AnimatedVisibility(visible = expanded) {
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
