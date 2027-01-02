/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.PatchEngine
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.util.Logger
import app.morphe.engine.util.formatFileSize
import app.morphe.engine.workspace.WorkspaceManager
import app.morphe.gui.LocalModeState
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheToastHost
import app.morphe.gui.ui.components.rememberMorpheToastState
import app.morphe.gui.ui.components.staggeredEntrance
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.SimpleTopBar
import app.morphe.gui.ui.screens.patching.PatchRunReport
import app.morphe.gui.ui.screens.patching.PatchingStatus
import app.morphe.gui.ui.screens.patching.PatchingUiState
import app.morphe.gui.ui.screens.result.components.AlsoItem
import app.morphe.gui.ui.screens.result.components.AlsoStatus
import app.morphe.gui.ui.screens.result.components.HandoffAlsoRow
import app.morphe.gui.ui.screens.result.components.HandoffAppCard
import app.morphe.gui.ui.screens.result.components.HandoffFooter
import app.morphe.gui.ui.screens.result.components.HandoffHeadline
import app.morphe.gui.ui.screens.result.components.NeonMood
import app.morphe.gui.ui.screens.result.components.WholeLabel
import app.morphe.gui.ui.screens.result.components.emphasized
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.gui.ui.theme.screenScrim
import app.morphe.gui.util.AppIconSource
import app.morphe.gui.util.AppIconState
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.gui.util.currentLocale
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.datatransfer.StringSelection
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private val CompactWidth = 1000.dp
private const val ERROR_NOTICE_MAX_LINES = 3

/**
 * Failure and cancellation screen sharing the Result screen's header, app card, footer, and
 * diagnostics dialogs across Simple and Expert modes.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PatchingFailureScreen(
    uiState: PatchingUiState,
    config: PatchEngine.Config,
    onBackToHome: () -> Unit,
    onChangePatches: (() -> Unit)? = null,
) {
    val simple = LocalModeState.current.isSimple
    val isCancelled = uiState.status == PatchingStatus.CANCELLED
    val locale = currentLocale()
    val appName = remember(config) {
        config.appDisplayName ?: config.historyMetadata?.displayName ?: config.inputApk.nameWithoutExtension
    }
    val packageName = uiState.packageName ?: config.historyMetadata?.originalPackageName
    val icon = rememberAppIcon(
        sources = listOfNotNull(config.inputApk.takeIf { it.exists() }?.let { AppIconSource.Apk(it) }),
        packageName = packageName,
    )

    val diagnostics = remember(appName, uiState, config) {
        patchErrorDiagnosticsFrom(appName, uiState, config)
    }
    val labels = rememberPatchErrorDiagnosticLabels()
    val errorText = uiState.error?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.error_patching_unknown)
    val copyDiagnosticsText = remember(diagnostics, labels, errorText) {
        PatchErrorFormatter.formatDiagnosticsReport(
            buildPatchErrorDiagnosticSections(diagnostics, labels),
            errorText,
        )
    }
    val report = remember(uiState, config) {
        PatchRunReport(
            outputPath = config.outputApk?.absolutePath
                ?: config.outputBaseDir?.absolutePath
                ?: config.inputApk.absolutePath,
            uiState = uiState,
        )
    }

    val logFile = remember { Logger.getLogFile() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val toast = rememberMorpheToastState()

    var autoCleaned by remember { mutableStateOf(false) }
    var cleanedBytes by remember { mutableLongStateOf(0L) }
    var remainingBytes by remember { mutableLongStateOf(0L) }
    var isCleaning by remember { mutableStateOf(false) }
    var errorDialogOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var showLogViewer by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val before = if (WorkspaceManager.hasScratchFiles()) WorkspaceManager.getScratchSize() else 0L
            remainingBytes = before
            val cfg = EngineConfigRepository.shared.loadConfig()
            if (cfg.autoCleanupTempFiles && before > 0L) {
                WorkspaceManager.clearScratch()
                val after = WorkspaceManager.getScratchSize()
                autoCleaned = true
                cleanedBytes = (before - after).coerceAtLeast(0L)
                remainingBytes = after
                Logger.info("Auto-cleaned temp files after failed/cancelled patching")
            }
        }
    }

    fun copyWithToast(text: String, confirmation: StringResource) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(StringSelection(text)))
            toast.show(getString(confirmation))
        }
    }

    fun cleanTempFiles() {
        if (isCleaning) return
        scope.launch(Dispatchers.IO) {
            isCleaning = true
            try {
                val before = WorkspaceManager.getScratchSize()
                WorkspaceManager.clearScratch()
                val after = WorkspaceManager.getScratchSize()
                val freed = (before - after).coerceAtLeast(0L)
                withContext(Dispatchers.Main) {
                    autoCleaned = false
                    cleanedBytes = freed
                    remainingBytes = after
                }
                Logger.info("Cleaned temp files after failed/cancelled patching")
                toast.show(getString(Res.string.handoff_temp_cleaned_hint, formatFileSize(freed, locale)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.error("Failed to clean scratch directory", e)
            } finally {
                withContext(Dispatchers.Main) {
                    isCleaning = false
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(screenScrim),
    ) {
        val compact = maxWidth < CompactWidth
        Column(Modifier.fillMaxSize()) {
            SimpleTopBar(title = appName, onBack = onBackToHome)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val bodyHeight = maxHeight
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .heightIn(min = bodyHeight)
                        .padding(
                            start = if (compact) 24.dp else 48.dp,
                            end = if (compact) 24.dp else 48.dp,
                            top = if (compact) 24.dp else 34.dp,
                        ),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    FailureHeadline(
                        uiState = uiState,
                        appName = appName,
                        isCancelled = isCancelled,
                        simple = simple,
                        compact = compact,
                    )

                    val appCard: @Composable (Modifier) -> Unit = { modifier ->
                        FailureAppCard(
                            appName = appName,
                            packageName = packageName,
                            uiState = uiState,
                            config = config,
                            icon = icon,
                            isCancelled = isCancelled,
                            simple = simple,
                            modifier = modifier,
                        )
                    }
                    val detailStage: @Composable (Modifier) -> Unit = { modifier ->
                        FailureDetailStage(
                            isCancelled = isCancelled,
                            failedPatch = uiState.failedPatch,
                            errorText = errorText,
                            onOpenDetails = { errorDialogOpen = true },
                            onChangePatches = onChangePatches,
                            onCopyError = { copyWithToast(copyDiagnosticsText, Res.string.handoff_toast_copied_error) },
                            modifier = modifier,
                        )
                    }

                    if (compact) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            appCard(Modifier.widthIn(max = 440.dp).fillMaxWidth().staggeredEntrance(1))
                            detailStage(Modifier.widthIn(max = 560.dp).fillMaxWidth().staggeredEntrance(2))
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .heightIn(min = 320.dp)
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(40.dp),
                        ) {
                            appCard(Modifier.width(300.dp).staggeredEntrance(1))
                            detailStage(Modifier.weight(1f).widthIn(max = 620.dp).staggeredEntrance(2))
                        }
                    }

                    val also = failureAlsoItems(
                        autoCleaned = autoCleaned,
                        cleanedBytes = cleanedBytes,
                        remainingBytes = remainingBytes,
                        isCleaning = isCleaning,
                        locale = locale,
                        onCleanTemp = ::cleanTempFiles,
                    )
                    if (!simple || remainingBytes > 0L) {
                        val showFullLogs = !simple && logFile != null && logFile.exists()
                        HandoffAlsoRow(
                            items = also,
                            onRunLog = if (showFullLogs) {
                                { showLogViewer = true }
                            } else {
                                null
                            },
                            trailingActionLabel = stringResource(Res.string.view_full_logs_button),
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    } else {
                        Spacer(Modifier.height(16.dp))
                    }
                }

                if (scroll.maxValue > 0) {
                    VerticalScrollbar(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        adapter = rememberScrollbarAdapter(scroll),
                        style = MorpheScrollbarStyle(),
                    )
                }

                MorpheToastHost(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
            }

            HandoffFooter(
                patchAnotherFirst = onChangePatches == null,
                onPatchAnother = onBackToHome,
                hasReport = true,
                warningCount = report.warnings.size,
                onOpenReport = { reportOpen = true },
                primaryLabel = stringResource(Res.string.patching_start_over_button),
            )
        }
    }

    if (errorDialogOpen) {
        PatchErrorDialog(
            diagnostics = diagnostics,
            errorMessage = errorText,
            onCopy = { text -> copyWithToast(text, Res.string.handoff_toast_copied_error) },
            onDismiss = { errorDialogOpen = false },
        )
    }

    if (reportOpen) {
        PatchRunReportDialog(
            appName = appName,
            report = report,
            onCopy = { text -> copyWithToast(text, Res.string.patcher_report_copied) },
            onDismiss = { reportOpen = false },
        )
    }

    if (showLogViewer && logFile != null && logFile.exists()) {
        LogFileViewerDialog(
            file = logFile,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            onDismiss = { showLogViewer = false },
        )
    }
}

@Composable
private fun FailureHeadline(
    uiState: PatchingUiState,
    appName: String,
    isCancelled: Boolean,
    simple: Boolean,
    compact: Boolean,
) {
    val failedPatch = uiState.failedPatch
    val headline = stringResource(
        if (isCancelled) Res.string.handoff_headline_cancelled else Res.string.handoff_headline_failed,
        appName,
    )
    val lede: AnnotatedString = when {
        isCancelled -> AnnotatedString(stringResource(Res.string.handoff_lede_patch_cancelled))
        !failedPatch.isNullOrBlank() -> emphasized(
            stringResource(Res.string.handoff_lede_patch_failed_patch, failedPatch),
            failedPatch,
        )
        else -> AnnotatedString(stringResource(Res.string.handoff_lede_patch_failed))
    }

    HandoffHeadline(
        tag = null,
        meta = uiState.elapsedSec?.takeIf { !simple && !compact }?.let { stringResource(Res.string.handoff_meta_took, it) },
        headline = headline,
        accentTone = if (isCancelled) MorpheBadgeTone.Neutral else MorpheBadgeTone.Error,
        mood = if (isCancelled) NeonMood.STEADY else NeonMood.FAILING,
        lede = lede,
        compact = compact,
        modifier = Modifier.staggeredEntrance(0),
        stepOneText = stringResource(if (isCancelled) Res.string.handoff_step_cancelled else Res.string.handoff_step_failed),
        stepOneTone = if (isCancelled) MorpheBadgeTone.Neutral else MorpheBadgeTone.Error,
    )
}

@Composable
private fun FailureAppCard(
    appName: String,
    packageName: String?,
    uiState: PatchingUiState,
    config: PatchEngine.Config,
    icon: AppIconState,
    isCancelled: Boolean,
    simple: Boolean,
    modifier: Modifier = Modifier,
) {
    val subtitle = listOf(uiState.appVersion, uiState.apkSizeMb)
        .filter { it.isNotBlank() && it != "?" }
        .joinToString(" · ")
    val sourceName = PatchSourceNaming.sanitize(uiState.patchesSourceName).takeIf { it.isNotBlank() }
    val patchesFact = uiState.totalPatches.takeIf { it > 0 }?.let { count ->
        listOfNotNull(count.toString(), sourceName).joinToString(" · ")
    }

    HandoffAppCard(
        name = appName,
        icon = icon,
        subtitle = subtitle,
        patches = patchesFact,
        signedWith = null,
        fileName = config.inputApk.name,
        filePath = config.inputApk.path,
        goneNote = null,
        sent = false,
        showFacts = !simple,
        modifier = modifier,
        badgeIcon = MorpheIcons.Close,
        badgeColor = if (isCancelled) MorpheTheme.colors.warning else MorpheTheme.colors.danger,
        packageName = packageName,
        showFileActions = false,
    )
}

@Composable
private fun FailureDetailStage(
    isCancelled: Boolean,
    failedPatch: String?,
    errorText: String,
    onOpenDetails: () -> Unit,
    onChangePatches: (() -> Unit)?,
    onCopyError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isCancelled) {
            MorphePanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.patcher_cancelled_card_title),
                        style = MorpheTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (onChangePatches != null) {
                                Res.string.patcher_cancelled_card_desc_expert
                            } else {
                                Res.string.patcher_cancelled_card_desc_simple
                            },
                        ),
                        style = MorpheTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val danger = MorpheTheme.colors.danger
            val rootCause = remember(errorText) { PatchErrorFormatter.extractRootCause(errorText) }
            val shape = MorpheTheme.shapes.large
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(role = Role.Button, onClick = onOpenDetails),
                shape = shape,
                color = danger.copy(alpha = 0.10f),
                border = outlineStroke(danger.copy(alpha = 0.42f)),
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = MorpheIcons.Error,
                            contentDescription = null,
                            tint = danger,
                            modifier = Modifier.padding(top = 2.dp).size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = failedPatch?.takeIf { it.isNotBlank() }?.let {
                                    stringResource(Res.string.patcher_failed_to_apply, it)
                                } ?: stringResource(Res.string.status_patching_failed),
                                style = MorpheTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = danger,
                            )
                            Text(
                                text = rootCause,
                                style = MorpheTheme.typography.codeSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = ERROR_NOTICE_MAX_LINES,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HorizontalDivider(color = danger.copy(alpha = 0.22f), thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.patcher_error_details),
                            style = MorpheTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = danger,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = MorpheIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = danger,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onChangePatches != null) {
                MorpheButton(
                    label = stringResource(Res.string.patcher_change_patches),
                    modifier = WholeLabel,
                    icon = MorpheIcons.Tune,
                    variant = MorpheButtonVariant.FILLED,
                    onClick = onChangePatches,
                )
            }
            if (!isCancelled) {
                MorpheButton(
                    label = stringResource(Res.string.handoff_copy_error),
                    modifier = WholeLabel,
                    icon = MorpheIcons.ContentCopy,
                    variant = MorpheButtonVariant.OUTLINED,
                    onClick = onCopyError,
                )
            }
        }
    }
}

@Composable
private fun failureAlsoItems(
    autoCleaned: Boolean,
    cleanedBytes: Long,
    remainingBytes: Long,
    isCleaning: Boolean,
    locale: Locale,
    onCleanTemp: () -> Unit,
): List<AlsoItem> = buildList {
    when {
        autoCleaned -> add(
            AlsoItem(
                key = "temp",
                text = stringResource(Res.string.handoff_temp_cleaned),
                hint = stringResource(Res.string.handoff_temp_cleaned_auto_hint, formatFileSize(cleanedBytes, locale)),
                status = AlsoStatus.OK,
                onClick = {},
            ),
        )
        cleanedBytes > 0L && remainingBytes == 0L -> add(
            AlsoItem(
                key = "temp",
                text = stringResource(Res.string.handoff_temp_cleaned),
                hint = stringResource(Res.string.handoff_temp_cleaned_hint, formatFileSize(cleanedBytes, locale)),
                status = AlsoStatus.OK,
                onClick = {},
            ),
        )
        remainingBytes > 0L -> add(
            AlsoItem(
                key = "temp",
                text = stringResource(Res.string.handoff_temp_left, formatFileSize(remainingBytes, locale)),
                hint = stringResource(Res.string.handoff_temp_left_hint),
                status = if (isCleaning) AlsoStatus.WAIT else AlsoStatus.IDLE,
                dim = true,
                action = stringResource(Res.string.handoff_clean_up),
                onClick = onCleanTemp,
            ),
        )
    }
}
