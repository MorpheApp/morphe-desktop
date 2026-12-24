/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import java.awt.Component
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Native-style file and folder dialogs using the JDK Swing chooser. */
object MorpheFilePicker {
    private fun activeWindow(): Window? =
        KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            ?: Window.getWindows().firstOrNull { it.isFocused }
            ?: Window.getWindows().firstOrNull { it.isVisible }

    private fun newChooser(title: String?, startDir: File?): JFileChooser =
        JFileChooser().apply {
            dialogTitle = title
            currentDirectory = startDir?.takeIf { it.isDirectory }
                ?: File(System.getProperty("user.dir").orEmpty())
        }

    private fun JFileChooser.applyExtensions(extensions: List<String>) {
        val cleaned = extensions
            .map { it.trim().removePrefix("*.").removePrefix(".") }
            .filter { it.isNotEmpty() }
            .distinct()
            .map { it.lowercase() }
        if (cleaned.isEmpty()) {
            isAcceptAllFileFilterUsed = true
        } else {
            isAcceptAllFileFilterUsed = false
            val filter = FileNameExtensionFilter(
                "Supported files (*." + cleaned.joinToString(", *.") + ")",
                *cleaned.toTypedArray(),
            )
            addChoosableFileFilter(filter)
            fileFilter = filter
        }
    }

    /** Directory picker. Returns the selected directory, or null if cancelled. */
    suspend fun pickDirectory(title: String? = null, startDir: File? = null): File? {
        val chooser = newChooser(title, startDir).apply {
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            isAcceptAllFileFilterUsed = false
            isMultiSelectionEnabled = false
        }
        val result = withContext(Dispatchers.Main) {
            val parent = activeWindow() as? Component
            chooser.showOpenDialog(parent)
        }
        return if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    }

    /** File picker. Returns the selected file, or null if cancelled. */
    suspend fun pickFile(
        title: String? = null,
        startDir: File? = null,
        extensions: List<String> = emptyList(),
    ): File? {
        val chooser = newChooser(title, startDir).apply {
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = false
            applyExtensions(extensions)
        }
        val result = withContext(Dispatchers.Main) {
            val parent = activeWindow() as? Component
            chooser.showOpenDialog(parent)
        }
        return if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    }

    /** Multiple-file picker. Returns the selected files, or null if cancelled. */
    suspend fun pickFiles(
        title: String? = null,
        startDir: File? = null,
        extensions: List<String> = emptyList(),
    ): List<File>? {
        val chooser = newChooser(title, startDir).apply {
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = true
            applyExtensions(extensions)
        }
        val result = withContext(Dispatchers.Main) {
            val parent = activeWindow() as? Component
            chooser.showOpenDialog(parent)
        }
        if (result != JFileChooser.APPROVE_OPTION) return null
        val selected = chooser.selectedFiles.toList()
        return selected.ifEmpty { null }
    }

    /** Save-file dialog. Returns the destination file, or null if cancelled. */
    suspend fun saveFile(
        title: String? = null,
        baseName: String,
        extension: String,
    ): File? {
        val cleanExtension = extension.trim().removePrefix("*.").removePrefix(".")
        val suggestedName = if (cleanExtension.isNotEmpty() && !baseName.endsWith(".$cleanExtension", ignoreCase = true)) {
            "$baseName.$cleanExtension"
        } else {
            baseName
        }
        val chooser = newChooser(title, null).apply {
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = false
            isAcceptAllFileFilterUsed = true
            selectedFile = File(suggestedName)
            if (cleanExtension.isNotEmpty()) {
                val filter = FileNameExtensionFilter("(*.$cleanExtension)", cleanExtension.lowercase())
                addChoosableFileFilter(filter)
                fileFilter = filter
            }
        }
        val result = withContext(Dispatchers.Main) {
            val parent = activeWindow() as? Component
            chooser.showSaveDialog(parent)
        }
        if (result != JFileChooser.APPROVE_OPTION) return null
        val target = chooser.selectedFile ?: return null
        if (cleanExtension.isNotEmpty() && !target.name.endsWith(".$cleanExtension", ignoreCase = true)) {
            return File(target.parentFile, target.name + "." + cleanExtension)
        }
        return target
    }
}
