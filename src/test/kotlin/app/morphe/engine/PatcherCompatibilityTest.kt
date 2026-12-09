/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class PatcherCompatibilityTest {

    @Test
    fun `failed class comes from the linkage error message`() {
        val clash = IllegalAccessError(
            "class org.slf4j.helpers.MarkerIgnoringBase cannot access its abstract superclass " +
                "org.slf4j.helpers.NamedLoggerBase (org.slf4j.helpers.MarkerIgnoringBase is in unnamed module)"
        )
        assertEquals("org.slf4j.helpers.MarkerIgnoringBase", clash.failedClass)
        assertEquals("app.morphe.patcher.Foo", NoClassDefFoundError("app/morphe/patcher/Foo").failedClass)
        assertEquals("LinkageError", LinkageError().failedClass)
    }
}
