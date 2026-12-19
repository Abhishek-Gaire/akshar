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
import org.akshar.linguistics.EnglishWordEngine
import org.akshar.linguistics.NepaliCoreLexicon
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
     * Romanized Nepali swipe typing on QWERTY keys whose Latin gesture outputs are routed
     * through [RomanizedNepaliTransliterator] to produce ranked Devanagari candidates.
     */
    ROMANIZED_NEPALI,
}

/**
 * A single resolved candidate produced by [AksharSwipeTypingPolicy.resolveGlideSuggestions].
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
 * transliteration.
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
 * Central policy and routing helper for swipe/glide typing across Akshar's keyboard layouts:
 * - Enables and routes glide typing for English QWERTY (`qwerty`) and Romanized Nepali
 *   (`nepali_romanized`), piping Romanized gesture outputs through [RomanizedNepaliTransliterator]
 *   so swiping Romanized Nepali produces ranked Devanagari candidates.
 * - Automatically suppresses glide detection and trails on Traditional Bakaman
 *   (`nepali_bakaman`, `nepali_bakaman_preeti`), Nepali Unicode Phonetic
 *   (`nepali_unicode_phonetic`), and Direct Nepali Alphabet (`nepali_alphabet`)
 *   so rapid multi-key tapping never misfires as an accidental swipe.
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
     * from [lexicon] (plus common bilingual English code-switch words) so the statistical glide
     * classifier can decode Romanized Nepali swipes on `nepali_romanized`.
     */
    fun buildRomanizedGlideVocabulary(
        lexicon: NepaliCoreLexicon,
        maxLexiconEntries: Int = 6000,
    ): Map<String, Double> {
        val vocab = LinkedHashMap<String, Double>()

        fun putIfBetter(rawToken: String, weight: Double) {
            val token = rawToken.trim().lowercase()
            if (token.length !in 2..20) return
            if (!token.all { it in 'a'..'z' }) return
            val clamped = weight.coerceIn(0.05, 1.0)
            val existing = vocab[token]
            if (existing == null || clamped > existing) {
                vocab[token] = clamped
            }
        }

        val limit = maxLexiconEntries.coerceAtLeast(0)
        var processed = 0
        for (entry in lexicon.entries) {
            if (processed >= limit) break
            if (entry.isPossiblyOffensive) continue
            processed++
            val baseWeight = (entry.frequency.coerceIn(1, 1000) / 1000.0).coerceIn(0.08, 1.0)
            for (alias in entry.aliases) {
                putIfBetter(alias, baseWeight)
            }
            val roman = lexicon.romanizationOf(entry.word)
            if (!roman.isNullOrEmpty()) {
                putIfBetter(roman, baseWeight * 0.90)
                if (roman.length >= 3 && roman.endsWith('a')) {
                    putIfBetter(roman.dropLast(1), baseWeight * 0.95)
                }
            }
        }

        for (codeSwitchWord in COMMON_CODE_SWITCH_GLIDE_WORDS) {
            putIfBetter(codeSwitchWord, 0.55)
        }

        return vocab
    }

    /**
     * Resolves raw glide classifier suggestions according to [routingMode].
     *
     * - [GlideRoutingMode.DISABLED]: always returns [ResolvedGlideResult.EMPTY].
     * - [GlideRoutingMode.LATIN_DIRECT]: returns deduplicated direct Latin suggestions.
     * - [GlideRoutingMode.ROMANIZED_NEPALI]: pipes raw Romanized glide outputs through
     *   [transliterator] to produce ranked Devanagari candidates while preserving the verbatim
     *   Latin token as an explicit option.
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
    ): ResolvedGlideResult {
        if (routingMode == GlideRoutingMode.DISABLED || maxCandidates <= 0) {
            return ResolvedGlideResult.EMPTY
        }
        val cleanedRaw = rawGlideWords
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        if (cleanedRaw.isEmpty()) {
            return ResolvedGlideResult.EMPTY
        }

        return when (routingMode) {
            GlideRoutingMode.DISABLED -> ResolvedGlideResult.EMPTY
            GlideRoutingMode.LATIN_DIRECT -> {
                val limited = cleanedRaw.take(maxCandidates)
                val candidates = limited.mapIndexed { index, word ->
                    ResolvedGlideCandidate(
                        text = word,
                        secondaryText = null,
                        confidence = (1.0 - index * 0.08).coerceAtLeast(0.1),
                        isAutoCommit = index == 0,
                        isVerbatim = false,
                    )
                }
                ResolvedGlideResult(
                    primaryCommitText = limited.firstOrNull(),
                    rawSourceText = limited.firstOrNull(),
                    candidates = candidates,
                )
            }
            GlideRoutingMode.ROMANIZED_NEPALI -> {
                val primaryRaw = cleanedRaw.first()
                val merged = LinkedHashMap<String, ResolvedGlideCandidate>()
                var verbatimCandidate: ResolvedGlideCandidate? = null

                // Primary glide hypothesis produces the top ranked Devanagari candidates.
                val primaryTransliterated = transliterator.transliterate(
                    romanizedWord = primaryRaw,
                    previousNepaliWord = previousNepaliWord,
                    maxCandidates = maxCandidates.coerceAtLeast(4),
                    overlay = overlay,
                    allowPossiblyOffensive = allowPossiblyOffensive,
                    englishEngine = englishEngine,
                )
                for (cand in primaryTransliterated) {
                    val resolved = ResolvedGlideCandidate(
                        text = cand.text,
                        secondaryText = AksharCandidatePresentation.romanizedSecondaryText(
                            candidateText = cand.text,
                            rawTyped = primaryRaw,
                            isVerbatim = cand.isVerbatim,
                        ),
                        confidence = cand.confidence.coerceIn(0.0, 1.0),
                        isAutoCommit = cand.isAutoCommit,
                        isVerbatim = cand.isVerbatim,
                    )
                    if (cand.isVerbatim) {
                        if (verbatimCandidate == null) {
                            verbatimCandidate = resolved
                        }
                        if (cand.text.equals(primaryRaw, ignoreCase = true) && merged.isEmpty()) {
                            // Respect English-first code-switch ranking (e.g. "office", "meeting").
                            merged[resolved.text] = resolved
                        }
                    } else if (!merged.containsKey(resolved.text)) {
                        merged[resolved.text] = resolved
                    }
                }

                // Secondary glide hypotheses provide fallback Devanagari candidates if the finger
                // passed near a neighboring key.
                for (altIndex in 1 until cleanedRaw.size.coerceAtMost(3)) {
                    if (merged.size >= maxCandidates) break
                    val altRaw = cleanedRaw[altIndex]
                    val altTransliterated = transliterator.transliterate(
                        romanizedWord = altRaw,
                        previousNepaliWord = previousNepaliWord,
                        maxCandidates = 2,
                        overlay = overlay,
                        allowPossiblyOffensive = allowPossiblyOffensive,
                        englishEngine = englishEngine,
                    )
                    for (cand in altTransliterated) {
                        if (cand.isVerbatim || merged.containsKey(cand.text)) continue
                        merged[cand.text] = ResolvedGlideCandidate(
                            text = cand.text,
                            secondaryText = AksharCandidatePresentation.romanizedSecondaryText(
                                candidateText = cand.text,
                                rawTyped = altRaw,
                                isVerbatim = false,
                            ),
                            confidence = (cand.confidence * 0.75).coerceIn(0.05, 0.95),
                            isAutoCommit = false,
                            isVerbatim = false,
                        )
                        if (merged.size >= maxCandidates) break
                    }
                }

                // Always keep the verbatim Latin token available when slots allow.
                val finalCandidates = merged.values.take(maxCandidates).toMutableList()
                val verbatim = verbatimCandidate ?: ResolvedGlideCandidate(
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

                ResolvedGlideResult(
                    primaryCommitText = finalCandidates.firstOrNull()?.text ?: primaryRaw,
                    rawSourceText = primaryRaw,
                    candidates = finalCandidates,
                )
            }
        }
    }
}
