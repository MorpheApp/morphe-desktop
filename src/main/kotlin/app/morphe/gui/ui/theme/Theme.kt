/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object MorpheColors {
    val Blue = Color(0xFF3B7BF7)
    val Teal = Color(0xFF00D1B2)
}

val THEME_PRESET_COLORS = listOf(
    Color(0xFF6750A4),
    Color(0xFF386641),
    Color(0xFF0061A4),
    Color(0xFF8E24AA),
    Color(0xFFEF6C00),
    Color(0xFF00897B),
    Color(0xFFD81B60),
    Color(0xFF5C6BC0),
    Color(0xFF43A047),
    Color(0xFF1DE9B6),
    Color(0xFFFFC400),
    Color(0xFF00B8D4),
    Color(0xFFD32F2F),
    Color(0xFFAFB42B),
    Color(0xFF795548),
    Color(0xFF546E7A)
)

/** Per-theme accent colors. */
data class MorpheAccentColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color = Color(0xFF5C6BC0),
    val warning: Color = Color(0xFFFF9800),
    val danger: Color = Color(0xFFE0504D),
    val success: Color = Color(0xFF43A047),
) {
    val error: Color get() = danger
}

val LocalMorpheAccents = compositionLocalOf { MorpheAccentColors(MorpheColors.Blue, MorpheColors.Teal) }

private val DarkAccents = MorpheAccentColors(
    primary = Color(0xFFA4C9FF),
    secondary = Color(0xFF9CCC65),
    tertiary = Color(0xFFD9BDE3),
    warning = Color(0xFFE0A030),
    danger = Color(0xFFE0504D),
    success = Color(0xFF9CCC65),
)

private val LightAccents = MorpheAccentColors(
    primary = Color(0xFF005FAC),
    secondary = Color(0xFF386A20),
    tertiary = Color(0xFF6D5677),
    warning = Color(0xFFB26A00),
    danger = Color(0xFFE0504D),
    success = Color(0xFF386A20),
)

/** Defines corner radius style for the current theme. */
data class MorpheCornerStyle(
    val extraSmall: Dp = 2.dp,
    val small: Dp = 2.dp,
    val medium: Dp = 2.dp,
    val large: Dp = 2.dp,
    val isSharp: Boolean = false,
)

val LocalMorpheCorners = compositionLocalOf { MorpheCornerStyle() }

/** Pre-allocated shapes mapped to the current [MorpheCornerStyle]. */
data class MorpheShapes(
    val extraSmall: RoundedCornerShape,
    val small: RoundedCornerShape,
    val medium: RoundedCornerShape,
    val large: RoundedCornerShape,
    val extraSmallDp: Dp = 2.dp,
    val smallDp: Dp = 2.dp,
    val mediumDp: Dp = 2.dp,
    val largeDp: Dp = 2.dp,
) {
    constructor(corners: MorpheCornerStyle) : this(
        extraSmall = RoundedCornerShape(corners.extraSmall),
        small = RoundedCornerShape(corners.small),
        medium = RoundedCornerShape(corners.medium),
        large = RoundedCornerShape(corners.large),
        extraSmallDp = corners.extraSmall,
        smallDp = corners.small,
        mediumDp = corners.medium,
        largeDp = corners.large,
    )
}

val LocalMorpheShapes = compositionLocalOf { MorpheShapes(MorpheCornerStyle()) }

/** Canonical control sizing across the application. */
data class MorpheDimens(
    val actionHeight: Dp = 42.dp,
    val controlHeight: Dp = 36.dp,
    val chipHeight: Dp = 34.dp,
    val badgeHeight: Dp = 24.dp,
    val iconSmall: Dp = 12.dp,
    val iconMedium: Dp = 14.dp,
    val iconStandard: Dp = 16.dp,
    val iconLarge: Dp = 20.dp,
    val iconInControl: Dp = 14.dp,
    val controlHorizontalPadding: Dp = 12.dp,
    val dialogPadding: PaddingValues = PaddingValues(20.dp),
)

val LocalMorpheDimens = compositionLocalOf { MorpheDimens() }

/** Standard semantic alpha values across hover, active, border, and disabled states. */
data class MorpheAlphas(
    val hover: Float = 0.08f,
    val active: Float = 0.16f,
    val borderDefault: Float = 0.35f,
    val borderMuted: Float = 0.18f,
    val borderFocus: Float = 0.60f,
    val disabled: Float = 0.38f,
    val secondaryText: Float = 0.60f,
    val tertiaryText: Float = 0.45f,
    val hintText: Float = 0.40f,
)

val LocalMorpheAlphas = compositionLocalOf { MorpheAlphas() }

val LocalMorpheOutlines = compositionLocalOf { true }
val LocalMorpheMonochrome = compositionLocalOf { false }

/** Design system accessors for typography, colors, shapes, dimensions, alphas, and outlines. */
object MorpheTheme {
    val typography: MorpheTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheTypography.current

    val colors: MorpheAccentColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheAccents.current

    val shapes: MorpheShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheShapes.current

    val corners: MorpheCornerStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheCorners.current

    val dimens: MorpheDimens
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheDimens.current

    val alphas: MorpheAlphas
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheAlphas.current

    val outlines: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheOutlines.current

    val isMonochrome: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalMorpheMonochrome.current
}

/** Panel background fill color. */
val panelFill: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)

val cardFill: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow

/** Background scrim color for screens with dense text content. */
val screenScrim: Color
    @Composable get() = MaterialTheme.colorScheme.background.copy(alpha = SCREEN_SCRIM_ALPHA)

private const val SCREEN_SCRIM_ALPHA = 0.72f

private val SharpCorners = MorpheCornerStyle(extraSmall = 2.dp, small = 2.dp, medium = 2.dp, large = 2.dp, isSharp = true)

private val RoundedCorners = MorpheCornerStyle(extraSmall = 4.dp, small = 8.dp, medium = 12.dp, large = 16.dp, isSharp = false)

private val MorpheDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA4C9FF),
    onPrimary = Color(0xFF00315D),
    primaryContainer = Color(0xFF004884),
    onPrimaryContainer = Color(0xFFD4E3FF),
    secondary = Color(0xFFBCC7DB),
    onSecondary = Color(0xFF263141),
    secondaryContainer = Color(0xFF3D4758),
    onSecondaryContainer = Color(0xFFD8E3F8),
    tertiary = Color(0xFFD9BDE3),
    onTertiary = Color(0xFF3D2946),
    tertiaryContainer = Color(0xFF543F5E),
    onTertiaryContainer = Color(0xFFF6D9FF),
    background = Color(0xFF1A1C1E),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF1A1C1E),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C6CF),
    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0F1113),
    surfaceContainerLow = Color(0xFF1A1C1E),
    surfaceContainer = Color(0xFF1E2023),
    surfaceContainerHigh = Color(0xFF282A2D),
    surfaceContainerHighest = Color(0xFF333538),
    surfaceDim = Color(0xFF121416),
    surfaceBright = Color(0xFF38393C),
)

private val MorpheAmoledColorScheme = MorpheDarkColorScheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color.Black,
    onSurfaceVariant = Color(0xFFB0B0B0),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0B),
    surfaceContainer = Color(0xFF0F1011),
    surfaceContainerHigh = Color(0xFF18191B),
    surfaceContainerHighest = Color(0xFF222325),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A2B2D),
)

private val MorpheLightColorScheme = lightColorScheme(
    primary = Color(0xFF005FAC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4E3FF),
    onPrimaryContainer = Color(0xFF001C39),
    secondary = Color(0xFF545F71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E3F8),
    onSecondaryContainer = Color(0xFF111C2B),
    tertiary = Color(0xFF6D5677),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6D9FF),
    onTertiaryContainer = Color(0xFF271430),
    background = Color(0xFFFDFCFF),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFDFCFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFDFE2EB),
    onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C6CF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FB),
    surfaceContainer = Color(0xFFF1F2F6),
    surfaceContainerHigh = Color(0xFFEBECF0),
    surfaceContainerHighest = Color(0xFFE5E6EA),
    surfaceDim = Color(0xFFDADBDF),
    surfaceBright = Color(0xFFFDFCFF),
)

private val MonochromeDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC8CED8),
    onPrimary = Color(0xFF29313A),
    primaryContainer = Color(0xFF3E4650),
    onPrimaryContainer = Color(0xFFE3E8EF),
    secondary = Color(0xFFC4C9D8),
    onSecondary = Color(0xFF2D323D),
    secondaryContainer = Color(0xFF434956),
    onSecondaryContainer = Color(0xFFE0E5F2),
    tertiary = Color(0xFFC8CBD3),
    onTertiary = Color(0xFF2F3138),
    tertiaryContainer = Color(0xFF464852),
    onTertiaryContainer = Color(0xFFE5E7EF),
    background = Color(0xFF0B0C10),
    onBackground = Color(0xFFE4E6EC),
    surface = Color(0xFF131418),
    onSurface = Color(0xFFE4E6EC),
    surfaceVariant = Color(0xFF444852),
    onSurfaceVariant = Color(0xFFC5C9D2),
    outline = Color(0xFF8E929C),
    outlineVariant = Color(0xFF43474E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0B0C10),
    surfaceContainerLow = Color(0xFF131418),
    surfaceContainer = Color(0xFF17181C),
    surfaceContainerHigh = Color(0xFF202126),
    surfaceContainerHighest = Color(0xFF2A2B30),
    surfaceDim = Color(0xFF0B0C10),
    surfaceBright = Color(0xFF303136),
)

private val MonochromeAmoledColorScheme = MonochromeDarkColorScheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color.Black,
    onSurfaceVariant = Color(0xFFB0B0B0),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF0F0F10),
    surfaceContainerHigh = Color(0xFF18181A),
    surfaceContainerHighest = Color(0xFF222224),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A2A2C),
)

private val MonochromeLightColorScheme = lightColorScheme(
    primary = Color(0xFF565E68),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE3EA),
    onPrimaryContainer = Color(0xFF141B22),
    secondary = Color(0xFF5B6170),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E4EA),
    onSecondaryContainer = Color(0xFF181D28),
    tertiary = Color(0xFF60616A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4E5EC),
    onTertiaryContainer = Color(0xFF1B1D24),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF191B20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191B20),
    surfaceVariant = Color(0xFFE7EAF1),
    onSurfaceVariant = Color(0xFF444852),
    outline = Color(0xFF747984),
    outlineVariant = Color(0xFFC3C6CF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFBFD),
    surfaceContainer = Color(0xFFF4F5F9),
    surfaceContainerHigh = Color(0xFFEEEFF4),
    surfaceContainerHighest = Color(0xFFE8E9EF),
    surfaceDim = Color(0xFFDCDDE3),
    surfaceBright = Color(0xFFFFFFFF),
)

private val MonochromeDarkAccents = MorpheAccentColors(
    primary = Color(0xFFC8CED8),
    secondary = Color(0xFFC4C9D8),
    tertiary = Color(0xFFC8CBD3),
    warning = Color(0xFFE0A030),
    danger = Color(0xFFE0504D),
    success = Color(0xFF9CCC65),
)

private val MonochromeLightAccents = MorpheAccentColors(
    primary = Color(0xFF565E68),
    secondary = Color(0xFF5B6170),
    tertiary = Color(0xFF60616A),
    warning = Color(0xFFB26A00),
    danger = Color(0xFFE0504D),
    success = Color(0xFF386A20),
)

enum class ThemeStyle {
    MORPHE,
    MONOCHROME;
}

enum class ThemePreference {
    LIGHT,
    DARK,
    AMOLED,
    SYSTEM;

    /** Returns true if this preference uses a dark color scheme. */
    fun isDark(): Boolean = when (this) {
        DARK, AMOLED -> true
        LIGHT -> false
        SYSTEM -> false
    }
}

@Composable
@ReadOnlyComposable
fun baseColorScheme(themePreference: ThemePreference, themeStyle: ThemeStyle): ColorScheme =
    when (themeStyle) {
        ThemeStyle.MONOCHROME -> when (themePreference) {
            ThemePreference.DARK -> MonochromeDarkColorScheme
            ThemePreference.AMOLED -> MonochromeAmoledColorScheme
            ThemePreference.LIGHT -> MonochromeLightColorScheme
            ThemePreference.SYSTEM -> {
                if (isSystemInDarkTheme()) MonochromeDarkColorScheme else MonochromeLightColorScheme
            }
        }
        ThemeStyle.MORPHE -> when (themePreference) {
            ThemePreference.DARK -> MorpheDarkColorScheme
            ThemePreference.AMOLED -> MorpheAmoledColorScheme
            ThemePreference.LIGHT -> MorpheLightColorScheme
            ThemePreference.SYSTEM -> {
                if (isSystemInDarkTheme()) MorpheDarkColorScheme else MorpheLightColorScheme
            }
        }
    }

@Composable
fun MorpheTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    themeStyle: ThemeStyle = ThemeStyle.MORPHE,
    customAccentColorArgb: Int? = null,
    useSharpCorners: Boolean = false,
    useOutlines: Boolean = true,
    content: @Composable () -> Unit
) {
    val baseColorScheme = baseColorScheme(themePreference, themeStyle)

    val customPrimary = customAccentColorArgb?.let { Color(it) }

    val colorScheme = if (customPrimary != null) {
        val isDark = baseColorScheme.background.luminance() < 0.5f
        val secondary = customPrimary.shiftLightness(if (isDark) 0.15f else -0.15f)
        val tertiary = customPrimary.shiftLightness(if (isDark) -0.10f else 0.10f)
        val primaryContainer = customPrimary.shiftLightness(if (isDark) 0.25f else -0.25f)
        val secondaryContainer = customPrimary.shiftLightness(if (isDark) 0.35f else -0.35f)
        
        baseColorScheme.copy(
            primary = customPrimary,
            onPrimary = customPrimary.contrastingForeground(),
            secondary = secondary,
            onSecondary = secondary.contrastingForeground(),
            tertiary = tertiary,
            onTertiary = tertiary.contrastingForeground(),
            primaryContainer = primaryContainer,
            onPrimaryContainer = primaryContainer.contrastingForeground(),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = secondaryContainer.contrastingForeground(),
            surfaceTint = customPrimary
        )
    } else {
        baseColorScheme
    }

    val corners = if (useSharpCorners) SharpCorners else RoundedCorners
    val font = Roboto
    val monoFont = RobotoMono
    val baseAccents = when (themeStyle) {
        ThemeStyle.MONOCHROME -> when (themePreference) {
            ThemePreference.DARK, ThemePreference.AMOLED -> MonochromeDarkAccents
            ThemePreference.LIGHT -> MonochromeLightAccents
            ThemePreference.SYSTEM -> if (isSystemInDarkTheme()) MonochromeDarkAccents else MonochromeLightAccents
        }
        ThemeStyle.MORPHE -> when (themePreference) {
            ThemePreference.DARK, ThemePreference.AMOLED -> DarkAccents
            ThemePreference.LIGHT -> LightAccents
            ThemePreference.SYSTEM -> if (isSystemInDarkTheme()) DarkAccents else LightAccents
        }
    }

    val accents = if (customPrimary != null) {
        val isDark = baseColorScheme.background.luminance() < 0.5f
        val secondary = customPrimary.shiftLightness(if (isDark) 0.15f else -0.15f)
        val tertiary = customPrimary.shiftLightness(if (isDark) -0.10f else 0.10f)
        baseAccents.copy(
            primary = customPrimary,
            secondary = secondary,
            tertiary = tertiary
        )
    } else {
        baseAccents
    }

    val shapes = MorpheShapes(corners)
    val typography = morpheTypography(font = font, monoFont = monoFont)

    CompositionLocalProvider(
        LocalMorpheCorners provides corners,
        LocalMorpheShapes provides shapes,
        LocalMorpheFont provides font,
        LocalMorpheMono provides monoFont,
        LocalMorpheAccents provides accents,
        LocalMorpheDimens provides MorpheDimens(),
        LocalMorpheAlphas provides MorpheAlphas(),
        LocalMorpheOutlines provides useOutlines,
        LocalMorpheMonochrome provides (themeStyle == ThemeStyle.MONOCHROME),
        LocalMorpheTypography provides typography,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = typography.material,
        ) {
            ProvideTextStyle(typography.bodyMedium) {
                content()
            }
        }
    }
}

/** Returns a [BorderStroke] when [enabled] is true, or `null` when outlines are disabled. */
@Composable
@ReadOnlyComposable
fun outlineStroke(
    color: Color,
    width: Dp = 1.dp,
    enabled: Boolean = MorpheTheme.outlines,
): BorderStroke? = if (enabled) BorderStroke(width, color) else null

/** Applies a thin outline border when [enabled] is true, leaving the modifier unchanged otherwise. */
@Composable
fun Modifier.outlineBorder(
    color: Color,
    shape: Shape = MorpheTheme.shapes.small,
    width: Dp = 1.dp,
    enabled: Boolean = MorpheTheme.outlines,
): Modifier = if (enabled) border(width, color, shape) else this

fun Color.shiftLightness(delta: Float): Color {
    val hsl = FloatArray(3)
    colorToHSL(this, hsl)
    hsl[2] = (hsl[2] + delta).coerceIn(0f, 1f)
    return hslToColor(hsl)
}

fun Color.contrastingForeground(): Color {
    return if (this.luminance() > 0.5f) Color.Black else Color.White
}

internal fun colorToHSL(color: Color, hsl: FloatArray) {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    var h = 0f
    var s = 0f
    val l = (max + min) / 2f
    if (max != min) {
        val d = max - min
        s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
        h = when (max) {
            r -> (g - b) / d + (if (g < b) 6f else 0f)
            g -> (b - r) / d + 2f
            b -> (r - g) / d + 4f
            else -> 0f
        }
        h /= 6f
    }
    hsl[0] = h * 360f
    hsl[1] = s
    hsl[2] = l
}

private fun hslToColor(hsl: FloatArray): Color {
    val h = hsl[0] / 360f
    val s = hsl[1]
    val l = hsl[2]
    var r = l
    var g = l
    var b = l
    if (s != 0f) {
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        r = hueToRGB(p, q, h + 1f / 3f)
        g = hueToRGB(p, q, h)
        b = hueToRGB(p, q, h - 1f / 3f)
    }
    return Color(r, g, b)
}

private fun hueToRGB(p: Float, q: Float, t: Float): Float {
    var t0 = t
    if (t0 < 0f) t0 += 1f
    if (t0 > 1f) t0 -= 1f
    if (t0 < 1f / 6f) return p + (q - p) * 6f * t0
    if (t0 < 1f / 2f) return q
    if (t0 < 2f / 3f) return p + (q - p) * (2f / 3f - t0) * 6f
    return p
}
