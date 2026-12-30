/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import androidx.compose.runtime.Composable
import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.patches.PatchBundleSignerChangedException
import app.morphe.engine.patches.PatchRepository
import app.morphe.engine.patches.PatchResolver
import app.morphe.engine.patches.SupportedAppCatalog
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.FollowMode
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.data.model.SourceVersionPref
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.patch.PatchBundleManifest
import java.awt.Desktop
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.isActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** Resolves enabled patch sources to `.mpp` files and loads them via [MultiSourceLoader]. */
object EnabledSourcesLoader {

    data class ResolvedSource(
        val source: PatchSource,
        val patchFile: File? = null,
        val resolvedVersion: String? = null,
        val latestAvailableVersion: String? = null,
        val releasedAtMillis: Long? = null,
        val pageUrl: String? = null,
        val isOffline: Boolean = false,
        val isPinned: Boolean = false,
        val error: String? = null,
        val channel: PatchResolver.Channel = PatchResolver.Channel.UNKNOWN,
        val errorRes: StringResource? = null,
        val errorArgs: List<Any> = emptyList(),
        val signingKey: String? = null,
        val signingKeyFingerprint: String? = null,
        val signerChangedException: PatchBundleSignerChangedException? = null,
    ) {
        suspend fun getUserErrorMessage(): String? =
            errorRes?.let { getString(it, *errorArgs.toTypedArray()) } ?: error
    }

    data class SourceLoadProgress(
        val completed: Int,
        val total: Int,
        val activeSource: PatchSource?,
        val downloadFraction: Float? = null,
    )

    data class Result(
        /** Resolution outcome per source (success or failure). */
        val resolved: List<ResolvedSource>,
        /** MultiSourceLoader output across the successfully-resolved sources. */
        val loaded: MultiSourceLoader.Result,
        /** Union of patches across all sources, for SupportedAppCatalog / UI. */
        val unionPatches: List<PatchMetadata>,
        /** Patches grouped by sourceId, for badging UI in PatchSelectionScreen. */
        val patchesBySource: Map<String, List<PatchMetadata>>,
    ) {
        val anyLoaded: Boolean get() = loaded.allPatches.isNotEmpty()
    }

    /** Resolves and loads every enabled source in parallel. */
    suspend fun loadAll(
        enabled: List<Pair<PatchSource, PatchRepository?>>,
        prefsBySource: Map<String, SourceVersionPref> = emptyMap(),
        excludedMppPatterns: List<String> = emptyList(),
        onDownloadProgress: ((String, Float) -> Unit)? = null,
        forceRefresh: Boolean = false,
        forceRefreshIds: Set<String> = emptySet(),
        onSourceProgress: ((SourceLoadProgress) -> Unit)? = null,
    ): Result = withContext(Dispatchers.IO) { supervisorScope {
        val total = enabled.size
        val completedCount = AtomicInteger(0)
        val activeSources = ConcurrentHashMap<String, PatchSource>().apply {
            enabled.forEach { [source, _] -> put(source.id, source) }
        }
        val downloadFractions = ConcurrentHashMap<String, Float>()
        val progressLock = Any()

        // The shown source changes only when one finishes, and the fraction spans every download.
        // [onDownloadProgress] names the first source still downloading. The lock keeps reports
        // from parallel sources in the order they were read.
        fun reportProgress() {
            if (onSourceProgress == null && onDownloadProgress == null) return
            synchronized(progressLock) {
                val combined = downloadFractions.values.toList()
                    .takeIf { it.isNotEmpty() }
                    ?.average()?.toFloat()
                onSourceProgress?.invoke(
                    SourceLoadProgress(
                        completed = completedCount.get(),
                        total = total,
                        activeSource = enabled.firstOrNull { activeSources.containsKey(it.first.id) }?.first,
                        downloadFraction = combined?.takeIf { it > 0f && it < 1f },
                    )
                )
                if (onDownloadProgress != null && combined != null) {
                    enabled.firstOrNull { [source, _] ->
                        activeSources.containsKey(source.id) && downloadFractions.containsKey(source.id)
                    }?.let { onDownloadProgress(it.first.name, combined) }
                }
            }
        }

        if (total > 0) reportProgress()

        val resolved = enabled.map { [source, repo] ->
            async(Dispatchers.IO) {
                try {
                    val resolvedSource = resolve(
                        source = source,
                        repo = repo,
                        pref = prefsBySource[source.id],
                        excludedMppPatterns = excludedMppPatterns,
                        onDownloadProgress = { _, pct ->
                            downloadFractions[source.id] = pct
                            reportProgress()
                        },
                        forceRefresh = forceRefresh || source.id in forceRefreshIds,
                    )
                    val file = resolvedSource.patchFile
                    val manifestName = file?.let { PatchBundleManifest.of(it)?.name }
                    val effectiveName = source.name.takeUnless {
                        PatchSourceNaming.isRawOrCorruptedName(it) ||
                            it == (PatchSourceNaming.suggestNameFromUrl(source.url) ?: source.filePath?.let { path -> File(path).nameWithoutExtension })
                    }
                        ?: manifestName?.takeUnless { it.isBlank() || PatchSourceNaming.isRawOrCorruptedName(it) }
                        ?: PatchSourceNaming.suggestNameFromUrl(source.url)
                        ?: source.name
                    if (effectiveName != resolvedSource.source.name) {
                        resolvedSource.copy(source = resolvedSource.source.copy(name = effectiveName))
                    } else {
                        resolvedSource
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ResolvedSource(source = source, error = e.message ?: e.javaClass.simpleName)
                } finally {
                    activeSources.remove(source.id)
                    // A finished download still counts toward the combined fraction, so it never steps back.
                    downloadFractions.computeIfPresent(source.id) { _, _ -> 1f }
                    completedCount.incrementAndGet()
                    if (isActive) reportProgress()
                }
            }
        }.awaitAll()

        val inputs = resolved.mapNotNull { (val source, val patchFile) ->
            val file = patchFile ?: return@mapNotNull null
            val manifestName = PatchBundleManifest.of(file)?.name
            val effectiveName = source.name.takeUnless { PatchSourceNaming.isRawOrCorruptedName(it) }
                ?: manifestName?.takeUnless { it.isBlank() }
                ?: PatchSourceNaming.resolveSourceName(file = file, candidateName = source.name)
            MultiSourceLoader.SourceInput(
                sourceId = source.id,
                sourceName = effectiveName,
                patchFile = file,
            )
        }

        val loaded = if (inputs.isEmpty()) {
            MultiSourceLoader.Result(
                perSource = emptyList(),
                allPatches = emptySet(),
                patchToSourceIds = emptyMap(),
            )
        } else {
            MultiSourceLoader.load(inputs)
        }

        val patchesBySource: Map<String, List<PatchMetadata>> =
            loaded.perSource.associate { src ->
                src.sourceId to MultiSourceLoader.metadataOf(src)
            }
        // Patches compare by identity, so the union holds every source's patches in turn.
        val unionPatches = loaded.perSource.flatMap { patchesBySource.getValue(it.sourceId) }

        Result(
            resolved = resolved,
            loaded = loaded,
            unionPatches = unionPatches,
            patchesBySource = patchesBySource,
        )
    } }

    private suspend fun resolve(
        source: PatchSource,
        repo: PatchRepository?,
        pref: SourceVersionPref?,
        excludedMppPatterns: List<String>,
        onDownloadProgress: ((String, Float) -> Unit)? = null,
        forceRefresh: Boolean = false,
    ): ResolvedSource = withContext(Dispatchers.IO) {
        val engineResult = when (source.type) {
            PatchSourceType.LOCAL -> PatchResolver.resolveLocal(source.filePath, excludedMppPatterns)
            PatchSourceType.DEFAULT,
            PatchSourceType.GITHUB,
            PatchSourceType.GITLAB,
            PatchSourceType.CODEBERG,
            PatchSourceType.JSON -> {
                if (repo == null) {
                    PatchResolver.ResolutionResult(error = PatchResolver.Error.NoRepository(source.name))
                } else {
                    val pinnedTag = if (pref?.mode == FollowMode.PINNED) pref.pinnedTag else null
                    PatchResolver.resolveRemote(
                        repo = repo,
                        usePreRelease = source.usePreRelease,
                        pinnedTag = pinnedTag,
                        strictPin = false,
                        onDownloadProgress = { pct ->
                            onDownloadProgress?.invoke(source.name, pct)
                        },
                        forceRefresh = forceRefresh,
                    )
                }
            }
        }
        engineResult.toResolvedSource(source, repo).let {
            if (source.type != PatchSourceType.LOCAL && pref?.mode == FollowMode.PINNED) it.copy(isPinned = true) else it
        }
    }

    private fun PatchResolver.ResolutionResult.toResolvedSource(
        source: PatchSource,
        repo: PatchRepository?
    ): ResolvedSource {
        val signingKey = repo?.signingKey
        val signingKeyFingerprint = repo?.signingKeyFingerprint
        val err = error ?: return ResolvedSource(
            source = source,
            patchFile = patchFile,
            resolvedVersion = resolvedVersion,
            latestAvailableVersion = latestAvailableVersion,
            releasedAtMillis = releasedAtMillis,
            pageUrl = pageUrl,
            isOffline = isOffline,
            channel = channel,
            signingKey = signingKey,
            signingKeyFingerprint = signingKeyFingerprint,
        )

        val signerChangedEx = if (err is PatchResolver.Error.SignerChanged) {
            PatchBundleSignerChangedException(err.signer)
        } else null

        val [res, args] = when (err) {
            is PatchResolver.Error.LocalPathEmpty -> Res.string.source_error_local_no_path to emptyList()
            is PatchResolver.Error.LocalFileNotFound -> Res.string.source_error_local_not_found to listOf(err.fileName)
            is PatchResolver.Error.LocalNoMppInDirectory -> Res.string.source_error_local_no_mpp to listOf(err.dirName)
            is PatchResolver.Error.NoRepository -> Res.string.source_error_no_repository to emptyList()
            is PatchResolver.Error.GitHubPatRequired -> Res.string.source_error_github_pat_required to emptyList()
            is PatchResolver.Error.PrNoArtifact -> Res.string.source_error_pr_no_artifact to emptyList()
            is PatchResolver.Error.ReleaseFetchFailed -> Res.string.source_error_fetch_releases to emptyList()
            is PatchResolver.Error.SignerChanged -> Res.string.sources_signing_key_changed_named to listOf(source.name)
            is PatchResolver.Error.PinnedTagNotFound,
            is PatchResolver.Error.DownloadFailed -> null to emptyList()
        }

        return ResolvedSource(
            source = source,
            error = err.message,
            errorRes = res,
            errorArgs = args,
            channel = channel,
            signingKey = signingKey,
            signingKeyFingerprint = signingKeyFingerprint,
            signerChangedException = signerChangedEx,
        )
    }
}

/** sourceId to resolved version label (e.g. "v1.27.0-dev.2"). */
fun EnabledSourcesLoader.Result?.sourceVersionMap(): Map<String, String?> =
    this?.resolved?.associate { (val source, val resolvedVersion) -> source.id to resolvedVersion } ?: emptyMap()

/** Maps source IDs to pinned signing key fingerprints. */
fun EnabledSourcesLoader.Result?.sourceSigningKeyFingerprintMap(): Map<String, String> =
    this?.resolved?.mapNotNull { (val source, val signingKeyFingerprint) ->
        signingKeyFingerprint?.let { source.id to it }
    }?.toMap() ?: emptyMap()

/** Maps source IDs to full pinned signing keys. */
fun EnabledSourcesLoader.Result?.sourceSigningKeyMap(): Map<String, String> =
    this?.resolved?.mapNotNull { (val source, val signingKey) ->
        signingKey?.let { source.id to it }
    }?.toMap() ?: emptyMap()

/** Maps source IDs to signer changed exceptions if a release was refused for signer mismatch. */
fun EnabledSourcesLoader.Result?.sourceSignerChangedMap(): Map<String, PatchBundleSignerChangedException> =
    this?.resolved?.mapNotNull { (val source, val signerChangedException) ->
        signerChangedException?.let { source.id to it }
    }?.toMap() ?: emptyMap()

/** Maps source IDs to available newer version string when an update exists. */
fun EnabledSourcesLoader.Result?.sourceUpdateMap(): Map<String, String> =
    this?.resolved?.mapNotNull { (val source, val resolvedVersion, val latestAvailableVersion) ->
        val current = resolvedVersion ?: return@mapNotNull null
        val latest = latestAvailableVersion ?: return@mapNotNull null
        if (latest != current) source.id to latest else null
    }?.toMap() ?: emptyMap()

/** Maps source IDs to load-failure messages across resolve and load phases. */
@Composable
fun EnabledSourcesLoader.Result?.sourceErrorMap(): Map<String, String> {
    (val resolved, val loaded) = this ?: return emptyMap()
    return buildMap {
        resolved.forEach { (val source, val error, val errorRes, val errorArgs) ->
            val msg = errorRes?.let { stringResource(it, *errorArgs.toTypedArray()) } ?: error
            msg?.let { put(source.id, it) }
        }
        loaded.perSource.forEach { s ->
            if (!s.isSuccess) {
                put(s.sourceId, s.error?.let { resolvePatchLoadError(it) } ?: stringResource(Res.string.source_error_failed_to_load))
            }
        }
    }
}

/**
 * Carries over prior failures from [previous] for [sources] during a reload, skipping any whose
 * signing key changed (since trusting a new key may resolve the error).
 */
fun EnabledSourcesLoader.Result.withFailuresOf(
    previous: EnabledSourcesLoader.Result?,
    sources: List<Pair<PatchSource, PatchRepository?>>,
): EnabledSourcesLoader.Result {
    previous ?: return this
    val signingKeys = sources.associate { [source, repo] -> source.id to repo?.signingKey }
    val loadFailures = previous.loaded.perSource.filterNot { it.isSuccess }.associateBy { it.sourceId }
    val failed = previous.resolved.filter { (val source, val error, val signingKey) ->
        val id = source.id
        id in signingKeys && signingKeys[id] == signingKey && (error != null || id in loadFailures)
    }
    return copy(
        resolved = resolved + failed,
        loaded = loaded.copy(perSource = loaded.perSource + failed.mapNotNull { loadFailures[it.source.id] }),
    )
}

/** Logs patch source resolution failure. */
fun EnabledSourcesLoader.Result.logIfFailed(prefix: String = "") {
    if (anyLoaded) return
    val firstThrowable = loaded.perSource.firstNotNullOfOrNull { it.error }
    val rawTechnicalError = firstThrowable?.message
        ?: resolved.firstNotNullOfOrNull { it.error }
    val baseMessage = when {
        rawTechnicalError.isNullOrBlank() -> "Failed to load any patches"
        rawTechnicalError.startsWith("Failed to load", ignoreCase = true) -> rawTechnicalError
        else -> "Failed to load any patches: $rawTechnicalError"
    }
    val logMessage = if (prefix.isNotBlank()) "$prefix: $baseMessage" else baseMessage
    if (firstThrowable != null) {
        Logger.error(logMessage, firstThrowable)
    } else {
        Logger.warn(logMessage)
    }
}

data class SourceApp(
    val packageName: String,
    val displayName: String,
    val patchCount: Int,
    val iconColorHex: String?,
)

data class SourceDetails(
    val patchCount: Int,
    val sizeBytes: Long?,
    val apps: List<SourceApp>,
    val isOffline: Boolean,
    val isPinned: Boolean,
    val fileName: String?,
    val releasedAtMillis: Long? = null,
    val pageUrl: String? = null,
)

fun EnabledSourcesLoader.Result?.sourceDetailsMap(): Map<String, SourceDetails> {
    (val resolved, val patchesBySource) = this ?: return emptyMap()
    return resolved.mapNotNull { (val source, val patchFile, val isOffline, val isPinned, val releasedAtMillis, val pageUrl) ->
        val file = patchFile ?: return@mapNotNull null
        val patches = patchesBySource[source.id] ?: return@mapNotNull null
        val apps = SupportedAppCatalog.extractSupportedAppsFromMetadata(patches).map { (val packageName, val displayName, val appIconColor) ->
            SourceApp(
                packageName = packageName,
                displayName = displayName,
                patchCount = patches.count { p -> p.compatiblePackages.any { it.name == packageName } },
                iconColorHex = appIconColor,
            )
        }.sortedWith(compareByDescending<SourceApp> { it.patchCount }.thenBy { it.displayName })
        source.id to SourceDetails(
            patchCount = patches.size,
            sizeBytes = file.takeIf { it.isFile }?.length(),
            apps = apps,
            isOffline = isOffline,
            isPinned = isPinned,
            fileName = file.name,
            releasedAtMillis = releasedAtMillis,
            pageUrl = pageUrl,
        )
    }.toMap()
}

/** Builds a [SourceVersionPref] that follows the given release channel. */
fun followChannelPref(preRelease: Boolean): SourceVersionPref =
    SourceVersionPref(mode = if (preRelease) FollowMode.FOLLOW_DEV else FollowMode.FOLLOW_STABLE)

/** Opens [file]'s directory (or [file] itself if it is a directory) in the desktop file manager. */
fun openInFolder(file: File?) {
    val target = file ?: return
    val dir = if (target.isDirectory) target else target.parentFile ?: return
    try {
        if (dir.exists()) Desktop.getDesktop().open(dir)
    } catch (_: Exception) {}
}
