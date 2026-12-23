/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.constants

import app.morphe.engine.UpdateChecker

/** Application-level constants and version metadata. */
object AppConstants {

    private val pkg by lazy { AppConstants::class.java.`package` }

    val APP_VERSION: String by lazy {
        val resolvedVersion = UpdateChecker.currentVersion() ?: pkg?.implementationVersion
        resolvedVersion?.let { "v$it" } ?: "dev"
    }

    const val WEBSITE_URL = "https://morphe.software"
    const val COMMUNITY_PATCHES_URL = "https://morphe-patches.software"
    const val GITHUB_HOST = "github.com"
    const val MORPHE_GITHUB_ORG = "MorpheApp"
    const val MORPHE_GITHUB_URL = "https://$GITHUB_HOST/$MORPHE_GITHUB_ORG"
    const val DESKTOP_REPO_URL = "$MORPHE_GITHUB_URL/morphe-desktop"
    const val DONATE_URL = "$WEBSITE_URL/donate"
    const val TRANSLATE_URL = "$WEBSITE_URL/translate"
    const val REDDIT_URL = "https://reddit.com/r/MorpheApp"
    const val SUPPORTERS_URL = "https://opencollective.com/morpheapp"
    /** True if the running version is a prerelease or unpackaged development build. */
    val IS_DEV_BUILD: Boolean by lazy { APP_VERSION == "dev" || APP_VERSION.contains('-') }

    val DOCUMENTATION_URL: String by lazy {
        val branch = if (IS_DEV_BUILD) "dev" else "main"
        "https://github.com/MorpheApp/morphe-desktop/blob/$branch/docs/documentation.md"
    }

    val DOWNLOAD_HELPERS_DOCS_URL: String by lazy { "$DOCUMENTATION_URL#download-helper-protocol" }
    // TODO: Re-enable checksum verification when checksums are added to .mpp files.
}
