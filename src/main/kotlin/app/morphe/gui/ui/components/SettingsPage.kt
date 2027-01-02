/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.engine.AppUpdateCheck
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.LocalLanguageState
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.ui.components.settings.AdvancedSettings
import app.morphe.gui.ui.components.settings.AppearanceSettings
import app.morphe.gui.ui.components.settings.LocalSettingsHealth
import app.morphe.gui.ui.components.settings.LocalSettingsPageState
import app.morphe.gui.ui.components.settings.LocalSettingsSearchQuery
import app.morphe.gui.ui.components.settings.SettingsCategory
import app.morphe.gui.ui.components.settings.SettingsCategoryHeader
import app.morphe.gui.ui.components.settings.SettingsLivePreview
import app.morphe.gui.ui.components.settings.SettingsLockBanner
import app.morphe.gui.ui.components.settings.SettingsNextPatch
import app.morphe.gui.ui.components.settings.SettingsPageState
import app.morphe.gui.ui.components.settings.SettingsSearchField
import app.morphe.gui.ui.components.settings.SettingsSectionId
import app.morphe.gui.ui.components.settings.SettingsSidebar
import app.morphe.gui.ui.components.settings.SettingsStatus
import app.morphe.gui.ui.components.settings.SettingsStoragePage
import app.morphe.gui.ui.components.settings.SettingsStoragePreview
import app.morphe.gui.ui.components.settings.SettingsStorageState
import app.morphe.gui.ui.components.settings.SystemSettings
import app.morphe.gui.ui.components.settings.rememberSettingsCardBorderColor
import app.morphe.gui.ui.components.settings.rememberSettingsHealth
import app.morphe.gui.ui.components.settings.rememberSettingsPageState
import app.morphe.gui.ui.components.settings.rememberSettingsStorageState
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.SimpleTopBar
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.ui.theme.Animations
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.util.DeviceMonitor
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class SettingsSubView { NONE, LANGUAGE, TRANSLATION_LANGUAGE, ABOUT, CHANGELOG, LICENSES, STORAGE }

private enum class SettingsLayout(val contentPadding: Dp) {
    WIDE(24.dp),
    MEDIUM(24.dp),
    NARROW(16.dp),
}

private val WideBreakpoint = 1180.dp
private val NarrowBreakpoint = 820.dp
private val PanelWidth = 300.dp
private val PanelHorizontalPadding = 20.dp
private val PanelVerticalPadding = 24.dp

@Composable
fun SettingsPage(
    initialSection: SettingsSectionId? = null,
    showBackHeader: Boolean = false,
    onBack: () -> Unit = {},
    openChangelogToken: Int = 0,
    onChangelogVisibleChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettingsState.current
    val isPatching by LocalIsPatching.current
    val currentLanguage = LocalLanguageState.current.current
    val page = rememberSettingsPageState(
        when {
            openChangelogToken > 0 -> SettingsCategory.SYSTEM
            initialSection != null -> initialSection.category
            else -> SettingsCategory.APPEARANCE
        },
    )
    var subView by remember {
        mutableStateOf(if (openChangelogToken > 0) SettingsSubView.CHANGELOG else SettingsSubView.NONE)
    }
    val health = rememberSettingsHealth(settings)
    val storage = rememberSettingsStorageState()
    val status = rememberSettingsStatus(settings, storage)
    (val appName, val progress) = koinInject<PatchingSessionTracker>().state.collectAsState().value
    val mainPage = remember {
        movableContentOf { layout: SettingsLayout, update: AppUpdateCheck?, language: String, lockExpertMode: Boolean ->
            key(language) {
                SettingsSubViewContent(
                    target = SettingsSubView.NONE,
                    page = page,
                    layout = layout,
                    storage = storage,
                    update = update,
                    lockExpertMode = lockExpertMode,
                    onOpen = { subView = it },
                )
            }
        }
    }
    var mainPageBuilt by remember { mutableStateOf(subView == SettingsSubView.NONE) }

    LaunchedEffect(openChangelogToken) {
        if (openChangelogToken > 0) {
            page.query = ""
            page.category = SettingsCategory.SYSTEM
            subView = SettingsSubView.CHANGELOG
        }
    }
    LaunchedEffect(initialSection) {
        if (initialSection != null && openChangelogToken == 0) page.jumpTo(initialSection)
    }
    LaunchedEffect(page) {
        snapshotFlow { page.navigations }.drop(1).collect { subView = SettingsSubView.NONE }
    }
    LaunchedEffect(page.isSearching) {
        if (page.isSearching) subView = SettingsSubView.NONE
        page.scroll.scrollTo(0)
    }
    LaunchedEffect(subView) {
        onChangelogVisibleChange(subView == SettingsSubView.CHANGELOG)
        if (subView == SettingsSubView.STORAGE) storage.refresh()
    }
    DisposableEffect(Unit) {
        onDispose { onChangelogVisibleChange(false) }
    }

    fun back() {
        if (subView != SettingsSubView.NONE) subView = SettingsSubView.NONE else onBack()
    }

    CompositionLocalProvider(
        LocalSettingsPageState provides page,
        LocalSettingsHealth provides health,
    ) {
        Column(
            modifier = modifier.fillMaxSize(),
        ) {
            if (showBackHeader) {
                key(currentLanguage) {
                    SimpleTopBar(
                        title = stringResource(Res.string.settings_dialog_title),
                        onBack = ::back,
                        showSettingsButton = false,
                    )
                }
            }
            if (isPatching) {
                SettingsLockBanner(
                    appName = appName,
                    progress = progress,
                    onViewProgress = if (showBackHeader) onBack else null,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val layout = when {
                    maxWidth >= WideBreakpoint -> SettingsLayout.WIDE
                    maxWidth >= NarrowBreakpoint -> SettingsLayout.MEDIUM
                    else -> SettingsLayout.NARROW
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    if (layout != SettingsLayout.NARROW) {
                        key(currentLanguage) {
                            SettingsSidebar(
                                state = page,
                                health = health,
                                status = status,
                                storage = storage,
                                onOpenStorage = { subView = SettingsSubView.STORAGE },
                            )
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(rememberSettingsCardBorderColor().copy(alpha = 0.5f)))
                    }

                    val transition = updateTransition(subView, label = "settingsSubView")
                    val mainPageInTransition =
                        transition.currentState == SettingsSubView.NONE || transition.targetState == SettingsSubView.NONE
                    if (mainPageInTransition) SideEffect { mainPageBuilt = true }
                    transition.AnimatedContent(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        transitionSpec = {
                            val exit = if (initialState == SettingsSubView.NONE) {
                                Animations.fadeOut + ExitTransition.KeepUntilTransitionsFinished
                            } else {
                                Animations.fadeOut
                            }
                            fadeIn(tween(Defaults.SCREEN_ENTER_DURATION, easing = LinearOutSlowInEasing)) togetherWith exit
                        },
                    ) { target ->
                        if (target == SettingsSubView.NONE) {
                            if (mainPageInTransition) mainPage(layout, status.update, currentLanguage, showBackHeader)
                        } else {
                            SettingsSubViewContent(
                                target = target,
                                page = page,
                                layout = layout,
                                storage = storage,
                                update = status.update,
                                lockExpertMode = showBackHeader,
                                onOpen = { subView = it },
                                entered = transition.currentState == target,
                            )
                        }
                    }
                    if (!mainPageInTransition && mainPageBuilt) {
                        Box(Modifier.layout { _, _ -> layout(0, 0) {} }) {
                            mainPage(layout, status.update, currentLanguage, showBackHeader)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSubViewContent(
    target: SettingsSubView,
    page: SettingsPageState,
    layout: SettingsLayout,
    storage: SettingsStorageState,
    update: AppUpdateCheck?,
    lockExpertMode: Boolean,
    onOpen: (SettingsSubView) -> Unit,
    entered: Boolean = true,
) {
    val settings = LocalSettingsState.current
    val padding = PaddingValues(horizontal = layout.contentPadding)
    val close = { onOpen(SettingsSubView.NONE) }
    when (target) {
        SettingsSubView.LANGUAGE -> SubViewBox {
            LanguagePane(
                currentLanguageCode = LocalLanguageState.current.current,
                onLanguageSelected = { code ->
                    settings.setLanguage(code)
                    close()
                },
                onBack = close,
                modifier = Modifier.fillMaxSize(),
                horizontalPadding = padding,
                entered = entered,
            )
        }
        SettingsSubView.TRANSLATION_LANGUAGE -> SubViewBox {
            LanguagePane(
                currentLanguageCode = settings.translationLanguage,
                onLanguageSelected = { code ->
                    settings.setTranslationLanguage(code)
                    close()
                },
                onBack = close,
                mode = LanguagePickerMode.TRANSLATION_LANGUAGE,
                displayLanguageCode = LocalLanguageState.current.current,
                modifier = Modifier.fillMaxSize(),
                horizontalPadding = padding,
                entered = entered,
            )
        }
        SettingsSubView.ABOUT -> SubViewBox {
            AboutPane(onBack = close, modifier = Modifier.fillMaxSize(), horizontalPadding = padding)
        }
        SettingsSubView.CHANGELOG -> SubViewBox {
            ChangelogPane(onBack = close, modifier = Modifier.fillMaxSize(), horizontalPadding = padding)
        }
        SettingsSubView.LICENSES -> SubViewBox {
            LicensesPane(onBack = close, modifier = Modifier.fillMaxSize(), horizontalPadding = padding)
        }
        SettingsSubView.STORAGE -> SettingsScrollArea(page = null, layout = layout) {
            SettingsStoragePage(storage = storage, onBack = close)
        }
        SettingsSubView.NONE -> Row(Modifier.fillMaxSize()) {
            var narrowNavHeightPx by remember { mutableIntStateOf(0) }
            val density = LocalDensity.current
            SettingsScrollArea(page = page, layout = layout, modifier = Modifier.weight(1f)) { viewportHeight ->
                if (layout == SettingsLayout.NARROW) {
                    NarrowNavigation(
                        page = page,
                        modifier = Modifier.onSizeChanged { narrowNavHeightPx = it.height },
                    )
                }
                val narrowNavHeight = if (layout == SettingsLayout.NARROW) {
                    with(density) { narrowNavHeightPx.toDp() }
                } else {
                    0.dp
                }
                SettingsBody(
                    page = page,
                    storage = storage,
                    update = update,
                    lockExpertMode = lockExpertMode,
                    emptyAreaMinHeight = (viewportHeight - 24.dp - narrowNavHeight).coerceAtLeast(0.dp),
                    onOpen = onOpen,
                )
            }
            if (layout == SettingsLayout.WIDE && !page.isSearching) {
                SettingsSidePanel {
                    when (page.category) {
                        SettingsCategory.APPEARANCE -> SettingsLivePreview()
                        SettingsCategory.ADVANCED -> SettingsNextPatch()
                        SettingsCategory.SYSTEM -> SettingsStoragePreview(
                            storage = storage,
                            health = LocalSettingsHealth.current,
                            onOpenStorage = { onOpen(SettingsSubView.STORAGE) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSidePanel(content: @Composable () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .width(PanelWidth + PanelHorizontalPadding * 2)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = PanelHorizontalPadding, vertical = PanelVerticalPadding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.width(PanelWidth)) { content() }
        }
    }
}

@Composable
private fun SettingsBody(
    page: SettingsPageState,
    storage: SettingsStorageState,
    update: AppUpdateCheck?,
    lockExpertMode: Boolean,
    emptyAreaMinHeight: Dp,
    onOpen: (SettingsSubView) -> Unit,
) {
    val settings = LocalSettingsState.current

    @Composable
    fun category(category: SettingsCategory) {
        when (category) {
            SettingsCategory.APPEARANCE -> AppearanceSettings(
                settings = settings,
                onOpenLanguage = { onOpen(SettingsSubView.LANGUAGE) },
                onOpenTranslationLanguage = { onOpen(SettingsSubView.TRANSLATION_LANGUAGE) },
            )
            SettingsCategory.ADVANCED -> AdvancedSettings(
                settings = settings,
                lockExpertMode = lockExpertMode,
            )
            SettingsCategory.SYSTEM -> SystemSettings(
                settings = settings,
                storage = storage,
                update = update,
                onOpenAbout = { onOpen(SettingsSubView.ABOUT) },
                onOpenChangelog = { onOpen(SettingsSubView.CHANGELOG) },
                onOpenLicenses = { onOpen(SettingsSubView.LICENSES) },
                onOpenStorage = { onOpen(SettingsSubView.STORAGE) },
            )
        }
    }

    if (page.isSearching) {
        val hits = page.searchHits
        if (hits.isNotEmpty()) {
            Text(
                text = pluralStringResource(Res.plurals.settings_search_results, hits.size, hits.size, page.query.trim()),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 28.dp),
            )
        }
        CompositionLocalProvider(LocalSettingsSearchQuery provides page.query.trim()) {
            SettingsCategory.entries.forEach { category(it) }
        }
        if (hits.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = emptyAreaMinHeight),
                contentAlignment = Alignment.Center,
            ) {
                MorpheSearchEmptyState(
                    subtitle = stringResource(Res.string.settings_search_no_results_for, page.query.trim()),
                )
            }
        }
    } else {
        SettingsCategoryHeader(
            category = page.category,
            trailing = if (page.category == SettingsCategory.APPEARANCE &&
                SettingsCategory.APPEARANCE.sections.any(page::isChanged)
            ) {
                {
                    MorpheButton(
                        label = stringResource(Res.string.settings_reset_appearance),
                        icon = MorpheIcons.Undo,
                        variant = MorpheButtonVariant.GHOST,
                        size = MorpheButtonSize.COMPACT,
                        onClick = settings::resetAppearance,
                    )
                }
            } else {
                null
            },
        )
        category(page.category)
    }
}

@Composable
private fun NarrowNavigation(page: SettingsPageState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSearchField(page)
        MorpheSegmentedControl(
            segments = SettingsCategory.entries.map { MorpheSegment(it, stringResource(it.titleRes)) },
            selected = page.category,
            onSelect = page::open,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SettingsScrollArea(
    page: SettingsPageState?,
    layout: SettingsLayout,
    modifier: Modifier = Modifier,
    content: @Composable (viewportHeight: Dp) -> Unit,
) {
    val scroll = page?.scroll ?: rememberScrollState()
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        val viewportHeight = maxHeight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = layout.contentPadding, end = layout.contentPadding, top = 24.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPlaced { coordinates -> page?.content = coordinates },
            ) {
                content(viewportHeight)
            }
        }
        VerticalScrollbar(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(end = 6.dp, top = 8.dp, bottom = 8.dp),
            adapter = rememberScrollbarAdapter(scroll),
            style = MorpheScrollbarStyle(),
        )
    }
}

@Composable
private fun SubViewBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(top = 16.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        content()
    }
}

@Composable
private fun rememberSettingsStatus(settings: SettingsStateHolder, storage: SettingsStorageState): SettingsStatus {
    val updateCheckRepository: UpdateCheckRepository = koinInject()
    val update by produceState<AppUpdateCheck?>(null, settings.updateChannelRefreshTick) {
        value = updateCheckRepository.checkUpdate()
    }
    (val selectedDevice, val isAdbAvailable) = DeviceMonitor.state.collectAsState().value
    return SettingsStatus(
        version = AppConstants.APP_VERSION,
        update = update,
        deviceName = selectedDevice?.displayName,
        adbRunning = settings.autoStartAdb && isAdbAvailable == true,
        cacheBytes = storage.totalBytes,
    )
}
