/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import app.morphe.engine.apk.AndroidArchitectures
import app.morphe.engine.apk.ApkInspector
import app.morphe.patcher.profile.DexMetadata
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Manages Android Debug Bridge (ADB) operations. */
class AdbManager {

    private var adbPath: String? = null

    companion object {
        const val AUTO_SPOOF = "__AUTO_SPOOF__"

        // Candidate store packages to spoof installer attribution when blocking Play Store updates.
        internal val SPOOF_STORE_CANDIDATES = listOf(
            "com.amazon.venezia", // Amazon Appstore
            "com.sec.android.app.samsungapps", // Samsung Galaxy Store
            "com.huawei.appmarket", // Huawei AppGallery
            "com.apkpure.aegon", // APKPure
            "com.aurora.store", // Aurora Store
            "org.fdroid.fdroid", // F-Droid
        )

        internal fun selectSpoofInstaller(installedPackages: Set<String>): String =
            SPOOF_STORE_CANDIDATES.firstOrNull { it !in installedPackages } ?: SPOOF_STORE_CANDIDATES.first()
    }

    private inline fun <T> withTrackedProcess(
        process: Process,
        label: String,
        deviceLabel: String?,
        command: String,
        block: (id: Long) -> T,
    ): T {
        val id = AdbProcessTracker.register(
            label = label,
            deviceLabel = deviceLabel,
            command = command,
            process = process,
        )
        return try {
            block(id)
        } finally {
            AdbProcessTracker.unregister(id)
        }
    }

    /** True if Morphe spawned the active ADB daemon rather than attaching to an existing one. */
    @Volatile
    var weStartedDaemon: Boolean = false
        private set

    // Deduplicates daemon attachment log messages across polling intervals.
    @Volatile
    private var loggedAttachOnce: Boolean = false

    /** Checks if the ADB daemon is listening on port 5037. */
    private fun isDaemonAlive(): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", 5037), 250)
        }
        true
    } catch (_: Exception) {
        false
    }

    /** Finds the ADB binary in common platform directories or PATH. */
    suspend fun findAdb(): String? = withContext(Dispatchers.IO) {
        // Return cached path if already found
        adbPath?.let {
            if (File(it).exists()) return@withContext it
        }

        val os = System.getProperty("os.name").lowercase()
        val isWindows = os.contains("windows")
        val isMac = os.contains("mac")
        val adbName = if (isWindows) "adb.exe" else "adb"

        val searchPaths = mutableListOf<String>()

        if (isMac) {
            val home = System.getProperty("user.home")
            searchPaths.addAll(listOf(
                "$home/Library/Android/sdk/platform-tools/$adbName",
                "/opt/homebrew/bin/$adbName",
                "/usr/local/bin/$adbName",
                "/Applications/Android Studio.app/Contents/platform-tools/$adbName"
            ))
        } else if (isWindows) {
            val localAppData = System.getenv("LOCALAPPDATA") ?: ""
            val userProfile = System.getenv("USERPROFILE") ?: ""
            searchPaths.addAll(listOf(
                "$localAppData\\Android\\Sdk\\platform-tools\\$adbName",
                "$userProfile\\AppData\\Local\\Android\\Sdk\\platform-tools\\$adbName",
                "C:\\Android\\sdk\\platform-tools\\$adbName",
                "C:\\Program Files\\Android\\platform-tools\\$adbName"
            ))
        } else {
            val home = System.getProperty("user.home")
            searchPaths.addAll(listOf(
                "$home/Android/Sdk/platform-tools/$adbName",
                "$home/android-sdk/platform-tools/$adbName",
                "/opt/android-sdk/platform-tools/$adbName",
                "/usr/bin/$adbName",
                "/usr/local/bin/$adbName"
            ))
        }

        for (path in searchPaths) {
            val file = File(path)
            if (file.exists() && file.canExecute()) {
                Logger.info("Found ADB at: $path")
                adbPath = path
                return@withContext path
            }
        }

        // Try to find in PATH
        try {
            val process = ProcessBuilder(if (isWindows) listOf("where", adbName) else listOf("which", adbName))
                .redirectErrorStream(true)
                .start()

            val result = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()

            if (process.exitValue() == 0 && result.isNotEmpty()) {
                val path = result.lines().first()
                if (File(path).exists()) {
                    Logger.info("Found ADB in PATH: $path")
                    adbPath = path
                    return@withContext path
                }
            }
        } catch (e: Exception) {
            Logger.debug("Could not find ADB in PATH: ${e.message}")
        }

        Logger.warn("ADB not found")
        null
    }

    /** Checks if ADB is available. */
    suspend fun isAdbAvailable(): Boolean = findAdb() != null

    /** Ensures the ADB daemon is running and tracks whether Morphe spawned it. */
    suspend fun startServer(): Result<Unit> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        try {
            if (isDaemonAlive()) {
                // Daemon already running; preserve existing ownership flag.
                if (!weStartedDaemon && !loggedAttachOnce) {
                    Logger.info("ADB daemon was already running, leaving it alone on shutdown")
                    loggedAttachOnce = true
                }
                return@withContext Result.success(Unit)
            }

            // Daemon is down. Spawn it.
            val process = ProcessBuilder(adb, "start-server")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                return@withContext Result.failure(
                    AdbException(
                        "Failed to start ADB server (exit code $exitCode)",
                        AdbErrorCode.START_SERVER_FAILED,
                        listOf("exit code $exitCode"),
                    )
                )
            }

            if (isDaemonAlive()) {
                if (!weStartedDaemon) {
                    Logger.info("ADB daemon spawned by Morphe, will kill on shutdown")
                }
                weStartedDaemon = true
                loggedAttachOnce = false
            } else {
                Logger.warn("adb start-server returned success but port 5037 is still closed")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Logger.error("Failed to start ADB server", e)
            Result.failure(
                AdbException(
                    "Failed to start ADB server: ${e.message ?: ""}",
                    AdbErrorCode.START_SERVER_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Kills the ADB server if it was spawned by Morphe. */
    suspend fun killServerIfOwned(): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!weStartedDaemon) {
            Logger.debug("Skipping adb kill-server, daemon wasn't started by Morphe")
            return@withContext Result.success(false)
        }
        val adb = findAdb() ?: return@withContext Result.success(false)

        try {
            val process = ProcessBuilder(adb, "kill-server")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                Logger.warn("adb kill-server exited with code $exitCode: $output")
                return@withContext Result.failure(
                    AdbException(
                        "Failed to kill ADB server (exit code $exitCode)",
                        AdbErrorCode.KILL_SERVER_FAILED,
                        listOf("exit code $exitCode"),
                    )
                )
            }
            weStartedDaemon = false
            loggedAttachOnce = false // next attach (if any) re-logs once
            Logger.info("ADB daemon killed by Morphe")
            Result.success(true)
        } catch (e: Exception) {
            Logger.error("Failed to kill ADB server", e)
            Result.failure(
                AdbException(
                    "Failed to kill ADB server: ${e.message ?: ""}",
                    AdbErrorCode.KILL_SERVER_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Returns all connected ADB devices and their current status. */
    suspend fun getConnectedDevices(): Result<List<AdbDevice>> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        try {
            val process = ProcessBuilder(adb, "devices", "-l")
                .redirectErrorStream(true)
                .start()

            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()

            if (exitCode != 0) {
                return@withContext Result.failure(
                    AdbException(
                        "Failed to get connected devices: $output",
                        AdbErrorCode.GET_DEVICES_FAILED,
                        listOf(output),
                    )
                )
            }

            val devices = parseDeviceList(output, adb)
            // No per-call log here: this runs on every 5s device poll, and the log file
            // has no level filtering (debug writes too), so any line here floods it.
            // Connect / disconnect / status transitions are logged once each by
            // DeviceMonitor.refreshDevices instead.
            Result.success(devices)
        } catch (e: Exception) {
            Logger.error("Error getting devices", e)
            Result.failure(
                AdbException(
                    "Error getting devices: ${e.message ?: ""}",
                    AdbErrorCode.GET_DEVICES_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /**
     * Resolve a target ready [AdbDevice] by [deviceId] (or the sole connected
     * ready device when [deviceId] is null or blank).
     */
    suspend fun resolveTargetDevice(deviceId: String? = null): Result<AdbDevice> = withContext(Dispatchers.IO) {
        val devicesResult = getConnectedDevices()
        if (devicesResult.isFailure) {
            return@withContext Result.failure(devicesResult.exceptionOrNull()!!)
        }

        val devices = devicesResult.getOrThrow()
        val authorizedDevices = devices.filter { it.status == DeviceStatus.DEVICE }

        if (authorizedDevices.isEmpty()) {
            val unauthorized = devices.filter { it.status == DeviceStatus.UNAUTHORIZED }
            return@withContext Result.failure(
                if (unauthorized.isNotEmpty()) {
                    AdbException("Device is unauthorized", AdbErrorCode.UNAUTHORIZED_DEVICE)
                } else {
                    AdbException("No connected devices found", AdbErrorCode.NO_DEVICES)
                }
            )
        }

        val normalizedId = deviceId?.takeIf { it.isNotBlank() }
        val targetDevice = if (normalizedId != null) {
            authorizedDevices.find { it.id == normalizedId }
                ?: return@withContext Result.failure(
                    AdbException(
                        "Device not found: $normalizedId",
                        AdbErrorCode.DEVICE_NOT_FOUND,
                        listOf(normalizedId),
                    )
                )
        } else if (authorizedDevices.size == 1) {
            authorizedDevices.first()
        } else {
            return@withContext Result.failure(
                AdbMultipleDevicesException(
                    "Multiple devices connected: ${authorizedDevices.size} devices found",
                )
            )
        }

        Result.success(targetDevice)
    }

    /**
     * Pick an installer-source package to spoof for [deviceId]: the most-popular
     * store NOT installed on the device, so nothing real tries to manage the app
     * (and the Play Store won't auto-update it). Falls back to Amazon if all present.
     */
    suspend fun resolveSpoofInstaller(deviceId: String): String {
        val installed = listInstalledPackages(deviceId).getOrNull() ?: emptySet()
        return selectSpoofInstaller(installed)
    }

    /** Installs an APK on [deviceId], optionally spoofing the installer package to block Play updates. */
    suspend fun installApk(
        apkPath: String,
        deviceId: String? = null,
        allowDowngrade: Boolean = true,
        installerPackage: String? = AUTO_SPOOF,
        onProgress: (String) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            val msg = "APK file not found: $apkPath"
            Logger.error(msg)
            return@withContext Result.failure(
                AdbException(msg, AdbErrorCode.APK_NOT_FOUND, listOf(apkPath))
            )
        }

        val targetDevice = resolveTargetDevice(deviceId).getOrElse {
            return@withContext Result.failure(it)
        }

        val effectiveInstaller = if (installerPackage == AUTO_SPOOF) {
            resolveSpoofInstaller(targetDevice.id)
        } else {
            installerPackage
        }

        val dexMetadata = dexMetadataFile(adb, targetDevice.id, apkFile)

        // Retries install without '-i' if the device rejects unknown installer packages.
        fun runInstall(withInstaller: Boolean, metadata: File?): Result<Unit> {
            // A session pairs the dex metadata with the APK of the same name, which plain install cannot send
            val command = if (metadata != null) {
                mutableListOf(adb, "-s", targetDevice.id, "install-multiple", "--no-incremental", "-r")
            } else {
                mutableListOf(adb, "-s", targetDevice.id, "install", "-r")
            }
            if (allowDowngrade) command.add("-d") // Allow downgrade
            command.add("--user") // Primary user only; without it the app also lands in every other user and profile
            command.add("0")
            if (withInstaller && !effectiveInstaller.isNullOrBlank()) {
                command.add("-i") // Record installer source (blocks Play auto-update)
                command.add(effectiveInstaller)
            }
            command.add(apkPath)
            metadata?.let { command.add(it.absolutePath) }

            Logger.info("Running: ${command.joinToString(" ")}")

            return try {
                val process = ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start()

                val output = StringBuilder()
                val (exitCode, stoppedByUser) = withTrackedProcess(
                    process = process,
                    label = "Installing ${apkFile.name}",
                    deviceLabel = targetDevice.displayName,
                    command = command.joinToString(" "),
                ) { trackedId ->
                    // Read output in real-time
                    process.inputStream.bufferedReader().forEachLine { line ->
                        output.appendLine(line)
                        onProgress(line)
                        Logger.debug("ADB: $line")
                    }
                    process.waitFor() to AdbProcessTracker.wasStoppedByUser(trackedId)
                }
                val outputStr = output.toString()

                if (stoppedByUser) {
                    val detail = "APK install cancelled by user"
                    Logger.info(detail)
                    Result.failure(AdbException(detail, AdbErrorCode.INSTALL_CANCELLED, listOf(detail)))
                } else if (exitCode == 0 && outputStr.contains("Success")) {
                    Logger.info("APK installed successfully")
                    Result.success(Unit)
                } else {
                    (val technicalMessage, val errorCode, val formatArgs) = parseInstallError(outputStr)
                    Result.failure(AdbException(technicalMessage, errorCode, formatArgs))
                }
            } catch (e: Exception) {
                Logger.error("Error installing APK", e)
                Result.failure(
                    AdbException(
                        "Error installing APK: ${e.message ?: ""}",
                        AdbErrorCode.INSTALL_GENERIC,
                        listOf(e.message ?: ""),
                        cause = e,
                    )
                )
            }
        }

        // The dex metadata only spares the app running uncompiled, so an install that fails with it, as on a
        // system that requires fs-verity on it or with an adb too old for its options, goes on without it
        var sendDexMetadata = dexMetadata != null
        fun attemptInstall(withInstaller: Boolean): Result<Unit> {
            if (sendDexMetadata) {
                val result = runInstall(withInstaller, dexMetadata)
                if ((result.exceptionOrNull() as? AdbException)?.errorCode != AdbErrorCode.INSTALL_GENERIC) return result
                Logger.info("Install with dex metadata failed; retrying without it")
                sendDexMetadata = false
            }
            return runInstall(withInstaller, metadata = null)
        }

        val withInstaller = !effectiveInstaller.isNullOrBlank()
        val finalResult = try {
            val first = attemptInstall(withInstaller = withInstaller)
            if (
                first.isFailure &&
                withInstaller &&
                (first.exceptionOrNull() as? AdbException)?.errorCode == AdbErrorCode.INSTALL_GENERIC
            ) {
                Logger.info("Install with '-i $effectiveInstaller' failed; retrying without installer attribution")
                attemptInstall(withInstaller = false)
            } else {
                first
            }
        } finally {
            dexMetadata?.parentFile?.deleteRecursively()
        }
        finalResult.onFailure { e ->
            if (e is AdbException && e.cause == null) {
                Logger.error("Installation failed: ${e.message}")
            }
        }
        finalResult
    }

    /** Verifies that the target device is connected and ready for installation. */
    suspend fun verifyTargetDevice(
        deviceId: String? = null,
        mount: Boolean = false,
    ): Result<AdbDevice> = withContext(Dispatchers.IO) {
        val targetDevice = resolveTargetDevice(deviceId).getOrElse {
            return@withContext Result.failure(it)
        }
        if (mount) {
            val adb = findAdb() ?: return@withContext Result.failure(
                AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
            )
            if (!checkRootAccess(adb, targetDevice.id)) {
                return@withContext Result.failure(
                    AdbException(
                        "Root access not detected on ${targetDevice.id}",
                        AdbErrorCode.NO_ROOT_PERMISSION,
                        listOf(targetDevice.displayName),
                    )
                )
            }
        }
        Result.success(targetDevice)
    }

    /** Mounts [apkFile] over [packageName] on a rooted device. */
    suspend fun mountApk(
        apkFile: File,
        packageName: String,
        deviceId: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!apkFile.exists()) {
            val msg = "APK file not found: ${apkFile.path}"
            Logger.error(msg)
            return@withContext Result.failure(
                AdbException(msg, AdbErrorCode.APK_NOT_FOUND, listOf(apkFile.path))
            )
        }
        val targetDevice = resolveTargetDevice(deviceId).getOrElse {
            return@withContext Result.failure(it)
        }
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        if (!checkRootAccess(adb, targetDevice.id)) {
            Logger.error("Root access not detected on ${targetDevice.id}")
            return@withContext Result.failure(
                AdbException(
                    "Root access not detected",
                    AdbErrorCode.NO_ROOT_PERMISSION,
                    listOf(targetDevice.displayName),
                )
            )
        }

        val stockPath = resolveStockApkPath(adb, targetDevice.id, packageName).getOrElse {
            Logger.error("Stock app $packageName not installed on ${targetDevice.id}")
            return@withContext Result.failure(
                AdbException(
                    "Stock app $packageName is not installed on ${targetDevice.displayName}",
                    AdbErrorCode.STOCK_APP_NOT_INSTALLED,
                    listOf(packageName, targetDevice.displayName),
                )
            )
        }
        Logger.info("Resolved stock APK path for $packageName on ${targetDevice.id}: $stockPath")

        val installedInfo = getInstalledPackageInfo(targetDevice.id, packageName)
        val stockVersion = installedInfo?.first
        val patchedVersion = ApkInspector.inspect(apkFile)?.versionName

        if (!stockVersion.isNullOrBlank() && !patchedVersion.isNullOrBlank() && stockVersion != patchedVersion) {
            val errMsg = "Installed stock app is v$stockVersion, but patched APK is v$patchedVersion. Root mount requires matching versions."
            Logger.error(errMsg)
            return@withContext Result.failure(
                AdbException(
                    errMsg,
                    AdbErrorCode.ROOT_MOUNT_VERSION_MISMATCH,
                    listOf(stockVersion, patchedVersion, targetDevice.displayName),
                )
            )
        }

        val deviceArch = getDeviceArchitecture(adb, targetDevice.id)
        val apkArchs = ApkInspector.inspect(apkFile)?.architectures ?: emptySet()
        if (deviceArch != null && apkArchs.isNotEmpty() && !apkArchs.contains(AndroidArchitectures.UNIVERSAL)) {
            val isCompatible = when (deviceArch) {
                "x86_64" -> "x86_64" in apkArchs || "x86" in apkArchs
                "x86" -> "x86" in apkArchs
                "arm64-v8a" -> "arm64-v8a" in apkArchs || "armeabi-v7a" in apkArchs
                "armeabi-v7a" -> "armeabi-v7a" in apkArchs
                else -> true
            }
            if (!isCompatible) {
                val archList = apkArchs.joinToString(", ")
                val errMsg = "$packageName on ${targetDevice.displayName} runs as $deviceArch, but patched APK only contains [$archList]. Native libraries will fail to load."
                Logger.error(errMsg)
                return@withContext Result.failure(
                    AdbException(
                        errMsg,
                        AdbErrorCode.ROOT_MOUNT_ABI_MISMATCH,
                        listOf(deviceArch, archList, targetDevice.displayName),
                    )
                )
            }
        }

        try {
            val remoteTmp = "/data/local/tmp/morphe_$packageName.tmp"
            val pushProcess = ProcessBuilder(adb, "-s", targetDevice.id, "push", apkFile.absolutePath, remoteTmp)
                .redirectErrorStream(true)
                .start()
            val (pushOutput, pushExit, pushStopped) = withTrackedProcess(
                process = pushProcess,
                label = "Pushing ${apkFile.name}",
                deviceLabel = targetDevice.displayName,
                command = "adb -s ${targetDevice.id} push ${apkFile.name} $remoteTmp",
            ) { trackedId ->
                val text = pushProcess.inputStream.bufferedReader().readText().trim()
                val exit = pushProcess.waitFor()
                Triple(text, exit, AdbProcessTracker.wasStoppedByUser(trackedId))
            }
            if (pushStopped || pushExit != 0) {
                val detail = if (pushStopped) "cancelled by user" else pushOutput
                Logger.error("Failed to push APK to device: $detail")
                return@withContext Result.failure(
                    AdbException(
                        "Failed to push APK to device: $detail",
                        AdbErrorCode.ROOT_MOUNT_FAILED,
                        listOf(detail),
                    )
                )
            }

            val basePath = "/data/adb/morphe/$packageName.apk"
            val bootScript = "/data/adb/service.d/mount_morphe_$packageName.sh"
            val mountScriptContent = buildMountScript(packageName, basePath, stockPath)

            // The app is compiled again before it starts, see recompileShell
            val installCommands = $$"""
                stock="$$stockPath"; base="$$basePath";
                mkdir -p /data/adb/morphe &&
                mkdir -p /data/adb/service.d &&
                mv "$$remoteTmp" "$base" &&
                chmod 644 "$base" &&
                chown system:system "$base" &&
                chcon u:object_r:apk_data_file:s0 "$base" ||
                { rm -f "$$remoteTmp"; echo "Could not move the patched APK into place"; exit 1; };
                $$unmountAllLayersShell
                $$bindMountShell
                $${recompileShell(packageName)}
                am force-stop "$$packageName" &&
                am start -S "$$packageName"
            """.trimIndent().replace("\n", " ")

            val installResult = executeSuCommand(
                adb,
                targetDevice.id,
                installCommands,
                trackLabel = "Mounting $packageName",
                trackDeviceLabel = targetDevice.displayName,
            )
            if (installResult.isFailure) {
                val err = installResult.exceptionOrNull()?.message ?: "Mount execution failed"
                Logger.error("Root mount failed on ${targetDevice.id}: $err")
                return@withContext Result.failure(
                    AdbException(
                        "Root mount failed: $err",
                        AdbErrorCode.ROOT_MOUNT_FAILED,
                        listOf(err),
                    )
                )
            }

            deployBootScript(adb, targetDevice.id, bootScript, mountScriptContent)

            Logger.info("Mounted $packageName on ${targetDevice.id}")
            Result.success(Unit)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            Logger.error("Error mounting APK: ${e.message ?: e}", e)
            Result.failure(
                AdbException(
                    "Error mounting APK: ${e.message ?: e}",
                    AdbErrorCode.ROOT_MOUNT_FAILED,
                    listOf(targetDevice.displayName),
                    cause = e,
                )
            )
        }
    }

    /** Unmounts a root-mounted patched APK for [packageName]. */
    suspend fun unmountApk(
        packageName: String,
        deviceId: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val targetDevice = resolveTargetDevice(deviceId).getOrElse {
            return@withContext Result.failure(it)
        }
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )
        if (!checkRootAccess(adb, targetDevice.id)) {
            return@withContext Result.failure(
                AdbException(
                    "Root access not detected",
                    AdbErrorCode.NO_ROOT_PERMISSION,
                    listOf(targetDevice.displayName),
                )
            )
        }

        try {
            val stockPath = resolveStockApkPath(adb, targetDevice.id, packageName).getOrNull()
            val basePath = "/data/adb/morphe/$packageName.apk"
            val bootScript = "/data/adb/service.d/mount_morphe_$packageName.sh"

            val unmountStock = if (!stockPath.isNullOrBlank()) {
                "stock=\"$stockPath\"; $unmountAllLayersShell"
            } else {
                ""
            }

            val unmountCmds = $$"""
                $$unmountStock
                grep -F "$$packageName" /proc/mounts 2>/dev/null | cut -d " " -f 2 | while read -r m; do
                    [ -n "$m" ] && umount -l "$m" 2>/dev/null;
                    for pid in $(pidof zygote zygote64 2>/dev/null); do [ -n "$m" ] && nsenter -t $pid -m -- umount -l "$m" 2>/dev/null; done;
                done;
                rm -f "$$basePath" "$$bootScript" &&
                am force-stop "$$packageName";
                $${recompileShell(packageName)}
            """.trimIndent().replace("\n", " ")

            val result = executeSuCommand(
                adb,
                targetDevice.id,
                unmountCmds,
                trackLabel = "Unmounting $packageName",
                trackDeviceLabel = targetDevice.displayName,
            )
            if (result.isFailure) {
                val err = result.exceptionOrNull()?.message ?: "Unmount failed"
                Logger.error("Failed to unmount $packageName: $err")
                return@withContext Result.failure(
                    AdbException(
                        "Failed to unmount $packageName: $err",
                        AdbErrorCode.ROOT_UNMOUNT_FAILED,
                        listOf(err),
                    )
                )
            }
            Logger.info("Unmounted $packageName from ${targetDevice.id}")
            Result.success(Unit)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            Logger.error("Error unmounting $packageName: ${e.message ?: e}", e)
            Result.failure(
                AdbException(
                    "Error unmounting $packageName: ${e.message ?: e}",
                    AdbErrorCode.ROOT_UNMOUNT_FAILED,
                    listOf(targetDevice.displayName),
                    cause = e,
                )
            )
        }
    }

    private suspend fun checkRootAccess(adb: String, deviceId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "shell", "su -c id")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            val exitCode = process.waitFor()
            exitCode == 0 && output.contains("uid=0")
        } catch (e: Throwable) {
            Logger.debug("Root check failed on $deviceId: ${e.message}")
            false
        }
    }

    /** Resolves the installed stock APK path on [deviceId] for [packageName], prioritizing base.apk. */
    suspend fun resolveStockApkPath(
        adb: String,
        deviceId: String,
        packageName: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val queryCommands = listOf(
            listOf("pm", "path", packageName),
            listOf("pm", "path", "--user", "0", packageName),
        )
        for (cmd in queryCommands) {
            try {
                val process = ProcessBuilder(listOf(adb, "-s", deviceId, "shell") + cmd)
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().readText()
                val exitCode = process.waitFor()
                if (exitCode == 0 && output.isNotBlank()) {
                    val candidatePaths = output.lines()
                        .map { it.trim().removePrefix("package:") }
                        .filter { it.endsWith(".apk") }
                    val stockPath = candidatePaths.firstOrNull { it.contains("base.apk") }
                        ?: candidatePaths.firstOrNull()
                    if (stockPath != null) {
                        return@withContext Result.success(stockPath)
                    }
                }
            } catch (e: Throwable) {
                Logger.debug("pm path query failed for $packageName on $deviceId: ${e.message}")
            }
        }
        Result.failure(
            AdbException(
                "Stock app $packageName is not installed",
                AdbErrorCode.STOCK_APP_NOT_INSTALLED,
                listOf(packageName, deviceId),
            )
        )
    }

    /**
     * Lazily unmounts all mounts on `$stock` in `self` and every `zygote` namespace, since zygote can
     * hold stale mounts that `self` doesn't see (or that would hide a new mount underneath).
     * `--` is required because toybox `nsenter` otherwise parses `umount`'s `-l` flag as its own.
     */
    private val unmountAllLayersShell = $$"""
        for ns in self $(pidof zygote zygote64 2>/dev/null); do
            n=0;
            while [ $n -lt 10 ] && grep -qsF " $stock " /proc/$ns/mountinfo; do
                if [ $ns = self ]; then umount -l "$stock"; else nsenter -t $ns -m -- umount -l "$stock"; fi;
                n=$((n + 1));
            done;
            grep -qsF " $stock " /proc/$ns/mountinfo && { echo "Could not remove old mounts from $stock"; exit 1; };
        done;
    """.trimIndent()

    /**
     * Shell that compiles [packageName] again as a fresh install would. Code compiled for the APK that was
     * under the stock path before no longer matches it, so ART would run the app uncompiled until the device
     * next compiles apps while idle. A failure leaves the app running from its APK, so it is not checked.
     */
    private fun recompileShell(packageName: String) = "pm compile --reset \"$packageName\" >/dev/null 2>&1;"

    /** Shell that bind-mounts `$base` over `$stock` and fails unless every zygote then sees `$base`. */
    private val bindMountShell = $$"""
        mount -o bind "$base" "$stock" || { echo "Bind mount over $stock failed"; exit 1; };
        for z in $(pidof zygote zygote64 2>/dev/null); do
            [ "$(stat -L -c %d:%i /proc/$z/root$stock)" = "$(stat -c %d:%i "$base")" ] ||
                nsenter -t $z -m -- mount -o bind "$base" "$stock";
            [ "$(stat -L -c %d:%i /proc/$z/root$stock)" = "$(stat -c %d:%i "$base")" ] ||
                { echo "Zygote $z still sees the old APK at $stock"; exit 1; };
        done;
    """.trimIndent()

    private fun buildMountScript(packageName: String, basePath: String, fallbackStockPath: String): String =
        listOf(
            $$"""
            #!/system/bin/sh
            until [ "$( getprop sys.boot_completed )" = 1 ]; do sleep 3; done
            until [ -d "/sdcard/Android" ]; do sleep 1; done

            base="$$basePath"
            stock=$( pm path $$packageName | grep base | head -n 1 | sed 's/package://g' | tr -d '\r' )
            [ -z "$stock" ] && stock=$( pm path $$packageName | head -n 1 | sed 's/package://g' | tr -d '\r' )
            [ -z "$stock" ] && stock=$( pm path --user 0 $$packageName | head -n 1 | sed 's/package://g' | tr -d '\r' )
            [ -z "$stock" ] && stock="$$fallbackStockPath"

            if [ -z "$stock" ] || [ ! -f "$base" ]; then
                exit 1
            fi

            chcon u:object_r:apk_data_file:s0 "$base"

            """.trimIndent(),
            unmountAllLayersShell,
            bindMountShell,
            "am force-stop \"$packageName\"",
        ).joinToString("\n")

    private suspend fun deployBootScript(
        adb: String,
        deviceId: String,
        remoteScriptPath: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("morphe_mount_script_", ".sh")
        try {
            tempFile.writeText(content)
            val remoteTmp = "/data/local/tmp/morphe_boot_${System.currentTimeMillis()}.sh"
            val pushProcess = ProcessBuilder(adb, "-s", deviceId, "push", tempFile.absolutePath, remoteTmp).start()
            val (pushExit, pushStopped) = withTrackedProcess(
                process = pushProcess,
                label = "Pushing boot script",
                deviceLabel = deviceId,
                command = "adb -s $deviceId push ${tempFile.name} $remoteTmp",
            ) { trackedId ->
                pushProcess.waitFor() to AdbProcessTracker.wasStoppedByUser(trackedId)
            }
            if (!pushStopped && pushExit == 0) {
                executeSuCommand(
                    adb,
                    deviceId,
                    "mkdir -p /data/adb/service.d && mv \"$remoteTmp\" \"$remoteScriptPath\" && chmod 755 \"$remoteScriptPath\"",
                    trackLabel = "Installing boot script",
                    trackDeviceLabel = deviceId,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Logger.warn("Failed to deploy boot mount script on $deviceId: ${e.message}")
        } finally {
            tempFile.delete()
        }
    }

    /**
     * Runs [command] as root. It goes inside the single quotes of `su -c`, so it quotes with double quotes
     * only: a single quote in it would end the argument, and the device shell would expand the rest itself.
     */
    private suspend fun executeSuCommand(
        adb: String,
        deviceId: String,
        command: String,
        trackLabel: String? = null,
        trackDeviceLabel: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        for (suBinary in listOf("su -mm -c", "su -c")) {
            try {
                val process = ProcessBuilder(adb, "-s", deviceId, "shell", "$suBinary '$command'")
                    .redirectErrorStream(true)
                    .start()
                val (output, exitCode, stoppedByUser) = if (trackLabel != null) {
                    withTrackedProcess(
                        process = process,
                        label = trackLabel,
                        deviceLabel = trackDeviceLabel,
                        command = "$suBinary '$command'",
                    ) { trackedId ->
                        val text = process.inputStream.bufferedReader().readText().trim()
                        val exit = process.waitFor()
                        Triple(text, exit, AdbProcessTracker.wasStoppedByUser(trackedId))
                    }
                } else {
                    val text = process.inputStream.bufferedReader().readText().trim()
                    Triple(text, process.waitFor(), false)
                }
                if (stoppedByUser) {
                    return@withContext Result.failure(Exception("cancelled by user"))
                }
                if (exitCode == 0) {
                    return@withContext Result.success(output)
                }
                if (suBinary.contains("-mm") && (output.contains("invalid", ignoreCase = true) || output.contains("unknown", ignoreCase = true))) {
                    continue
                }
                return@withContext Result.failure(Exception(output.ifBlank { "exit code $exitCode" }))
            } catch (e: Throwable) {
                Logger.debug("su command failed with $suBinary: ${e.message}")
            }
        }
        Result.failure(Exception("Failed to execute root command on $deviceId"))
    }

    /** Uninstalls [packageName] from [deviceId], treating missing packages as success. */
    suspend fun uninstallApk(
        packageName: String,
        deviceId: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )
        val targetDeviceId = if (!deviceId.isNullOrBlank()) {
            deviceId
        } else {
            resolveTargetDevice(null).getOrElse { return@withContext Result.failure(it) }.id
        }

        try {
            val process = ProcessBuilder(adb, "-s", targetDeviceId, "uninstall", packageName)
                .redirectErrorStream(true)
                .start()
            val (output, exitCode, stoppedByUser) = withTrackedProcess(
                process = process,
                label = "Uninstalling $packageName",
                deviceLabel = targetDeviceId,
                command = "adb -s $targetDeviceId uninstall $packageName",
            ) { trackedId ->
                val text = process.inputStream.bufferedReader().readText().trim()
                Triple(text, process.waitFor(), AdbProcessTracker.wasStoppedByUser(trackedId))
            }
            Logger.debug("uninstall $packageName on $targetDeviceId -> exit $exitCode: $output")

            when {
                stoppedByUser -> {
                    val detail = "cancelled by user"
                    Logger.info("Uninstall cancelled: $packageName")
                    Result.failure(
                        AdbException(
                            "Uninstall cancelled by user",
                            AdbErrorCode.UNINSTALL_CANCELLED,
                            listOf(detail),
                        )
                    )
                }
                exitCode == 0 && output.contains("Success") -> {
                    Logger.info("Uninstalled $packageName from $targetDeviceId")
                    Result.success(Unit)
                }
                output.contains("not installed", ignoreCase = true) ||
                    output.contains("DELETE_FAILED_INTERNAL_ERROR", ignoreCase = true) &&
                    listInstalledPackages(targetDeviceId).getOrNull()?.contains(packageName) == false -> {
                    Logger.info("$packageName is already uninstalled on $targetDeviceId")
                    Result.success(Unit)
                }
                else -> {
                    val detail = output.ifBlank { "exit $exitCode" }
                    Logger.error("Uninstall failed: $detail")
                    Result.failure(
                        AdbException(
                            "Uninstall failed: $detail",
                            AdbErrorCode.UNINSTALL_FAILED,
                            listOf(detail),
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Logger.error("Error uninstalling $packageName", e)
            Result.failure(
                AdbException(
                    "Error uninstalling $packageName: ${e.message ?: ""}",
                    AdbErrorCode.UNINSTALL_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Clears device logcat buffers (main and crash). */
    suspend fun clearLogcat(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        try {
            val main = ProcessBuilder(adb, "-s", deviceId, "logcat", "-c")
                .redirectErrorStream(true)
                .start()
            val (mainOutput, mainExit, mainStopped) = withTrackedProcess(
                process = main,
                label = "Clearing logcat",
                deviceLabel = deviceId,
                command = "adb -s $deviceId logcat -c",
            ) { trackedId ->
                val text = main.inputStream.bufferedReader().readText()
                Triple(text, main.waitFor(), AdbProcessTracker.wasStoppedByUser(trackedId))
            }
            if (mainStopped || mainExit != 0) {
                val reason = if (mainStopped) "cancelled by user" else mainOutput
                return@withContext Result.failure(
                    AdbException(
                        "Failed to clear logcat: $reason",
                        AdbErrorCode.CLEAR_LOGS_FAILED,
                        listOf(reason),
                    )
                )
            }

            try {
                val crash = ProcessBuilder(adb, "-s", deviceId, "logcat", "-b", "crash", "-c")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
                crash.waitFor()
            } catch (_: Exception) {}

            Logger.info("Cleared logcat on $deviceId")
            Result.success(Unit)
        } catch (e: Exception) {
            Logger.error("Error clearing logcat", e)
            Result.failure(
                AdbException(
                    "Error clearing logcat: ${e.message ?: ""}",
                    AdbErrorCode.CLEAR_LOGS_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Captures relevant logcat lines to [outputFile], returning lines written. */
    suspend fun captureLogcat(deviceId: String, outputFile: File): Result<Int> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )

        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "logcat", "-d", "-b", "main,crash")
                .redirectErrorStream(true)
                .start()

            val kept = mutableListOf<String>()
            val (exitCode, stoppedByUser) = withTrackedProcess(
                process = process,
                label = "Capturing logcat",
                deviceLabel = deviceId,
                command = "adb -s $deviceId logcat -d -b main,crash",
            ) { trackedId ->
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        if (line.contains("morphe:", ignoreCase = true) || line.contains("AndroidRuntime")) {
                            kept += line
                        }
                    }
                }
                process.waitFor() to AdbProcessTracker.wasStoppedByUser(trackedId)
            }
            if (stoppedByUser || exitCode != 0) {
                val reason = if (stoppedByUser) "cancelled by user" else "exit code $exitCode"
                return@withContext Result.failure(
                    AdbException(
                        "Failed to capture logcat ($reason)",
                        AdbErrorCode.CAPTURE_LOGS_FAILED,
                        listOf(reason),
                    )
                )
            }

            if (kept.isEmpty()) {
                Logger.info("No matching logcat lines on $deviceId, skipping file write")
            } else {
                outputFile.parentFile?.mkdirs()
                outputFile.writeText(kept.joinToString("\n") + "\n")
                Logger.info("Captured ${kept.size} logcat line(s) to ${outputFile.absolutePath}")
            }
            Result.success(kept.size)
        } catch (e: Exception) {
            Logger.error("Error capturing logcat", e)
            Result.failure(
                AdbException(
                    "Error capturing logcat: ${e.message ?: ""}",
                    AdbErrorCode.CAPTURE_LOGS_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Routes web links to [patchedPackage] and optionally disables them on [stockPackage]. */
    suspend fun setLinkHandling(
        deviceId: String,
        patchedPackage: String,
        stockPackage: String? = null,
        enable: Boolean = true,
        onProgress: suspend (LinkHandlingProgress) -> Unit = {},
    ): Result<LinkHandlingResult> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )
        val installed = listInstalledPackages(deviceId).getOrNull() ?: emptySet()
        val stockEligible = !stockPackage.isNullOrBlank() &&
            stockPackage != patchedPackage &&
            stockPackage in installed

        onProgress(LinkHandlingProgress.Patched(patchedPackage, enable))

        val patchedCommands = if (enable) AppLinkCommands.enablePatched(patchedPackage)
        else AppLinkCommands.restorePatched(patchedPackage)
        runShellCommands(adb, deviceId, patchedCommands).onFailure {
            return@withContext Result.failure(it)
        }

        var stockChanged = false
        if (stockEligible) {
            val stockCommands = if (enable) AppLinkCommands.disableStock(stockPackage)
            else AppLinkCommands.restoreStock(stockPackage)
            onProgress(LinkHandlingProgress.Stock(stockPackage, enable))
            runShellCommands(adb, deviceId, stockCommands).onFailure {
                return@withContext Result.failure(it)
            }
            stockChanged = true
        }

        Logger.info(
            "Link handling ${if (enable) "enabled" else "restored"} for $patchedPackage" +
                (if (stockChanged) " (stock $stockPackage toggled)" else "")
        )
        Result.success(LinkHandlingResult(patchedChanged = true, stockChanged = stockChanged))
    }

    /** Opens [packageName]'s launcher activity on [deviceId]. */
    suspend fun launchApp(deviceId: String, packageName: String): Result<Unit> {
        val output = shellOutput(deviceId, "monkey -p ${shellQuote(packageName)} -c android.intent.category.LAUNCHER 1")
            ?.decodeToString()
        return if (output != null && !output.contains("No activities found", ignoreCase = true)) {
            Result.success(Unit)
        } else {
            Result.failure(
                AdbException(
                    "Could not open $packageName on $deviceId",
                    AdbErrorCode.RUN_COMMAND_FAILED,
                    listOf(output?.trim().orEmpty().ifEmpty { packageName }),
                )
            )
        }
    }

    /** Runs a sequence of ADB shell commands, stopping on first failure. */
    private suspend fun runShellCommands(
        adb: String,
        deviceId: String,
        commands: List<List<String>>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        for (argv in commands) {
            val cmd = argv.joinToString(" ")
            try {
                val process = ProcessBuilder(listOf(adb, "-s", deviceId, "shell") + argv)
                    .redirectErrorStream(true)
                    .start()
                val (output, exitCode, stoppedByUser) = withTrackedProcess(
                    process = process,
                    label = "Setting app links",
                    deviceLabel = deviceId,
                    command = "adb -s $deviceId shell $cmd",
                ) { trackedId ->
                    val text = process.inputStream.bufferedReader().readText().trim()
                    Triple(text, process.waitFor(), AdbProcessTracker.wasStoppedByUser(trackedId))
                }
                Logger.debug("adb shell $cmd -> exit $exitCode${if (output.isNotBlank()) ": $output" else ""}")
                if (stoppedByUser ||
                    exitCode != 0 ||
                    output.contains("Error", ignoreCase = true) ||
                    output.contains("Failure", ignoreCase = true)
                ) {
                    val reason = if (stoppedByUser) "cancelled by user" else output.ifBlank { "exit $exitCode" }
                    val detail = "pm ${argv.getOrNull(1) ?: ""} - $reason"
                    return@withContext Result.failure(
                        AdbException(
                            "ADB shell command failed: $detail",
                            AdbErrorCode.RUN_COMMAND_FAILED,
                            listOf(detail),
                        )
                    )
                }
            } catch (e: Throwable) {
                Logger.error("Error running adb shell $cmd", e)
                return@withContext Result.failure(
                    AdbException(
                        "Error running ADB shell command: ${e.message ?: ""}",
                        AdbErrorCode.RUN_COMMAND_FAILED,
                        listOf(e.message ?: ""),
                        cause = e,
                    )
                )
            }
        }
        Result.success(Unit)
    }

    // ── Patched-app recall: device-side queries ──────────────────────────────

    /** Lists installed package names on [deviceId]. */
    suspend fun listInstalledPackages(deviceId: String): Result<Set<String>> = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext Result.failure(
            AdbException("ADB binary not found", AdbErrorCode.ADB_NOT_FOUND)
        )
        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "shell", "pm", "list", "packages", "--user", "0")
                .redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText()
            process.waitFor()
            if (process.exitValue() != 0) {
                return@withContext Result.failure(
                    AdbException(
                        "Failed to list packages: exit code ${process.exitValue()}: ${out.trim().take(300)}",
                        AdbErrorCode.PM_LIST_PACKAGES_FAILED,
                        listOf("exit code ${process.exitValue()}"),
                    )
                )
            }
            val packages = out.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("package:") }
                .map { it.removePrefix("package:").trim() }
                .filter { it.isNotBlank() }
                .toSet()
            Result.success(packages)
        } catch (e: Exception) {
            Result.failure(
                AdbException(
                    "Error listing packages: ${e.message ?: ""}",
                    AdbErrorCode.PM_LIST_PACKAGES_FAILED,
                    listOf(e.message ?: ""),
                    cause = e,
                )
            )
        }
    }

    /** Returns installed version name and signing certificate ID for [pkg] on [deviceId]. */
    suspend fun getInstalledPackageInfo(deviceId: String, pkg: String): Pair<String?, String?>? =
        withContext(Dispatchers.IO) {
            val out = dumpsysPackage(deviceId, pkg) ?: return@withContext null
            val version = Regex("""versionName=(\S+)""").find(out)?.groupValues?.get(1)
            val signatureId = SignatureIdentity.parseDeviceSignatureId(out)
            version to signatureId
        }

    private suspend fun dumpsysPackage(deviceId: String, pkg: String): String? = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext null
        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "shell", "dumpsys", "package", pkg)
                .redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText()
            process.waitFor()
            out.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    /** Lists the installed APK paths of [packageName] on [deviceId], base APK first. Empty if not installed. */
    suspend fun getApkPaths(deviceId: String, packageName: String): List<String> {
        val output = shellOutput(deviceId, "pm path ${shellQuote(packageName)}") ?: return emptyList()
        return output.decodeToString().lines()
            .map { it.trim().removePrefix("package:") }
            .filter { it.endsWith(".apk") }
            .sortedByDescending { it.endsWith("/base.apk") }
    }

    /** Reads one file out of the APK at [apkPath] using the device's `unzip` (Android 9+). Null if that fails. */
    suspend fun readApkEntry(deviceId: String, apkPath: String, entryName: String): ByteArray? =
        shellOutput(deviceId, "unzip -p ${shellQuote(apkPath)} ${shellQuote(entryName)}")

    /** Pulls [remotePath] from [deviceId] into [localFile]. */
    suspend fun pullFile(deviceId: String, remotePath: String, localFile: File): Boolean = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext false
        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "pull", remotePath, localFile.absolutePath)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            val (exitCode, stoppedByUser) = withTrackedProcess(
                process = process,
                label = "Pulling ${remotePath.substringAfterLast('/')}",
                deviceLabel = deviceId,
                command = "adb -s $deviceId pull $remotePath",
            ) { trackedId ->
                process.waitFor() to AdbProcessTracker.wasStoppedByUser(trackedId)
            }
            !stoppedByUser && exitCode == 0 && localFile.isFile
        } catch (_: Exception) {
            false
        }
    }

    /** Runs [command] in the device shell and returns its raw output, or null if it failed. */
    private suspend fun shellOutput(deviceId: String, command: String): ByteArray? = withContext(Dispatchers.IO) {
        val adb = findAdb() ?: return@withContext null
        try {
            val process = ProcessBuilder(adb, "-s", deviceId, "shell", command)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val output = process.inputStream.readBytes()
            if (process.waitFor() == 0) output else null
        } catch (_: Exception) {
            null
        }
    }

    /** Quotes [value] as a single literal argument for the device shell. */
    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    /** Parses `adb devices -l` output into [AdbDevice] entries. */
    internal fun parseDeviceList(output: String, adbPath: String?): List<AdbDevice> {
        return output.lines()
            .drop(1)
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size >= 2) {
                    val id = parts[0]
                    val status = when (parts[1]) {
                        "device" -> DeviceStatus.DEVICE
                        "unauthorized" -> DeviceStatus.UNAUTHORIZED
                        "offline" -> DeviceStatus.OFFLINE
                        else -> DeviceStatus.UNKNOWN
                    }

                    // Parse model from the -l output (format: model:Device_Name)
                    var model: String? = null
                    var product: String? = null
                    for (part in parts.drop(2)) {
                        when {
                            part.startsWith("model:") -> model = part.removePrefix("model:").replace("_", " ")
                            part.startsWith("product:") -> product = part.removePrefix("product:")
                        }
                    }

                    val deviceName = if (status == DeviceStatus.DEVICE && adbPath != null) {
                        model ?: product ?: getDeviceName(adbPath, id)
                    } else {
                        model ?: product
                    }

                    val architecture = if (status == DeviceStatus.DEVICE && adbPath != null) {
                        getDeviceArchitecture(adbPath, id)
                    } else null

                    AdbDevice(id, status, deviceName, architecture)
                } else null
            }
    }

    /**
     * Writes the dex metadata of [apk] for [deviceId] to a temporary directory, under the name adb pairs
     * with the APK, or returns null if there is none. With it the device compiles the app with its baseline
     * profile at install, instead of running it uncompiled until it next compiles apps while idle.
     */
    private fun dexMetadataFile(adbPath: String, deviceId: String, apk: File): File? {
        val sdk = getDeviceProperty(adbPath, deviceId, "ro.build.version.sdk")?.toIntOrNull() ?: return null
        val metadata = try {
            DexMetadata.of(apk, sdk)
        } catch (e: Exception) {
            Logger.warn("No dex metadata for ${apk.name}", e)
            null
        } ?: return null
        val directory = Files.createTempDirectory("morphe-dex-metadata").toFile()
        return directory.resolve("${apk.nameWithoutExtension}.dm").apply { writeBytes(metadata) }
    }

    /** Reads product model property from device. */
    private fun getDeviceName(adbPath: String, deviceId: String) =
        getDeviceProperty(adbPath, deviceId, "ro.product.model")

    /** Reads CPU ABI property from device. */
    private fun getDeviceArchitecture(adbPath: String, deviceId: String) =
        getDeviceProperty(adbPath, deviceId, "ro.product.cpu.abi")

    /** Reads the system property [name] from the device, or null if it is not set or cannot be read. */
    private fun getDeviceProperty(adbPath: String, deviceId: String, name: String): String? {
        return try {
            val process = ProcessBuilder(adbPath, "-s", deviceId, "shell", "getprop", name)
                .redirectErrorStream(true)
                .start()
            val result = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            if (process.exitValue() == 0 && result.isNotBlank()) result else null
        } catch (_: Exception) {
            null
        }
    }

    internal data class InstallErrorInfo(
        val technicalMessage: String,
        val errorCode: AdbErrorCode,
        val formatArgs: List<Any> = emptyList(),
    )

    internal fun parseInstallError(output: String): InstallErrorInfo {
        return when {
            output.contains("INSTALL_FAILED_VERSION_DOWNGRADE") ->
                InstallErrorInfo(
                    "Version downgrade not allowed (INSTALL_FAILED_VERSION_DOWNGRADE)",
                    AdbErrorCode.INSTALL_DOWNGRADE,
                )
            output.contains("INSTALL_FAILED_ALREADY_EXISTS") ->
                InstallErrorInfo(
                    "Application already exists with different signature (INSTALL_FAILED_ALREADY_EXISTS)",
                    AdbErrorCode.INSTALL_ALREADY_EXISTS,
                )
            output.contains("INSTALL_FAILED_INSUFFICIENT_STORAGE") ->
                InstallErrorInfo(
                    "Insufficient storage on device (INSTALL_FAILED_INSUFFICIENT_STORAGE)",
                    AdbErrorCode.INSTALL_STORAGE,
                )
            output.contains("INSTALL_FAILED_INVALID_APK") ->
                InstallErrorInfo(
                    "Invalid APK file (INSTALL_FAILED_INVALID_APK)",
                    AdbErrorCode.INSTALL_INVALID_APK,
                )
            output.contains("INSTALL_PARSE_FAILED_NO_CERTIFICATES") ->
                InstallErrorInfo(
                    "APK is not signed or certificates are missing (INSTALL_PARSE_FAILED_NO_CERTIFICATES)",
                    AdbErrorCode.INSTALL_NO_CERTIFICATES,
                )
            output.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE") ->
                InstallErrorInfo(
                    "Update is incompatible with currently installed version (INSTALL_FAILED_UPDATE_INCOMPATIBLE). " +
                        "The app may still be installed in another user or profile (e.g. work profile, Private Space, " +
                        "Secure Folder): remove it from all of them with 'adb uninstall <package>' and try again",
                    AdbErrorCode.INSTALL_UPDATE_INCOMPATIBLE,
                )
            output.contains("INSTALL_FAILED_USER_RESTRICTED") ->
                InstallErrorInfo(
                    "Installation restricted by user or policy (INSTALL_FAILED_USER_RESTRICTED)",
                    AdbErrorCode.INSTALL_USER_RESTRICTED,
                )
            output.contains("INSTALL_FAILED_VERIFICATION_FAILURE") ->
                InstallErrorInfo(
                    "Package verification failed (INSTALL_FAILED_VERIFICATION_FAILURE)",
                    AdbErrorCode.INSTALL_VERIFICATION_FAILURE,
                )
            output.contains("Failure") -> {
                // Extract the failure reason
                val match = Regex("Failure \\[(.+)]").find(output)
                val failureMessage = match?.groupValues?.get(1) ?: output
                InstallErrorInfo(
                    failureMessage,
                    AdbErrorCode.INSTALL_GENERIC,
                    listOf(failureMessage),
                )
            }
            else -> InstallErrorInfo(
                output,
                AdbErrorCode.INSTALL_GENERIC,
                listOf(output),
            )
        }
    }
}

data class AdbDevice(
    val id: String,
    val status: DeviceStatus,
    val model: String? = null,
    val architecture: String? = null
) {
    /** Device model name, or ID if model is unknown. */
    val displayName: String
        get() = model?.takeIf { it.isNotBlank() } ?: id

    /** True if the device is connected and authorized. */
    val isReady: Boolean
        get() = status == DeviceStatus.DEVICE
}

enum class DeviceStatus {
    DEVICE,
    UNAUTHORIZED,
    OFFLINE,
    UNKNOWN
}

/** Progress update during app link configuration. */
sealed interface LinkHandlingProgress {
    data class Patched(val packageName: String, val enable: Boolean) : LinkHandlingProgress
    data class Stock(val packageName: String, val enable: Boolean) : LinkHandlingProgress
}

/** Result of link handling configuration for patched and stock packages. */
data class LinkHandlingResult(
    val patchedChanged: Boolean,
    val stockChanged: Boolean,
)

enum class AdbErrorCode {
    ADB_NOT_FOUND,
    START_SERVER_FAILED,
    KILL_SERVER_FAILED,
    GET_DEVICES_FAILED,
    APK_NOT_FOUND,
    UNAUTHORIZED_DEVICE,
    NO_DEVICES,
    DEVICE_NOT_FOUND,
    MULTIPLE_DEVICES,
    INSTALL_DOWNGRADE,
    INSTALL_ALREADY_EXISTS,
    INSTALL_STORAGE,
    INSTALL_INVALID_APK,
    INSTALL_NO_CERTIFICATES,
    INSTALL_UPDATE_INCOMPATIBLE,
    INSTALL_USER_RESTRICTED,
    INSTALL_VERIFICATION_FAILURE,
    INSTALL_GENERIC,
    INSTALL_CANCELLED,
    ROOT_MOUNT_FAILED,
    NO_ROOT_PERMISSION,
    STOCK_APP_NOT_INSTALLED,
    ROOT_MOUNT_VERSION_MISMATCH,
    ROOT_MOUNT_ABI_MISMATCH,
    UNINSTALL_FAILED,
    UNINSTALL_CANCELLED,
    ROOT_UNMOUNT_FAILED,
    CLEAR_LOGS_FAILED,
    CAPTURE_LOGS_FAILED,
    RUN_COMMAND_FAILED,
    PM_LIST_PACKAGES_FAILED,
}

open class AdbException(
    message: String,
    val errorCode: AdbErrorCode,
    val formatArgs: List<Any> = emptyList(),
    cause: Throwable? = null,
) : Exception(message, cause)

class AdbMultipleDevicesException(
    message: String,
) : AdbException(message, errorCode = AdbErrorCode.MULTIPLE_DEVICES)
