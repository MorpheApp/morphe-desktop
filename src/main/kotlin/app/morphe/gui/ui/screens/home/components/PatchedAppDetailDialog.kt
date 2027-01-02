/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.model.patchDisplayName
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheDialogSurface
import app.morphe.gui.ui.components.MorpheDropdown
import app.morphe.gui.ui.components.MorpheDropdownItem
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheSearchEmptyState
import app.morphe.gui.ui.components.SlimSearchField
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.ActivePatchSource
import app.morphe.gui.ui.screens.home.BundleChoice
import app.morphe.gui.ui.screens.home.BundleRelease
import app.morphe.gui.ui.screens.home.BundleSupport
import app.morphe.gui.ui.screens.home.DeviceAppInfo
import app.morphe.gui.ui.screens.home.PatchedAppState
import app.morphe.gui.ui.screens.home.RecallUpdateInfo
import app.morphe.gui.ui.theme.LocalThemeState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.PatchSourceNaming
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Detailed information dialog displaying metadata, status, and management actions for a patched app. */
@Composable
fun PatchedAppDetailDialog(
    record: PatchedAppRecord,
    state: PatchedAppState,
    deviceInfo: DeviceAppInfo?,
    updateInfo: RecallUpdateInfo?,
    supportedApp: SupportedApp? = null,
    activeSources: List<ActivePatchSource> = emptyList(),
    compatibleSources: List<ActivePatchSource> = emptyList(),
    allSources: List<PatchSource> = emptyList(),
    blockedSourceIds: Set<String> = emptySet(),
    bundleVersionsBySource: Map<String, List<BundleRelease>> = emptyMap(),
    onSetSourceEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onAddSource: () -> Unit = {},
    onAddLocalBundle: (String) -> Unit = {},
    onResolveApkVersion: suspend (String) -> String? = { null },
    onIsBundleCached: suspend (sourceName: String, tag: String) -> Boolean = { _, _ -> true },
    onSupportedAppFor: suspend (packageName: String, overrides: Map<String, BundleChoice>) -> BundleSupport? =
        { _, _ -> null },
    onDownloadBundle: suspend (sourceName: String, tag: String, onProgress: (Float) -> Unit) -> Result<Unit> =
        { _, _, _ -> Result.success(Unit) },
    patchPrepProgress: Pair<String, Float>? = null,
    preparingPatch: Boolean = false,
    onDismiss: () -> Unit,
    onPatchWith: (apkPath: String, overrides: Map<String, BundleChoice>, chosenSource: String?) -> Unit = { _, _, _ -> },
    onForget: () -> Unit,
    onOpenFolder: () -> Unit,
    onInstall: () -> Unit = {},
    onUninstall: () -> Unit = {},
    installing: Boolean = false,
    uninstalling: Boolean = false,
    isSimple: Boolean = false,
) {
    val accents = MorpheTheme.colors
    val cardFills = LocalCardFills.current
    val patchCount = record.patchSelectionByBundle.values.sumOf { it.size }
    val hasUpdate = updateInfo != null && (updateInfo.appOutdated || updateInfo.patchesChanged)
    val installPending = deviceInfo?.installPending == true

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // Dismiss on outside tap.
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center,
        ) {
        // Constrain dialog height to viewport bounds.
        val maxDialogHeight = maxHeight * 0.9f
        val maxDialogWidth = (maxWidth * 0.7f).coerceIn(480.dp, 860.dp)

        var selectedApkPath by remember(record.packageName) {
            mutableStateOf(record.inputApkPath)
        }
        var bundleChoices by remember(record.packageName) {
            mutableStateOf(emptyMap<String, BundleChoice>())
        }
        var apkExpanded by remember(record.packageName) { mutableStateOf(false) }
        var patchExpanded by remember(record.packageName) { mutableStateOf(false) }

        var selectedApkVersion by remember(record.packageName) {
            mutableStateOf<String?>(record.apkVersion)
        }
        LaunchedEffect(selectedApkPath) {
            selectedApkVersion =
                if (selectedApkPath == record.inputApkPath) record.apkVersion
                else onResolveApkVersion(selectedApkPath)
        }

        val primarySnapshot = record.sourcesSnapshot.firstOrNull()
        val rawRecordedPrimaryName = remember(record) {
            primarySnapshot?.sourceName?.let { PatchSourceNaming.sanitize(it) }
                ?: record.patchSelectionByBundle.keys.firstOrNull()?.let { PatchSourceNaming.sanitize(it) }
        }

        fun canonicalSourceName(recordedId: String?, recordedName: String?): String? {
            if (recordedId == null && recordedName.isNullOrBlank()) return null
            val matched = allSources.firstOrNull { (val id, val name, val url) ->
                (recordedId != null && id == recordedId) ||
                (recordedName != null && (
                    name.equals(recordedName, ignoreCase = true) ||
                    PatchSourceNaming.suggestNameFromUrl(url).equals(recordedName, ignoreCase = true) ||
                    url?.contains(recordedName, ignoreCase = true) == true ||
                    PatchSourceNaming.sanitize(name).equals(recordedName, ignoreCase = true)
                ))
            }
            return matched?.name ?: PatchSourceNaming.sanitize(recordedName)
        }

        val recordedPrimaryName = remember(record, allSources) {
            canonicalSourceName(primarySnapshot?.sourceId, rawRecordedPrimaryName)
        }
        val recordedPrimaryVersion = remember(record, rawRecordedPrimaryName, recordedPrimaryName, allSources) {
            record.sourcesSnapshot.firstOrNull { (val sourceId, val sourceName) ->
                val sn = PatchSourceNaming.sanitize(sourceName)
                (primarySnapshot != null && sourceId == primarySnapshot.sourceId) ||
                sn.equals(rawRecordedPrimaryName, ignoreCase = true) ||
                sn.equals(recordedPrimaryName, ignoreCase = true) ||
                canonicalSourceName(sourceId, sn).equals(recordedPrimaryName, ignoreCase = true)
            }?.version
        }
        val isRecordedSourceActive = remember(recordedPrimaryName, activeSources) {
            recordedPrimaryName != null && activeSources.any { (val id, val name) ->
                (primarySnapshot != null && id == primarySnapshot.sourceId) ||
                name.equals(recordedPrimaryName, ignoreCase = true)
            }
        }

        var selectedSourceName by remember(record.packageName) {
            mutableStateOf(if (isRecordedSourceActive) recordedPrimaryName else null)
        }

        val effectiveActiveSource = remember(selectedSourceName, compatibleSources) {
            compatibleSources.firstOrNull { it.name.equals(selectedSourceName, ignoreCase = true) }
        }

        val canRepatch = if (isSimple) {
            effectiveActiveSource != null
        } else {
            activeSources.isNotEmpty()
        }

        val relevantSources = if (isSimple) {
            listOfNotNull(effectiveActiveSource)
        } else {
            activeSources
        }

        val bundleParts = relevantSources.map { (val name, val resolvedVersion) ->
            val label = when (val c = bundleChoices[name]) {
                is BundleChoice.Version -> "v${c.tag.removePrefix("v")}"
                is BundleChoice.LocalFile -> File(c.path).name
                null -> resolvedVersion?.let { "v${it.removePrefix("v")}" } ?: "latest"
            }
            name to label
        }

        val bundleTags = relevantSources.mapNotNull { (val name, val resolvedVersion) ->
            when (val c = bundleChoices[name]) {
                is BundleChoice.Version -> name to c.tag
                is BundleChoice.LocalFile -> null
                null -> resolvedVersion?.let { name to it }
            }
        }
        var pendingDownloads by remember(record.packageName) { mutableStateOf<List<String>?>(null) }
        LaunchedEffect(bundleTags) {
            pendingDownloads = bundleTags
                .filterNot { [name, tag] -> onIsBundleCached(name, tag) }
                .map { [name, tag] -> "$name v${tag.removePrefix("v")}" }
        }

        val scope = rememberCoroutineScope()
        var bundleSupport by remember(record.packageName) { mutableStateOf<BundleSupport?>(null) }
        var supportEpoch by remember(record.packageName) { mutableStateOf(0) }
        var bundleDownload by remember(record.packageName) { mutableStateOf<Float?>(null) }
        var supportLoading by remember(record.packageName) { mutableStateOf(false) }
        var bundleDownloadError by remember(record.packageName) { mutableStateOf<String?>(null) }
        LaunchedEffect(bundleChoices, relevantSources, supportEpoch) {
            supportLoading = true
            bundleSupport = onSupportedAppFor(record.packageName, bundleChoices)
            supportLoading = false
        }

        val loadedLabel = relevantSources.joinToString(", ") { (val name, val resolvedVersion) ->
            "$name ${resolvedVersion?.let { "v${it.removePrefix("v")}" } ?: "latest"}"
        }.ifBlank { stringResource(Res.string.home_detail_the_loaded_bundle) }
        val chosenLabel = bundleChoices.entries
            .mapNotNull { [name, c] ->
                (c as? BundleChoice.Version)?.let { "$name v${it.tag.removePrefix("v")}" }
            }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ")
        val support = bundleSupport
        val stagedVersion = selectedApkVersion
        val effectiveApp = support?.takeIf { it.missing.isEmpty() }?.app ?: supportedApp
        val versionUnsupported = support != null &&
            support.missing.isEmpty() &&
            effectiveApp != null &&
            stagedVersion != null &&
            stagedVersion.removePrefix("v") !in
            (effectiveApp.supportedVersions + effectiveApp.experimentalVersions)
                .map { it.removePrefix("v") }
        val apkNeedsAttention = support?.missing?.isNotEmpty() == true || versionUnsupported

        val apkPrevious = record.apkVersion
            .takeIf { stagedVersion != null && it.removePrefix("v") != stagedVersion.removePrefix("v") }
            ?.let { "v${it.removePrefix("v")}" }
        val bundlePrevious = bundleParts.singleOrNull()?.let { [name, current] ->
            record.sourcesSnapshot.firstOrNull { (val sourceId, val sourceName) ->
                val sn = PatchSourceNaming.sanitize(sourceName)
                sn.equals(name, ignoreCase = true) ||
                canonicalSourceName(sourceId, sn).equals(name, ignoreCase = true)
            }
                ?.version
                ?.let { "v${it.removePrefix("v")}" }
                ?.takeIf { it != current }
        }

        val sheetScroll = rememberScrollState()
        Box {
        MorpheDialogSurface(
            modifier = Modifier
                .widthIn(max = maxDialogWidth)
                .pointerInput(Unit) { detectTapGestures { } },
            contentModifier = Modifier
                .heightIn(max = maxDialogHeight)
                .verticalScroll(sheetScroll),
            horizontalAlignment = Alignment.Start,
            contentPadding = PaddingValues(0.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
                IdentityBand(
                    record = record,
                    state = state,
                    deviceInfo = deviceInfo,
                    updateInfo = updateInfo,
                    formFactor = supportedApp?.formFactor ?: record.formFactor,
                )
                BandDivider()

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MorpheTheme.shapes.small)
                            .outlineBorder(
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                                MorpheTheme.shapes.small,
                            ),
                    ) {
                        AssemblyRow(
                            label = stringResource(Res.string.home_detail_source_apk_label),
                            primary = record.displayName,
                            version = selectedApkVersion?.let { "v${it.removePrefix("v")}" },
                            previousVersion = apkPrevious,
                            sub = File(selectedApkPath).name,
                            expanded = apkExpanded,
                            accent = accents.primary,
                            warning = apkNeedsAttention,
                            onToggle = { apkExpanded = !apkExpanded },
                        ) {
                            ApkSourceSection(
                                app = effectiveApp,
                                recordedApkPath = record.inputApkPath,
                                recordedVersion = record.apkVersion,
                                selectedApkPath = selectedApkPath,
                                selectedVersion = selectedApkVersion,
                                support = support,
                                loading = supportLoading,
                                loadedLabel = loadedLabel,
                                chosenLabel = chosenLabel,
                                versionUnsupported = versionUnsupported,
                                downloadProgress = bundleDownload,
                                onDownloadMissing = {
                                    val targets = bundleSupport?.missing.orEmpty()
                                    scope.launch {
                                        bundleDownloadError = null
                                        targets.forEachIndexed { i, [name, tag] ->
                                            bundleDownload = i.toFloat() / targets.size
                                            val result = onDownloadBundle(name, tag) { pct ->
                                                bundleDownload = (i + pct) / targets.size
                                            }
                                            result.onFailure {
                                                bundleDownloadError =
                                                    getString(Res.string.home_detail_error_download_bundle, name, tag, it.message ?: "")
                                                return@forEachIndexed
                                            }
                                        }
                                        bundleDownload = null
                                        supportEpoch++
                                    }
                                },
                                downloadError = bundleDownloadError,
                                onApkSelected = { selectedApkPath = it },
                            )
                        }
                        RowDivider()
                        val assemblyPrimary = when {
                            isSimple && effectiveActiveSource != null -> effectiveActiveSource.name
                            isSimple && effectiveActiveSource == null ->
                                "${recordedPrimaryName ?: stringResource(Res.string.home_detail_source_removed)} (${stringResource(Res.string.home_detail_source_disabled)})"
                            bundleParts.isEmpty() -> stringResource(Res.string.home_detail_no_sources_enabled)
                            bundleParts.size == 1 -> bundleParts[0].first
                            else -> pluralStringResource(Res.plurals.count_sources, bundleParts.size, bundleParts.size)
                        }
                        val assemblyVersion = when {
                            isSimple && effectiveActiveSource != null ->
                                bundleParts.singleOrNull()?.second ?: effectiveActiveSource.resolvedVersion?.let { "v${it.removePrefix("v")}" }
                            isSimple && effectiveActiveSource == null ->
                                recordedPrimaryVersion?.let { "v${it.removePrefix("v")}" }
                            else -> bundleParts.singleOrNull()?.second
                        }
                        val assemblyWarning = isSimple && effectiveActiveSource == null
                        val assemblySub = when {
                            isSimple && effectiveActiveSource != null -> null
                            isSimple && effectiveActiveSource == null ->
                                if (compatibleSources.isNotEmpty()) stringResource(Res.string.home_detail_source_disabled_alternatives_sub)
                                else stringResource(Res.string.home_detail_source_disabled_sub)
                            bundleParts.isEmpty() -> stringResource(Res.string.home_detail_enable_or_add_source)
                            bundleParts.size == 1 -> null
                            else -> bundleParts.joinToString("  ·  ") { [name, version] -> "$name $version" }
                        }

                        AssemblyRow(
                            label = stringResource(Res.string.home_detail_patch_bundle_label),
                            primary = assemblyPrimary,
                            version = assemblyVersion,
                            previousVersion = bundlePrevious,
                            sub = assemblySub,
                            expanded = !isSimple && patchExpanded,
                            expandable = !isSimple,
                            accent = accents.primary,
                            warning = assemblyWarning,
                            onToggle = if (isSimple) ({}) else ({ patchExpanded = !patchExpanded }),
                        ) {
                            if (!isSimple) {
                                allSources
                                    .filterNot { it.id in blockedSourceIds }
                                    .forEach { (val id, val name, val enabled) ->
                                    val active = activeSources.firstOrNull { it.name == name }
                                    PatchSourceSection(
                                        sourceName = name,
                                        enabled = enabled,
                                        resolvedVersion = active?.resolvedVersion,
                                        sourceUrl = allSources.firstOrNull { it.name == name }?.url,
                                        availableVersions = bundleVersionsBySource[name],
                                        choice = bundleChoices[name],
                                        onChoose = { c ->
                                            bundleChoices = if (c == null) bundleChoices - name
                                            else bundleChoices + (name to c)
                                        },
                                        onSetEnabled = { onSetSourceEnabled(id, it) },
                                    )
                                }
                                AddSourceControl(
                                    onAddSource = onAddSource,
                                    onAddLocalBundle = onAddLocalBundle,
                                )
                            }
                        }

                        val showSimpleSourceChoice = isSimple && (compatibleSources.size > 1 || (compatibleSources.isNotEmpty() && !isRecordedSourceActive))
                        if (showSimpleSourceChoice) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.home_detail_choose_source),
                                    style = MorpheTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val currentDropdownLabel = when {
                                    effectiveActiveSource != null -> "${effectiveActiveSource.name} ${effectiveActiveSource.resolvedVersion?.let { "v${it.removePrefix("v")}" } ?: ""}".trim()
                                    recordedPrimaryName != null -> "$recordedPrimaryName (${stringResource(Res.string.home_detail_source_disabled)})"
                                    else -> stringResource(Res.string.home_detail_choose_source)
                                }
                                val dropdownItems = buildList {
                                    if (!isRecordedSourceActive && recordedPrimaryName != null) {
                                        add(
                                            MorpheDropdownItem("$recordedPrimaryName (${stringResource(Res.string.home_detail_source_disabled)})") {
                                                selectedSourceName = null
                                            }
                                        )
                                    }
                                    compatibleSources.forEach { (val name, val resolvedVersion) ->
                                        val itemLabel = "$name ${resolvedVersion?.let { "v${it.removePrefix("v")}" } ?: ""}".trim()
                                        add(
                                            MorpheDropdownItem(itemLabel) {
                                                selectedSourceName = name
                                            }
                                        )
                                    }
                                }
                                MorpheDropdown(
                                    label = currentDropdownLabel,
                                    items = dropdownItems,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (installPending) {
                        ActionBar(
                            label = if (installing) stringResource(Res.string.home_action_installing) else stringResource(Res.string.home_action_install_to_device),
                            icon = MorpheIcons.Download,
                            color = accents.primary,
                            filled = true,
                            sublabels = listOf(
                                if (deviceInfo.installed)
                                    stringResource(
                                        Res.string.home_detail_ready_device_version,
                                        record.apkVersion.removePrefix("v"),
                                        deviceInfo.installedVersion?.removePrefix("v") ?: "?",
                                    )
                                else stringResource(
                                    Res.string.home_detail_ready_no_repatch,
                                    record.apkVersion.removePrefix("v"),
                                )
                            ),
                            onClick = if (installing) ({}) else ({ onInstall() }),
                        )
                    }

                    val downloads = pendingDownloads
                    val patchSubs = when {
                        !canRepatch -> listOf(stringResource(Res.string.home_detail_no_compatible_source))
                        patchPrepProgress != null -> listOf(stringResource(Res.string.home_detail_downloading_patch, PatchSourceNaming.sanitize(patchPrepProgress.first)))
                        preparingPatch -> listOf(stringResource(Res.string.home_detail_resolving_patch_files))
                        downloads.isNullOrEmpty() -> emptyList()
                        else -> downloads.map { "↓  $it" }
                    }
                    val inputsChanged = selectedApkPath != record.inputApkPath ||
                        bundleChoices.isNotEmpty() ||
                        (isSimple && selectedSourceName != null && selectedSourceName != recordedPrimaryName)
                    ActionBar(
                        label = when {
                            patchPrepProgress != null ->
                                stringResource(Res.string.home_detail_downloading_percent, (patchPrepProgress.second * 100).toInt())
                            preparingPatch -> stringResource(Res.string.home_action_preparing)
                            hasUpdate || inputsChanged -> stringResource(Res.string.home_action_update)
                            else -> stringResource(Res.string.home_action_repatch)
                        },
                        icon = null,
                        color = accents.primary,
                        filled = !installPending,
                        sublabels = patchSubs,
                        progress = if (preparingPatch) (patchPrepProgress?.second ?: 0f) else null,
                        enabled = canRepatch && !preparingPatch,
                        onClick = if (preparingPatch || !canRepatch) ({}) else ({
                            onPatchWith(selectedApkPath, bundleChoices, if (isSimple) selectedSourceName else null)
                        }),
                    )

                    if (deviceInfo?.installed == true) {
                        ActionBar(
                            label = if (uninstalling) stringResource(Res.string.home_action_uninstalling) else stringResource(Res.string.home_dialog_uninstall_button),
                            icon = MorpheIcons.Delete,
                            color = MorpheTheme.colors.error,
                            filled = false,
                            onClick = if (uninstalling) ({}) else ({ onDismiss(); onUninstall() }),
                        )
                    }
                }
                BandDivider()

                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                var detailsExpanded by remember { mutableStateOf(false) }
                var patchesExpanded by remember { mutableStateOf(false) }
                var patchSearch by remember { mutableStateOf("") }
                DisclosureHeader(
                    label = stringResource(Res.string.home_detail_details_title),
                    color = accents.primary,
                    expanded = detailsExpanded,
                    onToggle = { detailsExpanded = !detailsExpanded },
                )
                AnimatedVisibility(visible = detailsExpanded, enter = DisclosureEnter, exit = DisclosureExit) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCell(stringResource(Res.string.patched), fullDate(record.patchedAt))
                    StatCell(
                        stringResource(Res.string.home_detail_app_version_label),
                        buildString {
                            append("v${record.apkVersion.removePrefix("v")}")
                            record.apkVersionCode?.let { append(" ($it)") }
                        },
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!isSimple) {
                        StatCell(stringResource(Res.string.app_name), record.patchedWithMorpheVersion)
                    }
                    StatCell(stringResource(Res.string.home_detail_output_size_label), humanSize(record.outputApkSize))
                }
                if (!isSimple) {
                    record.outputApkSha256?.let { CopyableStat(stringResource(Res.string.home_detail_sha256_label), it) }
                }
                CopyableStat(stringResource(Res.string.home_detail_output_path_label), record.outputApkPath)
                }
                }
                if (!isSimple) {
                    DisclosureHeader(
                        label = stringResource(Res.string.home_detail_section_patches_applied),
                        color = accents.primary,
                        expanded = patchesExpanded,
                        trailing = "$patchCount",
                        onToggle = { patchesExpanded = !patchesExpanded },
                    )
                    AnimatedVisibility(visible = patchesExpanded, enter = DisclosureEnter, exit = DisclosureExit) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (patchCount > 5) {
                            SlimSearchField(
                                value = patchSearch,
                                onValueChange = { patchSearch = it },
                                placeholder = stringResource(Res.string.patches_search_hint),
                            )
                        }
                        val trimmedPatchSearch = patchSearch.trim()
                        val filteredBundles = remember(record.patchSelectionByBundle, trimmedPatchSearch) {
                            record.patchSelectionByBundle.mapNotNull { [bundle, patches] ->
                                val shown = patches
                                    .map { patchDisplayName(it) }
                                    .filter { trimmedPatchSearch.isEmpty() || it.contains(trimmedPatchSearch, ignoreCase = true) }
                                    .sorted()
                                if (shown.isNotEmpty()) bundle to shown else null
                            }
                        }
                        if (filteredBundles.isEmpty() && trimmedPatchSearch.isNotEmpty()) {
                            MorpheSearchEmptyState(
                                compact = true,
                                subtitle = stringResource(Res.string.patch_selection_search_no_matches, trimmedPatchSearch),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            filteredBundles.forEach { [bundle, shown] ->
                                Text(
                                    text = PatchSourceNaming.sanitize(bundle),
                                    style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                )
                                shown.forEach { name ->
                                    Text(
                                        text = "• $name",
                                        style = MorpheTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                        modifier = Modifier.padding(start = 8.dp, top = 1.dp),
                                    )
                                }
                            }
                        }
                        if (record.patchOptionValues.isNotEmpty() && patchSearch.isBlank()) {
                            Text(
                                text = stringResource(Res.string.home_detail_section_options),
                                style = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            )
                            record.patchOptionValues.forEach { [k, v] ->
                                Text(
                                    text = "• $k = $v",
                                    style = MorpheTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(start = 8.dp, top = 1.dp),
                                )
                            }
                        }
                    }
                    }
                }

                val isMonochrome = LocalThemeState.current.style == ThemeStyle.MONOCHROME
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
                ) {
                    MorpheButton(
                        label = stringResource(Res.string.folder),
                        icon = MorpheIcons.OpenInNew,
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.DEFAULT,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFolder,
                    )
                    if (!isMonochrome) {
                        MorpheButton(
                            label = stringResource(Res.string.customize),
                            icon = MorpheIcons.Palette,
                            variant = MorpheButtonVariant.OUTLINED,
                            size = MorpheButtonSize.DEFAULT,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                cardFills.requestEdit(
                                    record.packageName,
                                    record.installedAppName,
                                    supportedApp?.appIconColor,
                                )
                            },
                        )
                    }
                    MorpheButton(
                        label = stringResource(Res.string.home_dialog_forget_button),
                        icon = MorpheIcons.Delete,
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.DEFAULT,
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onForget() },
                    )
                }
                }
        }
        Box(Modifier.matchParentSize()) {
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(sheetScroll),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp, horizontal = 3.dp),
                style = MorpheScrollbarStyle(),
            )
        }
        }
        }
    }
}
