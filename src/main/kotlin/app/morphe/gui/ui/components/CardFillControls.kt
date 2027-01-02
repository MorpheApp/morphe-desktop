/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.morphe.engine.model.SupportedApp
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.color.MorpheGradientEditor
import app.morphe.gui.ui.components.color.MorpheSwatchRow
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.PatchedAppState
import app.morphe.gui.ui.screens.home.components.HomeAppCard
import app.morphe.gui.ui.screens.home.components.HomeAppEntry
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val PREVIEW_YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val PREVIEW_YOUTUBE_NAME = "YouTube"
private const val PREVIEW_YOUTUBE_VERSION = "20.44.38"
private const val PREVIEW_YOUTUBE_COLOR = "#FF0033"
private val ModeRowInlineThreshold = 420.dp

internal enum class CardFillMode(
    val labelRes: StringResource,
    val icon: ImageVector,
    val blurbRes: StringResource,
) {
    DEFAULT(Res.string.card_fill_mode_default, MorpheIcons.Apps, Res.string.card_fill_mode_default_blurb),
    ACCENT(Res.string.card_fill_mode_accent, MorpheIcons.ColorLens, Res.string.card_fill_mode_accent_blurb),
    GRADIENT(Res.string.card_fill_mode_gradient, MorpheIcons.Gradient, Res.string.card_fill_mode_gradient_blurb),
    SOLID(Res.string.card_fill_mode_solid, MorpheIcons.Circle, Res.string.card_fill_mode_solid_blurb),
}

internal fun MorpheFill?.toCardFillMode(): CardFillMode = when (this) {
    is MorpheFill.Accent -> CardFillMode.ACCENT
    is MorpheFill.Solid -> CardFillMode.SOLID
    is MorpheFill.Gradient -> CardFillMode.GRADIENT
    else -> CardFillMode.DEFAULT
}

internal fun CardFillMode.toInitialFill(palette: CardPalette): MorpheFill? = when (this) {
    CardFillMode.DEFAULT -> null
    CardFillMode.ACCENT -> MorpheFill.Accent
    CardFillMode.SOLID -> MorpheFill.Solid(palette.base.toArgbInt())
    CardFillMode.GRADIENT -> MorpheFill.Gradient(
        stops = listOf(
            MorpheFill.Stop(0f, palette.base.toArgbInt()),
            MorpheFill.Stop(1f, palette.end.toArgbInt()),
        ),
    )
}

@Composable
internal fun PreviewHomeAppCard(
    fill: MorpheFill?,
    packageName: String?,
    appName: String?,
    appIconColorHex: String?,
    modifier: Modifier = Modifier,
) {
    val fallbackAppName = stringResource(Res.string.card_fill_example_app_name)
    val entry = remember(packageName, appName, appIconColorHex, fallbackAppName) {
        if (packageName == null) {
            HomeAppEntry(
                packageName = PREVIEW_YOUTUBE_PACKAGE,
                displayName = PREVIEW_YOUTUBE_NAME,
                supportedApp = SupportedApp(
                    packageName = PREVIEW_YOUTUBE_PACKAGE,
                    displayName = PREVIEW_YOUTUBE_NAME,
                    supportedVersions = listOf(PREVIEW_YOUTUBE_VERSION),
                    recommendedVersion = PREVIEW_YOUTUBE_VERSION,
                    appIconColor = PREVIEW_YOUTUBE_COLOR,
                ),
                patchedRecord = null,
                patchedState = PatchedAppState.PATCHED_WITH_UPDATES,
                deviceInfo = null,
                updateInfo = null,
                sourceNames = emptyList(),
            )
        } else {
            val resolvedName = appName ?: fallbackAppName
            HomeAppEntry(
                packageName = packageName,
                displayName = resolvedName,
                supportedApp = SupportedApp(
                    packageName = packageName,
                    displayName = resolvedName,
                    supportedVersions = emptyList(),
                    recommendedVersion = null,
                    appIconColor = appIconColorHex,
                ),
                patchedRecord = null,
                patchedState = PatchedAppState.PATCHED,
                deviceInfo = null,
                updateInfo = null,
                sourceNames = emptyList(),
            )
        }
    }
    val icon = rememberAppIcon(emptyList(), packageName = entry.packageName)

    Box(modifier = modifier.fillMaxWidth().clearAndSetSemantics {}) {
        HomeAppCard(
            entry = entry,
            icon = icon,
            onClick = {},
            fill = fill,
            interactive = false,
        )
        Box(
            modifier = Modifier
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

@Composable
internal fun CardFillModeRow(
    selected: CardFillMode,
    onSelect: (CardFillMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= ModeRowInlineThreshold) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CardFillMode.entries.forEach { option ->
                    FillModeCard(
                        option = option,
                        selected = selected == option,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(option) },
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardFillMode.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { option ->
                            FillModeCard(
                                option = option,
                                selected = selected == option,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelect(option) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CardFillModeEditor(
    mode: CardFillMode,
    fill: MorpheFill?,
    onFillChange: (MorpheFill) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (mode) {
        CardFillMode.SOLID -> if (fill is MorpheFill.Solid) {
            MorpheSwatchRow(fill.argb, modifier) { onFillChange(MorpheFill.Solid(it)) }
        }
        CardFillMode.GRADIENT -> if (fill is MorpheFill.Gradient) {
            MorpheGradientEditor(fill, modifier) { onFillChange(it) }
        }
        else -> Unit
    }
}

@Composable
internal fun GlobalCardFillSelector(
    globalFill: MorpheFill?,
    overrideCount: Int,
    onGlobalChange: (MorpheFill?) -> Unit,
    onClearOverrides: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mode = globalFill.toCardFillMode()
    val palette = cardPalette(globalFill, null, defaultCardPalette())

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.settings_app_cards_color_all),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )

        PreviewHomeAppCard(
            fill = globalFill,
            packageName = null,
            appName = null,
            appIconColorHex = null,
        )

        CardFillModeRow(
            selected = mode,
            onSelect = { option ->
                if (option != mode) onGlobalChange(option.toInitialFill(palette))
            },
        )

        Text(
            text = stringResource(mode.blurbRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        AnimatedVisibility(
            visible = mode == CardFillMode.SOLID || mode == CardFillMode.GRADIENT,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            CardFillModeEditor(
                mode = mode,
                fill = globalFill,
                onFillChange = onGlobalChange,
            )
        }

        if (overrideCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(
                        Res.plurals.settings_app_cards_override_count,
                        overrideCount,
                        overrideCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                MorpheButton(
                    label = stringResource(Res.string.settings_app_cards_reset_overrides),
                    variant = MorpheButtonVariant.OUTLINED,
                    size = MorpheButtonSize.COMPACT,
                    onClick = onClearOverrides,
                )
            }
        }
    }
}

@Composable
private fun FillModeCard(
    option: CardFillMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MorpheTheme.colors
    val shapes = MorpheTheme.shapes
    val hover = remember { MutableInteractionSource() }
    val isHovered by hover.collectIsHoveredAsState()
    val shape = shapes.small
    val border = when {
        selected -> colors.primary
        isHovered -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    Column(
        modifier = modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, border, shape)
            .background(
                if (selected) colors.primary.copy(alpha = 0.10f) else Color.Transparent
            )
            .hoverable(hover)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = option.icon,
            contentDescription = null,
            tint = if (selected) colors.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(option.labelRes),
            style = MorpheTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) colors.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
