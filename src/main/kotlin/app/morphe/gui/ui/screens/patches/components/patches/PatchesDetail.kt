/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patches.components.patches

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.humanSize
import app.morphe.gui.ui.screens.home.components.relativeOrShortDate
import app.morphe.gui.ui.screens.patches.BundleContents
import app.morphe.gui.ui.screens.patches.PatchesUiState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.cardFill
import app.morphe.gui.ui.theme.channelColor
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
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val release = state.selectedRelease ?: return
    val contents = state.contents[release.tagName]
    val rows = remember(contents) { contents?.let { buildRows(it, null) }.orEmpty() }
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DetailPaddingHorizontal),
            verticalAlignment = Alignment.Top,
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
                )
                PatchesMetaLine(
                    release = release,
                    contents = contents,
                    isLocalSource = state.isLocalSource,
                )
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
                )
            }
        }
        PatchesAppsSection(
            state = state,
            release = release,
            contents = contents,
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
    isLocalSource: Boolean = false,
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
    val items = buildList<@Composable () -> Unit> {
        add {
            Text(
                text = channelLabel,
                style = style.copy(fontWeight = FontWeight.Medium),
                color = channelColor(channel),
            )
        }
        release.publishedMillis()?.let { millis ->
            add { Text(relativeOrShortDate(millis, compact = false), style = style, color = muted) }
        }
        if (contents != null) {
            add {
                Text(
                    text = pluralStringResource(Res.plurals.versions_patch_count, contents.patches.size, contents.patches.size),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            add {
                Text(
                    text = pluralStringResource(Res.plurals.versions_app_count, contents.apps.size, contents.apps.size),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        release.patchAssetSize()?.let { size ->
            add { Text(humanSize(size), style = style, color = muted) }
        }
    }
    FlowRow(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MetaLineSpacing),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                Box(
                    Modifier
                        .padding(horizontal = MetaDotSpacing)
                        .size(MetaDotSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
            item()
        }
    }
}

@Composable
private fun PatchesAppsSection(
    state: PatchesUiState,
    release: Release,
    contents: BundleContents?,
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
                base = null,
                baseTag = null,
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
            !isCached -> MorphePanel(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DetailPaddingHorizontal),
                color = cardFill,
            ) {
                Row(
                    modifier = Modifier.padding(PanelPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ActionGap),
                ) {
                    Icon(
                        MorpheIcons.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(MorpheTheme.dimens.iconLarge),
                    )
                    Text(
                        text = stringResource(Res.string.versions_locked),
                        style = MorpheTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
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
        }
    }
}