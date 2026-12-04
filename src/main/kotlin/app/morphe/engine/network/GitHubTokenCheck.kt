/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

/** What GitHub says about a personal access token. */
sealed interface GitHubTokenStatus {
    data class Valid(val scopes: List<String>) : GitHubTokenStatus
    data object Rejected : GitHubTokenStatus
    data object Unknown : GitHubTokenStatus
}

private const val GITHUB_USER_URL = "https://api.github.com/user"
private const val SCOPES_HEADER = "X-OAuth-Scopes"

/** Asks GitHub whether [pat] still works. [GitHubTokenStatus.Unknown] when GitHub can't be reached. */
suspend fun HttpClient.checkGitHubToken(pat: String): GitHubTokenStatus = try {
    val response = get(GITHUB_USER_URL) { header(HttpHeaders.Authorization, "Bearer $pat") }
    when {
        response.status == HttpStatusCode.Unauthorized -> GitHubTokenStatus.Rejected
        response.status.isSuccess() -> GitHubTokenStatus.Valid(
            response.headers[SCOPES_HEADER].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
        )
        else -> GitHubTokenStatus.Unknown
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    GitHubTokenStatus.Unknown
}
