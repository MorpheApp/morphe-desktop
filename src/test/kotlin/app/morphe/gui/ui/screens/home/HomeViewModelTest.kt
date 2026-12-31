/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home

import androidx.lifecycle.viewModelScope
import app.morphe.engine.MorpheData
import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchedAppStore
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.CompatiblePackage
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.network.HttpService
import app.morphe.engine.options.PatchPreferencesRepository
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.util.AdbManager
import app.morphe.gui.batch.BatchPatchCoordinator
import app.morphe.gui.batch.BatchPlanResolver
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.data.repository.ChangelogRepository
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.SeenPatchesRepository
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.helpers.InMemoryConfigRepository
import app.morphe.gui.ui.components.SourceUpdateBannerState
import app.morphe.gui.ui.components.SourceUpdateStatus
import app.morphe.gui.ui.components.sources.SourceSortMode
import app.morphe.gui.util.EnabledSourcesLoader
import app.morphe.gui.util.SourceSnapshots
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.http.HttpStatusCode
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Tests snapshot-backed catalog loading while network requests stall and changelog fetches are manually controlled. */
class HomeViewModelTest {

    private val scratch: File = Files.createTempDirectory("home-view-model-test").toFile()
    private val source =
        PatchSource(UUID.randomUUID().toString(), "Test Patches", PatchSourceType.GITHUB, url = "https://github.com/Owner/Test")
    private val failing =
        PatchSource(UUID.randomUUID().toString(), "Failing Patches", PatchSourceType.LOCAL, filePath = File(scratch, "missing.mpp").path)

    // Requests other than changelogs stall, or fail at once while this is set.
    @Volatile
    private var networkDown = false

    // Holds each intercepted CHANGELOG.md request until the test completes it (which then fails with 403).
    private val changelogRequests = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)
    private val httpClient = HttpClient().apply {
        plugin(HttpSend).intercept { request ->
            val url = request.url.buildString()
            if (networkDown) throw HttpService.HttpException(HttpStatusCode.Forbidden, url)
            if (!url.endsWith("CHANGELOG.md")) awaitCancellation()
            CompletableDeferred<Unit>().also { changelogRequests.send(it) }.await()
            throw HttpService.HttpException(HttpStatusCode.Forbidden, url)
        }
    }
    private val snapshotFile get() = File(MorpheData.patchesDir, ".snapshots/${source.id}.json")
    private lateinit var patchSourceManager: PatchSourceManager
    private val viewModel = runBlocking { createViewModel() }

    @AfterTest
    fun cleanUp() {
        viewModel.viewModelScope.cancel()
        httpClient.close()
        scratch.deleteRecursively()
        snapshotFile.delete()
    }

    @Test
    fun `apps show before the changelogs of their sources are read`() = runBlocking {
        val request = awaitChangelogRequest()

        (val isLoadingPatches, val patchedStates) = awaitState { it.supportedApps.isNotEmpty() }
        assertEquals(false, isLoadingPatches)
        assertEquals(PatchedAppState.PATCHED, patchedStates[PATCHED])
        assertEquals(PatchedAppState.NEVER_PATCHED, patchedStates[OTHER])

        request.complete(Unit)

        val updated = awaitState { it.patchedStates[PATCHED] == PatchedAppState.PATCHED_WITH_UPDATES }
        assertEquals(true, updated.updateInfoByPackage[PATCHED]?.patchesChanged)
    }

    @Test
    fun `a reload keeps the known updates until the changelogs are read again`() = runBlocking {
        awaitChangelogRequest().complete(Unit)
        awaitState { it.patchedStates[PATCHED] == PatchedAppState.PATCHED_WITH_UPDATES }

        viewModel.retryLoadPatches()
        awaitChangelogRequest()

        assertEquals(PatchedAppState.PATCHED_WITH_UPDATES, viewModel.uiState.value.patchedStates[PATCHED])
    }

    @Test
    fun `a reload does not wait for the changelogs of the load before it`() = runBlocking {
        awaitChangelogRequest()

        viewModel.retryLoadPatches()

        // Requests are serialized, so the second one only arrives once the first is cancelled.
        awaitChangelogRequest().complete(Unit)
        awaitState { it.patchedStates[PATCHED] == PatchedAppState.PATCHED_WITH_UPDATES }
        Unit
    }

    @Test
    fun `a failed source keeps its error while another one is refreshed`() = runBlocking {
        networkDown = true
        viewModel.retryLoadPatches()
        awaitState { it.patchLoadError != null }
        // Wait for the failed load's background cleanup to delete the snapshot before rewriting it.
        withTimeout(TIMEOUT) { while (snapshotFile.exists()) delay(10.milliseconds) }
        saveSnapshot()
        networkDown = false

        // Use Unconfined so StateFlow doesn't conflate brief intermediate states during refresh.
        val states = CopyOnWriteArrayList<HomeUiState>()
        val recording = launch(Dispatchers.Unconfined) { viewModel.uiState.collect { states += it } }
        viewModel.refreshSource(source.id)

        val refreshing = awaitState { (val isLoadingPatches, val patchLoadError) -> !isLoadingPatches && patchLoadError == null }
        recording.cancel()
        assertEquals(setOf(source.id), refreshing.reloadingSourceIds)
        assertEquals(setOf(setOf(source.id)), states.filter { it.isUpdatingSources }.map { it.reloadingSourceIds }.toSet())
        val shown = viewModel.getResolvedSourcesSnapshot()?.resolved.orEmpty().associateBy { it.source.id }
        assertEquals(setOf(source.id, failing.id), shown.keys)
        assertNotNull(shown[failing.id]?.error)
        Unit
    }

    @Test
    fun `resolvedSourceUpdateBanner maps online, partial failure, dismissed, and offline outcomes`() {
        val updating = SourceUpdateBannerState(visible = true, status = SourceUpdateStatus.Updating, completed = 2, total = 5)

        (val visible, val status, val completed, val total) =
            resolvedSourceUpdateBanner(updating, totalSources = 5, failedCount = 0, isOffline = false, failureDismissed = false)
        assertEquals(true, visible)
        assertEquals(SourceUpdateStatus.Success, status)
        assertEquals(5, completed)
        assertEquals(5, total)

        val partial = resolvedSourceUpdateBanner(updating, totalSources = 5, failedCount = 2, isOffline = false, failureDismissed = false)
        assertEquals(true, partial.visible)
        assertEquals(SourceUpdateStatus.PartialFailure, partial.status)
        assertEquals(2, partial.failedCount)

        val dismissed = resolvedSourceUpdateBanner(partial, totalSources = 5, failedCount = 2, isOffline = false, failureDismissed = true)
        assertEquals(false, dismissed.visible)

        val offline = resolvedSourceUpdateBanner(updating, totalSources = 5, failedCount = 0, isOffline = true, failureDismissed = false)
        assertEquals(false, offline.visible)

        val suppressed = resolvedSourceUpdateBanner(
            updating,
            totalSources = 5,
            failedCount = 0,
            isOffline = false,
            failureDismissed = false,
            showSuccess = false,
        )
        assertEquals(false, suppressed.visible)

        (val failureVisible = visible, val failureStatus = status) = resolvedSourceUpdateBanner(
            updating,
            totalSources = 5,
            failedCount = 1,
            isOffline = false,
            failureDismissed = false,
            showSuccess = false,
        )
        assertEquals(true, failureVisible)
        assertEquals(SourceUpdateStatus.PartialFailure, failureStatus)
    }

    @Test
    fun `reordering sources suppresses update banner and preserves sourceSortMode`() = runBlocking {
        networkDown = true
        viewModel.retryLoadPatches()
        awaitState { it.patchLoadError != null }
        viewModel.dismissSourceUpdateBanner()
        viewModel.setSourceSortMode(SourceSortMode.NAME_ASC)

        val states = CopyOnWriteArrayList<HomeUiState>()
        val recording = launch(Dispatchers.Unconfined) { viewModel.uiState.collect { states += it } }
        patchSourceManager.reorderSources(listOf(failing.id, source.id))

        withTimeout(TIMEOUT) {
            while (states.none { it.isLoadingPatches }) delay(10.milliseconds)
        }
        awaitState { !it.isLoadingPatches }
        recording.cancel()

        assertEquals(SourceSortMode.NAME_ASC, viewModel.uiState.value.sourceSortMode)
        assertTrue(
            states.none {
                it.sourceUpdateBanner.visible &&
                    (it.sourceUpdateBanner.status == SourceUpdateStatus.Updating ||
                        it.sourceUpdateBanner.status == SourceUpdateStatus.Success)
            }
        )
    }

    @Test
    fun `dismissSourceUpdateBanner hides the active banner`() = runBlocking {
        awaitChangelogRequest().complete(Unit)
        awaitState { it.sourceUpdateBanner.visible }

        viewModel.dismissSourceUpdateBanner()

        assertEquals(false, viewModel.uiState.value.sourceUpdateBanner.visible)
    }

    private suspend fun awaitChangelogRequest() = withTimeout(TIMEOUT) { changelogRequests.receive() }

    private suspend fun awaitState(condition: (HomeUiState) -> Boolean) =
        withTimeout(TIMEOUT) { viewModel.uiState.first(condition) }

    private suspend fun createViewModel(): HomeViewModel {
        saveSnapshot()
        val config = InMemoryConfigRepository().apply {
            saveConfig(AppConfig(patchSource = listOf(source, failing), activePatchSourceId = source.id, updateChannelPreference = "OFF"))
        }
        val engineConfig = EngineConfigRepository(File(scratch, "engine-config.json"))
        val patchedApps = PatchedAppStore(File(scratch, PatchedAppStore.FILE_NAME)).apply { upsert(patchedRecord()) }
        val originals = OriginalApkStore(File(scratch, "original-apks"), patchedApps)
        val preferences = PatchPreferencesRepository(File(scratch, "patch-preferences.json"))
        val seenPatches = SeenPatchesRepository()
        val blocklist = BlocklistRepository(httpClient, cacheFileProvider = { File(scratch, "blocked-sources.json") })
        val sources = PatchSourceManager(httpClient, config, blocklist).apply { initialize() }
        patchSourceManager = sources
        val downloads = ApkDownloadCoordinator(resolveUrl = { url, _ -> url })
        return HomeViewModel(
            patchSourceManager = sources,
            configRepository = config,
            updateCheckRepository = UpdateCheckRepository(config),
            patchedAppStore = patchedApps,
            changelogRepository = ChangelogRepository(httpClient),
            engineConfigRepository = engineConfig,
            batchPatchCoordinator = BatchPatchCoordinator(
                resolver = BatchPlanResolver(sources, config, engineConfig, originals, patchedApps, preferences, seenPatches),
                configRepository = config,
                engineConfigRepository = engineConfig,
                originalApkStore = originals,
                preferencesRepository = preferences,
                seenPatchesRepository = seenPatches,
                adbManager = AdbManager(),
                downloadHelpers = DownloadHelperRepository(config, File(scratch, "download-helpers")),
                apkDownloads = downloads,
            ),
            apkDownloads = downloads,
        )
    }

    private fun saveSnapshot() {
        val patches = listOf(PATCHED, OTHER).map {
            PatchMetadata(name = "Patch for $it", compatiblePackages = listOf(CompatiblePackage(name = it, versions = listOf("1.0"))))
        }
        val result = EnabledSourcesLoader.Result(
            resolved = listOf(
                EnabledSourcesLoader.ResolvedSource(
                    source = source,
                    patchFile = File(scratch, "patches.mpp").apply { writeText("patches") },
                    resolvedVersion = "v2.0.0",
                )
            ),
            loaded = MultiSourceLoader.Result(emptyList(), emptySet(), emptyMap()),
            unionPatches = patches,
            patchesBySource = mapOf(source.id to patches),
        )
        val key = listOf(source.type, source.url, source.filePath, source.usePreRelease, null).toString()
        SourceSnapshots.write(result, mapOf(source.id to key))
    }

    private fun patchedRecord() = PatchedAppRecord(
        packageName = PATCHED,
        displayName = "Patched",
        apkVersion = "1.0",
        inputApkPath = File(scratch, "input.apk").path,
        outputApkPath = File(scratch, "output.apk").apply { writeText("apk") }.path,
        sourcesSnapshot = listOf(PatchedAppRecord.PatchedSourceSnapshot(source.id, source.name, "v1.0.0")),
        patchedAt = 0,
        patchedWithMorpheVersion = "1.0.0",
    )

    private companion object {
        const val PATCHED = "com.example.patched"
        const val OTHER = "com.example.other"
        val TIMEOUT = 15.seconds
    }
}
