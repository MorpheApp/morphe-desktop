/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.MorpheConstants
import app.morphe.engine.MorpheData
import app.morphe.engine.util.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Remote blocklist of patch sources, cached to disk so offline launches still
 * enforce the last known state. Entries are keyed by `provider=owner/repo` (lower-case)
 * and carry an optional reason for display.
 */
class BlocklistRepository(
    private val http: HttpClient,
    private val json: Json = defaultBlocklistJson,
    private val cacheFileProvider: () -> File = { MorpheData.blockedSourcesCacheFile },
    private val endpointUrl: String = MorpheConstants.BLOCKED_SOURCES_URL,
) {
    private val _entries = MutableStateFlow<Map<String, BlockedEntry>>(emptyMap())
    val entries: StateFlow<Map<String, BlockedEntry>> = _entries.asStateFlow()

    private val refreshMutex = Mutex()

    suspend fun loadFromCache() = withContext(Dispatchers.IO) {
        val cacheFile = cacheFileProvider()
        if (!cacheFile.exists()) {
            _entries.value = emptyMap()
            return@withContext
        }
        val body = try {
            cacheFile.readText()
        } catch (e: Exception) {
            Logger.warn("Failed to read cached source blocklist", e)
            _entries.value = emptyMap()
            return@withContext
        }
        _entries.value = decode(body)
    }

    /** Keeps the previous value on failure so offline callers keep working. */
    suspend fun refresh(): Boolean = refreshMutex.withLock {
        withContext(Dispatchers.IO) {
            val body = try {
                val response = http.get(endpointUrl) {
                    header(HttpHeaders.UserAgent, MorpheConstants.MORPHE_USER_AGENT)
                }
                if (!response.status.isSuccess()) {
                    Logger.warn("Failed to refresh source blocklist: ${response.status}")
                    return@withContext false
                }
                response.bodyAsText()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.warn("Failed to refresh source blocklist", e)
                return@withContext false
            }

            val response = try {
                json.decodeFromString<BlocklistResponse>(body)
            } catch (e: Exception) {
                Logger.warn("Failed to decode source blocklist", e)
                return@withContext false
            }

            val fresh = response.blocked
                .asSequence()
                .filter { it.provider.isNotBlank() && it.repo.isNotBlank() }
                .associateBy { key(it.provider, it.repo) }
            _entries.value = fresh

            val cacheFile = cacheFileProvider()
            runCatching {
                cacheFile.parentFile?.mkdirs()
                cacheFile.writeText(json.encodeToString(fresh.values.toList()))
            }.onFailure {
                Logger.warn("Failed to cache source blocklist", it)
            }
            true
        }
    }

    fun entryForKey(key: String): BlockedEntry? =
        _entries.value[key.lowercase(Locale.US)]

    fun isBlocked(key: String): Boolean =
        entryForKey(key) != null

    fun entryForUrl(rawUrl: String): BlockedEntry? =
        toBlocklistKey(rawUrl)?.let(::entryForKey)

    fun isBlockedUrl(rawUrl: String): Boolean =
        entryForUrl(rawUrl) != null

    private fun decode(cached: String): Map<String, BlockedEntry> {
        if (cached.isBlank()) return emptyMap()
        return try {
            json.decodeFromString<List<BlockedEntry>>(cached)
                .filter { it.provider.isNotBlank() && it.repo.isNotBlank() }
                .associateBy { key(it.provider, it.repo) }
        } catch (e: Exception) {
            Logger.warn("Failed to decode cached source blocklist", e)
            emptyMap()
        }
    }

    private fun key(provider: String, repo: String): String =
        "$provider=$repo".lowercase(Locale.US)

    @Serializable
    private data class BlocklistResponse(
        val version: Int = 1,
        val blocked: List<BlockedEntry> = emptyList(),
    )

    @Serializable
    data class BlockedEntry(
        val provider: String,
        val repo: String,
        val reason: String? = null,
    )

    companion object {
        private val defaultBlocklistJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        /**
         * Returns the lowercase `provider=owner/repo` blocklist key for a repository URL,
         * shorthand, deep link, PR link, or CodeHost raw `.json` URL, or null for other hosts.
         */
        fun toBlocklistKey(rawUrl: String): String? {
            if (rawUrl.isBlank()) return null
            val fromFactory = RemotePatchSourceFactory.parse(rawUrl)
                ?.canonicalUrl
                ?.let(SourceUrl::parse)
                ?.repositoryKey
                ?.lowercase(Locale.US)
            if (fromFactory != null) return fromFactory
            return SourceUrl.parse(rawUrl)?.repositoryKey?.lowercase(Locale.US)
        }
    }
}
