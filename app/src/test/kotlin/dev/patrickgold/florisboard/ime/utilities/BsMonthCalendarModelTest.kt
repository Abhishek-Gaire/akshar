/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.ime.utilities

import org.akshar.linguistics.AdDate
import org.akshar.linguistics.BikramSambatCalendar
import org.akshar.linguistics.BsDate
import org.w3c.dom.Element
import java.io.File
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BsMonthCalendarModelTest {

    private fun epochDay(year: Int, month: Int, day: Int): Long =
        BikramSambatCalendar.epochDayOf(AdDate(year, month, day))

    @Test
    fun `Poush 2083 starts on a Wednesday and marks 22 December 2026 as today`() {
        val grid = BsMonthGrid.build(BsYearMonth(2083, 9), todayEpochDay = epochDay(2026, 12, 22))

        assertEquals(30, grid.days.size)
        assertEquals(3, grid.leadingBlanks)
        assertEquals(AdDate(2026, 12, 16), grid.days.first().ad)
        assertEquals(AdDate(2027, 1, 14), grid.days.last().ad)
        assertEquals(5, grid.weeks.size)

        val today = grid.days.single { it.isToday }
        assertEquals(BsDate(2083, 9, 7), today.bs)
        assertEquals(AdDate(2026, 12, 22), today.ad)
        assertEquals(2, today.dayOfWeek)
        assertFalse(today.isWeekend)

        assertEquals(AdDate(2027, 1, 1), grid.days[16].ad)
    }

    @Test
    fun `Saturdays and Sundays are weekends, for example 2072 Baisakh 12 and 13 are 25 and 26 April 2015`() {
        val grid = BsMonthGrid.build(BsYearMonth(2072, 1), todayEpochDay = null)

        val saturday = grid.days[11]
        assertEquals(BsDate(2072, 1, 12), saturday.bs)
        assertEquals(AdDate(2015, 4, 25), saturday.ad)
        assertEquals(BsCalendarDay.SATURDAY, saturday.dayOfWeek)
        assertTrue(saturday.isWeekend)

        val sunday = grid.days[12]
        assertEquals(BsDate(2072, 1, 13), sunday.bs)
        assertEquals(AdDate(2015, 4, 26), sunday.ad)
        assertEquals(BsCalendarDay.SUNDAY, sunday.dayOfWeek)
        assertTrue(sunday.isWeekend)

        assertEquals(listOf(0, 6), (0..6).filter { BsCalendarDay.isWeekend(it) })
        assertEquals(grid.days.filter { it.dayOfWeek == 0 || it.dayOfWeek == 6 }, grid.days.filter { it.isWeekend })
        assertTrue(grid.days.none { it.isToday })
        // Every Sunday sits in the first column of the grid and every Saturday in the last.
        for (week in grid.weeks) {
            week.forEachIndexed { column, cell -> if (cell != null) assertEquals(column, cell.dayOfWeek) }
        }
    }

    @Test
    fun `every supported month builds a contiguous Sunday-first grid`() {
        var yearMonth: BsYearMonth? = BsYearMonth.FIRST
        var expectedFirstEpochDay: Long? = null
        var months = 0
        while (yearMonth != null) {
            val grid = BsMonthGrid.build(yearMonth, todayEpochDay = null)
            assertEquals(BikramSambatCalendar.daysInMonth(yearMonth.year, yearMonth.month), grid.days.size)
            if (expectedFirstEpochDay != null) {
                assertEquals(expectedFirstEpochDay, grid.days.first().epochDay, "Gap before $yearMonth")
            }
            grid.days.zipWithNext { a, b ->
                assertEquals(a.epochDay + 1, b.epochDay)
                assertEquals((a.dayOfWeek + 1) % 7, b.dayOfWeek)
            }
            assertEquals(BikramSambatCalendar.bsToAd(grid.days.last().bs), grid.days.last().ad)
            assertEquals(grid.days.first().dayOfWeek, grid.leadingBlanks)
            assertTrue(grid.weeks.size in 5..6, "$yearMonth has ${grid.weeks.size} weeks")
            assertTrue(grid.weeks.all { it.size == 7 })
            assertEquals(grid.days, grid.weeks.flatten().filterNotNull())
            expectedFirstEpochDay = grid.days.last().epochDay + 1
            yearMonth = yearMonth.next()
            months++
        }
        assertEquals(BikramSambatCalendar.SUPPORTED_RANGE.count() * 12, months)
    }

    @Test
    fun `month navigation crosses years and stops at the supported range`() {
        assertEquals(BsYearMonth(2084, 1), BsYearMonth(2083, 12).next())
        assertEquals(BsYearMonth(2082, 12), BsYearMonth(2083, 1).previous())
        assertEquals(BsYearMonth(2083, 9), BsYearMonth(2082, 9).plusMonths(12))
        assertEquals(BsYearMonth(2081, 11), BsYearMonth(2083, 1).plusMonths(-14))
        assertEquals(BsYearMonth(1970, 1), BsYearMonth.FIRST)
        assertEquals(BsYearMonth(2100, 12), BsYearMonth.LAST)
        assertNull(BsYearMonth.FIRST.previous())
        assertNull(BsYearMonth.LAST.next())
        assertTrue(BsYearMonth(2083, 1) > BsYearMonth(2082, 12))
    }

    @Test
    fun `containing finds the month and clamps clocks outside the supported range`() {
        assertEquals(BsYearMonth(2083, 9), BsYearMonth.containing(epochDay(2026, 12, 22)))
        assertEquals(BsYearMonth(2083, 1), BsYearMonth.containing(epochDay(2026, 4, 14)))
        assertEquals(BsYearMonth(2082, 12), BsYearMonth.containing(epochDay(2026, 4, 13)))
        assertEquals(BsYearMonth.FIRST, BsYearMonth.containing(epochDay(1913, 4, 13)))
        assertEquals(BsYearMonth.LAST, BsYearMonth.containing(epochDay(2044, 4, 12)))
        assertEquals(BsYearMonth.FIRST, BsYearMonth.containing(epochDay(1900, 1, 1)))
        assertEquals(BsYearMonth.LAST, BsYearMonth.containing(epochDay(2050, 1, 1)))
    }

    @Test
    fun `labels show both calendars`() {
        val poush = BsMonthGrid.build(BsYearMonth(2083, 9), todayEpochDay = null)
        assertEquals("पुस २०८३", BsCalendarText.monthTitleNepali(poush.yearMonth))
        assertEquals("Poush 2083", BsCalendarText.monthTitleEnglish(poush.yearMonth))
        assertEquals("Dec 2026 – Jan 2027", BsCalendarText.adSpan(poush))
        assertEquals("Apr – May 2026", BsCalendarText.adSpan(BsMonthGrid.build(BsYearMonth(2083, 1), null)))

        assertEquals("१", BsCalendarText.bsDayNumber(poush.days[0]))
        assertEquals("Dec 16", BsCalendarText.adDayLabel(poush.days[0]))
        assertEquals("17", BsCalendarText.adDayLabel(poush.days[1]))
        assertEquals("Jan 1", BsCalendarText.adDayLabel(poush.days[16]))

        assertEquals("Tuesday, 22 December 2026", BsCalendarText.adLong(AdDate(2026, 12, 22)))
        assertEquals("मंगलबार, २०८३ पुस ७, Tuesday, 22 December 2026", BsCalendarText.accessibilityLabel(poush.days[6]))

        assertEquals(listOf("आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि"), BsCalendarText.WEEKDAY_SHORT_NEPALI)
    }

    @Test
    fun `insert formats match the shared engine formatting`() {
        val bs = BsDate(2083, 9, 7)
        val ad = AdDate(2026, 12, 22)
        assertEquals("२०८३ पुस ७", BsDateInsertFormat.NEPALI.format(bs, ad))
        assertEquals("मंगलबार, २०८३ पुस ७", BsDateInsertFormat.NEPALI_WITH_WEEKDAY.format(bs, ad))
        assertEquals("२०८३/०९/०७", BsDateInsertFormat.NEPALI_NUMERIC.format(bs, ad))
        assertEquals("2083 Poush 7", BsDateInsertFormat.BS_ENGLISH.format(bs, ad))
        assertEquals("2083-09-07", BsDateInsertFormat.BS_ISO.format(bs, ad))
        assertEquals("2026-12-22", BsDateInsertFormat.AD_ISO.format(bs, ad))

        val labels = BsDateInsertFormat.entries.map { it.label }
        assertTrue(labels.all { it.isNotBlank() })
        assertEquals(labels.size, labels.distinct().size)
    }

    @Test
    fun `SUPPORTED_EPOCH_DAYS is exactly the range of the BS table`() {
        val supported = BikramSambatCalendar.SUPPORTED_AD_RANGE
        assertEquals(BikramSambatCalendar.epochDayOf(supported.start), SUPPORTED_EPOCH_DAYS.first)
        assertEquals(BikramSambatCalendar.epochDayOf(supported.endInclusive), SUPPORTED_EPOCH_DAYS.last)
        assertEquals(BsYearMonth.FIRST, BsYearMonth.containing(SUPPORTED_EPOCH_DAYS.first))
        assertEquals(BsYearMonth.LAST, BsYearMonth.containing(SUPPORTED_EPOCH_DAYS.last))
        assertEquals(
            BsDate(BikramSambatCalendar.SUPPORTED_RANGE.first, 1, 1),
            BikramSambatCalendar.bsFromEpochDay(SUPPORTED_EPOCH_DAYS.first),
        )
        assertEquals(12, BikramSambatCalendar.bsFromEpochDay(SUPPORTED_EPOCH_DAYS.last).month)
    }

    @Test
    fun `after midnight a calendar left on the month of today moves to the new month`() {
        // 2083 Poush 30 is 14 January 2027, so the next day is 2083 Magh 1.
        val lastOfPoush = epochDay(2027, 1, 14)
        assertEquals(BsYearMonth(2083, 10), BsYearMonth(2083, 9).followToday(lastOfPoush, lastOfPoush + 1))
        val sameMonth = BsYearMonth(2083, 9).followToday(epochDay(2026, 12, 22), epochDay(2026, 12, 23))
        assertEquals(BsYearMonth(2083, 9), sameMonth)
    }

    @Test
    fun `a month the user paged to stays when the date changes`() {
        val lastOfPoush = epochDay(2027, 1, 14)
        assertEquals(BsYearMonth(2083, 5), BsYearMonth(2083, 5).followToday(lastOfPoush, lastOfPoush + 1))
        assertEquals(BsYearMonth(2083, 10), BsYearMonth(2083, 10).followToday(lastOfPoush, lastOfPoush + 1))
    }

    @Test
    fun `a selection on today follows the new today and a picked day stays`() {
        val today = epochDay(2026, 12, 22)
        assertEquals(today + 1, followTodaySelection(today, today, today + 1))
        assertEquals(today - 5, followTodaySelection(today - 5, today, today + 1))
        assertEquals(today + 30, followTodaySelection(today + 30, today, today + 1))
    }

    @Test
    fun `a clock outside the BS table keeps month and selection inside it`() {
        val last = SUPPORTED_EPOCH_DAYS.last
        val today = epochDay(2026, 12, 22)
        // The clock jumps past the table: the selection stays on the last day that can be shown.
        assertEquals(last, followTodaySelection(last, last, last + 400))
        assertEquals(BsYearMonth.LAST, BsYearMonth.LAST.followToday(last, last + 400))
        // The clock is fixed again: the calendar, still on the clamped today, comes back to today.
        assertEquals(today, followTodaySelection(last, last + 400, today))
        assertEquals(BsYearMonth(2083, 9), BsYearMonth.LAST.followToday(last + 400, today))
        assertEquals(SUPPORTED_EPOCH_DAYS.first, (SUPPORTED_EPOCH_DAYS.first - 10).coerceIn(SUPPORTED_EPOCH_DAYS))
    }

    @Test
    fun `currentLocalEpochDay uses the device time zone`() {
        // 2026-12-21T18:30:00Z is already 00:15 on 22 December in Nepal (UTC+05:45).
        val instantMillis = epochDay(2026, 12, 21) * 86_400_000L + (18 * 60 + 30) * 60_000L
        assertEquals(epochDay(2026, 12, 22), currentLocalEpochDay(instantMillis, TimeZone.getTimeZone("Asia/Kathmandu")))
        assertEquals(epochDay(2026, 12, 21), currentLocalEpochDay(instantMillis, TimeZone.getTimeZone("UTC")))
        assertEquals(epochDay(2026, 12, 21), currentLocalEpochDay(instantMillis, TimeZone.getTimeZone("America/New_York")))
    }

    @Test
    fun `calendar strings exist in English and Nepali without em dashes`() {
        val appDir = listOf(File("."), File("app")).firstOrNull {
            File(it, "src/main/res/values/strings.xml").isFile
        } ?: error("Could not locate app module directory from ${File(".").absolutePath}")
        val en = parseStrings(File(appDir, "src/main/res/values/strings.xml"))
        val ne = parseStrings(File(appDir, "src/main/res/values-ne/strings.xml"))
        val names = listOf(
            "akshar__calendar__title",
            "akshar__calendar__today",
            "akshar__calendar__previous_month",
            "akshar__calendar__next_month",
            "akshar__calendar__insert_action",
            "akshar__calendar__select_action",
            "akshar__calendar__insert_as",
            "akshar__calendar__tap_day_hint",
            "akshar__calendar__inserted",
            "akshar__calendar__copy",
            "akshar__calendar__copied",
            "akshar__calendar__footnote",
            "akshar__home__calendar__summary",
        )
        for (name in names) {
            for ((locale, strings) in listOf("default" to en, "Nepali" to ne)) {
                val value = assertNotNull(strings[name], "Missing $locale string '$name'")
                assertTrue(value.isNotBlank(), "Blank $locale string '$name'")
                assertFalse(value.contains('\u2014'), "$locale string '$name' must not contain an em dash")
            }
        }
        for (placeholder in listOf("{format}" to "akshar__calendar__tap_day_hint", "{date}" to "akshar__calendar__inserted", "{format}" to "akshar__calendar__copy")) {
            assertTrue(en.getValue(placeholder.second).contains(placeholder.first))
            assertTrue(ne.getValue(placeholder.second).contains(placeholder.first))
        }
    }

    private fun parseStrings(file: File): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as? Element ?: continue
                put(element.getAttribute("name"), element.textContent.orEmpty())
            }
        }
    }
}
