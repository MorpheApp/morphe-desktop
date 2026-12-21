/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.util.Logger
import app.morphe.gui.data.repository.ConfigRepository
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class KnownDownloadHelper(
    val id: String,
    val name: String,
    val version: String,
    val launch: HelperLaunch,
)

@Serializable
data class DownloadHelperPrefs(
    val trusted: List<KnownDownloadHelper> = emptyList(),
    val declined: List<KnownDownloadHelper> = emptyList(),
    val openRightAway: Boolean = false,
    val autoDownloadInBatch: Boolean = false,
)

enum class HelperTrust { TRUSTED, UNTRUSTED, MISSING }

data class DownloadHelper(
    val id: String,
    val name: String,
    val version: String,
    val author: String?,
    val website: String?,
    val launch: HelperLaunch,
    val trust: HelperTrust,
    val updatedFrom: String? = null,
) {
    val isTrusted: Boolean get() = trust == HelperTrust.TRUSTED
    val file: File get() = File(launch.path)
}

data class DownloadHelpersState(
    val helpers: List<DownloadHelper> = emptyList(),
    val openRightAway: Boolean = false,
    val autoDownloadInBatch: Boolean = false,
    val awaitingTrust: DownloadHelper? = null,
    val isScanning: Boolean = false,
) {
    val trusted: List<DownloadHelper> get() = helpers.filter { it.isTrusted }
    val untrusted: List<DownloadHelper> get() = helpers.filter { it.trust == HelperTrust.UNTRUSTED }
    val directHelper: DownloadHelper? get() = trusted.singleOrNull()?.takeIf { openRightAway }
    val batchHelper: DownloadHelper? get() = trusted.firstOrNull()?.takeIf { autoDownloadInBatch }
}

sealed interface AddHelperResult {
    data class Added(val helper: DownloadHelper) : AddHelperResult
    data object NoAnswer : AddHelperResult
    data object InvalidAnswer : AddHelperResult
}

class DownloadHelperRepository(
    private val configRepository: ConfigRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(DownloadHelpersState())
    val state: StateFlow<DownloadHelpersState> = _state.asStateFlow()

    private val updatedThisSession = mutableMapOf<String, String>()

    init {
        rescan()
    }

    fun rescan() {
        scope.launch { scan() }
    }

    suspend fun scan() = mutex.withLock {
        _state.update { it.copy(isScanning = true) }
        val registrations = withContext(Dispatchers.IO) { readRegistrations() }
        var prefs = loadPrefs()

        val bumped = prefs.trusted.map { known ->
            val current = registrations.firstOrNull { it.id == known.id && it.launch?.path == known.launch.path }
            if (current != null && current.version != known.version) {
                updatedThisSession[known.id] = known.version
                known.copy(name = current.name, version = current.version)
            } else {
                known
            }
        }
        if (bumped != prefs.trusted) {
            prefs = prefs.copy(trusted = bumped)
            savePrefs(prefs)
        }

        val found = registrations.map { registration ->
            val launch = registration.launch!!
            val isTrusted = prefs.trusted.any { it.id == registration.id && it.launch.path == launch.path }
            DownloadHelper(
                id = registration.id,
                name = registration.name.take(MAX_NAME_LENGTH),
                version = registration.version,
                author = registration.author?.takeIf { it.isNotBlank() },
                website = registration.website?.takeIf { it.startsWith("https://") },
                launch = launch,
                trust = if (isTrusted) HelperTrust.TRUSTED else HelperTrust.UNTRUSTED,
                updatedFrom = if (isTrusted) updatedThisSession[registration.id] else null,
            )
        }
        val missing = prefs.trusted
            .filter { known -> found.none { it.id == known.id && it.launch.path == known.launch.path } }
            .map { known ->
                DownloadHelper(
                    id = known.id,
                    name = known.name,
                    version = known.version,
                    author = null,
                    website = null,
                    launch = known.launch,
                    trust = HelperTrust.MISSING,
                )
            }

        val helpers = (found + missing).sortedWith(compareBy({ it.trust.ordinal }, { it.name.lowercase() }))
        val awaiting = _state.value.awaitingTrust?.takeIf { pending -> found.any { it.matches(pending) && !it.isTrusted } }
            ?: found.firstOrNull { helper ->
                !helper.isTrusted && prefs.declined.none { it.id == helper.id && it.launch.path == helper.launch.path }
            }
        _state.update {
            it.copy(
                helpers = helpers,
                openRightAway = prefs.openRightAway,
                autoDownloadInBatch = prefs.autoDownloadInBatch,
                awaitingTrust = awaiting,
                isScanning = false,
            )
        }
    }

    fun review(helper: DownloadHelper) {
        _state.update { it.copy(awaitingTrust = helper) }
    }

    fun trust(helper: DownloadHelper) = edit { prefs ->
        val known = helper.toKnown()
        prefs.copy(
            trusted = prefs.trusted.filterNot { it.id == helper.id } + known,
            declined = prefs.declined.filterNot { it.id == helper.id },
        )
    }

    fun decline(helper: DownloadHelper) = edit { prefs ->
        prefs.copy(
            trusted = prefs.trusted.filterNot { it.id == helper.id && it.launch.path == helper.launch.path },
            declined = prefs.declined.filterNot { it.id == helper.id } + helper.toKnown(),
        )
    }

    fun forget(helper: DownloadHelper) {
        scope.launch {
            withContext(Dispatchers.IO) {
                val registration = DownloadHelperFolder.registrationFile(helper.id)
                if (registration.isFile) runCatching { registration.delete() }
            }
            edit { prefs ->
                prefs.copy(
                    trusted = prefs.trusted.filterNot { it.id == helper.id },
                    declined = prefs.declined.filterNot { it.id == helper.id },
                )
            }
        }
    }

    fun setOpenRightAway(enabled: Boolean) = edit { it.copy(openRightAway = enabled) }

    fun setAutoDownloadInBatch(enabled: Boolean) = edit { it.copy(autoDownloadInBatch = enabled) }

    suspend fun add(file: File): AddHelperResult = withContext(Dispatchers.IO) {
        val launch = HelperLaunch(
            type = if (file.extension.equals("jar", ignoreCase = true)) HelperLaunchType.JAR else HelperLaunchType.EXECUTABLE,
            path = file.absolutePath,
        )
        val answer = describe(launch) ?: return@withContext AddHelperResult.NoAnswer
        val registration = runCatching { HelperJson.decodeFromString<HelperRegistration>(answer) }.getOrNull()
            ?.copy(launch = launch)
            ?.takeIf { it.isValid() }
            ?: return@withContext AddHelperResult.InvalidAnswer
        writeRegistration(registration)
        edit { prefs -> prefs.copy(declined = prefs.declined.filterNot { it.id == registration.id }) }.join()
        val added = _state.value.helpers.firstOrNull { it.id == registration.id && it.launch == launch }
            ?: return@withContext AddHelperResult.InvalidAnswer
        if (!added.isTrusted) _state.update { it.copy(awaitingTrust = added) }
        AddHelperResult.Added(added)
    }

    private fun edit(transform: (DownloadHelperPrefs) -> DownloadHelperPrefs) = scope.launch {
        mutex.withLock {
            val prefs = loadPrefs()
            val updated = transform(prefs)
            if (updated != prefs) savePrefs(updated)
            _state.update { it.copy(awaitingTrust = null) }
        }
        scan()
    }

    private suspend fun loadPrefs(): DownloadHelperPrefs = configRepository.loadConfig().downloadHelpers

    private suspend fun savePrefs(prefs: DownloadHelperPrefs) {
        configRepository.saveConfig(configRepository.loadConfig().copy(downloadHelpers = prefs))
    }

    private fun describe(launch: HelperLaunch): String? {
        val process = try {
            ProcessBuilder(launch.command("--morphe-describe")).redirectErrorStream(false).start()
        } catch (e: Exception) {
            Logger.warn("Could not start ${launch.path} to describe it: ${e.message}")
            return null
        }
        process.outputStream.close()
        val output = StringBuilder()
        val reader = Thread {
            runCatching {
                process.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(4096)
                    while (output.length < MAX_REGISTRATION_BYTES) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.appendRange(buffer, 0, read)
                    }
                }
            }
        }.apply { isDaemon = true; start() }
        Thread { runCatching { process.errorStream.transferTo(OutputStream.nullOutputStream()) } }
            .apply { isDaemon = true; start() }
        val finished = process.waitFor(DESCRIBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            Logger.warn("${launch.path} did not answer --morphe-describe in time")
            return null
        }
        reader.join(1_000)
        if (process.exitValue() != 0) return null
        return output.toString().trim().substringFrom('{')
    }

    private fun readRegistrations(): List<HelperRegistration> {
        val files = DownloadHelperFolder.dir.listFiles { file -> file.isFile && file.extension == "json" }.orEmpty()
        return files.mapNotNull { file ->
            if (file.length() > MAX_REGISTRATION_BYTES) return@mapNotNull null
            val registration = runCatching { HelperJson.decodeFromString<HelperRegistration>(file.readText()) }
                .onFailure { Logger.warn("Ignoring download helper registration ${file.name}: ${it.message}") }
                .getOrNull()
                ?: return@mapNotNull null
            registration.takeIf { it.isValid() && file.nameWithoutExtension == it.id }
        }
    }

    private fun writeRegistration(registration: HelperRegistration) {
        val folder = DownloadHelperFolder.dir.apply { mkdirs() }
        val temp = File.createTempFile(".${registration.id}", ".tmp", folder)
        temp.writeText(HelperJson.encodeToString(HelperRegistration.serializer(), registration))
        Files.move(
            temp.toPath(),
            DownloadHelperFolder.registrationFile(registration.id).toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    private fun HelperRegistration.isValid(): Boolean {
        val launch = launch ?: return false
        return protocolVersion >= 1 &&
            ID_PATTERN.matches(id) &&
            name.isNotBlank() &&
            version.isNotBlank() &&
            File(launch.path).let { it.isAbsolute && it.isFile }
    }

    private fun DownloadHelper.toKnown() = KnownDownloadHelper(id = id, name = name, version = version, launch = launch)

    private fun DownloadHelper.matches(other: DownloadHelper) = id == other.id && launch.path == other.launch.path

    private fun String.substringFrom(char: Char): String = indexOf(char).let { if (it < 0) this else substring(it) }

    private companion object {
        val ID_PATTERN = Regex("[a-z0-9._-]{1,100}")
        const val MAX_NAME_LENGTH = 50
        const val MAX_REGISTRATION_BYTES = 64 * 1024
        const val DESCRIBE_TIMEOUT_SECONDS = 10L
    }
}

fun HelperLaunch.command(vararg arguments: String): List<String> = when (type) {
    HelperLaunchType.JAR -> listOf(File(System.getProperty("java.home"), "bin/java").absolutePath, "-jar", path)
    HelperLaunchType.EXECUTABLE -> listOf(path)
} + arguments
