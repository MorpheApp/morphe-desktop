/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.helpers.DownloadHelper
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun DownloadHelperTrustPrompt() {
    val repository: DownloadHelperRepository = koinInject()
    val state by repository.state.collectAsState()
    val isPatching by LocalIsPatching.current
    val helper = state.awaitingTrust ?: return
    if (isPatching) return
    DownloadHelperTrustDialog(
        helper = helper,
        onTrust = { repository.trust(helper) },
        onNotNow = { repository.decline(helper) },
    )
}

@Composable
fun DownloadHelperTrustDialog(
    helper: DownloadHelper,
    onTrust: () -> Unit,
    onNotNow: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    MorpheDialog(
        onDismiss = onNotNow,
        title = stringResource(Res.string.download_helper_trust_title),
        subtitle = stringResource(Res.string.download_helper_trust_subtitle),
        icon = MorpheIcons.Download,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.download_helper_trust),
                dismissLabel = stringResource(Res.string.download_helper_not_now),
                onDismiss = onNotNow,
                onConfirm = onTrust,
            )
        },
    ) {
        DownloadHelperIdentity(helper)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.download_helper_trust_runs),
                style = MorpheTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            MorpheBadge(text = helper.launch.path, tone = MorpheBadgeTone.Code)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TrustList(
                title = stringResource(Res.string.download_helper_trust_sends),
                icon = MorpheIcons.Check,
                tint = MorpheTheme.colors.secondary,
                items = listOf(
                    stringResource(Res.string.download_helper_trust_sends_app),
                    stringResource(Res.string.download_helper_trust_sends_folder),
                ),
                modifier = Modifier.weight(1f),
            )
            TrustList(
                title = stringResource(Res.string.download_helper_trust_never_sends),
                icon = MorpheIcons.Close,
                tint = scheme.onSurfaceVariant,
                items = listOf(
                    stringResource(Res.string.download_helper_trust_never_sends_keys),
                    stringResource(Res.string.download_helper_trust_never_sends_settings),
                ),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                MorpheIcons.Warning,
                contentDescription = null,
                tint = MorpheTheme.colors.warning,
                modifier = Modifier.size(MorpheTheme.dimens.iconStandard),
            )
            MorpheDialogText(stringResource(Res.string.download_helper_trust_warning))
        }
    }
}

@Composable
fun DownloadHelperRunFileDialog(
    file: File,
    onRun: () -> Unit,
    onCancel: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onCancel,
        title = stringResource(Res.string.download_helper_run_file_title),
        subtitle = stringResource(Res.string.download_helper_run_file_subtitle),
        icon = MorpheIcons.Warning,
        accent = MorpheTheme.colors.warning,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.download_helper_run_file_confirm),
                onDismiss = onCancel,
                onConfirm = onRun,
            )
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.download_helper_trust_runs),
                style = MorpheTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MorpheBadge(text = file.absolutePath, tone = MorpheBadgeTone.Code)
        }
        MorpheDialogText(stringResource(Res.string.download_helper_run_file_warning))
    }
}

@Composable
fun DownloadHelperIdentity(
    helper: DownloadHelper,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MorpheAppAvatar(name = helper.name, size = MorpheAvatarSize.MEDIUM)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = helper.name,
                style = MorpheTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = helper.author?.let { stringResource(Res.string.download_helper_version_by, helper.version, it) }
                    ?: stringResource(Res.string.download_helper_version, helper.version),
                style = MorpheTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun TrustList(
    title: String,
    icon: ImageVector,
    tint: Color,
    items: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                Text(
                    text = item,
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
