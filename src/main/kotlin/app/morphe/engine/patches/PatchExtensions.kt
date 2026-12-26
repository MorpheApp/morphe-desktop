/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.appliesTo

data class CompatiblePackageDisplay(
    val packageName: String?,
    val formFactor: FormFactor?,
    val versions: List<String>,
)

fun FormFactor?.displayLabel(): String? = when (this) {
    FormFactor.TV -> "TV"
    FormFactor.WEARABLE -> "Wear OS"
    FormFactor.AUTOMOTIVE -> "Automotive"
    FormFactor.MOBILE, null -> null
}

fun Patch.versionCodesFor(
    packageName: String?,
    versionName: String,
): Map<SupportedAbi, Int>? {
    val compat = compatibility ?: return null
    return compat
        .filter { packageName == null || it.packageName == null || it.packageName == packageName }
        .flatMap { it.targets }
        .find { (val version, val versionCodes) -> version == versionName && !versionCodes.isNullOrEmpty() }
        ?.versionCodes
}

fun Iterable<Patch>.versionCodesFor(
    packageName: String?,
    versionName: String,
): Map<SupportedAbi, Int>? =
    firstNotNullOfOrNull { it.versionCodesFor(packageName, versionName) }

fun Patch.isCompatibleWith(
    packageName: String,
    includeExperimental: Boolean,
    includeUniversalPatches: Boolean,
): Boolean {
    val compat = compatibility ?: return includeUniversalPatches

    return compat.any { (val entryPackage = packageName, val targets) ->
        when {
            entryPackage == null -> includeUniversalPatches
            entryPackage != packageName -> false
            else -> {
                targets.any { target ->
                    includeExperimental || !target.isExperimental
                }
            }
        }
    }
}

fun Patch.compatibleVersionsForDisplay(
    includeExperimental: Boolean,
): List<CompatiblePackageDisplay> {
    val compat = compatibility ?: return emptyList()

    return compat.map { (val packageName, val formFactor, val targets) ->
        val versions = targets
            .filter { includeExperimental || !it.isExperimental }
            .mapNotNull { it.version }
        CompatiblePackageDisplay(
            packageName = packageName,
            formFactor = formFactor,
            versions = versions,
        )
    }
}

/**
 * Maps patches applying to [packageName] (optionally narrowed to [formFactor]) to unique selection
 * names matching the UI list so saved selections resolve back to the same patch.
 */
fun Collection<Patch>.uniqueNamesFor(packageName: String, formFactor: FormFactor? = null): Map<Patch, String> {
    val relevant = filter { it.name != null && it.appliesTo(packageName, formFactor) }
    return relevant.zip(
        uniqueNames(relevant, { it.name!! }) { patch -> patch.compatibility.orEmpty().mapNotNull { it.packageName } }
    ).toMap()
}

/**
 * Returns disambiguated names for [items] in order, suffixing duplicates as `"Name (2)"`, etc.
 * Uses [packageNames] (empty for universal patches) to decide which duplicate keeps the plain name.
 */
fun <T> uniqueNames(items: List<T>, name: (T) -> String, packageNames: (T) -> List<String>): List<String> {
    val names = items.mapTo(mutableListOf(), name)
    val duplicates = items.withIndex().groupBy { name(it.value) }.filterValues { it.size > 1 }
    if (duplicates.isEmpty()) return names

    val taken = names.toMutableSet()
    duplicates.forEach { [duplicateName, group] ->
        // Package-specific patches sort ahead of universal ones so they keep the plain name for saved selections.
        group.sortedByDescending { packageNames(it.value).toSortedSet().joinToString() }.drop(1).forEach { (val index) ->
            var occurrence = 1
            var unique = duplicateName
            while (!taken.add(unique)) unique = "$duplicateName (${++occurrence})"
            names[index] = unique
        }
    }
    return names
}
