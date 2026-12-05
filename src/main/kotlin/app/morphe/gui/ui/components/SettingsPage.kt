/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.LocalLanguageState
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.ui.components.settings.AdvancedSettings
import app.morphe.gui.ui.components.settings.AppearanceSettings
import app.morphe.gui.ui.components.settings.LocalSettingsHealth
import app.morphe.gui.ui.components.settings.LocalSettingsPageState
import app.morphe.gui.ui.components.settings.LocalSettingsSearchQuery
import app.morphe.gui.ui.components.settings.SettingsCategory
import app.morphe.gui.ui.components.settings.SettingsHero
import app.morphe.gui.ui.components.settings.SettingsLivePreview
import app.morphe.gui.ui.components.settings.SettingsSectionId
import app.morphe.gui.ui.components.settings.SettingsLockBanner
import app.morphe.gui.ui.components.settings.SettingsNextPatch
import app.morphe.gui.ui.components.settings.SettingsNoResults
import app.morphe.gui.ui.components.settings.SettingsPageState
import app.morphe.gui.ui.components.settings.SettingsSearchField
import app.morphe.gui.ui.components.settings.SettingsSidebar
import app.morphe.gui.ui.components.settings.SettingsStatus
import app.morphe.gui.ui.components.settings.SettingsStoragePage
import app.morphe.gui.ui.components.settings.SettingsStorageState
import app.morphe.gui.ui.components.settings.SystemSettings
import app.morphe.gui.ui.components.settings.rememberSettingsCardBorderColor
import app.morphe.gui.ui.components.settings.rememberSettingsHealth
import app.morphe.gui.ui.components.settings.rememberSettingsPageState
import app.morphe.gui.ui.components.settings.rememberSettingsStorageState
import app.morphe.gui.ui.screens.home.components.SimpleTopBar
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.Animations
import app.morphe.gui.util.DeviceMonitor
import app.morphe.engine.AppUpdateCheck
import app.morphe.gui.data.constants.AppConstants
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class SettingsSubView { NONE, LANGUAGE, ABOUT, CHANGELOG, LICENSES, STORAGE }

private enum class SettingsLayout(val contentPadding: Dp) {
    WIDE(48.dp),
    MEDIUM(36.dp),
    NARROW(20.dp),
}

private val WideBreakpoint = 1180.dp
private val NarrowBreakpoint = 820.dp
private val ContentMaxWidth = 1040.dp
private val PanelWidth = 300.dp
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
    val searchFocus = remember { FocusRequester() }
    val session by koinInject<PatchingSessionTracker>().state.collectAsState()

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
            modifier = modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        event.isShortcutPressed && event.key == Key.K -> {
                            subView = SettingsSubView.NONE
                            searchFocus.requestFocus()
                            true
                        }
                        event.isShortcutPressed && event.key in CategoryKeys -> {
                            subView = SettingsSubView.NONE
                            page.open(SettingsCategory.entries[CategoryKeys.indexOf(event.key)])
                            true
                        }
                        event.key == Key.Escape && subView != SettingsSubView.NONE -> {
                            subView = SettingsSubView.NONE
                            true
                        }
                        else -> false
                    }
                },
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
                    appName = session.appName,
                    progress = session.progress,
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
                                searchFocus = searchFocus,
                                onOpenStorage = { subView = SettingsSubView.STORAGE },
                            )
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(rememberSettingsCardBorderColor().copy(alpha = 0.5f)))
                    }

                    AnimatedContent(
                        targetState = subView,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        transitionSpec = { Animations.screenEnter togetherWith Animations.screenExit },
                        label = "settingsSubView",
                    ) { target ->
                        key(currentLanguage) {
                            SettingsSubViewContent(
                                target = target,
                                page = page,
                                layout = layout,
                                storage = storage,
                                update = status.update,
                                searchFocus = searchFocus,
                                lockExpertMode = showBackHeader,
                                onOpen = { subView = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val CategoryKeys = listOf(Key.One, Key.Two, Key.Three)

@Composable
private fun SettingsSubViewContent(
    target: SettingsSubView,
    page: SettingsPageState,
    layout: SettingsLayout,
    storage: SettingsStorageState,
    update: AppUpdateCheck?,
    searchFocus: FocusRequester,
    lockExpertMode: Boolean,
    onOpen: (SettingsSubView) -> Unit,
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
            SettingsScrollArea(page = page, layout = layout, modifier = Modifier.weight(1f)) {
                if (layout == SettingsLayout.NARROW) {
                    NarrowNavigation(page, searchFocus)
                }
                SettingsBody(
                    page = page,
                    storage = storage,
                    update = update,
                    lockExpertMode = lockExpertMode,
                    onOpen = onOpen,
                )
            }
            if (layout == SettingsLayout.WIDE && !page.isSearching && page.category != SettingsCategory.SYSTEM) {
                SettingsSidePanel(layout) {
                    when (page.category) {
                        SettingsCategory.APPEARANCE -> SettingsLivePreview()
                        SettingsCategory.ADVANCED -> SettingsNextPatch()
                        SettingsCategory.SYSTEM -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSidePanel(layout: SettingsLayout, content: @Composable () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .width(PanelWidth + layout.contentPadding * 2)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = layout.contentPadding, vertical = PanelVerticalPadding),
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
    onOpen: (SettingsSubView) -> Unit,
) {
    val settings = LocalSettingsState.current

    @Composable
    fun category(category: SettingsCategory) {
        when (category) {
            SettingsCategory.APPEARANCE -> AppearanceSettings(
                settings = settings,
                onOpenLanguage = { onOpen(SettingsSubView.LANGUAGE) },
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
        Text(
            text = pluralStringResource(Res.plurals.settings_search_results, hits.size, hits.size, page.query.trim()),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 28.dp),
        )
        CompositionLocalProvider(LocalSettingsSearchQuery provides page.query.trim()) {
            SettingsCategory.entries.forEach { category(it) }
        }
        if (hits.isEmpty()) SettingsNoResults(page.query)
    } else {
        SettingsHero(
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
        Spacer(Modifier.height(40.dp))
        category(page.category)
    }
}

@Composable
private fun NarrowNavigation(page: SettingsPageState, searchFocus: FocusRequester) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSearchField(page, searchFocus)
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
    content: @Composable () -> Unit,
) {
    val scroll = page?.scroll ?: rememberScrollState()
    Box(modifier = modifier.fillMaxHeight()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = layout.contentPadding, vertical = 36.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
                    .onPlaced { coordinates -> page?.content = coordinates },
            ) {
                content()
                Spacer(Modifier.height(48.dp))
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
    val monitor by DeviceMonitor.state.collectAsState()
    return SettingsStatus(
        version = AppConstants.APP_VERSION,
        update = update,
        deviceName = monitor.selectedDevice?.displayName,
        adbRunning = settings.autoStartAdb && monitor.isAdbAvailable == true,
        cacheBytes = storage.totalBytes,
    )
}
