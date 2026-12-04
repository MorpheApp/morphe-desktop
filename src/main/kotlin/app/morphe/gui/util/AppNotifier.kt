/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import app.morphe.engine.apk.ApkOutputNaming
import java.io.File
import app.morphe.engine.PlatformDetector
import app.morphe.engine.util.Logger
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.Window
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit

/**
 * Sends system notifications for work that finishes while Morphe isn't the focused window, as
 * the Notifications settings allow.
 */
object AppNotifier {
    private const val TRAY_ICON_LINGER_MS = 8_000L
    private const val COMMAND_TIMEOUT_SECONDS = 5L

    @Volatile
    var preferences: NotificationPreferences = NotificationPreferences()

    @Volatile
    private var window: WeakReference<Window>? = null

    fun attach(window: Window) {
        this.window = WeakReference(window)
    }

    private val inBackground: Boolean
        get() = window?.get()?.isFocused != true

    suspend fun patchingFinished(appName: String, success: Boolean) {
        val prefs = preferences
        if (!prefs.enabled || !prefs.patchingFinished || !inBackground) return
        if (success) {
            show(getString(Res.string.notification_patched_title, appName), getString(Res.string.notification_patched_body))
        } else {
            show(getString(Res.string.notification_patch_failed_title, appName), getString(Res.string.notification_open_morphe_body))
        }
    }

    /** The name to show for [apk]: its label, or its file name. Read it before the APK may be deleted. */
    suspend fun appNameOf(apk: File): String = withContext(Dispatchers.IO) {
        ApkOutputNaming.resolveAppDisplayName(apk) ?: apk.nameWithoutExtension
    }

    suspend fun installFinished(appName: String, deviceName: String, success: Boolean) {
        val prefs = preferences
        if (!prefs.enabled || !prefs.installFinished || !inBackground) return
        if (success) {
            show(getString(Res.string.notification_installed_title, appName), getString(Res.string.notification_installed_body, deviceName))
        } else {
            show(getString(Res.string.notification_install_failed_title, appName), getString(Res.string.notification_open_morphe_body))
        }
    }

    /** Sends a notification straight away, whatever window is focused. */
    suspend fun sendTest() {
        show(getString(Res.string.notification_test_title), getString(Res.string.notification_test_body))
    }

    private suspend fun show(title: String, body: String) = withContext(Dispatchers.IO) {
        val sound = preferences.playSound
        val sent = runCatching {
            when {
                PlatformDetector.isMac -> run(
                    "osascript", "-e",
                    buildString {
                        append("display notification ${body.appleScriptQuoted()} with title ${title.appleScriptQuoted()}")
                        if (sound) append(" sound name \"default\"")
                    },
                )
                PlatformDetector.isLinux -> run("notify-send", "--app-name=Morphe", title, body).also {
                    if (it && sound) Toolkit.getDefaultToolkit().beep()
                }
                else -> false
            }
        }.getOrDefault(false)
        if (!sent) showWithTrayIcon(title, body, sound)
    }

    private suspend fun showWithTrayIcon(title: String, body: String, sound: Boolean) {
        if (!SystemTray.isSupported()) return
        val tray = SystemTray.getSystemTray()
        val image = window?.get()?.iconImages?.firstOrNull() ?: Toolkit.getDefaultToolkit().createImage(ByteArray(0))
        val icon = TrayIcon(image, "Morphe").apply { isImageAutoSize = true }
        try {
            tray.add(icon)
            icon.displayMessage(title, body, if (sound) TrayIcon.MessageType.INFO else TrayIcon.MessageType.NONE)
            delay(TRAY_ICON_LINGER_MS)
        } catch (e: Exception) {
            Logger.warn("Couldn't show a notification: ${e.message}")
        } finally {
            runCatching { tray.remove(icon) }
        }
    }

    private fun run(vararg command: String): Boolean {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val finished = process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) process.destroy()
        return finished && process.exitValue() == 0
    }

    private fun String.appleScriptQuoted(): String =
        "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
