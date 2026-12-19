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
    fun `flagBadge returns US-to-Nepal flag badge for Romanized Nepali`() {
        assertEquals("🇺🇸→🇳🇵", AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.ROMANIZED_NEPALI))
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
    fun `spaceBarLabel distinguishes all three Nepali layouts`() {
        val bakaman = AksharSubtypeDisplay.spaceBarLabel(
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            DisplayLanguageNamesIn.SYSTEM_LOCALE,
            "Nepali (Nepal)",
        )
        val romanized = AksharSubtypeDisplay.spaceBarLabel(
            AksharDefaultSubtypes.ROMANIZED_NEPALI,
            DisplayLanguageNamesIn.SYSTEM_LOCALE,
            "Nepali (Nepal)",
        )
        val alphabet = AksharSubtypeDisplay.spaceBarLabel(
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
            DisplayLanguageNamesIn.SYSTEM_LOCALE,
            "Nepali (Nepal)",
        )
        assertTrue(bakaman != romanized && romanized != alphabet && bakaman != alphabet)
    }
}
