/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val SCROLL_SPY_OFFSET_PX = 96
private const val JUMP_MARGIN_PX = 24

/** A setting that matched the search, in the order it appears on the page. */
@Immutable
data class SettingsSearchHit(
    val key: String,
    val section: SettingsSectionId,
    val title: String,
)

/**
 * State shared by the settings page and its rows: the open category, the search, where each
 * section sits (for the sidebar's scroll-spy and for jumping), and which rows differ from their
 * default.
 */
@Stable
class SettingsPageState internal constructor(
    val scroll: ScrollState,
    private val scope: CoroutineScope,
    initialCategory: SettingsCategory,
) {
    var category by mutableStateOf(initialCategory)
    var query by mutableStateOf("")

    /** Bumped every time the user goes somewhere on the page, so open sub-pages know to close. */
    var navigations by mutableIntStateOf(0)
        private set

    internal var content: LayoutCoordinates? = null
    private val sectionTops = mutableStateMapOf<SettingsSectionId, Int>()
    private val changedRows = mutableStateMapOf<String, SettingsSectionId>()
    private val hits = mutableStateMapOf<String, SettingsSearchHit>()
    private var pinnedSection by mutableStateOf<SettingsSectionId?>(null)
    private var pinnedScroll by mutableStateOf<Int?>(null)

    val isSearching: Boolean get() = query.isNotBlank()

    val searchHits: List<SettingsSearchHit> by derivedStateOf { hits.values.toList() }

    val activeSection: SettingsSectionId? by derivedStateOf {
        val pinned = pinnedSection
        val pinnedAt = pinnedScroll
        if (pinned != null && pinned.category == category && (pinnedAt == null || pinnedAt == scroll.value)) {
            return@derivedStateOf pinned
        }
        val probe = scroll.value + SCROLL_SPY_OFFSET_PX
        val ordered = category.sections.mapNotNull { id -> sectionTops[id]?.let { id to it } }.sortedBy { it.second }
        when {
            ordered.isEmpty() -> null
            scroll.maxValue > 0 && scroll.value >= scroll.maxValue -> ordered.last().first
            else -> ordered.lastOrNull { it.second <= probe }?.first ?: ordered.first().first
        }
    }

    fun isChanged(section: SettingsSectionId): Boolean = changedRows.values.any { it == section }

    fun open(category: SettingsCategory) {
        navigations++
        pinnedSection = null
        query = ""
        this.category = category
        scope.launch { scroll.scrollTo(0) }
    }

    fun jumpTo(section: SettingsSectionId) {
        query = ""
        category = section.category
        navigations++
        pinnedSection = section
        pinnedScroll = null
        scope.launch {
            try {
                val top = snapshotFlow { sectionTops[section] }.filterNotNull().first()
                scroll.animateScrollTo((top - JUMP_MARGIN_PX).coerceAtLeast(0))
            } finally {
                pinnedScroll = scroll.value
            }
        }
    }

    internal fun Modifier.trackSection(id: SettingsSectionId): Modifier = onPlaced { coordinates ->
        contentY(coordinates)?.let { if (sectionTops[id] != it) sectionTops[id] = it }
    }

    internal fun forgetSection(id: SettingsSectionId) {
        sectionTops.remove(id)
    }

    internal fun forgetRow(key: String) {
        changedRows.remove(key)
        hits.remove(key)
    }

    internal fun setChanged(key: String, section: SettingsSectionId, changed: Boolean) {
        if (changed) {
            if (changedRows[key] != section) changedRows[key] = section
        } else {
            changedRows.remove(key)
        }
    }

    internal fun setHit(hit: SettingsSearchHit, matched: Boolean) {
        if (matched) {
            if (hits[hit.key] != hit) hits[hit.key] = hit
        } else {
            hits.remove(hit.key)
        }
    }

    private fun contentY(coordinates: LayoutCoordinates): Int? {
        val root = content?.takeIf { it.isAttached } ?: return null
        if (!coordinates.isAttached) return null
        return root.localPositionOf(coordinates, Offset.Zero).y.toInt()
    }
}

val LocalSettingsPageState = staticCompositionLocalOf<SettingsPageState?> { null }

@Composable
fun rememberSettingsPageState(initialCategory: SettingsCategory = SettingsCategory.APPEARANCE): SettingsPageState {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    return remember { SettingsPageState(scroll, scope, initialCategory) }
}
