/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.screens.home

import app.morphe.engine.model.PatchedAppRecord
import app.morphe.engine.model.SupportedApp
import app.morphe.gui.ui.screens.home.components.AppListFilter
import app.morphe.gui.ui.screens.home.components.CatalogRowKind
import app.morphe.gui.ui.screens.home.components.CatalogScrollTarget
import app.morphe.gui.ui.screens.home.components.HomeAppSortMode
import app.morphe.gui.ui.screens.home.components.buildCatalogGridLayout
import app.morphe.gui.ui.screens.home.components.buildCatalogGridRows
import app.morphe.gui.ui.screens.home.components.buildHomeAppEntries
import app.morphe.gui.ui.screens.home.components.computeCatalogGridColumns
import app.morphe.gui.ui.screens.home.components.filterAndSortHomeAppEntries
import app.morphe.gui.ui.screens.home.components.filterHiddenSearchMatches
import app.morphe.gui.ui.screens.home.components.greetingPoolForHour
import app.morphe.gui.ui.screens.home.components.groupHomeAppEntriesBySource
import app.morphe.gui.ui.screens.home.components.partitionHomeAppEntries
import app.morphe.morphe_desktop.generated.resources.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeCatalogModelTest {

    private fun supportedApp(pkg: String, name: String, rec: String? = "1.0.0") = SupportedApp(
        packageName = pkg,
        displayName = name,
        supportedVersions = listOfNotNull(rec),
        recommendedVersion = rec,
    )

    private fun patchedRecord(
        pkg: String,
        displayName: String,
        appLabel: String? = null,
        version: String = "1.0.0",
        patchedAt: Long = 100L,
    ) = PatchedAppRecord(
        packageName = pkg,
        displayName = displayName,
        appLabel = appLabel,
        apkVersion = version,
        inputApkPath = "/tmp/$pkg.apk",
        outputApkPath = "/tmp/$pkg-patched.apk",
        patchedAt = patchedAt,
        patchedWithMorpheVersion = "1.0.0",
    )

    @Test
    fun `fromPreference maps legacy YOURS and handles unknown values`() {
        assertEquals(AppListFilter.ALL, AppListFilter.fromPreference("ALL"))
        assertEquals(AppListFilter.PATCHED, AppListFilter.fromPreference("YOURS"))
        assertEquals(AppListFilter.PATCHED, AppListFilter.fromPreference("PATCHED"))
        assertEquals(AppListFilter.UPDATES, AppListFilter.fromPreference("UPDATES"))
        assertEquals(AppListFilter.ON_DEVICE, AppListFilter.fromPreference("ON_DEVICE"))
        assertEquals(AppListFilter.ALL, AppListFilter.fromPreference("HIDDEN"))
        assertEquals(AppListFilter.ALL, AppListFilter.fromPreference("UNKNOWN"))
        assertEquals(AppListFilter.ALL, AppListFilter.fromPreference(null))
    }

    @Test
    fun `buildHomeAppEntries merges supported apps and orphaned patched records without duplicates`() {
        val entries = buildHomeAppEntries(
            supportedApps = listOf(
                supportedApp("com.example.yt", "YouTube"),
                supportedApp("com.example.reddit", "Reddit"),
            ),
            patchedRecords = listOf(
                patchedRecord("com.example.yt", "YouTube", appLabel = "YouTube Morphe"),
                patchedRecord("com.example.orphan", "Orphan App", appLabel = "Orphan Custom"),
            ),
            patchedStates = mapOf(
                "com.example.yt" to PatchedAppState.PATCHED,
                "com.example.orphan" to PatchedAppState.APK_MISSING,
            ),
            deviceAppInfo = mapOf(
                "com.example.yt" to DeviceAppInfo(installed = true, installedVersion = "1.0.0"),
            ),
            updateInfoByPackage = emptyMap(),
            sourceNamesByPackage = mapOf(
                "com.example.yt" to listOf("Morphe", "Community"),
                "com.example.reddit" to listOf("Morphe"),
            ),
        )

        assertEquals(3, entries.size)
        assertEquals(listOf("com.example.yt", "com.example.reddit", "com.example.orphan"), entries.map { it.packageName })
        assertEquals("Orphan Custom", entries.last().displayName)
        assertNull(entries.last().supportedApp)
        assertEquals(true, entries.first().isOnDevice)
    }

    @Test
    fun `filterAndSortHomeAppEntries filters by status and search query including installedAppName`() {
        val entries = buildHomeAppEntries(
            supportedApps = listOf(
                supportedApp("com.a.yt", "YouTube"),
                supportedApp("com.b.music", "YouTube Music"),
                supportedApp("com.c.weather", "1Weather"),
            ),
            patchedRecords = listOf(
                patchedRecord("com.a.yt", "YouTube", appLabel = "ReYouTube", patchedAt = 200L),
                patchedRecord("com.b.music", "YouTube Music", patchedAt = 500L),
            ),
            patchedStates = mapOf(
                "com.a.yt" to PatchedAppState.PATCHED,
                "com.b.music" to PatchedAppState.PATCHED_WITH_UPDATES,
            ),
            deviceAppInfo = mapOf(
                "com.a.yt" to DeviceAppInfo(installed = true, installedVersion = "1.0.0"),
                "com.b.music" to DeviceAppInfo(installed = false, installedVersion = null),
            ),
            updateInfoByPackage = emptyMap(),
            sourceNamesByPackage = emptyMap(),
        )

        assertEquals(3, filterAndSortHomeAppEntries(entries, AppListFilter.ALL, "", HomeAppSortMode.NAME_ASC).size)
        assertEquals(
            listOf("com.b.music", "com.a.yt"),
            filterAndSortHomeAppEntries(entries, AppListFilter.PATCHED, "", HomeAppSortMode.RECENTLY_PATCHED).map { it.packageName },
        )
        assertEquals(
            listOf("com.b.music"),
            filterAndSortHomeAppEntries(entries, AppListFilter.UPDATES, "", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
        assertEquals(
            listOf("com.a.yt"),
            filterAndSortHomeAppEntries(entries, AppListFilter.ON_DEVICE, "", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
        assertEquals(
            listOf("com.a.yt"),
            filterAndSortHomeAppEntries(entries, AppListFilter.ALL, "reyou", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
    }

    @Test
    fun `groupHomeAppEntriesBySource places multi-source apps once by sourceOrder and puts ungrouped last`() {
        val entries = buildHomeAppEntries(
            supportedApps = listOf(
                supportedApp("com.app.both", "Both"),
                supportedApp("com.app.comm", "Community Only"),
                supportedApp("com.app.extra", "Extra Source"),
            ),
            patchedRecords = listOf(
                patchedRecord("com.app.orphan", "Orphan"),
            ),
            patchedStates = emptyMap(),
            deviceAppInfo = emptyMap(),
            updateInfoByPackage = emptyMap(),
            sourceNamesByPackage = mapOf(
                "com.app.both" to listOf("Community", "Morphe"),
                "com.app.comm" to listOf("Community"),
                "com.app.extra" to listOf("Third Party"),
            ),
        )

        val groups = groupHomeAppEntriesBySource(entries, sourceOrder = listOf("Morphe", "Community"))

        assertEquals(listOf("Morphe", "Community", "Third Party", null), groups.map { it.sourceName })
        assertEquals(listOf("com.app.both"), groups[0].entries.map { it.packageName })
        assertEquals(listOf("com.app.comm"), groups[1].entries.map { it.packageName })
        assertEquals(listOf("com.app.extra"), groups[2].entries.map { it.packageName })
        assertEquals(listOf("com.app.orphan"), groups[3].entries.map { it.packageName })
    }

    @Test
    fun `computeCatalogGridColumns matches adaptive min cell sizing`() {
        assertEquals(1, computeCatalogGridColumns(availableWidthPx = 200, minCellWidthPx = 275, spacingPx = 10))
        assertEquals(2, computeCatalogGridColumns(availableWidthPx = 560, minCellWidthPx = 275, spacingPx = 10))
        assertEquals(5, computeCatalogGridColumns(availableWidthPx = 1415, minCellWidthPx = 275, spacingPx = 10))
    }

    @Test
    fun `buildCatalogGridRows accounts for full-span headers partial rows and More apps footer`() {
        val groupedRows = buildCatalogGridRows(
            columns = 5,
            groupBySource = true,
            flatItemCount = 0,
            groupItemCounts = listOf(3, 2, 248),
            includeMoreAppsFooter = true,
        )
        assertEquals(57, groupedRows.size)
        assertEquals(258, groupedRows.sumOf { it.itemCount })
        assertEquals(CatalogRowKind.SOURCE_HEADER, groupedRows[0].kind)
        assertEquals(CatalogRowKind.MORE_APPS_DIVIDER, groupedRows[groupedRows.lastIndex - 1].kind)
        assertEquals(256, groupedRows[groupedRows.lastIndex - 1].firstItemIndex)
        assertEquals(CatalogRowKind.APP_ROW, groupedRows.last().kind)
        assertEquals(257, groupedRows.last().firstItemIndex)

        val flatRows = buildCatalogGridRows(
            columns = 2,
            groupBySource = false,
            flatItemCount = 253,
            groupItemCounts = emptyList(),
            includeMoreAppsFooter = true,
        )
        assertEquals(129, flatRows.size)
        assertEquals(255, flatRows.sumOf { it.itemCount })
        assertEquals(253, flatRows[flatRows.lastIndex - 1].firstItemIndex)
        assertEquals(254, flatRows.last().firstItemIndex)
    }

    @Test
    fun `CatalogGridLayout maintains constant contentSize monotonic scrollOffset and round-trip scroll targets`() {
        val rows = buildCatalogGridRows(
            columns = 5,
            groupBySource = true,
            flatItemCount = 0,
            groupItemCounts = listOf(3, 2, 248),
            includeMoreAppsFooter = true,
        )
        val layout = buildCatalogGridLayout(
            rows = rows,
            spacingPx = 10,
            appRowHeightPx = 74,
            sourceHeaderHeightPx = 28,
            dividerHeightPx = 9,
        )
        val viewport = 600
        val beforePadding = 0
        val afterPadding = 12
        val expectedContentSize = (3 * 28 + 53 * 74 + 9 + 56 * 10 + beforePadding + afterPadding).toDouble()
        val expectedMaxScroll = (expectedContentSize - viewport).coerceAtLeast(0.0)

        assertEquals(expectedContentSize, layout.contentSize(beforePadding, afterPadding))

        var previousOffset = -1.0
        for (i in rows.indices) {
            val offset = layout.scrollOffset(
                firstVisibleRow = i,
                firstVisibleOffsetY = 0,
                viewportHeight = viewport,
                beforePadding = beforePadding,
                afterPadding = afterPadding,
                canScrollBackward = i > 0,
                canScrollForward = i < rows.lastIndex,
            )
            assertEquals(expectedContentSize, layout.contentSize(beforePadding, afterPadding))
            assertTrue(offset >= previousOffset, "scrollOffset decreased at row $i: $offset < $previousOffset")
            previousOffset = offset
        }
        assertEquals(0.0, layout.scrollOffset(0, 0, viewport, beforePadding, afterPadding, canScrollBackward = false, canScrollForward = true))
        assertEquals(expectedMaxScroll, previousOffset)

        val checkRows = listOf(0, 2, 3, rows.lastIndex - 1, rows.lastIndex)
        for (rowIdx in checkRows) {
            (val firstItemIndex, val kind) = rows[rowIdx]
            val top = layout.rowTops[rowIdx]
            assertEquals(CatalogScrollTarget(firstItemIndex, 0), layout.findScrollTarget(top.toDouble()))
            val midDelta = if (kind == CatalogRowKind.MORE_APPS_DIVIDER) 4 else 12
            assertEquals(CatalogScrollTarget(firstItemIndex, midDelta), layout.findScrollTarget((top + midDelta).toDouble()))
        }
    }

    @Test
    fun `greetingPoolForHour returns expected time-of-day pools for all 24 hours`() {
        for (hour in 0..23) {
            val pool = greetingPoolForHour(hour)
            assertEquals(6, pool.size, "Expected 6 greetings for hour $hour")
            assertEquals(6, pool.distinct().size, "Expected distinct greetings for hour $hour")
            assertEquals(Res.string.home_greeting_1, pool.first(), "Expected home_greeting_1 first for hour $hour")
        }
        assertTrue(Res.string.home_greeting_morning_1 in greetingPoolForHour(8))
        assertTrue(Res.string.home_greeting_afternoon_1 in greetingPoolForHour(14))
        assertTrue(Res.string.home_greeting_evening_1 in greetingPoolForHour(19))
        assertTrue(Res.string.home_greeting_late_night_1 in greetingPoolForHour(23))
        assertTrue(Res.string.home_greeting_super_late_1 in greetingPoolForHour(2))
    }

    @Test
    fun `partitionHomeAppEntries separates visible and hidden entries and ignores unknown packages`() {
        val entries = buildHomeAppEntries(
            supportedApps = listOf(
                supportedApp("com.a.yt", "YouTube"),
                supportedApp("com.b.reddit", "Reddit"),
                supportedApp("com.c.music", "YouTube Music"),
            ),
            patchedRecords = emptyList(),
            patchedStates = emptyMap(),
            deviceAppInfo = emptyMap(),
            updateInfoByPackage = emptyMap(),
            sourceNamesByPackage = emptyMap(),
        )

        val [noHiddenVisible, noHidden] = partitionHomeAppEntries(entries, emptySet())
        assertEquals(3, noHiddenVisible.size)
        assertTrue(noHidden.isEmpty())

        val [visible, hidden] = partitionHomeAppEntries(entries, setOf("com.b.reddit", "com.missing.app"))
        assertEquals(listOf("com.a.yt", "com.c.music"), visible.map { it.packageName })
        assertEquals(listOf("com.b.reddit"), hidden.map { it.packageName })
    }

    @Test
    fun `filterHiddenSearchMatches surfaces hidden apps only while searching outside Hidden tab and respects status filters`() {
        val hiddenEntries = buildHomeAppEntries(
            supportedApps = listOf(
                supportedApp("com.a.yt", "YouTube"),
                supportedApp("com.b.music", "YouTube Music"),
                supportedApp("com.c.reddit", "Reddit"),
            ),
            patchedRecords = listOf(
                patchedRecord("com.b.music", "YouTube Music", patchedAt = 200L),
            ),
            patchedStates = mapOf(
                "com.b.music" to PatchedAppState.PATCHED_WITH_UPDATES,
            ),
            deviceAppInfo = mapOf(
                "com.b.music" to DeviceAppInfo(installed = true, installedVersion = "1.0.0"),
            ),
            updateInfoByPackage = emptyMap(),
            sourceNamesByPackage = emptyMap(),
        )

        assertTrue(filterHiddenSearchMatches(hiddenEntries, AppListFilter.ALL, "", HomeAppSortMode.RECOMMENDED).isEmpty())
        assertTrue(filterHiddenSearchMatches(hiddenEntries, AppListFilter.HIDDEN, "you", HomeAppSortMode.RECOMMENDED).isEmpty())
        assertEquals(
            listOf("com.b.music", "com.a.yt"),
            filterHiddenSearchMatches(hiddenEntries, AppListFilter.ALL, "you", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
        assertEquals(
            listOf("com.b.music"),
            filterHiddenSearchMatches(hiddenEntries, AppListFilter.PATCHED, "you", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
        assertEquals(
            listOf("com.b.music"),
            filterHiddenSearchMatches(hiddenEntries, AppListFilter.UPDATES, "you", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
        assertEquals(
            listOf("com.b.music"),
            filterHiddenSearchMatches(hiddenEntries, AppListFilter.ON_DEVICE, "you", HomeAppSortMode.RECOMMENDED).map { it.packageName },
        )
    }

    @Test
    fun `buildCatalogGridRows and CatalogGridLayout include hidden search header and rows`() {
        val rows = buildCatalogGridRows(
            columns = 2,
            groupBySource = false,
            flatItemCount = 3,
            groupItemCounts = emptyList(),
            includeMoreAppsFooter = false,
            hiddenSearchItemCount = 3,
        )
        assertEquals(5, rows.size)
        assertEquals(7, rows.sumOf { it.itemCount })
        assertEquals(CatalogRowKind.APP_ROW, rows[0].kind)
        assertEquals(CatalogRowKind.APP_ROW, rows[1].kind)
        assertEquals(CatalogRowKind.SOURCE_HEADER, rows[2].kind)
        assertEquals(3, rows[2].firstItemIndex)
        assertEquals(CatalogRowKind.APP_ROW, rows[3].kind)
        assertEquals(4, rows[3].firstItemIndex)
        assertEquals(CatalogRowKind.APP_ROW, rows[4].kind)
        assertEquals(6, rows[4].firstItemIndex)

        val layout = buildCatalogGridLayout(
            rows = rows,
            spacingPx = 10,
            appRowHeightPx = 74,
            sourceHeaderHeightPx = 28,
            dividerHeightPx = 9,
        )
        assertEquals((4 * 74 + 28 + 4 * 10).toDouble(), layout.contentSize(0, 0))
        assertEquals(CatalogScrollTarget(3, 0), layout.findScrollTarget(layout.rowTops[2].toDouble()))
        assertEquals(CatalogScrollTarget(4, 12), layout.findScrollTarget((layout.rowTops[3] + 12).toDouble()))
    }
}
