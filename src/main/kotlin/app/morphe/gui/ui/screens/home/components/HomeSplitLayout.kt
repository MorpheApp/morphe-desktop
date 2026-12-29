/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.gui.ui.screens.home.HomeUiState

/** Responsive Master-Detail workspace: adaptive card grid + fixed 340–380dp smart inspector. */
@Composable
internal fun HomeSplitLayout(
    uiState: HomeUiState,
    sourceNamesByPackage: Map<String, List<String>>,
    patchSourcesForSelectedApk: List<String>,
    patchesLoaded: Boolean,
    onSortModeChange: (HomeAppSortMode) -> Unit,
    onShowDetail: (PatchedAppRecord) -> Unit,
    onFilterChange: (AppListFilter) -> Unit,
    onPinFilter: (AppListFilter) -> Unit,
    onRetry: () -> Unit,
    onManageSources: () -> Unit,
    onClearClick: () -> Unit,
    onChangeClick: () -> Unit,
    onContinueClick: () -> Unit,
    selectedPatchSource: String? = null,
    onSelectPatchSource: ((String) -> Unit)? = null,
    isSimple: Boolean = false,
    hasPendingBatchQueue: Boolean = false,
    isBatchRunning: Boolean = false,
    onPatchOutdatedAll: () -> Unit = {},
    onBatchPatchSelected: (List<String>) -> Unit = {},
    onRequestHideApp: (HomeAppEntry) -> Unit = {},
    onHidePackages: (List<String>) -> Unit = {},
    onUnhidePackages: (List<String>) -> Unit = {},
    onRequestUnhideAll: (Int) -> Unit = {},
    selectedPackage: String? = null,
    onSelectPackage: (String?) -> Unit = {},
    groupBySource: Boolean = uiState.groupBySource,
    onGroupBySourceChange: (Boolean) -> Unit = {},
    sourceOrder: List<String> = emptyList(),
    onQuickRepatch: (PatchedAppRecord) -> Unit = onShowDetail,
    onInstallPatched: (String) -> Unit = {},
    onOpenPatchedFolder: (PatchedAppRecord) -> Unit = {},
    installingPackage: String? = null,
    preparingPatch: Boolean = false,
    patchPrepProgress: Pair<String, Float>? = null,
    modifier: Modifier = Modifier,
) {
    val entries = remember(
        uiState.supportedApps,
        uiState.patchedRecords,
        uiState.patchedStates,
        uiState.deviceAppInfo,
        uiState.updateInfoByPackage,
        sourceNamesByPackage,
    ) {
        buildHomeAppEntries(
            supportedApps = uiState.supportedApps,
            patchedRecords = uiState.patchedRecords,
            patchedStates = uiState.patchedStates,
            deviceAppInfo = uiState.deviceAppInfo,
            updateInfoByPackage = uiState.updateInfoByPackage,
            sourceNamesByPackage = sourceNamesByPackage,
        )
    }

    val inspectedEntry = remember(entries, selectedPackage) {
        selectedPackage?.let { pkg -> entries.firstOrNull { it.packageName == pkg } }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val inspectorWidth = homeInspectorWidth(maxWidth)

        Row(modifier = Modifier.fillMaxSize()) {
            SupportedAppsListPane(
                entries = entries,
                selectedApk = uiState.apkInfo,
                selectedPackage = if (uiState.isAnalyzing) null else selectedPackage,
                onSelectPackage = onSelectPackage,
                onQuickRepatch = onQuickRepatch,
                filter = uiState.appListFilter,
                onFilterChange = onFilterChange,
                pinnedFilter = uiState.pinnedAppListFilter,
                onPinFilter = onPinFilter,
                groupBySource = groupBySource,
                onGroupBySourceChange = onGroupBySourceChange,
                sourceOrder = sourceOrder,
                isLoading = uiState.isLoadingPatches,
                loadError = uiState.patchLoadError,
                onRetry = onRetry,
                onManageSources = onManageSources,
                sortMode = uiState.sortMode,
                onSortModeChange = onSortModeChange,
                onBatchPatchSelected = onBatchPatchSelected,
                hiddenPackages = uiState.hiddenPackages,
                onRequestHideApp = onRequestHideApp,
                onHidePackages = onHidePackages,
                onUnhidePackages = onUnhidePackages,
                onRequestUnhideAll = onRequestUnhideAll,
                hasPendingBatchQueue = hasPendingBatchQueue,
                isBatchRunning = isBatchRunning,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp),
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )

            HomeInspectorPane(
                uiState = uiState,
                entries = entries,
                inspectedEntry = inspectedEntry,
                patchesLoaded = patchesLoaded,
                patchSourceNames = patchSourcesForSelectedApk,
                selectedPatchSource = selectedPatchSource,
                onSelectPatchSource = onSelectPatchSource,
                isSimple = isSimple,
                isBatchRunning = isBatchRunning,
                onSelectPackage = onSelectPackage,
                onClearApk = onClearClick,
                onBrowseClick = onChangeClick,
                onContinueClick = onContinueClick,
                onQuickRepatch = onQuickRepatch,
                onInstallPatched = onInstallPatched,
                onOpenPatchedFolder = onOpenPatchedFolder,
                onOpenFullOptions = onShowDetail,
                onPatchOutdatedAll = onPatchOutdatedAll,
                hiddenPackages = uiState.hiddenPackages,
                onRequestHideApp = onRequestHideApp,
                onUnhideApp = { entry -> onUnhidePackages(listOf(entry.packageName)) },
                installingPackage = installingPackage,
                preparingPatch = preparingPatch,
                patchPrepProgress = patchPrepProgress,
                modifier = Modifier
                    .width(inspectorWidth)
                    .fillMaxHeight(),
            )
        }
    }
}

internal fun homeInspectorWidth(maxWidth: Dp): Dp = when {
    maxWidth < 980.dp -> 340.dp
    maxWidth < 1260.dp -> 350.dp
    maxWidth < 1600.dp -> 360.dp
    else -> 380.dp
}
