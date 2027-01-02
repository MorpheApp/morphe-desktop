/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components.sources

import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import app.morphe.gui.util.SourceApp
import app.morphe.gui.util.SourceDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceListModelTest {

    private fun source(
        id: String,
        name: String,
        type: PatchSourceType = PatchSourceType.GITHUB,
        url: String? = "https://github.com/example/$id",
        filePath: String? = null,
        enabled: Boolean = true,
    ) = PatchSource(
        id = id,
        name = name,
        type = type,
        url = url,
        filePath = filePath,
        enabled = enabled,
    )

    private fun details(
        releasedAtMillis: Long? = null,
        apps: List<SourceApp> = emptyList(),
    ) = SourceDetails(
        patchCount = apps.sumOf { it.patchCount },
        sizeBytes = 1024L,
        apps = apps,
        isOffline = false,
        isPinned = false,
        fileName = "patches.mpp",
        releasedAtMillis = releasedAtMillis,
    )

    private fun app(pkg: String, displayName: String, patchCount: Int = 1) = SourceApp(
        packageName = pkg,
        displayName = displayName,
        patchCount = patchCount,
        iconColorHex = null,
    )

    @Test
    fun `fromPreference maps known values and falls back to MANUAL`() {
        for (mode in SourceSortMode.entries) {
            assertEquals(mode, SourceSortMode.fromPreference(mode.name))
        }
        assertEquals(SourceSortMode.MANUAL, SourceSortMode.fromPreference(null))
        assertEquals(SourceSortMode.MANUAL, SourceSortMode.fromPreference("UNKNOWN"))
    }

    @Test
    fun `filter matching and counts treat blocked enabled source as needing attention not enabled`() {
        val healthy = source("healthy", "Healthy", enabled = true)
        val disabled = source("disabled", "Disabled", enabled = false)
        val blocked = source("blocked", "Blocked", enabled = true)
        val failed = source("failed", "Failed", enabled = true)
        val signerChanged = source("signer", "Signer Changed", enabled = true)
        val sources = listOf(healthy, disabled, blocked, failed, signerChanged)

        val blockedIds = setOf("blocked")
        val errorIds = setOf("failed")
        val signerIds = setOf("signer")

        assertEquals(
            SourceFilterCounts(all = 5, enabled = 3, disabled = 1, needsAttention = 3),
            countSourcesByFilter(sources, blockedIds, errorIds, signerIds),
        )

        assertTrue(SourceFilterMode.ENABLED.matches(healthy, blockedIds, errorIds, signerIds))
        assertFalse(SourceFilterMode.ENABLED.matches(blocked, blockedIds, errorIds, signerIds))
        assertFalse(SourceFilterMode.DISABLED.matches(blocked, blockedIds, errorIds, signerIds))
        assertTrue(SourceFilterMode.NEEDS_ATTENTION.matches(blocked, blockedIds, errorIds, signerIds))
        assertTrue(SourceFilterMode.NEEDS_ATTENTION.matches(failed, blockedIds, errorIds, signerIds))
        assertTrue(SourceFilterMode.NEEDS_ATTENTION.matches(signerChanged, blockedIds, errorIds, signerIds))
        assertFalse(SourceFilterMode.NEEDS_ATTENTION.matches(healthy, blockedIds, errorIds, signerIds))
        assertTrue(SourceFilterMode.DISABLED.matches(disabled, blockedIds, errorIds, signerIds))
    }

    @Test
    fun `arrangeSources supports all sort modes with deterministic tie breaking`() {
        val s1 = source("1", "Zeta", enabled = false)
        val s2 = source("2", "Alpha", enabled = true)
        val s3 = source("3", "alpha", enabled = true)
        val s4 = source("4", "Blocked Top", enabled = true)
        val s5 = source("5", "Beta", enabled = false)
        val sources = listOf(s1, s2, s3, s4, s5)
        val blockedIds = setOf("4")
        val detailsById = mapOf(
            "1" to details(releasedAtMillis = null),
            "2" to details(releasedAtMillis = 200L),
            "3" to details(releasedAtMillis = 500L),
            "4" to details(releasedAtMillis = null),
            "5" to details(releasedAtMillis = 300L),
        )

        assertEquals(
            listOf("1", "2", "3", "4", "5"),
            arrangeSources(sources, SourceSortMode.MANUAL, SourceFilterMode.ALL, "", blockedIds, emptySet(), emptySet(), detailsById).map { it.id },
        )

        // Blocked source sorts after active enabled sources despite enabled=true.
        assertEquals(
            listOf("2", "3", "5", "4", "1"),
            arrangeSources(sources, SourceSortMode.ENABLED_FIRST, SourceFilterMode.ALL, "", blockedIds, emptySet(), emptySet(), detailsById).map { it.id },
        )

        // Missing timestamps sort last, tie-broken alphabetically by name.
        assertEquals(
            listOf("3", "5", "2", "4", "1"),
            arrangeSources(sources, SourceSortMode.LAST_UPDATED, SourceFilterMode.ALL, "", blockedIds, emptySet(), emptySet(), detailsById).map { it.id },
        )

        // Identical case-insensitive names keep original priority index.
        assertEquals(
            listOf("2", "3", "5", "4", "1"),
            arrangeSources(sources, SourceSortMode.NAME_ASC, SourceFilterMode.ALL, "", blockedIds, emptySet(), emptySet(), detailsById).map { it.id },
        )

        assertEquals(
            listOf("1", "4", "5", "2", "3"),
            arrangeSources(sources, SourceSortMode.NAME_DESC, SourceFilterMode.ALL, "", blockedIds, emptySet(), emptySet(), detailsById).map { it.id },
        )
    }

    @Test
    fun `search matches name url filePath and apps ranked by tier while preserving sort ties`() {
        val nameMatch = source("name", "YouTube Tweaks", url = "https://github.com/org/repo-a")
        val urlMatch = source("url", "Alpha Bundle", url = "https://github.com/org/youtube-patches")
        val localMatch = source(
            id = "local",
            name = "Custom Local",
            type = PatchSourceType.LOCAL,
            url = null,
            filePath = "/home/user/youtube-dev.mpp",
        )
        val appNameMatch = source("app-b", "Beta Bundle", url = "https://github.com/org/b")
        val appPkgMatch = source("app-a", "Aardvark Bundle", url = "https://github.com/org/a")
        val nonMatch = source("none", "Unrelated", url = "https://github.com/org/other")
        val disabledMatch = source("dis", "YouTube Disabled", url = "https://github.com/org/dis", enabled = false)

        val sources = listOf(nonMatch, appNameMatch, localMatch, urlMatch, nameMatch, appPkgMatch, disabledMatch)
        val detailsById = mapOf(
            "app-b" to details(apps = listOf(app("com.example.b", "YouTube Extended"))),
            "app-a" to details(apps = listOf(app("com.google.android.youtube", "Video Player"))),
            "none" to details(apps = listOf(app("com.example.music", "Music"))),
        )

        val result = arrangeSources(
            sources = sources,
            sortMode = SourceSortMode.NAME_ASC,
            filter = SourceFilterMode.ALL,
            query = "  youtube  ",
            blockedIds = emptySet(),
            errorIds = emptySet(),
            signerChangedIds = emptySet(),
            detailsById = detailsById,
        )

        // Tier 3 (name): YouTube Disabled, YouTube Tweaks (sorted by NAME_ASC)
        // Tier 2 (url/filePath): Alpha Bundle, Custom Local (sorted by NAME_ASC)
        // Tier 1 (app): Aardvark Bundle, Beta Bundle (sorted by NAME_ASC)
        assertEquals(
            listOf("dis", "name", "url", "local", "app-a", "app-b"),
            result.map { it.id },
        )

        // Combining filter + search excludes the disabled name match.
        val enabledOnly = arrangeSources(
            sources = sources,
            sortMode = SourceSortMode.NAME_ASC,
            filter = SourceFilterMode.ENABLED,
            query = "youtube",
            blockedIds = emptySet(),
            errorIds = emptySet(),
            signerChangedIds = emptySet(),
            detailsById = detailsById,
        )
        assertEquals(
            listOf("name", "url", "local", "app-a", "app-b"),
            enabledOnly.map { it.id },
        )
    }
}
