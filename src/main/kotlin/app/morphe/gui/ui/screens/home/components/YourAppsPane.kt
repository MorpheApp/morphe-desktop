/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Filter chips for the unified home apps catalog (`All`, `Patched`, contextual `Updates` and `On device`). */
@Composable
fun AppListFilterChips(
    filter: AppListFilter,
    onSelect: (AppListFilter) -> Unit,
    allCount: Int,
    patchedCount: Int,
    modifier: Modifier = Modifier,
    updateCount: Int = 0,
    onDeviceCount: Int = 0,
    hiddenCount: Int = 0,
    hasReadyDevice: Boolean = false,
    pinned: AppListFilter = AppListFilter.ALL,
    onPin: (AppListFilter) -> Unit = {},
) {
    FlowRow(
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        val allLabel = stringResource(Res.string.home_filter_all)
        val patchedLabel = stringResource(Res.string.patched)
        PinnableFilterChip(
            text = if (allCount > 0) "$allLabel · $allCount" else allLabel,
            active = filter == AppListFilter.ALL,
            pinned = pinned == AppListFilter.ALL,
            onClick = { onSelect(AppListFilter.ALL) },
            onPin = { onPin(AppListFilter.ALL) },
        )
        PinnableFilterChip(
            text = if (patchedCount > 0) "$patchedLabel · $patchedCount" else patchedLabel,
            active = filter == AppListFilter.PATCHED,
            pinned = pinned == AppListFilter.PATCHED,
            onClick = { onSelect(AppListFilter.PATCHED) },
            onPin = { onPin(AppListFilter.PATCHED) },
        )
        if (updateCount > 0 || filter == AppListFilter.UPDATES || pinned == AppListFilter.UPDATES) {
            val updatesLabel = stringResource(Res.string.home_filter_updates)
            PinnableFilterChip(
                text = if (updateCount > 0) "$updatesLabel · $updateCount" else updatesLabel,
                active = filter == AppListFilter.UPDATES,
                pinned = pinned == AppListFilter.UPDATES,
                onClick = { onSelect(AppListFilter.UPDATES) },
                onPin = { onPin(AppListFilter.UPDATES) },
            )
        }
        if (hasReadyDevice || onDeviceCount > 0 || filter == AppListFilter.ON_DEVICE || pinned == AppListFilter.ON_DEVICE) {
            val deviceLabel = stringResource(Res.string.home_filter_on_device)
            PinnableFilterChip(
                text = if (onDeviceCount > 0) "$deviceLabel · $onDeviceCount" else deviceLabel,
                active = filter == AppListFilter.ON_DEVICE,
                pinned = pinned == AppListFilter.ON_DEVICE,
                onClick = { onSelect(AppListFilter.ON_DEVICE) },
                onPin = { onPin(AppListFilter.ON_DEVICE) },
            )
        }
        if (hiddenCount > 0 || filter == AppListFilter.HIDDEN) {
            val hiddenLabel = stringResource(Res.string.home_filter_hidden)
            MorpheChoiceChip(
                text = if (hiddenCount > 0) "$hiddenLabel · $hiddenCount" else hiddenLabel,
                active = filter == AppListFilter.HIDDEN,
                onClick = { onSelect(AppListFilter.HIDDEN) },
            )
        }
    }
}

@Composable
private fun PinnableFilterChip(
    text: String,
    active: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onPin: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val pinHover = remember { MutableInteractionSource() }
    val pinHovered by pinHover.collectIsHoveredAsState()
    val colors = MorpheTheme.colors
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val pinAlpha by animateFloatAsState(
        when {
            pinned -> 1f
            pinHovered -> 0.9f
            hovered -> 0.45f
            else -> 0f
        }
    )
    val pinTint = when {
        pinned -> if (active) colors.primary else muted
        pinHovered -> colors.primary
        else -> muted
    }
    MorpheChoiceChip(
        text = text,
        active = active,
        onClick = onClick,
        modifier = Modifier.hoverable(hover),
        trailingContent = if (pinned || hovered || pinAlpha > 0f) {
            {
                MorpheTooltip(
                    text = stringResource(if (pinned) Res.string.home_filter_pinned_tooltip else Res.string.home_filter_pin_tooltip),
                    enabled = pinned || hovered,
                ) {
                    Icon(
                        MorpheIcons.PushPin,
                        contentDescription = stringResource(Res.string.home_filter_pin_description, text),
                        tint = pinTint,
                        modifier = Modifier
                            .size(14.dp)
                            .alpha(pinAlpha)
                            .rotate(if (pinned) 0f else 30f)
                            .hoverable(pinHover)
                            .then(
                                if (pinned) Modifier
                                else Modifier.handCursor().clickable(
                                    interactionSource = pinHover,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onPin,
                                )
                            ),
                    )
                }
            }
        } else null,
    )
}

@Composable
internal fun YourAppsEmptyHint(title: String, subtitle: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 36.dp, start = 16.dp, end = 16.dp),
    ) {
        Text(
            text = title,
            style = MorpheTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MorpheTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
