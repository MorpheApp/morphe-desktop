/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.MorpheData
import app.morphe.engine.model.Release
import app.morphe.engine.model.ReleaseAsset
import app.morphe.engine.util.Logger
import app.morphe.engine.util.isDevTag
import app.morphe.engine.util.normalizeVersion
import app.morphe.patcher.patch.PatchBundleManifest
import app.morphe.patcher.patch.compareVersions
import java.io.File
import java.time.Instant

/**
 * On-disk cache and discovery layer for patch bundles.
 * Layout: `<MorpheData.patchesDir>/<owner>-<repo>/<tag>__<asset>.mpp`
 */
object PatchCache {

    /** Auxiliary build artifacts excluded when selecting patch bundles. */
    val DEFAULT_EXCLUDED_MPP_GLOBS = listOf("*-sources.mpp", "*-javadoc.mpp")

    private val versionRegex = Regex("""v?(\d+\.\d+\.\d+(?:[-._][A-Za-z0-9.]+)?)""")

    /** Converts [repoPath] into a cross-platform safe directory name (preserving `owner-repo` for repos). */
    fun dirName(repoPath: String): String =
        repoPath.replace("/", "-").replace(Regex("""[<>:"\\|?*]"""), "_")

    /** Per-source cache directory. */
    fun sourceDir(repoPath: String): File =
        File(MorpheData.patchesDir, dirName(repoPath)).also { it.mkdirs() }

    /** Constructs cache filename prefixed with release tag to prevent cross-version collisions. */
    fun cachedFileName(release: Release, asset: ReleaseAsset): String =
        if (asset.name.startsWith("${release.tagName}__")) asset.name
        else "${release.tagName}__${asset.name}"

    /** Target cache file for a release asset. */
    fun cachedFile(repoPath: String, release: Release, asset: ReleaseAsset): File =
        File(sourceDir(repoPath), cachedFileName(release, asset))

    /** Checks whether [file] exists, is non-empty, and matches [expectedSize] (if known). */
    fun isValidCachedFile(file: File, expectedSize: Long = 0L): Boolean =
        file.exists() && file.length() > 0L && (expectedSize <= 0L || file.length() == expectedSize)

    /** Returns cached `.mpp` for [release] if valid, or null on cache miss. */
    fun getCachedFile(repoPath: String, release: Release): File? {
        val asset = release.findPatchAsset() ?: release.assets.firstOrNull() ?: return null
        val dir = sourceDir(repoPath)
        val primary = File(dir, cachedFileName(release, asset))
        if (isValidCachedFile(primary, asset.size)) return primary

        val direct = File(dir, asset.name)
        if (direct != primary && isValidCachedFile(direct, asset.size)) return direct
        return null
    }

    /** Lists non-empty cached `.mpp` and `.jar` files for [repoPath]. */
    fun listCachedFiles(
        repoPath: String,
        prNumber: String? = null,
        includePrs: Boolean = false,
    ): List<File> {
        val dir = sourceDir(repoPath)
        val prPrefix = prNumber?.let { "pr-$it-" }
        return dir.listFiles { file ->
            if (!file.isFile || file.length() <= 0L) return@listFiles false
            val ext = file.extension.lowercase()
            if (ext != "mpp" && ext != "jar") return@listFiles false
            when {
                prPrefix != null -> file.name.startsWith(prPrefix)
                !includePrs -> !file.name.startsWith("pr-")
                else -> true
            }
        }?.toList() ?: emptyList()
    }

    /** Finds the latest cached patch file for [repoPath], or null if none. */
    fun findLatestCachedFile(repoPath: String, prNumber: String? = null): File? =
        listCachedFiles(repoPath, prNumber).maxByOrNull { it.lastModified() }

    /** Finds a cached patch file for [version] by tag prefix, filename, or manifest version. */
    fun findCachedByVersion(repoPath: String, version: String): File? {
        val cleanTarget = version.normalizeVersion()
        if (cleanTarget.isBlank()) return null
        val files = listCachedFiles(repoPath, includePrs = version.startsWith("pr-"))

        // 1. Exact tag prefix match (<tag>__<asset>.mpp)
        files.filter { file ->
            file.name.contains("__") &&
                file.name.substringBefore("__").normalizeVersion().equals(cleanTarget, ignoreCase = true)
        }.maxByOrNull { it.lastModified() }?.let { return it }

        // 2. Filename contains version or MANIFEST.MF Version matches
        return files.filter { file ->
            file.name.contains(version, ignoreCase = true) ||
                file.name.contains(cleanTarget, ignoreCase = true) ||
                PatchBundleManifest.of(file)?.version?.normalizeVersion()?.equals(cleanTarget, ignoreCase = true) == true
        }.maxByOrNull { it.lastModified() }
    }

    /** Extracts version label from a cached or local `.mpp` [file]. */
    fun extractVersionLabel(file: File, isPrSource: Boolean = false): String {
        if (isPrSource) {
            PatchBundleManifest.of(file)?.version?.let { return it }
        }
        val prefix = file.nameWithoutExtension.substringBefore("__")
        if (file.name.contains("__") && prefix.isNotBlank()) {
            return prefix
        }
        val match = versionRegex.find(prefix)
        if (match != null) return match.value
        return PatchBundleManifest.of(file)?.version ?: file.nameWithoutExtension
    }

    /** Builds offline [Release] list from cached bundles, sorted by version descending. */
    fun listOfflineReleases(repoPath: String, prNumber: String? = null): List<Release> {
        return listCachedFiles(repoPath, prNumber)
            .mapNotNull { buildOfflineRelease(it) }
            .sortedWith { a, b -> compareVersions(b.tagName, a.tagName) }
    }

    /** Builds a synthetic [Release] from a cached `.mpp` file for offline use. */
    fun buildOfflineRelease(file: File): Release? {
        val rawVersion = if (file.name.contains("__")) {
            file.name.substringBefore("__").takeIf { it.isNotBlank() }
        } else {
            versionRegex.find(file.nameWithoutExtension)?.groupValues?.get(1)
                ?: PatchBundleManifest.of(file)?.version
        } ?: return null

        val tagName = if (rawVersion.firstOrNull()?.isDigit() == true) "v$rawVersion" else rawVersion

        return Release(
            id = file.name.hashCode().toLong(),
            tagName = tagName,
            name = tagName,
            isPrerelease = tagName.isDevTag() || tagName.startsWith("pr-", ignoreCase = true),
            publishedAt = Instant.ofEpochMilli(file.lastModified()).toString(),
            assets = listOf(
                ReleaseAsset(
                    id = file.name.hashCode().toLong(),
                    name = file.name,
                    downloadUrl = "",
                    size = file.length(),
                    contentType = "application/octet-stream",
                )
            ),
        )
    }

    /** Deletes all cached patch files for [repoPath]. */
    fun clearSource(repoPath: String): Boolean {
        return try {
            val patchesDir = sourceDir(repoPath)
            var failedCount = 0
            patchesDir.listFiles()?.forEach { file ->
                try {
                    if (!file.deleteRecursively()) {
                        failedCount++
                        Logger.warn("Failed to delete ${file.name}")
                    }
                } catch (e: Exception) {
                    failedCount++
                    Logger.warn("Failed to delete ${file.name}: ${e.message ?: e::class.simpleName}")
                }
            }
            if (failedCount > 0) {
                Logger.warn("Patches cache clear incomplete for $repoPath: $failedCount file(s) locked")
                false
            } else {
                Logger.info("Patches cache cleared for $repoPath")
                true
            }
        } catch (e: Exception) {
            Logger.warn("Failed to clear patches cache for $repoPath: ${e.message ?: e::class.simpleName}")
            false
        }
    }

    /** Finds newest `.mpp` in [dir], ignoring non-patch files and exclusions. */
    fun newestMppIn(dir: File, extraExcludedPatterns: List<String> = emptyList()): File? {
        val matchers = (DEFAULT_EXCLUDED_MPP_GLOBS + extraExcludedPatterns)
            .mapNotNull { p -> p.trim().takeIf { it.isNotEmpty() }?.let(::toExclusionMatcher) }
        return dir.listFiles { f ->
            f.isFile &&
                f.extension.equals("mpp", ignoreCase = true) &&
                matchers.none { it(f.name) }
        }?.maxByOrNull { it.lastModified() }
    }

    private fun toExclusionMatcher(pattern: String): (String) -> Boolean {
        if ('*' in pattern || '?' in pattern) {
            val regex = globToRegex(pattern)
            return { name -> regex.matches(name) }
        }
        return { name -> name.contains(pattern, ignoreCase = true) }
    }

    private fun globToRegex(glob: String): Regex {
        val pattern = buildString {
            for (c in glob) when (c) {
                '*' -> append(".*")
                '?' -> append('.')
                '.', '(', ')', '[', ']', '{', '}', '+', '^', '$', '|', '\\' -> {
                    append('\\')
                    append(c)
                }
                else -> append(c)
            }
        }
        return Regex(pattern, RegexOption.IGNORE_CASE)
    }
}
