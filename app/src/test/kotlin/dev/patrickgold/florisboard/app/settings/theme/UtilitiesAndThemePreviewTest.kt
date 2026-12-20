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

package dev.patrickgold.florisboard.app.settings.theme

import dev.patrickgold.florisboard.ime.theme.ThemeExtensionComponentImpl
import dev.patrickgold.florisboard.ime.utilities.formatDayOffsetBadge
import dev.patrickgold.florisboard.ime.utilities.snippetCategoryLabels
import org.akshar.linguistics.NepaliSnippets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UtilitiesAndThemePreviewTest {

    @Test
    fun `formatDayOffsetBadge returns clear bilingual labels for today yesterday tomorrow and multi-day offsets`() {
        assertEquals("आज · Today", formatDayOffsetBadge(0))
        assertEquals("हिजो · Yesterday", formatDayOffsetBadge(-1))
        assertEquals("भोलि · Tomorrow", formatDayOffsetBadge(1))
        assertEquals("+३ दिन · +3d", formatDayOffsetBadge(3))
        assertEquals("-२ दिन · -2d", formatDayOffsetBadge(-2))
    }

    @Test
    fun `every NepaliSnippets category has non-blank Nepali and English labels and logical formal letter ordering`() {
        for (cat in NepaliSnippets.Category.entries) {
            val (neLabel, enLabel) = snippetCategoryLabels(cat)
            assertTrue(neLabel.isNotBlank(), "Missing Nepali label for $cat")
            assertTrue(enLabel.isNotBlank(), "Missing English label for $cat")
        }
        val formalTexts = NepaliSnippets.byCategory(NepaliSnippets.Category.FORMAL_LETTER).map { it.text }
        assertTrue(formalTexts.indexOf("मिति:") < formalTexts.indexOf("विषय:"))
        assertTrue(formalTexts.indexOf("विषय:") < formalTexts.indexOf("महोदय,"))
        assertTrue(formalTexts.indexOf("महोदय,") < formalTexts.indexOf("भवदीय"))
        assertTrue(formalTexts.indexOf("भवदीय") < formalTexts.indexOf("दस्तखत:"))
    }

    @Test
    fun `sortThemeConfigsForDisplay prioritizes Akshar built-in themes and respects preferred polarity`() {
        val configs = listOf(
            ThemeExtensionComponentImpl(id = "floris_day", label = "Floris Day", authors = listOf("a"), isNightTheme = false),
            ThemeExtensionComponentImpl(id = "floris_night", label = "Floris Night", authors = listOf("a"), isNightTheme = true),
            ThemeExtensionComponentImpl(id = "akshar_himalayan_night", label = "Akshar Himalayan (Night)", authors = listOf("a"), isNightTheme = true),
            ThemeExtensionComponentImpl(id = "akshar_parchment_day", label = "Akshar Parchment (Day)", authors = listOf("a"), isNightTheme = false),
        )

        val dayPreferred = sortThemeConfigsForDisplay(configs, preferNight = false).map { it.id }
        assertEquals(
            listOf("akshar_parchment_day", "akshar_himalayan_night", "floris_day", "floris_night"),
            dayPreferred,
        )

        val nightPreferred = sortThemeConfigsForDisplay(configs, preferNight = true).map { it.id }
        assertEquals(
            listOf("akshar_himalayan_night", "akshar_parchment_day", "floris_night", "floris_day"),
            nightPreferred,
        )

        assertEquals(
            listOf("floris_day", "akshar_parchment_day"),
            filterThemeConfigs(configs, ThemePreviewFilter.DAY).map { it.id },
        )
        assertEquals(
            listOf("floris_night", "akshar_himalayan_night"),
            filterThemeConfigs(configs, ThemePreviewFilter.NIGHT).map { it.id },
        )
    }
}
