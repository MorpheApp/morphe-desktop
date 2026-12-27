/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.morphe.engine.SelfUpdater
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.util.Logger
import app.morphe.engine.workspace.WorkspaceManager
import app.morphe.gui.data.repository.ActiveMode
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.di.appModule
import app.morphe.gui.ui.components.LocalFrameWindowScope
import app.morphe.gui.ui.theme.baseColorScheme
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.X11UiScale
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.platform.unix.X11
import io.github.vinceglb.filekit.FileKit
import java.awt.Canvas
import java.awt.Color
import java.awt.Component
import java.awt.Container
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Taskbar
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import javax.swing.UIManager
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import org.koin.core.context.startKoin
import org.koin.core.logger.Level as KoinLevel
import org.koin.core.logger.Logger as KoinLogger
import org.koin.core.logger.MESSAGE

/** Main GUI entry point invoked reflectively by [app.morphe.main] in `MorpheLauncher`. */
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("unused")
fun launchGui(args: Array<String>) {
    Logger.init()
    SelfUpdater.cleanupUpdatesDirAsync()
    try {
        WorkspaceManager.reapStaleWorkspaces()
    } catch (_: Exception) {}

    // Initialize native file dialogs before use.
    FileKit.init(appId = "app.morphe.desktop")

    // Use native look and feel for Swing fallbacks.
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (_: Exception) {}

    // Warm up Koin singletons, config, and icons on the launcher thread before UI composition starts.
    val koin = startKoin {
        logger(KoinLoggerAdapter)
        modules(appModule)
    }.koin
    val patchSourceManager = koin.get<PatchSourceManager>()
    val [config, engineConfig] = runBlocking {
        patchSourceManager.initialize()
        koin.get<ConfigRepository>().loadConfig() to koin.get<EngineConfigRepository>().loadConfig()
    }
    applyLocale(config.language)
    val initialSimplifiedMode = when {
        args.contains("--quick") || args.contains("-q") -> true
        args.contains("--full") || args.contains("-f") -> false
        else -> config.useSimpleMode
    }
    // Set initial mode before HomeViewModel reads it (defaults to SIMPLE).
    patchSourceManager.setActiveMode(if (initialSimplifiedMode) ActiveMode.SIMPLE else ActiveMode.EXPERT)

    val appIcon = loadAppIcon()

    // OpenJDK only scales X11/XWayland windows by whole numbers, so apply the rest of the desktop scale here.
    var uiScale by mutableFloatStateOf(X11UiScale.extraScale() ?: 1f)
    X11UiScale.watch { uiScale = it }

    try {
        if (Taskbar.isTaskbarSupported()) {
            val stream = Thread.currentThread().contextClassLoader
                .getResourceAsStream("morphe_logo.png")
                ?: ClassLoader.getSystemResourceAsStream("morphe_logo.png")
            if (stream != null) {
                Taskbar.getTaskbar().iconImage =
                    ImageIO.read(stream)
            }
        }
    } catch (_: Exception) {
    }

    application {
    // Shutdown hook to kill ADB daemon if Morphe spawned it.
    remember {
        Runtime.getRuntime().addShutdownHook(Thread {
            try {
                runBlocking { DeviceMonitor.stopMonitoringAndKillIfOwned() }
            } catch (_: Exception) {}
        })
    }

    val normalSize = DpSize(1024.dp, 768.dp) * uiScale
    val windowState = rememberWindowState(
        placement = WindowPlacement.Maximized,
        size = if (X11UiScale.isX11) {
            // X11 only maximizes once mapped, so start at maximized bounds for initial layout.
            GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.run { DpSize(width.dp, height.dp) }
        } else {
            normalSize
        },
        position = WindowPosition(Alignment.Center)
    )
    var isReady by remember { mutableStateOf(false) }
    val background = Color(baseColorScheme(config.getThemePreference(), config.getThemeStyle()).surface.toArgb())

    SwingWindow(
        onCloseRequest = ::exitApplication,
        title = "Morphe",
        state = windowState,
        visible = isReady,
        icon = appIcon,
        init = {
            // Fills unpainted areas before Compose draws; X11 ignores background changes after creation.
            it.background = background
            it.contentPane.background = background
        }
    ) {
        remember { AppNotifier.attach(window) }

        // Minimum dimensions to preserve side-by-side layout readability.
        window.minimumSize = Dimension((900 * uiScale).roundToInt(), (500 * uiScale).roundToInt())

        // Configure transparent title bar for custom macOS rendering.
        remember {
            val isMac = System.getProperty("os.name")?.lowercase()?.contains("mac") == true
            if (isMac) {
                window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
                window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
                window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
            }
        }

        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalFrameWindowScope provides this,
            LocalDensity provides Density(density.density * uiScale, density.fontScale),
        ) {
            app(
                initialConfig = config,
                initialSimplifiedMode = initialSimplifiedMode,
                initialAutoStartAdb = engineConfig.autoStartAdb,
                onExitApplication = ::exitApplication,
                onReady = {
                    // Hidden windows skip Compose frames; force a few renders so layout/state settle before showing.
                    fun drawThenShow(frames: Int) {
                        SwingUtilities.invokeLater {
                            window.renderImmediately()
                            if (frames > 1) {
                                drawThenShow(frames - 1)
                            } else {
                                if (X11UiScale.isX11) prepareX11Window(window, normalSize, background)
                                isReady = true
                            }
                        }
                    }
                    drawThenShow(frames = 3)
                },
            )
        }
    }
    }
}

/**
 * Applies native X11 tweaks right before showing the window: sets the restore (un-maximized) bounds
 * to [normalSize], fills the canvas background with [background] to avoid a black flash, and sets
 * NorthWest bit gravity so X11 doesn't clear drawn pixels on resize.
 */
private fun prepareX11Window(window: ComposeWindow, normalSize: DpSize, background: Color) {
    try {
        val x11 = X11.INSTANCE
        val display = x11.XOpenDisplay(null) ?: return

        val scale = window.graphicsConfiguration.defaultTransform.scaleX
        val insets = window.insets
        val width = normalSize.width.value - insets.left - insets.right
        val height = normalSize.height.value - insets.top - insets.bottom
        x11.XMoveResizeWindow(
            display,
            X11.Window(Native.getWindowID(window)),
            ((window.x + (window.width - width) / 2) * scale).roundToInt(),
            ((window.y + (window.height - height) / 2) * scale).roundToInt(),
            (width * scale).roundToInt(),
            (height * scale).roundToInt(),
        )

        window.contentPane.findCanvas()?.let { canvas ->
            val attributes = X11.XSetWindowAttributes().apply {
                background_pixel = NativeLong(background.rgb.toLong())
                bit_gravity = X11.NorthWestGravity
            }
            x11.XChangeWindowAttributes(
                display,
                X11.Window(Native.getComponentID(canvas)),
                NativeLong((X11.CWBackPixel or X11.CWBitGravity).toLong()),
                attributes,
            )
        }

        x11.XCloseDisplay(display)
    } catch (_: Throwable) {
    }
}

private fun Component.findCanvas(): Canvas? =
    this as? Canvas ?: (this as? Container)?.components?.firstNotNullOfOrNull { it.findCanvas() }

private object KoinLoggerAdapter : KoinLogger(KoinLevel.INFO) {
    override fun display(level: KoinLevel, msg: MESSAGE) {
        val taggedMessage = "[Koin] $msg"
        when (level) {
            KoinLevel.ERROR -> Logger.error(taggedMessage)
            KoinLevel.WARNING -> Logger.warn(taggedMessage)
            KoinLevel.INFO -> Logger.info(taggedMessage)
            KoinLevel.DEBUG -> Logger.debug(taggedMessage)
            KoinLevel.NONE -> Unit
        }
    }
}

/** Loads application icon from bundled resources across class loaders. */
private fun loadAppIcon(): BitmapPainter? {
    val possiblePaths = listOf(
        "/morphe_logo.png",
        "morphe_logo.png",
        "/composeResources/app.morphe.morphe_cli.generated.resources/drawable/morphe_logo.png",
        "composeResources/app.morphe.morphe_cli.generated.resources/drawable/morphe_logo.png"
    )

    val classLoaders = listOf(
        { path: String -> object {}.javaClass.getResourceAsStream(path) },
        { path: String -> Thread.currentThread().contextClassLoader.getResourceAsStream(path) },
        { path: String -> ClassLoader.getSystemResourceAsStream(path) }
    )

    for (loader in classLoaders) {
        for (path in possiblePaths) {
            try {
                val stream = loader(path)
                if (stream != null) {
                    return stream.use {
                        BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap())
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
    return null
}
