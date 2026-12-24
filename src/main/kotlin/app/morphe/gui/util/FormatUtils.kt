/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import androidx.compose.runtime.Composable
import app.morphe.engine.util.toLatinDigitsLocale
import app.morphe.gui.LocalLanguageState
import app.morphe.gui.data.repository.LanguageRepository
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

object FormatUtils {

    /** Resolves the [Locale] for [languageCode], configured with Latin numbering. */
    fun resolveLocale(languageCode: String? = null): Locale {
        val baseLocale = if (languageCode.isNullOrBlank() || languageCode.equals(LanguageRepository.SYSTEM_CODE, ignoreCase = true)) {
            Locale.getDefault()
        } else {
            Locale.forLanguageTag(languageCode)
        }
        return toLatinDigitsLocale(baseLocale)
    }

    /** Formats a nullable [Date] in medium localized style. */
    fun formatDate(date: Date?, locale: Locale = Locale.getDefault()): String {
        if (date == null) return ""
        return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(date)
    }

    /** Formats a timestamp into localized date and time. */
    fun formatDateTime(millis: Long, locale: Locale = Locale.getDefault()): String =
        formatDateTime(Date(millis), locale)

    /** Formats a nullable [Date] into localized date and time. */
    fun formatDateTime(date: Date?, locale: Locale = Locale.getDefault()): String {
        if (date == null) return ""
        val datePart = formatDate(date, locale)
        val timePart = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(date)
        return "$datePart · $timePart"
    }

    /** Formats a timestamp into short month and day without year. */
    fun formatShortDate(millis: Long, locale: Locale = Locale.getDefault()): String =
        formatShortDate(Date(millis), locale)

    /** Formats a nullable [Date] into short month and day without year. */
    fun formatShortDate(date: Date?, locale: Locale = Locale.getDefault()): String {
        if (date == null) return ""
        val pattern = if (isDayBeforeMonth(locale)) "d MMM" else "MMM d"
        return SimpleDateFormat(pattern, locale).format(date)
    }

    /** Formats a timestamp with full month name, adding the year when it differs from [nowMillis]'s year. */
    fun formatFullMonthOrLongDate(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val dateYear = Instant.ofEpochMilli(millis).atZone(zoneId).year
        val currentYear = Instant.ofEpochMilli(nowMillis).atZone(zoneId).year
        val date = Date(millis)
        return if (dateYear == currentYear) {
            val pattern = if (isDayBeforeMonth(locale)) "d MMMM" else "MMMM d"
            SimpleDateFormat(pattern, locale).format(date)
        } else {
            DateFormat.getDateInstance(DateFormat.LONG, locale).format(date)
        }
    }

    private fun isDayBeforeMonth(locale: Locale): Boolean = try {
        val shortPattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
            FormatStyle.SHORT,
            null,
            IsoChronology.INSTANCE,
            locale
        )
        val dIdx = shortPattern.indexOf('d')
        val mIdx = shortPattern.indexOf('M')
        dIdx != -1 && mIdx != -1 && dIdx < mIdx
    } catch (_: Exception) {
        false
    }

    /** Formats a signed integer delta with an explicit leading `+` when positive. */
    fun formatSignedDelta(delta: Int): String = if (delta > 0) "+$delta" else delta.toString()

    /** Formats a count as the reader writes numbers, with the grouping of their language. */
    fun formatCount(count: Long, locale: Locale = Locale.getDefault()): String =
        String.format(toLatinDigitsLocale(locale), "%,d", count)

    /** Formats data transfer speed in KB/s into a localized string. */
    fun formatTransferRate(kbPerSec: Int, locale: Locale = Locale.getDefault()): String {
        val latnLocale = toLatinDigitsLocale(locale)
        return if (kbPerSec >= 1024) {
            String.format(latnLocale, "%.1f MB/s", kbPerSec / 1024f)
        } else {
            "$kbPerSec KB/s"
        }
    }

    /** Formats an application version with its targeted build code (if any), showing at most one build code. */
    fun formatVersionWithBuild(version: String, buildCodes: Set<Int>): String {
        if (buildCodes.isEmpty()) return version
        val primaryCode = buildCodes.first()
        return "$version ($primaryCode)"
    }

    /** Formats [date] as the locale's full month and day, e.g. "December 31" or "31. Dezember". */
    fun formatMonthDay(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        localizedDateFormatter(locale, removeFields = setOf('y', 'u', 'G'), abbreviateMonth = false).format(date)

    /** Formats [date] as the locale's abbreviated month and year, e.g. "Dec 2026" or "2026年12月". */
    fun formatMonthYear(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        localizedDateFormatter(locale, removeFields = setOf('d', 'u', 'G'), abbreviateMonth = true).format(date)
}

private data class DatePatternPart(val field: Boolean, val raw: String, val text: String = raw) {
    fun trimLeading(): DatePatternPart {
        val trimmed = text.trimStart()
        return if (field || trimmed == text) this else literal(trimmed)
    }

    fun trimTrailing(): DatePatternPart {
        val trimmed = text.trimEnd()
        return if (field || trimmed == text) this else literal(trimmed)
    }

    private fun literal(value: String): DatePatternPart {
        val needsQuotes = value.any { it in 'A'..'Z' || it in 'a'..'z' || it == '\'' }
        val rawValue = if (needsQuotes) "'" + value.replace("'", "''") + "'" else value
        return DatePatternPart(false, rawValue, value)
    }
}

/**
 * Builds a formatter from the locale's long date pattern, removing fields Java 11 cannot format through
 * `DateTimeFormatter.ofLocalizedPattern` (which is only available on Java 19+).
 */
private fun localizedDateFormatter(
    locale: Locale,
    removeFields: Set<Char>,
    abbreviateMonth: Boolean,
): DateTimeFormatter {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        FormatStyle.LONG,
        null,
        IsoChronology.INSTANCE,
        locale,
    )
    val parts = parseDatePattern(pattern).withoutFields(removeFields).map { part ->
        if (abbreviateMonth && part.field && part.raw.all { it == 'M' || it == 'L' }) {
            val standalone = if (part.raw.length >= 3) "LLL" else "L".repeat(part.raw.length)
            part.copy(raw = standalone)
        } else {
            part
        }
    }
    return DateTimeFormatter.ofPattern(parts.joinToString("") { it.raw }, locale)
}

private fun parseDatePattern(pattern: String): List<DatePatternPart> {
    val parts = mutableListOf<DatePatternPart>()
    val rawLiteral = StringBuilder()
    val textLiteral = StringBuilder()
    fun flushLiteral() {
        if (rawLiteral.isNotEmpty()) {
            parts += DatePatternPart(false, rawLiteral.toString(), textLiteral.toString())
            rawLiteral.clear()
            textLiteral.clear()
        }
    }

    var i = 0
    while (i < pattern.length) {
        val c = pattern[i]
        when {
            c == '\'' -> {
                if (i + 1 < pattern.length && pattern[i + 1] == '\'') {
                    rawLiteral.append("''")
                    textLiteral.append('\'')
                    i += 2
                } else {
                    rawLiteral.append(c)
                    i++
                    while (i < pattern.length) {
                        val q = pattern[i]
                        if (q == '\'') {
                            if (i + 1 < pattern.length && pattern[i + 1] == '\'') {
                                rawLiteral.append("''")
                                textLiteral.append('\'')
                                i += 2
                            } else {
                                rawLiteral.append('\'')
                                i++
                                break
                            }
                        } else {
                            rawLiteral.append(q)
                            textLiteral.append(q)
                            i++
                        }
                    }
                }
            }
            c in 'A'..'Z' || c in 'a'..'z' -> {
                flushLiteral()
                val start = i
                while (i < pattern.length && pattern[i] == c) i++
                parts += DatePatternPart(true, pattern.substring(start, i))
            }
            else -> {
                rawLiteral.append(c)
                textLiteral.append(c)
                i++
            }
        }
    }
    flushLiteral()
    return parts
}

private fun List<DatePatternPart>.withoutFields(fields: Set<Char>): MutableList<DatePatternPart> {
    val parts = toMutableList()
    while (true) {
        val index = parts.indexOfFirst { it.field && it.raw.all { c -> c in fields } }
        if (index == -1) break
        val hasFollowingField = parts.subList(index + 1, parts.size).any { it.field }
        parts.removeAt(index)
        if (hasFollowingField) {
            if (index < parts.size && !parts[index].field) parts.removeAt(index)
        } else if (index < parts.size && !parts[index].field) {
            parts.removeAt(index)
            if (index > 0 && !parts[index - 1].field) {
                parts[index - 1] = parts[index - 1].trimTrailing()
            }
        } else if (index > 0 && !parts[index - 1].field) {
            parts.removeAt(index - 1)
        }
    }
    if (parts.isNotEmpty() && !parts.first().field) {
        parts[0] = parts[0].trimLeading()
    }
    if (parts.isNotEmpty() && !parts.last().field) {
        parts[parts.lastIndex] = parts.last().trimTrailing()
    }
    parts.removeAll { !it.field && it.text.isEmpty() }
    return parts
}

/** Resolves current GUI [Locale] from [LocalLanguageState]. */
@Composable
fun currentLocale(): Locale {
    val langState = LocalLanguageState.current
    return FormatUtils.resolveLocale(langState.current)
}
