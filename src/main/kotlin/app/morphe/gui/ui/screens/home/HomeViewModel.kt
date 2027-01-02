/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.morphe.engine.MorpheConstants
import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchEngine
import app.morphe.engine.PatchedAppStore
import app.morphe.engine.UpdateInfo
import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.model.VersionResolution
import app.morphe.engine.model.VersionStatus
import app.morphe.engine.model.forBuildIn
import app.morphe.engine.patches.PatchCache
import app.morphe.engine.patches.PatchRepository
import app.morphe.engine.patches.PatchResolver
import app.morphe.engine.patches.SupportedAppCatalog
import app.morphe.engine.patches.resolveVersionStatus
import app.morphe.engine.readableMessage
import app.morphe.engine.util.AdbException
import app.morphe.engine.util.AdbManager
import app.morphe.engine.util.KeystoreService
import app.morphe.engine.util.Logger
import app.morphe.engine.util.PatchSourceHeaders
import app.morphe.engine.util.installPatchedApk
import app.morphe.engine.util.isNewerVersion
import app.morphe.engine.util.linkTargets
import app.morphe.gui.batch.BatchPatchCoordinator
import app.morphe.gui.batch.BatchTarget
import app.morphe.gui.data.model.FollowMode
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.SourceVersionPref
import app.morphe.gui.data.repository.ActiveMode
import app.morphe.gui.data.repository.ChangelogRepository
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.ui.components.SourceUpdateBannerState
import app.morphe.gui.ui.components.SourceUpdateStatus
import app.morphe.gui.ui.components.sources.SourceSortMode
import app.morphe.gui.ui.screens.home.components.AppListFilter
import app.morphe.gui.ui.screens.home.components.HomeAppSortMode
import app.morphe.gui.ui.screens.patches.architecturesToKeep
import app.morphe.gui.ui.screens.patches.computeStripLibsStatus
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.ChangelogParser
import app.morphe.gui.util.ChangelogSubject
import app.morphe.gui.util.ChecksumStatus
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.EnabledSourcesLoader
import app.morphe.gui.util.PatchException
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.gui.util.SourceSnapshots
import app.morphe.gui.util.followChannelPref
import app.morphe.gui.util.getUserMessage
import app.morphe.gui.util.humanizePatchLoadError
import app.morphe.gui.util.logIfFailed
import app.morphe.gui.util.patchSourceHeaders
import app.morphe.gui.util.withFailuresOf
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.patch.FormFactor
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

class HomeViewModel(
    private val patchSourceManager: PatchSourceManager,
    private val configRepository: ConfigRepository,
    private val updateCheckRepository: UpdateCheckRepository,
    private val patchedAppStore: PatchedAppStore,
    private val changelogRepository: ChangelogRepository,
    private val adbManager: AdbManager = AdbManager(),
    private val engineConfigRepository: EngineConfigRepository = EngineConfigRepository.shared,
    private val keystoreService: KeystoreService = KeystoreService.shared,
    private val batchPatchCoordinator: BatchPatchCoordinator,
    private val apkDownloads: ApkDownloadCoordinator,
) : ViewModel() {

    private var patchRepository: PatchRepository = patchSourceManager.getActiveRepositorySync()
    private var localPatchFilePath: String? = patchSourceManager.getLocalFilePath()
    private var isDefaultSource: Boolean = patchSourceManager.isDefaultSource()

    private val _uiState = MutableStateFlow(HomeUiState(isDefaultSource = isDefaultSource))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _navigateToBatch = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navigateToBatch: SharedFlow<Unit> = _navigateToBatch.asSharedFlow()

    // Cached patches and supported apps
    private var cachedPatches: List<PatchMetadata> = emptyList()
    private var cachedPatchesFile: File? = null
    /** All resolved patch files across enabled sources. */
    private var cachedAllPatchFiles: List<File> = emptyList()
    private var loadJob: Job? = null
    private var sourceUpdateDismissJob: Job? = null

    fun getAllResolvedPatchFiles(): List<File> =
        cachedAllPatchFiles.takeIf { it.isNotEmpty() }
            ?: listOfNotNull(cachedPatchesFile)

    /** Display names for each resolved patch file, ordered matching [getAllResolvedPatchFiles]. */
    fun getAllResolvedPatchSourceNames(): List<String> {
        val allSources = patchSourceManager.allSources.value
        val fromResult = cachedSourcesResult
            ?.resolved
            ?.filter { it.patchFile != null }
            ?.map { (val source, val patchFile) -> PatchSourceNaming.resolveSourceName(file = patchFile, candidateName = source.name, sources = allSources) }
        if (!fromResult.isNullOrEmpty()) return fromResult

        val files = getAllResolvedPatchFiles()
        return files.map { f ->
            PatchSourceNaming.resolveSourceName(file = f, sources = allSources)
        }
    }

    /** Creates a [PatchEngine.Config] for simple patch mode with curated defaults. */
    suspend fun createSimplePatchConfig(
        apkInfo: ApkInfo,
        selectedSourceName: String? = null,
        allowIncompatible: Boolean = false,
    ): PatchEngine.Config {
        val inputFile = File(apkInfo.filePath)
        val engineConfigData = engineConfigRepository.loadConfig()
        val relevantSourceIds = cachedSourcesResult?.patchesBySource?.entries
            ?.filter { [srcId, patches] ->
                val matchesPkg = patches.any { p -> p.compatiblePackages.any { it.name == apkInfo.packageName } }
                if (selectedSourceName != null) {
                    val src = cachedSourcesResult?.resolved?.firstOrNull { it.source.id == srcId }?.source
                    matchesPkg && src?.name.equals(selectedSourceName, ignoreCase = true)
                } else {
                    matchesPkg
                }
            }
            ?.map { it.key }
            ?.toSet()

        val relevantResolved = if (!relevantSourceIds.isNullOrEmpty()) {
            cachedSourcesResult?.resolved?.filter { (val source, val patchFile) -> source.id in relevantSourceIds && patchFile != null }
        } else {
            null
        }

        val patchFiles = if (!relevantResolved.isNullOrEmpty()) {
            relevantResolved.mapNotNull { it.patchFile }
        } else {
            getAllResolvedPatchFiles()
        }
        val primaryPatchFile = patchFiles.firstOrNull() ?: cachedPatchesFile ?: inputFile
        val outputBaseDir = engineConfigData.resolvedDefaultOutputDirectory()
            ?: OriginalApkStore.shared.outputBaseFor(inputFile)

        val resolvedSources = if (!relevantResolved.isNullOrEmpty()) {
            relevantResolved
        } else {
            cachedSourcesResult?.resolved?.filter { it.patchFile != null }
        }
        val allSources = patchSourceManager.allSources.value
        val sourcesSnapshot = withContext(Dispatchers.IO) {
            if (!resolvedSources.isNullOrEmpty()) {
                resolvedSources.map { (val source, val patchFile, val resolvedVersion) ->
                    val resolvedName = PatchSourceNaming.resolveSourceName(
                        file = patchFile,
                        candidateName = source.name,
                        sources = allSources
                    )
                    PatchedAppRecord.PatchedSourceSnapshot(
                        sourceId = source.id,
                        sourceName = resolvedName,
                        version = resolvedVersion
                            ?: patchFile?.name?.let { ApkOutputNaming.extractPatchesVersion(it) }
                            ?: "unknown",
                    )
                }
            } else {
                patchFiles.map { f ->
                    val resolvedName = PatchSourceNaming.resolveSourceName(file = f, sources = allSources)
                    val matchingSource = allSources.firstOrNull { it.name.equals(resolvedName, ignoreCase = true) }
                    PatchedAppRecord.PatchedSourceSnapshot(
                        sourceId = matchingSource?.id ?: resolvedName,
                        sourceName = resolvedName,
                        version = ApkOutputNaming.extractPatchesVersion(f.name) ?: "unknown",
                    )
                }
            }
        }

        // Kept apart by source, as each source is narrowed to the build by its own form factors
        val patchesBySource = cachedSourcesResult?.patchesBySource
        val availableSources = when {
            patchesBySource == null -> listOf(cachedPatches)
            relevantSourceIds.isNullOrEmpty() -> patchesBySource.values
            else -> patchesBySource.filterKeys { it in relevantSourceIds }.values
        }

        val buildPatches = withContext(Dispatchers.IO) {
            availableSources.forBuildIn(apkInfo.packageName, inputFile).flatten()
        }
        val candidatePatches = if (allowIncompatible) {
            buildPatches.filter { it.isUniversal || it.isCompatibleWith(apkInfo.packageName) }
        } else {
            val matchingVersion = buildPatches.filter {
                it.isUniversal || it.isCompatibleWith(apkInfo.packageName, apkInfo.versionName)
            }
            matchingVersion.ifEmpty {
                buildPatches.filter { it.isUniversal || it.isCompatibleWith(apkInfo.packageName) }
            }
        }

        val defaultPatches = candidatePatches.filter { it.isEnabled }.map { it.name }.toSet()

        return PatchEngine.Config(
            inputApk = inputFile,
            outputBaseDir = outputBaseDir,
            outputNameFormat = engineConfigData.outputNameFormat(),
            namingPatchesFile = primaryPatchFile,
            patchFiles = patchFiles,
            enabledPatches = defaultPatches,
            disabledPatches = emptySet(),
            exclusiveMode = false,
            forceCompatibility = true,
            architecturesToKeep = computeStripLibsStatus(apkInfo.architectures, engineConfigData.keepArchitectures)
                .architecturesToKeep(),
            failOnError = true,
            disablePurge = !engineConfigData.autoCleanupTempFiles,
            keystoreDetails = engineConfigData.toKeyStoreDetails(),
            recordHistory = true,
            saveOriginalApk = engineConfigData.saveOriginalApkMode(),
            appDisplayName = apkInfo.appName,
            historyMetadata = PatchEngine.HistoryMetadata(
                originalPackageName = apkInfo.packageName,
                displayName = apkInfo.appName,
                appVersion = apkInfo.versionName,
                formFactor = apkInfo.formFactor,
                sourcesSnapshot = sourcesSnapshot,
            ),
        )
    }

    /** Builds a simple-mode repatch [PatchEngine.Config] using the source's default patches rather than the record's prior selection. */
    suspend fun createSimpleRepatchConfig(
        record: PatchedAppRecord,
        apkPath: String,
        patchFiles: List<File>,
        chosenSourceName: String? = null,
    ): PatchEngine.Config {
        val inputFile = File(apkPath)
        val engineConfigData = engineConfigRepository.loadConfig()
        val apkArchitectures = withContext(Dispatchers.IO) { ApkInspector.extractArchitectures(inputFile).toList() }
        val primaryPatchFile = patchFiles.firstOrNull() ?: cachedPatchesFile ?: inputFile
        val outputBaseDir = engineConfigData.resolvedDefaultOutputDirectory()
            ?: OriginalApkStore.shared.outputBaseFor(inputFile)

        val allSources = patchSourceManager.allSources.value
        val sourcesSnapshot = withContext(Dispatchers.IO) {
            patchFiles.map { f ->
                val resolvedName = PatchSourceNaming.resolveSourceName(
                    file = f,
                    candidateName = chosenSourceName,
                    sources = allSources
                )
                val matchingSrc = allSources.firstOrNull { it.name.equals(resolvedName, ignoreCase = true) }
                val matching = record.sourcesSnapshot.firstOrNull {
                    PatchSourceNaming.sanitize(it.sourceName, allSources).equals(resolvedName, ignoreCase = true)
                }
                PatchedAppRecord.PatchedSourceSnapshot(
                    sourceId = matching?.sourceId ?: matchingSrc?.id ?: resolvedName,
                    sourceName = resolvedName,
                    version = ApkOutputNaming.extractPatchesVersion(f.name) ?: matching?.version ?: "unknown",
                )
            }.ifEmpty {
                record.sourcesSnapshot.map {
                    it.copy(sourceName = PatchSourceNaming.sanitize(it.sourceName, allSources))
                }
            }
        }

        val targetSourceId = chosenSourceName?.let { name ->
            allSources.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
        }
        val patchesBySource = cachedSourcesResult?.patchesBySource
        val candidateSources = when {
            patchesBySource == null -> listOf(cachedPatches)
            targetSourceId != null ->
                listOfNotNull(patchesBySource[targetSourceId]).ifEmpty { patchesBySource.values }
            else -> patchesBySource.values
        }
        val buildPatches = withContext(Dispatchers.IO) {
            candidateSources.forBuildIn(record.packageName, inputFile).flatten()
        }
        val compatibleWithVersion = buildPatches.filter { patch ->
            patch.isCompatibleWith(record.packageName, record.apkVersion) && patch.isEnabled
        }
        val resolvedPatches = compatibleWithVersion.ifEmpty {
            buildPatches.filter { patch ->
                (patch.isUniversal || patch.isCompatibleWith(record.packageName)) && patch.isEnabled
            }
        }
        val defaultPatches = resolvedPatches.map { it.name }.toSet()

        return PatchEngine.Config(
            inputApk = inputFile,
            outputBaseDir = outputBaseDir,
            outputNameFormat = engineConfigData.outputNameFormat(),
            namingPatchesFile = primaryPatchFile,
            patchFiles = patchFiles,
            enabledPatches = defaultPatches,
            disabledPatches = emptySet(),
            exclusiveMode = false,
            forceCompatibility = true,
            architecturesToKeep = computeStripLibsStatus(apkArchitectures, engineConfigData.keepArchitectures)
                .architecturesToKeep(),
            failOnError = true,
            disablePurge = !engineConfigData.autoCleanupTempFiles,
            keystoreDetails = engineConfigData.toKeyStoreDetails(),
            recordHistory = true,
            saveOriginalApk = engineConfigData.saveOriginalApkMode(),
            appDisplayName = record.displayName,
            historyMetadata = PatchEngine.HistoryMetadata(
                originalPackageName = record.packageName,
                displayName = record.displayName,
                appVersion = record.apkVersion,
                formFactor = _uiState.value.supportedApps
                    .firstOrNull { it.packageName == record.packageName }
                    ?.formFactor
                    ?: record.formFactor,
                sourcesSnapshot = sourcesSnapshot,
            ),
        )
    }

    /** Re-checks for updates; called after settings channel changes. */
    fun refreshUpdateCheck() {
        Logger.info("HomeVM: refreshUpdateCheck() called")
        viewModelScope.launch {
            updateCheckRepository.clearCache()
            val info = updateCheckRepository.getUpdateInfo()
            val dismissed = configRepository.loadConfig().dismissedUpdateVersion
            Logger.info("HomeVM: refresh result, info=${info?.latestVersion}, dismissed=$dismissed")
            _uiState.value = _uiState.value.copy(
                updateInfo = info,
                dismissedUpdateVersion = dismissed,
                updateBannerSessionDismissed = false,
            )
        }
    }

    /** Dismisses the update banner for the current session. */
    fun dismissUpdateForSession() {
        _uiState.value = _uiState.value.copy(updateBannerSessionDismissed = true)
    }

    /** Persistently dismisses the multi-source intro hint. */
    fun dismissMultiSourceHint() {
        _uiState.value = _uiState.value.copy(showMultiSourceHint = false)
        viewModelScope.launch {
            configRepository.setMultiSourceHintDismissed()
        }
    }

    /** Dismisses the source update progress, completion, or partial-failure banner. */
    fun dismissSourceUpdateBanner() {
        sourceUpdateDismissJob?.cancel()
        if (_uiState.value.sourceUpdateBanner.status == SourceUpdateStatus.PartialFailure) {
            sourcesFailedBannerDismissed = true
        }
        _uiState.update {
            it.copy(sourceUpdateBanner = it.sourceUpdateBanner.copy(visible = false))
        }
    }

    // Tracks the dismissed failure set; resets when the set of failed sources changes.
    private var lastFailedSourceIds: Set<String> = emptySet()
    private var sourcesFailedBannerDismissed: Boolean = false

    /** Installs the existing output APK for [packageName] onto the selected device. */
    fun installPatchedApp(packageName: String) {
        val record = patchedRecordsByPackage[packageName] ?: return
        val device = DeviceMonitor.state.value.selectedDevice ?: return
        if (!device.isReady || _uiState.value.installingPackage != null) return
        _uiState.value = _uiState.value.copy(installingPackage = packageName)
        viewModelScope.launch {
            val engineConfig = engineConfigRepository.loadConfig()
            val result = adbManager.installPatchedApk(record.outputApkPath, device.id, engineConfig, links = record.linkTargets)
            AppNotifier.installFinished(record.displayName, device.displayName, result.isSuccess)

            val installError = result.exceptionOrNull()?.let {
                (it as? AdbException)?.getUserMessage() ?: getString(Res.string.home_install_failed, it.message ?: "")
            } ?: _uiState.value.error
            _uiState.value = _uiState.value.copy(
                installingPackage = null,
                error = installError,
            )
            refreshDeviceInfo()
        }
    }

    /**
     * Uninstalls the patched app for [packageName] from the selected device.
     * When [alsoForget] is true, deletes its history record as well, and with [deleteOriginal] its
     * kept original APK, both only once the uninstall succeeded.
     */
    fun uninstallPatchedApp(packageName: String, alsoForget: Boolean, deleteOriginal: Boolean = false) {
        val record = patchedRecordsByPackage[packageName] ?: return
        val device = DeviceMonitor.state.value.selectedDevice ?: return
        if (!device.isReady || _uiState.value.uninstallingPackage != null) return
        _uiState.value = _uiState.value.copy(uninstallingPackage = packageName)
        viewModelScope.launch {
            val result = adbManager.uninstallApk(record.installedPackageName, device.id)
            if (result.isSuccess && alsoForget) {
                patchedAppStore.delete(packageName)
            }
            if (result.isSuccess && deleteOriginal) deleteKeptOriginal(record)
            val uninstallError = result.exceptionOrNull()?.let {
                (it as? AdbException)?.getUserMessage() ?: getString(Res.string.home_uninstall_failed, it.message ?: "")
            } ?: _uiState.value.error
            _uiState.value = _uiState.value.copy(
                uninstallingPackage = null,
                error = uninstallError,
            )
            refreshDeviceInfo()
        }
    }

    fun setSortMode(mode: HomeAppSortMode) {
        if (_uiState.value.sortMode == mode) return
        _uiState.value = _uiState.value.copy(sortMode = mode)
        viewModelScope.launch { configRepository.setHomeAppSortMode(mode.name) }
    }

    fun setSourceSortMode(mode: SourceSortMode) {
        if (_uiState.value.sourceSortMode == mode) return
        _uiState.value = _uiState.value.copy(sourceSortMode = mode)
        viewModelScope.launch { configRepository.setSourceSortMode(mode.name) }
    }

    /** Switches the home apps tab and persists the preference. */
    fun setAppListFilter(filter: AppListFilter) {
        if (_uiState.value.appListFilter == filter) return
        _uiState.value = _uiState.value.copy(appListFilter = filter)
    }

    fun pinAppListFilter(filter: AppListFilter) {
        if (filter == AppListFilter.HIDDEN || _uiState.value.pinnedAppListFilter == filter) return
        _uiState.value = _uiState.value.copy(pinnedAppListFilter = filter)
        viewModelScope.launch { configRepository.setHomeAppListFilter(filter.name) }
    }

    /** Hides [packageNames] globally from the home apps catalog. */
    fun hidePackages(packageNames: Collection<String>) {
        val clean = packageNames.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(hiddenPackages = it.hiddenPackages + clean) }
        viewModelScope.launch { configRepository.hidePackages(clean) }
    }

    /** Restores [packageNames] to the home apps catalog. */
    fun unhidePackages(packageNames: Collection<String>) {
        val clean = packageNames.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val updated = state.hiddenPackages - clean
            val catalogPackages = buildSet {
                state.supportedApps.forEach { add(it.packageName) }
                state.patchedRecords.forEach { add(it.packageName) }
            }
            val anyCatalogHidden = updated.any { it in catalogPackages }
            val nextFilter = if (state.appListFilter == AppListFilter.HIDDEN && !anyCatalogHidden) {
                AppListFilter.ALL
            } else {
                state.appListFilter
            }
            state.copy(hiddenPackages = updated, appListFilter = nextFilter)
        }
        viewModelScope.launch { configRepository.unhidePackages(clean) }
    }

    /** Restores all globally hidden apps to the home apps catalog. */
    fun unhideAllPackages() {
        if (_uiState.value.hiddenPackages.isEmpty()) return
        _uiState.update { state ->
            val nextFilter = if (state.appListFilter == AppListFilter.HIDDEN) AppListFilter.ALL else state.appListFilter
            state.copy(hiddenPackages = emptySet(), appListFilter = nextFilter)
        }
        viewModelScope.launch { configRepository.unhideAllPackages() }
    }

    /** Toggles grouping the home apps grid by primary patch source and persists the preference. */
    fun setGroupBySource(enabled: Boolean) {
        if (_uiState.value.groupBySource == enabled) return
        _uiState.value = _uiState.value.copy(groupBySource = enabled)
        viewModelScope.launch { configRepository.setHomeGroupBySource(enabled) }
    }

    /** Remembers the preferred patch source for a package in Simple mode. */
    fun setPreferredPatchSource(packageName: String, sourceName: String) {
        val currentMap = _uiState.value.preferredPatchSourceByPackage
        if (currentMap[packageName] == sourceName) return
        _uiState.value = _uiState.value.copy(
            preferredPatchSourceByPackage = currentMap + (packageName to sourceName)
        )
        viewModelScope.launch {
            configRepository.setPreferredPatchSource(packageName, sourceName)
        }
    }

    /** Switches the active top-level page between Sources and Apps. */
    fun selectPage(page: HomePage) {
        if (_uiState.value.selectedPage == page) return
        _uiState.value = _uiState.value.copy(selectedPage = page)
    }

    /** Persistently dismisses the update banner for the current version. */
    fun dismissUpdateForVersion() {
        val target = _uiState.value.updateInfo?.latestVersion ?: return
        _uiState.value = _uiState.value.copy(dismissedUpdateVersion = target)
        viewModelScope.launch {
            configRepository.setDismissedUpdateVersion(target)
        }
    }

    // Tracks the last loaded version to avoid unnecessary reloads.
    private var lastLoadedVersion: String? = null
    // Pinned version snapshot from the last load used to detect version preference changes.
    private var lastLoadedVersionsBySource: Map<String, SourceVersionPref> = emptyMap()
    // What each enabled source was last resolved from, to tell which sources a reload changes.
    private var lastResolveKeys: Map<String, List<Any?>> = emptyMap()

    /** Loads patches from all enabled sources and aggregates their supported apps. */
    private fun loadPatchesAndSupportedApps(
        forceRefresh: Boolean = false,
        forceSourceIds: Set<String> = emptySet(),
        showUpdateBanner: Boolean = false,
    ) {
        loadJob?.cancel()
        sourceUpdateDismissJob?.cancel()
        loadJob = viewModelScope.launch {
            // Replaces the last load's sources, or their cards would show as reloading until the new ones are known.
            _uiState.update { it.copy(isLoadingPatches = true, reloadingSourceIds = forceSourceIds, patchLoadError = null) }

            try {
                val enabled = patchSourceManager.getEnabledRepositories()
                if (enabled.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoadingPatches = false,
                            patchLoadError = getString(Res.string.home_no_sources_enabled),
                            sourceUpdateBanner = it.sourceUpdateBanner.copy(visible = false),
                        )
                    }
                    return@launch
                }

                val saved = configRepository.getSourceVersionPrefs()
                lastLoadedVersionsBySource = saved
                val prefs = if (patchSourceManager.activeMode.value == ActiveMode.SIMPLE) {
                    saved.followingChannels(enabled.map { it.first })
                } else {
                    saved
                }
                // Only sources whose inputs changed show as reloading; the others keep their data.
                val resolveKeys = enabled.associate { [source, _] ->
                    source.id to listOf(source.type, source.url, source.filePath, source.usePreRelease, prefs[source.id])
                }
                val reloadingIds = if (forceRefresh) resolveKeys.keys
                    else resolveKeys.filter { [id, key] -> lastResolveKeys[id] != key || id in forceSourceIds }.keys
                val showBanner = showUpdateBanner || reloadingIds.isNotEmpty()
                _uiState.update {
                    it.copy(
                        reloadingSourceIds = reloadingIds,
                        sourceUpdateBanner = if (showBanner) {
                            SourceUpdateBannerState(
                                visible = true,
                                status = SourceUpdateStatus.Updating,
                                completed = 0,
                                total = enabled.size,
                                activeSource = enabled.firstOrNull()?.first,
                            )
                        } else {
                            it.sourceUpdateBanner
                        },
                    )
                }
                val snapshotKeys = resolveKeys.mapValues { it.value.toString() }
                withContext(Dispatchers.IO) { SourceSnapshots.read(enabled, snapshotKeys) }
                    .takeIf { it.unionPatches.isNotEmpty() }
                    ?.let {
                        val refreshed = if (forceRefresh) resolveKeys.keys else forceSourceIds
                        // Failed sources have no snapshot; preserve their prior errors unless refreshed or reconfigured.
                        val unchanged = enabled.filter { [source, _] ->
                            source.id !in refreshed && source.id !in it.patchesBySource &&
                                lastResolveKeys[source.id] == resolveKeys[source.id]
                        }
                        val shown = it.withFailuresOf(cachedSourcesResult, unchanged)
                        showSnapshot(
                            shown,
                            reloadingIds = buildSet {
                                addAll(resolveKeys.keys)
                                removeAll(shown.resolved.map { (val source) -> source.id }.toSet())
                                addAll(refreshed)
                            },
                        )
                    }
                val result = EnabledSourcesLoader.loadAll(
                    enabled = enabled,
                    prefsBySource = prefs,
                    excludedMppPatterns = engineConfigRepository.loadConfig().excludedMppPatterns,
                    forceRefresh = forceRefresh,
                    forceRefreshIds = forceSourceIds,
                    onSourceProgress = if (showBanner) {
                        { (val completed, val total, val activeSource, val downloadFraction) ->
                            _uiState.update { state ->
                                state.copy(
                                    sourceUpdateBanner = SourceUpdateBannerState(
                                        // Keep dismissed if the user closed the banner.
                                        visible = state.sourceUpdateBanner.visible,
                                        status = SourceUpdateStatus.Updating,
                                        completed = completed,
                                        total = total,
                                        activeSource = activeSource ?: state.sourceUpdateBanner.activeSource,
                                        downloadFraction = downloadFraction,
                                    )
                                )
                            }
                        }
                    } else {
                        null
                    },
                )

                if (!result.anyLoaded) {
                    result.logIfFailed()
                    val firstThrowable = result.loaded.perSource.firstNotNullOfOrNull { it.error }
                    val firstError = result.resolved.firstNotNullOfOrNull { it.getUserErrorMessage() }
                        ?: firstThrowable?.let { humanizePatchLoadError(it) }
                        ?: getString(Res.string.error_could_not_load_patches)
                    val friendlyError = if (firstError.contains("zip", ignoreCase = true) || firstError.contains("END header", ignoreCase = true)) {
                        getString(Res.string.home_patch_file_corrupted)
                    } else {
                        firstError
                    }
                    result.loaded.perSource.filter { !it.isSuccess }.forEach { (val sourceName, val error) ->
                        if (error != null) {
                            Logger.error("Patch source '$sourceName' failed to load", error)
                        }
                    }
                    // Retain snapshot so source management sheet displays failure state.
                    cachedSourcesResult = result
                    patchSourceManager.updateLatestSnapshot(result)
                    lastResolveKeys = resolveKeys
                    viewModelScope.launch(Dispatchers.IO) { SourceSnapshots.write(result, snapshotKeys) }
                    _uiState.update {
                        it.copy(
                            isLoadingPatches = false,
                            patchLoadError = friendlyError,
                            sourceUpdateBanner = it.sourceUpdateBanner.copy(visible = false),
                        )
                    }
                    return@launch
                }

                cachedPatches = result.unionPatches
                // Cache first resolved file for legacy single-file consumers.
                val firstResolved = result.resolved.firstOrNull { it.patchFile != null }
                cachedPatchesFile = firstResolved?.patchFile
                cachedAllPatchFiles = result.resolved.mapNotNull { it.patchFile }
                lastLoadedVersion = firstResolved?.resolvedVersion
                cachedSourcesResult = result
                patchSourceManager.updateLatestSnapshot(result)
                lastResolveKeys = resolveKeys
                viewModelScope.launch(Dispatchers.IO) { SourceSnapshots.write(result, snapshotKeys) }

                for ((source, patchFile) in result.resolved) {
                    if (patchFile != null && !PatchSourceNaming.isRawOrCorruptedName(source.name)) {
                        patchSourceManager.syncSourceNameIfChanged(source.id, source.name)
                    }
                }

                val (supportedApps, patchedStates, patchedRecords, updateInfoByPackage) = buildCatalog(result.unionPatches)

                Logger.info(
                    "Loaded ${supportedApps.size} supported apps from " +
                            "${result.resolved.count { it.patchFile != null }} source(s): " +
                            supportedApps.map { it.displayName }
                )

                // Consider offline only when all resolved sources used cache fallback.
                val resolvedSources = result.resolved.filter { it.patchFile != null }
                val isOffline = resolvedSources.isNotEmpty() && resolvedSources.all { it.isOffline }
                val displayVersion = firstResolved?.resolvedVersion
                val sourceName = sourceLabel(result)

                latestResolvedApps = null // Invalidate eager-resolved apps cache

                // Track failed source IDs across resolve and load phases for error banner.
                val failedSourceIds = buildSet {
                    result.resolved.forEach { (val source, val error) -> if (error != null) add(source.id) }
                    result.loaded.perSource.forEach { if (!it.isSuccess) add(it.sourceId) }
                }
                if (failedSourceIds.isNotEmpty()) {
                    // Log failure details for troubleshooting.
                    val details = buildList {
                        result.resolved.forEach { (val source, val error) -> error?.let { add("${source.name}: $it") } }
                        result.loaded.perSource.forEach { s ->
                            if (!s.isSuccess) {
                                val err = s.error
                                add("${s.sourceName}: ${err?.readableMessage() ?: "failed to load"}")
                                if (err != null) {
                                    Logger.error("Patch source '${s.sourceName}' failed to load", err)
                                }
                            }
                        }
                    }
                    Logger.warn("Some patch sources failed to load, ${details.joinToString("; ")}")
                }
                if (failedSourceIds != lastFailedSourceIds) {
                    sourcesFailedBannerDismissed = false
                    lastFailedSourceIds = failedSourceIds
                }

                val showSuccessBanner = showBanner && !isOffline && failedSourceIds.isEmpty()
                _uiState.update { state ->
                    state.copy(
                        isLoadingPatches = false,
                        isOffline = isOffline,
                        supportedApps = supportedApps,
                        patchedStates = patchedStates,
                        patchedRecords = patchedRecords,
                        updateInfoByPackage = updateInfoByPackage,
                        patchesVersion = displayVersion,
                        patchesChannel = firstResolved?.channel,
                        patchSourceName = sourceName,
                        patchLoadError = null,
                        failedSourceIds = failedSourceIds,
                        sourceUpdateBanner = resolvedSourceUpdateBanner(
                            current = state.sourceUpdateBanner,
                            totalSources = enabled.size,
                            failedCount = failedSourceIds.size,
                            isOffline = isOffline,
                            failureDismissed = sourcesFailedBannerDismissed,
                            showSuccess = showBanner,
                        ),
                    )
                }
                if (showSuccessBanner) {
                    sourceUpdateDismissJob?.cancel()
                    sourceUpdateDismissJob = viewModelScope.launch {
                        delay(3.seconds)
                        _uiState.update {
                            it.copy(sourceUpdateBanner = it.sourceUpdateBanner.copy(visible = false))
                        }
                    }
                }
                refreshDeviceInfo() // Refresh device layer after records load
                refreshUpdateBadges()
                reanalyzeSelectedApk()
                eagerlyResolveLatestApps() // Update info against latest patch versions
            } catch (e: CancellationException) {
                // Ignore normal coroutine cancellation so state is not overwritten.
                throw e
            } catch (e: Throwable) {
                // Catch Throwable (including LinkageError from newer patchers) to avoid hung loading.
                Logger.error("Failed to load patches and supported apps", e)
                _uiState.update {
                    it.copy(
                        isLoadingPatches = false,
                        patchLoadError = humanizePatchLoadError(e),
                        sourceUpdateBanner = it.sourceUpdateBanner.copy(visible = false),
                    )
                }
            }
        }
    }

    /** Displays a cached [SourceSnapshots] result immediately while [reloadingIds] refresh in the background. */
    private suspend fun showSnapshot(snapshot: EnabledSourcesLoader.Result, reloadingIds: Set<String>) {
        val first = snapshot.resolved.firstOrNull()
        cachedPatches = snapshot.unionPatches
        cachedPatchesFile = first?.patchFile
        cachedAllPatchFiles = snapshot.resolved.mapNotNull { it.patchFile }
        cachedSourcesResult = snapshot
        (val supportedApps, val patchedStates, val patchedRecords, val updateInfoByPackage) = buildCatalog(snapshot.unionPatches)
        val sourceName = sourceLabel(snapshot)
        Logger.info("Showing ${supportedApps.size} supported apps from the last load while sources refresh")
        _uiState.update {
            it.copy(
                isLoadingPatches = false,
                reloadingSourceIds = reloadingIds,
                supportedApps = supportedApps,
                patchedStates = patchedStates,
                patchedRecords = patchedRecords,
                updateInfoByPackage = updateInfoByPackage,
                patchesVersion = first?.resolvedVersion,
                patchesChannel = first?.channel,
                patchSourceName = sourceName,
            )
        }
        refreshDeviceInfo()
        refreshUpdateBadges()
    }

    /** Builds the app catalog and initial patched/update state without fetching changelogs. */
    private suspend fun buildCatalog(patches: List<PatchMetadata>): AppCatalogData = withContext(Dispatchers.IO) {
        val apps = SupportedAppCatalog.extractSupportedAppsFromMetadata(patches)
        val states = computePatchedStates(apps, readChangelogs = false)
        val records = sortedPatchedRecords()
        val updates = buildUpdateInfoMap(apps)
        AppCatalogData(apps, states, records, updates)
    }

    /** The header label for [result]: its source's name, or how many sources it loaded. */
    private suspend fun sourceLabel(result: EnabledSourcesLoader.Result): String =
        if (result.resolved.size == 1) {
            result.resolved.firstOrNull { it.patchFile != null }?.source?.name ?: patchSourceManager.getActiveSourceName()
        } else {
            val count = result.resolved.count { it.patchFile != null }
            getPluralString(Res.plurals.count_sources, count, count)
        }

    /** Last-loaded patched-app records keyed by package. */
    private var patchedRecordsByPackage: Map<String, PatchedAppRecord> = emptyMap()

    /** The patched-app record for [packageName], or null if never patched. */
    fun getPatchedRecord(packageName: String): PatchedAppRecord? =
        patchedRecordsByPackage[packageName]

    /** Computes patch and app-version freshness for [record] against current sources. */
    fun recallUpdateInfo(record: PatchedAppRecord): RecallUpdateInfo =
        recallUpdateInfo(record, _uiState.value.supportedApps)

    /** Precomputes update info for all patched records. */
    private fun buildUpdateInfoMap(apps: List<SupportedApp>): Map<String, RecallUpdateInfo> =
        patchedRecordsByPackage.values.associate { it.packageName to recallUpdateInfo(it, apps) }

    // Supported apps parsed from the latest patches to preview upgrade targets.
    private var latestResolvedApps: List<SupportedApp>? = null

    /** Background-resolves the latest patches to preview available app upgrades. */
    private fun eagerlyResolveLatestApps() {
        val anyBehind = cachedSourcesResult?.resolved?.any { (val patchFile, val resolvedVersion, val latestAvailableVersion) ->
            patchFile != null && resolvedVersion != null &&
                isNewerVersion(latestAvailableVersion ?: resolvedVersion, resolvedVersion)
        } == true
        if (!anyBehind || patchedRecordsByPackage.isEmpty()) return
        viewModelScope.launch {
            try {
                val enabled = patchSourceManager.getEnabledRepositories()
                val result = EnabledSourcesLoader.loadAll(enabled, emptyMap(), engineConfigRepository.loadConfig().excludedMppPatterns)
                val apps = withContext(Dispatchers.IO) {
                    SupportedAppCatalog.extractSupportedAppsFromMetadata(result.unionPatches)
                }
                latestResolvedApps = apps
                _uiState.update { it.copy(updateInfoByPackage = buildUpdateInfoMap(apps)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.error("Eager latest-patch resolve failed", e)
            }
        }
    }

    private fun recallUpdateInfo(
        record: PatchedAppRecord,
        apps: List<SupportedApp>,
    ): RecallUpdateInfo {
        val resolvedBySource = resolvedVersionBySource()
        val latestBySource = latestAvailableBySource()
        val changedSources = relevantSourceUpdates[record.packageName].orEmpty()
        val allSources = patchSourceManager.allSources.value
        val sources = record.sourcesSnapshot
            // Include only sources that provided patches for this record.
            .filter { snap ->
                val sel = record.patchSelectionByBundle[snap.sourceName]
                sel == null || sel.isNotEmpty()
            }
            .map { (val sourceId, val sourceName, val version) ->
                val matchingSrc = allSources.firstOrNull { it.id == sourceId }
                val cleanName = matchingSrc?.name ?: PatchSourceNaming.sanitize(sourceName, allSources)
                val latest = latestBySource[cleanName] ?: latestBySource[sourceName]
                RecallUpdateInfo.SourceUpdate(
                    name = cleanName,
                    usedVersion = version,
                    resolvedVersion = resolvedBySource[cleanName] ?: resolvedBySource[sourceName],
                    latestAvailableVersion = latest,
                    outdated = isNewerVersion(latest, version),
                    hasRelevantChanges = cleanName in changedSources || sourceName in changedSources,
                )
            }
        val deviceSdk = DeviceMonitor.state.value.deviceSdk
        val app = apps.find { it.packageName == record.packageName }?.forDevice(deviceSdk)
        val used = record.apkVersion
        val [suggested, channel] = suggestedAppVersion(app, used)
        val latestStable = app?.recommendedVersion
        // Check if the current version remains supported.
        val usedSupported = app?.recommendedVersion == null ||
            app.supportedVersions.any { it.equals(used, ignoreCase = true) } ||
            app.experimentalVersions.any { it.equals(used, ignoreCase = true) }
        return RecallUpdateInfo(
            sources = sources,
            appUsedVersion = used,
            appChannel = channel,
            appSuggestedVersion = suggested,
            appOutdated = isNewerVersion(suggested, used) && suggested?.let { app?.unmetMinSdk(it, deviceSdk) } == null,
            appUsedSupported = usedSupported,
            latestStableVersion = latestStable,
            stableUpdateAvailable = isNewerVersion(latestStable, used),
        )
    }

    /** Determines the suggested app version to target, preserving the release channel previously used. */
    private fun suggestedAppVersion(
        app: SupportedApp?,
        used: String,
    ): Pair<String?, RecallUpdateInfo.AppChannel> {
        if (app == null) return null to RecallUpdateInfo.AppChannel.UNKNOWN
        val latestStable = app.recommendedVersion
        val latestExperimental = app.latestExperimentalVersion
        // Compare against overall newest stable, since recommendedVersion may be capped for the device SDK.
        val newestStable = app.supportedVersions.firstOrNull()
        val onExperimental = app.experimentalVersions.any { it.equals(used, ignoreCase = true) } ||
            (newestStable != null && isNewerVersion(used, newestStable))
        return if (onExperimental) {
            (latestExperimental ?: latestStable) to RecallUpdateInfo.AppChannel.EXPERIMENTAL
        } else {
            (latestStable ?: latestExperimental) to RecallUpdateInfo.AppChannel.STABLE
        }
    }

    /** The kept original APK [record] was patched from, or null when it has none in the store. */
    fun keptOriginalOf(record: PatchedAppRecord): File? =
        File(record.inputApkPath).takeIf { OriginalApkStore.shared.contains(it) && it.isFile }

    /** Deletes the history record of [packageName], and with [deleteOriginal] its kept original APK too. */
    fun forgetPatchedApp(packageName: String, deleteOriginal: Boolean = false) {
        viewModelScope.launch {
            val record = patchedAppStore.get(packageName)
            patchedAppStore.delete(packageName)
            if (deleteOriginal && record != null) deleteKeptOriginal(record)
        }
    }

    private suspend fun deleteKeptOriginal(record: PatchedAppRecord) = withContext(Dispatchers.IO) {
        keptOriginalOf(record)?.let(OriginalApkStore.shared::delete)
    }

    /** Refreshes patched state and device status from cache without reloading patches. */
    private fun refreshPatchedState() {
        viewModelScope.launch {
            showPatchedState(readChangelogs = false)
            refreshDeviceInfo()
            refreshUpdateBadges()
        }
    }

    private var updateBadgesJob: Job? = null

    /** Recomputes update badges (fetching changelogs if needed) asynchronously so app display isn't blocked. */
    private fun refreshUpdateBadges() {
        updateBadgesJob?.cancel()
        updateBadgesJob = viewModelScope.launch { showPatchedState(readChangelogs = true) }
    }

    private suspend fun showPatchedState(readChangelogs: Boolean) {
        val states = withContext(Dispatchers.IO) { computePatchedStates(_uiState.value.supportedApps, readChangelogs) }
        _uiState.update {
            it.copy(
                patchedStates = states,
                patchedRecords = sortedPatchedRecords(),
                updateInfoByPackage = buildUpdateInfoMap(latestResolvedApps ?: it.supportedApps),
            )
        }
    }

    /** Returns patched records sorted with the most recent first. */
    private fun sortedPatchedRecords(): List<PatchedAppRecord> =
        patchedRecordsByPackage.values.sortedByDescending { it.patchedAt }

    /** Maps source names to their currently resolved versions. */
    private fun resolvedVersionBySource(): Map<String, String?> =
        cachedSourcesResult?.resolved
            ?.filter { it.patchFile != null }
            ?.associate { (val source, val resolvedVersion) -> source.name to resolvedVersion }
            ?: emptyMap()

    /** Maps source names to their newest available versions. */
    private fun latestAvailableBySource(): Map<String, String?> =
        cachedSourcesResult?.resolved
            ?.filter { it.patchFile != null }
            ?.associate { (val source, val resolvedVersion, val latestAvailableVersion) ->
                source.name to (latestAvailableVersion ?: resolvedVersion)
            }
            ?: emptyMap()

    /** Computes patched states for [apps]; when [readChangelogs] is false, reuses previously cached source updates. */
    private suspend fun computePatchedStates(
        apps: List<SupportedApp>,
        readChangelogs: Boolean,
    ): Map<String, PatchedAppState> = try {
        val records = patchedAppStore.getAll().associateBy { it.packageName }
        patchedRecordsByPackage = records
        // Compare each record's patch-time snapshot against the latest available versions.
        val latestBySource = latestAvailableBySource()
        val relevant = mutableMapOf<String, Set<String>>()
        val states = apps.associate { app ->
            val record = records[app.packageName]
            val output = record?.let { File(it.outputApkPath) }
            val changedSources = when {
                record == null -> emptySet()
                readChangelogs -> relevantUpdatedSources(record, app, apps, latestBySource)
                else -> relevantSourceUpdates[app.packageName].orEmpty()
            }
            if (changedSources.isNotEmpty()) relevant[app.packageName] = changedSources
            val sourceUpdate = changedSources.isNotEmpty()
            app.packageName to when {
                record == null -> PatchedAppState.NEVER_PATCHED
                output?.exists() != true -> PatchedAppState.APK_MISSING
                // Verify output APK size matches original record.
                record.outputApkSize > 0 && output.length() != record.outputApkSize ->
                    PatchedAppState.MODIFIED_EXTERNALLY
                sourceUpdate -> PatchedAppState.PATCHED_WITH_UPDATES
                else -> PatchedAppState.PATCHED
            }
        }
        if (readChangelogs) relevantSourceUpdates = relevant
        states
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.error("Failed to compute patched-app states", e)
        emptyMap()
    }

    suspend fun apkVersionOf(path: String): String? = withContext(Dispatchers.IO) {
        try {
            parseApkManifest(File(path))?.versionName
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun activePatchSources(): List<ActivePatchSource> =
        cachedSourcesResult?.resolved
            ?.filter { it.patchFile != null }
            ?.map { (val source, val resolvedVersion) -> ActivePatchSource(source.id, source.name, resolvedVersion) }
            ?: emptyList()

    /** Returns active patch sources relevant to a specific [PatchedAppRecord], preserving original source scoping. */
    fun activePatchSourcesFor(record: PatchedAppRecord): List<ActivePatchSource> {
        val allSources = patchSourceManager.allSources.value
        val relevantSnapshots = if (record.sourcesSnapshot.isNotEmpty()) {
            record.sourcesSnapshot.filter { snap ->
                val sel = record.patchSelectionByBundle[snap.sourceName]
                sel == null || sel.isNotEmpty()
            }
        } else emptyList()

        val recordedIds = relevantSnapshots.map { it.sourceId }.toSet()
        val recordedNames = relevantSnapshots.map { PatchSourceNaming.sanitize(it.sourceName, allSources) }.ifEmpty {
            record.patchSelectionByBundle.filterValues { it.isNotEmpty() }.keys.map { PatchSourceNaming.sanitize(it, allSources) }
        }.toSet()

        if (recordedIds.isEmpty() && recordedNames.isEmpty()) {
            return activePatchSources()
        }

        val allActive = activePatchSources()
        return allActive.filter { (val id, val name) -> id in recordedIds || name in recordedNames }
    }

    /** Returns currently enabled patch sources that contain patches compatible with [packageName]. */
    fun compatiblePatchSourcesFor(packageName: String): List<ActivePatchSource> {
        val snapshot = cachedSourcesResult ?: return emptyList()
        val active = activePatchSources().associateBy { it.id }
        return snapshot.patchesBySource.entries
            .filter { [_, patches] ->
                patches.any { p -> p.compatiblePackages.any { it.name == packageName } }
            }
            .mapNotNull { [sourceId, _] -> active[sourceId] }
    }

    /** The patch source headers for [packageName], naming the loaded sources with patches for it. */
    fun patchSourceHeadersFor(packageName: String): PatchSourceHeaders? {
        (val resolved, val patchesBySource) = cachedSourcesResult ?: return null
        val loaded = resolved.filter { it.patchFile != null }
            .associate { (val source, val resolvedVersion) -> source.id to (source to resolvedVersion) }
        return patchSourceHeaders(
            patchesBySource.entries
                .filter { [_, patches] -> patches.any { p -> p.compatiblePackages.any { it.name == packageName } } }
                .mapNotNull { [sourceId, _] -> loaded[sourceId] }
        )
    }

    suspend fun availableBundleVersions(sourceName: String): List<BundleRelease> {
        val repo = patchSourceManager.getEnabledRepositories()
            .firstOrNull { [source, _] -> source.name == sourceName }
            ?.second
            ?: return emptyList()
        return repo.fetchReleases().getOrNull()
            ?.map { BundleRelease(it.tagName, it.isDevRelease()) }
            .orEmpty()
    }

    suspend fun isBundleCached(sourceName: String, tag: String): Boolean {
        val repo = patchSourceManager.getEnabledRepositories()
            .firstOrNull { [source, _] -> source.name == sourceName }
            ?.second
            ?: return true
        return withContext(Dispatchers.IO) { PatchCache.findCachedByVersion(repo.repoPath, tag) } != null
    }

    private val bundleSupportCache = mutableMapOf<String, List<SupportedApp>>()

    suspend fun supportedAppFor(
        packageName: String,
        overrides: Map<String, BundleChoice>,
    ): BundleSupport {
        val resolvedByName = cachedSourcesResult?.resolved
            ?.associateBy { it.source.name }
            .orEmpty()

        var isCurrent = true
        val missing = mutableListOf<Pair<String, String>>()
        val inputs = mutableListOf<MultiSourceLoader.SourceInput>()

        for ([source, repo] in patchSourceManager.getEnabledRepositories()) {
            val resolved = resolvedByName[source.name]
            when (val choice = overrides[source.name]) {
                is BundleChoice.Version -> {
                    if (choice.tag != resolved?.resolvedVersion) isCurrent = false
                    val cached = repo?.let {
                        withContext(Dispatchers.IO) { PatchCache.findCachedByVersion(it.repoPath, choice.tag) }
                    }
                    when {
                        cached != null ->
                            inputs += MultiSourceLoader.SourceInput(source.id, source.name, cached)
                        repo == null -> resolved?.patchFile?.let {
                            inputs += MultiSourceLoader.SourceInput(source.id, source.name, it)
                        }
                        else -> missing += source.name to choice.tag
                    }
                }
                is BundleChoice.LocalFile -> {
                    isCurrent = false
                    File(choice.path).takeIf { it.exists() }?.let {
                        inputs += MultiSourceLoader.SourceInput(source.id, source.name, it)
                    }
                }
                null -> resolved?.patchFile?.let {
                    inputs += MultiSourceLoader.SourceInput(source.id, source.name, it)
                }
            }
        }

        if (isCurrent) {
            return BundleSupport(
                app = _uiState.value.supportedApps.firstOrNull { it.packageName == packageName },
                missing = emptyList(),
                isCurrent = true,
            )
        }
        if (missing.isNotEmpty()) return BundleSupport(null, missing, isCurrent = false)
        if (inputs.isEmpty()) return BundleSupport(null, emptyList(), isCurrent = false)

        val key = inputs.map { it.patchFile.absolutePath }.sorted().joinToString("|")
        val apps = bundleSupportCache.getOrPut(key) {
            val patches = MultiSourceLoader.load(inputs).allPatches
            withContext(Dispatchers.Default) { SupportedAppCatalog.extractSupportedApps(patches) }
        }
        return BundleSupport(
            app = apps.firstOrNull { it.packageName == packageName },
            missing = emptyList(),
            isCurrent = false,
        )
    }

    suspend fun downloadBundle(
        sourceName: String,
        tag: String,
        onProgress: (Float) -> Unit = {},
    ): Result<Unit> {
        val repo = patchSourceManager.getEnabledRepositories()
            .firstOrNull { [source, _] -> source.name == sourceName }
            ?.second
            ?: return Result.failure(IllegalStateException("No repository configured for source '$sourceName'"))
        val release = repo.fetchReleases().getOrNull()?.firstOrNull { it.tagName == tag }
            ?: return Result.failure(IllegalStateException("Release '$tag' not found in source '$sourceName'"))
        return repo.downloadPatches(release, onProgress).map { }
    }

    /** Resolves patch files for [chosenSourceName], or for every enabled source when none is chosen. */
    suspend fun resolvePatchFilesFor(
        record: PatchedAppRecord,
        overrides: Map<String, BundleChoice>,
        chosenSourceName: String? = null,
        onDownloadProgress: ((String, Float) -> Unit)? = null,
    ): Result<Pair<List<String>, List<String>>> {
        val allSources = patchSourceManager.allSources.value
        val allEnabled = patchSourceManager.getEnabledRepositories()
        val matching = if (chosenSourceName != null) {
            val sanitizedChosen = PatchSourceNaming.sanitize(chosenSourceName, allSources)
            allEnabled.filter { [source, _] ->
                source.name.equals(chosenSourceName, ignoreCase = true) ||
                source.name.equals(sanitizedChosen, ignoreCase = true)
            }
        } else {
            allEnabled
        }
        if (matching.isEmpty()) {
            val targetDesc = chosenSourceName ?: activePatchSourcesFor(record).joinToString { it.name }
            return Result.failure(
                PatchException(
                    "No enabled patch source matching '$targetDesc'",
                    Res.string.home_detail_no_compatible_source
                )
            )
        }
        return resolvePatchFilesInternal(matching, overrides, onDownloadProgress)
    }

    private suspend fun resolvePatchFilesInternal(
        enabled: List<Pair<PatchSource, PatchRepository?>>,
        overrides: Map<String, BundleChoice>,
        onDownloadProgress: ((String, Float) -> Unit)? = null,
    ): Result<Pair<List<String>, List<String>>> = try {
        val idByName = enabled.associate { [source, _] -> source.name to source.id }
        val localFiles = overrides.mapNotNull { [name, choice] ->
            (choice as? BundleChoice.LocalFile)?.let { name to File(it.path) }
        }.toMap()

        val prefs = overrides.mapNotNull { [name, choice] ->
            val id = idByName[name] ?: return@mapNotNull null
            (choice as? BundleChoice.Version)?.let {
                id to SourceVersionPref(mode = FollowMode.PINNED, pinnedTag = it.tag)
            }
        }.toMap()

        val result = EnabledSourcesLoader.loadAll(
            enabled.filterNot { [source, _] -> source.name in localFiles },
            prefs,
            engineConfigRepository.loadConfig().excludedMppPatterns,
            onDownloadProgress,
        )
        val resolvedOk = result.resolved.filter { it.patchFile != null }

        val files = mutableListOf<String>()
        val names = mutableListOf<String>()
        resolvedOk.forEach { (val source, val patchFile) ->
            files += patchFile!!.absolutePath
            names += source.name
        }
        localFiles.forEach { [name, file] ->
            if (!file.exists()) {
                return Result.failure(PatchException("Patch file not found: ${file.name}", Res.string.error_patch_file_not_found, listOf(file.name)))
            }
            files += file.absolutePath
            names += name
        }

        if (files.isEmpty()) {
            Result.failure(PatchException("Could not resolve patch files", Res.string.home_could_not_resolve_patch_files))
        } else {
            Result.success(files to names)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.error("Failed to resolve patch files with overrides", e)
        Result.failure(e)
    }

    private var relevantSourceUpdates: Map<String, Set<String>> = emptyMap()

    private suspend fun relevantUpdatedSources(
        record: PatchedAppRecord,
        app: SupportedApp,
        apps: List<SupportedApp>,
        latestBySource: Map<String, String?>,
    ): Set<String> {
        val allSources = patchSourceManager.allSources.value
        val resolvedList = cachedSourcesResult?.resolved.orEmpty()
        val resolvedById = resolvedList.associateBy { it.source.id }
        val resolvedByName = resolvedList.associateBy { it.source.name }
        val patchesBySource = cachedSourcesResult?.patchesBySource.orEmpty()
        val displayNameByPackage = apps.associate { (val packageName, val displayName) -> packageName to displayName }
        val baseNames = appNameCandidates(app) + listOfNotNull(record.displayName.takeIf { it.isNotBlank() })
        return buildSet {
            for ((val sourceId, val sourceName, val version) in record.sourcesSnapshot) {
                val sel = record.patchSelectionByBundle[sourceName]
                if (sel != null && sel.isEmpty()) continue

                val matchingSrc = allSources.firstOrNull { it.id == sourceId }
                val cleanName = matchingSrc?.name ?: PatchSourceNaming.sanitize(sourceName, allSources)
                val latest = latestBySource[cleanName] ?: latestBySource[sourceName] ?: continue
                if (!isNewerVersion(latest, version)) continue

                val resolved = resolvedById[sourceId] ?: resolvedByName[cleanName] ?: resolvedByName[sourceName]
                if (resolved == null) { add(cleanName); continue }

                val sourcePackages = patchesBySource[resolved.source.id]
                    .orEmpty()
                    .flatMap { p -> p.compatiblePackages.map { it.name } }
                    .toSet()
                if (sourcePackages.singleOrNull() == app.packageName) {
                    add(cleanName)
                    continue
                }

                val prerelease = resolved.channel == PatchResolver.Channel.PRERELEASE
                val entries = changelogRepository.entriesSince(resolved.source, prerelease, version)
                if (entries == null) { add(cleanName); continue }
                if (baseNames.isEmpty()) { add(cleanName); continue }

                val otherAppNames = sourcePackages
                    .filter { it != app.packageName }
                    .mapTo(mutableSetOf()) { pkg -> displayNameByPackage[pkg] ?: SupportedApp.getDisplayName(pkg) }
                val patchNames = record.patchSelectionByBundle[cleanName]
                    ?: record.patchSelectionByBundle[sourceName]
                    ?: emptySet()
                val subject = ChangelogSubject(
                    appNames = baseNames,
                    patchNames = patchNames,
                    packageName = app.packageName,
                    otherAppNames = otherAppNames,
                )

                if (ChangelogParser.hasChangesFor(entries, version, subject)) {
                    add(cleanName)
                } else {
                    Logger.debug(
                        "Changelog: '$cleanName' $version -> $latest lists no matching " +
                            "changes for ${app.displayName} (tried ${baseNames.joinToString(", ")}), no badge"
                    )
                }
            }
        }
    }

    private fun appNameCandidates(app: SupportedApp): Set<String> = buildSet {
        app.displayName.takeIf { it.isNotBlank() }?.let { add(it) }
        add(SupportedApp.getDisplayName(app.packageName))
    }

    /** Queries the connected ADB device for installed versions of patched records. */
    fun refreshDeviceInfo() {
        viewModelScope.launch {
            val device = DeviceMonitor.state.value.selectedDevice
            if (device == null || !device.isReady) {
                if (_uiState.value.deviceAppInfo.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(deviceAppInfo = emptyMap())
                }
                return@launch
            }
            val records = patchedRecordsByPackage.values
            if (records.isEmpty()) return@launch
            val installed = adbManager.listInstalledPackages(device.id)
                .onFailure { Logger.warn("Could not query installed packages on ${device.id}: ${it.message}") }
                .getOrNull() ?: return@launch
            val ourSignatureIds = morpheSignatureIds()
            // Key by original package, querying by installed package to handle renames.
            val info = withContext(Dispatchers.IO) {
                records.associate { record ->
                    val devicePkg = record.installedPackageName
                    val outputExists = File(record.outputApkPath).exists()
                    record.packageName to if (devicePkg !in installed) {
                        DeviceAppInfo(installed = false, installedVersion = null, installPending = outputExists)
                    } else {
                        val [version, sigId] = adbManager.getInstalledPackageInfo(device.id, devicePkg) ?: (null to null)
                        val signed = if (sigId == null || ourSignatureIds.isEmpty()) null else sigId in ourSignatureIds
                        // Mark pending if the device version is older than the patched APK.
                        val pending = outputExists && version != null && isNewerVersion(record.apkVersion, version)
                        DeviceAppInfo(installed = true, installedVersion = version, signedByMorphe = signed, installPending = pending)
                    }
                }
            }
            _uiState.value = _uiState.value.copy(deviceAppInfo = info)
        }
    }

    /** Returns signature IDs for default and custom keystores to identify Morphe-signed apps. */
    private suspend fun morpheSignatureIds(): Set<String> = keystoreService.getKnownSignatureIds()

    /** Returns the snapshot of the most recent multi-source load result. */
    fun getResolvedSourcesSnapshot(): EnabledSourcesLoader.Result? = cachedSourcesResult
    private var cachedSourcesResult: EnabledSourcesLoader.Result? = null

    /** Re-analyzes the selected APK against updated supported apps. */
    private suspend fun reanalyzeSelectedApk() {
        val file = _uiState.value.selectedApk ?: return
        val refreshed = withContext(Dispatchers.IO) { parseApkManifest(file) } ?: return
        _uiState.value = _uiState.value.copy(apkInfo = refreshed)
    }

    /** Retries loading patches and supported apps. */
    fun retryLoadPatches(forceRefresh: Boolean = false) {
        loadPatchesAndSupportedApps(forceRefresh = forceRefresh, showUpdateBanner = true)
    }

    fun refreshSource(sourceId: String) {
        loadPatchesAndSupportedApps(forceSourceIds = setOf(sourceId))
    }

    fun setSourceChannel(source: PatchSource, preRelease: Boolean) {
        viewModelScope.launch {
            followChannel(source.id, preRelease)
            if (source.usePreRelease != preRelease) patchSourceManager.updateSource(source.copy(usePreRelease = preRelease))
            else loadPatchesAndSupportedApps()
        }
    }

    fun followLatest(source: PatchSource) {
        viewModelScope.launch {
            followChannel(source.id, source.usePreRelease)
            loadPatchesAndSupportedApps()
        }
    }

    private suspend fun followChannel(sourceId: String, preRelease: Boolean) {
        configRepository.setSourceVersionPref(sourceId, followChannelPref(preRelease))
    }

    /** Reloads patches if version preferences changed while on another screen. */
    fun refreshPatchesIfNeeded() {
        viewModelScope.launch {
            val saved = configRepository.getSourceVersionPrefs()
            if (saved != lastLoadedVersionsBySource) {
                Logger.info("Patches versions changed across sources: $lastLoadedVersionsBySource -> $saved, reloading...")
                loadPatchesAndSupportedApps()
            }
        }
    }

    /** Returns the cached patches file. */
    fun getCachedPatchesFile(): File? = cachedPatchesFile

    fun onFileSelected(file: File) {
        viewModelScope.launch {
            Logger.info("File selected: ${file.absolutePath}")

            _uiState.value = _uiState.value.copy(isAnalyzing = true)

            val validationResult = withContext(Dispatchers.IO) {
                validateAndAnalyzeApk(file)
            }

            if (validationResult.isValid) {
                _uiState.value = _uiState.value.copy(
                    selectedApk = file,
                    apkInfo = validationResult.apkInfo,
                    error = null,
                    isReady = true,
                    isAnalyzing = false
                )
                Logger.info("APK analyzed successfully: ${validationResult.apkInfo?.appName ?: file.name}")
            } else {
                _uiState.value = _uiState.value.copy(
                    selectedApk = null,
                    apkInfo = null,
                    error = validationResult.getUserErrorMessage() ?: validationResult.errorMessage,
                    isReady = false,
                    isAnalyzing = false
                )
                Logger.warn("APK validation failed: ${validationResult.errorMessage}")
            }
        }
    }

    fun onFilesDropped(files: List<File>) {
        val apkFiles = files.filter { BundleFormats.isApkOrBundle(it) }
        when {
            apkFiles.size >= 2 -> enqueueApkFiles(apkFiles)
            apkFiles.size == 1 -> {
                selectPage(HomePage.APPS)
                onFileSelected(apkFiles.first())
            }
            else -> {
                viewModelScope.launch {
                    _uiState.value = _uiState.value.copy(
                        error = getString(Res.string.error_drop_valid_apk),
                        isReady = false
                    )
                }
            }
        }
    }

    fun isBatchRunning(): Boolean = batchPatchCoordinator.isRunning

    fun enqueueBatchTargets(targets: List<BatchTarget>) {
        if (targets.isEmpty()) return
        if (batchPatchCoordinator.isRunning) {
            viewModelScope.launch { showError(getString(Res.string.batch_patch_already_running)) }
            return
        }
        val isSimple = patchSourceManager.activeMode.value == ActiveMode.SIMPLE
        batchPatchCoordinator.enqueue(targets, isSimpleMode = isSimple)
        _navigateToBatch.tryEmit(Unit)
    }

    fun enqueueOutdatedApps() {
        (val patchedStates, val patchedRecords, val updateInfoByPackage, val hiddenPackages) = _uiState.value
        val outdatedPackages = patchedRecords
            .map { it.packageName }
            .filter { pkg ->
                pkg !in hiddenPackages && (
                    patchedStates[pkg] == PatchedAppState.PATCHED_WITH_UPDATES ||
                        updateInfoByPackage[pkg]?.appOutdated == true
                    )
            }
            .distinct()
        if (outdatedPackages.isEmpty()) return
        enqueueBatchTargets(outdatedPackages.map { BatchTarget(it) })
    }

    fun enqueueApkFiles(files: List<File>) {
        if (files.isEmpty()) return
        if (batchPatchCoordinator.isRunning) {
            viewModelScope.launch { showError(getString(Res.string.batch_patch_already_running)) }
            return
        }
        val isSimple = patchSourceManager.activeMode.value == ActiveMode.SIMPLE
        if (batchPatchCoordinator.enqueueApkFiles(files, isSimpleMode = isSimple)) {
            _navigateToBatch.tryEmit(Unit)
        } else {
            viewModelScope.launch { showError(getString(Res.string.error_drop_valid_apk)) }
        }
    }

    fun openBatchQueue() {
        if (batchPatchCoordinator.state.value == null && batchPatchCoordinator.savedQueue.value != null) {
            val isSimple = patchSourceManager.activeMode.value == ActiveMode.SIMPLE
            batchPatchCoordinator.openSavedQueue(isSimpleMode = isSimple)
        }
        _navigateToBatch.tryEmit(Unit)
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedApk = null,
            apkInfo = null,
            error = null,
            isDragHovering = false,
            isReady = false,
            isAnalyzing = false
        )
        Logger.info("APK selection cleared")
    }

    fun clearSelectionIfMissing() {
        if (_uiState.value.selectedApk?.exists() == false) clearSelection()
    }

    fun showError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun setDragHover(isHovering: Boolean) {
        _uiState.value = _uiState.value.copy(isDragHovering = isHovering)
    }

    private suspend fun validateAndAnalyzeApk(file: File): ApkValidationResult {
        if (!file.exists()) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "File does not exist: ${file.absolutePath}",
                errorRes = Res.string.home_validation_file_not_exist
            )
        }

        if (!file.isFile) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "Selected item is not a file: ${file.absolutePath}",
                errorRes = Res.string.home_validation_not_a_file
            )
        }

        if (!BundleFormats.isApkOrBundle(file)) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "Invalid APK file extension: ${file.name}",
                errorRes = Res.string.home_validation_invalid_extension
            )
        }

        if (file.length() < 1024) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "APK file is too small (${file.length()} bytes): ${file.name}",
                errorRes = Res.string.home_validation_file_too_small
            )
        }

        val apkInfo = parseApkManifest(file)

        return if (apkInfo != null) {
            ApkValidationResult(true, apkInfo = apkInfo)
        } else {
            ApkValidationResult(
                isValid = false,
                errorMessage = "Failed to parse APK manifest: ${file.name}",
                errorRes = Res.string.home_validation_parse_failed
            )
        }
    }

    /** Parses APK metadata directly from its manifest. */
    private suspend fun parseApkManifest(file: File): ApkInfo? {
        (val packageName, val rawVersionName = versionName, val versionCode, val minSdk = minSdkVersion, val applicationLabel, val rawArchitectures = architectures) = ApkInspector.inspect(file) ?: run {
            Logger.warn(
                "Full APK manifest parse failed for ${file.name}. " +
                    "Falling back to limited-info mode (filename heuristics + fuzzy match)."
            )
            return parseApkManifestMinimal(file)
        }

        return try {
            val versionName = rawVersionName ?: getString(Res.string.unknown)

            val loadedApps = _uiState.value.supportedApps
            val dynamicSupportedApp = loadedApps.find { it.packageName == packageName }
            val isSupported = dynamicSupportedApp != null ||
                (loadedApps.isEmpty() && packageName in MorpheConstants.FALLBACK_PACKAGES)

            if (!isSupported) {
                Logger.warn("Unsupported package: $packageName, no compatible patches found")
            }

            // Prefer supported app display name, falling back to parsed label or package name.
            val appName = dynamicSupportedApp?.displayName
                ?: SupportedApp.resolveDisplayName(packageName, applicationLabel)

            (val versionStatus = status, val suggestedVersion, val requiredBuildCodes) = if (dynamicSupportedApp != null) {
                resolveVersionStatus(versionName, dynamicSupportedApp, versionCode)
            } else {
                VersionResolution(VersionStatus.UNKNOWN, null)
            }

            val architectures = rawArchitectures.toList()

            // TODO: Re-enable when checksums are provided via .mpp files
            val checksumStatus = ChecksumStatus.NotConfigured

            Logger.info(
                "Parsed APK: $packageName v${rawVersionName ?: "unknown"}" +
                    (versionCode?.let { " build $it" } ?: "") +
                    " (recommended=$suggestedVersion, minSdk=$minSdk, archs=$architectures)"
            )

            ApkInfo(
                fileName = file.name,
                filePath = file.absolutePath,
                fileSize = file.length(),
                appName = appName,
                packageName = packageName,
                versionName = versionName,
                versionCode = versionCode,
                architectures = architectures,
                minSdk = minSdk,
                suggestedVersion = suggestedVersion,
                versionStatus = versionStatus,
                requiredBuildCodes = requiredBuildCodes,
                checksumStatus = checksumStatus,
                isUnsupportedApp = !isSupported,
                formFactor = dynamicSupportedApp?.formFactor,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warn(
                "Full APK manifest parse failed for ${file.name}: ${e.message}. " +
                    "Falling back to limited-info mode (filename heuristics + fuzzy match)."
            )
            parseApkManifestMinimal(file)
        }
    }

    /** Fallback parser using filename heuristics and architecture inspection when full parse fails. */
    private suspend fun parseApkManifestMinimal(file: File): ApkInfo {
        val [packageFromName, versionFromName] = ApkOutputNaming.extractPackageAndVersionFromFilename(file.name)
        val supportedApps = _uiState.value.supportedApps

        // Match by exact package name first, falling back to fuzzy name matching.
        val matched = packageFromName
            ?.let { pkg -> supportedApps.firstOrNull { it.packageName == pkg } }
            ?: SupportedAppCatalog.fuzzyMatchApp(file.name, supportedApps)

        val packageName = packageFromName ?: matched?.packageName.orEmpty()
        val displayName = matched?.displayName
            ?: packageFromName?.substringAfterLast('.', "")
                ?.replaceFirstChar { it.uppercase() }
                ?.takeIf { it.isNotBlank() }
            ?: file.nameWithoutExtension

        (val status, val suggestedVersion, val requiredBuildCodes) = if (matched != null && versionFromName != null) {
            resolveVersionStatus(versionFromName, matched)
        } else {
            VersionResolution(VersionStatus.UNKNOWN, null)
        }

        val architectures = ApkInspector.extractArchitectures(file).toList()

        Logger.info(
            "Limited-info parse for ${file.name}: package=$packageName, " +
                "version=${versionFromName ?: "unknown"}, matched=${matched?.displayName ?: "none"}"
        )

        return ApkInfo(
            fileName = file.name,
            filePath = file.absolutePath,
            fileSize = file.length(),
            appName = displayName,
            packageName = packageName,
            versionName = versionFromName ?: getString(Res.string.unknown),
            architectures = architectures,
            minSdk = null,
            suggestedVersion = suggestedVersion,
            versionStatus = status,
            requiredBuildCodes = requiredBuildCodes,
            checksumStatus = ChecksumStatus.NotConfigured,
            isUnsupportedApp = matched == null,
            hasLimitedInfo = true,
            formFactor = matched?.formFactor,
        )
    }

    // TODO: Re-enable checksum verification when checksums are provided via .mpp files
    // private fun verifyChecksum(
    //     file: File, packageName: String, version: String,
    //     architectures: List<String>, recommendedVersion: String?
    // ): ChecksumStatus { ... }

    // Kotlin runs property initializers and init blocks in declaration order, and these
    // coroutines can run synchronously up to their first suspension, so this block must
    // stay below every property they touch.
    init {
        viewModelScope.launch {
            apkDownloads.delivered.collect { delivered ->
                selectPage(HomePage.APPS)
                onFileSelected(delivered.file)
            }
        }
        viewModelScope.launch {
            (
                val multiSourceHintDismissed,
                val homeAppListFilter,
                val dismissedUpdateVersion,
                val homeGroupBySource,
                val hiddenPackages,
                val homeAppSortMode,
                val sourceSortMode,
                val preferredPatchSourceByPackage,
            ) = configRepository.loadConfig()
            val info = updateCheckRepository.getUpdateInfo()
            val multiSourceShouldShow = !multiSourceHintDismissed &&
                    patchSourceManager.getEnabledSourcesSync().size > 1
            val pinnedFilter = AppListFilter.fromPreference(homeAppListFilter)
            _uiState.value = _uiState.value.copy(
                updateInfo = info,
                dismissedUpdateVersion = dismissedUpdateVersion,
                showMultiSourceHint = multiSourceShouldShow,
                appListFilter = pinnedFilter,
                pinnedAppListFilter = pinnedFilter,
                groupBySource = homeGroupBySource,
                hiddenPackages = hiddenPackages,
                sortMode = HomeAppSortMode.fromPreference(homeAppSortMode),
                sourceSortMode = SourceSortMode.fromPreference(sourceSortMode),
                preferredPatchSourceByPackage = preferredPatchSourceByPackage,
            )
        }

        // Refresh badges and device state when history changes.
        viewModelScope.launch {
            patchedAppStore.changes.collect { refreshPatchedState() }
        }

        // Surface batch planning errors (e.g., all dropped files failed inspection).
        viewModelScope.launch {
            batchPatchCoordinator.errors.collect { message -> showError(message) }
        }

        // Refresh installed status for patched apps when the selected ADB device changes.
        viewModelScope.launch {
            DeviceMonitor.state
                .map { it.selectedDevice?.id to (it.selectedDevice?.isReady == true) }
                .distinctUntilChanged()
                .collect { refreshDeviceInfo() }
        }

        // Recompute device-compatible recommended versions whenever apps or selected device SDK change.
        viewModelScope.launch {
            combine(
                _uiState.map { it.supportedApps }.distinctUntilChanged(),
                DeviceMonitor.state.map { it.deviceSdk }.distinctUntilChanged(),
            ) { _, sdk -> sdk }.collect { sdk ->
                val before = _uiState.value.supportedApps
                _uiState.update { state ->
                    val apps = state.supportedApps.map { it.forDevice(sdk) }
                    state.copy(
                        supportedApps = apps,
                        updateInfoByPackage = buildUpdateInfoMap(latestResolvedApps ?: apps),
                    )
                }
                if (_uiState.value.supportedApps != before) reanalyzeSelectedApk()
            }
        }

        loadPatchesAndSupportedApps()

        // Only reload on mode switch when a source is pinned (Simple mode ignores version pins).
        viewModelScope.launch {
            patchSourceManager.activeMode.drop(1).collect {
                val prefs = configRepository.getSourceVersionPrefs()
                if (patchSourceManager.getEnabledSourcesSync().any { prefs[it.id]?.mode == FollowMode.PINNED }) {
                    loadPatchesAndSupportedApps()
                }
            }
        }

        viewModelScope.launch {
            patchSourceManager.sourceVersion.drop(1).collect {
                Logger.info("HomeVM: Source changed, reloading patches...")
                patchRepository = patchSourceManager.getActiveRepositorySync()
                localPatchFilePath = patchSourceManager.getLocalFilePath()
                isDefaultSource = patchSourceManager.isDefaultSource()
                lastLoadedVersion = null
                cachedPatchesFile = null
                // Preserve update banner and navigation state across source changes.
                val carriedUpdate = _uiState.value.updateInfo
                val carriedDismissed = _uiState.value.dismissedUpdateVersion
                val carriedSelectedPage = _uiState.value.selectedPage
                val carriedAppListFilter = _uiState.value.appListFilter
                val carriedPinnedAppListFilter = _uiState.value.pinnedAppListFilter
                val carriedGroupBySource = _uiState.value.groupBySource
                val carriedHiddenPackages = _uiState.value.hiddenPackages
                val carriedSortMode = _uiState.value.sortMode
                val carriedSourceSortMode = _uiState.value.sourceSortMode
                val carriedPreferredPatchSources = _uiState.value.preferredPatchSourceByPackage
                val carriedSourceUpdateBanner = _uiState.value.sourceUpdateBanner
                _uiState.value = HomeUiState(
                    isDefaultSource = isDefaultSource,
                    updateInfo = carriedUpdate,
                    dismissedUpdateVersion = carriedDismissed,
                    selectedPage = carriedSelectedPage,
                    appListFilter = carriedAppListFilter,
                    pinnedAppListFilter = carriedPinnedAppListFilter,
                    groupBySource = carriedGroupBySource,
                    hiddenPackages = carriedHiddenPackages,
                    sortMode = carriedSortMode,
                    sourceSortMode = carriedSourceSortMode,
                    preferredPatchSourceByPackage = carriedPreferredPatchSources,
                    sourceUpdateBanner = carriedSourceUpdateBanner,
                )
                loadPatchesAndSupportedApps()
            }
        }
    }

}

internal fun resolvedSourceUpdateBanner(
    current: SourceUpdateBannerState,
    totalSources: Int,
    failedCount: Int,
    isOffline: Boolean,
    failureDismissed: Boolean,
    showSuccess: Boolean = true,
): SourceUpdateBannerState = when {
    !isOffline && failedCount == 0 && showSuccess -> SourceUpdateBannerState(
        visible = true,
        status = SourceUpdateStatus.Success,
        completed = totalSources,
        total = totalSources,
    )
    failedCount > 0 && !failureDismissed -> SourceUpdateBannerState(
        visible = true,
        status = SourceUpdateStatus.PartialFailure,
        completed = totalSources,
        total = totalSources,
        failedCount = failedCount,
    )
    else -> current.copy(visible = false)
}

/** Active patch source details. */
data class ActivePatchSource(
    val id: String,
    val name: String,
    val resolvedVersion: String?,
)

data class BundleSupport(
    val app: SupportedApp?,
    val missing: List<Pair<String, String>>,
    val isCurrent: Boolean,
)

data class BundleRelease(
    val tag: String,
    val isDev: Boolean,
)

sealed interface BundleChoice {
    data class Version(val tag: String) : BundleChoice

    data class LocalFile(val path: String) : BundleChoice
}

enum class PatchedAppState {
    NEVER_PATCHED,
    PATCHED,
    PATCHED_WITH_UPDATES,
    /** Output APK exists but was modified externally. */
    MODIFIED_EXTERNALLY,
    APK_MISSING,
}

/** Update guidance for a patched app comparing against resolved patch sources and app versions. */
data class RecallUpdateInfo(
    val sources: List<SourceUpdate>,
    val appUsedVersion: String,
    val appChannel: AppChannel,
    /** Latest version in [appChannel], or null if unknown. */
    val appSuggestedVersion: String?,
    val appOutdated: Boolean,
    /** Whether the patched app version is still supported by the evaluated patch. */
    val appUsedSupported: Boolean = true,
    /** Latest stable app version the evaluated patch supports, if any. */
    val latestStableVersion: String? = null,
    /** Whether a newer stable version exists than what was patched. */
    val stableUpdateAvailable: Boolean = false,
) {
    data class SourceUpdate(
        val name: String,
        /** Version recorded when this app was patched. */
        val usedVersion: String,
        val resolvedVersion: String?,
        /** Newest available version. */
        val latestAvailableVersion: String?,
        /** True if [latestAvailableVersion] is newer than [usedVersion]. */
        val outdated: Boolean,
        val hasRelevantChanges: Boolean = false,
    )

    val patchesChanged: Boolean get() = sources.any { it.hasRelevantChanges }

    enum class AppChannel { STABLE, EXPERIMENTAL, UNKNOWN }
}

/** Device status for a patched app reported by ADB. */
data class DeviceAppInfo(
    val installed: Boolean,
    val installedVersion: String?,
    /** True if the installed package signature matches Morphe keystores, or null if undetermined. */
    val signedByMorphe: Boolean? = null,
    /** True if an output APK is available that is newer than what is currently installed. */
    val installPending: Boolean = false,
)

/** Top-level home screen pages navigated via the central navigation pill. */
enum class HomePage { SOURCES, APPS, SETTINGS }

data class HomeUiState(
    val selectedPage: HomePage = HomePage.APPS,
    val selectedApk: File? = null,
    val apkInfo: ApkInfo? = null,
    val error: String? = null,
    val isDragHovering: Boolean = false,
    val isReady: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isLoadingPatches: Boolean = true,
    val reloadingSourceIds: Set<String> = emptySet(),
    val isOffline: Boolean = false,
    val isDefaultSource: Boolean = true,
    val supportedApps: List<SupportedApp> = emptyList(),
    /** Per-package recall state for home-screen badges. */
    val patchedStates: Map<String, PatchedAppState> = emptyMap(),
    val patchedRecords: List<PatchedAppRecord> = emptyList(),
    /** Per-package update info (patch-file + app freshness) for the list/cards. */
    val updateInfoByPackage: Map<String, RecallUpdateInfo> = emptyMap(),
    val appListFilter: AppListFilter = AppListFilter.ALL,
    val pinnedAppListFilter: AppListFilter = AppListFilter.ALL,
    val groupBySource: Boolean = false,
    val hiddenPackages: Set<String> = emptySet(),
    val sortMode: HomeAppSortMode = HomeAppSortMode.RECOMMENDED,
    val sourceSortMode: SourceSortMode = SourceSortMode.MANUAL,
    /** Package currently being installed to the device. */
    val installingPackage: String? = null,
    /** Package currently being uninstalled from the device. */
    val uninstallingPackage: String? = null,
    val deviceAppInfo: Map<String, DeviceAppInfo> = emptyMap(),
    val patchesVersion: String? = null,
    val patchesChannel: PatchResolver.Channel? = null,
    val patchSourceName: String? = null,
    val patchLoadError: String? = null,
    val updateInfo: UpdateInfo? = null,
    val dismissedUpdateVersion: String? = null,
    val updateBannerSessionDismissed: Boolean = false,
    /** True if the multi-source intro hint should be displayed. */
    val showMultiSourceHint: Boolean = false,
    /** Source IDs that failed to load. */
    val failedSourceIds: Set<String> = emptySet(),
    /** Live source update progress/completion banner state. */
    val sourceUpdateBanner: SourceUpdateBannerState = SourceUpdateBannerState(),
    /** Preferred patch source name per app package name for Simple mode. */
    val preferredPatchSourceByPackage: Map<String, String> = emptyMap(),
) {
    val isUpdatingSources: Boolean
        get() = isLoadingPatches ||
                (sourceUpdateBanner.visible && sourceUpdateBanner.status == SourceUpdateStatus.Updating)

    /** True if an update is available and has not been dismissed for the session or version. */
    val showUpdateBanner: Boolean
        get() = updateInfo != null &&
                updateInfo.latestVersion != dismissedUpdateVersion &&
                !updateBannerSessionDismissed &&
                !isUpdatingSources

}

data class ApkInfo(
    val fileName: String,
    val filePath: String,
    val fileSize: Long,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int? = null,
    val architectures: List<String> = emptyList(),
    val minSdk: Int? = null,
    val suggestedVersion: String? = null,
    val versionStatus: VersionStatus = VersionStatus.UNKNOWN,
    val requiredBuildCodes: Set<Int> = emptySet(),
    val checksumStatus: ChecksumStatus = ChecksumStatus.NotConfigured,
    val isUnsupportedApp: Boolean = false,
    /** True if manifest parsing fell back to heuristics, producing approximate details. */
    val hasLimitedInfo: Boolean = false,
    val formFactor: FormFactor? = null,
)

data class ApkValidationResult(
    val isValid: Boolean,
    val apkInfo: ApkInfo? = null,
    val errorMessage: String? = null,
    val errorRes: StringResource? = null,
    val errorArgs: List<Any> = emptyList(),
) {
    suspend fun getUserErrorMessage(): String? {
        val res = errorRes ?: return errorMessage
        return getString(res, *errorArgs.toTypedArray())
    }
}

private data class AppCatalogData(
    val supportedApps: List<SupportedApp>,
    val patchedStates: Map<String, PatchedAppState>,
    val patchedRecords: List<PatchedAppRecord>,
    val updateInfoByPackage: Map<String, RecallUpdateInfo>,
)

private fun Map<String, SourceVersionPref>.followingChannels(sources: List<PatchSource>): Map<String, SourceVersionPref> {
    val channels = sources.associate { (val id, val usePreRelease) -> id to usePreRelease }
    return mapValues { [id, pref] ->
        if (pref.mode != FollowMode.PINNED) pref else followChannelPref(channels[id] == true)
    }
}
