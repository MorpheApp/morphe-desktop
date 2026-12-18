/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.patches.PatchProvider
import app.morphe.engine.patches.PatchRepository
import app.morphe.engine.patches.RemotePatchSourceFactory
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.util.EnabledSourcesLoader
import app.morphe.gui.util.PatchSourceNaming
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Visible UI mode for coordinating patch loading across ViewModels. */
enum class ActiveMode { SIMPLE, EXPERT }

/** Manages [PatchRepository] instances and lifecycle for configured patch sources. */
class PatchSourceManager(
    private val httpClient: HttpClient,
    private val configRepository: ConfigRepository
) {
    private val repositories = mutableMapOf<String, PatchRepository>()

    private var cachedActiveRepo: PatchRepository? = null
    private var cachedActiveSource: PatchSource? = null

    private var cachedEnabledSources: List<PatchSource> = emptyList()

    private val _sourceVersion = MutableStateFlow(0)
    val sourceVersion: StateFlow<Int> = _sourceVersion.asStateFlow()

    private val _allSources = MutableStateFlow<List<PatchSource>>(emptyList())
    val allSources: StateFlow<List<PatchSource>> = _allSources.asStateFlow()

    private val _latestSnapshot = MutableStateFlow<EnabledSourcesLoader.Result?>(null)
    val latestSnapshot: StateFlow<EnabledSourcesLoader.Result?> = _latestSnapshot.asStateFlow()

    fun updateLatestSnapshot(snapshot: EnabledSourcesLoader.Result?) {
        _latestSnapshot.value = snapshot
    }

    // Active UI mode used to prevent inactive ViewModels from fetching patches.
    private val _activeMode = MutableStateFlow(ActiveMode.SIMPLE)
    val activeMode: StateFlow<ActiveMode> = _activeMode.asStateFlow()

    fun setActiveMode(mode: ActiveMode) {
        if (_activeMode.value != mode) {
            Logger.info("PatchSourceManager: active mode → $mode")
            _activeMode.value = mode
            _sourceVersion.value++
        }
    }

    /** Loads active and enabled patch sources from configuration. */
    suspend fun initialize() {
        configRepository.migrateSourceChannelFlags()
        val source = configRepository.getActivePatchSource()
        cachedActiveSource = source
        cachedActiveRepo = getRepositoryForSource(source)
        refreshEnabledSources()
        Logger.info("PatchSourceManager initialized with source '${source.name}' (type=${source.type})")
        Logger.info("Enabled sources: ${cachedEnabledSources.joinToString { it.name }}")
    }

    /**
     * Switch the active source and persist it. Only screens created afterwards read it, and the
     * enabled set is unchanged, so [sourceVersion] is not bumped (that would reload every source).
     */
    suspend fun switchSource(id: String) {
        configRepository.setActivePatchSource(id)
        val source = configRepository.getActivePatchSource()
        cachedActiveSource = source
        cachedActiveRepo = getRepositoryForSource(source)
        Logger.info("Switched active patch source to '${source.name}' (type=${source.type})")
    }

    /** Returns true if the active source is a local file. */
    fun isLocalSource(): Boolean {
        return cachedActiveSource?.type == PatchSourceType.LOCAL
    }

    /** Returns local file path if active source is local, or null otherwise. */
    fun getLocalFilePath(): String? {
        (val type, val filePath) = cachedActiveSource ?: return null
        return if (type == PatchSourceType.LOCAL) filePath else null
    }

    /** Returns display name of active patch source. */
    fun getActiveSourceName(): String {
        return cachedActiveSource?.name ?: "Morphe Patches"
    }

    /** Returns true if active source is the default built-in repository. */
    fun isDefaultSource(): Boolean {
        return cachedActiveSource?.type == PatchSourceType.DEFAULT
    }

    /** Returns cached [PatchRepository] for active source, defaulting to built-in repo. */
    fun getActiveRepositorySync(): PatchRepository {
        return cachedActiveRepo ?: defaultMorpheRepository().also {
            if (!isLocalSource()) cachedActiveRepo = it
        }
    }

    /** Creates a [PatchRepository] pointed at default repository. */
    private fun defaultMorpheRepository(): PatchRepository {
        val remote = RemotePatchSourceFactory.build(
            PatchProvider.GITHUB,
            RemotePatchSourceFactory.DEFAULT_REPO_PATH,
            httpClient,
        )
        return PatchRepository(remote)
    }

    /** Reloads sources after settings were imported, dropping cached repositories. */
    suspend fun reloadFromConfig() {
        repositories.clear()
        cachedActiveRepo = null
        cachedActiveSource = null
        initialize()
        _sourceVersion.value++
        Logger.info("Reloaded patch sources from configuration")
    }

    /** Returns cached or newly created [PatchRepository] for [source], or null if local or invalid JSON URL. */
    fun getRepositoryForSource(source: PatchSource): PatchRepository? {
        if (source.type == PatchSourceType.LOCAL) return null
        repositories[source.id]?.let { return it }

        val remote = if (!source.url.isNullOrBlank()) {
            RemotePatchSourceFactory.from(source.url, httpClient)
        } else null

        val finalRemote = remote ?: run {
            if (source.type == PatchSourceType.JSON) {
                Logger.warn("Invalid or missing URL for JSON patch source '${source.name}' (id=${source.id})")
                return null
            }
            // Map source type to engine provider enum; default source uses GitHub.
            val provider = when (source.type) {
                PatchSourceType.GITLAB -> PatchProvider.GITLAB
                PatchSourceType.CODEBERG -> PatchProvider.CODEBERG
                else -> PatchProvider.GITHUB
            }
            RemotePatchSourceFactory.build(
                provider,
                RemotePatchSourceFactory.DEFAULT_REPO_PATH,
                httpClient,
            )
        }
        Logger.info("Creating PatchRepository for source '${source.name}' (repo=${finalRemote.repoPath}, provider=${finalRemote.provider})")
        return PatchRepository(finalRemote).also { repositories[source.id] = it }
    }

    /** Returns active patch source configuration. */
    suspend fun getActiveSource(): PatchSource {
        return configRepository.getActivePatchSource()
    }

    /** Trusts [newKey] for [sourceId], invalidates refused release cache, and notifies observers. */
    fun trustNewSigningKey(sourceId: String, newKey: String?) {
        val source = _allSources.value.firstOrNull { it.id == sourceId } ?: return
        val repo = getRepositoryForSource(source) ?: return
        repo.trustSigningKey(newKey)
        _sourceVersion.value++
        Logger.info("Trusted new signing key for source '${source.name}' (id=$sourceId, key=$newKey)")
    }

    /** Clears cached repository data and notifies observers. */
    fun notifyCacheCleared() {
        cachedActiveRepo?.clearCache()
        _sourceVersion.value++
    }

    /** Returns snapshot of currently enabled patch sources across all modes. */
    fun getEnabledSourcesSync(): List<PatchSource> = cachedEnabledSources

    /** Pairs each enabled source with its corresponding [PatchRepository], or null if local. */
    fun getEnabledRepositories(): List<Pair<PatchSource, PatchRepository?>> =
        getEnabledSourcesSync().map { it to getRepositoryForSource(it) }

    /** Toggles enablement of a patch source and notifies observers. */
    suspend fun setSourceEnabled(id: String, enabled: Boolean) {
        configRepository.setPatchSourceEnabled(id, enabled)
        refreshEnabledSources()
        _sourceVersion.value++
        Logger.info("Source '$id' enabled=$enabled. Enabled now: ${cachedEnabledSources.joinToString { it.name }}")
    }

    /** Adds a new patch source at [index] (end when null), skipping exact duplicates. */
    suspend fun addSource(source: PatchSource, index: Int? = null) {
        val existing = configRepository.loadConfig().patchSource
        val duplicate = existing.any { (val id, val url, val filePath) ->
            id == source.id ||
                (source.url != null && url.equals(source.url, ignoreCase = true)) ||
                (source.filePath != null && filePath == source.filePath)
        }
        if (duplicate) {
            Logger.info("Skipping duplicate patch source '${source.name}'")
            return
        }
        configRepository.addPatchSource(source, index)
        refreshEnabledSources()
        _sourceVersion.value++
    }

    /** Removes a patch source by ID and clears its cached repository. */
    suspend fun removeSource(id: String) {
        configRepository.removePatchSource(id)
        repositories.remove(id)
        refreshEnabledSources()
        _sourceVersion.value++
    }

    /** Persists reordered patch source IDs and updates active snapshot. */
    suspend fun reorderSources(orderedIds: List<String>) {
        configRepository.reorderPatchSources(orderedIds)
        refreshEnabledSources()
        _sourceVersion.value++
    }

    /** Updates patch source configuration, dropping its cached repository when the URL or type changes. */
    suspend fun updateSource(updated: PatchSource) {
        val previous = _allSources.value.firstOrNull { it.id == updated.id }
        configRepository.updatePatchSource(updated)
        if (previous == null || previous.type != updated.type || previous.url != updated.url) {
            repositories.remove(updated.id)
        }
        if (cachedActiveSource?.id == updated.id) {
            cachedActiveSource = updated
            cachedActiveRepo = getRepositoryForSource(updated)
        }
        refreshEnabledSources()
        _sourceVersion.value++
    }

    /** Syncs the official source name from the bundle manifest if different. */
    suspend fun syncSourceNameIfChanged(sourceId: String, newName: String) {
        val current = _allSources.value.firstOrNull { it.id == sourceId } ?: return
        if (current.name != newName && newName.isNotBlank() && !PatchSourceNaming.isRawOrCorruptedName(newName)) {
            Logger.info("Syncing patch source '${current.name}' (id=$sourceId) name from manifest -> '$newName'")
            configRepository.updatePatchSource(current.copy(name = newName))
            refreshEnabledSources()
            _sourceVersion.value++
        }
    }

    private suspend fun refreshEnabledSources() {
        val all = configRepository.loadConfig().patchSource
        val enabled = all.filter { it.enabled }
        cachedEnabledSources = enabled
        _allSources.value = all
    }
}
