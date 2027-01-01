/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.di

import app.morphe.engine.OriginalApkStore
import app.morphe.engine.PatchedAppStore
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.network.createHttpClient
import app.morphe.engine.network.defaultHttpJson
import app.morphe.engine.options.PatchPreferencesRepository
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.util.AdbManager
import app.morphe.engine.util.KeystoreService
import app.morphe.engine.util.Logger
import app.morphe.gui.PatchSelectionParams
import app.morphe.gui.batch.BatchPatchCoordinator
import app.morphe.gui.batch.BatchPlanResolver
import app.morphe.gui.data.repository.AppUpdateManager
import app.morphe.gui.data.repository.ChangelogRepository
import app.morphe.gui.data.repository.ConfigRepository
import app.morphe.gui.data.repository.LanguageRepository
import app.morphe.gui.data.repository.PatchSourceManager
import app.morphe.gui.data.repository.PeopleRepository
import app.morphe.gui.data.repository.SeenPatchesRepository
import app.morphe.gui.data.repository.UpdateCheckRepository
import app.morphe.gui.data.translation.ContentTranslator
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.ui.components.ContentTranslation
import app.morphe.gui.ui.components.MorpheToastState
import app.morphe.gui.ui.screens.home.HomeViewModel
import app.morphe.gui.ui.screens.patches.PatchSelectionViewModel
import app.morphe.gui.ui.screens.patches.PatchesViewModel
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.ui.screens.patching.PatchingViewModel
import app.morphe.gui.ui.screens.result.ResultViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Eagerly creates singletons on `startKoin` so they are initialized before the UI thread composes. */
val appModule = module(createdAtStart = true) {

    single { defaultHttpJson }

    single {
        createHttpClient(json = get()) { message ->
            Logger.debug("HTTP: $message")
        }
    }

    single { EngineConfigRepository.shared }
    single { KeystoreService.shared }
    single { ConfigRepository() }
    single { LanguageRepository() }
    single { MorpheToastState() }
    single { ContentTranslator(get(), get()) }
    single { ContentTranslation(get(), get(), get()) }
    single { PatchPreferencesRepository() }
    single { SeenPatchesRepository() }
    single { BlocklistRepository(get(), get()) }
    single { PatchSourceManager(get(), get(), get()) }
    single { UpdateCheckRepository(get()) }
    single { AppUpdateManager(get()) }
    single { ChangelogRepository(get()) }
    single { PeopleRepository(get(), get()) }
    single { PatchedAppStore.shared }
    single { OriginalApkStore.shared }
    single { AdbManager() }
    single { PatchingSessionTracker() }
    single { BatchPlanResolver(get(), get(), get(), get(), get(), get(), get()) }
    single { DownloadHelperRepository(get()) }
    single { ApkDownloadCoordinator() }
    single { BatchPatchCoordinator(get(), get(), get(), get(), get(), get(), get(), get(), get()) }

    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), batchPatchCoordinator = get(), apkDownloads = get())
    }
    viewModel {
        val psm = get<PatchSourceManager>()
        PatchesViewModel(
            psm.getActiveRepositorySync(),
            get(),
            psm.getLocalFilePath(),
            psm
        )
    }
    viewModel { params ->
        (
            val apkPath,
            val apkName,
            val patchesFilePath,
            val packageName,
            val apkArchitectures,
            val patchesFilePaths,
            val patchSourceNames,
            val initialSelectionByBundle,
            val initialPatchOptions,
            val apkVersion,
            val batchEditPackageName,
            val initialUseMount,
        ) = params.get<PatchSelectionParams>()
        val psm = get<PatchSourceManager>()
        val enabledSources = psm.getEnabledSourcesSync()
        PatchSelectionViewModel(
            apkPath = apkPath,
            apkName = apkName,
            patchesFilePath = patchesFilePath,
            packageName = packageName,
            apkArchitectures = apkArchitectures,
            patchRepository = psm.getActiveRepositorySync(),
            engineConfigRepository = get(),
            preferencesRepository = get(),
            localPatchFilePath = psm.getLocalFilePath(),
            patchesFilePaths = patchesFilePaths.ifEmpty { listOf(patchesFilePath) },
            patchSourceNames = patchSourceNames,
            initialSelectionByBundle = initialSelectionByBundle,
            initialPatchOptions = initialPatchOptions,
            apkVersion = apkVersion,
            seenPatchesRepository = get(),
            sourceIdsByName = enabledSources.associate { (val name, val id) -> name to id },
            enabledSources = enabledSources,
            initialUseMount = initialUseMount,
            isBatchEdit = batchEditPackageName != null,
        )
    }
    viewModel { params ->
        PatchingViewModel(
            params.get(),
            get(),
            sessionTracker = get(),
        )
    }
    viewModel { params ->
        ResultViewModel(
            outputPath = params[0],
            isMount = params[1],
            patchDuration = params[2],
            adbEnabled = params[3],
            adbManager = get(),
            engineConfigRepository = get(),
            sessionTracker = get(),
            patchedAppStore = get(),
        )
    }
}
