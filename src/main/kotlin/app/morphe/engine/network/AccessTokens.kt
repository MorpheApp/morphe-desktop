/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.network

import app.morphe.engine.config.EngineConfig
import app.morphe.engine.config.EngineConfigRepository
import app.morphe.engine.model.Release
import app.morphe.engine.patches.CodeHost
import app.morphe.engine.patches.SourceUrl
import app.morphe.engine.util.Logger
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Code hosts that support personal access tokens.
 *
 * @param tokenFirst Send the token on the first raw/asset request instead of waiting for a 404.
 */
enum class TokenHost(
    val codeHost: CodeHost,
    val userUrl: String,
    val accountField: String,
    val scope: String,
    val tokenPrefix: String,
    val createUrl: String,
    val tokenFirst: Boolean,
    val envVars: List<String>,
) {
    // raw.githubusercontent.com returns 404 for invalid tokens even on public repos, so try without auth first.
    GITHUB(
        codeHost = CodeHost.GITHUB,
        userUrl = "https://api.github.com/user",
        accountField = "login",
        scope = "public_repo",
        tokenPrefix = "ghp_",
        createUrl = "https://github.com/settings/tokens/new?scopes=public_repo&description=$TOKEN_DESCRIPTION",
        tokenFirst = false,
        envVars = listOf("GITHUB_TOKEN", "GH_TOKEN"),
    ),

    // Private GitLab files redirect to a sign-in page instead of 404, so send the token upfront.
    GITLAB(
        codeHost = CodeHost.GITLAB,
        userUrl = "https://gitlab.com/api/v4/user",
        accountField = "username",
        scope = "read_api",
        tokenPrefix = "glpat-",
        createUrl = "https://gitlab.com/-/user_settings/personal_access_tokens?name=$TOKEN_DESCRIPTION&scopes=read_api",
        tokenFirst = true,
        envVars = listOf("GITLAB_TOKEN", "GL_TOKEN"),
    );

    companion object {
        fun of(codeHost: CodeHost?): TokenHost? = entries.firstOrNull { it.codeHost == codeHost }
    }
}

private const val TOKEN_DESCRIPTION = "morphe-desktop"

sealed interface TokenCheck {
    data class Valid(val account: String) : TokenCheck
    data object Rejected : TokenCheck
    data object Unreachable : TokenCheck
}

data class TokenRoute(val host: TokenHost, val url: String, val token: String)

private val githubReleaseAssetRegex =
    Regex("""^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/releases/download/([^/]+)/(.+?)(?:[?#].*)?$""", RegexOption.IGNORE_CASE)

/** Manages host personal access tokens and authenticated HTTP requests. */
class AccessTokens(
    private val configRepository: EngineConfigRepository,
    private val envLookup: (String) -> String? = System::getenv,
    private val userUrlForHost: (TokenHost) -> String = TokenHost::userUrl,
    private val githubApiBase: String = "https://api.github.com",
) {
    // Stores rejected token values (not a boolean) so saving a new token retries automatically.
    private val rejected = MutableStateFlow<Map<TokenHost, String>>(emptyMap())

    private fun EngineConfig.tokenFor(host: TokenHost): String = when (host) {
        TokenHost.GITHUB -> gitHubPat
        TokenHost.GITLAB -> gitLabPat
    }.trim()

    val savedTokens: Flow<Map<TokenHost, String>> = configRepository.configFlow
        .onStart { emit(configRepository.loadConfig()) }
        .filterNotNull()
        .map { cfg -> TokenHost.entries.associateWith { cfg.tokenFor(it) } }
        .distinctUntilChanged()

    val rejectedHosts: Flow<Set<TokenHost>> = combine(savedTokens, rejected) { saved, rejected ->
        saved.filter { [host, token] -> token.isNotBlank() && token == rejected[host] }.keys
    }

    /** Returns the token for [host] (config first, then env vars), or null if blank or rejected. */
    suspend fun usable(host: TokenHost): String? {
        val configured = configRepository.loadConfig().tokenFor(host).ifBlank {
            host.envVars.firstNotNullOfOrNull { envLookup(it)?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
        }
        return configured.takeIf { it.isNotBlank() && it != rejected.value[host] }
    }

    suspend fun save(tokens: Map<TokenHost, String>) {
        configRepository.saveConfig { current ->
            current.copy(
                gitHubPat = (tokens[TokenHost.GITHUB] ?: current.gitHubPat).trim(),
                gitLabPat = (tokens[TokenHost.GITLAB] ?: current.gitLabPat).trim(),
            )
        }
    }

    fun reject(host: TokenHost, token: String) {
        rejected.update { it + (host to token) }
        Logger.warn("${host.codeHost.label} rejected the token")
    }

    /** Resolves the authenticated URL and usable token for [url], or null if none applies. */
    suspend fun routeFor(url: String): TokenRoute? {
        val source = SourceUrl.parse(url) ?: return null
        val host = TokenHost.of(source.codeHost) ?: return null
        val token = usable(host) ?: return null
        return source.tokenUrl?.let { TokenRoute(host, it, token) }
    }

    /** Sends a GET to [url] with [host]'s token, falling back to [anonymousUrl] if none is usable or on HTTP 401. */
    suspend inline fun <reified T> request(
        http: HttpService,
        host: TokenHost,
        url: String,
        anonymousUrl: String = url,
        crossinline builder: HttpRequestBuilder.() -> Unit = {},
    ): T {
        val token = usable(host) ?: return http.request(anonymousUrl) { builder() }
        return try {
            http.request(url) {
                bearerAuth(token)
                builder()
            }
        } catch (e: HttpService.HttpException) {
            if (e.status != HttpStatusCode.Unauthorized) throw e
            reject(host, token)
            http.request(anonymousUrl) { builder() }
        }
    }

    /** Fetches a raw file, sending the token upfront for [TokenHost.tokenFirst] hosts or retrying after 404 otherwise. */
    suspend inline fun <reified T> rawFileRequest(
        http: HttpService,
        url: String,
        urlRewriter: (String) -> String = { it },
    ): T {
        val targetUrl = urlRewriter(url)
        (val host, val token, val routeUrl = url) = routeFor(url) ?: return http.request(targetUrl)
        val routedUrl = urlRewriter(routeUrl)
        if (host.tokenFirst) {
            return request(http, host, routedUrl, anonymousUrl = targetUrl)
        }

        return try {
            http.request(targetUrl)
        } catch (e: HttpService.HttpException) {
            if (e.status != HttpStatusCode.NotFound) throw e
            http.request(routedUrl) { bearerAuth(token) }
        }
    }

    /** Downloads [downloadUrl] to [targetFile], authenticating via host token routes or GitHub's release asset API on 404. */
    suspend fun downloadAsset(
        http: HttpService,
        downloadUrl: String,
        targetFile: File,
        onProgress: ((bytesRead: Long, contentLength: Long?) -> Unit)? = null,
        urlRewriter: (String) -> String = { it },
    ): File {
        val route = routeFor(downloadUrl)
        if (route != null && route.host.tokenFirst) {
            try {
                return downloadWithAccept(http, urlRewriter(route.url), targetFile, onProgress, route.token)
            } catch (e: HttpService.HttpException) {
                if (e.status != HttpStatusCode.Unauthorized) throw e
                reject(route.host, route.token)
            }
        }

        return try {
            downloadWithAccept(http, urlRewriter(downloadUrl), targetFile, onProgress)
        } catch (e: HttpService.HttpException) {
            if (e.status != HttpStatusCode.NotFound) throw e

            if (route != null && !route.host.tokenFirst) {
                Logger.info("Retrying $downloadUrl with the ${route.host.codeHost.label} token")
                return downloadWithAccept(http, urlRewriter(route.url), targetFile, onProgress, route.token)
            }

            val signedUrl = resolveGitHubReleaseAssetSignedUrl(http, downloadUrl, urlRewriter) ?: throw e
            Logger.info("Retrying $downloadUrl through the GitHub API with the GitHub token")
            http.downloadToFile(signedUrl, targetFile, onProgress)
        }
    }

    private suspend fun downloadWithAccept(
        http: HttpService,
        url: String,
        targetFile: File,
        onProgress: ((bytesRead: Long, contentLength: Long?) -> Unit)?,
        token: String? = null,
    ): File = http.downloadToFile(url, targetFile, onProgress) {
        headers { append(HttpHeaders.Accept, "application/octet-stream") }
        token?.let { bearerAuth(it) }
    }

    @Suppress("UastIncorrectHttpHeaderInspection")
    private suspend fun resolveGitHubReleaseAssetSignedUrl(
        http: HttpService,
        downloadUrl: String,
        urlRewriter: (String) -> String,
    ): String? {
        val match = githubReleaseAssetRegex.matchEntire(downloadUrl) ?: return null
        val [owner, repo, tag, fileName] = match.destructured
        val decodedFileName = runCatching {
            URLDecoder.decode(fileName, StandardCharsets.UTF_8)
        }.getOrDefault(fileName)

        val token = usable(TokenHost.GITHUB) ?: return null
        val releaseApiUrl = urlRewriter("$githubApiBase/repos/$owner/$repo/releases/tags/$tag")
        val release = runCatching {
            request<Release>(http, TokenHost.GITHUB, releaseApiUrl) {
                headers {
                    append(HttpHeaders.Accept, "application/vnd.github+json")
                    append("X-GitHub-Api-Version", "2022-11-28")
                }
            }
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return null

        val assetApiUrl = release.assets
            .firstOrNull { it.name == fileName || it.name == decodedFileName }
            ?.url
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val activeToken = usable(TokenHost.GITHUB) ?: token
        return http.resolveRedirect(
            url = urlRewriter(assetApiUrl),
            headers = mapOf(
                HttpHeaders.Accept to ContentType.Application.OctetStream.toString(),
                HttpHeaders.Authorization to "Bearer $activeToken",
            ),
        )
    }

    /** Verifies [token] against [host]'s user API and updates [rejected]. */
    suspend fun check(http: HttpService, host: TokenHost, token: String): TokenCheck = try {
        val response = http.http.get(userUrlForHost(host)) { bearerAuth(token) }
        when {
            response.status.isSuccess() -> {
                val obj = http.json.parseToJsonElement(response.bodyAsText()) as? JsonObject
                val account = (obj?.get(host.accountField) as? JsonPrimitive)
                    ?.content
                    ?.takeIf { it.isNotBlank() }
                    ?: return TokenCheck.Unreachable
                rejected.update { if (it[host] == token) it - host else it }
                TokenCheck.Valid(account)
            }
            response.status == HttpStatusCode.Unauthorized -> {
                reject(host, token)
                TokenCheck.Rejected
            }
            else -> TokenCheck.Unreachable
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        TokenCheck.Unreachable
    }

    companion object {
        val shared: AccessTokens by lazy { AccessTokens(EngineConfigRepository.shared) }
    }
}
