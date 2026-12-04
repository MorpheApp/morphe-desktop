/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.HomeScreenRoute
import app.morphe.gui.LocalAdbPreference
import app.morphe.gui.LocalModeState
import app.morphe.gui.LocalNavController
import app.morphe.gui.SettingsScreenRoute
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheToastHost
import app.morphe.gui.ui.components.isShortcutPressed
import app.morphe.gui.ui.components.rememberMorpheToastState
import app.morphe.gui.ui.components.settings.SettingsSectionId
import app.morphe.gui.ui.components.shortcutLabel
import app.morphe.gui.ui.components.staggeredEntrance
import app.morphe.gui.ui.screens.home.components.SimpleTopBar
import app.morphe.gui.ui.screens.result.components.AlsoItem
import app.morphe.gui.ui.screens.result.components.AlsoStatus
import app.morphe.gui.ui.screens.result.components.HandoffActions
import app.morphe.gui.ui.screens.result.components.HandoffAlsoRow
import app.morphe.gui.ui.screens.result.components.HandoffAppCard
import app.morphe.gui.ui.screens.result.components.HandoffCenter
import app.morphe.gui.ui.screens.result.components.HandoffFooter
import app.morphe.gui.ui.screens.result.components.HandoffHeadline
import app.morphe.gui.ui.screens.result.components.HandoffPhones
import app.morphe.gui.ui.screens.result.components.HandoffTrack
import app.morphe.gui.ui.screens.result.components.LogLineState
import app.morphe.gui.ui.screens.result.components.NeonMood
import app.morphe.gui.ui.screens.result.components.RunLogDrawer
import app.morphe.gui.ui.screens.result.components.RunLogLine
import app.morphe.gui.ui.screens.result.components.emphasized
import app.morphe.gui.ui.screens.result.components.joinedNames
import app.morphe.gui.ui.screens.result.components.lanes
import app.morphe.gui.ui.screens.result.components.phoneCheckText
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.screenScrim
import app.morphe.gui.util.AppIconSource
import app.morphe.gui.util.currentLocale
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.awt.Desktop
import java.awt.datatransfer.StringSelection
import java.io.File
import java.text.DateFormat
import java.util.Date

private val CompactWidth = 1000.dp

/** After patching: hands the app from this computer to the phone, and says what else happened. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ResultScreen(
    outputPath: String,
    isMount: Boolean = false,
    patchDuration: String? = null,
) {
    val navController = LocalNavController.current
    val adbPreference = LocalAdbPreference.current
    val simple = LocalModeState.current.isSimple
    val viewModel: ResultViewModel = koinViewModel { parametersOf(outputPath, isMount, patchDuration, adbPreference.enabled) }
    LaunchedEffect(adbPreference.enabled) { viewModel.setAdbEnabled(adbPreference.enabled) }
    val state by viewModel.state.collectAsState()

    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val toast = rememberMorpheToastState()
    var logOpen by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val file = remember(outputPath) { File(outputPath) }
    val appName = state.app?.name ?: file.nameWithoutExtension
    val locale = currentLocale()

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            toast.show(
                when (notice) {
                    is ResultNotice.Opened -> getString(Res.string.handoff_toast_opened, notice.deviceName)
                    is ResultNotice.OpenFailed -> notice.message
                    is ResultNotice.Unmounted -> getString(Res.string.handoff_toast_unmounted, notice.deviceName)
                    is ResultNotice.TempCleaned -> getString(Res.string.handoff_temp_cleaned_hint, formatFileSize(notice.bytes, locale))
                    is ResultNotice.ApkDeleted -> getString(Res.string.handoff_toast_deleted, notice.fileName)
                    ResultNotice.LinksRestored -> getString(Res.string.handoff_toast_links_restored)
                    is ResultNotice.ActionFailed -> notice.message
                },
            )
        }
    }

    fun copy(text: String, confirmation: org.jetbrains.compose.resources.StringResource) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(StringSelection(text)))
            toast.show(getString(confirmation))
        }
    }
    fun openFolder() {
        scope.launch(Dispatchers.IO) {
            val folder = file.parentFile ?: return@launch
            runCatching { if (folder.isDirectory && Desktop.isDesktopSupported()) Desktop.getDesktop().open(folder) }
        }
    }
    fun goHome() {
        navController.popBackStack(HomeScreenRoute, inclusive = false)
    }
    fun openSettings(section: SettingsSectionId) {
        navController.navigate(SettingsScreenRoute(section.name)) { launchSingleTop = true }
    }
    fun primaryAction() {
        val current = viewModel.state.value
        val otherKey = current.otherKeyTarget != null ||
            current.run?.devices?.any { it.failure?.kind == FailureKind.OTHER_KEY } == true
        val canAct = current.apkExists && (current.phase == HandoffPhase.READY || current.phase == HandoffPhase.FAILED)
        when {
            !canAct -> Unit
            otherKey && current.confirmingReplace -> viewModel.install(replace = true)
            otherKey -> viewModel.askToReplace(true)
            else -> viewModel.install()
        }
    }

    val actions = HandoffActions(
        install = { replace -> viewModel.install(replace = replace) },
        askToReplace = viewModel::askToReplace,
        openOnPhone = viewModel::openOnPhone,
        anotherPhone = viewModel::installElsewhere,
        unmount = viewModel::unmount,
        copyPath = { copy(outputPath, Res.string.handoff_toast_copied_path) },
        copyError = { copy(it, Res.string.handoff_toast_copied_error) },
        turnOnAdb = { adbPreference.onChange(true) },
        openSettings = ::openSettings,
        patchAgain = ::goHome,
        pickDevice = { id ->
            val current = viewModel.state.value
            when {
                !current.multiDevice -> viewModel.select(id)
                current.picks == setOf(id) -> scope.launch { toast.show(getString(Res.string.handoff_toast_pick_one)) }
                else -> viewModel.togglePick(id)
            }
        },
    )

    val icon = rememberAppIcon(
        sources = listOfNotNull(file.takeIf { state.apkExists }?.let { AppIconSource.Apk(it) }),
        packageName = state.app?.packageName,
    )
    val iconColor = MorpheTheme.colors.primary
    val phase = state.phase
    val done = phase == HandoffPhase.INSTALLED
    val off = phase == HandoffPhase.ADB_OFF || phase == HandoffPhase.NO_DEVICE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(screenScrim)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val plain = !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed
                when {
                    event.key == Key.Enter || event.key == Key.NumPadEnter -> { primaryAction(); true }
                    event.key == Key.Escape -> {
                        when {
                            logOpen -> logOpen = false
                            viewModel.state.value.confirmingReplace -> viewModel.askToReplace(false)
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    }
                    plain && event.key == Key.L && !simple -> { logOpen = !logOpen; true }
                    event.isShortcutPressed && event.key == Key.O -> { openFolder(); true }
                    event.isShortcutPressed && event.key == Key.C && state.apkExists -> {
                        copy(outputPath, Res.string.handoff_toast_copied_path); true
                    }
                    event.isShortcutPressed && event.key == Key.N -> { goHome(); true }
                    else -> false
                }
            },
    ) {
        val compact = maxWidth < CompactWidth
        Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = appName, onBack = { navController.popBackStack() })

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val bodyHeight = maxHeight
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .heightIn(min = bodyHeight)
                    .padding(start = if (compact) 24.dp else 48.dp, end = if (compact) 24.dp else 48.dp, top = if (compact) 24.dp else 34.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Headline(state, appName, simple, compact)

                val track: @Composable (Modifier) -> Unit = { modifier ->
                    HandoffTrack(
                        lanes = state.lanes(),
                        vertical = compact,
                        icon = icon.bitmap,
                        iconColor = iconColor,
                        modifier = modifier,
                    ) {
                        HandoffCenter(state = state, appName = appName, simple = simple, actions = actions)
                    }
                }
                val appCard: @Composable (Modifier) -> Unit = { modifier ->
                    AppCard(state, appName, icon, simple, locale, modifier, onOpenFolder = ::openFolder, onCopyPath = actions.copyPath)
                }
                val phones: @Composable (Modifier) -> Unit = { modifier ->
                    HandoffPhones(
                        state = state,
                        appName = appName,
                        simple = simple,
                        compact = compact,
                        icon = icon.bitmap,
                        iconColor = iconColor,
                        actions = actions,
                        modifier = modifier,
                    )
                }

                if (compact) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        appCard(Modifier.widthIn(max = 440.dp).fillMaxWidth().staggeredEntrance(1))
                        track(Modifier.fillMaxWidth().padding(vertical = 18.dp))
                        phones(Modifier.staggeredEntrance(2))
                    }
                } else {
                    val many = state.lanes().size > 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(min = 340.dp)
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        appCard(Modifier.width(300.dp).staggeredEntrance(1))
                        track(Modifier.weight(1f).widthIn(min = 240.dp).fillMaxHeight())
                        phones(Modifier.width(if (many) 310.dp else 240.dp).staggeredEntrance(2))
                    }
                }

                if (!simple) {
                    HandoffAlsoRow(
                        items = alsoItems(state, appName, locale, viewModel, ::openSettings, ::goHome),
                        onRunLog = { logOpen = !logOpen },
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            if (scroll.maxValue > 0) {
                VerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    adapter = rememberScrollbarAdapter(scroll),
                    style = MorpheScrollbarStyle(),
                )
            }

            if (!simple) {
                RunLogDrawer(
                    open = logOpen,
                    title = stringResource(Res.string.handoff_run_log_title, listOfNotNull(appName, state.app?.version).joinToString(" ")),
                    lines = runLog(state, appName, locale),
                    onClose = { logOpen = false },
                    fullWidth = compact,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            MorpheToastHost(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
        }

        HandoffFooter(
            shortcuts = if (compact) emptyList() else buildList {
                if (state.apkExists && (phase == HandoffPhase.READY || phase == HandoffPhase.FAILED)) add("↵" to stringResource(Res.string.handoff_key_install))
                add(shortcutLabel("O") to stringResource(Res.string.handoff_key_open_folder))
                if (state.apkExists) add(shortcutLabel("C") to stringResource(Res.string.handoff_key_copy_path))
                if (!simple) add("L" to stringResource(Res.string.handoff_key_run_log))
                add(shortcutLabel("N") to stringResource(Res.string.handoff_key_patch_another))
            },
            patchAnotherFirst = done || off || !state.apkExists,
            onPatchAnother = ::goHome,
        )
        }
    }
}

@Composable
private fun Headline(state: ResultUiState, appName: String, simple: Boolean, compact: Boolean) {
    val run = state.run
    val phase = state.phase
    val doneNames = run?.devices.orEmpty().filter { it.status == RunStatus.DONE }.map { it.deviceName }
    val failedNames = run?.devices.orEmpty().filter { it.status == RunStatus.FAILED }.map { it.deviceName }
    val targetNames = state.targets.map { it.displayName }
    val runNames = run?.devices.orEmpty().map { it.deviceName }
    val otherKey = state.otherKeyTarget

    val tag: Pair<String, MorpheBadgeTone>
    val accent: String
    val accentTone: MorpheBadgeTone
    val lede: String
    val emphasis: List<String>
    when {
        phase == HandoffPhase.INSTALLING -> {
            tag = stringResource(
                when {
                    run?.replacing == true -> Res.string.handoff_tag_replacing
                    state.isMount -> Res.string.handoff_tag_mounting
                    else -> Res.string.handoff_tag_installing
                },
            ) to MorpheBadgeTone.Primary
            accent = stringResource(Res.string.handoff_word_on_its_way)
            accentTone = MorpheBadgeTone.Primary
            val names = joinedNames(runNames)
            lede = stringResource(if (runNames.size > 1) Res.string.handoff_lede_installing_many else Res.string.handoff_lede_installing, names)
            emphasis = runNames
        }
        phase == HandoffPhase.INSTALLED -> {
            tag = stringResource(Res.string.handoff_tag_done) to MorpheBadgeTone.Success
            accent = stringResource(if (state.isMount) Res.string.handoff_word_mounted else Res.string.handoff_word_installed)
            accentTone = MorpheBadgeTone.Success
            lede = when {
                doneNames.size > 1 -> stringResource(Res.string.handoff_lede_installed_many, joinedNames(doneNames))
                state.isMount -> stringResource(Res.string.handoff_lede_mounted, doneNames.firstOrNull().orEmpty())
                else -> stringResource(Res.string.handoff_lede_installed, doneNames.firstOrNull().orEmpty())
            }
            emphasis = doneNames
        }
        phase == HandoffPhase.FAILED && state.partial -> {
            tag = stringResource(Res.string.handoff_tag_half_done) to MorpheBadgeTone.Error
            accent = stringResource(Res.string.handoff_word_partial, doneNames.size, runNames.size)
            accentTone = MorpheBadgeTone.Error
            lede = stringResource(Res.string.handoff_lede_partial, joinedNames(doneNames), joinedNames(failedNames))
            emphasis = doneNames + failedNames
        }
        phase == HandoffPhase.FAILED -> {
            tag = stringResource(Res.string.handoff_tag_failed) to MorpheBadgeTone.Error
            accent = stringResource(if (state.isMount) Res.string.handoff_word_not_mounted else Res.string.handoff_word_not_installed)
            accentTone = MorpheBadgeTone.Error
            lede = stringResource(if (state.apkExists) Res.string.handoff_lede_failed else Res.string.handoff_lede_failed_deleted)
            emphasis = emptyList()
        }
        phase == HandoffPhase.NO_DEVICE -> {
            tag = stringResource(Res.string.handoff_tag_waiting) to MorpheBadgeTone.Neutral
            accent = stringResource(Res.string.handoff_word_patched)
            accentTone = MorpheBadgeTone.Primary
            lede = stringResource(if (state.config.autoInstallAfterPatching) Res.string.handoff_lede_no_device_auto else Res.string.handoff_lede_no_device)
            emphasis = emptyList()
        }
        phase == HandoffPhase.ADB_OFF -> {
            tag = stringResource(Res.string.handoff_tag_adb_off) to MorpheBadgeTone.Neutral
            accent = stringResource(Res.string.handoff_word_patched)
            accentTone = MorpheBadgeTone.Primary
            lede = stringResource(if (state.adbEnabled) Res.string.handoff_lede_adb_missing else Res.string.handoff_lede_adb_off)
            emphasis = emptyList()
        }
        !state.apkExists -> {
            tag = stringResource(Res.string.handoff_tag_install) to MorpheBadgeTone.Neutral
            accent = stringResource(Res.string.handoff_word_patched)
            accentTone = MorpheBadgeTone.Primary
            lede = stringResource(Res.string.handoff_lede_apk_gone)
            emphasis = emptyList()
        }
        otherKey != null -> {
            tag = stringResource(Res.string.handoff_tag_one_thing) to MorpheBadgeTone.Warning
            accent = stringResource(Res.string.handoff_word_patched)
            accentTone = MorpheBadgeTone.Primary
            val first = stringResource(Res.string.handoff_lede_other_key, otherKey.displayName, appName)
            lede = if (state.config.autoInstallAfterPatching) "$first ${stringResource(Res.string.handoff_lede_auto_waited)}" else first
            emphasis = listOf(otherKey.displayName)
        }
        else -> {
            tag = stringResource(Res.string.handoff_tag_install) to MorpheBadgeTone.Primary
            accent = stringResource(Res.string.handoff_word_patched)
            accentTone = MorpheBadgeTone.Primary
            val updating = state.targets.firstOrNull { state.checks[it.id] is PhoneCheck.Update }
            val first = stringResource(if (targetNames.size > 1) Res.string.handoff_lede_ready_many else Res.string.handoff_lede_ready)
            lede = if (updating != null) "$first ${stringResource(Res.string.handoff_lede_update, appName, updating.displayName)}" else first
            emphasis = listOfNotNull(updating?.displayName)
        }
    }

    HandoffHeadline(
        tag = tag.first,
        tagTone = tag.second,
        meta = state.patchDuration?.takeIf { !simple && !compact }?.let { stringResource(Res.string.handoff_meta_took, it) },
        appName = appName,
        accent = accent,
        accentTone = accentTone,
        mood = when (phase) {
            HandoffPhase.INSTALLING -> NeonMood.HUM
            HandoffPhase.INSTALLED -> NeonMood.BUZZ
            HandoffPhase.FAILED -> NeonMood.FAILING
            else -> NeonMood.STEADY
        },
        lede = emphasized(lede, *emphasis.toTypedArray()),
        compact = compact,
        modifier = Modifier.staggeredEntrance(0),
    )
}

@Composable
private fun AppCard(
    state: ResultUiState,
    appName: String,
    icon: app.morphe.gui.util.AppIconState,
    simple: Boolean,
    locale: java.util.Locale,
    modifier: Modifier,
    onOpenFolder: () -> Unit,
    onCopyPath: () -> Unit,
) {
    val app = state.app
    val file = File(state.outputPath)
    val size = app?.sizeBytes?.takeIf { it > 0 }?.let { formatFileSize(it, locale) }
    HandoffAppCard(
        name = appName,
        icon = icon,
        subtitle = listOfNotNull(app?.version, size).joinToString(" · "),
        patches = app?.patchCount?.let { count -> listOfNotNull(count.toString(), app.patchSources).joinToString(" · ") },
        signedWith = app?.let {
            val key = stringResource(if (it.defaultKey) Res.string.handoff_key_default else Res.string.handoff_key_custom)
            listOfNotNull(key, it.keyFingerprint?.let(::shortFingerprint)).joinToString(" · ")
        },
        fileName = file.name,
        filePath = file.path,
        goneNote = when (state.apk) {
            ApkFate.PRESENT -> null
            ApkFate.DELETED_AFTER_INSTALL -> stringResource(Res.string.handoff_deleted_after_install)
            ApkFate.DELETED_AFTER_FAILURE -> stringResource(Res.string.handoff_deleted_after_failure)
            ApkFate.DELETED_BY_YOU -> stringResource(Res.string.handoff_deleted_by_you)
        },
        sent = state.phase == HandoffPhase.INSTALLED,
        showFacts = !simple,
        onOpenFolder = onOpenFolder,
        onCopyPath = onCopyPath,
        modifier = modifier,
    )
}

private fun shortFingerprint(fingerprint: String): String {
    val parts = fingerprint.split(':').filter { it.isNotBlank() }
    return if (parts.size > 3) "${parts[0]}:${parts[1]}…${parts.last()}" else fingerprint
}

@Composable
private fun alsoItems(
    state: ResultUiState,
    appName: String,
    locale: java.util.Locale,
    viewModel: ResultViewModel,
    openSettings: (SettingsSectionId) -> Unit,
    patchAgain: () -> Unit,
): List<AlsoItem> = buildList {
    val phase = state.phase
    val off = phase == HandoffPhase.ADB_OFF || phase == HandoffPhase.NO_DEVICE
    val installed = phase == HandoffPhase.INSTALLED || state.partial
    val installing = phase == HandoffPhase.INSTALLING
    fun go(section: SettingsSectionId): () -> Unit = { openSettings(section) }

    when (val temp = state.temp) {
        is TempFiles.AutoCleaned -> add(AlsoItem("temp", stringResource(Res.string.handoff_temp_cleaned), stringResource(Res.string.handoff_temp_cleaned_auto_hint, formatFileSize(temp.bytes, locale)), AlsoStatus.OK, onClick = go(SettingsSectionId.FILES)))
        is TempFiles.Cleaned -> add(AlsoItem("temp", stringResource(Res.string.handoff_temp_cleaned), stringResource(Res.string.handoff_temp_cleaned_hint, formatFileSize(temp.bytes, locale)), AlsoStatus.OK, onClick = go(SettingsSectionId.FILES)))
        is TempFiles.Left -> add(AlsoItem("temp", stringResource(Res.string.handoff_temp_left, formatFileSize(temp.bytes, locale)), stringResource(Res.string.handoff_temp_left_hint), AlsoStatus.IDLE, dim = true, action = stringResource(Res.string.handoff_clean_up), onClick = viewModel::cleanTempFiles))
        TempFiles.None -> Unit
    }

    state.app?.let { app ->
        add(
            if (app.originalKept) AlsoItem("original", stringResource(Res.string.handoff_original_kept), stringResource(Res.string.handoff_original_kept_hint), AlsoStatus.OK, onClick = go(SettingsSectionId.FILES))
            else AlsoItem("original", stringResource(Res.string.handoff_original_not_kept), stringResource(Res.string.handoff_original_not_kept_hint), AlsoStatus.IDLE, dim = true, onClick = go(SettingsSectionId.FILES)),
        )
    }

    if (!state.isMount) {
        val route = state.config.autoRouteLinksAfterInstall
        val stock = state.config.disableStockLinksAfterInstall
        val links = go(SettingsSectionId.AFTER_INSTALL)
        add(
            when {
                off -> AlsoItem("links", stringResource(if (route) Res.string.handoff_links_later else Res.string.handoff_links_browser), stringResource(if (route) Res.string.handoff_links_later_hint else Res.string.handoff_links_off_hint), AlsoStatus.IDLE, dim = true, onClick = links)
                state.links == LinkStatus.RUNNING -> AlsoItem("links", stringResource(Res.string.handoff_links_routing), stringResource(Res.string.handoff_links_will_hint), AlsoStatus.WAIT, onClick = links)
                state.links == LinkStatus.ROUTED -> AlsoItem("links", stringResource(Res.string.handoff_links_routed), if (stock) stringResource(Res.string.handoff_links_routed_stock_hint) else stringResource(Res.string.handoff_links_will_hint), AlsoStatus.OK, action = stringResource(Res.string.handoff_undo), onClick = { viewModel.setLinks(false) })
                state.links == LinkStatus.FAILED && installed -> AlsoItem("links", stringResource(Res.string.handoff_links_failed), stringResource(Res.string.handoff_links_will_hint), AlsoStatus.BAD, action = stringResource(Res.string.handoff_try_again), onClick = { viewModel.setLinks(true) })
                installed -> AlsoItem("links", stringResource(Res.string.handoff_links_still_browser), stringResource(if (state.links == LinkStatus.RESTORED) Res.string.handoff_links_restored_hint else Res.string.handoff_links_off_hint), AlsoStatus.IDLE, dim = true, action = stringResource(Res.string.handoff_route_now), onClick = { viewModel.setLinks(true) })
                else -> AlsoItem("links", stringResource(if (route) Res.string.handoff_links_will else Res.string.handoff_links_browser), stringResource(if (!route) Res.string.handoff_links_off_hint else if (stock) Res.string.handoff_links_will_stock_hint else Res.string.handoff_links_will_hint), if (installing && route) AlsoStatus.WAIT else AlsoStatus.IDLE, dim = true, onClick = links)
            },
        )
    }

    val replaced = state.run?.devices?.any { run -> run.steps.any { it.step == HandoffStep.REPLACE_OLD && it.state == StepState.DONE } } == true
    if (replaced || (installing && state.run?.replacing == true)) {
        add(AlsoItem("replaced", stringResource(Res.string.handoff_old_replaced, appName), stringResource(Res.string.handoff_old_replaced_hint), if (replaced) AlsoStatus.OK else AlsoStatus.WAIT, onClick = go(SettingsSectionId.SIGNING)))
    }

    val policy = state.config.deleteApkAfterInstall
    if (policy != DeleteApkAfterInstall.KEEP || state.apk == ApkFate.DELETED_BY_YOU) {
        val adb = go(SettingsSectionId.ADB)
        val size = state.app?.sizeBytes?.let { formatFileSize(it, locale) }.orEmpty()
        add(
            when {
                state.apk == ApkFate.DELETED_AFTER_INSTALL || state.apk == ApkFate.DELETED_BY_YOU -> AlsoItem("apk", stringResource(Res.string.handoff_apk_deleted), stringResource(Res.string.handoff_apk_deleted_hint, size), AlsoStatus.OK, onClick = adb)
                state.apk == ApkFate.DELETED_AFTER_FAILURE -> AlsoItem("apk", stringResource(Res.string.handoff_apk_deleted_failed), stringResource(Res.string.handoff_apk_deleted_failed_hint), AlsoStatus.BAD, action = stringResource(Res.string.handoff_patch_again), onClick = patchAgain)
                off -> AlsoItem("apk", stringResource(Res.string.handoff_apk_stays), stringResource(Res.string.handoff_apk_stays_hint), AlsoStatus.IDLE, dim = true, onClick = adb)
                phase == HandoffPhase.FAILED -> AlsoItem("apk", stringResource(Res.string.handoff_apk_kept_failed), stringResource(Res.string.handoff_apk_kept_failed_hint), AlsoStatus.IDLE, dim = true, action = stringResource(Res.string.handoff_delete_now), onClick = viewModel::deleteApkNow)
                policy == DeleteApkAfterInstall.ALWAYS -> AlsoItem("apk", stringResource(Res.string.handoff_apk_will_delete_always), stringResource(Res.string.handoff_apk_will_delete_always_hint), if (installing) AlsoStatus.WAIT else AlsoStatus.IDLE, dim = true, onClick = adb)
                else -> AlsoItem("apk", stringResource(Res.string.handoff_apk_will_delete), stringResource(Res.string.handoff_apk_will_delete_hint), if (installing) AlsoStatus.WAIT else AlsoStatus.IDLE, dim = true, onClick = adb)
            },
        )
    }
}

@Composable
private fun runLog(state: ResultUiState, appName: String, locale: java.util.Locale): List<RunLogLine> {
    val ok = stringResource(Res.string.handoff_log_ok)
    val failed = stringResource(Res.string.handoff_log_failed)
    val skipped = stringResource(Res.string.handoff_log_skipped)
    val running = stringResource(Res.string.handoff_log_running)
    val queued = stringResource(Res.string.handoff_queued)
    val warn = stringResource(Res.string.handoff_log_warn)
    val clock = remember(locale) { DateFormat.getTimeInstance(DateFormat.MEDIUM, locale) }
    fun time(at: Long?) = at?.let { clock.format(Date(it)) } ?: "--:--"
    val app = state.app
    val file = File(state.outputPath)

    return buildList {
        if (app?.patchCount != null) {
            add(RunLogLine("", stringResource(Res.string.handoff_log_patch), stringResource(Res.string.handoff_log_patches, app.patchCount, app.patchSources.orEmpty()), ok, LogLineState.OK))
        }
        if (app != null) {
            val key = stringResource(if (app.defaultKey) Res.string.handoff_key_default else Res.string.handoff_key_custom)
            add(RunLogLine("", stringResource(Res.string.handoff_log_sign), listOfNotNull(key, app.keyFingerprint?.let(::shortFingerprint)).joinToString(" · "), ok, LogLineState.OK))
        }
        add(RunLogLine("", stringResource(Res.string.handoff_log_save), file.name, if (state.apk == ApkFate.PRESENT) ok else skipped, if (state.apk == ApkFate.PRESENT) LogLineState.OK else LogLineState.SKIPPED))
        when (val temp = state.temp) {
            is TempFiles.AutoCleaned, is TempFiles.Cleaned -> {
                val bytes = (temp as? TempFiles.AutoCleaned)?.bytes ?: (temp as TempFiles.Cleaned).bytes
                add(RunLogLine("", stringResource(Res.string.handoff_log_clean), stringResource(Res.string.handoff_temp_cleaned_hint, formatFileSize(bytes, locale)), ok, LogLineState.OK))
            }
            is TempFiles.Left -> add(RunLogLine("", stringResource(Res.string.handoff_log_clean), stringResource(Res.string.handoff_temp_left, formatFileSize(temp.bytes, locale)), skipped, LogLineState.SKIPPED))
            TempFiles.None -> Unit
        }
        if (app?.originalKept == true) {
            add(RunLogLine("", stringResource(Res.string.handoff_log_keep), stringResource(Res.string.handoff_log_original_kept), ok, LogLineState.OK))
        }

        when (state.phase) {
            HandoffPhase.ADB_OFF -> add(RunLogLine("", stringResource(Res.string.handoff_log_adb), stringResource(Res.string.handoff_log_adb_off), skipped, LogLineState.SKIPPED))
            HandoffPhase.NO_DEVICE -> add(RunLogLine("", stringResource(Res.string.handoff_log_wait), stringResource(Res.string.handoff_log_waiting_device), "", LogLineState.WAITING))
            HandoffPhase.READY -> {
                state.targets.forEach { device ->
                    val check = state.checks[device.id] ?: return@forEach
                    val (text, tone) = phoneCheckText(check, appName, app?.version)
                    add(RunLogLine("", stringResource(Res.string.handoff_log_check), "${device.displayName} · $text", if (tone == MorpheBadgeTone.Warning) warn else ok, if (tone == MorpheBadgeTone.Warning) LogLineState.WARN else LogLineState.OK))
                }
                add(RunLogLine("", "", stringResource(Res.string.handoff_log_waiting_you), "", LogLineState.WAITING))
            }
            else -> Unit
        }

        val run = state.run ?: return@buildList
        val pkg = app?.packageName.orEmpty()
        run.devices.forEach { device ->
            device.steps.forEach { step ->
                val verb = stringResource(
                    when (step.step) {
                        HandoffStep.REPLACE_OLD -> Res.string.handoff_log_uninstall
                        HandoffStep.INSTALL -> Res.string.handoff_log_install
                        HandoffStep.UPDATE -> Res.string.handoff_log_update
                        HandoffStep.MOUNT -> Res.string.handoff_log_mount
                        HandoffStep.ROUTE_LINKS -> Res.string.handoff_log_links
                        HandoffStep.DELETE_APK -> Res.string.handoff_log_delete
                    },
                )
                val text = when (step.step) {
                    HandoffStep.REPLACE_OLD -> stringResource(Res.string.handoff_log_uninstall_text, pkg)
                    HandoffStep.INSTALL, HandoffStep.UPDATE -> stringResource(Res.string.handoff_log_install_text, pkg)
                    HandoffStep.MOUNT -> stringResource(Res.string.handoff_log_mount_text, appName)
                    HandoffStep.ROUTE_LINKS -> stringResource(Res.string.handoff_log_links_text, appName)
                    HandoffStep.DELETE_APK -> file.name
                }
                val failure = device.failure?.takeIf { step.state == StepState.FAILED }
                add(
                    RunLogLine(
                        time = time(step.at),
                        verb = verb,
                        text = if (run.devices.size > 1) "${device.deviceName} · ${failure?.raw ?: text}" else failure?.raw ?: text,
                        result = when (step.state) {
                            StepState.QUEUED -> queued
                            StepState.RUNNING -> device.output.takeIf { it.isNotBlank() && step.step != HandoffStep.ROUTE_LINKS } ?: running
                            StepState.DONE -> ok
                            StepState.FAILED -> failed
                            StepState.SKIPPED -> skipped
                        },
                        state = step.state.toLogState(),
                    ),
                )
            }
        }
        run.delete?.let { step ->
            add(
                RunLogLine(
                    time = time(step.at),
                    verb = stringResource(Res.string.handoff_log_delete),
                    text = file.name,
                    result = when (step.state) {
                        StepState.QUEUED -> queued
                        StepState.RUNNING -> running
                        StepState.DONE -> ok
                        StepState.FAILED -> failed
                        StepState.SKIPPED -> stringResource(Res.string.handoff_log_kept)
                    },
                    state = step.state.toLogState(),
                ),
            )
        }
    }
}

private fun StepState.toLogState(): LogLineState = when (this) {
    StepState.QUEUED -> LogLineState.WAITING
    StepState.RUNNING -> LogLineState.RUNNING
    StepState.DONE -> LogLineState.OK
    StepState.FAILED -> LogLineState.FAILED
    StepState.SKIPPED -> LogLineState.SKIPPED
}
