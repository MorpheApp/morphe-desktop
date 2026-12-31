/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchedAppStore
import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.config.ForeignKeyAction
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.util.AdbDevice
import app.morphe.engine.util.AdbErrorCode
import app.morphe.engine.util.AdbException
import app.morphe.engine.util.AdbManager
import app.morphe.engine.util.KeystoreService
import app.morphe.engine.util.LinkTargets
import app.morphe.engine.util.Logger
import app.morphe.engine.util.PatchedInstallStep
import app.morphe.engine.util.PatchedInstallStepState
import app.morphe.engine.util.deletePatchedApk
import app.morphe.engine.util.installPatchedApk
import app.morphe.engine.util.isForeignKeyConflict
import app.morphe.engine.util.plannedInstallSteps
import app.morphe.engine.workspace.WorkspaceManager
import app.morphe.gui.ui.screens.patching.PatchRunReport
import app.morphe.gui.ui.screens.patching.PatchingSessionSnapshot
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.getUserMessage
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the handoff from this computer to the phone stands. */
enum class HandoffPhase { ADB_OFF, NO_DEVICE, READY, INSTALLING, INSTALLED, FAILED }

/** What's already on a phone, checked before installing so surprises show up front. */
sealed interface PhoneCheck {
    data object Checking : PhoneCheck
    data object Fresh : PhoneCheck
    data class Update(val version: String?) : PhoneCheck
    data class Installed(val version: String?) : PhoneCheck
    data object NextToStock : PhoneCheck
    data class OtherKey(val version: String?) : PhoneCheck
    data object MountReady : PhoneCheck
    data object MountMissing : PhoneCheck
    data class MountVersionMismatch(val deviceVersion: String) : PhoneCheck

    val isWarning: Boolean get() = this is OtherKey || this is MountMissing || this is MountVersionMismatch
}

enum class HandoffStep { REPLACE_OLD, INSTALL, UPDATE, MOUNT, ROUTE_LINKS, DELETE_APK }

enum class StepState { QUEUED, RUNNING, DONE, FAILED, SKIPPED }

data class StepStatus(val step: HandoffStep, val state: StepState = StepState.QUEUED, val at: Long? = null)

enum class FailureKind { OTHER_KEY, VERSION_MISMATCH, NO_STOCK_APP, NO_SPACE, OTHER }

data class InstallFailure(val kind: FailureKind, val message: String, val raw: String)

enum class RunStatus { RUNNING, DONE, FAILED }

data class DeviceRun(
    val deviceId: String,
    val deviceName: String,
    val steps: List<StepStatus>,
    val status: RunStatus = RunStatus.RUNNING,
    val failure: InstallFailure? = null,
    val output: String = "",
)

data class HandoffRun(
    val devices: List<DeviceRun>,
    val replacing: Boolean,
    val auto: Boolean,
    val delete: StepStatus?,
) {
    val isActive: Boolean
        get() = devices.any { it.status == RunStatus.RUNNING } || delete?.state == StepState.QUEUED || delete?.state == StepState.RUNNING
}

/** The patched app as this computer has it. */
data class ResultApp(
    val name: String,
    val packageName: String,
    val stockPackage: String,
    val version: String?,
    val sizeBytes: Long,
    val patchCount: Int?,
    val patchSources: String?,
    val defaultKey: Boolean?,
    val keyFingerprint: String?,
    val originalKept: Boolean,
)

sealed interface TempFiles {
    data object None : TempFiles
    data class AutoCleaned(val bytes: Long) : TempFiles
    data class Left(val bytes: Long) : TempFiles
    data class Cleaned(val bytes: Long) : TempFiles
}

enum class LinkStatus { PENDING, RUNNING, ROUTED, RESTORED, FAILED }

enum class ApkFate { PRESENT, DELETED_AFTER_INSTALL, DELETED_AFTER_FAILURE, DELETED_BY_YOU }

/** One-off messages for the screen to show briefly. */
sealed interface ResultNotice {
    data class Opened(val deviceName: String) : ResultNotice
    data class OpenFailed(val message: String) : ResultNotice
    data class Unmounted(val deviceName: String) : ResultNotice
    data class TempCleaned(val bytes: Long) : ResultNotice
    data class ApkDeleted(val fileName: String) : ResultNotice
    data object LinksRestored : ResultNotice
    data class ActionFailed(val message: String) : ResultNotice
}

data class ResultUiState(
    val outputPath: String,
    val isMount: Boolean,
    val patchDuration: String?,
    val app: ResultApp? = null,
    val config: EngineConfig = EngineConfig(),
    val apk: ApkFate = ApkFate.PRESENT,
    val temp: TempFiles = TempFiles.None,
    val adbEnabled: Boolean = true,
    val adbAvailable: Boolean? = null,
    val devices: List<AdbDevice> = emptyList(),
    val selectedId: String? = null,
    val picks: Set<String> = emptySet(),
    val checks: Map<String, PhoneCheck> = emptyMap(),
    val run: HandoffRun? = null,
    val confirmingReplace: Boolean = false,
    val links: LinkStatus = LinkStatus.PENDING,
) {
    val readyDevices: List<AdbDevice> get() = devices.filter { it.isReady }

    /** True with more than one phone ready, when several can be picked at once. */
    val multiDevice: Boolean get() = readyDevices.size > 1

    /** The phones an install goes to now. */
    val targets: List<AdbDevice>
        get() {
            val ready = readyDevices
            if (multiDevice) ready.filter { it.id in picks }.takeIf { it.isNotEmpty() }?.let { return it }
            val one = ready.firstOrNull { it.id == selectedId } ?: ready.firstOrNull()
            return listOfNotNull(one)
        }

    val phase: HandoffPhase
        get() {
            val run = run
            if (run != null) {
                return when {
                    run.isActive -> HandoffPhase.INSTALLING
                    run.devices.any { it.status == RunStatus.FAILED } -> HandoffPhase.FAILED
                    else -> HandoffPhase.INSTALLED
                }
            }
            if (!adbEnabled || adbAvailable == false) return HandoffPhase.ADB_OFF
            return if (readyDevices.isEmpty()) HandoffPhase.NO_DEVICE else HandoffPhase.READY
        }

    /** True when some phones got the app and some didn't. */
    val partial: Boolean
        get() = run?.let { r -> r.devices.any { it.status == RunStatus.DONE } && r.devices.any { it.status == RunStatus.FAILED } } == true

    /** The phone in [targets] that has the app signed with another key, when installing would fail over it. */
    val otherKeyTarget: AdbDevice?
        get() = if (isMount) null else targets.firstOrNull { checks[it.id] is PhoneCheck.OtherKey }

    val apkExists: Boolean get() = apk == ApkFate.PRESENT
}

private fun pathsMatch(storedPath: String, file: File): Boolean =
    storedPath == file.path || storedPath == file.absolutePath || File(storedPath).absolutePath == file.absolutePath

internal fun seedResultApp(
    outputPath: String,
    cachedRecords: List<PatchedAppRecord>,
    snapshot: PatchingSessionSnapshot,
    report: PatchRunReport?,
    cachedConfig: EngineConfig?,
): ResultApp? {
    val file = File(outputPath)
    val defaultKey = cachedConfig?.let { it.keystorePath == null }
    val record = cachedRecords.firstOrNull { pathsMatch(it.outputApkPath, file) }
    if (record != null) {
        return ResultApp(
            name = record.displayName,
            packageName = record.installedPackageName,
            stockPackage = record.packageName,
            version = record.apkVersion,
            sizeBytes = record.outputApkSize.takeIf { it > 0L } ?: 0L,
            patchCount = record.patchSelectionByBundle.values.sumOf { it.size },
            patchSources = record.sourcesSnapshot
                .joinToString(", ") { (val sourceName, val version) -> "$sourceName $version" }
                .ifBlank { null },
            defaultKey = defaultKey,
            keyFingerprint = null,
            originalKept = false,
        )
    }
    val matchesSnapshot = report != null || snapshot.outputPath?.let { pathsMatch(it, file) } == true
    val name = snapshot.appName?.takeIf { it.isNotBlank() && matchesSnapshot }
    val reportState = report?.uiState
    val pkg = reportState?.packageName?.takeIf { it.isNotBlank() }
    if (name == null && pkg == null) return null
    val resolvedPkg = pkg ?: file.nameWithoutExtension
    val patchSources = reportState?.patchesSourceName?.takeIf { it.isNotBlank() }?.let { source ->
        listOfNotNull(source, reportState.patchesVersion.takeIf { it.isNotBlank() && it != "?" }).joinToString(" ")
    }
    return ResultApp(
        name = name ?: resolvedPkg,
        packageName = resolvedPkg,
        stockPackage = resolvedPkg,
        version = reportState?.appVersion?.takeIf { it.isNotBlank() && it != "?" },
        sizeBytes = 0L,
        patchCount = reportState?.totalPatches?.takeIf { it > 0 },
        patchSources = patchSources,
        defaultKey = defaultKey,
        keyFingerprint = null,
        originalKept = false,
    )
}

/** Puts a freshly patched app on the user's phones and tidies up after it. */
class ResultViewModel(
    outputPath: String,
    isMount: Boolean,
    patchDuration: String?,
    adbEnabled: Boolean,
    private val adbManager: AdbManager,
    private val engineConfigRepository: EngineConfigRepository,
    private val sessionTracker: PatchingSessionTracker,
    private val patchedAppStore: PatchedAppStore = PatchedAppStore.shared,
) : ViewModel() {
    private val _state = MutableStateFlow(
        run {
            val cachedConfig = engineConfigRepository.configFlow.value
            ResultUiState(
                outputPath = outputPath,
                isMount = isMount,
                patchDuration = patchDuration,
                app = seedResultApp(
                    outputPath = outputPath,
                    cachedRecords = patchedAppStore.cachedAll(),
                    snapshot = sessionTracker.state.value,
                    report = sessionTracker.reportFor(outputPath),
                    cachedConfig = cachedConfig,
                ),
                config = cachedConfig ?: EngineConfig(),
                adbEnabled = adbEnabled,
            )
        },
    )
    val state: StateFlow<ResultUiState> = _state.asStateFlow()

    private val _notices = Channel<ResultNotice>(Channel.BUFFERED)
    val notices = _notices.receiveAsFlow()

    private var ourSignatureIds: Set<String> = emptySet()
    private var loaded = false
    private var autoInstallTried = false
    private val checkedDevices = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            load()
            DeviceMonitor.state.collect { (val devices, val selectedDevice, val isAdbAvailable) ->
                _state.update { current ->
                    val readyIds = devices.filter { it.isReady }.map { it.id }.toSet()
                    val picks = current.picks.intersect(readyIds).ifEmpty {
                        listOfNotNull(selectedDevice?.id?.takeIf { it in readyIds } ?: readyIds.firstOrNull()).toSet()
                    }
                    current.copy(
                        devices = devices,
                        selectedId = selectedDevice?.id,
                        adbAvailable = isAdbAvailable,
                        picks = picks,
                    )
                }
                checkNewDevices()
            }
        }
    }

    fun setAdbEnabled(enabled: Boolean) {
        if (_state.value.adbEnabled == enabled) return
        _state.update { it.copy(adbEnabled = enabled) }
        maybeAutoInstall()
    }

    private suspend fun load() {
        val outputPath = _state.value.outputPath
        val config = engineConfigRepository.loadConfig()
        viewModelScope.launch {
            val temp = withContext(Dispatchers.IO) {
                if (!WorkspaceManager.hasScratchFiles()) return@withContext TempFiles.None
                val size = WorkspaceManager.getScratchSize()
                if (config.autoCleanupTempFiles) {
                    WorkspaceManager.clearScratch()
                    Logger.info("Auto-cleaned temp files after successful patching")
                    TempFiles.AutoCleaned(size)
                } else {
                    TempFiles.Left(size)
                }
            }
            _state.update { it.copy(temp = temp) }
        }
        val app = withContext(Dispatchers.IO) { readApp(File(outputPath), config) }
        ourSignatureIds = runCatching { KeystoreService.shared.getKnownSignatureIds() }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptySet())
        _state.update {
            it.copy(
                app = app,
                config = config,
                apk = if (File(outputPath).isFile) ApkFate.PRESENT else ApkFate.DELETED_BY_YOU,
            )
        }
        loaded = true
        checkNewDevices()
    }

    private suspend fun readApp(file: File, config: EngineConfig): ResultApp {
        val record = runCatching { patchedAppStore.getAll() }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptyList())
            .firstOrNull { pathsMatch(it.outputApkPath, file) }
        val inspected = if (record == null || record.apkVersion.isBlank()) {
            runCatching { ApkInspector.inspect(file) }.getOrNull()
        } else {
            null
        }
        val signing = config.signingKeyStoreDetails()
        val fingerprint = signing.keyStore.takeIf { it.isFile }?.let { keystore ->
            runCatching {
                KeystoreService.shared.inspectKeystore(keystore, signing.keyStorePassword, signing.alias, signing.password)
            }.getOrNull()?.sha256Fingerprint?.takeIf { it.isNotBlank() }
        }
        val packageName = record?.installedPackageName ?: inspected?.packageName ?: file.nameWithoutExtension
        return ResultApp(
            name = record?.displayName ?: inspected?.applicationLabel ?: _state.value.app?.name ?: file.nameWithoutExtension,
            packageName = packageName,
            stockPackage = record?.packageName ?: packageName,
            version = record?.apkVersion ?: inspected?.versionName,
            sizeBytes = file.length(),
            patchCount = record?.patchSelectionByBundle?.values?.sumOf { it.size },
            patchSources = record?.sourcesSnapshot?.joinToString(", ") { (val sourceName, val version) -> "$sourceName $version" }?.ifBlank { null },
            defaultKey = config.keystorePath == null,
            keyFingerprint = fingerprint,
            originalKept = OriginalApkStore.shared.findFor(record?.packageName ?: packageName) != null,
        )
    }

    private fun checkNewDevices() {
        if (!loaded) return
        val current = _state.value
        val app = current.app ?: return
        current.readyDevices.filter { it.id !in checkedDevices }.forEach { device ->
            checkedDevices += device.id
            _state.update { it.copy(checks = it.checks + (device.id to PhoneCheck.Checking)) }
            viewModelScope.launch {
                val check = checkPhone(device, app, current.isMount)
                _state.update { it.copy(checks = it.checks + (device.id to check)) }
                maybeAutoInstall()
            }
        }
        maybeAutoInstall()
    }

    private suspend fun checkPhone(device: AdbDevice, app: ResultApp, isMount: Boolean): PhoneCheck {
        val installed = adbManager.listInstalledPackages(device.id).getOrNull() ?: return PhoneCheck.Fresh
        if (isMount) {
            if (app.packageName !in installed) return PhoneCheck.MountMissing
            val stockVersion = adbManager.getInstalledPackageInfo(device.id, app.packageName)?.first
            return if (stockVersion == null || app.version == null || stockVersion == app.version) PhoneCheck.MountReady
            else PhoneCheck.MountVersionMismatch(stockVersion)
        }
        if (app.packageName in installed) {
            val [version, signatureId] = adbManager.getInstalledPackageInfo(device.id, app.packageName) ?: (null to null)
            return when {
                signatureId == null || ourSignatureIds.isEmpty() -> PhoneCheck.Installed(version)
                signatureId in ourSignatureIds -> PhoneCheck.Update(version)
                else -> PhoneCheck.OtherKey(version)
            }
        }
        if (app.stockPackage != app.packageName && app.stockPackage in installed) return PhoneCheck.NextToStock
        return PhoneCheck.Fresh
    }

    private fun maybeAutoInstall() {
        val current = _state.value
        if (!loaded || autoInstallTried || !current.config.autoInstallAfterPatching) return
        if (current.phase != HandoffPhase.READY || !current.apkExists) return
        val targetChecks = current.targets.map { current.checks[it.id] }
        if (targetChecks.any { it == null || it == PhoneCheck.Checking }) return
        autoInstallTried = true
        if (targetChecks.any { it?.isWarning == true }) return
        install(auto = true)
    }

    fun select(deviceId: String) {
        val device = _state.value.devices.firstOrNull { it.id == deviceId && it.isReady } ?: return
        DeviceMonitor.selectDevice(device)
        _state.update { it.copy(selectedId = deviceId, confirmingReplace = false) }
    }

    fun togglePick(deviceId: String) {
        _state.update { current ->
            val picks = if (deviceId in current.picks) current.picks - deviceId else current.picks + deviceId
            if (picks.isEmpty()) current else current.copy(picks = picks, confirmingReplace = false)
        }
    }

    fun askToReplace(ask: Boolean) {
        _state.update { it.copy(confirmingReplace = ask) }
    }

    /** Installs on the target phones, or after a partial failure, on the ones that failed. With [replace], uninstalls a copy signed with another key first. */
    fun install(replace: Boolean = false, auto: Boolean = false) {
        val current = _state.value
        if (current.run?.isActive == true || !current.apkExists) return
        val app = current.app ?: return
        val failedIds = current.run?.devices?.filter { it.status == RunStatus.FAILED }?.map { it.deviceId }?.toSet()
        val targets = if (current.partial && failedIds != null) current.readyDevices.filter { it.id in failedIds } else current.targets
        if (targets.isEmpty()) return

        val config = current.config
        val links = if (current.isMount) null else LinkTargets(app.packageName, app.stockPackage)
        val runs = targets.map { device ->
            val failedOnKey = current.run?.devices?.any { (val deviceId, val failure) -> deviceId == device.id && failure?.kind == FailureKind.OTHER_KEY } == true
            val replacing = replace && (current.checks[device.id] is PhoneCheck.OtherKey || failedOnKey)
            DeviceRun(device.id, device.displayName, plannedSteps(current, device, config, replacing, links))
        }
        val keepFor = if (current.partial) current.run?.devices.orEmpty().filter { it.status == RunStatus.DONE } else emptyList()
        val delete = if (!current.isMount && config.deleteApkAfterInstall != DeleteApkAfterInstall.KEEP) StepStatus(HandoffStep.DELETE_APK) else null
        _state.update {
            it.copy(
                run = HandoffRun(keepFor + runs, replacing = replace, auto = auto, delete = delete),
                confirmingReplace = false,
                links = if (it.links == LinkStatus.ROUTED) LinkStatus.ROUTED else LinkStatus.PENDING,
            )
        }

        viewModelScope.launch {
            val results = targets.map { device ->
                async { runOn(device, app, config, replace, links) }
            }.awaitAll()
            val everywhere = results.all { it } && keepFor.all { it.status == RunStatus.DONE }
            if (delete != null) {
                updateDelete(StepState.RUNNING)
                val deleted = deletePatchedApk(_state.value.outputPath, config.deleteApkAfterInstall, installed = everywhere)
                updateDelete(if (deleted) StepState.DONE else StepState.SKIPPED)
                if (deleted) {
                    _state.update { it.copy(apk = if (everywhere) ApkFate.DELETED_AFTER_INSTALL else ApkFate.DELETED_AFTER_FAILURE) }
                }
            }
            val names = targets.joinToString(", ") { it.displayName }
            AppNotifier.installFinished(
                appName = app.name,
                deviceNames = names,
                succeeded = results.count { it },
                total = results.size,
                isMount = current.isMount,
            )
        }
    }

    private fun plannedSteps(
        state: ResultUiState,
        device: AdbDevice,
        config: EngineConfig,
        replacing: Boolean,
        links: LinkTargets?,
    ): List<StepStatus> {
        if (state.isMount) return listOf(StepStatus(HandoffStep.MOUNT))
        val update = state.checks[device.id] is PhoneCheck.Update
        return plannedInstallSteps(config, replaceFirst = replacing, links = links, deleteApk = false).map { step ->
            StepStatus(step.toHandoff(update))
        }
    }

    private suspend fun runOn(device: AdbDevice, app: ResultApp, config: EngineConfig, replace: Boolean, links: LinkTargets?): Boolean {
        val replacing = replace && _state.value.run?.devices?.firstOrNull { it.deviceId == device.id }?.steps?.any { it.step == HandoffStep.REPLACE_OLD } == true
        val result = if (_state.value.isMount) {
            updateStep(device.id, HandoffStep.MOUNT, StepState.RUNNING)
            adbManager.mountApk(File(_state.value.outputPath), app.packageName, device.id).also {
                updateStep(device.id, HandoffStep.MOUNT, if (it.isSuccess) StepState.DONE else StepState.FAILED)
            }
        } else {
            val update = _state.value.checks[device.id] is PhoneCheck.Update
            adbManager.installPatchedApk(
                apkPath = _state.value.outputPath,
                deviceId = device.id,
                config = config,
                replaceForeignKey = replacing || config.foreignKeyAction == ForeignKeyAction.REPLACE,
                replaceFirst = replacing,
                links = links,
                deleteApk = false,
                onStep = { step, stepState ->
                    updateStep(device.id, step.toHandoff(update), stepState.toStepState())
                    if (step == PatchedInstallStep.ROUTE_LINKS && stepState != PatchedInstallStepState.RUNNING) {
                        _state.update {
                            it.copy(links = if (stepState == PatchedInstallStepState.DONE) LinkStatus.ROUTED else LinkStatus.FAILED)
                        }
                    }
                },
                onProgress = { line -> updateRun(device.id) { it.copy(output = line.trim()) } },
            )
        }
        val failure = result.exceptionOrNull()?.let { describe(it, device) }
        updateRun(device.id) { run ->
            run.copy(
                status = if (failure == null) RunStatus.DONE else RunStatus.FAILED,
                failure = failure,
                steps = run.steps.map { if (it.state == StepState.QUEUED) it.copy(state = StepState.SKIPPED) else it },
            )
        }
        if (failure == null) {
            checkedDevices -= device.id
            _state.update { it.copy(checks = it.checks - device.id) }
        }
        return failure == null
    }

    private suspend fun describe(error: Throwable, device: AdbDevice): InstallFailure {
        val code = (error as? AdbException)?.errorCode
        val kind = when {
            error.isForeignKeyConflict -> FailureKind.OTHER_KEY
            code == AdbErrorCode.ROOT_MOUNT_VERSION_MISMATCH -> FailureKind.VERSION_MISMATCH
            code == AdbErrorCode.STOCK_APP_NOT_INSTALLED -> FailureKind.NO_STOCK_APP
            code == AdbErrorCode.INSTALL_STORAGE -> FailureKind.NO_SPACE
            else -> FailureKind.OTHER
        }
        val message = (error as? AdbException)?.getUserMessage() ?: error.message.orEmpty()
        Logger.warn("Install on ${device.id} failed: ${error.message}")
        return InstallFailure(kind, message, error.message.orEmpty())
    }

    private fun updateStep(deviceId: String, step: HandoffStep, state: StepState) {
        updateRun(deviceId) { run ->
            val now = System.currentTimeMillis()
            val steps = if (run.steps.any { it.step == step }) {
                run.steps.map { if (it.step == step) it.copy(state = state, at = now) else it }
            } else {
                val index = run.steps.indexOfFirst { it.step == HandoffStep.INSTALL || it.step == HandoffStep.UPDATE }.coerceAtLeast(0)
                run.steps.toMutableList().apply { add(index, StepStatus(step, state, now)) }
            }
            run.copy(steps = steps)
        }
    }

    private fun updateRun(deviceId: String, transform: (DeviceRun) -> DeviceRun) {
        _state.update { current ->
            val run = current.run ?: return@update current
            current.copy(run = run.copy(devices = run.devices.map { if (it.deviceId == deviceId) transform(it) else it }))
        }
    }

    private fun updateDelete(state: StepState) {
        _state.update { current ->
            val run = current.run ?: return@update current
            current.copy(run = run.copy(delete = run.delete?.copy(state = state, at = System.currentTimeMillis())))
        }
    }

    /** Back to choosing a phone, to put the same APK on another one. */
    fun installElsewhere() {
        if (!_state.value.apkExists) return
        _state.update { it.copy(run = null, confirmingReplace = false) }
        checkNewDevices()
    }

    fun openOnPhone() {
        (val app, val run) = _state.value
        if (app == null) return
        val installedOn = run?.devices?.filter { it.status == RunStatus.DONE }.orEmpty()
        viewModelScope.launch {
            installedOn.forEach { (val deviceId, val deviceName) ->
                adbManager.launchApp(deviceId, app.packageName).fold(
                    onSuccess = { _notices.send(ResultNotice.Opened(deviceName)) },
                    onFailure = { _notices.send(ResultNotice.OpenFailed((it as? AdbException)?.getUserMessage() ?: it.message.orEmpty())) },
                )
            }
        }
    }

    fun unmount() {
        (val app, val run) = _state.value
        if (app == null) return
        val mountedOn = run?.devices?.filter { it.status == RunStatus.DONE }.orEmpty()
        viewModelScope.launch {
            mountedOn.forEach { (val deviceId, val deviceName) ->
                adbManager.unmountApk(app.packageName, deviceId).fold(
                    onSuccess = { _notices.send(ResultNotice.Unmounted(deviceName)) },
                    onFailure = { _notices.send(ResultNotice.ActionFailed((it as? AdbException)?.getUserMessage() ?: it.message.orEmpty())) },
                )
            }
            _state.update { it.copy(run = null) }
            checkNewDevices()
        }
    }

    fun cleanTempFiles() {
        val left = _state.value.temp as? TempFiles.Left ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { WorkspaceManager.clearScratch() }
            Logger.info("Manually cleaned temp files after patching")
            _state.update { it.copy(temp = TempFiles.Cleaned(left.bytes)) }
            _notices.send(ResultNotice.TempCleaned(left.bytes))
        }
    }

    /** Routes the app's web links to it on the phones it's on, or with [enable] false, gives them back. */
    fun setLinks(enable: Boolean) {
        (val app, val config, val run, val links) = _state.value
        (val packageName, val stockPackage) = app ?: return
        val on = run?.devices?.filter { it.status == RunStatus.DONE }.orEmpty()
        if (on.isEmpty() || links == LinkStatus.RUNNING) return
        _state.update { it.copy(links = LinkStatus.RUNNING) }
        viewModelScope.launch {
            val results = on.map { deviceRun ->
                adbManager.setLinkHandling(
                    deviceId = deviceRun.deviceId,
                    patchedPackage = packageName,
                    stockPackage = if (config.disableStockLinksAfterInstall) stockPackage else null,
                    enable = enable,
                )
            }
            val failure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
            _state.update {
                it.copy(
                    links = when {
                        failure != null -> LinkStatus.FAILED
                        enable -> LinkStatus.ROUTED
                        else -> LinkStatus.RESTORED
                    },
                )
            }
            when {
                failure != null -> _notices.send(ResultNotice.ActionFailed((failure as? AdbException)?.getUserMessage() ?: failure.message.orEmpty()))
                !enable -> _notices.send(ResultNotice.LinksRestored)
            }
        }
    }

    fun deleteApkNow() {
        val path = _state.value.outputPath
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { File(path).let { it.isFile && it.delete() } }
            if (deleted) {
                _state.update { it.copy(apk = ApkFate.DELETED_BY_YOU) }
                _notices.send(ResultNotice.ApkDeleted(File(path).name))
            }
        }
    }
}

private fun PatchedInstallStep.toHandoff(update: Boolean): HandoffStep = when (this) {
    PatchedInstallStep.REPLACE_OLD -> HandoffStep.REPLACE_OLD
    PatchedInstallStep.INSTALL -> if (update) HandoffStep.UPDATE else HandoffStep.INSTALL
    PatchedInstallStep.ROUTE_LINKS -> HandoffStep.ROUTE_LINKS
    PatchedInstallStep.DELETE_APK -> HandoffStep.DELETE_APK
}

private fun PatchedInstallStepState.toStepState(): StepState = when (this) {
    PatchedInstallStepState.RUNNING -> StepState.RUNNING
    PatchedInstallStepState.DONE -> StepState.DONE
    PatchedInstallStepState.FAILED -> StepState.FAILED
    PatchedInstallStepState.SKIPPED -> StepState.SKIPPED
}
