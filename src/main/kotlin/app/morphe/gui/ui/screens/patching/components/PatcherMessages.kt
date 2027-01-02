/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.patching.components

import app.morphe.morphe_desktop.generated.resources.*
import kotlin.random.Random
import org.jetbrains.compose.resources.StringResource

/** Cycles through [items] in shuffled order, avoiding back-to-back repeats across reshuffles. */
internal class MessageDeck<T>(
    private val items: List<T>,
    private val random: Random = Random.Default,
) {
    init {
        require(items.isNotEmpty()) { "MessageDeck requires at least one item" }
    }

    private var order: List<T> = emptyList()
    private var cursor: Int = 0
    private var lastEmitted: T? = null

    fun next(): T {
        if (cursor >= order.size) {
            val shuffled = items.shuffled(random).toMutableList()
            if (shuffled.size > 1 && shuffled.first() == lastEmitted) {
                val swapIndex = random.nextInt(1, shuffled.size)
                val first = shuffled[0]
                shuffled[0] = shuffled[swapIndex]
                shuffled[swapIndex] = first
            }
            order = shuffled
            cursor = 0
        }
        return order[cursor++].also { lastEmitted = it }
    }
}

internal object PatcherMessageSession {
    val all: List<StringResource> = listOf(
        Res.string.patcher_message_1,
        Res.string.patcher_message_2,
        Res.string.patcher_message_3,
        Res.string.patcher_message_4,
        Res.string.patcher_message_5,
        Res.string.patcher_message_6,
        Res.string.patcher_message_7,
        Res.string.patcher_message_8,
        Res.string.patcher_message_9,
        Res.string.patcher_message_10,
        Res.string.patcher_message_11,
        Res.string.patcher_message_12,
        Res.string.patcher_message_13,
        Res.string.patcher_message_14,
        Res.string.patcher_message_15,
        Res.string.patcher_message_16,
        Res.string.patcher_message_17,
        Res.string.patcher_message_18,
        Res.string.patcher_message_19,
        Res.string.patcher_message_20,
    )

    private val deck = MessageDeck(all)

    fun next(): StringResource = deck.next()
}
