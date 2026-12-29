/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.translation

import app.morphe.gui.data.repository.LanguageRepository
import java.util.Locale

/** Uses the app language, or falls back to the system locale when the app is in English. */
const val AUTOMATIC_TRANSLATION = "auto"

internal const val ENGLISH_LANGUAGE = "en"

private val TRADITIONAL_CHINESE_REGIONS = setOf("TW", "HK", "MO")

private val APP_LANGUAGES = LanguageRepository.SUPPORTED_LANGUAGE_TAGS
    .filterNot { it == ENGLISH_LANGUAGE }
    .mapTo(HashSet()) { Locale.forLanguageTag(it).language }

// App language codes that differ from Google Translate's codes.
private val LANGUAGE_ALIASES = mapOf(
    "fil" to "tl",
    "nb" to "no",
    "kmr" to "ku",
)

fun toTranslationLocale(code: String): Locale? =
    Locale.forLanguageTag(code).takeIf {
        code != LanguageRepository.SYSTEM_CODE &&
            code != AUTOMATIC_TRANSLATION &&
            it.language.isNotEmpty()
    }

/**
 * Resolves the Google Translate target language code, or null if no translation is needed (English
 * or unsupported). When [chosen] is [AUTOMATIC_TRANSLATION], checks [appLocale] then [deviceLocales].
 */
fun translationLanguage(chosen: String, appLocale: Locale?, deviceLocales: List<Locale>): String? =
    if (chosen == AUTOMATIC_TRANSLATION) {
        (listOfNotNull(appLocale) + deviceLocales).firstNotNullOfOrNull(::translatorCode)
    } else {
        toTranslationLocale(chosen)?.let(::translatorCode)
    }

/** Maps [locale] to a Google Translate language code, or null for English / unsupported app languages. */
private fun translatorCode(locale: Locale): String? {
    if (locale.language !in APP_LANGUAGES) return null

    // Use toLanguageTag() for modern ISO codes (Locale.language can return legacy codes like "iw"/"in").
    val language = locale.toLanguageTag().substringBefore('-').let { LANGUAGE_ALIASES[it] ?: it }
    return when (language) {
        ENGLISH_LANGUAGE -> null
        "zh" -> if (locale.script == "Hant" || locale.country in TRADITIONAL_CHINESE_REGIONS) "zh-TW" else "zh-CN"
        "pt" -> if (locale.country == "PT") "pt-PT" else "pt"
        else -> language
    }
}
