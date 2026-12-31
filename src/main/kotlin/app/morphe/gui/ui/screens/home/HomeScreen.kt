/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.VersionResolution
import app.morphe.engine.model.VersionStatus
import app.morphe.engine.patches.SupportedAppCatalog
import app.morphe.engine.patches.resolveVersionStatus
import app.morphe.engine.util.AdbException
import app.morphe.engine.util.Logger
import app.morphe.gui.BatchPatcherScreenRoute
import app.morphe.gui.LocalExitApplication
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.LocalModeState
import app.morphe.gui.LocalNavController
import app.morphe.gui.PatchSelectionParams
import app.morphe.gui.PatchSelectionScreenRoute
import app.morphe.gui.PatchesScreenRoute
import app.morphe.gui.PatchingScreenRoute
import app.morphe.gui.batch.BatchPatchCoordinator
import app.morphe.gui.batch.BatchTarget
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.data.repository.AppUpdateManager
import app.morphe.gui.data.repository.AppUpdateState
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.writeManagerSources
import app.morphe.gui.navigateComplex
import app.morphe.gui.ui.components.LocalSettingsState
import app.morphe.gui.ui.components.MorpheErrorBar
import app.morphe.gui.ui.components.MorpheToastState
import app.morphe.gui.ui.components.PatchSourceDialog
import app.morphe.gui.ui.components.SettingsPage
import app.morphe.gui.ui.components.SourcesPage
import app.morphe.gui.ui.screens.home.components.ForgetConfirmDialog
import app.morphe.gui.ui.screens.home.components.FullScreenDropZone
import app.morphe.gui.ui.screens.home.components.FullWindowDropOverlay
import app.morphe.gui.ui.screens.home.components.HeaderBar
import app.morphe.gui.ui.screens.home.components.HideAppConfirmDialog
import app.morphe.gui.ui.screens.home.components.HomeAppEntry
import app.morphe.gui.ui.screens.home.components.HomeBanners
import app.morphe.gui.ui.screens.home.components.HomeSplitLayout
import app.morphe.gui.ui.screens.home.components.PatchedAppDetailDialog
import app.morphe.gui.ui.screens.home.components.UnhideAllConfirmDialog
import app.morphe.gui.ui.screens.home.components.UninstallConfirmDialog
import app.morphe.gui.ui.screens.home.components.VersionWarningDialog
import app.morphe.gui.ui.screens.home.components.AppListFilter
import app.morphe.gui.ui.screens.home.components.handleContinue
import app.morphe.gui.ui.screens.home.components.openFilesPicker
import app.morphe.gui.ui.screens.home.components.proceedToPatching
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.ui.theme.backgrounds.startBackgroundMotion
import app.morphe.gui.util.LocalPatchSourceHeader
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.gui.util.PatchException
import app.morphe.gui.util.getUserMessage
import app.morphe.gui.util.humanizePatchLoadError
import app.morphe.gui.util.sourceDetailsMap
import app.morphe.gui.util.sourceErrorMap
import app.morphe.gui.util.sourceSignerChangedMap
import app.morphe.gui.util.sourceSigningKeyFingerprintMap
import app.morphe.gui.util.sourceSigningKeyMap
import app.morphe.gui.util.sourceUpdateMap
import app.morphe.gui.util.sourceVersionMap
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

// Whether the home body has shown in this run; its first showing skips the enter animation.
private var homeBodyShown = false

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = koinViewModel()
) {
    CompositionLocalProvider(LocalPatchSourceHeader provides viewModel::patchSourceHeadersFor) {
        HomeScreenContent(viewModel = viewModel)
    }
}

@Composable
fun HomeScreenContent(
    viewModel: HomeViewModel
) {
    val navController = LocalNavController.current
    val modeState = LocalModeState.current
    val isSimple = modeState.isSimple
    val uiState by viewModel.uiState.collectAsState()

    // Poll device installation state on initial load.
    LaunchedEffect(Unit) { viewModel.refreshDeviceInfo() }

    val coroutineScope = rememberCoroutineScope()
    val patchSourceManager: PatchSourceManager = koinInject()
    val batchPatchCoordinator: BatchPatchCoordinator = koinInject()
    val appUpdateManager: AppUpdateManager = koinInject()
    val toastState: MorpheToastState = koinInject()
    val allSources by patchSourceManager.allSources.collectAsState()
    val blockedSources by patchSourceManager.blockedSources.collectAsState()
    val batchState by batchPatchCoordinator.state.collectAsState()
    val savedBatchQueue by batchPatchCoordinator.savedQueue.collectAsState()
    val isBatchRunning = batchState?.isActive == true
    val hasPendingBatchQueue = batchState?.isPending == true || (batchState == null && savedBatchQueue != null)
    val appUpdateState by appUpdateManager.state.collectAsState()
    val isPatching by LocalIsPatching.current
    val exitApplication = LocalExitApplication.current

    LaunchedEffect(viewModel) {
        viewModel.navigateToBatch.collect {
            navController.navigate(BatchPatcherScreenRoute) {
                launchSingleTop = true
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = uiState.selectedPage.ordinal) { HomePage.entries.size }
    var pageOrder by remember { mutableStateOf<List<HomePage>>(HomePage.entries) }
    val openPage: (HomePage) -> Unit = { page ->
        viewModel.selectPage(page)
    }
    LaunchedEffect(uiState.selectedPage) {
        val target = uiState.selectedPage
        val shown = pagerState.layoutInfo.visiblePagesInfo
            .firstOrNull { it.index == pagerState.currentPage }?.key as? HomePage
            ?: pageOrder[pagerState.currentPage]
        val order = if (shown == target) pageOrder else HomePage.entries.toMutableList().apply {
            if (abs(target.ordinal - shown.ordinal) > 1) {
                remove(target)
                add(indexOf(shown) + if (target > shown) 1 else 0, target)
            }
        }
        if (order != pageOrder) {
            pageOrder = order
            snapshotFlow { pagerState.currentPage }.first { order[it] == shown }
        }
        pagerState.animateScrollToPage(order.indexOf(target))
    }

    val settingsState = LocalSettingsState.current
    LaunchedEffect(settingsState.updateChannelRefreshTick) {
        if (settingsState.updateChannelRefreshTick > 0) {
            viewModel.refreshUpdateCheck()
        }
    }

    // Navigates to patch selection using resolved patch bundles.
    fun launchPatch(
        record: PatchedAppRecord,
        apkPath: String,
        patchFilePaths: List<String>,
        sourceNames: List<String>,
    ) {
        if (patchFilePaths.isEmpty()) return
        navController.navigateComplex(
            PatchSelectionScreenRoute,
            PatchSelectionParams(
                apkPath = apkPath,
                apkName = record.displayName,
                patchesFilePath = patchFilePaths.first(),
                packageName = record.packageName,
                patchesFilePaths = patchFilePaths,
                patchSourceNames = sourceNames,
                initialSelectionByBundle = record.patchSelectionByBundle,
                initialPatchOptions = record.patchOptionValues,
                apkVersion = record.apkVersion,
            )
        )
    }

    var forgetConfirm by remember { mutableStateOf<PatchedAppRecord?>(null) }
    var forgetDeleteOriginal by remember { mutableStateOf(false) }
    val onForget: (String) -> Unit = { pkg ->
        forgetDeleteOriginal = false
        forgetConfirm = viewModel.getPatchedRecord(pkg)
    }
    forgetConfirm?.let { record ->
        ForgetConfirmDialog(
            record = record,
            hasKeptOriginal = remember(record) { viewModel.keptOriginalOf(record) != null },
            deleteOriginal = forgetDeleteOriginal,
            onDeleteOriginalChange = { forgetDeleteOriginal = it },
            onDismiss = { forgetConfirm = null },
            onConfirm = {
                viewModel.forgetPatchedApp(record.packageName, deleteOriginal = forgetDeleteOriginal)
                forgetConfirm = null
            },
        )
    }

    var uninstallConfirm by remember { mutableStateOf<PatchedAppRecord?>(null) }
    var uninstallAlsoForget by remember { mutableStateOf(false) }
    var uninstallDeleteOriginal by remember { mutableStateOf(false) }
    val onUninstall: (String) -> Unit = { pkg ->
        uninstallAlsoForget = false
        uninstallDeleteOriginal = false
        uninstallConfirm = viewModel.getPatchedRecord(pkg)
    }
    uninstallConfirm?.let { record ->
        UninstallConfirmDialog(
            record = record,
            alsoForget = uninstallAlsoForget,
            onAlsoForgetChange = { uninstallAlsoForget = it },
            hasKeptOriginal = remember(record) { viewModel.keptOriginalOf(record) != null },
            deleteOriginal = uninstallDeleteOriginal,
            onDeleteOriginalChange = { uninstallDeleteOriginal = it },
            onDismiss = { uninstallConfirm = null },
            onConfirm = {
                viewModel.uninstallPatchedApp(
                    record.packageName,
                    alsoForget = uninstallAlsoForget,
                    deleteOriginal = uninstallDeleteOriginal,
                )
                uninstallConfirm = null
            },
        )
    }

    var detailRecord by remember { mutableStateOf<PatchedAppRecord?>(null) }
    var inspectedPackage by remember { mutableStateOf<String?>(null) }
    var hideConfirmEntry by remember { mutableStateOf<HomeAppEntry?>(null) }
    var unhideAllConfirmCount by remember { mutableStateOf<Int?>(null) }
    val hidePackagesWithToast: (Collection<String>) -> Unit = { pkgs ->
        val clean = pkgs.filter { it.isNotBlank() }.distinct()
        if (clean.isNotEmpty()) {
            viewModel.hidePackages(clean)
            if (inspectedPackage in clean && uiState.appListFilter != AppListFilter.HIDDEN) {
                inspectedPackage = null
            }
            coroutineScope.launch {
                toastState.show(getPluralString(Res.plurals.home_apps_hidden_toast, clean.size, clean.size))
            }
        }
    }
    val unhidePackagesWithToast: (Collection<String>) -> Unit = { pkgs ->
        val clean = pkgs.filter { it.isNotBlank() }.distinct()
        if (clean.isNotEmpty()) {
            viewModel.unhidePackages(clean)
            if (inspectedPackage in clean && uiState.appListFilter == AppListFilter.HIDDEN) {
                inspectedPackage = null
            }
            coroutineScope.launch {
                toastState.show(getPluralString(Res.plurals.home_apps_unhidden_toast, clean.size, clean.size))
            }
        }
    }
    val unhideAllWithToast: (Int) -> Unit = { count ->
        viewModel.unhideAllPackages()
        if (uiState.appListFilter == AppListFilter.HIDDEN) {
            inspectedPackage = null
        }
        if (count > 0) {
            coroutineScope.launch {
                toastState.show(getPluralString(Res.plurals.home_apps_unhidden_toast, count, count))
            }
        }
    }
    hideConfirmEntry?.let { entry ->
        HideAppConfirmDialog(
            entry = entry,
            onDismiss = { hideConfirmEntry = null },
            onConfirm = {
                hideConfirmEntry = null
                hidePackagesWithToast(listOf(entry.packageName))
            },
        )
    }
    unhideAllConfirmCount?.let { count ->
        UnhideAllConfirmDialog(
            count = count,
            onDismiss = { unhideAllConfirmCount = null },
            onConfirm = {
                unhideAllConfirmCount = null
                unhideAllWithToast(count)
            },
        )
    }
    val onShowDetail: (PatchedAppRecord) -> Unit = { detailRecord = it }
    LaunchedEffect(uiState.isAnalyzing, uiState.apkInfo?.filePath) {
        if (uiState.isAnalyzing || uiState.apkInfo != null) inspectedPackage = null
    }
    LaunchedEffect(uiState.supportedApps, uiState.patchedRecords, inspectedPackage) {
        val pkg = inspectedPackage ?: return@LaunchedEffect
        val stillPresent = uiState.supportedApps.any { it.packageName == pkg } ||
            uiState.patchedRecords.any { it.packageName == pkg }
        if (!stillPresent) inspectedPackage = null
    }
    val openPatchedFolder: (PatchedAppRecord) -> Unit = { record ->
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val parent = File(record.outputApkPath).parentFile
                if (parent != null && parent.exists()) Desktop.getDesktop().open(parent)
            } catch (_: Exception) {}
        }
    }
    var bundleVersionsBySource by remember { mutableStateOf(emptyMap<String, List<BundleRelease>>()) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var preparingPatch by remember { mutableStateOf(false) }
    var patchPrepProgress by remember { mutableStateOf<Pair<String, Float>?>(null) }
    val repatchRecord: (PatchedAppRecord, String, Map<String, BundleChoice>, String?) -> Unit =
        { record, apkPath, overrides, chosenSource ->
            coroutineScope.launch {
                if (viewModel.isBatchRunning()) {
                    viewModel.showError(getString(Res.string.batch_patch_already_running))
                    return@launch
                }
                preparingPatch = true
                patchPrepProgress = null
                try {
                    viewModel.resolvePatchFilesFor(record, overrides, chosenSource) { name, pct ->
                        patchPrepProgress = name to pct
                    }
                        .onSuccess { [files, names] ->
                            detailRecord = null
                            if (isSimple) {
                                val config = viewModel.createSimpleRepatchConfig(record, apkPath, files.map { File(it) }, chosenSource)
                                // Fall back to manual patch selection if the source has no default patches to apply.
                                if (config.enabledPatches.isEmpty()) launchPatch(record, apkPath, files, names)
                                else navController.navigateComplex(PatchingScreenRoute, config)
                            } else {
                                launchPatch(record, apkPath, files, names)
                            }
                        }
                        .onFailure {
                            val userMsg = (it as? PatchException)?.getUserMessage()
                                ?: (it as? AdbException)?.getUserMessage()
                                ?: humanizePatchLoadError(it)
                            viewModel.showError(userMsg)
                        }
                } finally {
                    preparingPatch = false
                    patchPrepProgress = null
                }
            }
        }
    val onQuickRepatch: (PatchedAppRecord) -> Unit = { record ->
        if (!preparingPatch) {
            val inputExists = File(record.inputApkPath).exists()
            val compatible = viewModel.compatiblePatchSourcesFor(record.packageName)
            val preferred = uiState.preferredPatchSourceByPackage[record.packageName]
            val chosenSource = if (isSimple) {
                preferred?.let { pref -> compatible.firstOrNull { it.name.equals(pref, ignoreCase = true) }?.name }
                    ?: compatible.firstOrNull()?.name
            } else {
                null
            }
            if (inputExists && (!isSimple || chosenSource != null) && compatible.isNotEmpty()) {
                repatchRecord(record, record.inputApkPath, emptyMap(), chosenSource)
            } else {
                detailRecord = record
            }
        }
    }
    val activeSources = viewModel.activePatchSources()
    val detailRecordSources = detailRecord?.let { viewModel.activePatchSourcesFor(it) } ?: activeSources
    val detailCompatibleSources = detailRecord?.let { viewModel.compatiblePatchSourcesFor(it.packageName) } ?: emptyList()
    val allDetailSources = (detailRecordSources + detailCompatibleSources).distinctBy { it.name }
    LaunchedEffect(detailRecord?.packageName, allDetailSources.map { it.name }) {
        if (detailRecord == null) return@LaunchedEffect
        bundleVersionsBySource = allDetailSources.associate { src ->
            src.name to viewModel.availableBundleVersions(src.name)
        }
    }
    if (showAddSourceDialog) {
        PatchSourceDialog(
            sources = allSources,
            onDismiss = { showAddSourceDialog = false },
            onSubmit = { source, position ->
                showAddSourceDialog = false
                coroutineScope.launch {
                    patchSourceManager.addSource(source, position - 1)
                    viewModel.retryLoadPatches()
                }
            },
            onShowExisting = { showAddSourceDialog = false },
            onSwitchExisting = { source, preRelease ->
                showAddSourceDialog = false
                viewModel.setSourceChannel(source, preRelease)
            },
        )
    }

    val importSources: (List<PatchSource>) -> Unit = { imported ->
        coroutineScope.launch {
            val added = patchSourceManager.importSources(imported)
            val skipped = imported.size - added
            toastState.show(
                if (skipped == 0) {
                    getPluralString(Res.plurals.sources_import_added, added, added)
                } else {
                    getString(Res.string.sources_import_added_and_skipped, added, skipped)
                }
            )
        }
    }
    val exportSources: () -> Unit = {
        coroutineScope.launch {
            val file = MorpheFilePicker.saveFile(
                title = getString(Res.string.sources_export),
                baseName = "morphe_sources",
                extension = "json",
            ) ?: return@launch
            val message = try {
                withContext(Dispatchers.IO) { file.writeText(writeManagerSources(allSources)) }
                Res.string.sources_export_success
            } catch (e: IOException) {
                Logger.error("Failed to export sources", e)
                Res.string.sources_export_failed
            }
            toastState.show(getString(message))
        }
    }

    var openChangelogToken by remember { mutableIntStateOf(0) }
    var isChangelogOpen by remember { mutableStateOf(false) }

    detailRecord?.let { record ->
        val recordSources = remember(record, allSources) { viewModel.activePatchSourcesFor(record) }
        val compSources = remember(record, allSources) { viewModel.compatiblePatchSourcesFor(record.packageName) }
        val updateInfo = remember(record, uiState.updateInfoByPackage) { viewModel.recallUpdateInfo(record) }
        PatchedAppDetailDialog(
            record = record,
            state = uiState.patchedStates[record.packageName] ?: PatchedAppState.PATCHED,
            deviceInfo = uiState.deviceAppInfo[record.packageName],
            updateInfo = updateInfo,
            supportedApp = uiState.supportedApps.find { it.packageName == record.packageName },
            activeSources = recordSources,
            compatibleSources = compSources,
            allSources = allSources,
            blockedSourceIds = blockedSources.keys,
            bundleVersionsBySource = bundleVersionsBySource,
            isSimple = isSimple,
            onSetSourceEnabled = { id, enabled ->
                coroutineScope.launch {
                    patchSourceManager.setSourceEnabled(id, enabled)
                    viewModel.retryLoadPatches()
                }
            },
            onAddSource = { showAddSourceDialog = true },
            onAddLocalBundle = { path ->
                coroutineScope.launch {
                    patchSourceManager.addSource(
                        PatchSource(
                            id = UUID.randomUUID().toString(),
                            name = File(path).nameWithoutExtension,
                            type = PatchSourceType.LOCAL,
                            filePath = path,
                        )
                    )
                    viewModel.retryLoadPatches()
                }
            },
            onResolveApkVersion = { path -> viewModel.apkVersionOf(path) },
            onIsBundleCached = { name, tag -> viewModel.isBundleCached(name, tag) },
            onSupportedAppFor = { pkg, overrides -> viewModel.supportedAppFor(pkg, overrides) },
            onDownloadBundle = { name, tag, onProgress -> viewModel.downloadBundle(name, tag, onProgress) },
            onDismiss = { detailRecord = null },
            preparingPatch = preparingPatch,
            patchPrepProgress = patchPrepProgress,
            onPatchWith = { apkPath, overrides, chosenSource ->
                repatchRecord(record, apkPath, overrides, chosenSource)
            },
            onForget = { onForget(record.packageName) },
            onOpenFolder = { openPatchedFolder(record) },
            onInstall = { viewModel.installPatchedApp(record.packageName) },
            onUninstall = { onUninstall(record.packageName) },
            installing = uiState.installingPackage == record.packageName,
            uninstalling = uiState.uninstallingPackage == record.packageName,
        )
    }

    val currentEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(currentEntry) {
        viewModel.refreshPatchesIfNeeded()
        viewModel.clearSelectionIfMissing()
    }

    FullScreenDropZone(
        onDragHoverChange = { viewModel.setDragHover(it) },
        onFilesDropped = { viewModel.onFilesDropped(it) },
        enabled = !uiState.isAnalyzing
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val resolvedSnapshot = viewModel.getResolvedSourcesSnapshot()
            // Patch sources providing patches for the selected APK.
            val patchSourcesForSelectedApk: List<String> = uiState.apkInfo?.let { info ->
                val snapshot = resolvedSnapshot ?: return@let null
                snapshot.patchesBySource.entries
                    .filter { [_, patches] ->
                        patches.any { p -> p.compatiblePackages.any { it.name == info.packageName } }
                    }
                    .mapNotNull { [sourceId, _] ->
                        allSources.firstOrNull { it.id == sourceId }?.name
                    }
            } ?: emptyList()

            var selectedSimplePatchSource by remember(uiState.apkInfo?.packageName) { mutableStateOf<String?>(null) }
            val preferredSource = uiState.apkInfo?.packageName?.let { pkg ->
                uiState.preferredPatchSourceByPackage[pkg]
            }
            val effectiveSimplePatchSource = selectedSimplePatchSource?.takeIf { it in patchSourcesForSelectedApk }
                ?: preferredSource?.let { pref ->
                    patchSourcesForSelectedApk.firstOrNull { it.equals(pref, ignoreCase = true) }
                }
                ?: patchSourcesForSelectedApk.firstOrNull()

            val effectiveApkInfo = remember(uiState.apkInfo, effectiveSimplePatchSource, resolvedSnapshot, isSimple) {
                val apk = uiState.apkInfo ?: return@remember null
                if (!isSimple) return@remember apk
                val sourceName = effectiveSimplePatchSource ?: return@remember apk
                val sourceId = allSources.firstOrNull { it.name.equals(sourceName, ignoreCase = true) }?.id
                    ?: return@remember apk
                val patches = resolvedSnapshot?.patchesBySource?.get(sourceId)
                    ?: return@remember apk
                val relevantPatches = patches.filter { p ->
                    p.compatiblePackages.any { it.name == apk.packageName }
                }
                val app = SupportedAppCatalog.extractSupportedAppsFromMetadata(relevantPatches)
                    .firstOrNull { it.packageName == apk.packageName }
                (val status, val suggestedVersion, val requiredBuildCodes) = if (app != null) {
                    resolveVersionStatus(apk.versionName, app, apk.versionCode)
                } else {
                    VersionResolution(VersionStatus.UNKNOWN, null)
                }
                apk.copy(
                    versionStatus = status,
                    suggestedVersion = suggestedVersion,
                    requiredBuildCodes = requiredBuildCodes,
                    isUnsupportedApp = app == null,
                    formFactor = app?.formFactor ?: apk.formFactor,
                )
            }
            val activeApkInfo = effectiveApkInfo ?: uiState.apkInfo

            var showVersionWarningDialog by remember { mutableStateOf(false) }

            if (showVersionWarningDialog && activeApkInfo != null) {
                VersionWarningDialog(
                    versionStatus = activeApkInfo.versionStatus,
                    currentVersion = activeApkInfo.versionName,
                    requiredBuildCodes = activeApkInfo.requiredBuildCodes,
                    currentBuildCode = activeApkInfo.versionCode?.toString(),
                    onConfirm = {
                        showVersionWarningDialog = false
                        proceedToPatching(
                            apkInfo = activeApkInfo,
                            viewModel = viewModel,
                            navController = navController,
                            isSimple = isSimple,
                            selectedPatchSource = effectiveSimplePatchSource,
                            coroutineScope = coroutineScope,
                        )
                    },
                    onDismiss = { showVersionWarningDialog = false }
                )
            }

            val patchesLoaded = !uiState.isLoadingPatches && viewModel.getCachedPatchesFile() != null
            val onRetry: () -> Unit = { viewModel.retryLoadPatches() }
            val onClearClick: () -> Unit = { viewModel.clearSelection() }
            val onChangeClick: () -> Unit = {
                coroutineScope.launch {
                    val files = openFilesPicker().orEmpty()
                    when {
                        files.size >= 2 -> viewModel.enqueueApkFiles(files)
                        files.size == 1 -> viewModel.onFileSelected(files.first())
                    }
                }
            }
            val onContinueClick: () -> Unit = {
                if (viewModel.isBatchRunning()) {
                    coroutineScope.launch {
                        viewModel.showError(getString(Res.string.batch_patch_already_running))
                    }
                } else {
                    handleContinue(
                        uiState = if (activeApkInfo != null) uiState.copy(apkInfo = activeApkInfo) else uiState,
                        viewModel = viewModel,
                        navController = navController,
                        isSimple = isSimple,
                        selectedPatchSource = effectiveSimplePatchSource,
                        coroutineScope = coroutineScope,
                    ) {
                        showVersionWarningDialog = true
                    }
                }
            }

            // Map of package names to their providing patch sources.
            val sourceNamesByPackage: Map<String, List<String>> = if (resolvedSnapshot == null) {
                emptyMap()
            } else {
                val sourceIdToName = allSources.associate { (val id, val name) -> id to name }
                val accum = mutableMapOf<String, MutableList<String>>()
                resolvedSnapshot.patchesBySource.forEach { [sourceId, patches] ->
                    val name = sourceIdToName[sourceId] ?: return@forEach
                    val packages = patches.flatMap { it.compatiblePackages.map { p -> p.name } }
                        .filter { it.isNotBlank() }
                        .toSet()
                    packages.forEach { pkg ->
                        accum.getOrPut(pkg) { mutableListOf() }.add(name)
                    }
                }
                accum
            }
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    HeaderBar(
                        uiState = uiState,
                        onRetry = onRetry,
                        selectedPage = uiState.selectedPage,
                        onSelectPage = openPage,
                    )

                    // Until the back stack state arrives, key on the entry already showing, so the
                    // body is not built a second time on startup.
                    key(currentEntry ?: navController.currentBackStackEntry) {
                        // The first showing appears at once; coming back to this screen fades it in.
                        var contentVisible by remember { mutableStateOf(!homeBodyShown) }
                        LaunchedEffect(Unit) {
                            contentVisible = true
                            homeBodyShown = true
                            startBackgroundMotion()
                        }

                        AnimatedVisibility(
                            visible = contentVisible,
                            enter = fadeIn(tween(Defaults.SCREEN_ENTER_DURATION)) +
                                scaleIn(
                                    initialScale = Defaults.DIALOG_SCALE,
                                    animationSpec = tween(Defaults.SCREEN_ENTER_DURATION, easing = FastOutSlowInEasing)
                                ),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                        HomeBanners(
                            uiState = uiState,
                            appUpdateState = appUpdateState,
                            installation = appUpdateManager.installation,
                            isPatching = isPatching,
                            hideUpdateBanner = isChangelogOpen && uiState.selectedPage == HomePage.SETTINGS,
                            blockedSourcesCount = blockedSources.size,
                            onStartUpdate = { info ->
                                appUpdateManager.startUpdate(info, { isPatching }, exitApplication)
                            },
                            onCancelUpdate = { appUpdateManager.cancelDownload() },
                            onRestartToUpdate = { appUpdateManager.applyStagedUpdate(exitApplication) },
                            onRetryUpdate = { info ->
                                val failedStaged = (appUpdateState as? AppUpdateState.Failed)?.staged
                                if (failedStaged != null) {
                                    appUpdateManager.applyStagedUpdate(exitApplication)
                                } else {
                                    appUpdateManager.startUpdate(info, { isPatching }, exitApplication)
                                }
                            },
                            onDismissUpdateError = { appUpdateManager.clearError() },
                            onDismissSourceUpdate = { viewModel.dismissSourceUpdateBanner() },
                            onDismissUpdateSession = { viewModel.dismissUpdateForSession() },
                            onDismissUpdateVersion = { viewModel.dismissUpdateForVersion() },
                            onDismissMultiSourceHint = { viewModel.dismissMultiSourceHint() },
                            onManageSources = { openPage(HomePage.SOURCES) },
                            onShowChangelog = {
                                isChangelogOpen = true
                                openChangelogToken++
                                openPage(HomePage.SETTINGS)
                            },
                            batchState = batchState,
                            savedBatchQueue = savedBatchQueue,
                            onOpenBatch = { viewModel.openBatchQueue() },
                            onDismissBatch = { batchPatchCoordinator.clear() },
                        )
                        val pages = pageOrder
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = false,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            key = { index -> pages[index] }
                        ) { index ->
                            when (pages[index]) {
                                HomePage.SOURCES -> {
                                    val snapshot = viewModel.getResolvedSourcesSnapshot()
                                    val details = remember(snapshot) { snapshot.sourceDetailsMap() }
                                    val openSourceScreen: (String, Boolean) -> Unit = { sourceId, changelogOnly ->
                                        coroutineScope.launch {
                                            patchSourceManager.switchSource(sourceId)
                                            navController.navigate(PatchesScreenRoute(showChangelogOnly = changelogOnly))
                                        }
                                    }
                                    SourcesPage(
                                        sources = allSources,
                                        blockedSources = blockedSources,
                                        sourceDetails = details,
                                        sortMode = uiState.sourceSortMode,
                                        onSortModeChange = viewModel::setSourceSortMode,
                                        totalPatches = snapshot?.unionPatches?.size ?: 0,
                                        totalApps = remember(details) { details.values.flatMap { d -> d.apps.map { it.packageName } }.toSet().size },
                                        onChannelChange = { source, preRelease -> viewModel.setSourceChannel(source, preRelease) },
                                        onFollowLatest = { source -> viewModel.followLatest(source) },
                                        sourceVersions = snapshot.sourceVersionMap(),
                                        sourceUpdates = snapshot.sourceUpdateMap(),
                                        sourceErrors = snapshot.sourceErrorMap(),
                                        sourceSigningKeyFingerprints = snapshot.sourceSigningKeyFingerprintMap(),
                                        sourceSigningKeys = snapshot.sourceSigningKeyMap(),
                                        sourceSignerChanged = snapshot.sourceSignerChangedMap(),
                                        onTrustSigningKey = { sourceId, newKey ->
                                            coroutineScope.launch {
                                                patchSourceManager.trustNewSigningKey(sourceId, newKey)
                                                viewModel.retryLoadPatches()
                                            }
                                        },
                                        isLoading = uiState.isUpdatingSources,
                                        reloadingSourceIds = uiState.reloadingSourceIds,
                                        onToggleEnabled = { id, enabled ->
                                            coroutineScope.launch {
                                                patchSourceManager.setSourceEnabled(id, enabled)
                                            }
                                        },
                                        onAdd = { source, position ->
                                            coroutineScope.launch { patchSourceManager.addSource(source, position - 1) }
                                        },
                                        onImport = importSources,
                                        onExport = exportSources,
                                        onEdit = { updated, orderedIds ->
                                            coroutineScope.launch {
                                                patchSourceManager.updateSource(updated)
                                                orderedIds?.let { patchSourceManager.reorderSources(it) }
                                            }
                                        },
                                        onRemove = { id ->
                                            coroutineScope.launch { patchSourceManager.removeSource(id) }
                                        },
                                        onReorder = { orderedIds ->
                                            coroutineScope.launch {
                                                patchSourceManager.reorderSources(orderedIds)
                                            }
                                        },
                                        onOpenPatches = if (isSimple) null else openSourceScreen,
                                        onRefresh = { viewModel.retryLoadPatches(forceRefresh = true) },
                                        onRefreshSource = { id -> viewModel.refreshSource(id) },
                                        enabled = !uiState.isAnalyzing,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                HomePage.APPS -> {
                                    HomeSplitLayout(
                                        uiState = if (activeApkInfo != null) uiState.copy(apkInfo = activeApkInfo) else uiState,
                                        sourceNamesByPackage = sourceNamesByPackage,
                                        patchSourcesForSelectedApk = patchSourcesForSelectedApk,
                                        selectedPatchSource = effectiveSimplePatchSource,
                                        onSelectPatchSource = { source ->
                                            selectedSimplePatchSource = source
                                            uiState.apkInfo?.packageName?.let { pkg ->
                                                viewModel.setPreferredPatchSource(pkg, source)
                                            }
                                        },
                                        patchesLoaded = patchesLoaded,
                                        onSortModeChange = { viewModel.setSortMode(it) },
                                        onShowDetail = onShowDetail,
                                        onFilterChange = { viewModel.setAppListFilter(it) },
                                        onPinFilter = { viewModel.pinAppListFilter(it) },
                                        onRetry = onRetry,
                                        onManageSources = { openPage(HomePage.SOURCES) },
                                        onClearClick = onClearClick,
                                        onChangeClick = onChangeClick,
                                        onContinueClick = onContinueClick,
                                        isSimple = isSimple,
                                        hasPendingBatchQueue = hasPendingBatchQueue,
                                        isBatchRunning = isBatchRunning,
                                        onPatchOutdatedAll = { viewModel.enqueueOutdatedApps() },
                                        onBatchPatchSelected = { pkgs ->
                                            viewModel.enqueueBatchTargets(pkgs.map { BatchTarget(it) })
                                        },
                                        onRequestHideApp = { hideConfirmEntry = it },
                                        onHidePackages = hidePackagesWithToast,
                                        onUnhidePackages = unhidePackagesWithToast,
                                        onRequestUnhideAll = { unhideAllConfirmCount = it },
                                        selectedPackage = inspectedPackage,
                                        onSelectPackage = { inspectedPackage = it },
                                        groupBySource = uiState.groupBySource,
                                        onGroupBySourceChange = { viewModel.setGroupBySource(it) },
                                        sourceOrder = allSources.map { it.name },
                                        onQuickRepatch = onQuickRepatch,
                                        onInstallPatched = { viewModel.installPatchedApp(it) },
                                        onOpenPatchedFolder = openPatchedFolder,
                                        installingPackage = uiState.installingPackage,
                                        preparingPatch = preparingPatch,
                                        patchPrepProgress = patchPrepProgress,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                HomePage.SETTINGS -> {
                                    SettingsPage(
                                        showBackHeader = false,
                                        openChangelogToken = openChangelogToken,
                                        onChangelogVisibleChange = { isChangelogOpen = it },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

                FullWindowDropOverlay(
                    visible = uiState.isDragHovering && uiState.selectedPage == HomePage.APPS && !uiState.isAnalyzing,
                )

                // Custom error notification bar replacing Material3 Snackbar.
                uiState.error?.let { error ->
                    MorpheErrorBar(
                        message = error,
                        onDismiss = { viewModel.clearError() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                    )
                }

            }
        }
    }
}
