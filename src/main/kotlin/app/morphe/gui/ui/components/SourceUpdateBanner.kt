/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.patches.components.selection.BundleIcon
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.util.AvatarLoader
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

enum class SourceUpdateStatus { Updating, Success, PartialFailure }

@Immutable
data class SourceUpdateBannerState(
    val visible: Boolean = false,
    val status: SourceUpdateStatus = SourceUpdateStatus.Updating,
    val completed: Int = 0,
    val total: Int = 0,
    val activeSource: PatchSource? = null,
    val downloadFraction: Float? = null,
    val failedCount: Int = 0,
)

/** Live status banner reporting patch source resolution progress, completion, and partial failures. */
@Composable
fun SourceUpdateBanner(
    state: SourceUpdateBannerState,
    onDismiss: () -> Unit,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val downloadPct = state.downloadFraction?.takeIf { it > 0f && it < 1f }
    val countFraction = if (state.total > 1 && state.completed > 0) {
        state.completed.toFloat() / state.total
    } else {
        null
    }
    val ringProgress = downloadPct ?: countFraction

    val tone = when (state.status) {
        SourceUpdateStatus.Updating -> MorpheBannerTone.Neutral
        SourceUpdateStatus.Success -> MorpheBannerTone.Success
        SourceUpdateStatus.PartialFailure -> MorpheBannerTone.Warning
    }
    val title = stringResource(
        when (state.status) {
            SourceUpdateStatus.Updating -> Res.string.home_updating_sources
            SourceUpdateStatus.Success -> Res.string.home_update_success
            SourceUpdateStatus.PartialFailure -> Res.string.home_sources_failed_title
        }
    )
    val subtitle = when (state.status) {
        SourceUpdateStatus.Updating -> state.activeSource?.name.orEmpty()
        SourceUpdateStatus.Success -> stringResource(Res.string.home_update_success_subtitle)
        SourceUpdateStatus.PartialFailure -> pluralStringResource(
            Res.plurals.home_header_sources_failed,
            state.failedCount,
            state.failedCount,
        )
    }
    val badge = when {
        state.status != SourceUpdateStatus.Updating -> null
        state.total > 1 -> "${state.completed} / ${state.total}"
        downloadPct != null -> "${(downloadPct * 100).toInt()}%"
        else -> null
    }
    val countsSources = state.total > 1

    MorpheBanner(
        title = title,
        subtitle = subtitle,
        tone = tone,
        badge = badge,
        badgeKey = { if (countsSources) it else Unit },
        onDismiss = onDismiss.takeIf { state.status != SourceUpdateStatus.Updating },
        modifier = modifier,
        leading = {
            Crossfade(
                targetState = state.status,
                animationSpec = tween(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION),
                label = "sourceUpdateLeading",
            ) { shown ->
                when (shown) {
                    SourceUpdateStatus.Updating -> MorpheBannerProgressRing(progress = ringProgress) {
                        val activeSource = state.activeSource
                        if (activeSource != null) {
                            val avatarUrls = remember(activeSource.id, activeSource.url, activeSource.type) {
                                AvatarLoader.resolveAvatarUrls(activeSource)
                            }
                            BundleIcon(
                                bundleName = activeSource.name,
                                sourceType = activeSource.type,
                                avatarUrls = avatarUrls,
                                sourceUrl = activeSource.url,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            MorpheBannerRingIcon(MorpheIcons.Refresh)
                        }
                    }

                    SourceUpdateStatus.Success -> MorpheBannerDisc(
                        icon = MorpheIcons.Check,
                        tone = MorpheBannerTone.Success,
                    )

                    SourceUpdateStatus.PartialFailure -> MorpheBannerDisc(
                        icon = MorpheIcons.CloudOff,
                        tone = MorpheBannerTone.Warning,
                    )
                }
            }
        },
        actions = if (state.status == SourceUpdateStatus.PartialFailure) {
            {
                MorpheBannerAction(
                    label = stringResource(Res.string.home_header_manage_sources_button),
                    onClick = onManageSources,
                )
            }
        } else {
            null
        },
    )
}
