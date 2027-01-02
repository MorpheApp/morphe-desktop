/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.theme

import app.morphe.gui.ui.theme.backgrounds.BackgroundType
import app.morphe.morphe_desktop.generated.resources.*
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.jetbrains.compose.resources.StringResource

enum class BrandingDecoration {
    SANTA_HAT,
}

/**
 * Annual seasonal events that override the background, home greetings, and optional logo decoration.
 * [start]..[end] is inclusive and may wrap across year-end.
 */
enum class SeasonalEvent(
    private val start: MonthDay,
    private val end: MonthDay,
    val background: BackgroundType,
    val greetings: List<StringResource>,
    val decoration: BrandingDecoration? = null,
) {
    HALLOWEEN(
        start = MonthDay.of(10, 24),
        end = MonthDay.of(11, 1),
        background = BackgroundType.HALLOWEEN,
        greetings = listOf(
            Res.string.home_greeting_halloween_1,
            Res.string.home_greeting_halloween_2,
            Res.string.home_greeting_halloween_3,
            Res.string.home_greeting_halloween_4,
        ),
    ),

    // Declared before WINTER_HOLIDAYS so it takes precedence on overlapping dates.
    NEW_YEAR(
        start = MonthDay.of(12, 31),
        end = MonthDay.of(1, 1),
        background = BackgroundType.FIREWORKS,
        greetings = listOf(
            Res.string.home_greeting_new_year_1,
            Res.string.home_greeting_new_year_2,
            Res.string.home_greeting_new_year_3,
            Res.string.home_greeting_new_year_4,
        ),
        decoration = BrandingDecoration.SANTA_HAT,
    ),

    // Runs through Orthodox Christmas (Jan 7).
    WINTER_HOLIDAYS(
        start = MonthDay.of(12, 20),
        end = MonthDay.of(1, 7),
        background = BackgroundType.SNOW,
        greetings = listOf(
            Res.string.home_greeting_winter_1,
            Res.string.home_greeting_winter_2,
            Res.string.home_greeting_winter_3,
            Res.string.home_greeting_winter_4,
        ),
        decoration = BrandingDecoration.SANTA_HAT,
    );

    private fun isRunningOn(day: MonthDay) =
        if (start <= end) day in start..end else day >= start || day <= end

    /** First occurrence of [end] on or after [today]. */
    fun endDate(today: LocalDate = LocalDate.now()): LocalDate {
        val thisYear = end.atYear(today.year)
        return if (thisYear < today) end.atYear(today.year + 1) else thisYear
    }

    fun formatEndDate(today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedPattern("MMMMd").withLocale(locale).format(endDate(today))

    companion object {
        fun on(date: LocalDate = LocalDate.now()): SeasonalEvent? {
            val day = MonthDay.from(date)
            return entries.firstOrNull { it.isRunningOn(day) }
        }
    }
}

/** Returns this event's background when [seasonalThemes] is enabled, unless [picked] is [BackgroundType.NONE]. */
fun SeasonalEvent?.backgroundOver(picked: BackgroundType, seasonalThemes: Boolean): BackgroundType =
    this?.takeIf { seasonalThemes && picked != BackgroundType.NONE }?.background ?: picked
