/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class DownloadHelperRepositoryTest {

    private val scratch: File = Files.createTempDirectory("helper-repository-test").toFile()
    private val folder = File(scratch, "download-helpers")
    private val config = InMemoryConfigRepository()
    private val repository by lazy { DownloadHelperRepository(config, folder) }

    @AfterTest
    fun cleanup() {
        scratch.deleteRecursively()
    }

    private fun registration(path: File, version: String = "1.0", name: String = "Example") =
        """{"protocolVersion":1,"id":"com.example","name":"$name","version":"$version","launch":{"type":"executable","path":${HelperJson.encodeToString(path.path)}}}"""

    private fun register(json: String) = File(folder.apply { mkdirs() }, "com.example.json").writeText(json)

    private fun program(name: String) = File(scratch, name).apply { writeText("") }

    private suspend fun awaitState(condition: (DownloadHelpersState) -> Boolean): DownloadHelpersState =
        withTimeout(15.seconds) { repository.state.first { !it.isScanning && condition(it) } }

    @Test
    fun `a picked file is described, saved and trusted only once the user says so`() = runBlocking {
        val file = File(scratch, "helper.sh").writeHelperScript(
            """[ "$1" = "--morphe-describe" ] && echo '{"protocolVersion":1,"id":"com.example","name":" Example ","version":"1.0"}'"""
        )
        val added = assertIs<AddHelperResult.Added>(repository.add(file)).helper
        assertEquals("Example", added.name)
        assertFalse(added.isTrusted)
        assertEquals(added, repository.state.value.awaitingTrust)
        assertEquals(listOf("com.example.json"), folder.list()?.toList())

        repository.trust(added)
        val state = awaitState { it.trusted.isNotEmpty() }
        assertNull(state.awaitingTrust)
        assertEquals(file.absolutePath, state.trusted.single().launch.path)
    }

    @Test
    fun `a picked file that does not describe itself is not added`() = runBlocking {
        assertEquals(AddHelperResult.NoAnswer, repository.add(File(scratch, "fails.sh").writeHelperScript("exit 1")))
        assertEquals(AddHelperResult.InvalidAnswer, repository.add(File(scratch, "other.sh").writeHelperScript("echo hello")))
        assertTrue(folder.list().orEmpty().isEmpty())
    }

    @Test
    fun `a new version at the same path stays trusted`() = runBlocking {
        val file = program("helper")
        register(registration(file))
        repository.trust(awaitState { it.helpers.isNotEmpty() }.helpers.single())
        awaitState { it.trusted.isNotEmpty() }

        register(registration(file, version = "2.0"))
        repository.rescan()
        val updated = awaitState { it.helpers.single().version == "2.0" }.helpers.single()
        assertTrue(updated.isTrusted)
        assertEquals("1.0", updated.updatedFrom)
    }

    @Test
    fun `forgetting a moved helper keeps its new registration`() = runBlocking {
        val old = program("old")
        register(registration(old))
        repository.trust(awaitState { it.helpers.isNotEmpty() }.helpers.single())
        awaitState { it.trusted.isNotEmpty() }

        val new = program("new")
        register(registration(new))
        repository.rescan()
        (val helpers, val awaitingTrust) = awaitState { it.helpers.size == 2 }
        assertEquals(new.path, awaitingTrust?.launch?.path, "the new path has to be trusted again")

        repository.forget(helpers.single { it.trust == HelperTrust.MISSING })
        assertEquals(new.path, awaitState { it.helpers.size == 1 }.helpers.single().launch.path)
    }

    @Test
    fun `invalid registrations are ignored`() = runBlocking {
        register("not json")
        File(folder, "other-id.json").writeText(registration(program("helper")))
        File(folder, "com.gone.json").writeText(
            """{"protocolVersion":1,"id":"com.gone","name":"Gone","version":"1","launch":{"type":"jar","path":"/nonexistent.jar"}}"""
        )
        register(registration(program("helper"), name = "N".repeat(80)))
        assertEquals("N".repeat(50), awaitState { it.helpers.isNotEmpty() }.helpers.single().name)
    }
}
