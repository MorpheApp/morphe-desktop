/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import app.morphe.engine.model.SupportedApp
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class ApkDownloadCoordinatorTest {

    private val scratch: File = Files.createTempDirectory("apk-download-test").toFile()
    private val coordinator = ApkDownloadCoordinator(resolveUrl = { url, _ -> url })
    private val app = SupportedApp(
        packageName = "com.example.coordinator",
        displayName = "Example",
        supportedVersions = listOf("2.0", "1.0"),
        recommendedVersion = "2.0",
    )
    private val target = ApkDownloadTarget(app, "2.0")

    @AfterTest
    fun cleanup() {
        scratch.deleteRecursively()
        MorpheData.downloadedApksDir.listFiles().orEmpty()
            .filter { it.name.startsWith(app.packageName) }
            .forEach { it.delete() }
    }

    private fun helper(script: String): DownloadHelper =
        trustedHelper(File(scratch, "helper-${System.nanoTime()}.sh").writeHelperScript(script))

    private fun helperSending(packageName: String, version: String): DownloadHelper {
        val apk = File(scratch, "$packageName-$version.apk").writeApk(packageName, version)
        return helper("""cp "${apk.absolutePath}" output/app.apk""")
    }

    private fun downloaded(version: String) = File(MorpheData.downloadedApksDir, "${app.packageName}-$version.apk")

    @Test
    fun `an apk is kept under the version it is`() = runBlocking {
        val asked = coordinator.fetch(target, helperSending(app.packageName, "2.0"), patchSources = null) {}
        assertEquals(downloaded("2.0"), assertIs<ApkFetchResult.Delivered>(asked).apk.file)
        assertFalse(asked.apk.isOtherVersion)

        val other = coordinator.fetch(target, helperSending(app.packageName, "1.0"), patchSources = null) {}
        assertEquals(downloaded("1.0"), assertIs<ApkFetchResult.Delivered>(other).apk.file)
        assertTrue(other.apk.isOtherVersion)
    }

    @Test
    fun `a wrong file leaves an earlier download alone`() = runBlocking {
        val earlier = downloaded("2.0").apply { parentFile.mkdirs(); writeText("earlier") }

        val wrongApp = coordinator.fetch(target, helperSending("com.example.other", "2.0"), patchSources = null) {}
        assertEquals(ApkFetchResult.Failed(ApkDownloadProblem.WrongFile("com.example.other", "2.0")), wrongApp)
        val wrongVersion = coordinator.fetch(target, helperSending(app.packageName, "3.0"), patchSources = null) {}
        assertEquals(ApkFetchResult.Failed(ApkDownloadProblem.WrongFile(app.packageName, "3.0")), wrongVersion)
        val unreadable = coordinator.fetch(target, helper("echo nope > output/app.apk"), patchSources = null) {}
        assertEquals(ApkFetchResult.Failed(ApkDownloadProblem.WrongFile(null, null)), unreadable)

        assertEquals("earlier", earlier.readText())
        assertFalse(downloaded("3.0").exists())
    }

    @Test
    fun `a download waits for its turn and can be cancelled`() = runBlocking {
        val started = File(scratch, "started")
        val slow = helper("touch ${started.absolutePath}; sleep 60")
        coordinator.start(target, slow, patchSources = null)
        assertEquals(ApkDownloadStage.Waiting, coordinator.active.value?.stage)
        withTimeout(10.seconds) { coordinator.active.first { it?.stage is ApkDownloadStage.Downloading } }
        assertTrue(coordinator.isBusy)

        coordinator.cancel()
        assertNull(coordinator.active.value)
        coordinator.start(target, helper("exit 2"), patchSources = null)
        withTimeout(20.seconds) { coordinator.active.first { it?.stage == ApkDownloadStage.CancelledInHelper } }
        coordinator.dismiss()
        assertNull(coordinator.active.value)
    }

    @Test
    fun `a started download is published once it is delivered`() = runBlocking {
        coordinator.start(target, helperSending(app.packageName, "2.0"), patchSources = null)
        val delivered = withTimeout(20.seconds) { coordinator.lastDelivered.first { it != null } }
        assertEquals(downloaded("2.0"), delivered?.file)
        assertNull(coordinator.active.value)
    }

    @Test
    fun `the target takes its own app in a version the patches support`() {
        assertTrue(target.accepts(app.packageName, "2.0"))
        assertTrue(target.accepts(app.packageName, "1.0"))
        assertFalse(target.accepts(app.packageName, "3.0"))
        assertFalse(target.accepts(app.packageName, null))
        assertFalse(target.accepts("com.example.other", "2.0"))
        assertTrue(ApkDownloadTarget(app, version = null).accepts(app.packageName, "3.0"))
    }
}
