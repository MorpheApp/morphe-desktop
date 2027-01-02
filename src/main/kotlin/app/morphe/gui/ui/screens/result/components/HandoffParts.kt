/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheProgressRing
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.maxWidth
import app.morphe.gui.ui.components.rememberLabelColumnWidth
import app.morphe.gui.ui.components.staggeredEntrance
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.patching.components.PatchingReportButton
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.morphe_desktop.generated.resources.Res
import app.morphe.morphe_desktop.generated.resources.close
import app.morphe.morphe_desktop.generated.resources.handoff_also
import app.morphe.morphe_desktop.generated.resources.handoff_run_log
import app.morphe.morphe_desktop.generated.resources.result_screen_patch_another_button
import org.jetbrains.compose.resources.stringResource

/** Where something the settings did, or will do, stands. */
enum class AlsoStatus { OK, WAIT, IDLE, BAD }

/** One "Also" chip: what a setting did with this app, with an optional fix-it [action]. */
data class AlsoItem(
    val key: String,
    val text: String,
    val hint: String,
    val status: AlsoStatus,
    val dim: Boolean = false,
    val action: String? = null,
    val onClick: () -> Unit,
)

@Composable
internal fun HandoffAlsoRow(
    items: List<AlsoItem>,
    onRunLog: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    trailingActionIcon: ImageVector = MorpheIcons.Article,
) {
    val rule = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawLine(rule, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(top = 14.dp, bottom = 18.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.handoff_also),
                style = MorpheTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                modifier = Modifier.padding(end = 4.dp),
            )
            items.forEachIndexed { index, (val text, val hint, val status, val dim, val action, val onClick) ->
                MorpheTooltip(text = hint, modifier = Modifier.staggeredEntrance(index, stepMillis = 70L, startMillis = 600L)) {
                    MorpheChoiceChip(
                        text = text,
                        dense = true,
                        modifier = Modifier.alpha(if (dim) 0.8f else 1f),
                        leadingContent = { AlsoGlyph(status) },
                        trailingContent = action?.let { label ->
                            {
                                Text(
                                    text = "· $label",
                                    style = MorpheTheme.typography.labelMedium,
                                    color = MorpheTheme.colors.primary,
                                )
                            }
                        },
                        onClick = onClick,
                    )
                }
            }
        }
        if (onRunLog != null) {
            MorpheButton(
                label = trailingActionLabel ?: stringResource(Res.string.handoff_run_log),
                icon = trailingActionIcon,
                variant = MorpheButtonVariant.OUTLINED,
                size = MorpheButtonSize.COMPACT,
                onClick = onRunLog,
            )
        }
    }
}

@Composable
private fun AlsoGlyph(status: AlsoStatus) {
    when (status) {
        AlsoStatus.OK, AlsoStatus.BAD -> {
            val tone = if (status == AlsoStatus.OK) MorpheBadgeTone.Success else MorpheBadgeTone.Error
            Box(
                modifier = Modifier.size(16.dp).background(tone.container, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (status == AlsoStatus.OK) MorpheIcons.Check else MorpheIcons.Close,
                    contentDescription = null,
                    tint = tone.content,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        AlsoStatus.WAIT -> MorpheProgressRing(progress = null, size = 14.dp, strokeWidth = 2.dp)
        AlsoStatus.IDLE -> Icon(
            imageVector = MorpheIcons.RadioButtonUnchecked,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** What's on a phone already, under it, before installing. Warnings stand out. */
@Composable
internal fun HandoffPhoneCheck(
    text: String,
    tone: MorpheBadgeTone,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 230.dp,
) {
    val warn = tone == MorpheBadgeTone.Warning
    MorphePanel(
        modifier = modifier.maxWidth(maxWidth),
        color = if (warn) tone.container.copy(alpha = 0.08f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.015f),
        border = outlineStroke(if (warn) tone.content.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(7.dp)
                    .background(if (tone == MorpheBadgeTone.Neutral) MaterialTheme.colorScheme.outline else tone.content, CircleShape),
            )
            Text(
                text = text,
                style = MorpheTheme.typography.bodySmall,
                color = if (warn) tone.content else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One phone to pick in [HandoffDevicePicker]. */
data class PickableDevice(
    val id: String,
    val name: String,
    val status: String,
    val ready: Boolean,
    val chosen: Boolean,
    val hint: String? = null,
)

/** The phones Morphe sees: pick one, or with [multi], tick the ones to install on. */
@Composable
internal fun HandoffDevicePicker(
    devices: List<PickableDevice>,
    multi: Boolean,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        devices.forEach { (val id, val name, val status, val ready, val chosen, val hint) ->
            MorpheTooltip(text = hint.orEmpty(), enabled = hint != null) {
                MorpheChoiceChip(
                    text = name,
                    active = chosen,
                    dense = true,
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth(),
                    leadingContent = {
                        if (multi) {
                            Icon(
                                imageVector = if (chosen) MorpheIcons.CheckCircle else MorpheIcons.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (chosen) MorpheTheme.colors.primary else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        } else {
                            Box(
                                Modifier.size(8.dp).background(
                                    if (ready) MorpheTheme.colors.secondary else MorpheTheme.colors.warning,
                                    CircleShape,
                                ),
                            )
                        }
                    },
                    trailingContent = {
                        Text(
                            text = status,
                            style = MorpheTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                        )
                    },
                    onClick = { onPick(id) },
                )
            }
        }
    }
}

enum class LogLineState { OK, RUNNING, WAITING, FAILED, SKIPPED, WARN }

data class RunLogLine(
    val time: String,
    val verb: String,
    val text: String,
    val result: String,
    val state: LogLineState,
)

private val RunLogVerbMinWidth = 64.dp

@Composable
private fun runLogVerbStyle() = MorpheTheme.typography.codeExtraSmall.copy(letterSpacing = 0.12.em)

/** The step-by-step of what happened to this APK, sliding in from the side. */
@Composable
internal fun RunLogDrawer(
    open: Boolean,
    title: String,
    lines: List<RunLogLine>,
    onClose: () -> Unit,
    fullWidth: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = open,
        modifier = modifier,
        enter = slideInHorizontally(MorpheMotion.revealTween()) { it } + fadeIn(MorpheMotion.mediumTween()),
        exit = slideOutHorizontally(MorpheMotion.revealTween(MorpheMotion.DURATION_REVEAL_SHORT)) { it } + fadeOut(MorpheMotion.mediumTween()),
    ) {
        val rule = MaterialTheme.colorScheme.outlineVariant
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier.width(520.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
                .drawBehind { drawLine(rule, Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind { drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                    .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                MorpheIconButton(
                    icon = MorpheIcons.Close,
                    contentDescription = stringResource(Res.string.close),
                    size = MorpheIconButtonSize.COMPACT,
                    variant = MorpheIconButtonVariant.GHOST,
                    onClick = onClose,
                )
            }
            val verbWidth = rememberLabelColumnWidth(lines.map { it.verb.uppercase() }, runLogVerbStyle(), RunLogVerbMinWidth)
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                itemsIndexed(lines, key = { index, line -> "$index:${line.verb}" }) { index, line ->
                    RunLogRow(line, verbWidth, Modifier.staggeredEntrance(index, stepMillis = 40L, startMillis = 0L))
                }
            }
        }
    }
}

@Composable
private fun RunLogRow(line: RunLogLine, verbWidth: Dp, modifier: Modifier = Modifier) {
    val rule = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val mute = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText)
    val accent: Color = when (line.state) {
        LogLineState.OK -> MorpheTheme.colors.secondary
        LogLineState.RUNNING -> MorpheTheme.colors.primary
        LogLineState.FAILED -> MorpheTheme.colors.danger
        LogLineState.WARN -> MorpheTheme.colors.warning
        LogLineState.WAITING, LogLineState.SKIPPED -> mute
    }
    val verbColor = if (line.state == LogLineState.OK || line.state == LogLineState.WARN) MorpheTheme.colors.primary else accent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (line.state == LogLineState.SKIPPED) 0.45f else 1f)
            .drawBehind { drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(line.time, style = MorpheTheme.typography.codeSmall, color = mute, modifier = Modifier.width(58.dp))
        Text(
            text = line.verb.uppercase(),
            style = runLogVerbStyle(),
            color = verbColor,
            modifier = Modifier.width(verbWidth),
        )
        Text(
            text = line.text,
            style = MorpheTheme.typography.codeSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(line.result, style = MorpheTheme.typography.codeExtraSmall, color = accent, textAlign = TextAlign.End)
    }
}

/** The bottom bar with the optional Patching report and Patch another buttons. */
@Composable
internal fun HandoffFooter(
    patchAnotherFirst: Boolean,
    onPatchAnother: () -> Unit,
    modifier: Modifier = Modifier,
    hasReport: Boolean = false,
    warningCount: Int = 0,
    onOpenReport: (() -> Unit)? = null,
    primaryLabel: String? = null,
) {
    val rule = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawLine(rule, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasReport && onOpenReport != null) {
            PatchingReportButton(
                warningCount = warningCount,
                onClick = onOpenReport,
            )
        }
        Spacer(Modifier.weight(1f))
        MorpheButton(
            label = primaryLabel ?: stringResource(Res.string.result_screen_patch_another_button),
            variant = if (patchAnotherFirst) MorpheButtonVariant.FILLED else MorpheButtonVariant.OUTLINED,
            onClick = onPatchAnother,
        )
    }
}
