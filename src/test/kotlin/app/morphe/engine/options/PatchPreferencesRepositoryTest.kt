/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.options

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * Builds of one app for different devices share saved preferences, while each run offers only the
 * patches of its own build. A save for one build must not drop what was chosen for the other.
 */
class PatchPreferencesRepositoryTest {
    private fun <T> withRepository(block: suspend (PatchPreferencesRepository) -> T): T {
        val directory = createTempDirectory().toFile()
        return try {
            runBlocking { block(PatchPreferencesRepository(directory.resolve("preferences.json"))) }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `a save keeps the entries it is told to keep`() = withRepository { repository ->
        repository.save(SOURCE, APP, enabledPatchNames = setOf("Shared"), disabledPatchNames = setOf("TV only"))
        repository.save(
            SOURCE,
            APP,
            enabledPatchNames = setOf("Shared", "Phone only"),
            disabledPatchNames = emptySet(),
            keeping = setOf("TV only")
        )

        val patches = repository.get(SOURCE, APP)!!.patches
        assertEquals(setOf("Shared", "Phone only", "TV only"), patches.keys)
        assertEquals(false, patches.getValue("TV only").enabled)
    }

    @Test
    fun `a save replaces every entry it is not told to keep`() = withRepository { repository ->
        repository.save(SOURCE, APP, enabledPatchNames = setOf("Removed"), disabledPatchNames = emptySet())
        repository.save(SOURCE, APP, enabledPatchNames = setOf("Shared"), disabledPatchNames = emptySet())

        assertEquals(setOf("Shared"), repository.get(SOURCE, APP)!!.patches.keys)
    }

    private companion object {
        const val SOURCE = "Source"
        const val APP = "com.example"
    }
}
