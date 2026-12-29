/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.morphe.engine.SaveOriginalApk
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.config.ForeignKeyAction
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.model.MotionPreference
import app.morphe.gui.data.model.NotificationPreferences
import app.morphe.gui.data.model.UpdateChannelPreference
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.ui.theme.SeasonalEvent
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.gui.ui.theme.ThemeState
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.backgrounds.RandomBackgroundInterval
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ACCENT_SAVE_DEBOUNCE = 400.milliseconds

val LocalSettingsState = compositionLocalOf<SettingsStateHolder> {
    error("No LocalSettingsState provided")
}

@Stable
class SettingsStateHolder(
    private val configRepository: ConfigRepository,
    private val engineConfigRepository: EngineConfigRepository,
    private val updateCheckRepository: UpdateCheckRepository,
    private val scope: CoroutineScope,
    private val languageProvider: () -> String,
    private val onLanguageChange: (String) -> Unit,
    private val translationLanguageProvider: () -> String,
    private val onTranslationLanguageChange: (String) -> Unit,
    private val themeStateProvider: () -> ThemeState,
    private val simpleModeProvider: () -> Boolean,
    private val onSimpleModeChange: (Boolean) -> Unit,
    private val adbEnabledProvider: () -> Boolean,
    private val onAdbEnabledChange: (Boolean) -> Unit,
    private val sharpCornersState: MutableState<Boolean>,
    private val outlinesState: MutableState<Boolean>,
    private val customAccentColorState: MutableState<Int?>,
    private val backgroundTypeState: MutableState<BackgroundType>,
    private val randomBackgroundIntervalState: MutableState<RandomBackgroundInterval>,
    private val resolvedRandomBackgroundProvider: () -> BackgroundType?,
    private val enableParallaxState: MutableState<Boolean>,
    private val seasonalThemesState: MutableState<Boolean>,
    val seasonalEvent: SeasonalEvent?,
    private val downloadMissingAppIconsState: MutableState<Boolean>,
    private val motionPreferenceState: MutableState<MotionPreference>,
    private val notificationPreferencesState: MutableState<NotificationPreferences>,
    private val showMoreAppsCardState: MutableState<Boolean>,
    private val showGreetingPhrasesState: MutableState<Boolean>,
) {
    var engineConfig by mutableStateOf(EngineConfig())
        internal set

    var updateChannelPreference by mutableStateOf(
        if (AppConstants.IS_DEV_BUILD) UpdateChannelPreference.DEV else UpdateChannelPreference.STABLE,
    )
        internal set

    var updateChannelRefreshTick by mutableIntStateOf(0)
        private set

    private var accentSaveJob: Job? = null

    val language: String get() = languageProvider()
    val translationLanguage: String get() = translationLanguageProvider()
    val themeState: ThemeState get() = themeStateProvider()
    val useExpertMode: Boolean get() = !simpleModeProvider()
    val autoStartAdb: Boolean get() = adbEnabledProvider()
    val sharpCorners: Boolean get() = sharpCornersState.value
    val outlines: Boolean get() = outlinesState.value
    val customAccentColorArgb: Int? get() = customAccentColorState.value
    val backgroundType: BackgroundType get() = backgroundTypeState.value
    val randomBackgroundInterval: RandomBackgroundInterval get() = randomBackgroundIntervalState.value
    val resolvedRandomBackground: BackgroundType? get() = resolvedRandomBackgroundProvider()
    val enableParallax: Boolean get() = enableParallaxState.value
    val seasonalThemes: Boolean get() = seasonalThemesState.value
    val downloadMissingAppIcons: Boolean get() = downloadMissingAppIconsState.value
    val motionPreference: MotionPreference get() = motionPreferenceState.value
    val notifications: NotificationPreferences get() = notificationPreferencesState.value
    val showMoreAppsCard: Boolean get() = showMoreAppsCardState.value
    val showGreetingPhrases: Boolean get() = showGreetingPhrasesState.value

    fun setLanguage(code: String) {
        onLanguageChange(code)
        scope.launch { configRepository.setLanguage(code) }
    }

    fun setTranslationLanguage(code: String) {
        onTranslationLanguageChange(code)
    }

    fun setThemePreference(preference: ThemePreference) {
        themeStateProvider().onChange(preference)
    }

    fun setThemeStyle(style: ThemeStyle) {
        themeStateProvider().onStyleChange(style)
    }

    fun setSharpCorners(enabled: Boolean) {
        sharpCornersState.value = enabled
        scope.launch { configRepository.setUseSharpCorners(enabled) }
    }

    fun setOutlines(enabled: Boolean) {
        outlinesState.value = enabled
        scope.launch { configRepository.setUseOutlines(enabled) }
    }

    fun setCustomAccentColor(argb: Int?) {
        customAccentColorState.value = argb
        // The color picker calls this on every drag tick, so only save once the color settles.
        accentSaveJob?.cancel()
        accentSaveJob = scope.launch {
            delay(ACCENT_SAVE_DEBOUNCE)
            configRepository.setCustomAccentColorArgb(argb)
        }
    }

    fun setBackgroundType(type: BackgroundType) {
        backgroundTypeState.value = type
        scope.launch { configRepository.setBackgroundType(type.name) }
    }

    fun setRandomBackgroundInterval(interval: RandomBackgroundInterval) {
        randomBackgroundIntervalState.value = interval
        scope.launch { configRepository.setRandomBackgroundInterval(interval) }
    }

    fun setEnableParallax(enabled: Boolean) {
        enableParallaxState.value = enabled
        scope.launch { configRepository.setEnableParallax(enabled) }
    }

    fun setSeasonalThemes(enabled: Boolean) {
        seasonalThemesState.value = enabled
        scope.launch { configRepository.setSeasonalThemes(enabled) }
    }

    fun setDownloadMissingAppIcons(enabled: Boolean) {
        downloadMissingAppIconsState.value = enabled
        scope.launch { configRepository.setDownloadMissingAppIcons(enabled) }
    }

    fun setMotionPreference(preference: MotionPreference) {
        motionPreferenceState.value = preference
        scope.launch { configRepository.setMotionPreference(preference) }
    }

    fun updateNotifications(update: (NotificationPreferences) -> NotificationPreferences) {
        val updated = update(notificationPreferencesState.value)
        notificationPreferencesState.value = updated
        scope.launch { configRepository.setNotificationPreferences(updated) }
    }

    fun setOutputFileNamePattern(pattern: String) {
        engineConfig = engineConfig.copy(outputFileNamePattern = pattern)
        scope.launch { engineConfigRepository.setOutputFileNamePattern(pattern) }
    }

    fun setOutputFolderPerApp(enabled: Boolean) {
        engineConfig = engineConfig.copy(outputFolderPerApp = enabled)
        scope.launch { engineConfigRepository.setOutputFolderPerApp(enabled) }
    }

    fun setDeleteApkAfterInstall(mode: DeleteApkAfterInstall) {
        engineConfig = engineConfig.copy(deleteApkAfterInstall = mode)
        scope.launch { engineConfigRepository.setDeleteApkAfterInstall(mode) }
    }

    fun setForeignKeyAction(action: ForeignKeyAction) {
        engineConfig = engineConfig.copy(foreignKeyAction = action)
        scope.launch { engineConfigRepository.setForeignKeyAction(action) }
    }

    fun setShowMoreAppsCard(enabled: Boolean) {
        showMoreAppsCardState.value = enabled
        scope.launch { configRepository.setShowMoreAppsCard(enabled) }
    }

    fun setShowGreetingPhrases(enabled: Boolean) {
        showGreetingPhrasesState.value = enabled
        scope.launch { configRepository.setShowGreetingPhrases(enabled) }
    }

    fun resetAppearance() {
        setThemePreference(ThemePreference.SYSTEM)
        setThemeStyle(ThemeStyle.MORPHE)
        setCustomAccentColor(null)
        setSharpCorners(false)
        setOutlines(true)
        setBackgroundType(BackgroundType.CIRCLES)
        setRandomBackgroundInterval(RandomBackgroundInterval.DEFAULT)
        setEnableParallax(true)
        setSeasonalThemes(true)
        setMotionPreference(MotionPreference.SYSTEM)
        setShowMoreAppsCard(true)
        setShowGreetingPhrases(true)
    }

    fun setExpertMode(enabled: Boolean) {
        onSimpleModeChange(!enabled)
    }

    fun setAutoStartAdb(enabled: Boolean) {
        onAdbEnabledChange(enabled)
        scope.launch { engineConfigRepository.setAutoStartAdb(enabled) }
    }

    fun setAutoInstallAfterPatching(enabled: Boolean) {
        engineConfig = engineConfig.copy(autoInstallAfterPatching = enabled)
        scope.launch { engineConfigRepository.setAutoInstallAfterPatching(enabled) }
    }

    fun setAutoCleanupTempFiles(enabled: Boolean) {
        engineConfig = engineConfig.copy(autoCleanupTempFiles = enabled)
        scope.launch { engineConfigRepository.setAutoCleanupTempFiles(enabled) }
    }

    fun setSaveOriginalApkMode(mode: SaveOriginalApk?) {
        engineConfig = engineConfig.copy(saveOriginalApks = mode != null, moveOriginalApks = mode == SaveOriginalApk.MOVE)
        scope.launch { engineConfigRepository.setSaveOriginalApkMode(mode) }
    }

    fun setUpdateChannel(pref: UpdateChannelPreference) {
        updateChannelPreference = pref
        scope.launch {
            configRepository.setUpdateChannelPreference(pref)
            updateCheckRepository.clearCache()
            updateChannelRefreshTick++
        }
    }

    fun setKeepArchitectures(keep: Set<String>) {
        engineConfig = engineConfig.copy(keepArchitectures = keep)
        scope.launch { engineConfigRepository.setKeepArchitectures(keep) }
    }

    fun setAutoRouteLinks(enabled: Boolean) {
        engineConfig = engineConfig.copy(autoRouteLinksAfterInstall = enabled)
        scope.launch { engineConfigRepository.setAutoRouteLinksAfterInstall(enabled) }
    }

    fun setDisableStockLinks(enabled: Boolean) {
        engineConfig = engineConfig.copy(disableStockLinksAfterInstall = enabled)
        scope.launch { engineConfigRepository.setDisableStockLinksAfterInstall(enabled) }
    }

    fun setDeveloperOptions(enabled: Boolean) {
        engineConfig = engineConfig.copy(developerOptions = enabled)
        scope.launch { engineConfigRepository.setDeveloperOptions(enabled) }
    }

    fun setValidateFingerprints(enabled: Boolean) {
        engineConfig = engineConfig.copy(validateFingerprints = enabled)
        scope.launch { engineConfigRepository.setValidateFingerprints(enabled) }
    }

    fun setVerifyWithSdk(enabled: Boolean) {
        engineConfig = engineConfig.copy(verifyWithSdk = enabled)
        scope.launch { engineConfigRepository.setVerifyWithSdk(enabled) }
    }

    fun setCustomAndroidSdkPath(path: String?) {
        scope.launch { engineConfigRepository.setCustomAndroidSdkPath(path) }
    }

    fun setDefaultOutputDirectory(path: String?) {
        scope.launch { engineConfigRepository.setDefaultOutputDirectory(path) }
    }

    fun setKeystorePath(path: String?) {
        scope.launch { engineConfigRepository.setKeystorePath(path) }
    }

    fun resetKeystore() {
        scope.launch { engineConfigRepository.resetKeystore() }
    }

    fun setKeystoreDetails(path: String?, password: String?, alias: String, entryPassword: String) {
        scope.launch { engineConfigRepository.setKeystoreDetails(path, password, alias, entryPassword) }
    }
}

@Composable
fun rememberSettingsStateHolder(
    configRepository: ConfigRepository,
    engineConfigRepository: EngineConfigRepository,
    updateCheckRepository: UpdateCheckRepository,
    languageProvider: () -> String,
    onLanguageChange: (String) -> Unit,
    translationLanguageProvider: () -> String,
    onTranslationLanguageChange: (String) -> Unit,
    themeStateProvider: () -> ThemeState,
    simpleModeProvider: () -> Boolean,
    onSimpleModeChange: (Boolean) -> Unit,
    adbEnabledProvider: () -> Boolean,
    onAdbEnabledChange: (Boolean) -> Unit,
    sharpCornersState: MutableState<Boolean>,
    outlinesState: MutableState<Boolean>,
    customAccentColorState: MutableState<Int?>,
    backgroundTypeState: MutableState<BackgroundType>,
    randomBackgroundIntervalState: MutableState<RandomBackgroundInterval>,
    resolvedRandomBackgroundProvider: () -> BackgroundType?,
    enableParallaxState: MutableState<Boolean>,
    seasonalThemesState: MutableState<Boolean>,
    seasonalEvent: SeasonalEvent?,
    downloadMissingAppIconsState: MutableState<Boolean>,
    motionPreferenceState: MutableState<MotionPreference>,
    notificationPreferencesState: MutableState<NotificationPreferences>,
    showMoreAppsCardState: MutableState<Boolean>,
    showGreetingPhrasesState: MutableState<Boolean>,
): SettingsStateHolder {
    val scope = rememberCoroutineScope()
    val currentLanguageState = rememberUpdatedState(languageProvider())
    val currentOnLanguageChange by rememberUpdatedState(onLanguageChange)
    val currentTranslationLanguageState = rememberUpdatedState(translationLanguageProvider())
    val currentOnTranslationLanguageChange by rememberUpdatedState(onTranslationLanguageChange)
    val currentThemeState = rememberUpdatedState(themeStateProvider())
    val currentSimpleModeState = rememberUpdatedState(simpleModeProvider())
    val currentOnSimpleModeChange by rememberUpdatedState(onSimpleModeChange)
    val currentAdbEnabledState = rememberUpdatedState(adbEnabledProvider())
    val currentOnAdbEnabledChange by rememberUpdatedState(onAdbEnabledChange)
    val currentResolvedRandomBackground = rememberUpdatedState(resolvedRandomBackgroundProvider())

    val holder = remember(
        configRepository,
        engineConfigRepository,
        updateCheckRepository,
    ) {
        SettingsStateHolder(
            configRepository = configRepository,
            engineConfigRepository = engineConfigRepository,
            updateCheckRepository = updateCheckRepository,
            scope = scope,
            languageProvider = { currentLanguageState.value },
            onLanguageChange = { currentOnLanguageChange(it) },
            translationLanguageProvider = { currentTranslationLanguageState.value },
            onTranslationLanguageChange = { currentOnTranslationLanguageChange(it) },
            themeStateProvider = { currentThemeState.value },
            simpleModeProvider = { currentSimpleModeState.value },
            onSimpleModeChange = { currentOnSimpleModeChange(it) },
            adbEnabledProvider = { currentAdbEnabledState.value },
            onAdbEnabledChange = { currentOnAdbEnabledChange(it) },
            sharpCornersState = sharpCornersState,
            outlinesState = outlinesState,
            customAccentColorState = customAccentColorState,
            backgroundTypeState = backgroundTypeState,
            randomBackgroundIntervalState = randomBackgroundIntervalState,
            resolvedRandomBackgroundProvider = { currentResolvedRandomBackground.value },
            enableParallaxState = enableParallaxState,
            seasonalThemesState = seasonalThemesState,
            seasonalEvent = seasonalEvent,
            downloadMissingAppIconsState = downloadMissingAppIconsState,
            motionPreferenceState = motionPreferenceState,
            notificationPreferencesState = notificationPreferencesState,
            showMoreAppsCardState = showMoreAppsCardState,
            showGreetingPhrasesState = showGreetingPhrasesState,
        )
    }

    LaunchedEffect(engineConfigRepository, configRepository) {
        holder.engineConfig = engineConfigRepository.loadConfig()
        holder.updateChannelPreference =
            configRepository.getOrInitUpdateChannelPreference(AppConstants.APP_VERSION)
    }

    LaunchedEffect(engineConfigRepository) {
        engineConfigRepository.configFlow.collect { updated ->
            if (updated != null) {
                holder.engineConfig = updated
            }
        }
    }

    return holder
}
