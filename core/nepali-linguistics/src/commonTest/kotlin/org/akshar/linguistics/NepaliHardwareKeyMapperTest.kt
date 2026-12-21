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

import org.akshar.linguistics.NepaliHardwareKeyMapper.Layout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NepaliHardwareKeyMapperTest {

    @Test
    fun resolvesAllSixAksharLayoutsCorrectly() {
        assertEquals(Layout.BAKAMAN_TRADITIONAL, NepaliHardwareKeyMapper.layoutForCharactersId("nepali_bakaman"))
        assertEquals(Layout.BAKAMAN_PREETI, NepaliHardwareKeyMapper.layoutForCharactersId("nepali_bakaman_preeti"))
        assertEquals(Layout.UNICODE_PHONETIC, NepaliHardwareKeyMapper.layoutForCharactersId("nepali_unicode_phonetic"))
        assertEquals(Layout.DIRECT_ALPHABET, NepaliHardwareKeyMapper.layoutForCharactersId("nepali_alphabet"))
        assertEquals(Layout.ROMANIZED, NepaliHardwareKeyMapper.layoutForCharactersId("nepali_romanized"))
        assertEquals(Layout.PASSTHROUGH, NepaliHardwareKeyMapper.layoutForCharactersId("qwerty"))
        assertEquals(Layout.PASSTHROUGH, NepaliHardwareKeyMapper.layoutForCharactersId("unknown_layout"))

        assertTrue(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.BAKAMAN_TRADITIONAL))
        assertTrue(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.BAKAMAN_PREETI))
        assertTrue(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.UNICODE_PHONETIC))
        assertTrue(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.DIRECT_ALPHABET))
        assertFalse(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.ROMANIZED))
        assertFalse(NepaliHardwareKeyMapper.isDirectDevanagariLayout(Layout.PASSTHROUGH))
    }

    @Test
    fun bakamanTraditionalAndPreetiMatchBakamanKeyMapper() {
        for (k in BakamanKeyMapper.normalKeys + BakamanKeyMapper.shiftKeys) {
            assertEquals(
                BakamanKeyMapper.mapAsciiKey(k, BakamanKeyMapper.Variant.MPP_TRADITIONAL),
                NepaliHardwareKeyMapper.mapDirectKey(Layout.BAKAMAN_TRADITIONAL, k),
                "Traditional Bakaman mismatch on '$k'",
            )
            assertEquals(
                BakamanKeyMapper.mapAsciiKey(k, BakamanKeyMapper.Variant.PREETI_HALF_CONSONANT),
                NepaliHardwareKeyMapper.mapDirectKey(Layout.BAKAMAN_PREETI, k),
                "Preeti Bakaman mismatch on '$k'",
            )
        }
        // Typing "नेपाल" on Bakaman: g(न) ](े) k(प) f(ा) n(ल)
        assertEquals("नेपाल", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.BAKAMAN_TRADITIONAL, "g]kfn"))
        // Typing "बकमान": a(ब) s(क) d(म) f(ा) g(न)
        assertEquals("बकमान", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.BAKAMAN_TRADITIONAL, "asdfg"))
        // Preeti half-consonant Shift+S = क्, Shift+N = ल्; plus Preeti ikar reorder: l(ि) + s(क) = कि
        assertEquals("क्", NepaliHardwareKeyMapper.mapDirectKey(Layout.BAKAMAN_PREETI, 'S'))
        assertEquals("ङ्क", NepaliHardwareKeyMapper.mapDirectKey(Layout.BAKAMAN_TRADITIONAL, 'S'))
        assertEquals(
            "कि",
            NepaliHardwareKeyMapper.simulateDirectTyping(
                Layout.BAKAMAN_PREETI,
                "ls",
                preetiIkarReorder = true,
            ),
        )
    }

    @Test
    fun unicodePhoneticTypesRealNepaliWordsAndNeverEmitsDottedCircle() {
        // हाम्रो = h(ह) a(ा) m(म) /(्) r(र) o(ो)
        assertEquals("हाम्रो", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "ham/ro"))
        // नेपाली = n(न) e(े) p(प) a(ा) l(ल) I(ी)
        assertEquals("नेपाली", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "nepalI"))
        // अक्षर = H(अ) k(क) /(्) z(ष) r(र)
        assertEquals("अक्षर", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "Hk/zr"))
        // काठमाडौं = k(क) a(ा) Q(ठ) m(म) a(ा) x(ड) w(ौ) M(ं)
        assertEquals("काठमाडौं", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "kaQmaxwM"))
        // सङ्गीत = s(स) |(ङ) /(्) g(ग) I(ी) t(त)
        assertEquals("सङ्गीत", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "s|/gIt"))
        // विद्यालय = v(व) i(ि) d(द) \(्) y(य) a(ा) l(ल) y(य)
        assertEquals("विद्यालय", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.UNICODE_PHONETIC, "vid\\yaly"))
        // Preeti ikar reorder must stay strictly OFF on Unicode Phonetic
        assertEquals(
            "िक",
            NepaliHardwareKeyMapper.simulateDirectTyping(
                Layout.UNICODE_PHONETIC,
                "ik",
                preetiIkarReorder = true,
            ),
        )
        // Verify zero dotted circles across all ASCII printable characters
        for (c in ' '..'~') {
            val mapped = NepaliHardwareKeyMapper.mapDirectKey(Layout.UNICODE_PHONETIC, c)
            if (mapped != null) {
                assertFalse(mapped.contains('\u25CC'), "Dotted circle U+25CC leaked on '$c'")
            }
        }
    }

    @Test
    fun directAlphabetMapsAllFourRowsCleanly() {
        // नेपाल = p(न) &(े) a(प) !(ा) k(ल)
        assertEquals("नेपाल", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.DIRECT_ALPHABET, "p&a!k"))
        // अक्षर = Q(अ) b(क्ष) j(र)
        assertEquals("अक्षर", NepaliHardwareKeyMapper.simulateDirectTyping(Layout.DIRECT_ALPHABET, "Qbj"))
        // Danda & ZWJ/ZWNJ
        assertEquals("\u0964", NepaliHardwareKeyMapper.mapDirectKey(Layout.DIRECT_ALPHABET, '.'))
        assertEquals("\u200D", NepaliHardwareKeyMapper.mapDirectKey(Layout.DIRECT_ALPHABET, '='))
        assertEquals("\u200C", NepaliHardwareKeyMapper.mapDirectKey(Layout.DIRECT_ALPHABET, '+'))
    }

    @Test
    fun romanizedAndPassthroughReturnNullForDirectMapping() {
        for (c in listOf('a', 'A', 'k', '1', '.', '/')) {
            assertNull(NepaliHardwareKeyMapper.mapDirectKey(Layout.ROMANIZED, c))
            assertNull(NepaliHardwareKeyMapper.mapDirectKey(Layout.PASSTHROUGH, c))
        }
    }
}
