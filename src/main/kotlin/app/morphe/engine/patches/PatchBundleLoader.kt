/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.workspace.WorkspaceManager
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.loadPatchesFromJar
import java.io.File

/** Set of patches loaded from a specific `.mpp` bundle file. */
data class LoadedBundle(
    val sourceFile: File,
    val patches: Set<Patch>,
)

/** Loads patches while preserving which `.mpp` bundle each patch originated from. */
object PatchBundleLoader {

    /** Loads each `.mpp` file into a [LoadedBundle], preserving input order. */
    fun loadEach(files: Iterable<File>): List<LoadedBundle> =
        files.map { file ->
            val shadowCopy = WorkspaceManager.createShadowCopy(file, prefix = "bundle-${file.nameWithoutExtension}")
            LoadedBundle(
                sourceFile = file,
                patches = loadPatchesFromJar(setOf(shadowCopy)).toSet(),
            )
        }

    /** Loads and flattens patches from all [files] into a single set. */
    fun loadFlat(files: Iterable<File>): Set<Patch> =
        loadEach(files).flatMap { it.patches }.toSet()
}
