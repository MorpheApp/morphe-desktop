/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.gui.ui.screens.home.HomeUiState

@Composable
internal fun HomeSplitLayout(
    uiState: HomeUiState,
    padding: Dp,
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
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .padding(
                start = 10.dp,
                end = padding,
                top = 4.dp,
                bottom = padding,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val bodyViewport = this.maxHeight
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(padding),
            verticalAlignment = Alignment.Top,
        ) {
            SupportedAppsListPane(
                supportedApps = uiState.supportedApps,
                patchedStates = uiState.patchedStates,
                patchedRecords = uiState.patchedRecords,
                deviceAppInfo = uiState.deviceAppInfo,
                updateInfoByPackage = uiState.updateInfoByPackage,
                selectedApk = uiState.apkInfo,
                sortMode = uiState.sortMode,
                onSortModeChange = onSortModeChange,
                onShowDetail = onShowDetail,
                filter = uiState.appListFilter,
                onFilterChange = onFilterChange,
                pinnedFilter = uiState.pinnedAppListFilter,
                onPinFilter = onPinFilter,
                sourceNamesByPackage = sourceNamesByPackage,
                isLoading = uiState.isLoadingPatches,
                loadError = uiState.patchLoadError,
                onRetry = onRetry,
                onManageSources = onManageSources,
                isSimple = isSimple,
                onPatchOutdatedAll = onPatchOutdatedAll,
                onBatchPatchSelected = onBatchPatchSelected,
                hasPendingBatchQueue = hasPendingBatchQueue,
                isBatchRunning = isBatchRunning,
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(max = bodyViewport),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .align(Alignment.CenterVertically)
                    .heightIn(max = bodyViewport)
                    .padding(top = 16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MiddleContent(
                    uiState = uiState,
                    patchesLoaded = patchesLoaded,
                    onClearClick = onClearClick,
                    onChangeClick = onChangeClick,
                    onContinueClick = onContinueClick,
                    patchSourceNames = patchSourcesForSelectedApk,
                    selectedPatchSource = selectedPatchSource,
                    onSelectPatchSource = onSelectPatchSource,
                    isSimple = isSimple,
                )
            }
        }
    }
}
