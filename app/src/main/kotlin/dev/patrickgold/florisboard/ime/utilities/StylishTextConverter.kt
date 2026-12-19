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

/**
 * Supported decorative English Unicode styles in [StylishTextConverter].
 */
enum class StylishTextStyle(
    val displayName: String,
    val sampleGlyphs: String,
) {
    BOLD("Bold", "\uD835\uDC00\uD835\uDC1A"),
    ITALIC("Italic", "\uD835\uDC34\uD835\uDC4E"),
    BOLD_ITALIC("Bold Italic", "\uD835\uDC68\uD835\uDC82"),
    SANS_BOLD("Sans Bold", "\uD835\uDDD4\uD835\uDDEE"),
    SCRIPT("Script", "\uD835\uDC9C\uD835\uDCB6"),
    MONOSPACE("Monospace", "\uD835\uDE70\uD835\uDE8A"),
    DOUBLE_STRUCK("Double-Struck", "\uD835\uDD38\uD835\uDD52"),
    SMALL_CAPS("Small Caps", "\u1D00\u0299\u1D04"),
}

/**
 * Pure offline English Unicode text stylizer supporting 8 Unicode Mathematical Alphanumeric and
 * Small Caps styles.
 *
 * Mandatory safeguards:
 * 1. **Devanagari & Non-ASCII Script Guard:** Only ASCII `[A-Za-z0-9]` characters are eligible
 *    for transformation. Every Devanagari character (`\u0900..\u097F`), ZWJ (`\u200D`),
 *    ZWNJ (`\u200C`), punctuation mark, whitespace, and emoji passes through 100% untouched.
 * 2. **Accessibility Warning:** Mathematical Unicode letters are decorative and may be skipped or
 *    misread by screen readers (TalkBack/VoiceOver). UI surfaces must display [ACCESSIBILITY_WARNING_EN]
 *    and [ACCESSIBILITY_WARNING_NE] alongside previews.
 */
object StylishTextConverter {
    const val DEFAULT_PREVIEW_SAMPLE = "Akshar अक्षर 2026"

    const val ACCESSIBILITY_WARNING_EN =
        "Accessibility notice: Stylized mathematical Unicode letters may not read properly on screen readers (TalkBack/VoiceOver). Avoid for important or accessible text."

    const val ACCESSIBILITY_WARNING_NE =
        "पहुँच सूचना: शैलीकृत युनिकोड अक्षरहरू स्क्रिन रिडर (TalkBack/VoiceOver) मा ठीकसँग नपढिन सक्छन्। महत्त्वपूर्ण पाठमा प्रयोग नगर्नुहोस्।"

    private val SCRIPT_UPPER_EXCEPTIONS: Map<Char, Int> = mapOf(
        'B' to 0x212C,
        'E' to 0x2130,
        'F' to 0x2131,
        'H' to 0x210B,
        'I' to 0x2110,
        'L' to 0x2112,
        'M' to 0x2133,
        'R' to 0x211B,
    )

    private val SCRIPT_LOWER_EXCEPTIONS: Map<Char, Int> = mapOf(
        'e' to 0x212F,
        'g' to 0x210A,
        'o' to 0x2134,
    )

    private val DOUBLE_STRUCK_UPPER_EXCEPTIONS: Map<Char, Int> = mapOf(
        'C' to 0x2102,
        'H' to 0x210D,
        'N' to 0x2115,
        'P' to 0x2119,
        'Q' to 0x211A,
        'R' to 0x211D,
        'Z' to 0x2124,
    )

    private val SMALL_CAPS_LOWER: Map<Char, Char> = mapOf(
        'a' to '\u1D00',
        'b' to '\u0299',
        'c' to '\u1D04',
        'd' to '\u1D05',
        'e' to '\u1D07',
        'f' to '\uA730',
        'g' to '\u0262',
        'h' to '\u029C',
        'i' to '\u026A',
        'j' to '\u1D0A',
        'k' to '\u1D0B',
        'l' to '\u029F',
        'm' to '\u1D0D',
        'n' to '\u0274',
        'o' to '\u1D0F',
        'p' to '\u1D18',
        'q' to '\uA7AF',
        'r' to '\u0280',
        's' to '\uA731',
        't' to '\u1D1B',
        'u' to '\u1D1C',
        'v' to '\u1D20',
        'w' to '\u1D21',
        'x' to 'x',
        'y' to '\u028F',
        'z' to '\u1D22',
    )

    /**
     * Converts only ASCII `[A-Za-z0-9]` characters in [input] using [style].
     * All Devanagari, ZWJ/ZWNJ, punctuation, symbols, and emoji pass through 100% untouched.
     */
    fun convert(input: String, style: StylishTextStyle): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            if (isAsciiAlphanumeric(ch)) {
                appendStyledAscii(sb, ch, style)
            } else {
                // Hard non-ASCII guard: Devanagari (\u0900..\u097F), ZWJ/ZWNJ, punctuation, emoji untouched
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Produces stylized previews across all 8 [StylishTextStyle] entries.
     */
    fun convertAll(input: String): List<Pair<StylishTextStyle, String>> {
        return StylishTextStyle.entries.map { style ->
            style to convert(input, style)
        }
    }

    /**
     * Returns `true` if [input] contains at least one ASCII `[A-Za-z0-9]` character that can be
     * stylized.
     */
    fun hasTransformableAscii(input: String): Boolean {
        return input.any { isAsciiAlphanumeric(it) }
    }

    /**
     * Returns `true` if [input] contains any Devanagari block character (`\u0900..\u097F`).
     */
    fun containsDevanagari(input: String): Boolean {
        return input.any { it in '\u0900'..'\u097F' }
    }

    private fun isAsciiAlphanumeric(ch: Char): Boolean {
        return (ch in 'A'..'Z') || (ch in 'a'..'z') || (ch in '0'..'9')
    }

    private fun appendStyledAscii(sb: StringBuilder, ch: Char, style: StylishTextStyle) {
        when (style) {
            StylishTextStyle.BOLD -> when (ch) {
                in 'A'..'Z' -> sb.appendCodePoint(0x1D400 + (ch - 'A'))
                in 'a'..'z' -> sb.appendCodePoint(0x1D41A + (ch - 'a'))
                in '0'..'9' -> sb.appendCodePoint(0x1D7CE + (ch - '0'))
                else -> sb.append(ch)
            }
            StylishTextStyle.ITALIC -> when (ch) {
                in 'A'..'Z' -> sb.appendCodePoint(0x1D434 + (ch - 'A'))
                'h' -> sb.append('\u210E') // PLANCK CONSTANT (U+1D455 is unassigned in Unicode)
                in 'a'..'z' -> sb.appendCodePoint(0x1D44E + (ch - 'a'))
                else -> sb.append(ch)
            }
            StylishTextStyle.BOLD_ITALIC -> when (ch) {
                in 'A'..'Z' -> sb.appendCodePoint(0x1D468 + (ch - 'A'))
                in 'a'..'z' -> sb.appendCodePoint(0x1D482 + (ch - 'a'))
                in '0'..'9' -> sb.appendCodePoint(0x1D7CE + (ch - '0'))
                else -> sb.append(ch)
            }
            StylishTextStyle.SANS_BOLD -> when (ch) {
                in 'A'..'Z' -> sb.appendCodePoint(0x1D5D4 + (ch - 'A'))
                in 'a'..'z' -> sb.appendCodePoint(0x1D5EE + (ch - 'a'))
                in '0'..'9' -> sb.appendCodePoint(0x1D7EC + (ch - '0'))
                else -> sb.append(ch)
            }
            StylishTextStyle.SCRIPT -> when (ch) {
                in 'A'..'Z' -> {
                    val cp = SCRIPT_UPPER_EXCEPTIONS[ch] ?: (0x1D49C + (ch - 'A'))
                    sb.appendCodePoint(cp)
                }
                in 'a'..'z' -> {
                    val cp = SCRIPT_LOWER_EXCEPTIONS[ch] ?: (0x1D4B6 + (ch - 'a'))
                    sb.appendCodePoint(cp)
                }
                else -> sb.append(ch)
            }
            StylishTextStyle.MONOSPACE -> when (ch) {
                in 'A'..'Z' -> sb.appendCodePoint(0x1D670 + (ch - 'A'))
                in 'a'..'z' -> sb.appendCodePoint(0x1D68A + (ch - 'a'))
                in '0'..'9' -> sb.appendCodePoint(0x1D7F6 + (ch - '0'))
                else -> sb.append(ch)
            }
            StylishTextStyle.DOUBLE_STRUCK -> when (ch) {
                in 'A'..'Z' -> {
                    val cp = DOUBLE_STRUCK_UPPER_EXCEPTIONS[ch] ?: (0x1D538 + (ch - 'A'))
                    sb.appendCodePoint(cp)
                }
                in 'a'..'z' -> sb.appendCodePoint(0x1D552 + (ch - 'a'))
                in '0'..'9' -> sb.appendCodePoint(0x1D7D8 + (ch - '0'))
                else -> sb.append(ch)
            }
            StylishTextStyle.SMALL_CAPS -> when (ch) {
                in 'a'..'z' -> sb.append(SMALL_CAPS_LOWER[ch] ?: ch)
                else -> sb.append(ch)
            }
        }
    }
}
