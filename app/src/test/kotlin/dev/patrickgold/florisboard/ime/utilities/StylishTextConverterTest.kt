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

package dev.patrickgold.florisboard.ime.utilities

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StylishTextConverterTest {

    @Test
    fun `supports all 8 styles and maps every ASCII alphanumeric to valid defined Unicode code points`() {
        assertEquals(8, StylishTextStyle.entries.size)
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val outputs = StylishTextConverter.convertAll(alphabet)
        assertEquals(8, outputs.size)

        // All 8 styles must produce distinct outputs for the full alphabet
        assertEquals(8, outputs.map { it.second }.distinct().size)

        for ((style, converted) in outputs) {
            assertNotEquals(alphabet, converted, "Style $style should transform ASCII letters")
            var offset = 0
            while (offset < converted.length) {
                val cp = converted.codePointAt(offset)
                assertTrue(
                    Character.isDefined(cp),
                    "Style $style produced unassigned Unicode code point U+${cp.toString(16)}",
                )
                offset += Character.charCount(cp)
            }
        }
    }

    @Test
    fun `handles Unicode mathematical BMP exception holes accurately`() {
        // Italic lowercase 'h' -> U+210E (PLANCK CONSTANT)
        assertEquals("\u210E", StylishTextConverter.convert("h", StylishTextStyle.ITALIC))

        // Script uppercase exceptions: B, E, F, H, I, L, M, R
        assertEquals("\u212C", StylishTextConverter.convert("B", StylishTextStyle.SCRIPT))
        assertEquals("\u2130", StylishTextConverter.convert("E", StylishTextStyle.SCRIPT))
        assertEquals("\u2131", StylishTextConverter.convert("F", StylishTextStyle.SCRIPT))
        assertEquals("\u210B", StylishTextConverter.convert("H", StylishTextStyle.SCRIPT))
        assertEquals("\u2110", StylishTextConverter.convert("I", StylishTextStyle.SCRIPT))
        assertEquals("\u2112", StylishTextConverter.convert("L", StylishTextStyle.SCRIPT))
        assertEquals("\u2133", StylishTextConverter.convert("M", StylishTextStyle.SCRIPT))
        assertEquals("\u211B", StylishTextConverter.convert("R", StylishTextStyle.SCRIPT))

        // Script lowercase exceptions: e, g, o
        assertEquals("\u212F", StylishTextConverter.convert("e", StylishTextStyle.SCRIPT))
        assertEquals("\u210A", StylishTextConverter.convert("g", StylishTextStyle.SCRIPT))
        assertEquals("\u2134", StylishTextConverter.convert("o", StylishTextStyle.SCRIPT))

        // Double-struck uppercase exceptions: C, H, N, P, Q, R, Z
        assertEquals("\u2102", StylishTextConverter.convert("C", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u210D", StylishTextConverter.convert("H", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u2115", StylishTextConverter.convert("N", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u2119", StylishTextConverter.convert("P", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u211A", StylishTextConverter.convert("Q", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u211D", StylishTextConverter.convert("R", StylishTextStyle.DOUBLE_STRUCK))
        assertEquals("\u2124", StylishTextConverter.convert("Z", StylishTextStyle.DOUBLE_STRUCK))

        // Small Caps keeps uppercase A-Z as full capitals and converts lowercase a-z
        assertEquals("A\u0299\u1D04", StylishTextConverter.convert("Abc", StylishTextStyle.SMALL_CAPS))
    }

    @Test
    fun `Devanagari script, ZWJ, ZWNJ, punctuation, and emoji pass through 100 percent untouched`() {
        val pureNepali = "नमस्ते नेपाल! अक्षर ०१२३४५६७८९ - र्\u200Dय, र्\u200Cय, क्षत्रिय, श्रृङ्खला।"
        val emojiAndPunct = "🇳🇵 ❤️‍🔥 🙏 (?!@#\$%^&*)"

        for (style in StylishTextStyle.entries) {
            assertEquals(
                pureNepali,
                StylishTextConverter.convert(pureNepali, style),
                "Devanagari text MUST remain untouched in $style",
            )
            assertEquals(
                emojiAndPunct,
                StylishTextConverter.convert(emojiAndPunct, style),
                "Emoji and punctuation MUST remain untouched in $style",
            )
        }
    }

    @Test
    fun `mixed Nepali and English text only stylizes ASCII alphanumeric characters`() {
        val mixed = "Akshar अक्षर 2026! 🇳🇵"
        for (style in StylishTextStyle.entries) {
            val out = StylishTextConverter.convert(mixed, style)
            assertTrue(out.contains(" अक्षर "), "Devanagari segment must stay intact in $style: $out")
            assertTrue(out.endsWith("! 🇳🇵"), "Punctuation and flag emoji must stay intact in $style: $out")
            assertFalse(out.startsWith("Akshar "), "English prefix must be stylized in $style: $out")
        }
        assertTrue(StylishTextConverter.containsDevanagari(mixed))
        assertTrue(StylishTextConverter.hasTransformableAscii(mixed))
        assertFalse(StylishTextConverter.hasTransformableAscii("नमस्ते नेपाल"))
    }

    @Test
    fun `bilingual accessibility warning constants clearly warn about screen readers`() {
        assertTrue(StylishTextConverter.ACCESSIBILITY_WARNING_EN.contains("TalkBack"))
        assertTrue(StylishTextConverter.ACCESSIBILITY_WARNING_EN.contains("VoiceOver"))
        assertTrue(StylishTextConverter.ACCESSIBILITY_WARNING_NE.contains("स्क्रिन रिडर"))
        assertEquals("", StylishTextConverter.convert("", StylishTextStyle.BOLD))
    }
}
