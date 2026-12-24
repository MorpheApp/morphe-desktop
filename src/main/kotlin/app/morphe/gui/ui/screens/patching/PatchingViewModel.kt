/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.morphe.engine.PatchEngine
import app.morphe.engine.PatchEvent
import app.morphe.engine.UpdateChecker
import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.util.Logger
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.gui.util.TaskStatus
import app.morphe.gui.util.runProgress
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.PatcherTask
import app.morphe.patcher.currentPatcherVersion
import com.sun.management.OperatingSystemMXBean
import java.io.File
import java.lang.management.ManagementFactory
import java.util.Collections
import java.util.Locale
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import oshi.SystemInfo

/** Snapshot of the active patching run shared across screens (e.g. while Settings is open). */
data class PatchingSessionSnapshot(
    val runId: String? = null,
    val status: PatchingStatus = PatchingStatus.IDLE,
    val outputPath: String? = null,
    val isMount: Boolean = false,
    val hasAutoNavigated: Boolean = false,
    val appName: String? = null,
    val progress: Float = 0f,
) {
    val isInProgress: Boolean
        get() = status == PatchingStatus.PREPARING || status == PatchingStatus.PATCHING
}

/** Resolves a readable Java runtime name and version matching [app.morphe.gui.ui.screens.patching.components.StartBannerCard]. */
internal fun resolveJavaRuntimeInfo(): String {
    val javaVendor = System.getProperty("java.vendor") ?: ""
    val vmName = System.getProperty("java.vm.name") ?: ""
    val javaName = when {
        javaVendor.contains("Adoptium", ignoreCase = true) -> "Temurin"
        javaVendor.contains("Azul", ignoreCase = true) -> "Azul"
        javaVendor.contains("Amazon", ignoreCase = true) -> "Corretto"
        javaVendor.contains("Microsoft", ignoreCase = true) -> "Microsoft"
        javaVendor.contains("Oracle", ignoreCase = true) -> "Oracle"
        javaVendor.contains("BellSoft", ignoreCase = true) -> "Liberica"
        vmName.contains("OpenJDK", ignoreCase = true) -> "OpenJDK"
        else -> javaVendor.takeIf { it.isNotBlank() } ?: "Java"
    }
    return "$javaName ${System.getProperty("java.version") ?: "?"}"
}

/** Computes `(avgMb, maxMb)` from heap samples matching [app.morphe.gui.ui.screens.patching.components.SuccessSummaryCard]. */
internal fun List<Int>.heapSummaryMb(): Pair<Int, Int> {
    if (isEmpty()) return 0 to 0
    return average().toInt() to (maxOrNull() ?: 0)
}

/** Snapshot of a finished patching run's banner telemetry, log entries, and extracted warnings. */
@Immutable
data class PatchRunReport(
    val outputPath: String,
    val uiState: PatchingUiState,
    val warnings: List<String> = uiState.logs.filter { it.level == LogLevel.WARNING }.map { it.message },
) {
    /** Formats the full banner summary, chronological log lines, and completion summary as plain text. */
    fun toCopyText(locale: Locale = Locale.getDefault()): String = buildString {
        appendLine("=== Patching started ===")
        appendLine("Version: ${uiState.appVersion}")
        appendLine("APK size: ${uiState.apkSizeMb}")
        appendLine("Patches: ${uiState.totalPatches}")
        appendLine("Split APK: ${if (uiState.isSplit) "Yes" else "No"}")
        if (uiState.patchesSourceName.isNotBlank()) {
            appendLine("${PatchSourceNaming.sanitize(uiState.patchesSourceName)}: ${uiState.patchesVersion}")
        }
        appendLine("Desktop: ${uiState.desktopVersion}")
        appendLine("Patcher: ${uiState.patcherVersion}")
        appendLine("Runtime: ${resolveJavaRuntimeInfo()}")
        appendLine("Native libs: ${uiState.nativeLibs}")
        appendLine("OS: ${uiState.androidVersion}")
        appendLine("Arch: ${uiState.deviceManufacturer}")
        appendLine("RAM free: ${uiState.ramFreeInfo}")
        appendLine("Storage free: ${uiState.storageFreeInfo}")
        if (uiState.logs.isNotEmpty()) {
            appendLine()
            uiState.logs.forEach { (val level, val message) ->
                appendLine("[${level.name}] $message")
            }
        }
        when (uiState.status) {
            PatchingStatus.COMPLETED -> {
                val [avgMemory, maxMemory] = uiState.heapSamples.heapSummaryMb()
                appendLine()
                appendLine("=== Patching succeeded ===")
                appendLine("Output size: ${uiState.outputSizeMb ?: "?"}")
                appendLine("Time: ${uiState.elapsedSec ?: "?"}")
                appendLine("Memory average: $avgMemory MB")
                appendLine("Memory max: $maxMemory MB")
                if (uiState.ioPeakKbPerSec > 0) {
                    appendLine("Storage I/O peak: ${FormatUtils.formatTransferRate(uiState.ioPeakKbPerSec, locale)}")
                }
            }
            PatchingStatus.FAILED -> {
                val errorText = uiState.error?.takeIf { it.isNotBlank() }
                if (errorText != null && uiState.logs.none { it.message == errorText }) {
                    appendLine()
                    appendLine("=== Patching failed ===")
                    appendLine(errorText)
                }
            }
            else -> Unit
        }
    }.trimEnd()
}

/** App-scoped tracker keeping patching progress, completion state, and the latest run report. */
class PatchingSessionTracker {
    private val _state = MutableStateFlow(PatchingSessionSnapshot())
    val state: StateFlow<PatchingSessionSnapshot> = _state.asStateFlow()

    @Volatile
    private var lastReport: PatchRunReport? = null

    fun recordReport(report: PatchRunReport) {
        lastReport = report
    }

    fun reportFor(outputPath: String): PatchRunReport? {
        val report = lastReport ?: return null
        return report.takeIf { pathsMatch(it.outputPath, outputPath) }
    }

    private fun pathsMatch(a: String, b: String): Boolean {
        if (a == b) return true
        val fileA = File(a)
        val fileB = File(b)
        if (fileA.absolutePath == fileB.absolutePath) return true
        return runCatching { fileA.canonicalPath == fileB.canonicalPath }.getOrDefault(false)
    }

    fun update(
        runId: String,
        status: PatchingStatus,
        outputPath: String? = null,
        isMount: Boolean = false,
        hasAutoNavigated: Boolean = false,
        appName: String? = null,
        progress: Float = 0f,
    ) {
        _state.update { (val currentRunId = runId, val currentHasAutoNavigated = hasAutoNavigated) ->
            val settled = hasAutoNavigated || (currentRunId == runId && currentHasAutoNavigated)
            PatchingSessionSnapshot(
                runId = runId,
                status = status,
                outputPath = outputPath,
                isMount = isMount,
                hasAutoNavigated = settled,
                appName = appName,
                progress = progress,
            )
        }
    }

    fun markAutoNavigated(runId: String?) {
        if (runId == null) return
        _state.update { current ->
            if (current.runId == runId) current.copy(hasAutoNavigated = true) else current
        }
    }

    fun clear(runId: String) {
        _state.update { current ->
            if (current.runId == runId) PatchingSessionSnapshot() else current
        }
    }
}

class PatchingViewModel(
    private val config: PatchEngine.Config,
    private val configRepository: ConfigRepository,
    private val engineConfigRepository: EngineConfigRepository = EngineConfigRepository.shared,
    private val sessionTracker: PatchingSessionTracker = PatchingSessionTracker(),
) : ViewModel() {

    private val runId = UUID.randomUUID().toString()

    private var allConfiguredSources: List<PatchSource> = emptyList()
    private val initialSnapshot = config.historyMetadata?.sourcesSnapshot
    // Lazy to avoid reading the patch file when initialSnapshot already provides the name.
    private val fallbackSourceName by lazy {
        config.patchFiles.firstOrNull()?.let {
            PatchSourceNaming.resolveSourceName(file = it)
        } ?: PatchSourceNaming.FALLBACK_DEFAULT_NAME
    }
    private val initialSourceName = when {
        initialSnapshot.isNullOrEmpty() -> fallbackSourceName
        initialSnapshot.size == 1 -> PatchSourceNaming.sanitize(initialSnapshot.first().sourceName)
        else -> initialSnapshot.joinToString(", ") { PatchSourceNaming.sanitize(it.sourceName) }
    }
    private val initialSourceVersion = when {
        initialSnapshot.isNullOrEmpty() -> config.patchFiles.firstOrNull()?.let { ApkOutputNaming.extractPatchesVersion(it.name) } ?: "?"
        initialSnapshot.size == 1 -> initialSnapshot.first().version
        else -> initialSnapshot.joinToString(", ") { it.version }
    }
    private val initialAppVersion = config.historyMetadata?.appVersion ?: "?"

    private val _uiState = MutableStateFlow(
        PatchingUiState(
            totalPatches = config.enabledPatches.size,
            appVersion = initialAppVersion,
            patchesSourceName = initialSourceName,
            patchesVersion = initialSourceVersion,
        )
    )
    val uiState: StateFlow<PatchingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            uiState.collect { (val status, val outputPath, val hasAutoNavigated, val progress) ->
                sessionTracker.update(
                    runId = runId,
                    status = status,
                    outputPath = outputPath,
                    isMount = config.mount,
                    hasAutoNavigated = hasAutoNavigated,
                    appName = appName(),
                    progress = progress,
                )
            }
        }
        viewModelScope.launch {
            sessionTracker.state.collect { (val snapshotRunId = runId, val hasAutoNavigated) ->
                if (snapshotRunId == runId && hasAutoNavigated && !_uiState.value.hasAutoNavigated) {
                    _uiState.update { it.copy(hasAutoNavigated = true) }
                }
            }
        }
        viewModelScope.launch {
            val sources = try {
                configRepository.loadConfig().patchSource
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            allConfiguredSources = sources
            val resolvedName = when {
                initialSnapshot.isNullOrEmpty() -> config.patchFiles.firstOrNull()?.let {
                    withContext(Dispatchers.IO) { PatchSourceNaming.resolveSourceName(file = it, sources = sources) }
                } ?: PatchSourceNaming.FALLBACK_DEFAULT_NAME
                initialSnapshot.size == 1 -> PatchSourceNaming.sanitize(initialSnapshot.first().sourceName, sources)
                else -> initialSnapshot.joinToString(", ") { PatchSourceNaming.sanitize(it.sourceName, sources) }
            }
            _uiState.update { it.copy(patchesSourceName = resolvedName) }
        }
    }

    private var patchingJob: Job? = null
    @Volatile private var isCancelledByUser = false
    @Volatile private var runStartTimeMs: Long = 0L
    private val recordedLogs = Collections.synchronizedList(ArrayList<LogEntry>())

    fun markAutoNavigated() {
        _uiState.update { it.copy(hasAutoNavigated = true) }
        sessionTracker.markAutoNavigated(runId)
    }

    override fun onCleared() {
        sessionTracker.clear(runId)
        super.onCleared()
    }

    fun startPatching() {
        if (_uiState.value.status != PatchingStatus.IDLE) return
        recordedLogs.clear()
        _uiState.update { it.copy(status = PatchingStatus.PREPARING) }

        patchingJob = viewModelScope.launch {
            isCancelledByUser = false
            runStartTimeMs = System.currentTimeMillis()
            var locale = Locale.getDefault()
            val [preparingState, cpuSampler, ioSampler] = withContext(Dispatchers.IO) {
                (val language, val patchSource) = configRepository.loadConfig()
                allConfiguredSources = patchSource
                val loc = FormatUtils.resolveLocale(language)
                locale = loc
                val osName = System.getProperty("os.name") ?: "Unknown OS"
                val osArch = System.getProperty("os.arch") ?: "Unknown Arch"
                val maxMemoryMb = (Runtime.getRuntime().maxMemory() / (1024 * 1024)).toInt()
                val inputApkFile = config.inputApk
                val apkSizeMb = if (inputApkFile.exists()) formatFileSize(inputApkFile.length(), loc) else "?"
                val apkInspection = ApkInspector.inspect(inputApkFile)
                val packageName = config.historyMetadata?.originalPackageName ?: apkInspection?.packageName

                val appVersion = config.historyMetadata?.appVersion
                    ?: apkInspection?.versionName
                    ?: initialAppVersion
                val sourcesSnapshot = config.historyMetadata?.sourcesSnapshot
                val patchesSourceName = when {
                    sourcesSnapshot.isNullOrEmpty() -> initialSourceName
                    sourcesSnapshot.size == 1 -> PatchSourceNaming.sanitize(sourcesSnapshot.first().sourceName, allConfiguredSources)
                    else -> sourcesSnapshot.joinToString(", ") { PatchSourceNaming.sanitize(it.sourceName, allConfiguredSources) }
                }
                val patchesVersion = when {
                    sourcesSnapshot.isNullOrEmpty() -> initialSourceVersion
                    sourcesSnapshot.size == 1 -> sourcesSnapshot.first().version
                    else -> sourcesSnapshot.joinToString(", ") { it.version }
                }
                val isSplit = BundleFormats.isBundle(inputApkFile) || inputApkFile.isDirectory
                
                val parentFile = config.outputBaseDir
                    ?: config.outputApk?.parentFile
                    ?: config.inputApk.parentFile
                    ?: File(System.getProperty("user.home"))
                val storageFreeInfo = "${formatFileSize(parentFile.usableSpace, loc)} / ${formatFileSize(parentFile.totalSpace, loc)}"

                val desktopVersion = UpdateChecker.currentVersion() ?: "?"
                val patcherVersion = currentPatcherVersion ?: "?"
                val nativeLibs = if (config.architecturesToKeep.isNotEmpty()) getString(Res.string.patching_banner_native_libs_kept) else getString(Res.string.patching_banner_native_libs_stripped)

                val osBean = ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean
                val ramFreeInfo = "${formatFileSize(osBean.freePhysicalMemorySize, loc)} / ${formatFileSize(osBean.totalPhysicalMemorySize, loc)}"

                val cpu = CpuUsageSampler()
                val io = IoUsageSampler()

                Triple(
                    _uiState.value.copy(
                        status = PatchingStatus.PREPARING,
                        logs = emptyList(),
                        heapLimitMb = maxMemoryMb,
                        apkSizeMb = apkSizeMb,
                        totalPatches = config.enabledPatches.size,
                        androidVersion = osName,
                        deviceManufacturer = osArch,
                        packageName = packageName,
                        appVersion = appVersion,
                        patchesSourceName = patchesSourceName,
                        patchesVersion = patchesVersion,
                        isSplit = isSplit,
                        storageFreeInfo = storageFreeInfo,
                        ramFreeInfo = ramFreeInfo,
                        desktopVersion = desktopVersion,
                        patcherVersion = patcherVersion,
                        nativeLibs = nativeLibs,
                        logicalCoreCount = cpu.logicalProcessorCount
                    ),
                    cpu,
                    io
                )
            }

            _uiState.value = preparingState
            
            val startTime = System.currentTimeMillis()
            runStartTimeMs = startTime

            val memoryJob = launch(Dispatchers.Default) {
                while (true) {
                    val runtime = Runtime.getRuntime()
                    val usedMemoryMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)).toInt()

                    val coreLoads = cpuSampler.sample()
                    val ioSample = ioSampler.sample()

                    _uiState.update { it.copy(
                        heapSamples = (it.heapSamples + usedMemoryMb).takeLast(60),
                        cpuCoreLoads = coreLoads.ifEmpty { it.cpuCoreLoads },
                        ioSamples = if (ioSample != null) (it.ioSamples + ioSample).takeLast(60) else it.ioSamples,
                        ioPeakKbPerSec = if (ioSample != null) maxOf(it.ioPeakKbPerSec, ioSample.totalKbPerSec) else it.ioPeakKbPerSec
                    ) }
                    delay(500.milliseconds)
                }
            }

            _uiState.value = _uiState.value.copy(
                status = PatchingStatus.PATCHING,
                totalPatches = config.enabledPatches.size,
                patchedCount = 0,
                progress = 0f,
                taskFractions = emptyMap(),
                runningTask = null
            )

            // Pass user-configured keystore and developer options if present.
            val appConfig = engineConfigRepository.loadConfig()
            val userKeystoreDetails = appConfig.toKeyStoreDetails()
            val engineConfig = config.copy(
                keystoreDetails = config.keystoreDetails ?: userKeystoreDetails,
                validate = if (appConfig.developerOptions) appConfig.validateFingerprints else config.validate,
                sdkToolsPath = if (appConfig.developerOptions) appConfig.resolvedAndroidSdkPath() else config.sdkToolsPath,
            )

            val engineResult = try {
                PatchEngine.patch(
                    config = engineConfig,
                    onEvent = { event ->
                        val logEntry = if (event is PatchEvent.Log) {
                            LogEntry(event.message, event.level.toLogLevel()).also { recordedLogs.add(it) }
                        } else {
                            null
                        }
                        viewModelScope.launch(Dispatchers.Main) { onPatchEvent(event, logEntry) }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (isCancelledByUser || _uiState.value.status == PatchingStatus.CANCELLED) return@launch
                addLog("Patching error: ${e.message ?: "unknown error"}", LogLevel.ERROR)
                val elapsed = formatElapsedDuration(System.currentTimeMillis() - startTime)
                val snapshotLogs = synchronized(recordedLogs) { recordedLogs.toList() }
                val failedState = _uiState.value.copy(
                    status = PatchingStatus.FAILED,
                    error = e.stackTraceToString(),
                    elapsedSec = elapsed,
                    logs = snapshotLogs,
                )
                _uiState.value = failedState
                sessionTracker.recordReport(
                    PatchRunReport(
                        outputPath = config.outputApk?.absolutePath
                            ?: config.outputBaseDir?.absolutePath
                            ?: config.inputApk.absolutePath,
                        uiState = failedState,
                    )
                )
                Logger.error("Patching error", e)
                return@launch
            } finally {
                memoryJob.cancel()
            }

            if (isCancelledByUser || _uiState.value.status == PatchingStatus.CANCELLED) return@launch

            Logger.info("Patching complete in %.1f seconds".format(Locale.US, (System.currentTimeMillis() - startTime) / 1000.0))

            if (engineResult.success) {
                val elapsedMs = System.currentTimeMillis() - startTime
                val outputApkFile = File(engineResult.outputPath)
                val outSizeMb = if (outputApkFile.exists()) formatFileSize(outputApkFile.length(), locale) else "?"
                val snapshotLogs = synchronized(recordedLogs) { recordedLogs.toList() }

                val completedState = _uiState.value.copy(
                    status = PatchingStatus.COMPLETED,
                    outputPath = engineResult.outputPath,
                    progress = 1f,
                    outputSizeMb = outSizeMb,
                    elapsedSec = formatElapsedDuration(elapsedMs),
                    logs = snapshotLogs,
                )
                _uiState.value = completedState
                sessionTracker.recordReport(
                    PatchRunReport(
                        outputPath = engineResult.outputPath,
                        uiState = completedState,
                    )
                )
                Logger.info("Patching completed: ${engineResult.outputPath}")
                AppNotifier.patchingFinished(appName(), success = true)
            } else {
                val firstFailedPatch = engineResult.failedPatches.firstOrNull()?.name
                val reason = engineResult.failureDetail
                    ?: resolveStepFailureMessage(engineResult)
                    ?: if (engineResult.failedPatches.isNotEmpty())
                        getString(Res.string.patching_error_failed_patches, engineResult.failedPatches.joinToString(", ") { it.name })
                    else getString(Res.string.error_patching_unknown)
                addLog("Patching failed: ${engineResult.failureReason ?: "Unknown reason"}", LogLevel.ERROR)
                val elapsed = formatElapsedDuration(System.currentTimeMillis() - startTime)
                val snapshotLogs = synchronized(recordedLogs) { recordedLogs.toList() }
                val failedState = _uiState.value.copy(
                    status = PatchingStatus.FAILED,
                    error = reason,
                    failedPatch = firstFailedPatch,
                    packageName = engineResult.packageName.ifBlank { null } ?: _uiState.value.packageName,
                    elapsedSec = elapsed,
                    logs = snapshotLogs,
                )
                _uiState.value = failedState
                sessionTracker.recordReport(
                    PatchRunReport(
                        outputPath = engineResult.outputPath.ifBlank {
                            config.outputApk?.absolutePath
                                ?: config.outputBaseDir?.absolutePath
                                ?: config.inputApk.absolutePath
                        },
                        uiState = failedState,
                    )
                )
                AppNotifier.patchingFinished(appName(), success = false)
            }
        }
    }

    private fun appName(): String =
        config.appDisplayName ?: config.historyMetadata?.displayName ?: config.inputApk.nameWithoutExtension

    fun cancelPatching() {
        isCancelledByUser = true
        val elapsed = runStartTimeMs.takeIf { it > 0L }?.let { formatElapsedDuration(System.currentTimeMillis() - it) }
        _uiState.update { it.copy(status = PatchingStatus.CANCELLED, elapsedSec = elapsed ?: it.elapsedSec) }
        patchingJob?.cancel()
        patchingJob = null
        addLog("Patching cancelled by user", LogLevel.WARNING)
        Logger.info("Patching cancelled by user")
    }

    private fun addLog(message: String, level: LogLevel, existingEntry: LogEntry? = null) {
        val entry = existingEntry ?: LogEntry(message, level).also { recordedLogs.add(it) }
        _uiState.update { it.copy(
            logs = it.logs + entry
        ) }
    }

    private fun onPatchEvent(event: PatchEvent, recordedEntry: LogEntry? = null) {
        if (_uiState.value.status == PatchingStatus.CANCELLED) return

        when (event) {
            is PatchEvent.Log -> addLog(event.message, event.level.toLogLevel(), recordedEntry)
            is PatchEvent.StepStarted -> _uiState.update { it.copy(currentStep = event.step).withRunProgress() }
            is PatchEvent.PatchApplied -> _uiState.update { it.copy(patchedCount = it.patchedCount + 1).withRunProgress() }
            is PatchEvent.TaskProgress -> _uiState.update { state ->
                val fraction = if (event.total > 0) event.done.toFloat() / event.total else 0f
                state.copy(
                    // Never back within a run, as a task that runs again starts over
                    taskFractions = state.taskFractions + (event.task to maxOf(state.taskFractions[event.task] ?: 0f, fraction)),
                    runningTask = TaskStatus(event.task, event.done, event.total).takeIf { event.done < event.total },
                ).withRunProgress()
            }
        }
    }

    private fun PatchingUiState.withRunProgress(): PatchingUiState {
        val step = currentStep ?: return this
        return copy(progress = maxOf(progress, runProgress(config.steps, step, patchedCount, totalPatches, taskFractions)))
    }

    private fun Logger.Level.toLogLevel() = when (this) {
        Logger.Level.DEBUG, Logger.Level.INFO -> LogLevel.INFO
        Logger.Level.WARN -> LogLevel.WARNING
        Logger.Level.ERROR -> LogLevel.ERROR
    }

    fun getConfig(): PatchEngine.Config = config
}

/** Formats an elapsed duration in milliseconds as `Xm Ys` or `Xs`. */
internal fun formatElapsedDuration(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000
    val minutes = totalSec / 60
    val seconds = totalSec % 60
    return if (minutes > 0) "${minutes}m ${seconds}s" else "${seconds}s"
}

enum class PatchingStatus {
    IDLE,
    PREPARING,
    PATCHING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class LogLevel {
    INFO,
    WARNING,
    ERROR
}

data class LogEntry(
    val message: String,
    val level: LogLevel,
    val id: String = "${System.currentTimeMillis()}_${System.nanoTime()}"
)

data class PatchingUiState(
    val status: PatchingStatus = PatchingStatus.IDLE,
    val logs: List<LogEntry> = emptyList(),
    val outputPath: String? = null,
    val error: String? = null,
    val failedPatch: String? = null,
    val packageName: String? = null,
    val progress: Float = 0f,
    val patchedCount: Int = 0,
    val totalPatches: Int = 0,
    val currentStep: PatchEngine.PatchStep? = null,
    /** How far the patcher got through each of its tasks, never going back within a run. */
    val taskFractions: Map<PatcherTask, Float> = emptyMap(),
    /** The task the patcher is busy with besides executing patches, null while there is none. */
    val runningTask: TaskStatus? = null,
    val hasAutoNavigated: Boolean = false,

    val heapSamples: List<Int> = emptyList(),
    val cpuCoreLoads: List<Int> = emptyList(),
    val ioSamples: List<IoUsage> = emptyList(),
    val ioPeakKbPerSec: Int = 0,
    val heapLimitMb: Int = 0,
    val apkSizeMb: String = "?",
    val androidVersion: String = "?",
    val deviceManufacturer: String = "?",
    val appVersion: String = "?",
    val patchesSourceName: String = "",
    val patchesVersion: String = "",
    val isSplit: Boolean = false,
    val ramFreeInfo: String = "?",
    val storageFreeInfo: String = "?",
    val desktopVersion: String = "?",
    val patcherVersion: String = "?",
    val nativeLibs: String = "?",
    val outputSizeMb: String? = null,
    val elapsedSec: String? = null,
    val logicalCoreCount: Int = 0
) {
    val isInProgress: Boolean
        get() = status == PatchingStatus.PREPARING || status == PatchingStatus.PATCHING

    val canCancel: Boolean
        get() = isInProgress

}

internal suspend fun resolveStepFailureMessage(result: PatchEngine.Result): String? {
    return result.stepResults.lastOrNull { (val success, val error) -> !success && error != null }?.let { (val step, val error) ->
        val stepDisplay = step.name.lowercase().replaceFirstChar { c -> c.uppercase() }
        getString(Res.string.error_step_failed, stepDisplay, error ?: "")
    }
}

data class IoUsage(val readKbPerSec: Int, val writeKbPerSec: Int, val totalKbPerSec: Int = readKbPerSec + writeKbPerSec)

/** Samples storage throughput across physical disk stores using OSHI. */
class IoUsageSampler {
    private val hal = SystemInfo().hardware
    private var diskStores = runCatching { hal.diskStores }.getOrElse { emptyList() }
    private var previousRead = -1L
    private var previousWrite = -1L
    private var previousUptimeMs = 0L

    fun sample(): IoUsage? {
        if (diskStores.isEmpty()) {
            diskStores = runCatching { hal.diskStores }.getOrElse { emptyList() }
            if (diskStores.isEmpty()) return null
        }

        var totalRead = 0L
        var totalWrite = 0L

        for (disk in diskStores) {
            try {
                disk.updateAttributes()
            } catch (_: Exception) {}
            totalRead += disk.readBytes
            totalWrite += disk.writeBytes
        }

        val uptimeMs = System.currentTimeMillis()
        val elapsed = uptimeMs - previousUptimeMs
        val hadReading = previousRead >= 0L
        val readDelta = maxOf(0L, totalRead - previousRead)
        val writeDelta = maxOf(0L, totalWrite - previousWrite)

        previousRead = totalRead
        previousWrite = totalWrite
        previousUptimeMs = uptimeMs

        if (!hadReading || elapsed <= 0L) return null

        return IoUsage(
            readKbPerSec = rate(readDelta, elapsed),
            writeKbPerSec = rate(writeDelta, elapsed)
        )
    }

    private fun rate(bytes: Long, elapsedMs: Long) =
        ((bytes * 1000) / (elapsedMs * 1024)).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}

/** Samples per-core CPU load percentages using OSHI. */
class CpuUsageSampler {
    private val processor = SystemInfo().hardware.processor
    private var previousTicks = processor.processorCpuLoadTicks
    val logicalProcessorCount: Int = processor.logicalProcessorCount

    fun sample(): List<Int> {
        val loads = processor.getProcessorCpuLoadBetweenTicks(previousTicks)
        previousTicks = processor.processorCpuLoadTicks
        return loads.map { (it * 100).toInt().coerceIn(0, 100) }
    }
}
