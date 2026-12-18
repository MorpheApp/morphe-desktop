/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.repository.SettingsBackup
import app.morphe.gui.data.repository.SettingsBackupException
import app.morphe.gui.data.repository.SettingsBackupProblem
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.MorpheSwitch
import app.morphe.gui.ui.components.SettingsStateHolder
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private data class BackupNotice(val text: String, val error: Boolean)

private data class PendingImport(val fileName: String, val backup: SettingsBackup)

/** System → Import & export: save settings to a file or apply a backup from another install. */
@Composable
internal fun BackupSettings(settings: SettingsStateHolder) {
    val scope = rememberCoroutineScope()
    var showExportOptions by remember { mutableStateOf(false) }
    var includeAccessTokens by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<PendingImport?>(null) }
    var exportNotice by remember { mutableStateOf<BackupNotice?>(null) }
    var importNotice by remember { mutableStateOf<BackupNotice?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun exportToFile() {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val destination = MorpheFilePicker.saveFile(
                    title = getString(Res.string.settings_backup_export_picker_title),
                    baseName = "morphe-settings",
                    extension = "json",
                ) ?: return@launch
                val result = settings.exportSettings(destination, includeAccessTokens)
                exportNotice = if (result.isSuccess) {
                    BackupNotice(
                        text = getString(Res.string.settings_backup_exported, destination.name),
                        error = false,
                    )
                } else {
                    BackupNotice(
                        text = getString(
                            Res.string.settings_backup_export_failed,
                            result.exceptionOrNull()?.message ?: "",
                        ),
                        error = true,
                    )
                }
            } finally {
                busy = false
            }
        }
    }

    fun chooseImportFile() {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val file = MorpheFilePicker.pickFile(
                    title = getString(Res.string.settings_backup_import_picker_title),
                    extensions = listOf("json"),
                ) ?: return@launch
                val result = settings.readSettingsBackup(file)
                val backup = result.getOrNull()
                if (backup != null) {
                    pendingImport = PendingImport(file.name, backup)
                } else {
                    importNotice = BackupNotice(
                        backupReadFailureText(result.exceptionOrNull() ?: IllegalStateException()),
                        error = true,
                    )
                }
            } finally {
                busy = false
            }
        }
    }

    fun applyImport(pending: PendingImport) {
        pendingImport = null
        if (busy) return
        scope.launch {
            busy = true
            try {
                val result = settings.importSettings(pending.backup)
                importNotice = if (result.isSuccess) {
                    BackupNotice(
                        text = getString(Res.string.settings_backup_imported, pending.fileName),
                        error = false,
                    )
                } else {
                    BackupNotice(
                        text = getString(
                            Res.string.settings_backup_import_failed,
                            result.exceptionOrNull()?.message ?: "",
                        ),
                        error = true,
                    )
                }
            } finally {
                busy = false
            }
        }
    }

    SettingsGroup {
        actionItem(
            key = "export_settings",
            title = stringResource(Res.string.settings_backup_export_title),
            description = stringResource(Res.string.settings_backup_export_desc),
            keywords = listOf("export", "backup", "save", "settings", "sources", "json"),
            enabled = !busy,
            onClick = { showExportOptions = true },
            detail = {
                exportNotice?.let { BackupNoticeText(it) }
            },
        )
        actionItem(
            key = "import_settings",
            title = stringResource(Res.string.settings_backup_import_title),
            description = stringResource(Res.string.settings_backup_import_desc),
            keywords = listOf("import", "restore", "backup", "settings", "sources", "json"),
            enabled = !busy,
            onClick = { chooseImportFile() },
            detail = {
                importNotice?.let { BackupNoticeText(it) }
            },
        )
    }

    if (showExportOptions) {
        MorpheDialog(
            onDismiss = { showExportOptions = false },
            icon = MorpheIcons.CloudUpload,
            title = stringResource(Res.string.settings_backup_export_dialog_title),
            actions = {
                MorpheDialogActions(
                    confirmLabel = stringResource(Res.string.settings_backup_export_choose),
                    onDismiss = { showExportOptions = false },
                    onConfirm = {
                        showExportOptions = false
                        exportToFile()
                    },
                )
            },
        ) {
            MorpheDialogText(stringResource(Res.string.settings_backup_export_dialog_message))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_backup_include_tokens_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.settings_backup_include_tokens_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MorpheSwitch(
                    checked = includeAccessTokens,
                    onCheckedChange = { includeAccessTokens = it },
                )
            }
        }
    }

    pendingImport?.let { pending ->
        MorpheDialog(
            onDismiss = { pendingImport = null },
            icon = MorpheIcons.CloudUpload,
            title = stringResource(Res.string.settings_backup_import_dialog_title),
            subtitle = pending.fileName,
            actions = {
                MorpheDialogActions(
                    confirmLabel = stringResource(Res.string.settings_backup_import_confirm),
                    onDismiss = { pendingImport = null },
                    onConfirm = { applyImport(pending) },
                )
            },
        ) {
            MorpheDialogText(stringResource(Res.string.settings_backup_import_dialog_message))
        }
    }
}

@Composable
private fun BackupNoticeText(notice: BackupNotice) {
    Text(
        text = notice.text,
        style = MaterialTheme.typography.bodySmall,
        color = if (notice.error) MorpheTheme.colors.danger else MorpheTheme.colors.primary,
    )
}

private suspend fun backupReadFailureText(error: Throwable): String = when (error) {
    is SettingsBackupException -> when (error.problem) {
        SettingsBackupProblem.NOT_A_BACKUP -> getString(Res.string.settings_backup_error_invalid)
        SettingsBackupProblem.NEWER_VERSION -> getString(Res.string.settings_backup_error_newer)
    }
    else -> getString(Res.string.settings_backup_error_read, error.message ?: "")
}
