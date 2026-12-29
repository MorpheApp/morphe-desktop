/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patches.components.selection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.model.PatchLockState
import app.morphe.engine.model.PatchMetadata
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.rememberTranslated
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.contrastingForeground
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PatchListItem(
    patch: PatchMetadata,
    isSelected: Boolean,
    onToggle: () -> Unit,
    isNew: Boolean = false,
    sourceName: String? = null,
    packageName: String = "",
    lockState: PatchLockState = PatchLockState.NONE,
    patchOptionValues: Map<String, String> = emptyMap(),
    getOptionValue: (optionKey: String, default: String?) -> String = { _, d -> d ?: "" },
    onOptionValueChange: (optionKey: String, value: String) -> Unit = { _, _ -> }
) {
    val primaryColor = MorpheTheme.colors.primary
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val colors = MaterialTheme.colorScheme
    val containerColor = when {
        isSelected -> primaryColor.copy(alpha = 0.22f)
        isHovered -> primaryColor.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val borderColor by animateColorAsState(
        when {
            isSelected -> primaryColor.copy(alpha = 0.7f)
            isHovered -> colors.outlineVariant
            else -> colors.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = MorpheMotion.fastTween()
    )

    var showOptions by remember { mutableStateOf(false) }
    val hasOptions = patch.options.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.small)
            .background(containerColor, MorpheTheme.shapes.small)
            .outlineBorder(borderColor, MorpheTheme.shapes.small)
            .hoverable(interactionSource)
    ) {
        // Include badge status in row content description for accessibility.
        val enabledString = stringResource(Res.string.patch_selection_option_enabled)
        val disabledString = stringResource(Res.string.patch_selection_option_disabled)
        val newString = stringResource(Res.string.patch_selection_badge_new)
        val rowDescription = listOfNotNull(
            patch.displayName,
            if (isSelected) enabledString else disabledString,
            newString.takeIf { isNew },
        ).joinToString(", ")
        val isLocked = lockState == PatchLockState.LOCKED_OFF
        // Allow enabling a LOCKED_ON patch if unselected, but block turning it off once selected.
        val isHeldOn = lockState == PatchLockState.LOCKED_ON && isSelected
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isLocked) 0.5f else 1f)
                .then(
                    if (!isLocked && !isHeldOn) Modifier.handCursor().clickable(interactionSource = interactionSource, indication = null, onClick = onToggle)
                    else Modifier
                )
                .semantics(mergeDescendants = true) { contentDescription = rowDescription }
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val boxShape = MorpheTheme.shapes.small
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(boxShape)
                    .background(if (isSelected) primaryColor else Color.Transparent, boxShape)
                    .then(
                        if (isSelected) Modifier
                        else Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            boxShape,
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = MorpheIcons.Check,
                        contentDescription = null,
                        tint = primaryColor.contrastingForeground(),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = patch.displayName,
                        style = MorpheTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (lockState == PatchLockState.LOCKED_OFF) {
                        MorpheBadge(text = stringResource(Res.string.patch_selection_lock_unavailable), tone = MorpheBadgeTone.Neutral)
                    }

                    if (isHeldOn) {
                        MorpheBadge(text = stringResource(Res.string.patch_selection_lock_required), tone = MorpheBadgeTone.Neutral)
                    }

                    if (isNew) {
                        MorpheBadge(text = stringResource(Res.string.patch_selection_badge_new), tone = MorpheBadgeTone.Primary)
                    }

                    if (sourceName != null) {
                        MorpheBadge(
                            text = sourceName,
                            tone = if (isSelected) MorpheBadgeTone.Primary else MorpheBadgeTone.Neutral,
                        )
                    }

                    if (patch.compatiblePackages.isNotEmpty()) {
                        val genericSegments = setOf("com", "org", "net", "android", "google", "apps", "app", "www")
                        patch.compatiblePackages.take(2).forEach { (val name, val rawDisplayName = displayName) ->
                            val displayName = rawDisplayName?.takeIf { it.isNotBlank() } ?: run {
                                val meaningful = name.split(".").filter { it !in genericSegments }
                                meaningful.takeLast(2).joinToString(" ")
                                    .replaceFirstChar { it.uppercase() }
                            }
                            MorpheBadge(
                                text = displayName,
                                tone = MorpheBadgeTone.Neutral,
                            )
                        }
                    }
                }

                if (patch.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = rememberTranslated(patch.description),
                        style = MorpheTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hasOptions) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val layoutDirection = LocalLayoutDirection.current
                    MorpheIconButton(
                        icon = MorpheIcons.Settings,
                        contentDescription = stringResource(Res.string.patch_selection_configure_options_description),
                        size = MorpheIconButtonSize.LARGE,
                        iconSize = 22.dp,
                        variant = if (showOptions) MorpheIconButtonVariant.PRIMARY else MorpheIconButtonVariant.OUTLINED,
                        onClick = { showOptions = !showOptions }
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = if (layoutDirection == LayoutDirection.Rtl) (-3).dp else 3.dp, y = (-3).dp)
                            .size(18.dp)
                            .background(primaryColor, MorpheTheme.shapes.small),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${patch.options.size}",
                            style = MorpheTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        if (hasOptions) {
            val optionDivider = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f)

            AnimatedVisibility(
                visible = showOptions,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .drawBehind {
                            drawLine(
                                color = optionDivider,
                                start = Offset(14.dp.toPx(), 0f),
                                end = Offset(size.width - 14.dp.toPx(), 0f),
                                strokeWidth = 1f
                            )
                        }
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    patch.options.forEach { option ->
                        val optValue = patchOptionValues["${patch.name}.${option.key}"]
                            ?: getOptionValue(option.key, option.default)
                        PatchOptionEditor(
                            option = option,
                            value = optValue,
                            packageName = packageName,
                            onValueChange = { onOptionValueChange(option.key, it) }
                        )
                    }
                }
            }
        }
    }
}
