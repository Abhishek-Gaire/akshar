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

package dev.patrickgold.florisboard.ime.text.gestures

import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.keyboard.KeyboardMode
import dev.patrickgold.florisboard.ime.nlp.nepali.NepaliDevanagariProvider
import dev.patrickgold.florisboard.ime.nlp.nepali.NepaliRomanizedProvider
import dev.patrickgold.florisboard.ime.smartbar.AksharCandidatePresentation
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import org.akshar.linguistics.DevanagariScript
import org.akshar.linguistics.EnglishWordEngine
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.NepaliPhonetics
import org.akshar.linguistics.NikitInspiredEnhancements
import org.akshar.linguistics.RomanizedNepaliTransliterator
import org.akshar.linguistics.UserLexiconOverlay

/**
 * Routing decision for Akshar's swipe/glide typing subsystem.
 */
enum class GlideRoutingMode {
    /**
     * Swipe/glide detection and trail drawing are strictly suppressed (e.g. Traditional
     * Nepali Bakaman, Preeti Half-Shift, Nepali Unicode Phonetic, and Direct Nepali Alphabet
     * layouts).
     */
    DISABLED,

    /**
     * Standard direct Latin swipe typing (e.g. English QWERTY).
     */
    LATIN_DIRECT,

    /**
     * Romanized Nepali swipe typing on QWERTY keys whose Latin gesture hypotheses are fused
     * and reranked with [RomanizedNepaliTransliterator] to produce ranked Devanagari candidates.
     */
    ROMANIZED_NEPALI,
}

/**
 * A single geometric word hypothesis emitted by the gesture classifier with normalized
 * geometric proximity score in `(0.0, 1.0]` (1.0 = best geometric match).
 */
data class ScoredGlideHypothesis(
    val word: String,
    val geometricScore: Double,
)

/**
 * A single resolved candidate produced by [AksharSwipeTypingPolicy.resolveGlideSuggestions]
 * or [AksharSwipeTypingPolicy.resolveScoredGlideSuggestions].
 */
data class ResolvedGlideCandidate(
    val text: String,
    val secondaryText: String?,
    val confidence: Double,
    val isAutoCommit: Boolean,
    val isVerbatim: Boolean,
)

/**
 * Full resolved output of a glide gesture after policy gating and optional Romanized Nepali
 * transliteration fusion.
 */
data class ResolvedGlideResult(
    val primaryCommitText: String?,
    val rawSourceText: String?,
    val candidates: List<ResolvedGlideCandidate>,
) {
    companion object {
        val EMPTY = ResolvedGlideResult(
            primaryCommitText = null,
            rawSourceText = null,
            candidates = emptyList(),
        )
    }
}

/**
 * Central policy, vocabulary builder, and transliteration-aided routing helper for swipe/glide
 * typing across Akshar's keyboard layouts:
 * - Enables and routes glide typing for English QWERTY (`qwerty`) with contextual bigram
 *   reranking, and Romanized Nepali (`nepali_romanized`) with multi-hypothesis Architecture A
 *   transliteration fusion (evaluating geometric swipe candidates + key-path fallback through
 *   [RomanizedNepaliTransliterator] with bigram/trigram Nepali context and English code-switching).
 * - Automatically suppresses glide detection and trails on Traditional Bakaman
 *   (`nepali_bakaman`, `nepali_bakaman_preeti`), Nepali Unicode Phonetic
 *   (`nepali_unicode_phonetic`), and Direct Nepali Alphabet (`nepali_alphabet`)
 *   so dense Devanagari tapping never misfires as an accidental swipe.
 */
object AksharSwipeTypingPolicy {
    val SUPPRESSED_LAYOUT_IDS: Set<String> = setOf(
        "nepali_bakaman",
        "nepali_bakaman_preeti",
        "nepali_unicode_phonetic",
        "nepali_alphabet",
    )

    val ROMANIZED_LAYOUT_IDS: Set<String> = setOf(
        "nepali_romanized",
    )

    val ENGLISH_QWERTY_LAYOUT_IDS: Set<String> = setOf(
        "qwerty",
    )

    private val COMMON_CODE_SWITCH_GLIDE_WORDS: List<String> = listOf(
        "office", "meeting", "phone", "message", "school", "college", "hospital", "photo",
        "video", "time", "sorry", "thanks", "thank", "please", "hello", "good", "morning",
        "night", "today", "tomorrow", "friend", "family", "work", "call", "send", "email",
        "bank", "taxi", "hotel", "room", "water", "tea", "coffee", "food", "happy",
        "birthday", "love", "okay", "wait", "come", "home", "market", "doctor", "police",
        "mobile", "internet", "wifi", "charge", "battery", "ticket", "flight", "airport",
        "number", "address", "check", "confirm", "update", "project", "report", "exam",
        "class", "sir", "madam", "brother", "sister", "uncle", "aunty", "best", "congrats",
        "welcome", "bye", "later", "nepal", "kathmandu", "pokhara", "lalitpur", "bhaktapur",
    )

    /**
     * Determines the glide routing mode for a given character layout ID and optional NLP
     * suggestion provider ID.
     */
    fun routingModeForLayout(
        charactersLayoutId: String,
        suggestionProviderId: String? = null,
    ): GlideRoutingMode {
        val normalizedId = charactersLayoutId.trim().lowercase()
        if (normalizedId in SUPPRESSED_LAYOUT_IDS ||
            suggestionProviderId == NepaliDevanagariProvider.ProviderId
        ) {
            return GlideRoutingMode.DISABLED
        }
        if (normalizedId in ROMANIZED_LAYOUT_IDS ||
            suggestionProviderId == NepaliRomanizedProvider.ProviderId
        ) {
            return GlideRoutingMode.ROMANIZED_NEPALI
        }
        return GlideRoutingMode.LATIN_DIRECT
    }

    /**
     * Determines the glide routing mode for the active [subtype].
     */
    fun routingModeFor(subtype: Subtype): GlideRoutingMode {
        return routingModeForLayout(
            charactersLayoutId = subtype.layoutMap.characters.componentId,
            suggestionProviderId = subtype.nlpProviders.suggestion,
        )
    }

    /**
     * Returns `true` if glide gesture detection and trail drawing should be active right now.
     */
    fun isGlideAllowed(
        subtype: Subtype,
        userGlideEnabled: Boolean,
        isRichInputEditor: Boolean,
        keyVariation: KeyVariation,
        keyboardMode: KeyboardMode,
    ): Boolean {
        if (!userGlideEnabled || !isRichInputEditor) return false
        if (keyVariation == KeyVariation.PASSWORD) return false
        if (keyboardMode != KeyboardMode.CHARACTERS) return false
        return routingModeFor(subtype) != GlideRoutingMode.DISABLED
    }

    /**
     * Builds an offline ASCII Romanized vocabulary map (`word -> normalized frequency in 0.05..1.0`)
     * from the full [lexicon] (including compact `AKD1` binary entries when loaded), Architecture A
     * curated Nepali chat aliases, common informal spelling variants (`chh->x`, `bh->v`, schwa-drop),
     * high-frequency English code-switch words, and the user's personal dictionary overlay.
     */
    fun buildRomanizedGlideVocabulary(
        lexicon: NepaliCoreLexicon,
        maxLexiconEntries: Int = 12_000,
        englishEngine: EnglishWordEngine? = null,
        maxEnglishWords: Int = 4_000,
        overlay: UserLexiconOverlay? = null,
    ): Map<String, Double> {
        val vocab = LinkedHashMap<String, Double>(20_000)

        fun putIfBetter(rawToken: String, weight: Double) {
            val token = rawToken.trim().lowercase()
            if (token.length !in 2..20) return
            for (i in token.indices) {
                if (token[i] !in 'a'..'z') return
            }
            val clamped = weight.coerceIn(0.05, 1.0)
            val existing = vocab[token]
            if (existing == null || clamped > existing) {
                vocab[token] = clamped
            }
        }

        fun addInformalRomanVariants(roman: String, baseWeight: Double) {
            putIfBetter(roman, baseWeight)
            if (roman.length >= 3 && roman.endsWith('a')) {
                putIfBetter(roman.dropLast(1), baseWeight * 0.96)
            }
            if (roman.contains("chh")) {
                val xForm = roman.replace("chh", "x")
                putIfBetter(xForm, baseWeight * 0.92)
                if (xForm.length >= 3 && xForm.endsWith('a')) {
                    putIfBetter(xForm.dropLast(1), baseWeight * 0.90)
                }
                val chForm = roman.replace("chh", "ch")
                putIfBetter(chForm, baseWeight * 0.90)
            }
            if (roman.startsWith("bh") && roman.length >= 4) {
                val vForm = "v" + roman.substring(2)
                putIfBetter(vForm, baseWeight * 0.90)
                if (vForm.endsWith('a')) {
                    putIfBetter(vForm.dropLast(1), baseWeight * 0.88)
                }
            }
        }

        val limit = maxLexiconEntries.coerceAtLeast(0)
        val topEntries = if (limit > 0) lexicon.topEntries(limit) else emptyList()
        for (entry in topEntries) {
            if (entry.isPossiblyOffensive) continue
            val baseWeight = (entry.frequency.coerceIn(1, 1000) / 1000.0).coerceIn(0.08, 1.0)
            for (alias in entry.aliases) {
                putIfBetter(alias, baseWeight)
            }
            val roman = lexicon.romanizationOf(entry.word)
            if (!roman.isNullOrEmpty()) {
                addInformalRomanVariants(roman, baseWeight * 0.92)
            }
        }

        // Include curated Architecture A conversational Nepali Romanized aliases
        // (e.g., testo, yesto, vayo, xaina, hunxa, garirako, garchu, sanchai, dhanyabad).
        for (alias in NikitInspiredEnhancements.directRomanizedAliases()) {
            putIfBetter(alias, 0.78)
        }

        // Bilingual code-switching English vocabulary so common English words swipe cleanly
        // without switching away from Romanized Nepali.
        if (englishEngine != null && maxEnglishWords > 0) {
            for ((enWord, enWeight) in englishEngine.topWords(limit = maxEnglishWords)) {
                // Slightly discount English prior vs core Nepali so Nepali words win on close ties,
                // while strong English geometric matches still surface cleanly.
                putIfBetter(enWord, (enWeight * 0.72).coerceIn(0.08, 0.72))
            }
        }
        for (codeSwitchWord in COMMON_CODE_SWITCH_GLIDE_WORDS) {
            putIfBetter(codeSwitchWord, 0.58)
        }

        // Personal dictionary words and shortcuts
        if (overlay != null) {
            val snap = overlay.snapshot
            for (pw in snap.personalWords) {
                val word = pw.word.trim()
                if (word.isEmpty()) continue
                val pwWeight = (pw.frequency.coerceIn(1, 1000) / 1000.0).coerceIn(0.65, 1.0)
                if (DevanagariScript.isDevanagari(word[0])) {
                    val roman = NepaliPhonetics.romanize(word)
                    if (roman.isNotEmpty()) {
                        addInformalRomanVariants(roman, pwWeight)
                    }
                } else {
                    putIfBetter(word, pwWeight)
                }
            }
            for (sc in snap.shortcutList) {
                putIfBetter(sc.shortcut, 0.80)
            }
        }

        return vocab
    }

    /**
     * Resolves raw glide classifier suggestions according to [routingMode].
     * Delegates to [resolveScoredGlideSuggestions] with descending rank priors.
     */
    fun resolveGlideSuggestions(
        rawGlideWords: List<String>,
        routingMode: GlideRoutingMode,
        transliterator: RomanizedNepaliTransliterator,
        previousNepaliWord: String? = null,
        maxCandidates: Int = 8,
        overlay: UserLexiconOverlay? = null,
        allowPossiblyOffensive: Boolean = false,
        englishEngine: EnglishWordEngine? = null,
        previousPreviousNepaliWord: String? = null,
        keyPathFallback: String? = null,
        lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default(),
    ): ResolvedGlideResult {
        val scored = rawGlideWords.mapIndexed { index, word ->
            ScoredGlideHypothesis(
                word = word,
                geometricScore = (1.0 - index * 0.08).coerceAtLeast(0.30),
            )
        }
        return resolveScoredGlideSuggestions(
            hypotheses = scored,
            routingMode = routingMode,
            transliterator = transliterator,
            previousWord = previousNepaliWord,
            previousPreviousWord = previousPreviousNepaliWord,
            maxCandidates = maxCandidates,
            overlay = overlay,
            allowPossiblyOffensive = allowPossiblyOffensive,
            englishEngine = englishEngine,
            keyPathFallback = keyPathFallback,
            lexicon = lexicon,
        )
    }

    /**
     * Resolves scored geometric swipe hypotheses with contextual English bigram reranking
     * ([GlideRoutingMode.LATIN_DIRECT]) or multi-hypothesis transliteration-aided fusion
     * ([GlideRoutingMode.ROMANIZED_NEPALI]).
     */
    fun resolveScoredGlideSuggestions(
        hypotheses: List<ScoredGlideHypothesis>,
        routingMode: GlideRoutingMode,
        transliterator: RomanizedNepaliTransliterator,
        previousWord: String? = null,
        previousPreviousWord: String? = null,
        maxCandidates: Int = 8,
        overlay: UserLexiconOverlay? = null,
        allowPossiblyOffensive: Boolean = false,
        englishEngine: EnglishWordEngine? = null,
        keyPathFallback: String? = null,
        lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default(),
    ): ResolvedGlideResult {
        if (routingMode == GlideRoutingMode.DISABLED || maxCandidates <= 0) {
            return ResolvedGlideResult.EMPTY
        }
        val cleaned = LinkedHashMap<String, ScoredGlideHypothesis>()
        for (h in hypotheses) {
            val w = h.word.trim()
            if (w.isEmpty()) continue
            val key = w.lowercase()
            val clamped = h.geometricScore.coerceIn(0.05, 1.0)
            val prev = cleaned[key]
            if (prev == null || clamped > prev.geometricScore) {
                cleaned[key] = ScoredGlideHypothesis(w, clamped)
            }
        }
        val orderedHypotheses = cleaned.values.sortedByDescending { it.geometricScore }
        val fallbackToken = keyPathFallback?.trim()?.lowercase()
            ?.takeIf { it.length in 2..20 && it.all { ch -> ch in 'a'..'z' } }

        if (orderedHypotheses.isEmpty() && (routingMode != GlideRoutingMode.ROMANIZED_NEPALI || fallbackToken == null)) {
            return ResolvedGlideResult.EMPTY
        }

        return when (routingMode) {
            GlideRoutingMode.DISABLED -> ResolvedGlideResult.EMPTY
            GlideRoutingMode.LATIN_DIRECT -> {
                resolveEnglishGlide(
                    hypotheses = orderedHypotheses,
                    previousWord = previousWord,
                    maxCandidates = maxCandidates,
                    englishEngine = englishEngine,
                )
            }
            GlideRoutingMode.ROMANIZED_NEPALI -> {
                resolveRomanizedNepaliGlide(
                    hypotheses = orderedHypotheses,
                    transliterator = transliterator,
                    previousNepaliWord = previousWord,
                    previousPreviousNepaliWord = previousPreviousWord,
                    maxCandidates = maxCandidates,
                    overlay = overlay,
                    allowPossiblyOffensive = allowPossiblyOffensive,
                    englishEngine = englishEngine,
                    keyPathFallback = fallbackToken,
                    lexicon = lexicon,
                )
            }
        }
    }

    private fun resolveEnglishGlide(
        hypotheses: List<ScoredGlideHypothesis>,
        previousWord: String?,
        maxCandidates: Int,
        englishEngine: EnglishWordEngine?,
    ): ResolvedGlideResult {
        if (hypotheses.isEmpty()) return ResolvedGlideResult.EMPTY
        val prev = previousWord?.trim()?.takeIf { it.isNotEmpty() }
        val reranked = hypotheses.map { h ->
            val bgBonus = if (prev != null && englishEngine != null) {
                val bg = englishEngine.bigramWeight(prev, h.word)
                if (bg > 0) (bg / 1000.0).coerceIn(0.04, 0.18) else 0.0
            } else {
                0.0
            }
            h.word to (h.geometricScore + bgBonus).coerceIn(0.05, 1.18)
        }.sortedByDescending { it.second }

        val topScore = reranked.first().second.coerceAtLeast(1e-6)
        val limited = reranked.take(maxCandidates)
        val candidates = limited.mapIndexed { index, (word, score) ->
            ResolvedGlideCandidate(
                text = word,
                secondaryText = null,
                confidence = (score / topScore).coerceIn(0.1, 1.0),
                isAutoCommit = index == 0,
                isVerbatim = false,
            )
        }
        return ResolvedGlideResult(
            primaryCommitText = limited.firstOrNull()?.first,
            rawSourceText = limited.firstOrNull()?.first,
            candidates = candidates,
        )
    }

    private fun resolveRomanizedNepaliGlide(
        hypotheses: List<ScoredGlideHypothesis>,
        transliterator: RomanizedNepaliTransliterator,
        previousNepaliWord: String?,
        previousPreviousNepaliWord: String?,
        maxCandidates: Int,
        overlay: UserLexiconOverlay?,
        allowPossiblyOffensive: Boolean,
        englishEngine: EnglishWordEngine?,
        keyPathFallback: String?,
        lexicon: NepaliCoreLexicon,
    ): ResolvedGlideResult {
        val evalList = ArrayList<ScoredGlideHypothesis>(6)
        evalList.addAll(hypotheses.take(5))
        if (keyPathFallback != null && evalList.none { it.word.equals(keyPathFallback, ignoreCase = true) }) {
            // Add the direct key-path fallback when the geometric dictionary missed an OOV Nepali word.
            val fallbackGeo = if (evalList.isEmpty()) 0.70 else 0.42
            evalList.add(ScoredGlideHypothesis(keyPathFallback, fallbackGeo))
        }
        if (evalList.isEmpty()) return ResolvedGlideResult.EMPTY

        val primaryRaw = evalList.first().word

        data class ScoredCandidate(
            val text: String,
            val sourceRaw: String,
            val fusedScore: Double,
            val transliterationConfidence: Double,
            val isAutoCommit: Boolean,
            val isVerbatim: Boolean,
        )

        val bestByText = LinkedHashMap<String, ScoredCandidate>()
        var primaryVerbatim: ResolvedGlideCandidate? = null
        var preservePrimaryEnglishAtTop = false

        for ((hypIndex, hyp) in evalList.withIndex()) {
            val maxForHyp = if (hypIndex == 0) maxCandidates.coerceAtLeast(4) else 3
            val transliterated = transliterator.transliterate(
                romanizedWord = hyp.word,
                previousNepaliWord = previousNepaliWord,
                maxCandidates = maxForHyp,
                overlay = overlay,
                allowPossiblyOffensive = allowPossiblyOffensive,
                englishEngine = englishEngine,
                previousPreviousNepaliWord = previousPreviousNepaliWord,
            )
            if (transliterated.isEmpty()) continue

            val firstCand = transliterated.first()
            if (hypIndex == 0 && firstCand.isVerbatim && firstCand.text.equals(hyp.word, ignoreCase = true)) {
                preservePrimaryEnglishAtTop = true
            }

            for ((rankInHyp, cand) in transliterated.withIndex()) {
                val conf = cand.confidence.coerceIn(0.05, 1.0)
                if (cand.isVerbatim) {
                    if (hypIndex == 0 && primaryVerbatim == null) {
                        primaryVerbatim = ResolvedGlideCandidate(
                            text = cand.text,
                            secondaryText = null,
                            confidence = conf,
                            isAutoCommit = cand.isAutoCommit,
                            isVerbatim = true,
                        )
                    }
                    if (hypIndex == 0 && preservePrimaryEnglishAtTop && cand.text.equals(hyp.word, ignoreCase = true)) {
                        val englishScore = hyp.geometricScore * 1.15 + 0.15
                        val existing = bestByText[cand.text]
                        if (existing == null || englishScore > existing.fusedScore) {
                            bestByText[cand.text] = ScoredCandidate(
                                text = cand.text,
                                sourceRaw = hyp.word,
                                fusedScore = englishScore,
                                transliterationConfidence = conf,
                                isAutoCommit = false,
                                isVerbatim = true,
                            )
                        }
                    }
                    continue
                }

                // Multi-hypothesis transliteration fusion:
                // Reward geometric proximity AND attested Nepali lexicon/alias/personal words +
                // bigram/trigram context so a close geometric runner-up (e.g. "ramro" -> "राम्रो")
                // beats an unattested OOV lattice guess from a slightly grazed path ("ramto").
                val rankDecay = 1.0 - (rankInHyp * 0.08).coerceAtMost(0.32)
                val lexEntry = lexicon.entry(cand.text)
                val directAliases = NikitInspiredEnhancements.directCandidates(hyp.word.lowercase())
                val isDirectAlias = directAliases != null && cand.text in directAliases
                val isPersonal = overlay?.isPersonalWord(cand.text) == true
                val attestationBonus = when {
                    isPersonal -> 0.24
                    isDirectAlias -> 0.22
                    lexEntry != null && !lexEntry.isExtendedVocabulary ->
                        0.18 + 0.06 * (lexEntry.frequency.coerceIn(1, 1000) / 1000.0)
                    lexEntry != null -> 0.08
                    else -> 0.0
                }
                val contextBonus = if (!previousNepaliWord.isNullOrBlank()) {
                    val bg = lexicon.bigramWeight(previousNepaliWord, cand.text)
                    val tg = if (!previousPreviousNepaliWord.isNullOrBlank()) {
                        lexicon.trigramWeight(previousPreviousNepaliWord, previousNepaliWord, cand.text)
                    } else {
                        0
                    }
                    ((bg + tg * 1.5) / 1000.0).coerceIn(0.0, 0.14)
                } else {
                    0.0
                }
                val primaryGeoTiebreak = if (hypIndex == 0) 0.03 else 0.0
                val fused = (hyp.geometricScore * (0.50 + 0.50 * conf) * rankDecay) +
                    attestationBonus +
                    contextBonus +
                    primaryGeoTiebreak

                val existing = bestByText[cand.text]
                if (existing == null || fused > existing.fusedScore) {
                    bestByText[cand.text] = ScoredCandidate(
                        text = cand.text,
                        sourceRaw = hyp.word,
                        fusedScore = fused,
                        transliterationConfidence = conf,
                        isAutoCommit = cand.isAutoCommit,
                        isVerbatim = false,
                    )
                }
            }
        }

        val ranked = bestByText.values.sortedByDescending { it.fusedScore }
        val topFused = ranked.firstOrNull()?.fusedScore?.coerceAtLeast(1e-6) ?: 1.0
        val finalCandidates = ranked.take(maxCandidates).mapIndexed { idx, item ->
            ResolvedGlideCandidate(
                text = item.text,
                secondaryText = AksharCandidatePresentation.romanizedSecondaryText(
                    candidateText = item.text,
                    rawTyped = item.sourceRaw,
                    isVerbatim = item.isVerbatim,
                ),
                confidence = (item.fusedScore / topFused).coerceIn(0.05, 1.0),
                isAutoCommit = idx == 0 && item.isAutoCommit,
                isVerbatim = item.isVerbatim,
            )
        }.toMutableList()

        val verbatim = primaryVerbatim ?: ResolvedGlideCandidate(
            text = primaryRaw,
            secondaryText = null,
            confidence = 0.1,
            isAutoCommit = false,
            isVerbatim = true,
        )
        if (finalCandidates.none { it.text == verbatim.text }) {
            if (finalCandidates.size >= maxCandidates && maxCandidates >= 2) {
                finalCandidates[finalCandidates.lastIndex] = verbatim
            } else if (finalCandidates.size < maxCandidates) {
                finalCandidates.add(verbatim)
            }
        }

        val winningSourceRaw = ranked.firstOrNull()?.sourceRaw ?: primaryRaw
        return ResolvedGlideResult(
            primaryCommitText = finalCandidates.firstOrNull()?.text ?: primaryRaw,
            rawSourceText = winningSourceRaw,
            candidates = finalCandidates,
        )
    }
}
