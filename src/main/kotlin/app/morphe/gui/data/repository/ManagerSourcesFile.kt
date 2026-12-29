/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.patches.DEFAULT_BUNDLE_FILE
import app.morphe.engine.patches.PatchProvider
import app.morphe.engine.patches.RemotePatchSourceFactory
import app.morphe.engine.patches.SourceUrl
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.util.PatchSourceNaming
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class ManagerSettingsFile(val settings: ManagerSettings)

@Serializable
private data class ManagerSettings(val customBundles: List<ManagerSource>? = null)

/** [autoUpdate] and [sortOrder] are required when re-importing into Morphe Manager. */
@Serializable
private data class ManagerSource(
    val name: String,
    val source: String,
    val displayName: String? = null,
    val enabled: Boolean = true,
    val autoUpdate: Boolean = true,
    val sortOrder: Int = 0,
    val prerelease: Boolean = false,
)

private val managerJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
    explicitNulls = false
}

// Placeholder name written by Morphe Manager for sources that haven't been fetched yet.
private const val MANAGER_UNNAMED = "Unnamed"

val PatchSource.isTransferable: Boolean
    get() = deletable && type != PatchSourceType.LOCAL && url != null

/** Parses patch sources from a Morphe Manager settings export, or returns null if [text] isn't one. */
fun readManagerSources(text: String): List<PatchSource>? {
    val file = try {
        managerJson.decodeFromString<ManagerSettingsFile>(text)
    } catch (_: SerializationException) {
        // The exception quotes the file, which can hold tokens and keystore passwords
        Logger.warn("Not a Morphe Manager settings export")
        return null
    }
    return file.settings.customBundles.orEmpty().sortedBy { it.sortOrder }.mapNotNull { it.toPatchSource() }
}

fun writeManagerSources(sources: List<PatchSource>): String {
    val entries = sources.filter { it.isTransferable }.mapIndexed { index, (val name, val url, val enabled, val usePreRelease) ->
        ManagerSource(
            name = name,
            source = url!!,
            enabled = enabled,
            sortOrder = index,
            prerelease = usePreRelease,
        )
    }
    return managerJson.encodeToString(ManagerSettingsFile(ManagerSettings(entries)))
}

/** Canonical lowercase key for deduplicating a source whether given as a repo URL or its bundle JSON URL. */
internal fun sourceLinkKey(url: String): String {
    val link = parseBundleLink(url.replace("/refs/heads/", "/"))?.canonicalUrl ?: url
    return link.lowercase(Locale.US)
}

private fun ManagerSource.toPatchSource(): PatchSource? {
    val link = parseBundleLink(source) ?: run {
        Logger.warn("Skipping Manager patch source '$name' with an unsupported link")
        return null
    }
    val givenName = (displayName?.takeUnless { it.isBlank() } ?: name).trim()
    return PatchSource(
        id = UUID.randomUUID().toString(),
        name = givenName.takeUnless { it.isEmpty() || it == MANAGER_UNNAMED }
            ?: PatchSourceNaming.suggestNameFromUrl(link.canonicalUrl)
            ?: MANAGER_UNNAMED,
        type = when (link.provider) {
            PatchProvider.GITHUB, PatchProvider.GITHUB_PR -> PatchSourceType.GITHUB
            PatchProvider.GITLAB -> PatchSourceType.GITLAB
            PatchProvider.CODEBERG -> PatchSourceType.CODEBERG
            PatchProvider.JSON -> PatchSourceType.JSON
        },
        url = link.canonicalUrl,
        enabled = enabled,
        usePreRelease = link.supportsPrerelease && (prerelease || link.defaultPreRelease),
    )
}

/**
 * Parses [url], mapping default `patches-bundle.json` links on `main`/`dev` back to their
 * repository so they use provider release channels instead of raw JSON.
 */
private fun parseBundleLink(url: String): RemotePatchSourceFactory.Parsed? {
    val parsed = RemotePatchSourceFactory.parse(url) ?: return null
    if (parsed.provider != PatchProvider.JSON || !parsed.supportsPrerelease) return parsed
    val link = SourceUrl.parse(parsed.canonicalUrl) ?: return parsed
    if (link.filePath != DEFAULT_BUNDLE_FILE) return parsed
    return link.repositoryUrl?.let(RemotePatchSourceFactory::parse)
        ?.copy(defaultPreRelease = parsed.defaultPreRelease)
        ?: parsed
}
