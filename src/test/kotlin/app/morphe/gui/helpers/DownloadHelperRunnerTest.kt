/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeFalse

class DownloadHelperRunnerTest {

    private val scratch: File = Files.createTempDirectory("helper-runner-test").toFile()

    private fun helper(script: String): DownloadHelper {
        assumeFalse(System.getProperty("os.name").lowercase().contains("win"))
        val file = File(scratch, "helper-${System.nanoTime()}.sh")
        file.writeText("#!/bin/sh\n$script\n")
        file.setExecutable(true)
        return DownloadHelper(
            id = "test.helper",
            name = "Test Helper",
            version = "1.0",
            author = null,
            website = null,
            launch = HelperLaunch(HelperLaunchType.EXECUTABLE, file.absolutePath),
            trust = HelperTrust.TRUSTED,
        )
    }

    private fun request(requestId: String, outputDir: File) = HelperRequest(
        requestId = requestId,
        caller = HelperCaller("Morphe Desktop", "test"),
        packageName = "com.example.app",
        appName = "Example",
        versionName = "1.2.3",
        supportedAbis = listOf("arm64-v8a"),
        formFactor = "mobile",
        allowSplitArchive = false,
        stockInstallRequired = false,
        webSearchUrl = "https://example.com/search",
        fallbackWebUrl = "https://example.com/fallback",
        outputDir = outputDir.absolutePath,
    )

    @Test
    fun `delivers the one file and passes the request`() = runBlocking {
        val captured = File(scratch, "captured-request.json")
        val progress = mutableListOf<HelperRunProgress>()
        val outcome = DownloadHelperRunner.run(
            helper(
                """
                [ "$1" = "--morphe-request" ] || exit 9
                cp "$2" "${captured.absolutePath}"
                printf '{"downloadedBytes":5,"totalBytes":10}' > progress.tmp && mv progress.tmp progress.json
                sleep 1
                printf 'apk-bytes' > output/app.apk.part
                mv output/app.apk.part output/app.apk
                printf '{"source":"example.com"}' > result.json
                exit 0
                """.trimIndent()
            ),
            request = ::request,
            onProgress = { progress += it },
        )
        val delivered = assertIs<HelperRunOutcome.Delivered>(outcome)
        assertEquals("example.com", delivered.source)
        assertEquals(File(MorpheData.downloadedApksDir, "com.example.app-1.2.3.apk"), delivered.file)
        assertEquals("apk-bytes", delivered.file.readText())
        assertEquals(0.5f, progress.single().fraction)
        val sent = HelperJson.decodeFromString<HelperRequest>(captured.readText())
        assertEquals("com.example.app", sent.packageName)
        assertEquals("1.2.3", sent.versionName)
        assertTrue(MorpheData.helperRequestsDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `oversized progress file is ignored`() = runBlocking {
        val progress = mutableListOf<HelperRunProgress>()
        DownloadHelperRunner.run(
            helper(
                """
                printf '{"downloadedBytes":5,"totalBytes":10,"message":"%070000d"}' 0 > progress.tmp
                mv progress.tmp progress.json
                sleep 1
                exit 1
                """.trimIndent()
            ),
            ::request,
        ) { progress += it }
        assertTrue(progress.isEmpty())
    }

    @Test
    fun `exit code 2 means cancelled in the helper`() = runBlocking {
        val outcome = DownloadHelperRunner.run(helper("exit 2"), ::request) {}
        assertEquals(HelperRunOutcome.CancelledInHelper, outcome)
    }

    @Test
    fun `failure carries the helper's message`() = runBlocking {
        val outcome = DownloadHelperRunner.run(
            helper("""printf '{"message":"Nothing found for 1.2.3"}' > result.json; exit 1"""),
            ::request,
        ) {}
        assertEquals(HelperRunOutcome.Failed(HelperFailure.HELPER_FAILED, "Nothing found for 1.2.3"), outcome)
    }

    @Test
    fun `two files are not an answer`() = runBlocking {
        val outcome = DownloadHelperRunner.run(
            helper("printf a > output/a.apk; printf b > output/b.apk; exit 0"),
            ::request,
        ) {}
        assertEquals(HelperRunOutcome.Failed(HelperFailure.NO_FILE), outcome)
    }

    @Test
    fun `split archive is refused when not allowed`() = runBlocking {
        val outcome = DownloadHelperRunner.run(helper("printf a > output/a.apkm; exit 0"), ::request) {}
        assertEquals(HelperRunOutcome.Failed(HelperFailure.SPLIT_NOT_ALLOWED), outcome)
    }

    @Test
    fun `missing helper file cannot start`() = runBlocking {
        val missing = helper("exit 0").copy(launch = HelperLaunch(HelperLaunchType.EXECUTABLE, "/nonexistent/helper"))
        val outcome = DownloadHelperRunner.run(missing, ::request) {}
        assertIs<HelperRunOutcome.Failed>(outcome)
        assertEquals(HelperFailure.COULD_NOT_START, outcome.failure)
    }

    @Test
    fun `cancelling stops the helper`() = runBlocking {
        val marker = File(scratch, "still-running")
        val running = async {
            DownloadHelperRunner.run(helper("sleep 30; touch ${marker.absolutePath}"), ::request) {}
        }
        delay(1.seconds)
        withTimeout(10.seconds) {
            running.cancel()
            running.join()
        }
        assertTrue(running.isCancelled)
        assertTrue(MorpheData.helperRequestsDir.listFiles().orEmpty().isEmpty())
        assertTrue(!marker.exists())
    }
}
