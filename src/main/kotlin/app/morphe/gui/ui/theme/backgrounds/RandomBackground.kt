/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme.backgrounds

import java.time.LocalDate
import kotlin.random.Random

enum class RandomBackgroundInterval {
    ON_LAUNCH,
    DAILY,
    EVERY_3_DAYS;

    companion object {
        val DEFAULT = ON_LAUNCH
    }
}

/**
 * Picks a background for [BackgroundType.RANDOM]: cached once per launch (avoiding the previous
 * launch), or cycled in a deterministic shuffled order for timed intervals.
 */
object RandomBackground {
    private var launchPick: BackgroundType? = null

    fun resolve(
        interval: RandomBackgroundInterval,
        pool: List<BackgroundType> = BackgroundType.RANDOMIZABLE,
        previousLaunch: BackgroundType? = null,
        today: LocalDate = LocalDate.now(),
        random: Random = Random.Default,
    ): BackgroundType = when (interval) {
        RandomBackgroundInterval.ON_LAUNCH -> launchPick?.takeIf { it in pool }
            ?: pool.filter { it != previousLaunch }.ifEmpty { pool }.random(random).also { launchPick = it }
        RandomBackgroundInterval.DAILY -> periodPick(today.toEpochDay(), pool)
        RandomBackgroundInterval.EVERY_3_DAYS -> periodPick(Math.floorDiv(today.toEpochDay(), 3L), pool)
    }

    internal fun reset() {
        launchPick = null
    }

    private fun periodPick(period: Long, pool: List<BackgroundType>): BackgroundType {
        val size = pool.size.toLong()
        val round = Math.floorDiv(period, size)
        return roundOrder(round, pool)[Math.floorMod(period, size).toInt()]
    }

    private fun roundOrder(round: Long, pool: List<BackgroundType>): List<BackgroundType> {
        val order = pool.shuffled(Random(round)).toMutableList()
        if (order.size > 1 && order.first() == pool.shuffled(Random(round - 1)).last()) {
            order[0] = order[1].also { order[1] = order[0] }
        }
        return order
    }
}
