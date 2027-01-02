/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.morphe.engine.PatchEngine
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.util.Logger
import app.morphe.gui.batch.BatchPatchCoordinator
import app.morphe.gui.data.model.AppConfig
import app.morphe.gui.data.model.MotionPreference
import app.morphe.gui.data.repository.ActiveMode
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.data.repository.isRtlLanguage
import app.morphe.gui.ui.components.CardFillHost
import app.morphe.gui.ui.components.ContentTranslation
import app.morphe.gui.ui.components.DownloadHelperTrustPrompt
import app.morphe.gui.ui.components.LocalFrameWindowScope
import app.morphe.gui.ui.components.LocalSettingsState
import app.morphe.gui.ui.components.MorpheToastHost
import app.morphe.gui.ui.components.MorpheToastState
import app.morphe.gui.ui.components.SettingsPage
import app.morphe.gui.ui.components.rememberSettingsStateHolder
import app.morphe.gui.ui.components.settings.SettingsSectionId
import app.morphe.gui.ui.screens.batch.BatchPatcherScreen
import app.morphe.gui.ui.screens.home.HomeScreen
import app.morphe.gui.ui.screens.patches.PatchSelectionScreen
import app.morphe.gui.ui.screens.patches.PatchesScreen
import app.morphe.gui.ui.screens.patching.PatchingScreen
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.ui.screens.patching.PatchingStatus
import app.morphe.gui.ui.screens.result.ResultScreen
import app.morphe.gui.ui.theme.Animations
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.LocalThemeState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.SeasonalEvent
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.gui.ui.theme.ThemeState
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.backgroundOver
import app.morphe.gui.ui.theme.backgrounds.AnimatedBackground
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.backgrounds.LocalParallaxState
import app.morphe.gui.ui.theme.backgrounds.RandomBackground
import app.morphe.gui.ui.theme.backgrounds.RandomBackgroundInterval
import app.morphe.gui.ui.theme.backgrounds.rememberParallaxState
import app.morphe.gui.ui.theme.screenScrim
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.SystemMotion
import app.morphe.gui.util.applyTitleBarTint
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object HomeScreenRoute

@Serializable
data class PatchesScreenRoute(
    val showChangelogOnly: Boolean = false,
)

@Serializable
data object PatchSelectionScreenRoute

@Serializable
data object PatchingScreenRoute

@Serializable
data class ResultScreenRoute(
    val outputPath: String,
    val isMount: Boolean = false,
    val patchDuration: String? = null,
)

/** Settings, opened at [section] (a [SettingsSectionId] name) when given. */
@Serializable
data class SettingsScreenRoute(val section: String? = null)

@Serializable
data object BatchPatcherScreenRoute

data class PatchSelectionParams(
    val apkPath: String,
    val apkName: String,
    val patchesFilePath: String,
    val packageName: String,
    val apkArchitectures: List<String> = emptyList(),
    val patchesFilePaths: List<String> = emptyList(),
    val patchSourceNames: List<String> = emptyList(),
    val initialSelectionByBundle: Map<String, Set<String>> = emptyMap(),
    val initialPatchOptions: Map<String, String> = emptyMap(),
    val apkVersion: String = "",
    val batchEditPackageName: String? = null,
    val initialUseMount: Boolean = false,
)

val LocalNavController = compositionLocalOf<NavHostController> {
    error("LocalNavController not provided")
}

fun <T : Any, R : Any> NavController.navigateComplex(route: R, data: T) {
    navigate(route)
    getBackStackEntry(route).savedStateHandle["args"] = data
}

fun <T : Any> NavBackStackEntry.getComplexArg(): T? = savedStateHandle["args"]

internal val systemDefaultLocale = Locale.getDefault()

internal fun applyLocale(language: String) {
    Locale.setDefault(
        if (language.isNotBlank() && language != "system") {
            Locale.forLanguageTag(language)
        } else {
            systemDefaultLocale
        }
    )
}

/** Mode state for switching between simple and expert mode. */
data class ModeState(
    val isSimple: Boolean,
    val onChange: (Boolean) -> Unit
)

val LocalModeState = staticCompositionLocalOf<ModeState> {
    error("No ModeState provided")
}

data class LanguageState(
    val current: String,
    val onChange: (String) -> Unit
)

val LocalLanguageState = staticCompositionLocalOf<LanguageState> {
    error("No LanguageState provided")
}

val LocalIsPatching = compositionLocalOf<State<Boolean>> {
    error("No LocalIsPatching provided")
}

val LocalExitApplication = staticCompositionLocalOf { {} }

val LocalBackgroundType = compositionLocalOf<MutableState<BackgroundType>> { 
    error("No background type provided") 
}

val LocalEnableParallax = compositionLocalOf<MutableState<Boolean>> {
    error("No LocalEnableParallax provided")
}

val LocalSeasonalEvent = compositionLocalOf<SeasonalEvent?> { null }

val LocalBackgroundSpeed = compositionLocalOf { mutableFloatStateOf(1f) }
val LocalPatchingCompleted = compositionLocalOf { mutableStateOf(false) }

val LocalCustomAccentColor = compositionLocalOf<MutableState<Int?>> {
    error("No LocalCustomAccentColor provided") 
}

val LocalSharpCorners = compositionLocalOf<MutableState<Boolean>> {
    error("No LocalSharpCorners provided")
}

val LocalDownloadMissingAppIcons = compositionLocalOf<MutableState<Boolean>> {
    error("No LocalDownloadMissingAppIcons provided")
}

val LocalShowMoreAppsCard = compositionLocalOf<MutableState<Boolean>> {
    error("No LocalShowMoreAppsCard provided")
}

val LocalShowGreetingPhrases = compositionLocalOf<MutableState<Boolean>> {
    error("No LocalShowGreetingPhrases provided")
}

/** Auto-start ADB preference state. */
data class AdbPreferenceState(
    val enabled: Boolean,
    val onChange: (Boolean) -> Unit,
)

val LocalAdbPreference = staticCompositionLocalOf<AdbPreferenceState> {
    error("No AdbPreferenceState provided")
}

@Composable
fun app(
    initialConfig: AppConfig,
    initialSimplifiedMode: Boolean,
    initialAutoStartAdb: Boolean,
    onExitApplication: () -> Unit = {},
    onReady: () -> Unit = {},
) {
    val configRepository: ConfigRepository = koinInject()
    val engineConfigRepository: EngineConfigRepository = koinInject()
    val patchSourceManager: PatchSourceManager = koinInject()
    val updateCheckRepository: UpdateCheckRepository = koinInject()
    val patchingSessionTracker: PatchingSessionTracker = koinInject()
    val batchPatchCoordinator: BatchPatchCoordinator = koinInject()
    val contentTranslation: ContentTranslation = koinInject()
    val appToastState: MorpheToastState = koinInject()
    remember(contentTranslation, initialConfig) { contentTranslation.initialize(initialConfig) }
    val patchingSession by patchingSessionTracker.state.collectAsState()
    val batchState by batchPatchCoordinator.state.collectAsState()
    val scope = rememberCoroutineScope()
    val enableParallaxState = remember { mutableStateOf(initialConfig.enableParallax) }
    val [parallaxState, parallaxMod] = rememberParallaxState(
        enableParallax = enableParallaxState.value,
        coroutineScope = scope
    )

    var themePreference by remember { mutableStateOf(initialConfig.getThemePreference()) }
    var themeStyle by remember { mutableStateOf(initialConfig.getThemeStyle()) }
    var isSimpleMode by remember { mutableStateOf(initialSimplifiedMode) }
    var appLanguage by remember { mutableStateOf(initialConfig.language) }
    var translationLanguage by remember { mutableStateOf(initialConfig.translationLanguage) }
    var autoStartAdb by remember { mutableStateOf(initialAutoStartAdb) }
    val backgroundTypeState = remember { mutableStateOf(initialConfig.getBackgroundType()) }
    val seasonalThemesState = remember { mutableStateOf(initialConfig.seasonalThemes) }
    // Evaluated once per launch so seasonal themes don't switch mid-session.
    val seasonalEvent = remember { SeasonalEvent.on() }
    val randomBackgroundIntervalState = remember { mutableStateOf(initialConfig.getRandomBackgroundInterval()) }
    val previousLaunchRandomBackground = initialConfig.getLastRandomBackground()
    var cardFills by remember { mutableStateOf(initialConfig.cardFills) }
    var globalCardFill by remember { mutableStateOf(initialConfig.globalCardFill) }
    val sharpCornersState = remember { mutableStateOf(initialConfig.useSharpCorners) }
    val outlinesState = remember { mutableStateOf(initialConfig.useOutlines) }
    val downloadMissingAppIconsState = remember { mutableStateOf(initialConfig.downloadMissingAppIcons) }
    val motionPreferenceState = remember { mutableStateOf(initialConfig.motionPreference) }
    val notificationPreferencesState = remember { mutableStateOf(initialConfig.notifications) }
    val systemReducedMotion by produceState(false) { value = SystemMotion.prefersReducedMotion() }
    val showMoreAppsCardState = remember { mutableStateOf(initialConfig.showMoreAppsCard) }
    val showGreetingPhrasesState = remember { mutableStateOf(initialConfig.showGreetingPhrases) }
    val backgroundSpeedState = remember { mutableFloatStateOf(1f) }
    val patchingCompletedState = remember { mutableStateOf(false) }
    val customAccentColorState = remember { mutableStateOf(initialConfig.customAccentColorArgb) }

    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            patchSourceManager.refreshBlocklist()
        }
        onReady()
    }

    val onThemeChange: (ThemePreference) -> Unit = { newTheme ->
        themePreference = newTheme
        scope.launch {
            configRepository.setThemePreference(newTheme)
            Logger.info("Theme changed to: ${newTheme.name}")
        }
    }

    val onThemeStyleChange: (ThemeStyle) -> Unit = { newStyle ->
        themeStyle = newStyle
        scope.launch {
            configRepository.setThemeStyle(newStyle)
            Logger.info("Theme style changed to: ${newStyle.name}")
        }
    }

    val onModeChange: (Boolean) -> Unit = { simple ->
        isSimpleMode = simple
        // Update active mode to prevent duplicate loads between view models.
        patchSourceManager.setActiveMode(
            if (simple) ActiveMode.SIMPLE else ActiveMode.EXPERT
        )
        scope.launch {
            configRepository.setUseSimpleMode(simple)
            Logger.info("Mode changed to: ${if (simple) "Simple" else "Expert"}")
        }
    }

    // Persist auto-start ADB preference and start/stop device monitoring.
    val onAutoStartAdbChange: (Boolean) -> Unit = { enabled ->
        autoStartAdb = enabled
        scope.launch {
            withContext(Dispatchers.IO) { engineConfigRepository.setAutoStartAdb(enabled) }
            if (enabled) {
                DeviceMonitor.startMonitoring()
            } else {
                DeviceMonitor.stopMonitoringAndKillIfOwned()
            }
            Logger.info("Auto-start ADB ${if (enabled) "enabled" else "disabled"}")
        }
    }

    val onLanguageChange: (String) -> Unit = { newLang ->
        appLanguage = newLang
        applyLocale(newLang)
        contentTranslation.onAppLanguageChanged(newLang)
    }

    val onTranslationLanguageChange: (String) -> Unit = { newLang ->
        translationLanguage = newLang
        contentTranslation.setTranslationLanguage(newLang)
    }

    val themeState = ThemeState(
        current = themePreference,
        onChange = onThemeChange,
        style = themeStyle,
        onStyleChange = onThemeStyleChange,
    )

    val modeState = ModeState(
        isSimple = isSimpleMode,
        onChange = onModeChange
    )

    val languageState = LanguageState(
        current = appLanguage,
        onChange = onLanguageChange
    )

    val adbPreferenceState = AdbPreferenceState(
        enabled = autoStartAdb,
        onChange = onAutoStartAdbChange
    )

    // Start DeviceMonitor if auto-start ADB is enabled.
    LaunchedEffect(autoStartAdb) {
        if (autoStartAdb) {
            DeviceMonitor.startMonitoring()
        }
    }
    // Cancel device monitoring on disposal.
    DisposableEffect(Unit) {
        onDispose {
            DeviceMonitor.stopMonitoring()
        }
    }

    val resolvedRandomBackground = if (backgroundTypeState.value == BackgroundType.RANDOM) {
        remember(randomBackgroundIntervalState.value, previousLaunchRandomBackground) {
            RandomBackground.resolve(
                interval = randomBackgroundIntervalState.value,
                previousLaunch = previousLaunchRandomBackground,
            )
        }
    } else {
        null
    }

    LaunchedEffect(backgroundTypeState.value, randomBackgroundIntervalState.value, resolvedRandomBackground) {
        if (backgroundTypeState.value == BackgroundType.RANDOM &&
            randomBackgroundIntervalState.value == RandomBackgroundInterval.ON_LAUNCH &&
            resolvedRandomBackground != null
        ) {
            configRepository.setLastRandomBackground(resolvedRandomBackground.name)
        }
    }

    val settingsState = rememberSettingsStateHolder(
        configRepository = configRepository,
        engineConfigRepository = engineConfigRepository,
        updateCheckRepository = updateCheckRepository,
        languageProvider = { appLanguage },
        onLanguageChange = onLanguageChange,
        translationLanguageProvider = { translationLanguage },
        onTranslationLanguageChange = onTranslationLanguageChange,
        themeStateProvider = { themeState },
        simpleModeProvider = { isSimpleMode },
        onSimpleModeChange = onModeChange,
        adbEnabledProvider = { autoStartAdb },
        onAdbEnabledChange = onAutoStartAdbChange,
        sharpCornersState = sharpCornersState,
        outlinesState = outlinesState,
        customAccentColorState = customAccentColorState,
        backgroundTypeState = backgroundTypeState,
        randomBackgroundIntervalState = randomBackgroundIntervalState,
        resolvedRandomBackgroundProvider = { resolvedRandomBackground },
        enableParallaxState = enableParallaxState,
        seasonalThemesState = seasonalThemesState,
        seasonalEvent = seasonalEvent,
        downloadMissingAppIconsState = downloadMissingAppIconsState,
        motionPreferenceState = motionPreferenceState,
        notificationPreferencesState = notificationPreferencesState,
        showMoreAppsCardState = showMoreAppsCardState,
        showGreetingPhrasesState = showGreetingPhrasesState,
    )
    LaunchedEffect(notificationPreferencesState.value) {
        AppNotifier.preferences = notificationPreferencesState.value
    }
    val isPatchingState = rememberUpdatedState(
        patchingSession.isInProgress || batchState?.isActive == true
    )

    val targetDirection = if (appLanguage.isRtlLanguage()) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides targetDirection) {
        MorpheTheme(
            themePreference = themePreference,
            themeStyle = themeStyle,
            customAccentColorArgb = customAccentColorState.value,
            useSharpCorners = sharpCornersState.value,
            useOutlines = outlinesState.value
        ) {
            CompositionLocalProvider(
                LocalThemeState provides themeState,
                LocalLanguageState provides languageState,
                LocalModeState provides modeState,
                LocalAdbPreference provides adbPreferenceState,
                LocalSettingsState provides settingsState,
                LocalIsPatching provides isPatchingState,
                LocalExitApplication provides onExitApplication,
                LocalBackgroundType provides backgroundTypeState,
                LocalEnableParallax provides enableParallaxState,
                LocalSeasonalEvent provides seasonalEvent.takeIf { seasonalThemesState.value },
                LocalParallaxState provides parallaxState,
                LocalCustomAccentColor provides customAccentColorState,
                LocalSharpCorners provides sharpCornersState,
                LocalDownloadMissingAppIcons provides downloadMissingAppIconsState,
                LocalReducedMotion provides when (motionPreferenceState.value) {
                    MotionPreference.SYSTEM -> systemReducedMotion
                    MotionPreference.FULL -> false
                    MotionPreference.REDUCED -> true
                },
                LocalShowMoreAppsCard provides showMoreAppsCardState,
                LocalShowGreetingPhrases provides showGreetingPhrasesState,
                LocalBackgroundSpeed provides backgroundSpeedState,
                LocalPatchingCompleted provides patchingCompletedState
            ) {
                CardFillHost(
                    fills = cardFills,
                    globalFill = globalCardFill,
                    onChange = { pkg, fill ->
                        cardFills = cardFills.toMutableMap().apply {
                            if (fill == null) remove(pkg) else put(pkg, fill)
                        }
                        scope.launch { configRepository.setCardFill(pkg, fill) }
                    },
                    onGlobalChange = { fill ->
                        globalCardFill = fill
                        scope.launch { configRepository.setGlobalCardFill(fill) }
                    },
                    onClearAll = {
                        cardFills = emptyMap()
                        scope.launch { configRepository.clearCardFills() }
                    },
                ) {
                    // Tint native OS title bar to match surface color.
                    val titleBarColor = MaterialTheme.colorScheme.surface
                    val frameScope = LocalFrameWindowScope.current
                    LaunchedEffect(titleBarColor, frameScope) {
                        frameScope?.window?.let { applyTitleBarTint(it, titleBarColor) }
                    }

                    // macOS draggable title bar band.
                    val isMac = remember {
                        System.getProperty("os.name")?.lowercase()?.contains("mac") == true
                    }

                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (isMac && frameScope != null) {
                                with(frameScope) {
                                    WindowDraggableArea {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(16.dp)
                                                .background(titleBarColor)
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth().weight(1f).then(parallaxMod)) {
                                AnimatedBackground(
                                    type = seasonalEvent.backgroundOver(backgroundTypeState.value, seasonalThemesState.value),
                                    resolvedType = resolvedRandomBackground,
                                    enableParallax = enableParallaxState.value,
                                    speedMultiplier = { backgroundSpeedState.floatValue },
                                    patchingCompleted = { patchingCompletedState.value }
                                )

                                val navController = rememberNavController()

                                CompositionLocalProvider(LocalNavController provides navController) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = HomeScreenRoute,
                                        enterTransition = { Animations.screenEnter },
                                        exitTransition = { Animations.screenExit },
                                        popEnterTransition = { Animations.screenEnter },
                                        popExitTransition = { Animations.screenExit }
                                    ) {
                                        composable<HomeScreenRoute> {
                                            HomeScreen()
                                        }
                                        composable<PatchesScreenRoute> { backStackEntry ->
                                            val route = backStackEntry.toRoute<PatchesScreenRoute>()
                                            PatchesScreen(showChangelogOnly = route.showChangelogOnly)
                                        }
                                        composable<PatchSelectionScreenRoute> { backStackEntry ->
                                            val params = backStackEntry.getComplexArg<PatchSelectionParams>()
                                            if (params != null) {
                                                PatchSelectionScreen(params = params)
                                            }
                                        }
                                        composable<PatchingScreenRoute> { backStackEntry ->
                                            val config = backStackEntry.getComplexArg<PatchEngine.Config>()
                                            if (config != null) {
                                                PatchingScreen(config = config)
                                            }
                                        }
                                        composable<ResultScreenRoute> { backStackEntry ->
                                            (val outputPath, val isMount, val patchDuration) = backStackEntry.toRoute<ResultScreenRoute>()
                                            ResultScreen(outputPath = outputPath, isMount = isMount, patchDuration = patchDuration)
                                        }
                                        composable<BatchPatcherScreenRoute> {
                                            BatchPatcherScreen()
                                        }
                                        composable<SettingsScreenRoute>(
                                            enterTransition = { Animations.pushEnter },
                                            exitTransition = { Animations.pushExit },
                                            popEnterTransition = { Animations.pushEnter },
                                            popExitTransition = { Animations.pushExit }
                                        ) { backStackEntry ->
                                            val route = backStackEntry.toRoute<SettingsScreenRoute>()
                                            SettingsPage(
                                                initialSection = route.section?.let { name -> SettingsSectionId.entries.firstOrNull { it.name == name } },
                                                showBackHeader = true,
                                                onBack = {
                                                    val cameFromPatching = navController.previousBackStackEntry
                                                        ?.destination
                                                        ?.hasRoute<PatchingScreenRoute>() == true
                                                    (val runId, val status, val completedOutput = outputPath, val isMount, val hasAutoNavigated) =
                                                        patchingSessionTracker.state.value
                                                    when {
                                                        cameFromPatching &&
                                                            status == PatchingStatus.COMPLETED &&
                                                            !hasAutoNavigated &&
                                                            completedOutput != null -> {
                                                            patchingSessionTracker.markAutoNavigated(runId)
                                                            navController.navigate(
                                                                ResultScreenRoute(
                                                                    outputPath = completedOutput,
                                                                    isMount = isMount,
                                                                )
                                                            ) {
                                                                popUpTo<HomeScreenRoute> { inclusive = false }
                                                            }
                                                        }
                                                        cameFromPatching &&
                                                            (status == PatchingStatus.FAILED ||
                                                                status == PatchingStatus.CANCELLED) &&
                                                            !hasAutoNavigated -> {
                                                            patchingSessionTracker.markAutoNavigated(runId)
                                                            navController.popBackStack()
                                                        }
                                                        else -> navController.popBackStack()
                                                    }
                                                },
                                                modifier = Modifier.background(screenScrim),
                                            )
                                        }
                                    }
                                    DownloadHelperTrustPrompt()
                                    MorpheToastHost(
                                        state = appToastState,
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
