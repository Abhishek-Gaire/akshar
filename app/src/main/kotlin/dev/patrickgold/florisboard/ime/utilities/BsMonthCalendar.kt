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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.R
import kotlinx.coroutines.delay
import org.akshar.linguistics.BikramSambatCalendar
import org.florisboard.lib.compose.DisposableLifecycleEffect
import org.florisboard.lib.compose.stringRes

/** Colours for [BsMonthCalendar]: the keyboard passes its theme palette, the app its Material colours. */
@Immutable
internal data class BsCalendarColors(
    /** Day numbers and the month title. */
    val content: Color,
    /** AD dates, the subtitle and weekday names. */
    val muted: Color,
    /** Today's background, the selected day's outline and the Today button. */
    val accent: Color,
    /** Text drawn on [accent]. */
    val onAccent: Color,
    /** Weekend days, Saturday (शनिबार) and Sunday (आइतबार), Nepal's weekly holidays. */
    val weekend: Color,
    /** Background of the previous / next month buttons. */
    val controlBackground: Color,
)

/** A red for weekend days that stays readable on both light and dark backgrounds. */
internal fun weekendRedFor(background: Color): Color =
    if (background.luminance() < 0.5f) Color(0xFFFF8A80) else Color(0xFFC62828)

/** Read the date this long after midnight, so the new local day has surely begun. */
private const val AFTER_MIDNIGHT_MILLIS = 1_000L

/**
 * Today's date (days since 1970-01-01 AD) that stays current while a calendar is open: it is read
 * again whenever the screen or the keyboard comes back (ON_RESUME, which also covers a device that
 * slept past midnight) and just after each local midnight while it stays on screen.
 */
@Composable
internal fun rememberTodayEpochDay(): Long {
    var today by remember { mutableLongStateOf(currentLocalEpochDay()) }
    DisposableLifecycleEffect(
        onResume = { today = currentLocalEpochDay() },
        onPause = { },
    )
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            delay(nextLocalMidnightMillis(now) - now + AFTER_MIDNIGHT_MILLIS)
            today = currentLocalEpochDay()
        }
    }
    return today
}

/**
 * Bikram Sambat month view: a Sunday-first grid where each day shows its BS date (Nepali digits) and
 * the AD date of the same day. Today is filled with [BsCalendarColors.accent], the selected day is
 * outlined and weekends (Saturday and Sunday) are red. Used by the keyboard date tool (tap inserts the date) and by the
 * in-app Nepali calendar screen (tap shows the date's details).
 *
 * Rows grow taller than [cellHeight] when the system font size needs it, so no date is clipped.
 *
 * @param onTodayClick what the Today button does; by default it shows today's month.
 * @param compact smaller text for the keyboard panel; the app screen uses `false`.
 */
@Composable
internal fun BsMonthCalendar(
    yearMonth: BsYearMonth,
    todayEpochDay: Long,
    selectedEpochDay: Long?,
    colors: BsCalendarColors,
    onYearMonthChange: (BsYearMonth) -> Unit,
    onDayClick: (BsCalendarDay) -> Unit,
    modifier: Modifier = Modifier,
    onTodayClick: (() -> Unit)? = null,
    dayClickLabel: String? = null,
    cellHeight: Dp = 40.dp,
    compact: Boolean = true,
) {
    val grid = remember(yearMonth, todayEpochDay) { BsMonthGrid.build(yearMonth, todayEpochDay) }
    val todayMonth = remember(todayEpochDay) { BsYearMonth.containing(todayEpochDay) }
    val previousMonth = yearMonth.previous()
    val nextMonth = yearMonth.next()
    val todayLabel = stringRes(R.string.akshar__calendar__today)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonthArrowButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                description = stringRes(R.string.akshar__calendar__previous_month),
                enabled = previousMonth != null,
                colors = colors,
                size = if (compact) 32.dp else 40.dp,
                onClick = { previousMonth?.let(onYearMonthChange) },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .semantics(mergeDescendants = true) { heading() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = BsCalendarText.monthTitleNepali(yearMonth),
                    color = colors.content,
                    fontSize = if (compact) 16.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${BsCalendarText.monthTitleEnglish(yearMonth)} · ${BsCalendarText.adSpan(grid)}",
                    color = colors.muted,
                    fontSize = if (compact) 11.sp else 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (yearMonth != todayMonth) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(role = Role.Button) {
                            if (onTodayClick != null) onTodayClick() else onYearMonthChange(todayMonth)
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = todayLabel,
                        color = colors.onAccent,
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            MonthArrowButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                description = stringRes(R.string.akshar__calendar__next_month),
                enabled = nextMonth != null,
                colors = colors,
                size = if (compact) 32.dp else 40.dp,
                onClick = { nextMonth?.let(onYearMonthChange) },
            )
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            for (dayOfWeek in 0..6) {
                Text(
                    text = BsCalendarText.WEEKDAY_SHORT_NEPALI[dayOfWeek],
                    color = if (BsCalendarDay.isWeekend(dayOfWeek)) colors.weekend else colors.muted,
                    fontSize = if (compact) 11.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp)
                        .semantics {
                            contentDescription = BikramSambatCalendar.WEEKDAY_NAMES_NEPALI[dayOfWeek]
                        },
                )
            }
        }

        for (week in grid.weeks) {
            // Every cell of a week is as tall as the tallest one (large font sizes wrap the AD date).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                for (day in week) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = cellHeight),
                    ) {
                        if (day != null) {
                            BsCalendarDayCell(
                                day = day,
                                isSelected = day.epochDay == selectedEpochDay,
                                colors = colors,
                                todayLabel = todayLabel,
                                clickLabel = dayClickLabel,
                                compact = compact,
                                onClick = { onDayClick(day) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BsCalendarDayCell(
    day: BsCalendarDay,
    isSelected: Boolean,
    colors: BsCalendarColors,
    todayLabel: String,
    clickLabel: String?,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val bsColor = when {
        day.isToday -> colors.onAccent
        day.isWeekend -> colors.weekend
        else -> colors.content
    }
    val adColor = when {
        day.isToday -> colors.onAccent.copy(alpha = 0.85f)
        day.isWeekend -> colors.weekend.copy(alpha = 0.8f)
        else -> colors.muted
    }
    val description = remember(day, todayLabel) {
        val label = BsCalendarText.accessibilityLabel(day)
        if (day.isToday) "$label, $todayLabel" else label
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(shape)
            .background(if (day.isToday) colors.accent else Color.Transparent)
            .then(
                if (isSelected && !day.isToday) {
                    Modifier.border(1.5.dp, colors.accent, shape)
                } else {
                    Modifier
                },
            )
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                selected = isSelected
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = BsCalendarText.bsDayNumber(day),
            color = bsColor,
            fontSize = if (compact) 15.sp else 19.sp,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Text(
            text = BsCalendarText.adDayLabel(day),
            color = adColor,
            fontSize = if (compact) 9.sp else 11.sp,
            textAlign = TextAlign.Center,
            // "Dec 16" wraps onto a second line rather than being cut to "Dec 1".
            maxLines = 2,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

@Composable
private fun MonthArrowButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    colors: BsCalendarColors,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.controlBackground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.content else colors.muted.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp),
        )
    }
}
