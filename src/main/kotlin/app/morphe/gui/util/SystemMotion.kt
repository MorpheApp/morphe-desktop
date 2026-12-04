/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import app.morphe.engine.PlatformDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Reads the operating system's "reduce motion" accessibility setting. */
object SystemMotion {
    private const val TIMEOUT_SECONDS = 3L

    suspend fun prefersReducedMotion(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            when {
                PlatformDetector.isMac ->
                    read("defaults", "read", "com.apple.universalaccess", "reduceMotion") == "1"
                PlatformDetector.isWindows ->
                    read("reg", "query", "HKCU\\Control Panel\\Desktop\\WindowMetrics", "/v", "MinAnimate")
                        ?.substringAfter("REG_SZ", "")?.trim() == "0"
                PlatformDetector.isLinux ->
                    read("gsettings", "get", "org.gnome.desktop.interface", "enable-animations") == "false"
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun read(vararg command: String): String? {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroy()
            return null
        }
        if (process.exitValue() != 0) return null
        return process.inputStream.bufferedReader().readText().trim()
    }
}
