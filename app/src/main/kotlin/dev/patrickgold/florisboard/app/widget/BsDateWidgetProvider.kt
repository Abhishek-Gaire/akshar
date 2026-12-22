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
import dev.patrickgold.florisboard.ime.utilities.nextLocalMidnightMillis
import java.time.ZoneId
import java.util.TimeZone

/**
 * Home screen widget with today's Bikram Sambat date, the Nepali weekday and the AD date.
 *
 * It needs no permission:
 * - A non-waking, inexact alarm ([AlarmManager.setWindow] on [AlarmManager.RTC], so no exact-alarm
 *   permission) refreshes it in a short window just after local midnight. If the device is asleep
 *   then, the alarm fires as soon as it wakes, before anyone can look at the widget.
 * - Time and time zone changes refresh it at once (both broadcasts are allowed for manifest receivers).
 *   A time zone change uses the zone the broadcast names, in case this process has not switched yet.
 * - The system sends an update after a reboot or an app update, which schedules the alarm again, and
 *   `updatePeriodMillis` in the provider info is a slow backstop.
 *
 * Tapping the widget opens the in-app Nepali calendar (`ui://akshar/tools/calendar`).
 */
class BsDateWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MIDNIGHT_REFRESH, Intent.ACTION_TIME_CHANGED -> refreshAll(context, ZoneId.systemDefault())
            Intent.ACTION_TIMEZONE_CHANGED -> refreshAll(context, zoneOf(intent))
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

        /** `Intent.EXTRA_TIMEZONE`, public only from API 30; the broadcast carries it on older versions too. */
        private const val EXTRA_TIME_ZONE = "time-zone"

        private const val REQUEST_MIDNIGHT_REFRESH = 7601
        private const val REQUEST_OPEN_CALENDAR = 7602

        /** Start the window just after midnight so the new local day has surely begun. */
        private const val MIDNIGHT_DELAY_MILLIS = 1_000L

        /** Android 12+ stretches shorter windows to 10 minutes anyway, so ask for exactly that. */
        private const val MIDNIGHT_WINDOW_MILLIS = 10L * 60L * 1_000L

        /** The new zone a time zone broadcast names, or the process default if it names none we know. */
        private fun zoneOf(intent: Intent): ZoneId =
            intent.getStringExtra(EXTRA_TIME_ZONE)
                ?.let { id -> runCatching { ZoneId.of(id) }.getOrNull() }
                ?: ZoneId.systemDefault()

        private fun refreshAll(context: Context, zone: ZoneId) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, BsDateWidgetProvider::class.java))
            if (ids == null || ids.isEmpty()) {
                // No widget on any home screen (a time change can still reach this receiver).
                cancelMidnightRefresh(context)
                return
            }
            manager.updateAppWidget(ids, buildViews(context, zone))
            scheduleMidnightRefresh(context, zone)
        }

        private fun buildViews(context: Context, zone: ZoneId = ZoneId.systemDefault()): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.akshar_bs_date_widget)
            val today = currentLocalEpochDay(System.currentTimeMillis(), TimeZone.getTimeZone(zone))
            val content = BsDateWidgetContent.forEpochDay(today)
            if (content != null) {
                views.setViewVisibility(R.id.akshar_bs_widget_notice, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_day_frame, View.VISIBLE)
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
                views.setViewVisibility(R.id.akshar_bs_widget_month_year, View.VISIBLE)
                views.setTextViewText(R.id.akshar_bs_widget_weekday, content.weekday)
                views.setViewVisibility(R.id.akshar_bs_widget_weekday, View.VISIBLE)
                views.setTextViewText(R.id.akshar_bs_widget_ad, content.adDate)
                views.setViewVisibility(R.id.akshar_bs_widget_ad, View.VISIBLE)
                views.setContentDescription(android.R.id.background, content.contentDescription)
            } else {
                // The device clock is outside the BS table: say so instead of showing a wrong date. The
                // notice has its own two-line view, so the whole sentence fits.
                val message = context.getString(R.string.akshar__widget__bs_date__unsupported)
                views.setTextViewText(R.id.akshar_bs_widget_notice, message)
                views.setViewVisibility(R.id.akshar_bs_widget_notice, View.VISIBLE)
                views.setViewVisibility(R.id.akshar_bs_widget_day_frame, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_month_year, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_weekday, View.GONE)
                views.setViewVisibility(R.id.akshar_bs_widget_ad, View.GONE)
                views.setContentDescription(android.R.id.background, message)
            }
            views.setOnClickPendingIntent(android.R.id.background, openCalendarIntent(context))
            return views
        }

        /**
         * Opens the calendar in a fresh task. Navigation handles a deep link that has NEW_TASK without
         * CLEAR_TASK by finishing the activity and starting the whole task again, so ask for the clean
         * task up front: one launch, with the calendar on top of the app's home screen for Back.
         */
        private fun openCalendarIntent(context: Context): PendingIntent {
            val intent = Intent(context, FlorisAppActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse(CALENDAR_DEEP_LINK)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_CALENDAR,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        /** With [PendingIntent.FLAG_NO_CREATE] in [flags] this is `null` when no alarm intent exists. */
        private fun midnightRefreshIntent(context: Context, flags: Int): PendingIntent? {
            val intent = Intent(context, BsDateWidgetProvider::class.java).setAction(ACTION_MIDNIGHT_REFRESH)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_MIDNIGHT_REFRESH,
                intent,
                PendingIntent.FLAG_IMMUTABLE or flags,
            )
        }

        /** Replaces any earlier midnight alarm, since the pending intent is the same. */
        private fun scheduleMidnightRefresh(context: Context, zone: ZoneId = ZoneId.systemDefault()) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pendingIntent = midnightRefreshIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
            val windowStart = nextLocalMidnightMillis(System.currentTimeMillis(), zone) + MIDNIGHT_DELAY_MILLIS
            alarmManager.setWindow(
                AlarmManager.RTC,
                windowStart,
                MIDNIGHT_WINDOW_MILLIS,
                pendingIntent,
            )
        }

        /** Cancels the alarm without creating a pending intent just to cancel it. */
        private fun cancelMidnightRefresh(context: Context) {
            val pendingIntent = midnightRefreshIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
            context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
