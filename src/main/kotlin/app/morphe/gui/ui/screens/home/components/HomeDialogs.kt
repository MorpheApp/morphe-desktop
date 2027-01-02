/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.VersionStatus
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.resolveVersionWarningContent
import app.morphe.gui.util.toColor
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Warning dialog displayed when the selected APK version differs from the suggested version. */
@Composable
internal fun VersionWarningDialog(
    versionStatus: VersionStatus,
    currentVersion: String,
    requiredBuildCodes: Set<Int> = emptySet(),
    currentBuildCode: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    (val title, val message, val colorType) = resolveVersionWarningContent(
        versionStatus = versionStatus,
        currentVersion = currentVersion,
        requiredBuildCodes = requiredBuildCodes,
        currentBuildCode = currentBuildCode,
    )
    val warnColor = colorType.toColor()

    MorpheDialog(
        onDismiss = onDismiss,
        title = title,
        icon = MorpheIcons.Warning,
        accent = warnColor,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.home_dialog_continue_anyway),
                onDismiss = onDismiss,
                onConfirm = onConfirm,
                customConfirmColor = warnColor,
            )
        },
    ) {
        MorpheDialogText(message)
    }
}

/** Confirmation dialog for removing a record from patched app history. */
@Composable
internal fun ForgetConfirmDialog(
    record: PatchedAppRecord,
    hasKeptOriginal: Boolean,
    deleteOriginal: Boolean,
    onDeleteOriginalChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.home_dialog_forget_title, record.installedAppName),
        icon = MorpheIcons.Delete,
        accent = MorpheTheme.colors.danger,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.home_dialog_forget_button),
                confirmVariant = MorpheButtonVariant.DANGER,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(
            stringResource(Res.string.home_dialog_forget_message, record.installedAppName)
        )
        if (hasKeptOriginal) {
            DialogCheckboxRow(
                checked = deleteOriginal,
                onCheckedChange = onDeleteOriginalChange,
                label = stringResource(Res.string.home_dialog_also_delete_original),
            )
        }
    }
}

/** Confirmation dialog for uninstalling a patched app from a connected device. */
@Composable
internal fun UninstallConfirmDialog(
    record: PatchedAppRecord,
    alsoForget: Boolean,
    onAlsoForgetChange: (Boolean) -> Unit,
    hasKeptOriginal: Boolean,
    deleteOriginal: Boolean,
    onDeleteOriginalChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val dangerColor = MorpheTheme.colors.danger
    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.home_dialog_uninstall_title, record.installedAppName),
        icon = MorpheIcons.Delete,
        accent = dangerColor,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.home_dialog_uninstall_button),
                confirmVariant = MorpheButtonVariant.DANGER,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(
            stringResource(Res.string.home_dialog_uninstall_message, record.installedAppName)
        )
        DialogCheckboxRow(
            checked = alsoForget,
            onCheckedChange = onAlsoForgetChange,
            label = stringResource(Res.string.home_dialog_uninstall_also_forget),
        )
        if (hasKeptOriginal) {
            DialogCheckboxRow(
                checked = deleteOriginal,
                onCheckedChange = onDeleteOriginalChange,
                label = stringResource(Res.string.home_dialog_also_delete_original),
            )
        }
    }
}

/** Confirmation dialog for hiding an app globally from the home catalog. */
@Composable
internal fun HideAppConfirmDialog(
    entry: HomeAppEntry,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.home_dialog_hide_title, entry.displayName),
        icon = MorpheIcons.VisibilityOff,
        accent = MorpheTheme.colors.primary,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.hide),
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(
            stringResource(Res.string.home_dialog_hide_message, entry.displayName)
        )
    }
}

/** Confirmation dialog for restoring all globally hidden apps to the home catalog. */
@Composable
internal fun UnhideAllConfirmDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.home_dialog_unhide_all_title),
        icon = MorpheIcons.Visibility,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.home_action_unhide_all),
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    ) {
        MorpheDialogText(
            pluralStringResource(Res.plurals.home_dialog_unhide_all_message, count, count)
        )
    }
}

/** A checkbox with its label under a destructive dialog's message, toggled by clicking anywhere on the row. */
@Composable
private fun DialogCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.small)
            .handCursor()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = MorpheTheme.colors.danger),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MorpheTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

