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

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisAppActivity
import dev.patrickgold.florisboard.ime.utilities.currentLocalEpochDay

/**
 * Home screen widget with today's Bikram Sambat date, the Nepali weekday and the AD date.
 *
 * It needs no permission:
 * - A non-waking, inexact alarm ([AlarmManager.setWindow] on [AlarmManager.RTC], so no exact-alarm
 *   permission) refreshes it in a short window just after local midnight. If the device is asleep
 *   then, the alarm fires as soon as it wakes, before anyone can look at the widget.
 * - Time and time zone changes refresh it at once (both broadcasts are allowed for manifest receivers).
 * - The system sends an update after a reboot or an app update, which schedules the alarm again, and
 *   `updatePeriodMillis` in the provider info is a slow backstop.
 *
 * Tapping the widget opens the in-app Nepali calendar (`ui://akshar/tools/calendar`).
 */
class BsDateWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MIDNIGHT_REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                refreshAll(context)
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetManager.updateAppWidget(appWidgetIds, buildViews(context))
        scheduleMidnightRefresh(context)
    }

    override fun onEnabled(context: Context) {
        scheduleMidnightRefresh(context)
    }

    override fun onDisabled(context: Context) {
        cancelMidnightRefresh(context)
    }

    companion object {
        /** Our own explicit broadcast for the midnight alarm; no intent filter is needed for it. */
        private const val ACTION_MIDNIGHT_REFRESH =
            "dev.patrickgold.florisboard.app.widget.action.BS_DATE_MIDNIGHT_REFRESH"

        private const val CALENDAR_DEEP_LINK = "ui://akshar/tools/calendar"

        private const val REQUEST_MIDNIGHT_REFRESH = 7601
        private const val REQUEST_OPEN_CALENDAR = 7602

        /** Start the window just after midnight so the new local day has surely begun. */
        private const val MIDNIGHT_DELAY_MILLIS = 1_000L

        /** Android 12+ stretches shorter windows to 10 minutes anyway, so ask for exactly that. */
        private const val MIDNIGHT_WINDOW_MILLIS = 10L * 60L * 1_000L

        private fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, BsDateWidgetProvider::class.java))
            if (ids == null || ids.isEmpty()) {
                // No widget on any home screen (a time change can still reach this receiver).
                cancelMidnightRefresh(context)
                return
            }
            manager.updateAppWidget(ids, buildViews(context))
            scheduleMidnightRefresh(context)
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.akshar_bs_date_widget)
            val content = BsDateWidgetContent.forEpochDay(currentLocalEpochDay())
            if (content != null) {
                views.setTextViewText(R.id.akshar_bs_widget_day, content.dayNumber)
                views.setTextViewText(R.id.akshar_bs_widget_day_saturday, content.dayNumber)
                views.setViewVisibility(
                    R.id.akshar_bs_widget_day,
                    if (content.isSaturday) View.GONE else View.VISIBLE,
                )
                views.setViewVisibility(
                    R.id.akshar_bs_widget_day_saturday,
                    if (content.isSaturday) View.VISIBLE else View.GONE,
                )
                views.setTextViewText(R.id.akshar_bs_widget_month_year, content.monthYear)
                views.setTextViewText(R.id.akshar_bs_widget_weekday, content.weekday)
                views.setViewVisibility(R.id.akshar_bs_widget_weekday, View.VISIBLE)
                views.setTextViewText(R.id.akshar_bs_widget_ad, content.adDate)
                views.setViewVisibility(R.id.akshar_bs_widget_ad, View.VISIBLE)
                views.setContentDescription(android.R.id.background, content.contentDescription)
            } else {
                // The device clock is outside the BS table: say so instead of showing a wrong date.
                val message = context.getString(R.string.akshar__widget__bs_date__unsupported)
                views.setViewVisibility(R.id.akshar_bs_widget_day, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_day_saturday, View.GONE)
                views.setTextViewText(R.id.akshar_bs_widget_month_year, message)
                views.setViewVisibility(R.id.akshar_bs_widget_weekday, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_ad, View.GONE)
                views.setContentDescription(android.R.id.background, message)
            }
            views.setOnClickPendingIntent(android.R.id.background, openCalendarIntent(context))
            return views
        }

        /** The same deep link launch as `FlorisImeService.launchSettings`, which the keyboard already uses. */
        private fun openCalendarIntent(context: Context): PendingIntent {
            val intent = Intent(context, FlorisAppActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse(CALENDAR_DEEP_LINK)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_CALENDAR,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private fun midnightRefreshIntent(context: Context): PendingIntent {
            val intent = Intent(context, BsDateWidgetProvider::class.java).setAction(ACTION_MIDNIGHT_REFRESH)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_MIDNIGHT_REFRESH,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        /** Replaces any earlier midnight alarm, since the pending intent is the same. */
        private fun scheduleMidnightRefresh(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val windowStart = nextLocalMidnightMillis(System.currentTimeMillis()) + MIDNIGHT_DELAY_MILLIS
            alarmManager.setWindow(
                AlarmManager.RTC,
                windowStart,
                MIDNIGHT_WINDOW_MILLIS,
                midnightRefreshIntent(context),
            )
        }

        private fun cancelMidnightRefresh(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.cancel(midnightRefreshIntent(context))
        }
    }
}
