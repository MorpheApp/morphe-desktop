/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.config

import app.morphe.engine.MorpheData
import app.morphe.engine.PatchEngine.Config.Companion.DEFAULT_KEYSTORE_ALIAS
import app.morphe.engine.PatchEngine.Config.Companion.DEFAULT_KEYSTORE_PASSWORD
import app.morphe.engine.SaveOriginalApk
import app.morphe.engine.apk.AndroidArchitectures
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.util.AndroidSdkLocator
import app.morphe.engine.util.PortablePaths
import app.morphe.patcher.apk.ApkUtils
import java.io.File
import kotlinx.serialization.Serializable

@Serializable
data class EngineConfig(
    val keystorePath: String? = null,
    val keystorePassword: String? = null,
    val keystoreAlias: String = DEFAULT_KEYSTORE_ALIAS,
    val keystoreEntryPassword: String = DEFAULT_KEYSTORE_PASSWORD,
    val defaultOutputDirectory: String? = null,
    val keepArchitectures: Set<String> = AndroidArchitectures.ALL,
    val gitHubPat: String = "",
    val gitLabPat: String = "",
    val autoStartAdb: Boolean = false,
    val autoInstallAfterPatching: Boolean = false,
    val autoRouteLinksAfterInstall: Boolean = false,
    val disableStockLinksAfterInstall: Boolean = false,
    val autoCleanupTempFiles: Boolean = true,
    val saveOriginalApks: Boolean? = null,
    val moveOriginalApks: Boolean = false,
    val developerOptions: Boolean = false,
    val excludedMppPatterns: List<String> = emptyList(),
    val lastLocalPatchDir: String? = null,
    val validateFingerprints: Boolean = false,
    val verifyWithSdk: Boolean = false,
    val customAndroidSdkPath: String? = null,
    val outputFileNamePattern: String = ApkOutputNaming.DEFAULT_PATTERN,
    val outputFolderPerApp: Boolean = true,
    val deleteApkAfterInstall: DeleteApkAfterInstall = DeleteApkAfterInstall.KEEP,
    val foreignKeyAction: ForeignKeyAction = ForeignKeyAction.ASK,
) {
    fun outputNameFormat(): ApkOutputNaming.Format = ApkOutputNaming.Format(
        pattern = outputFileNamePattern.ifBlank { ApkOutputNaming.DEFAULT_PATTERN },
        folderPerApp = outputFolderPerApp,
        architectures = keepArchitectures,
    )

    fun resolvedDefaultOutputDirectory(): File? =
        defaultOutputDirectory?.let(PortablePaths::resolve)

    fun resolvedKeystorePath(): File? =
        keystorePath?.let(PortablePaths::resolve)

    fun resolvedCustomAndroidSdkPath(): File? =
        customAndroidSdkPath?.let(PortablePaths::resolve)?.takeIf { it.isDirectory }

    fun resolvedAndroidSdkPath(): File? {
        if (!verifyWithSdk) return null
        return resolvedCustomAndroidSdkPath() ?: AndroidSdkLocator.detectSdkPath()
    }

    fun saveOriginalApkMode(saveByDefault: Boolean = true): SaveOriginalApk? = when {
        !(saveOriginalApks ?: saveByDefault) -> null
        moveOriginalApks -> SaveOriginalApk.MOVE
        else -> SaveOriginalApk.COPY
    }

    /** The keystore patched APKs get signed with: the configured one, or Morphe's default with its fixed credentials. */
    fun signingKeyStoreDetails(): ApkUtils.KeyStoreDetails = toKeyStoreDetails() ?: ApkUtils.KeyStoreDetails(
        keyStore = MorpheData.defaultKeystoreFile,
        keyStorePassword = null,
        alias = DEFAULT_KEYSTORE_ALIAS,
        password = DEFAULT_KEYSTORE_PASSWORD,
    )

    fun toKeyStoreDetails(): ApkUtils.KeyStoreDetails? {
        val ks = resolvedKeystorePath() ?: return null
        return ApkUtils.KeyStoreDetails(
            keyStore = ks,
            keyStorePassword = keystorePassword,
            alias = keystoreAlias.ifEmpty { DEFAULT_KEYSTORE_ALIAS },
            password = keystoreEntryPassword,
        )
    }
}

/** What happens to a patched APK on this computer once it's been installed on a device. */
@Serializable
enum class DeleteApkAfterInstall { KEEP, AFTER_SUCCESS, ALWAYS }

/** What to do when the device already has the app signed with a different key. */
@Serializable
enum class ForeignKeyAction { ASK, REPLACE }
