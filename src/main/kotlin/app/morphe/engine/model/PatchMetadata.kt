/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.model

import app.morphe.engine.options.PatchOption
import app.morphe.engine.patches.uniqueNames
import app.morphe.patcher.apk.ApkFormFactor
import app.morphe.patcher.patch.ApkArchitecture
import app.morphe.patcher.patch.AvailabilityResolver
import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.SupportedAbi
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Metadata for a single patch from a patch bundle. */
@Serializable
data class PatchMetadata(
    /** Selection/storage key, disambiguated per app via [forBuildIn] when names collide. */
    val name: String,
    val description: String = "",
    val compatiblePackages: List<CompatiblePackage> = emptyList(),
    val options: List<PatchOption> = emptyList(),
    val isEnabled: Boolean = true,
    val category: String? = null,
    @Transient val availabilityResolver: AvailabilityResolver? = null,
    /** Original patch name as declared by the source, shown in the UI. */
    val displayName: String = name,
) {
    /** True if the patch applies to any app rather than specific packages. */
    val isUniversal: Boolean
        get() = compatiblePackages.isEmpty()

    /** Unique ID derived from patch name, compatible packages, and description hash. */
    val uniqueId: String
        get() {
            val packages = compatiblePackages.joinToString(",") { it.name }
            val descHash = description.hashCode().toString(16)
            return "$name|$packages|$descHash"
        }

    /** Checks if this patch explicitly supports the given package and version. */
    fun isCompatibleWith(
        packageName: String,
        versionName: String? = null,
        includeExperimental: Boolean = true,
    ): Boolean {
        return compatiblePackages.any { (val name, val versions, val experimentalVersions) ->
            name == packageName && (
                versionName == null ||
                (versions.isEmpty() && experimentalVersions.isEmpty()) ||
                versions.contains(versionName) ||
                (includeExperimental && experimentalVersions.contains(versionName))
            )
        }
    }
}

/** Extracts [PatchMetadata.name] from a [PatchMetadata.uniqueId]. */
fun patchDisplayName(uniqueId: String): String =
    uniqueId.substringBeforeLast('|').substringBeforeLast('|')

/**
 * This patch for the build of [packageName] made for [formFactor]: its entries for the other builds
 * are cut, and null comes back when none is left, as the patch is then for another build only.
 */
fun PatchMetadata.forBuild(packageName: String, formFactor: FormFactor): PatchMetadata? {
    val kept = compatiblePackages.filter { (val name, val pkgFormFactor = formFactor) -> name != packageName || formFactor.isCoveredBy(pkgFormFactor) }
    return when {
        kept.size == compatiblePackages.size -> this
        kept.none { it.name == packageName } -> null
        else -> copy(compatiblePackages = kept)
    }
}

/** The form factors these patches tell builds of [packageName] apart by, see [ApkFormFactor.narrowing]. */
fun Iterable<PatchMetadata>.formFactorsOf(packageName: String): Set<FormFactor> =
    flatMap { it.compatiblePackages }
        .filter { it.name == packageName }
        .mapNotNullTo(mutableSetOf()) { it.formFactor }

/**
 * Whether one source's patches split [packageName] into builds. Each source is asked on its own:
 * one that never names a form factor still declares [FormFactor.MOBILE], so counting the sources
 * together would let a TV patch of one strip every patch of a TV-only source that left it out.
 */
fun List<PatchMetadata>.splitsBuildsOf(packageName: String): Boolean = formFactorsOf(packageName).size > 1

/**
 * The patches of each source for the build of [packageName] in [apk], see [forBuild]. Only a source
 * that splits the app is narrowed, see [splitsBuildsOf], and [apk] is read only when one does.
 * Within a source, the patches of the app get names of their own, see [uniqueNames].
 */
fun Collection<List<PatchMetadata>>.forBuildIn(packageName: String, apk: File): List<List<PatchMetadata>> {
    val formFactor = firstOrNull { it.splitsBuildsOf(packageName) }
        ?.let { ApkFormFactor.narrowing(it.formFactorsOf(packageName), apk) }
    return map { patches ->
        val narrowed = if (formFactor == null || !patches.splitsBuildsOf(packageName)) patches
        else patches.mapNotNull { it.forBuild(packageName, formFactor) }
        narrowed.withUniqueNames(packageName)
    }
}

private fun List<PatchMetadata>.withUniqueNames(packageName: String): List<PatchMetadata> {
    fun isRelevant(patch: PatchMetadata) = patch.isUniversal || patch.compatiblePackages.any { it.name == packageName }
    val relevant = filter(::isRelevant)
    val names = uniqueNames(relevant, { it.name }) { patch -> patch.compatiblePackages.map { it.name } }
    if (names == relevant.map { it.name }) return this
    val nextName = names.iterator()
    return map { if (isRelevant(it)) it.copy(name = nextName.next()) else it }
}

@Serializable
data class CompatiblePackage(
    val name: String,
    val displayName: String? = null,
    val versions: List<String> = emptyList(),
    val experimentalVersions: List<String> = emptyList(),
    val appIconColor: String? = null,
    val versionBuildCodes: Map<String, Set<Int>> = emptyMap(),
    /** The build code of each ABI per version, for the versions that declare them. */
    val versionAbiBuildCodes: Map<String, Map<SupportedAbi, Int>> = emptyMap(),
    /** The lowest Android SDK each version runs on, for the versions that declare one. */
    val versionMinSdks: Map<String, Int> = emptyMap(),
    /** Device form factor of the app. Null when the bundle does not say, which is a phone app. */
    val formFactor: FormFactor? = null,
)

/** UI-facing lock state derived from a patch's availability resolver for the current install target. */
enum class PatchLockState {
    NONE,
    LOCKED_ON,
    LOCKED_OFF,
}

fun PatchMetadata.lockState(
    installerType: InstallerType,
    apkArchitecture: ApkArchitecture = ApkArchitecture.UNIVERSAL,
    enforceRequired: Boolean = false,
): PatchLockState {
    val resolver = availabilityResolver ?: return PatchLockState.NONE
    return when (resolver.resolve(installerType, apkArchitecture)) {
        PatchAvailability.REQUIRED -> if (enforceRequired) PatchLockState.LOCKED_ON else PatchLockState.NONE
        PatchAvailability.UNAVAILABLE -> PatchLockState.LOCKED_OFF
        PatchAvailability.ENABLED,
        PatchAvailability.DISABLED -> PatchLockState.NONE
    }
}
