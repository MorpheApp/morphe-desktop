/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.MorpheConstants
import app.morphe.engine.network.createHttpClient
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class BlocklistRepositoryTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-blocklist-test").toFile()
    private val cacheFile: File get() = File(tmpDir, "blocked-sources.json")
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @AfterTest
    fun cleanup() {
        tmpDir.deleteRecursively()
    }

    private fun startServer(
        handler: (userAgent: String?) -> Pair<Int, String>,
    ): Pair<HttpServer, String> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v2/blocked-sources") { exchange ->
            val [status, body] = handler(exchange.requestHeaders.getFirst("User-Agent"))
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server to "http://127.0.0.1:${server.address.port}/v2/blocked-sources"
    }

    @Test
    fun `refresh fetches blocklist with user agent caches to disk and reloads offline`() {
        runBlocking {
            var seenUserAgent: String? = null
            val payload = """
                {
                  "version": 1,
                  "blocked": [
                    { "provider": "GitHub", "repo": "BadOrg/BadRepo", "reason": "malware distribution" },
                    { "provider": "gitlab", "repo": "Group/Sub/Repo" },
                    { "provider": "", "repo": "ignored/blank-provider" },
                    { "provider": "github", "repo": "   " }
                  ]
                }
            """.trimIndent()
            val [server, url] = startServer { ua ->
                seenUserAgent = ua
                200 to payload
            }
            val http = createHttpClient(json)
            try {
                val repo = BlocklistRepository(
                    http = http,
                    json = json,
                    cacheFileProvider = { cacheFile },
                    endpointUrl = url,
                )
                assertTrue(repo.refresh())
                assertEquals(MorpheConstants.MORPHE_USER_AGENT, seenUserAgent)
                assertTrue(seenUserAgent!!.startsWith("Morphe-Desktop/"))
                assertEquals(2, repo.entries.value.size)
                assertEquals("malware distribution", repo.entryForKey("github=badorg/badrepo")?.reason)
                assertNotNull(repo.entryForKey("GITHUB=BADORG/BADREPO"))
                assertNotNull(repo.entryForUrl("https://github.com/badorg/badrepo"))
                assertNotNull(repo.entryForUrl("Group/Sub/Repo".let { "https://gitlab.com/$it" }))
                assertTrue(cacheFile.exists())

                val offlineRepo = BlocklistRepository(
                    http = http,
                    json = json,
                    cacheFileProvider = { cacheFile },
                    endpointUrl = url,
                )
                offlineRepo.loadFromCache()
                assertEquals(2, offlineRepo.entries.value.size)
                assertNotNull(offlineRepo.entryForKey("github=badorg/badrepo"))
                assertNotNull(offlineRepo.entryForKey("gitlab=group/sub/repo"))
            } finally {
                server.stop(0)
                http.close()
            }
        }
    }

    @Test
    fun `refresh preserves previous entries on server error malformed json and unreachable host`(): Unit = runBlocking {
        var mode = "ok"
        val validPayload = """
            { "version": 1, "blocked": [ { "provider": "github", "repo": "evil/repo", "reason": "blocked" } ] }
        """.trimIndent()
        val [server, url] = startServer {
            when (mode) {
                "ok" -> 200 to validPayload
                "error" -> 500 to "Internal error"
                else -> 200 to "{not valid json"
            }
        }
        val http = createHttpClient(json)
        try {
            val repo = BlocklistRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = url,
            )
            assertTrue(repo.refresh())
            assertNotNull(repo.entryForKey("github=evil/repo"))

            mode = "error"
            assertFalse(repo.refresh())
            assertNotNull(repo.entryForKey("github=evil/repo"))

            mode = "bad-json"
            assertFalse(repo.refresh())
            assertNotNull(repo.entryForKey("github=evil/repo"))

            val unreachablePort = server.address.port
            server.stop(0)
            val unreachableRepo = BlocklistRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = "http://127.0.0.1:$unreachablePort/v2/blocked-sources",
            )
            unreachableRepo.loadFromCache()
            assertFalse(unreachableRepo.refresh())
            assertNotNull(unreachableRepo.entryForKey("github=evil/repo"))
        } finally {
            server.stop(0)
            http.close()
        }
    }

    @Test
    fun `toBlocklistKey normalizes supported source formats and ignores arbitrary hosts`() {
        assertEquals("github=owner/repo", BlocklistRepository.toBlocklistKey("https://github.com/Owner/Repo"))
        assertEquals("github=owner/repo", BlocklistRepository.toBlocklistKey("https://github.com/Owner/Repo/pull/42"))
        assertEquals(
            "github=owner/repo",
            BlocklistRepository.toBlocklistKey("https://raw.githubusercontent.com/Owner/Repo/main/patches-bundle.json"),
        )
        assertEquals("github=owner/repo", BlocklistRepository.toBlocklistKey("Owner/Repo"))
        assertEquals(
            "github=owner/repo",
            BlocklistRepository.toBlocklistKey("https://morphe.software/add-source?github=Owner/Repo"),
        )
        assertEquals(
            "gitlab=group/sub/repo",
            BlocklistRepository.toBlocklistKey("https://morphe.software/add-source?gitlab=Group/Sub/Repo"),
        )
        assertEquals(
            "gitlab=group/sub/repo",
            BlocklistRepository.toBlocklistKey("https://gitlab.com/Group/Sub/Repo"),
        )
        assertEquals(
            "gitlab=group/sub/repo",
            BlocklistRepository.toBlocklistKey("https://gitlab.com/Group/Sub/Repo/-/raw/main/patches-bundle.json"),
        )
        assertEquals(
            "codeberg=owner/repo",
            BlocklistRepository.toBlocklistKey("https://morphe.software/add-source?codeberg=Owner/Repo"),
        )
        assertEquals(
            "codeberg=owner/repo",
            BlocklistRepository.toBlocklistKey("https://codeberg.org/Owner/Repo/raw/branch/main/patches-bundle.json"),
        )
        assertNull(BlocklistRepository.toBlocklistKey("https://example.com/patches-bundle.json"))
        assertNull(BlocklistRepository.toBlocklistKey("   "))
    }

    @Test
    fun `resolveCliFiles rejects blocked remote source with reason and allows local file`() {
        val [server, url] = startServer {
            200 to """
                {
                  "version": 1,
                  "blocked": [
                    { "provider": "github", "repo": "bad/source", "reason": "malicious patches" }
                  ]
                }
            """.trimIndent()
        }
        val http = createHttpClient(json)
        val localMpp = File(tmpDir, "local.mpp").apply { writeText("stub") }
        try {
            val blocklist = BlocklistRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = url,
            )

            val localResult = PatchResolver.resolveCliFiles(
                patchFiles = listOf(localMpp),
                prerelease = false,
                httpClient = http,
                blocklistRepository = blocklist,
            )
            assertEquals(setOf(localMpp), localResult)

            val ex = assertFailsWith<IllegalArgumentException> {
                PatchResolver.resolveCliFiles(
                    patchFiles = listOf(File("https://github.com/bad/source")),
                    prerelease = false,
                    httpClient = http,
                    blocklistRepository = blocklist,
                )
            }
            assertTrue(ex.message.orEmpty().contains("blocked", ignoreCase = true))
            assertTrue(ex.message.orEmpty().contains("malicious patches", ignoreCase = true))
        } finally {
            server.stop(0)
            http.close()
        }
    }
}
