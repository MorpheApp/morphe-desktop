/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.ForeignKeyAction
import app.morphe.gui.batch.BatchInstallPolicy
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.data.model.MotionPreference
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.SourceVersionPref
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Format and version of the portable settings backup written by Morphe Desktop. */
@Serializable
data class SettingsBackup(
    val format: String,
    val version: Int,
    val exportedAt: String? = null,
    val app: AppSettingsSnapshot? = null,
    val engine: EngineSettingsSnapshot? = null,
) {
    companion object {
        const val FORMAT = "morphe-desktop-settings"
        const val VERSION = 1
    }
}

/** Portable GUI settings. Null means the file carries no value for that setting. */
@Serializable
data class AppSettingsSnapshot(
    val language: String? = null,
    val themePreference: String? = null,
    val themeStyle: String? = null,
    val backgroundType: String? = null,
    val enableParallax: Boolean? = null,
    val customAccentColorArgb: Int? = null,
    val sourceVersionPrefs: Map<String, SourceVersionPref>? = null,
    val cardFills: Map<String, MorpheFill>? = null,
    val globalCardFill: MorpheFill? = null,
    val useSharpCorners: Boolean? = null,
    val useOutlines: Boolean? = null,
    val downloadMissingAppIcons: Boolean? = null,
    val motionPreference: MotionPreference? = null,
    val notifications: NotificationPreferences? = null,
    val showMoreAppsCard: Boolean? = null,
    val homeAppSortMode: String? = null,
    val preferredPatchChannel: String? = null,
    val useSimpleMode: Boolean? = null,
    val patchSource: List<PatchSource>? = null,
    val activePatchSourceId: String? = null,
    val updateChannelPreference: String? = null,
    val userDidChooseUpdateChannel: Boolean? = null,
    val homeAppListFilter: String? = null,
    val preferredPatchSourceByPackage: Map<String, String>? = null,
    val batchInstallPolicy: BatchInstallPolicy? = null,
)

/** Portable engine settings. Paths, tokens and the signing key are handled separately where needed. */
@Serializable
data class EngineSettingsSnapshot(
    val defaultOutputDirectory: String? = null,
    val keepArchitectures: Set<String>? = null,
    val gitHubPat: String? = null,
    val gitLabPat: String? = null,
    val autoStartAdb: Boolean? = null,
    val autoInstallAfterPatching: Boolean? = null,
    val autoRouteLinksAfterInstall: Boolean? = null,
    val disableStockLinksAfterInstall: Boolean? = null,
    val autoCleanupTempFiles: Boolean? = null,
    val saveOriginalApks: Boolean? = null,
    val moveOriginalApks: Boolean? = null,
    val developerOptions: Boolean? = null,
    val excludedMppPatterns: List<String>? = null,
    val validateFingerprints: Boolean? = null,
    val verifyWithSdk: Boolean? = null,
    val customAndroidSdkPath: String? = null,
    val outputFileNamePattern: String? = null,
    val outputFolderPerApp: Boolean? = null,
    val deleteApkAfterInstall: DeleteApkAfterInstall? = null,
    val foreignKeyAction: ForeignKeyAction? = null,
)

enum class SettingsBackupProblem { NOT_A_BACKUP, NEWER_VERSION }

class SettingsBackupException(val problem: SettingsBackupProblem) : Exception(problem.name)

private val backupJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = false
}

/** Builds a backup of [app] and [engine], optionally carrying the access tokens. */
fun buildSettingsBackup(
    app: AppConfig,
    engine: EngineConfig,
    includeAccessTokens: Boolean,
): SettingsBackup = SettingsBackup(
    format = SettingsBackup.FORMAT,
    version = SettingsBackup.VERSION,
    exportedAt = DateTimeFormatter.ISO_INSTANT.format(Instant.now()),
    app = AppSettingsSnapshot(
        language = app.language,
        themePreference = app.themePreference,
        themeStyle = app.themeStyle,
        backgroundType = app.backgroundType,
        enableParallax = app.enableParallax,
        customAccentColorArgb = app.customAccentColorArgb,
        sourceVersionPrefs = app.sourceVersionPrefs,
        cardFills = app.cardFills,
        globalCardFill = app.globalCardFill,
        useSharpCorners = app.useSharpCorners,
        useOutlines = app.useOutlines,
        downloadMissingAppIcons = app.downloadMissingAppIcons,
        motionPreference = app.motionPreference,
        notifications = app.notifications,
        showMoreAppsCard = app.showMoreAppsCard,
        homeAppSortMode = app.homeAppSortMode,
        preferredPatchChannel = app.preferredPatchChannel,
        useSimpleMode = app.useSimpleMode,
        patchSource = app.patchSource,
        activePatchSourceId = app.activePatchSourceId,
        updateChannelPreference = app.updateChannelPreference,
        userDidChooseUpdateChannel = app.userDidChooseUpdateChannel,
        homeAppListFilter = app.homeAppListFilter,
        preferredPatchSourceByPackage = app.preferredPatchSourceByPackage,
        batchInstallPolicy = app.batchInstallPolicy,
    ),
    engine = EngineSettingsSnapshot(
        defaultOutputDirectory = engine.defaultOutputDirectory,
        keepArchitectures = engine.keepArchitectures,
        gitHubPat = engine.gitHubPat.takeIf { includeAccessTokens && it.isNotBlank() },
        gitLabPat = engine.gitLabPat.takeIf { includeAccessTokens && it.isNotBlank() },
        autoStartAdb = engine.autoStartAdb,
        autoInstallAfterPatching = engine.autoInstallAfterPatching,
        autoRouteLinksAfterInstall = engine.autoRouteLinksAfterInstall,
        disableStockLinksAfterInstall = engine.disableStockLinksAfterInstall,
        autoCleanupTempFiles = engine.autoCleanupTempFiles,
        saveOriginalApks = engine.saveOriginalApks,
        moveOriginalApks = engine.moveOriginalApks,
        developerOptions = engine.developerOptions,
        excludedMppPatterns = engine.excludedMppPatterns,
        validateFingerprints = engine.validateFingerprints,
        verifyWithSdk = engine.verifyWithSdk,
        customAndroidSdkPath = engine.customAndroidSdkPath,
        outputFileNamePattern = engine.outputFileNamePattern,
        outputFolderPerApp = engine.outputFolderPerApp,
        deleteApkAfterInstall = engine.deleteApkAfterInstall,
        foreignKeyAction = engine.foreignKeyAction,
    ),
)

/** Applies only the settings carried by [snapshot] on top of [current]. */
fun mergeSettingsBackup(current: AppConfig, snapshot: AppSettingsSnapshot?): AppConfig {
    if (snapshot == null) return current

    val sources = snapshot.patchSource
        ?.takeIf { it.isNotEmpty() }
        ?.distinctBy { it.id }
        ?.let { imported ->
            if (imported.any { it.id == DEFAULT_PATCH_SOURCE.id }) imported
            else listOf(DEFAULT_PATCH_SOURCE) + imported
        }
        ?: current.patchSource.takeIf { it.isNotEmpty() }
        ?: listOf(DEFAULT_PATCH_SOURCE)
    val requestedActiveId = snapshot.activePatchSourceId ?: current.activePatchSourceId
    val activeSourceId = requestedActiveId
        .takeIf { id -> sources.any { it.id == id } }
        ?: sources.firstOrNull { it.id == DEFAULT_PATCH_SOURCE.id }?.id
        ?: sources.first().id

    return current.copy(
        language = snapshot.language ?: current.language,
        themePreference = snapshot.themePreference ?: current.themePreference,
        themeStyle = snapshot.themeStyle ?: current.themeStyle,
        backgroundType = snapshot.backgroundType ?: current.backgroundType,
        enableParallax = snapshot.enableParallax ?: current.enableParallax,
        customAccentColorArgb = snapshot.customAccentColorArgb ?: current.customAccentColorArgb,
        sourceVersionPrefs = snapshot.sourceVersionPrefs ?: current.sourceVersionPrefs,
        sourceChannelFlagsSeeded = if (snapshot.patchSource != null) true else current.sourceChannelFlagsSeeded,
        cardFills = snapshot.cardFills ?: current.cardFills,
        globalCardFill = snapshot.globalCardFill ?: current.globalCardFill,
        useSharpCorners = snapshot.useSharpCorners ?: current.useSharpCorners,
        useOutlines = snapshot.useOutlines ?: current.useOutlines,
        downloadMissingAppIcons = snapshot.downloadMissingAppIcons ?: current.downloadMissingAppIcons,
        motionPreference = snapshot.motionPreference ?: current.motionPreference,
        notifications = snapshot.notifications ?: current.notifications,
        showMoreAppsCard = snapshot.showMoreAppsCard ?: current.showMoreAppsCard,
        homeAppSortMode = snapshot.homeAppSortMode ?: current.homeAppSortMode,
        preferredPatchChannel = snapshot.preferredPatchChannel ?: current.preferredPatchChannel,
        useSimpleMode = snapshot.useSimpleMode ?: current.useSimpleMode,
        patchSource = sources,
        activePatchSourceId = activeSourceId,
        updateChannelPreference = snapshot.updateChannelPreference ?: current.updateChannelPreference,
        userDidChooseUpdateChannel = snapshot.userDidChooseUpdateChannel ?: current.userDidChooseUpdateChannel,
        homeAppListFilter = snapshot.homeAppListFilter ?: current.homeAppListFilter,
        preferredPatchSourceByPackage = snapshot.preferredPatchSourceByPackage ?: current.preferredPatchSourceByPackage,
        batchInstallPolicy = snapshot.batchInstallPolicy ?: current.batchInstallPolicy,
    )
}

/** Applies only the engine settings carried by [snapshot] on top of [current]. */
fun mergeEngineSettings(current: EngineConfig, snapshot: EngineSettingsSnapshot?): EngineConfig {
    if (snapshot == null) return current
    return current.copy(
        defaultOutputDirectory = snapshot.defaultOutputDirectory ?: current.defaultOutputDirectory,
        keepArchitectures = snapshot.keepArchitectures ?: current.keepArchitectures,
        gitHubPat = snapshot.gitHubPat ?: current.gitHubPat,
        gitLabPat = snapshot.gitLabPat ?: current.gitLabPat,
        autoStartAdb = snapshot.autoStartAdb ?: current.autoStartAdb,
        autoInstallAfterPatching = snapshot.autoInstallAfterPatching ?: current.autoInstallAfterPatching,
        autoRouteLinksAfterInstall = snapshot.autoRouteLinksAfterInstall ?: current.autoRouteLinksAfterInstall,
        disableStockLinksAfterInstall = snapshot.disableStockLinksAfterInstall ?: current.disableStockLinksAfterInstall,
        autoCleanupTempFiles = snapshot.autoCleanupTempFiles ?: current.autoCleanupTempFiles,
        saveOriginalApks = snapshot.saveOriginalApks ?: current.saveOriginalApks,
        moveOriginalApks = snapshot.moveOriginalApks ?: current.moveOriginalApks,
        developerOptions = snapshot.developerOptions ?: current.developerOptions,
        excludedMppPatterns = snapshot.excludedMppPatterns ?: current.excludedMppPatterns,
        validateFingerprints = snapshot.validateFingerprints ?: current.validateFingerprints,
        verifyWithSdk = snapshot.verifyWithSdk ?: current.verifyWithSdk,
        customAndroidSdkPath = snapshot.customAndroidSdkPath ?: current.customAndroidSdkPath,
        outputFileNamePattern = snapshot.outputFileNamePattern ?: current.outputFileNamePattern,
        outputFolderPerApp = snapshot.outputFolderPerApp ?: current.outputFolderPerApp,
        deleteApkAfterInstall = snapshot.deleteApkAfterInstall ?: current.deleteApkAfterInstall,
        foreignKeyAction = snapshot.foreignKeyAction ?: current.foreignKeyAction,
    )
}

suspend fun writeSettingsBackup(file: File, backup: SettingsBackup) = withContext(Dispatchers.IO) {
    file.parentFile?.mkdirs()
    file.writeText(backupJson.encodeToString(SettingsBackup.serializer(), backup))
}

suspend fun readSettingsBackupFile(file: File): Result<SettingsBackup> = runCatching {
    withContext(Dispatchers.IO) {
        val content = file.readText()
        val backup = try {
            backupJson.decodeFromString(SettingsBackup.serializer(), content)
        } catch (e: Exception) {
            throw SettingsBackupException(SettingsBackupProblem.NOT_A_BACKUP)
        }
        if (backup.format != SettingsBackup.FORMAT || backup.version < 1) {
            throw SettingsBackupException(SettingsBackupProblem.NOT_A_BACKUP)
        }
        if (backup.version > SettingsBackup.VERSION) {
            throw SettingsBackupException(SettingsBackupProblem.NEWER_VERSION)
        }
        backup
    }
}
