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
 *
 * Phase 2 additions (all optional, Phase 1 behaviour is unchanged with the defaults):
 * - an [EnglishWordEngine] (constructor or per call) recognises real English words beyond the
 *   built-in code-switch list. Such a word is ranked first only when the token has no explicit or
 *   exact Nepali reading (so `ram` still gives `राम`), and is otherwise offered right after the
 *   best Devanagari candidate;
 * - a [UserLexiconOverlay] adds shortcut expansions (offered first, never auto-committed), boosts
 *   personal words, removes blocked words and stops auto-committing a conversion the user has
 *   rejected before;
 * - possibly offensive lexicon entries are never offered unsolicited (completions, phonetic
 *   neighbours) unless `allowPossiblyOffensive` is `true`; when the user typed the exact reading
 *   it is still offered, but never auto-committed.
 */
class RomanizedNepaliTransliterator(
    private val lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default(),
    private val englishEngine: EnglishWordEngine? = null,
) {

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
        overlay: UserLexiconOverlay? = null,
        allowPossiblyOffensive: Boolean = false,
        englishEngine: EnglishWordEngine? = this.englishEngine,
        previousPreviousNepaliWord: String? = null,
    ): List<TransliterationCandidate> {
        val token = romanizedWord.trim()
        if (token.isEmpty() || maxCandidates <= 0) return emptyList()
        val expansion = if (maxCandidates >= 2) overlay?.expansionFor(token) else null
        if (isBypassedToken(token)) {
            val verbatim = TransliterationCandidate(token, 1.0, isAutoCommit = false, isVerbatim = true)
            return if (expansion != null) {
                listOf(TransliterationCandidate(expansion, 1.0, isAutoCommit = false), verbatim)
            } else {
                listOf(verbatim)
            }
        }
        val lower = token.lowercase()
        val previous = previousNepaliWord?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { DevanagariUnicodeComposer.normalizeDevanagari(it) }
        val prevPrev = previousPreviousNepaliWord?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { DevanagariUnicodeComposer.normalizeDevanagari(it) }

        val scores = HashMap<String, Double>()
        fun offer(word: String, score: Double) {
            val old = scores[word]
            if (old == null || score > old) scores[word] = score
        }

        // Lexicon: explicit aliases, romanization and phonetic keys.
        var hasExplicitNepaliAlias = false
        var hasExactNepaliReading = false
        val typedExactly = HashSet<String>()
        for (m in lexicon.lookupRomanized(lower)) {
            var s = 4.0 * m.quality * m.quality + 1.2 * frequencyNorm(m.entry.frequency)
            if (m.entry.isExtendedVocabulary) s -= EXTENDED_VOCAB_PENALTY
            if (m.entry.isSecondaryVariant) s -= SECONDARY_VARIANT_PENALTY
            if (m.explicitAlias) {
                s += 1.5
                hasExplicitNepaliAlias = true
            }
            if (m.autoExact) {
                s += 0.8
                hasExactNepaliReading = true
            }
            if (m.explicitAlias || m.autoExact) typedExactly.add(m.entry.word)
            offer(m.entry.word, s)
        }

        // Personal Nepali words of the user (phonetic match on their romanization).
        if (overlay != null) {
            for ((p, q) in overlay.personalWordsMatchingRoman(lower)) {
                offer(p.word, 4.0 * q * q + 1.2 * frequencyNorm(p.frequency))
                if (q >= 1.0) {
                    hasExactNepaliReading = true
                    typedExactly.add(p.word)
                }
            }
        }

        // Morphological stem + vibhakti/verb-inflection decomposition (below exact lexicon matches).
        for ((inflected, q) in NepaliMorphologyEngine.decomposeRomanizedInflection(lower, lexicon, overlay)) {
            offer(inflected, 3.2 + 1.5 * q)
        }

        // Phonetic syllable lattice for unseen words (with dictionary validation for known words).
        val generated = PhoneticSyllableLattice.generate(lower, 8)
        if (generated.isNotEmpty()) {
            val best = generated[0].logScore
            for (g in generated) {
                val rel = sqrt(exp(g.logScore - best))
                val e = lexicon.entry(g.text)
                val score = if (e != null) {
                    var verified = 2.8 * rel + 1.2 * frequencyNorm(e.frequency)
                    if (e.isExtendedVocabulary) verified -= EXTENDED_VOCAB_LATTICE_PENALTY
                    if (e.isSecondaryVariant) verified -= SECONDARY_VARIANT_PENALTY
                    verified
                } else {
                    2.4 * rel
                }
                offer(g.text, score)
            }
        }

        // Prefix completions of longer known words (low weight, fills remaining slots).
        for (key in NepaliPhonetics.looseKeys(lower)) {
            if (key.length >= 3) {
                for (e in lexicon.romanPrefixCompletions(key, 6)) {
                    val penalty = if (e.isExtendedVocabulary) EXTENDED_VOCAB_PREFIX_PENALTY else 0.0
                    offer(e.word, (1.0 + 0.8 * frequencyNorm(e.frequency) - penalty).coerceAtLeast(0.1))
                }
            }
        }

        // Contextual bigram, trigram, MWE, and local user bigram boost.
        if (previous != null) {
            val mweList = lexicon.mweNextWords(previous, MWE_CONTEXT_LIMIT)
            val mweWeights = if (mweList.isEmpty()) emptyMap() else mweList.toMap()
            for (w in scores.keys.toList()) {
                var boost = 0.0
                val bw = lexicon.bigramWeight(previous, w)
                if (bw > 0) boost += 1.2 + 0.6 * bw / 100.0
                if (prevPrev != null) {
                    val tw = lexicon.trigramWeight(prevPrev, previous, w)
                    if (tw > 0) boost += 1.5 + 0.8 * tw / 100.0
                }
                val mw = mweWeights[w] ?: 0
                if (mw > 0) {
                    val mweNorm = if (mw <= 100) mw / 100.0 else 1.0 + ((mw.coerceAtMost(255) - 100) / 155.0) * 0.25
                    boost += 0.85 + 0.50 * mweNorm
                }
                if (overlay != null) {
                    val ubw = overlay.userBigramWeight(previous, w)
                    if (ubw > 0) boost += 0.9 + 0.7 * ubw / 100.0
                }
                if (boost > 0.0) scores[w] = scores.getValue(w) + boost
            }
        }

        // User overlay (blocked/personal/usage history) and offensive-word filtering.
        val noAutoCommit = HashSet<String>()
        for (w in scores.keys.toList()) {
            if (overlay != null && overlay.isBlocked(w)) {
                scores.remove(w)
                continue
            }
            if (!allowPossiblyOffensive && lexicon.isPossiblyOffensive(w)) {
                if (w in typedExactly) noAutoCommit.add(w) else scores.remove(w)
                continue
            }
            if (overlay != null) {
                if (overlay.isPersonalWord(w)) scores[w] = scores.getValue(w) + PERSONAL_BOOST
                val usageBoost = overlay.wordUsageBoost(w)
                if (usageBoost > 0.0) scores[w] = scores.getValue(w) + usageBoost
                if (overlay.isCorrectionSuppressed(lower, w)) noAutoCommit.add(w)
            }
        }

        val ranked = scores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

        val curatedEnglish = lower in EnglishCodeSwitchWords.words
        val personalEnglish = overlay?.personalWord(token)?.let { !DevanagariUnicodeComposer.containsDevanagari(it.word) } == true
        val engineEnglish = !curatedEnglish && !personalEnglish && englishEngine != null &&
            lower.length >= MIN_ENGINE_ENGLISH_LENGTH &&
            (englishEngine.isKnownEnglishWord(token) || englishEngine.isKnownEnglishWord(lower.replaceFirstChar { it.uppercaseChar() })) &&
            (allowPossiblyOffensive || !englishEngine.isPossiblyOffensive(token))
        val isEnglish = curatedEnglish || personalEnglish || engineEnglish
        val englishFirst = when {
            curatedEnglish || personalEnglish -> !hasExplicitNepaliAlias
            engineEnglish -> !hasExplicitNepaliAlias && !hasExactNepaliReading
            else -> false
        }
        val bodyMax = if (expansion != null) maxCandidates - 1 else maxCandidates
        val devanagariSlots = if (bodyMax == 1) 1 else bodyMax - 1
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
        val finalList = ordered.take(bodyMax)
        val confidences = softmax(finalList.map { it.second })
        var autoCommitAssigned = englishFirst
        val body = finalList.mapIndexed { i, (text, _, verbatim) ->
            val autoCommit = !autoCommitAssigned && !verbatim && i == 0 && text !in noAutoCommit
            if (autoCommit) autoCommitAssigned = true
            TransliterationCandidate(text, confidences[i], isAutoCommit = autoCommit, isVerbatim = verbatim)
        }
        return if (expansion != null) listOf(TransliterationCandidate(expansion, 1.0, isAutoCommit = false)) + body else body
    }

    private companion object {
        const val VERBATIM_SCORE = 0.5
        const val PERSONAL_BOOST = 1.0
        const val EXTENDED_VOCAB_PENALTY = 0.75
        const val EXTENDED_VOCAB_LATTICE_PENALTY = 0.45
        const val EXTENDED_VOCAB_PREFIX_PENALTY = 0.40
        const val SECONDARY_VARIANT_PENALTY = 0.25
        const val MWE_CONTEXT_LIMIT = 16
        const val MIN_ENGINE_ENGLISH_LENGTH = 3
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val DOMAIN = Regex("^[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+(/\\S*)?$")
        val CAMEL_CASE = Regex("[a-z][A-Z]")
    }
}
