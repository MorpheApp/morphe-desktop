/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.network

import app.morphe.engine.config.EngineConfigRepository
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class AccessTokensTest {

    private fun startServer(handler: (HttpExchange) -> Unit): HttpServer =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange -> handler(exchange) }
            start()
        }

    private fun HttpExchange.respond(
        status: Int,
        body: ByteArray = ByteArray(0),
        contentType: String = "application/json",
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        responseHeaders.add("Content-Type", contentType)
        extraHeaders.forEach { (k, v) -> responseHeaders.add(k, v) }
        sendResponseHeaders(status, if (requestMethod == "HEAD" || status in 300..399) -1 else body.size.toLong())
        if (requestMethod != "HEAD" && status !in 300..399) {
            responseBody.use { it.write(body) }
        } else {
            close()
        }
    }

    private fun withTokensAndHttp(
        env: Map<String, String> = emptyMap(),
        handler: (HttpExchange) -> Unit,
        block: suspend (baseUrl: String, http: HttpService, tokens: AccessTokens, repo: EngineConfigRepository) -> Unit,
    ) {
        val tempDir = Files.createTempDirectory("access-tokens-test-").toFile()
        val configFile = tempDir.resolve("config.json")
        val repo = EngineConfigRepository(configFile)
        val server = startServer(handler)
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val tokens = AccessTokens(
                configRepository = repo,
                envLookup = env::get,
                userUrlForHost = { host ->
                    when (host) {
                        TokenHost.GITHUB -> "$base/gh/user"
                        TokenHost.GITLAB -> "$base/gl/user"
                    }
                },
                githubApiBase = "$base/gh-api",
            )
            createHttpClient().use { client ->
                val http = HttpService(client)
                runBlocking(Dispatchers.IO) {
                    block(base, http, tokens, repo)
                }
            }
        } finally {
            server.stop(0)
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `check reports Valid, Rejected, and Unreachable and updates rejectedHosts`() {
        var failUnreachable = false
        withTokensAndHttp(
            handler = { exchange ->
                val auth = exchange.requestHeaders.getFirst("Authorization")
                when (exchange.requestURI.path) {
                    "/gh/user" -> when {
                        failUnreachable -> exchange.respond(500)
                        auth == "Bearer good-gh" -> exchange.respond(200, """{"login":"octocat"}""".toByteArray())
                        else -> exchange.respond(401)
                    }
                    "/gl/user" -> when {
                        auth == "Bearer good-gl" -> exchange.respond(200, """{"username":"tanuki"}""".toByteArray())
                        else -> exchange.respond(401)
                    }
                    else -> exchange.respond(404)
                }
            },
        ) { _, http, tokens, _ ->
            tokens.save(mapOf(TokenHost.GITHUB to "bad-gh", TokenHost.GITLAB to "good-gl"))

            assertEquals(TokenCheck.Rejected, tokens.check(http, TokenHost.GITHUB, "bad-gh"))
            assertEquals(setOf(TokenHost.GITHUB), tokens.rejectedHosts.first())
            assertNull(tokens.usable(TokenHost.GITHUB))

            assertEquals(TokenCheck.Valid("tanuki"), tokens.check(http, TokenHost.GITLAB, "good-gl"))
            assertEquals("good-gl", tokens.usable(TokenHost.GITLAB))

            // Saving a valid replacement clears the rejection.
            tokens.save(mapOf(TokenHost.GITHUB to "good-gh"))
            assertTrue(tokens.rejectedHosts.first().isEmpty())
            assertEquals(TokenCheck.Valid("octocat"), tokens.check(http, TokenHost.GITHUB, "good-gh"))

            // Unreachable (5xx) does not mark the token rejected.
            failUnreachable = true
            assertEquals(TokenCheck.Unreachable, tokens.check(http, TokenHost.GITHUB, "good-gh"))
            assertTrue(tokens.rejectedHosts.first().isEmpty())
        }
    }

    @Test
    fun `usable prefers config over env vars and skips rejected tokens`() {
        withTokensAndHttp(
            env = mapOf("GITHUB_TOKEN" to "env-gh", "GL_TOKEN" to "env-gl"),
            handler = { it.respond(404) },
        ) { _, _, tokens, _ ->
            assertEquals("env-gh", tokens.usable(TokenHost.GITHUB))
            assertEquals("env-gl", tokens.usable(TokenHost.GITLAB))

            tokens.save(mapOf(TokenHost.GITHUB to "cfg-gh", TokenHost.GITLAB to "cfg-gl"))
            assertEquals("cfg-gh", tokens.usable(TokenHost.GITHUB))
            assertEquals("cfg-gl", tokens.usable(TokenHost.GITLAB))

            tokens.reject(TokenHost.GITLAB, "cfg-gl")
            assertNull(tokens.usable(TokenHost.GITLAB))
        }
    }

    @Test
    fun `request rejects 401 token and falls back to anonymous request`() {
        val seenAuth = mutableListOf<String?>()
        withTokensAndHttp(
            handler = { exchange ->
                val auth = exchange.requestHeaders.getFirst("Authorization")
                seenAuth.add(auth)
                if (auth != null) {
                    exchange.respond(401)
                } else {
                    exchange.respond(200, "ok".toByteArray(), contentType = "text/plain")
                }
            },
        ) { base, http, tokens, _ ->
            tokens.save(mapOf(TokenHost.GITHUB to "stale-token"))
            val result = tokens.request<String>(http, TokenHost.GITHUB, "$base/data")
            assertEquals("ok", result)
            assertEquals(listOf("Bearer stale-token", null), seenAuth)
            assertEquals(setOf(TokenHost.GITHUB), tokens.rejectedHosts.first())

            seenAuth.clear()
            assertEquals("ok", tokens.request<String>(http, TokenHost.GITHUB, "$base/data"))
            assertEquals(listOf<String?>(null), seenAuth)
        }
    }

    @Test
    fun `rawFileRequest and downloadAsset support GitLab tokenFirst and GitHub 404 API redirect`() {
        val downloaded = Files.createTempFile("access-token-dl-", ".mpp").toFile()
        val ghReleaseUrl = "https://github.com/Owner/PrivateRepo/releases/download/v1.0.0/patches.mpp"
        val glRawUrl = "https://gitlab.com/group/sub/repo/-/raw/main/patches-bundle.json"
        val glAssetUrl = "https://gitlab.com/group/sub/repo/-/releases/v1.0.0/downloads/patches.mpp"
        try {
            withTokensAndHttp(
                handler = { exchange ->
                    val base = "http://127.0.0.1:${exchange.localAddress.port}"
                    val auth = exchange.requestHeaders.getFirst("Authorization")
                    when (exchange.requestURI.rawPath) {
                        "/api/v4/projects/group%2Fsub%2Frepo/repository/files/patches-bundle.json/raw" -> {
                            if (auth == "Bearer gl-pat") {
                                exchange.respond(200, """{"version":"2.0.0","download_url":"$glAssetUrl"}""".toByteArray())
                            } else {
                                exchange.respond(401)
                            }
                        }
                        "/api/v4/projects/group%2Fsub%2Frepo/releases/v1.0.0/downloads/patches.mpp" -> {
                            if (auth == "Bearer gl-pat") {
                                exchange.respond(200, "gl-mpp-bytes".toByteArray(), "application/octet-stream")
                            } else {
                                exchange.respond(401)
                            }
                        }
                        "/gh-direct/Owner/PrivateRepo/releases/download/v1.0.0/patches.mpp" -> {
                            exchange.respond(404)
                        }
                        "/gh-api/repos/Owner/PrivateRepo/releases/tags/v1.0.0" -> {
                            if (auth == "Bearer gh-pat") {
                                exchange.respond(
                                    200,
                                    """{"tag_name":"v1.0.0","assets":[{"id":7,"name":"patches.mpp","browser_download_url":"$ghReleaseUrl","url":"$base/gh-api/repos/Owner/PrivateRepo/releases/assets/7"}]}""".toByteArray(),
                                )
                            } else {
                                exchange.respond(401)
                            }
                        }
                        "/gh-api/repos/Owner/PrivateRepo/releases/assets/7" -> {
                            val accept = exchange.requestHeaders.getFirst("Accept")
                            if (auth == "Bearer gh-pat" && accept == "application/octet-stream") {
                                exchange.respond(
                                    302,
                                    extraHeaders = mapOf("Location" to "$base/signed/patches.mpp"),
                                )
                            } else {
                                exchange.respond(401)
                            }
                        }
                        "/signed/patches.mpp" -> {
                            // Mirrors S3/Azure pre-signed URLs, which reject Authorization headers with 400.
                            if (auth == null) {
                                exchange.respond(200, "gh-private-bytes".toByteArray(), "application/octet-stream")
                            } else {
                                exchange.respond(400)
                            }
                        }
                        else -> exchange.respond(404)
                    }
                },
            ) { base, http, tokens, _ ->
                tokens.save(mapOf(TokenHost.GITHUB to "gh-pat", TokenHost.GITLAB to "gl-pat"))

                val glRaw = tokens.rawFileRequest<String>(
                    http = http,
                    url = glRawUrl,
                    urlRewriter = { it.replace("https://gitlab.com", base) },
                )
                assertTrue(glRaw.contains("\"version\":\"2.0.0\""))

                tokens.downloadAsset(
                    http = http,
                    downloadUrl = glAssetUrl,
                    targetFile = downloaded,
                    urlRewriter = { it.replace("https://gitlab.com", base) },
                )
                assertEquals("gl-mpp-bytes", downloaded.readText())

                tokens.downloadAsset(
                    http = http,
                    downloadUrl = ghReleaseUrl,
                    targetFile = downloaded,
                    urlRewriter = { it.replace("https://github.com", "$base/gh-direct") },
                )
                assertEquals("gh-private-bytes", downloaded.readText())
            }
        } finally {
            downloaded.delete()
        }
    }
}
