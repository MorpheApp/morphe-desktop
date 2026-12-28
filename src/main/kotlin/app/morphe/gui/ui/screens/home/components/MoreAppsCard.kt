/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.AppCard
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.appCardColors
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Card after the apps list leading to community patches. */
@Composable
internal fun MoreAppsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: MorpheFill? = LocalCardFills.current.globalFill,
) {
    AppCard(
        modifier = modifier.fillMaxWidth().heightIn(min = 74.dp),
        cornerRadius = MorpheTheme.shapes.mediumDp,
        fill = fill,
        onClick = onClick,
    ) {
        (val title, val subtitle, val isMonochrome) = appCardColors()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MorpheAppAvatar(
                name = stringResource(Res.string.home_more_apps_title),
                size = MorpheAvatarSize.ROW,
                onGradient = !isMonochrome,
                vectorIcon = MorpheIcons.Add,
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(Res.string.home_more_apps_title),
                    style = MorpheTheme.typography.titleSmall.copy(
                        color = title,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.home_more_apps_subtitle),
                    style = MorpheTheme.typography.labelSmall.copy(color = subtitle),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Notice dialog shown on first click before opening community patches. */
@Composable
internal fun CommunityPatchesNoticeDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.community_patches_notice_title),
        icon = MorpheIcons.Info,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.open),
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(stringResource(Res.string.community_patches_notice_message))
    }
}
