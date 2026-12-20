/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patches.components.patches

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.Role
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.util.rememberEasedProgress
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.Release
import app.morphe.engine.model.patchAssetSize
import app.morphe.engine.model.publishedMillis
import app.morphe.engine.patches.PatchResolver.Channel
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheMenuItem
import app.morphe.gui.ui.components.MorpheOverflowMenu
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.humanSize
import app.morphe.gui.ui.screens.home.components.relativeOrShortDate
import app.morphe.gui.ui.screens.patching.components.ExpertLinearProgressBar
import app.morphe.gui.ui.screens.patches.BundleContents
import app.morphe.gui.ui.screens.patches.PatchesUiState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.cardFill
import app.morphe.gui.ui.theme.channelColor
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val DetailPaddingHorizontal = 16.dp
private val DetailPaddingVertical = 16.dp
private val SectionGap = 12.dp
private val HeaderTopGap = 2.dp
private val StatusGap = 8.dp
private val ActionGap = 10.dp
private val MetaDotSize = 3.dp
private val MetaDotSpacing = 10.dp
private val MetaLineSpacing = 4.dp
private val PanelPadding = 16.dp
private val ProgressSize = 16.dp
private val ProgressStroke = 2.dp

@Composable
internal fun PatchesDetail(
    state: PatchesUiState,
    onUse: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onExportOptions: () -> Unit,
    onShowInFolder: () -> Unit,
    showVersionRail: Boolean = false,
    onToggleVersionRail: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val release = state.selectedRelease ?: return
    val isCached = release.tagName in state.cachedReleaseVersions
    val isInUse = release.tagName == state.inUseTag
    val contents = state.contents[release.tagName]
    val base = if (isInUse) null else state.inUseTag?.let { state.contents[it] }
    val baseTag = if (isInUse) null else state.inUseTag
    val rows = remember(contents, base) { contents?.let { buildRows(it, base) }.orEmpty() }
    val universalLabel = stringResource(Res.string.versions_universal)

    var query by remember { mutableStateOf("") }
    var selectedAppKey by remember(contents) { mutableStateOf<String?>(null) }
    val activeAppKey = selectedAppKey?.takeIf { key -> rows.any { it.key == key } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = DetailPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        val hasSubtitle = contents != null || isCached
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DetailPaddingHorizontal),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = if (hasSubtitle) Alignment.Top else Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(HeaderTopGap),
                ) {
                    Text(
                        text = stringResource(Res.string.versions_apps_and_patches),
                        style = MorpheTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    if (hasSubtitle) {
                        PatchesMetaLine(
                            release = release,
                            contents = contents,
                            base = base,
                            isLocalSource = state.isLocalSource,
                            showReleaseInfo = isCached,
                        )
                    }
                }
                if (isCached) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ActionGap),
                    ) {
                        if (!isInUse && !state.isLocalSource) {
                            MorpheButton(
                                label = stringResource(Res.string.delete),
                                icon = MorpheIcons.Delete,
                                variant = MorpheButtonVariant.OUTLINED,
                                size = MorpheButtonSize.COMPACT,
                                onClick = onDelete,
                            )
                        }
                        MorpheOverflowMenu(
                            contentDescription = stringResource(Res.string.source_card_more_description),
                        ) { close ->
                            MorpheMenuItem(MorpheIcons.Download, stringResource(Res.string.patches_export_options_title)) {
                                close()
                                onExportOptions()
                            }
                            MorpheMenuItem(MorpheIcons.FolderOpen, stringResource(Res.string.source_card_show_in_folder)) {
                                close()
                                onShowInFolder()
                            }
                        }
                    }
                }
            }
            if ((onToggleVersionRail != null && !state.isLocalSource) || contents != null || (isCached && !isInUse)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ActionGap),
                ) {
                    if (onToggleVersionRail != null && !state.isLocalSource) {
                        val toggleHover = remember { MutableInteractionSource() }
                        val toggleHovered by toggleHover.collectIsHoveredAsState()
                        val toggleShape = if (MorpheTheme.corners.isSharp) RoundedCornerShape(0.dp) else MorpheTheme.shapes.small
                        val scheme = MaterialTheme.colorScheme
                        Row(
                            modifier = Modifier
                                .height(MorpheTheme.dimens.controlHeight)
                                .clip(toggleShape)
                                .background(if (toggleHovered) scheme.surfaceContainerHigh else scheme.surfaceContainer)
                                .outlineBorder(scheme.outlineVariant, toggleShape)
                                .hoverable(toggleHover)
                                .handCursor()
                                .clickable(interactionSource = toggleHover, indication = null, role = Role.Button, onClick = onToggleVersionRail)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (showVersionRail) MorpheIcons.KeyboardArrowLeft else MorpheIcons.KeyboardArrowRight,
                                contentDescription = stringResource(if (showVersionRail) Res.string.collapse else Res.string.source_card_all_versions),
                                tint = scheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(Res.string.source_card_all_versions),
                                style = MorpheTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    if (contents != null) {
                        BundleAppsControls(
                            query = query,
                            onQueryChange = { query = it },
                            rows = rows,
                            totalUniquePatches = contents.patches.size,
                            selectedKey = activeAppKey,
                            universalLabel = universalLabel,
                            onSelectApp = { selectedAppKey = it },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (isCached && !isInUse) {
                        MorpheButton(
                            label = stringResource(Res.string.versions_use, release.tagName),
                            variant = MorpheButtonVariant.PRIMARY,
                            size = MorpheButtonSize.COMPACT,
                            enabled = state.downloadingTag == null,
                            onClick = onUse,
                        )
                    }
                }
            }
        }
        PatchesAppsSection(
            state = state,
            release = release,
            contents = contents,
            base = base,
            baseTag = baseTag,
            query = query,
            activeAppKey = activeAppKey,
            onDownload = onDownload,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun PatchesMetaLine(
    release: Release,
    contents: BundleContents?,
    base: BundleContents? = null,
    isLocalSource: Boolean = false,
    showReleaseInfo: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val isDev = release.isDevRelease()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MorpheTheme.typography.labelMedium
    val channel = when {
        isLocalSource -> Channel.LOCAL
        isDev -> Channel.PRERELEASE
        else -> Channel.STABLE
    }
    val channelLabel = stringResource(
        when {
            isLocalSource -> Res.string.version_label_local
            isDev -> Res.string.version_label_prerelease
            else -> Res.string.version_label_stable
        }
    )
    FlowRow(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MetaLineSpacing),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = showReleaseInfo,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channelLabel,
                    style = style.copy(fontWeight = FontWeight.Medium),
                    color = channelColor(channel),
                )
                release.publishedMillis()?.let { millis ->
                    MetaDot()
                    Text(relativeOrShortDate(millis, compact = false), style = style, color = muted)
                }
                if (contents != null) MetaDot()
            }
        }
        if (contents != null) {
            val patchDelta = base?.let { contents.patches.size - it.patches.size }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StatusGap),
            ) {
                Text(
                    text = pluralStringResource(Res.plurals.versions_patch_count, contents.patches.size, contents.patches.size),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (patchDelta != null && patchDelta != 0) {
                    MorpheBadge(
                        text = app.morphe.gui.util.FormatUtils.formatSignedDelta(patchDelta),
                        tone = if (patchDelta > 0) MorpheBadgeTone.Success else MorpheBadgeTone.Neutral,
                    )
                }
            }
            MetaDot()
            Text(
                text = pluralStringResource(Res.plurals.versions_app_count, contents.apps.size, contents.apps.size),
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        release.patchAssetSize()?.let { size ->
            AnimatedVisibility(
                visible = showReleaseInfo,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (contents != null) MetaDot()
                    Text(humanSize(size), style = style, color = muted)
                }
            }
        }
    }
}

@Composable
private fun MetaDot() {
    Box(
        Modifier
            .padding(horizontal = MetaDotSpacing)
            .size(MetaDotSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun PatchesAppsSection(
    state: PatchesUiState,
    release: Release,
    contents: BundleContents?,
    base: BundleContents?,
    baseTag: String?,
    query: String,
    activeAppKey: String?,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCached = release.tagName in state.cachedReleaseVersions
    Box(modifier = modifier) {
        when {
            contents != null -> BundleAppsTable(
                contents = contents,
                base = base,
                baseTag = baseTag,
                scrollable = true,
                externalQuery = query,
                externalSelectedAppKey = activeAppKey,
                showControls = false,
                modifier = Modifier.fillMaxSize(),
            )
            release.tagName in state.loadingContents -> Row(
                modifier = Modifier.padding(horizontal = DetailPaddingHorizontal),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StatusGap),
            ) {
                CircularProgressIndicator(Modifier.size(ProgressSize), strokeWidth = ProgressStroke)
                Text(
                    stringResource(Res.string.versions_reading),
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            !isCached && !state.isLocalSource -> {
                val downloadingThis = state.downloadingTag == release.tagName
                val totalBytes = release.patchAssetSize()
                val rawProgress = if (downloadingThis) state.downloadProgress.coerceIn(0f, 1f) else 0f
                val smoothProgress = rememberEasedProgress(rawProgress)
                val displayProgress = if (downloadingThis) smoothProgress.coerceIn(0f, 1f) else 0f
                val downloadedBytes = totalBytes?.let { (it * displayProgress).toLong() }
                val muted = MaterialTheme.colorScheme.onSurfaceVariant

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DetailPaddingHorizontal),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MorphePanel(
                        modifier = Modifier.fillMaxWidth(),
                        color = cardFill,
                    ) {
                        Column(
                            modifier = Modifier.padding(PanelPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ActionGap),
                            ) {
                                Icon(
                                    MorpheIcons.CloudOff,
                                    contentDescription = null,
                                    tint = muted,
                                    modifier = Modifier.size(MorpheTheme.dimens.iconLarge),
                                )
                                Text(
                                    text = if (downloadingThis) {
                                        stringResource(
                                            Res.string.versions_downloading_progress,
                                            (displayProgress * 100).toInt(),
                                        )
                                    } else {
                                        stringResource(Res.string.versions_locked)
                                    },
                                    style = MorpheTheme.typography.bodySmall,
                                    color = muted,
                                    modifier = Modifier.weight(1f),
                                )
                                if (downloadingThis && downloadedBytes != null && totalBytes != null) {
                                    Text(
                                        text = stringResource(
                                            Res.string.update_banner_progress_size,
                                            humanSize(downloadedBytes),
                                            humanSize(totalBytes),
                                        ),
                                        style = MorpheTheme.typography.labelSmall,
                                        color = MorpheTheme.colors.primary,
                                    )
                                } else {
                                    MorpheButton(
                                        label = stringResource(Res.string.download),
                                        icon = MorpheIcons.Download,
                                        variant = MorpheButtonVariant.OUTLINED,
                                        size = MorpheButtonSize.COMPACT,
                                        enabled = state.downloadingTag == null,
                                        onClick = onDownload,
                                    )
                                }
                            }
                            if (downloadingThis) {
                                ExpertLinearProgressBar(progress = { displayProgress })
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        release.publishedMillis()?.let { millis ->
                            Text(
                                text = relativeOrShortDate(millis, compact = false),
                                style = MorpheTheme.typography.labelMedium,
                                color = muted,
                            )
                        }
                        if (release.publishedMillis() != null && totalBytes != null) {
                            MetaDot()
                        }
                        totalBytes?.let { size ->
                            Text(
                                text = humanSize(size),
                                style = MorpheTheme.typography.labelMedium,
                                color = muted,
                            )
                        }
                    }
                }
            }
            else -> MorphePanel(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DetailPaddingHorizontal),
                color = cardFill,
            ) {
                Row(
                    modifier = Modifier.padding(PanelPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ActionGap),
                ) {
                    Icon(
                        MorpheIcons.Error,
                        contentDescription = null,
                        tint = MorpheTheme.colors.danger,
                        modifier = Modifier.size(MorpheTheme.dimens.iconLarge),
                    )
                    Text(
                        text = state.error ?: stringResource(Res.string.home_patch_file_corrupted),
                        style = MorpheTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}