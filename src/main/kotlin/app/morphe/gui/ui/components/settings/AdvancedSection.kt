/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.apk.AndroidArchitectures
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.util.AndroidSdkLocator
import app.morphe.engine.util.PortablePaths
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheChoiceChip
import app.morphe.gui.ui.components.MorpheSegment
import app.morphe.gui.ui.components.SettingsStateHolder
import app.morphe.gui.ui.components.SlimTextField
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.MorpheFilePicker
import app.morphe.morphe_desktop.generated.resources.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

private val PATTERN_SAVE_DEBOUNCE = 400.milliseconds

/** Supported target architectures for library stripping, with what runs them. */
internal val STRIP_LIBS_ARCHS = listOf(
    "arm64-v8a" to Res.string.settings_strip_libs_arm64,
    "armeabi-v7a" to Res.string.settings_strip_libs_armeabi,
    "x86_64" to Res.string.settings_strip_libs_x86_64,
    "x86" to Res.string.settings_strip_libs_x86,
)

private val TokenLabels: Map<ApkOutputNaming.Token, StringResource> = mapOf(
    ApkOutputNaming.Token.APP to Res.string.settings_file_name_token_app,
    ApkOutputNaming.Token.VERSION to Res.string.settings_file_name_token_version,
    ApkOutputNaming.Token.PATCHES to Res.string.settings_file_name_token_patches,
    ApkOutputNaming.Token.PACKAGE to Res.string.settings_file_name_token_package,
    ApkOutputNaming.Token.ARCH to Res.string.settings_file_name_token_arch,
    ApkOutputNaming.Token.APK_ARCH to Res.string.settings_file_name_token_apk_arch,
    ApkOutputNaming.Token.VERSION_CODE to Res.string.settings_file_name_token_version_code,
    ApkOutputNaming.Token.DATE to Res.string.settings_file_name_token_date,
    ApkOutputNaming.Token.TIME to Res.string.settings_file_name_token_time,
)

/** Example values the file name preview fills the pattern with. */
internal fun sampleOutputValues(architectures: Set<String>) = ApkOutputNaming.Values(
    app = "YouTube",
    version = "20.44.38",
    patches = "1.13.0",
    packageName = "com.google.android.youtube",
    architectures = architectures,
    date = LocalDate.now(),
    versionCode = 1548391234,
    apkArchitectures = architectures,
)

/** Advanced: how apps get patched, saved, signed and installed, plus developer tools. */
@Composable
internal fun AdvancedSettings(
    settings: SettingsStateHolder,
    lockExpertMode: Boolean,
) {
    val config = settings.engineConfig
    val health = LocalSettingsHealth.current
    val scope = rememberCoroutineScope()

    SettingsSection(id = SettingsSectionId.PATCHING) {
        SettingsGroup {
            toggleItem(
                key = "expert_mode",
                title = stringResource(Res.string.settings_toggle_expert_mode_label),
                description = stringResource(Res.string.settings_toggle_expert_mode_desc),
                disabledDescription = stringResource(Res.string.settings_expert_mode_disabled_in_flow),
                keywords = listOf("simple mode", "advanced"),
                checked = settings.useExpertMode,
                defaultChecked = false,
                enabled = !lockExpertMode,
                onCheckedChange = settings::setExpertMode,
            )
        }
    }

    SettingsSection(
        id = SettingsSectionId.OUTPUT_FILE,
        subtitle = stringResource(Res.string.settings_output_file_subtitle),
    ) {
        val customDir = config.defaultOutputDirectory
        val folderMissing = SettingsProblem.OUTPUT_FOLDER_MISSING in health
        val pickOutputFolder: () -> Unit = {
            scope.launch {
                val picked = MorpheFilePicker.pickDirectory(
                    title = getString(Res.string.settings_output_folder_picker_title),
                    startDir = config.resolvedDefaultOutputDirectory(),
                )
                if (picked != null) settings.setDefaultOutputDirectory(picked.absolutePath)
            }
        }
        SettingsGroup {
            choiceItem(
                key = "save_to",
                title = stringResource(Res.string.settings_output_save_to_title),
                description = stringResource(Res.string.settings_output_save_to_desc),
                keywords = listOf("output", "folder", "directory", "location"),
                segments = listOf(
                    MorpheSegment(false, stringResource(Res.string.settings_output_save_to_apk_folder)),
                    MorpheSegment(true, stringResource(Res.string.settings_output_save_to_custom)),
                ),
                selected = customDir != null,
                default = false,
                problem = if (folderMissing) stringResource(SettingsProblem.OUTPUT_FOLDER_MISSING.messageRes) else null,
                detail = {
                    val resolvedPath = customDir?.let { config.resolvedDefaultOutputDirectory()?.absolutePath ?: it }
                    val storablePath = customDir?.let(PortablePaths::storableForm)
                    SettingsPathText(
                        path = storablePath ?: stringResource(Res.string.settings_output_save_to_apk_folder_path),
                        problem = folderMissing,
                    )
                    if (customDir != null) {
                        if (storablePath != null && resolvedPath != null && storablePath != resolvedPath) {
                            Text(
                                text = stringResource(Res.string.settings_dialog_resolves_to_message, resolvedPath),
                                style = MorpheTheme.typography.labelExtraSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MorpheButton(
                            label = stringResource(Res.string.settings_output_choose_another),
                            variant = MorpheButtonVariant.GHOST,
                            size = MorpheButtonSize.COMPACT,
                            enabled = !LocalSettingsLocked.current,
                            onClick = pickOutputFolder,
                        )
                    }
                },
                onSelect = { custom -> if (custom) pickOutputFolder() else settings.setDefaultOutputDirectory(null) },
            )
            toggleItem(
                key = "folder_per_app",
                title = stringResource(Res.string.settings_output_folder_per_app_title),
                description = stringResource(Res.string.settings_output_folder_per_app_desc),
                keywords = listOf("subfolder"),
                checked = config.outputFolderPerApp,
                defaultChecked = true,
                onCheckedChange = settings::setOutputFolderPerApp,
            )
            blockItem(
                key = "file_name",
                title = stringResource(Res.string.settings_file_name_title),
                keywords = listOf("pattern", "rename", "template") + ApkOutputNaming.Token.entries.map { it.key },
                changed = config.outputFileNamePattern != ApkOutputNaming.DEFAULT_PATTERN,
            ) {
                FileNamePatternEditor(
                    pattern = config.outputFileNamePattern,
                    architectures = config.keepArchitectures,
                    onChange = settings::setOutputFileNamePattern,
                )
            }
        }
    }

    SettingsSection(
        id = SettingsSectionId.AFTER_INSTALL,
        subtitle = stringResource(Res.string.settings_after_install_subtitle),
    ) {
        SettingsGroup {
            toggleItem(
                key = "route_links",
                title = stringResource(Res.string.settings_toggle_route_links_label),
                description = stringResource(Res.string.settings_toggle_route_links_desc),
                keywords = listOf("links", "browser", "open by default"),
                checked = config.autoRouteLinksAfterInstall,
                defaultChecked = false,
                onCheckedChange = settings::setAutoRouteLinks,
            )
            toggleItem(
                key = "disable_stock_links",
                visible = config.autoRouteLinksAfterInstall,
                child = true,
                title = stringResource(Res.string.settings_toggle_disable_stock_links_label),
                description = stringResource(Res.string.settings_toggle_disable_stock_links_desc),
                checked = config.disableStockLinksAfterInstall,
                defaultChecked = false,
                onCheckedChange = settings::setDisableStockLinks,
            )
        }
    }

    SettingsSection(
        id = SettingsSectionId.SIGNING,
        subtitle = stringResource(Res.string.settings_signing_subtitle),
    ) {
        SettingsGroup {
            blockItem(
                key = "keystore",
                title = stringResource(Res.string.settings_signing_keystore_title),
                keywords = listOf("keystore", "certificate", "alias", "password", "key"),
                changed = config.keystorePath != null,
                problem = if (SettingsProblem.KEYSTORE_LOCKED in health) stringResource(SettingsProblem.KEYSTORE_LOCKED.messageRes) else null,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = MorpheIcons.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    SettingsRowText(
                        title = stringResource(Res.string.settings_signing_keystore_title),
                        description = stringResource(Res.string.settings_signing_same_key_note),
                    )
                }
                Column(Modifier.padding(top = 12.dp).fillMaxWidth()) {
                    SigningSection(
                        keystorePath = config.keystorePath,
                        keystorePassword = config.keystorePassword,
                        keystoreAlias = config.keystoreAlias,
                        keystoreEntryPassword = config.keystoreEntryPassword,
                        onKeystorePathChange = settings::setKeystorePath,
                        onReset = settings::resetKeystore,
                        onKeystoreCreated = settings::setKeystoreDetails,
                        onCredentialsChange = { password, alias, entryPassword ->
                            settings.setKeystoreDetails(settings.engineConfig.keystorePath, password, alias, entryPassword)
                        },
                        borderColor = rememberSettingsCardBorderColor(),
                        enabled = !LocalSettingsLocked.current,
                    )
                }
            }
        }
    }

    SettingsSection(
        id = SettingsSectionId.STRIP_LIBS,
        subtitle = stringResource(Res.string.settings_strip_libs_subtitle),
    ) {
        SettingsGroup {
            STRIP_LIBS_ARCHS.forEach { [arch, descriptionRes] ->
                val keep = arch in config.keepArchitectures
                toggleItem(
                    key = arch,
                    title = arch,
                    description = stringResource(descriptionRes),
                    keywords = listOf("abi", "architecture", "native libraries"),
                    checked = keep,
                    defaultChecked = arch in AndroidArchitectures.ALL,
                    onCheckedChange = { checked ->
                        settings.setKeepArchitectures(if (checked) config.keepArchitectures + arch else config.keepArchitectures - arch)
                    },
                )
            }
        }
    }

    val autoDetectedSdk = remember { AndroidSdkLocator.detectSdkPath() }
    SettingsSection(
        id = SettingsSectionId.DEVELOPER,
        subtitle = stringResource(Res.string.settings_developer_subtitle),
    ) {
        SettingsGroup {
            toggleItem(
                key = "developer_options",
                title = stringResource(Res.string.settings_toggle_developer_options_label),
                description = stringResource(Res.string.settings_toggle_developer_options_desc),
                checked = config.developerOptions,
                defaultChecked = false,
                onCheckedChange = settings::setDeveloperOptions,
            )
            toggleItem(
                key = "validate_fingerprints",
                visible = config.developerOptions,
                child = true,
                title = stringResource(Res.string.settings_dev_validate_label),
                description = stringResource(Res.string.settings_dev_validate_desc),
                keywords = listOf("fingerprint", "match"),
                checked = config.validateFingerprints,
                defaultChecked = false,
                onCheckedChange = settings::setValidateFingerprints,
            )
            toggleItem(
                key = "verify_sdk",
                visible = config.developerOptions,
                child = true,
                title = stringResource(Res.string.settings_dev_verify_sdk_label),
                description = stringResource(Res.string.settings_dev_verify_sdk_desc),
                keywords = listOf("d8", "zipalign"),
                checked = config.verifyWithSdk,
                defaultChecked = false,
                onCheckedChange = settings::setVerifyWithSdk,
            )
            val customSdk = config.customAndroidSdkPath
            val resolvedSdk = config.resolvedCustomAndroidSdkPath()
            val effectiveSdk = resolvedSdk ?: if (customSdk == null) autoDetectedSdk else null
            actionItem(
                key = "sdk_path",
                visible = config.developerOptions && config.verifyWithSdk,
                child = true,
                title = stringResource(Res.string.settings_dev_sdk_path_label),
                keywords = listOf("android sdk", "build tools"),
                changed = customSdk != null,
                onReset = { settings.setCustomAndroidSdkPath(null) },
                detail = {
                    SettingsPathText(
                        path = when {
                            customSdk != null -> resolvedSdk?.let { PortablePaths.storableForm(it.absolutePath) } ?: customSdk
                            autoDetectedSdk != null -> autoDetectedSdk.absolutePath
                            else -> stringResource(Res.string.settings_dev_sdk_not_found)
                        },
                        note = if (customSdk == null && autoDetectedSdk != null) stringResource(Res.string.settings_dev_sdk_path_auto) else null,
                        problem = effectiveSdk?.isDirectory != true,
                    )
                },
                trailing = {
                    MorpheButton(
                        label = stringResource(Res.string.browse),
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                        enabled = !LocalSettingsLocked.current,
                        onClick = {
                            scope.launch {
                                val picked = MorpheFilePicker.pickDirectory(
                                    title = getString(Res.string.settings_dev_sdk_picker_title),
                                    startDir = resolvedSdk ?: autoDetectedSdk,
                                )
                                if (picked != null) settings.setCustomAndroidSdkPath(picked.absolutePath)
                            }
                        },
                    )
                },
            )
        }
    }

    SettingsSection(id = SettingsSectionId.DIAGNOSTICS) {
        SettingsGroup {
            blockItem(
                key = "runtime_logs",
                title = stringResource(Res.string.settings_runtime_logs_title),
                keywords = listOf("logcat", "logs", "bug", "crash"),
            ) {
                PatchedAppRuntimeLogsSection(
                    borderColor = rememberSettingsCardBorderColor(),
                    enabled = !LocalSettingsLocked.current,
                )
            }
        }
    }

    SettingsSection(id = SettingsSectionId.ACCESS_TOKENS) {
        AccessTokensSection(
            enabled = !LocalSettingsLocked.current,
            problem = if (SettingsProblem.GITHUB_TOKEN_REJECTED in health) {
                stringResource(SettingsProblem.GITHUB_TOKEN_REJECTED.messageRes)
            } else {
                null
            },
        )
    }
}

@Composable
private fun FileNamePatternEditor(
    pattern: String,
    architectures: Set<String>,
    onChange: (String) -> Unit,
) {
    var draft by remember(pattern) { mutableStateOf(pattern) }
    LaunchedEffect(draft) {
        if (draft == pattern) return@LaunchedEffect
        delay(PATTERN_SAVE_DEBOUNCE)
        onChange(draft)
    }
    val locked = LocalSettingsLocked.current
    val example = ApkOutputNaming.fileName(draft.ifBlank { ApkOutputNaming.DEFAULT_PATTERN }, sampleOutputValues(architectures))
    val unknown = Regex("""\{[A-Za-z]+}""").findAll(draft).map { it.value }
        .filter { token -> ApkOutputNaming.Token.entries.none { it.matches(token) } }
        .toList()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = MorpheIcons.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            SettingsRowText(
                title = stringResource(Res.string.settings_file_name_title),
                description = stringResource(Res.string.settings_file_name_desc),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(MorpheTheme.dimens.controlHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SlimTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = ApkOutputNaming.DEFAULT_PATTERN,
                enabled = !locked,
                isError = unknown.isNotEmpty(),
                modifier = Modifier.weight(1f),
                trailing = {
                    Text(
                        text = ".${ApkOutputNaming.EXTENSION}",
                        style = MorpheTheme.typography.codeSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                },
            )
            if (draft != ApkOutputNaming.DEFAULT_PATTERN) {
                MorpheButton(
                    label = stringResource(Res.string.settings_dialog_reset_button),
                    onClick = {
                        draft = ApkOutputNaming.DEFAULT_PATTERN
                        onChange(ApkOutputNaming.DEFAULT_PATTERN)
                    },
                    enabled = !locked,
                    variant = MorpheButtonVariant.OUTLINED,
                    size = MorpheButtonSize.DEFAULT,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ApkOutputNaming.Token.entries.forEach { token ->
                MorpheChoiceChip(
                    text = token.key,
                    active = token.key in draft,
                    dense = true,
                    enabled = !locked,
                    onClick = { draft += token.key },
                    trailingContent = {
                        Text(
                            text = stringResource(TokenLabels.getValue(token)),
                            style = MorpheTheme.typography.labelExtraSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                        )
                    },
                )
            }
        }
        Text(
            text = if (unknown.isEmpty()) {
                stringResource(Res.string.settings_file_name_example, "$example.${ApkOutputNaming.EXTENSION}")
            } else {
                stringResource(Res.string.settings_file_name_unknown_token, unknown.joinToString(" "))
            },
            style = MorpheTheme.typography.codeSmall,
            color = if (unknown.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MorpheTheme.colors.danger,
        )
    }
}
