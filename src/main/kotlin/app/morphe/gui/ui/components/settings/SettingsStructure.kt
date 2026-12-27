/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.ui.graphics.vector.ImageVector
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.StringResource

enum class SettingsCategory(
    val titleRes: StringResource,
    val icon: ImageVector,
) {
    APPEARANCE(Res.string.settings_nav_appearance, MorpheIcons.Palette),
    ADVANCED(Res.string.settings_nav_advanced, MorpheIcons.Tune),
    SYSTEM(Res.string.settings_nav_system, MorpheIcons.Monitor);

    val sections: List<SettingsSectionId>
        get() = SettingsSectionId.entries.filter { it.category == this }
}

/**
 * Every section of the settings page, in display order. Drives the sidebar chapters, jumping to a
 * section, and which sections lock while a patch is running.
 */
enum class SettingsSectionId(
    val category: SettingsCategory,
    val titleRes: StringResource,
    val icon: ImageVector,
    val lockedWhilePatching: Boolean = false,
) {
    LANGUAGE(SettingsCategory.APPEARANCE, Res.string.settings_section_language, MorpheIcons.Language),
    THEME(SettingsCategory.APPEARANCE, Res.string.settings_section_theme, MorpheIcons.Palette),
    ACCENT(SettingsCategory.APPEARANCE, Res.string.settings_section_accent_color, MorpheIcons.ColorLens),
    EFFECTS(SettingsCategory.APPEARANCE, Res.string.settings_section_effects, MorpheIcons.AutoAwesome),
    MOTION(SettingsCategory.APPEARANCE, Res.string.settings_section_motion, MorpheIcons.Tune),
    APP_CARDS(SettingsCategory.APPEARANCE, Res.string.settings_section_app_cards, MorpheIcons.Gradient),

    PATCHING(SettingsCategory.ADVANCED, Res.string.settings_section_patching, MorpheIcons.Psychology, lockedWhilePatching = true),
    OUTPUT_FILE(SettingsCategory.ADVANCED, Res.string.settings_section_output_file, MorpheIcons.FolderOpen, lockedWhilePatching = true),
    AFTER_INSTALL(SettingsCategory.ADVANCED, Res.string.settings_section_after_install, MorpheIcons.Route, lockedWhilePatching = true),
    SIGNING(SettingsCategory.ADVANCED, Res.string.settings_section_signing, MorpheIcons.Key, lockedWhilePatching = true),
    STRIP_LIBS(SettingsCategory.ADVANCED, Res.string.settings_section_strip_libs, MorpheIcons.LayersClear, lockedWhilePatching = true),
    DEVELOPER(SettingsCategory.ADVANCED, Res.string.settings_section_developer, MorpheIcons.CodeXml, lockedWhilePatching = true),
    DIAGNOSTICS(SettingsCategory.ADVANCED, Res.string.settings_section_diagnostics, MorpheIcons.BugReport),
    ACCESS_TOKENS(SettingsCategory.ADVANCED, Res.string.settings_section_access_tokens, MorpheIcons.Key, lockedWhilePatching = true),

    ABOUT(SettingsCategory.SYSTEM, Res.string.settings_section_about, MorpheIcons.Info),
    UPDATES(SettingsCategory.SYSTEM, Res.string.settings_section_updates, MorpheIcons.Update, lockedWhilePatching = true),
    NETWORK(SettingsCategory.SYSTEM, Res.string.settings_section_network, MorpheIcons.Public),
    FILES(SettingsCategory.SYSTEM, Res.string.settings_section_files, MorpheIcons.Save, lockedWhilePatching = true),
    ADB(SettingsCategory.SYSTEM, Res.string.settings_section_adb_install, MorpheIcons.ADB, lockedWhilePatching = true),
    DOWNLOAD_HELPERS(SettingsCategory.SYSTEM, Res.string.settings_section_download_helpers, MorpheIcons.Download, lockedWhilePatching = true),
    NOTIFICATIONS(SettingsCategory.SYSTEM, Res.string.settings_section_notifications, MorpheIcons.NewReleases),
    STORAGE(SettingsCategory.SYSTEM, Res.string.settings_section_storage, MorpheIcons.DeleteSweep),
}
