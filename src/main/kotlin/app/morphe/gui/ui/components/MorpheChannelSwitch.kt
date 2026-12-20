/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.morphe.engine.patches.PatchResolver.Channel
import app.morphe.gui.ui.theme.channelColor
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Stable / pre-release switch, tinted with each channel's color. */
@Composable
fun MorpheChannelSwitch(
    preRelease: Boolean,
    onChange: (preRelease: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stableCount: Int? = null,
    preReleaseCount: Int? = null,
) {
    MorpheSegmentedControl(
        segments = listOf(
            MorpheSegment(
                value = false,
                label = stringResource(Res.string.version_label_stable),
                count = stableCount,
                color = channelColor(Channel.STABLE),
            ),
            MorpheSegment(
                value = true,
                label = stringResource(Res.string.version_label_prerelease),
                count = preReleaseCount,
                color = channelColor(Channel.PRERELEASE),
            ),
        ),
        selected = preRelease,
        onSelect = onChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        fillWidth = true,
    )
}
