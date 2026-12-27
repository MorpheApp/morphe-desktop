/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChangelogParserTest {

    private val sample = """
        ## [1.39.0](https://github.com/MorpheApp/morphe-patches/compare/v1.38.0...v1.39.0) (2026-08-05)

        ### 🐛 Bug Fixes

        * **YouTube - Hide ads:** Hide the new fullscreen promo ([abc1234](https://github.com/x/y/commit/abc1234))
        * **Reddit:** Fix crash on profile open

        ## [1.38.0](https://github.com/MorpheApp/morphe-patches/compare/v1.37.0...v1.38.0) (2026-08-01)

        ### ✨ Features

        * **YouTube Music:** Add track crossfade
        * Bump some dependency

        ## 1.37.0 (2026-07-20)

        ### 🐛 Bug Fixes

        * **YouTube:** Add experimental support for `21.25.523`
    """.trimIndent()

    private val entries = ChangelogParser.parse(sample)

    private fun hasChangesFor(
        entries: List<ChangelogEntry>,
        installedVersion: String?,
        appNames: Collection<String>,
    ): Boolean = ChangelogParser.hasChangesFor(entries, installedVersion, ChangelogSubject(appNames.toSet()))

    @Test
    fun `parses every heading style newest first`() {
        assertEquals(listOf("1.39.0", "1.38.0", "1.37.0"), entries.map { it.version })
        assertEquals("2026-08-05", entries.first().date)
        assertEquals("2026-07-20", entries.last().date)
    }

    @Test
    fun `scoped bullets are grouped by scope`() {
        val newest = entries.first().scopedBullets
        assertEquals(setOf("YouTube - Hide ads", "Reddit"), newest.keys)
        assertFalse(entries.first().content.contains("commit/abc1234"))
    }

    @Test
    fun `unscoped bullets are ignored`() {
        assertEquals(setOf("YouTube Music"), entries[1].scopedBullets.keys)
    }

    @Test
    fun `sub-scope matches its parent app`() {
        assertTrue(hasChangesFor(entries, "1.38.0", listOf("YouTube")))
    }

    @Test
    fun `only newer entries count`() {
        assertTrue(hasChangesFor(entries, "1.38.0", listOf("Reddit")))
        assertFalse(hasChangesFor(entries, "1.39.0", listOf("Reddit")))
    }

    @Test
    fun `an app untouched by newer entries gets no badge`() {
        assertFalse(hasChangesFor(entries, "1.38.0", listOf("YouTube Music")))
        assertTrue(hasChangesFor(entries, "1.37.0", listOf("YouTube Music")))
    }

    @Test
    fun `experimental support additions alone do not count`() {
        val onlyExperimental = entries.filter { it.version == "1.37.0" }
        assertFalse(hasChangesFor(onlyExperimental, "1.36.0", listOf("YouTube")))
    }

    @Test
    fun `a real bullet alongside an experimental addition still counts`() {
        val mixed = ChangelogParser.parse(
            """
            ## [2.0.0](https://x/compare/v1.0.0...v2.0.0) (2026-08-05)

            * **YouTube:** Add experimental support for `21.25.523`
            * **YouTube:** Fix seekbar rendering
            """.trimIndent()
        )
        assertTrue(hasChangesFor(mixed, "1.0.0", listOf("YouTube")))
    }

    @Test
    fun `empty name list never matches`() {
        assertFalse(hasChangesFor(entries, "1.36.0", emptyList()))
    }

    @Test
    fun `scope matching is case insensitive`() {
        assertTrue(hasChangesFor(entries, "1.38.0", listOf("reddit")))
    }

    @Test
    fun `unknown heading formats yield no entries`() {
        val foreign = ChangelogParser.parse("# Changelog\n\n- did some stuff\n- did more stuff")
        assertTrue(foreign.isEmpty())
    }

    @Test
    fun `sections parses features and fixes with proper kinds`() {
        val markdown = """
            ### ✨ Features
            * **Core:** Add new theme option
            * General performance tune

            ### 🐛 Bug Fixes
            * **UI:** Fix dialog alignment
        """.trimIndent()

        val sections = ChangelogParser.sections(markdown)
        assertEquals(2, sections.size)
        assertEquals(ChangelogSection.Kind.FEATURES, sections[0].kind)
        assertEquals(2, sections[0].changeCount)
        assertEquals("Core", sections[0].items[0].scope)
        assertEquals("Add new theme option", sections[0].items[0].text)
        assertEquals(null, sections[0].items[1].scope)

        assertEquals(ChangelogSection.Kind.FIXES, sections[1].kind)
        assertEquals(1, sections[1].changeCount)
        assertEquals("UI", sections[1].items[0].scope)
        assertEquals("Fix dialog alignment", sections[1].items[0].text)

        assertEquals(2, sections.countOf(ChangelogSection.Kind.FEATURES))
        assertEquals(1, sections.countOf(ChangelogSection.Kind.FIXES))
        assertEquals(0, sections.countOf(ChangelogSection.Kind.PERFORMANCE))
    }

    @Test
    fun `isPrerelease correctly identifies dev and stable versions`() {
        val devEntry = ChangelogEntry("1.20.0-dev.3", "2026-10-27", "")
        val stableEntry = ChangelogEntry("1.20.0", "2026-10-27", "")
        assertTrue(devEntry.isPrerelease)
        assertFalse(stableEntry.isPrerelease)
    }

    @Test
    fun `dash and plus bullets are parsed for both scoped and unscoped changes`() {
        val md = """
            ## [2.0.0](https://x/compare/v1.0.0...v2.0.0) (2026-09-01)
            - **ZArchiver:** Fix archive extraction
            + General update for Telegram users
        """.trimIndent()
        val parsed = ChangelogParser.parse(md)
        assertTrue(hasChangesFor(parsed, "1.0.0", listOf("ZArchiver")))
        assertTrue(hasChangesFor(parsed, "1.0.0", listOf("Telegram")))
    }

    @Test
    fun `matches compact names multi-app scopes package segments and blocks other app names`() {
        val md = """
            ## [2.0.0](https://x/compare/v1.0.0...v2.0.0) (2026-09-01)
            * **google-photos:** Fix backup toggle
            * **YouTube / YouTube Music:** Shared player fix
            * **zarchiver:** Fix dark icon
            * **Facebook:** Fix feed crash
        """.trimIndent()
        val parsed = ChangelogParser.parse(md)
        assertTrue(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(appNames = setOf("Google Photos")),
            )
        )
        assertTrue(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(appNames = setOf("YouTube Music")),
            )
        )
        assertTrue(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(appNames = setOf("Archive Tool"), packageName = "ru.zdevs.zarchiver"),
            )
        )
        assertFalse(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(
                    appNames = setOf("Messenger"),
                    packageName = "com.facebook.orca",
                    otherAppNames = setOf("Facebook"),
                ),
            )
        )
    }

    @Test
    fun `unscoped bullets match whole-word app name or quoted patch while ignoring shadowing apps`() {
        val md = """
            ## [2.0.0](https://x/compare/v1.0.0...v2.0.0) (2026-09-01)
            * Fix crash in Telegram Web login
            * Update `Hide ads` hook logic
        """.trimIndent()
        val parsed = ChangelogParser.parse(md)
        assertFalse(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(
                    appNames = setOf("Telegram"),
                    otherAppNames = setOf("Telegram Web"),
                ),
            )
        )
        assertTrue(
            ChangelogParser.hasChangesFor(
                parsed,
                "1.0.0",
                ChangelogSubject(
                    appNames = setOf("YouTube"),
                    patchNames = setOf("Hide ads"),
                ),
            )
        )
    }

    @Test
    fun `stopsAbove and entriesSince fill missing intermediate stable releases`() {
        val devEntries = ChangelogParser.parse(
            """
            ## [1.21.0-dev.1](https://x) (2026-09-10)
            * **YouTube:** Dev fix
            ## [1.20.0](https://x) (2026-09-05)
            * **Reddit:** Stable bump
            """.trimIndent()
        )
        val stableHistory = ChangelogParser.parse(
            """
            ## [1.20.0](https://x) (2026-09-05)
            * **Reddit:** Stable bump
            ## [1.19.0](https://x) (2026-09-01)
            * **ZArchiver:** Important patch fix
            ## [1.18.0](https://x) (2026-08-20)
            * **ZArchiver:** Already installed
            """.trimIndent()
        )

        assertTrue(ChangelogParser.stopsAbove(devEntries, "1.18.0"))
        assertFalse(ChangelogParser.stopsAbove(devEntries, "1.20.0"))
        val merged = ChangelogParser.entriesSince(devEntries, "1.18.0", stableHistory)
        assertEquals(listOf("1.21.0-dev.1", "1.20.0", "1.19.0"), merged.map { it.version })
        assertTrue(hasChangesFor(merged, "1.18.0", listOf("ZArchiver")))
    }
}
