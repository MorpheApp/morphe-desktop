/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.MorpheData
import app.morphe.engine.config.mergeAndSaveJsonObject
import app.morphe.engine.util.Logger
import app.morphe.engine.util.isDevTag
import app.morphe.gui.batch.BatchInstallPolicy
import app.morphe.gui.batch.SavedBatchQueue
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.FollowMode
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.data.model.MotionPreference
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.SourceVersionPref
import app.morphe.gui.data.model.UpdateChannelPreference
import app.morphe.gui.helpers.DownloadHelperPrefs
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.backgrounds.RandomBackgroundInterval
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * Repository for managing app configuration (config.json)
 */
open class ConfigRepository(
    private val configFileProvider: (() -> File)? = null,
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "#kind"
    }

    private var cachedConfig: AppConfig? = null
    private val loadMutex = Mutex()
    private val updateMutex = Mutex()

    /**
     * Load config from file, or return default if not exists.
     */
    open suspend fun loadConfig(): AppConfig = withContext(Dispatchers.IO) {
        cachedConfig?.let { return@withContext it }

        // Callers race here at startup; the lock lets the later ones take the config the first one read.
        loadMutex.withLock {
            cachedConfig?.let { return@withLock it }

            if (configFileProvider == null) {
                // One-time migration from the legacy per-OS app-data path to the
                // unified morphe-data location. Runs once and is a no-op thereafter.
                ConfigMigration.runIfNeeded()
            }

            val configFile = configFileProvider?.invoke() ?: MorpheData.configFile

            try {
                if (configFile.exists()) {
                    val content = configFile.readText()
                    val config = json.decodeFromString<AppConfig>(content)
                    cachedConfig = config
                    Logger.info("Config loaded from ${configFile.absolutePath}")
                    config
                } else {
                    Logger.info("No config file found, using defaults")
                    val default = AppConfig()
                    saveConfig(default)
                    default
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.error("Failed to load config, using defaults", e)
                AppConfig()
            }
        }
    }

    /**
     * Save config to file.
     */
    open suspend fun saveConfig(config: AppConfig) = withContext(Dispatchers.IO) {
        try {
            val configFile = configFileProvider?.invoke() ?: MorpheData.configFile
            val guiObj = json.encodeToJsonElement(AppConfig.serializer(), config).jsonObject
            mergeAndSaveJsonObject(configFile, json, guiObj)
            cachedConfig = config
            Logger.info("Config saved to ${configFile.absolutePath}")
        } catch (e: Exception) {
            Logger.error("Failed to save config", e)
        }
    }

    suspend fun setLanguage(language: String) {
        val current = loadConfig()
        saveConfig(current.copy(language = language))
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        val current = loadConfig()
        saveConfig(current.copy(themePreference = theme.name))
    }

    suspend fun setThemeStyle(style: ThemeStyle) {
        val current = loadConfig()
        saveConfig(current.copy(themeStyle = style.name))
    }

    suspend fun setUseSharpCorners(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(useSharpCorners = enabled))
    }

    suspend fun setUseOutlines(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(useOutlines = enabled))
    }

    suspend fun setDownloadMissingAppIcons(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(downloadMissingAppIcons = enabled))
    }

    suspend fun setMotionPreference(preference: MotionPreference) {
        val current = loadConfig()
        saveConfig(current.copy(motionPreference = preference))
    }

    suspend fun setNotificationPreferences(preferences: NotificationPreferences) {
        val current = loadConfig()
        saveConfig(current.copy(notifications = preferences))
    }

    suspend fun setShowMoreAppsCard(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(showMoreAppsCard = enabled))
    }

    suspend fun setShowGreetingPhrases(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(showGreetingPhrases = enabled))
    }

    suspend fun setCommunityNoticeAcknowledged(acknowledged: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(communityNoticeAcknowledged = acknowledged))
    }

    suspend fun setHomeAppSortMode(mode: String) {
        val current = loadConfig()
        saveConfig(current.copy(homeAppSortMode = mode))
    }

    suspend fun setGlobalCardFill(fill: MorpheFill?) {
        val current = loadConfig()
        saveConfig(current.copy(globalCardFill = fill))
    }

    suspend fun clearCardFills() {
        val current = loadConfig()
        saveConfig(current.copy(cardFills = emptyMap()))
    }

    suspend fun setCardFill(packageName: String, fill: MorpheFill?) {
        val current = loadConfig()
        val updated = current.cardFills.toMutableMap().apply {
            if (fill == null) remove(packageName) else put(packageName, fill)
        }
        saveConfig(current.copy(cardFills = updated))
    }

    private suspend fun updateConfig(transform: (AppConfig) -> AppConfig) {
        updateMutex.withLock {
            val current = loadConfig()
            val updated = transform(current)
            if (updated != current) {
                saveConfig(updated)
            }
        }
    }

    /** Applies [transform] to the download helper preferences and saves them if they changed. */
    suspend fun updateDownloadHelpers(transform: (DownloadHelperPrefs) -> DownloadHelperPrefs) {
        updateConfig { it.copy(downloadHelpers = transform(it.downloadHelpers)) }
    }

    suspend fun setBackgroundType(type: String) {
        updateConfig { it.copy(backgroundType = type) }
    }

    suspend fun setRandomBackgroundInterval(interval: RandomBackgroundInterval) {
        updateConfig { it.copy(randomBackgroundInterval = interval.name) }
    }

    suspend fun setLastRandomBackground(type: String) {
        updateConfig { it.copy(lastRandomBackground = type) }
    }

    suspend fun setEnableParallax(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(enableParallax = enabled))
    }
    
    suspend fun setCustomAccentColorArgb(color: Int?) {
        val current = loadConfig()
        saveConfig(current.copy(customAccentColorArgb = color))
    }

    /** Sets the version tracking preference for a patch source. */
    suspend fun setSourceVersionPref(sourceId: String, pref: SourceVersionPref) {
        val current = loadConfig()
        saveConfig(current.copy(sourceVersionPrefs = current.sourceVersionPrefs + (sourceId to pref)))
    }

    /** Returns per-source version preferences, migrating legacy fields on first read. */
    suspend fun getSourceVersionPrefs(): Map<String, SourceVersionPref> {
        val current = loadConfig()
        if (current.sourceVersionPrefs.isNotEmpty()) return current.sourceVersionPrefs

        val legacyTags: Map<String, String> = when {
            current.lastPatchesVersionBySource.isNotEmpty() -> current.lastPatchesVersionBySource
            current.lastPatchesVersion != null -> mapOf(DEFAULT_PATCH_SOURCE.id to current.lastPatchesVersion)
            else -> emptyMap()
        }
        if (legacyTags.isEmpty()) return emptyMap()

        val migrated = legacyTags.mapValues { [_, tag] ->
            val mode = if (tag.isDevTag()) FollowMode.FOLLOW_DEV else FollowMode.FOLLOW_STABLE
            SourceVersionPref(mode = mode)
        }
        saveConfig(current.copy(sourceVersionPrefs = migrated))
        return migrated
    }

    suspend fun migrateSourceChannelFlags() {
        val prefs = getSourceVersionPrefs()
        val config = loadConfig()
        if (config.sourceChannelFlagsSeeded) return

        val seeded = config.patchSource.map { source ->
            val wantsDev = prefs[source.id].followsPreRelease()
            if (source.usePreRelease == wantsDev) source else source.copy(usePreRelease = wantsDev)
        }
        saveConfig(config.copy(patchSource = seeded, sourceChannelFlagsSeeded = true))
        Logger.info("Seeded source pre-release flags: ${seeded.filter { it.usePreRelease }.map { it.name }}")
    }

    /** Records the update version dismissed by the user, or null to clear. */
    suspend fun setDismissedUpdateVersion(version: String?) {
        val current = loadConfig()
        saveConfig(current.copy(dismissedUpdateVersion = version))
    }

    /** Persists explicit update channel preference and clears prior dismissal. */
    suspend fun setUpdateChannelPreference(pref: UpdateChannelPreference) {
        val current = loadConfig()
        saveConfig(
            current.copy(
                updateChannelPreference = pref.name,
                userDidChooseUpdateChannel = true,
                dismissedUpdateVersion = null,
            )
        )
    }

    /** Returns active update channel preference, deriving from current build if unset. */
    suspend fun getOrInitUpdateChannelPreference(currentVersion: String): UpdateChannelPreference {
        val current = loadConfig()
        val saved = current.getUpdateChannelPreference()
        if (current.userDidChooseUpdateChannel && saved != null) {
            return saved
        }
        val derived = if (currentVersion.contains("dev")) {
            UpdateChannelPreference.DEV
        } else {
            UpdateChannelPreference.STABLE
        }
        if (saved != derived) {
            saveConfig(current.copy(updateChannelPreference = derived.name))
        }
        return derived
    }

    suspend fun setUseSimpleMode(enabled: Boolean) {
        val current = loadConfig()
        saveConfig(current.copy(useSimpleMode = enabled))
    }

    /** Returns the currently active patch source. */
    suspend fun getActivePatchSource(): PatchSource {
        (val patchSource, val activePatchSourceId) = loadConfig()
        return patchSource.find { it.id == activePatchSourceId }
            ?: DEFAULT_PATCH_SOURCE
    }

    /** Sets the active patch source by ID. */
    suspend fun setActivePatchSource(id: String) {
        val current = loadConfig()
        if (current.patchSource.any { it.id == id }) {
            saveConfig(current.copy(activePatchSourceId = id))
        }
    }

    /** Adds a new patch source to the configuration. */
    suspend fun addPatchSource(source: PatchSource, index: Int? = null) {
        val current = loadConfig()
        val list = current.patchSource.toMutableList()
        list.add((index ?: list.size).coerceIn(0, list.size), source)
        val updated = current.copy(patchSource = list)
        saveConfig(updated)
    }

    /** Updates an existing patch source. */
    suspend fun updatePatchSource(updated: PatchSource) {
        val current = loadConfig()
        val existing = current.patchSource.find { it.id == updated.id }
        if (existing == null) return

        val newSource = if (!existing.deletable) {
            existing.copy(
                usePreRelease = updated.usePreRelease
            )
        } else {
            updated
        }

        val updatedPrefs = if (existing.usePreRelease != updated.usePreRelease) {
            val newMode = if (updated.usePreRelease) FollowMode.FOLLOW_DEV else FollowMode.FOLLOW_STABLE
            current.sourceVersionPrefs + (updated.id to SourceVersionPref(mode = newMode))
        } else {
            current.sourceVersionPrefs
        }

        val updatedSources = current.patchSource.map { if (it.id == updated.id) newSource else it }
        saveConfig(current.copy(patchSource = updatedSources, sourceVersionPrefs = updatedPrefs))
    }

    /** Persists reordered patch sources if [orderedIds] matches current sources. */
    suspend fun reorderPatchSources(orderedIds: List<String>) {
        val current = loadConfig()
        val byId = current.patchSource.associateBy { it.id }
        if (orderedIds.size != current.patchSource.size || orderedIds.toSet() != byId.keys) return
        val reordered = orderedIds.map { byId.getValue(it) }
        saveConfig(current.copy(patchSource = reordered))
    }

    /** Marks multi-source introduction banner as dismissed. */
    suspend fun setMultiSourceHintDismissed() {
        val current = loadConfig()
        if (current.multiSourceHintDismissed) return
        saveConfig(current.copy(multiSourceHintDismissed = true))
    }

    /** Persists selected home apps filter tab. */
    suspend fun setHomeAppListFilter(value: String) {
        val current = loadConfig()
        if (current.homeAppListFilter == value) return
        saveConfig(current.copy(homeAppListFilter = value))
    }

    /** Persists whether the home apps catalog is grouped by patch source. */
    suspend fun setHomeGroupBySource(enabled: Boolean) {
        val current = loadConfig()
        if (current.homeGroupBySource == enabled) return
        saveConfig(current.copy(homeGroupBySource = enabled))
    }

    /** Persists the preferred patch source name for a given app package in Simple mode. */
    suspend fun setPreferredPatchSource(packageName: String, sourceName: String) {
        val current = loadConfig()
        if (current.preferredPatchSourceByPackage[packageName] == sourceName) return
        val updated = current.preferredPatchSourceByPackage + (packageName to sourceName)
        saveConfig(current.copy(preferredPatchSourceByPackage = updated))
    }

    /** Persists the batch post-patch install policy. */
    suspend fun setBatchInstallPolicy(policy: BatchInstallPolicy) {
        val current = loadConfig()
        if (current.batchInstallPolicy == policy) return
        saveConfig(current.copy(batchInstallPolicy = policy))
    }

    /** Persists or clears the pending batch queue kept for later. */
    suspend fun setSavedBatchQueue(queue: SavedBatchQueue?) {
        val current = loadConfig()
        if (current.savedBatchQueue == queue) return
        saveConfig(current.copy(savedBatchQueue = queue))
    }

    /** Toggles patch source enablement, ensuring at least one source remains active. */
    suspend fun setPatchSourceEnabled(id: String, enabled: Boolean) {
        val current = loadConfig()
        val updatedSources = current.patchSource.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        val anyEnabled = updatedSources.any { it.enabled }
        val finalSources = if (!anyEnabled) {
            updatedSources.map {
                if (it.id == DEFAULT_PATCH_SOURCE.id) it.copy(enabled = true) else it
            }
        } else {
            updatedSources
        }
        saveConfig(current.copy(patchSource = finalSources))
    }

    /** Removes a patch source by ID if deletable. */
    suspend fun removePatchSource(id: String) {
        val current = loadConfig()
        val source = current.patchSource.find { it.id == id }
        if (source == null || !source.deletable) return

        val updatedSources = current.patchSource.filter { it.id != id }
        val newActiveId = if (current.activePatchSourceId == id) {
            DEFAULT_PATCH_SOURCE.id
        } else {
            current.activePatchSourceId
        }
        saveConfig(current.copy(patchSource = updatedSources, activePatchSourceId = newActiveId))
    }
}

internal fun SourceVersionPref?.followsPreRelease(): Boolean = when (this?.mode) {
    FollowMode.FOLLOW_DEV -> true
    FollowMode.PINNED -> pinnedTag.isDevTag()
    else -> false
}
