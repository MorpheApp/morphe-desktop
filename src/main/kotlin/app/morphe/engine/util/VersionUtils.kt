/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import app.morphe.engine.model.Release
import app.morphe.patcher.patch.compareVersions

/** Strips leading 'v' and whitespace from a version string. */
fun String.normalizeVersion(): String = removePrefix("v").removePrefix("V").trim()

fun isNewerVersion(current: String?, baseline: String?): Boolean {
    if (current.isNullOrBlank() || baseline.isNullOrBlank()) return false
    if (current.equals("unknown", true) || baseline.equals("unknown", true)) return false
    return compareVersions(current, baseline) > 0
}

fun String?.isDevTag(): Boolean {
    val tag = this ?: return false
    return tag.contains("dev", ignoreCase = true) ||
        tag.contains("alpha", ignoreCase = true) ||
        tag.contains("beta", ignoreCase = true)
}

fun newerRelease(dev: Release?, stable: Release?): Release? = when {
    dev == null -> stable
    stable == null -> dev
    compareVersions(dev.tagName, stable.tagName) >= 0 -> dev
    else -> stable
}
