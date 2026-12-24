/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

/** Major/minor Windows version reported by `os.version` (6.1 = Windows 7, 6.2 = 8, 6.3 = 8.1). */
data class WindowsVersion(val major: Int, val minor: Int) {
    /** Windows 7, 8, 8.1 and older releases that predate the Windows 10 DWM/font APIs. */
    val isLegacy: Boolean get() = major < 10
}

/** Detects host operating system and architecture for dependency resolution. */
object PlatformDetector {
    private val osName: String by lazy { System.getProperty("os.name").orEmpty().lowercase() }

    val isMac: Boolean get() = osName.contains("mac")
    val isWindows: Boolean get() = osName.contains("windows")
    val isLinux: Boolean get() = osName.contains("linux")

    val windowsVersion: WindowsVersion? by lazy {
        if (!isWindows) return@lazy null
        val parts = System.getProperty("os.version").orEmpty()
            .split('.', '-', '_', ' ')
            .filter { it.isNotEmpty() }
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return@lazy null
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        WindowsVersion(major, minor)
    }

    /** True on Windows releases before Windows 10 (Windows 7, 8, 8.1). */
    val isLegacyWindows: Boolean get() = windowsVersion?.isLegacy == true

    /** Skiko runtime target identifier for the current platform and architecture. */
    val skikoTargetName: String by lazy {
        val osName = System.getProperty("os.name").lowercase()
        val osArch = System.getProperty("os.arch").lowercase()

        val isMac = osName.contains("mac")
        val isWindows = osName.contains("windows")
        val isLinux = osName.contains("linux")

        val isArm = osArch == "aarch64" || osArch == "arm64"
        val isX64 = osArch == "amd64" || osArch == "x86_64"

        when {
            isMac && isArm -> "macos-arm64"
            isMac && isX64 -> "macos-x64"
            isLinux && isArm -> "linux-arm64"
            isLinux && isX64 -> "linux-x64"
            isWindows && isX64 -> "windows-x64"
            isWindows && isArm -> "windows-arm64"
            else -> error("Unsupported OS/Architecture combination: $osName / $osArch")
        }
    }
}
