/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.engine.AppUpdateCheck
import app.morphe.engine.util.formatFileSize
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheBanner
import app.morphe.gui.ui.components.MorpheBannerProgressRing
import app.morphe.gui.ui.components.MorpheBannerTone
import app.morphe.gui.ui.components.MorpheButton
import app.morphe.gui.ui.components.MorpheButtonSize
import app.morphe.gui.ui.components.MorpheButtonVariant
import app.morphe.gui.ui.components.SlimSearchField
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.components.rememberLabelColumnWidth
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.LocalReducedMotion
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.util.currentLocale
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val SidebarWidth = 240.dp
private val FooterKeyMinWidth = 48.dp
private const val HOVER_ALPHA = 0.03f
private const val FOOTER_HOVER_ALPHA = 0.05f
private const val CHAPTER_REVEAL_DELAY = 90
private const val CHAPTER_FADE_MILLIS = 220
private const val CHAPTER_SLIDE_MILLIS = 300
private val CHAPTER_SLIDE = 6.dp
private const val ACTIVE_RIBBON_ALPHA = 0.10f
private const val FINGERPRINT_EDGE = 5

/** Compact category title at the top of the settings page, matching the rest of Morphe. */
@Composable
fun SettingsCategoryHeader(
    category: SettingsCategory,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(category.titleRes),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** Shown while a patch runs: what's locked, and how far along it is. */
@Composable
fun SettingsLockBanner(
    appName: String?,
    progress: Float,
    onViewProgress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val percent = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
    MorpheBanner(
        title = appName?.let { stringResource(Res.string.settings_lock_title, it) }
            ?: stringResource(Res.string.settings_lock_title_unknown),
        subtitle = stringResource(Res.string.settings_lock_description),
        tone = MorpheBannerTone.Warning,
        badge = percent,
        badgeKey = {},
        leading = {
            MorpheBannerProgressRing(progress = progress) {
                Icon(
                    imageVector = MorpheIcons.Lock,
                    contentDescription = null,
                    tint = MorpheTheme.colors.warning,
                    modifier = Modifier.size(14.dp),
                )
            }
        },
        actions = onViewProgress?.let { open ->
            {
                MorpheButton(
                    label = stringResource(Res.string.settings_lock_view_progress),
                    variant = MorpheButtonVariant.GHOST,
                    size = MorpheButtonSize.COMPACT,
                    onClick = open,
                )
            }
        },
        modifier = modifier,
    )
}

/** What the sidebar footer shows: the app, the device, the cache and the signing key at a glance. */
data class SettingsStatus(
    val version: String,
    val update: AppUpdateCheck?,
    val deviceName: String?,
    val adbRunning: Boolean,
    val cacheBytes: Long?,
)

/** The settings sidebar: search, the three categories with their sections, and a status footer. */
@Composable
fun SettingsSidebar(
    state: SettingsPageState,
    health: SettingsHealth,
    status: SettingsStatus,
    storage: SettingsStorageState,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(SidebarWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f))
            .padding(top = 18.dp, bottom = 16.dp),
    ) {
        SettingsSearchField(state, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SettingsCategory.entries.forEach { category ->
                SettingsCategoryEntry(
                    category = category,
                    state = state,
                    health = health,
                )
            }
        }
        SettingsStatusFooter(
            state = state,
            health = health,
            status = status,
            storage = storage,
            onOpenStorage = onOpenStorage,
        )
    }
}

/** The settings search field. */
@Composable
fun SettingsSearchField(
    state: SettingsPageState,
    modifier: Modifier = Modifier,
) {
    SlimSearchField(
        value = state.query,
        onValueChange = { state.query = it },
        placeholder = stringResource(Res.string.settings_search_placeholder),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun SettingsCategoryEntry(
    category: SettingsCategory,
    state: SettingsPageState,
    health: SettingsHealth,
) {
    val selected = !state.isSearching && state.category == category
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val pressed by hover.collectIsPressedAsState()
    val colors = MorpheTheme.colors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(
        if (MorpheTheme.corners.isSharp) MorpheTheme.corners.small else MorpheTheme.corners.medium,
    )
    val targetBg = when {
        selected && pressed -> colors.primary.copy(alpha = 0.22f)
        selected && hovered -> colors.primary.copy(alpha = 0.18f)
        selected -> colors.primary.copy(alpha = MorpheTheme.alphas.active)
        pressed -> onSurface.copy(alpha = 0.10f)
        hovered -> onSurface.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val bgColor by animateColorAsState(targetBg, MorpheMotion.fastTween(), label = "categoryPillBg")
    val contentColor = if (selected) colors.primary else muted
    val reducedMotion = LocalReducedMotion.current
    val chevron by animateFloatAsState(
        targetValue = if (selected) 90f else 0f,
        animationSpec = if (reducedMotion) snap() else MorpheMotion.revealTween(MorpheMotion.DURATION_REVEAL_SHORT),
        label = "categoryChevron",
    )
    val slideOffset = with(LocalDensity.current) { CHAPTER_SLIDE.roundToPx() }
    val hits = if (state.isSearching) state.searchHits.count { it.section.category == category } else 0

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgColor)
                .outlineBorder(
                    color = colors.primary.copy(alpha = 0.28f),
                    shape = shape,
                    enabled = selected && MorpheTheme.outlines,
                )
                .hoverable(hover)
                .handCursor()
                .clickable(interactionSource = hover, indication = null, role = Role.Tab) { state.open(category) }
                .semantics { this.selected = selected }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .background(
                        color = if (selected) colors.primary else Color.Transparent,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(category.titleRes),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) onSurface else contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            when {
                state.isSearching -> if (hits > 0) {
                    MorpheBadge(text = "$hits", tone = MorpheBadgeTone.Primary)
                }
                else -> Icon(
                    imageVector = MorpheIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = muted.copy(alpha = MorpheTheme.alphas.secondaryText),
                    modifier = Modifier.size(16.dp).rotate(chevron),
                )
            }
        }
        AnimatedVisibility(
            visible = selected,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(MorpheMotion.revealTween(), expandFrom = Alignment.Top),
            exit = if (reducedMotion) ExitTransition.None else {
                shrinkVertically(MorpheMotion.revealTween(), shrinkTowards = Alignment.Top) + fadeOut(MorpheMotion.mediumTween())
            },
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, top = 4.dp, bottom = 6.dp)) {
                category.sections.forEachIndexed { index, section ->
                    val delay = CHAPTER_REVEAL_DELAY + index * MorpheMotion.REVEAL_STAGGER
                    SettingsChapterLink(
                        modifier = if (reducedMotion) Modifier else Modifier.animateEnterExit(
                            enter = fadeIn(tween(CHAPTER_FADE_MILLIS, delay, MorpheMotion.RevealEasing)) +
                                slideInHorizontally(MorpheMotion.revealTween(CHAPTER_SLIDE_MILLIS, delay)) { -slideOffset },
                            exit = ExitTransition.None,
                        ),
                        section = section,
                        active = state.activeSection == section,
                        problem = health.hasProblem(section),
                        onClick = { state.jumpTo(section) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsChapterLink(
    modifier: Modifier,
    section: SettingsSectionId,
    active: Boolean,
    problem: Boolean,
    onClick: () -> Unit,
) {
    val isPatching by LocalIsPatching.current
    val locked = section.lockedWhilePatching && isPatching
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val primary = MorpheTheme.colors.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val textColor by animateColorAsState(
        when {
            active -> onSurface
            hovered -> onSurface
            else -> muted
        },
        MorpheMotion.fastTween(),
        label = "chapterText",
    )
    val ribbon by animateFloatAsState(if (active) 1f else 0f, MorpheMotion.mediumTween(), label = "chapterRibbon")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onClick)
            .background(
                Brush.horizontalGradient(
                    0f to primary.copy(alpha = ACTIVE_RIBBON_ALPHA * ribbon),
                    0.85f to Color.Transparent,
                ),
            )
            .background(if (hovered && !active) onSurface.copy(alpha = HOVER_ALPHA) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .padding(vertical = 5.dp)
                .background(primary.copy(alpha = ribbon)),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (locked) {
                Icon(
                    imageVector = MorpheIcons.Lock,
                    contentDescription = stringResource(Res.string.settings_locked_while_patching),
                    tint = textColor.copy(alpha = 0.55f),
                    modifier = Modifier.size(11.dp),
                )
            }
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (locked) textColor.copy(alpha = 0.55f) else textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (problem) {
                StatusDot(MorpheTheme.colors.danger)
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color, size: Dp = 6.dp) {
    Box(
        Modifier
            .size(size + 4.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size).clip(CircleShape).background(color))
    }
}

@Composable
private fun SettingsStatusFooter(
    state: SettingsPageState,
    health: SettingsHealth,
    status: SettingsStatus,
    storage: SettingsStorageState,
    onOpenStorage: () -> Unit,
) {
    (val primary, val success, val warning, val danger) = MorpheTheme.colors
    val rule = settingsRuleColor()
    val appKey = stringResource(Res.string.settings_footer_app)
    val deviceKey = stringResource(Res.string.settings_footer_device)
    val diskKey = stringResource(Res.string.settings_footer_disk)
    val signingKey = stringResource(Res.string.settings_footer_key)
    val keyWidth = rememberLabelColumnWidth(listOf(appKey, deviceKey, diskKey, signingKey), footerStyle(), FooterKeyMinWidth)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val problems = health.problems.sortedBy { it.section.ordinal }
            if (problems.isNotEmpty()) {
                FooterLine(onClick = { state.jumpTo(problems.first().section) }) { _ ->
                    StatusDot(danger)
                    Text(
                        text = pluralStringResource(Res.plurals.settings_problems_count, problems.size, problems.size),
                        style = footerStyle(),
                        color = danger,
                    )
                }
            }
            FooterLine(onClick = { state.jumpTo(SettingsSectionId.ABOUT) }) { _ ->
                FooterKey(appKey, keyWidth)
                FooterBody {
                    Text(status.version, style = footerStyle(FontWeight.Medium), color = primary, modifier = Modifier.padding(end = 8.dp))
                    when (status.update) {
                        is AppUpdateCheck.Available -> FooterState(stringResource(Res.string.settings_footer_update), warning)
                        AppUpdateCheck.UpToDate -> FooterState(stringResource(Res.string.settings_footer_latest), success)
                        else -> Unit
                    }
                }
            }
            FooterLine(onClick = { state.jumpTo(SettingsSectionId.ADB) }) { hovered ->
                FooterKey(deviceKey, keyWidth)
                FooterBody {
                    FooterValue(status.deviceName ?: stringResource(Res.string.settings_footer_no_device), hovered)
                    FooterState(
                        text = stringResource(Res.string.settings_footer_adb),
                        color = when {
                            SettingsProblem.ADB_NOT_FOUND in health -> danger
                            status.adbRunning -> success
                            else -> rule
                        },
                    )
                }
            }
            FooterLine(onClick = onOpenStorage) { hovered ->
                FooterKey(diskKey, keyWidth)
                FooterBody {
                    FooterValue(
                        text = status.cacheBytes?.let { stringResource(Res.string.settings_footer_cache, formatFileSize(it, currentLocale())) } ?: "…",
                        hovered = hovered,
                    )
                    SettingsStorageBar(storage, Modifier.width(36.dp))
                }
            }
            FooterLine(onClick = { state.jumpTo(SettingsSectionId.SIGNING) }) { hovered ->
                FooterKey(signingKey, keyWidth)
                FooterBody {
                    FooterValue(
                        text = signingKeyLabel(health),
                        hovered = hovered,
                        color = if (SettingsProblem.KEYSTORE_LOCKED in health) danger else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun signingKeyLabel(health: SettingsHealth): String {
    val kind = stringResource(if (health.usesDefaultKeystore) Res.string.settings_footer_key_default else Res.string.settings_footer_key_custom)
    val fingerprint = health.signingKey?.sha256Fingerprint?.takeIf { it.length > FINGERPRINT_EDGE * 2 }
        ?.let { "${it.take(FINGERPRINT_EDGE)}…${it.takeLast(2)}" }
    return if (fingerprint != null) "$kind · $fingerprint" else kind
}

@Composable
private fun footerStyle(weight: FontWeight = FontWeight.Normal) =
    MorpheTheme.typography.labelSmall.copy(fontWeight = weight)

@Composable
private fun FooterLine(onClick: () -> Unit, content: @Composable RowScope.(hovered: Boolean) -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val background by animateColorAsState(
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (hovered) FOOTER_HOVER_ALPHA else 0f),
        MorpheMotion.mediumTween(),
        label = "footerHover",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 26.dp)
            .clip(MorpheTheme.shapes.extraSmall)
            .background(background)
            .hoverable(hover)
            .handCursor()
            .clickable(interactionSource = hover, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content(hovered)
    }
}

@Composable
private fun RowScope.FooterBody(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun FooterValue(text: String, hovered: Boolean, color: Color? = null) {
    val resting = MaterialTheme.colorScheme.onSurfaceVariant
    val animated by animateColorAsState(
        if (hovered) MaterialTheme.colorScheme.onSurface else resting,
        MorpheMotion.mediumTween(),
        label = "footerValue",
    )
    Text(
        text = text,
        style = footerStyle(),
        color = color ?: animated,
        modifier = Modifier.padding(end = 8.dp),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FooterKey(text: String, width: Dp) {
    Text(
        text = text,
        style = footerStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.tertiaryText),
        modifier = Modifier.width(width),
    )
}

@Composable
private fun FooterState(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text, style = footerStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shown when nothing matches the search. */
@Composable
fun SettingsNoResults(query: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MorpheIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = stringResource(Res.string.settings_search_no_results_for, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
