/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class DownloadHelperRunnerTest {

    private val scratch: File = Files.createTempDirectory("helper-runner-test").toFile()

    @AfterTest
    fun cleanup() {
        scratch.deleteRecursively()
    }

    private fun helper(script: String): DownloadHelper =
        trustedHelper(File(scratch, "helper-${System.nanoTime()}.sh").writeHelperScript(script))

    private suspend fun outcomeOf(
        helper: DownloadHelper,
        onProgress: (HelperProgress) -> Unit = {},
    ): HelperRunOutcome = DownloadHelperRunner.run(helper, ::request, onProgress) { it }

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
        val progress = mutableListOf<HelperProgress>()
        var content: String? = null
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
        ) { outcome ->
            // The request folder is deleted once this returns
            content = (outcome as? HelperRunOutcome.Delivered)?.file?.readText()
            outcome
        }
        (val file, val source) = assertIs<HelperRunOutcome.Delivered>(outcome)
        assertEquals("example.com", source)
        assertEquals("app.apk", file.name)
        assertEquals("apk-bytes", content)
        assertEquals(0.5f, progress.single().fraction)
        (val packageName, val versionName) = HelperJson.decodeFromString<HelperRequest>(captured.readText())
        assertEquals("com.example.app", packageName)
        assertEquals("1.2.3", versionName)
        assertTrue(MorpheData.helperRequestsDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `oversized progress file is ignored`() = runBlocking {
        val progress = mutableListOf<HelperProgress>()
        outcomeOf(
            helper(
                """
                printf '{"downloadedBytes":5,"totalBytes":10,"message":"%070000d"}' 0 > progress.tmp
                mv progress.tmp progress.json
                sleep 1
                exit 1
                """.trimIndent()
            )
        ) { progress += it }
        assertTrue(progress.isEmpty())
    }

    @Test
    fun `invalid progress is skipped and the run goes on`() = runBlocking {
        val progress = mutableListOf<HelperProgress>()
        val outcome = outcomeOf(
            helper(
                """
                printf 'not json' > progress.json
                sleep 1
                printf '{"message":"  Almost there  "}' > progress.tmp && mv progress.tmp progress.json
                sleep 1
                exit 2
                """.trimIndent()
            )
        ) { progress += it }
        assertEquals(listOf(HelperProgress(message = "Almost there")), progress)
        assertEquals(HelperRunOutcome.CancelledInHelper, outcome)
    }

    @Test
    fun `exit code 2 means cancelled in the helper`() = runBlocking {
        val outcome = outcomeOf(helper("exit 2"))
        assertEquals(HelperRunOutcome.CancelledInHelper, outcome)
    }

    @Test
    fun `failure carries the helper's message`() = runBlocking {
        val outcome = outcomeOf(helper("""printf '{"message":"Nothing found for 1.2.3"}' > result.json; exit 1"""))
        assertEquals(HelperRunOutcome.Failed(HelperFailure.HELPER_FAILED, "Nothing found for 1.2.3"), outcome)
    }

    @Test
    fun `two files are not an answer`() = runBlocking {
        val outcome = outcomeOf(helper("printf a > output/a.apk; printf b > output/b.apk; exit 0"))
        assertEquals(HelperRunOutcome.Failed(HelperFailure.NO_FILE), outcome)
    }

    @Test
    fun `split archive is refused when not allowed`() = runBlocking {
        val outcome = outcomeOf(helper("printf a > output/a.apkm; exit 0"))
        assertEquals(HelperRunOutcome.Failed(HelperFailure.SPLIT_NOT_ALLOWED), outcome)
    }

    @Test
    fun `missing helper file cannot start`() = runBlocking {
        val missing = helper("exit 0").copy(launch = HelperLaunch(HelperLaunchType.EXECUTABLE, "/nonexistent/helper"))
        // Without a message, as the helper itself never said anything
        assertEquals(HelperRunOutcome.Failed(HelperFailure.COULD_NOT_START), outcomeOf(missing))
    }

    @Test
    fun `cancelling stops the helper`() = runBlocking {
        val marker = File(scratch, "still-running")
        val running = async {
            outcomeOf(helper("sleep 30; touch ${marker.absolutePath}"))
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

    @Test
    fun `cancelling kills a helper that ignores it and what it started`() = runBlocking {
        val pids = File(scratch, "pids")
        val running = async {
            // An ignored signal stays ignored in the processes a shell starts
            outcomeOf(helper("trap '' TERM; sleep 60 & echo $$ $! > ${pids.absolutePath}; wait"))
        }
        withTimeout(10.seconds) { while (!pids.isFile || !pids.readText().endsWith("\n")) delay(50.milliseconds) }
        val processes = pids.readText().trim().split(" ").mapNotNull { ProcessHandle.of(it.toLong()).orElse(null) }
        assertEquals(2, processes.size)
        withTimeout(15.seconds) {
            running.cancel()
            running.join()
            while (processes.any { it.isAlive }) delay(50.milliseconds)
        }
    }
}
