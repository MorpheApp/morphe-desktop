/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ManagerSourcesFileTest {

    // Mirrors a real export: omits version/default enabled fields and has non-contiguous sortOrder.
    private val export = """
        {
            "settings": {
                "includeGitHubPatInExports": false,
                "officialBundlePrerelease": true,
                "customBundles": [
                    ${entry("Codeberg", "https://codeberg.org/owner/repo/raw/branch/main/patches-bundle.json", 20)},
                    ${entry("GitHub", "https://raw.githubusercontent.com/owner/repo/main/patches-bundle.json", 13, prerelease = true)},
                    ${entry("GitLab", "https://gitlab.com/group/sub/repo/-/raw/main/patches-bundle.json", 18, extra = """"enabled": false,""")},
                    ${entry("Pinned", "https://raw.githubusercontent.com/owner/pinned/refs/heads/main/patches-bundle.json", 19)},
                    ${entry("Unnamed", "https://github.com/MorpheApp/morphe-patches/pull/7307", 24)},
                    ${entry("Self-hosted", "https://git.example.org/owner/repo/raw/branch/main/patches-bundle.json", 25)}
                ],
                "sourceBundleSortMode": "MANUAL",
                "sourceCategories": {}
            }
        }
    """.trimIndent()

    private fun entry(name: String, source: String, sortOrder: Int, prerelease: Boolean = false, extra: String = "") = """
        {
            "name": "$name", "source": "$source", "autoUpdate": true, "sortOrder": $sortOrder, $extra
            "createdAt": 1797284299000, "updatedAt": 1797430467793,
            "prerelease": $prerelease, "experimentalVersions": false
        }
    """

    private fun read(source: String, prerelease: Boolean = false, extra: String = ""): PatchSource =
        readManagerSources("""{"settings": {"customBundles": [${entry("Name", source, 0, prerelease, extra)}]}}""")!!.single()

    @Test
    fun `reads an export in Manager's order`() {
        val sources = readManagerSources(export)!!

        assertEquals(
            listOf(
                PatchSourceType.GITHUB to "https://github.com/owner/repo",
                PatchSourceType.GITLAB to "https://gitlab.com/group/sub/repo",
                PatchSourceType.JSON to "https://raw.githubusercontent.com/owner/pinned/refs/heads/main/patches-bundle.json",
                PatchSourceType.CODEBERG to "https://codeberg.org/owner/repo",
                PatchSourceType.GITHUB to "https://github.com/MorpheApp/morphe-patches/pull/7307",
                PatchSourceType.JSON to "https://git.example.org/owner/repo/raw/branch/main/patches-bundle.json",
            ),
            sources.map { (val type, val url) -> type to url },
        )
        assertEquals(
            listOf("GitHub", "GitLab", "Pinned", "Codeberg", "MorpheApp/morphe-patches#7307", "Self-hosted"),
            sources.map { it.name },
        )
        assertEquals(listOf(true, false, true, true, true, true), sources.map { it.enabled })
        assertEquals(listOf(true, false, false, false, false, false), sources.map { it.usePreRelease })
        assertEquals(sources.size, sources.map { it.id }.toSet().size)
    }

    @Test
    fun `a bundle on dev becomes its repository on pre-release`() {
        mapOf(
            "https://raw.githubusercontent.com/owner/repo/dev/patches-bundle.json" to "https://github.com/owner/repo",
            "https://gitlab.com/group/sub/repo/-/raw/dev/patches-bundle.json" to "https://gitlab.com/group/sub/repo",
            "https://codeberg.org/owner/repo/raw/branch/dev/patches-bundle.json" to "https://codeberg.org/owner/repo",
        ).forEach { [link, repository] ->
            (val url, val usePreRelease) = read(link)
            assertEquals(repository, url)
            assertTrue(usePreRelease, link)
        }
    }

    @Test
    fun `other json links are kept as they are`() {
        listOf(
            "https://raw.githubusercontent.com/owner/repo/main/bundles/custom.json",
            "https://raw.githubusercontent.com/owner/repo/main/bundles/patches-bundle.json",
            "https://raw.githubusercontent.com/owner/repo/nightly/patches-bundle.json",
            "https://gitlab.com/owner/repo/-/raw/nightly/patches-bundle.json",
            "https://codeberg.org/owner/repo/raw/tag/v1.0.0/patches-bundle.json",
            "https://example.com/patches.json",
        ).forEach { link ->
            (val type, val url) = read(link)
            assertEquals(PatchSourceType.JSON, type, link)
            assertEquals(link, url)
        }
    }

    @Test
    fun `pre-release is dropped where a source has no channels`() {
        assertFalse(read("https://example.com/patches.json", prerelease = true).usePreRelease)
        assertFalse(read("https://github.com/owner/repo/pull/1", prerelease = true).usePreRelease)
    }

    @Test
    fun `the name the user gave a source wins`() {
        val link = "https://example.com/patches.json"
        assertEquals("Mine", read(link, extra = """"displayName": "Mine",""").name)
        assertEquals("Name", read(link, extra = """"displayName": " ",""").name)
    }

    @Test
    fun `links that are no remote source are skipped`() {
        val sources = readManagerSources(
            """{"settings": {"customBundles": [${entry("Local", "local", 0)}, ${entry("Good", "https://example.com/a.json", 1)}]}}"""
        )
        assertEquals(listOf("Good"), sources?.map { it.name })
    }

    @Test
    fun `other files are told apart from an export without sources`() {
        assertNull(readManagerSources("not json"))
        assertNull(readManagerSources(""))
        assertNull(readManagerSources("[]"))
        // Patch selections export (not a settings export)
        assertNull(readManagerSources("""{"version": 1, "exportDate": "2026-08-11T12:00:00", "bundles": []}"""))

        assertEquals(emptyList(), readManagerSources("""{"settings": {}}"""))
        assertEquals(emptyList(), readManagerSources("""{"settings": {"customBundles": []}}"""))
    }

    @Test
    fun `writes only transferable sources with the fields Manager needs`() {
        val text = writeManagerSources(
            listOf(
                DEFAULT_PATCH_SOURCE,
                PatchSource("1", "Repo", PatchSourceType.GITHUB, "https://github.com/owner/repo", usePreRelease = true),
                PatchSource("2", "File", PatchSourceType.LOCAL, filePath = "/tmp/patches.mpp"),
                PatchSource("3", "Off", PatchSourceType.JSON, "https://example.com/patches.json", enabled = false),
            )
        )

        val root = Json.parseToJsonElement(text).jsonObject
        assertEquals(setOf("settings"), root.keys)
        val settings = root.getValue("settings").jsonObject
        assertEquals(setOf("customBundles"), settings.keys)
        val written = settings.getValue("customBundles").jsonArray.map { source ->
            source.jsonObject.mapValues { [_, value] -> value.jsonPrimitive.content }
        }
        assertEquals(
            listOf(
                mapOf(
                    "name" to "Repo", "source" to "https://github.com/owner/repo", "enabled" to "true",
                    "autoUpdate" to "true", "sortOrder" to "0", "prerelease" to "true",
                ),
                mapOf(
                    "name" to "Off", "source" to "https://example.com/patches.json", "enabled" to "false",
                    "autoUpdate" to "true", "sortOrder" to "1", "prerelease" to "false",
                ),
            ),
            written,
        )
    }

    @Test
    fun `an export read here and written again describes the same sources`() {
        val sources = readManagerSources(export)!!
        val again = readManagerSources(writeManagerSources(sources))!!
        assertEquals(sources.map { it.copy(id = "") }, again.map { it.copy(id = "") })
    }

    @Test
    fun `every link to the default bundle of a repository is the same source`() {
        val expected = sourceLinkKey("https://github.com/Owner/Repo")
        listOf("main", "dev", "refs/heads/main", "refs/heads/dev").forEach { branch ->
            assertEquals(expected, sourceLinkKey("https://raw.githubusercontent.com/owner/repo/$branch/patches-bundle.json"))
        }
        assertEquals(
            sourceLinkKey("https://codeberg.org/owner/repo"),
            sourceLinkKey("https://codeberg.org/owner/repo/raw/branch/main/patches-bundle.json"),
        )
        assertEquals(
            sourceLinkKey("https://gitlab.com/group/sub/repo"),
            sourceLinkKey("https://gitlab.com/group/sub/repo/-/raw/main/patches-bundle.json"),
        )
        assertNotEquals(expected, sourceLinkKey("https://github.com/owner/repo/pull/1"))
        assertNotEquals(expected, sourceLinkKey("https://raw.githubusercontent.com/owner/repo/main/custom.json"))
    }
}
