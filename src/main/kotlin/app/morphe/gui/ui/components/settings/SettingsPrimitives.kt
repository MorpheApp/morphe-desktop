/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    val icon: ImageVector?,
    val matches: MutableMap<Any, Int>,
)

internal val LocalSettingsSection = staticCompositionLocalOf<SettingsSectionInfo?> { null }

private val MinInlineMainWidth = 180.dp
private val RowInlineGap = 16.dp
private val RowResetGap = 6.dp
private val RowWrapGap = 10.dp

private const val RULE_ALPHA = 0.55f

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
 * Builds the rows of a [SettingsGroup]. Rows filter themselves against the search, render inside
 * stacked [SettingsSegmentCard]s, offer a hover-to-reset action when off their default, and dim
 * inside a section that's locked while patching.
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
                    MorpheSwitch(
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
        @Suppress("SameParameterValue") key: Any? = null,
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
        detail: (@Composable ColumnScope.() -> Unit)? = null,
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
            detail = detail,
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
        val searchTexts = buildList {
            add(title)
            if (description != null) add(description)
            addAll(keywords)
            segments.mapTo(this) { it.label }
        }
        row(key, visible, SettingsRowMeta(title, searchTexts, changed)) {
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
        content: @Composable (Shape) -> Unit,
    ) {
        entries.add(SegmentEntry(key = key ?: meta.title, visible = visible, row = meta, content = content))
    }
}

/** Puts settings rows in one panel split by hairlines. Groups of raw [SettingsGroupBuilder.item]s stack as segmented cards. */
@Composable
inline fun SettingsGroup(
    modifier: Modifier = Modifier,
    builder: @Composable SettingsGroupBuilder.() -> Unit,
) {
    val scope = SettingsGroupBuilder()
    builder(scope)
    SettingsGroupContent(entries = scope.entries, modifier = modifier)
}

@Composable
@PublishedApi
internal fun SettingsGroupContent(
    entries: List<SegmentEntry>,
    modifier: Modifier = Modifier,
) {
    val query = LocalSettingsSearchQuery.current
    val section = LocalSettingsSection.current
    val page = LocalSettingsPageState.current
    val corpusPrefix = listOfNotNull(section?.title)

    val shown = entries.map { (val visible, val row) ->
        visible && (query.isBlank() || row == null || matchesSettingQuery(query, corpusPrefix + row.searchTexts))
    }
    val groupKey = remember { Any() }
    if (section != null) {
        val count = entries.indices.count { shown[it] && entries[it].row != null }
        SideEffect { section.matches[groupKey] = count }
        DisposableEffect(section) { onDispose { section.matches.remove(groupKey) } }
    }

    val firstVisible = entries.indices.firstOrNull { shown[it] }
    val lastVisible = entries.indices.lastOrNull { shown[it] }
    val panel = entries.any { it.row != null }
    val panelShape = MorpheTheme.shapes.medium
    val rule = settingsRuleColor()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (panel && firstVisible != null) {
                    Modifier
                        .clip(panelShape)
                        .background(settingsPanelColor())
                        .outlineBorder(rule, panelShape)
                } else {
                    Modifier
                }
            ),
    ) {
        entries.forEachIndexed { index, entry ->
            key(entry.key ?: index) {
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

                val shape = if (panel) {
                    RectangleShape
                } else {
                    rememberSegmentShape(
                        when (index) {
                            firstVisible -> if (index == lastVisible) SegmentPosition.SINGLE else SegmentPosition.FIRST
                            lastVisible -> SegmentPosition.LAST
                            else -> SegmentPosition.MIDDLE
                        },
                    )
                }

                AnimatedVisibility(
                    visible = shown[index],
                    enter = expandVertically(MorpheMotion.mediumTween()) + fadeIn(MorpheMotion.fastTween()),
                    exit = shrinkVertically(MorpheMotion.mediumTween()) + fadeOut(MorpheMotion.fastTween()),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (firstVisible != null && index > firstVisible) {
                            if (panel) {
                                Box(
                                    Modifier
                                        .padding(start = RowHorizontalPadding)
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(rule),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                        entry.content(shape)
                    }
                }
            }
        }
    }
}

@Composable
internal fun settingsPanelColor(): Color = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)

/**
 * One settings row inside a settings panel: text on the left, a control on the right (wrapping
 * underneath when narrow), hover-to-reset when [changed] is true, and a danger edge when
 * [problem] is set.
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
    val interactive = onClick != null && active
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val danger = MorpheTheme.colors.danger
    val onSurface = MaterialTheme.colorScheme.onSurface

    val overlay by animateColorAsState(
        when {
            interactive && pressed -> onSurface.copy(alpha = 0.07f)
            interactive && hovered -> onSurface.copy(alpha = 0.035f)
            else -> onSurface.copy(alpha = 0f)
        },
        MorpheMotion.fastTween(),
        label = "settingsRowOverlay",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .then(
                if (interactive) {
                    Modifier
                        .handCursor()
                        .clickable(interactionSource = interactionSource, indication = null, role = role, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .then(if (problem != null) Modifier.background(danger.copy(alpha = 0.06f)) else Modifier)
            .background(overlay)
            .drawWithContent {
                drawContent()
                if (problem != null) {
                    drawRect(danger, size = Size(ProblemEdgeWidth.toPx(), size.height))
                }
            }
            .alpha(if (active) 1f else 0.5f)
            .padding(horizontal = RowHorizontalPadding, vertical = 14.dp),
    ) {
        val resetAction = onReset?.takeIf { changed }
        val resetAlpha by animateFloatAsState(
            when {
                resetAction == null -> 0f
                hovered && active -> 1f
                else -> RESET_RESTING_ALPHA
            },
            MorpheMotion.fastTween(),
            label = "settingsRowReset",
        )
        val resetControl: @Composable () -> Unit = {
            if (resetAction != null) {
                Box(
                    modifier = Modifier
                        .width(ResetSlotWidth)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                            layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
                        },
                ) {
                    MorpheTooltip(text = stringResource(Res.string.settings_reset_to_default)) {
                        MorpheIconButton(
                            icon = MorpheIcons.Undo,
                            contentDescription = stringResource(Res.string.settings_reset_to_default),
                            modifier = Modifier.alpha(resetAlpha),
                            size = MorpheIconButtonSize.COMPACT,
                            variant = MorpheIconButtonVariant.GHOST,
                            iconSize = 15.dp,
                            enabled = active,
                            onClick = resetAction,
                        )
                    }
                }
            }
        }
        val childMark: @Composable () -> Unit = {
            if (child) {
                Text(
                    text = "↳",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.tertiaryText),
                )
            }
        }
        val body: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                content()
                if (problem != null) {
                    Text(
                        text = problem,
                        style = MorpheTheme.typography.bodySmall,
                        color = danger,
                    )
                }
            }
        }

        Layout(
            modifier = Modifier.fillMaxWidth(),
            contents = listOf(
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        childMark()
                        leading?.invoke()
                        Box(Modifier.weight(1f)) { body() }
                    }
                },
                {
                    if (trailing != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            content = trailing,
                        )
                    }
                },
                { resetControl() },
            ),
        ) { [mainMeasurables, trailingMeasurables, resetMeasurables], constraints ->
            val maxWidth = constraints.maxWidth
            val inlineGap = RowInlineGap.roundToPx()
            val resetGap = RowResetGap.roundToPx()
            val wrapGap = RowWrapGap.roundToPx()
            val minMainWidth = MinInlineMainWidth.roundToPx()

            val resetPlaceable = resetMeasurables.firstOrNull()?.measure(Constraints(maxWidth = maxWidth))
            val resetWidth = resetPlaceable?.width ?: 0
            val trailingMeasurable = trailingMeasurables.firstOrNull()
            val mainMeasurable = mainMeasurables.first()

            if (trailingMeasurable == null) {
                val mainPlaceable = mainMeasurable.measure(
                    if (constraints.hasBoundedWidth) Constraints(minWidth = maxWidth, maxWidth = maxWidth)
                    else Constraints(),
                )
                val layoutWidth = if (constraints.hasBoundedWidth) maxWidth else mainPlaceable.width
                layout(layoutWidth, mainPlaceable.height) {
                    mainPlaceable.placeRelative(0, 0)
                    resetPlaceable?.placeRelative(
                        layoutWidth - resetWidth,
                        minOf(ResetSlotWidth.roundToPx() / 2, mainPlaceable.height / 2),
                    )
                }
            } else {
                val resetExtra = if (resetWidth > 0) resetGap + resetWidth else 0
                val maxTrailingWidth = if (constraints.hasBoundedWidth) {
                    (maxWidth - resetExtra).coerceAtLeast(0)
                } else {
                    Constraints.Infinity
                }
                val trailingPlaceable = trailingMeasurable.measure(Constraints(maxWidth = maxTrailingWidth))
                val rightClusterWidth = trailingPlaceable.width + resetExtra
                val inlineMainWidth = maxWidth - rightClusterWidth - inlineGap
                val wrap = constraints.hasBoundedWidth && inlineMainWidth < minMainWidth

                if (wrap) {
                    val mainPlaceable = mainMeasurable.measure(Constraints(minWidth = maxWidth, maxWidth = maxWidth))
                    val trailingY = mainPlaceable.height + wrapGap
                    layout(maxWidth, trailingY + trailingPlaceable.height) {
                        mainPlaceable.placeRelative(0, 0)
                        trailingPlaceable.placeRelative(0, trailingY)
                        resetPlaceable?.placeRelative(
                            trailingPlaceable.width + resetGap,
                            trailingY + trailingPlaceable.height / 2,
                        )
                    }
                } else {
                    val mainConstraints = if (constraints.hasBoundedWidth) {
                        Constraints(minWidth = inlineMainWidth, maxWidth = inlineMainWidth)
                    } else {
                        Constraints()
                    }
                    val mainPlaceable = mainMeasurable.measure(mainConstraints)
                    val rowHeight = maxOf(mainPlaceable.height, trailingPlaceable.height)
                    val layoutWidth = if (constraints.hasBoundedWidth) {
                        maxWidth
                    } else {
                        mainPlaceable.width + inlineGap + rightClusterWidth
                    }
                    layout(layoutWidth, rowHeight) {
                        mainPlaceable.placeRelative(0, (rowHeight - mainPlaceable.height) / 2)
                        trailingPlaceable.placeRelative(
                            layoutWidth - trailingPlaceable.width,
                            (rowHeight - trailingPlaceable.height) / 2,
                        )
                        resetPlaceable?.placeRelative(
                            layoutWidth - trailingPlaceable.width - resetGap - resetWidth,
                            rowHeight / 2,
                        )
                    }
                }
            }
        }
    }
}

/** Title and description of a settings row. */
@Composable
fun SettingsRowText(
    title: String,
    description: String? = null,
    overrideDescription: String? = null,
    descriptionColor: Color? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
        val shownDescription = overrideDescription ?: description
        if (!shownDescription.isNullOrBlank()) {
            Text(
                text = shownDescription,
                style = MaterialTheme.typography.bodySmall,
                color = descriptionColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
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
    val shape = MorpheTheme.shapes.small
    Row(
        modifier = modifier
            .padding(top = 6.dp)
            .clip(shape)
            .background(
                if (problem) MorpheTheme.colors.danger.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            )
            .outlineBorder(
                if (problem) MorpheTheme.colors.danger.copy(alpha = 0.55f)
                else rememberSettingsCardBorderColor().copy(alpha = 0.7f),
                shape,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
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

/** A titled block of settings rows, with a compact icon header matching Morphe cards. */
@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val matches = remember { mutableStateMapOf<Any, Int>() }
    val info = remember(title, icon) { SettingsSectionInfo(id = null, title = title, icon = icon, matches = matches) }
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
    val info = remember(id, title) { SettingsSectionInfo(id = id, title = title, icon = id.icon, matches = matches) }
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
            trailing = if (locked || trailing != null) {
                {
                    if (locked) {
                        MorpheBadge(
                            text = stringResource(Res.string.settings_locked_while_patching),
                            icon = MorpheIcons.Lock,
                            tone = MorpheBadgeTone.Warning,
                        )
                    }
                    trailing?.invoke(this)
                }
            } else {
                null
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
    val ruled = visible && info.id != null && info.id != info.id.category.sections.first()
    val rule = settingsRuleColor()
    CompositionLocalProvider(LocalSettingsSection provides info) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (ruled) {
                        Modifier.drawBehind { drawRect(rule, size = Size(size.width, 1.dp.toPx())) }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (visible) {
                        Modifier.padding(top = if (ruled) SectionPadding else 4.dp, bottom = SectionPadding)
                    } else {
                        Modifier
                    }
                ),
        ) {
            val split = maxWidth >= SplitSectionsAbove
            Layout(
                contents = listOf(
                    { if (visible) SettingsSectionHeader(info, subtitle, split, trailing) },
                    { Column(modifier = Modifier.fillMaxWidth(), content = content) },
                ),
            ) { [headerMeasurables, bodyMeasurables], constraints ->
                val width = constraints.maxWidth
                val labelWidth = if (split) SectionLabelWidth.roundToPx() else width
                val bodyX = if (split) labelWidth + SectionColumnGap.roundToPx() else 0
                val bodyWidth = width - bodyX
                val header = headerMeasurables.map {
                    // Allow a single wide header word to spill into SectionColumnGap without overlapping the body.
                    val headerWidth = if (split) it.minIntrinsicWidth(Constraints.Infinity).coerceIn(labelWidth, bodyX) else width
                    it.measure(Constraints(maxWidth = headerWidth))
                }
                val body = bodyMeasurables.map { it.measure(Constraints(minWidth = bodyWidth, maxWidth = bodyWidth)) }
                val headerHeight = header.sumOf { it.height }
                val bodyHeight = body.sumOf { it.height }
                val bodyY = if (split || headerHeight == 0) 0 else headerHeight + SectionStackGap.roundToPx()
                layout(width, if (split) maxOf(headerHeight, bodyHeight) else bodyY + bodyHeight) {
                    var y = 0
                    header.forEach { it.placeRelative(0, y); y += it.height }
                    y = bodyY
                    body.forEach { it.placeRelative(bodyX, y); y += it.height }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    info: SettingsSectionInfo,
    subtitle: String?,
    split: Boolean,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    Column(
        modifier = Modifier.semantics { heading() },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = if (split) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (info.icon != null) {
                Icon(
                    imageVector = info.icon,
                    contentDescription = null,
                    tint = MorpheTheme.colors.primary,
                    modifier = Modifier
                        .then(if (split) Modifier.padding(top = 2.dp) else Modifier)
                        .size(18.dp),
                )
            }
            Text(
                text = info.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (!split) {
                trailing?.invoke(this)
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MorpheTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MorpheTheme.alphas.secondaryText),
            )
        }
        if (split && trailing != null) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                trailing()
            }
        }
    }
}

private val SplitSectionsAbove = 680.dp
private val SectionLabelWidth = 176.dp
private val SectionColumnGap = 24.dp
private val SectionStackGap = 12.dp
private val SectionPadding = 24.dp
private val RowHorizontalPadding = 16.dp
private val ProblemEdgeWidth = 3.dp
private val ResetSlotWidth = 28.dp
private const val RESET_RESTING_ALPHA = 0.45f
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

/** A rounded card for grouped content and settings rows. */
@Composable
fun SettingsSegmentCard(
    shape: Shape = RoundedCornerShape(if (MorpheTheme.corners.isSharp) 2.dp else 14.dp),
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    problem: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: (() -> Unit)? = null,
    role: Role? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val interactive = onClick != null && enabled
    val danger = MorpheTheme.colors.danger

    val baseContainer = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp).let {
        if (problem) lerp(it, danger, 0.06f) else it
    }
    val targetContainer = when {
        !interactive -> baseContainer
        isPressed -> MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp)
        isHovered -> MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp)
        else -> baseContainer
    }
    val containerColor by animateColorAsState(targetContainer, MorpheMotion.fastTween(), label = "segmentContainer")

    val baseBorder = if (problem) danger.copy(alpha = 0.65f) else rememberSettingsCardBorderColor()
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
            .hoverable(interactionSource)
            .then(
                if (interactive) {
                    Modifier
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
    subtitle: String? = null,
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
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MorpheTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}
