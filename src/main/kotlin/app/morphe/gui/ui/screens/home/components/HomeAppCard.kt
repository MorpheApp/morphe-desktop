/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.morphe.gui.data.model.MorpheFill
import app.morphe.gui.ui.components.AppCard
import app.morphe.gui.ui.components.ContentWithTrailing
import app.morphe.gui.ui.components.FormFactorBadge
import app.morphe.gui.ui.components.LocalCardFills
import app.morphe.gui.ui.components.MorpheAppAvatar
import app.morphe.gui.ui.components.MorpheAvatarSize
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.appCardColors
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.PatchedAppState
import app.morphe.gui.ui.theme.LocalThemeState
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.ThemeStyle
import app.morphe.gui.ui.theme.contrastingForeground
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.AppIconState
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val CardTextMinWidth = 116.dp
private val DarkWarningDot = Color(0xFFB26A00)

/** Compact, fixed-density style glass card for the adaptive home grid. */
@Composable
fun HomeAppCard(
    entry: HomeAppEntry,
    icon: AppIconState,
    onClick: () -> Unit,
    isInspected: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onUpdateClick: (() -> Unit)? = null,
    isHidden: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    fill: MorpheFill? = LocalCardFills.current[entry.packageName],
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cardFills = LocalCardFills.current

    val onDeviceLabel = stringResource(Res.string.home_app_row_on_device)
    val statusLine = when {
        entry.patchedState == PatchedAppState.APK_MISSING ->
            stringResource(Res.string.home_app_row_apk_missing_badge)
        entry.patchedState == PatchedAppState.MODIFIED_EXTERNALLY ->
            stringResource(Res.string.home_app_row_modified_badge)
        entry.hasUpdate -> {
            val target = entry.updateInfo?.appSuggestedVersion
                ?: entry.supportedApp?.recommendedVersion
            if (target != null) {
                stringResource(Res.string.home_card_update_to_version, formatVersionTag(target))
            } else {
                stringResource(Res.string.home_app_row_update_available_badge)
            }
        }
        entry.isPatched -> {
            val version = entry.patchedRecord?.apkVersion
                ?.takeIf { it.isNotBlank() }
                ?.let { formatVersionTag(it) }
            val base = if (version != null) {
                stringResource(Res.string.home_card_patched_version, version)
            } else {
                stringResource(Res.string.patched)
            }
            if (entry.isOnDevice) "$base · $onDeviceLabel" else base
        }
        else -> {
            val rec = entry.supportedApp?.recommendedVersion
            if (rec != null) {
                stringResource(Res.string.home_card_recommended_version, formatVersionTag(rec))
            } else {
                stringResource(Res.string.home_card_any_version)
            }
        }
    }

    val isEmphasized = entry.hasUpdate ||
        entry.patchedState == PatchedAppState.APK_MISSING ||
        entry.patchedState == PatchedAppState.MODIFIED_EXTERNALLY
    val statusDotColor = when {
        entry.patchedState == PatchedAppState.APK_MISSING ||
            entry.patchedState == PatchedAppState.MODIFIED_EXTERNALLY -> MorpheTheme.colors.warning
        entry.hasUpdate -> MorpheTheme.colors.warning
        entry.isPatched -> MorpheTheme.colors.success
        else -> null
    }

    AppCard(
        modifier = modifier.fillMaxWidth().heightIn(min = 74.dp),
        cornerRadius = MorpheTheme.shapes.mediumDp,
        appIconColorHex = entry.appIconColorHex,
        fill = fill,
        selected = isInspected && !selectionMode,
        interactive = interactive,
        onClick = onClick,
        onCustomise = if (selectionMode || !interactive) null else {
            {
                cardFills.requestEdit(entry.packageName, entry.displayName, entry.appIconColorHex)
            }
        },
        isHidden = isHidden,
        onToggleHidden = if (selectionMode || !interactive) null else onToggleHidden,
    ) {
        (val title, val subtitle, val chipInk, val chipContainer, val chipContent, val isMonochrome, val usesDarkContent) = appCardColors()
        val effectiveDotColor = if (!isMonochrome && usesDarkContent && statusDotColor == MorpheTheme.colors.warning) {
            DarkWarningDot
        } else {
            statusDotColor
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = if (isMonochrome) MorpheTheme.colors.primary else title,
                        checkmarkColor = if (isMonochrome) {
                            MorpheTheme.colors.primary.contrastingForeground()
                        } else if (usesDarkContent) {
                            Color.White
                        } else {
                            Color.Black
                        },
                        uncheckedColor = subtitle,
                    ),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
            }

            MorpheAppAvatar(
                name = entry.displayName,
                size = MorpheAvatarSize.ROW,
                onGradient = !isMonochrome,
                icon = icon,
            )

            Spacer(Modifier.width(10.dp))

            val installPending = entry.deviceInfo?.installPending == true
            ContentWithTrailing(
                minContentWidth = CardTextMinWidth,
                gap = 8.dp,
                modifier = Modifier.weight(1f),
                // Status badge duplicates the status line, so drop it when space is tight.
                trailingOptional = !entry.hasUpdate && !installPending,
                trailing = {
                    if (!selectionMode) {
                        when {
                            entry.hasUpdate -> {
                                val updateLabel = stringResource(Res.string.home_action_update)
                                val updateButton: @Composable () -> Unit = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isMonochrome) MorpheTheme.colors.primary.copy(alpha = 0.16f)
                                                else chipContainer
                                            )
                                            .then(
                                                if (interactive) Modifier
                                                    .handCursor()
                                                    .clickable(onClick = onUpdateClick ?: onClick)
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MorpheIcons.Update,
                                            contentDescription = if (interactive) "$updateLabel ${entry.displayName}" else null,
                                            tint = if (isMonochrome) MorpheTheme.colors.primary else chipContent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                if (interactive) {
                                    MorpheTooltip(text = updateLabel) { updateButton() }
                                } else {
                                    updateButton()
                                }
                            }
                            installPending -> {
                                if (isMonochrome) {
                                    MorpheBadge(
                                        text = stringResource(Res.string.home_your_apps_install_ready),
                                        tone = MorpheBadgeTone.Primary,
                                    )
                                } else if (usesDarkContent) {
                                    MorpheBadge(
                                        text = stringResource(Res.string.home_your_apps_install_ready),
                                        containerColor = chipContainer,
                                        contentColor = chipContent,
                                        onGradient = false,
                                    )
                                } else {
                                    MorpheBadge(
                                        text = stringResource(Res.string.home_your_apps_install_ready),
                                        containerColor = chipInk,
                                        onGradient = true,
                                    )
                                }
                            }
                            entry.isPatched -> {
                                PatchedStateBadge(entry.patchedState)
                            }
                        }
                    }
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.displayName,
                            style = MorpheTheme.typography.titleSmall.copy(
                                color = title,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        FormFactorBadge(formFactor = entry.effectiveFormFactor, onGradient = !isMonochrome)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (effectiveDotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(effectiveDotColor),
                            )
                        }
                        Text(
                            text = statusLine,
                            style = MorpheTheme.typography.labelSmall.copy(
                                color = if (isEmphasized) title else subtitle,
                                fontWeight = if (isEmphasized) FontWeight.Medium else FontWeight.Normal,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Status badge displaying the current patching state of an application. */
@Composable
internal fun PatchedStateBadge(
    state: PatchedAppState,
    onGradient: Boolean = true,
) {
    val isMonochrome = LocalThemeState.current.style == ThemeStyle.MONOCHROME
    val label = when (state) {
        PatchedAppState.PATCHED -> stringResource(Res.string.patched)
        PatchedAppState.PATCHED_WITH_UPDATES -> stringResource(Res.string.home_app_row_update_available_badge)
        PatchedAppState.MODIFIED_EXTERNALLY -> stringResource(Res.string.home_app_row_modified_badge)
        PatchedAppState.APK_MISSING -> stringResource(Res.string.home_app_row_apk_missing_badge)
        PatchedAppState.NEVER_PATCHED -> return
    }
    if (onGradient && !isMonochrome) {
        (val chipContainer, val chipContent) = appCardColors()
        MorpheBadge(
            text = label,
            containerColor = chipContainer,
            contentColor = chipContent,
            onGradient = false,
        )
    } else {
        MorpheBadge(
            text = label,
            tone = MorpheBadgeTone.Primary,
        )
    }
}

/** Loading skeleton matching [HomeAppCard] dimensions. */
@Composable
internal fun SkeletonAppCard(
    staggerOffsetMs: Int,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by infinite.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, delayMillis = staggerOffsetMs),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val baseColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
    val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(MorpheTheme.shapes.medium)
            .background(cardBg)
            .outlineBorder(outline, MorpheTheme.shapes.medium)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(MorpheTheme.shapes.small)
                .background(baseColor),
        )
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .height(12.dp)
                    .fillMaxWidth(0.55f)
                    .clip(MorpheTheme.shapes.small)
                    .background(baseColor),
            )
            Box(
                modifier = Modifier
                    .height(10.dp)
                    .fillMaxWidth(0.75f)
                    .clip(MorpheTheme.shapes.small)
                    .background(baseColor.copy(alpha = alpha * 0.7f)),
            )
        }
    }
}

internal fun formatVersionTag(version: String): String =
    if (version.startsWith("v")) version else "v$version"
