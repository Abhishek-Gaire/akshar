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
import org.akshar.linguistics.DevanagariScript
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone

/**
 * A Bikram Sambat month ([month] 1..12, 1 = Baisakh): the page the month calendar shows.
 *
 * Shared by the keyboard date tool and the in-app Nepali calendar screen. Pure Kotlin on top of the
 * shared KMP [BikramSambatCalendar], so it is unit-testable on the JVM.
 */
internal data class BsYearMonth(val year: Int, val month: Int) : Comparable<BsYearMonth> {
    init {
        require(month in 1..12) { "Invalid BS month $month" }
    }

    /** Months counted from year 0, so month arithmetic is plain integer arithmetic. */
    private val monthIndex: Int
        get() = year * 12 + (month - 1)

    override fun compareTo(other: BsYearMonth): Int = monthIndex.compareTo(other.monthIndex)

    fun plusMonths(delta: Int): BsYearMonth {
        val index = monthIndex + delta
        return BsYearMonth(index.floorDiv(12), index.mod(12) + 1)
    }

    /** The month before this one, or `null` at the start of the supported range. */
    fun previous(): BsYearMonth? = plusMonths(-1).takeIf { it >= FIRST }

    /** The month after this one, or `null` at the end of the supported range. */
    fun next(): BsYearMonth? = plusMonths(1).takeIf { it <= LAST }

    /**
     * The month to show after the date changed from [previousToday] to [newToday] while the calendar
     * was open (after midnight, or after a clock or time zone change). A calendar left on today's
     * month moves to the new today's month; a month the user paged to stays.
     */
    fun followToday(previousToday: Long, newToday: Long): BsYearMonth =
        if (this == containing(previousToday)) containing(newToday) else this

    companion object {
        val FIRST = BsYearMonth(BikramSambatCalendar.SUPPORTED_RANGE.first, 1)
        val LAST = BsYearMonth(BikramSambatCalendar.SUPPORTED_RANGE.last, 12)

        /**
         * The BS month that contains [epochDay] (days since 1970-01-01 AD), clamped to the supported
         * range so a wrong device clock still opens a valid month.
         */
        fun containing(epochDay: Long): BsYearMonth = when {
            epochDay < SUPPORTED_EPOCH_DAYS.first -> FIRST
            epochDay > SUPPORTED_EPOCH_DAYS.last -> LAST
            else -> BikramSambatCalendar.bsFromEpochDay(epochDay).let { BsYearMonth(it.year, it.month) }
        }
    }
}

/** One day of a [BsMonthGrid]: the BS date, the AD date of the same day and its weekday. */
internal data class BsCalendarDay(
    val bs: BsDate,
    val ad: AdDate,
    /** Days since 1970-01-01 AD. */
    val epochDay: Long,
    /** 0 = Sunday (आइतबार) … 6 = Saturday (शनिबार). */
    val dayOfWeek: Int,
    val isToday: Boolean,
) {
    /** Saturday (शनिबार) or Sunday (आइतबार), Nepal's two-day weekend, drawn in red. */
    val isWeekend: Boolean
        get() = isWeekend(dayOfWeek)

    companion object {
        const val SUNDAY = 0
        const val SATURDAY = 6

        /** Saturday and Sunday, the weekly public holidays in Nepal. */
        fun isWeekend(dayOfWeek: Int): Boolean = dayOfWeek == SATURDAY || dayOfWeek == SUNDAY
    }
}

/**
 * A Sunday-first month grid: [leadingBlanks] empty cells, then every day of [yearMonth].
 */
internal data class BsMonthGrid(
    val yearMonth: BsYearMonth,
    val days: List<BsCalendarDay>,
) {
    /** Empty cells before the 1st, which is also the weekday of the 1st (Sunday = 0). */
    val leadingBlanks: Int
        get() = days.first().dayOfWeek

    /** Rows of seven cells; `null` marks a blank cell before the 1st or after the last day. */
    val weeks: List<List<BsCalendarDay?>> = buildList<BsCalendarDay?> {
        repeat(days.first().dayOfWeek) { add(null) }
        addAll(days)
        while (size % 7 != 0) add(null)
    }.chunked(7)

    companion object {
        /** Builds the grid for [yearMonth]; the day equal to [todayEpochDay] (if any) is marked today. */
        fun build(yearMonth: BsYearMonth, todayEpochDay: Long?): BsMonthGrid {
            val firstAd = BikramSambatCalendar.bsToAd(BsDate(yearMonth.year, yearMonth.month, 1))
            val firstEpochDay = BikramSambatCalendar.epochDayOf(firstAd)
            val length = BikramSambatCalendar.daysInMonth(yearMonth.year, yearMonth.month)
            val days = List(length) { index ->
                val epochDay = firstEpochDay + index
                val ad = if (index == 0) firstAd else BikramSambatCalendar.adFromEpochDay(epochDay)
                BsCalendarDay(
                    bs = BsDate(yearMonth.year, yearMonth.month, index + 1),
                    ad = ad,
                    epochDay = epochDay,
                    dayOfWeek = BikramSambatCalendar.dayOfWeek(ad),
                    isToday = epochDay == todayEpochDay,
                )
            }
            return BsMonthGrid(yearMonth, days)
        }
    }
}

/** Text shown by the month calendar. Weekday and month names come from the shared engine. */
internal object BsCalendarText {
    /** Sunday-first short weekday names for the grid header. */
    val WEEKDAY_SHORT_NEPALI: List<String> = listOf("आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि")

    private val AD_MONTH_SHORT = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    private val AD_MONTH_FULL = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /** `पुस २०८३` */
    fun monthTitleNepali(yearMonth: BsYearMonth): String =
        "${BikramSambatCalendar.MONTH_NAMES_NEPALI[yearMonth.month - 1]} " +
            DevanagariScript.toNepaliDigits(yearMonth.year.toString())

    /** `Poush 2083` */
    fun monthTitleEnglish(yearMonth: BsYearMonth): String =
        "${BikramSambatCalendar.MONTH_NAMES_ENGLISH[yearMonth.month - 1]} ${yearMonth.year}"

    /** The AD months a BS month spans: `Apr – May 2026` or `Dec 2026 – Jan 2027`. */
    fun adSpan(grid: BsMonthGrid): String {
        val first = grid.days.first().ad
        val last = grid.days.last().ad
        val firstMonth = AD_MONTH_SHORT[first.month - 1]
        val lastMonth = AD_MONTH_SHORT[last.month - 1]
        return when {
            first.year == last.year && first.month == last.month -> "$firstMonth ${first.year}"
            first.year == last.year -> "$firstMonth – $lastMonth ${last.year}"
            else -> "$firstMonth ${first.year} – $lastMonth ${last.year}"
        }
    }

    /** The BS day number in Nepali digits, e.g. `७`. */
    fun bsDayNumber(day: BsCalendarDay): String = DevanagariScript.toNepaliDigits(day.bs.day.toString())

    /** The AD day number; the 1st of the BS month and the 1st of each AD month also name the AD month. */
    fun adDayLabel(day: BsCalendarDay): String = if (day.bs.day == 1 || day.ad.day == 1) {
        "${AD_MONTH_SHORT[day.ad.month - 1]} ${day.ad.day}"
    } else {
        day.ad.day.toString()
    }

    /** `22 Dec 2026` */
    fun adShort(ad: AdDate): String = "${ad.day} ${AD_MONTH_SHORT[ad.month - 1]} ${ad.year}"

    /** `Tuesday, 22 December 2026` */
    fun adLong(ad: AdDate): String =
        "${BikramSambatCalendar.WEEKDAY_NAMES_ENGLISH[BikramSambatCalendar.dayOfWeek(ad)]}, " +
            "${ad.day} ${AD_MONTH_FULL[ad.month - 1]} ${ad.year}"

    /** What a screen reader says for a day: `मंगलबार, २०८३ पुस ७, Tuesday, 22 December 2026`. */
    fun accessibilityLabel(day: BsCalendarDay): String =
        "${BikramSambatCalendar.formatNepaliWithWeekday(day.bs)}, ${adLong(day.ad)}"
}

/** The formats the keyboard date tool can insert (the same ones the previous date cards offered). */
internal enum class BsDateInsertFormat(val label: String) {
    /** `२०८३ पुस ७` */
    NEPALI("नेपाली मिति"),

    /** `मंगलबार, २०८३ पुस ७` */
    NEPALI_WITH_WEEKDAY("बार सहित"),

    /** `२०८३/०९/०७` */
    NEPALI_NUMERIC("अङ्क (वि.सं.)"),

    /** `2083 Poush 7` */
    BS_ENGLISH("BS (English)"),

    /** `2083-09-07` */
    BS_ISO("BS (ISO)"),

    /** `2026-12-22` */
    AD_ISO("AD (ISO)");

    fun format(bs: BsDate, ad: AdDate): String = when (this) {
        NEPALI -> BikramSambatCalendar.formatNepali(bs)
        NEPALI_WITH_WEEKDAY -> BikramSambatCalendar.formatNepaliWithWeekday(bs)
        NEPALI_NUMERIC -> BikramSambatCalendar.formatNepaliNumeric(bs)
        BS_ENGLISH -> BikramSambatCalendar.formatEnglish(bs)
        BS_ISO -> bs.toString()
        AD_ISO -> ad.toString()
    }
}

/**
 * The days (since 1970-01-01 AD) the BS table covers. A day outside it, from a badly wrong device
 * clock, has no BS date to show.
 */
internal val SUPPORTED_EPOCH_DAYS: LongRange = BikramSambatCalendar.SUPPORTED_AD_RANGE.let { range ->
    BikramSambatCalendar.epochDayOf(range.start)..BikramSambatCalendar.epochDayOf(range.endInclusive)
}

/**
 * The selected day after the date changed from [previousToday] to [newToday] while the calendar was
 * open: a selection that was on today moves to the new today, a day the user picked stays. Both
 * todays are clamped to [SUPPORTED_EPOCH_DAYS], like the selection itself.
 */
internal fun followTodaySelection(selectedEpochDay: Long, previousToday: Long, newToday: Long): Long =
    if (selectedEpochDay == previousToday.coerceIn(SUPPORTED_EPOCH_DAYS)) {
        newToday.coerceIn(SUPPORTED_EPOCH_DAYS)
    } else {
        selectedEpochDay
    }

/** Today's date in the device time zone, as days since 1970-01-01 AD. */
internal fun currentLocalEpochDay(
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Long {
    val localMillis = nowMillis + timeZone.getOffset(nowMillis)
    return Math.floorDiv(localMillis, 86_400_000L)
}

/**
 * The first instant of the local day after [nowMillis], in epoch milliseconds: when the date changes.
 * Uses [java.time] so a daylight saving jump at midnight (where 00:00 does not exist) gives the first
 * real instant of the new day instead of a time that never happens.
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
