/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.patcher.apk.SplitArchive
import java.io.File

/** Supported split-APK bundle formats (.apkm, .xapk, .apks). */
object BundleFormats {
    val EXTENSIONS = SplitArchive.EXTENSIONS

    val SUPPORTED_EXTENSIONS = listOf("apk") + EXTENSIONS.toList()

    fun isBundle(file: File): Boolean = file.extension.lowercase() in EXTENSIONS

    fun isApkOrBundle(file: File): Boolean {
        if (!file.isFile) return false
        val ext = file.extension.lowercase()
        return ext == "apk" || ext in EXTENSIONS
    }
}
