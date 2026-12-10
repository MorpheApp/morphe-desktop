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
    val descriptionRes: StringResource,
    val icon: ImageVector,
) {
    APPEARANCE(Res.string.settings_nav_appearance, Res.string.settings_category_appearance_desc, MorpheIcons.Palette),
    ADVANCED(Res.string.settings_nav_advanced, Res.string.settings_category_advanced_desc, MorpheIcons.Tune),
    SYSTEM(Res.string.settings_nav_system, Res.string.settings_category_system_desc, MorpheIcons.Monitor);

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
    val lockedWhilePatching: Boolean = false,
) {
    THEME(SettingsCategory.APPEARANCE, Res.string.settings_section_theme),
    ACCENT(SettingsCategory.APPEARANCE, Res.string.settings_section_accent_color),
    EFFECTS(SettingsCategory.APPEARANCE, Res.string.settings_section_effects),
    MOTION(SettingsCategory.APPEARANCE, Res.string.settings_section_motion),
    APP_CARDS(SettingsCategory.APPEARANCE, Res.string.settings_section_app_cards),
    LANGUAGE(SettingsCategory.APPEARANCE, Res.string.settings_section_language),

    PATCHING(SettingsCategory.ADVANCED, Res.string.settings_section_patching, lockedWhilePatching = true),
    OUTPUT_FILE(SettingsCategory.ADVANCED, Res.string.settings_section_output_file, lockedWhilePatching = true),
    AFTER_INSTALL(SettingsCategory.ADVANCED, Res.string.settings_section_after_install, lockedWhilePatching = true),
    SIGNING(SettingsCategory.ADVANCED, Res.string.settings_section_signing, lockedWhilePatching = true),
    STRIP_LIBS(SettingsCategory.ADVANCED, Res.string.settings_section_strip_libs, lockedWhilePatching = true),
    DEVELOPER(SettingsCategory.ADVANCED, Res.string.settings_section_developer, lockedWhilePatching = true),
    DIAGNOSTICS(SettingsCategory.ADVANCED, Res.string.settings_section_diagnostics),
    ACCESS_TOKENS(SettingsCategory.ADVANCED, Res.string.settings_section_access_tokens, lockedWhilePatching = true),

    ABOUT(SettingsCategory.SYSTEM, Res.string.settings_section_about),
    UPDATES(SettingsCategory.SYSTEM, Res.string.settings_section_updates, lockedWhilePatching = true),
    NETWORK(SettingsCategory.SYSTEM, Res.string.settings_section_network),
    FILES(SettingsCategory.SYSTEM, Res.string.settings_section_files, lockedWhilePatching = true),
    ADB(SettingsCategory.SYSTEM, Res.string.settings_section_adb_install, lockedWhilePatching = true),
    NOTIFICATIONS(SettingsCategory.SYSTEM, Res.string.settings_section_notifications),
    STORAGE(SettingsCategory.SYSTEM, Res.string.settings_section_storage),
}
