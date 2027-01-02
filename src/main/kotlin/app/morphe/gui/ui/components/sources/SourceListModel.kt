/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.sources

import androidx.compose.runtime.Composable
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.util.SourceDetails
import app.morphe.morphe_desktop.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class SourceSortMode(val labelRes: StringResource) {
    MANUAL(Res.string.sources_sort_manual),
    ENABLED_FIRST(Res.string.sources_sort_enabled_first),
    LAST_UPDATED(Res.string.sources_sort_last_updated),
    NAME_ASC(Res.string.sources_sort_name_asc),
    NAME_DESC(Res.string.sources_sort_name_desc);

    val label: String
        @Composable
        get() = stringResource(labelRes)

    companion object {
        fun fromPreference(value: String?): SourceSortMode =
            entries.firstOrNull { it.name == value } ?: MANUAL
    }
}

enum class SourceFilterMode {
    ALL,
    ENABLED,
    DISABLED,
    NEEDS_ATTENTION,
}

data class SourceFilterCounts(
    val all: Int,
    val enabled: Int,
    val disabled: Int,
    val needsAttention: Int,
)

fun isSourceActiveEnabled(source: PatchSource, blockedIds: Set<String>): Boolean =
    source.enabled && source.id !in blockedIds

fun sourceNeedsAttention(
    sourceId: String,
    blockedIds: Set<String>,
    errorIds: Set<String>,
    signerChangedIds: Set<String>,
): Boolean = sourceId in blockedIds || sourceId in errorIds || sourceId in signerChangedIds

fun SourceFilterMode.matches(
    source: PatchSource,
    blockedIds: Set<String>,
    errorIds: Set<String>,
    signerChangedIds: Set<String>,
): Boolean = when (this) {
    SourceFilterMode.ALL -> true
    SourceFilterMode.ENABLED -> isSourceActiveEnabled(source, blockedIds)
    SourceFilterMode.DISABLED -> !source.enabled
    SourceFilterMode.NEEDS_ATTENTION -> sourceNeedsAttention(source.id, blockedIds, errorIds, signerChangedIds)
}

fun countSourcesByFilter(
    sources: List<PatchSource>,
    blockedIds: Set<String>,
    errorIds: Set<String>,
    signerChangedIds: Set<String>,
): SourceFilterCounts {
    var enabled = 0
    var disabled = 0
    var needsAttention = 0
    for (source in sources) {
        if (isSourceActiveEnabled(source, blockedIds)) enabled++
        if (!source.enabled) disabled++
        if (sourceNeedsAttention(source.id, blockedIds, errorIds, signerChangedIds)) needsAttention++
    }
    return SourceFilterCounts(
        all = sources.size,
        enabled = enabled,
        disabled = disabled,
        needsAttention = needsAttention,
    )
}

fun arrangeSources(
    sources: List<PatchSource>,
    sortMode: SourceSortMode,
    filter: SourceFilterMode,
    query: String,
    blockedIds: Set<String>,
    errorIds: Set<String>,
    signerChangedIds: Set<String>,
    detailsById: Map<String, SourceDetails>,
): List<PatchSource> {
    val priorityIndexById = sources.withIndex().associate { [index, source] -> source.id to index }
    val sorted = when (sortMode) {
        SourceSortMode.MANUAL -> sources
        SourceSortMode.ENABLED_FIRST -> sources.sortedWith(
            compareByDescending<PatchSource> { isSourceActiveEnabled(it, blockedIds) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { priorityIndexById[it.id] ?: Int.MAX_VALUE }
        )
        SourceSortMode.LAST_UPDATED -> sources.sortedWith(
            compareByDescending<PatchSource> { detailsById[it.id]?.releasedAtMillis ?: Long.MIN_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { priorityIndexById[it.id] ?: Int.MAX_VALUE }
        )
        SourceSortMode.NAME_ASC -> sources.sortedWith(
            compareBy<PatchSource, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { priorityIndexById[it.id] ?: Int.MAX_VALUE }
        )
        SourceSortMode.NAME_DESC -> sources.sortedWith(
            compareByDescending<PatchSource, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { priorityIndexById[it.id] ?: Int.MAX_VALUE }
        )
    }

    val filtered = sorted.filter { it.matches(filter, blockedIds, errorIds, signerChangedIds) }
    val needle = query.trim()
    if (needle.isEmpty()) return filtered

    return filtered.mapNotNull { source ->
        val tier = when {
            source.name.contains(needle, ignoreCase = true) -> 3
            source.url?.contains(needle, ignoreCase = true) == true ||
                source.filePath?.contains(needle, ignoreCase = true) == true -> 2
            detailsById[source.id]?.apps?.any { (val packageName, val displayName) ->
                displayName.contains(needle, ignoreCase = true) ||
                    packageName.contains(needle, ignoreCase = true)
            } == true -> 1
            else -> 0
        }
        if (tier > 0) source to tier else null
    }.sortedByDescending { it.second }.map { it.first }
}

private fun PatchSource.matches(
    filter: SourceFilterMode,
    blockedIds: Set<String>,
    errorIds: Set<String>,
    signerChangedIds: Set<String>,
): Boolean = filter.matches(this, blockedIds, errorIds, signerChangedIds)
