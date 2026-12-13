/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.morphe.engine.AppUpdateCheck
import app.morphe.engine.SaveOriginalApk
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.config.ForeignKeyAction
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.data.constants.AppConstants
import app.morphe.gui.data.model.UpdateChannelPreference
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheSegment
import app.morphe.gui.ui.components.SettingsStateHolder
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.AppNotifier
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val PLATFORM_TOOLS_URL = "https://developer.android.com/tools/releases/platform-tools"

/** System: the app itself, updates, network, files, devices, notifications and storage. */
@Composable
internal fun SystemSettings(
    settings: SettingsStateHolder,
    storage: SettingsStorageState,
    update: AppUpdateCheck?,
    onOpenAbout: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenStorage: () -> Unit,
) {
    val config = settings.engineConfig
    val health = LocalSettingsHealth.current
    val page = LocalSettingsPageState.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val monitor by DeviceMonitor.state.collectAsState()

    SettingsSection(id = SettingsSectionId.ABOUT) {
        SettingsGroup {
            actionItem(
                key = "app",
                title = stringResource(Res.string.app_name),
                description = stringResource(Res.string.settings_about_version, AppConstants.APP_VERSION),
                keywords = listOf("version", "about"),
                onClick = onOpenAbout,
                leading = {
                    Icon(
                        imageVector = MorpheIcons.MorpheLogo,
                        contentDescription = null,
                        tint = MorpheTheme.colors.primary,
                        modifier = Modifier.size(28.dp),
                    )
                },
                trailing = {
                    when (update) {
                        AppUpdateCheck.UpToDate -> MorpheBadge(stringResource(Res.string.settings_about_up_to_date), tone = MorpheBadgeTone.Success)
                        is AppUpdateCheck.Available -> MorpheBadge(stringResource(Res.string.settings_about_update_available), tone = MorpheBadgeTone.Warning)
                        else -> Unit
                    }
                    ChevronIcon()
                },
            )
            actionItem(
                key = "changelog",
                icon = MorpheIcons.Article,
                title = stringResource(Res.string.settings_about_changelogs_title),
                description = stringResource(Res.string.settings_about_changelogs_desc),
                keywords = listOf("what's new", "release notes"),
                onClick = onOpenChangelog,
            )
            actionItem(
                key = "documentation",
                icon = MorpheIcons.MenuBook,
                title = stringResource(Res.string.settings_about_documentation_title),
                description = stringResource(Res.string.settings_about_documentation_desc),
                keywords = listOf("docs", "help", "guide"),
                onClick = { uriHandler.openUri(AppConstants.DOCUMENTATION_URL) },
                trailing = {
                    Icon(
                        imageVector = MorpheIcons.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            actionItem(
                key = "licenses",
                icon = MorpheIcons.Description,
                title = stringResource(Res.string.settings_about_licenses_title),
                description = stringResource(Res.string.settings_about_licenses_desc),
                keywords = listOf("open source", "third party"),
                onClick = onOpenLicenses,
            )
        }
    }

    SettingsSection(id = SettingsSectionId.UPDATES) {
        val channel = settings.updateChannelPreference
        SettingsGroup {
            choiceItem(
                key = "update_channel",
                icon = MorpheIcons.Update,
                title = stringResource(Res.string.settings_channel_label),
                description = when (channel) {
                    UpdateChannelPreference.STABLE -> stringResource(Res.string.settings_channel_desc_stable)
                    UpdateChannelPreference.DEV -> stringResource(Res.string.settings_channel_desc_dev)
                    UpdateChannelPreference.OFF -> stringResource(Res.string.settings_channel_desc_off)
                },
                keywords = listOf("update", "channel", "release", "pre-release"),
                segments = listOf(
                    MorpheSegment(UpdateChannelPreference.STABLE, stringResource(Res.string.version_label_stable)),
                    MorpheSegment(UpdateChannelPreference.DEV, stringResource(Res.string.settings_channel_dev)),
                    MorpheSegment(UpdateChannelPreference.OFF, stringResource(Res.string.off)),
                ),
                selected = channel,
                default = if (AppConstants.IS_DEV_BUILD) UpdateChannelPreference.DEV else UpdateChannelPreference.STABLE,
                onSelect = settings::setUpdateChannel,
            )
        }
    }

    SettingsSection(
        id = SettingsSectionId.NETWORK,
        subtitle = stringResource(Res.string.settings_network_subtitle),
    ) {
        SettingsGroup {
            toggleItem(
                key = "app_icons",
                icon = MorpheIcons.Image,
                title = stringResource(Res.string.settings_toggle_app_icons_label),
                description = stringResource(Res.string.settings_toggle_app_icons_desc),
                keywords = listOf("icons", "play store", "privacy"),
                checked = settings.downloadMissingAppIcons,
                defaultChecked = true,
                onCheckedChange = settings::setDownloadMissingAppIcons,
            )
        }
    }

    SettingsSection(id = SettingsSectionId.FILES) {
        val originals = config.saveOriginalApkMode()
        SettingsGroup {
            toggleItem(
                key = "auto_cleanup",
                icon = MorpheIcons.DeleteSweep,
                title = stringResource(Res.string.settings_toggle_auto_cleanup_label),
                description = stringResource(Res.string.settings_toggle_auto_cleanup_desc),
                keywords = listOf("temp", "temporary", "cleanup"),
                checked = config.autoCleanupTempFiles,
                defaultChecked = true,
                onCheckedChange = settings::setAutoCleanupTempFiles,
            )
            choiceItem(
                key = "original_apks",
                icon = MorpheIcons.Save,
                title = stringResource(Res.string.settings_original_apks_mode_label),
                description = when (originals) {
                    SaveOriginalApk.COPY -> stringResource(Res.string.settings_original_apks_mode_desc_copy)
                    SaveOriginalApk.MOVE -> stringResource(Res.string.settings_original_apks_mode_desc_move)
                    null -> stringResource(Res.string.settings_original_apks_mode_desc_off)
                },
                keywords = listOf("original", "backup", "repatch"),
                segments = listOf(
                    MorpheSegment(SaveOriginalApk.COPY, stringResource(Res.string.settings_original_apks_mode_copy)),
                    MorpheSegment(SaveOriginalApk.MOVE, stringResource(Res.string.settings_original_apks_mode_move)),
                    MorpheSegment(null, stringResource(Res.string.off)),
                ),
                selected = originals,
                default = SaveOriginalApk.COPY,
                onSelect = settings::setSaveOriginalApkMode,
            )
            blockItem(
                key = "kept_originals",
                child = true,
                title = stringResource(Res.string.settings_original_apks_kept_title),
            ) {
                OriginalApksSection(enabled = !LocalSettingsLocked.current)
            }
        }
    }

    SettingsSection(
        id = SettingsSectionId.ADB,
        subtitle = stringResource(Res.string.settings_adb_subtitle),
    ) {
        val adbOn = settings.autoStartAdb
        val adbMissing = SettingsProblem.ADB_NOT_FOUND in health
        val needsAdb = stringResource(Res.string.settings_adb_needs_auto_start)
        SettingsGroup {
            toggleItem(
                key = "auto_start_adb",
                icon = MorpheIcons.ADB,
                title = stringResource(Res.string.settings_toggle_auto_start_adb_label),
                description = stringResource(Res.string.settings_toggle_auto_start_adb_desc),
                keywords = listOf("adb", "device", "daemon"),
                checked = adbOn,
                defaultChecked = false,
                problem = if (adbMissing) stringResource(SettingsProblem.ADB_NOT_FOUND.messageRes) else null,
                detail = {
                    if (adbMissing) {
                        MorpheButton(
                            label = stringResource(Res.string.settings_adb_get_platform_tools),
                            icon = MorpheIcons.OpenInNew,
                            variant = MorpheButtonVariant.GHOST,
                            size = MorpheButtonSize.COMPACT,
                            onClick = { uriHandler.openUri(PLATFORM_TOOLS_URL) },
                        )
                    } else if (adbOn && monitor.isAdbAvailable == true) {
                        Row(Modifier.padding(top = 4.dp)) {
                            MorpheBadge(stringResource(Res.string.settings_adb_running), tone = MorpheBadgeTone.Success)
                        }
                    }
                },
                onCheckedChange = settings::setAutoStartAdb,
            )
            toggleItem(
                key = "auto_install",
                child = true,
                icon = MorpheIcons.InstallMobile,
                title = stringResource(Res.string.settings_toggle_auto_install_label),
                description = stringResource(Res.string.settings_toggle_auto_install_desc),
                disabledDescription = needsAdb,
                checked = config.autoInstallAfterPatching,
                defaultChecked = false,
                enabled = adbOn,
                onCheckedChange = settings::setAutoInstallAfterPatching,
            )
            choiceItem(
                key = "delete_after_install",
                child = true,
                icon = MorpheIcons.Delete,
                title = stringResource(Res.string.settings_delete_apk_title),
                description = if (!adbOn) needsAdb else when (config.deleteApkAfterInstall) {
                    DeleteApkAfterInstall.KEEP -> stringResource(Res.string.settings_delete_apk_desc_keep)
                    DeleteApkAfterInstall.AFTER_SUCCESS -> stringResource(Res.string.settings_delete_apk_desc_success)
                    DeleteApkAfterInstall.ALWAYS -> stringResource(Res.string.settings_delete_apk_desc_always)
                },
                keywords = listOf("delete", "remove", "cleanup", "apk"),
                segments = listOf(
                    MorpheSegment(DeleteApkAfterInstall.KEEP, stringResource(Res.string.settings_delete_apk_keep)),
                    MorpheSegment(DeleteApkAfterInstall.AFTER_SUCCESS, stringResource(Res.string.settings_delete_apk_success)),
                    MorpheSegment(DeleteApkAfterInstall.ALWAYS, stringResource(Res.string.settings_delete_apk_always)),
                ),
                selected = config.deleteApkAfterInstall,
                default = DeleteApkAfterInstall.KEEP,
                enabled = adbOn,
                onSelect = settings::setDeleteApkAfterInstall,
            )
            choiceItem(
                key = "foreign_key",
                child = true,
                icon = MorpheIcons.Key,
                title = stringResource(Res.string.settings_foreign_key_title),
                description = if (!adbOn) needsAdb else when (config.foreignKeyAction) {
                    ForeignKeyAction.ASK -> stringResource(Res.string.settings_foreign_key_desc_ask)
                    ForeignKeyAction.REPLACE -> stringResource(Res.string.settings_foreign_key_desc_replace)
                },
                keywords = listOf("signature", "key", "uninstall", "replace", "conflict"),
                segments = listOf(
                    MorpheSegment(ForeignKeyAction.ASK, stringResource(Res.string.settings_foreign_key_ask)),
                    MorpheSegment(ForeignKeyAction.REPLACE, stringResource(Res.string.settings_foreign_key_replace)),
                ),
                selected = config.foreignKeyAction,
                default = ForeignKeyAction.ASK,
                enabled = adbOn,
                detail = {
                    MorpheButton(
                        label = stringResource(Res.string.settings_foreign_key_signing_link),
                        variant = MorpheButtonVariant.GHOST,
                        size = MorpheButtonSize.COMPACT,
                        onClick = { page?.jumpTo(SettingsSectionId.SIGNING) },
                    )
                },
                onSelect = settings::setForeignKeyAction,
            )
        }
    }

    SettingsSection(
        id = SettingsSectionId.NOTIFICATIONS,
        subtitle = stringResource(Res.string.settings_notifications_subtitle),
    ) {
        (val enabled, val patchingFinished, val installFinished, val playSound) = settings.notifications
        SettingsGroup {
            toggleItem(
                key = "notifications",
                icon = MorpheIcons.NewReleases,
                title = stringResource(Res.string.settings_notifications_title),
                description = stringResource(Res.string.settings_notifications_desc),
                keywords = listOf("notify", "alert", "background", "tray"),
                checked = enabled,
                defaultChecked = true,
                detail = {
                    MorpheButton(
                        label = stringResource(Res.string.settings_notifications_test),
                        variant = MorpheButtonVariant.GHOST,
                        size = MorpheButtonSize.COMPACT,
                        enabled = enabled,
                        onClick = { scope.launch { AppNotifier.sendTest() } },
                    )
                },
                onCheckedChange = { on -> settings.updateNotifications { it.copy(enabled = on) } },
            )
            toggleItem(
                key = "notify_patching",
                visible = enabled,
                child = true,
                icon = MorpheIcons.DeployedCode,
                title = stringResource(Res.string.settings_notifications_patching_title),
                description = stringResource(Res.string.settings_notifications_patching_desc),
                checked = patchingFinished,
                defaultChecked = true,
                onCheckedChange = { on -> settings.updateNotifications { it.copy(patchingFinished = on) } },
            )
            toggleItem(
                key = "notify_install",
                visible = enabled,
                child = true,
                icon = MorpheIcons.InstallMobile,
                title = stringResource(Res.string.settings_notifications_install_title),
                description = stringResource(Res.string.settings_notifications_install_desc),
                checked = installFinished,
                defaultChecked = true,
                onCheckedChange = { on -> settings.updateNotifications { it.copy(installFinished = on) } },
            )
            toggleItem(
                key = "notify_sound",
                visible = enabled,
                child = true,
                icon = MorpheIcons.AutoAwesome,
                title = stringResource(Res.string.settings_notifications_sound_title),
                description = stringResource(Res.string.settings_notifications_sound_desc),
                checked = playSound,
                defaultChecked = false,
                onCheckedChange = { on -> settings.updateNotifications { it.copy(playSound = on) } },
            )
        }
    }

    SettingsSection(id = SettingsSectionId.STORAGE) {
        val locale = currentLocale()
        SettingsGroup {
            actionItem(
                key = "storage",
                icon = MorpheIcons.DeleteSweep,
                title = stringResource(Res.string.settings_section_storage),
                description = when {
                    storage.totalBytes == null -> null
                    storage.freeBytes != null -> stringResource(
                        Res.string.settings_storage_summary,
                        formatFileSize(storage.totalBytes ?: 0L, locale),
                        formatFileSize(storage.freeBytes ?: 0L, locale),
                    )
                    else -> formatFileSize(storage.totalBytes ?: 0L, locale)
                },
                keywords = listOf("cache", "clear", "disk", "space", "logs", "patches"),
                onClick = onOpenStorage,
                detail = { SettingsStorageBar(storage, Modifier.padding(top = 8.dp)) },
            )
        }
    }
}

@Composable
private fun ChevronIcon() {
    Icon(
        imageVector = MorpheIcons.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
    )
}
