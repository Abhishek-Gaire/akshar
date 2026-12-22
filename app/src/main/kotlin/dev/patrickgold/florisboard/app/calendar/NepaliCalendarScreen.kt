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

package dev.patrickgold.florisboard.app.calendar

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.clipboardManager
import dev.patrickgold.florisboard.ime.utilities.BsCalendarColors
import dev.patrickgold.florisboard.ime.utilities.BsCalendarText
import dev.patrickgold.florisboard.ime.utilities.BsDateInsertFormat
import dev.patrickgold.florisboard.ime.utilities.BsMonthCalendar
import dev.patrickgold.florisboard.ime.utilities.BsYearMonth
import dev.patrickgold.florisboard.ime.utilities.SUPPORTED_EPOCH_DAYS
import dev.patrickgold.florisboard.ime.utilities.followTodaySelection
import dev.patrickgold.florisboard.ime.utilities.formatDayOffsetBadge
import dev.patrickgold.florisboard.ime.utilities.rememberTodayEpochDay
import dev.patrickgold.florisboard.ime.utilities.saturdayRedFor
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import org.akshar.linguistics.BikramSambatCalendar
import org.florisboard.lib.compose.stringRes

private val BsYearMonthStateSaver = listSaver<MutableState<BsYearMonth>, Int>(
    save = { listOf(it.value.year, it.value.month) },
    restore = { mutableStateOf(BsYearMonth(it[0], it[1])) },
)

/**
 * In-app Nepali calendar (नेपाली पात्रो): the same Bikram Sambat month view as the keyboard date tool,
 * plus the selected day in every date format with copy buttons. Everything is computed on the device.
 */
@Composable
fun NepaliCalendarScreen() = FlorisScreen {
    title = stringRes(R.string.akshar__calendar__title)

    val context = LocalContext.current
    val clipboardManager by context.clipboardManager()

    content {
        val todayEpochDay = rememberTodayEpochDay()
        var visibleMonth by rememberSaveable(saver = BsYearMonthStateSaver) {
            mutableStateOf(BsYearMonth.containing(todayEpochDay))
        }
        // Clamped so a device clock outside the BS table still selects a day that can be shown.
        var selectedEpochDay by rememberSaveable { mutableLongStateOf(todayEpochDay.coerceIn(SUPPORTED_EPOCH_DAYS)) }
        // The today the month and selection were last moved for. Saved with them, so a screen restored
        // on a later day also moves on.
        var shownToday by rememberSaveable { mutableLongStateOf(todayEpochDay) }
        LaunchedEffect(todayEpochDay) {
            if (todayEpochDay != shownToday) {
                visibleMonth = visibleMonth.followToday(shownToday, todayEpochDay)
                selectedEpochDay = followTodaySelection(selectedEpochDay, shownToday, todayEpochDay)
                shownToday = todayEpochDay
            }
        }
        val colorScheme = MaterialTheme.colorScheme
        val cardColor = colorScheme.surfaceContainerLow
        val calendarColors = BsCalendarColors(
            content = colorScheme.onSurface,
            muted = colorScheme.onSurfaceVariant,
            accent = colorScheme.primary,
            onAccent = colorScheme.onPrimary,
            saturday = saturdayRedFor(cardColor),
            controlBackground = colorScheme.secondaryContainer,
        )
        val copiedMessage = stringRes(R.string.akshar__calendar__copied)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
            ) {
                BsMonthCalendar(
                    yearMonth = visibleMonth,
                    todayEpochDay = todayEpochDay,
                    selectedEpochDay = selectedEpochDay,
                    colors = calendarColors,
                    onYearMonthChange = { visibleMonth = it },
                    onDayClick = { day -> selectedEpochDay = day.epochDay },
                    onTodayClick = {
                        visibleMonth = BsYearMonth.containing(todayEpochDay)
                        selectedEpochDay = todayEpochDay.coerceIn(SUPPORTED_EPOCH_DAYS)
                    },
                    dayClickLabel = stringRes(R.string.akshar__calendar__select_action),
                    cellHeight = 54.dp,
                    compact = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }

            SelectedDayCard(
                epochDay = selectedEpochDay,
                todayEpochDay = todayEpochDay.takeIf { it in SUPPORTED_EPOCH_DAYS },
                cardColor = cardColor,
                onCopy = { text ->
                    runCatching { clipboardManager.addNewPlaintext(text) }.onSuccess {
                        Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                    }
                },
            )

            Text(
                text = stringRes(R.string.akshar__calendar__footnote),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** @param todayEpochDay `null` when the device clock is outside the BS table: no "today" badge then. */
@Composable
private fun SelectedDayCard(
    epochDay: Long,
    todayEpochDay: Long?,
    cardColor: Color,
    onCopy: (String) -> Unit,
) {
    val bs = remember(epochDay) { runCatching { BikramSambatCalendar.bsFromEpochDay(epochDay) }.getOrNull() }
    val ad = remember(epochDay) { BikramSambatCalendar.adFromEpochDay(epochDay) }
    val colorScheme = MaterialTheme.colorScheme
    if (bs == null) return

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (todayEpochDay != null) {
                Text(
                    text = formatDayOffsetBadge((epochDay - todayEpochDay).toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.primary,
                )
            }
            Text(
                text = BikramSambatCalendar.formatNepaliWithWeekday(bs),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
            )
            Text(
                text = BsCalendarText.adLong(ad),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = colorScheme.outlineVariant,
            )
            for (format in BsDateInsertFormat.entries) {
                val value = format.format(bs, ad)
                val copyDescription = stringRes(R.string.akshar__calendar__copy, "format" to format.label)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = format.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { onCopy(value) }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = copyDescription,
                        )
                    }
                }
            }
        }
    }
}
