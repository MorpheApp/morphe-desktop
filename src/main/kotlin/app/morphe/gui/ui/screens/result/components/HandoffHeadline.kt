/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheBadgeVariant
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.Res
import app.morphe.morphe_desktop.generated.resources.handoff_step_patched
import kotlin.math.abs
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ImageFilter

private const val POWER_START = 120
private const val POWER_SPREAD = 380
private const val POWER_MILLIS = 1100
private const val POWER_TOTAL = POWER_START + POWER_SPREAD + POWER_MILLIS
private const val FAILING_MILLIS = 3200
private const val HUM_MILLIS = 1100
private val BuzzDelay = 1150.milliseconds
private const val BUZZ_MILLIS = 500
private const val BUZZ_ALPHA = 0.7f
private const val HUM_DIM = 0.72f
private const val CORE_WHITENESS = 0.72f
private const val DEAD_TUBE_ALPHA = 0.16f

/** Moments where a lit tube switches on or off, as fractions of its cycle, starting off. */
private val PowerSwitches = floatArrayOf(0.12f, 0.16f, 0.24f, 0.30f, 0.46f)
private val FailingSwitches = floatArrayOf(0.04f, 0.08f, 0.10f, 0.40f, 0.42f, 0.44f, 0.46f, 0.70f)

private val TubeWidth = 1.4.dp
private val GlowBleed = 48.dp
private val TubeSpacing = 0.015.em

/** Blur radius and strength of each glow layer around a lit tube, from tight to wide. */
private val GlowLayers = listOf(0.75.dp to 1f, 2.5.dp to 1f, 7.dp to 0.85f, 16.dp to 0.55f)

/** How the lit sign behaves after it powers on. */
enum class NeonMood { STEADY, HUM, BUZZ, FAILING }

/** Bolds every occurrence of [parts] in [text], so names stand out in a sentence. */
@Composable
internal fun emphasized(text: String, vararg parts: String?): AnnotatedString {
    val style = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    val keys = parts.filterNotNull().filter { it.isNotBlank() }
    return remember(text, keys, style) {
        buildAnnotatedString {
            append(text)
            keys.forEach { part ->
                var at = text.indexOf(part)
                while (at >= 0) {
                    addStyle(style, at, at + part.length)
                    at = text.indexOf(part, at + part.length)
                }
            }
        }
    }
}

/** Parsed headline text plus the optional character range rendered as a neon tube. */
internal data class NeonHeadlineParts(
    val text: String,
    val accentRange: IntRange? = null,
)

/** Splits a localized headline template with `**...**` neon markers into plain text and accent span. */
internal fun parseNeonHeadline(raw: String): NeonHeadlineParts {
    val open = raw.indexOf("**")
    val close = if (open >= 0) raw.indexOf("**", startIndex = open + 2) else -1
    if (open < 0 || close < 0) {
        return NeonHeadlineParts(text = raw.replace("**", ""), accentRange = null)
    }
    val before = raw.substring(0, open)
    val inside = raw.substring(open + 2, close)
    val after = raw.substring(close + 2)
    val plain = before + inside + after
    if (inside.isEmpty()) {
        return NeonHeadlineParts(text = plain, accentRange = null)
    }
    return NeonHeadlineParts(text = plain, accentRange = open until (open + inside.length))
}

/**
 * The top of the handoff: "✓ Step 1 · Patched → [tag]", then a full localized [headline] whose
 * `**...**` segment glows as a neon tube outline that flickers on whenever it changes, and a [lede]
 * under it.
 */
@Composable
internal fun HandoffHeadline(
    tag: String?,
    tagTone: MorpheBadgeTone = MorpheBadgeTone.Neutral,
    meta: String?,
    headline: String,
    accentTone: MorpheBadgeTone,
    mood: NeonMood,
    lede: AnnotatedString,
    compact: Boolean,
    modifier: Modifier = Modifier,
    stepOneText: String? = null,
    stepOneTone: MorpheBadgeTone = MorpheBadgeTone.Success,
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MorpheBadge(
                text = stepOneText ?: stringResource(Res.string.handoff_step_patched),
                tone = stepOneTone,
                variant = MorpheBadgeVariant.OUTLINED,
            )
            if (tag != null) {
                Text(
                    text = "→",
                    style = MorpheTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                AnimatedContent(
                    targetState = tag to tagTone,
                    transitionSpec = { fadeIn(MorpheMotion.mediumTween()) togetherWith fadeOut(MorpheMotion.fastTween()) },
                ) { [text, tone] ->
                    MorpheBadge(
                        text = text,
                        tone = tone,
                        variant = MorpheBadgeVariant.OUTLINED,
                    )
                }
            }
            if (meta != null) {
                Text(
                    text = "· $meta",
                    style = MorpheTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val parts = remember(headline) { parseNeonHeadline(headline) }
        NeonHeadline(
            parts = parts,
            tube = accentTone.content,
            mood = mood,
            compact = compact,
        )
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = lede,
            transitionSpec = { fadeIn(MorpheMotion.revealTween(MorpheMotion.DURATION_REVEAL_SHORT)) togetherWith fadeOut(MorpheMotion.fastTween()) },
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = if (compact) 14.5.sp else 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * [parts] with its `accentRange` drawn as a lit neon tube: a clean outline traced around each
 * letter's shape, glowing in [tube]. Each letter flickers on in turn when the highlighted span
 * changes, over an unlit tube that stays visible underneath.
 */
@Composable
private fun NeonHeadline(
    parts: NeonHeadlineParts,
    tube: Color,
    mood: NeonMood,
    compact: Boolean,
) {
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val style = MaterialTheme.typography.displayLarge.copy(
        fontSize = if (compact) 42.sp else 64.sp,
        lineHeight = if (compact) 44.sp else 62.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.04).em,
        color = MaterialTheme.colorScheme.onSurface,
    )
    val text = parts.text
    val range = parts.accentRange
    if (range == null || range.isEmpty()) {
        Text(text = text, style = style, modifier = Modifier.semantics { heading() })
        return
    }
    val start = range.first
    val end = range.last + 1
    val accent = text.substring(start, end)
    val core = lerp(tube, Color.White, CORE_WHITENESS)
    val dead = MaterialTheme.colorScheme.onSurface.copy(alpha = DEAD_TUBE_ALPHA)
    val failingAt = if (mood == NeonMood.FAILING) accent.indexOfLast { it.isLetter() }.let { if (it > 0) it - 1 else it } else -1

    val power = remember { Animatable(POWER_TOTAL.toFloat()) }
    val fade = remember { Animatable(1f) }
    val buzz = remember { Animatable(0f) }
    LaunchedEffect(accent) {
        if (reducedMotion) {
            fade.snapTo(0f)
            fade.animateTo(1f, MorpheMotion.revealTween())
        } else {
            power.snapTo(0f)
            power.animateTo(POWER_TOTAL.toFloat(), tween(POWER_TOTAL, easing = LinearEasing))
        }
    }
    LaunchedEffect(accent, mood) {
        if (mood != NeonMood.BUZZ || reducedMotion) return@LaunchedEffect
        delay(BuzzDelay)
        buzz.snapTo(BUZZ_ALPHA)
        buzz.animateTo(0f, tween(BUZZ_MILLIS))
    }
    val transition = rememberInfiniteTransition()
    val failing = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(FAILING_MILLIS, easing = LinearEasing)))
    val hum = transition.animateFloat(1f, HUM_DIM, infiniteRepeatable(tween(HUM_MILLIS), RepeatMode.Reverse))

    val lit by remember(accent, failingAt, reducedMotion) {
        derivedStateOf {
            List(accent.length) { i ->
                val powered = reducedMotion || switchedOn(PowerSwitches, (power.value - letterDelay(i)) / POWER_MILLIS)
                if (i == failingAt && !reducedMotion && power.value >= POWER_TOTAL) switchedOn(FailingSwitches, failing.value) else powered
            }
        }
    }

    val hidden = SpanStyle(color = Color.Transparent)
    val spaced = SpanStyle(letterSpacing = TubeSpacing)
    val base = remember(text, start, end) {
        buildAnnotatedString {
            append(text)
            addStyle(spaced.merge(hidden), start, end)
        }
    }
    val unlit = remember(text, start, end, dead) {
        buildAnnotatedString {
            append(text)
            if (start > 0) addStyle(hidden, 0, start)
            addStyle(spaced.merge(SpanStyle(color = dead)), start, end)
            if (end < text.length) addStyle(hidden, end, text.length)
        }
    }
    val lighted = remember(text, start, end, core, lit) {
        buildAnnotatedString {
            append(text)
            if (start > 0) addStyle(hidden, 0, start)
            addStyle(spaced.merge(hidden), start, end)
            if (end < text.length) addStyle(hidden, end, text.length)
            lit.forEachIndexed { i, on -> if (on) addStyle(SpanStyle(color = core), start + i, start + i + 1) }
        }
    }
    val outline = remember(density) { tubeOutline(with(density) { TubeWidth.toPx() }) }
    val glow = remember(density, tube) {
        GlowLayers.fold(outline) { inner, [radius, strength] ->
            val sigma = with(density) { radius.toPx() }
            ImageFilter.makeDropShadow(0f, 0f, sigma, sigma, tube.copy(alpha = strength).toArgb(), inner, null)
        }
    }
    val outlineEffect = remember(outline) { outline.asComposeRenderEffect() }
    val glowEffect = remember(glow) { glow.asComposeRenderEffect() }

    Box(modifier = Modifier.semantics { heading() }.graphicsLayer { alpha = fade.value }) {
        Text(text = base, style = style)
        Text(
            text = unlit,
            style = style,
            modifier = Modifier.matchParentSize().bleed().graphicsLayer { renderEffect = outlineEffect }.padding(GlowBleed),
        )
        Text(
            text = lighted,
            style = style,
            modifier = Modifier.matchParentSize().bleed().graphicsLayer {
                renderEffect = glowEffect
                alpha = if (mood == NeonMood.HUM && !reducedMotion) hum.value else 1f
            }.padding(GlowBleed),
        )
        if (mood == NeonMood.BUZZ) {
            Text(
                text = lighted,
                style = style,
                modifier = Modifier.matchParentSize().bleed().graphicsLayer {
                    renderEffect = glowEffect
                    alpha = buzz.value
                }.padding(GlowBleed),
            )
        }
    }
}

/** A ring traced around the outside of whatever is drawn: grow it by [width], then cut the original out. */
private fun tubeOutline(width: Float): ImageFilter =
    ImageFilter.makeBlend(BlendMode.SRC_OUT, null, ImageFilter.makeDilate(width, width, null, null), null)

private fun letterDelay(index: Int): Float {
    val noise = abs(sin((index + 1) * 12.9898) * 43758.5453) % 1.0
    return POWER_START + (noise * POWER_SPREAD).toFloat()
}

private fun switchedOn(switches: FloatArray, at: Float): Boolean =
    at >= 0f && switches.count { at >= it } % 2 == 1

/** Lets the content draw [GlowBleed] past its bounds on every side without taking up the extra space. */
private fun Modifier.bleed(): Modifier = layout { measurable, constraints ->
    val px = GlowBleed.roundToPx()
    val placeable = measurable.measure(constraints.offset(px * 2, px * 2))
    layout(placeable.width - px * 2, placeable.height - px * 2) { placeable.place(-px, -px) }
}
