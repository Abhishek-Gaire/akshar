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

/**
 * Offline Romanized Nepali transliteration and suggestion provider powered by the
 * shared Kotlin Multiplatform `:core:nepali-linguistics` engine, backed by the verified
 * 50,000-word Nepali dictionary (LibreOffice/MPP LGPL-2.1), 58,000-word English SCOWL
 * dictionary for natural bilingual code-switching, and the user's personal dictionary overlay.
 *
 * Always forces the suggestion strip active ([forcesSuggestionOn] = true) so Latin
 * Romanized keystrokes are transliterated into Devanagari candidates in real time,
 * while preserving verbatim Latin/English tokens for mixed-language typing.
 */
class NepaliRomanizedProvider(
    private val context: Context,
) : SpellingProvider, SuggestionProvider {
    companion object {
        const val ProviderId = "org.akshar.nlp.providers.nepali.romanized"
    }

    private val keyboardManager by context.keyboardManager()

    override val providerId: String = ProviderId
    override val forcesSuggestionOn: Boolean get() = true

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
        if (AksharLinguisticsStore.nepaliAutocorrect.isValidWord(word, overlay) ||
            AksharLinguisticsStore.englishEngine.isKnownEnglishWord(word)
        ) {
            return SpellingResult.validWord()
        }
        val suggestions = AksharLinguisticsStore.nepaliAutocorrect.corrections(
            typed = word,
            maxCandidates = maxSuggestionCount.coerceIn(1, 5),
            allowPossiblyOffensive = allowPossiblyOffensive,
            overlay = overlay,
        ).map { it.word }
        return if (suggestions.isNotEmpty()) {
            SpellingResult.typo(suggestions.toTypedArray())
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
        val raw = content.composingText
        if (raw.isBlank()) return emptyList()
        val prevWord = extractPreviousWord(content.textBeforeSelection, raw)
        val overlay = AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
        val candidates = AksharLinguisticsStore.romanizedTransliterator.transliterate(
            romanizedWord = raw,
            previousNepaliWord = prevWord,
            maxCandidates = maxCandidateCount.coerceIn(1, 8),
            overlay = overlay,
            allowPossiblyOffensive = allowPossiblyOffensive,
            englishEngine = AksharLinguisticsStore.englishEngine,
        )
        return candidates.map { candidate ->
            WordSuggestionCandidate(
                text = candidate.text,
                secondaryText = if (!candidate.isVerbatim) raw else null,
                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                isEligibleForAutoCommit = candidate.isAutoCommit,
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
            if (isRomanizedTokenChar(ch)) {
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
