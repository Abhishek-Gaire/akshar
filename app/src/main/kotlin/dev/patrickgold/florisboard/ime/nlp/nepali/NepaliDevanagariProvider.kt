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
import org.akshar.linguistics.DevanagariScript
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.NepaliWordPredictor

/**
 * Conservative Devanagari word completion and next-word suggestion provider for
 * Traditional Nepali Bakaman (बकमान) and Direct Nepali Alphabet typing.
 *
 * Never enables aggressive auto-commit (`isEligibleForAutoCommit = false` always),
 * preserving traditional typist accuracy and valid literary/proper nouns.
 */
class NepaliDevanagariProvider(
    @Suppress("unused") private val context: Context,
) : SpellingProvider, SuggestionProvider {
    companion object {
        const val ProviderId = "org.akshar.nlp.providers.nepali.devanagari"
    }

    override val providerId: String = ProviderId
    override val forcesSuggestionOn: Boolean get() = false

    private val predictor by lazy { NepaliWordPredictor(NepaliCoreLexicon.default()) }

    override suspend fun create() {
        // Lazy init on first preload or suggestion
    }

    override suspend fun preload(subtype: Subtype) {
        predictor
    }

    override suspend fun destroy() {
        // Pure Kotlin in-memory structures require no manual teardown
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
        return SpellingResult.validWord()
    }

    override suspend fun suggest(
        subtype: Subtype,
        content: EditorContent,
        maxCandidateCount: Int,
        allowPossiblyOffensive: Boolean,
        isPrivateSession: Boolean,
    ): List<SuggestionCandidate> {
        val limit = maxCandidateCount.coerceIn(1, 8)
        val composing = content.composingText
        val results = if (composing.isNotBlank()) {
            val prevWord = extractPreviousWord(content.textBeforeSelection, composing)
            predictor.predictCompletions(
                devanagariPrefix = composing,
                previousNepaliWord = prevWord,
                maxCandidates = limit,
            )
        } else {
            val textBefore = content.textBeforeSelection
            if (textBefore.endsWith(' ')) {
                val prevWord = extractPreviousWord(textBefore, "")
                if (prevWord != null) {
                    predictor.predictNextWords(prevWord, maxCandidates = limit)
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
                secondaryText = null,
                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                // Conservative Bakaman/Devanagari default: suggest only, never force-replace
                isEligibleForAutoCommit = false,
                isEligibleForUserRemoval = false,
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

    override suspend fun notifySuggestionAccepted(subtype: Subtype, candidate: SuggestionCandidate) {}

    override suspend fun notifySuggestionReverted(subtype: Subtype, candidate: SuggestionCandidate) {}

    override suspend fun removeSuggestion(subtype: Subtype, candidate: SuggestionCandidate): Boolean = false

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
