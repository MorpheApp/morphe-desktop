/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.AppCard
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.LocalSettingsState
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.backgrounds.AnimatedBackground
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val PreviewHeight = 360.dp
private const val SAMPLE_PATCH_COUNT = 42

/** A scaled-down home screen that follows the appearance settings as they change. */
@Composable
fun SettingsLivePreview(modifier: Modifier = Modifier) {
    val settings = LocalSettingsState.current
    val cardFills = LocalCardFills.current
    val scheme = MaterialTheme.colorScheme
    val shape = MorpheTheme.shapes.medium

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PanelHeader(stringResource(Res.string.settings_preview_title), stringResource(Res.string.settings_preview_subtitle))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PreviewHeight)
                .clip(shape)
                .background(scheme.background)
                .outlineBorder(scheme.outlineVariant, shape),
        ) {
            if (settings.backgroundType != BackgroundType.NONE) {
                Box(Modifier.fillMaxSize()) {
                    AnimatedBackground(type = settings.backgroundType, enableParallax = settings.enableParallax)
                }
            }
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(scheme.surface.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(MorpheIcons.MorpheLogo, null, tint = MorpheTheme.colors.primary, modifier = Modifier.size(14.dp))
                    Text(stringResource(Res.string.app_name), style = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(MorpheTheme.shapes.small)
                            .background(MorpheTheme.colors.primary)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(Res.string.settings_preview_patch), style = MorpheTheme.typography.labelExtraSmall, color = scheme.onPrimary)
                    }
                }
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewLabel(stringResource(Res.string.settings_preview_your_apps))
                    PreviewApp("YouTube", "20.44.38", cardFills.globalFill)
                    PreviewApp("Reddit", "2025.45.0", cardFills.globalFill)
                    if (settings.showMoreAppsCard) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(MorpheTheme.shapes.small)
                                .outlineBorder(scheme.outlineVariant, MorpheTheme.shapes.small, enabled = true)
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+ ${stringResource(Res.string.settings_preview_more_apps)}", style = MorpheTheme.typography.labelExtraSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    PreviewLabel(stringResource(Res.string.settings_preview_patches))
                    PreviewPatch(stringResource(Res.string.settings_preview_patch_ads), true)
                    PreviewPatch(stringResource(Res.string.settings_preview_patch_branding), false)
                }
            }
        }
        PanelFootnote(stringResource(Res.string.settings_preview_footnote))
    }
}

@Composable
private fun PreviewLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MorpheTheme.typography.labelMicro.copy(letterSpacing = 0.8.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
    )
}

@Composable
private fun PreviewApp(name: String, version: String, fill: MorpheFill?) {
    AppCard(
        modifier = Modifier.fillMaxWidth().height(44.dp),
        cornerRadius = MorpheTheme.shapes.smallDp,
        fill = fill,
        interactive = false,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MorpheAppAvatar(name = name, size = MorpheAvatarSize.SMALL)
            Column(Modifier.weight(1f)) {
                Text(name, style = MorpheTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                Text(version, style = MorpheTheme.typography.codeExtraSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PreviewPatch(name: String, checked: Boolean) {
    val primary = MorpheTheme.colors.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(MorpheTheme.shapes.extraSmall)
                .background(if (checked) primary else Color.Transparent)
                .outlineBorder(if (checked) primary else MaterialTheme.colorScheme.outline, MorpheTheme.shapes.extraSmall, enabled = true),
        )
        Text(name, style = MorpheTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** An example patch run, drawn from the Advanced settings: what runs, what's kept, where it's saved. */
@Composable
fun SettingsNextPatch(modifier: Modifier = Modifier) {
    val settings = LocalSettingsState.current
    val config = settings.engineConfig
    val health = LocalSettingsHealth.current
    val stripping = config.keepArchitectures.size < STRIP_LIBS_ARCHS.size
    val example = ApkOutputNaming.fileName(config.outputNameFormat().pattern, sampleOutputValues(config.keepArchitectures))
    val folder = buildString {
        append(config.resolvedDefaultOutputDirectory()?.absolutePath ?: stringResource(Res.string.settings_output_save_to_apk_folder))
        if (config.outputFolderPerApp) append("/YouTube")
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MorphePanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PanelHeader(stringResource(Res.string.settings_next_patch_title), stringResource(Res.string.settings_next_patch_example))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MorpheAppAvatar(name = "YouTube", size = MorpheAvatarSize.SMALL)
                    Column(Modifier.weight(1f)) {
                        Text("YouTube 20.44.38", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "$example.${ApkOutputNaming.EXTENSION}",
                            style = MorpheTheme.typography.codeExtraSmall,
                            color = MorpheTheme.colors.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PatchStep(stringResource(Res.string.settings_next_patch_step_decode), on = true)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_apply), on = true)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_validate), on = config.developerOptions && config.validateFingerprints)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_strip), on = stripping)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_sign), on = true, problem = SettingsProblem.KEYSTORE_LOCKED in health)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_verify), on = config.developerOptions && config.verifyWithSdk)
                    PatchStep(stringResource(Res.string.settings_next_patch_step_install), on = settings.autoStartAdb && config.autoInstallAfterPatching)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValue(stringResource(Res.string.settings_next_patch_patches), "$SAMPLE_PATCH_COUNT")
                    KeyValue(stringResource(Res.string.settings_next_patch_libs), config.keepArchitectures.sorted().joinToString(", ").ifEmpty { "—" })
                    KeyValue(
                        stringResource(Res.string.settings_next_patch_signed),
                        stringResource(if (health.usesDefaultKeystore) Res.string.settings_footer_key_default else Res.string.settings_footer_key_custom),
                    )
                    KeyValue(
                        stringResource(Res.string.settings_next_patch_links),
                        stringResource(
                            when {
                                !config.autoRouteLinksAfterInstall -> Res.string.settings_next_patch_links_unchanged
                                config.disableStockLinksAfterInstall -> Res.string.settings_next_patch_links_patched_only
                                else -> Res.string.settings_next_patch_links_patched
                            },
                        ),
                    )
                    KeyValue(stringResource(Res.string.settings_next_patch_saved), folder, mono = true, problem = SettingsProblem.OUTPUT_FOLDER_MISSING in health)
                }
            }
        }
        PanelFootnote(stringResource(Res.string.settings_next_patch_footnote))
    }
}

@Composable
private fun PatchStep(label: String, on: Boolean, problem: Boolean = false) {
    val colors = MorpheTheme.colors
    val dot by animateColorAsState(
        when {
            problem -> colors.danger
            on -> colors.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        MorpheMotion.mediumTween(),
        label = "patchStepDot",
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.hintText),
            modifier = Modifier.weight(1f),
        )
        if (!on) {
            Text(
                text = stringResource(Res.string.settings_next_patch_skipped),
                style = MorpheTheme.typography.codeExtraSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.hintText),
            )
        }
    }
}

@Composable
private fun KeyValue(key: String, value: String, mono: Boolean = false, problem: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(78.dp),
        )
        Text(
            text = value,
            style = if (mono) MorpheTheme.typography.codeExtraSmall else MaterialTheme.typography.bodySmall,
            color = if (problem) MorpheTheme.colors.danger else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PanelHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                style = MorpheTheme.typography.codeExtraSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(subtitle, style = MorpheTheme.typography.labelExtraSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(rememberSettingsCardBorderColor()))
    }
}

@Composable
private fun PanelFootnote(text: String) {
    Text(
        text = text,
        style = MorpheTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
    )
}
