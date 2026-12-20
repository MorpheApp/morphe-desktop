/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patches

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.morphe.gui.LocalNavController
import app.morphe.gui.ui.components.MorpheBanners
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.OfflineBanner
import app.morphe.gui.ui.components.ScreenErrorDialog
import app.morphe.gui.ui.components.sources.SourceLogo
import app.morphe.gui.ui.screens.home.components.releaseUrl
import app.morphe.gui.ui.screens.patches.components.patches.*
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.LocalPatchSourceHeader
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ContentInset = 16.dp
private val LoadingIndicatorSize = 48.dp
private val LoadingGap = 16.dp
private val EmptyGap = 12.dp

@Composable
fun PatchesScreen(
    showChangelogOnly: Boolean = false,
    viewModel: PatchesViewModel = koinViewModel()
) {
    PatchesScreenContent(viewModel = viewModel, showChangelogOnly = showChangelogOnly)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PatchesScreenContent(
    viewModel: PatchesViewModel,
    showChangelogOnly: Boolean = false,
) {
    val navController = LocalNavController.current
    val uriHandler = LocalUriHandler.current
    val patchSourceHeader = remember(viewModel) { { _: String -> viewModel.downloadHeaders() } }
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val exportTitle = stringResource(Res.string.patches_export_options_title)
    ScreenErrorDialog(
        error = uiState.error,
        title = stringResource(Res.string.patches_dialog_error_title),
        onDismiss = { viewModel.clearError() },
        onRetry = {
            viewModel.clearError()
            viewModel.loadReleases()
        }
    )

    Column(modifier = Modifier.fillMaxSize()) {
        PatchesHeader(
            title = uiState.sourceName.ifBlank { stringResource(Res.string.patches_title_select_bundle_version) },
            subtitle = if (showChangelogOnly) stringResource(Res.string.source_card_all_versions) else stringResource(Res.string.source_card_patches),
            isLocalSource = uiState.isLocalSource,
            isLoading = uiState.isLoading,
            showRefresh = showChangelogOnly,
            onBackClick = { navController.popBackStack() },
            onRefreshClick = { viewModel.loadReleases() },
            leading = uiState.source?.let { source ->
                { SourceLogo(source, MorpheIconButtonSize.TOP_BAR.size) }
            },
        )

        when {
            uiState.isLocalSource && showChangelogOnly -> LocalSourceBanner(
                patchFile = uiState.downloadedPatchFile,
                modifier = Modifier.padding(ContentInset)
            )
            uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingIndicator(
                        modifier = Modifier.size(LoadingIndicatorSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(LoadingGap))
                    Text(
                        text = stringResource(Res.string.patches_fetching_releases),
                        style = MorpheTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            uiState.allReleases.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.patches_no_releases_found),
                        style = MorpheTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(EmptyGap))
                    MorpheButton(
                        onClick = { viewModel.loadReleases() },
                        label = stringResource(Res.string.retry),
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                    )
                }
            }
            else -> {
                if (uiState.isOffline) {
                    MorpheBanners(inset = ContentInset) {
                        OfflineBanner(onRetry = { viewModel.loadReleases() })
                    }
                }
                val sourceUrl = uiState.sourceUrl
                val selectedReleaseUrl = uiState.selectedRelease?.let { (val tagName, val pageUrl) ->
                    sourceUrl?.let { releaseUrl(it, tagName, pageUrl) } ?: pageUrl
                }
                val onExportOptions: () -> Unit = {
                    scope.launch {
                        val dest = MorpheFilePicker.saveFile(
                            title = exportTitle,
                            baseName = "options",
                            extension = "json",
                        ) ?: return@launch
                        viewModel.exportOptionsJson(dest)
                    }
                }
                Row(Modifier.fillMaxSize()) {
                    if (showChangelogOnly) {
                        val actions = VersionDetailActions(
                            onSelect = viewModel::selectRelease,
                            onUse = viewModel::useSelected,
                            onFollowOnUseChange = viewModel::setFollowOnUse,
                            onAutoUpdateChange = viewModel::setAutoUpdate,
                            onDownload = viewModel::downloadSelected,
                            onDelete = viewModel::deleteSelected,
                            onExport = onExportOptions,
                            onShowInFolder = viewModel::showInFolder,
                            onOpenReleasePage = selectedReleaseUrl?.let { url ->
                                { uriHandler.openUri(url) }
                            },
                        )
                        VersionRail(
                            state = uiState,
                            onChannelSelected = viewModel::setChannel,
                            onQueryChange = viewModel::setVersionQuery,
                            onSelect = viewModel::selectRelease,
                        )
                        CompositionLocalProvider(LocalPatchSourceHeader provides patchSourceHeader) {
                            VersionDetail(
                                state = uiState,
                                actions = actions,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    } else {
                        var showVersionRail by remember { mutableStateOf(false) }
                        val targetRailWidth = 340.dp
                        val railWidth by animateDpAsState(
                            targetValue = if (showVersionRail && !uiState.isLocalSource) targetRailWidth else 0.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        )
                        if (railWidth > 0.dp) {
                            Box(Modifier.width(railWidth).fillMaxHeight().clipToBounds()) {
                                VersionRail(
                                    state = uiState,
                                    onChannelSelected = viewModel::setChannel,
                                    onQueryChange = viewModel::setVersionQuery,
                                    onSelect = viewModel::selectRelease,
                                    modifier = Modifier.requiredWidth(targetRailWidth),
                                )
                            }
                        }
                        CompositionLocalProvider(LocalPatchSourceHeader provides patchSourceHeader) {
                            PatchesDetail(
                                state = uiState,
                                onUse = viewModel::useSelected,
                                onExportOptions = onExportOptions,
                                onShowInFolder = viewModel::showInFolder,
                                onDownload = viewModel::downloadSelected,
                                onDelete = viewModel::deleteSelected,
                                showVersionRail = showVersionRail,
                                onToggleVersionRail = { showVersionRail = !showVersionRail },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}
