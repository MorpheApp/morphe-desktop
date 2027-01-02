/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme.backgrounds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Integer cycle counts per motion keep clock wraps seamless.
private const val HALLOWEEN_CYCLE_MS = 120000f

@Composable
fun HalloweenBackground(
    modifier: Modifier = Modifier,
    enableParallax: Boolean = true,
    speedMultiplier: Float = 1f,
    patchingCompleted: Boolean = false,
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val batColor = if (isDarkTheme) Color(0xFF9C7FC4) else Color(0xFF3B2A4F)
    val moonColor = if (isDarkTheme) Color(0xFFFFCC80) else Color(0xFFFFA726)
    val moonAlpha = if (isDarkTheme) 0.5f else 0.4f
    val lanternAlpha = if (isDarkTheme) 0.35f else 0.3f

    (val tiltXState = tiltX, val tiltYState = tiltY) = LocalParallaxState.current

    // Back-to-front order so nearer bats draw on top.
    val bats = remember {
        List(12) {
            val depth = Random.nextFloat()
            BatData(
                startProgress = Random.nextFloat(),
                // Far bats cross slower, which sells the depth.
                crossings = 6 + (depth * 6).toInt(),
                leftward = Random.nextBoolean(),
                baseY = 0.08f + Random.nextFloat() * 0.6f,
                bobs = 20 + Random.nextInt(20),
                bobAmplitude = 0.01f + Random.nextFloat() * 0.02f,
                bobPhase = Random.nextFloat() * TWO_PI,
                flaps = 420 + Random.nextInt(180),
                flapPhase = Random.nextFloat() * TWO_PI,
                depth = depth,
            )
        }.sortedBy { it.depth }
    }

    val lanterns = remember {
        listOf(0.12f, 0.38f, 0.64f, 0.88f).map { x ->
            LanternData(
                x = x + (Random.nextFloat() - 0.5f) * 0.08f,
                bobs = 24 + Random.nextInt(12),
                bobPhase = Random.nextFloat() * TWO_PI,
                flickers = 600 + Random.nextInt(300),
                depth = 0.4f + Random.nextFloat() * 0.6f,
            )
        }
    }

    // Reused across draws to avoid per-frame Path allocations.
    val batPath = remember { Path() }
    val facePath = remember { Path() }
    val moonGlow = remember(moonColor, moonAlpha) {
        unitRadialGlow(0f to moonColor.copy(alpha = moonAlpha * 0.45f), 1f to Color.Transparent)
    }

    val animatedTime = rememberAnimatedTime(speedMultiplier)
    val scatter = rememberBurstProgress(
        patchingCompleted = patchingCompleted,
        durationUpMillis = 1400,
        durationDownMillis = 600,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val tiltX = if (enableParallax) tiltXState.value else 0f
        val tiltY = if (enableParallax) tiltYState.value else 0f
        val cycle = (animatedTime.value % HALLOWEEN_CYCLE_MS) / HALLOWEEN_CYCLE_MS
        val burst = scatter.value

        val moonRadius = min(width, height) * 0.09f
        val moonCenter = Offset(width * 0.78f + tiltX * 2f * density, height * 0.14f + tiltY * 2f * density)
        drawRadialGlow(moonGlow, moonCenter, moonRadius * 3.5f)
        drawCircle(moonColor.copy(alpha = moonAlpha), moonRadius, moonCenter)
        drawCircle(
            color = Color.Black.copy(alpha = 0.06f),
            radius = moonRadius * 0.22f,
            center = moonCenter + Offset(-moonRadius * 0.3f, -moonRadius * 0.2f),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.05f),
            radius = moonRadius * 0.15f,
            center = moonCenter + Offset(moonRadius * 0.35f, moonRadius * 0.3f),
        )

        bats.forEach { (val startProgress, val crossings, val leftward, val baseY, val bobs, val bobAmplitude, val bobPhase, val flaps, val flapPhase, val depth) ->
            val span = (24f + depth * 36f) * density

            // Pad travel by one wingspan past each edge so bats enter/exit off-screen.
            val progress = (startProgress + cycle * crossings) % 1f
            val travel = progress * (width + span * 2f) - span
            val bob = sin(TWO_PI * cycle * bobs + bobPhase) * bobAmplitude * height
            val parallaxStrength = depth * 8f * density
            val lift = burst * (height + span * 2f) * (0.8f + depth * 0.6f)

            val x = (if (leftward) width - travel else travel) + tiltX * parallaxStrength
            val y = baseY * height + bob + tiltY * parallaxStrength - lift
            if (y < -span || y > height + span) return@forEach

            val flap = sin(TWO_PI * cycle * flaps + flapPhase)
            val alpha = (0.3f + depth * 0.5f) * (1f - burst * 0.6f)
            drawBat(batPath, Offset(x, y), span, flap, batColor.copy(alpha = alpha))
        }

        lanterns.forEach { (val x, val bobs, val bobPhase, val flickers, val depth) ->
            val radius = (20f + depth * 14f) * density
            val bob = sin(TWO_PI * cycle * bobs + bobPhase) * radius * 0.25f
            val parallaxStrength = depth * 6f * density
            val center = Offset(
                x * width + tiltX * parallaxStrength,
                height - LanternGround.toPx() - radius * 1.4f + bob + tiltY * parallaxStrength,
            )
            val flicker = 0.8f + 0.2f * sin(TWO_PI * cycle * flickers)
            drawLantern(facePath, center, radius, lanternAlpha, flicker * (1f + burst * 1.5f))
        }
    }
}

/** Draws a bat of wingspan [s] at [center]; [flap] in -1..1 sets wing angle. */
private fun DrawScope.drawBat(path: Path, center: Offset, s: Float, flap: Float, color: Color) {
    val tipY = -flap * s * 0.3f
    path.rewind()
    path.moveTo(0f, -s * 0.08f)
    path.lineTo(s * 0.1f, -s * 0.05f)
    path.quadraticTo(s * 0.3f, -s * 0.12f + tipY * 0.5f, s * 0.5f, tipY)
    path.quadraticTo(s * 0.42f, tipY * 0.4f + s * 0.02f, s * 0.34f, s * 0.06f + tipY * 0.3f)
    path.quadraticTo(s * 0.26f, tipY * 0.2f, s * 0.18f, s * 0.09f)
    path.quadraticTo(s * 0.1f, s * 0.04f, 0f, s * 0.12f)
    path.quadraticTo(-s * 0.1f, s * 0.04f, -s * 0.18f, s * 0.09f)
    path.quadraticTo(-s * 0.26f, tipY * 0.2f, -s * 0.34f, s * 0.06f + tipY * 0.3f)
    path.quadraticTo(-s * 0.42f, tipY * 0.4f + s * 0.02f, -s * 0.5f, tipY)
    path.quadraticTo(-s * 0.3f, -s * 0.12f + tipY * 0.5f, -s * 0.1f, -s * 0.05f)
    path.close()
    path.moveTo(-s * 0.06f, -s * 0.06f)
    path.lineTo(-s * 0.05f, -s * 0.15f)
    path.lineTo(-s * 0.01f, -s * 0.08f)
    path.close()
    path.moveTo(s * 0.06f, -s * 0.06f)
    path.lineTo(s * 0.05f, -s * 0.15f)
    path.lineTo(s * 0.01f, -s * 0.08f)
    path.close()
    path.translate(center)
    drawPath(path, color)
}

/** Draws a jack-o'-lantern of radius [r] at [center] with face/halo intensity [glow]. */
private fun DrawScope.drawLantern(face: Path, center: Offset, r: Float, alpha: Float, glow: Float) {
    val faceAlpha = (alpha * glow).coerceIn(0f, 1f)

    drawRadialGlow(LanternHalo, center, r * 2.6f, alpha = 0.22f * glow)

    val ribSize = Size(r * 1.3f, r * 1.6f)
    drawOval(
        PumpkinShade.copy(alpha = alpha),
        topLeft = Offset(center.x - r * 0.45f - ribSize.width / 2f, center.y - ribSize.height / 2f),
        size = ribSize,
    )
    drawOval(
        PumpkinShade.copy(alpha = alpha),
        topLeft = Offset(center.x + r * 0.45f - ribSize.width / 2f, center.y - ribSize.height / 2f),
        size = ribSize,
    )
    drawOval(
        Pumpkin.copy(alpha = alpha),
        topLeft = Offset(center.x - r * 0.6f, center.y - r * 0.8f),
        size = Size(r * 1.2f, r * 1.6f),
    )
    drawRect(
        PumpkinStem.copy(alpha = alpha),
        topLeft = Offset(center.x - r * 0.08f, center.y - r * 1.0f),
        size = Size(r * 0.16f, r * 0.3f),
    )

    face.rewind()
    face.apply {
        moveTo(center.x - r * 0.42f, center.y - r * 0.05f)
        lineTo(center.x - r * 0.26f, center.y - r * 0.38f)
        lineTo(center.x - r * 0.1f, center.y - r * 0.05f)
        close()
        moveTo(center.x + r * 0.1f, center.y - r * 0.05f)
        lineTo(center.x + r * 0.26f, center.y - r * 0.38f)
        lineTo(center.x + r * 0.42f, center.y - r * 0.05f)
        close()
        moveTo(center.x - r * 0.5f, center.y + r * 0.15f)
        lineTo(center.x - r * 0.25f, center.y + r * 0.28f)
        lineTo(center.x - r * 0.12f, center.y + r * 0.18f)
        lineTo(center.x, center.y + r * 0.3f)
        lineTo(center.x + r * 0.12f, center.y + r * 0.18f)
        lineTo(center.x + r * 0.25f, center.y + r * 0.28f)
        lineTo(center.x + r * 0.5f, center.y + r * 0.15f)
        lineTo(center.x + r * 0.3f, center.y + r * 0.5f)
        lineTo(center.x - r * 0.3f, center.y + r * 0.5f)
        close()
    }
    drawPath(face, LanternGlow.copy(alpha = faceAlpha))
}

private val LanternGround = 20.dp

private val Pumpkin = Color(0xFFF57C00)
private val PumpkinShade = Color(0xFFE65100)
private val PumpkinStem = Color(0xFF5D4037)
private val LanternGlow = Color(0xFFFFD54F)
private val LanternHalo = unitRadialGlow(0f to LanternGlow, 1f to Color.Transparent)

private data class BatData(
    val startProgress: Float,
    val crossings: Int,
    val leftward: Boolean,
    val baseY: Float,
    val bobs: Int,
    val bobAmplitude: Float,
    val bobPhase: Float,
    val flaps: Int,
    val flapPhase: Float,
    val depth: Float,
)

private data class LanternData(
    val x: Float,
    val bobs: Int,
    val bobPhase: Float,
    val flickers: Int,
    val depth: Float,
)
