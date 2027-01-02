/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.rememberLabelColumnWidth
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.AppIconState
import app.morphe.morphe_desktop.generated.resources.Res
import app.morphe.morphe_desktop.generated.resources.handoff_copy_path
import app.morphe.morphe_desktop.generated.resources.handoff_fact_file
import app.morphe.morphe_desktop.generated.resources.handoff_fact_package
import app.morphe.morphe_desktop.generated.resources.handoff_fact_patches
import app.morphe.morphe_desktop.generated.resources.handoff_fact_signed
import app.morphe.morphe_desktop.generated.resources.handoff_on_this_computer
import app.morphe.morphe_desktop.generated.resources.handoff_open_folder
import org.jetbrains.compose.resources.stringResource

private val FactLabelMinWidth = 64.dp

/** The "from" end of the handoff: the patched app as it sits on this computer. */
@Composable
internal fun HandoffAppCard(
    name: String,
    icon: AppIconState,
    subtitle: String,
    patches: String?,
    signedWith: String?,
    fileName: String,
    filePath: String,
    goneNote: String?,
    sent: Boolean,
    showFacts: Boolean,
    onOpenFolder: () -> Unit = {},
    onCopyPath: () -> Unit = {},
    modifier: Modifier = Modifier,
    badgeIcon: ImageVector = MorpheIcons.Check,
    badgeColor: Color = MorpheTheme.colors.secondary,
    packageName: String? = null,
    showFileActions: Boolean = true,
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val shape = MorpheTheme.shapes.large
    val iconAlpha by animateFloatAsState(if (sent) 0.5f else 1f, MorpheMotion.revealTween())

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HandoffEndLabel(icon = MorpheIcons.Monitor, text = stringResource(Res.string.handoff_on_this_computer))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = MaterialTheme.colorScheme.scrim, spotColor = MaterialTheme.colorScheme.scrim)
                .background(MaterialTheme.colorScheme.surface, shape)
                .border(1.dp, outline, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box {
                    MorpheAppAvatar(
                        name = name,
                        size = MorpheAvatarSize.LARGE,
                        icon = icon,
                        modifier = Modifier.alpha(iconAlpha),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 6.dp)
                            .size(20.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(2.5.dp)
                            .background(badgeColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MorpheTheme.typography.codeSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (showFacts) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawLine(
                                color = outline,
                                start = Offset.Zero,
                                end = Offset(size.width, 0f),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                            )
                        }
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val packageLabel = stringResource(Res.string.handoff_fact_package)
                    val patchesLabel = stringResource(Res.string.handoff_fact_patches)
                    val signedLabel = stringResource(Res.string.handoff_fact_signed)
                    val fileLabel = stringResource(Res.string.handoff_fact_file)
                    val labelWidth = rememberLabelColumnWidth(
                        labels = listOf(packageLabel, patchesLabel, signedLabel, fileLabel),
                        style = MorpheTheme.typography.labelSmall,
                        min = FactLabelMinWidth,
                    )
                    packageName?.takeIf { it.isNotBlank() }?.let { Fact(packageLabel, it, labelWidth, mono = true) }
                    patches?.let { Fact(patchesLabel, it, labelWidth) }
                    signedWith?.let { Fact(signedLabel, it, labelWidth) }
                    MorpheTooltip(text = filePath) {
                        Fact(fileLabel, fileName, labelWidth, mono = true, struck = goneNote != null)
                    }
                }
            }
            if (goneNote != null) {
                Text(
                    text = goneNote,
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                )
            } else if (showFileActions) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MorpheButton(
                        label = stringResource(Res.string.handoff_open_folder),
                        modifier = WholeLabel,
                        icon = MorpheIcons.Folder,
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                        onClick = onOpenFolder,
                    )
                    MorpheButton(
                        label = stringResource(Res.string.handoff_copy_path),
                        modifier = WholeLabel,
                        icon = MorpheIcons.ContentCopy,
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                        onClick = onCopyPath,
                    )
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, labelWidth: Dp, mono: Boolean = false, struck: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
            modifier = Modifier.width(labelWidth),
        )
        Text(
            text = value,
            style = (if (mono) MorpheTheme.typography.codeSmall else MorpheTheme.typography.bodySmall).copy(
                textDecoration = if (struck) TextDecoration.LineThrough else null,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
