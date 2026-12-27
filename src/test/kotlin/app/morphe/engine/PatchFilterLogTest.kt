/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.patch
import kotlin.test.Test
import kotlin.test.assertEquals

class PatchFilterLogTest {
    private val app = Compatibility(packageName = "com.example", name = "Example", targets = listOf(AppTarget("1.0")))
    private val dependency = patch("Dependency") { compatibleWith(app) }
    private val unrelated = patch("Unrelated", default = false) { compatibleWith(app) }
    private val dependent = patch("Dependent") {
        compatibleWith(app)
        dependsOn(patch { dependsOn(dependency) })
    }

    private fun filter(vararg disabled: String): Pair<Set<Patch>, List<String>> {
        val patches = setOf(dependency, unrelated, dependent)
        val log = mutableListOf<String>()
        val selected = PatchEngine.filterBundlePatches(
            patches = patches,
            names = patches.associateWith { it.name!! } + (dependent to "Dependent (2)"),
            packageName = "com.example",
            packageVersion = "1.0",
            packageVersionCode = null,
            formFactor = null,
            enabledNames = emptySet(),
            enabledIndices = emptySet(),
            disabledNames = disabled.toSet(),
            disabledIndices = emptySet(),
            jsonEnabledPatches = emptySet(),
            jsonDisabledPatches = emptySet(),
            exclusive = false,
            force = false,
            log = log::add,
        )
        return selected to log
    }

    @Test
    fun `a disabled patch that a selected one depends on is not logged as skipped`() {
        val [selected, log] = filter("Dependency")

        assertEquals(setOf(dependent), selected)
        assertEquals(
            listOf("Including disabled: Dependency, required by Dependent (2)", "Skipping disabled: Unrelated (default)"),
            log
        )
    }

    @Test
    fun `a disabled patch is skipped once nothing selected depends on it`() {
        val [selected, log] = filter("Dependency", "Dependent (2)")

        assertEquals(emptySet(), selected)
        assertEquals(
            listOf(
                "Skipping disabled: Dependency",
                "Skipping disabled: Unrelated (default)",
                "Skipping disabled: Dependent (2)",
            ),
            log
        )
    }
}
