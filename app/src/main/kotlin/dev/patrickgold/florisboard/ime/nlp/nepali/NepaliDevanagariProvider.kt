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

package dev.patrickgold.florisboard.ime.nlp.nepali

import android.content.Context
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.editor.EditorContent
import dev.patrickgold.florisboard.ime.editor.EditorRange
import dev.patrickgold.florisboard.ime.nlp.BreakIteratorGroup
import dev.patrickgold.florisboard.ime.nlp.SpellingProvider
import dev.patrickgold.florisboard.ime.nlp.SpellingResult
import dev.patrickgold.florisboard.ime.nlp.SuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.SuggestionProvider
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import dev.patrickgold.florisboard.keyboardManager
import org.akshar.linguistics.DevanagariScript
import org.akshar.linguistics.TransliterationCandidate

/**
 * Conservative Devanagari word completion, spelling-suggestion, and next-word prediction provider
 * for Traditional Nepali Bakaman (बकमान) and Direct Nepali Alphabet typing.
 *
 * Backed by the shared 50,000-word Nepali dictionary (LibreOffice/MPP LGPL-2.1) and the user's
 * personal dictionary overlay. Always remains suggestion-only (`isEligibleForAutoCommit = false`)
 * to preserve traditional typist accuracy, literary forms, and proper nouns.
 */
class NepaliDevanagariProvider(
    private val context: Context,
) : SpellingProvider, SuggestionProvider {
    companion object {
        const val ProviderId = "org.akshar.nlp.providers.nepali.devanagari"
    }

    private val keyboardManager by context.keyboardManager()

    override val providerId: String = ProviderId
    override val forcesSuggestionOn: Boolean get() = false

    override suspend fun create() {
        AksharLinguisticsStore.ensureLoaded(context)
    }

    override suspend fun preload(subtype: Subtype) {
        AksharLinguisticsStore.ensureLoaded(context)
        AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
    }

    override suspend fun destroy() {
        // Shared process-wide structures require no per-provider teardown
    }

    override suspend fun spell(
        subtype: Subtype,
        word: String,
        precedingWords: List<String>,
        followingWords: List<String>,
        maxSuggestionCount: Int,
        allowPossiblyOffensive: Boolean,
        isPrivateSession: Boolean,
    ): SpellingResult {
        AksharLinguisticsStore.ensureLoaded(context)
        val overlay = AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
        if (AksharLinguisticsStore.nepaliAutocorrect.isValidWord(word, overlay)) {
            return SpellingResult.validWord()
        }
        val corrections = AksharLinguisticsStore.nepaliAutocorrect.corrections(
            typed = word,
            maxCandidates = maxSuggestionCount.coerceIn(1, 5),
            allowPossiblyOffensive = allowPossiblyOffensive,
            overlay = overlay,
        ).map { it.word }
        return if (corrections.isNotEmpty()) {
            SpellingResult.typo(corrections.toTypedArray())
        } else {
            SpellingResult.validWord()
        }
    }

    override suspend fun suggest(
        subtype: Subtype,
        content: EditorContent,
        maxCandidateCount: Int,
        allowPossiblyOffensive: Boolean,
        isPrivateSession: Boolean,
    ): List<SuggestionCandidate> {
        AksharLinguisticsStore.ensureLoaded(context)
        val limit = maxCandidateCount.coerceIn(1, 8)
        val composing = content.composingText
        val overlay = AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
        val results: List<TransliterationCandidate> = if (composing.isNotBlank()) {
            val prevWord = extractPreviousWord(content.textBeforeSelection, composing)
            val completions = AksharLinguisticsStore.nepaliPredictor.predictCompletions(
                devanagariPrefix = composing,
                previousNepaliWord = prevWord,
                maxCandidates = limit,
                overlay = overlay,
                allowPossiblyOffensive = allowPossiblyOffensive,
            )
            // Offer conservative Devanagari spelling suggestions (e.g., बिकाश -> विकास) alongside
            // completions when the typed word is not yet in the lexicon, without auto-committing.
            val combined = LinkedHashMap<String, TransliterationCandidate>()
            for (c in completions) {
                combined[c.text] = c
            }
            if (!AksharLinguisticsStore.nepaliAutocorrect.isValidWord(composing, overlay) && composing.length >= 2) {
                val autocorrectSuggestions = AksharLinguisticsStore.nepaliAutocorrect.suggest(
                    typed = composing,
                    previousWord = prevWord,
                    maxCandidates = limit,
                    conservativeAutocorrectOptIn = false,
                    allowPossiblyOffensive = allowPossiblyOffensive,
                    overlay = overlay,
                )
                for (c in autocorrectSuggestions) {
                    if (c.text != composing && !combined.containsKey(c.text)) {
                        combined[c.text] = c.copy(isAutoCommit = false)
                    }
                }
            }
            combined.values.take(limit)
        } else {
            val textBefore = content.textBeforeSelection
            if (textBefore.endsWith(' ')) {
                val prevWord = extractPreviousWord(textBefore, "")
                if (prevWord != null) {
                    AksharLinguisticsStore.nepaliPredictor.predictNextWords(
                        previousNepaliWord = prevWord,
                        maxCandidates = limit,
                        overlay = overlay,
                        allowPossiblyOffensive = allowPossiblyOffensive,
                    )
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
        }
        return results.map { candidate ->
            WordSuggestionCandidate(
                text = candidate.text,
                secondaryText = if (composing.isNotBlank() && candidate.text != composing) composing else null,
                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                // Conservative Bakaman/Devanagari default: suggest only, never force-replace
                isEligibleForAutoCommit = false,
                isEligibleForUserRemoval = !candidate.isVerbatim,
                sourceProvider = this,
            )
        }
    }

    override suspend fun determineLocalComposing(
        subtype: Subtype,
        textBeforeSelection: CharSequence,
        breakIterators: BreakIteratorGroup,
        localLastCommitPosition: Int,
    ): EditorRange {
        val end = textBeforeSelection.length
        if (end == 0) return EditorRange.Unspecified
        val floor = localLastCommitPosition.coerceIn(0, end)
        var start = end
        while (start > floor) {
            val ch = textBeforeSelection[start - 1]
            if (DevanagariScript.isDevanagari(ch) || ch == '\u200D' || ch == '\u200C') {
                start--
            } else {
                break
            }
        }
        return if (start < end) EditorRange(start, end) else EditorRange.Unspecified
    }

    override suspend fun notifySuggestionAccepted(subtype: Subtype, candidate: SuggestionCandidate) {
        // Explicit user additions go through Personal Dictionary; no silent background collection.
    }

    override suspend fun notifySuggestionReverted(subtype: Subtype, candidate: SuggestionCandidate) {
        val rawTyped = candidate.secondaryText?.toString().orEmpty()
        val rejected = candidate.text.toString()
        val isPrivate = keyboardManager.activeState.isIncognitoMode
        if (rawTyped.isNotEmpty() && rejected.isNotEmpty()) {
            AksharLinguisticsStore.recordRejection(
                rawTyped = rawTyped,
                rejectedText = rejected,
                isPrivateSession = isPrivate,
            )
        }
    }

    override suspend fun removeSuggestion(subtype: Subtype, candidate: SuggestionCandidate): Boolean {
        return AksharLinguisticsStore.blockSuggestion(candidate.text.toString())
    }

    override suspend fun getListOfWords(subtype: Subtype): List<String> = emptyList()

    override suspend fun getFrequencyForWord(subtype: Subtype, word: String): Double = 0.0

    private fun extractPreviousWord(textBeforeSelection: String, currentComposing: String): String? {
        val prefix = textBeforeSelection.removeSuffix(currentComposing).trimEnd()
        if (prefix.isEmpty()) return null
        val lastBreak = prefix.lastIndexOfAny(charArrayOf(' ', '\n', '\t', '।', '॥', ',', '?', '!'))
        val token = if (lastBreak >= 0) prefix.substring(lastBreak + 1) else prefix
        return token.takeIf { it.isNotBlank() }
    }
}
