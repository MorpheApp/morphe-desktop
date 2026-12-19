/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val TOAST_DURATION = 2200.milliseconds

/** Holds the short message a [MorpheToastHost] shows. */
@Stable
class MorpheToastState {
    var message by mutableStateOf<String?>(null)
        private set
    internal var shown by mutableIntStateOf(0)
        private set

    fun show(message: String) {
        this.message = message
        shown++
    }

    internal fun dismiss() {
        message = null
    }
}

@Composable
fun rememberMorpheToastState(): MorpheToastState = remember { MorpheToastState() }

/** A brief confirmation that slides up, stays a moment and goes away on its own. */
@Composable
fun MorpheToastHost(
    state: MorpheToastState,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    LaunchedEffect(state.shown) {
        if (state.message == null) return@LaunchedEffect
        delay(TOAST_DURATION)
        state.dismiss()
    }
    var last by remember { mutableStateOf("") }
    state.message?.let { last = it }
    AnimatedVisibility(
        visible = state.message != null,
        modifier = modifier,
        enter = fadeIn(MorpheMotion.mediumTween()) +
            if (reducedMotion) fadeIn() else slideInVertically(MorpheMotion.revealTween(MorpheMotion.DURATION_REVEAL_SHORT)) { it / 2 },
        exit = fadeOut(MorpheMotion.mediumTween()) +
            if (reducedMotion) fadeOut() else slideOutVertically(MorpheMotion.mediumTween()) { it / 3 },
    ) {
        AnimatedContent(
            targetState = last,
            transitionSpec = { fadeIn(MorpheMotion.fastTween()) togetherWith fadeOut(MorpheMotion.fastTween()) },
        ) { text ->
            Text(
                text = text,
                style = MorpheTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .shadow(12.dp, MorpheTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.inverseSurface, MorpheTheme.shapes.medium)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
