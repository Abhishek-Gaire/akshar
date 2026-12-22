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

package org.akshar.linguistics

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Validates the Rajpatra-sourced public holiday data under `data/holidays/`:
 * every date agrees with [BikramSambatCalendar], no entry is duplicated, and
 * every entry is traceable to its official source.
 */
class HolidayDataTest {

    private val calendar = BikramSambatCalendar
    private val json = Json

    private val dataDir: File by lazy {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "data/holidays")
            if (candidate.isDirectory) return@lazy candidate
            dir = dir.parentFile
        }
        fail("Could not locate data/holidays from ${System.getProperty("user.dir")}")
    }

    private val yearFiles: List<File> by lazy {
        dataDir.listFiles { file -> file.isFile && file.name.matches(Regex("""holidays_\d{4}\.json""")) }
            ?.sortedBy { it.name }
            ?: fail("No holiday JSON files in $dataDir")
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

    private fun load(file: File): JsonObject =
        json.parseToJsonElement(file.readText(Charsets.UTF_8)) as? JsonObject
            ?: fail("${file.name} is not a JSON object")

    private fun JsonObject.holidays(): List<JsonObject> =
        (this["holidays"] as? JsonArray)?.map { it as? JsonObject ?: fail("holiday entry is not an object") }
            ?: fail("missing holidays array")

    private fun JsonObject.cancellations(): List<JsonObject> =
        (this["cancellations"] as? JsonArray)?.map { it as? JsonObject ?: fail("cancellation entry is not an object") }
            ?: emptyList()

    private fun JsonObject.source(): JsonObject? = this["source"] as? JsonObject

    private fun requireSource(
        owner: JsonObject,
        label: String,
        requireGazette: Boolean = true,
        requireNotice: Boolean = false,
    ) {
        val source = owner.source() ?: fail("$label has no source")
        if (requireGazette) assertNotNull(source.string("gazette"), "$label source.gazette")
        if (requireNotice) assertNotNull(source.string("notice"), "$label source.notice")
        assertTrue(
            source.string("page_url").orEmpty().startsWith("https://www.moha.gov.np/"),
            "$label source.page_url must point at moha.gov.np",
        )
        assertTrue(
            source.string("pdf_url").orEmpty().startsWith("https://www.moha.gov.np/"),
            "$label source.pdf_url must point at moha.gov.np",
        )
    }

    /** Nepali weekday index (Sunday = 0), accepting the spelling variants used in the data. */
    private fun weekdayIndex(name: String): Int = when (name) {
        "आइतबार" -> 0
        "सोमबार" -> 1
        "मंगलबार", "मङ्गलबार" -> 2
        "बुधबार" -> 3
        "बिहीबार", "बिहिबार" -> 4
        "शुक्रबार" -> 5
        "शनिबार" -> 6
        else -> fail("Unknown Nepali weekday '$name'")
    }

    private fun parseBs(value: String): BsDate {
        val parts = value.split("-").map { it.toIntOrNull() ?: fail("Invalid BS date '$value'") }
        assertEquals(3, parts.size, "Invalid BS date '$value'")
        return BsDate(parts[0], parts[1], parts[2])
    }

    @Test
    fun everyYearHasItsGazetteReferenceAndOfficialLink() {
        val years = yearFiles.map { file ->
            val year = load(file)
            val gazette = year["gazette"] as? JsonObject ?: fail("${file.name}: missing gazette block")
            val reference = gazette.string("reference") ?: fail("${file.name}: missing gazette reference")
            assertTrue(reference.contains("राजपत्र"), "${file.name}: reference should name the Rajpatra")
            assertNotNull(gazette.string("gazette_date_bs"), "${file.name}: gazette_date_bs")
            assertTrue(
                gazette.string("page_url").orEmpty().startsWith("https://www.moha.gov.np/"),
                "${file.name}: gazette page_url must point at moha.gov.np",
            )
            assertTrue(
                gazette.string("pdf_url").orEmpty().startsWith("https://www.moha.gov.np/"),
                "${file.name}: gazette pdf_url must point at moha.gov.np",
            )
            year.int("barsha") ?: fail("${file.name}: missing barsha")
        }
        assertEquals(listOf(2080, 2081, 2082, 2083), years)
        // The 2082 Rajpatra reference must not be missing.
        assertTrue(
            load(yearFiles.first { it.name.contains("2082") })["gazette"].toString().contains("खण्ड ७४"),
            "2082 gazette reference missing",
        )
    }

    @Test
    fun everyEntryCarriesItsSource() {
        for (file in yearFiles) {
            val year = load(file)
            val entries = year.holidays()
            assertTrue(entries.isNotEmpty(), "${file.name}: no holiday entries")
            for (entry in entries) {
                val name = entry.string("name") ?: fail("${file.name}: holiday entry without name")
                requireSource(entry, "${file.name}: '$name'")
                (entry["cancelled"] as? JsonObject)?.let { cancelled ->
                    requireSource(cancelled, "${file.name}: cancelled '$name'", requireGazette = false, requireNotice = true)
                }
            }
            for (cancellation in year.cancellations()) {
                val name = cancellation.string("name") ?: fail("${file.name}: cancellation without name")
                requireSource(cancellation, "${file.name}: cancellation '$name'", requireGazette = false, requireNotice = true)
            }
        }
    }

    @Test
    fun everyDatedEntryMatchesAksharCalendar() {
        var checked = 0
        for (file in yearFiles) {
            for (entry in load(file).holidays()) {
                val name = entry.string("name")
                val dateBs = entry.string("date_bs") ?: continue
                val bs = parseBs(dateBs)
                val weekday = entry.string("weekday") ?: fail("${file.name}: '$name' is dated but has no weekday")
                assertEquals(weekdayIndex(weekday), calendar.dayOfWeek(bs), "${file.name}: '$name' weekday for $bs")
                assertEquals(calendar.bsToAd(bs).toString(), entry.string("date_ad"), "${file.name}: '$name' AD date for $bs")
                entry.string("end_date_bs")?.let { endBs ->
                    val end = parseBs(endBs)
                    assertTrue(end >= bs, "${file.name}: '$name' ends before it starts ($bs..$end)")
                    assertEquals(calendar.bsToAd(end).toString(), entry.string("end_date_ad"), "${file.name}: '$name' end AD date")
                }
                checked++
            }
        }
        assertTrue(checked >= 159, "expected at least 159 dated entries, checked $checked")
    }

    @Test
    fun noDuplicateEntries() {
        for (file in yearFiles) {
            val entries = load(file).holidays()
            // The gazette can list the same festival twice for different populations
            // (e.g. Gai Jatra: nationwide Newars vs Kathmandu Valley only), and several
            // festivals can share a date. What must never repeat is an entry with the
            // same date, name, type and scope.
            entries.groupBy { "${it.string("date_bs")}|${it.string("name")}" }
                .forEach { (key, group) ->
                    val distinct = group.map { "${it.string("type")}|${it.string("scope")}" }.toSet()
                    assertEquals(group.size, distinct.size, "${file.name}: duplicate entry $key")
                }
        }
    }

    @Test
    fun combinedFileMatchesPerYearFiles() {
        val combined = json.parseToJsonElement(File(dataDir, "holidays_all.json").readText(Charsets.UTF_8)) as? JsonArray
            ?: fail("holidays_all.json must be an array")
        val perYear = yearFiles.map { load(it) }
        assertEquals(perYear.size, combined.size, "holidays_all.json should hold every year file")
        perYear.forEachIndexed { index, year ->
            assertEquals(year, combined[index], "holidays_all.json[$index] differs from ${yearFiles[index].name}")
        }
    }
}
