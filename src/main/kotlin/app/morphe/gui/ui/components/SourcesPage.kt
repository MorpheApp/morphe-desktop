/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.patches.PatchBundleSignerChangedException
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.data.repository.isTransferable
import app.morphe.gui.ui.components.sources.ImportSourcesDialog
import app.morphe.gui.ui.components.sources.SourceCard
import app.morphe.gui.ui.components.sources.SourceCardActions
import app.morphe.gui.ui.components.sources.SourceCardModel
import app.morphe.gui.ui.components.sources.SourceFilterCounts
import app.morphe.gui.ui.components.sources.SourceFilterMode
import app.morphe.gui.ui.components.sources.SourceSortMode
import app.morphe.gui.ui.components.sources.arrangeSources
import app.morphe.gui.ui.components.sources.countSourcesByFilter
import app.morphe.gui.ui.components.sources.resolveIssuesUrl
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.SourceDetails
import app.morphe.gui.util.openInFolder
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun SourcesPage(
    sources: List<PatchSource>,
    onToggleEnabled: (id: String, enabled: Boolean) -> Unit,
    onAdd: (source: PatchSource, position: Int) -> Unit,
    onImport: (sources: List<PatchSource>) -> Unit,
    onExport: () -> Unit,
    onEdit: (source: PatchSource, orderedIds: List<String>?) -> Unit,
    onRemove: (id: String) -> Unit,
    onChannelChange: (source: PatchSource, preRelease: Boolean) -> Unit,
    onFollowLatest: (PatchSource) -> Unit,
    onOpenPatches: ((sourceId: String, showChangelogOnly: Boolean) -> Unit)? = null,
    onRefresh: () -> Unit = {},
    onRefreshSource: (id: String) -> Unit = {},
    onReorder: (orderedIds: List<String>) -> Unit = {},
    sortMode: SourceSortMode = SourceSortMode.MANUAL,
    onSortModeChange: (SourceSortMode) -> Unit = {},
    enabled: Boolean = true,
    sourceVersions: Map<String, String?> = emptyMap(),
    sourceUpdates: Map<String, String> = emptyMap(),
    sourceDetails: Map<String, SourceDetails> = emptyMap(),
    totalPatches: Int = 0,
    totalApps: Int = 0,
    isLoading: Boolean = false,
    reloadingSourceIds: Set<String> = emptySet(),
    sourceErrors: Map<String, String> = emptyMap(),
    sourceSigningKeyFingerprints: Map<String, String> = emptyMap(),
    sourceSigningKeys: Map<String, String> = emptyMap(),
    sourceSignerChanged: Map<String, PatchBundleSignerChangedException> = emptyMap(),
    blockedSources: Map<String, BlocklistRepository.BlockedEntry> = emptyMap(),
    onTrustSigningKey: (sourceId: String, newKey: String?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<PatchSource?>(null) }
    var removingSource by remember { mutableStateOf<PatchSource?>(null) }
    var confirmingPrerelease by remember { mutableStateOf<PatchSource?>(null) }
    var trustingSourceId by remember { mutableStateOf<String?>(null) }
    var flashId by remember { mutableStateOf<String?>(null) }

    var filter by rememberSaveable { mutableStateOf(SourceFilterMode.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val sourcesById = remember(sources) { sources.associateBy { it.id } }
    var workingOrder by remember { mutableStateOf(sources.map { it.id }) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var pointer by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    val slots = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(sources.map { it.id }) {
        if (draggingId == null) workingOrder = sources.map { it.id }
    }
    val hasMultipleSources = sources.size >= 2
    LaunchedEffect(hasMultipleSources) {
        if (!hasMultipleSources) {
            filter = SourceFilterMode.ALL
            searchQuery = ""
        }
    }
    val blockedIds = blockedSources.keys
    val errorIds = sourceErrors.keys
    val signerChangedIds = sourceSignerChanged.keys
    val isFilteredOrSorted =
        sortMode != SourceSortMode.MANUAL || filter != SourceFilterMode.ALL || searchQuery.isNotBlank()
    val canReorder = enabled && hasMultipleSources && !isFilteredOrSorted
    LaunchedEffect(canReorder) {
        if (!canReorder && draggingId != null) {
            draggingId = null
            workingOrder = sources.map { it.id }
        }
    }
    val enabledCount = sources.count { (val id, val isEnabled = enabled) -> isEnabled && id !in blockedSources }
    val ordered = workingOrder.mapNotNull { sourcesById[it] }
    val priorityPositionById = remember(ordered) {
        ordered.withIndex().associate { [index, source] -> source.id to (index + 1) }
    }
    val filterCounts = remember(ordered, blockedIds, errorIds, signerChangedIds) {
        countSourcesByFilter(ordered, blockedIds, errorIds, signerChangedIds)
    }
    val displayed = remember(
        ordered,
        sortMode,
        filter,
        searchQuery,
        blockedIds,
        errorIds,
        signerChangedIds,
        sourceDetails,
    ) {
        arrangeSources(
            sources = ordered,
            sortMode = sortMode,
            filter = filter,
            query = searchQuery,
            blockedIds = blockedIds,
            errorIds = errorIds,
            signerChangedIds = signerChangedIds,
            detailsById = sourceDetails,
        )
    }

    var entranceShown by rememberSaveable { mutableStateOf(false) }
    val playEntrance = remember { !entranceShown }
    LaunchedEffect(Unit) { entranceShown = true }

    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val isEmptyFilterState = displayed.isEmpty() && ordered.isNotEmpty()
    BoxWithConstraints(modifier.fillMaxSize().dragCursor(active = draggingId != null)) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 36.dp,
                        end = 36.dp,
                        top = 28.dp,
                        bottom = if (isEmptyFilterState) 28.dp else 72.dp,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height },
                ) {
                    PageHeader(
                        sources = sources,
                        enabledCount = enabledCount,
                        totalPatches = totalPatches,
                        totalApps = totalApps,
                        isLoading = isLoading && reloadingSourceIds.isNotEmpty(),
                        enabled = enabled,
                        isReorderDisabledByView = hasMultipleSources && isFilteredOrSorted,
                        onRefresh = onRefresh,
                        onAdd = { showAddDialog = true },
                        onImport = { showImportDialog = true },
                        onExport = onExport,
                    )
                    if (hasMultipleSources) {
                        Spacer(Modifier.height(16.dp))
                        SourcesToolbar(
                            filter = filter,
                            onFilterChange = { filter = it },
                            counts = filterCounts,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            sortMode = sortMode,
                            onSortModeChange = onSortModeChange,
                        )
                        Spacer(Modifier.height(16.dp))
                    } else {
                        Spacer(Modifier.height(22.dp))
                    }

                    DeveloperMppExclusionsSection(enabled = enabled)
                }

                if (isEmptyFilterState) {
                    val trimmedQuery = searchQuery.trim()
                    val title = when {
                        trimmedQuery.isNotEmpty() -> stringResource(Res.string.no_matches)
                        filter == SourceFilterMode.ENABLED -> stringResource(Res.string.sources_filter_empty_enabled)
                        filter == SourceFilterMode.DISABLED -> stringResource(Res.string.sources_filter_empty_disabled)
                        filter == SourceFilterMode.NEEDS_ATTENTION -> stringResource(Res.string.sources_filter_empty_issues)
                        else -> stringResource(Res.string.no_matches)
                    }
                    val remainingHeight = (viewportHeight - with(density) { headerHeightPx.toDp() } - 28.dp - 28.dp)
                        .coerceAtLeast(0.dp)
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = remainingHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        MorpheSearchEmptyState(
                            title = title,
                            subtitle = if (trimmedQuery.isNotEmpty()) {
                                stringResource(Res.string.sources_search_no_matches, trimmedQuery)
                            } else {
                                null
                            },
                            icon = if (trimmedQuery.isNotEmpty()) MorpheIcons.Search else null,
                            actionLabel = stringResource(Res.string.sources_clear_filters),
                            onAction = {
                                filter = SourceFilterMode.ALL
                                searchQuery = ""
                            },
                        )
                    }
                } else SourceGrid(minCellWidth = 340.dp, gap = 16.dp) {
                    displayed.forEachIndexed { index, source ->
                        key(source.id) {
                            val id = source.id
                            val isDragging = draggingId == id
                            val bringIntoView = remember { BringIntoViewRequester() }
                            val flash = remember { Animatable(0f) }
                            LaunchedEffect(flashId) {
                                if (flashId != id) return@LaunchedEffect
                                bringIntoView.bringIntoView()
                                repeat(2) {
                                    flash.animateTo(1f, tween(180))
                                    flash.animateTo(0f, tween(420))
                                }
                                flashId = null
                            }
                            val flashColor = MorpheTheme.colors.primary
                            val flashShape = MorpheTheme.shapes.large
                            val model = SourceCardModel(
                                source = source,
                                position = priorityPositionById[id] ?: (index + 1),
                                version = sourceVersions[id],
                                updateVersion = sourceUpdates[id],
                                error = sourceErrors[id],
                                details = sourceDetails[id],
                                signingKeyFingerprint = sourceSigningKeyFingerprints[id],
                                signingKey = sourceSigningKeys[id],
                                signerChanged = sourceSignerChanged.containsKey(id),
                                blockedInfo = blockedSources[id],
                                isLoading = isLoading && source.enabled && id in reloadingSourceIds,
                                isLastEnabled = enabledCount == 1,
                            )
                            val issuesUrl = resolveIssuesUrl(source, sourceDetails[id]?.pageUrl)
                            val actions = SourceCardActions(
                                onToggleEnabled = { onToggleEnabled(id, it) },
                                onChannelChange = { pre -> if (pre) confirmingPrerelease = source else onChannelChange(source, false) },
                                onEdit = { editingSource = source },
                                onRemove = if (source.deletable) ({ removingSource = source }) else null,
                                onOpenPatches = onOpenPatches?.let { open -> { open(id, false) } },
                                onOpenVersions = onOpenPatches?.let { open -> { open(id, true) } },
                                onOpenPullRequest = {
                                    val url = source.url
                                    if (url != null) {
                                        try {
                                            uriHandler.openUri(url)
                                        } catch (_: Exception) {}
                                    }
                                },
                                onReportIssue = issuesUrl?.let { url ->
                                    {
                                        try {
                                            uriHandler.openUri(url)
                                        } catch (_: Exception) {}
                                    }
                                },
                                onFollowLatest = { onFollowLatest(source) },
                                onRetry = { onRefreshSource(id) },
                                onRefresh = { onRefreshSource(id) },
                                onReviewSigner = { trustingSourceId = id },
                                onShowInFolder = {
                                    openInFolder(source.filePath?.takeIf { source.type == PatchSourceType.LOCAL }?.let(::File))
                                },
                            )
                            SourceCard(
                                model = model,
                                actions = actions,
                                enabled = enabled,
                                isDragging = isDragging,
                                modifier = Modifier
                                    .bringIntoViewRequester(bringIntoView)
                                    .drawWithContent {
                                        drawContent()
                                        if (flash.value > 0f) {
                                            drawOutline(
                                                outline = flashShape.createOutline(size, layoutDirection, this),
                                                color = flashColor.copy(alpha = flash.value),
                                                style = Stroke(width = 2.dp.toPx()),
                                            )
                                        }
                                    }
                                    .onGloballyPositioned { slots[id] = Rect(it.positionInParent(), it.size.toSize()) }
                                    .pointerInput(id, canReorder) {
                                        if (!canReorder) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val slot = slots[id] ?: return@detectDragGestures
                                                draggingId = id
                                                grab = start
                                                pointer = slot.topLeft + start
                                            },
                                            onDrag = { change, amount ->
                                                if (draggingId != id) return@detectDragGestures
                                                change.consume()
                                                pointer += amount
                                                val target = slots.entries.firstOrNull { [otherId, rect] ->
                                                    otherId != id && otherId in workingOrder && rect.contains(pointer)
                                                }?.key ?: return@detectDragGestures
                                                val from = workingOrder.indexOf(id)
                                                val to = workingOrder.indexOf(target)
                                                workingOrder = workingOrder.toMutableList().apply { add(to, removeAt(from)) }
                                            },
                                            onDragEnd = {
                                                draggingId = null
                                                if (workingOrder != sources.map { it.id }) onReorder(workingOrder)
                                            },
                                            onDragCancel = {
                                                draggingId = null
                                                workingOrder = sources.map { it.id }
                                            },
                                        )
                                    }
                                    .animatePlacement(enabled = !isDragging)
                                    .staggeredEntrance(index, play = playEntrance)
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer {
                                        if (isDragging) {
                                            (val left, val top) = slots[id] ?: return@graphicsLayer
                                            translationX = pointer.x - grab.x - left
                                            translationY = pointer.y - grab.y - top
                                            scaleX = 1.02f
                                            scaleY = 1.02f
                                            shadowElevation = 24f
                                        }
                                    },
                            )
                        }
                    }
                }
            }
        }

        if (scroll.maxValue > 0) {
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 8.dp, horizontal = 6.dp),
                adapter = rememberScrollbarAdapter(scroll),
                style = MorpheScrollbarStyle(),
            )
        }
    }

    if (showImportDialog) {
        ImportSourcesDialog(
            onDismiss = { showImportDialog = false },
            onImport = { imported ->
                showImportDialog = false
                onImport(imported)
            },
        )
    }

    if (showAddDialog || editingSource != null) {
        val editing = editingSource
        val close = { showAddDialog = false; editingSource = null }
        PatchSourceDialog(
            sources = ordered,
            editing = editing,
            sourceVersions = sourceVersions,
            onDismiss = close,
            onSubmit = { source, position ->
                if (editing == null) {
                    onAdd(source, position)
                } else {
                    val ids = ordered.map { it.id }
                    val from = ids.indexOf(editing.id)
                    val reordered = if (from >= 0 && from != position - 1) {
                        ids.toMutableList().apply { removeAt(from); add((position - 1).coerceIn(0, size), editing.id) }
                    } else {
                        null
                    }
                    onEdit(source, reordered)
                }
                close()
            },
            onShowExisting = { existing ->
                close()
                filter = SourceFilterMode.ALL
                searchQuery = ""
                flashId = existing.id
            },
            onSwitchExisting = { existing, preRelease ->
                close()
                onChannelChange(existing, preRelease)
                filter = SourceFilterMode.ALL
                searchQuery = ""
                flashId = existing.id
            },
            onRemove = { src ->
                close()
                removingSource = src
            },
        )
    }

    confirmingPrerelease?.let { src ->
        val warnColor = MorpheTheme.colors.warning
        MorpheDialog(
            onDismiss = { confirmingPrerelease = null },
            title = stringResource(Res.string.source_prerelease_title),
            subtitle = src.name,
            icon = MorpheIcons.Warning,
            accent = warnColor,
            actions = {
                MorpheDialogActions(
                    confirmLabel = stringResource(Res.string.source_prerelease_confirm),
                    customConfirmColor = warnColor,
                    onDismiss = { confirmingPrerelease = null },
                    onConfirm = {
                        onChannelChange(src, true)
                        confirmingPrerelease = null
                    },
                )
            },
        ) {
            MorpheDialogText(stringResource(Res.string.source_prerelease_body))
        }
    }

    removingSource?.let { (val id, val name) ->
        MorpheDialog(
            onDismiss = { removingSource = null },
            icon = MorpheIcons.Delete,
            accent = MorpheTheme.colors.danger,
            title = stringResource(Res.string.source_remove_title, name),
            content = { MorpheDialogText(stringResource(Res.string.source_remove_body)) },
            actions = {
                MorpheDialogActions(
                    confirmLabel = stringResource(Res.string.remove),
                    confirmVariant = MorpheButtonVariant.DANGER,
                    onDismiss = { removingSource = null },
                    onConfirm = {
                        onRemove(id)
                        removingSource = null
                    },
                )
            },
        )
    }

    trustingSourceId?.let { sourceId ->
        val source = sourcesById[sourceId]
        val exception = sourceSignerChanged[sourceId]
        if (source != null && exception != null) {
            SigningKeyTrustDialog(
                sourceName = source.name,
                expectedFingerprint = sourceSigningKeyFingerprints[sourceId],
                actualFingerprint = exception.signerFingerprint,
                actualKey = exception.signer,
                onDismiss = { trustingSourceId = null },
                onTrust = {
                    onTrustSigningKey(source.id, exception.signer)
                    trustingSourceId = null
                },
            )
        }
    }
}

@Composable
private fun PageHeader(
    sources: List<PatchSource>,
    enabledCount: Int,
    totalPatches: Int,
    totalApps: Int,
    isLoading: Boolean,
    enabled: Boolean,
    isReorderDisabledByView: Boolean = false,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.source_sheet_title),
                style = MorpheTheme.typography.headlineSmall.copy(fontSize = 22.sp, letterSpacing = (-0.2).sp),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            MorpheIconButton(
                icon = MorpheIcons.Refresh,
                contentDescription = stringResource(Res.string.source_sheet_reload_description),
                onClick = onRefresh,
                enabled = enabled && !isLoading,
                variant = MorpheIconButtonVariant.OUTLINED,
            )
            MorpheButton(
                label = stringResource(Res.string.add_source),
                icon = MorpheIcons.Add,
                variant = MorpheButtonVariant.PRIMARY,
                enabled = enabled,
                onClick = onAdd,
            )
            MorpheOverflowMenu(
                contentDescription = stringResource(Res.string.source_card_more_description),
                enabled = enabled,
            ) { close ->
                MorpheMenuItem(MorpheIcons.Download, stringResource(Res.string.sources_import)) { close(); onImport() }
                MorpheMenuItem(
                    icon = MorpheIcons.Share,
                    label = stringResource(Res.string.sources_export),
                    description = stringResource(Res.string.sources_export_local_note),
                    enabled = sources.any { it.isTransferable },
                ) { close(); onExport() }
            }
        }
        val summary = when {
            !enabled -> stringResource(Res.string.disabled_while_patching)
            isLoading -> stringResource(Res.string.sources_page_reloading)
            else -> null
        }
        val counts = stringResource(
            Res.string.sources_page_summary,
            enabledCount, sources.size, totalPatches, totalApps,
        )
        val hint = stringResource(
            if (isReorderDisabledByView) Res.string.sources_page_reorder_disabled_hint
            else Res.string.sources_page_priority_hint
        )
        Text(
            text = summary?.let { buildAnnotatedString { append(it) } } ?: buildAnnotatedString {
                withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Medium)) { append(counts) }
                append(". ")
                append(hint)
            },
            style = MorpheTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun SourcesToolbar(
    filter: SourceFilterMode,
    onFilterChange: (SourceFilterMode) -> Unit,
    counts: SourceFilterCounts,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortMode: SourceSortMode,
    onSortModeChange: (SourceSortMode) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val allLabel = stringResource(Res.string.sources_filter_all)
        val enabledLabel = stringResource(Res.string.sources_filter_enabled)
        MorpheChoiceChip(
            text = "$allLabel · ${counts.all}",
            active = filter == SourceFilterMode.ALL,
            onClick = { onFilterChange(SourceFilterMode.ALL) },
        )
        MorpheChoiceChip(
            text = "$enabledLabel · ${counts.enabled}",
            active = filter == SourceFilterMode.ENABLED,
            onClick = { onFilterChange(SourceFilterMode.ENABLED) },
        )
        if (counts.disabled > 0 || filter == SourceFilterMode.DISABLED) {
            val disabledLabel = stringResource(Res.string.sources_filter_disabled)
            MorpheChoiceChip(
                text = if (counts.disabled > 0) "$disabledLabel · ${counts.disabled}" else disabledLabel,
                active = filter == SourceFilterMode.DISABLED,
                onClick = { onFilterChange(SourceFilterMode.DISABLED) },
            )
        }
        if (counts.needsAttention > 0 || filter == SourceFilterMode.NEEDS_ATTENTION) {
            val issuesLabel = stringResource(Res.string.sources_filter_needs_attention)
            MorpheChoiceChip(
                text = if (counts.needsAttention > 0) "$issuesLabel · ${counts.needsAttention}" else issuesLabel,
                active = filter == SourceFilterMode.NEEDS_ATTENTION,
                accent = MorpheTheme.colors.danger,
                onClick = { onFilterChange(SourceFilterMode.NEEDS_ATTENTION) },
            )
        }
        Box(modifier = Modifier.weight(1f).widthIn(min = 180.dp, max = 280.dp)) {
            SlimSearchField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = stringResource(Res.string.sources_search_hint),
            )
        }
        MorpheDropdown(
            label = sortMode.label,
            items = SourceSortMode.entries.map { mode ->
                MorpheDropdownItem(label = mode.label, selected = mode == sortMode) {
                    onSortModeChange(mode)
                }
            },
            modifier = Modifier.width(168.dp),
        )
    }
}

@Composable
private fun SourceGrid(minCellWidth: Dp, gap: Dp, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val columns = max(1, (width + gapPx) / (minCellWidth.roundToPx() + gapPx))
        val cellWidth = (width - gapPx * (columns - 1)) / columns
        val rows = measurables.chunked(columns).map { row ->
            val height = row.maxOf { it.maxIntrinsicHeight(cellWidth) }
            row.map { it.measure(Constraints.fixed(cellWidth, height)) }
        }
        val height = rows.sumOf { it.first().height } + gapPx * (rows.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            rows.forEach { row ->
                row.forEachIndexed { i, placeable -> placeable.place(i * (cellWidth + gapPx), y) }
                y += row.first().height + gapPx
            }
        }
    }
}

private class PlacementAnimation {
    var animatable: Animatable<IntOffset, AnimationVector2D>? = null
}

private fun Modifier.animatePlacement(enabled: Boolean): Modifier = composed {
    val scope = rememberCoroutineScope()
    val holder = remember { PlacementAnimation() }
    var target by remember { mutableStateOf(IntOffset.Zero) }
    val active by rememberUpdatedState(enabled)
    onPlaced { target = it.positionInParent().round() }
        .offset {
            if (!active) {
                holder.animatable = null
                return@offset IntOffset.Zero
            }
            val anim = holder.animatable ?: Animatable(target, IntOffset.VectorConverter).also { holder.animatable = it }
            if (anim.targetValue != target) {
                scope.launch { anim.animateTo(target, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) }
            }
            anim.value - target
        }
}

@Composable
private fun DeveloperMppExclusionsSection(enabled: Boolean) {
    val engineConfigRepository = koinInject<EngineConfigRepository>()
    val scope = rememberCoroutineScope()
    val config by engineConfigRepository.configFlow.collectAsState()

    LaunchedEffect(Unit) {
        engineConfigRepository.loadConfig()
    }

    (val developerOptions, val excludedMppPatterns) = config ?: return
    if (!developerOptions) return

    val scheme = MaterialTheme.colorScheme
    val shape = MorpheTheme.shapes.large
    Row(
        modifier = Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainer)
            .outlineBorder(scheme.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.45f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(Res.string.source_sheet_ignored_mpp_title),
                style = MorpheTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.source_sheet_ignored_mpp_hint),
                style = MorpheTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = scheme.onSurfaceVariant,
            )
        }
        ExcludedPatternsEditor(
            patterns = excludedMppPatterns,
            onChange = { next -> scope.launch { engineConfigRepository.setExcludedMppPatterns(next) } },
            enabled = enabled,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
private fun ExcludedPatternsEditor(
    patterns: List<String>,
    onChange: (List<String>) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }

    fun commitDraft() {
        val p = draft.trim()
        if (p.isNotEmpty() && patterns.none { it.equals(p, ignoreCase = true) }) {
            onChange(patterns + p)
        }
        draft = ""
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SlimTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = stringResource(Res.string.source_sheet_ignored_mpp_placeholder),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                    commitDraft()
                    true
                } else {
                    false
                }
            },
            trailing = {
                MorpheIconButton(
                    icon = MorpheIcons.Add,
                    contentDescription = stringResource(Res.string.source_sheet_add_pattern_description),
                    onClick = { commitDraft() },
                    enabled = enabled && draft.isNotBlank(),
                    size = MorpheIconButtonSize.COMPACT,
                    variant = MorpheIconButtonVariant.GHOST,
                    tint = if (draft.isNotBlank()) MorpheTheme.colors.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
            },
        )
        if (patterns.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val removeDescription = stringResource(Res.string.source_sheet_remove_pattern_description)
                patterns.forEach { pat ->
                    MorpheChoiceChip(
                        text = pat,
                        dense = true,
                        enabled = enabled,
                        trailingContent = {
                            Icon(
                                MorpheIcons.Close,
                                contentDescription = removeDescription,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        },
                        onClick = { onChange(patterns.filterNot { it == pat }) },
                    )
                }
            }
        }
    }
}
