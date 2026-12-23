/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.Logger
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.helpers.AddHelperResult
import app.morphe.gui.helpers.DownloadHelper
import app.morphe.gui.helpers.DownloadHelperFolder
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.helpers.HelperTrust
import app.morphe.gui.ui.components.DownloadHelperIdentity
import app.morphe.gui.ui.components.DownloadHelperRunFileDialog
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun DownloadHelpersSection() {
    val repository: DownloadHelperRepository = koinInject()
    val state by repository.state.collectAsState()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val pickTitle = stringResource(Res.string.settings_download_helpers_add_title)
    var addProblem by remember { mutableStateOf<AddHelperResult?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var isAdding by remember { mutableStateOf(false) }

    pendingFile?.let { file ->
        DownloadHelperRunFileDialog(
            file = file,
            onRun = {
                pendingFile = null
                addProblem = null
                isAdding = true
                scope.launch {
                    addProblem = repository.add(file).takeUnless { it is AddHelperResult.Added }
                    isAdding = false
                }
            },
            onCancel = { pendingFile = null },
        )
    }

    SettingsSection(
        id = SettingsSectionId.DOWNLOAD_HELPERS,
        subtitle = stringResource(Res.string.settings_download_helpers_subtitle),
    ) {
        val enabled = !LocalSettingsLocked.current
        SettingsGroup {
            blockItem(
                key = "download_helpers_header",
                title = stringResource(Res.string.settings_download_helpers_apps_title),
                keywords = listOf(stringResource(Res.string.settings_download_helpers_apps_desc), "helper", "download", "apk", "jar", "trust"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.settings_download_helpers_apps_title),
                                style = MorpheTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (state.helpers.isNotEmpty()) {
                                MorpheBadge(
                                    text = stringResource(
                                        Res.string.settings_download_helpers_trusted_count,
                                        state.trusted.size,
                                        state.helpers.size,
                                    ),
                                )
                            }
                        }
                        Text(
                            text = stringResource(Res.string.settings_download_helpers_apps_desc),
                            style = MorpheTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MorpheButton(
                            label = stringResource(Res.string.settings_download_helpers_rescan),
                            icon = MorpheIcons.Refresh,
                            variant = MorpheButtonVariant.OUTLINED,
                            size = MorpheButtonSize.COMPACT,
                            enabled = enabled && !state.isScanning,
                            onClick = repository::rescan,
                        )
                        MorpheButton(
                            label = stringResource(Res.string.settings_download_helpers_open_folder),
                            icon = MorpheIcons.FolderOpen,
                            variant = MorpheButtonVariant.OUTLINED,
                            size = MorpheButtonSize.COMPACT,
                            enabled = enabled,
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    try {
                                        val folder = DownloadHelperFolder.dir.apply { mkdirs() }
                                        if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(folder)
                                    } catch (e: Exception) {
                                        Logger.error("Failed to open download helpers folder", e)
                                    }
                                }
                            },
                        )
                        MorpheButton(
                            label = stringResource(Res.string.settings_download_helpers_add),
                            icon = MorpheIcons.Add,
                            variant = MorpheButtonVariant.PRIMARY,
                            size = MorpheButtonSize.COMPACT,
                            enabled = enabled && !isAdding,
                            onClick = {
                                scope.launch {
                                    pendingFile = MorpheFilePicker.pickFile(title = pickTitle) ?: return@launch
                                }
                            },
                        )
                    }
                    addProblem?.let { problem ->
                        Text(
                            text = stringResource(
                                when (problem) {
                                    AddHelperResult.NoAnswer -> Res.string.settings_download_helpers_add_no_answer
                                    AddHelperResult.NotSaved -> Res.string.settings_download_helpers_add_not_saved
                                    else -> Res.string.settings_download_helpers_add_invalid
                                }
                            ),
                            style = MorpheTheme.typography.bodySmall,
                            color = MorpheTheme.colors.danger,
                        )
                    }
                }
            }

            if (state.helpers.isEmpty()) {
                blockItem(
                    key = "download_helpers_empty",
                    title = stringResource(Res.string.settings_download_helpers_empty_title),
                    keywords = listOf("helper", "download"),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(Res.string.settings_download_helpers_empty_title),
                            style = MorpheTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.settings_download_helpers_empty_desc),
                            style = MorpheTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.helpers.forEach { helper ->
                blockItem(
                    key = "download_helper_${helper.id}_${helper.launch.path}",
                    title = helper.name,
                    keywords = listOf(helper.id, helper.launch.path, "helper", "trust"),
                ) {
                    HelperRow(
                        helper = helper,
                        enabled = enabled,
                        onTrust = { repository.review(helper) },
                        onUntrust = { repository.decline(helper) },
                        onForget = { repository.forget(helper) },
                    )
                }
            }

            toggleItem(
                key = "download_helpers_open_right_away",
                title = stringResource(Res.string.settings_download_helpers_open_right_away),
                description = stringResource(Res.string.settings_download_helpers_open_right_away_desc),
                checked = state.openRightAway,
                defaultChecked = false,
                enabled = enabled,
                onCheckedChange = repository::setOpenRightAway,
            )
            toggleItem(
                key = "download_helpers_batch",
                title = stringResource(Res.string.settings_download_helpers_batch),
                description = stringResource(Res.string.settings_download_helpers_batch_desc),
                checked = state.autoDownloadInBatch,
                defaultChecked = false,
                enabled = enabled,
                onCheckedChange = repository::setAutoDownloadInBatch,
            )
            actionItem(
                key = "download_helpers_docs",
                title = stringResource(Res.string.settings_download_helpers_docs),
                description = stringResource(Res.string.settings_download_helpers_docs_desc),
                onClick = { uriHandler.openUri(AppConstants.DOWNLOAD_HELPERS_DOCS_URL) },
                trailing = {
                    Icon(
                        imageVector = MorpheIcons.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun HelperRow(
    helper: DownloadHelper,
    enabled: Boolean,
    onTrust: () -> Unit,
    onUntrust: () -> Unit,
    onForget: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DownloadHelperIdentity(helper) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (helper.trust) {
                    HelperTrust.TRUSTED -> MorpheButton(
                        label = stringResource(Res.string.settings_download_helpers_untrust),
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                        enabled = enabled,
                        onClick = onUntrust,
                    )
                    HelperTrust.UNTRUSTED -> MorpheButton(
                        label = stringResource(Res.string.download_helper_trust),
                        variant = MorpheButtonVariant.PRIMARY,
                        size = MorpheButtonSize.COMPACT,
                        enabled = enabled,
                        onClick = onTrust,
                    )
                    HelperTrust.MISSING -> Unit
                }
                MorpheButton(
                    label = stringResource(Res.string.settings_download_helpers_forget),
                    variant = MorpheButtonVariant.GHOST,
                    size = MorpheButtonSize.COMPACT,
                    enabled = enabled,
                    onClick = onForget,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (helper.trust) {
                HelperTrust.TRUSTED -> MorpheBadge(
                    text = stringResource(Res.string.settings_download_helpers_tag_trusted),
                    tone = MorpheBadgeTone.Success,
                )
                HelperTrust.UNTRUSTED -> MorpheBadge(
                    text = stringResource(Res.string.settings_download_helpers_tag_not_trusted),
                    tone = MorpheBadgeTone.Warning,
                )
                HelperTrust.MISSING -> MorpheBadge(
                    text = stringResource(Res.string.settings_download_helpers_tag_missing),
                    tone = MorpheBadgeTone.Error,
                )
            }
            helper.updatedFrom?.let {
                MorpheBadge(
                    text = stringResource(Res.string.settings_download_helpers_tag_updated, it),
                    tone = MorpheBadgeTone.Primary,
                )
            }
            MorpheBadge(
                text = helper.launch.path,
                tone = MorpheBadgeTone.Code,
                strikethrough = helper.trust == HelperTrust.MISSING,
            )
        }
        when (helper.trust) {
            HelperTrust.UNTRUSTED -> stringResource(Res.string.settings_download_helpers_untrusted_desc)
            HelperTrust.MISSING -> stringResource(Res.string.settings_download_helpers_missing_desc)
            HelperTrust.TRUSTED -> null
        }?.let {
            Text(
                text = it,
                style = MorpheTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
