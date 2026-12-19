/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.network.createHttpClient
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.time.Instant
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class PeopleRepositoryTest {

    private val tmpDir: File = Files.createTempDirectory("morphe-people-test").toFile()
    private val cacheFile: File get() = File(tmpDir, "people.json")
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @AfterTest
    fun cleanup() {
        tmpDir.deleteRecursively()
    }

    private fun samplePayload(): String = """
        {
          "contributors": [
            {
              "name": "Alice",
              "url": "https://github.com/alice",
              "avatar": "https://avatars.githubusercontent.com/u/1?v=4"
            },
            {
              "name": "Bob",
              "url": "https://github.com/bob"
            }
          ],
          "supporters": [
            {
              "name": "MegaBacker",
              "url": "https://opencollective.com/megabacker",
              "avatar": "https://images.opencollective.com/mega/avatar.png",
              "mega": true
            },
            {
              "name": "SupporterTwo",
              "url": "https://opencollective.com/supporter2"
            }
          ],
          "supporters_total": 42
        }
    """.trimIndent()

    private fun detailsPayload(): String = """
        {
          "contributors": [
            { "name": "alice", "url": "https://github.com/alice" },
            { "name": "bob", "url": "https://github.com/bob" }
          ],
          "contributors_3_months": [
            { "name": "alice", "url": "https://github.com/alice" }
          ],
          "supporters": [],
          "contributor_details": {
            "contributors": {
              "alice": {
                "summary": ["  Added the thing  ", "", "Fixed the other thing"],
                "commits": 12,
                "additions": 300,
                "deletions": null,
                "repos": ["morphe-desktop"],
                "first": "2025-01-15T10:00:00Z",
                "latest": "2026-03-02T08:30:00Z"
              },
              "bob": {
                "commits": 1,
                "additions": null,
                "deletions": null,
                "repos": [],
                "first": null,
                "latest": "not a date"
              }
            },
            "contributors_3_months": {
              "alice": {
                "summary": ["Fixed the other thing"],
                "commits": 3,
                "repos": [],
                "first": "2026-01-01T00:00:00Z",
                "latest": "2026-03-02T08:30:00Z"
              }
            }
          }
        }
    """.trimIndent()

    private fun translationPayload(): String = """
        {
          "contributors": {
            "alice": ["Hat das Ding hinzugefügt", " "],
            "carol": []
          },
          "contributors_3_months": {
            "alice": []
          }
        }
    """.trimIndent()

    @Test
    fun `decodes contributors, supporters, supporters_total, and mega flag`() {
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            val parsed = repo.decode(samplePayload())
            assertNotNull(parsed)
            assertEquals(2, parsed.contributors.size)
            assertEquals("Alice", parsed.contributors[0].name)
            assertEquals("https://avatars.githubusercontent.com/u/1?v=4", parsed.contributors[0].avatar)
            assertFalse(parsed.contributors[0].mega)
            assertNull(parsed.contributors[1].avatar)

            assertEquals(2, parsed.supporters.size)
            assertTrue(parsed.supporters[0].mega)
            assertFalse(parsed.supporters[1].mega)
            assertEquals(42, parsed.supportersTotal)
        }
    }

    @Test
    fun `decode returns null on malformed json`() {
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            assertNull(repo.decode("{ invalid json"))
        }
    }

    @Test
    fun `refresh loads fresh disk cache into StateFlow`() = runBlocking {
        cacheFile.writeText(samplePayload())
        cacheFile.setLastModified(System.currentTimeMillis())

        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            assertNull(repo.people.value)

            val available = repo.refresh()
            assertTrue(available)
            val loaded = repo.people.value
            assertNotNull(loaded)
            assertEquals(2, loaded.contributors.size)
            assertEquals(2, loaded.supporters.size)
            assertEquals(42, loaded.supportersTotal)
        }
    }

    @Test
    fun `refresh keeps stale disk cache when network fails`() = runBlocking {
        cacheFile.writeText(samplePayload())
        // Age cache beyond the 1-hour refresh threshold so fetch() is attempted.
        cacheFile.setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000L)

        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = "http://127.0.0.1:1/people",
            )
            val available = repo.refresh()
            assertTrue(available)
            assertEquals(42, repo.people.value?.supportersTotal)
        }
    }

    @Test
    fun `refresh fetches from endpoint and updates disk cache`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val payload = samplePayload()
        server.createContext("/v2/people") { exchange ->
            val bytes = payload.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        val http = createHttpClient(json = json)
        try {
            val repo = PeopleRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = "http://127.0.0.1:${server.address.port}/v2/people",
            )
            assertTrue(repo.refresh())
            assertEquals(42, repo.people.value?.supportersTotal)
            assertTrue(cacheFile.exists())
            assertEquals(payload, cacheFile.readText())
        } finally {
            http.close()
            server.stop(0)
        }
    }

    @Test
    fun `decodes contributor details, skipping additions and bad dates`() {
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            val parsed = assertNotNull(repo.decode(detailsPayload()))
            val alice = parsed.contributors[0]
            val bob = parsed.contributors[1]

            (val aliceCommits = commits, val aliceFirst = first, val aliceLatest = latest) =
                assertNotNull(parsed.contribution(PeopleRepository.PERIOD_ALL_TIME, alice))
            assertEquals(12, aliceCommits)
            assertEquals(Instant.parse("2025-01-15T10:00:00Z"), aliceFirst)
            assertEquals(Instant.parse("2026-03-02T08:30:00Z"), aliceLatest)

            (val bobSummary = summary, val bobCommits = commits, val bobFirst = first, val bobLatest = latest) =
                assertNotNull(parsed.contribution(PeopleRepository.PERIOD_ALL_TIME, bob))
            assertEquals(1, bobCommits)
            assertTrue(bobSummary.isEmpty())
            assertNull(bobFirst)
            assertNull(bobLatest)

            assertEquals(3, parsed.contribution(PeopleRepository.PERIOD_3_MONTHS, alice)?.commits)
            assertNull(parsed.contribution(PeopleRepository.PERIOD_6_MONTHS, alice))
            assertNull(parsed.contribution(PeopleRepository.PERIOD_3_MONTHS, bob))
        }
    }

    @Test
    fun `people without contributor details decode with none`() {
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            val parsed = assertNotNull(repo.decode(samplePayload()))
            assertTrue(parsed.contributorDetails.isEmpty())
            assertNull(parsed.contribution(PeopleRepository.PERIOD_ALL_TIME, parsed.contributors[0]))
        }
    }

    @Test
    fun `refresh in English cleans summaries and fetches no translation`() = runBlocking {
        val requested = mutableListOf<String>()
        withServer(requested) { url ->
            createHttpClient(json = json).use { http ->
                val repo = PeopleRepository(
                    http = http,
                    json = json,
                    cacheFileProvider = { cacheFile },
                    endpointUrl = url,
                    localeProvider = { Locale.US },
                )
                assertTrue(repo.refresh())
                val people = assertNotNull(repo.people.value)
                val alice = people.contributors[0]
                assertEquals(
                    listOf("Added the thing", "Fixed the other thing"),
                    people.contribution(PeopleRepository.PERIOD_ALL_TIME, alice)?.summary,
                )
            }
        }
        assertEquals(listOf("/v2/people"), requested)
    }

    @Test
    fun `refresh uses translated summaries where the file has them`() = runBlocking {
        val requested = mutableListOf<String>()
        withServer(requested) { url ->
            createHttpClient(json = json).use { http ->
                val repo = PeopleRepository(
                    http = http,
                    json = json,
                    cacheFileProvider = { cacheFile },
                    endpointUrl = url,
                    localeProvider = { Locale.GERMANY },
                )
                assertTrue(repo.refresh())
                val people = assertNotNull(repo.people.value)
                val alice = people.contributors[0]
                assertEquals(
                    listOf("Hat das Ding hinzugefügt"),
                    people.contribution(PeopleRepository.PERIOD_ALL_TIME, alice)?.summary,
                )
                // An empty translation falls back to English.
                assertEquals(
                    listOf("Fixed the other thing"),
                    people.contribution(PeopleRepository.PERIOD_3_MONTHS, alice)?.summary,
                )
                assertTrue(File(tmpDir, "people-summaries/de-DE.json").exists())
            }
        }
        assertEquals(listOf("/v2/people", "/v2/people-summaries/de-DE.json"), requested)

        // Both files are fresh in the cache now, so a new repository reads them without the network.
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(
                http = http,
                json = json,
                cacheFileProvider = { cacheFile },
                endpointUrl = "http://127.0.0.1:1/v2/people",
                localeProvider = { Locale.GERMANY },
            )
            assertTrue(repo.refresh())
            val people = assertNotNull(repo.people.value)
            assertEquals(
                listOf("Hat das Ding hinzugefügt"),
                people.contribution(PeopleRepository.PERIOD_ALL_TIME, people.contributors[0])?.summary,
            )
        }
    }

    @Test
    fun `decodes the repos of a contribution`() {
        createHttpClient(json = json).use { http ->
            val repo = PeopleRepository(http = http, json = json, cacheFileProvider = { cacheFile })
            val parsed = assertNotNull(repo.decode(detailsPayload()))
            assertEquals(
                listOf("morphe-desktop"),
                parsed.contribution(PeopleRepository.PERIOD_ALL_TIME, parsed.contributors[0])?.repos,
            )
            assertEquals(
                emptyList(),
                parsed.contribution(PeopleRepository.PERIOD_ALL_TIME, parsed.contributors[1])?.repos,
            )
        }
    }

    @Test
    fun `commit search covers the repos from the day before the first commit`() {
        val contribution = PeopleRepository.Contribution(
            commits = 12,
            repos = listOf("morphe-desktop", "morphe-patches"),
            // Late in the day in UTC, so the day before is the 14th whatever the local time zone.
            first = Instant.parse("2025-01-15T23:30:00Z"),
            latest = Instant.parse("2026-03-02T08:30:00Z"),
        )
        assertEquals(
            "https://github.com/search?q=author%3Aalice+author-date%3A%3E%3D2025-01-14" +
                "+repo%3AMorpheApp%2Fmorphe-desktop+repo%3AMorpheApp%2Fmorphe-patches" +
                "&type=commits&s=author-date&o=desc",
            PeopleRepository.commitSearchUrl("alice", contribution),
        )
    }

    @Test
    fun `commit search falls back to the organization and all time`() {
        assertEquals(
            "https://github.com/search?q=author%3Abob+org%3AMorpheApp&type=commits&s=author-date&o=desc",
            PeopleRepository.commitSearchUrl("bob", PeopleRepository.Contribution(commits = 1)),
        )
    }

    @Test
    fun `summaries are served next to the people`() {
        assertEquals(
            "https://api.morphe.software/v2/people-summaries/de-DE.json",
            PeopleRepository.summariesUrl("https://api.morphe.software/v2/people", "de-DE"),
        )
    }

    @Test
    fun `summary locale maps app locales to translation files`() {
        fun file(tag: String) = PeopleRepository.summaryLocale(Locale.forLanguageTag(tag))

        assertNull(file("en"))
        assertNull(file("en-GB"))
        assertNull(file("xx"))
        assertEquals("de-DE", file("de"))
        assertEquals("de-DE", file("de-AT"))
        assertEquals("es-ES", file("es-MX"))
        assertEquals("pt-BR", file("pt"))
        assertEquals("pt-BR", file("pt-BR"))
        assertEquals("pt-PT", file("pt-PT"))
        // Not translated, as the model too often wrote another language.
        assertNull(file("pa-IN"))
        assertNull(file("ne"))

        // Current and obsolete codes.
        assertEquals("iw-IL", file("he-IL"))
        assertEquals("iw-IL", PeopleRepository.summaryLocale(Locale.of("iw", "IL")))
        assertEquals("in-ID", file("id"))
        assertEquals("in-ID", PeopleRepository.summaryLocale(Locale.of("in", "ID")))
        assertEquals("fil-PH", file("tl"))
        assertEquals("fil-PH", file("fil-PH"))

        // Chinese by script, else by region.
        assertEquals("zh-CN", file("zh"))
        assertEquals("zh-CN", file("zh-CN"))
        assertEquals("zh-CN", file("zh-Hans-TW"))
        assertEquals("zh-TW", file("zh-Hant"))
        assertEquals("zh-TW", file("zh-TW"))
        assertEquals("zh-TW", file("zh-HK"))
        assertEquals("zh-TW", file("zh-MO"))

        // Serbian by script.
        assertEquals("sr-SP", file("sr"))
        assertEquals("sr-SP", file("sr-Cyrl-RS"))
        assertEquals("sr-CS", file("sr-Latn"))
        assertEquals("sr-CS", file("sr-Latn-RS"))
    }

    /** Serves [detailsPayload] at /v2/people and [translationPayload] for German, noting every path asked for. */
    private suspend fun withServer(requested: MutableList<String>, block: suspend (String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            synchronized(requested) { requested += path }
            val body = when (path) {
                "/v2/people" -> detailsPayload()
                "/v2/people-summaries/de-DE.json" -> translationPayload()
                else -> null
            }
            if (body == null) {
                exchange.sendResponseHeaders(404, -1)
                exchange.close()
            } else {
                val bytes = body.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}/v2/people")
        } finally {
            server.stop(0)
        }
    }
}
