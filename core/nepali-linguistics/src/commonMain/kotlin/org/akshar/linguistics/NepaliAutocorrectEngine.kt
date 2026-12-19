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

/**
 * Spelling correction for Devanagari typed directly (Bakaman/Traditional or a Devanagari layout).
 *
 * Candidates come from a weighted Damerau-Levenshtein match against the lexicon (and the user's
 * personal words) where:
 * - well-known Nepali spelling confusions cost [PHONETIC_CONFUSION_COST] (`0.35`): `ब↔व`,
 *   `स↔श↔ष`, `ि↔ी`, `ु↔ू`, `ण↔न`, `त↔ट`, `थ↔ठ`, `द↔ड`, `ध↔ढ`, `ं↔ँ`;
 * - substituting a character produced by a physically neighbouring Bakaman key costs
 *   [ADJACENT_KEY_COST] (`0.5`);
 * - any other insertion, deletion, substitution or transposition costs [GENERAL_EDIT_COST] (`1.0`).
 *
 * **Conservative by default.** Direct Devanagari typing is deliberate, so [suggest] returns
 * suggestions only (`isAutoCommit = false`) unless *every* gate passes:
 * 1. the user explicitly opted in (`conservativeAutocorrectOptIn = true`);
 * 2. the best correction's confidence is at least `autoCommitThreshold`;
 * 3. the typed word is not already valid (lexicon or personal word);
 * 4. the user has not rejected this correction before ([UserLexiconOverlay.recordRejection]);
 * 5. the token is not a likely proper noun and not a short token (fewer than
 *    [MIN_AUTOCORRECT_LETTERS] letters or fewer than [MIN_AUTOCORRECT_CODE_UNITS] characters).
 *
 * Possibly offensive entries are never offered unless `allowPossiblyOffensive` is `true`; blocked
 * words are never offered; personal words are boosted and shortcut expansions are offered first.
 */
class NepaliAutocorrectEngine(private val lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default()) {

    /** A spelling correction for a typed word. */
    data class Correction(
        val word: String,
        val cost: Double,
        val confidence: Double,
        val frequency: Int,
        val isPersonal: Boolean = false,
    )

    /** Lexicon words bucketed by length (in UTF-16 code units), built on first use. */
    private val wordsByLength: Map<Int, List<NepaliCoreLexicon.Entry>> by lazy {
        lexicon.entries.groupBy { it.word.length }
    }

    /** Weighted edit cost between [typed] and [candidate] (both canonical Devanagari). */
    fun editCost(typed: String, candidate: String, maxCost: Double = Double.MAX_VALUE): Double {
        val a = DevanagariUnicodeComposer.normalizeDevanagari(typed.trim())
        val b = DevanagariUnicodeComposer.normalizeDevanagari(candidate.trim())
        return rawCost(a, b, maxCost)
    }

    /** `true` when [word] is in the lexicon or is a personal word of [overlay]. */
    fun isValidWord(word: String, overlay: UserLexiconOverlay? = null): Boolean {
        val w = DevanagariUnicodeComposer.normalizeDevanagari(word.trim())
        return w in lexicon || overlay?.isPersonalWord(w) == true
    }

    /**
     * Corrections for [typed], most likely first. The typed word itself is never returned. Blocked
     * words are skipped, and possibly offensive words are skipped unless [allowPossiblyOffensive].
     */
    fun corrections(
        typed: String,
        maxCandidates: Int = 5,
        allowPossiblyOffensive: Boolean = false,
        overlay: UserLexiconOverlay? = null,
    ): List<Correction> {
        val word = DevanagariUnicodeComposer.normalizeDevanagari(typed.trim())
        if (maxCandidates <= 0 || word.isEmpty() || !DevanagariUnicodeComposer.containsDevanagari(word)) return emptyList()
        val maxCost = if (word.length >= 6) 1.5 else 1.0

        class Hit(val word: String, val cost: Double, val freq: Int, val personal: Boolean)
        val hits = HashMap<String, Hit>()
        // Every length difference costs at least one insertion/deletion.
        val maxLengthDelta = maxCost.toInt()
        for (len in (word.length - maxLengthDelta)..(word.length + maxLengthDelta)) {
            for (e in wordsByLength[len].orEmpty()) {
                if (e.word == word) continue
                if (!allowPossiblyOffensive && e.isPossiblyOffensive) continue
                if (overlay != null && overlay.isBlocked(e.word)) continue
                val d = rawCost(word, e.word, maxCost)
                if (d == WeightedEditDistance.EXCEEDED) continue
                val personal = overlay?.isPersonalWord(e.word) == true
                val old = hits[e.word]
                if (old == null || d < old.cost) hits[e.word] = Hit(e.word, d, e.frequency, personal)
            }
        }
        overlay?.snapshot?.personalWords?.forEach { p ->
            if (p.word == word || !DevanagariUnicodeComposer.containsDevanagari(p.word)) return@forEach
            if (overlay.isBlocked(p.word)) return@forEach
            val d = rawCost(word, p.word, maxCost)
            if (d == WeightedEditDistance.EXCEEDED) return@forEach
            val old = hits[p.word]
            if (old == null || d <= old.cost) hits[p.word] = Hit(p.word, d, maxOf(p.frequency, old?.freq ?: 0), true)
        }
        if (hits.isEmpty()) return emptyList()

        fun score(h: Hit) = -2.0 * h.cost + frequencyNorm(h.freq) + if (h.personal) PERSONAL_BOOST else 0.0
        val ranked = hits.values.sortedWith(compareByDescending<Hit> { score(it) }.thenBy { it.word })
        val bestScore = score(ranked[0])
        val secondScore = ranked.getOrNull(1)?.let { score(it) }
        return ranked.take(maxCandidates).mapIndexed { i, h ->
            var conf = exp(-0.3 * h.cost) * (0.85 + 0.15 * frequencyNorm(h.freq))
            if (h.personal) conf = minOf(1.0, conf + 0.05)
            // Ambiguity: a close runner-up lowers the confidence of the leader (and vice versa).
            if (i == 0 && secondScore != null && bestScore - secondScore < AMBIGUITY_MARGIN) conf *= 0.8
            if (i > 0) conf *= 0.8
            Correction(h.word, h.cost, conf, h.freq, h.personal)
        }
    }

    /**
     * Suggestions for the Devanagari word being typed: the shortcut expansion (if any), the typed
     * word, spelling corrections and prefix completions. With the default arguments nothing is ever
     * auto-committed; see the class documentation for the opt-in gates.
     */
    fun suggest(
        typed: String,
        previousWord: String? = null,
        maxCandidates: Int = 5,
        conservativeAutocorrectOptIn: Boolean = false,
        autoCommitThreshold: Double = DEFAULT_AUTO_COMMIT_THRESHOLD,
        allowPossiblyOffensive: Boolean = false,
        overlay: UserLexiconOverlay? = null,
        isLikelyProperNoun: Boolean = false,
    ): List<TransliterationCandidate> {
        if (maxCandidates <= 0) return emptyList()
        val word = DevanagariUnicodeComposer.normalizeDevanagari(typed.trim())
        if (word.isEmpty()) return emptyList()
        val previous = previousWord?.trim()?.takeIf { it.isNotEmpty() }?.let { DevanagariUnicodeComposer.normalizeDevanagari(it) }

        val head = ArrayList<TransliterationCandidate>()
        overlay?.expansionFor(word)?.let { head.add(TransliterationCandidate(it, 1.0, isAutoCommit = false)) }
        if (!DevanagariUnicodeComposer.containsDevanagari(word)) {
            head.add(TransliterationCandidate(word, 1.0, isAutoCommit = false, isVerbatim = true))
            return head.take(maxCandidates)
        }

        val valid = isValidWord(word, overlay)
        val corrections = if (valid) emptyList() else corrections(word, CORRECTION_POOL, allowPossiblyOffensive, overlay)

        fun bigramBoost(w: String): Double {
            if (previous == null) return 0.0
            val bw = lexicon.bigramWeight(previous, w)
            return if (bw > 0) 1.0 + bw / 100.0 else 0.0
        }

        val scores = LinkedHashMap<String, Double>()
        fun offer(w: String, s: Double) {
            if (w == word) return
            val old = scores[w]
            if (old == null || s > old) scores[w] = s
        }
        for (c in corrections) {
            var s = 3.0 - 2.0 * c.cost + frequencyNorm(c.frequency) + bigramBoost(c.word)
            if (c.isPersonal) s += PERSONAL_BOOST
            if (overlay != null && overlay.isCorrectionSuppressed(word, c.word)) s -= 1.0
            offer(c.word, s)
        }
        for (e in lexicon.wordsWithPrefix(word, PREFIX_POOL + 8)) {
            if (!allowPossiblyOffensive && e.isPossiblyOffensive) continue
            if (overlay != null && overlay.isBlocked(e.word)) continue
            val personal = overlay?.isPersonalWord(e.word) == true
            offer(e.word, 1.0 + 1.5 * frequencyNorm(e.frequency) + bigramBoost(e.word) + if (personal) PERSONAL_BOOST else 0.0)
        }
        overlay?.personalWordsWithPrefix(word, limit = PREFIX_POOL)?.forEach { p ->
            if (DevanagariUnicodeComposer.containsDevanagari(p.word)) {
                offer(p.word, 1.0 + 1.5 * frequencyNorm(p.frequency) + bigramBoost(p.word) + PERSONAL_BOOST)
            }
        }

        val best = corrections.firstOrNull()
        val autoTarget = if (
            best != null &&
            conservativeAutocorrectOptIn &&
            best.confidence >= autoCommitThreshold &&
            !valid &&
            !isLikelyProperNoun &&
            letterCount(word) >= MIN_AUTOCORRECT_LETTERS &&
            word.length >= MIN_AUTOCORRECT_CODE_UNITS &&
            overlay?.isCorrectionSuppressed(word, best.word) != true
        ) best.word else null

        val ranked = scores.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
        val verbatimScore = if (valid) 5.0 else 2.0
        val ordered = ArrayList<Triple<String, Double, Int>>() // text, score, kind (0 normal, 1 verbatim, 2 auto)
        if (autoTarget != null) {
            ordered.add(Triple(autoTarget, (ranked.firstOrNull()?.second ?: 3.0) + 1.0, 2))
            ordered.add(Triple(word, verbatimScore, 1))
            for ((w, s) in ranked) if (w != autoTarget) ordered.add(Triple(w, s, 0))
        } else if (valid) {
            ordered.add(Triple(word, verbatimScore, 1))
            for ((w, s) in ranked) ordered.add(Triple(w, s, 0))
        } else {
            // Suggestions only: best correction first, the typed word stays one tap away.
            val firstCorrection = ranked.firstOrNull()
            if (firstCorrection != null) ordered.add(Triple(firstCorrection.first, firstCorrection.second, 0))
            ordered.add(Triple(word, verbatimScore, 1))
            for ((w, s) in ranked.drop(1)) ordered.add(Triple(w, s, 0))
        }
        val slots = (maxCandidates - head.size).coerceAtLeast(if (head.isEmpty()) 1 else 0)
        val body = ordered.take(slots)
        val conf = softmax(body.map { it.second })
        for ((i, t) in body.withIndex()) {
            head.add(TransliterationCandidate(t.first, conf[i], isAutoCommit = t.third == 2, isVerbatim = t.third == 1))
        }
        return head.take(maxCandidates)
    }

    private fun rawCost(a: String, b: String, maxCost: Double): Double = WeightedEditDistance.distance(
        a, b, maxCost,
        substitution = { x, y -> substitutionCost(x, y) },
        insertion = { _, _ -> GENERAL_EDIT_COST },
        deletion = { _, _ -> GENERAL_EDIT_COST },
        transposition = GENERAL_EDIT_COST,
    )

    companion object {
        const val PHONETIC_CONFUSION_COST: Double = 0.35
        const val ADJACENT_KEY_COST: Double = 0.5
        const val GENERAL_EDIT_COST: Double = 1.0
        const val DEFAULT_AUTO_COMMIT_THRESHOLD: Double = 0.85

        /** Tokens with fewer base letters (consonants/independent vowels) are never auto-corrected. */
        const val MIN_AUTOCORRECT_LETTERS: Int = 2

        /** Tokens shorter than this many UTF-16 code units (letters + signs) are never auto-corrected. */
        const val MIN_AUTOCORRECT_CODE_UNITS: Int = 4

        private const val PERSONAL_BOOST = 0.6
        private const val AMBIGUITY_MARGIN = 0.25
        private const val CORRECTION_POOL = 8
        private const val PREFIX_POOL = 6

        private val CONFUSION_GROUPS: List<String> = listOf(
            "\u092C\u0935", // ब व
            "\u0938\u0936\u0937", // स श ष
            "\u093F\u0940", // ि ी
            "\u0941\u0942", // ु ू
            "\u0923\u0928", // ण न
            "\u0924\u091F", // त ट
            "\u0925\u0920", // थ ठ
            "\u0926\u0921", // द ड
            "\u0927\u0922", // ध ढ
            "\u0902\u0901", // ं ँ
        )

        private val CONFUSABLE: Set<Long> = buildSet {
            for (g in CONFUSION_GROUPS) for (x in g) for (y in g) if (x != y) add(pair(x, y))
        }

        /** Pairs of single-character outputs of horizontally neighbouring (or same-key shifted) Bakaman keys. */
        private val ADJACENT: Set<Long> by lazy { buildBakamanAdjacency() }

        private fun pair(x: Char, y: Char): Long = (x.code.toLong() shl 16) or y.code.toLong()

        /** `true` when [x] and [y] are a known Nepali spelling confusion. */
        fun isPhoneticConfusion(x: Char, y: Char): Boolean = pair(x, y) in CONFUSABLE

        /** `true` when [x] and [y] are typed by neighbouring Bakaman keys. */
        fun isBakamanNeighbour(x: Char, y: Char): Boolean = pair(x, y) in ADJACENT

        internal fun substitutionCost(x: Char, y: Char): Double = when {
            pair(x, y) in CONFUSABLE -> PHONETIC_CONFUSION_COST
            pair(x, y) in ADJACENT -> ADJACENT_KEY_COST
            else -> GENERAL_EDIT_COST
        }

        private val KEY_ROWS = listOf(
            "`1234567890-=" to "~!@#\$%^&*()_+",
            "qwertyuiop[]\\" to "QWERTYUIOP{}|",
            "asdfghjkl;'" to "ASDFGHJKL:\"",
            "zxcvbnm,./" to "ZXCVBNM<>?",
        )

        private fun buildBakamanAdjacency(): Set<Long> {
            val result = HashSet<Long>()
            fun out(c: Char): Char? = BakamanKeyMapper.mapAsciiKey(c)?.takeIf { it.length == 1 }?.get(0)
            fun link(a: Char, b: Char) {
                val x = out(a) ?: return
                val y = out(b) ?: return
                if (x == y) return
                result.add(pair(x, y))
                result.add(pair(y, x))
            }
            for ((normal, shift) in KEY_ROWS) {
                for (i in normal.indices) {
                    link(normal[i], shift[i])
                    if (i + 1 < normal.length) {
                        link(normal[i], normal[i + 1])
                        link(shift[i], shift[i + 1])
                    }
                }
            }
            return result
        }

        private fun letterCount(word: String): Int =
            word.count { DevanagariScript.isConsonant(it) || DevanagariScript.isIndependentVowel(it) }
    }
}
