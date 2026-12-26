/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.config

import app.morphe.engine.MorpheData
import app.morphe.engine.PatchEngine.Config.Companion.DEFAULT_KEYSTORE_ALIAS
import app.morphe.engine.PatchEngine.Config.Companion.DEFAULT_KEYSTORE_PASSWORD
import app.morphe.engine.SaveOriginalApk
import app.morphe.engine.util.Logger
import app.morphe.engine.util.PortablePaths
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

open class EngineConfigRepository(
    private val configFile: File = MorpheData.configFile,
) {
    private val mutex = Mutex()
    private var cachedConfig: EngineConfig? = null
    private val _configFlow = MutableStateFlow<EngineConfig?>(null)
    val configFlow: StateFlow<EngineConfig?> = _configFlow.asStateFlow()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    open suspend fun loadConfig(): EngineConfig = withContext(Dispatchers.IO) {
        mutex.withLock {
            cachedConfig?.let {
                _configFlow.value = it
                return@withContext it
            }
            if (!configFile.exists()) {
                val default = EngineConfig()
                cachedConfig = default
                _configFlow.value = default
                return@withContext default
            }
            try {
                val config = json.decodeFromJsonElement<EngineConfig>(readConfigJson(configFile, json))
                cachedConfig = config
                _configFlow.value = config
                config
            } catch (e: Exception) {
                Logger.warn("Failed to parse engine config from ${configFile.absolutePath}: ${e.message}")
                val fallback = EngineConfig()
                cachedConfig = fallback
                _configFlow.value = fallback
                fallback
            }
        }
    }

    suspend fun saveConfig(update: (EngineConfig) -> EngineConfig) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = cachedConfig ?: if (configFile.exists()) {
                runCatching {
                    json.decodeFromJsonElement<EngineConfig>(readConfigJson(configFile, json))
                }.getOrDefault(EngineConfig())
            } else EngineConfig()

            val updated = update(current)
            val engineObj = json.encodeToJsonElement(EngineConfig.serializer(), updated).jsonObject
            mergeAndSaveJsonObject(configFile, json, engineObj)
            cachedConfig = updated
            _configFlow.value = updated
        }
    }

    suspend fun setKeystoreDetails(path: String?, password: String?, alias: String, entryPassword: String) =
        saveConfig {
            it.copy(
                keystorePath = path?.let(PortablePaths::storableForm),
                keystorePassword = password,
                keystoreAlias = alias,
                keystoreEntryPassword = entryPassword,
            )
        }

    suspend fun resetKeystore() =
        saveConfig {
            it.copy(
                keystorePath = null,
                keystorePassword = null,
                keystoreAlias = DEFAULT_KEYSTORE_ALIAS,
                keystoreEntryPassword = DEFAULT_KEYSTORE_PASSWORD,
            )
        }

    suspend fun setKeystorePath(path: String?) =
        saveConfig { it.copy(keystorePath = path?.let(PortablePaths::storableForm)) }

    suspend fun setDefaultOutputDirectory(path: String?) =
        saveConfig { it.copy(defaultOutputDirectory = path?.let(PortablePaths::storableForm)) }

    suspend fun setKeepArchitectures(keep: Set<String>) =
        saveConfig { it.copy(keepArchitectures = keep) }

    suspend fun setAutoCleanupTempFiles(enabled: Boolean) =
        saveConfig { it.copy(autoCleanupTempFiles = enabled) }

    suspend fun setSaveOriginalApkMode(mode: SaveOriginalApk?) =
        saveConfig { it.copy(saveOriginalApks = mode != null, moveOriginalApks = mode == SaveOriginalApk.MOVE) }

    suspend fun setAutoStartAdb(enabled: Boolean) =
        saveConfig { it.copy(autoStartAdb = enabled) }

    suspend fun setAutoInstallAfterPatching(enabled: Boolean) =
        saveConfig { it.copy(autoInstallAfterPatching = enabled) }

    suspend fun setAutoRouteLinksAfterInstall(enabled: Boolean) =
        saveConfig { it.copy(autoRouteLinksAfterInstall = enabled) }

    suspend fun setDisableStockLinksAfterInstall(enabled: Boolean) =
        saveConfig { it.copy(disableStockLinksAfterInstall = enabled) }

    suspend fun setDeveloperOptions(enabled: Boolean) =
        saveConfig { it.copy(developerOptions = enabled) }

    suspend fun setValidateFingerprints(enabled: Boolean) =
        saveConfig { it.copy(validateFingerprints = enabled) }

    suspend fun setVerifyWithSdk(enabled: Boolean) =
        saveConfig { it.copy(verifyWithSdk = enabled) }

    suspend fun setCustomAndroidSdkPath(path: String?) =
        saveConfig { it.copy(customAndroidSdkPath = path?.let(PortablePaths::storableForm)) }

    suspend fun setOutputFileNamePattern(pattern: String) =
        saveConfig { it.copy(outputFileNamePattern = pattern) }

    suspend fun setOutputFolderPerApp(enabled: Boolean) =
        saveConfig { it.copy(outputFolderPerApp = enabled) }

    suspend fun setDeleteApkAfterInstall(mode: DeleteApkAfterInstall) =
        saveConfig { it.copy(deleteApkAfterInstall = mode) }

    suspend fun setForeignKeyAction(action: ForeignKeyAction) =
        saveConfig { it.copy(foreignKeyAction = action) }

    suspend fun setLastLocalPatchDir(path: String?) =
        saveConfig { it.copy(lastLocalPatchDir = path) }

    suspend fun setExcludedMppPatterns(patterns: List<String>) =
        saveConfig { it.copy(excludedMppPatterns = patterns) }

    companion object {
        val shared: EngineConfigRepository by lazy { EngineConfigRepository() }
    }
}

/** GUI and engine settings share one file, so all their read-merge-writes go through this one lock. */
private val configFileLock = Any()

/** Cached last read/saved config JSON so GUI and engine repos share one parse (guarded by [configFileLock]). */
private var lastConfigJson: Pair<File, JsonObject>? = null

internal fun readConfigJson(configFile: File, json: Json): JsonObject = synchronized(configFileLock) {
    lastConfigJson?.takeIf { [file, _] -> file == configFile }?.second
        ?: json.parseToJsonElement(configFile.readText()).jsonObject.also { lastConfigJson = configFile to it }
}

internal fun mergeAndSaveJsonObject(
    configFile: File,
    json: Json,
    newEntries: JsonObject,
) {
    synchronized(configFileLock) {
        val existingObj = if (configFile.exists()) {
            runCatching { json.parseToJsonElement(configFile.readText()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        } else JsonObject(emptyMap())

        val mergedMap = existingObj.toMutableMap()
        newEntries.forEach { [k, v] -> mergedMap[k] = v }
        val merged = JsonObject(mergedMap)
        val mergedJson = json.encodeToString(JsonObject.serializer(), merged)

        configFile.parentFile?.mkdirs()
        // Write to a temporary file before moving so readers never see a half-written file.
        val tmp = File(configFile.parentFile, "${configFile.name}.tmp")
        tmp.writeText(mergedJson)
        try {
            Files.move(tmp.toPath(), configFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: IOException) {
            // ATOMIC_MOVE is unsupported here, or (on Windows) a reader has the file open; write in place under the lock.
            tmp.delete()
            configFile.writeText(mergedJson)
        }
        lastConfigJson = configFile to merged
    }
}
