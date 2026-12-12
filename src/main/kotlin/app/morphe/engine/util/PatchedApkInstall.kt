/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import app.morphe.engine.apk.ApkInspector
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.ForeignKeyAction
import app.morphe.engine.model.PatchedAppRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** True when the install failed because the device has the app signed with a different key. */
val Throwable.isForeignKeyConflict: Boolean
    get() = (this as? AdbException)?.errorCode in setOf(
        AdbErrorCode.INSTALL_UPDATE_INCOMPATIBLE,
        AdbErrorCode.INSTALL_ALREADY_EXISTS,
    )

/** One part of putting a patched app on a device, in the order they run. */
enum class PatchedInstallStep { REPLACE_OLD, INSTALL, ROUTE_LINKS, DELETE_APK }

enum class PatchedInstallStepState { RUNNING, DONE, FAILED, SKIPPED }

/** The packages that get, and give up, the app's web links once the patched app is installed. */
data class LinkTargets(val patchedPackage: String, val stockPackage: String)

val PatchedAppRecord.linkTargets: LinkTargets
    get() = LinkTargets(patchedPackage = installedPackageName, stockPackage = packageName)

/** The steps [installPatchedApk] runs with these arguments, so callers can show them before it starts. */
fun plannedInstallSteps(
    config: EngineConfig,
    replaceFirst: Boolean = false,
    links: LinkTargets? = null,
    deleteApk: Boolean = true,
): List<PatchedInstallStep> = buildList {
    if (replaceFirst) add(PatchedInstallStep.REPLACE_OLD)
    add(PatchedInstallStep.INSTALL)
    if (links != null && config.autoRouteLinksAfterInstall) add(PatchedInstallStep.ROUTE_LINKS)
    if (deleteApk && config.deleteApkAfterInstall != DeleteApkAfterInstall.KEEP) add(PatchedInstallStep.DELETE_APK)
}

/**
 * Installs a patched APK the way the settings ask, reporting each step through [onStep].
 *
 * When the device has the app signed with another key, [replaceForeignKey] decides whether it's
 * uninstalled (wiping its data) and the install retried; [replaceFirst] uninstalls it up front when
 * that's already known. With [links], the app's web links are routed to it afterwards if the
 * settings say so. With [deleteApk], [EngineConfig.deleteApkAfterInstall] then decides whether the
 * APK stays on this computer; callers installing to several devices pass false and call
 * [deletePatchedApk] once they're all done.
 */
suspend fun AdbManager.installPatchedApk(
    apkPath: String,
    deviceId: String,
    config: EngineConfig,
    replaceForeignKey: Boolean = config.foreignKeyAction == ForeignKeyAction.REPLACE,
    replaceFirst: Boolean = false,
    links: LinkTargets? = null,
    deleteApk: Boolean = true,
    onStep: (PatchedInstallStep, PatchedInstallStepState) -> Unit = { _, _ -> },
    onProgress: (String) -> Unit = {},
): Result<Unit> {
    suspend fun replaceOld(): Result<Unit> {
        onStep(PatchedInstallStep.REPLACE_OLD, PatchedInstallStepState.RUNNING)
        val packageName = links?.patchedPackage
            ?: withContext(Dispatchers.IO) { ApkInspector.inspect(File(apkPath))?.packageName }
        val result = if (packageName == null) {
            Result.failure(AdbException("Could not read the package name of $apkPath", AdbErrorCode.INSTALL_GENERIC))
        } else {
            Logger.info("Replacing $packageName on $deviceId, it was signed with a different key")
            uninstallApk(packageName, deviceId)
        }
        onStep(PatchedInstallStep.REPLACE_OLD, result.stepState)
        return result
    }

    var result = if (replaceFirst) replaceOld() else Result.success(Unit)
    if (result.isSuccess) {
        onStep(PatchedInstallStep.INSTALL, PatchedInstallStepState.RUNNING)
        result = installApk(apkPath = apkPath, deviceId = deviceId, onProgress = onProgress)
        val failure = result.exceptionOrNull()
        if (failure != null && failure.isForeignKeyConflict && replaceForeignKey && !replaceFirst) {
            result = replaceOld().fold(
                onSuccess = { installApk(apkPath = apkPath, deviceId = deviceId, onProgress = onProgress) },
                onFailure = { Result.failure(it) },
            )
        }
        onStep(PatchedInstallStep.INSTALL, result.stepState)
    }

    if (result.isSuccess && links != null && config.autoRouteLinksAfterInstall) {
        onStep(PatchedInstallStep.ROUTE_LINKS, PatchedInstallStepState.RUNNING)
        val routed = setLinkHandling(
            deviceId = deviceId,
            patchedPackage = links.patchedPackage,
            stockPackage = if (config.disableStockLinksAfterInstall) links.stockPackage else null,
            enable = true,
        )
        onStep(PatchedInstallStep.ROUTE_LINKS, routed.map { }.stepState)
    }

    if (deleteApk && config.deleteApkAfterInstall != DeleteApkAfterInstall.KEEP) {
        onStep(PatchedInstallStep.DELETE_APK, PatchedInstallStepState.RUNNING)
        val deleted = deletePatchedApk(apkPath, config.deleteApkAfterInstall, installed = result.isSuccess)
        onStep(PatchedInstallStep.DELETE_APK, if (deleted) PatchedInstallStepState.DONE else PatchedInstallStepState.SKIPPED)
    }
    return result
}

/** Deletes the patched APK at [apkPath] if [policy] asks for it after an install that [installed] or not. True if deleted. */
suspend fun deletePatchedApk(apkPath: String, policy: DeleteApkAfterInstall, installed: Boolean): Boolean {
    val delete = when (policy) {
        DeleteApkAfterInstall.KEEP -> false
        DeleteApkAfterInstall.AFTER_SUCCESS -> installed
        DeleteApkAfterInstall.ALWAYS -> true
    }
    if (!delete) return false
    return withContext(Dispatchers.IO) {
        val file = File(apkPath)
        (file.isFile && file.delete()).also { if (it) Logger.info("Deleted ${file.name} after installing") }
    }
}

private val Result<Unit>.stepState: PatchedInstallStepState
    get() = if (isSuccess) PatchedInstallStepState.DONE else PatchedInstallStepState.FAILED
