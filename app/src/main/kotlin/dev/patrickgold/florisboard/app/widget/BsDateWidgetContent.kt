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

package dev.patrickgold.florisboard.app.widget

import dev.patrickgold.florisboard.ime.utilities.BsCalendarDay
import dev.patrickgold.florisboard.ime.utilities.BsCalendarText
import dev.patrickgold.florisboard.ime.utilities.BsYearMonth
import org.akshar.linguistics.BikramSambatCalendar
import org.akshar.linguistics.DevanagariScript
import java.time.Instant
import java.time.ZoneId

/**
 * What the home screen date widget shows for one day.
 *
 * Pure Kotlin on top of the shared KMP [BikramSambatCalendar] and the month calendar's
 * [BsCalendarText], so the widget and the calendars always agree and this is unit-testable on the JVM.
 */
internal data class BsDateWidgetContent(
    /** BS day of the month in Nepali digits: `७`. */
    val dayNumber: String,
    /** BS month and year: `पुस २०८३`. */
    val monthYear: String,
    /** Nepali weekday: `मंगलबार`. */
    val weekday: String,
    /** The AD date of the same day: `22 Dec 2026`. */
    val adDate: String,
    /** Saturday (शनिबार), the weekly holiday, drawn in red like the month calendar. */
    val isSaturday: Boolean,
    /** What a screen reader says: `मंगलबार, २०८३ पुस ७, Tuesday, 22 December 2026`. */
    val contentDescription: String,
) {
    companion object {
        /**
         * The content for [epochDay] (days since 1970-01-01 AD), or `null` when the day is outside the
         * supported BS range (a badly wrong device clock), so the widget never shows a wrong date.
         */
        fun forEpochDay(epochDay: Long): BsDateWidgetContent? {
            val supported = BikramSambatCalendar.SUPPORTED_AD_RANGE
            if (epochDay < BikramSambatCalendar.epochDayOf(supported.start) ||
                epochDay > BikramSambatCalendar.epochDayOf(supported.endInclusive)
            ) {
                return null
            }
            val ad = BikramSambatCalendar.adFromEpochDay(epochDay)
            val bs = BikramSambatCalendar.adToBs(ad)
            val dayOfWeek = BikramSambatCalendar.dayOfWeek(ad)
            return BsDateWidgetContent(
                dayNumber = DevanagariScript.toNepaliDigits(bs.day.toString()),
                monthYear = BsCalendarText.monthTitleNepali(BsYearMonth(bs.year, bs.month)),
                weekday = BikramSambatCalendar.WEEKDAY_NAMES_NEPALI[dayOfWeek],
                adDate = BsCalendarText.adShort(ad),
                isSaturday = dayOfWeek == BsCalendarDay.SATURDAY,
                contentDescription = "${BikramSambatCalendar.formatNepaliWithWeekday(bs)}, " +
                    BsCalendarText.adLong(ad),
            )
        }
    }
}

/**
 * The first instant of the local day after [nowMillis], in epoch milliseconds: when the widget's date
 * changes. Uses [java.time] so a daylight saving jump at midnight (where 00:00 does not exist) gives
 * the first real instant of the new day instead of a time that never happens.
 */
internal fun nextLocalMidnightMillis(
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long = Instant.ofEpochMilli(nowMillis)
    .atZone(zone)
    .toLocalDate()
    .plusDays(1)
    .atStartOfDay(zone)
    .toInstant()
    .toEpochMilli()
