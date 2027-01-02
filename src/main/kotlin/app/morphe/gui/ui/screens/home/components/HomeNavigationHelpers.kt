/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import app.morphe.engine.apk.BundleFormats
import app.morphe.engine.model.VersionStatus
import app.morphe.gui.PatchSelectionParams
import app.morphe.gui.ui.navigation.Navigator
import app.morphe.gui.ui.navigation.Screen
import app.morphe.gui.ui.screens.home.ApkInfo
import app.morphe.gui.ui.screens.home.HomeUiState
import app.morphe.gui.ui.screens.home.HomeViewModel
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

internal fun handleContinue(
    uiState: HomeUiState,
    viewModel: HomeViewModel,
    navigator: Navigator,
    isSimple: Boolean,
    coroutineScope: CoroutineScope,
    selectedPatchSource: String? = null,
    showWarning: () -> Unit
) {
    val apkInfo = uiState.apkInfo ?: return
    if (viewModel.getCachedPatchesFile() == null) return
    if (isSimple && (apkInfo.isUnsupportedApp || selectedPatchSource == null)) return
    val versionStatus = apkInfo.versionStatus
    val shouldWarn = versionStatus == VersionStatus.EXPERIMENTAL ||
                     versionStatus == VersionStatus.BUILD_UNSUPPORTED ||
                     versionStatus == VersionStatus.UNSUPPORTED
    if (shouldWarn) {
        showWarning()
    } else {
        proceedToPatching(
            apkInfo = apkInfo,
            viewModel = viewModel,
            navigator = navigator,
            isSimple = isSimple,
            selectedPatchSource = selectedPatchSource,
            coroutineScope = coroutineScope,
        )
    }
}

internal fun proceedToPatching(
    apkInfo: ApkInfo,
    viewModel: HomeViewModel,
    navigator: Navigator,
    isSimple: Boolean,
    selectedPatchSource: String? = null,
    coroutineScope: CoroutineScope,
) {
    if (isSimple) {
        if (apkInfo.isUnsupportedApp || selectedPatchSource == null) return
        val allowIncompatible = apkInfo.versionStatus == VersionStatus.UNSUPPORTED ||
                                apkInfo.versionStatus == VersionStatus.BUILD_UNSUPPORTED ||
                                apkInfo.versionStatus == VersionStatus.EXPERIMENTAL
        coroutineScope.launch {
            val config = viewModel.createSimplePatchConfig(apkInfo, selectedPatchSource, allowIncompatible)
            if (config.enabledPatches.isEmpty()) {
                val patchesFile = viewModel.getCachedPatchesFile() ?: return@launch
                navigator.open(
                    Screen.PatchSelection(
                        PatchSelectionParams(
                            apkPath = apkInfo.filePath,
                            apkName = apkInfo.appName,
                            patchesFilePath = patchesFile.absolutePath,
                            packageName = apkInfo.packageName,
                            apkArchitectures = apkInfo.architectures,
                            apkVersion = apkInfo.versionName,
                            patchesFilePaths = viewModel.getAllResolvedPatchFiles().map { it.absolutePath },
                            patchSourceNames = viewModel.getAllResolvedPatchSourceNames(),
                        )
                    )
                )
            } else {
                navigator.open(Screen.Patching(config))
            }
        }
    } else {
        val patchesFile = viewModel.getCachedPatchesFile() ?: return
        navigator.open(
            Screen.PatchSelection(
                PatchSelectionParams(
                    apkPath = apkInfo.filePath,
                    apkName = apkInfo.appName,
                    patchesFilePath = patchesFile.absolutePath,
                    packageName = apkInfo.packageName,
                    apkArchitectures = apkInfo.architectures,
                    apkVersion = apkInfo.versionName,
                    patchesFilePaths = viewModel.getAllResolvedPatchFiles().map { it.absolutePath },
                    patchSourceNames = viewModel.getAllResolvedPatchSourceNames(),
                )
            )
        )
    }
}

internal suspend fun openFilesPicker(): List<File>? =
    MorpheFilePicker.pickFiles(
        title = getString(Res.string.home_select_apk_file),
        extensions = BundleFormats.SUPPORTED_EXTENSIONS,
    )
