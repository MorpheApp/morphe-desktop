/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How a run keeps the APK it patched in the [OriginalApkStore]. */
enum class SaveOriginalApk {
    COPY,
    MOVE,
}

/**
 * Stores one original APK/bundle per patched app (`<package>-<version>.<ext>`) so it can still be
 * repatched after the source file is removed.
 */
class OriginalApkStore(
    private val dir: File = MorpheData.originalApksDir,
    private val patchedApps: PatchedAppStore = PatchedAppStore.shared,
    private val downloadsDir: File = MorpheData.downloadedApksDir,
) {
    /** Whether [file] is one of the kept originals. */
    fun contains(file: File): Boolean = file.isDirectlyIn(dir)

    /** Returns the kept original APK/bundle for [packageName], or null if none is stored. */
    fun findFor(packageName: String): File? {
        if (packageName.isBlank() || !dir.isDirectory) return null
        val prefix = prefixFor(packageName)
        return dir.listFiles { file ->
            file.isFile &&
                file.name.startsWith(prefix) &&
                !file.name.endsWith(STAGING_SUFFIX)
        }?.maxByOrNull { it.lastModified() }
    }

    /**
     * Copies [apk] into the store for [packageName] and [version], returning the stored file or null
     * if [apk] is already in the store. Replaces any previous entry for that package only after the
     * copy succeeds.
     */
    fun save(apk: File, packageName: String, version: String): File? {
        if (contains(apk)) return null
        dir.mkdirs()
        val prefix = prefixFor(packageName)
        val target = File(dir, fileNameFor(packageName, version, apk.extension))

        // Written under another name first, so an interrupted copy is never taken for a kept original
        val staging = File(dir, target.name + STAGING_SUFFIX)
        try {
            apk.copyTo(staging, overwrite = true)
            Files.move(staging.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            staging.delete()
            throw e
        }

        // Also drops what an interrupted earlier save of the app left behind
        dir.listFiles { file -> file.name.startsWith(prefix) && file != target }?.forEach { it.delete() }
        return target
    }

    /**
     * Output base directory for an [inputApk] in this store or in the downloaded APKs, reusing the
     * output folder of the app's previous run (or `user.home`). Patched APKs are never written next
     * to those files, because clearing the downloaded APKs would delete them too. Returns null for
     * any other [inputApk].
     */
    suspend fun outputBaseFor(inputApk: File): File? = withContext(Dispatchers.IO) {
        val isDownloaded = inputApk.isDirectlyIn(downloadsDir)
        if (!isDownloaded && !contains(inputApk)) return@withContext null
        val input = inputApk.canonicalFile
        val records = patchedApps.getAll()
        val previousRun = records.firstOrNull { File(it.inputApkPath).canonicalFile == input }
            // A new download has no run of its own yet, but an earlier version of the app may have one
            ?: records.firstOrNull { isDownloaded && input.name.startsWith(prefixFor(it.packageName)) }
        // Patched APKs are saved as <base>/<app name>/<file>, or <base>/<file> without a folder per app
        previousRun
            ?.let { run ->
                val folder = File(run.outputApkPath).parentFile
                if (run.outputInAppFolder) folder?.parentFile else folder
            }
            ?.takeUnless { it.canonicalFile == downloadsDir.canonicalFile }
            ?: File(System.getProperty("user.home"))
    }

    /** Deletes [file] if it is a kept original, leaving any file outside the store alone. */
    fun delete(file: File): Boolean = contains(file) && file.delete()

    private fun File.isDirectlyIn(folder: File): Boolean =
        absoluteFile.parentFile?.canonicalFile == folder.canonicalFile

    companion object {
        private const val STAGING_SUFFIX = ".part"
        private val UNSAFE_PACKAGE_CHARS = Regex("[^A-Za-z0-9._]")
        private val UNSAFE_VERSION_CHARS = Regex("[^A-Za-z0-9._-]")

        // UNSAFE_PACKAGE_CHARS strips '-', so this prefix matches a single app.
        private fun prefixFor(packageName: String): String =
            "${packageName.replace(UNSAFE_PACKAGE_CHARS, "_")}-"

        /** File name of an original APK, `<package>-<version>.<ext>` without characters unsafe in a path. */
        fun fileNameFor(packageName: String, version: String, extension: String): String {
            val safeVersion = version.ifBlank { "unknown" }.replace(UNSAFE_VERSION_CHARS, "_")
            return "${prefixFor(packageName)}$safeVersion.${extension.lowercase().ifEmpty { "apk" }}"
        }

        /** Shared instance using the default storage location. */
        val shared: OriginalApkStore by lazy { OriginalApkStore() }
    }
}
