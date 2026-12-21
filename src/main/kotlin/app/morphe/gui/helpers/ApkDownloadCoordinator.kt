/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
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
import java.net.URLEncoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ApkDownloadTarget(
    val app: SupportedApp,
    val version: String?,
) {
    val packageName: String get() = app.packageName
    val appName: String get() = app.displayName
    val versionCodes: List<Int> get() = version?.let { app.requiredBuildCodes(it).sorted() }.orEmpty()
    val abiBuildCodes: Map<String, Int>
        get() = version?.let { app.versionAbiBuildCodes[it] }.orEmpty().mapKeys { it.key.abiName }
    val compatibleVersions: List<String>
        get() = (app.supportedVersions + app.experimentalVersions).filter { it != version }.distinct()
    val webSearchUrl: String?
        get() = if (version == null) app.apkDownloadUrl else app.downloadUrl(version)

    fun supportedAbis(deviceAbi: String?): List<String> {
        if (deviceAbi != null) {
            return if (deviceAbi == ARM64) listOf(ARM64, ARMEABI) else listOf(deviceAbi)
        }
        val declared = ABI_ORDER.filter { it in abiBuildCodes }
        return declared.ifEmpty { ABI_ORDER }
    }

    fun withVersion(other: String) = copy(version = other.removePrefix("v"))

    companion object {
        fun of(app: SupportedApp, version: String?) = ApkDownloadTarget(app, version?.removePrefix("v"))
    }
}

private const val ARM64 = "arm64-v8a"
private const val ARMEABI = "armeabi-v7a"
private val ABI_ORDER = listOf(ARM64, ARMEABI, "x86_64", "x86")

private val SupportedAbi.abiName: String
    get() = when (this) {
        SupportedAbi.ARM64_V8A -> ARM64
        SupportedAbi.ARMEABI_V7A -> ARMEABI
        SupportedAbi.X86_64 -> "x86_64"
        SupportedAbi.X86 -> "x86"
    }

sealed interface ApkDownloadProblem {
    data class Helper(val failure: HelperFailure, val message: String?) : ApkDownloadProblem
    data class WrongFile(val foundPackage: String?, val foundVersion: String?) : ApkDownloadProblem
}

sealed interface ApkDownloadStage {
    data class Downloading(val progress: HelperRunProgress? = null) : ApkDownloadStage
    data object Checking : ApkDownloadStage
    data class Failed(val problem: ApkDownloadProblem) : ApkDownloadStage
    data object CancelledInHelper : ApkDownloadStage

    val isRunning: Boolean get() = this is Downloading || this == Checking
}

data class ApkDownload(
    val target: ApkDownloadTarget,
    val helper: DownloadHelper,
    val abis: List<String>,
    val stage: ApkDownloadStage = ApkDownloadStage.Downloading(),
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

class ApkDownloadCoordinator {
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
        scope.launch(Dispatchers.IO) { MorpheData.helperRequestsDir.deleteRecursively() }
    }

    val isBusy: Boolean get() = _active.value?.stage?.isRunning == true

    fun start(target: ApkDownloadTarget, helper: DownloadHelper, patchSources: PatchSourceHeaders?) {
        if (isBusy) return
        val abis = target.supportedAbis(deviceAbi())
        _active.value = ApkDownload(target, helper, abis)
        job = scope.launch {
            val result = fetch(target, helper, patchSources) { progress ->
                _active.update { it?.copy(stage = progress) }
            }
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

    suspend fun fetch(
        target: ApkDownloadTarget,
        helper: DownloadHelper,
        patchSources: PatchSourceHeaders?,
        onStage: (ApkDownloadStage) -> Unit,
    ): ApkFetchResult {
        return helperLock.withLock {
            onStage(ApkDownloadStage.Downloading())
            val webSearchUrl = resolveWebSearchUrl(target, patchSources)
            val abis = target.supportedAbis(deviceAbi())
            val outcome = DownloadHelperRunner.run(
                helper = helper,
                request = { requestId, outputDir -> buildRequest(target, abis, webSearchUrl, requestId, outputDir) },
                onProgress = { onStage(ApkDownloadStage.Downloading(it)) },
            )
            when (outcome) {
                HelperRunOutcome.CancelledInHelper -> ApkFetchResult.CancelledInHelper
                is HelperRunOutcome.Failed -> ApkFetchResult.Failed(ApkDownloadProblem.Helper(outcome.failure, outcome.helperMessage))
                is HelperRunOutcome.Delivered -> {
                    onStage(ApkDownloadStage.Checking)
                    check(target, helper, outcome)
                }
            }
        }
    }

    private suspend fun check(
        target: ApkDownloadTarget,
        helper: DownloadHelper,
        outcome: HelperRunOutcome.Delivered,
    ): ApkFetchResult = withContext(Dispatchers.IO) {
        val inspection = ApkInspector.inspect(outcome.file)
        val version = inspection?.versionName
        val acceptedVersions = listOfNotNull(target.version) + target.compatibleVersions
        val packageMatches = inspection?.packageName == target.packageName
        val versionMatches = target.version == null || version in acceptedVersions
        if (!packageMatches || !versionMatches) {
            Logger.warn(
                "Download helper ${helper.id} sent ${inspection?.packageName} $version, " +
                    "expected ${target.packageName} ${target.version ?: "any"}; deleting it"
            )
            outcome.file.delete()
            return@withContext ApkFetchResult.Failed(ApkDownloadProblem.WrongFile(inspection?.packageName, version))
        }
        Logger.info("Download helper ${helper.id} delivered ${target.packageName} $version (${outcome.file.length()} bytes)")
        ApkFetchResult.Delivered(
            DeliveredApk(
                file = outcome.file,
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
            DownloadUrlResolver.resolveRedirects(url, patchSources = patchSources)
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
