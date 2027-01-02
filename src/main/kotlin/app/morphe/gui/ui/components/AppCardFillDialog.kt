/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppCardFillDialog(
    appName: String?,
    appIconColorHex: String?,
    initialFill: MorpheFill?,
    onDismiss: () -> Unit,
    onSave: (MorpheFill?) -> Unit,
    packageName: String? = null,
) {
    var working by remember { mutableStateOf(initialFill) }
    var mode by remember { mutableStateOf(initialFill.toCardFillMode()) }
    val palette = cardPalette(working, appIconColorHex, defaultCardPalette())

    MorpheDialog(
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        title = stringResource(Res.string.card_fill_title),
        subtitle = appName,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PreviewHomeAppCard(
                    fill = working,
                    packageName = packageName,
                    appName = appName,
                    appIconColorHex = appIconColorHex,
                )

                CardFillModeRow(
                    selected = mode,
                    onSelect = { option ->
                        mode = option
                        working = option.toInitialFill(palette)
                    },
                )

                Text(
                    text = stringResource(mode.blurbRes),
                    style = MorpheTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                CardFillModeEditor(
                    mode = mode,
                    fill = working,
                    onFillChange = { working = it },
                )
            }
        },
        actions = {
            MorpheDialogActions(
                confirmLabel = stringResource(Res.string.save),
                onDismiss = onDismiss,
                onConfirm = { onSave(working) },
            )
        },
    )
}
