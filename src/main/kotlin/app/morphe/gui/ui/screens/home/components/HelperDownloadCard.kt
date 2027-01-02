/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.helpers.ApkDownload
import app.morphe.gui.helpers.ApkDownloadProblem
import app.morphe.gui.helpers.ApkDownloadStage
import app.morphe.gui.helpers.HelperFailure
import app.morphe.gui.helpers.HelperProgress
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.parseHexColor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.ui.theme.panelFill
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import app.morphe.patcher.patch.FormFactor
import org.jetbrains.compose.resources.stringResource

private enum class StepState { DONE, RUNNING, PENDING, FAILED }

@Composable
internal fun HelperDownloadCard(
    download: ApkDownload,
    onCancel: () -> Unit,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onTryVersion: (String) -> Unit,
    onOpenInBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    (val primary, val danger) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val target = download.target
    val helperName = download.helper.name
    val stage = download.stage
    val shape = MorpheTheme.shapes.medium
    val accent = parseHexColor(target.app.appIconColor, primary)
    val versionLabel = target.version ?: stringResource(Res.string.home_card_any_version)

    val [eyebrow, eyebrowColor] = when (stage) {
        ApkDownloadStage.Waiting, is ApkDownloadStage.Downloading, ApkDownloadStage.Checking ->
            stringResource(Res.string.download_helper_getting_with, helperName) to primary
        ApkDownloadStage.CancelledInHelper ->
            stringResource(Res.string.download_helper_cancelled_title, helperName) to scheme.onSurfaceVariant
        is ApkDownloadStage.Failed -> when (stage.problem) {
            is ApkDownloadProblem.WrongFile ->
                stringResource(Res.string.download_helper_wrong_file_title, target.appName, versionLabel) to danger
            is ApkDownloadProblem.Helper ->
                stringResource(Res.string.download_helper_failed_title, helperName) to danger
            ApkDownloadProblem.NotSaved ->
                stringResource(Res.string.download_helper_not_saved_title, target.appName, versionLabel) to danger
        }
    }

    Column(
        modifier = modifier
            .widthIn(max = 500.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(panelFill)
            .outlineBorder(scheme.outlineVariant, shape),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 23.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MorpheAppAvatar(name = target.appName, size = MorpheAvatarSize.LARGE, accent = accent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = eyebrow,
                    style = MorpheTheme.typography.labelSmall,
                    color = eyebrowColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${target.appName} $versionLabel",
                    style = MorpheTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = target.packageName,
                    style = MorpheTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        CardDivider {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TechDataCell(
                    label = stringResource(Res.string.version),
                    value = versionLabel,
                )
                if (target.versionCodes.isNotEmpty()) {
                    TechDataCell(
                        label = stringResource(Res.string.home_apk_info_build_label),
                        value = target.versionCodes.joinToString(", "),
                    )
                }
                TechDataCell(
                    label = stringResource(Res.string.download_helper_for_label),
                    value = "${download.abis.first()} · ${formFactorLabel(target.app.formFactor)}",
                )
            }
        }

        CardDivider {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stage != ApkDownloadStage.Waiting && !stage.couldNotStart) {
                    StepRow(
                        state = StepState.DONE,
                        label = stringResource(Res.string.download_helper_step_started, helperName),
                        trailing = stringResource(Res.string.download_helper_version, download.helper.version),
                    )
                }
                when (stage) {
                    ApkDownloadStage.Waiting -> {
                        StepRow(StepState.RUNNING, stringResource(Res.string.batch_helper_waiting))
                        StepRow(StepState.PENDING, stringResource(Res.string.download))
                        StepRow(StepState.PENDING, stringResource(Res.string.download_helper_step_checking))
                    }
                    is ApkDownloadStage.Downloading -> {
                        DownloadingStep(helperName, stage.progress)
                        StepRow(StepState.PENDING, stringResource(Res.string.download_helper_step_checking))
                    }
                    ApkDownloadStage.Checking -> {
                        StepRow(StepState.DONE, stringResource(Res.string.download_helper_step_downloaded))
                        StepRow(StepState.RUNNING, stringResource(Res.string.download_helper_step_checking))
                    }
                    ApkDownloadStage.CancelledInHelper ->
                        StepRow(StepState.FAILED, stringResource(Res.string.download_helper_step_cancelled))
                    is ApkDownloadStage.Failed -> if (stage.problem is ApkDownloadProblem.Helper) {
                        StepRow(StepState.FAILED, stringResource(Res.string.download))
                    } else {
                        StepRow(StepState.DONE, stringResource(Res.string.download_helper_step_downloaded))
                        StepRow(StepState.FAILED, stringResource(Res.string.download_helper_step_checking))
                    }
                }
            }
        }

        val reason = when (stage) {
            ApkDownloadStage.CancelledInHelper -> null to stringResource(Res.string.download_helper_cancelled_body)
            is ApkDownloadStage.Failed -> problemText(stage.problem, helperName, target.packageName, versionLabel)
            else -> null
        }
        if (reason != null) {
            CardDivider {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MorpheTheme.shapes.small)
                        .background(scheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    reason.first?.let {
                        Text(text = it, style = MorpheTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    Text(text = reason.second, style = MorpheTheme.typography.bodySmall, color = scheme.onSurface)
                }
            }
        }

        CardDivider {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (stage.isRunning) {
                    Text(
                        text = stringResource(Res.string.download_helper_keep_using),
                        style = MorpheTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    MorpheButton(
                        label = stringResource(Res.string.cancel),
                        icon = MorpheIcons.Close,
                        variant = MorpheButtonVariant.OUTLINED,
                        size = MorpheButtonSize.COMPACT,
                        onClick = onCancel,
                    )
                } else {
                    val deviceSdk = DeviceMonitor.state.collectAsState().value.deviceSdk
                    FailedActions(
                        stage = stage,
                        otherVersion = target.compatibleVersions.firstOrNull { target.app.unmetMinSdk(it, deviceSdk) == null },
                        onClose = onClose,
                        onRetry = onRetry,
                        onTryVersion = onTryVersion,
                        onOpenInBrowser = onOpenInBrowser,
                    )
                }
            }
        }
    }
}

private val ApkDownloadStage.couldNotStart: Boolean
    get() = this is ApkDownloadStage.Failed && problem is ApkDownloadProblem.Helper &&
        problem.failure == HelperFailure.COULD_NOT_START

@Composable
private fun FailedActions(
    stage: ApkDownloadStage,
    otherVersion: String?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onTryVersion: (String) -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MorpheButton(
            label = stringResource(Res.string.close),
            variant = MorpheButtonVariant.GHOST,
            size = MorpheButtonSize.COMPACT,
            onClick = onClose,
        )
        MorpheButton(
            label = stringResource(Res.string.download_helper_open_in_browser),
            icon = MorpheIcons.OpenInNew,
            variant = MorpheButtonVariant.OUTLINED,
            size = MorpheButtonSize.COMPACT,
            onClick = onOpenInBrowser,
        )
        val isHelperProblem = stage is ApkDownloadStage.Failed && stage.problem is ApkDownloadProblem.Helper
        if (isHelperProblem && !stage.couldNotStart && otherVersion != null) {
            MorpheButton(
                label = stringResource(Res.string.download_helper_try_version, otherVersion),
                variant = MorpheButtonVariant.OUTLINED,
                size = MorpheButtonSize.COMPACT,
                onClick = { onTryVersion(otherVersion) },
            )
        }
        MorpheButton(
            label = stringResource(Res.string.retry),
            icon = MorpheIcons.Refresh,
            variant = MorpheButtonVariant.PRIMARY,
            size = MorpheButtonSize.COMPACT,
            onClick = onRetry,
        )
    }
}

@Composable
private fun problemText(
    problem: ApkDownloadProblem,
    helperName: String,
    packageName: String,
    versionLabel: String,
): Pair<String?, String> = when (problem) {
    is ApkDownloadProblem.Helper -> if (problem.message != null) {
        stringResource(Res.string.download_helper_said, helperName) to problem.message
    } else {
        null to stringResource(
            when (problem.failure) {
                HelperFailure.COULD_NOT_START -> Res.string.download_helper_could_not_start
                HelperFailure.HELPER_FAILED -> Res.string.download_helper_failed_no_reason
                HelperFailure.NO_FILE -> Res.string.download_helper_no_file
                HelperFailure.SPLIT_NOT_ALLOWED -> Res.string.download_helper_split_not_allowed
            }
        )
    }
    is ApkDownloadProblem.WrongFile -> stringResource(Res.string.download_helper_checked_file) to
        if (problem.foundPackage == null) {
            stringResource(Res.string.download_helper_unreadable_file)
        } else {
            stringResource(
                Res.string.download_helper_wrong_file_body,
                "${problem.foundPackage} ${problem.foundVersion.orEmpty()}".trim(),
                "$packageName $versionLabel",
            )
        }
    ApkDownloadProblem.NotSaved -> null to stringResource(Res.string.download_helper_not_saved_body)
}

@Composable
private fun formFactorLabel(formFactor: FormFactor?): String = stringResource(
    when (formFactor) {
        FormFactor.TV -> Res.string.form_factor_tv
        FormFactor.WEARABLE -> Res.string.form_factor_wearable
        FormFactor.AUTOMOTIVE -> Res.string.form_factor_automotive
        FormFactor.MOBILE, null -> Res.string.form_factor_phone
    }
)

@Composable
private fun DownloadingStep(helperName: String, progress: HelperProgress?) {
    val locale = currentLocale()
    val bytes = progress?.downloadedBytes?.let { done ->
        val total = progress.totalBytes?.takeIf { it > 0 }
        if (total != null) "${formatFileSize(done, locale)} / ${formatFileSize(total, locale)}" else formatFileSize(done, locale)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StepRow(
            state = StepState.RUNNING,
            label = progress?.message ?: stringResource(Res.string.download_helper_step_downloading, helperName),
            trailing = bytes,
        )
        val fraction = progress?.fraction
        if (fraction != null) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(start = 26.dp),
                color = MorpheTheme.colors.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(start = 26.dp),
                color = MorpheTheme.colors.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun StepRow(state: StepState, label: String, trailing: String? = null) {
    (val primary, val secondary, val danger) = MorpheTheme.colors
    val scheme = MaterialTheme.colorScheme
    val tint = when (state) {
        StepState.DONE -> secondary
        StepState.RUNNING -> primary
        StepState.PENDING -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
        StepState.FAILED -> danger
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            when (state) {
                StepState.DONE -> Icon(MorpheIcons.Check, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                StepState.FAILED -> Icon(MorpheIcons.Close, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                StepState.RUNNING, StepState.PENDING -> Box(Modifier.size(8.dp).background(tint, CircleShape))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MorpheTheme.typography.bodySmall,
            color = if (state == StepState.PENDING) scheme.onSurfaceVariant else scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MorpheTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CardDivider(content: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = line,
                    start = Offset(20.dp.toPx(), 0f),
                    end = Offset(size.width - 20.dp.toPx(), 0f),
                    strokeWidth = 1f,
                )
            }
            .padding(start = 23.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
    ) {
        content()
    }
}
