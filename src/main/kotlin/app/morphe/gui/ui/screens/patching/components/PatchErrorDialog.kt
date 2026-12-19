/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.PatchEngine
import app.morphe.engine.UpdateChecker
import app.morphe.gui.batch.BatchPatchItem
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheDialog
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.patching.PatchingUiState
import app.morphe.gui.ui.screens.patching.resolveJavaRuntimeInfo
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.morphe_desktop.generated.resources.Res
import app.morphe.morphe_desktop.generated.resources.close
import app.morphe.morphe_desktop.generated.resources.copied
import app.morphe.morphe_desktop.generated.resources.copy
import app.morphe.morphe_desktop.generated.resources.error_log_label
import app.morphe.morphe_desktop.generated.resources.patcher_error_dialog_diagnostics
import app.morphe.morphe_desktop.generated.resources.patcher_error_technical
import app.morphe.morphe_desktop.generated.resources.patcher_field_app
import app.morphe.morphe_desktop.generated.resources.patcher_field_failed_patch
import app.morphe.morphe_desktop.generated.resources.patcher_field_package
import app.morphe.morphe_desktop.generated.resources.patcher_field_source
import app.morphe.morphe_desktop.generated.resources.patching_banner_arch
import app.morphe.morphe_desktop.generated.resources.patching_banner_desktop
import app.morphe.morphe_desktop.generated.resources.patching_banner_native_libs
import app.morphe.morphe_desktop.generated.resources.patching_banner_os
import app.morphe.morphe_desktop.generated.resources.patching_banner_patcher
import app.morphe.morphe_desktop.generated.resources.patching_banner_patches
import app.morphe.morphe_desktop.generated.resources.patching_banner_ram_free
import app.morphe.morphe_desktop.generated.resources.patching_banner_runtime
import app.morphe.morphe_desktop.generated.resources.patching_banner_storage_free
import app.morphe.morphe_desktop.generated.resources.status_patching_failed
import app.morphe.morphe_desktop.generated.resources.version
import app.morphe.patcher.currentPatcherVersion
import org.jetbrains.compose.resources.stringResource

private const val DIAGNOSTICS_MAX_HEIGHT_FRACTION = 0.44f
private const val DIAGNOSTICS_LABEL_MAX_FRACTION = 0.42f

/** Root-cause extraction and clipboard report formatting ported from Morphe Manager. */
internal object PatchErrorFormatter {
    private val ExceptionPackage = Regex("""^(?:[a-z_][\w$]*\.)+(?=[A-Z][\w$]*:)""")
    private val CauseStart = Regex("""\nCaused by: |which raised an exception:\n""")

    /**
     * Extracts the innermost cause of a chained patcher exception stack trace and strips the
     * leading Java package qualifier while keeping the short exception class name intact.
     */
    fun extractRootCause(errorMessage: String): String {
        val cause = CauseStart.findAll(errorMessage).lastOrNull()
            ?.let { errorMessage.substring(it.range.last + 1) }
            ?: errorMessage
        return cause.trimStart().replaceFirst(ExceptionPackage, "")
    }

    /** Formats structured diagnostic sections followed by the full raw [errorMessage]. */
    fun formatDiagnosticsReport(
        sections: List<List<Pair<String, String>>>,
        errorMessage: String,
    ): String = buildString {
        sections.flatten().forEach { [label, value] ->
            appendLine("$label: $value")
        }
        val trimmedError = errorMessage.trimEnd()
        if (trimmedError.isNotEmpty()) {
            if (isNotEmpty()) appendLine()
            append(trimmedError)
        }
    }.trimEnd()
}

internal data class PatchErrorDiagnostics(
    val appName: String,
    val packageName: String?,
    val appVersion: String,
    val patchCount: Int,
    val failedPatch: String?,
    val sourceSummary: String,
    val desktopVersion: String,
    val patcherVersion: String,
    val runtimeInfo: String,
    val nativeLibs: String,
    val osName: String,
    val osArch: String,
    val ramFreeInfo: String,
    val storageFreeInfo: String,
)

internal data class PatchErrorDiagnosticLabels(
    val app: String = "App",
    val packageName: String = "Package",
    val version: String = "Version",
    val patches: String = "Patches",
    val failedPatch: String = "Failed patch",
    val source: String = "Source",
    val desktop: String = "Desktop",
    val patcher: String = "Patcher",
    val runtime: String = "Runtime",
    val nativeLibs: String = "Native libs",
    val os: String = "OS",
    val arch: String = "Arch",
    val ramFree: String = "RAM free",
    val storageFree: String = "Storage free",
)

internal fun buildPatchErrorDiagnosticSections(
    info: PatchErrorDiagnostics,
    labels: PatchErrorDiagnosticLabels,
): List<List<Pair<String, String>>> {
    val pkg = info.packageName?.takeIf { it.isNotBlank() }
    val appSection = buildList {
        if (info.appName.isNotBlank() && info.appName != pkg) {
            add(labels.app to info.appName)
        }
        if (pkg != null) {
            add(labels.packageName to pkg)
        }
        add(labels.version to info.appVersion.ifBlank { "?" })
    }

    val patchesSection = buildList {
        if (info.patchCount > 0) {
            add(labels.patches to info.patchCount.toString())
        }
        info.failedPatch?.takeIf { it.isNotBlank() }?.let {
            add(labels.failedPatch to it)
        }
        if (info.sourceSummary.isNotBlank()) {
            add(labels.source to info.sourceSummary)
        }
    }

    fun MutableList<Pair<String, String>>.addKnown(label: String, value: String) {
        if (value.isNotBlank() && value != "?") add(label to value)
    }

    val envSection = buildList {
        add(labels.desktop to info.desktopVersion.ifBlank { "?" })
        add(labels.patcher to info.patcherVersion.ifBlank { "?" })
        add(labels.runtime to info.runtimeInfo.ifBlank { "?" })
        addKnown(labels.nativeLibs, info.nativeLibs)
        add(labels.os to info.osName.ifBlank { "?" })
        add(labels.arch to info.osArch.ifBlank { "?" })
        addKnown(labels.ramFree, info.ramFreeInfo)
        addKnown(labels.storageFree, info.storageFreeInfo)
    }

    return listOf(appSection, patchesSection, envSection).filter { it.isNotEmpty() }
}

private fun formatSourceSummary(sourceName: String, version: String?): String = listOfNotNull(
    sourceName.takeIf { it.isNotBlank() },
    version?.takeIf { it.isNotBlank() },
).joinToString(" ")

internal fun patchErrorDiagnosticsFrom(
    appName: String,
    uiState: PatchingUiState,
    config: PatchEngine.Config,
): PatchErrorDiagnostics {
    val sourceSummary = formatSourceSummary(
        PatchSourceNaming.sanitize(uiState.patchesSourceName),
        uiState.patchesVersion,
    )
    return PatchErrorDiagnostics(
        appName = appName,
        packageName = uiState.packageName ?: config.historyMetadata?.originalPackageName,
        appVersion = uiState.appVersion,
        patchCount = uiState.totalPatches,
        failedPatch = uiState.failedPatch,
        sourceSummary = sourceSummary,
        desktopVersion = uiState.desktopVersion,
        patcherVersion = uiState.patcherVersion,
        runtimeInfo = resolveJavaRuntimeInfo(),
        nativeLibs = uiState.nativeLibs,
        osName = uiState.androidVersion,
        osArch = uiState.deviceManufacturer,
        ramFreeInfo = uiState.ramFreeInfo,
        storageFreeInfo = uiState.storageFreeInfo,
    )
}

internal fun patchErrorDiagnosticsFromBatch(item: BatchPatchItem): PatchErrorDiagnostics {
    val ui = item.report?.uiState
    val sourceSummary = ui?.let { (val patchesSourceName, val patchesVersion) ->
        formatSourceSummary(PatchSourceNaming.sanitize(patchesSourceName), patchesVersion)
    }.orEmpty().ifBlank {
        item.activeBundles.joinToString(", ") { (val sourceName, val version) ->
            formatSourceSummary(sourceName, version)
        }
    }
    return PatchErrorDiagnostics(
        appName = item.appName,
        packageName = item.packageName,
        appVersion = item.version ?: ui?.appVersion ?: "?",
        patchCount = ui?.totalPatches?.takeIf { it > 0 } ?: item.patchCount,
        failedPatch = item.failedPatch ?: ui?.failedPatch,
        sourceSummary = sourceSummary,
        desktopVersion = ui?.desktopVersion ?: UpdateChecker.currentVersion() ?: "?",
        patcherVersion = ui?.patcherVersion ?: currentPatcherVersion ?: "?",
        runtimeInfo = resolveJavaRuntimeInfo(),
        nativeLibs = ui?.nativeLibs ?: "?",
        osName = ui?.androidVersion ?: System.getProperty("os.name") ?: "?",
        osArch = ui?.deviceManufacturer ?: System.getProperty("os.arch") ?: "?",
        ramFreeInfo = ui?.ramFreeInfo ?: "?",
        storageFreeInfo = ui?.storageFreeInfo ?: "?",
    )
}

/** Localized diagnostic labels resolved from Compose resources for both dialog UI and clipboard text. */
@Composable
internal fun rememberPatchErrorDiagnosticLabels(): PatchErrorDiagnosticLabels = PatchErrorDiagnosticLabels(
    app = stringResource(Res.string.patcher_field_app),
    packageName = stringResource(Res.string.patcher_field_package),
    version = stringResource(Res.string.version),
    patches = stringResource(Res.string.patching_banner_patches),
    failedPatch = stringResource(Res.string.patcher_field_failed_patch),
    source = stringResource(Res.string.patcher_field_source),
    desktop = stringResource(Res.string.patching_banner_desktop),
    patcher = stringResource(Res.string.patching_banner_patcher),
    runtime = stringResource(Res.string.patching_banner_runtime),
    nativeLibs = stringResource(Res.string.patching_banner_native_libs),
    os = stringResource(Res.string.patching_banner_os),
    arch = stringResource(Res.string.patching_banner_arch),
    ramFree = stringResource(Res.string.patching_banner_ram_free),
    storageFree = stringResource(Res.string.patching_banner_storage_free),
)

/** Displays structured diagnostics and the raw error log for a failed patching run. */
@Composable
internal fun PatchErrorDialog(
    diagnostics: PatchErrorDiagnostics,
    errorMessage: String,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val windowHeight = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }
    val dialogHeight = (windowHeight * 0.65f).coerceIn(340.dp, 580.dp)
    val labels = rememberPatchErrorDiagnosticLabels()
    val sections = remember(diagnostics, labels) {
        buildPatchErrorDiagnosticSections(diagnostics, labels)
    }
    val copyText = remember(sections, errorMessage) {
        PatchErrorFormatter.formatDiagnosticsReport(sections, errorMessage)
    }

    val diagnosticsScrollState = rememberScrollState()
    val errorScrollState = rememberScrollState()
    val diagnosticsExpanded = remember(diagnostics, errorMessage) { MutableTransitionState(true) }
    val errorExpanded = remember(diagnostics, errorMessage) { MutableTransitionState(true) }
    var copied by remember(diagnostics, errorMessage) { mutableStateOf(false) }

    MorpheDialog(
        onDismiss = onDismiss,
        title = stringResource(Res.string.status_patching_failed),
        subtitle = diagnostics.appName,
        icon = MorpheIcons.Error,
        accent = MorpheTheme.colors.danger,
        maxWidth = 720.dp,
        actions = {
            MorpheButton(
                label = stringResource(Res.string.close),
                variant = MorpheButtonVariant.GHOST,
                size = MorpheButtonSize.COMPACT,
                onClick = onDismiss,
            )
            MorpheButton(
                label = stringResource(if (copied) Res.string.copied else Res.string.copy),
                icon = if (copied) MorpheIcons.Check else MorpheIcons.ContentCopy,
                variant = if (copied) MorpheButtonVariant.SECONDARY else MorpheButtonVariant.PRIMARY,
                size = MorpheButtonSize.COMPACT,
                onClick = {
                    onCopy(copyText)
                    copied = true
                },
            )
        },
    ) {
        FoldingCardStack(
            fillExpanded = errorExpanded,
            upperShare = DIAGNOSTICS_MAX_HEIGHT_FRACTION,
            modifier = Modifier
                .fillMaxWidth()
                .height(dialogHeight),
        ) {
            ReportSectionCard(
                title = stringResource(Res.string.patcher_error_dialog_diagnostics),
                icon = MorpheIcons.Info,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                expandedState = diagnosticsExpanded,
                foldable = true,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(diagnosticsScrollState)
                                .padding(start = 14.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                        ) {
                            DiagnosticsContent(
                                sections = sections,
                                failedPatchLabel = labels.failedPatch,
                            )
                        }
                    }
                    if (diagnosticsScrollState.maxValue > 0) {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            VerticalScrollbar(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                adapter = rememberScrollbarAdapter(diagnosticsScrollState),
                                style = MorpheScrollbarStyle(),
                            )
                        }
                    }
                }
            }

            ReportSectionCard(
                title = stringResource(Res.string.error_log_label),
                icon = MorpheIcons.BugReport,
                iconTint = MorpheTheme.colors.danger,
                expandedState = errorExpanded,
                foldable = true,
                trailing = {
                    MorpheBadge(
                        text = stringResource(Res.string.patcher_error_technical),
                        tone = MorpheBadgeTone.Error,
                    )
                },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SelectionContainer(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = errorMessage,
                            style = MorpheTheme.typography.codeSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(errorScrollState)
                                .padding(start = 14.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                        )
                    }
                    VerticalScrollbar(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        adapter = rememberScrollbarAdapter(errorScrollState),
                        style = MorpheScrollbarStyle(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsContent(
    sections: List<List<Pair<String, String>>>,
    failedPatchLabel: String,
) {
    val textStyle = MorpheTheme.typography.codeSmall
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widestLabelDp = remember(sections, textStyle, density) {
        val maxPx = sections.flatten().maxOfOrNull { [label, _] ->
            textMeasurer.measure(text = label, style = textStyle).size.width
        } ?: 0
        with(density) { maxPx.toDp() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val available = (maxWidth - 10.dp).coerceAtLeast(120.dp)
        val labelWidth = widestLabelDp.coerceAtMost(available * DIAGNOSTICS_LABEL_MAX_FRACTION)

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            sections.forEachIndexed { index, section ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        thickness = 1.dp,
                    )
                }
                section.forEach { [label, value] ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = textStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(labelWidth),
                        )
                        Text(
                            text = value,
                            style = if (label == failedPatchLabel) {
                                textStyle.copy(fontWeight = FontWeight.Medium)
                            } else {
                                textStyle
                            },
                            color = if (label == failedPatchLabel) {
                                MorpheTheme.colors.danger
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
