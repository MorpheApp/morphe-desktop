/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.apk.ApkOutputNaming
import app.morphe.engine.model.SupportedApp
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.ui.components.LocalSettingsState
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorpheStorageCylinder
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.rememberLabelColumnWidth
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.HomeUiState
import app.morphe.gui.ui.screens.home.components.HeaderBar
import app.morphe.gui.ui.screens.home.components.HomeSplitLayout
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.backgroundOver
import app.morphe.gui.ui.theme.backgrounds.AnimatedBackground
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val MiniCylinderWidth = 104.dp
private val MiniCylinderHeight = 140.dp
private val MiniCylinderEllipse = 14.dp
private val KeyColumnMinWidth = 78.dp
private const val SAMPLE_PATCH_COUNT = 42

/** The real home screen, scaled down and with sample apps, following the appearance settings as they change. */
@Composable
fun SettingsLivePreview(modifier: Modifier = Modifier) {
    val settings = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    val shape = MorpheTheme.shapes.medium
    val homeState = remember { HomeUiState(isLoadingPatches = false, supportedApps = PreviewApps) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSegmentCard(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PanelHeader(stringResource(Res.string.settings_preview_title), stringResource(Res.string.settings_preview_subtitle))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(PREVIEW_ASPECT)
                        .clip(shape)
                        .background(scheme.background)
                        .outlineBorder(scheme.outlineVariant, shape),
                ) {
                    val scale = maxWidth / PreviewHomeWidth
                    Box(
                        modifier = Modifier
                            .requiredSize(PreviewHomeWidth, PreviewHomeWidth / PREVIEW_ASPECT)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                clip = true
                            }
                            .clearAndSetSemantics { },
                    ) {
                        val previewBackground = settings.seasonalEvent.backgroundOver(
                            settings.backgroundType,
                            settings.seasonalThemes,
                        )
                        if (previewBackground != BackgroundType.NONE) {
                            AnimatedBackground(
                                type = previewBackground,
                                resolvedType = settings.resolvedRandomBackground,
                                enableParallax = settings.enableParallax,
                            )
                        }
                        Column(Modifier.fillMaxSize()) {
                            HeaderBar(uiState = homeState, onRetry = {})
                            HomeSplitLayout(
                                uiState = homeState,
                                sourceNamesByPackage = emptyMap(),
                                patchSourcesForSelectedApk = emptyList(),
                                patchesLoaded = true,
                                onSortModeChange = {},
                                onShowDetail = {},
                                onFilterChange = {},
                                onPinFilter = {},
                                onRetry = {},
                                onManageSources = {},
                                onClearClick = {},
                                onChangeClick = {},
                                onContinueClick = {},
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                    }
                                }
                            },
                    )
                }
            }
        }
        PanelFootnote(stringResource(Res.string.settings_preview_footnote))
    }
}

internal val PreviewHomeWidth = 1024.dp
private const val PREVIEW_ASPECT = 1.6f

private val PreviewApps = listOf(
    SupportedApp(
        packageName = "com.google.android.youtube",
        displayName = "YouTube",
        supportedVersions = listOf("20.44.38", "20.40.45"),
        recommendedVersion = "20.44.38",
        appIconColor = "#FF0033",
    ),
    SupportedApp(
        packageName = "com.google.android.apps.youtube.music",
        displayName = "YouTube Music",
        supportedVersions = listOf("8.44.54"),
        recommendedVersion = "8.44.54",
        appIconColor = "#FF0000",
    ),
    SupportedApp(
        packageName = "com.reddit.frontpage",
        displayName = "Reddit",
        supportedVersions = listOf("2025.45.0"),
        recommendedVersion = "2025.45.0",
        appIconColor = "#FF4500",
    ),
)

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
        SettingsSegmentCard(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                val patchesKey = stringResource(Res.string.settings_next_patch_patches)
                val libsKey = stringResource(Res.string.settings_next_patch_libs)
                val signedKey = stringResource(Res.string.settings_next_patch_signed)
                val linksKey = stringResource(Res.string.settings_next_patch_links)
                val savedKey = stringResource(Res.string.settings_next_patch_saved)
                val keyWidth = rememberLabelColumnWidth(
                    labels = listOf(patchesKey, libsKey, signedKey, linksKey, savedKey),
                    style = MaterialTheme.typography.bodySmall,
                    min = KeyColumnMinWidth,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValue(patchesKey, "$SAMPLE_PATCH_COUNT", keyWidth)
                    KeyValue(libsKey, config.keepArchitectures.sorted().joinToString(", ").ifEmpty { "—" }, keyWidth)
                    KeyValue(
                        signedKey,
                        stringResource(if (health.usesDefaultKeystore) Res.string.settings_footer_key_default else Res.string.settings_footer_key_custom),
                        keyWidth,
                    )
                    KeyValue(
                        linksKey,
                        stringResource(
                            when {
                                !config.autoRouteLinksAfterInstall -> Res.string.settings_next_patch_links_unchanged
                                config.disableStockLinksAfterInstall -> Res.string.settings_next_patch_links_patched_only
                                else -> Res.string.settings_next_patch_links_patched
                            },
                        ),
                        keyWidth,
                    )
                    KeyValue(savedKey, folder, keyWidth, mono = true, problem = SettingsProblem.OUTPUT_FOLDER_MISSING in health)
                }
            }
        }
        PanelFootnote(stringResource(Res.string.settings_next_patch_footnote))
    }
}

/** Compact storage & health overview for the System tab's right rail. */
@Composable
fun SettingsStoragePreview(
    storage: SettingsStorageState,
    health: SettingsHealth,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val total = storage.totalBytes
    val freeText = storage.freeBytes?.let { formatFileSize(it, locale) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSegmentCard(contentPadding = PaddingValues(16.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PanelHeader(
                    title = stringResource(Res.string.settings_section_storage),
                    subtitle = freeText ?: "",
                )
                MorpheStorageCylinder(
                    segments = storage.cylinderSegments(),
                    contentDescription = stringResource(Res.string.settings_storage_chart_description),
                    width = MiniCylinderWidth,
                    height = MiniCylinderHeight,
                    ellipseHeight = MiniCylinderEllipse,
                    modifier = Modifier
                        .handCursor()
                        .clickable(role = Role.Button, onClick = onOpenStorage),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = total?.let { formatFileSize(it, locale) } ?: "…",
                        style = MorpheTheme.typography.codeSmall.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = freeText?.let {
                            stringResource(Res.string.settings_storage_used_free, it)
                        } ?: stringResource(Res.string.settings_storage_used),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (health.problems.isEmpty()) {
                    MorpheBadge(
                        text = stringResource(Res.string.settings_storage_preview_healthy),
                        icon = MorpheIcons.CheckCircle,
                        tone = MorpheBadgeTone.Success,
                    )
                } else {
                    MorpheBadge(
                        text = pluralStringResource(Res.plurals.settings_problems_count, health.problems.size, health.problems.size),
                        icon = MorpheIcons.Warning,
                        tone = MorpheBadgeTone.Error,
                    )
                }
                MorpheButton(
                    label = stringResource(Res.string.settings_storage_preview_manage),
                    icon = MorpheIcons.DeleteSweep,
                    variant = MorpheButtonVariant.OUTLINED,
                    size = MorpheButtonSize.COMPACT,
                    onClick = onOpenStorage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        PanelFootnote(stringResource(Res.string.settings_storage_preview_footnote))
    }
}

@Composable
private fun PatchStep(label: String, on: Boolean, problem: Boolean = false) {
    (val primary, val danger) = MorpheTheme.colors
    val dot by animateColorAsState(
        when {
            problem -> danger
            on -> primary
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
private fun KeyValue(key: String, value: String, keyWidth: Dp, mono: Boolean = false, problem: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(keyWidth),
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
        FlowRow(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 8.dp),
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                )
            }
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
