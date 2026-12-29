/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.network.createHttpClient
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class PatchSourceManagerImportTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-psm-import-test").toFile()
    private val json = Json { ignoreUnknownKeys = true }
    private val http = createHttpClient(json)
    private val configRepository = ConfigRepository { File(tmpDir, "config.json") }
    private val blocklistFile = File(tmpDir, "blocked-sources.json")
    private val manager = PatchSourceManager(
        http,
        configRepository,
        BlocklistRepository(http, json, { blocklistFile }, "http://127.0.0.1:1/unused"),
    )

    @AfterTest
    fun cleanup() {
        http.close()
        tmpDir.deleteRecursively()
    }

    private fun source(id: String, url: String, type: PatchSourceType = PatchSourceType.GITHUB) =
        PatchSource(id = id, name = id, type = type, url = url)

    private suspend fun listedIds() = configRepository.loadConfig().patchSource.map { it.id }

    @Test
    fun `new sources go to the end in one change and a second import adds nothing`() = runBlocking {
        configRepository.addPatchSource(source("mine", "https://github.com/owner/mine"))
        manager.initialize()
        val before = manager.sourceVersion.value
        val incoming = listOf(
            source("a", "https://github.com/owner/a"),
            source("b", "https://example.com/b.json", PatchSourceType.JSON).copy(enabled = false),
            // PR on the built-in repo should be treated as a separate source.
            source("pr", "https://github.com/MorpheApp/morphe-patches/pull/1"),
        )

        assertEquals(3, manager.importSources(incoming))
        assertEquals(listOf(DEFAULT_PATCH_SOURCE.id, "mine", "a", "b", "pr"), listedIds())
        assertEquals(before + 1, manager.sourceVersion.value)
        assertEquals(listOf(DEFAULT_PATCH_SOURCE.id, "mine", "a", "pr"), manager.getEnabledSourcesSync().map { it.id })

        assertEquals(0, manager.importSources(incoming))
        assertEquals(5, listedIds().size)
        assertEquals(before + 1, manager.sourceVersion.value)
    }

    @Test
    fun `sources already listed under another link are left alone`() = runBlocking {
        val github = source("gh", "https://github.com/Owner/Repo").copy(name = "Renamed", enabled = false)
        val gitlab = source("gl", "https://gitlab.com/group/sub/repo", PatchSourceType.GITLAB)
        val codebergBundle =
            source("cb", "https://codeberg.org/owner/repo/raw/branch/main/patches-bundle.json", PatchSourceType.JSON)
        listOf(github, gitlab, codebergBundle).forEach { configRepository.addPatchSource(it) }
        manager.initialize()

        val added = manager.importSources(
            listOf(
                source("1", "https://raw.githubusercontent.com/owner/repo/refs/heads/main/patches-bundle.json", PatchSourceType.JSON),
                source("2", "https://gitlab.com/group/sub/repo", PatchSourceType.GITLAB),
                source("3", "https://codeberg.org/owner/repo", PatchSourceType.CODEBERG),
                source("4", DEFAULT_PATCH_SOURCE.url!!),
                source("5", "https://github.com/owner/new"),
                source("6", "https://github.com/Owner/New"),
            )
        )

        assertEquals(1, added)
        assertEquals(
            listOf(DEFAULT_PATCH_SOURCE, github, gitlab, codebergBundle, source("5", "https://github.com/owner/new")),
            configRepository.loadConfig().patchSource,
        )
    }

    @Test
    fun `blocked sources are skipped`() = runBlocking {
        blocklistFile.writeText("""[{"provider": "github", "repo": "bad/repo"}]""")
        manager.initialize()

        val added = manager.importSources(
            listOf(source("bad", "https://github.com/bad/repo"), source("good", "https://github.com/good/repo"))
        )

        assertEquals(1, added)
        assertEquals(listOf(DEFAULT_PATCH_SOURCE.id, "good"), listedIds())
    }
}
