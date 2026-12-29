/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.morphe.gui.data.model.MotionPreference
import app.morphe.gui.data.repository.LanguageRepository
import app.morphe.gui.data.translation.AUTOMATIC_TRANSLATION
import app.morphe.gui.ui.components.GlobalCardFillSelector
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.MorpheColorPickerCard
import app.morphe.gui.ui.components.MorpheDropdownItem
import app.morphe.gui.ui.components.MorpheSegment
import app.morphe.gui.ui.components.SettingsStateHolder
import app.morphe.gui.ui.components.color.CustomSwatches
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.autoMirrored
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.THEME_PRESET_COLORS
import app.morphe.gui.ui.theme.ThemePreference
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.backgroundOver
import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.gui.ui.theme.backgrounds.RandomBackgroundInterval
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.SystemMotion
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val ThemeCardWidth = 132.dp
private val ThemeCardPreviewHeight = 76.dp
private val ThemeCardWidePreviewHeight = 84.dp
private val ThemeCardWideThreshold = 520.dp
private val PickerOffset = 46.dp

/** Appearance: theme, accent, effects, motion, app cards and language. */
@Composable
internal fun AppearanceSettings(
    settings: SettingsStateHolder,
    onOpenLanguage: () -> Unit,
    onOpenTranslationLanguage: () -> Unit,
    languageRepository: LanguageRepository = koinInject(),
) {
    (val current, val style) = settings.themeState
    (val code, val displayName, val flag) = remember(settings.language) {
        languageRepository.getLanguageByCode(settings.language, settings.language)
    }
    val languageName = if (code == LanguageRepository.SYSTEM_CODE) {
        stringResource(Res.string.settings_theme_system)
    } else {
        displayName
    }
    val automaticLabel = stringResource(Res.string.automatic)
    val automaticDescription = stringResource(Res.string.settings_appearance_translation_language_automatic_description)
    (val translationCode = code, val translationDisplayName = displayName, val translationFlag = flag) =
        remember(settings.translationLanguage, settings.language, automaticLabel) {
            languageRepository.getTranslationLanguageByCode(
                code = settings.translationLanguage,
                appLanguageCode = settings.language,
                automaticLabel = automaticLabel,
            )
        }

    SettingsSection(id = SettingsSectionId.LANGUAGE) {
        SettingsGroup {
            actionItem(
                key = "language",
                title = stringResource(Res.string.settings_language_display_title),
                description = stringResource(Res.string.settings_language_display_desc),
                keywords = listOf("locale", "translation", "crowdin", languageName),
                onClick = onOpenLanguage,
                leading = { Text(text = flag, fontSize = 18.sp) },
                trailing = {
                    Text(
                        text = languageName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = MorpheIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp).autoMirrored(),
                    )
                },
            )
            actionItem(
                key = "translation_language",
                title = stringResource(Res.string.settings_appearance_translation_language),
                description = automaticDescription,
                keywords = listOf("translate", "translation", "changelog", "patches", translationDisplayName),
                onClick = onOpenTranslationLanguage,
                leading = {
                    if (translationCode == AUTOMATIC_TRANSLATION) {
                        Icon(
                            imageVector = MorpheIcons.Language,
                            contentDescription = null,
                            tint = MorpheTheme.colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(text = translationFlag, fontSize = 18.sp)
                    }
                },
                trailing = {
                    Text(
                        text = translationDisplayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = MorpheIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp).autoMirrored(),
                    )
                },
            )
        }
    }

    SettingsSection(
        id = SettingsSectionId.THEME,
        subtitle = stringResource(Res.string.settings_theme_subtitle),
    ) {
        SettingsGroup {
            blockItem(
                key = "theme_mode",
                title = stringResource(Res.string.settings_appearance_theme_mode),
                keywords = ThemePreference.entries.map { it.label() } + listOf("light", "dark", "black", "amoled"),
                changed = current != ThemePreference.SYSTEM,
            ) {
                ThemeModePicker(
                    selected = current,
                    onSelect = settings::setThemePreference,
                )
            }
            choiceItem(
                key = "color_style",
                title = stringResource(Res.string.settings_appearance_color_style),
                description = stringResource(Res.string.settings_appearance_color_style_description),
                segments = ThemeStyle.entries.map { MorpheSegment(it, it.label()) },
                selected = style,
                default = ThemeStyle.MORPHE,
                onSelect = settings::setThemeStyle,
            )
        }
    }

    val accentArgb = settings.customAccentColorArgb
    val accentHex = "#%06X".format((accentArgb ?: MorpheTheme.colors.primary.toArgb()) and 0xFFFFFF)
    SettingsSection(
        id = SettingsSectionId.ACCENT,
        subtitle = stringResource(
            if (accentArgb == null) Res.string.settings_accent_subtitle_default else Res.string.settings_accent_subtitle_custom,
            accentHex,
        ),
    ) {
        SettingsGroup {
            blockItem(
                key = "accent",
                title = stringResource(Res.string.settings_section_accent_color),
                keywords = listOf("color", "colour", "swatch", "custom", accentHex),
                changed = accentArgb != null,
            ) {
                AccentPicker(settings)
            }
        }
    }

    SettingsSection(
        id = SettingsSectionId.EFFECTS,
        subtitle = stringResource(Res.string.settings_effects_subtitle),
    ) {
        SettingsGroup {
            toggleItem(
                key = "sharp_corners",
                title = stringResource(Res.string.settings_toggle_sharp_corners_label),
                description = stringResource(Res.string.settings_toggle_sharp_corners_desc),
                keywords = listOf("square", "radius", "rounded"),
                checked = settings.sharpCorners,
                defaultChecked = false,
                onCheckedChange = settings::setSharpCorners,
            )
            toggleItem(
                key = "outlines",
                title = stringResource(Res.string.settings_toggle_outlines_label),
                description = stringResource(Res.string.settings_toggle_outlines_desc),
                keywords = listOf("border", "edge"),
                checked = settings.outlines,
                defaultChecked = true,
                onCheckedChange = settings::setOutlines,
            )
            val resolvedRandom = settings.resolvedRandomBackground
            val shownBackground = settings.seasonalEvent.backgroundOver(settings.backgroundType, settings.seasonalThemes)
            val activeSeasonalOverride = settings.seasonalEvent?.takeIf { shownBackground != settings.backgroundType }
            dropdownItem(
                key = "background",
                title = stringResource(Res.string.settings_appearance_background_animation),
                description = if (settings.backgroundType == BackgroundType.RANDOM && resolvedRandom != null) {
                    stringResource(Res.string.settings_background_random_active, resolvedRandom.label())
                } else {
                    stringResource(Res.string.settings_appearance_background_animation_description)
                },
                changed = settings.backgroundType != BackgroundType.CIRCLES,
                onReset = { settings.setBackgroundType(BackgroundType.CIRCLES) },
                selectedLabel = settings.backgroundType.label(),
                selectedIcon = settings.backgroundType.icon,
                maxHeight = 340.dp,
                detail = activeSeasonalOverride?.let { event ->
                    {
                        val noticeShape = MorpheTheme.shapes.small
                        val primary = MorpheTheme.colors.primary
                        Row(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .clip(noticeShape)
                                .background(primary.copy(alpha = 0.10f))
                                .outlineBorder(primary.copy(alpha = 0.28f), noticeShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MorpheIcons.Celebration,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    Res.string.settings_appearance_seasonal_background_notice,
                                    event.background.label(),
                                    event.formatEndDate(locale = currentLocale()),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
                items = BackgroundType.PICKABLE.map { type ->
                    MorpheDropdownItem(
                        label = type.label(),
                        icon = type.icon,
                        selected = settings.backgroundType == type,
                        onClick = { settings.setBackgroundType(type) },
                    )
                },
            )
            choiceItem(
                key = "background_random_interval",
                visible = settings.backgroundType == BackgroundType.RANDOM,
                child = true,
                title = stringResource(Res.string.settings_background_random_interval_title),
                description = when (settings.randomBackgroundInterval) {
                    RandomBackgroundInterval.ON_LAUNCH -> stringResource(Res.string.settings_background_random_interval_desc_launch)
                    RandomBackgroundInterval.DAILY -> stringResource(Res.string.settings_background_random_interval_desc_daily)
                    RandomBackgroundInterval.EVERY_3_DAYS -> stringResource(Res.string.settings_background_random_interval_desc_3days)
                },
                keywords = listOf("random", "rotate", "rotation", "interval", "shuffle"),
                segments = RandomBackgroundInterval.entries.map { MorpheSegment(it, it.label()) },
                selected = settings.randomBackgroundInterval,
                default = RandomBackgroundInterval.DEFAULT,
                onSelect = settings::setRandomBackgroundInterval,
            )
            toggleItem(
                key = "parallax",
                visible = settings.backgroundType != BackgroundType.NONE,
                child = true,
                title = stringResource(Res.string.settings_toggle_parallax_label),
                description = stringResource(Res.string.settings_toggle_parallax_desc),
                keywords = listOf("mouse"),
                checked = settings.enableParallax,
                defaultChecked = true,
                onCheckedChange = settings::setEnableParallax,
            )
            toggleItem(
                key = "seasonal_themes",
                title = stringResource(Res.string.settings_appearance_seasonal_themes),
                description = stringResource(Res.string.settings_appearance_seasonal_themes_description),
                keywords = listOf("holiday", "festive", "christmas", "snow", "halloween", "new year", "fireworks"),
                checked = settings.seasonalThemes,
                defaultChecked = true,
                onCheckedChange = settings::setSeasonalThemes,
            )
        }
    }

    val systemReduced by produceState(false) { value = SystemMotion.prefersReducedMotion() }
    SettingsSection(
        id = SettingsSectionId.MOTION,
        subtitle = stringResource(Res.string.settings_motion_subtitle),
    ) {
        SettingsGroup {
            choiceItem(
                key = "motion",
                title = stringResource(Res.string.settings_motion_title),
                description = when (settings.motionPreference) {
                    MotionPreference.SYSTEM -> stringResource(
                        if (systemReduced) Res.string.settings_motion_desc_system_reduced else Res.string.settings_motion_desc_system_full,
                    )
                    MotionPreference.FULL -> stringResource(Res.string.settings_motion_desc_full)
                    MotionPreference.REDUCED -> stringResource(Res.string.settings_motion_desc_reduced)
                },
                keywords = listOf("animation", "reduce motion", "accessibility", "glitch", "shake"),
                segments = listOf(
                    MorpheSegment(MotionPreference.SYSTEM, stringResource(Res.string.settings_motion_follow_system)),
                    MorpheSegment(MotionPreference.FULL, stringResource(Res.string.settings_motion_full)),
                    MorpheSegment(MotionPreference.REDUCED, stringResource(Res.string.settings_motion_reduced)),
                ),
                selected = settings.motionPreference,
                default = MotionPreference.SYSTEM,
                onSelect = settings::setMotionPreference,
            )
        }
    }

    (val globalFill, val fills, val onGlobalChange, val onClearAll) = LocalCardFills.current
    SettingsSection(id = SettingsSectionId.APP_CARDS) {
        SettingsGroup {
            blockItem(
                key = "card_fill",
                visible = style != ThemeStyle.MONOCHROME,
                title = stringResource(Res.string.settings_app_cards_color_all),
                keywords = listOf("card", "fill", "gradient", "solid", "accent", "color", "preview"),
                changed = globalFill != null,
                onReset = { onGlobalChange(null) },
            ) {
                GlobalCardFillSelector(
                    globalFill = globalFill,
                    overrideCount = fills.size,
                    onGlobalChange = onGlobalChange,
                    onClearOverrides = onClearAll,
                )
            }
            toggleItem(
                key = "more_apps",
                title = stringResource(Res.string.settings_appearance_more_apps_card),
                description = stringResource(Res.string.settings_appearance_more_apps_card_description),
                keywords = listOf("community"),
                checked = settings.showMoreAppsCard,
                defaultChecked = true,
                onCheckedChange = settings::setShowMoreAppsCard,
            )
            toggleItem(
                key = "greeting_phrases",
                title = stringResource(Res.string.settings_appearance_greeting_phrases),
                description = stringResource(Res.string.settings_appearance_greeting_phrases_subtitle),
                keywords = listOf("greeting", "message", "welcome", "home"),
                checked = settings.showGreetingPhrases,
                defaultChecked = true,
                onCheckedChange = settings::setShowGreetingPhrases,
            )
        }
    }
}

@Composable
private fun ThemeModePicker(
    selected: ThemePreference,
    onSelect: (ThemePreference) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        if (maxWidth >= ThemeCardWideThreshold) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ThemeModeOrder.forEach { preference ->
                    ThemeModeCard(
                        preference = preference,
                        selected = preference == selected,
                        onClick = { onSelect(preference) },
                        modifier = Modifier.weight(1f),
                        previewHeight = ThemeCardWidePreviewHeight,
                    )
                }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ThemeModeOrder.forEach { preference ->
                    ThemeModeCard(
                        preference = preference,
                        selected = preference == selected,
                        onClick = { onSelect(preference) },
                        modifier = Modifier.width(ThemeCardWidth),
                    )
                }
            }
        }
    }
}

private val ThemeModeOrder = listOf(ThemePreference.SYSTEM, ThemePreference.LIGHT, ThemePreference.DARK, ThemePreference.AMOLED)

private data class ThemeSample(val background: Color, val surface: Color, val line: Color)

private val LightSample = ThemeSample(Color(0xFFF5F4F0), Color(0xFFFFFFFF), Color(0xFFD9D7D0))
private val DarkSample = ThemeSample(Color(0xFF16181C), Color(0xFF22252A), Color(0xFF3A3E45))
private val BlackSample = ThemeSample(Color(0xFF000000), Color(0xFF111214), Color(0xFF2A2C30))

@Composable
private fun ThemeModeCard(
    preference: ThemePreference,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewHeight: Dp = ThemeCardPreviewHeight,
) {
    val primary = MorpheTheme.colors.primary
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val ring by animateColorAsState(
        when {
            selected -> primary
            hovered -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        MorpheMotion.fastTween(),
        label = "themeCardRing",
    )
    val shape = MorpheTheme.shapes.small
    Column(
        modifier = modifier
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clip(shape)
                .outlineBorder(ring, shape, if (selected) 2.dp else 1.dp, enabled = true),
        ) {
            when (preference) {
                ThemePreference.SYSTEM -> {
                    ThemeSamplePane(LightSample, primary, Modifier.weight(1f))
                    ThemeSamplePane(DarkSample, primary, Modifier.weight(1f))
                }
                ThemePreference.LIGHT -> ThemeSamplePane(LightSample, primary, Modifier.weight(1f))
                ThemePreference.DARK -> ThemeSamplePane(DarkSample, primary, Modifier.weight(1f))
                ThemePreference.AMOLED -> ThemeSamplePane(BlackSample, primary, Modifier.weight(1f))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .outlineBorder(if (selected) primary else MaterialTheme.colorScheme.outline, CircleShape, if (selected) 4.dp else 1.5.dp, enabled = true),
            )
            Text(
                text = preference.label(),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeSamplePane(sample: ThemeSample, accent: Color, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight().background(sample.background).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth(0.55f).height(6.dp).clip(CircleShape).background(accent))
        Box(Modifier.fillMaxWidth().weight(1f).clip(MorpheTheme.shapes.extraSmall).background(sample.surface))
        Box(Modifier.fillMaxWidth(0.8f).height(4.dp).clip(CircleShape).background(sample.line))
    }
}

@Composable
private fun AccentPicker(settings: SettingsStateHolder) {
    var showPicker by remember { mutableStateOf(false) }
    val customArgb = settings.customAccentColorArgb
    val isCustomNonPreset = customArgb != null &&
        THEME_PRESET_COLORS.none { it.toArgb() == customArgb } &&
        CustomSwatches.colors.none { it == customArgb }
    val pickerOffset = with(LocalDensity.current) { PickerOffset.roundToPx() }
    val customIconTint = if (isCustomNonPreset) {
        if (Color(customArgb).luminance() > 0.6f) Color.Black else Color.White
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AccentSwatch(
            selected = customArgb == null,
            fill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            onClick = { settings.setCustomAccentColor(null) },
        ) {
            Icon(
                imageVector = MorpheIcons.Close,
                contentDescription = stringResource(Res.string.settings_accent_clear_description),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        THEME_PRESET_COLORS.forEach { preset ->
            val argb = preset.toArgb()
            AccentSwatch(
                selected = customArgb == argb,
                fill = preset,
                semanticsLabel = "#%06X".format(argb and 0xFFFFFF),
                onClick = { settings.setCustomAccentColor(argb) },
            )
        }
        CustomSwatches.colors.forEach { savedArgb ->
            AccentSwatch(
                selected = customArgb == savedArgb,
                fill = Color(savedArgb),
                semanticsLabel = "#%06X".format(savedArgb and 0xFFFFFF),
                onClick = { settings.setCustomAccentColor(savedArgb) },
                onDelete = {
                    if (customArgb == savedArgb) settings.setCustomAccentColor(null)
                    CustomSwatches.remove(savedArgb)
                },
            )
        }
        Box {
            AccentSwatch(
                selected = isCustomNonPreset,
                fill = if (isCustomNonPreset) Color(customArgb) else MaterialTheme.colorScheme.surfaceVariant,
                onClick = { showPicker = true },
            ) {
                Icon(
                    imageVector = MorpheIcons.Edit,
                    contentDescription = stringResource(Res.string.settings_accent_custom_description),
                    tint = customIconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (showPicker) {
                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(0, pickerOffset),
                    onDismissRequest = { showPicker = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    MorpheColorPickerCard(
                        argb = customArgb ?: MorpheTheme.colors.primary.toArgb(),
                        showAlpha = false,
                        showSaved = true,
                        onPick = settings::setCustomAccentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreference.label(): String = when (this) {
    ThemePreference.LIGHT -> stringResource(Res.string.settings_theme_light)
    ThemePreference.DARK -> stringResource(Res.string.settings_theme_dark)
    ThemePreference.AMOLED -> stringResource(Res.string.settings_theme_amoled)
    ThemePreference.SYSTEM -> stringResource(Res.string.settings_theme_system)
}

@Composable
private fun ThemeStyle.label(): String = when (this) {
    ThemeStyle.MORPHE -> stringResource(Res.string.settings_appearance_style_morphe)
    ThemeStyle.MONOCHROME -> stringResource(Res.string.settings_appearance_monochrome)
}

@Composable
internal fun BackgroundType.label(): String = when (this) {
    BackgroundType.CIRCLES -> stringResource(Res.string.settings_background_circles)
    BackgroundType.RINGS -> stringResource(Res.string.settings_background_rings)
    BackgroundType.MESH -> stringResource(Res.string.settings_background_mesh)
    BackgroundType.SPACE -> stringResource(Res.string.settings_background_space)
    BackgroundType.SHAPES -> stringResource(Res.string.settings_background_shapes)
    BackgroundType.SNOW -> stringResource(Res.string.settings_background_snow)
    BackgroundType.GRID -> stringResource(Res.string.settings_background_grid)
    BackgroundType.PARTICLES -> stringResource(Res.string.settings_background_particles)
    BackgroundType.LAVA -> stringResource(Res.string.settings_background_lava)
    BackgroundType.MATRIX -> stringResource(Res.string.settings_background_matrix)
    BackgroundType.HALLOWEEN -> stringResource(Res.string.settings_background_halloween)
    BackgroundType.FIREWORKS -> stringResource(Res.string.settings_background_fireworks)
    BackgroundType.NONE -> stringResource(Res.string.none)
    BackgroundType.RANDOM -> stringResource(Res.string.settings_background_random)
}

@Composable
private fun RandomBackgroundInterval.label(): String = when (this) {
    RandomBackgroundInterval.ON_LAUNCH -> stringResource(Res.string.settings_background_random_interval_launch)
    RandomBackgroundInterval.DAILY -> stringResource(Res.string.settings_background_random_interval_daily)
    RandomBackgroundInterval.EVERY_3_DAYS -> stringResource(Res.string.settings_background_random_interval_3days)
}
