/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.components.LabeledField
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.SlimPasswordField
import app.morphe.gui.ui.components.SlimTextField
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Credentials for a keystore that's about to be generated. */
internal data class NewKeystoreCredentials(
    val password: String?,
    val alias: String,
    val entryPassword: String,
)

/** Asks for the password and alias of a new keystore before it's generated. */
@Composable
internal fun GenerateKeystoreDialog(
    initial: NewKeystoreCredentials,
    asksForLocation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (NewKeystoreCredentials) -> Unit,
) {
    var password by remember { mutableStateOf(initial.password.orEmpty()) }
    var alias by remember { mutableStateOf(initial.alias) }
    var entryPassword by remember { mutableStateOf(initial.entryPassword) }
    val aliasMissing = alias.isBlank()
    val entryPasswordMissing = entryPassword.isEmpty()

    MorpheDialog(
        onDismiss = onDismiss,
        icon = MorpheIcons.Key,
        title = stringResource(Res.string.settings_signing_generate_dialog_title),
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(
                    if (asksForLocation) Res.string.settings_signing_generate_dialog_choose else Res.string.settings_signing_generate_button,
                ),
                onDismiss = onDismiss,
                onConfirm = { onConfirm(NewKeystoreCredentials(password.ifEmpty { null }, alias.trim(), entryPassword)) },
                confirmEnabled = !aliasMissing && !entryPasswordMissing,
            )
        },
    ) {
        MorpheDialogText(stringResource(Res.string.settings_signing_generate_dialog_message))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledField(label = stringResource(Res.string.settings_signing_keystore_password_label)) {
                SlimPasswordField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = stringResource(Res.string.settings_signing_generate_dialog_optional),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(Res.string.settings_signing_key_alias_label)) {
                SlimTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    placeholder = "",
                    isError = aliasMissing,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(Res.string.settings_signing_key_password_label)) {
                SlimPasswordField(
                    value = entryPassword,
                    onValueChange = { entryPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (aliasMissing || entryPasswordMissing) {
                Text(
                    text = stringResource(Res.string.settings_signing_generate_dialog_required),
                    style = MorpheTheme.typography.labelSmall,
                    color = MorpheTheme.colors.danger,
                )
            }
        }
    }
}
