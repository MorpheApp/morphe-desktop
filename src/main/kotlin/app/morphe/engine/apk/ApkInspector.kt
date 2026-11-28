/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.apk

import app.morphe.engine.util.Logger
import app.morphe.patcher.apk.ApkManifest
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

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
    private val splitPatterns = listOf("split_config", "config.", "split_")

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
                architectures = if (isBundle) bundleArchitectures(file) else apkArchitectures(file),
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

    private fun apkArchitectures(file: File): Set<String> =
        ZipFile(file).use { zip ->
            zip.entries().asSequence().mapNotNull { libraryArchitecture(it.name) }.toSet()
        }.ifEmpty { setOf(AndroidArchitectures.UNIVERSAL) }

    private fun bundleArchitectures(file: File): Set<String> = ZipFile(file).use { zip ->
        val architectures = mutableSetOf<String>()

        // Stream base.apk directly in memory without writing to disk
        findBaseApkEntry(zip)?.let { baseEntry ->
            zip.getInputStream(baseEntry).use { baseIn ->
                ZipInputStream(baseIn).use { innerZip ->
                    generateSequence { innerZip.nextEntry }
                        .mapNotNullTo(architectures) { libraryArchitecture(it.name) }
                }
            }
        }

        // Detect architectures from split package names in bundle (e.g. split_config.arm64_v8a.apk)
        zip.entries().asSequence()
            .map { it.name }
            .filter { it.endsWith(".apk", ignoreCase = true) }
            .forEach { name ->
                val normalized = name.replace("-", "_")
                AndroidArchitectures.ALL
                    .filter { arch -> Regex("(?<![a-z0-9])${arch.replace("-", "_")}(?![a-z0-9_])").containsMatchIn(normalized) }
                    .forEach { architectures.add(it) }
            }

        architectures.ifEmpty { setOf(AndroidArchitectures.UNIVERSAL) }
    }

    /** The architecture a native library at [path] is built for, or null for any other file. */
    private fun libraryArchitecture(path: String): String? {
        if (!path.startsWith("lib/")) return null
        return path.split("/").getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    internal fun findBaseApkEntry(zip: ZipFile): ZipEntry? {
        // 1. APKM / standard bundle convention
        zip.getEntry("base.apk")?.let { return it }

        // 2. APKS (bundletool / SAI) convention
        zip.getEntry("splits/base-master.apk")?.let { return it }
        zip.getEntry("splits/base.apk")?.let { return it }

        // 3. XAPK / custom bundle: look for non-split .apk entry
        val allApks = zip.entries().asSequence()
            .filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }
            .toList()

        val nonSplit = allApks.firstOrNull { entry ->
            val simpleName = entry.name.substringAfterLast('/').lowercase()
            splitPatterns.none { simpleName.startsWith(it) }
        }

        // 4. Fallback: largest APK by compressed size
        return nonSplit ?: allApks.maxByOrNull { it.compressedSize }
    }
}
