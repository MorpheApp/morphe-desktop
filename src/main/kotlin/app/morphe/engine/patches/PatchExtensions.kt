/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.SupportedAbi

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
