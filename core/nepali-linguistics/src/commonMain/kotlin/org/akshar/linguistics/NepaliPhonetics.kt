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

import org.akshar.linguistics.DevanagariScript.NUKTA
import org.akshar.linguistics.DevanagariScript.VIRAMA
import org.akshar.linguistics.DevanagariScript.isConsonant
import org.akshar.linguistics.DevanagariScript.isDependentVowel
import org.akshar.linguistics.DevanagariScript.isJoiner

/**
 * Phonetic keys shared by the lexicon index and the transliterator.
 *
 * - [romanize] turns a Devanagari word into a plain, ITRANS-like lowercase romanization
 *   (`नमस्ते` -> `namaste`, `काठमाडौं` -> `kaathamaadaun`).
 * - [looseKey] folds any Latin spelling into a coarse key that ignores vowel length, aspiration,
 *   dental/retroflex and sibilant distinctions, b/v/w, doubled letters and a final schwa, so that
 *   common Nepali chat spellings (`chha`/`cha`, `ramro`/`raamro`, `dhanyabad`/`dhanyawad`) collide.
 * - [skeleton] additionally removes vowels and is used for broad recall.
 */
internal object NepaliPhonetics {

    fun romanize(devanagari: String): String {
        val s = devanagari
        val sb = StringBuilder(s.length * 2)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (isConsonant(c)) {
                // ज्ञ is pronounced "gy" in Nepali.
                if (c == '\u091C' && i + 2 < s.length && s[i + 1] == VIRAMA && s[i + 2] == '\u091E') {
                    sb.append("gy")
                    i += 3
                } else {
                    var roman = consonantRoman(c)
                    i++
                    if (i < s.length && s[i] == NUKTA) {
                        roman = nuktaRoman(c) ?: roman
                        i++
                    }
                    sb.append(roman)
                }
                // Vowel part of the syllable.
                if (i < s.length && s[i] == VIRAMA) {
                    i++
                    while (i < s.length && isJoiner(s[i])) i++
                } else if (i < s.length && isDependentVowel(s[i])) {
                    sb.append(matraRoman(s[i]))
                    i++
                } else {
                    sb.append('a')
                }
                continue
            }
            when {
                c == '\u0902' || c == '\u0901' -> sb.append('n')
                c == '\u0903' -> sb.append('h')
                isDependentVowel(c) -> sb.append(matraRoman(c))
                c == NUKTA || c == VIRAMA || isJoiner(c) -> Unit
                DevanagariScript.isNepaliDigit(c) -> sb.append('0' + (c - DevanagariScript.DIGIT_ZERO))
                else -> {
                    val v = independentVowelRoman(c)
                    if (v != null) sb.append(v) else if (c.isLetter()) sb.append(c.lowercaseChar())
                }
            }
            i++
        }
        return sb.toString()
    }

    fun looseKey(latin: String): String = foldLooseKey(latin, LOOSE_RULES_CHAT)

    internal fun looseKey(latin: String, xAsKsh: Boolean): String =
        foldLooseKey(latin, if (xAsKsh) LOOSE_RULES_SANSKRIT else LOOSE_RULES_CHAT)

    /**
     * Generates all candidate loose keys for [latin]. When [latin] contains `'x'`, emits both the
     * Nepali chat mapping (`x -> chh/c`, e.g. `hunxa` -> `हुन्छ`) and the Sanskrit mapping
     * (`x -> ksh/ks`, e.g. `xetra` -> `क्षेत्र`, `parikxa` -> `परीक्षा`).
     */
    fun looseKeys(latin: String): List<String> {
        val chat = foldLooseKey(latin, LOOSE_RULES_CHAT)
        if (!latin.any { it == 'x' || it == 'X' }) {
            return if (chat.isEmpty()) emptyList() else listOf(chat)
        }
        val sanskrit = foldLooseKey(latin, LOOSE_RULES_SANSKRIT)
        val out = ArrayList<String>(2)
        if (chat.isNotEmpty()) out.add(chat)
        if (sanskrit.isNotEmpty() && sanskrit != chat) out.add(sanskrit)
        return out
    }

    private fun foldLooseKey(latin: String, rules: List<Pair<String, String>>): String {
        val sb = StringBuilder(latin.length)
        for (ch in latin) {
            val c = ch.lowercaseChar()
            if (c in 'a'..'z') sb.append(c)
        }
        var s = sb.toString()
        for ((from, to) in rules) {
            if (s.contains(from)) s = s.replace(from, to)
        }
        val out = StringBuilder(s.length)
        for (c in s) {
            if (out.isEmpty() || out[out.length - 1] != c) out.append(c)
        }
        if (out.length > 1 && out[out.length - 1] == 'a') out.setLength(out.length - 1)
        return out.toString()
    }

    fun skeleton(looseKey: String): String {
        val sb = StringBuilder(looseKey.length)
        for (c in looseKey) {
            if (c != 'a' && c != 'e' && c != 'i' && c != 'o' && c != 'u') sb.append(c)
        }
        return if (sb.isEmpty()) looseKey else sb.toString()
    }

    /** `1 - levenshtein(a, b) / max(len)`, in `[0, 1]`. */
    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1.0
        return 1.0 - levenshtein(a, b).toDouble() / maxLen
    }

    fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(minOf(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[b.length]
    }

    /** Shared folding rules after handling `'x'`; longer patterns first. */
    private val COMMON_LOOSE_RULES: List<Pair<String, String>> = listOf(
        "sh" to "s",
        "ph" to "p",
        "f" to "p",
        "kh" to "k",
        "gh" to "g",
        "jh" to "j",
        "th" to "t",
        "dh" to "d",
        "bh" to "b",
        "rh" to "r",
        "w" to "b",
        "v" to "b",
        "q" to "k",
        "z" to "j",
        "jn" to "gy",
        "ee" to "i",
        "oo" to "u",
        "ou" to "au",
    )

    /** Ordered folding rules with Nepali chat `x -> chh (c)` mapping. */
    private val LOOSE_RULES_CHAT: List<Pair<String, String>> = listOf(
        "chh" to "c",
        "ch" to "c",
        "ksh" to "ks",
        "x" to "c",
    ) + COMMON_LOOSE_RULES

    /** Ordered folding rules with Sanskrit `x -> ksh (ks)` mapping. */
    private val LOOSE_RULES_SANSKRIT: List<Pair<String, String>> = listOf(
        "chh" to "c",
        "ch" to "c",
        "ksh" to "ks",
        "x" to "ks",
    ) + COMMON_LOOSE_RULES

    private fun consonantRoman(c: Char): String = when (c) {
        '\u0915' -> "k"
        '\u0916' -> "kh"
        '\u0917' -> "g"
        '\u0918' -> "gh"
        '\u0919' -> "ng"
        '\u091A' -> "ch"
        '\u091B' -> "chh"
        '\u091C' -> "j"
        '\u091D' -> "jh"
        '\u091E' -> "n"
        '\u091F' -> "t"
        '\u0920' -> "th"
        '\u0921' -> "d"
        '\u0922' -> "dh"
        '\u0923' -> "n"
        '\u0924' -> "t"
        '\u0925' -> "th"
        '\u0926' -> "d"
        '\u0927' -> "dh"
        '\u0928', '\u0929' -> "n"
        '\u092A' -> "p"
        '\u092B' -> "ph"
        '\u092C' -> "b"
        '\u092D' -> "bh"
        '\u092E' -> "m"
        '\u092F' -> "y"
        '\u0930', '\u0931' -> "r"
        '\u0932', '\u0933', '\u0934' -> "l"
        '\u0935' -> "w"
        '\u0936', '\u0937' -> "sh"
        '\u0938' -> "s"
        '\u0939' -> "h"
        '\u0958' -> "k"
        '\u0959' -> "kh"
        '\u095A' -> "g"
        '\u095B' -> "z"
        '\u095C' -> "r"
        '\u095D' -> "rh"
        '\u095E' -> "f"
        '\u095F' -> "y"
        else -> ""
    }

    private fun nuktaRoman(c: Char): String? = when (c) {
        '\u0921' -> "r"
        '\u0922' -> "rh"
        '\u092B' -> "f"
        '\u091C' -> "z"
        else -> null
    }

    private fun matraRoman(c: Char): String = when (c) {
        '\u093E' -> "aa"
        '\u093F' -> "i"
        '\u0940' -> "ii"
        '\u0941' -> "u"
        '\u0942' -> "uu"
        '\u0943' -> "ri"
        '\u0944' -> "rii"
        '\u0945', '\u0946', '\u0947' -> "e"
        '\u0948' -> "ai"
        '\u0949', '\u094A', '\u094B' -> "o"
        '\u094C' -> "au"
        else -> ""
    }

    private fun independentVowelRoman(c: Char): String? = when (c) {
        '\u0905' -> "a"
        '\u0906' -> "aa"
        '\u0907' -> "i"
        '\u0908' -> "ii"
        '\u0909' -> "u"
        '\u090A' -> "uu"
        '\u090B' -> "ri"
        '\u090D', '\u090E', '\u090F' -> "e"
        '\u0910' -> "ai"
        '\u0911', '\u0912', '\u0913' -> "o"
        '\u0914' -> "au"
        '\u0950' -> "om"
        else -> null
    }
}
