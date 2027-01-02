/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import app.morphe.engine.MorpheData
import app.morphe.engine.MultiSourceLoader
import app.morphe.engine.model.PatchMetadata
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import java.io.File
import java.nio.file.Files
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceSnapshotsTest {

    private val scratch: File = Files.createTempDirectory("morphe-snapshots-test").toFile()
    private val first = source("First")
    private val second = source("Second")
    private val unsaved = source("Unsaved")

    @AfterTest
    fun cleanUp() {
        scratch.deleteRecursively()
        listOf(first, second, unsaved).forEach {
            File(MorpheData.patchesDir, ".snapshots/${it.id}.json").delete()
        }
    }

    @Test
    fun `a source without a snapshot does not hold back the others`() {
        save(first, second)

        (val resolved, val unionPatches, val patchesBySource) = read(first, unsaved, second)

        assertEquals(listOf(first.id, second.id), resolved.map { it.source.id })
        assertEquals(listOf("First patch", "Second patch"), unionPatches.map { it.name })
        assertEquals(setOf(first.id, second.id), patchesBySource.keys)
    }

    @Test
    fun `a source saved under other settings is left out`() {
        save(first, second)

        val result = SourceSnapshots.read(
            enabled = listOf(first to null, second to null),
            keys = mapOf(first.id to "other settings", second.id to KEY),
        )

        assertEquals(listOf(second.id), result.resolved.map { it.source.id })
    }

    @Test
    fun `a source whose bundle changed or is gone is left out`() {
        save(first, second)

        bundleOf(first).appendText("changed")
        assertEquals(listOf(second.id), read(first, second).resolved.map { it.source.id })

        bundleOf(first).delete()
        assertEquals(listOf(second.id), read(first, second).resolved.map { it.source.id })
    }

    @Test
    fun `a source renamed since shows its new name`() {
        save(first)

        assertEquals("Renamed", read(first.copy(name = "Renamed")).resolved.single().source.name)
        assertEquals("First", read(first.copy(name = "first.mpp")).resolved.single().source.name)
    }

    @Test
    fun `the newest available version is kept`() {
        save(first)

        assertEquals("v2.0.0", read(first).resolved.single().latestAvailableVersion)
    }

    private fun source(name: String) =
        PatchSource(UUID.randomUUID().toString(), name, PatchSourceType.GITHUB, url = "https://github.com/Owner/$name")

    private fun bundleOf(source: PatchSource) = File(scratch, "${source.name}.mpp")

    private fun read(vararg sources: PatchSource) =
        SourceSnapshots.read(sources.map { it to null }, sources.associate { it.id to KEY })

    private fun save(vararg sources: PatchSource) {
        val patches = sources.associate { (val id, val name) -> id to listOf(PatchMetadata(name = "$name patch")) }
        val result = EnabledSourcesLoader.Result(
            resolved = sources.map {
                EnabledSourcesLoader.ResolvedSource(
                    source = it,
                    patchFile = bundleOf(it).apply { writeText(it.name) },
                    resolvedVersion = "v1.0.0",
                    latestAvailableVersion = "v2.0.0",
                )
            },
            loaded = MultiSourceLoader.Result(emptyList(), emptySet(), emptyMap()),
            unionPatches = patches.values.flatten(),
            patchesBySource = patches,
        )
        SourceSnapshots.write(result, sources.associate { it.id to KEY })
    }

    private companion object {
        const val KEY = "settings"
    }
}
