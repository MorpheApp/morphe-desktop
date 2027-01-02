/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import app.morphe.engine.SelfUpdater.AppInstallation
import app.morphe.engine.UpdateInfo
import app.morphe.gui.batch.BatchPhase
import app.morphe.gui.batch.BatchPlanningStage
import app.morphe.gui.batch.BatchRunState
import app.morphe.gui.batch.SavedBatchQueue
import app.morphe.gui.data.repository.AppUpdateState
import app.morphe.gui.data.repository.updateInfoOrNull
import app.morphe.gui.ui.components.MorpheBanner
import app.morphe.gui.ui.components.MorpheBannerAction
import app.morphe.gui.ui.components.MorpheBannerDefaults
import app.morphe.gui.ui.components.MorpheBannerDisc
import app.morphe.gui.ui.components.MorpheBannerProgressRing
import app.morphe.gui.ui.components.MorpheBannerRingIcon
import app.morphe.gui.ui.components.MorpheBannerTone
import app.morphe.gui.ui.components.MorpheBanners
import app.morphe.gui.ui.components.SourceUpdateBanner
import app.morphe.gui.ui.components.UpdateBanner
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.HomeUiState
import app.morphe.gui.ui.theme.Defaults
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.rememberLatest
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private enum class BatchBannerKind { Running, Planning, Finished, Pending }

private data class BatchBannerSnapshot(
    val kind: BatchBannerKind,
    val runState: BatchRunState?,
    val pendingCount: Int,
)

@Composable
internal fun HomeBanners(
    uiState: HomeUiState,
    appUpdateState: AppUpdateState,
    installation: AppInstallation,
    isPatching: Boolean,
    onStartUpdate: (UpdateInfo) -> Unit,
    onCancelUpdate: () -> Unit,
    onRestartToUpdate: () -> Unit,
    onRetryUpdate: (UpdateInfo) -> Unit,
    onDismissUpdateError: () -> Unit,
    onDismissUpdateSession: () -> Unit,
    onDismissUpdateVersion: () -> Unit,
    onDismissMultiSourceHint: () -> Unit,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier,
    hideUpdateBanner: Boolean = false,
    blockedSourcesCount: Int = 0,
    onDismissSourceUpdate: () -> Unit = {},
    onShowChangelog: (() -> Unit)? = null,
    batchState: BatchRunState? = null,
    savedBatchQueue: SavedBatchQueue? = null,
    onOpenBatch: () -> Unit = {},
    onDismissBatch: () -> Unit = {},
) {
    var readyDismissedForSession by remember { mutableStateOf(false) }
    LaunchedEffect(appUpdateState is AppUpdateState.ReadyToRestart) {
        if (appUpdateState !is AppUpdateState.ReadyToRestart) {
            readyDismissedForSession = false
        }
    }

    val effectiveUpdateInfo = appUpdateState.updateInfoOrNull() ?: uiState.updateInfo
    val isActiveUpdateVisible = when (appUpdateState) {
        AppUpdateState.Idle -> false
        is AppUpdateState.ReadyToRestart -> !readyDismissedForSession
        else -> true
    }
    val showUpdate = effectiveUpdateInfo != null &&
        (isActiveUpdateVisible || (uiState.showUpdateBanner && !hideUpdateBanner))
    val showBatchRunning = batchState?.isActive == true
    val showBatchPlanning = !showBatchRunning && batchState?.phase == BatchPhase.PLANNING
    val showBatchFinished = !showBatchRunning && !showBatchPlanning && batchState?.hasOutcome == true
    val pendingQueueCount = when {
        batchState?.isPending == true && batchState.kept -> batchState.targets.size
        batchState == null && savedBatchQueue != null -> savedBatchQueue.targets.size
        else -> 0
    }
    val showBatchPending = !showBatchRunning && !showBatchPlanning && !showBatchFinished && pendingQueueCount > 0
    val batchSnapshot = when {
        showBatchRunning -> BatchBannerSnapshot(BatchBannerKind.Running, batchState, 0)
        showBatchPlanning -> BatchBannerSnapshot(BatchBannerKind.Planning, batchState, 0)
        showBatchFinished -> BatchBannerSnapshot(BatchBannerKind.Finished, batchState, 0)
        showBatchPending -> BatchBannerSnapshot(BatchBannerKind.Pending, null, pendingQueueCount)
        else -> null
    }
    val shownBatch = rememberLatest(batchSnapshot)
    val shownUpdateInfo = rememberLatest(effectiveUpdateInfo)

    val anyVisible = blockedSourcesCount > 0 ||
        batchSnapshot != null ||
        uiState.sourceUpdateBanner.visible ||
        showUpdate ||
        uiState.showMultiSourceHint

    val borderColor = MaterialTheme.colorScheme.outlineVariant
    BannerSlot(visible = anyVisible, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1f,
                    )
                },
        ) {
            MorpheBanners {
                BannerSlot(visible = blockedSourcesCount > 0) {
                    BlockedSourcesBanner(
                        count = blockedSourcesCount,
                        onManageSources = onManageSources,
                    )
                }
                BannerSlot(visible = batchSnapshot != null) {
                    shownBatch?.let { snapshot ->
                        BatchHomeBanner(
                            snapshot = snapshot,
                            onOpenBatch = onOpenBatch,
                            onDismissBatch = onDismissBatch,
                        )
                    }
                }
                BannerSlot(visible = uiState.sourceUpdateBanner.visible) {
                    SourceUpdateBanner(
                        state = uiState.sourceUpdateBanner,
                        onDismiss = onDismissSourceUpdate,
                        onManageSources = onManageSources,
                    )
                }
                BannerSlot(visible = showUpdate) {
                    shownUpdateInfo?.let { info ->
                        UpdateBanner(
                            info = info,
                            updateState = appUpdateState,
                            installation = installation,
                            isPatching = isPatching,
                            onStartUpdate = { onStartUpdate(info) },
                            onCancelUpdate = onCancelUpdate,
                            onRestartToUpdate = onRestartToUpdate,
                            onRetryUpdate = { onRetryUpdate(info) },
                            onDismissError = onDismissUpdateError,
                            onDismissForSession = onDismissUpdateSession,
                            onDismissReadyForSession = { readyDismissedForSession = true },
                            onDismissForVersion = onDismissUpdateVersion,
                            onShowChangelog = onShowChangelog,
                        )
                    }
                }
                BannerSlot(visible = uiState.showMultiSourceHint) {
                    MultiSourceHintBanner(
                        onDismiss = onDismissMultiSourceHint,
                    )
                }
            }
            Spacer(modifier = Modifier.height(MorpheBannerDefaults.Spacing))
        }
    }
}

@Composable
private fun BatchHomeBanner(
    snapshot: BatchBannerSnapshot,
    onOpenBatch: () -> Unit,
    onDismissBatch: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val state = snapshot.runState
    val hasIssues = state != null && (state.failed > 0 || state.wasStopped)

    val title: String
    val subtitle: String
    val tone: MorpheBannerTone
    var badge: String? = null
    var ringProgress: Float? = null
    val dismiss: (() -> Unit)?
    val actionLabel: String

    when (snapshot.kind) {
        BatchBannerKind.Running -> {
            val itemFraction = state?.activePatchingState?.progress ?: 0f
            val total = state?.total ?: 0
            ringProgress = if (state != null && total > 0) {
                ((state.processed + itemFraction) / total.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
            title = stringResource(Res.string.batch_home_banner_running_title)
            subtitle = state?.activeItem?.let { active ->
                stringResource(
                    Res.string.batch_patch_subtitle_running,
                    state.position,
                    total,
                    active.appName,
                )
            } ?: stringResource(Res.string.batch_patch_preparing_next)
            tone = MorpheBannerTone.Info
            badge = if (state != null && total > 0) "${state.position} / $total" else null
            dismiss = null
            actionLabel = stringResource(Res.string.home_banner_view)
        }
        BatchBannerKind.Planning -> {
            val plan = state?.planningProgress
            ringProgress = if (plan?.stage == BatchPlanningStage.INSPECTING && plan.total > 0) {
                (plan.completed.toFloat() / plan.total.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
            title = stringResource(Res.string.batch_patch_title)
            subtitle = if (plan?.stage == BatchPlanningStage.INSPECTING && plan.total > 0) {
                stringResource(Res.string.batch_patch_inspecting_apks, plan.completed, plan.total)
            } else {
                stringResource(Res.string.batch_patch_preparing)
            }
            tone = MorpheBannerTone.Info
            dismiss = null
            actionLabel = stringResource(Res.string.home_banner_view)
        }
        BatchBannerKind.Finished -> {
            val succeeded = state?.succeeded ?: 0
            val failed = state?.failed ?: 0
            val skipped = state?.skipped ?: 0
            val wasStopped = state?.wasStopped == true
            title = stringResource(
                if (wasStopped) Res.string.batch_home_banner_stopped_title
                else Res.string.batch_home_banner_finished_title
            )
            subtitle = if (wasStopped) {
                stringResource(Res.string.batch_patch_subtitle_stopped, succeeded, failed)
            } else {
                stringResource(Res.string.batch_patch_subtitle_finished, succeeded, failed, skipped)
            }
            tone = if (hasIssues) MorpheBannerTone.Warning else MorpheBannerTone.Success
            dismiss = onDismissBatch
            actionLabel = stringResource(Res.string.home_banner_view)
        }
        BatchBannerKind.Pending -> {
            title = stringResource(Res.string.batch_home_banner_queued_title)
            subtitle = pluralStringResource(
                Res.plurals.batch_queue_pending_count,
                snapshot.pendingCount,
                snapshot.pendingCount,
            )
            tone = MorpheBannerTone.Info
            dismiss = onDismissBatch
            actionLabel = stringResource(Res.string.batch_home_banner_open_queue)
        }
    }

    MorpheBanner(
        title = title,
        subtitle = subtitle,
        tone = tone,
        badge = badge,
        onDismiss = dismiss,
        leading = {
            Crossfade(
                targetState = snapshot.kind,
                animationSpec = tween(if (reducedMotion) 0 else Defaults.ANIMATION_DURATION),
                label = "batchBannerLeading",
            ) { shown ->
                when (shown) {
                    BatchBannerKind.Running -> MorpheBannerProgressRing(progress = ringProgress) {
                        MorpheBannerRingIcon(MorpheIcons.Build)
                    }
                    BatchBannerKind.Planning -> MorpheBannerProgressRing(progress = ringProgress) {
                        MorpheBannerRingIcon(MorpheIcons.PlaylistAdd)
                    }
                    BatchBannerKind.Finished -> MorpheBannerDisc(
                        icon = if (hasIssues) MorpheIcons.Warning else MorpheIcons.CheckCircle,
                        tone = if (hasIssues) MorpheBannerTone.Warning else MorpheBannerTone.Success,
                    )
                    BatchBannerKind.Pending -> MorpheBannerDisc(
                        icon = MorpheIcons.PlaylistAdd,
                        tone = MorpheBannerTone.Info,
                    )
                }
            }
        },
    ) {
        MorpheBannerAction(
            label = actionLabel,
            onClick = onOpenBatch,
        )
    }
}

@Composable
private fun BannerSlot(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            EnterTransition.None
        } else {
            fadeIn(tween(Defaults.ANIMATION_DURATION)) +
                expandVertically(
                    tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Top,
                )
        },
        exit = if (reducedMotion) {
            ExitTransition.None
        } else {
            fadeOut(tween(Defaults.ANIMATION_DURATION)) +
                shrinkVertically(
                    tween(Defaults.ANIMATION_DURATION, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top,
                )
        },
        modifier = modifier,
    ) {
        content()
    }
}
