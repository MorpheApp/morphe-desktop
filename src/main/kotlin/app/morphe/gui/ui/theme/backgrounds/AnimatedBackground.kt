/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme.backgrounds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import app.morphe.gui.ui.icons.MorpheIcons

/** Types of animated backgrounds available in the app. */
enum class BackgroundType {
    CIRCLES,
    RINGS,
    MESH,
    SPACE,
    SHAPES,
    SNOW,
    GRID,
    PARTICLES,
    LAVA,
    MATRIX,
    HALLOWEEN,
    FIREWORKS,
    NONE,
    RANDOM;

    companion object {
        val DEFAULT = CIRCLES

        /** Shown only during seasonal events; excluded from manual selection and [RANDOM]. */
        val SEASONAL: Set<BackgroundType> = setOf(HALLOWEEN, FIREWORKS)

        val PICKABLE: List<BackgroundType> = entries.filter { it !in SEASONAL }

        val RANDOMIZABLE: List<BackgroundType> =
            entries.filter { it != NONE && it != RANDOM && it !in SEASONAL }
    }

    val displayName: String
        get() = this.name.lowercase().replaceFirstChar { it.uppercase() }

    val icon: ImageVector
        get() = when (this) {
            CIRCLES -> MorpheIcons.Circle
            RINGS -> MorpheIcons.RadioButtonUnchecked
            MESH -> MorpheIcons.Grid_3x3
            SPACE -> MorpheIcons.AutoAwesome
            SHAPES -> MorpheIcons.Pentagon
            SNOW -> MorpheIcons.AcUnit
            GRID -> MorpheIcons.Apps
            PARTICLES -> MorpheIcons.BubbleChart
            LAVA -> MorpheIcons.WaterDrop
            MATRIX -> MorpheIcons.Code
            HALLOWEEN -> MorpheIcons.NightsStay
            FIREWORKS -> MorpheIcons.Flare
            NONE -> MorpheIcons.VisibilityOff
            RANDOM -> MorpheIcons.Shuffle
        }
}

/** Renders an animated background matching [type]. */
@Composable
fun AnimatedBackground(
    type: BackgroundType = BackgroundType.CIRCLES,
    resolvedType: BackgroundType? = null,
    enableParallax: Boolean = true,
    speedMultiplier: () -> Float = { 1f },
    patchingCompleted: () -> Boolean = { false }
) {
    val effectiveType = if (type == BackgroundType.RANDOM) resolvedType ?: BackgroundType.DEFAULT else type
    val resolvedSpeed = speedMultiplier()
    val resolvedPatchingCompleted = patchingCompleted()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
    ) {
        when (effectiveType) {
            BackgroundType.CIRCLES -> CirclesBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.RINGS -> RingsBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.MESH -> MeshBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.SPACE -> SpaceBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.SHAPES -> ShapesBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.SNOW -> SnowBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.GRID -> GridBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.PARTICLES -> ParticlesBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.LAVA -> LavaBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.MATRIX -> MatrixBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.HALLOWEEN -> HalloweenBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.FIREWORKS -> FireworksBackground(
                modifier = Modifier.fillMaxSize(),
                enableParallax = enableParallax,
                speedMultiplier = resolvedSpeed,
                patchingCompleted = resolvedPatchingCompleted
            )
            BackgroundType.NONE, BackgroundType.RANDOM -> Unit
        }
    }
}
