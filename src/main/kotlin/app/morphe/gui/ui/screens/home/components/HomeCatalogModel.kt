/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home.components

import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.SupportedApp
import app.morphe.gui.ui.screens.home.DeviceAppInfo
import app.morphe.gui.ui.screens.home.PatchedAppState
import app.morphe.gui.ui.screens.home.RecallUpdateInfo
import app.morphe.patcher.patch.FormFactor

/** Filter modes for the home screen apps catalog. */
enum class AppListFilter {
    ALL,
    PATCHED,
    UPDATES,
    ON_DEVICE,
    HIDDEN;

    companion object {
        fun fromPreference(raw: String?): AppListFilter = when (raw) {
            "YOURS", "PATCHED" -> PATCHED
            "UPDATES" -> UPDATES
            "ON_DEVICE" -> ON_DEVICE
            else -> ALL
        }
    }
}

/** Unified representation of an app in the home catalog (supported and/or previously patched). */
data class HomeAppEntry(
    val packageName: String,
    val displayName: String,
    val supportedApp: SupportedApp?,
    val patchedRecord: PatchedAppRecord?,
    val patchedState: PatchedAppState,
    val deviceInfo: DeviceAppInfo?,
    val updateInfo: RecallUpdateInfo?,
    val sourceNames: List<String>,
) {
    val isPatched: Boolean
        get() = patchedRecord != null || patchedState != PatchedAppState.NEVER_PATCHED

    val hasUpdate: Boolean
        get() = patchedState == PatchedAppState.PATCHED_WITH_UPDATES || updateInfo?.appOutdated == true

    val isOnDevice: Boolean
        get() = deviceInfo?.installed == true

    val effectiveFormFactor: FormFactor?
        get() = supportedApp?.formFactor ?: patchedRecord?.formFactor

    val appIconColorHex: String?
        get() = supportedApp?.appIconColor
}

/** Group of catalog entries attributed to a single primary patch source (or `null` for "Other"). */
data class HomeAppSourceGroup(
    val sourceName: String?,
    val entries: List<HomeAppEntry>,
)

/** Merges supported apps with any orphaned patched records that are no longer in the catalog. */
fun buildHomeAppEntries(
    supportedApps: List<SupportedApp>,
    patchedRecords: List<PatchedAppRecord>,
    patchedStates: Map<String, PatchedAppState>,
    deviceAppInfo: Map<String, DeviceAppInfo>,
    updateInfoByPackage: Map<String, RecallUpdateInfo>,
    sourceNamesByPackage: Map<String, List<String>>,
): List<HomeAppEntry> {
    val recordsByPackage = patchedRecords.associateBy { it.packageName }
    val seen = HashSet<String>(supportedApps.size + patchedRecords.size)
    val result = ArrayList<HomeAppEntry>(supportedApps.size + patchedRecords.size)

    for (app in supportedApps) {
        if (!seen.add(app.packageName)) continue
        result.add(
            HomeAppEntry(
                packageName = app.packageName,
                displayName = app.displayName,
                supportedApp = app,
                patchedRecord = recordsByPackage[app.packageName],
                patchedState = patchedStates[app.packageName] ?: PatchedAppState.NEVER_PATCHED,
                deviceInfo = deviceAppInfo[app.packageName],
                updateInfo = updateInfoByPackage[app.packageName],
                sourceNames = sourceNamesByPackage[app.packageName].orEmpty(),
            )
        )
    }

    for (record in patchedRecords) {
        if (!seen.add(record.packageName)) continue
        result.add(
            HomeAppEntry(
                packageName = record.packageName,
                displayName = record.installedAppName,
                supportedApp = null,
                patchedRecord = record,
                patchedState = patchedStates[record.packageName] ?: PatchedAppState.PATCHED,
                deviceInfo = deviceAppInfo[record.packageName],
                updateInfo = updateInfoByPackage[record.packageName],
                sourceNames = sourceNamesByPackage[record.packageName].orEmpty(),
            )
        )
    }

    return result
}

/** Splits [entries] into (visible, hidden) according to [hiddenPackages]. */
fun partitionHomeAppEntries(
    entries: List<HomeAppEntry>,
    hiddenPackages: Set<String>,
): Pair<List<HomeAppEntry>, List<HomeAppEntry>> {
    if (hiddenPackages.isEmpty()) return entries to emptyList()
    return entries.partition { it.packageName !in hiddenPackages }
}

/** Filters entries by active chip and search query, then sorts using [sortMode]. */
fun filterAndSortHomeAppEntries(
    entries: List<HomeAppEntry>,
    filter: AppListFilter,
    searchQuery: String,
    sortMode: HomeAppSortMode,
): List<HomeAppEntry> {
    val query = searchQuery.trim()
    val order = sortMode.comparator()
    return entries
        .filter { entry ->
            val matchesFilter = when (filter) {
                AppListFilter.ALL, AppListFilter.HIDDEN -> true
                AppListFilter.PATCHED -> entry.isPatched
                AppListFilter.UPDATES -> entry.hasUpdate
                AppListFilter.ON_DEVICE -> entry.isOnDevice
            }
            if (!matchesFilter) return@filter false
            if (query.isEmpty()) return@filter true
            entry.displayName.contains(query, ignoreCase = true) ||
                entry.packageName.contains(query, ignoreCase = true) ||
                entry.patchedRecord?.installedAppName?.contains(query, ignoreCase = true) == true
        }
        .sortedWith(compareBy(order) { it.sortKeys() })
}

/**
 * Returns hidden entries matching [searchQuery] and the active status [filter] when searching
 * outside the [AppListFilter.HIDDEN] tab.
 */
fun filterHiddenSearchMatches(
    hiddenEntries: List<HomeAppEntry>,
    filter: AppListFilter,
    searchQuery: String,
    sortMode: HomeAppSortMode,
): List<HomeAppEntry> {
    if (filter == AppListFilter.HIDDEN || searchQuery.isBlank() || hiddenEntries.isEmpty()) {
        return emptyList()
    }
    return filterAndSortHomeAppEntries(hiddenEntries, filter, searchQuery, sortMode)
}

/**
 * Groups entries by their highest-priority enabled source in [sourceOrder].
 * Each multi-source entry is placed in exactly one group to avoid duplicate grid keys.
 */
fun groupHomeAppEntriesBySource(
    entries: List<HomeAppEntry>,
    sourceOrder: List<String>,
): List<HomeAppSourceGroup> {
    if (entries.isEmpty()) return emptyList()

    val priority = HashMap<String, Int>(sourceOrder.size)
    sourceOrder.forEachIndexed { index, name ->
        priority.putIfAbsent(name.lowercase(), index)
    }

    val buckets = linkedMapOf<String?, MutableList<HomeAppEntry>>()
    for (entry in entries) {
        val primary = entry.sourceNames
            .minByOrNull { name -> priority[name.lowercase()] ?: Int.MAX_VALUE }
        buckets.getOrPut(primary) { mutableListOf() }.add(entry)
    }

    return buckets.entries
        .sortedWith(
            compareBy<Map.Entry<String?, MutableList<HomeAppEntry>>>(
                { it.key == null },
                { entry -> entry.key?.let { priority[it.lowercase()] } ?: Int.MAX_VALUE },
                { it.key?.lowercase() ?: "" },
            )
        )
        .map { [key, groupEntries] -> HomeAppSourceGroup(sourceName = key, entries = groupEntries) }
}
