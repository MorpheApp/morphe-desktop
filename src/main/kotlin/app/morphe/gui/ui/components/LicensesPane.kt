/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.morphe.engine.util.Logger
import app.morphe.gui.ui.components.settings.SettingsSubViewHeader
import app.morphe.gui.ui.components.settings.settingsRuleColor
import app.morphe.gui.ui.icons.MorpheIcons
import app.morphe.gui.ui.theme.Animations
import app.morphe.gui.ui.theme.MorpheMotion
import app.morphe.gui.ui.theme.MorpheTheme
import app.morphe.morphe_desktop.generated.resources.*
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private sealed interface LicensesSubView {
    data object List : LicensesSubView
    data object Notice : LicensesSubView
    data class LicenseText(val license: License) : LicensesSubView
}

@Composable
internal fun LicensesPane(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(0.dp),
) {
    val dividerColor = settingsRuleColor().copy(alpha = 0.5f)

    var isLoading by remember { mutableStateOf(true) }
    val libs by produceState<Libs?>(null) {
        value = withContext(Dispatchers.IO) {
            try {
                val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("aboutlibraries.json")
                val json = stream?.bufferedReader()?.use { it.readText() }
                if (json != null) Libs.Builder().withJson(json).build() else null
            } catch (e: Throwable) {
                // Catch LinkageError and other non-Exception throwables to avoid crashing the screen.
                Logger.error("Failed to load licenses", e)
                null
            }
        }
        isLoading = false
    }

    var searchQuery by remember { mutableStateOf("") }
    var subView by remember { mutableStateOf<LicensesSubView>(LicensesSubView.List) }
    val listState = rememberLazyListState()

    val filtered = remember(libs, searchQuery) {
        val all = libs?.libraries.orEmpty()
        if (searchQuery.isBlank()) all
        else {
            val q = searchQuery.trim().lowercase()
            all.filter { (val uniqueId, val name, val description, val licenses) ->
                name.lowercase().contains(q) ||
                    uniqueId.lowercase().contains(q) ||
                    (description?.lowercase()?.contains(q) == true) ||
                    licenses.any { (val licenseName = name, val spdxId) ->
                        licenseName.lowercase().contains(q) || (spdxId?.lowercase()?.contains(q) == true)
                    }
            }
        }
    }

    AnimatedContent(
        targetState = subView,
        modifier = modifier.fillMaxSize(),
        transitionSpec = { Animations.screenEnter togetherWith Animations.screenExit },
        label = "licensesSubViewTransition",
    ) { target ->
        when (target) {
            LicensesSubView.Notice -> {
                NoticeTextPane(
                    onBack = { subView = LicensesSubView.List },
                    modifier = Modifier.fillMaxSize(),
                    horizontalPadding = horizontalPadding,
                )
            }

            is LicensesSubView.LicenseText -> {
                LicenseTextPane(
                    license = target.license,
                    onBack = { subView = LicensesSubView.List },
                    modifier = Modifier.fillMaxSize(),
                    horizontalPadding = horizontalPadding,
                )
            }

            LicensesSubView.List -> {
                val layoutDirection = LocalLayoutDirection.current
                val startPad = horizontalPadding.calculateStartPadding(layoutDirection)
                val endPad = horizontalPadding.calculateEndPadding(layoutDirection)
                val totalCount = libs?.libraries?.size
                val headerSubtitle = when {
                    totalCount == null -> null
                    searchQuery.isBlank() -> pluralStringResource(Res.plurals.licenses_dialog_footer_count, totalCount, totalCount)
                    else -> stringResource(Res.string.licenses_dialog_footer_matched, filtered.size, totalCount)
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    SettingsSubViewHeader(
                        title = stringResource(Res.string.licenses_dialog_title),
                        subtitle = headerSubtitle,
                        backDescription = stringResource(Res.string.back),
                        onBack = onBack,
                        modifier = Modifier.padding(horizontalPadding),
                        trailing = {
                            // GPLv3 §7b requires providing the warranty notice.
                            NoticeButton(onClick = { subView = LicensesSubView.Notice })
                        },
                    )

                    SlimSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = stringResource(Res.string.licenses_search_placeholder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad, bottom = 12.dp),
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            isLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = MorpheTheme.colors.primary,
                                        modifier = Modifier.size(32.dp),
                                        strokeWidth = 3.dp,
                                    )
                                }
                            }
                            libs == null -> MorpheSearchEmptyState(
                                title = stringResource(Res.string.licenses_dialog_empty_failed),
                                icon = MorpheIcons.Error,
                                iconTint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center),
                            )
                            filtered.isEmpty() -> MorpheSearchEmptyState(
                                subtitle = stringResource(Res.string.licenses_search_no_matches, searchQuery.trim()),
                                modifier = Modifier.align(Alignment.Center),
                            )
                            else -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = startPad, end = endPad, top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = filtered,
                                        key = { _, lib -> lib.uniqueId },
                                    ) { index, library ->
                                        LibraryRow(
                                            library = library,
                                            dividerColor = dividerColor,
                                            showDivider = index < filtered.lastIndex,
                                            onLicenseClick = { subView = LicensesSubView.LicenseText(it) },
                                        )
                                    }
                                }

                                VerticalScrollbar(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .padding(end = 4.dp, bottom = 8.dp),
                                    adapter = rememberScrollbarAdapter(listState),
                                    style = MorpheScrollbarStyle(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryRow(
    library: Library,
    dividerColor: Color,
    showDivider: Boolean,
    onLicenseClick: (License) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val hoverInteraction = remember { MutableInteractionSource() }
    val isHovered by hoverInteraction.collectIsHoveredAsState()
    val bgAlpha by animateFloatAsState(
        targetValue = when {
            expanded -> 0.06f
            isHovered -> MorpheTheme.alphas.hover
            else -> 0f
        },
        animationSpec = MorpheMotion.mediumTween(),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MorpheTheme.shapes.small)
                .hoverable(hoverInteraction)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = bgAlpha))
                .handCursor()
                .clickable(
                    interactionSource = hoverInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = { expanded = !expanded },
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = library.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        library.artifactVersion?.takeIf { it.isNotBlank() }?.let { v ->
                            Text(
                                text = "v$v",
                                style = MorpheTheme.typography.labelSmall,
                                color = MorpheTheme.colors.secondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = library.uniqueId,
                        style = MorpheTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (library.licenses.isEmpty()) {
                        MorpheBadge(
                            text = stringResource(Res.string.unknown),
                            tone = MorpheBadgeTone.Neutral,
                        )
                    } else {
                        library.licenses.forEach { license ->
                            LicenseChip(
                                label = licenseDisplayLabel(license),
                                accentColor = MorpheTheme.colors.primary,
                                onClick = { onLicenseClick(license) }
                            )
                        }
                    }
                }

                MorpheChevron(
                    expanded = expanded,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(expandFrom = Alignment.Top, animationSpec = MorpheMotion.mediumTween()) +
                    fadeIn(animationSpec = MorpheMotion.mediumTween()),
                exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = MorpheMotion.mediumTween()) +
                    fadeOut(animationSpec = MorpheMotion.fastTween())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 14.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    library.description?.trim()?.takeIf { it.isNotEmpty() }?.let { desc ->
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val devs = library.developers.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
                    val org = library.organization?.name?.takeIf { it.isNotBlank() }
                    if (devs.isNotEmpty() || org != null) {
                        val authorsLabel = stringResource(Res.string.licenses_row_authors_label)
                        val orgLabel = stringResource(Res.string.licenses_row_org_label)
                        val labelWidth = rememberLabelColumnWidth(
                            labels = listOf(authorsLabel, orgLabel),
                            style = MorpheTheme.typography.labelSmall,
                            min = 64.dp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (devs.isNotEmpty()) {
                                MetaLine(label = authorsLabel, value = devs.joinToString(", "), labelWidth = labelWidth)
                            }
                            org?.let { MetaLine(label = orgLabel, value = it, labelWidth = labelWidth) }
                        }
                    }

                    val website = library.website?.takeIf { it.isNotBlank() }
                    val source = library.scm?.url?.takeIf { it.isNotBlank() }
                    if (website != null || source != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            website?.let {
                                LinkPill(label = stringResource(Res.string.website), url = it)
                            }
                            source?.let {
                                LinkPill(label = stringResource(Res.string.licenses_row_link_source), url = it)
                            }
                        }
                    }
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(color = dividerColor)
        }
    }
}

@Composable
private fun MetaLine(
    label: String,
    value: String,
    labelWidth: Dp,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(labelWidth)
        )
        Text(
            text = value,
            style = MorpheTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LicenseChip(
    label: String,
    accentColor: Color,
    onClick: (() -> Unit)?,
) {
    MorpheButton(
        label = label,
        onClick = onClick ?: {},
        enabled = onClick != null,
        variant = MorpheButtonVariant.OUTLINED,
        size = MorpheButtonSize.COMPACT,
        customColor = accentColor,
    )
}

@Composable
private fun LinkPill(
    label: String,
    url: String,
) {
    val uriHandler = LocalUriHandler.current
    MorpheButton(
        label = label,
        icon = MorpheIcons.OpenInNew,
        variant = MorpheButtonVariant.OUTLINED,
        size = MorpheButtonSize.COMPACT,
        onClick = { uriHandler.openUri(url) }
    )
}

/** Morphe project warranty notice text required by GPLv3 §7b. */
private const val MORPHE_NOTICE = """
    Morphe NOTICE

    https://github.com/MorpheApp/morphe-desktop

    =============

    GPLv3 Section 7b: Preservation of User Notices

    All derivative works (source code and binaries) must include this
    NOTICE text and provide it to the software user.

    Portions of this software are provided "AS IS" by the Morphe software project.
    Any express or implied warranties, including the implied warranties of
    merchantability and fitness for a particular purpose, are disclaimed.


    GPLv3 Section 7c: Prohibiting Misrepresentation of Origin

    You are prohibited from misrepresenting the origin of the Program,
    and modified versions of the Program must be identified and marked in
    reasonable ways as different from the original version so as not to cause
    confusion regarding their origin.


    GPLv3 Section 7e: Declining Grant of Trademark Rights

    This License does not grant any rights or permission under trademark law
    to use the name "Morphe" or any of the Program's trade names, trademarks,
    service marks, or logos.
""".trimIndent()

/** Header button that opens [NoticeTextPane]. */
@Composable
private fun NoticeButton(
    onClick: () -> Unit,
) {
    MorpheButton(
        label = stringResource(Res.string.licenses_notice_button),
        icon = MorpheIcons.Description,
        onClick = onClick,
        variant = MorpheButtonVariant.OUTLINED,
        size = MorpheButtonSize.COMPACT,
    )
}

@Composable
private fun LicenseDocumentPane(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(0.dp),
    trailing: (@Composable () -> Unit)? = null,
    text: String?,
    emptyContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    val layoutDirection = LocalLayoutDirection.current
    val startPad = horizontalPadding.calculateStartPadding(layoutDirection)
    val endPad = horizontalPadding.calculateEndPadding(layoutDirection)

    Column(modifier = modifier.fillMaxSize()) {
        SettingsSubViewHeader(
            title = title,
            subtitle = subtitle,
            backDescription = stringResource(Res.string.licenses_back_to_list),
            onBack = onBack,
            modifier = Modifier.padding(horizontalPadding),
            trailing = trailing,
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (text != null) {
                val scrollState = rememberScrollState()
                SelectionContainer {
                    Text(
                        text = text,
                        style = MorpheTheme.typography.codeSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(start = startPad, end = endPad, top = 4.dp, bottom = 24.dp),
                    )
                }
                VerticalScrollbar(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 4.dp, bottom = 8.dp),
                    adapter = rememberScrollbarAdapter(scrollState),
                    style = MorpheScrollbarStyle(),
                )
            } else {
                emptyContent?.invoke(this)
            }
        }
    }
}

/** Inline view displaying the project [MORPHE_NOTICE]. */
@Composable
private fun NoticeTextPane(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(0.dp),
) {
    LicenseDocumentPane(
        title = stringResource(Res.string.licenses_notice_title),
        subtitle = stringResource(Res.string.licenses_notice_subtitle),
        onBack = onBack,
        modifier = modifier,
        horizontalPadding = horizontalPadding,
        text = MORPHE_NOTICE,
    )
}

@Composable
private fun LicenseTextPane(
    license: License,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(0.dp),
) {
    val content = license.licenseContent?.takeIf { it.isNotBlank() }
    val url = license.url?.takeIf { it.isNotBlank() }
    val chipLabel = licenseDisplayLabel(license)
    val uriHandler = LocalUriHandler.current

    LicenseDocumentPane(
        title = chipLabel,
        subtitle = license.name.takeIf { it.isNotBlank() && !it.equals(chipLabel, ignoreCase = true) },
        onBack = onBack,
        modifier = modifier,
        horizontalPadding = horizontalPadding,
        trailing = if (content != null && url != null) {
            {
                MorpheButton(
                    label = stringResource(Res.string.licenses_text_open_license_button),
                    icon = MorpheIcons.OpenInNew,
                    variant = MorpheButtonVariant.OUTLINED,
                    size = MorpheButtonSize.COMPACT,
                    onClick = { uriHandler.openUri(url) },
                )
            }
        } else {
            null
        },
        text = content,
        emptyContent = {
            MorpheSearchEmptyState(
                title = stringResource(Res.string.licenses_text_not_bundled),
                subtitle = if (url != null) stringResource(Res.string.licenses_text_open_canonical) else null,
                icon = MorpheIcons.Description,
                actionLabel = if (url != null) stringResource(Res.string.licenses_text_open_license_button) else null,
                actionIcon = MorpheIcons.OpenInNew,
                onAction = url?.let { target -> { uriHandler.openUri(target) } },
                modifier = Modifier.align(Alignment.Center),
            )
        },
    )
}

private fun licenseDisplayLabel(license: License): String {
    license.spdxId?.takeIf { it.isNotBlank() }?.let { return it }
    val hash = license.hash
    val isMd5 = hash.length == 32 && hash.all { it in '0'..'9' || it in 'a'..'f' }
    if (hash.isNotBlank() && !isMd5) return hash
    return license.name.ifBlank { "-" }
}
