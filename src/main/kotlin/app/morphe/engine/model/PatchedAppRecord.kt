/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.model

import app.morphe.patcher.patch.FormFactor
import kotlinx.serialization.Serializable

/** History record for a patched app, keyed by original [packageName]. */
@Serializable
data class PatchedAppRecord(
    val packageName: String,
    /** Package name after patching if renamed by a patch. Null if unchanged. */
    val currentPackageName: String? = null,
    val displayName: String,
    val appLabel: String? = null,
    val apkVersion: String,
    val apkVersionCode: Int? = null,
    val formFactor: FormFactor? = null,

    /** Input APK path used, or its copy in the original APK store when kept. May no longer exist on disk. */
    val inputApkPath: String,
    val outputApkPath: String,
    /** Whether the output APK was saved in a folder of its own app, inside the output folder. */
    val outputInAppFolder: Boolean = true,

    /** SHA-256 hash of the output APK to detect external changes. */
    val outputApkSha256: String? = null,
    val outputApkSize: Long = 0,

    /** Source ID to set of enabled patch IDs. */
    val patchSelectionByBundle: Map<String, Set<String>> = emptyMap(),
    /** Map of `"patchName.optionKey"` to option value string. */
    val patchOptionValues: Map<String, String> = emptyMap(),

    /** Patch bundle sources and versions captured at patch time. */
    val sourcesSnapshot: List<PatchedSourceSnapshot> = emptyList(),

    val patchedAt: Long,
    val patchedWithMorpheVersion: String,
) {
    val installedPackageName: String get() = currentPackageName?.takeIf { it.isNotBlank() } ?: packageName
    val installedAppName: String get() = appLabel?.takeIf { it.isNotBlank() } ?: displayName

    @Serializable
    data class PatchedSourceSnapshot(
        val sourceId: String,
        val sourceName: String,
        val version: String,
    )
}
