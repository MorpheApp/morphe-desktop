/*
 * Copyright 2027 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.navigation

import app.morphe.engine.PatchEngine
import app.morphe.gui.PatchSelectionParams
import app.morphe.gui.ui.components.settings.SettingsSectionId
import java.util.UUID

sealed interface Screen {
    data object Home : Screen

    data class Patches(val showChangelogOnly: Boolean = false) : Screen

    data class PatchSelection(val params: PatchSelectionParams) : Screen

    /** Patching screen; [id] distinguishes separate runs with the same [config] so each starts fresh. */
    data class Patching(
        val config: PatchEngine.Config,
        val id: String = UUID.randomUUID().toString(),
    ) : Screen

    data class Result(
        val outputPath: String,
        val isMount: Boolean = false,
        val patchDuration: String? = null,
    ) : Screen

    data object BatchPatcher : Screen

    data class Settings(val section: SettingsSectionId? = null) : Screen
}
