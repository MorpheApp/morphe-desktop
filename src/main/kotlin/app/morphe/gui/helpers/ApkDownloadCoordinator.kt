/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import app.morphe.engine.OriginalApkStore
import app.morphe.engine.apk.AndroidArchitectures
import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.util.DownloadUrlResolver
import app.morphe.engine.util.Logger
import app.morphe.engine.util.PatchSourceHeaders
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.util.DeviceMonitor
import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.SupportedAbi
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The [version] of [app] to download, or any version when null. */
data class ApkDownloadTarget(
    val app: SupportedApp,
    val version: String?,
) {
    val packageName: String get() = app.packageName
    val appName: String get() = app.displayName
    val versionCodes: List<Int> get() = version?.let { app.requiredBuildCodes(it).sorted() }.orEmpty()
    val abiBuildCodes: Map<String, Int>
        get() = version?.let(app::abiBuildCodes).orEmpty().mapKeys { it.key.abiName }
    val compatibleVersions: List<String>
        get() = (app.supportedVersions + app.experimentalVersions).filter { it != version }.distinct()
    val webSearchUrl: String?
        get() = if (version == null) app.apkDownloadUrl else app.downloadUrl(version)

    fun supportedAbis(deviceAbi: String?): List<String> {
        if (deviceAbi != null) {
            return if (deviceAbi == AndroidArchitectures.ARM64_V8A) {
                listOf(AndroidArchitectures.ARM64_V8A, AndroidArchitectures.ARMEABI_V7A)
            } else {
                listOf(deviceAbi)
            }
        }
        val declared = ABI_ORDER.filter { it in abiBuildCodes }
        return declared.ifEmpty { ABI_ORDER }
    }

    /** Whether an APK of [packageName] and [version] is what was asked for, or another version the patches support. */
    fun accepts(packageName: String, version: String?): Boolean =
        packageName == this.packageName &&
            (this.version == null || version == this.version || version in compatibleVersions)
}

private val ABI_ORDER = listOf(
    AndroidArchitectures.ARM64_V8A,
    AndroidArchitectures.ARMEABI_V7A,
    AndroidArchitectures.X86_64,
    AndroidArchitectures.X86,
)

private val SupportedAbi.abiName: String
    get() = when (this) {
        SupportedAbi.ARM64_V8A -> AndroidArchitectures.ARM64_V8A
        SupportedAbi.ARMEABI_V7A -> AndroidArchitectures.ARMEABI_V7A
        SupportedAbi.X86_64 -> AndroidArchitectures.X86_64
        SupportedAbi.X86 -> AndroidArchitectures.X86
    }

sealed interface ApkDownloadProblem {
    data class Helper(val failure: HelperFailure, val message: String?) : ApkDownloadProblem
    data class WrongFile(val foundPackage: String?, val foundVersion: String?) : ApkDownloadProblem
    data object NotSaved : ApkDownloadProblem
}

sealed interface ApkDownloadStage {
    /** Another helper download is running, only one runs at a time. */
    data object Waiting : ApkDownloadStage
    data class Downloading(val progress: HelperProgress? = null) : ApkDownloadStage
    data object Checking : ApkDownloadStage
    data class Failed(val problem: ApkDownloadProblem) : ApkDownloadStage
    data object CancelledInHelper : ApkDownloadStage

    val isRunning: Boolean get() = this == Waiting || this is Downloading || this == Checking
}

data class ApkDownload(
    val target: ApkDownloadTarget,
    val helper: DownloadHelper,
    val abis: List<String>,
    val stage: ApkDownloadStage = ApkDownloadStage.Waiting,
)

data class DeliveredApk(
    val file: File,
    val target: ApkDownloadTarget,
    val helper: DownloadHelper,
    val source: String?,
    val deliveredVersion: String?,
) {
    val isOtherVersion: Boolean get() = target.version != null && deliveredVersion != target.version
}

sealed interface ApkFetchResult {
    data class Delivered(val apk: DeliveredApk) : ApkFetchResult
    data object CancelledInHelper : ApkFetchResult
    data class Failed(val problem: ApkDownloadProblem) : ApkFetchResult
}

/** App-scoped runner of helper downloads, so one keeps going while the user navigates. */
class ApkDownloadCoordinator(
    private val resolveUrl: (url: String, patchSources: PatchSourceHeaders?) -> String =
        { url, patchSources -> DownloadUrlResolver.resolveRedirects(url, patchSources = patchSources) },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val helperLock = Mutex()
    private var job: Job? = null

    private val _active = MutableStateFlow<ApkDownload?>(null)
    val active: StateFlow<ApkDownload?> = _active.asStateFlow()

    private val _lastDelivered = MutableStateFlow<DeliveredApk?>(null)
    val lastDelivered: StateFlow<DeliveredApk?> = _lastDelivered.asStateFlow()

    private val _delivered = MutableSharedFlow<DeliveredApk>(extraBufferCapacity = 1)
    val delivered: SharedFlow<DeliveredApk> = _delivered.asSharedFlow()

    init {
        // Requests an earlier session left behind, listed now so that none started from here on is among them
        val leftovers = MorpheData.helperRequestsDir.listFiles().orEmpty()
        if (leftovers.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                leftovers.filterNot { it.deleteRecursively() }.forEach { Logger.warn("Could not delete old download helper request $it") }
            }
        }
    }

    val isBusy: Boolean get() = _active.value?.stage?.isRunning == true

    fun start(target: ApkDownloadTarget, helper: DownloadHelper, patchSources: PatchSourceHeaders?) {
        if (isBusy) return
        val abis = target.supportedAbis(deviceAbi())
        _active.value = ApkDownload(target, helper, abis)
        job = scope.launch {
            val result = fetch(target, helper, patchSources, abis) { stage ->
                // A cancelled download must not touch the one started after it
                _active.update { if (isActive) it?.copy(stage = stage) else it }
            }
            ensureActive()
            when (result) {
                is ApkFetchResult.Delivered -> {
                    _active.value = null
                    _lastDelivered.value = result.apk
                    _delivered.emit(result.apk)
                }
                ApkFetchResult.CancelledInHelper -> _active.update { it?.copy(stage = ApkDownloadStage.CancelledInHelper) }
                is ApkFetchResult.Failed -> _active.update { it?.copy(stage = ApkDownloadStage.Failed(result.problem)) }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _active.value = null
    }

    fun dismiss() {
        if (isBusy) return
        _active.value = null
    }

    /** Gets [target] with [helper] once no other helper is running, and keeps the APK if it is the right one. */
    suspend fun fetch(
        target: ApkDownloadTarget,
        helper: DownloadHelper,
        patchSources: PatchSourceHeaders?,
        abis: List<String> = target.supportedAbis(deviceAbi()),
        onStage: (ApkDownloadStage) -> Unit,
    ): ApkFetchResult = helperLock.withLock {
        onStage(ApkDownloadStage.Downloading())
        val webSearchUrl = resolveWebSearchUrl(target, patchSources)
        DownloadHelperRunner.run(
            helper = helper,
            request = { requestId, outputDir -> buildRequest(target, abis, webSearchUrl, requestId, outputDir) },
            onProgress = { onStage(ApkDownloadStage.Downloading(it)) },
        ) { outcome ->
            when (outcome) {
                HelperRunOutcome.CancelledInHelper -> ApkFetchResult.CancelledInHelper
                is HelperRunOutcome.Failed -> ApkFetchResult.Failed(ApkDownloadProblem.Helper(outcome.failure, outcome.helperMessage))
                is HelperRunOutcome.Delivered -> {
                    onStage(ApkDownloadStage.Checking)
                    checkAndKeep(target, helper, outcome)
                }
            }
        }
    }

    /**
     * Moves the delivered file to the downloaded APKs only after it passed the checks, so a wrong
     * one never replaces an earlier download.
     */
    private suspend fun checkAndKeep(
        target: ApkDownloadTarget,
        helper: DownloadHelper,
        outcome: HelperRunOutcome.Delivered,
    ): ApkFetchResult {
        val inspection = ApkInspector.inspect(outcome.file)
        val version = inspection?.versionName
        if (inspection == null || !target.accepts(inspection.packageName, version)) {
            Logger.warn(
                "Download helper ${helper.id} sent ${inspection?.packageName} $version, " +
                    "expected ${target.packageName} ${target.version ?: "any"}; deleting it"
            )
            return ApkFetchResult.Failed(ApkDownloadProblem.WrongFile(inspection?.packageName, version))
        }
        currentCoroutineContext().ensureActive()

        // Named after the version it is, which can be another one than was asked for
        val name = OriginalApkStore.fileNameFor(
            packageName = target.packageName,
            version = version ?: inspection.versionCode?.toString().orEmpty(),
            extension = outcome.file.extension,
        )
        val kept = File(MorpheData.downloadedApksDir, name)
        try {
            kept.parentFile.mkdirs()
            Files.move(outcome.file.toPath(), kept.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            Logger.error("Could not save the APK download helper ${helper.id} delivered to $kept", e)
            return ApkFetchResult.Failed(ApkDownloadProblem.NotSaved)
        }
        Logger.info("Download helper ${helper.id} delivered $name (${kept.length()} bytes)")
        return ApkFetchResult.Delivered(
            DeliveredApk(
                file = kept,
                target = target,
                helper = helper,
                source = outcome.source,
                deliveredVersion = version,
            )
        )
    }

    private suspend fun resolveWebSearchUrl(target: ApkDownloadTarget, patchSources: PatchSourceHeaders?): String =
        withContext(Dispatchers.IO) {
            val url = target.webSearchUrl ?: return@withContext fallbackUrl(target)
            resolveUrl(url, patchSources)
        }

    private fun buildRequest(
        target: ApkDownloadTarget,
        abis: List<String>,
        webSearchUrl: String,
        requestId: String,
        outputDir: File,
    ): HelperRequest {
        val abiCodes = target.abiBuildCodes
        return HelperRequest(
            requestId = requestId,
            caller = HelperCaller(name = "Morphe Desktop", version = AppConstants.APP_VERSION),
            packageName = target.packageName,
            appName = target.appName,
            appColor = target.app.appIconColor?.toHexColor(),
            versionName = target.version,
            versionCodes = target.versionCodes,
            deviceVersionCode = abis.firstNotNullOfOrNull { abiCodes[it] },
            compatibleVersionNames = target.compatibleVersions,
            supportedAbis = abis,
            formFactor = (target.app.formFactor ?: FormFactor.MOBILE).name.lowercase(),
            allowSplitArchive = true,
            stockInstallRequired = false,
            webSearchUrl = webSearchUrl,
            fallbackWebUrl = fallbackUrl(target),
            outputDir = outputDir.absolutePath,
        )
    }

    private fun fallbackUrl(target: ApkDownloadTarget): String {
        val query = listOfNotNull(target.appName, target.version, "apk").joinToString(" ")
        return "https://duckduckgo.com/?q=" + URLEncoder.encode(query, Charsets.UTF_8)
    }

    private fun deviceAbi(): String? = DeviceMonitor.state.value.selectedDevice?.architecture?.takeIf { it.isNotBlank() }

    private fun String.toHexColor(): String? {
        val hex = removePrefix("#")
        return when (hex.length) {
            6 -> "#${hex.uppercase()}"
            8 -> "#${hex.substring(2).uppercase()}"
            else -> null
        }
    }
}
