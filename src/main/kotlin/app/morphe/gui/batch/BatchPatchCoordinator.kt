/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.batch

import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchEngine
import app.morphe.engine.PatchEvent
import app.morphe.engine.UpdateChecker
import app.morphe.engine.apk.ApkInspectionResult
import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.forBuildIn
import app.morphe.engine.options.PatchPreferencesRepository
import app.morphe.engine.options.groupFlatOptionsToJson
import app.morphe.engine.patches.SupportedAppCatalog
import app.morphe.engine.util.AdbErrorCode
import app.morphe.engine.util.AdbException
import app.morphe.engine.util.AdbManager
import app.morphe.engine.util.LinkTargets
import app.morphe.engine.util.Logger
import app.morphe.engine.util.formatFileSize
import app.morphe.engine.util.installPatchedApk
import app.morphe.engine.util.linkTargets
import app.morphe.engine.workspace.WorkspaceManager
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.SeenPatchesRepository
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.ApkDownloadStage
import app.morphe.gui.helpers.ApkDownloadTarget
import app.morphe.gui.helpers.ApkFetchResult
import app.morphe.gui.helpers.DownloadHelper
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.ui.screens.patches.architecturesToKeep
import app.morphe.gui.ui.screens.patches.computeStripLibsStatus
import app.morphe.gui.ui.screens.patching.CpuUsageSampler
import app.morphe.gui.ui.screens.patching.IoUsageSampler
import app.morphe.gui.ui.screens.patching.LogEntry
import app.morphe.gui.ui.screens.patching.LogLevel
import app.morphe.gui.ui.screens.patching.PatchRunReport
import app.morphe.gui.ui.screens.patching.PatchingStatus
import app.morphe.gui.ui.screens.patching.PatchingUiState
import app.morphe.gui.ui.screens.patching.formatElapsedDuration
import app.morphe.gui.ui.screens.patching.resolveStepFailureMessage
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.gui.util.TaskStatus
import app.morphe.gui.util.getUserMessage
import app.morphe.gui.util.runProgress
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.currentPatcherVersion
import com.sun.management.OperatingSystemMXBean
import java.io.File
import java.lang.management.ManagementFactory
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/**
 * App-scoped coordinator for batch patching and post-patch ADB installs, kept alive across
 * screen navigation so active or pending batches preserve their state.
 */
class BatchPatchCoordinator(
    private val resolver: BatchPlanResolver,
    private val configRepository: ConfigRepository,
    private val engineConfigRepository: EngineConfigRepository,
    private val originalApkStore: OriginalApkStore,
    private val preferencesRepository: PatchPreferencesRepository,
    private val seenPatchesRepository: SeenPatchesRepository,
    private val adbManager: AdbManager,
    private val downloadHelpers: DownloadHelperRepository,
    private val apkDownloads: ApkDownloadCoordinator,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Running helper downloads by package name. */
    private val helperFetches = ConcurrentHashMap<String, Job>()

    private val _state = MutableStateFlow<BatchRunState?>(null)
    val state: StateFlow<BatchRunState?> = _state.asStateFlow()

    private val _savedQueue = MutableStateFlow<SavedBatchQueue?>(null)
    val savedQueue: StateFlow<SavedBatchQueue?> = _savedQueue.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    val isRunning: Boolean
        get() = _state.value?.isActive == true

    private var planJob: Job? = null
    private var runJob: Job? = null
    private var installJob: Job? = null

    init {
        scope.launch(Dispatchers.IO) {
            val saved = try {
                configRepository.loadConfig().savedBatchQueue
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (saved != null && saved.targets.isNotEmpty() && _state.value == null) {
                _savedQueue.value = saved
            }
        }
    }

    /** Adds [targets] to a new or pending queue and resolves them for preflight; no-op while running. */
    fun enqueue(
        targets: List<BatchTarget>,
        isSimpleMode: Boolean,
        preInspected: Map<String, ApkInspectionResult> = emptyMap(),
    ) {
        if (isRunning || targets.isEmpty()) return
        planJob?.cancel()
        targets.filter { it.initialApkPath != null }.forEach { stopHelperFetch(it.id) }

        val current = _state.value
        val restoredSaved = if (current == null || current.phase == BatchPhase.FINISHED) _savedQueue.value else null
        val baseTargets = when {
            current != null && current.isPending -> current.targets
            restoredSaved != null -> restoredSaved.targets
            else -> emptyList()
        }
        val baseExcluded = when {
            current != null && current.isPending -> current.items
                .filter { it.state == BatchItemState.EXCLUDED }
                .mapTo(mutableSetOf()) { it.id }
            restoredSaved != null -> restoredSaved.excluded
            else -> emptySet()
        }
        val kept = (current?.isPending == true && current.kept) || restoredSaved != null

        val mergedById = linkedMapOf<String, BatchTarget>()
        baseTargets.forEach { mergedById[it.id] = it }
        targets.forEach { incoming ->
            val existing = mergedById[incoming.id]
            mergedById[incoming.id] = if (existing != null && incoming.initialApkPath == null) {
                existing
            } else {
                incoming
            }
        }
        val mergedTargets = mergedById.values.toList()
        val excludedAfterAdd = baseExcluded - targets.mapTo(mutableSetOf()) { it.id }

        val placeholderItems = mergedTargets.map { target ->
            val existingItem = current?.takeIf { it.isPending }?.items?.firstOrNull { it.id == target.id }
            existingItem ?: BatchPatchItem(
                target = target,
                appName = target.packageName,
                state = BatchItemState.NEEDS_APK,
            )
        }
        val initialPolicy = current?.takeIf { it.isPending }?.policy
            ?: restoredSaved?.policy
            ?: BatchInstallPolicy.SAVE_ONLY

        _state.value = BatchRunState(
            items = placeholderItems,
            phase = BatchPhase.PLANNING,
            policy = initialPolicy,
            planningProgress = BatchPlanningProgress(BatchPlanningStage.RESOLVING, 0, mergedTargets.size),
            kept = kept,
        )

        planJob = scope.launch {
            val policy = current?.takeIf { it.isPending }?.policy
                ?: restoredSaved?.policy
                ?: configRepository.loadConfig().batchInstallPolicy

            val resolved = resolver.resolve(mergedTargets, isSimpleMode, preInspected = preInspected).map { item ->
                val prior = current?.takeIf { it.isPending }?.items?.firstOrNull { it.id == item.id }
                val merged = if (prior != null && prior.selectionEdited) {
                    resolver.refresh(
                        item = prior.copy(
                            target = item.target,
                            source = if (item.target.initialApkPath != null) item.source else prior.source,
                        ),
                        isSimpleMode = isSimpleMode,
                    )
                } else {
                    item
                }
                if (merged.id in excludedAfterAdd) merged.excluded() else merged
            }

            _state.update { planning ->
                BatchRunState(
                    items = resolved.map { item ->
                        item.keepingFetchOf(planning?.items?.firstOrNull { it.id == item.id })
                    },
                    phase = BatchPhase.PREFLIGHT,
                    policy = policy,
                    kept = kept,
                )
            }
            syncSavedQueue()
            fetchMissingWithHelper(isSimpleMode)
        }
    }

    /** Reopens a previously kept [savedQueue] into preflight if no run is currently open. */
    fun openSavedQueue(isSimpleMode: Boolean) {
        if (_state.value != null) return
        (val targets, val excluded, val policy) = _savedQueue.value ?: return
        if (targets.isEmpty()) return
        planJob?.cancel()

        _state.value = BatchRunState(
            items = targets.map { BatchPatchItem(target = it, appName = it.packageName) },
            phase = BatchPhase.PLANNING,
            policy = policy,
            planningProgress = BatchPlanningProgress(BatchPlanningStage.RESOLVING, 0, targets.size),
            kept = true,
        )

        planJob = scope.launch {
            val resolved = resolver.resolve(targets, isSimpleMode).map { item ->
                if (item.id in excluded) item.excluded() else item
            }
            _state.value = BatchRunState(
                items = resolved,
                phase = BatchPhase.PREFLIGHT,
                policy = policy,
                kept = true,
            )
            syncSavedQueue()
            fetchMissingWithHelper(isSimpleMode)
        }
    }

    /**
     * Inspects local APK/bundle [files] and attaches them to matching queued apps or adds new
     * targets. Returns false while running or when [files] has no APK/bundle files.
     */
    fun enqueueApkFiles(files: List<File>, isSimpleMode: Boolean): Boolean {
        if (isRunning) return false
        val candidates = files.filter { it.isFile && BundleFormats.isApkOrBundle(it) }
        if (candidates.isEmpty()) return false

        val current = _state.value
        if (current != null && current.phase == BatchPhase.PREFLIGHT) {
            _state.update { state ->
                state?.copy(
                    isAddingApks = true,
                    planningProgress = BatchPlanningProgress(BatchPlanningStage.INSPECTING, 0, candidates.size),
                )
            }
            scope.launch {
                try {
                    val inspectedByPath = linkedMapOf<String, ApkInspectionResult>()
                    val inspectedPairs = mutableListOf<Pair<String, File>>()
                    withContext(Dispatchers.IO) {
                        candidates.forEachIndexed { idx, file ->
                            ApkInspector.inspect(file)?.let { result ->
                                inspectedByPath[file.absolutePath] = result
                                inspectedPairs += result.packageName to file
                            }
                            _state.update { state ->
                                state?.copy(
                                    planningProgress = BatchPlanningProgress(
                                        stage = BatchPlanningStage.INSPECTING,
                                        completed = idx + 1,
                                        total = candidates.size,
                                    )
                                )
                            }
                        }
                    }

                    if (inspectedPairs.isEmpty()) {
                        _errors.tryEmit(getString(Res.string.error_drop_valid_apk))
                        return@launch
                    }

                    _state.update { state ->
                        state?.copy(
                            planningProgress = BatchPlanningProgress(
                                stage = BatchPlanningStage.RESOLVING,
                                completed = 0,
                                total = inspectedPairs.size,
                            )
                        )
                    }

                    val latest = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT } ?: return@launch
                    val existingById = latest.items.associateBy { it.id }
                    val latestFileByPkg = linkedMapOf<String, File>()
                    inspectedPairs.forEach { [pkg, file] -> latestFileByPkg[pkg] = file }
                    latestFileByPkg.keys.forEach(::stopHelperFetch)

                    val updatedExisting = mutableMapOf<String, BatchPatchItem>()
                    val newTargets = mutableListOf<BatchTarget>()
                    for ([pkg, file] in latestFileByPkg) {
                        val existing = existingById[pkg]
                        if (existing != null) {
                            val reattached = resolver.reattach(existing, file, isSimpleMode, preInspected = inspectedByPath)
                            updatedExisting[pkg] = reattached.copy(
                                target = reattached.target.copy(initialApkPath = file.absolutePath)
                            )
                        } else {
                            newTargets += BatchTarget(pkg, file.absolutePath)
                        }
                    }

                    val resolvedNew = if (newTargets.isNotEmpty()) {
                        resolver.resolve(newTargets, isSimpleMode, preInspected = inspectedByPath)
                    } else {
                        emptyList()
                    }

                    _state.update { state ->
                        if (state == null || state.phase != BatchPhase.PREFLIGHT) return@update state
                        val mergedItems = state.items.map { updatedExisting[it.id] ?: it } +
                            resolvedNew.filter { item -> state.items.none { it.id == item.id } }
                        state.copy(items = mergedItems)
                    }
                    syncSavedQueue()
                } finally {
                    _state.update { state ->
                        state?.copy(isAddingApks = false, planningProgress = null)
                    }
                }
            }
            return true
        }

        planJob?.cancel()
        stopHelperFetches()
        val restoredSaved = if (current == null || current.phase == BatchPhase.FINISHED) _savedQueue.value else null
        val kept = (current?.isPending == true && current.kept) || restoredSaved != null
        val initialPolicy = current?.takeIf { it.isPending }?.policy
            ?: restoredSaved?.policy
            ?: BatchInstallPolicy.SAVE_ONLY
        val baseTargets = when {
            current != null && current.isPending -> current.targets
            restoredSaved != null -> restoredSaved.targets
            else -> emptyList()
        }
        val baseExcluded = when {
            current != null && current.isPending -> current.items
                .filter { it.state == BatchItemState.EXCLUDED }
                .mapTo(mutableSetOf()) { it.id }
            restoredSaved != null -> restoredSaved.excluded
            else -> emptySet()
        }

        _state.value = BatchRunState(
            items = baseTargets.map { BatchPatchItem(target = it, appName = it.packageName) },
            phase = BatchPhase.PLANNING,
            policy = initialPolicy,
            planningProgress = BatchPlanningProgress(BatchPlanningStage.INSPECTING, 0, candidates.size),
            kept = kept,
        )

        planJob = scope.launch {
            val inspectedByPath = linkedMapOf<String, ApkInspectionResult>()
            val inspectedPairs = mutableListOf<Pair<String, File>>()
            withContext(Dispatchers.IO) {
                candidates.forEachIndexed { idx, file ->
                    ApkInspector.inspect(file)?.let { result ->
                        inspectedByPath[file.absolutePath] = result
                        inspectedPairs += result.packageName to file
                    }
                    _state.update { state ->
                        state?.copy(
                            planningProgress = BatchPlanningProgress(
                                stage = BatchPlanningStage.INSPECTING,
                                completed = idx + 1,
                                total = candidates.size,
                            )
                        )
                    }
                }
            }

            if (inspectedPairs.isEmpty()) {
                _state.value = null
                _errors.tryEmit(getString(Res.string.error_drop_valid_apk))
                return@launch
            }

            val incomingTargets = inspectedPairs
                .associate { [pkg, file] -> pkg to BatchTarget(pkg, file.absolutePath) }
                .values.toList()
            val mergedById = linkedMapOf<String, BatchTarget>()
            baseTargets.forEach { mergedById[it.id] = it }
            incomingTargets.forEach { mergedById[it.id] = it }
            val mergedTargets = mergedById.values.toList()
            val excludedAfterAdd = baseExcluded - incomingTargets.mapTo(mutableSetOf()) { it.id }

            _state.update { state ->
                state?.copy(
                    planningProgress = BatchPlanningProgress(
                        stage = BatchPlanningStage.RESOLVING,
                        completed = 0,
                        total = mergedTargets.size,
                    )
                )
            }

            val policy = current?.takeIf { it.isPending }?.policy
                ?: restoredSaved?.policy
                ?: configRepository.loadConfig().batchInstallPolicy

            val resolved = resolver.resolve(mergedTargets, isSimpleMode, preInspected = inspectedByPath).map { item ->
                if (item.id in excludedAfterAdd) item.excluded() else item
            }

            _state.value = BatchRunState(
                items = resolved,
                phase = BatchPhase.PREFLIGHT,
                policy = policy,
                kept = kept,
            )
            syncSavedQueue()
            fetchMissingWithHelper(isSimpleMode)
        }
        return true
    }

    /**
     * Attaches [file] as the APK source for [packageName] and re-resolves it. Stops a helper that is
     * still getting an APK for it, so its download does not replace [file] later.
     */
    fun attachApk(packageName: String, file: File, isSimpleMode: Boolean) {
        stopHelperFetch(packageName)
        scope.launch { attach(packageName, file, isSimpleMode) }
    }

    private suspend fun attach(packageName: String, file: File, isSimpleMode: Boolean) {
        withItemBusy(packageName) {
            val current = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT } ?: return@withItemBusy
            val item = current.items.firstOrNull { it.id == packageName } ?: return@withItemBusy
            val updated = resolver.reattach(item, file, isSimpleMode)
            replaceItem(updated.copy(target = updated.target.copy(initialApkPath = file.absolutePath)))
        }
    }

    /** Toggles whether [packageName] is excluded from this batch run. */
    fun toggleExcluded(packageName: String) {
        _state.update { current ->
            if (current == null || current.phase != BatchPhase.PREFLIGHT) return@update current
            current.copy(
                items = current.items.map { item ->
                    if (item.id != packageName) item
                    else if (item.state == BatchItemState.EXCLUDED) item.included()
                    else item.excluded()
                }
            )
        }
        val item = _state.value?.items?.firstOrNull { it.id == packageName }
        if (item?.state == BatchItemState.EXCLUDED) stopHelperFetch(packageName)
        scope.launch { syncSavedQueue() }
    }

    /** Allows patching [packageName] despite an unsupported APK version or build code. */
    fun forceVersion(packageName: String, isSimpleMode: Boolean) {
        scope.launch {
            withItemBusy(packageName) {
                val current = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT } ?: return@withItemBusy
                val item = current.items.firstOrNull { it.id == packageName } ?: return@withItemBusy
                val updated = resolver.forceVersion(item, isSimpleMode)
                replaceItem(updated)
            }
        }
    }

    /** Switches the Simple-mode patch source for [packageName] and persists the preference. */
    fun chooseSource(packageName: String, sourceName: String, isSimpleMode: Boolean) {
        scope.launch {
            withItemBusy(packageName) {
                configRepository.setPreferredPatchSource(packageName, sourceName)
                val current = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT } ?: return@withItemBusy
                val item = current.items.firstOrNull { it.id == packageName } ?: return@withItemBusy
                val updated = resolver.chooseSource(item, sourceName, isSimpleMode)
                replaceItem(updated)
            }
        }
    }

    /** Switches [packageName] between standard install and root mount (Expert mode). */
    fun setInstallTarget(packageName: String, useMount: Boolean, isSimpleMode: Boolean) {
        scope.launch {
            withItemBusy(packageName) {
                val current = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT } ?: return@withItemBusy
                val item = current.items.firstOrNull { it.id == packageName } ?: return@withItemBusy
                if (item.useMount == useMount) return@withItemBusy
                val updated = resolver.setInstallTarget(item, useMount, isSimpleMode)
                replaceItem(updated)
            }
        }
    }

    val canFetchWithHelper: Boolean get() = downloadHelpers.state.value.trusted.isNotEmpty()

    /** Gets the APK of [packageName] with the first trusted helper and attaches it. */
    fun fetchWithHelper(packageName: String, isSimpleMode: Boolean) {
        val helper = downloadHelpers.state.value.trusted.firstOrNull() ?: return
        queueHelperFetch(packageName, helper, isSimpleMode)
    }

    private fun stopHelperFetches() = helperFetches.keys.toList().forEach(::stopHelperFetch)

    private fun stopHelperFetch(packageName: String) {
        helperFetches.remove(packageName)?.cancel()
        updateItemById(packageName) { if (it.isFetching) it.copy(helperFetch = null) else it }
    }

    /** Gets every missing APK with the batch helper, if the user turned that on. */
    private fun fetchMissingWithHelper(isSimpleMode: Boolean) {
        val helper = downloadHelpers.state.value.batchHelper ?: return
        _state.value?.items
            ?.filter { (val state, val supportedApp, val helperFetch) ->
                state == BatchItemState.NEEDS_APK && supportedApp != null && helperFetch == null
            }
            ?.forEach { queueHelperFetch(it.id, helper, isSimpleMode) }
    }

    private fun queueHelperFetch(packageName: String, helper: DownloadHelper, isSimpleMode: Boolean) {
        val item = _state.value?.takeIf { it.phase == BatchPhase.PREFLIGHT }?.items?.firstOrNull { it.id == packageName } ?: return
        val app = item.supportedApp ?: return
        if (item.isFetching) return
        // An app without a stable version gets the newest experimental one, as the patches support no other
        val version = item.newerVersion ?: app.recommendedVersion ?: app.experimentalVersions.firstOrNull()
        val target = ApkDownloadTarget(app, version)
        updateItemById(packageName) { it.copy(helperFetch = ApkDownloadStage.Waiting) }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            // A stopped download must not touch an item that has moved on
            fun setStage(stage: ApkDownloadStage?) =
                updateItemById(packageName) { if (isActive) it.copy(helperFetch = stage) else it }

            when (val result = apkDownloads.fetch(target, helper, patchSources = null, onStage = ::setStage)) {
                is ApkFetchResult.Delivered -> {
                    // An APK can't be attached while the queue is being resolved again
                    _state.first { it?.phase != BatchPhase.PLANNING }
                    setStage(null)
                    attach(packageName, result.apk.file, isSimpleMode)
                }
                ApkFetchResult.CancelledInHelper -> setStage(ApkDownloadStage.CancelledInHelper)
                is ApkFetchResult.Failed -> setStage(ApkDownloadStage.Failed(result.problem))
            }
        }
        helperFetches.put(packageName, job)?.cancel()
        job.invokeOnCompletion { helperFetches.remove(packageName, job) }
        job.start()
    }

    private inline fun withItemBusy(packageName: String, block: () -> Unit) {
        _state.update { state -> state?.copy(busyItemIds = state.busyItemIds + packageName) }
        try {
            block()
        } finally {
            _state.update { state -> state?.copy(busyItemIds = state.busyItemIds - packageName) }
        }
    }

    /** Applies manual patch selection and option edits returned by [app.morphe.gui.ui.screens.patches.PatchSelectionScreen]. */
    fun updateSelection(packageName: String, edit: BatchSelectionEditResult) {
        _state.update { current ->
            if (current == null || current.phase != BatchPhase.PREFLIGHT) return@update current
            current.copy(
                items = current.items.map { item ->
                    if (item.id != packageName) return@map item
                    val updated = item.copy(
                        selectedByBundle = edit.selectedByBundle,
                        enabledPatchNames = edit.enabledPatchNames,
                        disabledPatchNames = edit.disabledPatchNames,
                        patchOptionValues = edit.patchOptionValues,
                        useMount = edit.useMount,
                        selectedByHand = true,
                        selectionEdited = true,
                    )
                    if (item.state == BatchItemState.EXCLUDED) {
                        updated.copy(
                            restoreState = updated.stateForSelection(item.restoreState ?: BatchItemState.READY),
                        )
                    } else {
                        updated.copy(state = updated.stateForSelection(item.state))
                    }
                }
            )
        }
    }

    /** Sets whether patched APKs should be installed automatically when the batch finishes. */
    fun setPolicy(policy: BatchInstallPolicy) {
        _state.update { current ->
            if (current == null || current.isActive) return@update current
            current.copy(policy = policy)
        }
        scope.launch {
            configRepository.setBatchInstallPolicy(policy)
            syncSavedQueue()
        }
    }

    /** Marks the current pending queue as kept so leaving preflight preserves it across sessions. */
    fun keep() {
        _state.update { current ->
            if (current == null || !current.isPending) return@update current
            current.copy(kept = true)
        }
        scope.launch { syncSavedQueue() }
    }

    /** Discards any non-running batch state and clears any persisted pending queue. */
    fun clear() {
        if (isRunning) return
        stopHelperFetches()
        planJob?.cancel()
        installJob?.cancel()
        _state.value = null
        _savedQueue.value = null
        scope.launch { configRepository.setSavedBatchQueue(null) }
    }

    /** Re-queues all unfinished (failed, cancelled, or skipped) items back into preflight. */
    fun retryUnfinished(isSimpleMode: Boolean) {
        (val items, val policy) = _state.value?.takeIf { it.phase == BatchPhase.FINISHED } ?: return
        val remaining = items.filter { it.state != BatchItemState.SUCCEEDED }
        if (remaining.isEmpty()) return

        planJob?.cancel()
        planJob = scope.launch {
            _state.value = BatchRunState(
                items = remaining,
                phase = BatchPhase.PLANNING,
                policy = policy,
                kept = false,
            )
            val resolved = remaining.map { item ->
                val cleanItem = item.copy(
                    state = item.restoreState ?: BatchItemState.READY,
                    restoreState = null,
                    message = null,
                    failureDetail = null,
                    failedPatch = null,
                    outputApkPath = null,
                    outputPackageName = null,
                    historyRecord = null,
                    installOutcome = null,
                    installMessage = null,
                    report = null,
                )
                resolver.refresh(cleanItem, isSimpleMode)
            }
            _state.value = BatchRunState(
                items = resolved,
                phase = BatchPhase.PREFLIGHT,
                policy = policy,
                kept = false,
            )
            syncSavedQueue()
            fetchMissingWithHelper(isSimpleMode)
        }
    }

    /** Starts sequential patching for all [BatchItemState.READY] items in the queue. */
    fun start(isSimpleMode: Boolean) {
        val preflight = _state.value ?: return
        if (preflight.phase != BatchPhase.PREFLIGHT || preflight.runnable.isEmpty()) return
        if (runJob?.isActive == true) return
        stopHelperFetches()

        // A started queue is no longer a kept pending queue on disk.
        _savedQueue.value = null
        scope.launch { configRepository.setSavedBatchQueue(null) }

        _state.update { current ->
            current?.copy(
                phase = BatchPhase.RUNNING,
                activeIndex = null,
                activePatchingState = null,
                autoInstallStarted = false,
                isInstallingBatch = false,
                installProgressPosition = 0,
                installProgressTotal = 0,
                kept = false,
            )
        }

        runJob = scope.launch {
            val appConfig = configRepository.loadConfig()
            val locale = FormatUtils.resolveLocale(appConfig.language)
            val engineCfg = engineConfigRepository.loadConfig()

            try {
                val itemsSnapshot = _state.value?.items ?: return@launch
                for (index in itemsSnapshot.indices) {
                    val item = _state.value?.items?.getOrNull(index) ?: continue
                    if (item.state != BatchItemState.READY) continue

                    runSingleItem(
                        index = index,
                        item = item,
                        engineCfg = engineCfg,
                        locale = locale,
                        isSimpleMode = isSimpleMode,
                    )
                }

                if (engineCfg.autoCleanupTempFiles && WorkspaceManager.hasScratchFiles()) {
                    withContext(Dispatchers.IO) { WorkspaceManager.clearScratch() }
                }

                _state.update { state ->
                    state?.copy(
                        phase = BatchPhase.FINISHED,
                        activeIndex = null,
                        activePatchingState = null,
                    )
                }

                val finishedState = _state.value
                val autoInstallStarted = maybeStartAutoInstall(engineCfg)
                if (finishedState != null) {
                    val succeeded = finishedState.succeeded
                    val failed = finishedState.failed
                    val singleAppName = finishedState.items
                        .singleOrNull { it.state == BatchItemState.SUCCEEDED || it.state == BatchItemState.FAILED }
                        ?.appName
                    val suppressForAutoInstall =
                        autoInstallStarted && failed == 0 && AppNotifier.preferences.installFinished
                    if (!suppressForAutoInstall) {
                        AppNotifier.batchPatchingFinished(succeeded, failed, singleAppName)
                    }
                }
            } catch (e: CancellationException) {
                markRemainingCancelled()
                throw e
            } finally {
                runJob = null
            }
        }
    }

    /** Cancels the active batch run, marking the active and remaining runnable items cancelled. */
    fun cancel() {
        val job = runJob ?: return
        markRemainingCancelled()
        job.cancel()
    }

    /** Installs or mounts all remaining succeeded items sequentially over ADB. */
    fun installAll() {
        val current = _state.value ?: return
        if (current.phase != BatchPhase.FINISHED || current.isInstallingBatch) return
        val targets = current.uninstalledPatchedItems.map { it.id }
        if (targets.isEmpty()) return
        launchInstallQueue(targets)
    }

    /** Installs or mounts a single succeeded item over ADB. */
    fun installItem(packageName: String) {
        (val phase, val isInstallingBatch, val items) = _state.value ?: return
        if (phase != BatchPhase.FINISHED || isInstallingBatch) return
        (val state, val outputApkPath) = items.firstOrNull { it.id == packageName } ?: return
        if (state != BatchItemState.SUCCEEDED || outputApkPath.isNullOrBlank()) return
        launchInstallQueue(listOf(packageName))
    }

    private suspend fun runSingleItem(
        index: Int,
        item: BatchPatchItem,
        engineCfg: EngineConfig,
        locale: Locale,
        isSimpleMode: Boolean,
    ) {
        val apkSource = item.source ?: return
        val activeBundles = item.activeBundles.ifEmpty { item.bundles }
        val primaryPatchFile = activeBundles.firstOrNull()?.patchFile
        val outputBaseDir = engineCfg.resolvedDefaultOutputDirectory()
            ?: originalApkStore.outputBaseFor(apkSource.file)

        val stripStatus = computeStripLibsStatus(apkSource.architectures, engineCfg.keepArchitectures)
        val sourcesSnapshot = activeBundles.map { (val sourceId, val sourceName, val version, val patchFile) ->
            PatchedAppRecord.PatchedSourceSnapshot(
                sourceId = sourceId,
                sourceName = sourceName,
                version = version ?: ApkOutputNaming.extractPatchesVersion(patchFile.name) ?: "unknown",
            )
        }

        val patchConfig = PatchEngine.Config(
            inputApk = apkSource.file,
            outputBaseDir = outputBaseDir,
            outputNameFormat = engineCfg.outputNameFormat(),
            namingPatchesFile = primaryPatchFile,
            patchFiles = activeBundles.map { it.patchFile },
            bundleScopes = activeBundles.map { (val sourceName, val patchFile) ->
                bundleScopeOf(
                    bundleFile = patchFile,
                    selectedIds = item.selectedByBundle[sourceName].orEmpty(),
                    allNames = item.enabledPatchNames + item.disabledPatchNames,
                )
            },
            enabledPatches = item.enabledPatchNames,
            disabledPatches = item.disabledPatchNames,
            flatPatchOptions = item.patchOptionValues,
            unsigned = item.useMount,
            mount = item.useMount,
            exclusiveMode = true,
            forceCompatibility = true,
            architecturesToKeep = stripStatus.architecturesToKeep(),
            failOnError = true,
            disablePurge = !engineCfg.autoCleanupTempFiles,
            keystoreDetails = engineCfg.toKeyStoreDetails(),
            validate = engineCfg.developerOptions && engineCfg.validateFingerprints,
            sdkToolsPath = if (engineCfg.developerOptions) engineCfg.resolvedAndroidSdkPath() else null,
            recordHistory = true,
            saveOriginalApk = engineCfg.saveOriginalApkMode(),
            appDisplayName = item.appName,
            historyMetadata = PatchEngine.HistoryMetadata(
                originalPackageName = item.packageName,
                displayName = item.appName,
                appVersion = apkSource.version.ifBlank { null },
                formFactor = item.formFactor,
                patchSelectionByBundle = item.selectedByBundle,
                patchOptionValues = item.patchOptionValues,
                sourcesSnapshot = sourcesSnapshot,
            ),
        )

        val [initialUiState, cpuSampler, ioSampler] = buildInitialPatchingState(
            patchConfig = patchConfig,
            item = item,
            locale = locale,
        )

        _state.update { current ->
            current?.copy(
                activeIndex = index,
                activePatchingState = initialUiState.copy(status = PatchingStatus.PATCHING),
                items = current.items.mapIndexed { i, it ->
                    if (i == index) it.copy(state = BatchItemState.RUNNING, message = null, failureDetail = null, failedPatch = null, report = null)
                    else it
                },
            )
        }

        val startTime = System.currentTimeMillis()

        val telemetryJob = scope.launch(Dispatchers.Default) {
            while (true) {
                val runtime = Runtime.getRuntime()
                val usedMemoryMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)).toInt()
                val coreLoads = cpuSampler.sample()
                val ioSample = ioSampler.sample()
                updateActivePatchingState { ui ->
                    ui.copy(
                        heapSamples = (ui.heapSamples + usedMemoryMb).takeLast(60),
                        cpuCoreLoads = coreLoads.ifEmpty { ui.cpuCoreLoads },
                        ioSamples = if (ioSample != null) (ui.ioSamples + ioSample).takeLast(60) else ui.ioSamples,
                        ioPeakKbPerSec = if (ioSample != null) maxOf(ui.ioPeakKbPerSec, ioSample.totalKbPerSec) else ui.ioPeakKbPerSec,
                    )
                }
                delay(500.milliseconds)
            }
        }

        val steps = patchConfig.steps
        val engineResult = try {
            PatchEngine.patch(
                config = patchConfig,
                onEvent = { event -> applyPatchEvent(steps, event) },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Logger.error("Batch patching failed for ${item.packageName}", t)
            val errMsg = t.message ?: t::class.simpleName ?: "Unknown error"
            val elapsed = formatElapsedDuration(System.currentTimeMillis() - startTime)
            val failedUiState = (_state.value?.activePatchingState ?: initialUiState).let { current ->
                current.copy(
                    status = PatchingStatus.FAILED,
                    error = t.stackTraceToString(),
                    packageName = item.packageName,
                    elapsedSec = elapsed,
                    logs = current.logs + LogEntry("Patching error: $errMsg", LogLevel.ERROR),
                )
            }
            updateItemAt(index) {
                it.copy(
                    state = BatchItemState.FAILED,
                    message = errMsg,
                    failureDetail = t.stackTraceToString(),
                    report = PatchRunReport(
                        outputPath = outputBaseDir?.absolutePath ?: apkSource.file.absolutePath,
                        uiState = failedUiState,
                    ),
                )
            }
            return
        } finally {
            telemetryJob.cancel()
        }

        if (engineResult.success) {
            if (!isSimpleMode || item.selectedByHand) {
                persistItemPreferences(item)
            }
            val elapsedMs = System.currentTimeMillis() - startTime
            val outputApkFile = File(engineResult.outputPath)
            val outSizeMb = if (outputApkFile.exists()) formatFileSize(outputApkFile.length(), locale) else "?"
            val completedUiState = (_state.value?.activePatchingState ?: initialUiState).copy(
                status = PatchingStatus.COMPLETED,
                progress = 1f,
                outputPath = engineResult.outputPath,
                outputSizeMb = outSizeMb,
                elapsedSec = formatElapsedDuration(elapsedMs),
            )
            val outputPkg = engineResult.historyRecord?.installedPackageName
                ?: engineResult.packageName.ifBlank { item.packageName }
            updateItemAt(index) {
                it.copy(
                    state = BatchItemState.SUCCEEDED,
                    outputApkPath = engineResult.outputPath,
                    outputPackageName = outputPkg,
                    historyRecord = engineResult.historyRecord,
                    message = null,
                    failureDetail = null,
                    failedPatch = null,
                    report = PatchRunReport(outputPath = engineResult.outputPath, uiState = completedUiState),
                )
            }
            updateActivePatchingState { completedUiState }
        } else {
            val firstFailedPatch = engineResult.failedPatches.firstOrNull()?.name
            val shortReason = resolveStepFailureMessage(engineResult)
                ?: engineResult.failureReason
                ?: firstFailedPatch?.let { getString(Res.string.patching_error_failed_patches, it) }
                ?: getString(Res.string.error_patching_unknown)
            val detail = engineResult.failureDetail
                ?: engineResult.failedPatches.joinToString("\n\n") { (val name, val error) -> "$name: $error" }.ifBlank { null }
                ?: shortReason
            val elapsed = formatElapsedDuration(System.currentTimeMillis() - startTime)
            val failedUiState = (_state.value?.activePatchingState ?: initialUiState).let { current ->
                current.copy(
                    status = PatchingStatus.FAILED,
                    error = detail,
                    failedPatch = firstFailedPatch,
                    packageName = engineResult.packageName.ifBlank { item.packageName },
                    elapsedSec = elapsed,
                    logs = current.logs + LogEntry("Patching failed: ${engineResult.failureReason ?: shortReason}", LogLevel.ERROR),
                )
            }
            updateItemAt(index) {
                it.copy(
                    state = BatchItemState.FAILED,
                    message = shortReason,
                    failureDetail = detail,
                    failedPatch = firstFailedPatch,
                    report = PatchRunReport(outputPath = engineResult.outputPath, uiState = failedUiState),
                )
            }
        }
    }

    private suspend fun buildInitialPatchingState(
        patchConfig: PatchEngine.Config,
        item: BatchPatchItem,
        locale: Locale,
    ): Triple<PatchingUiState, CpuUsageSampler, IoUsageSampler> = withContext(Dispatchers.IO) {
        val osName = System.getProperty("os.name") ?: "Unknown OS"
        val osArch = System.getProperty("os.arch") ?: "Unknown Arch"
        val maxMemoryMb = (Runtime.getRuntime().maxMemory() / (1024 * 1024)).toInt()
        val inputFile = patchConfig.inputApk
        val apkSizeMb = if (inputFile.exists()) formatFileSize(inputFile.length(), locale) else "?"
        val parentFile = patchConfig.outputBaseDir
            ?: patchConfig.outputApk?.parentFile
            ?: inputFile.parentFile
            ?: File(System.getProperty("user.home"))
        val storageFreeInfo = "${formatFileSize(parentFile.usableSpace, locale)} / ${formatFileSize(parentFile.totalSpace, locale)}"
        val osBean = ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean
        val ramFreeInfo = "${formatFileSize(osBean.freePhysicalMemorySize, locale)} / ${formatFileSize(osBean.totalPhysicalMemorySize, locale)}"
        val activeBundles = item.activeBundles.ifEmpty { item.bundles }
        val sourcesName = activeBundles.joinToString(", ") { PatchSourceNaming.sanitize(it.sourceName) }
        val sourcesVersion = activeBundles.joinToString(", ") { (val version, val patchFile) ->
            version ?: ApkOutputNaming.extractPatchesVersion(patchFile.name) ?: "?"
        }
        val nativeLibs = if (patchConfig.architecturesToKeep.isNotEmpty()) {
            getString(Res.string.patching_banner_native_libs_kept)
        } else {
            getString(Res.string.patching_banner_native_libs_stripped)
        }
        val cpu = CpuUsageSampler()
        val io = IoUsageSampler()

        Triple(
            PatchingUiState(
                status = PatchingStatus.PREPARING,
                totalPatches = patchConfig.enabledPatches.size,
                heapLimitMb = maxMemoryMb,
                apkSizeMb = apkSizeMb,
                androidVersion = osName,
                deviceManufacturer = osArch,
                appVersion = item.version?.ifBlank { "?" } ?: "?",
                patchesSourceName = sourcesName,
                patchesVersion = sourcesVersion,
                isSplit = BundleFormats.isBundle(inputFile) || inputFile.isDirectory,
                storageFreeInfo = storageFreeInfo,
                ramFreeInfo = ramFreeInfo,
                desktopVersion = UpdateChecker.currentVersion() ?: "?",
                patcherVersion = currentPatcherVersion ?: "?",
                nativeLibs = nativeLibs,
                logicalCoreCount = cpu.logicalProcessorCount,
            ),
            cpu,
            io,
        )
    }

    private fun applyPatchEvent(steps: List<PatchEngine.PatchStep>, event: PatchEvent) {
        updateActivePatchingState { ui ->
            when (event) {
                is PatchEvent.Log -> {
                    val level = when (event.level) {
                        Logger.Level.DEBUG, Logger.Level.INFO -> LogLevel.INFO
                        Logger.Level.WARN -> LogLevel.WARNING
                        Logger.Level.ERROR -> LogLevel.ERROR
                    }
                    ui.copy(logs = ui.logs + LogEntry(event.message, level))
                }
                is PatchEvent.StepStarted -> {
                    val next = ui.copy(currentStep = event.step)
                    next.copy(progress = maxOf(next.progress, runProgress(steps, event.step, next.patchedCount, next.totalPatches, next.taskFractions)))
                }
                is PatchEvent.PatchApplied -> {
                    val next = ui.copy(patchedCount = ui.patchedCount + 1)
                    val step = next.currentStep
                    if (step != null) {
                        next.copy(progress = maxOf(next.progress, runProgress(steps, step, next.patchedCount, next.totalPatches, next.taskFractions)))
                    } else {
                        next
                    }
                }
                is PatchEvent.TaskProgress -> {
                    val fraction = if (event.total > 0) event.done.toFloat() / event.total else 0f
                    val nextFractions = ui.taskFractions + (event.task to maxOf(ui.taskFractions[event.task] ?: 0f, fraction))
                    val next = ui.copy(
                        taskFractions = nextFractions,
                        runningTask = TaskStatus(event.task, event.done, event.total).takeIf { event.done < event.total },
                    )
                    val step = next.currentStep
                    if (step != null) {
                        next.copy(progress = maxOf(next.progress, runProgress(steps, step, next.patchedCount, next.totalPatches, nextFractions)))
                    } else {
                        next
                    }
                }
            }
        }
    }

    private suspend fun persistItemPreferences(item: BatchPatchItem) = withContext(Dispatchers.IO) {
        try {
            val allPatches = item.bundles.map { bundle ->
                try {
                    SupportedAppCatalog.loadPatches(bundle.patchFile, item.packageName)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val buildPatches = item.source?.let { allPatches.forBuildIn(item.packageName, it.file) } ?: allPatches
            val declaredTypes = buildPatches.flatten()
                .associate { (val name, val options) -> name to options.associate { (val key, val valueType) -> key to valueType } }
            val groupedOptions = groupFlatOptionsToJson(item.patchOptionValues, declaredTypes)

            for ([index, bundle] in item.bundles.withIndex()) {
                val patches = buildPatches[index]
                val selectedIds = item.selectedByBundle[bundle.sourceName].orEmpty()
                val enabled = patches.filter { it.uniqueId in selectedIds }.mapTo(mutableSetOf()) { it.name }
                val disabled = patches.filterNot { it.uniqueId in selectedIds }.mapTo(mutableSetOf()) { it.name }
                val namesInBundle = patches.mapTo(mutableSetOf()) { it.name }.ifEmpty { bundle.patchNames }
                val scopedOptions = groupedOptions.filterKeys { it in namesInBundle }
                // Preferences are shared across form factors of the same app, so preserve patches from other builds.
                val otherBuildPatches = allPatches[index].mapTo(mutableSetOf()) { it.name } - namesInBundle

                seenPatchesRepository.save(item.packageName, bundle.sourceName, namesInBundle, keeping = otherBuildPatches)
                preferencesRepository.save(
                    sourceName = bundle.sourceName,
                    packageName = item.packageName,
                    enabledPatchNames = enabled,
                    disabledPatchNames = disabled,
                    options = scopedOptions,
                    keeping = otherBuildPatches,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warn("Failed to persist batch preferences for ${item.packageName}: ${e.message}")
        }
    }

    private fun maybeStartAutoInstall(engineCfg: EngineConfig): Boolean {
        val current = _state.value ?: return false
        if (current.policy != BatchInstallPolicy.INSTALL_AFTER) return false
        if (current.autoInstallStarted || current.patchedItems.isEmpty()) return false
        if (!engineCfg.autoStartAdb) return false

        val readyDevice = DeviceMonitor.state.value.selectedDevice?.takeIf { it.isReady }
            ?: DeviceMonitor.state.value.devices.firstOrNull { it.isReady }
            ?: return false

        Logger.info("Auto-installing ${current.patchedItems.size} batch-patched app(s) on ${readyDevice.displayName}")
        _state.update { it?.copy(autoInstallStarted = true) }
        launchInstallQueue(current.patchedItems.map { it.id })
        return true
    }

    private fun launchInstallQueue(packageIds: List<String>) {
        if (packageIds.isEmpty()) return
        val singleItem = if (packageIds.size == 1) {
            _state.value?.items?.firstOrNull { it.id == packageIds.first() }
        } else {
            null
        }
        installJob?.cancel()
        installJob = scope.launch {
            val device = DeviceMonitor.state.value.selectedDevice?.takeIf { it.isReady }
                ?: DeviceMonitor.state.value.devices.firstOrNull { it.isReady }

            if (device == null) {
                val msg = AdbException("No connected devices found", AdbErrorCode.NO_DEVICES).getUserMessage()
                _state.update { current ->
                    current?.copy(
                        items = current.items.map { item ->
                            if (item.id in packageIds) {
                                item.copy(installOutcome = BatchInstallOutcome.FAILED, installMessage = msg)
                            } else {
                                item
                            }
                        }
                    )
                }
                AppNotifier.batchInstallFinished(
                    installed = 0,
                    failed = packageIds.size,
                    deviceName = "",
                    singleAppName = singleItem?.appName,
                    singleItemIsMount = singleItem?.useMount == true,
                )
                return@launch
            }

            val engineCfg = engineConfigRepository.loadConfig()
            val total = packageIds.size
            _state.update { current ->
                current?.copy(
                    isInstallingBatch = true,
                    installProgressPosition = 0,
                    installProgressTotal = total,
                )
            }

            try {
                var installedCount = 0
                var failedCount = 0
                packageIds.forEachIndexed { idx, pkgId ->
                    val item = _state.value?.items?.firstOrNull { it.id == pkgId } ?: return@forEachIndexed
                    val apkPath = item.outputApkPath ?: return@forEachIndexed
                    val apkFile = File(apkPath)

                    _state.update { current ->
                        current?.copy(
                            installProgressPosition = idx + 1,
                            items = current.items.map { entry ->
                                if (entry.id == pkgId) {
                                    entry.copy(installOutcome = BatchInstallOutcome.INSTALLING, installMessage = null)
                                } else {
                                    entry
                                }
                            },
                        )
                    }

                    val installResult = if (item.useMount) {
                        val mountPkg = item.outputPackageName
                            ?: withContext(Dispatchers.IO) { ApkInspector.inspect(apkFile)?.packageName }
                            ?: item.packageName
                        adbManager.mountApk(
                            apkFile = apkFile,
                            packageName = mountPkg,
                            deviceId = device.id,
                        )
                    } else {
                        adbManager.installPatchedApk(
                            apkPath = apkPath,
                            deviceId = device.id,
                            config = engineCfg,
                            links = item.historyRecord?.linkTargets
                                ?: LinkTargets(patchedPackage = item.outputPackageName ?: item.packageName, stockPackage = item.packageName),
                        )
                    }

                    installResult.fold(
                        onSuccess = {
                            installedCount++
                            updateItemById(pkgId) {
                                it.copy(installOutcome = BatchInstallOutcome.INSTALLED, installMessage = null)
                            }
                        },
                        onFailure = { error ->
                            failedCount++
                            val userMsg = (error as? AdbException)?.getUserMessage()
                                ?: error.message
                                ?: getString(Res.string.error_patching_unknown)
                            updateItemById(pkgId) {
                                it.copy(installOutcome = BatchInstallOutcome.FAILED, installMessage = userMsg)
                            }
                        },
                    )
                }
                AppNotifier.batchInstallFinished(
                    installed = installedCount,
                    failed = failedCount,
                    deviceName = device.displayName,
                    singleAppName = singleItem?.appName,
                    singleItemIsMount = singleItem?.useMount == true,
                )
            } finally {
                _state.update { current ->
                    current?.copy(
                        isInstallingBatch = false,
                        installProgressPosition = 0,
                        installProgressTotal = 0,
                    )
                }
                installJob = null
            }
        }
    }

    private fun markRemainingCancelled() {
        _state.update { current ->
            if (current == null) return@update null
            current.copy(
                phase = BatchPhase.FINISHED,
                activeIndex = null,
                activePatchingState = null,
                items = current.items.map { item ->
                    if (item.state == BatchItemState.RUNNING || item.state == BatchItemState.READY) {
                        item.copy(state = BatchItemState.CANCELLED)
                    } else {
                        item
                    }
                },
            )
        }
    }

    private fun replaceItem(updated: BatchPatchItem) {
        _state.update { current ->
            current?.copy(items = current.items.map { if (it.id == updated.id) updated.keepingFetchOf(it) else it })
        }
    }

    private fun updateItemAt(index: Int, transform: (BatchPatchItem) -> BatchPatchItem) {
        _state.update { current ->
            current?.copy(
                items = current.items.mapIndexed { i, item -> if (i == index) transform(item) else item }
            )
        }
    }

    private fun updateItemById(packageId: String, transform: (BatchPatchItem) -> BatchPatchItem) {
        _state.update { current ->
            current?.copy(
                items = current.items.map { item -> if (item.id == packageId) transform(item) else item }
            )
        }
    }

    private fun updateActivePatchingState(transform: (PatchingUiState) -> PatchingUiState) {
        _state.update { current ->
            val ui = current?.activePatchingState ?: return@update current
            current.copy(activePatchingState = transform(ui))
        }
    }

    private suspend fun syncSavedQueue() {
        val toSave = _state.value?.savedQueue
        _savedQueue.value = toSave
        configRepository.setSavedBatchQueue(toSave)
    }
}
