/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.color.toBrush
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.LocalThemeState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.contrastingForeground
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.ui.theme.shiftLightness
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

fun parseHexColor(hexString: String?, fallback: Color): Color {
    if (hexString.isNullOrBlank()) return fallback
    return try {
        val cleanHex = hexString.trim().removePrefix("#")
        val colorInt = when (cleanHex.length) {
            6 -> cleanHex.toLong(16) or 0xFF000000L
            8 -> cleanHex.toLong(16)
            else -> return fallback
        }
        Color(colorInt)
    } catch (_: Exception) {
        fallback
    }
}

internal fun resolveAppAccentColor(
    appIconColorHex: String?,
    primary: Color,
    isMonochrome: Boolean,
): Color = if (isMonochrome) primary else parseHexColor(appIconColorHex, primary)

@Composable
fun appAccentColor(appIconColorHex: String?): Color =
    resolveAppAccentColor(appIconColorHex, MorpheTheme.colors.primary, MorpheTheme.isMonochrome)

internal fun Color.onCardGradient(): Color =
    if (luminance() < CARD_CONTRAST_FLOOR) lerp(this, Color.White, 0.55f) else this

private const val CARD_CONTRAST_FLOOR = 0.40f
private const val CARD_LIGHT_FILL_LUMINANCE = 0.5f

private const val CHIP_INK_WHITEN = 0.8f
private const val CHIP_INK_DARKEN = 0.55f

@Immutable
data class AppCardColors(
    val title: Color,
    val subtitle: Color,
    val chipInk: Color,
    val chipContainer: Color,
    val chipContent: Color,
    val isMonochrome: Boolean,
    val usesDarkContent: Boolean = false,
)

val LocalAppCardColors = compositionLocalOf<AppCardColors?> { null }

@Composable
private fun resolveAppCardColors(isMonochrome: Boolean, usesDarkContent: Boolean): AppCardColors = when {
    isMonochrome -> AppCardColors(
        title = MaterialTheme.colorScheme.onSurface,
        subtitle = MaterialTheme.colorScheme.onSurfaceVariant,
        chipInk = MaterialTheme.colorScheme.onSurfaceVariant,
        chipContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
        chipContent = MaterialTheme.colorScheme.onSurfaceVariant,
        isMonochrome = true,
        usesDarkContent = false,
    )
    usesDarkContent -> AppCardColors(
        title = Color.Black,
        subtitle = Color.Black.copy(alpha = 0.72f),
        chipInk = lerp(MorpheTheme.colors.primary, Color.Black, CHIP_INK_DARKEN),
        chipContainer = Color.Black.copy(alpha = 0.14f),
        chipContent = Color.Black,
        isMonochrome = false,
        usesDarkContent = true,
    )
    else -> AppCardColors(
        title = Color.White,
        subtitle = Color.White.copy(alpha = MorpheTheme.alphas.secondaryText),
        chipInk = lerp(MorpheTheme.colors.primary, Color.White, CHIP_INK_WHITEN),
        chipContainer = Color.White.copy(alpha = 0.20f),
        chipContent = Color.White,
        isMonochrome = false,
        usesDarkContent = false,
    )
}

@Composable
fun appCardColors(): AppCardColors =
    LocalAppCardColors.current ?: resolveAppCardColors(
        isMonochrome = LocalThemeState.current.style == ThemeStyle.MONOCHROME,
        usesDarkContent = false,
    )

fun MorpheFill?.resolveAccent(accent: Color): MorpheFill? {
    if (this !is MorpheFill.Accent) return this
    val dark = accent.luminance() < 0.5f
    return MorpheFill.Gradient(
        stops = listOf(
            MorpheFill.Stop(0f, lerp(accent, Color.Black, if (dark) 0.16f else 0.46f).toArgbInt()),
            MorpheFill.Stop(0.5f, accent.toArgbInt()),
            MorpheFill.Stop(
                1f,
                if (dark) lerp(accent, Color.White, 0.22f).toArgbInt()
                else lerp(accent, Color.Black, 0.18f).toArgbInt(),
            ),
        ),
    )
}

internal fun Color.toArgbInt(): Int {
    fun channel(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (channel(alpha) shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}

internal fun List<Color>.blend(): Color = when (size) {
    0 -> Color.Black
    1 -> first()
    else -> Color(
        red = map { it.red }.average().toFloat(),
        green = map { it.green }.average().toFloat(),
        blue = map { it.blue }.average().toFloat(),
        alpha = 1f,
    )
}

internal fun blendedCardFill(
    fill: MorpheFill?,
    appIconColorHex: String?,
    fallback: CardPalette,
): Color = when (fill) {
    is MorpheFill.Solid -> Color(fill.argb)
    is MorpheFill.Gradient -> {
        if (fill.stops.isEmpty()) {
            (val base, val mid, val end) = cardPalette(null, appIconColorHex, fallback)
            listOf(
                base.over(CARD_BASE_ALPHA),
                mid.over(CARD_MID_ALPHA),
                end.over(CARD_END_ALPHA),
            ).blend()
        } else {
            fill.stops.map { Color(it.argb) }.blend()
        }
    }
    null -> {
        (val base, val mid, val end) = cardPalette(null, appIconColorHex, fallback)
        listOf(
            base.over(CARD_BASE_ALPHA),
            mid.over(CARD_MID_ALPHA),
            end.over(CARD_END_ALPHA),
        ).blend()
    }
    else -> {
        (val base, val mid, val end) = cardPalette(fill, appIconColorHex, fallback)
        listOf(base, mid, end).blend()
    }
}

internal fun usesDarkCardContent(
    fill: MorpheFill?,
    appIconColorHex: String?,
    fallback: CardPalette,
    isMonochrome: Boolean,
): Boolean =
    !isMonochrome && blendedCardFill(fill, appIconColorHex, fallback).luminance() >= CARD_LIGHT_FILL_LUMINANCE

internal data class CardPalette(val base: Color, val mid: Color, val end: Color)

private fun Color.over(alpha: Float): Color = Color(
    red = CARD_GROUND.red * (1f - alpha) + red * alpha,
    green = CARD_GROUND.green * (1f - alpha) + green * alpha,
    blue = CARD_GROUND.blue * (1f - alpha) + blue * alpha,
)

private val MANAGER_MID = Color(0xFF1E5AA8)
private val MANAGER_END = Color(0xFF00AFAE)
private val MANAGER_BASE = Color(0xFF0E3F6E)
private val CARD_GROUND = Color.Black
private const val CARD_BASE_ALPHA = 0.70f
private const val CARD_MID_ALPHA = 0.85f
private const val CARD_END_ALPHA = 0.72f

@Composable
internal fun defaultCardPalette(): CardPalette =
    CardPalette(base = MANAGER_BASE, mid = MANAGER_MID, end = MANAGER_END)

internal fun cardPalette(
    fill: MorpheFill?,
    appIconColorHex: String?,
    fallback: CardPalette,
): CardPalette = when (fill) {
    is MorpheFill.Solid -> Color(fill.argb).let { CardPalette(it, it, it) }
    is MorpheFill.Gradient -> {
        val ordered = fill.stops.sortedBy { it.position }
        when (ordered.size) {
            0 -> fallback.withBundleBase(appIconColorHex)
            1 -> Color(ordered[0].argb).let { CardPalette(it, it.shiftLightness(-0.10f), it.shiftLightness(0.12f)) }
            else -> CardPalette(
                base = Color(ordered.first().argb),
                mid = Color(ordered[ordered.size / 2].argb),
                end = Color(ordered.last().argb),
            )
        }
    }
    else -> fallback.withBundleBase(appIconColorHex)
}

private fun CardPalette.withBundleBase(appIconColorHex: String?): CardPalette =
    copy(base = parseHexColor(appIconColorHex, base))

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = MorpheTheme.shapes.mediumDp,
    appIconColorHex: String? = null,
    fill: MorpheFill? = null,
    selected: Boolean = false,
    interactive: Boolean = true,
    onClick: () -> Unit = {},
    onCustomise: (() -> Unit)? = null,
    isHidden: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val hoverInteraction = remember { MutableInteractionSource() }
    val isHovered by hoverInteraction.collectIsHoveredAsState()

    val hoverProgress by animateFloatAsState(
        targetValue = if (isHovered && interactive) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hover_progress"
    )

    val shape = RoundedCornerShape(cornerRadius)

    val isMonochrome = LocalThemeState.current.style == ThemeStyle.MONOCHROME
    val showOutlines = MorpheTheme.outlines
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val selectedBorderColor = MorpheTheme.colors.primary

    val resolvedFill = fill.resolveAccent(MorpheTheme.colors.primary)
    val fallbackPalette = defaultCardPalette()
    val (base, mid, end) = cardPalette(resolvedFill, appIconColorHex, fallbackPalette)
    val usesDarkContent = usesDarkCardContent(resolvedFill, appIconColorHex, fallbackPalette, isMonochrome)
    val cardColors = resolveAppCardColors(isMonochrome = isMonochrome, usesDarkContent = usesDarkContent)

    val monoCardFill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.70f)
    val monoBorder = if (isHovered && interactive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.34f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithContent {
                val w = size.width
                val h = size.height
                val cr = CornerRadius(cornerRadius.toPx())

                if (isMonochrome) {
                    val lift = hoverProgress * 0.04f
                    drawRoundRect(
                        color = monoCardFill.shiftLightness(lift),
                        cornerRadius = cr,
                    )
                    drawContent()
                    if (selected) {
                        drawRoundRect(
                            color = selectedBorderColor,
                            cornerRadius = cr,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else if (showOutlines) {
                        drawRoundRect(
                            color = monoBorder,
                            cornerRadius = cr,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                } else {
                    val userBrush = resolvedFill?.toBrush(size)
                    val isFlatFill = resolvedFill is MorpheFill.Solid
                    val lift = hoverProgress * 0.03f
                    drawRoundRect(
                        brush = userBrush ?: Brush.linearGradient(
                            colors = listOf(
                                base.over(CARD_BASE_ALPHA).shiftLightness(lift),
                                mid.over(CARD_MID_ALPHA).shiftLightness(lift),
                                end.over(CARD_END_ALPHA).shiftLightness(lift),
                            ),
                            start = Offset(0f, h),
                            end = Offset(w, 0f),
                        ),
                        cornerRadius = cr,
                    )

                    drawContent()

                    if (selected) {
                        drawRoundRect(
                            color = selectedBorderColor,
                            cornerRadius = cr,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else if (showOutlines) {
                        val borderBrush = if (isFlatFill) {
                            val flatEdge = (if (usesDarkContent) Color.Black else Color.White).copy(alpha = 0.30f)
                            Brush.linearGradient(listOf(flatEdge, flatEdge))
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    mid.copy(alpha = 0.30f),
                                    end.copy(alpha = 0.15f),
                                    Color.White.copy(alpha = 0.20f)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            )
                        }
                        drawRoundRect(
                            brush = borderBrush,
                            cornerRadius = cr,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }
            .hoverable(hoverInteraction)
            .then(if (interactive) Modifier
                .handCursor()
                .clickable(onClick = onClick)
            else Modifier)
    ) {
        CompositionLocalProvider(LocalAppCardColors provides cardColors) {
            content()
        }

        val showCustomiseButton = onCustomise != null && !isMonochrome
        if (onToggleHidden != null || showCustomiseButton) {
            val buttonShape = MorpheTheme.shapes.small
            val buttonFill = if (isMonochrome) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MorpheTheme.colors.primary.onCardGradient()
            }
            val buttonInk = if (isMonochrome) {
                MaterialTheme.colorScheme.onSurface
            } else {
                buttonFill.contrastingForeground()
            }
            val buttonBorder = if (isMonochrome) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                buttonInk.copy(alpha = 0.25f)
            }
            AnimatedVisibility(
                visible = isHovered,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onToggleHidden != null) {
                        val actionLabel = stringResource(
                            if (isHidden) Res.string.home_action_unhide_app
                            else Res.string.home_action_hide_app
                        )
                        MorpheTooltip(text = actionLabel) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(buttonShape)
                                    .background(buttonFill)
                                    .outlineBorder(buttonBorder, buttonShape)
                                    .handCursor()
                                    .clickable(onClick = onToggleHidden),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isHidden) MorpheIcons.Visibility else MorpheIcons.VisibilityOff,
                                    contentDescription = actionLabel,
                                    tint = buttonInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    if (showCustomiseButton) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(buttonShape)
                                .background(buttonFill)
                                .outlineBorder(buttonBorder, buttonShape)
                                .handCursor()
                                .clickable(onClick = onCustomise),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MorpheIcons.Settings,
                                contentDescription = stringResource(Res.string.customize_card_description),
                                tint = buttonInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
