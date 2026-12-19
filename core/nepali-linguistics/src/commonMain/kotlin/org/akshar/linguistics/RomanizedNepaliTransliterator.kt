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

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Hybrid Romanized-Nepali to Devanagari transliterator.
 *
 * Pipeline for every token:
 * 1. **Input guard** – URLs, e-mail addresses, `@handles`, `#hashtags`, digits/version strings and
 *    snake_case/camelCase identifiers are returned verbatim ([isBypassedToken]).
 * 2. **Code-switching** – common English words (`office`, `meeting`, `email`, ...) are offered
 *    verbatim; unless the token is also an explicit Nepali alias, the English word is ranked first and
 *    nothing is auto-committed, so `आज office जान अलि ढिला हुन्छ` types naturally.
 * 3. **Lexicon + phonetic lattice** – exact/alias/phonetic-key lookup in [NepaliCoreLexicon] merged
 *    with [PhoneticSyllableLattice] spellings for unseen words.
 * 4. **Context** – bigrams with `previousNepaliWord` boost likely continuations (`मेरो` -> `नाम`).
 * 5. **Verbatim fallback** – the Latin token is always offered (when `maxCandidates >= 2`).
 */
class RomanizedNepaliTransliterator(private val lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default()) {

    fun isBypassedToken(token: String): Boolean {
        val t = token.trim()
        if (t.isEmpty()) return true
        if (t[0] == '@' || t[0] == '#') return true
        if (t.contains("://") || t.startsWith("www.", ignoreCase = true)) return true
        if (EMAIL.matches(t)) return true
        if (DOMAIN.matches(t)) return true
        if (t.any { it.isDigit() }) return true
        if (t.contains('_')) return true
        if (CAMEL_CASE.containsMatchIn(t)) return true
        // Anything that is not a plain ASCII word (Devanagari, punctuation, symbols, emoji) is kept as is.
        return !t.all { it in 'a'..'z' || it in 'A'..'Z' }
    }

    fun transliterate(
        romanizedWord: String,
        previousNepaliWord: String? = null,
        maxCandidates: Int = 5,
    ): List<TransliterationCandidate> {
        val token = romanizedWord.trim()
        if (token.isEmpty() || maxCandidates <= 0) return emptyList()
        if (isBypassedToken(token)) {
            return listOf(TransliterationCandidate(token, 1.0, isAutoCommit = false, isVerbatim = true))
        }
        val lower = token.lowercase()
        val previous = previousNepaliWord?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { DevanagariUnicodeComposer.normalizeDevanagari(it) }

        val scores = HashMap<String, Double>()
        fun offer(word: String, score: Double) {
            val old = scores[word]
            if (old == null || score > old) scores[word] = score
        }

        // Lexicon: explicit aliases, romanization and phonetic keys.
        var hasExplicitNepaliAlias = false
        for (m in lexicon.lookupRomanized(lower)) {
            var s = 4.0 * m.quality * m.quality + 1.2 * frequencyNorm(m.entry.frequency)
            if (m.explicitAlias) {
                s += 1.5
                hasExplicitNepaliAlias = true
            }
            if (m.autoExact) s += 0.8
            offer(m.entry.word, s)
        }

        // Phonetic syllable lattice for unseen words (and as extra evidence for known ones).
        val generated = PhoneticSyllableLattice.generate(lower, 8)
        if (generated.isNotEmpty()) {
            val best = generated[0].logScore
            for (g in generated) {
                val rel = sqrt(exp(g.logScore - best))
                val e = lexicon.entry(g.text)
                offer(g.text, if (e != null) 2.8 * rel + 1.2 * frequencyNorm(e.frequency) else 2.4 * rel)
            }
        }

        // Prefix completions of longer known words (low weight, fills remaining slots).
        val key = NepaliPhonetics.looseKey(lower)
        if (key.length >= 3) {
            for (e in lexicon.romanPrefixCompletions(key, 6)) offer(e.word, 1.0 + 0.8 * frequencyNorm(e.frequency))
        }

        // Contextual bigram boost.
        if (previous != null) {
            for (w in scores.keys.toList()) {
                val bw = lexicon.bigramWeight(previous, w)
                if (bw > 0) scores[w] = scores.getValue(w) + 1.2 + 0.6 * bw / 100.0
            }
        }

        val ranked = scores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

        val isEnglish = lower in EnglishCodeSwitchWords.words
        val englishFirst = isEnglish && !hasExplicitNepaliAlias
        val devanagariSlots = if (maxCandidates == 1) 1 else maxCandidates - 1
        val top = ranked.take(devanagariSlots)
        val topScore = top.firstOrNull()?.second ?: 0.0

        // (text, score, verbatim)
        val ordered = ArrayList<Triple<String, Double, Boolean>>()
        if (englishFirst) {
            ordered.add(Triple(token, topScore + 1.0, true))
            for ((w, s) in top) ordered.add(Triple(w, s, false))
        } else {
            for ((w, s) in top) ordered.add(Triple(w, s, false))
            if (isEnglish) {
                ordered.add(minOf(1, ordered.size), Triple(token, topScore - 0.5, true))
            } else {
                ordered.add(Triple(token, VERBATIM_SCORE, true))
            }
        }
        val finalList = ordered.take(maxCandidates)
        val confidences = softmax(finalList.map { it.second })
        var autoCommitAssigned = englishFirst
        return finalList.mapIndexed { i, (text, _, verbatim) ->
            val autoCommit = !autoCommitAssigned && !verbatim && i == 0
            if (autoCommit) autoCommitAssigned = true
            TransliterationCandidate(text, confidences[i], isAutoCommit = autoCommit, isVerbatim = verbatim)
        }
    }

    private companion object {
        const val VERBATIM_SCORE = 0.5
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val DOMAIN = Regex("^[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+(/\\S*)?$")
        val CAMEL_CASE = Regex("[a-z][A-Z]")
    }
}
