/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.MorpheData
import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.util.Logger
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class HelperRunProgress(
    val downloadedBytes: Long? = null,
    val totalBytes: Long? = null,
    val message: String? = null,
) {
    val fraction: Float?
        get() {
            val done = downloadedBytes ?: return null
            val total = totalBytes?.takeIf { it > 0 } ?: return null
            return (done.toFloat() / total).coerceIn(0f, 1f)
        }
}

enum class HelperFailure { COULD_NOT_START, HELPER_FAILED, NO_FILE, SPLIT_NOT_ALLOWED }

sealed interface HelperRunOutcome {
    data class Delivered(val file: File, val source: String?) : HelperRunOutcome
    data object CancelledInHelper : HelperRunOutcome
    data class Failed(val failure: HelperFailure, val helperMessage: String? = null) : HelperRunOutcome
}

object DownloadHelperRunner {

    suspend fun run(
        helper: DownloadHelper,
        request: (requestId: String, outputDir: File) -> HelperRequest,
        onProgress: (HelperRunProgress) -> Unit,
    ): HelperRunOutcome = withContext(Dispatchers.IO) {
        val requestId = UUID.randomUUID().toString()
        val folder = File(MorpheData.helperRequestsDir, requestId)
        val outputDir = File(folder, "output").apply { mkdirs() }
        val requestFile = File(folder, "request.json")
        val built = request(requestId, outputDir)
        requestFile.writeText(HelperJson.encodeToString(HelperRequest.serializer(), built))

        val process = try {
            ProcessBuilder(helper.launch.command("--morphe-request", requestFile.absolutePath))
                .directory(folder)
                .redirectErrorStream(true)
                .start()
        } catch (e: Exception) {
            Logger.error("Could not start download helper ${helper.id}", e)
            folder.deleteRecursively()
            return@withContext HelperRunOutcome.Failed(HelperFailure.COULD_NOT_START, e.message)
        }
        Logger.info("Started download helper ${helper.id} ${helper.version} for ${built.packageName} ${built.versionName ?: "any"}")
        process.outputStream.close()
        val logger = Thread { forwardOutput(helper, process) }.apply { isDaemon = true; start() }

        try {
            var lastProgress: HelperRunProgress? = null
            while (process.isAlive) {
                readProgress(folder)?.takeIf { it != lastProgress }?.let {
                    lastProgress = it
                    onProgress(it)
                }
                delay(PROGRESS_INTERVAL)
            }
            logger.join(1_000)
            val exitCode = process.exitValue()
            val result = readResult(folder)
            Logger.info("Download helper ${helper.id} exited with $exitCode")
            when (exitCode) {
                0 -> collectOutput(outputDir, built, result)
                EXIT_CANCELLED -> HelperRunOutcome.CancelledInHelper
                else -> HelperRunOutcome.Failed(HelperFailure.HELPER_FAILED, result?.message?.take(MAX_MESSAGE_LENGTH))
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { stop(process) }
            throw e
        } finally {
            withContext(NonCancellable) { folder.deleteRecursively() }
        }
    }

    private fun collectOutput(outputDir: File, request: HelperRequest, result: HelperResult?): HelperRunOutcome {
        val files = outputDir.listFiles().orEmpty().filterNot { it.name.endsWith(".part") }
        val file = files.singleOrNull()
            ?.takeIf { Files.isRegularFile(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
            ?.takeIf { it.extension.lowercase() in BundleFormats.SUPPORTED_EXTENSIONS }
            ?: return HelperRunOutcome.Failed(HelperFailure.NO_FILE, result?.message?.take(MAX_MESSAGE_LENGTH))
        if (!request.allowSplitArchive && BundleFormats.isBundle(file)) {
            return HelperRunOutcome.Failed(HelperFailure.SPLIT_NOT_ALLOWED)
        }
        val downloads = MorpheData.downloadedApksDir.apply { mkdirs() }
        val name = "${request.packageName}-${request.versionName ?: "any"}.${file.extension.lowercase()}"
        val kept = File(downloads, name)
        Files.move(file.toPath(), kept.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return HelperRunOutcome.Delivered(kept, result?.source?.takeIf { it.isPlainHost() })
    }

    private fun stop(process: Process) {
        if (!process.isAlive) return
        process.descendants().forEach { it.destroy() }
        process.destroy()
        if (!process.waitFor(STOP_GRACE_SECONDS, TimeUnit.SECONDS)) {
            process.descendants().forEach { it.destroyForcibly() }
            process.destroyForcibly()
        }
    }

    private fun forwardOutput(helper: DownloadHelper, process: Process) {
        var logged = 0L
        runCatching {
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (logged < MAX_LOGGED_BYTES) {
                        logged += line.length + 1
                        Logger.info("[${helper.id}] $line")
                    }
                }
            }
        }
    }

    private fun readProgress(folder: File): HelperRunProgress? {
        val file = File(folder, "progress.json").takeIf { it.isFile && it.length() < MAX_JSON_BYTES } ?: return null
        val progress = runCatching { HelperJson.decodeFromString<HelperProgress>(file.readText()) }.getOrNull() ?: return null
        return HelperRunProgress(progress.downloadedBytes, progress.totalBytes, progress.message?.take(MAX_MESSAGE_LENGTH))
    }

    private fun readResult(folder: File): HelperResult? {
        val file = File(folder, "result.json").takeIf { it.isFile && it.length() < MAX_JSON_BYTES } ?: return null
        return runCatching { HelperJson.decodeFromString<HelperResult>(file.readText()) }.getOrNull()
    }

    private fun String.isPlainHost(): Boolean = HOST_PATTERN.matches(this)

    private const val EXIT_CANCELLED = 2
    private const val STOP_GRACE_SECONDS = 5L
    private const val MAX_MESSAGE_LENGTH = 300
    private const val MAX_JSON_BYTES = 64 * 1024
    private const val MAX_LOGGED_BYTES = 1024 * 1024
    private val PROGRESS_INTERVAL = 500.milliseconds
    private val HOST_PATTERN = Regex("[A-Za-z0-9.-]{1,253}")
}
