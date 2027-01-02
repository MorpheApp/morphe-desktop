/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import app.morphe.engine.PlatformDetector
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.Window
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Sends system notifications for work that finishes while Morphe isn't the focused window, as
 * the Notifications settings allow.
 */
object AppNotifier {
    private val TRAY_ICON_LINGER = 8.seconds
    private const val COMMAND_TIMEOUT_SECONDS = 5L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var preferences: NotificationPreferences = NotificationPreferences()

    @Volatile
    private var window: WeakReference<Window>? = null

    private val defaultBackgroundCheck: () -> Boolean = { window?.get()?.let { !it.isFocused } == true }

    @Volatile
    internal var backgroundCheck: () -> Boolean = defaultBackgroundCheck

    @Volatile
    internal var presenterOverride: ((title: String, body: String, sound: Boolean) -> Unit)? = null

    internal fun resetForTest() {
        preferences = NotificationPreferences()
        window = null
        backgroundCheck = defaultBackgroundCheck
        presenterOverride = null
    }

    fun attach(window: Window) {
        this.window = WeakReference(window)
    }

    private val inBackground: Boolean
        get() = backgroundCheck()

    suspend fun patchingFinished(appName: String, success: Boolean) {
        (val enabled, val patchingFinished) = preferences
        if (!enabled || !patchingFinished || !inBackground) return
        if (success) {
            show(getString(Res.string.notification_patched_title, appName), getString(Res.string.notification_patched_body))
        } else {
            show(getString(Res.string.notification_patch_failed_title, appName), getString(Res.string.notification_open_morphe_body))
        }
    }

    suspend fun installFinished(
        appName: String,
        deviceName: String,
        success: Boolean,
        isMount: Boolean = false,
    ) {
        (val enabled, val installFinished) = preferences
        if (!enabled || !installFinished || !inBackground) return
        when {
            success && isMount -> show(
                getString(Res.string.notification_mounted_title, appName),
                getString(Res.string.notification_mounted_body, deviceName),
            )
            success -> show(
                getString(Res.string.notification_installed_title, appName),
                getString(Res.string.notification_installed_body, deviceName),
            )
            isMount -> show(
                getString(Res.string.notification_mount_failed_title, appName),
                getString(Res.string.notification_open_morphe_body),
            )
            else -> show(
                getString(Res.string.notification_install_failed_title, appName),
                getString(Res.string.notification_open_morphe_body),
            )
        }
    }

    suspend fun installFinished(
        appName: String,
        deviceNames: String,
        succeeded: Int,
        total: Int,
        isMount: Boolean = false,
    ) {
        (val enabled, val installFinished) = preferences
        if (!enabled || !installFinished || !inBackground) return
        if (total <= 0) return
        when (succeeded) {
            total -> installFinished(appName, deviceNames, success = true, isMount = isMount)
            0 -> installFinished(appName, deviceNames, success = false, isMount = isMount)
            else -> show(
                getPluralString(
                    if (isMount) Res.plurals.notification_mount_partial_title else Res.plurals.notification_install_partial_title,
                    total,
                    appName,
                    succeeded,
                    total,
                ),
                getString(Res.string.notification_open_morphe_body),
            )
        }
    }

    suspend fun batchPatchingFinished(succeeded: Int, failed: Int, singleAppName: String? = null) {
        (val enabled, val patchingFinished) = preferences
        if (!enabled || !patchingFinished || !inBackground) return
        val total = succeeded + failed
        if (total <= 0) return
        if (total == 1 && singleAppName != null) {
            patchingFinished(singleAppName, success = succeeded == 1)
            return
        }
        when {
            failed == 0 -> show(
                getPluralString(Res.plurals.notification_batch_patched_title, succeeded, succeeded),
                getString(Res.string.notification_patched_body),
            )
            succeeded == 0 -> show(
                getPluralString(Res.plurals.notification_batch_patch_failed_title, failed, failed),
                getString(Res.string.notification_open_morphe_body),
            )
            else -> show(
                getString(Res.string.notification_batch_patch_partial_title),
                getString(Res.string.notification_batch_patch_partial_body, succeeded, failed),
            )
        }
    }

    suspend fun batchInstallFinished(
        installed: Int,
        failed: Int,
        deviceName: String,
        singleAppName: String? = null,
        singleItemIsMount: Boolean = false,
    ) {
        (val enabled, val installFinished) = preferences
        if (!enabled || !installFinished || !inBackground) return
        val total = installed + failed
        if (total <= 0) return
        if (total == 1 && singleAppName != null) {
            installFinished(singleAppName, deviceName, success = failed == 0, isMount = singleItemIsMount)
            return
        }
        when {
            failed == 0 -> show(
                getPluralString(Res.plurals.notification_batch_installed_title, installed, installed),
                getString(Res.string.notification_installed_body, deviceName),
            )
            installed == 0 -> show(
                getPluralString(Res.plurals.notification_batch_install_failed_title, failed, failed),
                getString(Res.string.notification_open_morphe_body),
            )
            else -> show(
                getPluralString(Res.plurals.notification_batch_install_partial_title, total, installed, total),
                getString(Res.string.notification_batch_install_partial_body, failed, deviceName),
            )
        }
    }

    /** Sends a notification straight away, whatever window is focused. */
    suspend fun sendTest() {
        show(getString(Res.string.notification_test_title), getString(Res.string.notification_test_body))
    }

    private fun show(title: String, body: String) {
        val sound = preferences.playSound
        presenterOverride?.let { override ->
            override(title, body, sound)
            return
        }
        scope.launch {
            deliver(title, body, sound)
        }
    }

    private suspend fun deliver(title: String, body: String, sound: Boolean) {
        try {
            when {
                PlatformDetector.isMac -> run(
                    "osascript", "-e",
                    buildString {
                        append("display notification ${body.appleScriptQuoted()} with title ${title.appleScriptQuoted()}")
                        if (sound) append(" sound name \"default\"")
                    },
                )
                PlatformDetector.isLinux -> if (run("notify-send", "--app-name=Morphe", title, body) && sound) {
                    Toolkit.getDefaultToolkit().beep()
                }
                PlatformDetector.isWindows -> showWithTrayIcon(title, body, sound)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warn("Couldn't show a notification: ${e.message}")
        }
    }

    private suspend fun showWithTrayIcon(title: String, body: String, sound: Boolean) {
        if (!SystemTray.isSupported()) return
        val tray = SystemTray.getSystemTray()
        val image = window?.get()?.iconImages?.firstOrNull() ?: Toolkit.getDefaultToolkit().createImage(ByteArray(0))
        val icon = TrayIcon(image, "Morphe").apply { isImageAutoSize = true }
        try {
            tray.add(icon)
            icon.displayMessage(title, body, if (sound) TrayIcon.MessageType.INFO else TrayIcon.MessageType.NONE)
            delay(TRAY_ICON_LINGER)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warn("Couldn't show a notification: ${e.message}")
        } finally {
            try {
                tray.remove(icon)
            } catch (_: Exception) {
            }
        }
    }

    private fun run(vararg command: String): Boolean {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroy()
            Logger.warn("Couldn't show a notification: ${command.first()} timed out")
            return false
        }
        if (process.exitValue() == 0) return true
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        Logger.warn("Couldn't show a notification: ${command.first()} exited ${process.exitValue()}: $output")
        return false
    }

    private fun String.appleScriptQuoted(): String =
        "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
