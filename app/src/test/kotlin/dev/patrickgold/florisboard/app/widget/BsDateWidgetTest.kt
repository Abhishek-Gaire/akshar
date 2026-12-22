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

import dev.patrickgold.florisboard.ime.utilities.currentLocalEpochDay
import dev.patrickgold.florisboard.ime.utilities.nextLocalMidnightMillis
import org.akshar.linguistics.AdDate
import org.akshar.linguistics.BikramSambatCalendar
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BsDateWidgetTest {

    private val kathmandu: ZoneId = ZoneId.of("Asia/Kathmandu")

    private fun epochDay(year: Int, month: Int, day: Int): Long =
        BikramSambatCalendar.epochDayOf(AdDate(year, month, day))

    private fun millis(zone: ZoneId, year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `shows the BS date, the Nepali weekday and the AD date for 22 December 2026`() {
        val content = assertNotNull(BsDateWidgetContent.forEpochDay(epochDay(2026, 12, 22)))

        assertEquals("७", content.dayNumber)
        assertEquals("पुस २०८३", content.monthYear)
        assertEquals("मंगलबार", content.weekday)
        assertEquals("22 Dec 2026", content.adDate)
        assertFalse(content.isWeekend)
        assertEquals("मंगलबार, २०८३ पुस ७, Tuesday, 22 December 2026", content.contentDescription)
    }

    @Test
    fun `Saturday and Sunday are flagged so the day number is drawn in red`() {
        // 2072 Baisakh 12 BS = Saturday 25 April 2015 AD.
        val content = assertNotNull(BsDateWidgetContent.forEpochDay(epochDay(2015, 4, 25)))

        assertTrue(content.isWeekend)
        assertEquals("शनिबार", content.weekday)
        assertEquals("१२", content.dayNumber)
        assertEquals("बैशाख २०७२", content.monthYear)
        assertEquals("25 Apr 2015", content.adDate)

        // 2072 Baisakh 13 BS = Sunday 26 April 2015 AD.
        val sunday = assertNotNull(BsDateWidgetContent.forEpochDay(epochDay(2015, 4, 26)))
        assertTrue(sunday.isWeekend)
        assertEquals("आइतबार", sunday.weekday)
        assertEquals("१३", sunday.dayNumber)
    }

    @Test
    fun `a device clock outside the BS table shows no date instead of a wrong one`() {
        val supported = BikramSambatCalendar.SUPPORTED_AD_RANGE
        val first = BikramSambatCalendar.epochDayOf(supported.start)
        val last = BikramSambatCalendar.epochDayOf(supported.endInclusive)

        assertNotNull(BsDateWidgetContent.forEpochDay(first))
        assertNotNull(BsDateWidgetContent.forEpochDay(last))
        assertNull(BsDateWidgetContent.forEpochDay(first - 1))
        assertNull(BsDateWidgetContent.forEpochDay(last + 1))
    }

    @Test
    fun `next local midnight in Nepal is 18 15 UTC`() {
        val now = millis(kathmandu, 2026, 12, 22, 10, 0)
        val next = nextLocalMidnightMillis(now, kathmandu)

        assertEquals(Instant.parse("2026-12-22T18:15:00Z").toEpochMilli(), next)
        assertEquals(millis(kathmandu, 2026, 12, 23, 0, 0), next)
    }

    @Test
    fun `at exactly midnight the next refresh is the following midnight`() {
        val midnight = millis(kathmandu, 2026, 12, 23, 0, 0)

        assertEquals(millis(kathmandu, 2026, 12, 24, 0, 0), nextLocalMidnightMillis(midnight, kathmandu))
    }

    @Test
    fun `a daylight saving jump at midnight gives the first real instant of the new day`() {
        // Sao Paulo skipped from 00:00 to 01:00 on 4 November 2018, so that day began at 01:00 (-02:00).
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val now = millis(saoPaulo, 2018, 11, 3, 12, 0)

        assertEquals(Instant.parse("2018-11-04T03:00:00Z").toEpochMilli(), nextLocalMidnightMillis(now, saoPaulo))
    }

    @Test
    fun `the midnight refresh lands on the new BS day`() {
        val lateEvening = millis(kathmandu, 2026, 12, 22, 23, 59)
        val refreshAt = nextLocalMidnightMillis(lateEvening, kathmandu) + 1_000L
        val timeZone = TimeZone.getTimeZone("Asia/Kathmandu")

        val before = assertNotNull(BsDateWidgetContent.forEpochDay(currentLocalEpochDay(lateEvening, timeZone)))
        val after = assertNotNull(BsDateWidgetContent.forEpochDay(currentLocalEpochDay(refreshAt, timeZone)))

        assertEquals("७", before.dayNumber)
        assertEquals("८", after.dayNumber)
        assertEquals("बुधबार", after.weekday)
        assertEquals("23 Dec 2026", after.adDate)
    }

    @Test
    fun `the out-of-range notice has its own two-line view, hidden until needed`() {
        val layout = parse(File(appDir(), "src/main/res/layout/akshar_bs_date_widget.xml"))
        val byId = layout.elements("*").associateBy { it.getAttribute("android:id") }

        val notice = assertNotNull(byId["@+id/akshar_bs_widget_notice"])
        assertEquals("2", notice.getAttribute("android:maxLines"))
        assertEquals("gone", notice.getAttribute("android:visibility"))
        for (name in listOf("day_frame", "day", "day_weekend", "month_year", "weekday", "ad")) {
            assertNotNull(byId["@+id/akshar_bs_widget_$name"], "Missing widget view akshar_bs_widget_$name")
        }
    }

    @Test
    fun `the widget adds no permission and its receiver is not exported`() {
        val manifest = parse(File(appDir(), "src/main/AndroidManifest.xml"))
        val permissions = manifest.elements("uses-permission").map { it.getAttribute("android:name") }.toSet()
        assertEquals(setOf("android.permission.VIBRATE", "android.permission.POST_NOTIFICATIONS"), permissions)

        val receiver = manifest.elements("receiver").single {
            it.getAttribute("android:name") == "dev.patrickgold.florisboard.app.widget.BsDateWidgetProvider"
        }
        assertEquals("false", receiver.getAttribute("android:exported"))
        assertEquals("@string/akshar__widget__bs_date__label", receiver.getAttribute("android:label"))
        val actions = receiver.elements("action").map { it.getAttribute("android:name") }.toSet()
        assertEquals(
            setOf(
                "android.appwidget.action.APPWIDGET_UPDATE",
                "android.intent.action.TIME_SET",
                "android.intent.action.TIMEZONE_CHANGED",
            ),
            actions,
        )
        val metaData = receiver.elements("meta-data").single()
        assertEquals("android.appwidget.provider", metaData.getAttribute("android:name"))
        assertEquals("@xml/akshar_bs_date_widget_info", metaData.getAttribute("android:resource"))
    }

    @Test
    fun `the provider info uses the widget layouts and only a slow periodic backstop`() {
        val info = parse(File(appDir(), "src/main/res/xml/akshar_bs_date_widget_info.xml")).documentElement

        assertEquals("appwidget-provider", info.tagName)
        assertEquals("@layout/akshar_bs_date_widget", info.getAttribute("android:initialLayout"))
        assertEquals("@layout/akshar_bs_date_widget_preview", info.getAttribute("android:previewLayout"))
        assertEquals("@string/akshar__widget__bs_date__description", info.getAttribute("android:description"))
        assertEquals("home_screen", info.getAttribute("android:widgetCategory"))
        // The midnight alarm keeps the date current; the periodic update must stay at 30 minutes or more.
        assertTrue(info.getAttribute("android:updatePeriodMillis").toLong() >= 30L * 60L * 1_000L)
        for (layout in listOf("akshar_bs_date_widget.xml", "akshar_bs_date_widget_preview.xml")) {
            assertTrue(File(appDir(), "src/main/res/layout/$layout").isFile, "Missing layout $layout")
        }
    }

    @Test
    fun `widget strings exist in English and Nepali without em dashes`() {
        val en = parseStrings(File(appDir(), "src/main/res/values/strings.xml"))
        val ne = parseStrings(File(appDir(), "src/main/res/values-ne/strings.xml"))
        val names = listOf(
            "akshar__widget__bs_date__label",
            "akshar__widget__bs_date__description",
            "akshar__widget__bs_date__unsupported",
        )
        for (name in names) {
            for ((locale, strings) in listOf("default" to en, "Nepali" to ne)) {
                val value = assertNotNull(strings[name], "Missing $locale string '$name'")
                assertTrue(value.isNotBlank(), "Blank $locale string '$name'")
                assertFalse(value.contains('\u2014'), "$locale string '$name' must not contain an em dash")
            }
        }
    }

    private fun appDir(): File = listOf(File("."), File("app")).firstOrNull {
        File(it, "src/main/AndroidManifest.xml").isFile
    } ?: error("Could not locate app module directory from ${File(".").absolutePath}")

    private fun parse(file: File): Document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)

    private fun Document.elements(tag: String): List<Element> = documentElement.elements(tag)

    private fun Element.elements(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
    }

    private fun parseStrings(file: File): Map<String, String> = buildMap {
        for (element in parse(file).elements("string")) {
            put(element.getAttribute("name"), element.textContent.orEmpty())
        }
    }
}
