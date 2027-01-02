/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.repository.readManagerSources
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheDialogActions
import app.morphe.gui.ui.components.MorpheDialogText
import app.morphe.gui.ui.components.Note
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ImportSourcesDialog(
    onDismiss: () -> Unit,
    onImport: (List<PatchSource>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    (val primary, val danger) = MorpheTheme.colors
    val title = stringResource(Res.string.sources_import)
    var error by remember { mutableStateOf<StringResource?>(null) }

    fun chooseFile() {
        scope.launch {
            val file = MorpheFilePicker.pickFile(title = title, extensions = listOf("json")) ?: return@launch
            val sources = try {
                withContext(Dispatchers.IO) { readManagerSources(file.readText()) }
            } catch (e: IOException) {
                Logger.error("Failed to read the exported sources", e)
                null
            }
            when {
                sources == null -> error = Res.string.sources_import_error_invalid
                sources.isEmpty() -> error = Res.string.sources_import_error_empty
                else -> onImport(sources)
            }
        }
    }

    MorpheDialog(
        onDismiss = onDismiss,
        title = title,
        icon = MorpheIcons.PhoneAndroid,
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.sources_import_choose_file),
                onDismiss = onDismiss,
                onConfirm = ::chooseFile,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Res.string.sources_import_step_export,
                Res.string.sources_import_step_save,
                Res.string.sources_import_step_choose,
            ).forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${index + 1}", style = MorpheTheme.typography.bodySmall, color = primary)
                    MorpheDialogText(stringResource(step))
                }
            }
        }
        Note(icon = MorpheIcons.Info, tint = primary, text = stringResource(Res.string.sources_import_local_note))
        error?.let { Note(icon = MorpheIcons.Warning, tint = danger, text = stringResource(it), textColor = danger) }
    }
}
