/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import app.morphe.engine.network.AccessTokens
import app.morphe.engine.network.TokenHost
import app.morphe.engine.network.sharedHttpClient
import app.morphe.engine.util.Logger
import app.morphe.engine.util.isDevTag
import app.morphe.engine.util.isNewerVersion
import app.morphe.engine.util.normalizeVersion
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.util.Properties
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Release channels supported for update checking. */
enum class ReleaseChannel { STABLE, DEV }

data class UpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val crossesDevToStable: Boolean,
    val downloadLink: String,
    val assetDownloadUrl: String = UpdateChecker.defaultAssetDownloadUrl(latestVersion),
    val assetName: String = UpdateChecker.defaultAssetName(latestVersion),
    val assetSizeBytes: Long? = null,
)

/** Outcome of checking GitHub for a newer Desktop release. */
sealed interface AppUpdateCheck {
    data object UpToDate : AppUpdateCheck
    data class Available(val info: UpdateInfo) : AppUpdateCheck
    data object Failed : AppUpdateCheck
}

object UpdateChecker {
    private const val REPO_OWNER = "MorpheApp"
    private const val REPO_NAME = "morphe-desktop"
    private const val REQUEST_TIMEOUT_MILLIS = 5_000L

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private data class ResolvedAsset(
        val url: String,
        val name: String,
        val sizeBytes: Long?,
    )

    @Serializable
    private data class GitHubTagRelease(
        val draft: Boolean = false,
        val assets: List<GitHubTagAsset> = emptyList(),
    )

    @Serializable
    private data class GitHubTagAsset(
        val name: String = "",
        @SerialName("browser_download_url")
        val browserDownloadUrl: String = "",
        val size: Long = 0L,
    )

    fun defaultAssetName(version: String): String =
        "morphe-desktop-${version.normalizeVersion()}-all.jar"

    fun defaultAssetDownloadUrl(version: String): String {
        val clean = version.normalizeVersion()
        return "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/v$clean/${defaultAssetName(clean)}"
    }

    fun releasePageUrl(version: String): String =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/v${version.normalizeVersion()}"

    fun isEligibleForChannel(version: String, channel: ReleaseChannel): Boolean =
        !(channel == ReleaseChannel.STABLE && version.isDevTag())

    /** Checks GitHub for newer versions on [channel], defaulting to the current build's channel. */
    suspend fun checkStatus(channel: ReleaseChannel? = null): AppUpdateCheck {
        try {
            val currentVersion = currentVersion() ?: return AppUpdateCheck.Failed

            val isDev = currentVersion.contains("dev")
            val resolvedChannel = channel ?: if (isDev) ReleaseChannel.DEV else ReleaseChannel.STABLE

            val baseUrl = when (resolvedChannel) {
                // Probing dev also catches new stables following release merges.
                ReleaseChannel.DEV ->
                    "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/refs/heads/dev/gradle.properties"
                ReleaseChannel.STABLE ->
                    "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/refs/heads/main/gradle.properties"
            }
            val minuteBucket = System.currentTimeMillis() / 60_000L
            val response = sharedHttpClient.get("$baseUrl?t=$minuteBucket") {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS }
                header(HttpHeaders.CacheControl, "no-cache")
            }
            if (!response.status.isSuccess()) {
                return AppUpdateCheck.Failed
            }

            val latestVersion = parseVersion(response.bodyAsText()) ?: return AppUpdateCheck.Failed

            if (!isEligibleForChannel(latestVersion, resolvedChannel)) {
                return AppUpdateCheck.UpToDate
            }

            if (latestVersion == currentVersion || !isNewerVersion(latestVersion, currentVersion)) {
                return AppUpdateCheck.UpToDate
            }

            (val url, val name, val sizeBytes) = resolveReleaseAsset(latestVersion) ?: return AppUpdateCheck.UpToDate

            return AppUpdateCheck.Available(
                UpdateInfo(
                    currentVersion = currentVersion,
                    latestVersion = latestVersion,
                    crossesDevToStable = isDev && !latestVersion.contains("dev"),
                    downloadLink = releasePageUrl(latestVersion),
                    assetDownloadUrl = url,
                    assetName = name,
                    assetSizeBytes = sizeBytes,
                )
            )
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Logger.debug("Could not check for CLI update: $ex")
            return AppUpdateCheck.Failed
        }
    }

    private fun parseVersion(properties: String): String? =
        Properties().apply { load(properties.reader()) }.getProperty("version")?.trim()

    /**
     * Resolves the release JAR for [version] via a HEAD check, falling back to the GitHub Releases
     * API on 404. Returns null if the release is a draft, missing a JAR, or the API returns non-2xx;
     * transient network errors fall back to the default URL so updates stay visible.
     */
    private suspend fun resolveReleaseAsset(version: String): ResolvedAsset? {
        val deterministicUrl = defaultAssetDownloadUrl(version)
        val defaultName = defaultAssetName(version)

        try {
            val headResponse = sharedHttpClient.head(deterministicUrl) {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS }
            }
            when (headResponse.status.value) {
                in 200..299 -> {
                    val contentLength = headResponse.headers[HttpHeaders.ContentLength]
                        ?.toLongOrNull()
                        ?.takeIf { it > 0L }
                    return ResolvedAsset(
                        url = deterministicUrl,
                        name = defaultName,
                        sizeBytes = contentLength,
                    )
                }
                404 -> {
                    return lookupReleaseAssetFromApi(version)
                }
                else -> {
                    return ResolvedAsset(deterministicUrl, defaultName, sizeBytes = null)
                }
            }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Logger.debug("HEAD check for $deterministicUrl failed, keeping update visible: $ex")
            return ResolvedAsset(deterministicUrl, defaultName, sizeBytes = null)
        }
    }

    private suspend fun lookupReleaseAssetFromApi(version: String): ResolvedAsset? {
        val clean = version.normalizeVersion()
        val apiUrl = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/tags/v$clean"
        val pat = runCatching {
            AccessTokens.shared.usable(TokenHost.GITHUB)
        }.getOrNull()

        return try {
            val response = sharedHttpClient.get(apiUrl) {
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS }
                header(HttpHeaders.Accept, "application/vnd.github+json")
                header("X-GitHub-Api-Version", "2022-11-28")
                if (pat != null) {
                    header(HttpHeaders.Authorization, "Bearer $pat")
                }
            }
            if (!response.status.isSuccess()) {
                Logger.debug("Release v$clean not ready on GitHub API (HTTP ${response.status.value})")
                return null
            }
            (val draft, val assets) = json.decodeFromString<GitHubTagRelease>(response.bodyAsText())
            if (draft) return null
            val jarAssets = assets.filter { it.name.endsWith(".jar", ignoreCase = true) }
            (val name, val browserDownloadUrl, val size) = jarAssets.firstOrNull { it.name.endsWith("-all.jar", ignoreCase = true) }
                ?: jarAssets.firstOrNull()
                ?: return null
            ResolvedAsset(
                url = browserDownloadUrl,
                name = name,
                sizeBytes = size.takeIf { it > 0L },
            )
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Logger.debug("GitHub tag lookup for v$clean failed: $ex")
            ResolvedAsset(defaultAssetDownloadUrl(version), defaultAssetName(version), sizeBytes = null)
        }
    }

    /** Checks GitHub for newer versions on [channel], returning [UpdateInfo] only when an update is available. */
    suspend fun checkInfo(channel: ReleaseChannel? = null): UpdateInfo? =
        (checkStatus(channel) as? AppUpdateCheck.Available)?.info

    /** Reads the current build version from bundled properties, or null if missing. */
    fun currentVersion(): String? = javaClass.getResourceAsStream("/app/morphe/cli/version.properties")
        ?.use { stream ->
            Properties().apply { load(stream) }.getProperty("version")
        }

    /** Formats update notification message string, or null if up to date. */
    suspend fun check(): String? {
        (val currentVersion, val latestVersion, val crossesDevToStable, val downloadLink) = checkInfo() ?: return null
        val trackChangesMessage = if (crossesDevToStable) {
            "\nNotice: The latest CLI is a stable release. Updating to that will stop dev " +
                    "update notifications. To keep receiving dev updates, skip stable update " +
                    "and wait for the next dev release."
        } else ""

        return "Update available: v$latestVersion (current: v$currentVersion)" +
                "$trackChangesMessage\nRun 'morphe-desktop utility update' or download from $downloadLink"
    }
}
