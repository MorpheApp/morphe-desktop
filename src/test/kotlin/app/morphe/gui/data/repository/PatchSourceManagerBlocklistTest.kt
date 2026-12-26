/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.network.createHttpClient
import app.morphe.engine.patches.BlocklistRepository
import app.morphe.engine.patches.RemotePatchSourceFactory
import app.morphe.gui.data.model.DEFAULT_PATCH_SOURCE
import app.morphe.gui.data.model.PatchSource
import app.morphe.gui.data.model.PatchSourceType
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class PatchSourceManagerBlocklistTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-psm-blocklist-test").toFile()
    private val configFile: File get() = File(tmpDir, "config.json")
    private val cacheFile: File get() = File(tmpDir, "blocked-sources.json")
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @AfterTest
    fun cleanup() {
        tmpDir.deleteRecursively()
    }

    private fun startServer(payloadProvider: () -> String): Pair<HttpServer, String> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v2/blocked-sources") { exchange ->
            val bytes = payloadProvider().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server to "http://127.0.0.1:${server.address.port}/v2/blocked-sources"
    }

    @Test
    fun `blocked sources are excluded without mutating persisted enabled flag and guards reject mutations`() = runBlocking {
        var payload = """
            {
              "version": 1,
              "blocked": [
                { "provider": "github", "repo": "bad/repo", "reason": "unsafe" },
                { "provider": "github", "repo": "${RemotePatchSourceFactory.DEFAULT_REPO_PATH}", "reason": "should not block default" }
              ]
            }
        """.trimIndent()
        val [server, url] = startServer { payload }
        val http = createHttpClient(json)
        try {
            val configRepo = ConfigRepository { configFile }
            val blockedSource = PatchSource(
                id = "bad-1",
                name = "Bad Source",
                type = PatchSourceType.GITHUB,
                url = "https://github.com/bad/repo",
                enabled = true,
            )
            val localSource = PatchSource(
                id = "local-1",
                name = "Local Source",
                type = PatchSourceType.LOCAL,
                filePath = File(tmpDir, "local.mpp").absolutePath,
                enabled = true,
            )
            val goodSource = PatchSource(
                id = "good-1",
                name = "Good Source",
                type = PatchSourceType.GITHUB,
                url = "https://github.com/good/repo",
                enabled = true,
            )
            configRepo.addPatchSource(blockedSource)
            configRepo.addPatchSource(localSource)
            configRepo.addPatchSource(goodSource)

            val blocklist = BlocklistRepository(http, json, { cacheFile }, url)
            val manager = PatchSourceManager(http, configRepo, blocklist)
            manager.initialize()
            assertEquals(setOf(DEFAULT_PATCH_SOURCE.id, "bad-1", "local-1", "good-1"), manager.getEnabledSourcesSync().map { it.id }.toSet())

            val vBefore = manager.sourceVersion.value
            manager.refreshBlocklist()
            // Version bumps because bad-1 became blocked.
            assertEquals(vBefore + 1, manager.sourceVersion.value)

            // DEFAULT and LOCAL are never blocked; bad-1 is excluded without changing config.json.
            assertNull(manager.blockedEntryFor(DEFAULT_PATCH_SOURCE))
            assertNull(manager.blockedEntryFor(localSource))
            assertEquals("unsafe", manager.blockedSources.value["bad-1"]?.reason)
            assertEquals(
                setOf(DEFAULT_PATCH_SOURCE.id, "local-1", "good-1"),
                manager.getEnabledSourcesSync().map { it.id }.toSet(),
            )
            assertEquals(
                setOf(DEFAULT_PATCH_SOURCE.id, "local-1", "good-1"),
                manager.getEnabledRepositories().map { it.first.id }.toSet(),
            )
            assertTrue(configRepo.loadConfig().patchSource.first { it.id == "bad-1" }.enabled)

            // Refreshing with unchanged blocklist must NOT bump sourceVersion.
            val vUnchanged = manager.sourceVersion.value
            manager.refreshBlocklist()
            assertEquals(vUnchanged, manager.sourceVersion.value)

            // Guards reject addSource, updateSource, and setSourceEnabled(true) for blocked sources.
            manager.addSource(
                PatchSource(
                    id = "bad-2",
                    name = "Bad Duplicate",
                    type = PatchSourceType.GITHUB,
                    url = "https://github.com/BAD/REPO",
                )
            )
            assertFalse(configRepo.loadConfig().patchSource.any { it.id == "bad-2" })

            manager.updateSource(goodSource.copy(url = "https://github.com/bad/repo"))
            assertEquals("https://github.com/good/repo", configRepo.loadConfig().patchSource.first { it.id == "good-1" }.url)

            val vBeforeEnable = manager.sourceVersion.value
            manager.setSourceEnabled("bad-1", true)
            assertEquals(vBeforeEnable, manager.sourceVersion.value)
            assertFalse(manager.getEnabledSourcesSync().any { it.id == "bad-1" })

            // Unblocking upstream restores the source and bumps sourceVersion.
            payload = """{ "version": 1, "blocked": [] }"""
            manager.refreshBlocklist()
            assertEquals(vBeforeEnable + 1, manager.sourceVersion.value)
            assertTrue(manager.blockedSources.value.isEmpty())
            assertTrue(manager.getEnabledSourcesSync().any { it.id == "bad-1" })
        } finally {
            server.stop(0)
            http.close()
        }
    }
}
