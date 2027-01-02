/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.batch

import app.morphe.engine.MorpheData
import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchedAppStore
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.CompatiblePackage
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.options.PatchPreferencesRepository
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.util.AdbManager
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.SeenPatchesRepository
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.ApkDownloadStage
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.helpers.InMemoryConfigRepository
import app.morphe.gui.helpers.writeApk
import app.morphe.gui.helpers.writeHelperScript
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.EnabledSourcesLoader
import app.morphe.patcher.patch.patch
import io.ktor.client.HttpClient
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Runs the batch queue with a scripted download helper and patches that are only declared. */
class BatchHelperFetchTest {

    private val scratch: File = Files.createTempDirectory("batch-helper-test").toFile()
    private val defaultLocale: Locale = Locale.getDefault()
    private val runs = File(scratch, "runs").apply { writeText("") }
    private val release = File(scratch, "release")
    private val httpClient = HttpClient()
    private val config = InMemoryConfigRepository()
    private val helpers = DownloadHelperRepository(config, File(scratch, "download-helpers"))
    private val coordinator = createCoordinator()

    @AfterTest
    fun cleanup() {
        Locale.setDefault(defaultLocale)
        AppNotifier.resetForTest()
        coordinator.clear()
        httpClient.close()
        scratch.deleteRecursively()
        MorpheData.downloadedApksDir.listFiles().orEmpty()
            .filter { it.name.startsWith(PACKAGE_PREFIX) }
            .forEach { it.delete() }
    }

    private fun createCoordinator(): BatchPatchCoordinator {
        val engineConfig = EngineConfigRepository(File(scratch, "engine-config.json"))
        val patchedApps = PatchedAppStore(File(scratch, PatchedAppStore.FILE_NAME))
        val originals = OriginalApkStore(File(scratch, "original-apks"), patchedApps)
        val preferences = PatchPreferencesRepository(File(scratch, "patch-preferences.json"))
        val seenPatches = SeenPatchesRepository()
        val blocklist = BlocklistRepository(httpClient, cacheFileProvider = { File(scratch, "blocked-sources.json") })
        val sources = PatchSourceManager(httpClient, config, blocklist).apply { updateLatestSnapshot(snapshot()) }
        return BatchPatchCoordinator(
            resolver = BatchPlanResolver(sources, config, engineConfig, originals, patchedApps, preferences, seenPatches),
            configRepository = config,
            engineConfigRepository = engineConfig,
            originalApkStore = originals,
            preferencesRepository = preferences,
            seenPatchesRepository = seenPatches,
            adbManager = AdbManager(),
            downloadHelpers = helpers,
            apkDownloads = ApkDownloadCoordinator(resolveUrl = { url, _ -> url }),
        )
    }

    private fun snapshot(): EnabledSourcesLoader.Result {
        val patches = listOf(
            PatchMetadata(
                name = "Test patch",
                compatiblePackages = listOf(FIRST, SECOND).map { CompatiblePackage(name = it, versions = listOf("1.0")) },
            )
        )
        return EnabledSourcesLoader.Result(
            resolved = listOf(EnabledSourcesLoader.ResolvedSource(DEFAULT_PATCH_SOURCE, patchFile = File(scratch, "patches.mpp"))),
            loaded = MultiSourceLoader.Result(emptyList(), setOf(patch(name = "Test patch") {}), emptyMap()),
            unionPatches = patches,
            patchesBySource = mapOf(DEFAULT_PATCH_SOURCE.id to patches),
        )
    }

    /** Trusts a helper that notes each run and delivers once [release] exists. */
    private suspend fun trustHelper() {
        listOf(FIRST, SECOND).forEach { File(scratch, "$it.apk").writeApk(it, "1.0") }
        val script = File(scratch, "helper.sh").writeHelperScript(
            $$"""
            if [ "$1" = "--morphe-describe" ]; then
                echo '{"protocolVersion":1,"id":"com.example.batch","name":"Batch","version":"1.0"}'
                exit 0
            fi
            app=$(sed -n 's/.*"packageName": "\(.*\)".*/\1/p' "$2")
            echo "$app" >> "$${runs.absolutePath}"
            while [ ! -e "$${release.absolutePath}" ]; do sleep 0.1; done
            cp "$${scratch.absolutePath}/$app.apk" output/app.apk
            """.trimIndent()
        )
        helpers.add(script)
        helpers.trust(helpers.state.value.helpers.single())
        withTimeout(TIMEOUT) { helpers.state.first { it.trusted.isNotEmpty() } }
    }

    private suspend fun autoDownload() {
        helpers.setAutoDownloadInBatch(true)
        withTimeout(TIMEOUT) { helpers.state.first { it.batchHelper != null } }
    }

    private suspend fun awaitQueue(condition: (BatchRunState) -> Boolean): BatchRunState = withTimeout(TIMEOUT) {
        coordinator.state.first { it != null && it.phase == BatchPhase.PREFLIGHT && condition(it) }!!
    }

    private suspend fun awaitRuns(count: Int) = withTimeout(TIMEOUT) {
        while (runs.readLines().size < count) delay(50.milliseconds)
    }

    private fun BatchRunState.item(packageName: String) = items.single { it.id == packageName }

    @Test
    fun `missing apks are fetched one after another and attached`() = runBlocking {
        trustHelper()
        autoDownload()
        release.writeText("")
        coordinator.enqueue(listOf(BatchTarget(FIRST), BatchTarget(SECOND)), isSimpleMode = false)

        val queue = awaitQueue { (val items, val busyItemIds) -> items.all { it.source != null } && busyItemIds.isEmpty() }
        assertEquals("$FIRST-1.0.apk", queue.item(FIRST).source?.file?.name)
        assertEquals("$SECOND-1.0.apk", queue.item(SECOND).source?.file?.name)
        assertEquals(listOf(null, null), queue.items.map { it.helperFetch })
        assertEquals(listOf(FIRST, SECOND), runs.readLines().sorted())
    }

    @Test
    fun `adding an app keeps a running download instead of starting it again`() = runBlocking {
        trustHelper()
        autoDownload()
        coordinator.enqueue(listOf(BatchTarget(FIRST)), isSimpleMode = false)
        awaitRuns(1)

        coordinator.enqueue(listOf(BatchTarget(SECOND)), isSimpleMode = false)
        val queue = awaitQueue { it.items.size == 2 && it.item(SECOND).helperFetch != null }
        assertEquals(true, queue.item(FIRST).isFetching)
        assertEquals(ApkDownloadStage.Waiting, queue.item(SECOND).helperFetch)

        release.writeText("")
        awaitQueue { state -> state.items.all { it.source != null } }
        assertEquals(listOf(FIRST, SECOND), runs.readLines())
    }

    @Test
    fun `an apk the user attaches is not replaced by a running download`() = runBlocking {
        trustHelper()
        coordinator.enqueue(listOf(BatchTarget(FIRST)), isSimpleMode = false)
        awaitQueue { it.item(FIRST).supportedApp != null }
        coordinator.fetchWithHelper(FIRST, isSimpleMode = false)
        awaitRuns(1)

        val picked = File(scratch, "picked.apk").writeApk(FIRST, "1.0")
        coordinator.attachApk(FIRST, picked, isSimpleMode = false)
        release.writeText("")
        assertNull(awaitQueue { it.item(FIRST).source != null }.item(FIRST).helperFetch)
        delay(1.seconds)
        assertEquals(picked.absolutePath, coordinator.state.value?.item(FIRST)?.source?.file?.absolutePath)
    }

    @Test
    fun `excluding an app or starting the run stops its download`() = runBlocking {
        trustHelper()
        val ready = File(scratch, "ready.apk").writeApk(FIRST, "1.0")
        coordinator.enqueue(listOf(BatchTarget(FIRST, ready.absolutePath), BatchTarget(SECOND)), isSimpleMode = false)
        awaitQueue { it.item(FIRST).state == BatchItemState.READY }

        coordinator.fetchWithHelper(SECOND, isSimpleMode = false)
        awaitRuns(1)
        coordinator.toggleExcluded(SECOND)
        assertNull(coordinator.state.value?.item(SECOND)?.helperFetch)
        coordinator.toggleExcluded(SECOND)

        coordinator.fetchWithHelper(SECOND, isSimpleMode = false)
        awaitRuns(2)
        coordinator.start(isSimpleMode = false)
        assertNull(coordinator.state.value?.item(SECOND)?.helperFetch)
        val finished = withTimeout(TIMEOUT) { coordinator.state.first { it?.phase == BatchPhase.FINISHED } }
        assertEquals(BatchItemState.NEEDS_APK, finished?.item(SECOND)?.state)
    }

    @Test
    fun `headless runs emit no batch notifications`() = runBlocking {
        val sent = mutableListOf<Triple<String, String, Boolean>>()
        AppNotifier.presenterOverride = { title, body, sound -> sent += Triple(title, body, sound) }

        AppNotifier.batchPatchingFinished(succeeded = 2, failed = 0)
        AppNotifier.batchInstallFinished(installed = 2, failed = 0, deviceName = "Pixel")

        val ready = File(scratch, "ready.apk").writeApk(FIRST, "1.0")
        coordinator.enqueue(listOf(BatchTarget(FIRST, ready.absolutePath)), isSimpleMode = false)
        awaitQueue { it.item(FIRST).state == BatchItemState.READY }
        coordinator.start(isSimpleMode = false)
        withTimeout(TIMEOUT) { coordinator.state.first { it?.phase == BatchPhase.FINISHED } }

        assertEquals(emptyList(), sent)
    }

    @Test
    fun `coordinator emits patching notification when backgrounded run finishes`() = runBlocking {
        Locale.setDefault(Locale.ENGLISH)
        val sent = java.util.Collections.synchronizedList(mutableListOf<Triple<String, String, Boolean>>())
        AppNotifier.backgroundCheck = { true }
        AppNotifier.presenterOverride = { title, body, sound -> sent += Triple(title, body, sound) }

        val ready = File(scratch, "ready.apk").writeApk(FIRST, "1.0")
        coordinator.enqueue(listOf(BatchTarget(FIRST, ready.absolutePath)), isSimpleMode = false)
        awaitQueue { it.item(FIRST).state == BatchItemState.READY }

        coordinator.start(isSimpleMode = false)
        val finished = withTimeout(TIMEOUT) { coordinator.state.first { it?.phase == BatchPhase.FINISHED } }
        withTimeout(TIMEOUT) { while (sent.isEmpty()) delay(20.milliseconds) }
        val appName = finished!!.item(FIRST).appName

        assertEquals(1, sent.size)
        val [title, body, sound] = sent.single()
        assertEquals("Patching $appName failed", title)
        assertEquals("Open Morphe to view details", body)
        assertEquals(false, sound)
    }

    @Test
    fun `batch notification routing and preference toggles work as expected`() = runBlocking {
        Locale.setDefault(Locale.ENGLISH)
        val sent = mutableListOf<Triple<String, String, Boolean>>()
        AppNotifier.backgroundCheck = { true }
        AppNotifier.presenterOverride = { title, body, sound -> sent += Triple(title, body, sound) }

        // Zero-item no-op
        AppNotifier.batchPatchingFinished(succeeded = 0, failed = 0)
        AppNotifier.batchInstallFinished(installed = 0, failed = 0, deviceName = "Pixel")
        assertEquals(emptyList(), sent)

        // Single-item delegation
        AppNotifier.batchPatchingFinished(succeeded = 1, failed = 0, singleAppName = "YouTube")
        AppNotifier.batchPatchingFinished(succeeded = 0, failed = 1, singleAppName = "Reddit")
        AppNotifier.batchInstallFinished(installed = 1, failed = 0, deviceName = "Pixel", singleAppName = "YouTube")
        AppNotifier.batchInstallFinished(installed = 0, failed = 1, deviceName = "Pixel", singleAppName = "Reddit")
        AppNotifier.batchInstallFinished(installed = 1, failed = 0, deviceName = "Pixel", singleAppName = "YouTube", singleItemIsMount = true)
        AppNotifier.batchInstallFinished(installed = 0, failed = 1, deviceName = "Pixel", singleAppName = "Reddit", singleItemIsMount = true)

        // Multi-device single-app install & mount
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 0, total = 0)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 2, total = 2)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 1, total = 2)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 0, total = 2)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 2, total = 2, isMount = true)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 1, total = 2, isMount = true)
        AppNotifier.installFinished("YouTube", "Pixel, Tablet", succeeded = 0, total = 2, isMount = true)

        // Multi-item batch summaries
        AppNotifier.preferences = NotificationPreferences(playSound = true)
        AppNotifier.batchPatchingFinished(succeeded = 3, failed = 0)
        AppNotifier.batchPatchingFinished(succeeded = 2, failed = 1)
        AppNotifier.batchPatchingFinished(succeeded = 0, failed = 2)
        AppNotifier.batchInstallFinished(installed = 3, failed = 0, deviceName = "Pixel")
        AppNotifier.batchInstallFinished(installed = 2, failed = 1, deviceName = "Pixel")
        AppNotifier.batchInstallFinished(installed = 0, failed = 2, deviceName = "Pixel")

        assertEquals(
            listOf(
                Triple("YouTube is patched", "Open Morphe to install", false),
                Triple("Patching Reddit failed", "Open Morphe to view details", false),
                Triple("YouTube is installed", "Installed on Pixel", false),
                Triple("Failed to install Reddit", "Open Morphe to view details", false),
                Triple("YouTube is mounted", "Mounted on Pixel", false),
                Triple("Failed to mount Reddit", "Open Morphe to view details", false),
                Triple("YouTube is installed", "Installed on Pixel, Tablet", false),
                Triple("YouTube installed on 1 of 2 devices", "Open Morphe to view details", false),
                Triple("Failed to install YouTube", "Open Morphe to view details", false),
                Triple("YouTube is mounted", "Mounted on Pixel, Tablet", false),
                Triple("YouTube mounted on 1 of 2 devices", "Open Morphe to view details", false),
                Triple("Failed to mount YouTube", "Open Morphe to view details", false),
                Triple("3 apps patched", "Open Morphe to install", true),
                Triple("Batch patching finished", "2 patched, 1 failed", true),
                Triple("Patching failed for 2 apps", "Open Morphe to view details", true),
                Triple("3 apps installed", "Installed on Pixel", true),
                Triple("2 of 3 apps installed", "1 failed on Pixel", true),
                Triple("Failed to install 2 apps", "Open Morphe to view details", true),
            ),
            sent,
        )

        // Preference gating
        sent.clear()
        AppNotifier.preferences = NotificationPreferences(enabled = false)
        AppNotifier.batchPatchingFinished(succeeded = 2, failed = 0)
        AppNotifier.batchInstallFinished(installed = 2, failed = 0, deviceName = "Pixel")

        AppNotifier.preferences = NotificationPreferences(enabled = true, patchingFinished = false, installFinished = true)
        AppNotifier.batchPatchingFinished(succeeded = 2, failed = 0)
        AppNotifier.batchInstallFinished(installed = 2, failed = 0, deviceName = "Pixel")

        AppNotifier.preferences = NotificationPreferences(enabled = true, patchingFinished = true, installFinished = false)
        AppNotifier.batchPatchingFinished(succeeded = 2, failed = 0)
        AppNotifier.batchInstallFinished(installed = 2, failed = 0, deviceName = "Pixel")

        assertEquals(
            listOf(
                Triple("2 apps installed", "Installed on Pixel", false),
                Triple("2 apps patched", "Open Morphe to install", false),
            ),
            sent,
        )
    }

    private companion object {
        const val PACKAGE_PREFIX = "com.example.batch."
        const val FIRST = "${PACKAGE_PREFIX}first"
        const val SECOND = "${PACKAGE_PREFIX}second"
        val TIMEOUT = 20.seconds
    }
}
