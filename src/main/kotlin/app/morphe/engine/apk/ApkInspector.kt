/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.engine.util.Logger
import app.morphe.patcher.apk.Abi
import app.morphe.patcher.apk.ApkManifest
import java.io.File

object AndroidArchitectures {
    const val UNIVERSAL = "universal"
    const val ARM64_V8A = "arm64-v8a"
    const val ARMEABI_V7A = "armeabi-v7a"
    const val X86_64 = "x86_64"
    const val X86 = "x86"

    val ALL = setOf(ARM64_V8A, ARMEABI_V7A, X86, X86_64)
}

/** Reads manifest metadata and architectures from APKs and bundles in-memory. */
object ApkInspector {
    /** Extracts manifest attributes and CPU architectures, or null if invalid. */
    fun inspect(file: File): ApkInspectionResult? {
        if (!file.exists() || !file.isFile) return null

        return try {
            val isBundle = BundleFormats.isBundle(file)
            val manifest = ApkManifest.of(file, resolveLabel = true)
            ApkInspectionResult(
                file = file,
                packageName = manifest.packageName,
                versionName = manifest.versionName,
                // The patches name builds by the version code alone, without its major version
                versionCode = manifest.versionCode.toInt(),
                minSdkVersion = manifest.minSdkVersion,
                applicationLabel = manifest.label,
                architectures = Abi.of(file).toSet().ifEmpty { setOf(AndroidArchitectures.UNIVERSAL) },
                isBundle = isBundle,
            )
        } catch (e: Exception) {
            Logger.warn("Failed to inspect ${file.name}: ${e.message ?: e::class.simpleName}")
            null
        }
    }

    fun extractArchitectures(file: File): Set<String> {
        return inspect(file)?.architectures ?: emptySet()
    }
}
