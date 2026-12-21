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
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.editor.EditorContent
import dev.patrickgold.florisboard.ime.editor.EditorRange
import dev.patrickgold.florisboard.ime.nlp.AksharInputPolicy
import dev.patrickgold.florisboard.ime.nlp.BreakIteratorGroup
import dev.patrickgold.florisboard.ime.nlp.SpellingProvider
import dev.patrickgold.florisboard.ime.nlp.SpellingResult
import dev.patrickgold.florisboard.ime.nlp.SuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.SuggestionProvider
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import dev.patrickgold.florisboard.ime.smartbar.AksharCandidatePresentation
import dev.patrickgold.florisboard.ime.text.gestures.AksharSwipeTypingPolicy
import dev.patrickgold.florisboard.keyboardManager
import org.akshar.linguistics.NepaliCoreLexicon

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

    private val editorInstance by context.editorInstance()
    private val keyboardManager by context.keyboardManager()
    @Volatile
    private var lastContextWordForLearn: String? = null
    private val glideVocabLock = Any()
    @Volatile
    private var cachedGlideLexicon: NepaliCoreLexicon? = null
    @Volatile
    private var cachedGlideEnglish: org.akshar.linguistics.EnglishWordEngine? = null
    @Volatile
    private var cachedGlideOverlayCount: Int = -1
    @Volatile
    private var cachedGlideVocabulary: Map<String, Double> = emptyMap()

    override val providerId: String = ProviderId
    override val forcesSuggestionOn: Boolean get() = true

    override suspend fun create() {
        AksharLinguisticsStore.ensureLoaded(context)
    }

    override suspend fun preload(subtype: Subtype) {
        AksharLinguisticsStore.ensureLoaded(context)
        AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
        ensureGlideVocabulary()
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
        val keyVariation = keyboardManager.activeState.keyVariation
        val inputVariation = editorInstance.activeInfo.inputAttributes.variation
        if (AksharInputPolicy.isPasswordField(keyVariation, inputVariation) ||
            AksharInputPolicy.isEmailField(keyVariation, inputVariation)
        ) {
            return emptyList()
        }
        val allowAutoCommit = AksharInputPolicy.isAutoCommitAllowedForField(keyVariation, inputVariation)
        AksharLinguisticsStore.ensureLoaded(context)
        val limit = maxCandidateCount.coerceIn(1, 8)
        val raw = content.composingText
        val overlay = AksharLinguisticsStore.syncedOverlay(subtype.primaryLocale)
        if (raw.isBlank()) {
            val textBefore = content.textBeforeSelection
            if (!textBefore.endsWith(' ')) return emptyList()
            val (prevWord, prevPrevWord) = extractPreviousTwoWords(textBefore, "")
            lastContextWordForLearn = if (isPrivateSession) null else prevWord
            if (prevWord == null) return emptyList()
            val nextWords = AksharLinguisticsStore.nepaliPredictor.predictNextWords(
                previousNepaliWord = prevWord,
                maxCandidates = limit,
                overlay = overlay,
                allowPossiblyOffensive = allowPossiblyOffensive,
                previousPreviousNepaliWord = prevPrevWord,
            )
            return nextWords.map { candidate ->
                WordSuggestionCandidate(
                    text = candidate.text,
                    secondaryText = null,
                    confidence = candidate.confidence.coerceIn(0.0, 1.0),
                    isEligibleForAutoCommit = false,
                    isEligibleForUserRemoval = !candidate.isVerbatim,
                    sourceProvider = this,
                )
            }
        }
        val (prevWord, prevPrevWord) = extractPreviousTwoWords(content.textBeforeSelection, raw)
        lastContextWordForLearn = if (isPrivateSession) null else prevWord
        val candidates = AksharLinguisticsStore.romanizedTransliterator.transliterate(
            romanizedWord = raw,
            previousNepaliWord = prevWord,
            maxCandidates = limit,
            overlay = overlay,
            allowPossiblyOffensive = allowPossiblyOffensive,
            englishEngine = AksharLinguisticsStore.englishEngine,
            previousPreviousNepaliWord = prevPrevWord,
        )
        return candidates.map { candidate ->
            WordSuggestionCandidate(
                text = candidate.text,
                secondaryText = AksharCandidatePresentation.romanizedSecondaryText(
                    candidateText = candidate.text,
                    rawTyped = raw,
                    isVerbatim = candidate.isVerbatim,
                ),
                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                isEligibleForAutoCommit = allowAutoCommit && candidate.isAutoCommit,
                isEligibleForUserRemoval = !candidate.isVerbatim,
                sourceProvider = this,
                rawTypedText = raw.takeIf { it.isNotBlank() && !candidate.isVerbatim },
            )
        }
    }

    /**
     * Synchronously resolves the top auto-commit transliteration candidate for [content] when
     * Space/Enter/punctuation arrives before an asynchronous [suggest] pass completes (such as
     * rapid physical-keyboard typing). Uses only already-loaded in-memory [AksharLinguisticsStore]
     * state and performs zero disk or database I/O.
     */
    fun resolveAutoCommitCandidateSync(
        content: EditorContent,
        allowPossiblyOffensive: Boolean,
        isPrivateSession: Boolean,
    ): SuggestionCandidate? {
        val keyVariation = keyboardManager.activeState.keyVariation
        val inputVariation = editorInstance.activeInfo.inputAttributes.variation
        if (!AksharInputPolicy.isAutoCommitAllowedForField(keyVariation, inputVariation)) {
            return null
        }
        val raw = content.composingText
        if (raw.isBlank()) return null
        val (prevWord, prevPrevWord) = extractPreviousTwoWords(content.textBeforeSelection, raw)
        if (!isPrivateSession) {
            lastContextWordForLearn = prevWord
        }
        val top = AksharLinguisticsStore.romanizedTransliterator.transliterate(
            romanizedWord = raw,
            previousNepaliWord = prevWord,
            maxCandidates = 4,
            overlay = AksharLinguisticsStore.userOverlay,
            allowPossiblyOffensive = allowPossiblyOffensive,
            englishEngine = AksharLinguisticsStore.englishEngine,
            previousPreviousNepaliWord = prevPrevWord,
        ).firstOrNull() ?: return null
        if (!top.isAutoCommit) return null
        return WordSuggestionCandidate(
            text = top.text,
            secondaryText = AksharCandidatePresentation.romanizedSecondaryText(
                candidateText = top.text,
                rawTyped = raw,
                isVerbatim = top.isVerbatim,
            ),
            confidence = top.confidence.coerceIn(0.0, 1.0),
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = !top.isVerbatim,
            sourceProvider = this,
            rawTypedText = raw.takeIf { it.isNotBlank() && !top.isVerbatim },
        )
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
        if (isPrivateOrSensitiveInput()) return
        val accepted = candidate.text.toString().trim()
        if (accepted.isEmpty()) return
        AksharLinguisticsStore.recordCommittedWord(
            word = accepted,
            isPrivateSession = false,
        )
        val prev = lastContextWordForLearn
        if (prev != null && prev != accepted) {
            AksharLinguisticsStore.recordCommittedBigram(
                previousWord = prev,
                nextWord = accepted,
                isPrivateSession = false,
            )
        }
    }

    private fun isPrivateOrSensitiveInput(): Boolean {
        val activeState = keyboardManager.activeState
        val activeInfo = editorInstance.activeInfo
        return AksharInputPolicy.isPrivateOrSensitiveInput(
            isIncognitoMode = activeState.isIncognitoMode,
            flagNoPersonalizedLearning = activeInfo.imeOptions.flagNoPersonalizedLearning,
            keyVariation = activeState.keyVariation,
            inputVariation = activeInfo.inputAttributes.variation,
        )
    }

    override suspend fun notifySuggestionReverted(subtype: Subtype, candidate: SuggestionCandidate) {
        val rawTyped = (candidate as? WordSuggestionCandidate)?.rawTypedText?.toString()
            ?: candidate.secondaryText?.toString().orEmpty()
        val rejected = candidate.text.toString()
        val isPrivate = isPrivateOrSensitiveInput()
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

    override suspend fun getListOfWords(subtype: Subtype): List<String> {
        AksharLinguisticsStore.ensureLoaded(context)
        return ensureGlideVocabulary().keys.toList()
    }

    override suspend fun getFrequencyForWord(subtype: Subtype, word: String): Double {
        return ensureGlideVocabulary()[word.lowercase()] ?: 0.05
    }

    private fun ensureGlideVocabulary(): Map<String, Double> {
        val currentLexicon = AksharLinguisticsStore.nepaliLexicon
        val currentEnglish = AksharLinguisticsStore.englishEngine
        val overlay = AksharLinguisticsStore.userOverlay
        val overlayCount = overlay.snapshot.personalWords.size + overlay.snapshot.shortcutList.size
        if (cachedGlideLexicon === currentLexicon &&
            cachedGlideEnglish === currentEnglish &&
            cachedGlideOverlayCount == overlayCount &&
            cachedGlideVocabulary.isNotEmpty()
        ) {
            return cachedGlideVocabulary
        }
        return synchronized(glideVocabLock) {
            val latestLexicon = AksharLinguisticsStore.nepaliLexicon
            val latestEnglish = AksharLinguisticsStore.englishEngine
            val latestCount = overlay.snapshot.personalWords.size + overlay.snapshot.shortcutList.size
            if (cachedGlideLexicon === latestLexicon &&
                cachedGlideEnglish === latestEnglish &&
                cachedGlideOverlayCount == latestCount &&
                cachedGlideVocabulary.isNotEmpty()
            ) {
                cachedGlideVocabulary
            } else {
                val built = AksharSwipeTypingPolicy.buildRomanizedGlideVocabulary(
                    lexicon = latestLexicon,
                    englishEngine = latestEnglish,
                    overlay = overlay,
                )
                cachedGlideLexicon = latestLexicon
                cachedGlideEnglish = latestEnglish
                cachedGlideOverlayCount = latestCount
                cachedGlideVocabulary = built
                built
            }
        }
    }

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

    private fun extractPreviousTwoWords(
        textBeforeSelection: String,
        currentComposing: String,
    ): Pair<String?, String?> {
        val prefix = textBeforeSelection.removeSuffix(currentComposing).trimEnd()
        if (prefix.isEmpty()) return null to null
        val breakChars = charArrayOf(' ', '\n', '\t', '.', '।', '॥', ',', '?', '!')
        val lastBreak = prefix.lastIndexOfAny(breakChars)
        val prev = (if (lastBreak >= 0) prefix.substring(lastBreak + 1) else prefix).takeIf { it.isNotBlank() }
        if (prev == null || lastBreak <= 0) return prev to null
        // Stop context across sentence-ending punctuation
        if (prefix[lastBreak] in charArrayOf('.', '।', '॥', '?', '!', '\n')) return prev to null
        val beforePrev = prefix.substring(0, lastBreak).trimEnd()
        if (beforePrev.isEmpty()) return prev to null
        val prevBreak = beforePrev.lastIndexOfAny(breakChars)
        val prevPrev = (if (prevBreak >= 0) beforePrev.substring(prevBreak + 1) else beforePrev).takeIf { it.isNotBlank() }
        return prev to prevPrev
    }
}
