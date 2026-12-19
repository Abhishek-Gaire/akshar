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

/**
 * Computes Akshar's visual flag/mode badges and clear human-readable labels for each keyboard
 * subtype so users can immediately distinguish:
 * - Traditional Nepali Bakaman / Preeti (`🇳🇵`)
 * - Romanized Nepali (`🇺🇸→🇳🇵`)
 * - Nepali Unicode Phonetic (`🇳🇵य`)
 * - Direct Nepali Alphabet (`🇳🇵अ`)
 * - English QWERTY (`🇺🇸` / country flag)
 */
object AksharSubtypeDisplay {
    const val FLAG_NEPAL = "\uD83C\uDDF3\uD83C\uDDF5"       // 🇳🇵
    const val FLAG_US = "\uD83C\uDDFA\uD83C\uDDF8"          // 🇺🇸
    const val BADGE_ROMANIZED = "$FLAG_US\u2192$FLAG_NEPAL" // 🇺🇸→🇳🇵
    const val BADGE_UNICODE_PHONETIC = "${FLAG_NEPAL}य"     // 🇳🇵य
    const val BADGE_ALPHABET = "${FLAG_NEPAL}अ"             // 🇳🇵अ

    /**
     * Compact flag/mode badge rendered on the bottom-row Language Switch key
     * (replacing the generic monochrome globe icon).
     */
    fun flagBadge(subtype: Subtype): String {
        val layoutId = subtype.layoutMap.characters.componentId
        return when (layoutId) {
            "nepali_bakaman", "nepali_bakaman_preeti" -> FLAG_NEPAL
            "nepali_romanized" -> BADGE_ROMANIZED
            "nepali_unicode_phonetic" -> BADGE_UNICODE_PHONETIC
            "nepali_alphabet" -> BADGE_ALPHABET
            else -> flagForLocale(subtype.primaryLocale)
        }
    }

    /**
     * Clear Spacebar label distinguishing each Nepali typing mode (instead of showing an
     * identical "Nepali (Nepal)" label across Bakaman, Romanized, and Direct Alphabet).
     */
    fun spaceBarLabel(
        subtype: Subtype,
        displayLanguageNamesIn: DisplayLanguageNamesIn,
        fallbackLocaleDisplayName: String,
    ): String {
        return when (subtype.layoutMap.characters.componentId) {
            "nepali_bakaman" -> when (displayLanguageNamesIn) {
                DisplayLanguageNamesIn.NATIVE_LOCALE -> "नेपाली · बकमान"
                DisplayLanguageNamesIn.SYSTEM_LOCALE -> "नेपाली (Bakaman)"
            }
            "nepali_bakaman_preeti" -> when (displayLanguageNamesIn) {
                DisplayLanguageNamesIn.NATIVE_LOCALE -> "नेपाली · प्रीति/बकमान"
                DisplayLanguageNamesIn.SYSTEM_LOCALE -> "नेपाली (Preeti/Bakaman)"
            }
            "nepali_romanized" -> "Romanized → नेपाली"
            "nepali_unicode_phonetic" -> when (displayLanguageNamesIn) {
                DisplayLanguageNamesIn.NATIVE_LOCALE -> "नेपाली · युनिकोड"
                DisplayLanguageNamesIn.SYSTEM_LOCALE -> "नेपाली (Unicode Phonetic)"
            }
            "nepali_alphabet" -> when (displayLanguageNamesIn) {
                DisplayLanguageNamesIn.NATIVE_LOCALE -> "नेपाली · वर्णमाला"
                DisplayLanguageNamesIn.SYSTEM_LOCALE -> "नेपाली (Alphabet)"
            }
            else -> fallbackLocaleDisplayName
        }
    }

    /**
     * Rich display name with leading flag badge for Akshar's in-keyboard subtype picker panel.
     */
    fun pickerDisplayName(subtype: Subtype): String {
        val layoutId = subtype.layoutMap.characters.componentId
        return when (layoutId) {
            "nepali_bakaman" -> "$FLAG_NEPAL नेपाली - बकमान (Traditional Bakaman)"
            "nepali_bakaman_preeti" -> "$FLAG_NEPAL नेपाली - प्रीति/बकमान (Preeti Half-Shift)"
            "nepali_romanized" -> "$BADGE_ROMANIZED नेपाली - Romanized (English → Nepali)"
            "nepali_unicode_phonetic" -> "$BADGE_UNICODE_PHONETIC नेपाली - युनिकोड ध्वन्यात्मक (Unicode Phonetic)"
            "nepali_alphabet" -> "$BADGE_ALPHABET नेपाली - वर्णमाला (Direct Alphabet)"
            else -> {
                val badge = flagForLocale(subtype.primaryLocale)
                val name = subtype.primaryLocale.displayName()
                "$badge $name"
            }
        }
    }

    /**
     * Human-readable screen reader label without raw flag emoji sequences so TalkBack announces
     * the active Nepali or English keyboard layout clearly instead of reading regional indicator
     * flag symbols aloud.
     */
    fun accessibilityLabel(subtype: Subtype): String {
        val layoutId = subtype.layoutMap.characters.componentId
        return when (layoutId) {
            "nepali_bakaman" -> "नेपाली बकमान (Nepali Traditional Bakaman)"
            "nepali_bakaman_preeti" -> "नेपाली प्रीति बकमान (Nepali Preeti Half-Shift)"
            "nepali_romanized" -> "रोमनाइज्ड नेपाली (Romanized Nepali, English to Nepali)"
            "nepali_unicode_phonetic" -> "नेपाली युनिकोड ध्वन्यात्मक (Nepali Unicode Phonetic)"
            "nepali_alphabet" -> "नेपाली वर्णमाला (Direct Nepali Alphabet)"
            else -> subtype.primaryLocale.displayName().ifBlank { subtype.primaryLocale.localeTag() }
        }
    }

    /**
     * Converts a [FlorisLocale]'s 2-letter ISO-3166 country code into its Unicode Regional
     * Indicator flag emoji (defaulting `ne` → `🇳🇵` and `en` → `🇺🇸`).
     */
    fun flagForLocale(locale: FlorisLocale): String {
        val lang = locale.language.lowercase()
        val country = locale.country.uppercase()
        if (country.length == 2 && country[0] in 'A'..'Z' && country[1] in 'A'..'Z') {
            val normalizedCountry = if (country == "UK") "GB" else country
            return countryCodeToFlagEmoji(normalizedCountry)
        }
        return when (lang) {
            "ne" -> FLAG_NEPAL
            "en" -> FLAG_US
            else -> lang.uppercase().ifBlank { "🌐" }
        }
    }

    private fun countryCodeToFlagEmoji(iso2: String): String {
        val base = 0x1F1E6
        val first = base + (iso2[0] - 'A')
        val second = base + (iso2[1] - 'A')
        return buildString(4) {
            append(Character.toChars(first))
            append(Character.toChars(second))
        }
    }
}
