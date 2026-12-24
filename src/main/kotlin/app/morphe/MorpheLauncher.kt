/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe

import app.morphe.desktop.command.MainCommand
import app.morphe.engine.BootstrapDownloader
import app.morphe.engine.PlatformDetector
import app.morphe.engine.SelfUpdater
import app.morphe.engine.util.Logger
import app.morphe.engine.workspace.WorkspaceManager
import java.awt.GraphicsEnvironment
import java.io.File
import kotlin.system.exitProcess
import picocli.CommandLine

fun main(args: Array<String>) {
    System.setProperty("awt.app.className", "Morphe")
    System.setProperty("APP_NAME", "Morphe")

    // Skiko's default Windows renderer needs Direct3D 12 / DirectComposition (Windows 10+).
    // Use the software renderer on Windows 7/8/8.1 unless the user explicitly chose one.
    if (PlatformDetector.isLegacyWindows &&
        System.getProperty("skiko.renderApi").isNullOrBlank() &&
        System.getenv("SKIKO_RENDER_API").isNullOrBlank()
    ) {
        System.setProperty("skiko.renderApi", "SOFTWARE_FAST")
    }

    val isInternalGuiSubprocess = args.contains("--internal-gui-subprocess")
    val isGuiIntent = (args.isEmpty() || isInternalGuiSubprocess) && !GraphicsEnvironment.isHeadless()

    if (isGuiIntent) {
        if (isInternalGuiSubprocess) {
            SelfUpdater.launcherParentPid = System.getenv(SelfUpdater.LAUNCHER_PID_ENV)?.toLongOrNull()
            val guiArgs = args.filterNot { it == "--internal-gui-subprocess" }.toTypedArray()
            launchGuiReflectively(guiArgs)
            return
        } else {
            val location = object {}.javaClass.protectionDomain.codeSource?.location
            val isJar = location?.path?.endsWith(".jar") == true

            if (!isJar) {
                // Running from classpath/IDE without bundled bootstrap.
                launchGuiReflectively(args)
                return
            } else {
                val osName = System.getProperty("os.name")
                val osArch = System.getProperty("os.arch")
                val isSupportedOs = listOf("mac", "linux", "windows").any { osName.lowercase().contains(it) }
                val isSupportedArch = osArch.lowercase() in setOf("amd64", "x86_64", "aarch64", "arm64")
                if (!isSupportedOs || !isSupportedArch) {
                    Logger.error("Unsupported platform for the GUI: $osName / $osArch")
                    exitProcess(1)
                }

                // Suppress dock icon for launcher parent process on macOS.
                if (System.getProperty("os.name").startsWith("Mac")) {
                    System.setProperty("apple.awt.UIElement", "true")
                }
                SelfUpdater.cleanupUpdatesDirAsync()
                val progress = BootstrapProgressWindow()
                val downloadedJars = try {
                    BootstrapDownloader.downloadIfMissing(progress)
                } catch (_: Throwable) {
                    progress.close()
                    exitProcess(1)
                }
                progress.close()
                val javaHome = System.getProperty("java.home")
                val javaBin = File(javaHome, "bin/java").absolutePath
                val downloadedClassPath = downloadedJars.joinToString(File.pathSeparator) { it.absolutePath }
                val classPath = File(location.toURI()).absolutePath + File.pathSeparator + downloadedClassPath

                val processBuilder = ProcessBuilder(
                    javaBin,
                    "-cp",
                    classPath,
                    "app.morphe.MorpheLauncherKt",
                    "--internal-gui-subprocess",
                    *args
                )
                processBuilder.environment()[SelfUpdater.LAUNCHER_PID_ENV] = ProcessHandle.current().pid().toString()
                processBuilder.inheritIO()
                val process = processBuilder.start()
                process.waitFor()
                exitProcess(process.exitValue())
            }
        }
    } else {
        if (GraphicsEnvironment.isHeadless() && args.isEmpty()) {
            Logger.info("Running in Headless environment, falling back to CLI mode.")
        }

        try {
            SelfUpdater.cleanupUpdatesDir()
        } catch (_: Exception) {}
        try {
            WorkspaceManager.reapStaleWorkspaces()
        } catch (_: Exception) {}

        CommandLine(MainCommand)
            .execute(*args)
            .let(System::exit)
    }
}

private fun launchGuiReflectively(args: Array<String>) {
    Class.forName("app.morphe.gui.GuiMainKt")
        .getMethod("launchGui", Array<String>::class.java)
        .invoke(null, args)
}
