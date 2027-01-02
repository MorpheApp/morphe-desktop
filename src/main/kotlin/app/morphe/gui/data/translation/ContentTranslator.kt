/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.translation

import app.morphe.engine.MorpheData
import app.morphe.engine.util.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Translates English changelogs and patch descriptions via Google Translate and caches results on disk.
 * Markdown syntax (code spans, links, URLs, emphasis, line breaks) is preserved untranslated.
 */
class ContentTranslator(
    private val http: HttpClient,
    private val json: Json,
    private val cacheDir: File = MorpheData.translationsDir,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private val stores = ConcurrentHashMap<String, Store>()
    private val storesLock = Mutex()

    // Cooldown timestamps (from nowMillis) per endpoint after HTTP 429.
    private val restingUntil = ConcurrentHashMap<Endpoint, Long>()

    fun cached(text: String, language: String): String? = stores[language]?.get(text)

    /** Translates [texts] into [language], batching cache misses and deduplicating in-flight requests. */
    suspend fun translate(texts: List<String>, language: String): List<String> {
        val translations = storeFor(language).translationsOf(texts.distinct())
        return texts.map { translations.getValue(it).await() }
    }

    /** Clears in-memory stores and cancels pending disk writes. */
    suspend fun clearMemoryCache() {
        storesLock.withLock {
            stores.values.forEach { it.cancelSave() }
            stores.clear()
        }
    }

    private suspend fun storeFor(language: String): Store = storesLock.withLock {
        stores[language] ?: Store(language, cacheDir.resolve("$language.json")).also {
            it.load()
            stores[language] = it
        }
    }

    private suspend fun fetch(store: Store, texts: List<String>) {
        try {
            val phrases = texts.flatMap(::proseOf).filter { phrase -> phrase.any(Char::isLetter) }.distinct()
            val translations = phrases.chunkedBy(REQUEST_CHARS)
                .flatMap { chunk -> chunk.zip(requestTranslation(chunk, store.language)) }
                .toMap()

            store.complete(texts.associateWith { text -> assemble(text, translations) })
        } catch (e: Exception) {
            store.fail(texts, e)
            if (e is CancellationException) throw e
            Logger.error("Failed to translate into ${store.language}", e)
        }
    }

    /** Tries endpoints in order, skipping any in 429 cooldown (rate limits are per-endpoint). */
    private suspend fun requestTranslation(phrases: List<String>, language: String): List<String> {
        var lastError: Exception? = null
        for (endpoint in Endpoint.entries) {
            if (nowMillis() < (restingUntil[endpoint] ?: 0L)) continue
            try {
                return when (endpoint) {
                    Endpoint.DICTIONARY -> requestFromDictionary(phrases, language)
                    Endpoint.GTX -> requestFromGtx(phrases, language)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TranslationHttpException) {
                if (e.status == HttpStatusCode.TooManyRequests) {
                    restingUntil[endpoint] = nowMillis() + ENDPOINT_REST.inWholeMilliseconds
                }
                Logger.warn("Translation endpoint $endpoint failed: ${e.message}")
                lastError = e
            } catch (e: IOException) {
                // Don't try fallback endpoints on network/IO errors.
                throw e
            } catch (e: Exception) {
                Logger.warn("Translation endpoint $endpoint failed", e)
                lastError = e
            }
        }
        throw lastError ?: TranslationResponseException("Every translation endpoint is resting after a 429")
    }

    private suspend fun requestFromDictionary(phrases: List<String>, language: String): List<String> {
        val response = http.post(Endpoint.DICTIONARY.url) {
            parameter("client", "dict-chrome-ex")
            parameter("sl", ENGLISH_LANGUAGE)
            parameter("tl", language)
            setBody(FormDataContent(Parameters.build { appendAll("q", phrases) }))
        }
        if (!response.status.isSuccess()) {
            throw TranslationHttpException(response.status)
        }
        val body = response.bodyAsText()

        // Response entries are either strings or [translation, detectedLang] arrays.
        val translations = json.parseToJsonElement(body).jsonArray.map { translation ->
            (translation as? JsonArray)?.get(0)?.jsonPrimitive?.content ?: translation.jsonPrimitive.content
        }
        if (translations.size != phrases.size) {
            throw TranslationResponseException("Got ${translations.size} translations for ${phrases.size} phrases")
        }
        return translations.map(String::trim)
    }

    private suspend fun requestFromGtx(phrases: List<String>, language: String): List<String> {
        val response = http.post(Endpoint.GTX.url) {
            parameter("client", "gtx")
            parameter("sl", ENGLISH_LANGUAGE)
            parameter("tl", language)
            parameter("dt", "t")
            setBody(FormDataContent(Parameters.build { append("q", phrases.joinToString("\n")) }))
        }
        if (!response.status.isSuccess()) {
            throw TranslationHttpException(response.status)
        }
        val body = response.bodyAsText()

        // Response format: [[[translatedChunk, originalChunk, ...], ...], ...]
        val translated = json.parseToJsonElement(body).jsonArray[0].jsonArray
            .joinToString("") { sentence -> sentence.jsonArray[0].jsonPrimitive.content }
        if (phrases.size == 1) return listOf(translated.trim())

        // Fall back to individual requests if line breaks were merged or split.
        return translated.split('\n').map(String::trim).takeIf { it.size == phrases.size }
            ?: phrases.flatMap { requestFromGtx(listOf(it), language) }
    }

    /** Per-language LRU cache backed by [file]. */
    private inner class Store(val language: String, private val file: File) {
        // Access-ordered LRU cache capped at MAX_ENTRIES.
        private val translations = object : LinkedHashMap<String, String>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) = size > MAX_ENTRIES
        }
        private val inFlight = HashMap<String, CompletableDeferred<String>>()
        private var saving: Job? = null

        @Synchronized
        fun get(text: String): String? = translations[text]

        @Synchronized
        fun translationsOf(texts: Collection<String>): Map<String, Deferred<String>> {
            val unfetched = mutableListOf<String>()
            val result = texts.associateWith { text ->
                translations[text]?.let { CompletableDeferred(it) }
                    ?: inFlight.getOrPut(text) { CompletableDeferred<String>().also { unfetched += text } }
            }
            // Launch in translator scope so navigating away doesn't cancel caching the fetch.
            if (unfetched.isNotEmpty()) scope.launch { fetch(this@Store, unfetched) }
            return result
        }

        @Synchronized
        fun complete(results: Map<String, String>) {
            translations.putAll(results)
            results.forEach { [text, translation] -> inFlight.remove(text)?.complete(translation) }
            scheduleSave()
        }

        @Synchronized
        fun fail(texts: List<String>, error: Exception) {
            texts.forEach { inFlight.remove(it)?.completeExceptionally(error) }
        }

        @Synchronized
        fun cancelSave() {
            saving?.cancel()
            saving = null
        }

        suspend fun load() = withContext(Dispatchers.IO) {
            val saved = runCatching {
                json.decodeFromString<Map<String, String>>(file.readText())
            }.getOrNull() ?: return@withContext
            synchronized(this@Store) { translations.putAll(saved) }
        }

        // Debounce writes so consecutive prefetch batches flush together.
        private fun scheduleSave() {
            saving?.cancel()
            saving = scope.launch(Dispatchers.IO) {
                delay(SAVE_DELAY)
                val snapshot = synchronized(this@Store) { translations.toMap() }
                runCatching {
                    file.writeTextAtomically(json.encodeToString(snapshot))
                }.onFailure { Logger.warn("Failed to save translations into $language", it) }
            }
        }
    }

    private class TranslationHttpException(val status: HttpStatusCode) :
        Exception("HTTP ${status.value} ${status.description}")

    private class TranslationResponseException(message: String) : Exception(message)

    private enum class Endpoint(val url: String) {
        DICTIONARY("https://clients5.google.com/translate_a/t"),
        GTX("https://translate.googleapis.com/translate_a/single"),
    }

    internal companion object {
        // Cooldown after HTTP 429; hitting the endpoint sooner extends the rate limit.
        val ENDPOINT_REST = 30.minutes

        // Conservative per-request character cap.
        const val REQUEST_CHARS = 4000

        const val MAX_ENTRIES = 8192
        val SAVE_DELAY = 2.seconds

        /** Markdown/URL spans excluded from translation: inline code, links, URLs, emphasis markers, and newlines. */
        val PROTECTED_SPAN = Regex("""`[^`]*`|\[[^]]*]\([^)]*\)|https?://\S+|\*\*|__|\n""")

        internal fun proseOf(text: String): List<String> =
            text.split(PROTECTED_SPAN).map(String::trim).filter(String::isNotEmpty)

        /** Rebuilds [text] with prose replaced from [translations] and protected spans intact. */
        internal fun assemble(text: String, translations: Map<String, String>): String {
            val translated = buildString {
                var position = 0
                for (match in PROTECTED_SPAN.findAll(text)) {
                    append(translatePhrase(text.substring(position, match.range.first), translations))
                    append(match.value)
                    position = match.range.last + 1
                }
                append(translatePhrase(text.substring(position), translations))
            }
            return restoreNameCasing(text, translated)
        }

        private fun translatePhrase(text: String, translations: Map<String, String>): String {
            val translated = translations[text.trim()] ?: return text
            // Preserve surrounding whitespace stripped by translation (needed around code spans and links).
            return text.takeWhile(Char::isWhitespace) + translated + text.takeLastWhile(Char::isWhitespace)
        }

        /** Splits strings into batches whose newline-joined length stays within [maxChars]. */
        internal fun List<String>.chunkedBy(maxChars: Int): List<List<String>> {
            val chunks = mutableListOf<MutableList<String>>()
            var size = 0
            for (item in this) {
                if (chunks.isEmpty() || size + item.length > maxChars) {
                    chunks += mutableListOf<String>()
                    size = 0
                }
                chunks.last() += item
                size += item.length + 1
            }
            return chunks
        }
    }
}

/** Restores original casing for capitalized words from [source] that the translator recased (e.g. "Reddit" -> "REDDIT"). */
internal fun restoreNameCasing(source: String, translated: String): String {
    val names = WORD.findAll(source)
        .map { it.value }
        // Skip single letters so English "A"/"I" don't recase single-letter words in the translation.
        .filter { word -> word.length > 1 && word.any(Char::isUpperCase) }
        .associateBy { it.lowercase() }
    if (names.isEmpty()) return translated

    return WORD.replace(translated) { match ->
        names[match.value.lowercase()] ?: match.value
    }
}

private fun File.writeTextAtomically(text: String) {
    parentFile?.mkdirs()
    val tmp = File(parentFile, "$name.tmp")
    tmp.writeText(text, Charsets.UTF_8)
    try {
        Files.move(tmp.toPath(), toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(tmp.toPath(), toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

private val WORD = Regex("""\p{L}[\p{L}\p{N}]*""")
