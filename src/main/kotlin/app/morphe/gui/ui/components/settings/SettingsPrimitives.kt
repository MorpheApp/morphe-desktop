/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.morphe.gui.LocalIsPatching
import app.morphe.gui.ui.components.MorpheBadge
import app.morphe.gui.ui.components.MorpheBadgeTone
import app.morphe.gui.ui.components.MorpheDropdown
import app.morphe.gui.ui.components.MorpheDropdownItem
import app.morphe.gui.ui.components.MorpheIconButton
import app.morphe.gui.ui.components.MorpheIconButtonSize
import app.morphe.gui.ui.components.MorpheIconButtonVariant
import app.morphe.gui.ui.components.MorpheSegment
import app.morphe.gui.ui.components.MorpheSegmentedControl
import app.morphe.gui.ui.components.MorpheSwitch
import app.morphe.gui.ui.components.MorpheTooltip
import app.morphe.gui.ui.components.handCursor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.icons.autoMirrored
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.gui.ui.theme.outlineBorder
import app.morphe.gui.ui.theme.outlineStroke
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Returns true if every whitespace-separated word in [query] appears in [texts] (case-insensitive). */
fun matchesSettingQuery(query: String, vararg texts: String): Boolean =
    matchesSettingQuery(query, texts.asList())

fun matchesSettingQuery(query: String, texts: List<String>): Boolean {
    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    val corpus = texts.joinToString("\n").lowercase()
    return tokens.all { token -> corpus.contains(token) }
}

/** The search query the settings rows filter themselves by. Blank outside of a search. */
val LocalSettingsSearchQuery = compositionLocalOf { "" }

/** True inside a section that is locked while a patch is running. */
val LocalSettingsLocked = compositionLocalOf { false }

@Stable
internal class SettingsSectionInfo(
    val id: SettingsSectionId?,
    val title: String,
    val matches: MutableMap<Any, Int>,
)

internal val LocalSettingsSection = staticCompositionLocalOf<SettingsSectionInfo?> { null }

private val RowStartPadding = 28.dp
private val ChildStartPadding = 54.dp
private val RowVerticalPadding = 18.dp
private val WrapControlsBelow = 560.dp
private val DescriptionMaxWidth = 480.dp
private val SectionGap = 56.dp
private const val RULE_ALPHA = 0.55f
private const val HOVER_ALPHA = 0.028f
private const val GLOW_ALPHA = 0.14f
private const val PROBLEM_TINT_ALPHA = 0.05f

@Composable
internal fun settingsRuleColor(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = RULE_ALPHA)

// region Card stacking (used outside the settings page)

internal enum class SegmentPosition { SINGLE, FIRST, MIDDLE, LAST }

@Composable
internal fun rememberSegmentShape(position: SegmentPosition): Shape {
    val isSharp = MorpheTheme.corners.isSharp
    val targetTop = when {
        isSharp -> 2.dp
        position == SegmentPosition.SINGLE || position == SegmentPosition.FIRST -> 14.dp
        else -> 4.dp
    }
    val targetBottom = when {
        isSharp -> 2.dp
        position == SegmentPosition.SINGLE || position == SegmentPosition.LAST -> 14.dp
        else -> 4.dp
    }
    val topRadius by animateDpAsState(targetTop, MorpheMotion.fastTween(), label = "segmentTopRadius")
    val bottomRadius by animateDpAsState(targetBottom, MorpheMotion.fastTween(), label = "segmentBottomRadius")
    return RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )
}

// endregion

@PublishedApi
internal data class SegmentEntry(
    val key: Any?,
    val visible: Boolean,
    val row: SettingsRowMeta?,
    val content: @Composable (Shape) -> Unit,
)

/** What a settings row tells the page about itself: search text and whether it's off its default. */
@Immutable
@PublishedApi
internal data class SettingsRowMeta(
    val title: String,
    val searchTexts: List<String>,
    val changed: Boolean,
)

/**
 * Builds the rows of a [SettingsGroup]. Rows filter themselves against the search, show a dot when
 * they differ from their default (which turns into a reset button on hover), and dim inside a
 * section that's locked while patching.
 */
class SettingsGroupBuilder {
    @PublishedApi
    internal val entries = mutableListOf<SegmentEntry>()

    /** A raw card, stacked with rounded group corners. For lists that aren't settings. */
    fun item(
        key: Any? = null,
        visible: Boolean = true,
        content: @Composable (Shape) -> Unit,
    ) {
        entries.add(SegmentEntry(key = key, visible = visible, row = null, content = content))
    }

    /** A row with free-form content, found by search through [title] and [keywords]. */
    fun blockItem(
        key: Any? = null,
        visible: Boolean = true,
        title: String = "",
        keywords: List<String> = emptyList(),
        child: Boolean = false,
        changed: Boolean = false,
        onReset: (() -> Unit)? = null,
        problem: String? = null,
        enabled: Boolean = true,
        onClick: (() -> Unit)? = null,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        row(key, visible, SettingsRowMeta(title, keywords + title, changed)) {
            SettingsRow(
                child = child,
                changed = changed,
                onReset = onReset,
                problem = problem,
                enabled = enabled,
                onClick = onClick,
                role = if (onClick != null) Role.Button else null,
                content = content,
            )
        }
    }

    fun toggleItem(
        key: Any? = null,
        visible: Boolean = true,
        title: String,
        description: String? = null,
        disabledDescription: String? = null,
        keywords: List<String> = emptyList(),
        child: Boolean = false,
        checked: Boolean,
        defaultChecked: Boolean? = null,
        problem: String? = null,
        enabled: Boolean = true,
        detail: (@Composable ColumnScope.() -> Unit)? = null,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        val changed = defaultChecked != null && checked != defaultChecked
        row(key, visible, SettingsRowMeta(title, listOfNotNull(title, description) + keywords, changed)) {
            SettingsRow(
                child = child,
                changed = changed,
                onReset = defaultChecked?.let { default -> { onCheckedChange(default) } },
                problem = problem,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) },
                role = Role.Switch,
                trailing = {
                    SettingsSwitch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        enabled = enabled && !LocalSettingsLocked.current,
                    )
                },
            ) {
                SettingsRowText(title, description, disabledDescription.takeIf { !enabled })
                detail?.invoke(this)
            }
        }
    }

    fun actionItem(
        key: Any? = null,
        visible: Boolean = true,
        title: String,
        description: String? = null,
        keywords: List<String> = emptyList(),
        child: Boolean = false,
        changed: Boolean = false,
        onReset: (() -> Unit)? = null,
        problem: String? = null,
        enabled: Boolean = true,
        onClick: (() -> Unit)? = null,
        leading: (@Composable () -> Unit)? = null,
        detail: (@Composable ColumnScope.() -> Unit)? = null,
        trailing: (@Composable RowScope.() -> Unit)? = null,
    ) {
        row(key, visible, SettingsRowMeta(title, listOfNotNull(title, description) + keywords, changed)) {
            SettingsRow(
                child = child,
                changed = changed,
                onReset = onReset,
                problem = problem,
                enabled = enabled,
                onClick = onClick,
                role = if (onClick != null) Role.Button else null,
                leading = leading,
                trailing = trailing ?: onClick?.let {
                    {
                        Icon(
                            imageVector = MorpheIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp).autoMirrored(),
                        )
                    }
                },
            ) {
                SettingsRowText(title, description)
                detail?.invoke(this)
            }
        }
    }

    fun dropdownItem(
        key: Any? = null,
        visible: Boolean = true,
        title: String,
        description: String? = null,
        keywords: List<String> = emptyList(),
        child: Boolean = false,
        changed: Boolean = false,
        onReset: (() -> Unit)? = null,
        problem: String? = null,
        enabled: Boolean = true,
        selectedLabel: String,
        selectedIcon: ImageVector? = null,
        items: List<MorpheDropdownItem>,
        dropdownWidth: Dp = 190.dp,
        maxHeight: Dp = 300.dp,
    ) {
        actionItem(
            key = key,
            visible = visible,
            title = title,
            description = description,
            keywords = keywords + items.map { it.label },
            child = child,
            changed = changed,
            onReset = onReset,
            problem = problem,
            enabled = enabled,
            trailing = {
                MorpheDropdown(
                    label = selectedLabel,
                    items = items,
                    enabled = enabled && !LocalSettingsLocked.current,
                    leadingIcon = selectedIcon,
                    maxHeight = maxHeight,
                    modifier = Modifier.width(dropdownWidth),
                )
            },
        )
    }

    /** A row whose choices sit side by side in a [MorpheSegmentedControl]. */
    fun <T> choiceItem(
        key: Any? = null,
        visible: Boolean = true,
        title: String,
        description: String? = null,
        descriptionColor: Color? = null,
        keywords: List<String> = emptyList(),
        child: Boolean = false,
        segments: List<MorpheSegment<T>>,
        selected: T,
        default: T? = null,
        problem: String? = null,
        enabled: Boolean = true,
        detail: (@Composable ColumnScope.() -> Unit)? = null,
        onSelect: (T) -> Unit,
    ) {
        val changed = default != null && selected != default
        row(key, visible, SettingsRowMeta(title, listOfNotNull(title, description) + keywords + segments.map { it.label }, changed)) {
            SettingsRow(
                child = child,
                changed = changed,
                onReset = default?.let { value -> { onSelect(value) } },
                problem = problem,
                enabled = enabled,
                trailing = {
                    MorpheSegmentedControl(
                        segments = segments,
                        selected = selected,
                        onSelect = onSelect,
                        enabled = enabled && !LocalSettingsLocked.current,
                    )
                },
            ) {
                SettingsRowText(title, description, descriptionColor = descriptionColor)
                detail?.invoke(this)
            }
        }
    }

    private fun row(
        key: Any?,
        visible: Boolean,
        meta: SettingsRowMeta,
        content: @Composable () -> Unit,
    ) {
        entries.add(SegmentEntry(key = key ?: meta.title, visible = visible, row = meta, content = { content() }))
    }
}

/** Stacks rows; settings rows are ruled lines, raw [SettingsGroupBuilder.item] cards keep rounded corners. */
@Composable
inline fun SettingsGroup(
    modifier: Modifier = Modifier,
    builder: @Composable SettingsGroupBuilder.() -> Unit,
) {
    val scope = SettingsGroupBuilder()
    scope.builder()
    SettingsGroupContent(entries = scope.entries, modifier = modifier)
}

@PublishedApi
@Composable
internal fun SettingsGroupContent(
    entries: List<SegmentEntry>,
    modifier: Modifier = Modifier,
) {
    val query = LocalSettingsSearchQuery.current
    val section = LocalSettingsSection.current
    val page = LocalSettingsPageState.current
    val corpusPrefix = listOfNotNull(section?.title)

    val shown = entries.map { entry ->
        entry.visible && (query.isBlank() || entry.row == null || matchesSettingQuery(query, corpusPrefix + entry.row.searchTexts))
    }
    val groupKey = remember { Any() }
    if (section != null) {
        val count = entries.indices.count { shown[it] && entries[it].row != null }
        SideEffect { section.matches[groupKey] = count }
        DisposableEffect(section) { onDispose { section.matches.remove(groupKey) } }
    }

    val firstCard = entries.indices.firstOrNull { shown[it] && entries[it].row == null }
    val lastCard = entries.indices.lastOrNull { shown[it] && entries[it].row == null }

    Column(modifier = modifier.fillMaxWidth()) {
        entries.forEachIndexed { index, entry ->
            val meta = entry.row
            val rowKey = if (meta != null && section?.id != null) "${section.id.name}:${entry.key}" else null
            if (meta != null && rowKey != null && page != null && section?.id != null) {
                val sectionId = section.id
                SideEffect {
                    page.setChanged(rowKey, sectionId, entry.visible && meta.changed)
                    page.setHit(SettingsSearchHit(rowKey, sectionId, meta.title), page.isSearching && shown[index])
                }
                DisposableEffect(rowKey) { onDispose { page.forgetRow(rowKey) } }
            }

            val shape = if (meta == null) {
                rememberSegmentShape(
                    when {
                        index == firstCard && index == lastCard -> SegmentPosition.SINGLE
                        index == firstCard -> SegmentPosition.FIRST
                        index == lastCard -> SegmentPosition.LAST
                        else -> SegmentPosition.MIDDLE
                    },
                )
            } else {
                RoundedCornerShape(0.dp)
            }

            AnimatedVisibility(
                visible = shown[index],
                enter = expandVertically(MorpheMotion.mediumTween()) + fadeIn(MorpheMotion.fastTween()),
                exit = shrinkVertically(MorpheMotion.mediumTween()) + fadeOut(MorpheMotion.fastTween()),
            ) {
                val tracked = if (rowKey != null && page != null) with(page) { Modifier.trackRow(rowKey) } else Modifier
                Column(modifier = tracked.fillMaxWidth()) {
                    if (meta == null && firstCard != null && index > firstCard) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    CompositionLocalProvider(LocalSettingsRowKey provides rowKey) {
                        entry.content(shape)
                    }
                }
            }
        }
    }
}

internal val LocalSettingsRowKey = staticCompositionLocalOf<String?> { null }

/**
 * One ruled settings row: text on the left, a control on the right (under the text when narrow),
 * a dot in the margin when it differs from its default, and a red edge when [problem] is set.
 */
@Composable
fun SettingsRow(
    modifier: Modifier = Modifier,
    child: Boolean = false,
    changed: Boolean = false,
    onReset: (() -> Unit)? = null,
    problem: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    role: Role? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val locked = LocalSettingsLocked.current
    val active = enabled && !locked
    val page = LocalSettingsPageState.current
    val rowKey = LocalSettingsRowKey.current
    val glowing = rowKey != null && page?.glowingRow == rowKey
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = MorpheTheme.colors
    val onSurface = MaterialTheme.colorScheme.onSurface

    val glow by animateColorAsState(
        targetValue = if (glowing) colors.primary.copy(alpha = GLOW_ALPHA) else Color.Transparent,
        animationSpec = MorpheMotion.mediumTween(),
        label = "settingsRowGlow",
    )
    val hoverBrush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.25f to onSurface.copy(alpha = HOVER_ALPHA),
        0.75f to onSurface.copy(alpha = HOVER_ALPHA),
        1f to Color.Transparent,
    )
    val rule = settingsRuleColor()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(glow)
            .then(if (problem != null) Modifier.background(colors.danger.copy(alpha = PROBLEM_TINT_ALPHA)) else Modifier)
            .then(if (hovered && active) Modifier.background(hoverBrush) else Modifier)
            .hoverable(interactionSource)
            .then(
                if (onClick != null && active) {
                    Modifier
                        .handCursor()
                        .clickable(interactionSource = interactionSource, indication = null, role = role, onClick = onClick)
                } else {
                    Modifier
                }
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (child) ChildStartPadding else RowStartPadding, top = RowVerticalPadding, bottom = RowVerticalPadding, end = 4.dp),
        ) {
            val wrap = maxWidth < WrapControlsBelow
            val body: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.alpha(if (active) 1f else MorpheTheme.alphas.disabled),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    content()
                    if (problem != null) {
                        Text(
                            text = problem,
                            style = MorpheTheme.typography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.widthIn(max = DescriptionMaxWidth),
                        )
                    }
                }
            }
            if (wrap) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        leading?.invoke()
                        Box(Modifier.weight(1f)) { body() }
                    }
                    if (trailing != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = trailing)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        leading?.invoke()
                        Box(Modifier.weight(1f)) { body() }
                    }
                    if (trailing != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = trailing)
                    }
                }
            }
        }

        if (child) {
            Text(
                text = "└",
                style = MorpheTheme.typography.codeSmall,
                color = rule,
                modifier = Modifier.padding(start = 32.dp, top = 19.dp),
            )
        }
        if (problem != null) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(colors.danger))
            }
        }
        if (changed) {
            SettingsChangedMark(
                hovered = hovered,
                onReset = onReset?.takeIf { active },
                modifier = Modifier.padding(start = if (child) 26.dp else 0.dp, top = 20.dp),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(1.dp)
                .background(rule),
        )
    }
}

/** Title and description of a settings row, in the Ledger type scale. */
@Composable
fun SettingsRowText(
    title: String,
    description: String? = null,
    overrideDescription: String? = null,
    descriptionColor: Color? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        val shownDescription = overrideDescription ?: description
        if (!shownDescription.isNullOrBlank()) {
            Text(
                text = shownDescription,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = descriptionColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = DescriptionMaxWidth),
            )
        }
    }
}

/** A file path under a settings row, in monospace. Red when it points somewhere that doesn't work. */
@Composable
fun SettingsPathText(
    path: String,
    modifier: Modifier = Modifier,
    problem: Boolean = false,
    note: String? = null,
) {
    val shape = MorpheTheme.shapes.extraSmall
    Row(
        modifier = modifier
            .padding(top = 6.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .outlineBorder(if (problem) MorpheTheme.colors.danger.copy(alpha = 0.5f) else settingsRuleColor(), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = remember(path) { path.wrappableAtSeparators() },
            style = MorpheTheme.typography.codeSmall,
            color = if (problem) MorpheTheme.colors.danger else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = path },
        )
        if (note != null) {
            Text(
                text = "· $note",
                style = MorpheTheme.typography.codeSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                maxLines = 1,
            )
        }
    }
}

private const val ZERO_WIDTH_SPACE = '\u200B'

private fun String.wrappableAtSeparators(): String =
    buildString(length + length / 8) {
        this@wrappableAtSeparators.forEach { c ->
            append(c)
            if (c == '/' || c == '\\') append(ZERO_WIDTH_SPACE)
        }
    }

/** The house switch with an "on"/"off" label beside it, as settings rows show it. */
@Composable
fun SettingsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(if (checked) Res.string.on else Res.string.off).lowercase(),
            style = MorpheTheme.typography.codeSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
            color = if (checked && enabled) MorpheTheme.colors.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
        )
        MorpheSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun SettingsChangedMark(
    hovered: Boolean,
    onReset: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val primary = MorpheTheme.colors.primary
    Box(modifier = modifier.width(18.dp).height(18.dp).offset(x = 3.dp), contentAlignment = Alignment.Center) {
        if (hovered && onReset != null) {
            MorpheTooltip(text = stringResource(Res.string.settings_reset_to_default)) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(primary)
                        .handCursor()
                        .clickable(role = Role.Button, onClick = onReset),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MorpheIcons.Undo,
                        contentDescription = stringResource(Res.string.settings_reset_to_default),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(primary))
            }
        }
    }
}

/** A titled block of settings rows, with a ruled header in the Ledger style. */
@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val matches = remember { mutableStateMapOf<Any, Int>() }
    val info = remember(title) { SettingsSectionInfo(id = null, title = title, matches = matches) }
    SettingsSectionLayout(info, modifier, subtitle, trailing, content)
}

/** A settings page section: tracked by the sidebar, jumpable, and locked while patching if [id] says so. */
@Composable
fun SettingsSection(
    id: SettingsSectionId,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val title = stringResource(id.titleRes)
    val matches = remember { mutableStateMapOf<Any, Int>() }
    val info = remember(id, title) { SettingsSectionInfo(id = id, title = title, matches = matches) }
    val isPatching by LocalIsPatching.current
    val locked = id.lockedWhilePatching && isPatching
    val page = LocalSettingsPageState.current
    if (page != null) {
        DisposableEffect(id) { onDispose { page.forgetSection(id) } }
    }
    val tracked = if (page != null) with(page) { modifier.trackSection(id) } else modifier
    CompositionLocalProvider(LocalSettingsLocked provides locked) {
        SettingsSectionLayout(
            info = info,
            modifier = tracked,
            subtitle = subtitle,
            trailing = {
                if (locked) {
                    MorpheBadge(
                        text = stringResource(Res.string.settings_locked_while_patching),
                        icon = MorpheIcons.Lock,
                        tone = MorpheBadgeTone.Warning,
                    )
                }
                trailing?.invoke(this)
            },
            content = content,
        )
    }
}

@Composable
private fun SettingsSectionLayout(
    info: SettingsSectionInfo,
    modifier: Modifier,
    subtitle: String?,
    trailing: (@Composable RowScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val query = LocalSettingsSearchQuery.current
    val visible = query.isBlank() || info.matches.values.sum() > 0
    val ruleHi = rememberSettingsCardBorderColor()
    CompositionLocalProvider(LocalSettingsSection provides info) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(if (visible) Modifier.padding(bottom = SectionGap) else Modifier.height(0.dp)),
        ) {
            if (visible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() }
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = info.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, letterSpacing = (-0.3).sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                    trailing?.invoke(this)
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MorpheTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = SubtitleMaxWidth).alignByBaseline(),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ruleHi))
            }
            content()
        }
    }
}

private val SubtitleMaxWidth = 420.dp
private const val CARD_BORDER_MIN_CONTRAST = 2.5f

internal fun Color.contrastRatioAgainst(other: Color): Float {
    val l1 = luminance()
    val l2 = other.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** Shifts this color toward white or black until it reaches [minRatio] contrast against [background]. */
internal fun Color.raisedAgainst(
    background: Color,
    minRatio: Float = CARD_BORDER_MIN_CONTRAST,
): Color {
    if (contrastRatioAgainst(background) >= minRatio) return this
    val target = if (background.luminance() < 0.5f) Color.White else Color.Black
    var low = 0f
    var high = 1f
    repeat(12) {
        val mid = (low + high) * 0.5f
        if (lerp(this, target, mid).contrastRatioAgainst(background) >= minRatio) {
            high = mid
        } else {
            low = mid
        }
    }
    return lerp(this, target, high)
}

@Composable
internal fun rememberSettingsCardBorderColor(): Color =
    MaterialTheme.colorScheme.outlineVariant.raisedAgainst(MaterialTheme.colorScheme.background)

/** A rounded card for grouped content outside the settings rows (About, Licenses, batch pickers). */
@Composable
fun SettingsSegmentCard(
    shape: Shape = RoundedCornerShape(if (MorpheTheme.corners.isSharp) 2.dp else 14.dp),
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    role: Role? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val interactive = onClick != null && enabled

    val baseContainer = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
    val targetContainer = when {
        !interactive -> baseContainer
        isPressed -> MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp)
        isHovered -> MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp)
        else -> baseContainer
    }
    val containerColor by animateColorAsState(targetContainer, MorpheMotion.fastTween(), label = "segmentContainer")

    val baseBorder = rememberSettingsCardBorderColor()
    val targetBorder = when {
        !interactive -> baseBorder
        isPressed -> lerp(baseBorder, MorpheTheme.colors.primary, 0.55f)
        isHovered -> lerp(baseBorder, MorpheTheme.colors.primary, 0.35f)
        else -> baseBorder
    }
    val borderColor by animateColorAsState(targetBorder, MorpheMotion.fastTween(), label = "segmentBorder")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (interactive) {
                    Modifier
                        .hoverable(interactionSource)
                        .handCursor()
                        .clickable(interactionSource = interactionSource, indication = null, role = role, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = containerColor,
        border = outlineStroke(borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.5f)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SettingsSubViewHeader(
    title: String,
    backDescription: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MorpheIconButton(
            icon = MorpheIcons.ArrowBack,
            iconModifier = Modifier.autoMirrored(),
            contentDescription = backDescription,
            size = MorpheIconButtonSize.DEFAULT,
            variant = MorpheIconButtonVariant.SURFACE,
            onClick = onBack,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        }
    }
}
