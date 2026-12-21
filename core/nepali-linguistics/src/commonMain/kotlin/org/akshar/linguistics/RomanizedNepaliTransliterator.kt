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
 *
 * Opt-in Architecture A enhancements (model-free, see
 * `docs/adr/0005-nikit-transliteration-integration.md`) are enabled only by passing
 * [TransliterationEnhancementConfig.ARCHITECTURE_A]; the default
 * [TransliterationEnhancementConfig.DISABLED] keeps production behaviour byte-identical.
 */
class RomanizedNepaliTransliterator(
    private val lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default(),
    private val englishEngine: EnglishWordEngine? = null,
    private val enhancementConfig: TransliterationEnhancementConfig = TransliterationEnhancementConfig.DISABLED,
) {

    /**
     * Two-argument constructor kept explicitly for binary compatibility (JVM consumers compiled
     * against `0.7.x`) and for Swift/Objective-C callers, where Kotlin/Native does not export
     * default arguments (`RomanizedNepaliTransliterator(lexicon:englishEngine:)`).
     */
    constructor(
        lexicon: NepaliCoreLexicon,
        englishEngine: EnglishWordEngine?,
    ) : this(lexicon, englishEngine, TransliterationEnhancementConfig.DISABLED)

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
        val rawLower = token.lowercase()
        val enh = enhancementConfig
        val lower = if (enh.enabled && enh.enableChatNormalization) {
            NikitInspiredEnhancements.normalizeElongation(rawLower)
        } else {
            rawLower
        }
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
        var hasStrongNepaliLooseMatch = false
        val typedExactly = HashSet<String>()
        val strictAspiration = enh.enabled && enh.enableAspirationFidelity

        fun scoreLexiconMatches(query: String, penalty: Double) {
            val matches = lexicon.lookupRomanized(query)
            if (matches.isEmpty()) return
            val precompFine = if (query.length >= 3) NepaliPhonetics.precomputeFineKey(query, xAsKsh = false) else null
            val precompVBh = if (query.length >= 3) NepaliPhonetics.precomputeFineKeyVBh(query) else null
            for (m in matches) {
                val isDanglingBoundStem = isDanglingBoundVerbStem(m.entry.word, m.inCoreLexicon)
                val isUnattestedShortExtended = isUnattestedShortExtendedFragment(m.entry, m.inCoreLexicon)
                val suppressExactBonus = isDanglingBoundStem || isUnattestedShortExtended
                var s = 4.0 * m.quality * m.quality + 1.2 * frequencyNorm(m.entry.frequency) - penalty
                if (m.entry.isExtendedVocabulary) s -= EXTENDED_VOCAB_PENALTY
                if (m.entry.isSecondaryVariant) s -= SECONDARY_VARIANT_PENALTY
                if (isDanglingBoundStem) s -= BOUND_STEM_PENALTY
                if (isUnattestedShortExtended) s -= UNATTESTED_SHORT_EXTENDED_PENALTY
                if (m.explicitAlias && penalty == 0.0) {
                    s += 1.5
                    hasExplicitNepaliAlias = true
                }
                if (m.autoExact && !suppressExactBonus && penalty == 0.0) {
                    s += 0.8
                    hasExactNepaliReading = true
                }
                if (!m.explicitAlias && query.length >= 3) {
                    val fidelity = NepaliPhonetics.phoneticFidelity(
                        lowerLatin = query,
                        devanagariWord = m.entry.word,
                        romanizedWord = m.romanization,
                        strictAspiration = strictAspiration,
                        precomputedQueryNoKsha = precompFine,
                        precomputedQueryVBhNoKsha = precompVBh,
                    )
                    s += PHONETIC_FIDELITY_WEIGHT * (fidelity - PHONETIC_FIDELITY_PIVOT)
                    if (strictAspiration) {
                        // Architecture A: penalize aspiration the user did not type (`garam` -> `गरम`, not `घरमा`).
                        val flips = NepaliPhonetics.unrequestedAspirationCount(
                            lowerLatin = query,
                            romanizedWord = m.romanization,
                            precomputedQueryNoKsha = precompFine,
                        )
                        if (flips > 0) s -= UNREQUESTED_ASPIRATION_PENALTY * flips
                    }
                }
                if (penalty == 0.0 && !suppressExactBonus && !m.entry.isExtendedVocabulary && m.quality >= 0.99 && m.entry.frequency >= 120) {
                    hasStrongNepaliLooseMatch = true
                }
                if (penalty == 0.0 && (m.explicitAlias || (m.autoExact && !suppressExactBonus))) typedExactly.add(m.entry.word)
                offer(m.entry.word, s)
            }
        }
        scoreLexiconMatches(lower, penalty = 0.0)

        // Architecture A: curated non-English Nepali direct aliases & chat-style alternate probe.
        if (enh.enabled && enh.enableDirectNepaliAliases) {
            NikitInspiredEnhancements.directCandidates(lower)?.forEachIndexed { idx, cand ->
                val baseScore = 6.2 - 0.65 * idx
                offer(cand, baseScore)
                if (idx == 0) {
                    hasExplicitNepaliAlias = true
                    typedExactly.add(cand)
                }
            }
        }
        val altProbe = if (enh.enabled && enh.enableChatNormalization && !hasExplicitNepaliAlias) {
            NikitInspiredEnhancements.chatAltRoman(lower).takeIf { it != lower }
        } else {
            null
        }
        if (altProbe != null) {
            scoreLexiconMatches(altProbe, penalty = 0.55)
            if (enh.enableDirectNepaliAliases) {
                NikitInspiredEnhancements.directCandidates(altProbe)?.forEachIndexed { idx, cand ->
                    offer(cand, 5.6 - 0.65 * idx)
                }
            }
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
            offer(inflected, 3.4 + 1.5 * q)
        }
        if (enh.enabled && enh.enableEnhancedMorphology && !hasExplicitNepaliAlias && !hasExactNepaliReading) {
            val curatedStems: ((String) -> List<String>?)? = if (enh.enableDirectNepaliAliases) {
                NikitInspiredEnhancements::directCandidates
            } else {
                null
            }
            for ((inflected, q) in NepaliMorphologyEngine.decomposeEnhancedRomanizedInflection(lower, lexicon, overlay, curatedStems)) {
                offer(inflected, 3.5 + 1.5 * q)
            }
            if (altProbe != null) {
                for ((inflected, q) in NepaliMorphologyEngine.decomposeRomanizedInflection(altProbe, lexicon, overlay)) {
                    offer(inflected, 3.3 + 1.4 * q)
                }
                for ((inflected, q) in NepaliMorphologyEngine.decomposeEnhancedRomanizedInflection(altProbe, lexicon, overlay)) {
                    offer(inflected, 3.3 + 1.4 * q)
                }
            }
        }
        if (enh.enabled && enh.enableCompoundSplit && !hasExplicitNepaliAlias && !hasExactNepaliReading) {
            for ((compound, compScore) in NikitInspiredEnhancements.decomposeCompound(lower, lexicon)) {
                offer(compound, compScore)
            }
        }

        // Phonetic syllable lattice for unseen words (with dictionary validation for known words).
        val generated = PhoneticSyllableLattice.generate(
            latinWord = lower,
            maxResults = 8,
            enhancedMode = enh.enabled && enh.enableEnhancedLattice,
        )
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

        // Architecture A: Nepal Academy orthographic canonicalization (`hdkey` snapping) bounded to
        // the top non-exact candidates so warm latency stays well under the 5 ms budget.
        if (enh.enabled && enh.enableOrthographicSnap && scores.isNotEmpty()) {
            val topSnapTargets = scores.entries
                .asSequence()
                .filter { it.key !in typedExactly }
                .sortedByDescending { it.value }
                .take(MAX_ORTHOGRAPHIC_SNAP_CANDIDATES)
                .map { it.key to it.value }
                .toList()
            for ((cand, sc) in topSnapTargets) {
                val canonical = NikitInspiredEnhancements.canonicalizeOrthography(cand, lower, lexicon)
                if (canonical != cand) {
                    offer(canonical, sc + 0.12)
                }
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

        // Context-aware Nepali postposition disambiguation: standalone `ma` directly after a
        // nominal head (Devanagari noun/place or Latin English noun like `college ma`, `github ma`,
        // `chitwan ma`, `khaja ma`) strongly favours locative postposition `मा` over pronoun `म`.
        if (lower == "ma" && shouldPreferPostpositionMa(previous)) {
            val baseMa = scores["\u092E\u093E"] ?: 4.0
            val basePronoun = scores["\u092E"] ?: 4.0
            scores["\u092E\u093E"] = maxOf(baseMa, basePronoun) + POSTPOSITION_MA_BOOST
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

        val isNepaliOnlyMode = enh.enabled && enh.mode == TransliterationMode.NEPALI_ONLY
        val curatedEnglish = !isNepaliOnlyMode && lower in EnglishCodeSwitchWords.words
        val personalEnglish = !isNepaliOnlyMode &&
            overlay?.personalWord(token)?.let { !DevanagariUnicodeComposer.containsDevanagari(it.word) } == true
        val engineEnglish = !isNepaliOnlyMode && !curatedEnglish && !personalEnglish && englishEngine != null &&
            lower.length >= MIN_ENGINE_ENGLISH_LENGTH &&
            (englishEngine.isKnownEnglishWord(token) || englishEngine.isKnownEnglishWord(lower.replaceFirstChar { it.uppercaseChar() })) &&
            (allowPossiblyOffensive || !englishEngine.isPossiblyOffensive(token))
        val isEnglish = curatedEnglish || personalEnglish || engineEnglish
        val englishFirst = when {
            isNepaliOnlyMode -> false
            curatedEnglish || personalEnglish -> !hasExplicitNepaliAlias
            engineEnglish -> !hasExplicitNepaliAlias && !hasExactNepaliReading &&
                !(lower.length <= 3 && hasStrongNepaliLooseMatch)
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

    companion object {
        /**
         * Returns the plain ITRANS-like lowercase romanization of a Devanagari [word]
         * (`नमस्ते` -> `namaste`), useful for indexing personal Devanagari words in swipe typing.
         */
        fun romanizeDevanagari(word: String): String = NepaliPhonetics.romanize(word)

        /**
         * Returns curated conversational Romanized Nepali alias tokens (for example `testo`,
         * `yesto`, `vayo`, `xaina`, `hunxa`) used by Architecture A enhancements.
         */
        fun curatedRomanizedAliases(): Set<String> = NikitInspiredEnhancements.directRomanizedAliases()

        /**
         * Returns curated direct Devanagari candidates for a lowercase Romanized token, or `null`
         * when no direct conversational alias exists.
         */
        fun directAliasCandidates(romanizedWord: String): List<String>? =
            NikitInspiredEnhancements.directCandidates(romanizedWord)

        private const val VERBATIM_SCORE = 0.5
        private const val PERSONAL_BOOST = 1.0
        private const val EXTENDED_VOCAB_PENALTY = 0.75
        private const val EXTENDED_VOCAB_LATTICE_PENALTY = 0.45
        private const val EXTENDED_VOCAB_PREFIX_PENALTY = 0.40
        private const val SECONDARY_VARIANT_PENALTY = 0.25
        private const val BOUND_STEM_PENALTY = 1.4
        private const val UNATTESTED_SHORT_EXTENDED_PENALTY = 1.0
        private const val PHONETIC_FIDELITY_WEIGHT = 2.0
        private const val UNREQUESTED_ASPIRATION_PENALTY = 2.5
        private const val PHONETIC_FIDELITY_PIVOT = 0.85
        private const val POSTPOSITION_MA_BOOST = 1.2
        private const val MWE_CONTEXT_LIMIT = 16
        private const val MIN_ENGINE_ENGLISH_LENGTH = 3
        private const val MAX_ORTHOGRAPHIC_SNAP_CANDIDATES = 8
        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val DOMAIN = Regex("^[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+(/\\S*)?$")
        private val CAMEL_CASE = Regex("[a-z][A-Z]")

        /**
         * Identifies bare bound verb roots ending in a trailing virama (`मर्`, `पर्`, `जम्`, `पट्`)
         * originating from dictionary stem tables so they do not outrank standalone Nepali words.
         */
        private fun isDanglingBoundVerbStem(word: String, inCoreLexicon: Boolean): Boolean {
            if (inCoreLexicon || word.length < 2 || word.length > 4) return false
            if (word[word.length - 1] != DevanagariScript.VIRAMA) return false
            val before = word[word.length - 2]
            // Preserve genuine Sanskrit/Nepali virama-final closed classes ending in न्/स्/त्/द्.
            return before != '\u0928' && before != '\u0938' && before != '\u0924' && before != '\u0926'
        }

        /**
         * Identifies unranked 1-2 character reference-dictionary entries (e.g. bare Devanagari
         * alphabet headwords `ठ`, `थ`, `ड`, `ढ` or unattested two-char fragments `था`, `टा`)
         * that were not attested at corpus frequency threshold, so they remain selectable in the
         * strip without hijacking Top-1 over everyday core Nepali words.
         */
        private fun isUnattestedShortExtendedFragment(entry: NepaliCoreLexicon.Entry, inCoreLexicon: Boolean): Boolean {
            return !inCoreLexicon && entry.isExtendedVocabulary && entry.word.length <= 2
        }

        /** Words before `ma` that normally introduce a new clause where pronoun `म` ("I") belongs. */
        private val CLAUSE_INTRODUCERS_BEFORE_PRONOUN_MA: Set<String> = setOf(
            "आज", "भोलि", "हिजो", "पर्सि", "अस्ति", "अहिले", "अब", "पहिले", "पहिला", "सधैं", "सधैँ",
            "अनि", "तर", "र", "वा", "कि", "यदि", "किनभने", "किनकि", "त्यसैले", "यसैले", "त्यसपछि",
            "यसपछि", "नत्र", "जब", "तब", "सायद", "पक्कै", "पक्का", "खासमा", "वास्तवमा", "साँच्चै",
            "हो", "होइन", "हैन", "छ", "छु", "छौ", "छौं", "छन्", "छैन", "थियो", "थिएँ", "भयो",
            "नमस्ते", "नमस्कार", "हजुर", "धन्यवाद", "ल", "अँ", "खै", "अरे", "हस्", "सञ्चै", "सन्चै",
            "ठीक", "ठिक", "ठिकै", "पनि", "त", "न", "नि", "नै", "के", "किन", "कहिले", "कस्तो",
            "कसरी", "कति", "कहाँ", "कता", "मेरो", "तिम्रो", "हाम्रो", "तपाईंको", "को", "का", "की",
            "ले", "लाई", "मा", "बाट", "सँग", "देखि", "सम्म", "तिर", "लागि", "पछि", "अघि", "भन्दा",
            "दाइ", "दिदी", "भाइ", "बहिनी", "साथी", "आमा", "बाबा", "बुवा", "सर", "म्याडम",
        )

        private val LATIN_NON_NOMINAL_BEFORE_MA: Set<String> = setOf(
            "and", "or", "but", "if", "so", "then", "now", "today", "tomorrow", "yes", "no",
            "ok", "okay", "hi", "hello", "hey", "bye", "bro", "sir", "madam", "sorry", "thanks",
            "please", "maybe", "sure", "actually", "basically", "anyway",
        )

        private fun shouldPreferPostpositionMa(previous: String?): Boolean {
            if (previous.isNullOrEmpty()) return false
            val last = previous[previous.length - 1]
            if (last == '।' || last == '.' || last == '?' || last == '!' || last == ',' || last == ';') {
                return false
            }
            if (DevanagariUnicodeComposer.containsDevanagari(previous)) {
                if (previous in CLAUSE_INTRODUCERS_BEFORE_PRONOUN_MA) return false
                // Do not attach postposition `मा` after verb endings (`गर्छु`, `गयो`, `गएँ`, `गर्दै`, `गरेर`, `पर्छ`, `हुन्छ`).
                if (previous.endsWith("छु") || previous.endsWith("छौ") || previous.endsWith("छौं") ||
                    previous.endsWith("छन्") || previous.endsWith("यो") || previous.endsWith("एँ") ||
                    previous.endsWith("दै") || previous.endsWith("एर") || previous.endsWith("होस्") ||
                    previous.endsWith("नु") || previous.endsWith("न") && previous.length <= 4
                ) {
                    return false
                }
                return previous.length >= 2
            }
            val lowerPrev = previous.lowercase()
            return lowerPrev.length >= 2 &&
                lowerPrev.all { it in 'a'..'z' } &&
                lowerPrev !in LATIN_NON_NOMINAL_BEFORE_MA
        }
    }
}
