/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.desktop.command.utility

import app.morphe.engine.CacheManager
import app.morphe.engine.util.Logger
import app.morphe.engine.util.formatFileSize
import java.util.concurrent.Callable
import picocli.CommandLine.Command
import picocli.CommandLine.Option

@Command(
    name = "clear-cache",
    description = ["Delete cached patch files, logs, and temporary files."],
)
internal object ClearCacheCommand : Callable<Int> {
    private const val EXIT_CODE_SUCCESS = 0
    private const val EXIT_CODE_ERROR = 1

    @Option(
        names = ["--info"],
        description = ["Show current cache usage breakdown without clearing."],
    )
    private var info: Boolean = false

    @Option(
        names = ["--patches"],
        description = ["Target only cached patch bundles."],
    )
    private var patchesOnly: Boolean = false

    @Option(
        names = ["--logs"],
        description = ["Target only log files."],
    )
    private var logsOnly: Boolean = false

    @Option(
        names = ["--temp"],
        description = ["Target only temporary scratch files."],
    )
    private var tempOnly: Boolean = false

    @Option(
        names = ["--avatars"],
        description = ["Target only cached remote avatars."],
    )
    private var avatarsOnly: Boolean = false

    @Option(
        names = ["--app-icons"],
        description = ["Target only cached app icons."],
    )
    private var appIconsOnly: Boolean = false

    @Option(
        names = ["--translations"],
        description = ["Target only cached content translations."],
    )
    private var translationsOnly: Boolean = false

    @Option(
        names = ["--downloaded-apks"],
        description = ["Target only original APKs fetched by download helpers."],
    )
    private var downloadedApksOnly: Boolean = false

    override fun call(): Int {
        val categories = buildList {
            if (patchesOnly) add(CacheManager.Category.PATCHES)
            if (logsOnly) add(CacheManager.Category.LOGS)
            if (tempOnly) add(CacheManager.Category.TEMP)
            if (avatarsOnly) add(CacheManager.Category.AVATARS)
            if (appIconsOnly) add(CacheManager.Category.APP_ICONS)
            if (translationsOnly) add(CacheManager.Category.TRANSLATIONS)
            if (downloadedApksOnly) add(CacheManager.Category.DOWNLOADED_APKS)
        }.ifEmpty { CacheManager.Category.entries }

        if (info) {
            var totalBytes = 0L
            var totalFiles = 0
            val labelWidth = maxOf("Total".length, categories.maxOf { it.label.length })

            Logger.info(
                buildString {
                    appendLine("Cache status:")
                    categories.forEach { category ->
                        (val bytes, val fileCount) = CacheManager.getDirectoryStats(category.dir)
                        totalBytes += bytes
                        totalFiles += fileCount
                        appendLine(
                            "  ${category.label.padEnd(labelWidth)} ${formatFileSize(bytes).padStart(9)}" +
                                "  ($fileCount file${if (fileCount == 1) "" else "s"})"
                        )
                    }
                    append("  ${"Total".padEnd(labelWidth)} ${formatFileSize(totalBytes).padStart(9)}  ($totalFiles file${if (totalFiles == 1) "" else "s"})")
                }
            )
            return EXIT_CODE_SUCCESS
        }

        val result = CacheManager.ClearResult(categories.map { it.clear() })

        Logger.info("Cache cleared.")

        // Deletion failures always shown, even without --info.
        return if (result.success) {
            EXIT_CODE_SUCCESS
        } else {
            Logger.warn("${result.failedFiles} file(s) could not be deleted (may be locked)")
            EXIT_CODE_ERROR
        }
    }
}
