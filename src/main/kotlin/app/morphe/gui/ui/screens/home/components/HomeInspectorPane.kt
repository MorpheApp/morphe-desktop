/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.model.VersionStatus
import app.morphe.engine.util.DownloadUrlResolver.openUrlAndFollowRedirects
import app.morphe.gui.LocalSeasonalEvent
import app.morphe.gui.LocalShowGreetingPhrases
import app.morphe.gui.helpers.ApkDownload
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.ApkDownloadTarget
import app.morphe.gui.ui.components.ApkDownloadAction
import app.morphe.gui.ui.components.ApkDownloadChip
import app.morphe.gui.ui.components.AppCard
import app.morphe.gui.ui.components.FormFactorBadge
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.appCardColors
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.rememberLabelColumnWidth
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.ApkInfo
import app.morphe.gui.ui.screens.home.HomeUiState
import app.morphe.gui.ui.screens.home.PatchedAppState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.SeasonalEvent
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.ui.theme.panelFill
import app.morphe.gui.util.AppIconSource
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.LocalPatchSourceHeader
import app.morphe.gui.util.StatusColorType
import app.morphe.gui.util.rememberAppIcon
import app.morphe.gui.util.resolveStatusColorType
import app.morphe.gui.util.toColor
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import java.time.LocalTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private sealed interface InspectorMode {
    data object HelperDownload : InspectorMode
    data object Analyzing : InspectorMode
    data class StagedApk(val filePath: String) : InspectorMode
    data class SelectedApp(val packageName: String) : InspectorMode
    data object Idle : InspectorMode
}

/** Fixed-width right contextual inspector handling analyzing, staged APK, app inspection, and idle states. */
@Composable
internal fun HomeInspectorPane(
    uiState: HomeUiState,
    entries: List<HomeAppEntry>,
    inspectedEntry: HomeAppEntry?,
    patchesLoaded: Boolean,
    patchSourceNames: List<String>,
    selectedPatchSource: String?,
    onSelectPatchSource: ((String) -> Unit)?,
    isSimple: Boolean,
    isBatchRunning: Boolean,
    onSelectPackage: (String?) -> Unit,
    onClearApk: () -> Unit,
    onBrowseClick: () -> Unit,
    onContinueClick: () -> Unit,
    onQuickRepatch: (PatchedAppRecord) -> Unit,
    onInstallPatched: (String) -> Unit,
    onOpenPatchedFolder: (PatchedAppRecord) -> Unit,
    onOpenFullOptions: (PatchedAppRecord) -> Unit,
    onPatchOutdatedAll: () -> Unit,
    hiddenPackages: Set<String> = emptySet(),
    onRequestHideApp: (HomeAppEntry) -> Unit = {},
    onUnhideApp: (HomeAppEntry) -> Unit = {},
    installingPackage: String? = null,
    preparingPatch: Boolean = false,
    patchPrepProgress: Pair<String, Float>? = null,
    modifier: Modifier = Modifier,
) {
    val visibleEntries = remember(entries, hiddenPackages) {
        entries.filter { it.packageName !in hiddenPackages }
    }
    val downloads: ApkDownloadCoordinator = koinInject()
    val helperDownload by downloads.active.collectAsState()
    val isDownloading = helperDownload?.stage?.isRunning == true
    // The download card covers the app it was started from. Picking another app while it runs shows that app.
    val downloadStartedFrom = remember(helperDownload?.target, isDownloading) { inspectedEntry?.packageName }
    val pickedOtherApp = inspectedEntry != null && inspectedEntry.packageName != downloadStartedFrom
    val mode = when {
        helperDownload != null && !(isDownloading && pickedOtherApp) -> InspectorMode.HelperDownload
        uiState.isAnalyzing -> InspectorMode.Analyzing
        inspectedEntry != null -> InspectorMode.SelectedApp(inspectedEntry.packageName)
        uiState.apkInfo != null -> InspectorMode.StagedApk(uiState.apkInfo.filePath)
        else -> InspectorMode.Idle
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)),
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
            },
            label = "homeInspectorMode",
            modifier = Modifier.fillMaxSize(),
        ) { target ->
            when (target) {
                InspectorMode.HelperDownload -> {
                    val download = helperDownload ?: return@AnimatedContent
                    HelperDownloadInspector(download = download, downloads = downloads)
                }
                InspectorMode.Analyzing -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnalyzingSection()
                    }
                }
                is InspectorMode.StagedApk -> {
                    val apkInfo = uiState.apkInfo ?: return@AnimatedContent
                    StagedApkInspector(
                        apkInfo = apkInfo,
                        patchesLoaded = patchesLoaded,
                        patchSourceNames = patchSourceNames,
                        selectedPatchSource = selectedPatchSource,
                        onSelectPatchSource = onSelectPatchSource,
                        isSimple = isSimple,
                        onClearClick = onClearApk,
                        onChangeClick = onBrowseClick,
                        onContinueClick = onContinueClick,
                    )
                }
                is InspectorMode.SelectedApp -> {
                    val entry = entries.firstOrNull { it.packageName == target.packageName }
                        ?: return@AnimatedContent
                    val isHidden = entry.packageName in hiddenPackages
                    AppDetailInspector(
                        entry = entry,
                        isSimple = isSimple,
                        isHidden = isHidden,
                        onToggleHidden = {
                            if (isHidden) onUnhideApp(entry)
                            else onRequestHideApp(entry)
                        },
                        onClose = { onSelectPackage(null) },
                        onBrowseClick = onBrowseClick,
                        onQuickRepatch = onQuickRepatch,
                        onInstallPatched = onInstallPatched,
                        onOpenPatchedFolder = onOpenPatchedFolder,
                        onOpenFullOptions = onOpenFullOptions,
                        installing = installingPackage == entry.packageName,
                        preparingPatch = preparingPatch,
                        patchPrepProgress = patchPrepProgress,
                    )
                }
                InspectorMode.Idle -> {
                    IdleInspector(
                        entries = visibleEntries,
                        isDragHovering = uiState.isDragHovering,
                        isBatchRunning = isBatchRunning,
                        onBrowseClick = onBrowseClick,
                        onSelectPackage = { pkg -> onSelectPackage(pkg) },
                        onPatchOutdatedAll = onPatchOutdatedAll,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StagedApkInspector(
    apkInfo: ApkInfo,
    patchesLoaded: Boolean,
    patchSourceNames: List<String>,
    selectedPatchSource: String?,
    onSelectPatchSource: ((String) -> Unit)?,
    isSimple: Boolean,
    onClearClick: () -> Unit,
    onChangeClick: () -> Unit,
    onContinueClick: () -> Unit,
) {
    (val primary, val warning) = MorpheTheme.colors
    val statusColorType = resolveStatusColorType(apkInfo.versionStatus, apkInfo.checksumStatus)
    val showWarning = apkInfo.versionStatus == VersionStatus.EXPERIMENTAL ||
        apkInfo.versionStatus == VersionStatus.BUILD_UNSUPPORTED ||
        apkInfo.versionStatus == VersionStatus.UNSUPPORTED
    val isWarningState = showWarning || apkInfo.isUnsupportedApp || apkInfo.hasLimitedInfo
    val buttonColor = if (isWarningState) {
        if (statusColorType == StatusColorType.PRIMARY) warning else statusColorType.toColor()
    } else primary

    val hasCompatiblePatches = !apkInfo.isUnsupportedApp && patchSourceNames.isNotEmpty()
    val canProceed = patchesLoaded && (!isSimple || hasCompatiblePatches)
    val scrollState = rememberScrollState()
    val lastDelivered by koinInject<ApkDownloadCoordinator>().lastDelivered.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel(text = stringResource(Res.string.home_inspector_staged_apk))
            MorpheIconButton(
                icon = MorpheIcons.Close,
                contentDescription = stringResource(Res.string.home_apk_info_remove_description),
                size = MorpheIconButtonSize.COMPACT,
                variant = MorpheIconButtonVariant.SURFACE,
                onClick = onClearClick,
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(end = 12.dp),
            ) {
                ApkInfoCard(
                    apkInfo = apkInfo,
                    deliveredBy = lastDelivered?.takeIf { it.file.absolutePath == apkInfo.filePath },
                    modifier = Modifier.fillMaxWidth(),
                    patchSourceNames = patchSourceNames,
                    selectedPatchSource = selectedPatchSource,
                    onSelectPatchSource = onSelectPatchSource,
                    isSimple = isSimple,
                )
            }
            VerticalScrollbar(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                adapter = rememberScrollbarAdapter(scrollState),
                style = MorpheScrollbarStyle(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MorpheButton(
                label = stringResource(Res.string.change_apk),
                size = MorpheButtonSize.LARGE,
                variant = MorpheButtonVariant.OUTLINED,
                onClick = onChangeClick,
                modifier = Modifier.weight(1f),
            )
            MorpheButton(
                onClick = onContinueClick,
                enabled = canProceed,
                size = MorpheButtonSize.LARGE,
                variant = MorpheButtonVariant.FILLED,
                customColor = buttonColor,
                modifier = Modifier.weight(1f),
            ) {
                if (!patchesLoaded) {
                    LoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.status_loading),
                        style = MorpheTheme.typography.labelLarge,
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (isSimple) Res.string.home_stage_patch
                            else Res.string.home_stage_continue
                        ),
                        style = MorpheTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppDetailInspector(
    entry: HomeAppEntry,
    isSimple: Boolean,
    isHidden: Boolean,
    onToggleHidden: () -> Unit,
    onClose: () -> Unit,
    onBrowseClick: () -> Unit,
    onQuickRepatch: (PatchedAppRecord) -> Unit,
    onInstallPatched: (String) -> Unit,
    onOpenPatchedFolder: (PatchedAppRecord) -> Unit,
    onOpenFullOptions: (PatchedAppRecord) -> Unit,
    installing: Boolean,
    preparingPatch: Boolean,
    patchPrepProgress: Pair<String, Float>?,
) {
    val cardFills = LocalCardFills.current
    val readyDevice = DeviceMonitor.state.collectAsState().value.selectedDevice?.takeIf { it.isReady }
    val scrollState = rememberScrollState()

    val iconSources = remember(entry.packageName, entry.patchedRecord, readyDevice?.id, entry.isOnDevice) {
        buildList {
            entry.patchedRecord?.let { (val outputApkPath, val inputApkPath) ->
                add(AppIconSource.Apk(File(outputApkPath)))
                add(AppIconSource.Apk(File(inputApkPath)))
            }
            readyDevice?.id?.let { id ->
                val pkg = entry.patchedRecord?.installedPackageName ?: entry.packageName
                add(AppIconSource.Device(id, pkg))
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // App Identity Header Card
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = MorpheTheme.shapes.mediumDp,
                    appIconColorHex = entry.appIconColorHex,
                    fill = cardFills[entry.packageName],
                    interactive = false,
                ) {
                    (val titleColor = title, val subtitleColor = subtitle, val chipContainer, val chipContent, val isMonochrome, val usesDarkContent) = appCardColors()
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            MorpheAppAvatar(
                                name = entry.displayName,
                                size = MorpheAvatarSize.LARGE,
                                onGradient = !isMonochrome,
                                icon = rememberAppIcon(iconSources, packageName = entry.packageName),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.displayName,
                                        style = MorpheTheme.typography.titleMedium.copy(
                                            color = titleColor,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    FormFactorBadge(
                                        formFactor = entry.effectiveFormFactor,
                                        onGradient = !isMonochrome,
                                    )
                                }
                                Text(
                                    text = entry.packageName,
                                    style = MorpheTheme.typography.labelSmall.copy(color = subtitleColor),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            val headerActionBg = if (isMonochrome) MaterialTheme.colorScheme.surfaceVariant
                            else if (usesDarkContent) Color.Black.copy(alpha = 0.12f)
                            else Color.Black.copy(alpha = 0.28f)
                            val hideLabel = stringResource(
                                if (isHidden) Res.string.home_action_unhide_app
                                else Res.string.home_action_hide_app
                            )
                            MorpheTooltip(text = hideLabel) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(MorpheTheme.shapes.small)
                                        .background(headerActionBg)
                                        .handCursor()
                                        .clickable(onClick = onToggleHidden),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) MorpheIcons.Visibility else MorpheIcons.VisibilityOff,
                                        contentDescription = hideLabel,
                                        tint = titleColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(MorpheTheme.shapes.small)
                                    .background(headerActionBg)
                                    .handCursor()
                                    .clickable(onClick = onClose),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MorpheIcons.Close,
                                    contentDescription = stringResource(Res.string.close),
                                    tint = titleColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        if (isHidden || entry.isPatched || entry.isOnDevice || entry.deviceInfo?.installPending == true) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isHidden) {
                                    MorpheBadge(
                                        text = stringResource(Res.string.hidden),
                                        containerColor = if (isMonochrome) MaterialTheme.colorScheme.surfaceContainerHighest
                                            else chipContainer,
                                        contentColor = if (isMonochrome) MaterialTheme.colorScheme.onSurfaceVariant
                                            else chipContent,
                                        onGradient = false,
                                    )
                                }
                                if (entry.patchedState != PatchedAppState.NEVER_PATCHED) {
                                    PatchedStateBadge(entry.patchedState)
                                }
                                if (entry.isOnDevice) {
                                    val deviceText = readyDevice?.displayName?.let { name ->
                                        "${stringResource(Res.string.home_app_row_on_device)} · $name"
                                    } ?: stringResource(Res.string.home_app_row_on_device)
                                    MorpheBadge(
                                        text = deviceText,
                                        containerColor = if (isMonochrome) MorpheTheme.colors.success.copy(alpha = 0.16f)
                                            else chipContainer,
                                        contentColor = if (isMonochrome) MorpheTheme.colors.success else chipContent,
                                        onGradient = false,
                                    )
                                }
                                if (entry.deviceInfo?.installPending == true) {
                                    MorpheBadge(
                                        text = stringResource(Res.string.home_your_apps_install_ready),
                                        tone = MorpheBadgeTone.Primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Patched App Quick Actions (full config stays in PatchedAppDetailDialog)
                entry.patchedRecord?.let { record ->
                    val outputExists = remember(record.outputApkPath) { File(record.outputApkPath).exists() }
                    MorphePanel(
                        color = panelFill,
                        border = outlineStrokeOrMuted(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(Res.string.home_inspector_last_patched),
                                    style = MorpheTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(
                                    text = "${relativeOrShortDate(record.patchedAt)} · ${formatVersionTag(record.apkVersion)}",
                                    style = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            val updateInfo = entry.updateInfo
                            val advice = updateInfo?.let { appAdvice(it) }
                            if (advice != null) {
                                UpdateHint(advice.first, recommended = advice.second)
                            } else if (updateInfo != null && updateInfo.sources.any { it.outdated } && !entry.hasUpdate) {
                                InfoNote(stringResource(Res.string.home_detail_newer_patch_available_note))
                            }

                            val repatchLabel = when {
                                preparingPatch && patchPrepProgress != null ->
                                    stringResource(Res.string.home_detail_downloading_percent, (patchPrepProgress.second * 100f).toInt())
                                preparingPatch -> stringResource(Res.string.home_action_preparing)
                                entry.hasUpdate -> stringResource(Res.string.home_action_update)
                                else -> stringResource(Res.string.home_action_repatch)
                            }
                            val installLabel = when {
                                installing -> stringResource(Res.string.home_action_installing)
                                entry.isOnDevice -> stringResource(Res.string.home_action_reinstall_to_device)
                                else -> stringResource(Res.string.home_action_install_to_device)
                            }
                            val buttonMinWidth = rememberLabelColumnWidth(
                                labels = listOf(repatchLabel, installLabel),
                                style = MorpheTheme.typography.labelSmall,
                                min = 0.dp,
                            ) + MorpheButtonSize.COMPACT.horizontalPadding * 2
                            BoxWithConstraints {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    maxItemsInEachRow = if (buttonMinWidth * 2 + 8.dp <= maxWidth) 2 else 1,
                                ) {
                                    MorpheButton(
                                        label = repatchLabel,
                                        variant = MorpheButtonVariant.FILLED,
                                        size = MorpheButtonSize.COMPACT,
                                        enabled = !preparingPatch,
                                        onClick = { onQuickRepatch(record) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MorpheButton(
                                        label = installLabel,
                                        variant = MorpheButtonVariant.OUTLINED,
                                        size = MorpheButtonSize.COMPACT,
                                        enabled = readyDevice != null && outputExists && !installing,
                                        onClick = { onInstallPatched(record.packageName) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MorpheButton(
                                    label = stringResource(Res.string.home_inspector_open_folder),
                                    icon = MorpheIcons.FolderOpen,
                                    variant = MorpheButtonVariant.GHOST,
                                    size = MorpheButtonSize.COMPACT,
                                    onClick = { onOpenPatchedFolder(record) },
                                )
                                MorpheButton(
                                    label = stringResource(Res.string.home_inspector_full_options),
                                    variant = MorpheButtonVariant.GHOST,
                                    size = MorpheButtonSize.COMPACT,
                                    onClick = { onOpenFullOptions(record) },
                                )
                            }
                        }
                    }
                }

                // Download Compatible APKs
                entry.supportedApp?.let { app ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel(text = stringResource(Res.string.home_inspector_download_apk))

                        val stableLabel = app.recommendedVersion?.let { formatVersionTag(it) }
                            ?: stringResource(Res.string.home_app_row_any)
                        val stableTitle = if (app.recommendedVersion == app.supportedVersions.firstOrNull()) {
                            Res.string.version_label_latest_stable
                        } else {
                            Res.string.version_label_recommended
                        }
                        DownloadLinkRow(
                            title = "${stringResource(stableTitle)} · $stableLabel",
                            subtitle = deviceVersionHint(app, app.recommendedVersion, app.supportedVersions, readyDevice?.sdk)
                                ?: stringResource(Res.string.home_inspector_stable_hint),
                            accent = MorpheTheme.colors.primary,
                            target = app.apkDownloadUrl?.let { ApkDownloadTarget(app, app.recommendedVersion) },
                        )

                        val latestExp = app.latestExperimentalVersion
                        if (!isSimple && latestExp != null) {
                            val experimentalTitle = if (latestExp == app.experimentalVersions.firstOrNull()) {
                                Res.string.home_app_row_latest_experimental
                            } else {
                                Res.string.version_label_experimental
                            }
                            DownloadLinkRow(
                                title = "${stringResource(experimentalTitle)} · ${formatVersionTag(latestExp)}",
                                subtitle = deviceVersionHint(app, latestExp, app.experimentalVersions, readyDevice?.sdk)
                                    ?: stringResource(Res.string.home_inspector_experimental_hint),
                                accent = MorpheTheme.colors.warning,
                                target = app.experimentalDownloadUrl?.let { ApkDownloadTarget(app, latestExp) },
                            )
                        }

                        if (!isSimple && app.supportedVersions.size > 1) {
                            VersionChipSection(
                                label = stringResource(Res.string.home_inspector_all_stable_versions),
                                app = app,
                                versions = app.supportedVersions,
                            )
                        }

                        if (!isSimple && app.experimentalVersions.size > 1) {
                            VersionChipSection(
                                label = stringResource(Res.string.home_inspector_all_experimental_versions),
                                app = app,
                                versions = app.experimentalVersions,
                            )
                        }
                    }
                }

                // Patch sources
                if (entry.sourceNames.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionLabel(text = stringResource(Res.string.home_app_row_section_patches_from))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            entry.sourceNames.forEach { name ->
                                MorpheBadge(text = name, tone = MorpheBadgeTone.Primary)
                            }
                        }
                    }
                }

                // Device status for unpatched apps when ADB reports info
                if (entry.patchedRecord == null && entry.deviceInfo != null) {
                    DeviceLine(
                        info = entry.deviceInfo,
                        mutedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            VerticalScrollbar(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                adapter = rememberScrollbarAdapter(scrollState),
                style = MorpheScrollbarStyle(),
            )
        }

        // Mini drop strip right below download links
        MiniDropStrip(onClick = onBrowseClick)
    }
}

@Composable
private fun IdleInspector(
    entries: List<HomeAppEntry>,
    isDragHovering: Boolean,
    isBatchRunning: Boolean,
    onBrowseClick: () -> Unit,
    onSelectPackage: (String) -> Unit,
    onPatchOutdatedAll: () -> Unit,
) {
    val readyDevice = DeviceMonitor.state.collectAsState().value.selectedDevice?.takeIf { it.isReady }
    val showGreeting = LocalShowGreetingPhrases.current.value
    val seasonalEvent = LocalSeasonalEvent.current
    var greeting by remember(seasonalEvent) { mutableStateOf(HomeGreetingSession.current(event = seasonalEvent)) }
    val outdatedEntries = remember(entries) { entries.filter { it.hasUpdate } }
    val installedPatchedCount = remember(entries) { entries.count { it.isPatched && it.isOnDevice } }
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Box(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .padding(16.dp),
            ) {
                Spacer(Modifier.weight(1f))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (showGreeting) {
                        IdleGreetingHeader(
                            greeting = greeting,
                            onCycle = { greeting = HomeGreetingSession.next(event = seasonalEvent) },
                        )
                    }
                    DropPromptSection(
                        isDragHovering = isDragHovering,
                        onBrowseClick = onBrowseClick,
                    )

                    if (outdatedEntries.isNotEmpty()) {
                        MorphePanel(
                            color = panelFill,
                            border = outlineStrokeOrMuted(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(Res.string.home_inspector_updates_title, outdatedEntries.size),
                                        style = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                    if (!isBatchRunning) {
                                        MorpheButton(
                                            label = stringResource(Res.string.batch_home_updates_patch_all),
                                            variant = MorpheButtonVariant.SECONDARY,
                                            size = MorpheButtonSize.COMPACT,
                                            onClick = onPatchOutdatedAll,
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    outdatedEntries.forEach { (val packageName, val displayName, val supportedApp, val patchedRecord, val updateInfo) ->
                                        val fromVer = patchedRecord?.apkVersion?.let { formatVersionTag(it) }
                                        val toVer = (updateInfo?.appSuggestedVersion ?: supportedApp?.recommendedVersion)
                                            ?.let { formatVersionTag(it) }
                                        val versionHint = if (fromVer != null && toVer != null) "$fromVer → $toVer" else toVer.orEmpty()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MorpheTheme.shapes.small)
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                                .handCursor()
                                                .clickable { onSelectPackage(packageName) }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            MorpheAppAvatar(
                                                name = displayName,
                                                size = MorpheAvatarSize.SMALL,
                                                icon = rememberAppIcon(
                                                    listOfNotNull(
                                                        patchedRecord?.let { AppIconSource.Apk(File(it.outputApkPath)) },
                                                        readyDevice?.id?.let { id ->
                                                            AppIconSource.Device(id, patchedRecord?.installedPackageName ?: packageName)
                                                        },
                                                    ),
                                                    packageName = packageName,
                                                ),
                                            )
                                            Text(
                                                text = displayName,
                                                style = MorpheTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (versionHint.isNotEmpty()) {
                                                Text(
                                                    text = versionHint,
                                                    style = MorpheTheme.typography.labelSmall,
                                                    color = MorpheTheme.colors.warning,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (readyDevice != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MorpheTheme.shapes.medium)
                                .background(MorpheTheme.colors.success.copy(alpha = 0.08f))
                                .outlineBorder(MorpheTheme.colors.success.copy(alpha = 0.28f), MorpheTheme.shapes.medium)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MorpheTheme.colors.success),
                            )
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = readyDevice.displayName,
                                    style = MorpheTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(
                                    text = pluralStringResource(
                                        Res.plurals.home_inspector_device_patched_count,
                                        installedPatchedCount,
                                        installedPatchedCount,
                                    ),
                                    style = MorpheTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                Text(
                    text = stringResource(Res.string.home_inspector_idle_hint),
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp, start = 8.dp, end = 8.dp),
                )
            }
        }

        VerticalScrollbar(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            adapter = rememberScrollbarAdapter(scrollState),
            style = MorpheScrollbarStyle(),
        )
    }
}

@Composable
private fun HelperDownloadInspector(
    download: ApkDownload,
    downloads: ApkDownloadCoordinator,
) {
    val uriHandler = LocalUriHandler.current
    val patchSourceHeader = LocalPatchSourceHeader.current
    val target = download.target
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
        ) {
            HelperDownloadCard(
                download = download,
                onCancel = downloads::cancel,
                onClose = downloads::dismiss,
                onRetry = { downloads.start(target, download.helper, patchSourceHeader(target.packageName)) },
                onTryVersion = { version ->
                    downloads.start(target.copy(version = version), download.helper, patchSourceHeader(target.packageName))
                },
                onOpenInBrowser = {
                    target.webSearchUrl?.let { url ->
                        openUrlAndFollowRedirects(url, patchSourceHeader(target.packageName), uriHandler::openUri)
                    }
                },
            )
        }
        VerticalScrollbar(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            adapter = rememberScrollbarAdapter(scrollState),
            style = MorpheScrollbarStyle(),
        )
    }
}

@Composable
private fun deviceVersionHint(app: SupportedApp, version: String?, versions: List<String>, sdk: Int?): String? {
    if (version == null || sdk == null) return null
    val unmetMinSdk = app.unmetMinSdk(version, sdk)
    return when {
        unmetMinSdk != null ->
            stringResource(Res.string.version_requires_android, FormatUtils.androidVersionName(unmetMinSdk))
        version != versions.firstOrNull() ->
            stringResource(Res.string.version_newest_for_android, FormatUtils.androidVersionName(sdk))
        else -> null
    }
}

@Composable
private fun DownloadLinkRow(
    title: String,
    subtitle: String,
    accent: Color,
    target: ApkDownloadTarget?,
) {
    ApkDownloadAction(target = target, modifier = Modifier.fillMaxWidth()) { icon, onClick ->
        DownloadLinkRowContent(title = title, subtitle = subtitle, accent = accent, icon = icon, onClick = onClick)
    }
}

@Composable
private fun DownloadLinkRowContent(
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector?,
    onClick: (() -> Unit)?,
) {
    val enabled = onClick != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.45f else 0.22f))
            .outlineBorder(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), MorpheTheme.shapes.small)
            .then(if (onClick != null) Modifier.handCursor().clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MorpheTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun MiniDropStrip(onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val shape = MorpheTheme.shapes.small
    val radiusDp = MorpheTheme.shapes.smallDp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .handCursor()
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(radiusDp.toPx()),
                    style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f)),
                )
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.home_inspector_mini_drop_hint),
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VersionChipSection(
    label: String,
    app: SupportedApp,
    versions: List<String>,
    maxPills: Int = 16,
) {
    if (versions.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            versions.take(maxPills).forEach { v ->
                val buildCodes = remember(app, v) { app.requiredBuildCodes(v) }
                val chipText = remember(v, buildCodes) { FormatUtils.formatVersionWithBuild(v, buildCodes) }
                val tooltip = if (buildCodes.size > 1) "$v (${buildCodes.joinToString(", ")})" else null
                ApkDownloadChip(
                    text = chipText,
                    target = remember(app, v) { ApkDownloadTarget(app, v) },
                    tooltip = tooltip,
                )
            }
            if (versions.size > maxPills) {
                Text(
                    text = "+${versions.size - maxPills}",
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun outlineStrokeOrMuted() =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

@Composable
internal fun SectionLabel(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = text,
        style = MorpheTheme.typography.titleSmall,
        color = color,
    )
}

internal fun greetingPoolForHour(hour: Int): List<StringResource> = listOf(Res.string.home_greeting_1) + when (hour) {
    in 5..11 -> listOf(
        Res.string.home_greeting_4,
        Res.string.home_greeting_7,
        Res.string.home_greeting_10,
        Res.string.home_greeting_morning_1,
        Res.string.home_greeting_morning_2,
    )
    in 12..16 -> listOf(
        Res.string.home_greeting_2,
        Res.string.home_greeting_8,
        Res.string.home_greeting_afternoon_1,
        Res.string.home_greeting_afternoon_2,
        Res.string.home_greeting_afternoon_3,
    )
    in 17..21 -> listOf(
        Res.string.home_greeting_3,
        Res.string.home_greeting_6,
        Res.string.home_greeting_evening_1,
        Res.string.home_greeting_evening_2,
        Res.string.home_greeting_evening_3,
    )
    in 22..23 -> listOf(
        Res.string.home_greeting_5,
        Res.string.home_greeting_9,
        Res.string.home_greeting_late_night_1,
        Res.string.home_greeting_late_night_2,
        Res.string.home_greeting_late_night_3,
    )
    else -> listOf(
        Res.string.home_greeting_super_late_1,
        Res.string.home_greeting_super_late_2,
        Res.string.home_greeting_super_late_3,
        Res.string.home_greeting_super_late_4,
        Res.string.home_greeting_super_late_5,
    )
}

private object HomeGreetingSession {
    private var current: StringResource? = null

    fun current(hour: Int = LocalTime.now().hour, event: SeasonalEvent? = null): StringResource {
        val pool = event?.greetings ?: greetingPoolForHour(hour)
        return current?.takeIf { it in pool } ?: pool.random().also { current = it }
    }

    fun next(hour: Int = LocalTime.now().hour, event: SeasonalEvent? = null): StringResource {
        val pool = event?.greetings ?: greetingPoolForHour(hour)
        val candidates = pool.filter { it != current }.ifEmpty { pool }
        return candidates.random().also { current = it }
    }
}

@Composable
private fun IdleGreetingHeader(
    greeting: StringResource,
    onCycle: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    AnimatedContent(
        targetState = greeting,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
        label = "idleGreeting",
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .handCursor()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCycle,
            ),
    ) { res ->
        Text(
            text = stringResource(res),
            style = MorpheTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
