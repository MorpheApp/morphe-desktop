/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import app.morphe.engine.util.deleteRecursivelyInParallel
import app.morphe.engine.workspace.WorkspaceManager
import java.io.File

/** Manages cache sizing and deletion across patches, logs, avatars, app icons, translations, downloaded APKs, and workspace scratch. */
object CacheManager {

    /** Summary of files and byte size for a single directory. */
    data class DirStats(
        val bytes: Long,
        val fileCount: Int,
    )

    /** Summary of files and bytes cleared from a single directory. */
    data class DirResult(
        val label: String,
        val bytesFreed: Long,
        val filesDeleted: Int,
        val failedFiles: Int,
    )

    /** A cache folder that can be sized and cleared on its own. */
    enum class Category(val label: String) {
        PATCHES("Patches"),
        LOGS("Logs"),
        TEMP("Temp"),
        AVATARS("Avatars"),
        APP_ICONS("App icons"),
        TRANSLATIONS("Translations"),
        DOWNLOADED_APKS("Downloaded APKs");

        val dir: File
            get() = when (this) {
                PATCHES -> MorpheData.patchesDir
                LOGS -> MorpheData.logsDir
                TEMP -> WorkspaceManager.scratchDir
                AVATARS -> MorpheData.avatarsDir
                APP_ICONS -> MorpheData.appIconsDir
                TRANSLATIONS -> MorpheData.translationsDir
                DOWNLOADED_APKS -> MorpheData.downloadedApksDir
            }

        /** Deletes all files in this category's folder. */
        fun clear(): DirResult = clearDirectoryContents(label, dir)
    }

    /** Overall outcome of a [clearCaches] run. */
    data class ClearResult(
        val perDirectory: List<DirResult>,
    ) {
        val failedFiles: Int get() = perDirectory.sumOf { it.failedFiles }
        val success: Boolean get() = failedFiles == 0
    }

    /** Computes total byte size of files inside [dir]. */
    fun getDirectorySize(dir: File): Long = getDirectoryStats(dir).bytes

    /** Computes total byte size and file count of files inside [dir]. */
    fun getDirectoryStats(dir: File): DirStats = try {
        var bytes = 0L
        var count = 0
        dir.walkTopDown().filter { it.isFile }.forEach {
            bytes += it.length()
            count++
        }
        DirStats(bytes, count)
    } catch (_: Exception) {
        DirStats(0L, 0)
    }

    /** Deletes every [Category]: cached patches, logs, temporary scratch files, avatars, app icons, translations, and downloaded APKs. */
    fun clearCaches(): ClearResult = ClearResult(Category.entries.map { it.clear() })

    /** Deletes all files inside [dir], returning deletion metrics. */
    fun clearDirectoryContents(label: String, dir: File): DirResult {
        var bytesFreed = 0L
        var filesDeleted = 0
        var failedFiles = 0

        val entries = try {
            dir.listFiles() ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }

        entries.forEach { entry ->
            runCatching {
                val files = try {
                    entry.walkTopDown().filter { it.isFile }.toList()
                } catch (_: Exception) {
                    emptyList()
                }
                val size = files.sumOf { it.length() }
                val deleted = if (entry.isDirectory) {
                    entry.deleteRecursivelyInParallel()
                } else {
                    entry.delete()
                }
                if (deleted) {
                    bytesFreed += size
                    filesDeleted += if (files.isNotEmpty()) files.size else 1
                } else {
                    failedFiles++
                }
            }.onFailure {
                failedFiles++
            }
        }
        return DirResult(label, bytesFreed, filesDeleted, failedFiles)
    }
}
