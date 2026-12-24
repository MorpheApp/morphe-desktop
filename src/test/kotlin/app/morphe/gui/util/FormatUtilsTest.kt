/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.util

import java.time.LocalDate
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatUtilsTest {
    private val newYear = LocalDate.of(2026, 12, 31)

    @Test
    fun `month and day follow the locale's field order and punctuation`() {
        assertEquals("December 31", FormatUtils.formatMonthDay(newYear, Locale.US))
        assertEquals("31. Dezember", FormatUtils.formatMonthDay(newYear, Locale.GERMANY))
        assertEquals("31 décembre", FormatUtils.formatMonthDay(newYear, Locale.FRANCE))
        assertEquals("12月31日", FormatUtils.formatMonthDay(newYear, Locale.JAPAN))
    }

    @Test
    fun `month and year abbreviate the month in the locale's month-first or year-first order`() {
        assertEquals("Dec 2026", FormatUtils.formatMonthYear(newYear, Locale.US))
        assertEquals("déc. 2026", FormatUtils.formatMonthYear(newYear, Locale.FRANCE))
        assertEquals("2026年12月", FormatUtils.formatMonthYear(newYear, Locale.JAPAN))
    }
}
