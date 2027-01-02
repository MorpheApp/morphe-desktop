/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.model.CompatiblePackage
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.options.toPatchOption
import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.compareVersions
import java.io.File
import java.io.FileNotFoundException

typealias VersionMap = LinkedHashMap<String, Int>
typealias CompatibleVersionsMap = Map<String, VersionMap>

/** Catalog and query utilities for supported applications and patches. */
object SupportedAppCatalog {

    /** Converts a library [Patch] to a [PatchMetadata] model. */
    fun Patch.toMetadata(): PatchMetadata {
        val compatiblePackages: List<CompatiblePackage> = this.compatibility
            ?.mapNotNull { (val packageName, val displayName = name, val targets, val appIconColor, val formFactor) ->
                if (packageName == null) return@mapNotNull null
                val [experimental, stable] = targets.partition { it.isExperimental }
                CompatiblePackage(
                    name = packageName,
                    displayName = displayName,
                    versions = stable.mapNotNull { it.version },
                    experimentalVersions = experimental.mapNotNull { it.version },
                    appIconColor = appIconColor
                        ?.let { "#%06X".format(it and 0xFFFFFF) },
                    versionBuildCodes = targets
                        .mapNotNull { (val version, val versionCodes) ->
                            if (version == null) return@mapNotNull null
                            version to versionCodes?.values?.toSet().orEmpty()
                        }
                        .groupBy({ it.first }, { it.second })
                        .mapValues { [_, sets] ->
                            if (sets.any { it.isEmpty() }) emptySet() else sets.flatten().toSet()
                        },
                    versionAbiBuildCodes = targets
                        .mapNotNull { (val version, val versionCodes) ->
                            if (version == null) return@mapNotNull null
                            val codes = versionCodes?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                            version to codes
                        }
                        .toMap(),
                    versionMinSdks = targets
                        .mapNotNull { (val version, val minSdk) ->
                            if (version == null || minSdk == null) return@mapNotNull null
                            version to minSdk
                        }
                        .toMap(),
                    formFactor = formFactor,
                )
            }
            ?: emptyList()

        return PatchMetadata(
            name = this.name ?: "Unknown",
            description = this.description ?: "",
            compatiblePackages = compatiblePackages,
            options = this.options.values.map { it.toPatchOption() },
            isEnabled = this.default,
            category = this.category?.takeIf { it.isNotBlank() },
            availabilityResolver = this.availability,
        )
    }

    /** Extracts supported apps from library [Patch] objects. */
    fun extractSupportedApps(patches: Iterable<Patch>): List<SupportedApp> =
        extractSupportedAppsFromMetadata(patches.map { it.toMetadata() })

    fun extractSupportedAppsFromMetadata(patches: Iterable<PatchMetadata>): List<SupportedApp> {
        val packageVersionsMap = mutableMapOf<String, MutableSet<String>>()
        val packageExperimentalMap = mutableMapOf<String, MutableSet<String>>()
        val packageDisplayNames = mutableMapOf<String, String>()
        val packageIconColors = mutableMapOf<String, String>()
        val packageBuildCodes = mutableMapOf<String, MutableMap<String, MutableSet<Int>>>()
        val packageAbiBuildCodes = mutableMapOf<String, MutableMap<String, Map<SupportedAbi, Int>>>()
        val packageMinSdks = mutableMapOf<String, MutableMap<String, Int>>()
        val packageFormFactors = mutableMapOf<String, FormFactor>()

        for (patch in patches) {
            for ((
                val packageName = name,
                val displayName,
                val versions,
                val experimentalVersions,
                val appIconColor,
                val versionBuildCodes,
                val versionAbiBuildCodes,
                val versionMinSdks,
                val formFactor,
            ) in patch.compatiblePackages) {
                if (packageName.isNotBlank()) {
                    // First patch declaring ABI build codes, minSdk, or formFactor wins.
                    val abiCodes = packageAbiBuildCodes.getOrPut(packageName) { mutableMapOf() }
                    versionAbiBuildCodes.forEach { [version, codes] -> abiCodes.putIfAbsent(version, codes) }
                    val minSdks = packageMinSdks.getOrPut(packageName) { mutableMapOf() }
                    versionMinSdks.forEach { [version, minSdk] -> minSdks.putIfAbsent(version, minSdk) }
                    formFactor?.let { packageFormFactors.putIfAbsent(packageName, it) }
                    packageVersionsMap.getOrPut(packageName) { mutableSetOf() }
                        .addAll(versions)
                    packageExperimentalMap.getOrPut(packageName) { mutableSetOf() }
                        .addAll(experimentalVersions)
                    displayName
                        ?.takeIf { it.isNotBlank() }
                        ?.let { packageDisplayNames.putIfAbsent(packageName, it) }
                    appIconColor
                        ?.takeIf { it.isNotBlank() }
                        ?.let { packageIconColors.putIfAbsent(packageName, it) }
                    if (versionBuildCodes.isNotEmpty()) {
                        val perVersion = packageBuildCodes.getOrPut(packageName) { mutableMapOf() }
                        versionBuildCodes.forEach { [version, codes] ->
                            val existing = perVersion[version]
                            when {
                                codes.isEmpty() -> perVersion[version] = mutableSetOf()
                                existing == null -> perVersion[version] = codes.toMutableSet()
                                existing.isEmpty() -> Unit
                                else -> existing.addAll(codes)
                            }
                        }
                    }
                }
            }
        }

        return packageVersionsMap.map { [packageName, versions] ->
            val versionList = versions.toList().sortedWith { a, b -> compareVersions(b, a) }
            val experimentalList = (packageExperimentalMap[packageName] ?: emptySet())
                .minus(versions)
                .toList().sortedWith { a, b -> compareVersions(b, a) }
            SupportedApp(
                packageName = packageName,
                displayName = SupportedApp.resolveDisplayName(
                    packageName = packageName,
                    providedName = packageDisplayNames[packageName]
                ),
                supportedVersions = versionList,
                experimentalVersions = experimentalList,
                recommendedVersion = SupportedApp.getRecommendedVersion(versionList),
                appIconColor = packageIconColors[packageName],
                versionBuildCodes = packageBuildCodes[packageName]
                    ?.mapValues { [_, codes] -> codes.toSet() }
                    .orEmpty(),
                versionAbiBuildCodes = packageAbiBuildCodes[packageName].orEmpty(),
                versionMinSdks = packageMinSdks[packageName].orEmpty(),
                formFactor = packageFormFactors[packageName],
            ).forDevice(sdk = null)
        }.sortedBy { it.displayName }
    }

    /** Maps each compatible package name to its first declared [FormFactor] across [patches]. */
    fun extractFormFactors(patches: Iterable<Patch>): Map<String, FormFactor> = buildMap {
        for (patch in patches) {
            val compat = patch.compatibility ?: continue
            for ((val packageName, val formFactor) in compat) {
                if (packageName == null) continue
                formFactor?.let { putIfAbsent(packageName, it) }
            }
        }
    }

    /** Builds a frequency map of compatible versions per package across patches. */
    fun getCompatibilityMap(
        packageNames: Set<String>? = null,
        countUnusedPatches: Boolean = false,
        includeExperimental: Boolean = false,
        patches: Iterable<Patch>,
    ): CompatibleVersionsMap {
        val allPackageNames: Set<String> = buildSet {
            for (patch in patches) {
                val compat = patch.compatibility
                if (!compat.isNullOrEmpty()) {
                    for ((packageName) in compat) {
                        packageName?.let { add(it) }
                    }
                }
            }
        }

        val targetPackages = if (packageNames != null) {
            allPackageNames.intersect(packageNames)
        } else {
            allPackageNames
        }

        val result: MutableMap<String, VersionMap> = LinkedHashMap()

        for (pkgName in targetPackages) {
            val versionCount = VersionMap()

            for (patch in patches) {
                if (!countUnusedPatches && !patch.default) continue

                val compat = patch.compatibility

                if (!compat.isNullOrEmpty()) {
                    val matchingEntries = compat.filter { entry ->
                        entry.packageName == null || entry.packageName == pkgName
                    }

                    if (matchingEntries.isEmpty()) continue

                    val versions = matchingEntries.flatMap { entry ->
                        entry.targets
                            .filter { includeExperimental || !it.isExperimental }
                            .mapNotNull { it.version }
                    }

                    if (versions.isEmpty()) {
                        versionCount[""] = (versionCount[""] ?: 0) + 1
                    } else {
                        for (version in versions) {
                            versionCount[version] = (versionCount[version] ?: 0) + 1
                        }
                    }
                } else {
                    versionCount[""] = (versionCount[""] ?: 0) + 1
                }
            }

            if (versionCount.isNotEmpty()) {
                val sorted = versionCount.entries
                    .sortedByDescending { it.value }
                    .associateTo(LinkedHashMap()) { it.key to it.value }
                sorted.remove("")
                result[pkgName] = sorted
            }
        }

        return result.entries
            .sortedBy { it.key }
            .associateTo(LinkedHashMap()) { it.key to it.value }
    }

    /** Loads patches from an `.mpp` file as [PatchMetadata], optionally filtered by [packageName]. */
    fun loadPatches(
        patchFile: File,
        packageName: String? = null,
    ): List<PatchMetadata> {
        if (!patchFile.exists()) {
            throw FileNotFoundException("Patch file not found: ${patchFile.absolutePath}")
        }
        val patches = MultiSourceLoader.cachedMetadata(patchFile)
            ?: PatchBundleLoader.loadFlat(setOf(patchFile)).map { it.toMetadata() }
        if (packageName.isNullOrBlank()) return patches
        return patches.filter { patch ->
            patch.isUniversal || patch.compatiblePackages.any { it.name == packageName }
        }
    }

    /** Matches an APK filename to a [SupportedApp] using the leading token (e.g. soundcloud_... -> SoundCloud). */
    fun fuzzyMatchApp(
        filename: String,
        supportedApps: List<SupportedApp>,
    ): SupportedApp? {
        val noExt = filename.substringBeforeLast('.').lowercase()
        val leadingToken = noExt
            .substringBefore('_')
            .substringBefore('-')
            .replace(" ", "")
        if (leadingToken.isBlank()) return null
        return supportedApps.firstOrNull { app ->
            val name = app.displayName.lowercase().replace(" ", "")
            name == leadingToken || name.startsWith(leadingToken) || leadingToken.startsWith(name)
        }
    }
}
