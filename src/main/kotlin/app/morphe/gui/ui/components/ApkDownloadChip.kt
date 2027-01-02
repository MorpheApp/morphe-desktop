/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.DownloadUrlResolver.openUrlAndFollowRedirects
import app.morphe.gui.helpers.ApkDownloadCoordinator
import app.morphe.gui.helpers.ApkDownloadTarget
import app.morphe.gui.helpers.DownloadHelper
import app.morphe.gui.helpers.DownloadHelperRepository
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.util.DeviceMonitor
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.LocalPatchSourceHeader
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val MenuWidth = 290.dp

@Composable
fun ApkDownloadChip(
    text: String,
    target: ApkDownloadTarget?,
    modifier: Modifier = Modifier,
    tooltip: String? = null,
    onCard: Boolean = true,
) {
    val deviceSdk = DeviceMonitor.state.collectAsState().value.deviceSdk
    val unmetMinSdk = target?.version?.let { target.app.unmetMinSdk(it, deviceSdk) }
    ApkDownloadAction(target = target, modifier = modifier) { icon, onClick ->
        if (unmetMinSdk == null) {
            MorpheCardChip(
                text = text,
                icon = icon,
                tooltip = tooltip,
                onCard = onCard,
                onClick = onClick,
            )
        } else {
            MorpheTooltip(stringResource(Res.string.version_requires_android, FormatUtils.androidVersionName(unmetMinSdk))) {
                MorpheCardChip(
                    text = text,
                    modifier = Modifier.alpha(MorpheTheme.alphas.secondaryText),
                    icon = icon,
                    onCard = onCard,
                    onClick = onClick,
                )
            }
        }
    }
}

@Composable
fun ApkDownloadAction(
    target: ApkDownloadTarget?,
    modifier: Modifier = Modifier,
    content: @Composable (icon: ImageVector?, onClick: (() -> Unit)?) -> Unit,
) {
    val repository: DownloadHelperRepository = koinInject()
    val coordinator: ApkDownloadCoordinator = koinInject()
    val helpers by repository.state.collectAsState()
    val active by coordinator.active.collectAsState()
    val uriHandler = LocalUriHandler.current
    val patchSourceHeader = LocalPatchSourceHeader.current
    var menuOpen by remember { mutableStateOf(false) }
    var anchorHeight by remember { mutableIntStateOf(0) }

    val url = target?.webSearchUrl
    val busy = active?.stage?.isRunning == true
    val openInBrowser: () -> Unit = {
        if (url != null) {
            openUrlAndFollowRedirects(url, patchSourceHeader(target.packageName), uriHandler::openUri)
        }
    }
    val startWith: (DownloadHelper) -> Unit = { helper ->
        if (target != null) coordinator.start(target, helper, patchSourceHeader(target.packageName))
    }

    Box(modifier.onSizeChanged { anchorHeight = it.height }) {
        content(
            when {
                url == null -> null
                helpers.trusted.isNotEmpty() -> MorpheIcons.Download
                else -> MorpheIcons.OpenInNew
            },
            url?.let {
                {
                    val direct = helpers.directHelper
                    when {
                        helpers.trusted.isEmpty() && helpers.untrusted.isEmpty() -> {
                            repository.rescan()
                            openInBrowser()
                        }
                        direct != null && !busy -> startWith(direct)
                        else -> {
                            repository.rescan()
                            menuOpen = !menuOpen
                        }
                    }
                }
            },
        )
        if (menuOpen && target != null) {
            MorphePopupSurface(
                onDismiss = { menuOpen = false },
                offsetY = anchorHeight,
                alignEnd = false,
                width = MenuWidth,
            ) {
                MorpheMenuHeader(
                    "${target.appName} · ${target.version ?: stringResource(Res.string.home_card_any_version)}"
                )
                helpers.trusted.forEach { helper ->
                    MorpheMenuItem(
                        icon = MorpheIcons.Download,
                        label = stringResource(Res.string.download_helper_get_with, helper.name),
                        description = stringResource(
                            if (busy) Res.string.download_helper_busy_desc else Res.string.download_helper_get_with_desc
                        ),
                        enabled = !busy,
                        onClick = {
                            menuOpen = false
                            startWith(helper)
                        },
                    )
                }
                if (helpers.trusted.isNotEmpty()) MorpheMenuDivider()
                MorpheMenuItem(
                    icon = MorpheIcons.OpenInNew,
                    label = stringResource(Res.string.download_helper_open_in_browser),
                    description = stringResource(Res.string.download_helper_open_in_browser_desc),
                    onClick = {
                        menuOpen = false
                        openInBrowser()
                    },
                )
                helpers.untrusted.firstOrNull()?.let { untrusted ->
                    MorpheMenuDivider()
                    MorpheMenuNote(stringResource(Res.string.download_helper_untrusted_note, untrusted.name))
                    MorpheMenuItem(
                        icon = MorpheIcons.Verified,
                        label = stringResource(Res.string.download_helper_review, untrusted.name),
                        onClick = {
                            menuOpen = false
                            repository.review(untrusted)
                        },
                    )
                }
            }
        }
    }
}
