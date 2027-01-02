/*
 * Copyright 2027 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreProvider
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import app.morphe.gui.ui.components.SettingsPage
import app.morphe.gui.ui.screens.batch.BatchPatcherScreen
import app.morphe.gui.ui.screens.home.HomeScreen
import app.morphe.gui.ui.screens.patches.PatchSelectionScreen
import app.morphe.gui.ui.screens.patches.PatchesScreen
import app.morphe.gui.ui.screens.patching.PatchingScreen
import app.morphe.gui.ui.screens.patching.PatchingSessionTracker
import app.morphe.gui.ui.screens.patching.PatchingStatus
import app.morphe.gui.ui.screens.result.ResultScreen
import app.morphe.gui.ui.theme.Animations
import app.morphe.gui.ui.theme.screenScrim
import org.koin.compose.koinInject

private const val SLIDES_UP = "slidesUp"

@Composable
fun AppNavigation() {
    val navigator = remember { Navigator() }
    val patchingSessionTracker: PatchingSessionTracker = koinInject()

    CompositionLocalProvider(LocalNavigator provides navigator) {
        NavDisplay(
            backStack = navigator.screens,
            onBack = navigator::back,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(rememberViewModelStoreProvider()),
            ),
            transitionSpec = { screenTransition() },
            popTransitionSpec = { screenTransition() },
            entryProvider = entryProvider {
                entry<Screen.Home> {
                    HomeScreen()
                }

                entry<Screen.Patches> { screen ->
                    PatchesScreen(
                        showChangelogOnly = screen.showChangelogOnly,
                        onBack = { navigator.close(screen) },
                    )
                }

                entry<Screen.PatchSelection> { screen ->
                    PatchSelectionScreen(params = screen.params, onBack = { navigator.close(screen) })
                }

                entry<Screen.Patching>(clazzContentKey = { it.id }) { screen ->
                    PatchingScreen(config = screen.config, onBack = { navigator.close(screen) })
                }

                entry<Screen.Result> { (val outputPath, val isMount, val patchDuration) ->
                    ResultScreen(outputPath = outputPath, isMount = isMount, patchDuration = patchDuration)
                }

                entry<Screen.BatchPatcher> {
                    BatchPatcherScreen()
                }

                entry<Screen.Settings>(metadata = mapOf(SLIDES_UP to true)) { screen ->
                    SettingsPage(
                        initialSection = screen.section,
                        showBackHeader = true,
                        onBack = {
                            val cameFromPatching = navigator.screens.any { it is Screen.Patching }
                            (val runId, val status, val completedOutput = outputPath, val isMount, val hasAutoNavigated) =
                                patchingSessionTracker.state.value
                            when {
                                cameFromPatching &&
                                    status == PatchingStatus.COMPLETED &&
                                    !hasAutoNavigated &&
                                    completedOutput != null -> {
                                    patchingSessionTracker.markAutoNavigated(runId)
                                    navigator.openFromHome(Screen.Result(outputPath = completedOutput, isMount = isMount))
                                }
                                cameFromPatching &&
                                    (status == PatchingStatus.FAILED ||
                                        status == PatchingStatus.CANCELLED) &&
                                    !hasAutoNavigated -> {
                                    patchingSessionTracker.markAutoNavigated(runId)
                                    navigator.close(screen)
                                }
                                else -> navigator.close(screen)
                            }
                        },
                        modifier = Modifier.background(screenScrim),
                    )
                }
            },
        )
    }
}

private fun AnimatedContentTransitionScope<Scene<Screen>>.screenTransition(): ContentTransform {
    val enter = if (SLIDES_UP in targetState.metadata) Animations.pushEnter else Animations.screenEnter
    val exit = if (SLIDES_UP in initialState.metadata) Animations.pushExit else Animations.screenExit
    return enter togetherWith exit
}
