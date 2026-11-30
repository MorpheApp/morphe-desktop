/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import app.morphe.engine.model.Release
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionUtilsTest {

    @Test
    fun `stable outranks a pre-release of the same base`() {
        assertFalse(isNewerVersion("1.39.0-dev.5", "1.39.0"))
        assertTrue(isNewerVersion("1.39.0", "1.39.0-dev.5"))
        assertTrue(isNewerVersion("2.0.0", "2.0.0-dev.22"))
        assertFalse(isNewerVersion("2.0.0-dev.22", "2.0.0"))
    }

    @Test
    fun `pre-release ordinals compare numerically not lexically`() {
        assertTrue(isNewerVersion("1.39.0-dev.10", "1.39.0-dev.4"))
        assertFalse(isNewerVersion("1.39.0-dev.4", "1.39.0-dev.10"))
        assertTrue(isNewerVersion("v1.39.0-dev.9", "v1.39.0-dev.2"))
    }

    @Test
    fun `base version wins over pre-release status`() {
        assertTrue(isNewerVersion("1.39.0-dev.1", "1.38.0"))
        assertTrue(isNewerVersion("1.39.0-dev.1", "1.38.9"))
        assertFalse(isNewerVersion("1.38.0", "1.39.0-dev.1"))
    }

    @Test
    fun `blank and unknown never report an update`() {
        assertFalse(isNewerVersion(null, "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", null))
        assertFalse(isNewerVersion("", "1.0.0"))
        assertFalse(isNewerVersion("  ", "1.0.0"))
        assertFalse(isNewerVersion("unknown", "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", "UNKNOWN"))
    }

    @Test
    fun `equal versions are never newer`() {
        assertFalse(isNewerVersion("1.38.0", "1.38.0"))
        assertFalse(isNewerVersion("v1.38.0", "1.38.0"))
        assertFalse(isNewerVersion("1.39.0-dev.4", "1.39.0-dev.4"))
    }

    private fun release(tag: String) = Release(tagName = tag, isPrerelease = tag.isDevTag())

    @Test
    fun `dev follower takes the newer stable when the dev manifest is stale`() {
        val picked = newerRelease(release("v1.38.0-dev.3"), release("v1.39.0"))
        assertEquals("v1.39.0", picked?.tagName)
    }

    @Test
    fun `dev follower stays on dev while dev leads`() {
        val picked = newerRelease(release("v1.40.0-dev.1"), release("v1.39.0"))
        assertEquals("v1.40.0-dev.1", picked?.tagName)
    }

    @Test
    fun `a stable cut from the tracked dev line wins`() {
        val picked = newerRelease(release("v1.39.0-dev.7"), release("v1.39.0"))
        assertEquals("v1.39.0", picked?.tagName)
    }

    @Test
    fun `equal versions resolve to the tracked dev channel`() {
        val picked = newerRelease(release("v1.39.0"), release("1.39.0"))
        assertEquals("v1.39.0", picked?.tagName)
    }

    @Test
    fun `a missing channel falls back to the other`() {
        assertEquals("v1.39.0", newerRelease(null, release("v1.39.0"))?.tagName)
        assertEquals("v1.40.0-dev.1", newerRelease(release("v1.40.0-dev.1"), null)?.tagName)
        assertNull(newerRelease(null, null))
    }

    @Test
    fun `dev tags are recognised from the tag alone`() {
        assertTrue("v1.39.0-dev.4".isDevTag())
        assertTrue("2.0.0-beta.1".isDevTag())
        assertTrue("2.0.0-ALPHA".isDevTag())
        assertFalse("v1.39.0".isDevTag())
        assertFalse(null.isDevTag())
    }
}
