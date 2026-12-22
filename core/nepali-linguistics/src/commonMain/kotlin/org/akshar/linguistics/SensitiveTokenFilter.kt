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

/**
 * Pure Kotlin Multiplatform token safety filter deciding whether a single committed word token is
 * safe to learn as personal vocabulary.
 *
 * Enforces defense-in-depth against learning OTPs, phone numbers, passwords, credentials, emails,
 * URLs, domain names, file paths, identifiers, hex digests, base64 strings, and malformed fragments
 * even if typed inside a mislabelled plain-text field.
 *
 * Allowed tokens are strictly single-script:
 * - **Devanagari:** at least [MIN_DEVANAGARI_LETTERS] base letters (consonants or independent
 *   vowels), plus Devanagari combining marks (matras, vowel modifiers, nukta, virama, Vedic
 *   marks), avagraha, and medial `ZWJ`/`ZWNJ` (such as Nepali eyelash ra in `गर्‍यो` or `र्‍याली`).
 * - **Latin:** at least [MIN_LATIN_LETTERS] ASCII letters, optional internal `'` or `-` strictly
 *   between letters, no camelCase or mixed-case sequences beyond Title Case, all-caps at most
 *   [MAX_ALL_CAPS_LENGTH] chars, and neither hex-like nor base64-like.
 */
object SensitiveTokenFilter {
    const val MIN_DEVANAGARI_LETTERS: Int = 2
    const val MIN_LATIN_LETTERS: Int = 3
    const val MAX_TOKEN_LENGTH: Int = 32
    const val MAX_ALL_CAPS_LENGTH: Int = 6

    private const val MIN_HEX_LENGTH: Int = 8
    private const val MIN_UPPER_HEX_LENGTH: Int = 6
    private const val MIN_VOWELLESS_LENGTH: Int = 6
    private const val MIN_LOW_VOWEL_LENGTH: Int = 12
    private const val MAX_ALLOWED_CONSONANT_RUN: Int = 6

    /**
     * Returns `true` if [token] is safe to consider as a learnable single-word vocabulary item,
     * or `false` if it looks sensitive, structured, malformed, mixed-script, or out of bounds.
     */
    fun isLearnable(token: String): Boolean {
        val trimmed = token.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_TOKEN_LENGTH) return false

        var hasLatin = false
        var hasDevanagari = false
        var latinLetters = 0
        var devanagariLetters = 0
        var hasUpper = false
        var hasLower = false
        var hasNonHexLatin = false
        var latinVowels = 0
        var currentConsonantRun = 0
        var maxConsonantRun = 0

        val lastIndex = trimmed.lastIndex
        for (i in 0..lastIndex) {
            val c = trimmed[i]
            when {
                isAsciiLetter(c) -> {
                    if (hasDevanagari) return false
                    hasLatin = true
                    latinLetters++
                    if (c in 'A'..'Z') {
                        if (hasLower) return false
                        hasUpper = true
                    } else {
                        hasLower = true
                    }
                    val lower = asciiLower(c)
                    if (lower !in 'a'..'f') {
                        hasNonHexLatin = true
                    }
                    if (isAsciiVowel(lower)) {
                        latinVowels++
                        currentConsonantRun = 0
                    } else {
                        currentConsonantRun++
                        if (currentConsonantRun > maxConsonantRun) {
                            maxConsonantRun = currentConsonantRun
                        }
                    }
                }
                c == '\'' || c == '\u2019' || c == '-' -> {
                    // Internal English apostrophe or hyphen only, strictly between ASCII letters.
                    if (hasDevanagari) return false
                    if (i == 0 || i == lastIndex) return false
                    if (!isAsciiLetter(trimmed[i - 1]) || !isAsciiLetter(trimmed[i + 1])) return false
                    currentConsonantRun = 0
                }
                isDevanagariLetter(c) -> {
                    if (hasLatin) return false
                    hasDevanagari = true
                    devanagariLetters++
                }
                DevanagariScript.isCombiningMark(c) || c == DevanagariScript.AVAGRAHA -> {
                    if (hasLatin || !hasDevanagari) return false
                }
                DevanagariScript.isJoiner(c) -> {
                    // Medial ZWJ / ZWNJ only inside Devanagari tokens (e.g. eyelash ra गर्‍यो).
                    if (hasLatin || !hasDevanagari) return false
                    if (i == 0 || i == lastIndex) return false
                    val prev = trimmed[i - 1]
                    val next = trimmed[i + 1]
                    if (DevanagariScript.isJoiner(prev) || DevanagariScript.isJoiner(next)) return false
                    if (!isDevanagariLetter(next) && !DevanagariScript.isCombiningMark(next)) return false
                }
                else -> {
                    // Rejects ASCII and Devanagari digits, @, :, /, \, _, #, $, %, &, =, +, ?, .,
                    // whitespace, Danda / Double Danda, emoji, and any other script or symbol.
                    return false
                }
            }
        }

        if (hasDevanagari) {
            return devanagariLetters >= MIN_DEVANAGARI_LETTERS
        }

        if (hasLatin) {
            if (latinLetters < MIN_LATIN_LETTERS) return false
            // Mixed upper and lower is allowed only as Title Case (uppercase strictly at index 0).
            // Rejects camelCase (abcDef) and mixed-case base64/password tokens (SGVsbG8, PASSword).
            if (hasUpper && hasLower) {
                for (i in 1..lastIndex) {
                    if (trimmed[i] in 'A'..'Z') return false
                }
            }
            // Reject all-caps tokens longer than 6 characters (e.g. PASSWORD, ABCDEFG).
            if (hasUpper && !hasLower && trimmed.length > MAX_ALL_CAPS_LENGTH) return false
            // Reject hex-like pure [a-fA-F] tokens (tokens containing digits were rejected above).
            if (!hasNonHexLatin &&
                (latinLetters >= MIN_HEX_LENGTH || (hasUpper && !hasLower && latinLetters >= MIN_UPPER_HEX_LENGTH))
            ) {
                return false
            }
            // Reject base64-like / high-entropy vowel-starved ASCII sequences.
            if (latinLetters >= MIN_VOWELLESS_LENGTH && latinVowels == 0) return false
            if (latinLetters >= MIN_LOW_VOWEL_LENGTH && latinVowels <= 1) return false
            if (maxConsonantRun > MAX_ALLOWED_CONSONANT_RUN) return false
            return true
        }

        return false
    }

    private fun isAsciiLetter(c: Char): Boolean = (c in 'a'..'z') || (c in 'A'..'Z')

    private fun asciiLower(c: Char): Char = if (c in 'A'..'Z') (c.code + 32).toChar() else c

    private fun isAsciiVowel(lower: Char): Boolean =
        lower == 'a' || lower == 'e' || lower == 'i' || lower == 'o' || lower == 'u' || lower == 'y'

    private fun isDevanagariLetter(c: Char): Boolean =
        DevanagariScript.isConsonant(c) || DevanagariScript.isIndependentVowel(c)
}
