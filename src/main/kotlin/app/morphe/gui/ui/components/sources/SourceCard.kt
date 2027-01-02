/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.sources

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.patches.PatchProvider
import app.morphe.engine.patches.PatchResolver.Channel
import app.morphe.engine.patches.RemotePatchSourceFactory
import app.morphe.engine.patches.SourceUrl
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.ui.components.MorpheChannelSwitch
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.MorpheMenuDivider
import app.morphe.gui.ui.components.MorpheMenuItem
import app.morphe.gui.ui.components.MorpheOverflowMenu
import app.morphe.gui.ui.components.MorphePopupSurface
import app.morphe.gui.ui.components.MorpheScrollbarStyle
import app.morphe.gui.ui.components.MorpheSearchEmptyState
import app.morphe.gui.ui.components.MorpheSwitch
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.SlimSearchField
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.parseHexColor
import app.morphe.gui.ui.components.rememberAppIconFadeIn
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.screens.home.components.fullDate
import app.morphe.gui.ui.screens.home.components.humanSize
import app.morphe.gui.ui.screens.home.components.relativeOrShortDate
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.channelColor
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.FormatUtils
import app.morphe.gui.util.SourceApp
import app.morphe.gui.util.SourceDetails
import app.morphe.gui.util.currentLocale
import app.morphe.gui.util.rememberAppIcon
import app.morphe.morphe_desktop.generated.resources.*
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
data class SourceCardModel(
    val source: PatchSource,
    val position: Int,
    val version: String?,
    val updateVersion: String?,
    val error: String?,
    val details: SourceDetails?,
    val signingKeyFingerprint: String?,
    val signingKey: String?,
    val signerChanged: Boolean,
    val isLoading: Boolean,
    val isLastEnabled: Boolean = false,
    val blockedInfo: BlocklistRepository.BlockedEntry? = null,
) {
    val isPullRequest: Boolean =
        source.url?.let { RemotePatchSourceFactory.parse(it)?.provider == PatchProvider.GITHUB_PR } == true
    val supportsPrerelease: Boolean =
        source.type != PatchSourceType.LOCAL && (source.url?.let { RemotePatchSourceFactory.parse(it)?.supportsPrerelease } ?: true)
}

class SourceCardActions(
    val onToggleEnabled: (Boolean) -> Unit,
    val onChannelChange: (preRelease: Boolean) -> Unit,
    val onEdit: () -> Unit,
    val onRemove: (() -> Unit)?,
    val onOpenPatches: (() -> Unit)?,
    val onOpenVersions: (() -> Unit)? = null,
    val onOpenPullRequest: () -> Unit,
    val onReportIssue: (() -> Unit)? = null,
    val onFollowLatest: () -> Unit,
    val onRetry: () -> Unit,
    val onReviewSigner: () -> Unit,
    val onShowInFolder: () -> Unit,
    val onRefresh: (() -> Unit)? = null,
)

/** Resolves the repository issues page for [source], falling back to [manifestPageUrl] when known. */
internal fun resolveIssuesUrl(source: PatchSource, manifestPageUrl: String? = null): String? {
    if (source.type == PatchSourceType.LOCAL) return null
    return source.url?.let(SourceUrl::parse)?.issuesUrl
        ?: manifestPageUrl?.let(SourceUrl::parse)?.issuesUrl
}

private val CardPadding = 18.dp
private val FactInset = 8.dp
private val DisabledBodyMinHeight = 76.dp
private val AppsPopupWidth = 300.dp
private val AppsPopupInset = 4.dp
private val AppsPopupGap = 8.dp
private val AppsListMaxHeight = 220.dp
private val AppsRowHeight = 34.dp
private val AppsRowGap = 10.dp
private val AppsRowInset = 8.dp

@Composable
fun SourceCard(
    model: SourceCardModel,
    actions: SourceCardActions,
    enabled: Boolean,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
) {
    (val primary, val danger) = MorpheTheme.colors
    val shapes = MorpheTheme.shapes
    val scheme = MaterialTheme.colorScheme
    val source = model.source
    val isBlocked = model.blockedInfo != null
    val on = source.enabled && !isBlocked
    val failed = on && (model.error != null || model.signerChanged)

    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()

    val avatar = rememberSourceAvatar(source)
    val accent = sourceAccent(source, avatar)

    val border by animateColorAsState(
        when {
            isDragging -> primary
            isBlocked || failed -> danger.copy(alpha = 0.5f)
            on && hovered -> accent.copy(alpha = 0.6f)
            on -> accent.copy(alpha = 0.35f)
            hovered -> scheme.outlineVariant.copy(alpha = 0.7f)
            else -> scheme.outlineVariant.copy(alpha = 0.35f)
        }
    )
    val cardBg by animateColorAsState(
        if (on) scheme.surfaceContainer else scheme.surfaceContainer.copy(alpha = 0.35f)
    )
    val contentAlpha by animateFloatAsState(if (on) 1f else 0.5f)

    Column(
        modifier = modifier
            .clip(shapes.large)
            .background(cardBg)
            .outlineBorder(border, shapes.large, enabled = isDragging || isBlocked || failed || MorpheTheme.outlines)
            .hoverable(hover),
    ) {
        Row(
            modifier = Modifier.padding(start = CardPadding, top = CardPadding, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SourceAvatar(
                source = source,
                avatar = avatar,
                tint = accent,
                position = model.position,
                round = hovered && !MorpheTheme.corners.isSharp,
                muted = !on,
                ringColor = cardBg,
            )
            Column(Modifier.weight(1f)) {
                FlowRow(
                    modifier = Modifier.heightIn(min = 21.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = source.name,
                        style = MorpheTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = if (on) scheme.onSurface else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (source.type == PatchSourceType.DEFAULT) {
                        Tag(stringResource(Res.string.source_sheet_builtin))
                    }
                    when {
                        isBlocked -> Tag(stringResource(Res.string.source_card_blocked_tag), color = danger)
                        !on -> Tag(stringResource(Res.string.source_card_disabled_tag))
                        failed -> Tag(stringResource(Res.string.failed), color = danger)
                    }
                }

                val sizeText = model.details?.sizeBytes?.let { humanSize(it) }
                val updatedMillis = model.details?.releasedAtMillis
                if (on && !model.signerChanged && model.error == null && (sizeText != null || updatedMillis != null)) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (sizeText != null) {
                            Text(
                                text = sizeText,
                                style = metaStyle(),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        if (sizeText != null && updatedMillis != null) {
                            Box(
                                Modifier
                                    .size(3.dp)
                                    .clip(pill())
                                    .background(scheme.outlineVariant)
                            )
                        }
                        if (updatedMillis != null) {
                            MorpheTooltip(text = fullDate(updatedMillis)) {
                                Text(
                                    text = relativeOrShortDate(updatedMillis, capitalized = false, compact = false),
                                    style = metaStyle(),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (on && actions.onRefresh != null) {
                SourceRefreshButton(
                    sourceName = source.name,
                    spinning = model.isLoading,
                    enabled = enabled && !model.isLoading,
                    onClick = actions.onRefresh,
                )
            }
            val switchLabel = stringResource(Res.string.source_card_enable_description, source.name)
            val locked = on && model.isLastEnabled
            MorpheTooltip(text = stringResource(Res.string.source_card_last_enabled), enabled = locked) {
                MorpheSwitch(
                    checked = on,
                    onCheckedChange = actions.onToggleEnabled,
                    accentColor = accent,
                    enabled = enabled && !locked && !isBlocked,
                    modifier = Modifier
                        .scale(0.8f)
                        .semantics { contentDescription = switchLabel },
                )
            }
            SourceMenuButton(model = model, actions = actions, enabled = enabled)
        }

        when {
            isBlocked -> {
                val blockedLabel = stringResource(Res.string.source_card_blocked_tag)
                val blockedReason = model.blockedInfo.reason?.trim()?.takeIf { it.isNotEmpty() }
                    ?.replaceFirstChar { it.uppercaseChar() }
                val blockedText = if (blockedReason != null) "$blockedLabel: $blockedReason" else blockedLabel
                Notice(text = blockedText, icon = MorpheIcons.Block)
                Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
            }
            on -> {
                Column(Modifier.alpha(contentAlpha)) {
                    when {
                        model.signerChanged -> Notice(
                            text = stringResource(Res.string.sources_management_signing_key_changed_hint),
                            icon = MorpheIcons.GppBad,
                        )
                        model.error != null -> Notice(text = model.error, icon = MorpheIcons.Error)
                        else -> {
                            val busy = model.isLoading || model.details == null
                            Facts(
                                model = model,
                                busy = busy,
                                onOpenPatches = actions.onOpenPatches?.takeIf { enabled },
                                onOpenVersions = actions.onOpenVersions?.takeIf { enabled },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
            }
            else -> DisabledBody(Modifier.weight(1f).alpha(contentAlpha))
        }

        ChannelRow(
            model = model,
            enabled = on && enabled && !model.isLoading,
            onChange = actions.onChannelChange,
            modifier = Modifier.alpha(contentAlpha),
        )
        Spacer(Modifier.height(16.dp))
        if (on || (isBlocked && actions.onRemove != null)) {
            Footer(model, actions, enabled)
        }
    }
}

@Composable
private fun SourceRefreshButton(sourceName: String, spinning: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val rotation = if (spinning) {
        val transition = rememberInfiniteTransition()
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        ).value
    } else {
        0f
    }
    MorpheTooltip(text = stringResource(Res.string.source_card_refresh_tooltip)) {
        MorpheIconButton(
            icon = MorpheIcons.Refresh,
            contentDescription = stringResource(Res.string.source_card_refresh_description, sourceName),
            onClick = onClick,
            enabled = enabled,
            size = MorpheIconButtonSize.COMPACT,
            variant = MorpheIconButtonVariant.GHOST,
            iconModifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
private fun DisabledBody(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shapes = MorpheTheme.shapes
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = CardPadding, end = CardPadding, top = 12.dp, bottom = 8.dp)
            .heightIn(min = DisabledBodyMinHeight),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(shapes.medium)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.08f))
                    .outlineBorder(scheme.outlineVariant.copy(alpha = 0.5f), shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MorpheIcons.PowerSettingsNew,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = stringResource(Res.string.source_card_disabled),
                style = MorpheTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Tag(text: String, color: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    val c = color ?: scheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .height(19.dp)
            .clip(pill())
            .then(if (color != null) Modifier.background(c.copy(alpha = 0.1f)) else Modifier)
            .outlineBorder(c.copy(alpha = if (color != null) 0.4f else 0.25f), pill(), enabled = color == null || MorpheTheme.outlines)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MorpheTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = c, maxLines = 1)
    }
}

@Composable
private fun Facts(
    model: SourceCardModel,
    busy: Boolean,
    onOpenPatches: (() -> Unit)?,
    onOpenVersions: (() -> Unit)?,
) {
    val details = model.details.takeUnless { busy }
    val fingerprint = model.signingKeyFingerprint?.takeIf { it.isNotBlank() }
    Column(Modifier.padding(start = CardPadding, end = CardPadding, top = 16.dp)) {
        Divider()
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp).offset(x = -FactInset).height(IntrinsicSize.Min),
        ) {
            Fact(
                label = stringResource(Res.string.source_card_patches),
                onClick = onOpenPatches?.takeIf { details != null },
                tip = stringResource(Res.string.source_card_browse_patches_tip),
                trailing = MorpheIcons.KeyboardArrowRight,
            ) {
                if (details == null) Shimmer() else FactValue(FormatUtils.formatCount(details.patchCount.toLong(), currentLocale()))
            }
            VerticalDivider()
            var badgeHoveredCount by remember { mutableStateOf(0) }
            val onBadgeHoverChanged = remember {
                { hovered: Boolean -> badgeHoveredCount = (badgeHoveredCount + if (hovered) 1 else -1).coerceAtLeast(0) }
            }
            // Signed shows only when it fits whole beside Version, so Version is never cut short for it.
            VersionWithSigned(Modifier.weight(1f, fill = false)) {
                Fact(
                    label = stringResource(Res.string.source_card_version),
                    onClick = onOpenVersions?.takeIf { details != null && model.source.type != PatchSourceType.LOCAL },
                    tip = stringResource(Res.string.source_card_browse_versions_tip),
                    tipEnabled = badgeHoveredCount == 0,
                    trailing = MorpheIcons.KeyboardArrowRight,
                    labelContent = {
                        (val primary, val warning) = MorpheTheme.colors
                        if (details?.isPinned == true) {
                            VersionBadgeIcon(
                                icon = MorpheIcons.PushPin,
                                contentDescription = stringResource(Res.string.source_card_pinned),
                                tooltip = stringResource(Res.string.source_card_pinned),
                                tint = primary,
                                onHoverChanged = onBadgeHoverChanged,
                            )
                        }
                        if (model.source.type == PatchSourceType.LOCAL) {
                            VersionBadgeIcon(
                                icon = MorpheIcons.Folder,
                                contentDescription = stringResource(Res.string.version_label_local),
                                tooltip = stringResource(Res.string.version_label_local),
                                tint = channelColor(Channel.LOCAL),
                                onHoverChanged = onBadgeHoverChanged,
                            )
                        } else if (model.isPullRequest) {
                            VersionBadgeIcon(
                                icon = MorpheIcons.PullRequest,
                                contentDescription = stringResource(Res.string.source_card_pull_request),
                                tooltip = stringResource(Res.string.source_card_pull_request),
                                tint = channelColor(Channel.PRERELEASE),
                                onHoverChanged = onBadgeHoverChanged,
                            )
                        }
                        if (details?.isOffline == true) {
                            VersionBadgeIcon(
                                icon = MorpheIcons.CloudOff,
                                contentDescription = stringResource(Res.string.source_card_cached),
                                tooltip = stringResource(Res.string.source_card_cached_tip),
                                tint = warning,
                                onHoverChanged = onBadgeHoverChanged,
                            )
                        }
                    },
                ) {
                    if (busy) {
                        Shimmer()
                    } else {
                        FactValue(model.version ?: "—")
                    }
                }
                if (fingerprint != null) {
                    VerticalDivider()
                    SignedFact(
                        fingerprint = fingerprint,
                        key = model.signingKey,
                    )
                }
            }
            VerticalDivider()
            if (details == null || details.apps.isEmpty()) {
                Fact(label = stringResource(Res.string.source_card_apps)) {
                    if (details == null) Shimmer() else FactValue("0")
                }
            } else {
                AppsFact(apps = details.apps)
            }
        }
    }
}

@Composable
private fun VersionBadgeIcon(
    icon: ImageVector,
    contentDescription: String,
    tooltip: String,
    tint: Color,
    iconSize: Dp = 12.5.dp,
    onHoverChanged: (Boolean) -> Unit = {},
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    DisposableEffect(hovered) {
        onHoverChanged(hovered)
        onDispose { if (hovered) onHoverChanged(false) }
    }
    MorpheTooltip(text = tooltip) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f))
                .hoverable(hover),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Places Version, then the divider and Signed after it only when they fit at full width.
 * Otherwise they're left out and Version gets the whole space, ending in an ellipsis if needed.
 */
@Composable
private fun VersionWithSigned(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val version = measurables.first().measure(loose)
        val signed = measurables.drop(1).map { it.measure(loose) }
        val fits = version.width + signed.sumOf { it.width } <= constraints.maxWidth
        val placeables = if (fits) listOf(version) + signed else listOf(version)
        layout(
            constraints.constrainWidth(placeables.sumOf { it.width }),
            constraints.constrainHeight(placeables.maxOf { it.height }),
        ) {
            var x = 0
            placeables.forEach {
                it.placeRelative(x, 0)
                x += it.width
            }
        }
    }
}

@Composable
private fun SignedFact(
    fingerprint: String,
    key: String?,
    modifier: Modifier = Modifier,
) {
    val copyValue = key?.takeIf { it.isNotBlank() } ?: fingerprint
    var copied by remember(copyValue) { mutableStateOf(false) }
    val preview = remember(fingerprint) {
        val clean = fingerprint.replace(" ", "").trim()
        if (clean.length > 4) "${clean.take(4)}…" else clean
    }
    val tip = if (copied) stringResource(Res.string.copied)
    else stringResource(Res.string.source_card_signed_tip, fingerprint)

    Fact(
        label = stringResource(Res.string.source_card_signed),
        modifier = modifier,
        tip = tip,
        onClick = {
            try {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(copyValue), null)
                copied = true
            } catch (_: Exception) {}
        },
    ) {
        Text(
            text = preview,
            style = MorpheTheme.typography.codeSmall.copy(fontWeight = FontWeight.Medium),
            color = LocalFactTint.current.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Icon(
            imageVector = if (copied) MorpheIcons.Check else MorpheIcons.ContentCopy,
            contentDescription = null,
            tint = if (copied) MorpheTheme.colors.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun Fact(
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tip: String? = null,
    tipEnabled: Boolean = true,
    trailing: ImageVector? = null,
    expanded: Boolean = false,
    labelContent: (@Composable RowScope.() -> Unit)? = null,
    value: @Composable RowScope.() -> Unit,
) {
    val colors = MorpheTheme.colors
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val active = onClick != null && (hovered || expanded)
    val tint by animateColorAsState(if (active) colors.primary else MaterialTheme.colorScheme.onSurface)
    val chevronShift by animateDpAsState(if (active && !expanded && trailing == MorpheIcons.KeyboardArrowRight) 2.dp else 0.dp)
    val body = @Composable { outerModifier: Modifier ->
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = outerModifier
                .clip(MorpheTheme.shapes.small)
                .background(if (active) colors.primary.copy(alpha = 0.08f) else Color.Transparent)
                .then(
                    if (onClick != null) Modifier.hoverable(hover).handCursor().clickable(
                        interactionSource = hover,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                    else Modifier
                )
                .padding(horizontal = FactInset, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.height(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Label(label)
                labelContent?.invoke(this)
            }
            Row(
                modifier = Modifier.padding(top = 4.dp).height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompositionLocalProvider(LocalFactTint provides tint) { value() }
                if (onClick != null && trailing != null) {
                    val rotation by animateFloatAsState(if (expanded) 180f else 0f, spring(dampingRatio = 0.6f))
                    Icon(
                        trailing,
                        contentDescription = null,
                        tint = if (active) colors.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp).offset(x = chevronShift).rotate(rotation),
                    )
                }
            }
        }
    }
    if (tip != null && onClick != null) {
        MorpheTooltip(text = tip, enabled = tipEnabled, modifier = modifier) { body(Modifier) }
    } else {
        body(modifier)
    }
}

private val LocalFactTint = compositionLocalOf { Color.Unspecified }

@Composable
private fun RowScope.FactValue(text: String) {
    val tint = LocalFactTint.current.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface
    Text(
        text,
        style = MorpheTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
    )
}

@Composable
private fun AppsFact(apps: List<SourceApp>) {
    var open by remember { mutableStateOf(false) }
    var anchorHeight by remember { mutableStateOf(0) }
    Box(Modifier.onSizeChanged { anchorHeight = it.height }) {
        Fact(
            label = stringResource(Res.string.source_card_apps),
            onClick = { open = !open },
            tip = stringResource(Res.string.source_card_browse_apps_tip),
            trailing = MorpheIcons.KeyboardArrowDown,
            expanded = open,
        ) {
            FactValue(FormatUtils.formatCount(apps.size.toLong(), currentLocale()))
        }
        if (open) {
            MorphePopupSurface(
                onDismiss = { open = false },
                offsetY = anchorHeight,
                alignEnd = false,
                width = AppsPopupWidth,
                scrollable = false,
            ) {
                AppsPopupContent(apps)
            }
        }
    }
}

@Composable
private fun AppsPopupContent(apps: List<SourceApp>) {
    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim()
    val shown = remember(apps, trimmedQuery) {
        if (trimmedQuery.isEmpty()) apps
        else apps.filter { (val packageName, val displayName) -> displayName.contains(trimmedQuery, ignoreCase = true) || packageName.contains(trimmedQuery, ignoreCase = true) }
    }
    val listState = rememberLazyListState()
    val scrollbar = MorpheScrollbarStyle()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val scrolls by remember { derivedStateOf { listState.canScrollForward || listState.canScrollBackward } }
    val rowPadding = PaddingValues(start = AppsRowInset, end = AppsRowInset + if (scrolls) scrollbar.thickness + AppsPopupGap else 0.dp)

    Column(
        modifier = Modifier.padding(AppsPopupInset),
        verticalArrangement = Arrangement.spacedBy(AppsPopupGap),
    ) {
        SlimSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(Res.string.source_card_search_apps, apps.size),
        )
        if (shown.isEmpty()) {
            MorpheSearchEmptyState(
                compact = true,
                subtitle = if (trimmedQuery.isNotEmpty()) {
                    stringResource(Res.string.home_list_no_apps_match, trimmedQuery)
                } else {
                    null
                },
                icon = if (trimmedQuery.isNotEmpty()) MorpheIcons.Search else null,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(rowPadding), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pluralStringResource(Res.plurals.versions_app_count, shown.size, shown.size), style = metaStyle(), color = muted)
                Text(stringResource(Res.string.source_card_patches), style = metaStyle(), color = muted)
            }
            Box(Modifier.fillMaxWidth().heightIn(max = AppsListMaxHeight)) {
                LazyColumn(
                    state = listState,
                    contentPadding = rowPadding,
                ) {
                    items(shown, key = { it.packageName }) { app ->
                        Row(
                            Modifier.fillMaxWidth().height(AppsRowHeight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppsRowGap),
                        ) {
                            AppTile(app)
                            Text(
                                app.displayName,
                                style = MorpheTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(app.patchCount.toString(), style = metaStyle(), color = muted)
                        }
                    }
                }
                if (scrolls) {
                    VerticalScrollbar(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        adapter = rememberScrollbarAdapter(listState),
                        style = scrollbar,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTile(app: SourceApp) {
    val icon = rememberAppIcon(emptyList(), app.packageName)
    val fadeIn = rememberAppIconFadeIn(icon)
    val shape = RoundedCornerShape(if (MorpheTheme.corners.isSharp) 2.dp else 6.dp)
    MorpheTooltip(text = app.displayName) {
        Box(contentAlignment = Alignment.Center) {
            // A fetched icon fades in over the monogram
            if (icon.bitmap == null || fadeIn.isFading) AppTileMonogram(app, shape)
            if (icon.bitmap != null) {
                Image(
                    bitmap = icon.bitmap,
                    contentDescription = app.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(shape)
                        .graphicsLayer { alpha = fadeIn.alpha },
                )
            }
        }
    }
}

internal fun resolveAppTileTint(
    packageName: String,
    iconColorHex: String?,
    dark: Boolean,
    isMonochrome: Boolean,
    primary: Color,
): Color {
    if (isMonochrome) return primary
    val fallback = hueColor(hashHue(packageName), 0.55f, dark)
    return parseHexColor(iconColorHex, fallback).let { c ->
        if (dark && c.luminance() < 0.18f) fallback else c
    }
}

@Composable
private fun AppTileMonogram(app: SourceApp, shape: Shape) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tint = resolveAppTileTint(app.packageName, app.iconColorHex, dark, MorpheTheme.isMonochrome, MorpheTheme.colors.primary)
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.16f))
            .outlineBorder(tint.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            monogram(app.displayName),
            style = MorpheTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
            color = tint,
        )
    }
}

@Composable
private fun ChannelRow(
    model: SourceCardModel,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val fixedNote = when {
        model.source.type == PatchSourceType.LOCAL -> stringResource(
            if (model.source.filePath?.let { File(it).isDirectory } == true) Res.string.source_card_loads_newest
            else Res.string.source_card_updates_manual
        )
        model.isPullRequest -> stringResource(Res.string.source_card_loads_pr)
        !model.supportsPrerelease -> stringResource(Res.string.source_card_loads_json)
        model.details?.isOffline == true -> stringResource(Res.string.source_card_cached_tip)
        else -> null
    }
    Row(
        modifier = modifier.padding(horizontal = CardPadding).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (fixedNote != null) 8.dp else 14.dp),
    ) {
        if (fixedNote != null) {
            Icon(
                imageVector = MorpheIcons.Info,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = fixedNote,
                style = MorpheTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                stringResource(Res.string.source_card_channel),
                style = MorpheTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            MorpheChannelSwitch(
                preRelease = model.source.usePreRelease,
                enabled = enabled,
                onChange = onChange,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Notice(text: String, icon: ImageVector) {
    val colors = MorpheTheme.colors
    Row(
        modifier = Modifier
            .padding(start = CardPadding, end = CardPadding, top = 18.dp)
            .fillMaxWidth()
            .clip(MorpheTheme.shapes.medium)
            .background(colors.danger.copy(alpha = 0.08f))
            .outlineBorder(colors.danger.copy(alpha = 0.3f), MorpheTheme.shapes.medium)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.danger, modifier = Modifier.padding(top = 1.dp).size(16.dp))
        Text(text, style = MorpheTheme.typography.bodySmall.copy(lineHeight = 18.sp), color = colors.danger, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Footer(model: SourceCardModel, actions: SourceCardActions, enabled: Boolean) {
    val type = model.source.type
    val on = model.source.enabled
    (val primary, val danger) = MorpheTheme.colors
    val uriHandler = LocalUriHandler.current
    val repoUrl = remember(model.source.url, model.details?.pageUrl) {
        model.source.url?.let(SourceUrl::parse)?.repositoryUrl
            ?: model.details?.pageUrl?.let(SourceUrl::parse)?.repositoryUrl
            ?: model.source.url?.takeIf { it.startsWith("http", ignoreCase = true) }
    }
    val openRepo: (() -> Unit)? = repoUrl?.let { url ->
        { uriHandler.openUri(url) }
    }
    val isBlocked = model.blockedInfo != null
    val hasUpdate = on && model.updateVersion != null && !model.isLoading
    val hasAction = (isBlocked && actions.onRemove != null) ||
        type == PatchSourceType.LOCAL || (on && (model.signerChanged || model.error != null)) ||
        model.isPullRequest || hasUpdate || openRepo != null
    if (!hasAction) return
    FooterBar(highlighted = on && model.updateVersion != null && !model.isLoading && model.error == null) {
        when {
            isBlocked && actions.onRemove != null -> FooterAction(actions.onRemove, enabled, Modifier.weight(1f)) {
                FooterIcon(MorpheIcons.Delete, danger, size = 16.dp)
                FooterLabel(stringResource(Res.string.remove), danger)
                Spacer(Modifier.weight(1f))
            }
            type == PatchSourceType.LOCAL -> FooterAction(actions.onShowInFolder, enabled, Modifier.weight(1f)) {
                FooterLabel(stringResource(Res.string.source_card_show_in_folder))
                model.details?.fileName?.let { FooterHint(it, Modifier.weight(1f)) } ?: Spacer(Modifier.weight(1f))
                FooterIcon(MorpheIcons.OpenInNew)
            }
            on && model.signerChanged -> FooterAction(actions.onReviewSigner, enabled, Modifier.weight(1f)) {
                FooterLabel(stringResource(Res.string.source_card_review_key), danger)
                Spacer(Modifier.weight(1f))
                FooterIcon(MorpheIcons.KeyboardArrowRight, danger)
            }
            on && model.error != null -> FooterAction(actions.onRetry, enabled, Modifier.weight(1f)) {
                FooterIcon(MorpheIcons.Refresh, size = 16.dp)
                FooterLabel(stringResource(Res.string.source_card_retry))
                Spacer(Modifier.weight(1f))
            }
            model.isPullRequest -> FooterAction(actions.onOpenPullRequest, true, Modifier.weight(1f)) {
                FooterLabel(stringResource(Res.string.source_card_open_pull_request))
                Spacer(Modifier.weight(1f))
                FooterIcon(MorpheIcons.OpenInNew)
            }
            hasUpdate -> {
                FooterAction(actions.onFollowLatest, enabled, Modifier.weight(1f)) {
                    FooterIcon(MorpheIcons.ArrowUpward, size = 15.dp, nudgeUp = true)
                    FooterLabel(stringResource(Res.string.source_card_update_to, model.updateVersion))
                }
                if (openRepo != null) {
                    Box(Modifier.padding(vertical = 12.dp).fillMaxHeight().width(1.dp).background(primary.copy(alpha = 0.22f)))
                    FooterAction(openRepo, enabled) {
                        FooterLabel(stringResource(Res.string.source_card_open_repo))
                        FooterIcon(MorpheIcons.OpenInNew)
                    }
                }
            }
            openRepo != null -> FooterAction(openRepo, enabled, Modifier.weight(1f)) {
                FooterLabel(stringResource(Res.string.source_card_open_repo))
                Spacer(Modifier.weight(1f))
                FooterIcon(MorpheIcons.OpenInNew)
            }
        }
    }
}

private val LocalFooterHovered = compositionLocalOf { false }

@Composable
private fun FooterBar(highlighted: Boolean, content: @Composable RowScope.() -> Unit) {
    val colors = MorpheTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Divider(if (highlighted) colors.primary.copy(alpha = 0.22f) else null)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(if (highlighted) colors.primary.copy(alpha = 0.09f) else Color.Transparent),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun FooterAction(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MorpheTheme.colors
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val bg by animateColorAsState(if (hovered && enabled) colors.primary.copy(alpha = 0.06f) else Color.Transparent)
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(bg)
            .hoverable(hover)
            .then(if (enabled) Modifier.handCursor().clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = CardPadding, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompositionLocalProvider(LocalFooterHovered provides (hovered && enabled)) { content() }
    }
}

@Composable
private fun FooterLabel(text: String, color: Color = MorpheTheme.colors.primary) {
    Text(
        text,
        style = MorpheTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FooterHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = metaStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun FooterIcon(
    icon: ImageVector,
    color: Color = MorpheTheme.colors.primary,
    size: Dp = 18.dp,
    nudgeUp: Boolean = false,
) {
    val hovered = LocalFooterHovered.current
    val shift by animateDpAsState(if (hovered) (if (nudgeUp) (-2).dp else 3.dp) else 0.dp, spring(dampingRatio = 0.5f))
    Icon(
        icon,
        contentDescription = null,
        tint = color,
        modifier = Modifier
            .size(size)
            .offset(x = if (nudgeUp) 0.dp else shift, y = if (nudgeUp) shift else 0.dp),
    )
}

@Composable
private fun SourceMenuButton(model: SourceCardModel, actions: SourceCardActions, enabled: Boolean) {
    val isBlocked = model.blockedInfo != null
    val canReportIssue = !isBlocked && actions.onReportIssue != null
    val canEdit = model.source.deletable && !isBlocked
    if (!canReportIssue && !canEdit && actions.onRemove == null) return
    MorpheOverflowMenu(
        contentDescription = stringResource(Res.string.source_card_more_description),
        enabled = enabled,
    ) { close ->
        if (canReportIssue) {
            MorpheMenuItem(MorpheIcons.BugReport, stringResource(Res.string.source_card_report_issue)) { close(); actions.onReportIssue.invoke() }
        }
        if (canEdit) {
            MorpheMenuItem(MorpheIcons.Edit, stringResource(Res.string.source_sheet_edit_description)) { close(); actions.onEdit() }
        }
        if (actions.onRemove != null) {
            if (canReportIssue || canEdit) MorpheMenuDivider()
            MorpheMenuItem(MorpheIcons.Delete, stringResource(Res.string.remove), danger = true) { close(); actions.onRemove.invoke() }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MorpheTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun metaStyle() = MorpheTheme.typography.bodySmall.copy(fontSize = 12.sp)

@Composable
private fun Divider(color: Color? = null) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(color ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)))
}

@Composable
private fun VerticalDivider() {
    Box(Modifier.padding(vertical = 10.dp, horizontal = 8.dp).fillMaxHeight().width(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)))
}

@Composable
internal fun Shimmer(width: Dp = 56.dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition()
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            tween(700),
            RepeatMode.Reverse,
        ),
    )
    Box(
        modifier
            .width(width)
            .height(10.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f * alpha)),
    )
}

private fun monogram(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
