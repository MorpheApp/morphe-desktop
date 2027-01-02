/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patches.components.patches

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.foundation.v2.maxScrollOffset
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.util.DownloadUrlResolver.openUrlAndFollowRedirects
import app.morphe.gui.ui.components.ContentWithTrailing
import app.morphe.gui.ui.components.EndColumnLabel
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheBadgeVariant
import app.morphe.gui.ui.components.MorpheChevron
import app.morphe.gui.ui.components.MorphePopupSurface
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheSearchEmptyState
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.SlimSearchField
import app.morphe.gui.ui.components.appAccentColor
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.rememberTranslated
import app.morphe.gui.ui.components.rememberTranslatedMatcher
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.DisclosureEnter
import app.morphe.gui.ui.screens.home.components.DisclosureExit
import app.morphe.gui.ui.screens.patches.BundleContents
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.LocalPatchSourceHeader
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val APP_COLUMN_WEIGHT = 1.1f
private const val VERSIONS_COLUMN_WEIGHT = 1.7f
private const val UNIVERSAL_KEY = "universal"
private val ConnectedGap = 2.dp
private val ConnectedInnerRadius = 4.dp
private val OuterHorizontalInset = 16.dp
private val AppsPopupWidth = 300.dp
private val AppsPopupInset = 4.dp
private val AppsPopupGap = 8.dp
private val AppsListMaxHeight = 240.dp
private val AppsRowHeight = 38.dp
private val AppsRowGap = 10.dp
private val AppsRowInset = 8.dp
private val RecommendedColumnWidth = 120.dp
private val PatchesColumnWidth = 84.dp
private val CellGap = 16.dp
private val RowPaddingHorizontal = 16.dp
private val RowPaddingVertical = 12.dp
private val HeaderPaddingVertical = 8.dp
private val NameGap = 12.dp
private val ChipGap = 4.dp
private val VersionLineGap = 6.dp
private val CountGap = 6.dp
private val PanelIndent = 56.dp
private val PanelGap = 10.dp
private val PatchListMaxHeight = 360.dp
private val PatchCellMinWidth = 300.dp
private val PatchCellPadding = 12.dp
private val PatchRowGap = 8.dp
private val PatchListBottomClearance = 2.dp
private val PatchCellGap = 4.dp
private val PatchColumnGap = 12.dp
private val PatchSearchMinWidth = 200.dp
private val PatchSearchMaxWidth = 320.dp
private val OptionPadding = 8.dp
private val HairlineWidth = 1.dp

internal data class AppRowModel(
    val key: String,
    val app: SupportedApp?,
    val patches: List<PatchMetadata>,
    val added: Set<String>,
    val removed: List<PatchMetadata>,
    val newVersions: Set<String>,
    val droppedVersions: List<String>,
    val patchDelta: Int,
    val isNewApp: Boolean,
)

@Composable
internal fun BundleAppsControls(
    query: String,
    onQueryChange: (String) -> Unit,
    rows: List<AppRowModel>,
    totalUniquePatches: Int,
    selectedKey: String?,
    universalLabel: String,
    onSelectApp: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    ContentWithTrailing(
        minContentWidth = PatchSearchMinWidth,
        gap = 10.dp,
        modifier = modifier,
        trailing = {
            if (rows.size > 1) {
                AppFilterDropdown(
                    rows = rows,
                    totalUniquePatches = totalUniquePatches,
                    selectedKey = selectedKey,
                    universalLabel = universalLabel,
                    onSelect = onSelectApp,
                )
            }
        },
    ) {
        SlimSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(Res.string.versions_search_apps_and_patches),
            maxWidth = PatchSearchMaxWidth,
        )
    }
}

@Composable
internal fun BundleAppsTable(
    contents: BundleContents,
    base: BundleContents?,
    baseTag: String?,
    scrollable: Boolean = false,
    externalQuery: String? = null,
    externalSelectedAppKey: String? = null,
    showControls: Boolean = true,
    animationKey: Any? = null,
    modifier: Modifier = Modifier,
) {
    val rows = remember(contents, base) { buildRows(contents, base) }
    val reducedMotion = LocalReducedMotion.current
    var entranceDone by remember(animationKey) { mutableStateOf(animationKey == null || reducedMotion) }
    LaunchedEffect(animationKey, reducedMotion) {
        if (animationKey != null && !reducedMotion) {
            delay(550.milliseconds)
            entranceDone = true
        }
    }
    var expanded by remember { mutableStateOf(emptySet<String>()) }
    var internalQuery by remember { mutableStateOf("") }
    var internalSelectedAppKey by remember(contents) { mutableStateOf<String?>(null) }

    val query = externalQuery ?: internalQuery
    val rawSelectedKey = if (showControls) internalSelectedAppKey else externalSelectedAppKey
    val activeAppKey = rawSelectedKey?.takeIf { key -> rows.any { it.key == key } }
    val needle = query.trim()

    val allPatches = remember(rows) { rows.flatMap { (val patches, val removed) -> patches + removed }.distinctBy { it.uniqueId } }
    val matchesPatch = rememberTranslatedMatcher(
        query = needle,
        items = allPatches,
        translatable = { it.description.takeIf(String::isNotBlank) },
        matchesOriginal = { patch, q -> patch.matches(q) },
    )

    val shownRows = remember(rows, activeAppKey, needle, matchesPatch) {
        if (activeAppKey != null) {
            rows.filter { it.key == activeAppKey }
        } else {
            rows.filter { matchOf(it, needle, matchesPatch) != RowMatch.NONE }
        }
    }
    val matches = remember(rows, needle, activeAppKey, matchesPatch) {
        rows.associate { row ->
            row.key to if (activeAppKey != null) {
                if (needle.isNotEmpty()) RowMatch.PATCH else RowMatch.ALL
            } else {
                matchOf(row, needle, matchesPatch)
            }
        }
    }
    val universalLabel = stringResource(Res.string.versions_universal)
    val outerInsetModifier = if (scrollable) Modifier.padding(horizontal = OuterHorizontalInset) else Modifier

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PanelGap)) {
        if (showControls) {
            BundleAppsControls(
                query = internalQuery,
                onQueryChange = { internalQuery = it },
                rows = rows,
                totalUniquePatches = contents.patches.size,
                selectedKey = activeAppKey,
                universalLabel = universalLabel,
                onSelectApp = { key ->
                    internalSelectedAppKey = key
                    if (key != null) {
                        expanded = expanded + key
                    }
                },
                modifier = outerInsetModifier,
            )
        }
        if (shownRows.isEmpty()) {
            Box(
                modifier = if (scrollable) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                MorpheSearchEmptyState(
                    subtitle = if (needle.isNotEmpty()) {
                        stringResource(Res.string.versions_search_no_matches, needle)
                    } else {
                        null
                    },
                    icon = if (needle.isNotEmpty()) MorpheIcons.Search else null,
                )
            }
            return@Column
        }
        if (scrollable) {
            val listState = rememberLazyListState()
            Column(Modifier.weight(1f).fillMaxWidth()) {
                HeaderRow(modifier = outerInsetModifier)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = OuterHorizontalInset,
                            end = OuterHorizontalInset,
                            bottom = OuterHorizontalInset,
                        ),
                        verticalArrangement = Arrangement.spacedBy(ConnectedGap),
                    ) {
                        lazyListItemsIndexed(shownRows, key = { _, row -> row.key }) { index, row ->
                            val cardShape = connectedCardShape(index = index, total = shownRows.size)
                            val byPatch = matches[row.key] == RowMatch.PATCH
                            val isOpen = row.key in expanded || byPatch || row.key == activeAppKey
                            ConnectedAppCard(
                                row = row,
                                shape = cardShape,
                                isOpen = isOpen,
                                baseTag = baseTag,
                                patchQuery = if (activeAppKey != null || byPatch) needle else "",
                                matchesPatch = matchesPatch,
                                onToggle = { expanded = if (row.key in expanded) expanded - row.key else expanded + row.key },
                                index = index,
                                animationKey = animationKey,
                                shouldAnimate = !entranceDone,
                            )
                        }
                    }
                    VerticalScrollbar(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        adapter = rememberScrollbarAdapter(listState),
                        style = MorpheScrollbarStyle(),
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                HeaderRow()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ConnectedGap),
                ) {
                    shownRows.forEachIndexed { index, row ->
                        key(row.key) {
                            val cardShape = connectedCardShape(index = index, total = shownRows.size)
                            val byPatch = matches[row.key] == RowMatch.PATCH
                            val isOpen = row.key in expanded || byPatch || row.key == activeAppKey
                            ConnectedAppCard(
                                row = row,
                                shape = cardShape,
                                isOpen = isOpen,
                                baseTag = baseTag,
                                patchQuery = if (activeAppKey != null || byPatch) needle else "",
                                matchesPatch = matchesPatch,
                                onToggle = { expanded = if (row.key in expanded) expanded - row.key else expanded + row.key },
                                index = index,
                                animationKey = animationKey,
                                shouldAnimate = !entranceDone,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun connectedCardShape(index: Int, total: Int): RoundedCornerShape {
    if (MorpheTheme.corners.isSharp) return RoundedCornerShape(0.dp)
    val outer = MorpheTheme.shapes.largeDp
    val inner = ConnectedInnerRadius
    val top = if (index == 0) outer else inner
    val bottom = if (index == total - 1) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

@Composable
private fun ConnectedAppCard(
    row: AppRowModel,
    shape: RoundedCornerShape,
    isOpen: Boolean,
    baseTag: String?,
    patchQuery: String,
    matchesPatch: (PatchMetadata) -> Boolean,
    onToggle: () -> Unit,
    index: Int = 0,
    animationKey: Any? = null,
    shouldAnimate: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = if (isOpen) scheme.outlineVariant else scheme.outlineVariant.copy(alpha = 0.6f)
    val enterProgress = remember(animationKey, row.key) { Animatable(if (shouldAnimate) 0f else 1f) }
    LaunchedEffect(animationKey, row.key) {
        if (shouldAnimate) {
            delay((index.coerceAtMost(10) * 28).milliseconds)
            enterProgress.animateTo(1f, tween(durationMillis = 220))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enterProgress.value
                translationY = (1f - enterProgress.value) * 14f
            }
            .clip(shape)
            .background(scheme.surfaceContainer)
            .outlineBorder(borderColor, shape),
    ) {
        AppRow(
            row = row,
            expanded = isOpen,
            baseTag = baseTag,
            onToggle = onToggle,
        )
        AnimatedVisibility(visible = isOpen, enter = DisclosureEnter, exit = DisclosureExit) {
            PatchPanel(
                row = row,
                baseTag = baseTag,
                query = patchQuery,
                matchesPatch = matchesPatch,
            )
        }
    }
}

@Composable
private fun AppFilterDropdown(
    rows: List<AppRowModel>,
    totalUniquePatches: Int,
    selectedKey: String?,
    universalLabel: String,
    onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var anchorHeight by remember { mutableStateOf(0) }
    val allLabel = stringResource(Res.string.patch_selection_mode_all)
    val selectedRow = rows.firstOrNull { it.key == selectedKey }
    val selectedName = selectedRow?.let { it.app?.displayName ?: universalLabel } ?: allLabel
    val scheme = MaterialTheme.colorScheme
    val shape = if (MorpheTheme.corners.isSharp) RoundedCornerShape(0.dp) else MorpheTheme.shapes.small
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()

    Box(Modifier.onSizeChanged { anchorHeight = it.height }) {
        Row(
            modifier = Modifier
                .width(AppsPopupWidth)
                .height(MorpheTheme.dimens.controlHeight)
                .clip(shape)
                .background(
                    if (hovered || open) scheme.surfaceContainerHigh else scheme.surfaceContainer
                )
                .outlineBorder(
                    if (open || selectedKey != null) MorpheTheme.colors.primary.copy(alpha = 0.5f) else scheme.outlineVariant,
                    shape,
                )
                .hoverable(hover)
                .handCursor()
                .clickable(interactionSource = hover, indication = null, role = Role.Button) { open = !open }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                selectedRow?.app != null -> MorpheAppAvatar(
                    name = selectedRow.app.displayName,
                    size = MorpheAvatarSize.SMALL,
                    accentColor = appAccentColor(selectedRow.app.appIconColor),
                    icon = rememberAppIcon(emptyList(), selectedRow.app.packageName),
                )
                selectedRow != null -> Icon(
                    imageVector = MorpheIcons.Public,
                    contentDescription = null,
                    tint = MorpheTheme.colors.primary,
                    modifier = Modifier.size(16.dp),
                )
                else -> Icon(
                    imageVector = MorpheIcons.Apps,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = selectedName,
                style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (selectedKey != null) MorpheTheme.colors.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (open) MorpheIcons.ArrowDropUp else MorpheIcons.KeyboardArrowDown,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (open) {
            MorphePopupSurface(
                onDismiss = { open = false },
                offsetY = anchorHeight,
                alignEnd = true,
                width = AppsPopupWidth,
                scrollable = false,
            ) {
                AppFilterPopupContent(
                    rows = rows,
                    totalUniquePatches = totalUniquePatches,
                    selectedKey = selectedKey,
                    allLabel = allLabel,
                    universalLabel = universalLabel,
                    onSelect = { key ->
                        onSelect(key)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AppFilterPopupContent(
    rows: List<AppRowModel>,
    totalUniquePatches: Int,
    selectedKey: String?,
    allLabel: String,
    universalLabel: String,
    onSelect: (String?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim()
    val appRows = remember(rows) { rows.filter { it.app != null } }
    val shown = remember(rows, trimmedQuery, universalLabel) {
        if (trimmedQuery.isEmpty()) rows
        else rows.filter { row ->
            val displayName = row.app?.displayName ?: universalLabel
            val packageName = row.app?.packageName.orEmpty()
            displayName.contains(trimmedQuery, ignoreCase = true) || packageName.contains(trimmedQuery, ignoreCase = true)
        }
    }
    val listState = rememberLazyListState()
    val scrollbar = MorpheScrollbarStyle()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val metaStyle = MorpheTheme.typography.bodySmall.copy(fontSize = 12.sp)
    val scrolls by remember { derivedStateOf { listState.canScrollForward || listState.canScrollBackward } }
    val rowPadding = PaddingValues(start = AppsRowInset, end = AppsRowInset + if (scrolls) scrollbar.thickness + AppsPopupGap else 0.dp)

    Column(
        modifier = Modifier.padding(AppsPopupInset),
        verticalArrangement = Arrangement.spacedBy(AppsPopupGap),
    ) {
        SlimSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(Res.string.source_card_search_apps, appRows.size),
        )
        if (shown.isEmpty()) {
            MorpheSearchEmptyState(
                compact = true,
                subtitle = if (trimmedQuery.isNotEmpty()) {
                    stringResource(Res.string.home_list_no_apps_match, trimmedQuery)
                } else {
                    null
                },
                icon = if (trimmedQuery.isNotEmpty()) MorpheIcons.Search else null,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(rowPadding), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pluralStringResource(Res.plurals.versions_app_count, appRows.size, appRows.size), style = metaStyle, color = muted)
                Text(stringResource(Res.string.source_card_patches), style = metaStyle, color = muted)
            }
            Box(Modifier.fillMaxWidth().heightIn(max = AppsListMaxHeight)) {
                LazyColumn(
                    state = listState,
                    contentPadding = rowPadding,
                ) {
                    if (query.isBlank()) {
                        item(key = "__all__") {
                            AppFilterOptionRow(
                                label = allLabel,
                                patchCount = totalUniquePatches,
                                selected = selectedKey == null,
                                app = null,
                                isUniversal = false,
                                onClick = { onSelect(null) },
                            )
                        }
                    }
                    lazyListItems(shown, key = { it.key }) { (val key, val app, val patches) ->
                        AppFilterOptionRow(
                            label = app?.displayName ?: universalLabel,
                            subtitle = app?.packageName,
                            patchCount = patches.size,
                            selected = selectedKey == key,
                            app = app,
                            isUniversal = app == null,
                            onClick = { onSelect(key) },
                        )
                    }
                }
                if (scrolls) {
                    VerticalScrollbar(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        adapter = rememberScrollbarAdapter(listState),
                        style = scrollbar,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppFilterOptionRow(
    label: String,
    patchCount: Int,
    selected: Boolean,
    app: SupportedApp?,
    isUniversal: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val metaStyle = MorpheTheme.typography.bodySmall.copy(fontSize = 12.sp)
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val shape = if (MorpheTheme.corners.isSharp) RoundedCornerShape(0.dp) else MorpheTheme.shapes.small
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppsRowHeight)
            .clip(shape)
            .background(
                when {
                    selected -> MorpheTheme.colors.primary.copy(alpha = 0.14f)
                    hovered -> scheme.onSurface.copy(alpha = MorpheTheme.alphas.hover)
                    else -> Color.Transparent
                }
            )
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppsRowGap),
    ) {
        when {
            app != null -> MorpheAppAvatar(
                name = app.displayName,
                size = MorpheAvatarSize.SMALL,
                accentColor = appAccentColor(app.appIconColor),
                icon = rememberAppIcon(emptyList(), app.packageName),
            )
            isUniversal -> MorpheAppAvatar(
                name = label,
                size = MorpheAvatarSize.SMALL,
                vectorIcon = MorpheIcons.Public,
                accentColor = muted,
            )
            else -> MorpheAppAvatar(
                name = label,
                size = MorpheAvatarSize.SMALL,
                vectorIcon = MorpheIcons.Apps,
                accentColor = MorpheTheme.colors.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MorpheTheme.typography.bodySmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) MorpheTheme.colors.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MorpheTheme.typography.codeExtraSmall.copy(fontSize = 10.sp),
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = patchCount.toString(),
            style = metaStyle,
            color = if (selected) MorpheTheme.colors.primary else muted,
        )
    }
}

private enum class RowMatch { ALL, APP, PATCH, NONE }

private fun matchOf(
    row: AppRowModel,
    needle: String,
    matchesPatch: (PatchMetadata) -> Boolean,
): RowMatch {
    if (needle.isEmpty()) return RowMatch.ALL
    val app = row.app
    val appMatches = app != null &&
        (app.displayName.contains(needle, ignoreCase = true) || app.packageName.contains(needle, ignoreCase = true))
    return when {
        appMatches -> RowMatch.APP
        row.patches.any(matchesPatch) -> RowMatch.PATCH
        else -> RowMatch.NONE
    }
}

private fun PatchMetadata.matches(needle: String) =
    name.contains(needle, ignoreCase = true) || description.contains(needle, ignoreCase = true)

@Composable
private fun HeaderRow(modifier: Modifier = Modifier) {
    val style = MorpheTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = RowPaddingHorizontal, vertical = HeaderPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(CellGap),
    ) {
        Text(stringResource(Res.string.versions_column_app), style = style, color = color, modifier = Modifier.weight(APP_COLUMN_WEIGHT))
        Text(stringResource(Res.string.version_label_recommended), style = style, color = color, modifier = Modifier.width(RecommendedColumnWidth))
        Text(stringResource(Res.string.versions_column_supported), style = style, color = color, modifier = Modifier.weight(VERSIONS_COLUMN_WEIGHT))
        EndColumnLabel(stringResource(Res.string.source_card_patches), style, color, PatchesColumnWidth)
    }
}

@Composable
private fun AppRow(
    row: AppRowModel,
    expanded: Boolean,
    baseTag: String?,
    onToggle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val alphas = MorpheTheme.alphas
    (val bodyMedium, val bodySmall, val labelExtraSmall, val codeSmall, val codeExtraSmall) = MorpheTheme.typography
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val app = row.app
    val muted = scheme.onSurfaceVariant
    val name = app?.displayName ?: stringResource(Res.string.versions_universal)
    val uriHandler = LocalUriHandler.current
    val patchSourceHeader = LocalPatchSourceHeader.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    expanded -> scheme.surfaceContainerHigh
                    hovered -> scheme.onSurface.copy(alpha = alphas.hover)
                    else -> Color.Transparent
                }
            )
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onToggle)
            .padding(horizontal = RowPaddingHorizontal, vertical = RowPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(CellGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(APP_COLUMN_WEIGHT),
            horizontalArrangement = Arrangement.spacedBy(NameGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (app != null) {
                MorpheAppAvatar(
                    name = app.displayName,
                    size = MorpheAvatarSize.SMALL,
                    accentColor = appAccentColor(app.appIconColor),
                    icon = rememberAppIcon(emptyList(), app.packageName),
                )
            } else {
                MorpheAppAvatar(name = name, size = MorpheAvatarSize.SMALL, vectorIcon = MorpheIcons.Public, accentColor = muted)
            }
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CountGap), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (row.isNewApp) {
                        MorpheBadge(text = stringResource(Res.string.versions_new_app), tone = MorpheBadgeTone.Success)
                    }
                }
                Text(
                    text = app?.packageName ?: stringResource(Res.string.versions_universal_scope),
                    style = codeExtraSmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val deviceSdk = DeviceMonitor.state.collectAsState().value.deviceSdk
        val recommendedVersion = remember(app, deviceSdk) { app?.forDevice(deviceSdk)?.recommendedVersion }
        Text(
            text = recommendedVersion ?: if (app != null) stringResource(Res.string.home_app_row_any) else "",
            style = if (recommendedVersion != null) codeSmall else bodySmall,
            color = scheme.onSurface,
            modifier = Modifier.width(RecommendedColumnWidth),
        )

        Box(Modifier.weight(VERSIONS_COLUMN_WEIGHT)) {
            if (app == null || (app.supportedVersions.isEmpty() && app.experimentalVersions.isEmpty())) {
                Text(
                    text = stringResource(if (app == null) Res.string.versions_universal_scope else Res.string.versions_any_version),
                    style = bodySmall,
                    color = muted,
                )
            } else {
                val openVersion = { version: String ->
                    SupportedApp.getDownloadUrl(app.packageName, version)?.let { url ->
                        openUrlAndFollowRedirects(url, patchSourceHeader(app.packageName), uriHandler::openUri)
                    }
                    Unit
                }
                Column(verticalArrangement = Arrangement.spacedBy(VersionLineGap)) {
                    val dropped = if (baseTag != null) row.droppedVersions else emptyList()
                    if (app.supportedVersions.isNotEmpty() || dropped.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ChipGap),
                            verticalArrangement = Arrangement.spacedBy(ChipGap),
                        ) {
                            app.supportedVersions.forEach { version ->
                                if (version in row.newVersions && baseTag != null) {
                                    MorpheTooltip(stringResource(Res.string.versions_version_new_tip, baseTag)) {
                                        VersionChip(version, MorpheBadgeTone.Success) { openVersion(version) }
                                    }
                                } else {
                                    VersionChip(version, MorpheBadgeTone.Code) { openVersion(version) }
                                }
                            }
                            dropped.forEach { version ->
                                MorpheTooltip(stringResource(Res.string.versions_version_dropped_tip, baseTag.orEmpty())) {
                                    MorpheBadge(
                                        text = version,
                                        variant = MorpheBadgeVariant.OUTLINED,
                                        isCode = true,
                                        strikethrough = true,
                                    )
                                }
                            }
                        }
                    }
                    if (app.experimentalVersions.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ChipGap),
                            verticalArrangement = Arrangement.spacedBy(ChipGap),
                        ) {
                            app.experimentalVersions.forEach { version ->
                                MorpheTooltip(stringResource(Res.string.version_status_experimental_detail)) {
                                    VersionChip(version, MorpheBadgeTone.Warning) { openVersion(version) }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.width(PatchesColumnWidth),
            horizontalArrangement = Arrangement.spacedBy(CountGap, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = row.patches.size.toString(),
                    style = bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                )
                if (row.patchDelta != 0) {
                    Text(
                        text = FormatUtils.formatSignedDelta(row.patchDelta),
                        style = labelExtraSmall,
                        color = if (row.patchDelta > 0) MorpheTheme.colors.secondary else muted,
                    )
                }
            }
            MorpheChevron(expanded = expanded)
        }
    }
}

@Composable
private fun PatchPanel(
    row: AppRowModel,
    baseTag: String?,
    query: String,
    matchesPatch: (PatchMetadata) -> Boolean,
) {
    val shown = remember(row, query, matchesPatch) {
        val needle = query.trim()
        (row.patches + row.removed)
            .filter { needle.isEmpty() || matchesPatch(it) }
            .sortedWith(compareBy<PatchMetadata> { patchRank(it, row) }.thenBy { it.name.lowercase() })
    }
    val gridState = rememberLazyStaggeredGridState()
    val scrollbar = MorpheScrollbarStyle()
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerLow.copy(alpha = 0.65f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(HairlineWidth)
                .background(scheme.outlineVariant.copy(alpha = 0.5f))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = PanelIndent, end = RowPaddingHorizontal, top = PanelGap, bottom = RowPaddingVertical),
            verticalArrangement = Arrangement.spacedBy(PanelGap),
        ) {
            if (shown.isEmpty()) {
                val trimmedQuery = query.trim()
                MorpheSearchEmptyState(
                    compact = true,
                    subtitle = if (trimmedQuery.isNotEmpty()) {
                        stringResource(Res.string.patch_selection_search_no_matches, trimmedQuery)
                    } else {
                        null
                    },
                    icon = if (trimmedQuery.isNotEmpty()) MorpheIcons.Search else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = ((maxWidth + PatchColumnGap) / (PatchCellMinWidth + PatchColumnGap))
                        .toInt()
                        .coerceAtLeast(1)
                    val rowCount = (shown.size + columns - 1) / columns
                    val fitsWithoutScroll = rowCount <= 2

                    if (fitsWithoutScroll) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(PatchRowGap),
                        ) {
                            shown.chunked(columns).forEach { rowPatches ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(PatchColumnGap),
                                ) {
                                    rowPatches.forEach { patch ->
                                        Box(Modifier.weight(1f)) {
                                            PatchCell(
                                                patch = patch,
                                                isAdded = patch.name in row.added,
                                                isRemoved = patch in row.removed,
                                                baseTag = baseTag,
                                            )
                                        }
                                    }
                                    repeat(columns - rowPatches.size) {
                                        Box(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxWidth().heightIn(max = PatchListMaxHeight)) {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Adaptive(PatchCellMinWidth),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(PatchColumnGap),
                                verticalItemSpacing = PatchRowGap,
                                contentPadding = PaddingValues(end = scrollbar.thickness + PatchColumnGap, bottom = PatchListBottomClearance),
                            ) {
                                items(shown, key = { patch -> patchKey(patch, row) }) { patch ->
                                    PatchCell(
                                        patch = patch,
                                        isAdded = patch.name in row.added,
                                        isRemoved = patch in row.removed,
                                        baseTag = baseTag,
                                    )
                                }
                            }
                            VerticalScrollbar(
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                                adapter = remember(gridState) { LazyStaggeredGridScrollbarAdapter(gridState) },
                                style = scrollbar,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatchCell(
    patch: PatchMetadata,
    isAdded: Boolean,
    isRemoved: Boolean,
    baseTag: String?,
) {
    val bodySmall = MorpheTheme.typography.bodySmall
    val labelSmall = MorpheTheme.typography.labelSmall
    val scheme = MaterialTheme.colorScheme
    val hasOptions = patch.options.isNotEmpty()
    var showOptions by remember { mutableStateOf(false) }
    val cellShape = if (MorpheTheme.corners.isSharp) RoundedCornerShape(0.dp) else MorpheTheme.shapes.small

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cellShape)
            .background(scheme.surfaceContainer)
            .outlineBorder(scheme.outlineVariant.copy(alpha = 0.45f), cellShape)
            .then(
                if (hasOptions) {
                    Modifier
                        .handCursor()
                        .clickable(role = Role.Button) { showOptions = !showOptions }
                } else {
                    Modifier
                }
            )
            .padding(PatchCellPadding),
        verticalArrangement = Arrangement.spacedBy(PatchCellGap),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(CountGap),
            verticalArrangement = Arrangement.spacedBy(ChipGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = patch.name,
                style = bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (isRemoved) TextDecoration.LineThrough else null,
                ),
                color = if (isRemoved) scheme.onSurfaceVariant else scheme.onSurface,
            )
            if (isAdded && baseTag != null) {
                MorpheTooltip(stringResource(Res.string.versions_patch_new_tip, baseTag)) {
                    MorpheBadge(text = stringResource(Res.string.patch_selection_badge_new), tone = MorpheBadgeTone.Success)
                }
            }
            if (isRemoved && baseTag != null) {
                MorpheTooltip(stringResource(Res.string.versions_patch_removed_tip, baseTag)) {
                    MorpheBadge(
                        text = stringResource(Res.string.versions_patch_removed),
                        variant = MorpheBadgeVariant.OUTLINED,
                        strikethrough = true,
                    )
                }
            }
            if (!patch.isEnabled) {
                MorpheTooltip(stringResource(Res.string.versions_patch_off_tip)) {
                    MorpheBadge(
                        text = stringResource(Res.string.versions_patch_off),
                        icon = MorpheIcons.Lock,
                        tone = MorpheBadgeTone.Warning,
                    )
                }
            }
            if (hasOptions) {
                MorpheBadge(
                    text = pluralStringResource(Res.plurals.versions_option_count, patch.options.size, patch.options.size),
                    icon = MorpheIcons.Tune,
                    tone = if (showOptions) MorpheBadgeTone.Primary else MorpheBadgeTone.Neutral,
                )
            }
        }
        if (patch.description.isNotBlank()) {
            Text(
                text = rememberTranslated(patch.description),
                style = bodySmall,
                color = scheme.onSurfaceVariant,
                textDecoration = if (isRemoved) TextDecoration.LineThrough else null,
            )
        }
        if (hasOptions) {
            AnimatedVisibility(visible = showOptions, enter = DisclosureEnter, exit = DisclosureExit) {
                Column(verticalArrangement = Arrangement.spacedBy(PatchCellGap)) {
                    patch.options.forEach { (val title, val description) ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(cellShape)
                                .background(scheme.onSurface.copy(alpha = MorpheTheme.alphas.hover))
                                .padding(OptionPadding)
                        ) {
                            Text(title, style = labelSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
                            if (description.isNotBlank()) {
                                Text(rememberTranslated(description), style = labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionChip(version: String, tone: MorpheBadgeTone, onOpen: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    MorpheBadge(
        tone = tone,
        isCode = true,
        modifier = Modifier
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onOpen),
    ) {
        Text(text = version, style = MorpheTheme.typography.codeSmall, color = LocalContentColor.current)
        Icon(
            MorpheIcons.OpenInNew,
            contentDescription = null,
            tint = LocalContentColor.current.copy(alpha = if (hovered) 1f else MorpheTheme.alphas.secondaryText),
            modifier = Modifier.size(MorpheTheme.dimens.iconSmall),
        )
    }
}

private fun patchRank(patch: PatchMetadata, row: AppRowModel) = when {
    patch.name in row.added -> 0
    patch in row.removed -> 1
    else -> 2
}

private fun patchKey(patch: PatchMetadata, row: AppRowModel) =
    (if (patch in row.removed) "removed:" else "") + patch.uniqueId

internal data class StaggeredLaneItem(
    val index: Int,
    val lane: Int,
    val top: Int,
    val height: Int,
)

internal data class StaggeredScrollMetrics(
    val scrollOffset: Double,
    val contentSize: Double,
    val averageLineStep: Double,
)

internal fun computeStaggeredScrollMetrics(
    visible: List<StaggeredLaneItem>,
    totalCount: Int,
    viewportHeight: Int,
    beforePadding: Int,
    afterPadding: Int,
    spacing: Int,
    canScrollBackward: Boolean,
): StaggeredScrollMetrics {
    if (visible.isEmpty() || totalCount <= 0) {
        return StaggeredScrollMetrics(scrollOffset = 0.0, contentSize = 0.0, averageLineStep = 0.0)
    }
    val lanes = (visible.maxOfOrNull { it.lane + 1 } ?: 1).coerceAtLeast(1)
    val avgHeight = visible.sumOf { it.height }.toDouble() / visible.size
    val lineStep = avgHeight + spacing
    val padding = beforePadding + afterPadding

    if (visible.size == totalCount) {
        val top = visible.minOf { it.top }
        val bottom = visible.maxOf { (val top, val height) -> top + height }
        val scrolled = if (!canScrollBackward) 0.0 else (beforePadding - top).coerceAtLeast(0).toDouble()
        val total = (bottom - top + padding).coerceAtLeast(0).toDouble()
        return StaggeredScrollMetrics(scrollOffset = scrolled, contentSize = total, averageLineStep = lineStep)
    }

    val scrolledBefore = when {
        !canScrollBackward -> 0.0
        visible.first().index == 0 -> (beforePadding - visible.minOf { it.top }).coerceAtLeast(0).toDouble()
        else -> {
            val topPerLane = visible.groupBy { it.lane }.values.map { laneItems -> laneItems.minBy { it.index } }
            val avgEstimate = topPerLane.sumOf { (val index, val top) ->
                (index / lanes) * lineStep - top + beforePadding
            } / topPerLane.size
            avgEstimate.coerceAtLeast(0.0)
        }
    }

    val maxBottom = visible.maxOf { (val top, val height) -> top + height }
    val visibleOverflow = (maxBottom + afterPadding - viewportHeight).coerceAtLeast(0).toDouble()
    val unseenTrailing = (totalCount - 1 - visible.last().index).coerceAtLeast(0)
    val remainingScroll = if (unseenTrailing == 0) {
        visibleOverflow
    } else {
        val bottomPerLane = visible.groupBy { it.lane }.values.map { laneItems ->
            laneItems.maxOf { (val top, val height) -> top + height }
        }
        val trailingSpan = (unseenTrailing.toDouble() / lanes) * lineStep
        val estimatedOverflow = (bottomPerLane.average() + trailingSpan + afterPadding - viewportHeight).coerceAtLeast(0.0)
        maxOf(visibleOverflow, estimatedOverflow)
    }

    return StaggeredScrollMetrics(
        scrollOffset = scrolledBefore,
        contentSize = scrolledBefore + viewportHeight + remainingScroll,
        averageLineStep = lineStep,
    )
}

/** [ScrollbarAdapter] bridging [LazyStaggeredGridState] for desktop [VerticalScrollbar]. */
private class LazyStaggeredGridScrollbarAdapter(
    private val state: LazyStaggeredGridState,
) : ScrollbarAdapter {

    private val metrics by derivedStateOf {
        val info = state.layoutInfo
        computeStaggeredScrollMetrics(
            visible = info.visibleItemsInfo.map {
                StaggeredLaneItem(index = it.index, lane = it.lane, top = it.offset.y, height = it.size.height)
            },
            totalCount = info.totalItemsCount,
            viewportHeight = info.viewportSize.height,
            beforePadding = info.beforeContentPadding,
            afterPadding = info.afterContentPadding,
            spacing = info.mainAxisItemSpacing,
            canScrollBackward = state.canScrollBackward,
        )
    }

    override val viewportSize: Double
        get() = state.layoutInfo.viewportSize.height.toDouble()

    override val scrollOffset: Double
        get() = metrics.scrollOffset

    override val contentSize: Double
        get() = metrics.contentSize

    override suspend fun scrollTo(scrollOffset: Double) {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty() || info.totalItemsCount == 0) return
        val target = scrollOffset.coerceIn(0.0, maxScrollOffset)
        val distance = target - this.scrollOffset
        if (abs(distance) <= viewportSize) {
            state.scrollBy(distance.toFloat())
            return
        }
        if (target >= maxScrollOffset - 0.5) {
            state.scrollToItem(info.totalItemsCount - 1, 0)
            return
        }
        val lineStep = metrics.averageLineStep
        if (lineStep <= 0.0) return
        val lanes = (items.maxOfOrNull { it.lane + 1 } ?: 1).coerceAtLeast(1)
        val lineIndex = (target / lineStep).toInt().coerceAtLeast(0)
        val itemIndex = (lineIndex * lanes).coerceIn(0, info.totalItemsCount - 1)
        val itemOffset = (target - lineIndex * lineStep).roundToInt().coerceAtLeast(0)
        state.scrollToItem(itemIndex, itemOffset)
    }
}

internal fun buildRows(contents: BundleContents, base: BundleContents?): List<AppRowModel> {
    fun patchesFor(source: BundleContents, packageName: String?) =
        if (packageName == null) source.patches.filter { it.isUniversal }
        else source.patches.filter { patch -> patch.compatiblePackages.any { it.name == packageName } }

    fun model(key: String, app: SupportedApp?): AppRowModel {
        val packageName = app?.packageName
        val mine = patchesFor(contents, packageName)
        val baseApp = base?.apps?.find { it.packageName == packageName }
        val theirs = base?.let { patchesFor(it, packageName) }.orEmpty()
        val mineNames = mine.map { it.name }.toSet()
        val theirNames = theirs.map { it.name }.toSet()
        return AppRowModel(
            key = key,
            app = app,
            patches = mine,
            added = if (base == null) emptySet() else mineNames - theirNames,
            removed = if (base == null) emptyList() else theirs.filter { it.name !in mineNames },
            newVersions = if (baseApp == null) emptySet() else app?.supportedVersions.orEmpty().toSet() - baseApp.supportedVersions.toSet(),
            droppedVersions = if (baseApp == null || app == null) emptyList()
            else baseApp.supportedVersions.filter { it !in app.supportedVersions && it !in app.experimentalVersions },
            patchDelta = if (base == null) 0 else mine.size - theirs.size,
            isNewApp = base != null && app != null && baseApp == null,
        )
    }

    val appRows = contents.apps.map { model(it.packageName, it) }
    val hasUniversal = contents.patches.any { it.isUniversal } || base?.patches?.any { it.isUniversal } == true
    return if (hasUniversal) appRows + model(UNIVERSAL_KEY, null) else appRows
}
