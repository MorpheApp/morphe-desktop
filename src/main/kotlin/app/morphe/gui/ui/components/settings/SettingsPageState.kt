/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val SCROLL_SPY_OFFSET_PX = 96
private const val JUMP_MARGIN_PX = 24
private const val GLOW_MILLIS = 1_800L

/** A setting that matched the search, in the order it appears on the page. */
@Immutable
data class SettingsSearchHit(
    val key: String,
    val section: SettingsSectionId,
    val title: String,
)

/**
 * State shared by the settings page and its rows: the open category, the search, where each
 * section and row sits (for the sidebar's scroll-spy and for jumping), which rows differ from their
 * default, and which row is glowing after a jump.
 */
@Stable
class SettingsPageState internal constructor(
    val scroll: ScrollState,
    private val scope: CoroutineScope,
    initialCategory: SettingsCategory,
) {
    var category by mutableStateOf(initialCategory)
    var query by mutableStateOf("")
    var searchCursor by mutableStateOf(0)
    var glowingRow by mutableStateOf<String?>(null)
        private set

    /** Bumped every time the user goes somewhere on the page, so open sub-pages know to close. */
    var navigations by mutableIntStateOf(0)
        private set

    internal var content: LayoutCoordinates? = null
    private val sectionTops = mutableStateMapOf<SettingsSectionId, Int>()
    private val rowTops = mutableStateMapOf<String, Int>()
    private val changedRows = mutableStateMapOf<String, SettingsSectionId>()
    private val hits = mutableStateMapOf<String, SettingsSearchHit>()
    private var glowJob: Job? = null
    private var pinnedSection by mutableStateOf<SettingsSectionId?>(null)
    private var pinnedScroll by mutableStateOf<Int?>(null)

    val isSearching: Boolean get() = query.isNotBlank()

    val searchHits: List<SettingsSearchHit> by derivedStateOf {
        hits.values.sortedBy { rowTops[it.key] ?: Int.MAX_VALUE }
    }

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

    fun openHit(hit: SettingsSearchHit) {
        navigations++
        pinnedSection = hit.section
        pinnedScroll = null
        query = ""
        category = hit.section.category
        scope.launch {
            try {
                val top = snapshotFlow { rowTops[hit.key] }.filterNotNull().first()
                scroll.animateScrollTo((top - SCROLL_SPY_OFFSET_PX).coerceAtLeast(0))
            } finally {
                pinnedScroll = scroll.value
            }
            glow(hit.key)
        }
    }

    fun moveSearchCursor(delta: Int) {
        val count = searchHits.size
        if (count == 0) return
        searchCursor = (searchCursor + delta).mod(count)
    }

    private fun glow(key: String) {
        glowJob?.cancel()
        glowingRow = key
        glowJob = scope.launch {
            delay(GLOW_MILLIS)
            if (glowingRow == key) glowingRow = null
        }
    }

    internal fun Modifier.trackSection(id: SettingsSectionId): Modifier = onPlaced { coordinates ->
        contentY(coordinates)?.let { if (sectionTops[id] != it) sectionTops[id] = it }
    }

    internal fun Modifier.trackRow(key: String): Modifier = onPlaced { coordinates ->
        contentY(coordinates)?.let { if (rowTops[key] != it) rowTops[key] = it }
    }

    internal fun forgetSection(id: SettingsSectionId) {
        sectionTops.remove(id)
    }

    internal fun forgetRow(key: String) {
        rowTops.remove(key)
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
