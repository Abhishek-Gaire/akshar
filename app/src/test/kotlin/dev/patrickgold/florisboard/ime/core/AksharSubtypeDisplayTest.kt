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

package dev.patrickgold.florisboard.ime.core

import dev.patrickgold.florisboard.ime.keyboard.SpaceBarMode
import dev.patrickgold.florisboard.lib.FlorisLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AksharSubtypeDisplayTest {
    @Test
    fun `flagBadge returns Nepal flag for Traditional Bakaman`() {
        assertEquals("🇳🇵", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.TRADITIONAL_BAKAMAN))
    }

    @Test
    fun `flagBadge returns distinct Nepal flag with प for Preeti Half-Shift`() {
        assertEquals("🇳🇵प", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.PREETI_HALF_SHIFT))
        assertEquals(
            AksharSubtypeDisplay.BADGE_PREETI,
            AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.PREETI_HALF_SHIFT),
        )
    }

    @Test
    fun `flagBadge is distinct across all six Akshar presets`() {
        val badges = AksharDefaultSubtypes.ALL_KNOWN_PRESETS.map { AksharSubtypeDisplay.flagBadge(it) }
        assertEquals(
            AksharDefaultSubtypes.ALL_KNOWN_PRESETS.size,
            badges.distinct().size,
            "All 6 Akshar presets must have distinct Smartbar flag badges, got $badges",
        )
    }

    @Test
    fun `spaceBarWatermark returns अक्षर for Nepali layouts and uppercase AKSHAR for English`() {
        val nepaliPresets = listOf(
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            AksharDefaultSubtypes.PREETI_HALF_SHIFT,
            AksharDefaultSubtypes.ROMANIZED_NEPALI,
            AksharDefaultSubtypes.UNICODE_PHONETIC,
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
        )
        for (preset in nepaliPresets) {
            assertEquals(
                "अक्षर",
                AksharSubtypeDisplay.spaceBarWatermark(preset),
                "Expected Devanagari watermark for ${preset.layoutMap.characters.componentId}",
            )
        }
        assertEquals(
            "AKSHAR",
            AksharSubtypeDisplay.spaceBarWatermark(AksharDefaultSubtypes.ENGLISH_QWERTY),
            "Expected uppercase AKSHAR watermark for English QWERTY",
        )
        assertTrue(SpaceBarMode.entries.contains(SpaceBarMode.BRAND_WATERMARK))
    }

    @Test
    fun `flagBadge returns US-to-Nepal flag badge for Romanized Nepali`() {
        assertEquals("🇺🇸→🇳🇵", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.ROMANIZED_NEPALI))
    }

    @Test
    fun `flagBadge returns Nepal flag with य for Nepali Unicode Phonetic`() {
        assertEquals("🇳🇵य", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.UNICODE_PHONETIC))
        assertEquals(
            AksharSubtypeDisplay.BADGE_UNICODE_PHONETIC,
            AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.UNICODE_PHONETIC),
        )
    }

    @Test
    fun `flagBadge returns Nepal flag with अ for Direct Nepali Alphabet`() {
        assertEquals("🇳🇵अ", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET))
    }

    @Test
    fun `flagBadge returns US flag for English QWERTY`() {
        assertEquals("🇺🇸", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.ENGLISH_QWERTY))
    }

    @Test
    fun `flagForLocale maps ISO country codes to flag emoji`() {
        assertEquals("🇬🇧", AksharSubtypeDisplay.flagForLocale(FlorisLocale.from("en", "GB")))
        assertEquals("🇬🇧", AksharSubtypeDisplay.flagForLocale(FlorisLocale.from("en", "UK")))
        assertEquals("🇮🇳", AksharSubtypeDisplay.flagForLocale(FlorisLocale.from("hi", "IN")))
        assertEquals("🇳🇵", AksharSubtypeDisplay.flagForLocale(FlorisLocale.from("ne")))
        assertEquals("🇺🇸", AksharSubtypeDisplay.flagForLocale(FlorisLocale.from("en")))
    }

    @Test
    fun `spaceBarLabel distinguishes all five Nepali layouts in both native and system locales`() {
        val nepaliPresets = listOf(
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            AksharDefaultSubtypes.PREETI_HALF_SHIFT,
            AksharDefaultSubtypes.ROMANIZED_NEPALI,
            AksharDefaultSubtypes.UNICODE_PHONETIC,
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
        )
        for (mode in listOf(DisplayLanguageNamesIn.NATIVE_LOCALE, DisplayLanguageNamesIn.SYSTEM_LOCALE)) {
            val labels = nepaliPresets.map {
                AksharSubtypeDisplay.spaceBarLabel(it, mode, "Nepali (Nepal)")
            }
            assertEquals(
                nepaliPresets.size,
                labels.distinct().size,
                "Expected distinct spacebar labels for $mode, got $labels",
            )
        }
        assertEquals(
            "नेपाली · युनिकोड",
            AksharSubtypeDisplay.spaceBarLabel(
                AksharDefaultSubtypes.UNICODE_PHONETIC,
                DisplayLanguageNamesIn.NATIVE_LOCALE,
                "Nepali (Nepal)",
            ),
        )
        assertEquals(
            "नेपाली (Unicode Phonetic)",
            AksharSubtypeDisplay.spaceBarLabel(
                AksharDefaultSubtypes.UNICODE_PHONETIC,
                DisplayLanguageNamesIn.SYSTEM_LOCALE,
                "Nepali (Nepal)",
            ),
        )
    }

    @Test
    fun `pickerDisplayName and accessibilityLabel format Unicode Phonetic cleanly without TalkBack flags`() {
        assertEquals(
            "🇳🇵य नेपाली - युनिकोड ध्वन्यात्मक (Unicode Phonetic)",
            AksharSubtypeDisplay.pickerDisplayName(AksharDefaultSubtypes.UNICODE_PHONETIC),
        )
        val a11y = AksharSubtypeDisplay.accessibilityLabel(AksharDefaultSubtypes.UNICODE_PHONETIC)
        assertEquals("नेपाली युनिकोड ध्वन्यात्मक (Nepali Unicode Phonetic)", a11y)
        for (preset in AksharDefaultSubtypes.ALL_KNOWN_PRESETS) {
            val label = AksharSubtypeDisplay.accessibilityLabel(preset)
            assertTrue(label.isNotBlank(), "Accessibility label must not be blank for $preset")
            val hasRegionalIndicator = label.codePoints().anyMatch { it in 0x1F1E6..0x1F1FF }
            assertTrue(!hasRegionalIndicator, "TalkBack label must not contain raw flag emojis: $label")
        }
    }

    @Test
    fun `sortPresetsForPicker puts all five Nepali layouts first in curated order ahead of English and others`() {
        fun Subtype.asPreset(): SubtypePreset = SubtypePreset(
            locale = primaryLocale,
            nlpProviders = nlpProviders,
            composer = composer,
            currencySet = currencySet,
            punctuationRule = punctuationRule,
            popupMapping = popupMapping,
            preferred = layoutMap,
        )

        val germanPreset = AksharDefaultSubtypes.ENGLISH_QWERTY.copy(
            primaryLocale = FlorisLocale.from("de", "DE"),
        ).asPreset()
        val unsorted = listOf(
            germanPreset,
            AksharDefaultSubtypes.ENGLISH_QWERTY.asPreset(),
            AksharDefaultSubtypes.PREETI_HALF_SHIFT.asPreset(),
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET.asPreset(),
            AksharDefaultSubtypes.UNICODE_PHONETIC.asPreset(),
            AksharDefaultSubtypes.ROMANIZED_NEPALI.asPreset(),
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN.asPreset(),
        )

        val sorted = AksharSubtypeDisplay.sortPresetsForPicker(unsorted)
        val sortedLayoutIds = sorted.map { "${it.locale.language}:${it.preferred.characters.componentId}" }
        assertEquals(
            listOf(
                "ne:nepali_bakaman",
                "ne:nepali_romanized",
                "ne:nepali_unicode_phonetic",
                "ne:nepali_alphabet",
                "ne:nepali_bakaman_preeti",
                "en:qwerty",
                "de:qwerty",
            ),
            sortedLayoutIds,
        )
    }

    @Test
    fun `presetPickerTitle and presetPickerSubtitle clearly differentiate Unicode Phonetic and all Nepali presets`() {
        val nepaliPresets = listOf(
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            AksharDefaultSubtypes.ROMANIZED_NEPALI,
            AksharDefaultSubtypes.UNICODE_PHONETIC,
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
            AksharDefaultSubtypes.PREETI_HALF_SHIFT,
        ).map { subtype ->
            SubtypePreset(
                locale = subtype.primaryLocale,
                nlpProviders = subtype.nlpProviders,
                composer = subtype.composer,
                currencySet = subtype.currencySet,
                punctuationRule = subtype.punctuationRule,
                popupMapping = subtype.popupMapping,
                preferred = subtype.layoutMap,
            )
        }

        val titles = nepaliPresets.map {
            AksharSubtypeDisplay.presetPickerTitle(it, DisplayLanguageNamesIn.SYSTEM_LOCALE)
        }
        val subtitles = nepaliPresets.map {
            AksharSubtypeDisplay.presetPickerSubtitle(it)
        }

        assertEquals(nepaliPresets.size, titles.distinct().size, "All 5 Nepali presets must have distinct titles")
        assertEquals(nepaliPresets.size, subtitles.distinct().size, "All 5 Nepali presets must have distinct subtitles")

        val unicodePhoneticPreset = nepaliPresets[2]
        assertEquals(
            "🇳🇵य नेपाली - युनिकोड ध्वन्यात्मक (Unicode Phonetic)",
            AksharSubtypeDisplay.presetPickerTitle(unicodePhoneticPreset, DisplayLanguageNamesIn.SYSTEM_LOCALE),
        )
        val phoneticSubtitle = AksharSubtypeDisplay.presetPickerSubtitle(unicodePhoneticPreset)
        assertTrue(phoneticSubtitle.contains("Community requested"), "Expected Community requested hint in $phoneticSubtitle")
        assertTrue(phoneticSubtitle.contains("ट"), "Expected keycap preview in $phoneticSubtitle")
    }
}
