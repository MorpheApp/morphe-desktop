/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.patches.SourceUrl
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.ui.screens.home.DeviceAppInfo
import app.morphe.gui.ui.screens.home.RecallUpdateInfo
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.AppIconSource
import app.morphe.gui.util.AppIconState
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.currentLocale
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Returns version guidance for a patched app, or null if currently supported. */
@Composable
internal fun appAdvice(u: RecallUpdateInfo): Pair<String, Boolean>? {
    if (u.appUsedSupported) return null
    return stringResource(Res.string.home_advice_unsupported_by_patches, u.appUsedVersion.removePrefix("v")) to true
}

/** Resolves the [AppIconState] for a patched app record. */
@Composable
internal fun rememberPatchedAppIcon(record: PatchedAppRecord, deviceInfo: DeviceAppInfo?): AppIconState {
    val deviceId = DeviceMonitor.state.collectAsState().value.selectedDevice?.takeIf { it.isReady }?.id
    return rememberAppIcon(
        listOfNotNull(
            AppIconSource.Apk(File(record.outputApkPath)),
            AppIconSource.Apk(File(record.inputApkPath)),
            deviceId?.takeIf { deviceInfo?.installed == true }?.let { AppIconSource.Device(it, record.installedPackageName) },
        )
    )
}

/** Formats the release URL based on host platform conventions, or null if the host has no known release layout. */
internal fun releaseUrl(sourceUrl: String, tag: String, pageUrl: String? = null): String? {
    pageUrl?.takeIf { it.isNotBlank() }?.let { return it }
    return SourceUrl.parse(sourceUrl)?.releaseUrl(tag)
}

/** Displays device installation status and signing verification. */
@Composable
internal fun DeviceLine(
    info: DeviceAppInfo,
    mutedColor: Color,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val version = info.installedVersion?.removePrefix("v")
    val text = when {
        !info.installed -> stringResource(Res.string.home_app_row_not_on_device)
        info.signedByMorphe == false -> {
            version?.let { stringResource(Res.string.home_app_row_on_device_with_version_not_signed, it) }
                ?: stringResource(Res.string.home_app_row_on_device_not_signed)
        }
        else -> {
            version?.let { stringResource(Res.string.home_app_row_on_device_with_version, it) }
                ?: stringResource(Res.string.home_app_row_on_device)
        }
    }
    val color = when {
        !info.installed -> mutedColor
        info.signedByMorphe == false -> MorpheTheme.colors.error
        else -> activeColor
    }
    Text(
        text = text,
        style = MorpheTheme.typography.bodySmall,
        color = color,
        modifier = modifier,
    )
}

internal fun patchDisplayName(uniqueId: String): String =
    uniqueId.substringBeforeLast('|').substringBeforeLast('|')

@Composable
internal fun fullDate(millis: Long): String =
    FormatUtils.formatDateTime(millis, currentLocale())

/** Formats a timestamp into a live-updating relative or short date string. */
@Composable
internal fun relativeOrShortDate(
    millis: Long,
    capitalized: Boolean = false,
    compact: Boolean = true,
): String {
    var now by remember(millis) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(millis) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            val elapsed = (current - millis).coerceAtLeast(0L)
            val nextDelay = when {
                elapsed < 60_000L -> 1_000L - (elapsed % 1_000L)
                elapsed < 3_600_000L -> 60_000L - (elapsed % 60_000L)
                elapsed < 86_400_000L -> 3_600_000L - (elapsed % 3_600_000L)
                else -> break
            }
            delay(nextDelay.coerceAtLeast(250L).milliseconds)
        }
    }

    val elapsedMillis = (now - millis).coerceAtLeast(0L)
    val seconds = (elapsedMillis / 1_000L).toInt()
    val minutes = (elapsedMillis / 60_000L).toInt()
    val hours = (elapsedMillis / 3_600_000L).toInt()
    val days = (elapsedMillis / 86_400_000L).toInt()
    return when {
        minutes < 1 -> {
            val sec = seconds.coerceAtLeast(1)
            if (compact) {
                stringResource(Res.string.home_date_seconds_ago, sec)
            } else {
                pluralStringResource(Res.plurals.home_seconds_ago, sec, sec)
            }
        }
        hours < 1 -> if (compact) {
            stringResource(Res.string.home_date_minutes_ago, minutes)
        } else {
            pluralStringResource(Res.plurals.home_minutes_ago, minutes, minutes)
        }
        hours < 24 -> if (compact) {
            stringResource(Res.string.home_date_hours_ago, hours)
        } else {
            pluralStringResource(Res.plurals.home_hours_ago, hours, hours)
        }
        days == 1 -> stringResource(if (capitalized) Res.string.changelog_date_yesterday else Res.string.home_date_yesterday)
        days < 7 -> if (compact) {
            stringResource(Res.string.home_date_days_ago, days)
        } else {
            pluralStringResource(Res.plurals.changelog_days_ago, days, days)
        }
        else -> if (compact) {
            FormatUtils.formatShortDate(millis, currentLocale())
        } else {
            FormatUtils.formatFullMonthOrLongDate(millis, currentLocale(), nowMillis = now)
        }
    }
}

@Composable
internal fun humanSize(bytes: Long): String {
    if (bytes <= 0) return "-"
    return formatFileSize(bytes, currentLocale())
}
