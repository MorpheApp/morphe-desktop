/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PatchCacheTest {

    private val repoPath = "cache-test/patches"

    @AfterTest
    fun cleanup() {
        PatchCache.sourceDir(repoPath).deleteRecursively()
    }

    private fun cache(name: String) = File(PatchCache.sourceDir(repoPath), name).apply { writeText("x") }

    @Test
    fun `finds a cached version by its tag or file name`() {
        val tagged = cache("v1.13.0__patches.mpp")
        val named = cache("patches-1.12.0.mpp")
        cache("v1.13.0-dev.2__patches-1.13.0-dev.2.mpp")

        assertEquals(tagged, PatchCache.findCachedByVersion(repoPath, "v1.13.0"))
        assertEquals(tagged, PatchCache.findCachedByVersion(repoPath, "1.13.0"))
        assertEquals(named, PatchCache.findCachedByVersion(repoPath, "v1.12.0"))
    }

    @Test
    fun `does not take another cached version for the wanted one`() {
        cache("v1.13.0-dev.21__patches-1.13.0-dev.21.mpp")
        cache("patches-11.3.0.mpp")

        for (version in listOf("v1.13.0", "v1.13.0-dev.2", "v1.3.0")) {
            assertNull(PatchCache.findCachedByVersion(repoPath, version), version)
        }
    }
}
