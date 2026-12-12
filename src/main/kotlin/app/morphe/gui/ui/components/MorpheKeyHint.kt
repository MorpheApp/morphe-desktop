/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.morphe.engine.PlatformDetector
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder

/** "⌘K" on macOS, "Ctrl+K" elsewhere. */
fun shortcutLabel(key: String): String = if (PlatformDetector.isMac) "⌘$key" else "Ctrl+$key"

/** Whether the platform's shortcut modifier (⌘ on macOS, Ctrl elsewhere) is held. */
val KeyEvent.isShortcutPressed: Boolean
    get() = if (PlatformDetector.isMac) isMetaPressed else isCtrlPressed

/** A keyboard key or shortcut, drawn as a small keycap. */
@Composable
fun MorpheKeyHint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MorpheTheme.typography.codeSmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
        maxLines = 1,
        modifier = modifier
            .outlineBorder(MaterialTheme.colorScheme.outlineVariant, MorpheTheme.shapes.extraSmall)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}
