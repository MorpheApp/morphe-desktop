/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import app.morphe.engine.util.Logger
import app.morphe.patcher.currentPatcherVersion
import app.morphe.patcher.patch.PatchBundleManifest
import java.io.File

/** Checks patch bundle compatibility against the bundled morphe-patcher version. */
object PatcherCompatibility {

    /** Reads the required patcher version from [mpp]'s manifest, or null if missing. */
    fun requiredPatcherVersion(mpp: File): String? = PatchBundleManifest.of(mpp)?.patcherVersion

    /** Returns an explanation if [mpp] requires a newer patcher than the active build, or null if compatible. */
    fun incompatibilityMessage(mpp: File): String? {
        val manifest = PatchBundleManifest.of(mpp)?.takeIf { it.requiresNewerPatcher() } ?: return null
        val required = manifest.patcherVersion
        val current = currentPatcherVersion ?: "?"
        Logger.info("Bundle ${mpp.name} needs patcher $required, this build ships $current")
        return "This patch bundle needs Morphe patcher $required, but this build ships $current. " +
            "Update Morphe to use it."
    }
}

class PatchBundleLinkageException(
    message: String,
    val failedClass: String,
    cause: LinkageError,
) : Exception(message, cause)

val LinkageError.failedClass: String
    get() = message?.replace('/', '.')
        ?.let { LINKED_CLASS.find(it)?.value }
        ?: this::class.java.simpleName

private val LINKED_CLASS = Regex("""[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*){2,}""")

/** Thrown when a patch bundle requires a newer patcher version than the current build. */
class PatchBundleIncompatibleException(
    message: String,
    val requiredPatcherVersion: String? = null,
    val currentPatcherVersion: String? = null,
    val appVersion: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause)
