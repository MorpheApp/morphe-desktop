/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme.backgrounds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val MAX_ROCKETS = 6
private const val SPARKS_PER_BURST = 64
private const val MAX_SPARKS = SPARKS_PER_BURST * 10

// Skip motion streaks below this speed (shorter than the spark dot).
private const val STREAK_MIN_SPEED = 0.08f

// Burst flash duration in seconds.
private const val FLASH_DURATION = 0.3f

// Physics constants in min(width, height) units so proportions hold across aspect ratios.
private const val ROCKET_GRAVITY = 0.9f
private const val SPARK_GRAVITY = 0.24f
private const val SPARK_DRAG = 1.3f

@Composable
fun FireworksBackground(
    modifier: Modifier = Modifier,
    enableParallax: Boolean = true,
    speedMultiplier: Float = 1f,
    patchingCompleted: Boolean = false,
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = if (isDarkTheme) {
        listOf(Color(0xFFFFD54F), Color(0xFFFF6E6E), Color(0xFF64FFDA), Color(0xFFB388FF), Color(0xFF82B1FF), Color.White)
    } else {
        listOf(Color(0xFFE0A000), Color(0xFFD32F2F), Color(0xFF00897B), Color(0xFF7B1FA2), Color(0xFF1E63D6), Color(0xFF455A64))
    }
    val rocketColor = if (isDarkTheme) Color(0xFFFFF3D6) else Color(0xFF6D4C41)

    (val tiltXState = tiltX, val tiltYState = tiltY) = LocalParallaxState.current
    val finale = rememberBurstProgress(
        patchingCompleted = patchingCompleted,
        durationUpMillis = 300,
        durationDownMillis = 2500,
    )

    // FireworksShow mutates in place; step triggers Canvas redraws.
    val show = remember { FireworksShow(palette.size) }
    val flashGlows = remember(palette) {
        palette.map { unitRadialGlow(0f to it.copy(alpha = 0.35f), 1f to Color.Transparent) }
    }
    val step = remember { mutableIntStateOf(0) }

    BackgroundStepEffect(speedMultiplier) { scaledMs ->
        show.advance(scaledMs / 1000f, finale = finale.value > 0.05f)
        step.intValue++
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Invalidate draw on each step.
        step.intValue
        val unit = min(size.width, size.height)
        if (unit <= 0f) return@Canvas
        show.aspectX = size.width / unit
        show.aspectY = size.height / unit
        val tiltX = if (enableParallax) tiltXState.value * density else 0f
        val tiltY = if (enableParallax) tiltYState.value * density else 0f
        val sparkRadius = 2.2f * density

        for (i in 0 until MAX_ROCKETS) {
            if (!show.rocketAlive[i]) continue
            val parallax = show.rocketDepth[i] * 6f
            val head = Offset(show.rocketX[i] * unit + tiltX * parallax, show.rocketY[i] * unit + tiltY * parallax)
            val trail = (-show.rocketVy[i] * 0.06f).coerceAtLeast(0f) * unit
            drawLine(
                color = rocketColor,
                start = head,
                end = Offset(head.x, head.y + trail),
                strokeWidth = sparkRadius,
                cap = StrokeCap.Round,
                alpha = 0.6f,
            )
            drawCircle(rocketColor, radius = sparkRadius * 1.1f, center = head, alpha = 0.9f)
        }

        for (i in 0 until MAX_ROCKETS) {
            val flash = show.flashLeft[i] / FLASH_DURATION
            if (flash <= 0f) continue
            val parallax = show.flashDepth[i] * 6f
            val center = Offset(show.flashX[i] * unit + tiltX * parallax, show.flashY[i] * unit + tiltY * parallax)
            val radius = unit * 0.2f * (1.4f - flash * 0.4f)
            drawRadialGlow(flashGlows[show.flashColor[i]], center, radius, alpha = flash)
        }

        for (i in 0 until MAX_SPARKS) {
            val life = show.sparkLife[i]
            if (life <= 0f) continue
            val fade = (life / show.sparkMaxLife[i]).pow(1.3f)
            val crackle = if (fade < 0.35f) 0.55f + 0.45f * sin(life * 60f + i) else 1f
            val alpha = (fade * crackle).coerceIn(0f, 1f)
            if (alpha < 0.02f) continue

            val parallax = show.sparkDepth[i] * 6f
            val x = show.sparkX[i] * unit + tiltX * parallax
            val y = show.sparkY[i] * unit + tiltY * parallax
            val color = palette[show.sparkColor[i]]
            val radius = sparkRadius * (0.6f + 0.6f * show.sparkDepth[i])

            val vx = show.sparkVx[i]
            val vy = show.sparkVy[i]
            if (vx * vx + vy * vy > STREAK_MIN_SPEED * STREAK_MIN_SPEED) {
                val tail = Offset(x - vx * 0.05f * unit, y - vy * 0.05f * unit)
                drawLine(color, tail, Offset(x, y), strokeWidth = radius * 1.2f, cap = StrokeCap.Round, alpha = alpha * 0.6f)
            }
            drawCircle(color, radius = radius, center = Offset(x, y), alpha = alpha)
        }
    }
}

/** Flat reusable arrays for zero-allocation stepping/drawing; coordinates are in min(width, height) units. */
private class FireworksShow(private val colorCount: Int) {
    var aspectX = 1.6f
    var aspectY = 1f

    val rocketAlive = BooleanArray(MAX_ROCKETS)
    val rocketX = FloatArray(MAX_ROCKETS)
    val rocketY = FloatArray(MAX_ROCKETS)
    val rocketVy = FloatArray(MAX_ROCKETS)
    val rocketDepth = FloatArray(MAX_ROCKETS)
    private val rocketColor = IntArray(MAX_ROCKETS)

    val sparkX = FloatArray(MAX_SPARKS)
    val sparkY = FloatArray(MAX_SPARKS)
    val sparkVx = FloatArray(MAX_SPARKS)
    val sparkVy = FloatArray(MAX_SPARKS)
    val sparkLife = FloatArray(MAX_SPARKS)
    val sparkMaxLife = FloatArray(MAX_SPARKS)
    val sparkDepth = FloatArray(MAX_SPARKS)
    val sparkColor = IntArray(MAX_SPARKS)

    val flashLeft = FloatArray(MAX_ROCKETS)
    val flashX = FloatArray(MAX_ROCKETS)
    val flashY = FloatArray(MAX_ROCKETS)
    val flashDepth = FloatArray(MAX_ROCKETS)
    val flashColor = IntArray(MAX_ROCKETS)

    private var sparkCursor = 0
    private var nextLaunchIn = 0.4f

    fun advance(dt: Float, finale: Boolean) {
        if (dt <= 0f) return

        nextLaunchIn -= dt
        if (nextLaunchIn <= 0f) {
            launch()
            nextLaunchIn = if (finale) 0.12f + Random.nextFloat() * 0.1f else 0.6f + Random.nextFloat() * 0.7f
        }

        for (i in 0 until MAX_ROCKETS) {
            if (flashLeft[i] > 0f) flashLeft[i] -= dt
            if (!rocketAlive[i]) continue
            rocketVy[i] += ROCKET_GRAVITY * dt
            rocketY[i] += rocketVy[i] * dt
            if (rocketVy[i] >= 0f) {
                rocketAlive[i] = false
                burst(rocketX[i], rocketY[i], rocketDepth[i], rocketColor[i])
                flashLeft[i] = FLASH_DURATION
                flashX[i] = rocketX[i]
                flashY[i] = rocketY[i]
                flashDepth[i] = rocketDepth[i]
                flashColor[i] = rocketColor[i]
            }
        }

        val drag = (1f - SPARK_DRAG * dt).coerceAtLeast(0f)
        for (i in 0 until MAX_SPARKS) {
            if (sparkLife[i] <= 0f) continue
            sparkLife[i] -= dt
            sparkVx[i] *= drag
            sparkVy[i] = sparkVy[i] * drag + SPARK_GRAVITY * dt
            sparkX[i] += sparkVx[i] * dt
            sparkY[i] += sparkVy[i] * dt
        }
    }

    private fun launch() {
        val slot = (0 until MAX_ROCKETS).firstOrNull { !rocketAlive[it] } ?: return
        val startY = aspectY + 0.02f
        val peakY = aspectY * (0.12f + Random.nextFloat() * 0.33f)
        rocketAlive[slot] = true
        rocketX[slot] = aspectX * (0.12f + Random.nextFloat() * 0.76f)
        rocketY[slot] = startY
        rocketVy[slot] = -sqrt(2f * ROCKET_GRAVITY * (startY - peakY))
        rocketDepth[slot] = 0.4f + Random.nextFloat() * 0.6f
        rocketColor[slot] = Random.nextInt(colorCount)
    }

    private fun burst(x: Float, y: Float, depth: Float, color: Int) {
        val speed = (0.42f + Random.nextFloat() * 0.18f) * (0.7f + depth * 0.5f)
        val accent = if (Random.nextFloat() < 0.35f) Random.nextInt(colorCount) else color
        repeat(SPARKS_PER_BURST) { n ->
            val i = sparkCursor
            sparkCursor = (sparkCursor + 1) % MAX_SPARKS
            val angle = (n + Random.nextFloat() * 0.6f) / SPARKS_PER_BURST * TWO_PI
            val sparkSpeed = speed * (0.3f + 0.75f * sqrt(Random.nextFloat()))
            sparkX[i] = x
            sparkY[i] = y
            sparkVx[i] = cos(angle) * sparkSpeed
            sparkVy[i] = sin(angle) * sparkSpeed
            sparkMaxLife[i] = 1.3f + Random.nextFloat() * 0.7f
            sparkLife[i] = sparkMaxLife[i]
            sparkDepth[i] = depth
            sparkColor[i] = if (n % 3 == 0) accent else color
        }
    }
}
