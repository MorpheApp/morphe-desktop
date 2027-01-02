/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.foundation.v2.maxScrollOffset
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.gui.LocalShowMoreAppsCard
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.MorpheDropdown
import app.morphe.gui.ui.components.MorpheDropdownItem
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheSearchEmptyState
import app.morphe.gui.ui.components.SlimSearchField
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.ApkInfo
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.gui.ui.theme.panelFill
import app.morphe.gui.util.AppIconSource
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Adaptive multi-column catalog pane with unified pinnable filters, grouping, and floating multi-select. */
@Composable
internal fun SupportedAppsListPane(
    entries: List<HomeAppEntry>,
    selectedApk: ApkInfo? = null,
    selectedPackage: String? = null,
    onSelectPackage: (String?) -> Unit = {},
    onQuickRepatch: (PatchedAppRecord) -> Unit = {},
    filter: AppListFilter = AppListFilter.ALL,
    onFilterChange: (AppListFilter) -> Unit = {},
    pinnedFilter: AppListFilter = AppListFilter.ALL,
    onPinFilter: (AppListFilter) -> Unit = {},
    groupBySource: Boolean = false,
    onGroupBySourceChange: (Boolean) -> Unit = {},
    sourceOrder: List<String> = emptyList(),
    isLoading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    onManageSources: () -> Unit = {},
    sortMode: HomeAppSortMode = HomeAppSortMode.RECOMMENDED,
    onSortModeChange: (HomeAppSortMode) -> Unit = {},
    onBatchPatchSelected: (List<String>) -> Unit = {},
    hiddenPackages: Set<String> = emptySet(),
    onRequestHideApp: (HomeAppEntry) -> Unit = {},
    onHidePackages: (List<String>) -> Unit = {},
    onUnhidePackages: (List<String>) -> Unit = {},
    onRequestUnhideAll: (Int) -> Unit = {},
    hasPendingBatchQueue: Boolean = false,
    isBatchRunning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var isSelecting by remember { mutableStateOf(false) }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCommunityNoticeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isBatchRunning) {
        if (isBatchRunning && isSelecting) {
            isSelecting = false
            selectedPackages = emptySet()
        }
    }

    val configRepo: ConfigRepository = koinInject()
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val showMoreAppsCard = LocalShowMoreAppsCard.current.value

    val readyDevice = DeviceMonitor.state.collectAsState().value.selectedDevice?.takeIf { it.isReady }
    val deviceId = readyDevice?.id

    val [visibleEntries, hiddenEntries] = remember(entries, hiddenPackages) {
        partitionHomeAppEntries(entries, hiddenPackages)
    }
    val isHiddenTab = filter == AppListFilter.HIDDEN
    val activeBaseEntries = if (isHiddenTab) hiddenEntries else visibleEntries

    val allCount = visibleEntries.size
    val patchedCount = remember(visibleEntries) { visibleEntries.count { it.isPatched } }
    val updateCount = remember(visibleEntries) { visibleEntries.count { it.hasUpdate } }
    val onDeviceCount = remember(visibleEntries) { visibleEntries.count { it.isOnDevice } }
    val hiddenCount = hiddenEntries.size
    val availableSourceCount = remember(activeBaseEntries) {
        activeBaseEntries.flatMap { it.sourceNames }.map { it.lowercase() }.toSet().size
    }

    val filtered = remember(activeBaseEntries, filter, searchQuery, sortMode) {
        filterAndSortHomeAppEntries(activeBaseEntries, filter, searchQuery, sortMode)
    }
    val filteredHiddenMatches = remember(hiddenEntries, filter, searchQuery, sortMode) {
        filterHiddenSearchMatches(hiddenEntries, filter, searchQuery, sortMode)
    }
    val groups = remember(filtered, groupBySource, sourceOrder) {
        if (groupBySource) groupHomeAppEntriesBySource(filtered, sourceOrder) else emptyList()
    }
    val visiblePackages = remember(filtered) { filtered.map { it.packageName } }
    LaunchedEffect(filter) {
        isSelecting = false
        selectedPackages = emptySet()
    }
    LaunchedEffect(visiblePackages) {
        if (selectedPackages.isNotEmpty()) {
            val valid = visiblePackages.toSet()
            selectedPackages = selectedPackages.intersect(valid)
        }
    }
    val toggleSelection: (String) -> Unit = { pkg ->
        selectedPackages = if (pkg in selectedPackages) selectedPackages - pkg else selectedPackages + pkg
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Unified toolbar that flows cleanly down to the 900dp minimum window width.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            AppListFilterChips(
                filter = filter,
                onSelect = onFilterChange,
                pinned = pinnedFilter,
                onPin = onPinFilter,
                allCount = allCount,
                patchedCount = patchedCount,
                updateCount = updateCount,
                onDeviceCount = onDeviceCount,
                hiddenCount = hiddenCount,
                hasReadyDevice = readyDevice != null,
            )

            if (activeBaseEntries.size > 4 || hiddenCount > 0 || searchQuery.isNotBlank()) {
                Box(modifier = Modifier.weight(1f).widthIn(min = 160.dp, max = 260.dp)) {
                    SlimSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = stringResource(Res.string.filter_apps_hint),
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            if (isHiddenTab && hiddenEntries.isNotEmpty() && !isSelecting) {
                MorpheButton(
                    label = stringResource(Res.string.home_action_unhide_all),
                    icon = MorpheIcons.Visibility,
                    variant = MorpheButtonVariant.OUTLINED,
                    size = MorpheButtonSize.COMPACT,
                    onClick = { onRequestUnhideAll(hiddenEntries.size) },
                )
            }

            if (availableSourceCount > 1 || groupBySource) {
                MorpheChoiceChip(
                    text = stringResource(Res.string.home_group_by_source),
                    active = groupBySource,
                    icon = MorpheIcons.Category,
                    onClick = { onGroupBySourceChange(!groupBySource) },
                )
            }

            if (filtered.isNotEmpty() && !isBatchRunning) {
                MorpheChoiceChip(
                    text = stringResource(Res.string.batch_home_multiselect_toggle),
                    active = isSelecting,
                    icon = MorpheIcons.Checklist,
                    onClick = {
                        isSelecting = !isSelecting
                        if (!isSelecting) selectedPackages = emptySet()
                    },
                )
            }

            MorpheDropdown(
                label = sortMode.label,
                items = HomeAppSortMode.entries.map { mode ->
                    MorpheDropdownItem(mode.label) { onSortModeChange(mode) }
                },
                modifier = Modifier.width(156.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 275.dp),
                        modifier = Modifier.fillMaxSize().padding(end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(count = 8) { idx ->
                            SkeletonAppCard(staggerOffsetMs = idx * 90)
                        }
                    }
                }
                loadError != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(top = 36.dp, end = 16.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.home_list_load_failed),
                            style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MorpheTheme.colors.error,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = loadError,
                            style = MorpheTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MorpheButton(
                                onClick = onRetry,
                                label = stringResource(Res.string.retry),
                                variant = MorpheButtonVariant.OUTLINED,
                                size = MorpheButtonSize.COMPACT,
                            )
                            MorpheButton(
                                onClick = onManageSources,
                                label = stringResource(Res.string.home_header_manage_sources_button),
                                variant = MorpheButtonVariant.OUTLINED,
                                size = MorpheButtonSize.COMPACT,
                            )
                        }
                    }
                }
                filtered.isEmpty() && filteredHiddenMatches.isEmpty() -> {
                    if (searchQuery.isBlank() && filter == AppListFilter.ALL && visibleEntries.isEmpty() && hiddenEntries.isNotEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
                        ) {
                            Icon(
                                imageVector = MorpheIcons.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(Res.string.home_all_apps_hidden_title),
                                style = MorpheTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(Res.string.home_all_apps_hidden_subtitle),
                                style = MorpheTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MorpheButton(
                                    label = pluralStringResource(
                                        Res.plurals.home_show_hidden_apps_count,
                                        hiddenEntries.size,
                                        hiddenEntries.size,
                                    ),
                                    icon = MorpheIcons.Visibility,
                                    variant = MorpheButtonVariant.FILLED,
                                    size = MorpheButtonSize.COMPACT,
                                    onClick = { onFilterChange(AppListFilter.HIDDEN) },
                                )
                                MorpheButton(
                                    label = stringResource(Res.string.home_action_unhide_all),
                                    variant = MorpheButtonVariant.OUTLINED,
                                    size = MorpheButtonSize.COMPACT,
                                    onClick = { onRequestUnhideAll(hiddenEntries.size) },
                                )
                            }
                        }
                    } else {
                        val trimmedQuery = searchQuery.trim()
                        val emptyTitle = when {
                            trimmedQuery.isNotEmpty() -> stringResource(Res.string.no_matches)
                            filter == AppListFilter.HIDDEN -> stringResource(Res.string.home_no_hidden_apps)
                            filter == AppListFilter.PATCHED -> stringResource(Res.string.home_your_apps_empty_title)
                            else -> stringResource(Res.string.home_list_no_supported_apps)
                        }
                        val emptySubtitle = when {
                            trimmedQuery.isNotEmpty() -> stringResource(Res.string.home_list_no_apps_match, trimmedQuery)
                            filter == AppListFilter.PATCHED -> stringResource(Res.string.home_your_apps_empty_subtitle)
                            else -> null
                        }
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            MorpheSearchEmptyState(
                                title = emptyTitle,
                                subtitle = emptySubtitle,
                                icon = if (trimmedQuery.isNotEmpty()) MorpheIcons.Search else null,
                            )
                        }
                    }
                }
                else -> {
                    val gridState = rememberLazyGridState()
                    val otherLabel = stringResource(Res.string.home_group_other)
                    val hiddenSectionTitle = stringResource(Res.string.hidden)
                    val showMoreAppsFooter = showMoreAppsCard && searchQuery.isBlank() && !isSelecting && filter == AppListFilter.ALL
                    val density = LocalDensity.current
                    val spacingPx = with(density) { 10.dp.roundToPx() }
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columns = remember(constraints.maxWidth, density) {
                            with(density) {
                                computeCatalogGridColumns(
                                    availableWidthPx = constraints.maxWidth - 16.dp.roundToPx(),
                                    minCellWidthPx = 275.dp.roundToPx(),
                                    spacingPx = 10.dp.roundToPx(),
                                )
                            }
                        }
                        val groupCounts = remember(groups) { groups.map { it.entries.size } }
                        val catalogRows = remember(
                            columns,
                            groupBySource,
                            filtered.size,
                            groupCounts,
                            filteredHiddenMatches.size,
                            showMoreAppsFooter,
                        ) {
                            buildCatalogGridRows(
                                columns = columns,
                                groupBySource = groupBySource,
                                flatItemCount = filtered.size,
                                groupItemCounts = groupCounts,
                                includeMoreAppsFooter = showMoreAppsFooter,
                                hiddenSearchItemCount = filteredHiddenMatches.size,
                            )
                        }
                        val scrollbarAdapter = rememberCatalogGridScrollbarAdapter(
                            state = gridState,
                            rows = catalogRows,
                            spacingPx = spacingPx,
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(
                                end = 16.dp,
                                bottom = if (isSelecting) 76.dp else 12.dp,
                            ),
                        ) {
                            if (groupBySource) {
                                groups.forEach { (val sourceName, val groupEntries = entries) ->
                                    val headerKey = "header_${sourceName ?: "other"}"
                                    item(
                                        key = headerKey,
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        SourceGroupHeader(
                                            title = sourceName ?: otherLabel,
                                            count = groupEntries.size,
                                        )
                                    }
                                    items(
                                        items = groupEntries,
                                        key = { it.packageName },
                                    ) { entry ->
                                        CatalogGridCard(
                                            entry = entry,
                                            selectedApk = selectedApk,
                                            deviceId = deviceId,
                                            isInspected = selectedPackage == entry.packageName,
                                            isSelecting = isSelecting,
                                            isSelected = entry.packageName in selectedPackages,
                                            onClick = {
                                                if (isSelecting) {
                                                    toggleSelection(entry.packageName)
                                                } else {
                                                    onSelectPackage(
                                                        if (selectedPackage == entry.packageName) null
                                                        else entry.packageName
                                                    )
                                                }
                                            },
                                            onUpdateClick = entry.patchedRecord?.let { record -> { onQuickRepatch(record) } },
                                            isHidden = isHiddenTab,
                                            onToggleHidden = {
                                                if (isHiddenTab) onUnhidePackages(listOf(entry.packageName))
                                                else onRequestHideApp(entry)
                                            },
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = filtered,
                                    key = { it.packageName },
                                ) { entry ->
                                    CatalogGridCard(
                                        entry = entry,
                                        selectedApk = selectedApk,
                                        deviceId = deviceId,
                                        isInspected = selectedPackage == entry.packageName,
                                        isSelecting = isSelecting,
                                        isSelected = entry.packageName in selectedPackages,
                                        onClick = {
                                            if (isSelecting) {
                                                toggleSelection(entry.packageName)
                                            } else {
                                                onSelectPackage(
                                                    if (selectedPackage == entry.packageName) null
                                                    else entry.packageName
                                                )
                                            }
                                        },
                                        onUpdateClick = entry.patchedRecord?.let { record -> { onQuickRepatch(record) } },
                                        isHidden = isHiddenTab,
                                        onToggleHidden = {
                                            if (isHiddenTab) onUnhidePackages(listOf(entry.packageName))
                                            else onRequestHideApp(entry)
                                        },
                                    )
                                }
                            }

                            if (filteredHiddenMatches.isNotEmpty()) {
                                item(
                                    key = "header_search_hidden",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    SourceGroupHeader(
                                        title = hiddenSectionTitle,
                                        count = filteredHiddenMatches.size,
                                    )
                                }
                                items(
                                    items = filteredHiddenMatches,
                                    key = { "hidden_search_${it.packageName}" },
                                ) { entry ->
                                    CatalogGridCard(
                                        entry = entry,
                                        selectedApk = selectedApk,
                                        deviceId = deviceId,
                                        isInspected = selectedPackage == entry.packageName,
                                        isSelecting = false,
                                        isSelected = false,
                                        onClick = {
                                            onSelectPackage(
                                                if (selectedPackage == entry.packageName) null
                                                else entry.packageName
                                            )
                                        },
                                        onUpdateClick = entry.patchedRecord?.let { record -> { onQuickRepatch(record) } },
                                        isHidden = true,
                                        onToggleHidden = { onUnhidePackages(listOf(entry.packageName)) },
                                        modifier = Modifier.graphicsLayer { alpha = 0.6f },
                                    )
                                }
                            }

                            if (showMoreAppsFooter) {
                                item(
                                    key = "more_apps_divider",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(9.dp),
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        HorizontalDivider(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 2.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        )
                                    }
                                }
                                item(key = "more_apps_card") {
                                    MoreAppsCard(
                                        onClick = {
                                            coroutineScope.launch {
                                                val config = configRepo.loadConfig()
                                                if (config.communityNoticeAcknowledged) {
                                                    uriHandler.openUri(AppConstants.COMMUNITY_PATCHES_URL)
                                                } else {
                                                    showCommunityNoticeDialog = true
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        VerticalScrollbar(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = 4.dp, bottom = 12.dp, end = 4.dp),
                            adapter = scrollbarAdapter,
                            style = MorpheScrollbarStyle(),
                        )
                    }
                }
            }

            // Floating bottom multi-select bar so entering selection never shifts the grid.
            this@Column.AnimatedVisibility(
                visible = isSelecting,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val allVisibleSelected = visiblePackages.isNotEmpty() && visiblePackages.all { it in selectedPackages }
                MorphePanel(
                    color = panelFill,
                    border = outlineStroke(MorpheTheme.colors.primary.copy(alpha = 0.45f)),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pluralStringResource(Res.plurals.batch_selected_count, selectedPackages.size, selectedPackages.size),
                            style = MorpheTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (visiblePackages.isNotEmpty()) {
                            MorpheButton(
                                label = stringResource(
                                    if (allVisibleSelected) Res.string.batch_home_multiselect_deselect_all
                                    else Res.string.batch_home_multiselect_select_all
                                ),
                                variant = MorpheButtonVariant.GHOST,
                                size = MorpheButtonSize.COMPACT,
                                onClick = {
                                    selectedPackages = if (allVisibleSelected) {
                                        selectedPackages - visiblePackages.toSet()
                                    } else {
                                        selectedPackages + visiblePackages
                                    }
                                },
                            )
                        }
                        MorpheButton(
                            label = stringResource(Res.string.cancel),
                            variant = MorpheButtonVariant.GHOST,
                            size = MorpheButtonSize.COMPACT,
                            onClick = {
                                isSelecting = false
                                selectedPackages = emptySet()
                            },
                        )
                        if (isHiddenTab) {
                            MorpheButton(
                                label = stringResource(Res.string.unhide),
                                icon = MorpheIcons.Visibility,
                                variant = MorpheButtonVariant.FILLED,
                                size = MorpheButtonSize.COMPACT,
                                enabled = selectedPackages.isNotEmpty(),
                                onClick = {
                                    val chosen = selectedPackages.toList()
                                    isSelecting = false
                                    selectedPackages = emptySet()
                                    onUnhidePackages(chosen)
                                },
                            )
                        } else {
                            MorpheButton(
                                label = stringResource(Res.string.hide),
                                icon = MorpheIcons.VisibilityOff,
                                variant = MorpheButtonVariant.OUTLINED,
                                size = MorpheButtonSize.COMPACT,
                                enabled = selectedPackages.isNotEmpty(),
                                onClick = {
                                    val chosen = selectedPackages.toList()
                                    isSelecting = false
                                    selectedPackages = emptySet()
                                    onHidePackages(chosen)
                                },
                            )
                            MorpheButton(
                                label = stringResource(
                                    if (hasPendingBatchQueue) Res.string.batch_home_multiselect_add
                                    else Res.string.batch_home_multiselect_patch,
                                    selectedPackages.size,
                                ),
                                icon = MorpheIcons.PlaylistAdd,
                                variant = MorpheButtonVariant.FILLED,
                                size = MorpheButtonSize.COMPACT,
                                enabled = selectedPackages.isNotEmpty(),
                                onClick = {
                                    val chosen = selectedPackages.toList()
                                    isSelecting = false
                                    selectedPackages = emptySet()
                                    onBatchPatchSelected(chosen)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCommunityNoticeDialog) {
        CommunityPatchesNoticeDialog(
            onDismiss = { showCommunityNoticeDialog = false },
            onConfirm = {
                showCommunityNoticeDialog = false
                coroutineScope.launch {
                    configRepo.setCommunityNoticeAcknowledged(true)
                    uriHandler.openUri(AppConstants.COMMUNITY_PATCHES_URL)
                }
            },
        )
    }
}

@Composable
private fun CatalogGridCard(
    entry: HomeAppEntry,
    selectedApk: ApkInfo?,
    deviceId: String?,
    isInspected: Boolean,
    isSelecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onUpdateClick: (() -> Unit)? = null,
    isHidden: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val iconSources = remember(entry.packageName, selectedApk?.filePath, entry.patchedRecord, deviceId, entry.isOnDevice) {
        buildList {
            selectedApk?.takeIf { it.packageName == entry.packageName }?.let {
                add(AppIconSource.Apk(File(it.filePath)))
            }
            entry.patchedRecord?.let { (val outputApkPath, val inputApkPath) ->
                add(AppIconSource.Apk(File(outputApkPath)))
                add(AppIconSource.Apk(File(inputApkPath)))
            }
            deviceId?.let { id ->
                val pkg = entry.patchedRecord?.installedPackageName ?: entry.packageName
                add(AppIconSource.Device(id, pkg))
            }
        }
    }
    HomeAppCard(
        entry = entry,
        icon = rememberAppIcon(iconSources, packageName = entry.packageName),
        onClick = onClick,
        onUpdateClick = onUpdateClick,
        isInspected = isInspected,
        selectionMode = isSelecting,
        isSelected = isSelected,
        isHidden = isHidden,
        onToggleHidden = onToggleHidden,
        modifier = modifier,
    )
}

@Composable
private fun SourceGroupHeader(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .clip(MorpheTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MorpheTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal enum class CatalogRowKind { SOURCE_HEADER, APP_ROW, MORE_APPS_DIVIDER }

internal data class CatalogGridRow(
    val firstItemIndex: Int,
    val itemCount: Int,
    val kind: CatalogRowKind,
)

internal data class CatalogScrollTarget(
    val itemIndex: Int,
    val itemScrollOffset: Int,
)

internal fun computeCatalogGridColumns(
    availableWidthPx: Int,
    minCellWidthPx: Int,
    spacingPx: Int,
): Int {
    if (availableWidthPx <= 0 || minCellWidthPx <= 0) return 1
    return ((availableWidthPx + spacingPx) / (minCellWidthPx + spacingPx)).coerceAtLeast(1)
}

internal fun buildCatalogGridRows(
    columns: Int,
    groupBySource: Boolean,
    flatItemCount: Int,
    groupItemCounts: List<Int>,
    includeMoreAppsFooter: Boolean,
    hiddenSearchItemCount: Int = 0,
): List<CatalogGridRow> {
    val safeCols = columns.coerceAtLeast(1)
    val rows = mutableListOf<CatalogGridRow>()
    var nextIndex = 0

    fun addCardRows(count: Int) {
        var remaining = count.coerceAtLeast(0)
        while (remaining > 0) {
            val inRow = minOf(remaining, safeCols)
            rows += CatalogGridRow(firstItemIndex = nextIndex, itemCount = inRow, kind = CatalogRowKind.APP_ROW)
            nextIndex += inRow
            remaining -= inRow
        }
    }

    if (groupBySource) {
        groupItemCounts.forEach { count ->
            rows += CatalogGridRow(firstItemIndex = nextIndex, itemCount = 1, kind = CatalogRowKind.SOURCE_HEADER)
            nextIndex += 1
            addCardRows(count)
        }
    } else {
        addCardRows(flatItemCount)
    }

    if (hiddenSearchItemCount > 0) {
        rows += CatalogGridRow(firstItemIndex = nextIndex, itemCount = 1, kind = CatalogRowKind.SOURCE_HEADER)
        nextIndex += 1
        addCardRows(hiddenSearchItemCount)
    }

    if (includeMoreAppsFooter) {
        rows += CatalogGridRow(firstItemIndex = nextIndex, itemCount = 1, kind = CatalogRowKind.MORE_APPS_DIVIDER)
        nextIndex += 1
        rows += CatalogGridRow(firstItemIndex = nextIndex, itemCount = 1, kind = CatalogRowKind.APP_ROW)
    }
    return rows
}

internal class CatalogGridLayout(
    val rows: List<CatalogGridRow>,
    val rowTops: IntArray,
    val totalItemsCount: Int,
    val itemsTotalHeight: Int,
) {
    fun contentSize(beforePadding: Int, afterPadding: Int): Double =
        if (rows.isEmpty()) 0.0 else (itemsTotalHeight + beforePadding + afterPadding).toDouble()

    fun scrollOffset(
        firstVisibleRow: Int,
        firstVisibleOffsetY: Int,
        viewportHeight: Int,
        beforePadding: Int,
        afterPadding: Int,
        canScrollBackward: Boolean,
        canScrollForward: Boolean,
    ): Double {
        if (rows.isEmpty()) return 0.0
        val maxOffset = (contentSize(beforePadding, afterPadding) - viewportHeight).coerceAtLeast(0.0)
        if (!canScrollBackward) return 0.0
        if (!canScrollForward) return maxOffset
        val rowIndex = firstVisibleRow.coerceIn(0, rows.lastIndex)
        return (rowTops[rowIndex] - firstVisibleOffsetY).toDouble().coerceIn(0.0, maxOffset)
    }

    fun findScrollTarget(targetScrollOffset: Double): CatalogScrollTarget {
        if (rows.isEmpty()) return CatalogScrollTarget(0, 0)
        val target = targetScrollOffset.roundToInt().coerceIn(0, itemsTotalHeight)
        var low = 0
        var high = rows.lastIndex
        var best = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (rowTops[mid] <= target) {
                best = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        val row = rows[best]
        return CatalogScrollTarget(
            itemIndex = row.firstItemIndex,
            itemScrollOffset = (target - rowTops[best]).coerceAtLeast(0),
        )
    }
}

internal fun buildCatalogGridLayout(
    rows: List<CatalogGridRow>,
    spacingPx: Int,
    appRowHeightPx: Int,
    sourceHeaderHeightPx: Int,
    dividerHeightPx: Int,
): CatalogGridLayout {
    val rowTops = IntArray(rows.size)
    var y = 0
    var totalItems = 0
    for (i in rows.indices) {
        (val itemCount, val kind) = rows[i]
        rowTops[i] = y
        totalItems += itemCount
        val h = when (kind) {
            CatalogRowKind.APP_ROW -> appRowHeightPx
            CatalogRowKind.SOURCE_HEADER -> sourceHeaderHeightPx
            CatalogRowKind.MORE_APPS_DIVIDER -> dividerHeightPx
        }
        y += h
        if (i < rows.lastIndex) y += spacingPx
    }
    return CatalogGridLayout(rows = rows, rowTops = rowTops, totalItemsCount = totalItems, itemsTotalHeight = y)
}

@Composable
private fun rememberCatalogGridScrollbarAdapter(
    state: LazyGridState,
    rows: List<CatalogGridRow>,
    spacingPx: Int,
): ScrollbarAdapter {
    val density = LocalDensity.current
    var appRowPx by remember(density) { mutableIntStateOf(with(density) { 74.dp.roundToPx() }) }
    var headerPx by remember(density) { mutableIntStateOf(with(density) { 28.dp.roundToPx() }) }
    var dividerPx by remember(density) { mutableIntStateOf(with(density) { 9.dp.roundToPx() }) }

    val layout = remember(rows, spacingPx, appRowPx, headerPx, dividerPx) {
        buildCatalogGridLayout(
            rows = rows,
            spacingPx = spacingPx,
            appRowHeightPx = appRowPx,
            sourceHeaderHeightPx = headerPx,
            dividerHeightPx = dividerPx,
        )
    }

    LaunchedEffect(state, rows, layout.totalItemsCount) {
        snapshotFlow { state.layoutInfo }.collect { info ->
            if (info.totalItemsCount != layout.totalItemsCount) return@collect
            for (item in info.visibleItemsInfo) {
                val rowIdx = item.row
                if (rowIdx !in rows.indices) continue
                (val firstItemIndex, val itemCount, val kind) = rows[rowIdx]
                if (item.index < firstItemIndex || item.index >= firstItemIndex + itemCount) continue
                val h = item.size.height
                when (kind) {
                    CatalogRowKind.APP_ROW -> if (h > appRowPx) appRowPx = h
                    CatalogRowKind.SOURCE_HEADER -> if (h > headerPx) headerPx = h
                    CatalogRowKind.MORE_APPS_DIVIDER -> if (h > dividerPx) dividerPx = h
                }
            }
        }
    }

    val currentLayout = rememberUpdatedState(layout)
    return remember(state) { CatalogGridScrollbarAdapter(state, currentLayout) }
}

/** Exact row-model [ScrollbarAdapter] for the catalog grid with full-span headers, dividers, and partial rows. */
private class CatalogGridScrollbarAdapter(
    private val state: LazyGridState,
    private val layoutState: State<CatalogGridLayout>,
) : ScrollbarAdapter {

    override val viewportSize: Double
        get() = state.layoutInfo.viewportSize.height.toDouble()

    override val contentSize: Double
        get() {
            val info = state.layoutInfo
            return layoutState.value.contentSize(info.beforeContentPadding, info.afterContentPadding)
        }

    override val scrollOffset: Double
        get() {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull { it.row != LazyGridItemInfo.UnknownRow }
                ?: return 0.0
            return layoutState.value.scrollOffset(
                firstVisibleRow = first.row,
                firstVisibleOffsetY = first.offset.y,
                viewportHeight = info.viewportSize.height,
                beforePadding = info.beforeContentPadding,
                afterPadding = info.afterContentPadding,
                canScrollBackward = state.canScrollBackward,
                canScrollForward = state.canScrollForward,
            )
        }

    override suspend fun scrollTo(scrollOffset: Double) {
        val layout = layoutState.value
        if (layout.rows.isEmpty()) return
        val target = scrollOffset.coerceIn(0.0, maxScrollOffset)
        val distance = target - this.scrollOffset
        if (abs(distance) <= viewportSize) {
            val _ = state.scrollBy(distance.toFloat())
            return
        }
        if (target >= maxScrollOffset - 0.5) {
            state.scrollToItem(layout.rows.last().firstItemIndex, 0)
            return
        }
        (val itemIndex, val itemScrollOffset) = layout.findScrollTarget(target)
        state.scrollToItem(itemIndex, itemScrollOffset)
    }
}
