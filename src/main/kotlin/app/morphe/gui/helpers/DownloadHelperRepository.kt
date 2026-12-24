/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import app.morphe.engine.util.Logger
import app.morphe.gui.data.repository.ConfigRepository
import java.io.File
import java.io.IOException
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

/** What Morphe remembers about a helper the user trusted or declined. Trust is tied to [id] and the path in [launch]. */
@Serializable
data class KnownDownloadHelper(
    val id: String,
    val name: String,
    val version: String,
    val launch: HelperLaunch,
) {
    fun isSameAs(id: String, launch: HelperLaunch): Boolean = this.id == id && this.launch.path == launch.path
}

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

    /** The helper a version tag starts without showing its menu first. */
    val directHelper: DownloadHelper? get() = trusted.singleOrNull()?.takeIf { openRightAway }

    /** The helper that fetches missing APKs in a batch without being asked. */
    val batchHelper: DownloadHelper? get() = trusted.firstOrNull()?.takeIf { autoDownloadInBatch }
}

sealed interface AddHelperResult {
    data class Added(val helper: DownloadHelper) : AddHelperResult
    data object NoAnswer : AddHelperResult
    data object InvalidAnswer : AddHelperResult
    data object NotSaved : AddHelperResult
}

/** Finds the helpers registered in [DownloadHelperFolder] and keeps which of them the user trusts. */
class DownloadHelperRepository(
    private val configRepository: ConfigRepository,
    private val folder: File = DownloadHelperFolder.dir,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(DownloadHelpersState())
    val state: StateFlow<DownloadHelpersState> = _state.asStateFlow()

    /** Version each helper had before it was updated, by helper id. Guarded by [mutex]. */
    private val updatedThisSession = mutableMapOf<String, String>()

    init {
        rescan()
    }

    fun rescan() {
        scope.launch { scan() }
    }

    private suspend fun scan() = mutex.withLock {
        _state.update { it.copy(isScanning = true) }
        try {
            applyScan(readRegistrations())
        } finally {
            _state.update { it.copy(isScanning = false) }
        }
    }

    private suspend fun applyScan(registrations: List<HelperRegistration>) {
        val registered = registrations.mapNotNull { registration -> registration.launch?.let { registration to it } }

        // A new version at the trusted path stays trusted, and is shown as updated
        configRepository.updateDownloadHelpers { prefs ->
            prefs.copy(
                trusted = prefs.trusted.map { known ->
                    val [current, _] = registered.firstOrNull { [registration, launch] -> known.isSameAs(registration.id, launch) }
                        ?: return@map known
                    if (current.version == known.version) return@map known
                    updatedThisSession[known.id] = known.version
                    known.copy(name = current.name, version = current.version)
                }
            )
        }
        (val trusted, val declined, val openRightAway, val autoDownloadInBatch) = configRepository.loadConfig().downloadHelpers

        val found = registered.map { [registration, launch] ->
            val isTrusted = trusted.any { it.isSameAs(registration.id, launch) }
            DownloadHelper(
                id = registration.id,
                name = registration.name,
                version = registration.version,
                author = registration.author,
                website = registration.website,
                launch = launch,
                trust = if (isTrusted) HelperTrust.TRUSTED else HelperTrust.UNTRUSTED,
                updatedFrom = if (isTrusted) updatedThisSession[registration.id] else null,
            )
        }
        val missing = trusted
            .filter { known -> found.none { (val id, val launch) -> known.isSameAs(id, launch) } }
            .map { (val id, val name, val version, val launch) ->
                DownloadHelper(
                    id = id,
                    name = name,
                    version = version,
                    author = null,
                    website = null,
                    launch = launch,
                    trust = HelperTrust.MISSING,
                )
            }

        val helpers = (found + missing).sortedWith(compareBy({ it.trust.ordinal }, { it.name.lowercase() }))
        val untrusted = found.filterNot { it.isTrusted }
        _state.update { state ->
            state.copy(
                helpers = helpers,
                openRightAway = openRightAway,
                autoDownloadInBatch = autoDownloadInBatch,
                // Keeps the prompt that is open, otherwise asks about the first helper the user hasn't decided on
                awaitingTrust = state.awaitingTrust?.let { (val pendingId = id, val pendingLaunch = launch) ->
                    untrusted.firstOrNull { (val id, val launch) -> id == pendingId && launch.path == pendingLaunch.path }
                } ?: untrusted.firstOrNull { (val id, val launch) -> declined.none { it.isSameAs(id, launch) } },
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
            trusted = prefs.trusted.filterNot { it.isSameAs(helper.id, helper.launch) },
            declined = prefs.declined.filterNot { it.id == helper.id } + helper.toKnown(),
        )
    }

    fun forget(helper: DownloadHelper) {
        scope.launch {
            // A helper that moved is registered again under the same id, and that registration stays
            val file = registrationFile(helper.id)
            if (readRegistration(file)?.launch?.path == helper.launch.path && !file.delete()) {
                Logger.warn("Could not delete download helper registration ${file.name}")
            }
            edit { prefs ->
                prefs.copy(
                    trusted = prefs.trusted.filterNot { it.isSameAs(helper.id, helper.launch) },
                    declined = prefs.declined.filterNot { it.isSameAs(helper.id, helper.launch) },
                )
            }
        }
    }

    fun setOpenRightAway(enabled: Boolean) = edit { it.copy(openRightAway = enabled) }

    fun setAutoDownloadInBatch(enabled: Boolean) = edit { it.copy(autoDownloadInBatch = enabled) }

    /** Runs [file] once to read its registration, saves it and asks whether to trust it. */
    suspend fun add(file: File): AddHelperResult = withContext(Dispatchers.IO) {
        val launch = HelperLaunch(
            type = if (file.extension.equals("jar", ignoreCase = true)) HelperLaunchType.JAR else HelperLaunchType.EXECUTABLE,
            path = file.absolutePath,
        )
        val answer = describe(launch) ?: return@withContext AddHelperResult.NoAnswer
        val registration = decodeRegistration(answer, launch.path)
            ?.copy(launch = launch)
            ?.takeIf { it.isValid() }
            ?.trimmed()
            ?: return@withContext AddHelperResult.InvalidAnswer
        try {
            writeRegistration(registration)
        } catch (e: IOException) {
            Logger.error("Could not save the registration of download helper ${registration.id}", e)
            return@withContext AddHelperResult.NotSaved
        }
        edit { prefs -> prefs.copy(declined = prefs.declined.filterNot { it.id == registration.id }) }.join()
        val added = _state.value.helpers.firstOrNull { (val id, val helperLaunch = launch) -> id == registration.id && helperLaunch == launch }
            ?: return@withContext AddHelperResult.InvalidAnswer
        if (!added.isTrusted) _state.update { it.copy(awaitingTrust = added) }
        AddHelperResult.Added(added)
    }

    private fun edit(transform: (DownloadHelperPrefs) -> DownloadHelperPrefs) = scope.launch {
        mutex.withLock {
            configRepository.updateDownloadHelpers(transform)
            _state.update { it.copy(awaitingTrust = null) }
        }
        scan()
    }

    private fun describe(launch: HelperLaunch): String? {
        val process = try {
            ProcessBuilder(launch.command("--morphe-describe"))
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
        } catch (e: Exception) {
            Logger.warn("Could not start ${launch.path} to describe it: ${e.message}")
            return null
        }
        process.outputStream.close()
        val output = StringBuilder()
        val reader = Thread {
            try {
                process.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(4096)
                    while (output.length < MAX_REGISTRATION_BYTES) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.appendRange(buffer, 0, read)
                    }
                }
            } catch (e: IOException) {
                Logger.warn("Could not read the --morphe-describe answer of ${launch.path}: ${e.message}")
            }
        }.apply { isDaemon = true; start() }
        if (!process.waitFor(DESCRIBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            Logger.warn("${launch.path} did not answer --morphe-describe in time")
            process.stopTree()
            return null
        }
        reader.join(1_000)
        if (process.exitValue() != 0) {
            Logger.warn("${launch.path} answered --morphe-describe with exit code ${process.exitValue()}")
            return null
        }
        val trimmed = output.toString().trim()
        val jsonStart = trimmed.indexOf('{')
        return if (jsonStart < 0) trimmed else trimmed.substring(jsonStart)
    }

    private fun registrationFile(id: String): File = File(folder, "$id.json")

    private fun readRegistrations(): List<HelperRegistration> {
        val files = folder.listFiles { file -> file.isFile && file.extension == "json" }.orEmpty()
        return files.mapNotNull { file ->
            readRegistration(file)
                ?.takeIf { it.isValid() && file.nameWithoutExtension == it.id }
                ?.trimmed()
        }
    }

    private fun readRegistration(file: File): HelperRegistration? {
        if (!file.isFile || file.length() > MAX_REGISTRATION_BYTES) return null
        val text = try {
            file.readText()
        } catch (e: IOException) {
            Logger.warn("Could not read download helper registration ${file.name}: ${e.message}")
            return null
        }
        return decodeRegistration(text, file.name)
    }

    private fun decodeRegistration(text: String, origin: String): HelperRegistration? = try {
        HelperJson.decodeFromString<HelperRegistration>(text)
    } catch (e: IllegalArgumentException) {
        Logger.warn("Ignoring invalid download helper registration from $origin: ${e.message}")
        null
    }

    private fun writeRegistration(registration: HelperRegistration) {
        folder.mkdirs()
        val temp = File.createTempFile(".${registration.id}", ".tmp", folder)
        try {
            temp.writeText(HelperJson.encodeToString(HelperRegistration.serializer(), registration))
            Files.move(
                temp.toPath(),
                registrationFile(registration.id).toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } finally {
            Files.deleteIfExists(temp.toPath())
        }
    }

    private fun HelperRegistration.isValid(): Boolean {
        val launch = launch ?: return false
        return protocolVersion >= 1 &&
            ID_PATTERN.matches(id) &&
            name.isNotBlank() &&
            version.isNotBlank() &&
            File(launch.path).let { it.isAbsolute && it.isFile }
    }

    /** Cuts what the helper says about itself to a length that is fine to show. */
    private fun HelperRegistration.trimmed() = copy(
        name = name.trim().take(MAX_TEXT_LENGTH),
        version = version.trim().take(MAX_TEXT_LENGTH),
        author = author?.trim()?.take(MAX_TEXT_LENGTH)?.ifEmpty { null },
        website = website?.takeIf { it.startsWith("https://") },
    )

    private fun DownloadHelper.toKnown() = KnownDownloadHelper(id = id, name = name, version = version, launch = launch)

    private companion object {
        val ID_PATTERN = Regex("[a-z0-9._-]{1,100}")
        const val MAX_TEXT_LENGTH = 50
        const val MAX_REGISTRATION_BYTES = 64 * 1024
        const val DESCRIBE_TIMEOUT_SECONDS = 10L
    }
}

/** Command line that starts the helper with [arguments], running a jar with the Java Morphe runs on. */
fun HelperLaunch.command(vararg arguments: String): List<String> = when (type) {
    HelperLaunchType.JAR -> listOf(File(System.getProperty("java.home"), "bin/java").absolutePath, "-jar", path)
    HelperLaunchType.EXECUTABLE -> listOf(path)
} + arguments
