/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.result.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.config.DeleteApkAfterInstall
import app.morphe.engine.util.AdbDevice
import app.morphe.engine.util.DeviceStatus
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.MorphePanel
import app.morphe.gui.ui.components.MorpheProgressRing
import app.morphe.gui.ui.components.maxWidth
import app.morphe.gui.ui.components.settings.SettingsSectionId
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.result.DeviceRun
import app.morphe.gui.ui.screens.result.FailureKind
import app.morphe.gui.ui.screens.result.HandoffPhase
import app.morphe.gui.ui.screens.result.HandoffStep
import app.morphe.gui.ui.screens.result.LinkStatus
import app.morphe.gui.ui.screens.result.PhoneCheck
import app.morphe.gui.ui.screens.result.ResultUiState
import app.morphe.gui.ui.screens.result.RunStatus
import app.morphe.gui.ui.screens.result.StepState
import app.morphe.gui.ui.screens.result.StepStatus
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Prevents `FlowRow` intrinsic-height measurement from assuming a button will shrink instead of
 * wrapping, by reporting its full width as `minIntrinsicWidth`.
 */
internal object WholeLabel : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        measurable.maxIntrinsicWidth(height)
}

/** Everything the handoff can ask the screen to do. */
class HandoffActions(
    val install: (replace: Boolean) -> Unit,
    val askToReplace: (Boolean) -> Unit,
    val openOnPhone: () -> Unit,
    val anotherPhone: () -> Unit,
    val unmount: () -> Unit,
    val copyPath: () -> Unit,
    val copyError: (String) -> Unit,
    val turnOnAdb: () -> Unit,
    val openSettings: (SettingsSectionId) -> Unit,
    val patchAgain: () -> Unit,
    val pickDevice: (String) -> Unit,
)

/** The middle of the track: the one main action for where the handoff stands. */
@Composable
internal fun HandoffCenter(
    state: ResultUiState,
    appName: String,
    simple: Boolean,
    actions: HandoffActions,
    modifier: Modifier = Modifier,
) {
    val key = when {
        state.phase == HandoffPhase.READY && !state.apkExists -> "gone"
        state.phase == HandoffPhase.READY && state.otherKeyTarget != null -> "otherKey"
        else -> state.phase.name
    }
    AnimatedContent(
        targetState = key,
        modifier = modifier,
        transitionSpec = { fadeIn(MorpheMotion.revealTween(MorpheMotion.DURATION_REVEAL_SHORT)) togetherWith fadeOut(MorpheMotion.fastTween()) },
        contentAlignment = Alignment.Center,
    ) { shown ->
        Column(
            modifier = Modifier.maxWidth(330.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (shown) {
                "gone" -> MainButton(stringResource(Res.string.handoff_patch_again), icon = MorpheIcons.Refresh, onClick = actions.patchAgain)
                "otherKey" -> OtherKeyWarning(state, appName, actions)
                HandoffPhase.ADB_OFF.name -> AdbOff(state, actions)
                HandoffPhase.NO_DEVICE.name -> Waiting(state)
                HandoffPhase.READY.name -> Ready(state, simple, actions)
                HandoffPhase.INSTALLING.name -> Installing(state, appName)
                HandoffPhase.INSTALLED.name -> Installed(state, appName, actions)
                HandoffPhase.FAILED.name -> Failed(state, appName, simple, actions)
            }
        }
    }
}

@Composable
private fun MainButton(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    color: Color? = null,
) {
    MorpheButton(
        onClick = onClick,
        variant = MorpheButtonVariant.FILLED,
        size = MorpheButtonSize.LARGE,
        customColor = color,
        modifier = Modifier.height(52.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = label, style = MorpheTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun Caption(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText)) {
    Text(
        text = text,
        style = MorpheTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
        color = color,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Title(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        color = color,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LinkButton(label: String, onClick: () -> Unit) {
    MorpheButton(label = label, modifier = WholeLabel, variant = MorpheButtonVariant.GHOST, size = MorpheButtonSize.COMPACT, onClick = onClick)
}

@Composable
private fun targetLabel(devices: List<AdbDevice>): String =
    if (devices.size > 1) pluralStringResource(Res.plurals.handoff_phones, devices.size, devices.size)
    else devices.firstOrNull()?.displayName.orEmpty()

@Composable
private fun Ready(state: ResultUiState, simple: Boolean, actions: HandoffActions) {
    val targets = state.targets
    val many = targets.size > 1
    val target = targetLabel(targets)
    val updating = !many && targets.any { state.checks[it.id] is PhoneCheck.Update }
    val label = when {
        state.isMount -> stringResource(Res.string.handoff_mount_on, target)
        updating -> stringResource(Res.string.handoff_update_on, target)
        else -> stringResource(Res.string.handoff_install_on, target)
    }
    MainButton(label, onClick = { actions.install(false) })
    when {
        state.isMount -> Caption(stringResource(Res.string.handoff_mount_caption))
        many -> Caption(stringResource(Res.string.handoff_many_caption))
    }
    if (!simple && !state.isMount) {
        val afterRes = when (state.config.autoRouteLinksAfterInstall to state.config.deleteApkAfterInstall) {
            true to DeleteApkAfterInstall.KEEP -> Res.string.handoff_after_links
            false to DeleteApkAfterInstall.AFTER_SUCCESS -> Res.string.handoff_after_delete
            false to DeleteApkAfterInstall.ALWAYS -> Res.string.handoff_after_delete_always
            true to DeleteApkAfterInstall.AFTER_SUCCESS -> Res.string.handoff_after_links_and_delete
            true to DeleteApkAfterInstall.ALWAYS -> Res.string.handoff_after_links_and_delete_always
            else -> null
        }
        if (afterRes != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(stringResource(afterRes))
                LinkButton(stringResource(Res.string.handoff_change)) { actions.openSettings(SettingsSectionId.AFTER_INSTALL) }
            }
        }
    }
    if (state.multiDevice) MultiPicker(state, actions)
}

@Composable
private fun MultiPicker(state: ResultUiState, actions: HandoffActions) {
    HandoffDevicePicker(
        devices = state.readyDevices.map { device ->
            PickableDevice(
                id = device.id,
                name = device.displayName,
                status = stringResource(Res.string.handoff_device_ready),
                ready = true,
                chosen = device.id in state.picks,
            )
        },
        multi = true,
        onPick = actions.pickDevice,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun OtherKeyWarning(state: ResultUiState, appName: String, actions: HandoffActions) {
    val device = state.otherKeyTarget ?: return
    Title(stringResource(Res.string.handoff_other_key_title, device.displayName, appName), MorpheTheme.colors.warning)
    Caption(stringResource(Res.string.handoff_other_key_desc))
    ReplaceAndInstall(state.confirmingReplace, appName, device.displayName, actions)
    FlowRow(horizontalArrangement = Arrangement.Center) {
        LinkButton(stringResource(Res.string.handoff_install_anyway)) { actions.install(false) }
        LinkButton(stringResource(Res.string.handoff_signing_settings)) { actions.openSettings(SettingsSectionId.SIGNING) }
    }
    if (state.multiDevice) MultiPicker(state, actions)
}

@Composable
private fun ReplaceAndInstall(confirming: Boolean, appName: String, deviceName: String, actions: HandoffActions) {
    if (!confirming) {
        MainButton(
            label = stringResource(Res.string.handoff_replace_and_install),
            color = MorpheTheme.colors.warning,
            onClick = { actions.askToReplace(true) },
        )
        return
    }
    val danger = MorpheTheme.colors.danger
    MorphePanel(
        color = danger.copy(alpha = 0.06f),
        border = outlineStroke(danger.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .drawBehind { drawLine(danger, Offset.Zero, Offset(0f, size.height), 4.dp.toPx()) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = stringResource(Res.string.handoff_wipe_title, appName, deviceName),
                style = MorpheTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.handoff_wipe_desc),
                style = MorpheTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MorpheButton(
            label = stringResource(Res.string.handoff_uninstall_and_install),
            modifier = WholeLabel,
            variant = MorpheButtonVariant.FILLED,
            customColor = danger,
            onClick = { actions.install(true) },
        )
        MorpheButton(
            label = stringResource(Res.string.cancel),
            modifier = WholeLabel,
            variant = MorpheButtonVariant.OUTLINED,
            onClick = { actions.askToReplace(false) },
        )
    }
}

@Composable
private fun AdbOff(state: ResultUiState, actions: HandoffActions) {
    val missing = state.adbEnabled && state.adbAvailable == false
    Title(stringResource(if (missing) Res.string.handoff_adb_missing_title else Res.string.handoff_adb_off_title))
    Caption(stringResource(if (missing) Res.string.result_adb_not_found_hint else Res.string.handoff_adb_off_caption))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!missing) {
            MorpheButton(
                label = stringResource(Res.string.handoff_turn_on_adb),
                modifier = WholeLabel,
                icon = MorpheIcons.ADB,
                variant = MorpheButtonVariant.OUTLINED,
                onClick = actions.turnOnAdb,
            )
        }
        if (state.apkExists) {
            MorpheButton(
                label = stringResource(Res.string.handoff_copy_path),
                modifier = WholeLabel,
                icon = MorpheIcons.ContentCopy,
                variant = MorpheButtonVariant.OUTLINED,
                onClick = actions.copyPath,
            )
        }
    }
}

@Composable
private fun Waiting(state: ResultUiState) {
    MorpheButton(
        label = stringResource(Res.string.handoff_waiting),
        icon = MorpheIcons.PhoneAndroid,
        variant = MorpheButtonVariant.OUTLINED,
        size = MorpheButtonSize.LARGE,
        enabled = false,
        modifier = Modifier.height(52.dp),
        onClick = {},
    )
    Caption(stringResource(Res.string.handoff_waiting_caption))
    if (state.config.autoInstallAfterPatching) Caption(stringResource(Res.string.handoff_waiting_auto))
}

/** The steps a phone goes through, with the APK delete that runs once for all of them at the end. */
internal fun DeviceRun.withDelete(delete: StepStatus?): List<StepStatus> = steps + listOfNotNull(delete)

internal fun List<StepStatus>.progress(): Float {
    if (isEmpty()) return 0f
    val done = count { it.state == StepState.DONE || it.state == StepState.SKIPPED || it.state == StepState.FAILED }
    val running = if (any { it.state == StepState.RUNNING }) 0.5f else 0f
    return ((done + running) / size).coerceIn(0f, 1f)
}

@Composable
internal fun stepLabel(step: HandoffStep, appName: String): String = when (step) {
    HandoffStep.REPLACE_OLD -> stringResource(Res.string.handoff_step_replace, appName)
    HandoffStep.INSTALL -> stringResource(Res.string.handoff_step_install)
    HandoffStep.UPDATE -> stringResource(Res.string.handoff_step_update)
    HandoffStep.MOUNT -> stringResource(Res.string.handoff_step_mount)
    HandoffStep.ROUTE_LINKS -> stringResource(Res.string.handoff_step_links)
    HandoffStep.DELETE_APK -> stringResource(Res.string.handoff_step_delete)
}

@Composable
private fun Installing(state: ResultUiState, appName: String) {
    (val devices, val auto, val delete) = state.run ?: return
    val perDevice = devices.map { it to it.withDelete(delete) }
    val overall = perDevice.map { it.second.progress() }.average().toFloat()
    MorpheProgressRing(progress = overall, size = 76.dp, strokeWidth = 5.dp) {
        Text(
            text = "${(overall * 100).toInt()}%",
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    if (perDevice.size == 1) {
        val steps = perDevice.single().second
        val current = steps.firstOrNull { it.state == StepState.RUNNING } ?: steps.firstOrNull { it.state == StepState.QUEUED }
        current?.let {
            Text(
                text = stepLabel(it.step, appName),
                style = MorpheTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = MorpheTheme.colors.primary,
            )
        }
        StepDots(steps)
    } else {
        perDevice.forEach { [device, steps] ->
            val current = steps.firstOrNull { it.state == StepState.RUNNING }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(device.deviceName, style = MorpheTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("·", style = MorpheTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    device.status == RunStatus.DONE -> Text(stringResource(Res.string.handoff_done), style = MorpheTheme.typography.bodySmall, color = MorpheTheme.colors.secondary)
                    current != null -> Text(stepLabel(current.step, appName), style = MorpheTheme.typography.bodySmall, color = MorpheTheme.colors.primary)
                    else -> Text(stringResource(Res.string.handoff_queued), style = MorpheTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText))
                }
            }
        }
    }
    if (auto) Caption(stringResource(Res.string.handoff_started_by_auto))
}

@Composable
private fun StepDots(steps: List<StepStatus>) {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
    )
    val reducedMotion = LocalReducedMotion.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        steps.forEach { step ->
            val color = when (step.state) {
                StepState.DONE, StepState.SKIPPED -> MorpheTheme.colors.secondary
                StepState.RUNNING -> MorpheTheme.colors.primary.copy(alpha = if (reducedMotion) 1f else pulse)
                StepState.FAILED -> MorpheTheme.colors.danger
                StepState.QUEUED -> MaterialTheme.colorScheme.outlineVariant
            }
            Box(Modifier.width(22.dp).height(4.dp).background(color, MorpheTheme.shapes.extraSmall))
        }
    }
}

@Composable
private fun SuccessMark() {
    val reducedMotion = LocalReducedMotion.current
    val pop = remember { Animatable(if (reducedMotion) 1f else 0.3f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    val ok = MorpheTheme.colors.secondary
    Box(
        modifier = Modifier
            .size(68.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                alpha = ((pop.value - 0.3f) / 0.7f).coerceIn(0f, 1f)
            }
            .background(ok.copy(alpha = 0.18f), CircleShape)
            .padding(6.dp)
            .background(ok, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(MorpheIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun Installed(state: ResultUiState, appName: String, actions: HandoffActions) {
    val done = state.run?.devices.orEmpty().filter { it.status == RunStatus.DONE }
    val names = done.map { it.deviceName }
    val target = if (names.size > 1) pluralStringResource(Res.plurals.handoff_phones, names.size, names.size) else names.firstOrNull().orEmpty()
    SuccessMark()
    Title(stringResource(if (state.isMount) Res.string.handoff_mounted_on else Res.string.handoff_installed_on, target))
    Caption(
        when {
            state.isMount -> stringResource(Res.string.handoff_mounted_caption)
            names.size > 1 -> names.joinToString(", ")
            state.links == LinkStatus.ROUTED -> stringResource(Res.string.handoff_installed_caption_links, appName)
            else -> stringResource(Res.string.handoff_installed_caption)
        },
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.isMount) {
            MorpheButton(label = stringResource(Res.string.handoff_unmount), modifier = WholeLabel, variant = MorpheButtonVariant.OUTLINED, onClick = actions.unmount)
        } else {
            MorpheButton(
                label = stringResource(if (names.size > 1) Res.string.handoff_open_on_all else Res.string.handoff_open_on_phone),
                modifier = WholeLabel,
                icon = MorpheIcons.OpenInNew,
                variant = MorpheButtonVariant.OUTLINED,
                onClick = actions.openOnPhone,
            )
        }
        if (state.apkExists) {
            MorpheButton(label = stringResource(Res.string.handoff_another_phone), modifier = WholeLabel, variant = MorpheButtonVariant.OUTLINED, onClick = actions.anotherPhone)
        }
    }
}

@Composable
private fun Failed(state: ResultUiState, appName: String, simple: Boolean, actions: HandoffActions) {
    val run = state.run ?: return
    (val deviceName, val failure) = run.devices.firstOrNull { it.status == RunStatus.FAILED } ?: return
    (val kind, val message, val raw) = failure ?: return
    val good = run.devices.firstOrNull { it.status == RunStatus.DONE }
    if (good != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("✓ ${good.deviceName}", style = MorpheTheme.typography.labelMedium, color = MorpheTheme.colors.secondary)
            Text("✗ $deviceName", style = MorpheTheme.typography.labelMedium, color = MorpheTheme.colors.danger)
        }
    }
    val [title, description] = when (kind) {
        FailureKind.OTHER_KEY -> stringResource(Res.string.handoff_fail_other_key_title, appName, deviceName) to stringResource(Res.string.handoff_fail_other_key_desc)
        FailureKind.VERSION_MISMATCH -> stringResource(Res.string.handoff_fail_version_title, appName) to stringResource(Res.string.handoff_fail_version_desc)
        FailureKind.NO_STOCK_APP -> stringResource(Res.string.handoff_fail_no_stock_title, appName) to stringResource(Res.string.handoff_fail_no_stock_desc)
        FailureKind.NO_SPACE -> stringResource(Res.string.handoff_fail_space_title, deviceName) to stringResource(Res.string.handoff_fail_space_desc)
        FailureKind.OTHER -> stringResource(Res.string.handoff_fail_title, deviceName) to message
    }
    Title(title, MorpheTheme.colors.danger)
    Caption(description)
    if (!simple && raw.isNotBlank() && raw != description) {
        Text(
            text = raw,
            style = MorpheTheme.typography.codeExtraSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.maxWidth(300.dp),
        )
    }
    when {
        !state.apkExists -> MainButton(stringResource(Res.string.handoff_patch_again), icon = MorpheIcons.Refresh, onClick = actions.patchAgain)
        kind == FailureKind.OTHER_KEY -> ReplaceAndInstall(state.confirmingReplace, appName, deviceName, actions)
        else -> MainButton(
            label = if (state.partial) stringResource(Res.string.handoff_try_again_on, deviceName) else stringResource(Res.string.handoff_try_again),
            onClick = { actions.install(false) },
        )
    }
    FlowRow(horizontalArrangement = Arrangement.Center) {
        LinkButton(stringResource(Res.string.handoff_copy_error)) { actions.copyError(raw.ifBlank { message }) }
        if (kind == FailureKind.OTHER_KEY) {
            LinkButton(stringResource(Res.string.handoff_signing_settings)) { actions.openSettings(SettingsSectionId.SIGNING) }
        }
    }
}

/** What a phone check says, and how loudly. */
@Composable
internal fun phoneCheckText(check: PhoneCheck, appName: String, version: String?): Pair<String, MorpheBadgeTone> {
    fun withVersion(v: String?) = listOfNotNull(appName, v).joinToString(" ")
    return when (check) {
        PhoneCheck.Checking -> stringResource(Res.string.handoff_check_checking) to MorpheBadgeTone.Neutral
        PhoneCheck.Fresh -> stringResource(Res.string.handoff_check_fresh, appName) to MorpheBadgeTone.Success
        is PhoneCheck.Update -> stringResource(Res.string.handoff_check_update, withVersion(check.version)) to MorpheBadgeTone.Primary
        is PhoneCheck.Installed -> stringResource(Res.string.handoff_check_installed, withVersion(check.version)) to MorpheBadgeTone.Success
        PhoneCheck.NextToStock -> stringResource(Res.string.handoff_check_next_to_stock, appName) to MorpheBadgeTone.Success
        is PhoneCheck.OtherKey -> stringResource(Res.string.handoff_check_other_key, appName) to MorpheBadgeTone.Warning
        PhoneCheck.MountReady -> stringResource(Res.string.handoff_check_mount_ready, appName) to MorpheBadgeTone.Success
        PhoneCheck.MountMissing -> stringResource(Res.string.handoff_check_mount_missing, appName) to MorpheBadgeTone.Warning
        is PhoneCheck.MountVersionMismatch -> stringResource(
            Res.string.handoff_check_mount_mismatch, appName, check.deviceVersion, version ?: "?",
        ) to MorpheBadgeTone.Warning
    }
}

private fun RunStatus.lane(): HandoffLane = when (this) {
    RunStatus.RUNNING -> HandoffLane.RUNNING
    RunStatus.DONE -> HandoffLane.DONE
    RunStatus.FAILED -> HandoffLane.FAILED
}

/** The lanes the track draws: one per phone the app is going to. */
internal fun ResultUiState.lanes(): List<HandoffLane> {
    run?.let { r -> return r.devices.map { it.status.lane() } }
    return when (phase) {
        HandoffPhase.ADB_OFF, HandoffPhase.NO_DEVICE -> listOf(HandoffLane.OFF)
        else -> List(targets.size.coerceAtLeast(1)) { HandoffLane.IDLE }
    }
}

/** The "to" end of the handoff: the phone, or phones, with what's on them and which to use. */
@Composable
internal fun HandoffPhones(
    state: ResultUiState,
    appName: String,
    simple: Boolean,
    compact: Boolean,
    icon: ImageBitmap?,
    iconColor: Color,
    actions: HandoffActions,
    modifier: Modifier = Modifier,
) {
    data class Shown(val id: String, val name: String, val lane: HandoffLane, val run: DeviceRun?)
    val shown = when {
        state.run != null -> state.run.devices.map { Shown(it.deviceId, it.deviceName, it.status.lane(), it) }
        state.phase == HandoffPhase.ADB_OFF || state.phase == HandoffPhase.NO_DEVICE -> listOf(Shown("", "", HandoffLane.OFF, null))
        else -> state.targets.map { Shown(it.id, it.displayName, HandoffLane.IDLE, null) }
    }
    val many = shown.size > 1
    val phoneSize = when {
        many -> HandoffPhoneSize.SMALL
        compact -> HandoffPhoneSize.MEDIUM
        else -> HandoffPhoneSize.LARGE
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val phones: @Composable (Shown) -> Unit = { (val id, val name, val lane, val run) ->
            val label = when {
                lane == HandoffLane.OFF -> stringResource(Res.string.handoff_no_phone)
                state.isMount -> stringResource(Res.string.handoff_on_phone_root, name)
                else -> stringResource(Res.string.handoff_on_phone, name)
            }
            val check = state.checks[id]
                ?.takeIf { state.phase == HandoffPhase.READY }
                ?.let { phoneCheckText(it, appName, state.app?.version) }
                ?.takeIf { !simple || it.second == MorpheBadgeTone.Warning }
            val phoneView: @Composable () -> Unit = {
                HandoffPhone(
                    lane = lane,
                    icon = icon,
                    iconColor = iconColor,
                    size = phoneSize,
                    description = stringResource(Res.string.handoff_phone_description, name.ifEmpty { label }),
                )
            }
            if (many) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    phoneView()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f, fill = false)) {
                        HandoffEndLabel(MorpheIcons.PhoneAndroid, label)
                        run?.let { PhoneRunStatus(it, state) }
                        check?.let { [text, tone] -> HandoffPhoneCheck(text, tone, maxWidth = 200.dp) }
                    }
                }
            } else {
                HandoffEndLabel(MorpheIcons.PhoneAndroid, label)
                phoneView()
                check?.let { [text, tone] -> HandoffPhoneCheck(text, tone) }
            }
        }
        shown.forEach { phones(it) }

        val showPicker = state.phase == HandoffPhase.READY && !state.multiDevice && state.devices.size > 1
        if (showPicker) {
            val selected = state.targets.firstOrNull()?.id
            HandoffDevicePicker(
                devices = state.devices.map { device ->
                    PickableDevice(
                        id = device.id,
                        name = device.displayName,
                        status = when {
                            device.isReady -> stringResource(Res.string.handoff_device_ready)
                            device.status == DeviceStatus.UNAUTHORIZED -> stringResource(Res.string.handoff_device_unauthorized)
                            else -> stringResource(Res.string.handoff_device_offline)
                        },
                        ready = device.isReady,
                        chosen = device.id == selected,
                        hint = if (device.status == DeviceStatus.UNAUTHORIZED) stringResource(Res.string.handoff_device_unauthorized_hint) else null,
                    )
                },
                multi = false,
                onPick = actions.pickDevice,
            )
        }
    }
}

@Composable
private fun PhoneRunStatus(run: DeviceRun, state: ResultUiState) {
    val style = MorpheTheme.typography.labelSmall
    when (run.status) {
        RunStatus.RUNNING -> {
            val steps = run.withDelete(state.run?.delete)
            val started = steps.any { it.state != StepState.QUEUED }
            Text(
                text = if (started) "${(steps.progress() * 100).toInt()}%" else stringResource(Res.string.handoff_queued),
                style = style,
                color = MorpheTheme.colors.primary,
            )
        }
        RunStatus.DONE -> Text(
            text = stringResource(Res.string.handoff_done),
            style = style,
            color = MorpheTheme.colors.secondary,
        )
        RunStatus.FAILED -> Text(
            text = stringResource(Res.string.handoff_log_failed),
            style = style,
            color = MorpheTheme.colors.danger,
        )
    }
}
