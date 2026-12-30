/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.morphe.engine.SelfUpdater.AppInstallation
import app.morphe.engine.UpdateInfo
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.data.repository.AppUpdateState
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private enum class UpdateBannerLeading { Available, Downloading, Indeterminate, Ready, Failed }

/** Non-blocking banner notifying the user of updates and driving inline download/restart progress. */
@Composable
fun UpdateBanner(
    info: UpdateInfo,
    updateState: AppUpdateState,
    installation: AppInstallation,
    isPatching: Boolean,
    onStartUpdate: () -> Unit,
    onCancelUpdate: () -> Unit,
    onRestartToUpdate: () -> Unit,
    onRetryUpdate: () -> Unit,
    onDismissError: () -> Unit,
    onDismissForSession: () -> Unit,
    onDismissForVersion: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissReadyForSession: () -> Unit = onDismissForSession,
    onShowChangelog: (() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val uriHandler = LocalUriHandler.current
    val locale = currentLocale()

    val title: String
    val subtitle: String
    var subtitleKey: (String) -> Any? = { it.substringBefore(" · ") }
    val tone: MorpheBannerTone
    var badge: String? = null
    var badgeKey: (String) -> Any? = { it }
    val leadingKind: UpdateBannerLeading
    var downloadProgress: Float? = null
    var actions: (@Composable RowScope.() -> Unit)? = null

    when (updateState) {
        is AppUpdateState.Idle -> {
            val baseSubtitle = if (info.crossesDevToStable) {
                stringResource(Res.string.update_banner_from_version_crosses, info.currentVersion)
            } else {
                stringResource(Res.string.update_banner_from_version, info.currentVersion)
            }
            val sizeSuffix = info.assetSizeBytes?.let { " · ${formatFileSize(it, locale)}" }.orEmpty()
            title = stringResource(Res.string.update_banner_available, info.latestVersion)
            subtitle = when (installation) {
                is AppInstallation.ManagedByHomebrew -> stringResource(Res.string.update_banner_homebrew_hint)
                else -> "$baseSubtitle$sizeSuffix"
            }
            tone = MorpheBannerTone.Info
            leadingKind = UpdateBannerLeading.Available
            actions = {
                if (onShowChangelog != null) {
                    MorpheBannerAction(
                        label = stringResource(Res.string.changelog_dialog_title),
                        onClick = onShowChangelog,
                    )
                }
                when (installation) {
                    is AppInstallation.WritableJar -> {
                        MorpheBannerAction(
                            label = stringResource(Res.string.home_action_update),
                            icon = MorpheIcons.Download,
                            onClick = onStartUpdate,
                        )
                    }
                    is AppInstallation.ManagedByHomebrew -> {
                        MorpheBannerAction(
                            label = stringResource(Res.string.update_banner_open_releases),
                            icon = MorpheIcons.OpenInNew,
                            onClick = { uriHandler.openUri(info.downloadLink) },
                        )
                    }
                    is AppInstallation.UnsignedJar,
                    is AppInstallation.ReadOnlyJar,
                    AppInstallation.NotAJar -> {
                        MorpheBannerAction(
                            label = stringResource(Res.string.download),
                            icon = MorpheIcons.Download,
                            onClick = { uriHandler.openUri(info.downloadLink) },
                        )
                    }
                }
                MorpheBannerAction(
                    label = stringResource(Res.string.update_banner_later_button),
                    onClick = onDismissForSession,
                )
                MorpheBannerAction(
                    label = stringResource(Res.string.update_banner_skip_button, info.latestVersion),
                    hoverAccent = MaterialTheme.colorScheme.error,
                    onClick = onDismissForVersion,
                )
            }
        }

        is AppUpdateState.Downloading -> {
            val progress = updateState.progress
            val total = updateState.totalBytes
            title = stringResource(Res.string.update_banner_downloading, info.latestVersion)
            subtitle = if (total != null && total > 0L) {
                stringResource(
                    Res.string.update_banner_progress_size,
                    formatFileSize(updateState.bytesDownloaded, locale),
                    formatFileSize(total, locale),
                )
            } else if (updateState.bytesDownloaded > 0L) {
                formatFileSize(updateState.bytesDownloaded, locale)
            } else {
                stringResource(Res.string.update_banner_from_version, info.currentVersion)
            }
            subtitleKey = { Unit }
            tone = MorpheBannerTone.Info
            badge = progress?.let { "${(it * 100).toInt()}%" }
            badgeKey = { Unit }
            leadingKind = UpdateBannerLeading.Downloading
            downloadProgress = progress
            actions = {
                MorpheBannerAction(
                    label = stringResource(Res.string.cancel),
                    hoverAccent = MaterialTheme.colorScheme.error,
                    onClick = onCancelUpdate,
                )
            }
        }

        is AppUpdateState.Verifying -> {
            title = stringResource(Res.string.update_banner_verifying, info.latestVersion)
            subtitle = stringResource(Res.string.update_banner_verifying_subtitle)
            tone = MorpheBannerTone.Info
            leadingKind = UpdateBannerLeading.Indeterminate
        }

        is AppUpdateState.ReadyToRestart -> {
            title = stringResource(Res.string.update_banner_ready, info.latestVersion)
            subtitle = stringResource(
                if (isPatching) Res.string.update_banner_ready_patching_subtitle
                else Res.string.update_banner_ready_subtitle
            )
            tone = MorpheBannerTone.Success
            leadingKind = UpdateBannerLeading.Ready
            actions = {
                MorpheBannerAction(
                    label = stringResource(Res.string.update_banner_restart_button),
                    icon = MorpheIcons.Refresh,
                    enabled = !isPatching,
                    onClick = onRestartToUpdate,
                )
                MorpheBannerAction(
                    label = stringResource(Res.string.update_banner_later_button),
                    onClick = onDismissReadyForSession,
                )
            }
        }

        is AppUpdateState.Applying -> {
            title = stringResource(Res.string.update_banner_applying, info.latestVersion)
            subtitle = stringResource(Res.string.update_banner_applying_subtitle)
            tone = MorpheBannerTone.Info
            leadingKind = UpdateBannerLeading.Indeterminate
        }

        is AppUpdateState.Failed -> {
            title = stringResource(Res.string.update_banner_failed)
            subtitle = updateState.message
            tone = MorpheBannerTone.Error
            leadingKind = UpdateBannerLeading.Failed
            actions = {
                MorpheBannerAction(
                    label = stringResource(Res.string.retry),
                    icon = MorpheIcons.Refresh,
                    onClick = onRetryUpdate,
                )
                MorpheBannerAction(
                    label = stringResource(Res.string.update_banner_open_releases),
                    icon = MorpheIcons.OpenInNew,
                    onClick = { uriHandler.openUri(info.downloadLink) },
                )
                MorpheBannerAction(
                    label = stringResource(Res.string.dismiss),
                    onClick = onDismissError,
                )
            }
        }
    }

    MorpheBanner(
        title = title,
        subtitle = subtitle,
        subtitleKey = subtitleKey,
        tone = tone,
        badge = badge,
        badgeKey = badgeKey,
        modifier = modifier,
        leading = {
            Crossfade(
                targetState = leadingKind,
                animationSpec = tween(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION),
                label = "updateBannerLeading",
            ) { shown ->
                when (shown) {
                    UpdateBannerLeading.Available -> MorpheBannerDisc(
                        icon = MorpheIcons.NewReleases,
                        tone = MorpheBannerTone.Info,
                    )
                    UpdateBannerLeading.Downloading -> MorpheBannerProgressRing(progress = downloadProgress) {
                        MorpheBannerRingIcon(MorpheIcons.Download)
                    }
                    UpdateBannerLeading.Indeterminate -> MorpheBannerProgressRing(progress = null) {
                        MorpheBannerRingIcon(MorpheIcons.Update)
                    }
                    UpdateBannerLeading.Ready -> MorpheBannerDisc(
                        icon = MorpheIcons.Check,
                        tone = MorpheBannerTone.Success,
                    )
                    UpdateBannerLeading.Failed -> MorpheBannerDisc(
                        icon = MorpheIcons.Error,
                        tone = MorpheBannerTone.Error,
                    )
                }
            }
        },
        actions = actions,
    )
}
