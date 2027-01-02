/*
 * Copyright 2027 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("Composed outside of the app's navigation") }

class Navigator {
    /** Navigation back stack rooted at [Screen.Home]; the last entry is currently visible. */
    val screens: List<Screen>
        field = mutableStateListOf<Screen>(Screen.Home)

    /** Pushes [screen] to the top, moving any existing instance to front (no-op if already on top). */
    fun open(screen: Screen) {
        if (screens.last() == screen) return
        screens -= screen
        screens += screen
    }

    fun openFromHome(screen: Screen) {
        backHome()
        open(screen)
    }

    /** Pops [screen] only if it's currently on top, preventing double-clicks from popping the screen below. */
    fun close(screen: Screen) {
        if (screens.last() == screen) back()
    }

    fun back() {
        if (screens.size > 1) screens.removeAt(screens.lastIndex)
    }

    fun backHome() {
        screens.removeRange(1, screens.size)
    }
}
