/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.MorpheConstants
import app.morphe.engine.MorpheData
import app.morphe.engine.util.Logger
import app.morphe.gui.data.constants.AppConstants
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

/**
 * Repository for the people behind Morphe: contributors (all time, 6 and 3 months) and Open Collective supporters,
 * fetched from the Morphe API and cached on disk so lists render immediately and survive offline use.
 *
 * The API sums up what each contributor committed in English. Those summaries are translated to the
 * languages of the app, one file per language next to the people, which is fetched and cached the
 * same way for the language of [localeProvider].
 */
class PeopleRepository(
    private val http: HttpClient,
    private val json: Json,
    private val cacheFileProvider: () -> File = { MorpheData.peopleCacheFile },
    private val endpointUrl: String = MorpheConstants.PEOPLE_URL,
    private val localeProvider: () -> Locale = Locale::getDefault,
) {
    private val _people = MutableStateFlow<People?>(null)

    /** Null until the disk cache or the network has answered. Summaries are in the app language where translated. */
    val people: StateFlow<People?> = _people.asStateFlow()

    private val refreshMutex = Mutex()

    // The people as served, before their summaries are translated.
    private var served: People? = null
    private var summaries: Summaries = emptyMap()
    private var summariesLocale: String? = null

    /**
     * Brings [people] up to date, loading the cached lists first if nothing is loaded yet.
     *
     * @return Whether there is any data to display, fresh or cached.
     */
    suspend fun refresh(): Boolean = refreshMutex.withLock {
        withContext(Dispatchers.IO) {
            val cacheFile = cacheFileProvider()
            val locale = summaryLocale(localeProvider())
            if (served == null) {
                served = readCache(cacheFile, "people", ::decode)
            }
            if (locale != summariesLocale) {
                summariesLocale = locale
                summaries = locale?.let { readCache(summariesCacheFile(cacheFile, it), "summaries", ::decodeSummaries) }
                    .orEmpty()
            }
            publish()

            if (isStale(cacheFile)) {
                fetch(endpointUrl, cacheFile, "people", ::decode)?.let { served = it }
            }
            if (locale != null && isStale(summariesCacheFile(cacheFile, locale))) {
                fetch(summariesUrl(endpointUrl, locale), summariesCacheFile(cacheFile, locale), "summaries", ::decodeSummaries)
                    ?.let { summaries = it }
            }
            publish()
            _people.value != null
        }
    }

    private fun publish() {
        _people.value = served?.withSummaries(summaries)
    }

    private fun isStale(file: File): Boolean =
        !file.exists() || System.currentTimeMillis() - file.lastModified() >= FETCH_INTERVAL_MILLIS

    /** @return What [url] serves, decoded, after keeping it in [cacheFile]. Null if it could not be fetched. */
    private suspend fun <T : Any> fetch(url: String, cacheFile: File, what: String, decode: (String) -> T?): T? {
        val body = try {
            val response = http.get(url) {
                header(HttpHeaders.UserAgent, MorpheConstants.MORPHE_USER_AGENT)
            }
            if (!response.status.isSuccess()) {
                Logger.warn("Failed to fetch $what: ${response.status}")
                return null
            }
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warn("Failed to fetch $what", e)
            return null
        }
        val fresh = decode(body) ?: return null
        runCatching {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText(body)
        }.onFailure { Logger.warn("Failed to cache $what", it) }
        return fresh
    }

    internal fun decode(body: String): People? = try {
        json.decodeFromString<People>(body)
    } catch (e: Exception) {
        Logger.warn("Failed to decode people", e)
        null
    }

    /** @return The translated summaries, without anyone the file has no lines for. Null if they could not be decoded. */
    internal fun decodeSummaries(body: String): Summaries? = try {
        json.decodeFromString<Summaries>(body).mapValues { (_, byLogin) ->
            byLogin.mapValues { (_, lines) -> lines.cleaned() }.filterValues { it.isNotEmpty() }
        }
    } catch (e: Exception) {
        Logger.warn("Failed to decode summaries", e)
        null
    }

    private fun <T : Any> readCache(cacheFile: File, what: String, decode: (String) -> T?): T? {
        if (!cacheFile.exists()) return null
        val body = try {
            cacheFile.readText()
        } catch (e: Exception) {
            Logger.warn("Failed to read cached $what", e)
            return null
        }
        return decode(body)
    }

    @Serializable
    data class People(
        val contributors: List<Person> = emptyList(),
        @SerialName("contributors_6_months")
        val contributors6Months: List<Person> = emptyList(),
        @SerialName("contributors_3_months")
        val contributors3Months: List<Person> = emptyList(),
        val supporters: List<Person> = emptyList(),
        @SerialName("supporters_total")
        val supportersTotal: Int = 0,
        /** What each contributor committed, by period key (see [PERIOD_ALL_TIME]) and then by [Person.name]. */
        @SerialName("contributor_details")
        val contributorDetails: Map<String, Map<String, Contribution>> = emptyMap(),
    ) {
        /** @return What [person] committed in the period of [periodKey], or null if the API does not say. */
        fun contribution(periodKey: String, person: Person): Contribution? = contributorDetails[periodKey]?.get(person.name)

        /** @return These people, with the summaries [summaries] translates in place of the English ones. */
        internal fun withSummaries(summaries: Summaries): People = copy(
            contributorDetails = contributorDetails.mapValues { (period, byLogin) ->
                val translated = summaries[period].orEmpty()
                byLogin.mapValues { (login, contribution) ->
                    contribution.copy(summary = translated[login] ?: contribution.summary.cleaned())
                }
            },
        )
    }

    @Serializable
    data class Person(
        val name: String,
        val url: String,
        val avatar: String? = null,
        val mega: Boolean = false,
    )

    /**
     * What a contributor committed in a period.
     *
     * @property summary Lines summing up the work, in the app language where translated, else in English.
     *                   Empty if there is no summary yet.
     * @property first When the first commit of the period was made, or null if unknown.
     * @property latest When the latest commit of the period was made, or null if unknown.
     * @property repos Names of the repositories of the Morphe organization committed to.
     */
    @Serializable
    data class Contribution(
        val summary: List<String> = emptyList(),
        val commits: Int = 0,
        val repos: List<String> = emptyList(),
        @Serializable(with = InstantSerializer::class)
        val first: Instant? = null,
        @Serializable(with = InstantSerializer::class)
        val latest: Instant? = null,
    )

    /** Reads a date of the API, leaving it out if it cannot be parsed instead of failing everything else. */
    @OptIn(ExperimentalSerializationApi::class)
    private object InstantSerializer : KSerializer<Instant?> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("app.morphe.gui.data.repository.Instant", PrimitiveKind.STRING).nullable

        override fun deserialize(decoder: Decoder): Instant? {
            if (!decoder.decodeNotNullMark()) return decoder.decodeNull()
            val text = decoder.decodeString()
            return try {
                Instant.parse(text)
            } catch (e: DateTimeParseException) {
                Logger.warn("Failed to parse the date $text", e)
                null
            }
        }

        override fun serialize(encoder: Encoder, value: Instant?) {
            if (value == null) encoder.encodeNull() else encoder.encodeString(value.toString())
        }
    }

    companion object {
        // Keys of the periods in the API, which key the contributor details and their translations.
        const val PERIOD_ALL_TIME = "contributors"
        const val PERIOD_6_MONTHS = "contributors_6_months"
        const val PERIOD_3_MONTHS = "contributors_3_months"

        private const val FETCH_INTERVAL_MILLIS = 60 * 60 * 1000L

        /**
         * The summaries are translated to the languages of the app strings, one file each, named by the
         * folder of the strings without its 'r'. A language with more than one file has its default first.
         */
        private val SUMMARY_LOCALES = listOf(
            "af-ZA", "am-ET", "ar-SA", "as-IN", "az-AZ", "be-BY", "bg-BG", "bn-BD", "bs-BA", "ca-ES",
            "ckb-IR", "cs-CZ", "da-DK", "de-DE", "el-GR", "es-ES", "et-EE", "eu-ES", "fa-IR", "fi-FI",
            "fil-PH", "fr-FR", "ga-IE", "gl-ES", "gu-IN", "hi-IN", "hr-HR", "hu-HU", "hy-AM", "in-ID",
            "is-IS", "it-IT", "iw-IL", "ja-JP", "ka-GE", "kk-KZ", "km-KH", "kmr-TR", "kn-IN", "ko-KR",
            "ky-KG", "lo-LA", "lt-LT", "lv-LV", "mai-IN", "mk-MK", "ml-IN", "mn-MN", "mr-IN", "ms-MY",
            "my-MM", "nb-NO", "ne-NP", "ne-IN", "nl-NL", "or-IN", "pa-IN", "pl-PL", "pt-BR", "pt-PT",
            "ro-RO", "ru-RU", "si-LK", "sk-SK", "sl-SI", "sq-AL", "sr-SP", "sr-CS", "sv-SE", "sw-KE",
            "ta-IN", "te-IN", "th-TH", "tr-TR", "uk-UA", "ur-IN", "uz-UZ", "vi-VN", "zh-CN", "zh-TW",
            "zu-ZA",
        )

        /**
         * @return The name of the file of summaries in the language of [locale], or null for English,
         *         which the people themselves are summed up in, and for a language with no translation.
         */
        internal fun summaryLocale(locale: Locale): String? {
            val language = when (locale.language) {
                // Java has given both the current and the obsolete codes of these over the years.
                "he" -> "iw"
                "id" -> "in"
                "tl" -> "fil"
                else -> locale.language
            }
            if (language == "en") return null

            val country = locale.country
            val script = locale.script
            if (language == "zh") {
                val traditional = script == "Hant" || (script.isEmpty() && country in setOf("TW", "HK", "MO"))
                return if (traditional) "zh-TW" else "zh-CN"
            }
            if (language == "sr") {
                return if (script == "Latn") "sr-CS" else "sr-SP"
            }

            val ofLanguage = SUMMARY_LOCALES.filter { it.startsWith("$language-") }
            return ofLanguage.firstOrNull { it.endsWith("-$country") } ?: ofLanguage.firstOrNull()
        }

        /** @return Where the summaries in [locale] are served, next to the people of [peopleUrl]. */
        internal fun summariesUrl(peopleUrl: String, locale: String): String =
            "${peopleUrl.substringBeforeLast('/')}/people-summaries/$locale.json"

        /**
         * @return A GitHub search of the commits of [login] in the period of [contribution], newest first:
         *         from the day before the first of them, in UTC so no time zone leaves any out, and in the
         *         repositories committed to, or the whole organization if those are unknown.
         */
        fun commitSearchUrl(login: String, contribution: Contribution): String {
            val org = AppConstants.MORPHE_GITHUB_ORG
            val terms = buildList {
                add("author:$login")
                contribution.first?.let { first ->
                    val since = first.atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                    add("author-date:>=${DateTimeFormatter.ISO_LOCAL_DATE.format(since)}")
                }
                if (contribution.repos.isEmpty()) {
                    add("org:$org")
                } else {
                    contribution.repos.forEach { add("repo:$org/$it") }
                }
            }
            val query = URLEncoder.encode(terms.joinToString(" "), Charsets.UTF_8)
            return "https://${AppConstants.GITHUB_HOST}/search?q=$query&type=commits&s=author-date&o=desc"
        }

        private fun summariesCacheFile(peopleCacheFile: File, locale: String): File =
            File(peopleCacheFile.parentFile, "people-summaries/$locale.json")

        private fun List<String>.cleaned(): List<String> = map(String::trim).filter(String::isNotEmpty)
    }
}

/** Translated summaries of contributors, by period key and then by login. */
internal typealias Summaries = Map<String, Map<String, List<String>>>
