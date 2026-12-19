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
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.RomanizedNepaliTransliterator

/**
 * Offline Romanized Nepali transliteration and suggestion provider powered by the
 * shared Kotlin Multiplatform `:core:nepali-linguistics` engine.
 *
 * Always forces the suggestion strip active ([forcesSuggestionOn] = true) so Latin
 * Romanized keystrokes are transliterated into Devanagari candidates in real time,
 * while preserving verbatim Latin/English tokens for mixed-language typing.
 */
class NepaliRomanizedProvider(
    @Suppress("unused") private val context: Context,
) : SpellingProvider, SuggestionProvider {
    companion object {
        const val ProviderId = "org.akshar.nlp.providers.nepali.romanized"
    }

    override val providerId: String = ProviderId
    override val forcesSuggestionOn: Boolean get() = true

    private val transliterator by lazy { RomanizedNepaliTransliterator(NepaliCoreLexicon.default()) }

    override suspend fun create() {
        // Warm lazy lexicon on first preload or suggestion
    }

    override suspend fun preload(subtype: Subtype) {
        transliterator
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
        val raw = content.composingText
        if (raw.isBlank()) return emptyList()
        val prevWord = extractPreviousWord(content.textBeforeSelection, raw)
        val candidates = transliterator.transliterate(
            romanizedWord = raw,
            previousNepaliWord = prevWord,
            maxCandidates = maxCandidateCount.coerceIn(1, 8),
        )
        return candidates.map { candidate ->
            WordSuggestionCandidate(
                text = candidate.text,
                secondaryText = if (!candidate.isVerbatim) raw else null,
                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                isEligibleForAutoCommit = candidate.isAutoCommit,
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
            if (isRomanizedTokenChar(ch)) {
                start--
            } else {
                break
            }
        }
        return if (start < end) EditorRange(start, end) else EditorRange.Unspecified
    }

    override suspend fun notifySuggestionAccepted(subtype: Subtype, candidate: SuggestionCandidate) {
        // Local personalization hook (Week 2, respects isPrivateSession)
    }

    override suspend fun notifySuggestionReverted(subtype: Subtype, candidate: SuggestionCandidate) {
        // Rejection learning hook (Week 2)
    }

    override suspend fun removeSuggestion(subtype: Subtype, candidate: SuggestionCandidate): Boolean = false

    override suspend fun getListOfWords(subtype: Subtype): List<String> = emptyList()

    override suspend fun getFrequencyForWord(subtype: Subtype, word: String): Double = 0.0

    private fun isRomanizedTokenChar(ch: Char): Boolean {
        return (ch in 'a'..'z') ||
            (ch in 'A'..'Z') ||
            (ch in '0'..'9') ||
            ch == '\'' ||
            ch == '*' ||
            ch == '^' ||
            ch == '@' ||
            ch == '#' ||
            ch == '.' ||
            ch == '_' ||
            ch == '-' ||
            ch == ':' ||
            ch == '/'
    }

    private fun extractPreviousWord(textBeforeSelection: String, currentComposing: String): String? {
        val prefix = textBeforeSelection.removeSuffix(currentComposing).trimEnd()
        if (prefix.isEmpty()) return null
        val lastSpace = prefix.lastIndexOfAny(charArrayOf(' ', '\n', '\t', '।', ',', '?', '!'))
        val token = if (lastSpace >= 0) prefix.substring(lastSpace + 1) else prefix
        return token.takeIf { it.isNotBlank() }
    }
}
