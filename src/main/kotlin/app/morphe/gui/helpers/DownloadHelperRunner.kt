/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.util.Logger
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.stream.Collectors
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class HelperFailure { COULD_NOT_START, HELPER_FAILED, NO_FILE, SPLIT_NOT_ALLOWED }

sealed interface HelperRunOutcome {
    data class Delivered(val file: File, val source: String?) : HelperRunOutcome
    data object CancelledInHelper : HelperRunOutcome
    data class Failed(val failure: HelperFailure, val helperMessage: String? = null) : HelperRunOutcome
}

object DownloadHelperRunner {

    /**
     * Runs [helper] for one request and returns what [onOutcome] makes of the outcome. A delivered
     * file is still in the request folder at that point, and the folder is deleted afterwards, so
     * [onOutcome] has to move a file it wants to keep.
     */
    suspend fun <T> run(
        helper: DownloadHelper,
        request: (requestId: String, outputDir: File) -> HelperRequest,
        onProgress: (HelperProgress) -> Unit,
        onOutcome: suspend (HelperRunOutcome) -> T,
    ): T = withContext(Dispatchers.IO) {
        val requestId = UUID.randomUUID().toString()
        val folder = File(MorpheData.helperRequestsDir, requestId)
        try {
            val built = request(requestId, File(folder, "output"))
            onOutcome(runRequest(helper, folder, built, onProgress))
        } finally {
            if (!folder.deleteRecursively()) Logger.warn("Could not delete download helper request folder $folder")
        }
    }

    private suspend fun runRequest(
        helper: DownloadHelper,
        folder: File,
        request: HelperRequest,
        onProgress: (HelperProgress) -> Unit,
    ): HelperRunOutcome = withContext(Dispatchers.IO) {
        val process = try {
            File(request.outputDir).mkdirs()
            val requestFile = File(folder, "request.json")
            requestFile.writeText(HelperJson.encodeToString(HelperRequest.serializer(), request))
            ProcessBuilder(helper.launch.command("--morphe-request", requestFile.absolutePath))
                .directory(folder)
                .redirectErrorStream(true)
                .start()
        } catch (e: Exception) {
            Logger.error("Could not start download helper ${helper.id}", e)
            return@withContext HelperRunOutcome.Failed(HelperFailure.COULD_NOT_START)
        }
        Logger.info("Started download helper ${helper.id} ${helper.version} for ${request.packageName} ${request.versionName ?: "any"}")

        try {
            process.outputStream.close()
            val logger = Thread { forwardOutput(helper, process) }.apply { isDaemon = true; start() }
            var lastProgress: String? = null
            while (process.isAlive) {
                val text = readHelperFile(File(folder, "progress.json"))
                if (text != null && text != lastProgress) {
                    lastProgress = text
                    decodeOrNull<HelperProgress>(text, "progress.json")?.let {
                        onProgress(it.copy(message = it.message?.asHelperMessage()))
                    }
                }
                delay(PROGRESS_INTERVAL)
            }
            logger.join(1_000)
        } finally {
            if (process.isAlive) process.stopTree()
        }

        val exitCode = process.exitValue()
        val result = readHelperFile(File(folder, "result.json"))?.let { decodeOrNull<HelperResult>(it, "result.json") }
        Logger.info("Download helper ${helper.id} exited with $exitCode")
        when (exitCode) {
            0 -> findOutput(request, result)
            EXIT_CANCELLED -> HelperRunOutcome.CancelledInHelper
            else -> HelperRunOutcome.Failed(HelperFailure.HELPER_FAILED, result?.message?.asHelperMessage())
        }
    }

    private fun findOutput(request: HelperRequest, result: HelperResult?): HelperRunOutcome {
        val file = File(request.outputDir).listFiles().orEmpty()
            .filterNot { it.name.endsWith(".part") }
            .singleOrNull()
            ?.takeIf { Files.isRegularFile(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
            ?.takeIf { it.extension.lowercase() in BundleFormats.SUPPORTED_EXTENSIONS }
            ?: return HelperRunOutcome.Failed(HelperFailure.NO_FILE, result?.message?.asHelperMessage())
        if (!request.allowSplitArchive && BundleFormats.isBundle(file)) {
            return HelperRunOutcome.Failed(HelperFailure.SPLIT_NOT_ALLOWED)
        }
        return HelperRunOutcome.Delivered(file, result?.source?.takeIf(HOST_PATTERN::matches))
    }

    private fun forwardOutput(helper: DownloadHelper, process: Process) {
        var logged = 0L
        try {
            process.inputStream.bufferedReader().forEachLine { line ->
                if (logged < MAX_LOGGED_BYTES) {
                    logged += line.length + 1
                    Logger.info("[${helper.id}] $line")
                }
            }
        } catch (e: IOException) {
            // Expected when the helper is stopped while its output is being read
            Logger.debug("Stopped reading the output of download helper ${helper.id}: ${e.message}")
        }
    }

    /** Reads a file the helper wrote, or null if it is missing, too big or being replaced right now. */
    private fun readHelperFile(file: File): String? {
        if (!file.isFile || file.length() >= MAX_JSON_BYTES) return null
        return try {
            file.readText()
        } catch (e: IOException) {
            Logger.debug("Could not read ${file.name} of a download helper: ${e.message}")
            null
        }
    }

    private inline fun <reified T> decodeOrNull(text: String, name: String): T? = try {
        HelperJson.decodeFromString<T>(text)
    } catch (e: IllegalArgumentException) {
        Logger.warn("Ignoring invalid $name of a download helper: ${e.message}")
        null
    }

    private fun String.asHelperMessage(): String? = trim().take(MAX_MESSAGE_LENGTH).ifEmpty { null }

    private const val EXIT_CANCELLED = 2
    private const val MAX_MESSAGE_LENGTH = 300
    private const val MAX_JSON_BYTES = 64 * 1024
    private const val MAX_LOGGED_BYTES = 1024 * 1024
    private val PROGRESS_INTERVAL = 500.milliseconds
    private val HOST_PATTERN = Regex("[A-Za-z0-9.-]{1,253}")
}

private const val STOP_GRACE_SECONDS = 5L

/** Asks this process and everything it started to stop, and kills what is still running after a grace period. */
internal fun Process.stopTree() {
    // Collected first, since the children can't be found through a parent that is already gone. The
    // parent is stopped before them, so a script does not carry on with its next command.
    val tree = listOf(toHandle()) + descendants().collect(Collectors.toList())
    tree.forEach { it.destroy() }
    try {
        CompletableFuture.allOf(*tree.map { it.onExit() }.toTypedArray()).get(STOP_GRACE_SECONDS, TimeUnit.SECONDS)
    } catch (_: TimeoutException) {
        Logger.warn("Killing process ${pid()}, it did not stop in ${STOP_GRACE_SECONDS}s")
        tree.forEach { it.destroyForcibly() }
    }
}
