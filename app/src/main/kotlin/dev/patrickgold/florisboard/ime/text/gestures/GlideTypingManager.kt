/*
 * Copyright (C) 2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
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

import android.content.Context
import android.util.Log
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.nepali.AksharLinguisticsStore
import dev.patrickgold.florisboard.ime.text.keyboard.TextKey
import dev.patrickgold.florisboard.keyboardManager
import dev.patrickgold.florisboard.nlpManager
import dev.patrickgold.florisboard.subtypeManager
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Handles the [StatisticalGlideTypingClassifier]. Responsible for linking
 * [GlideTypingGesture.Detector] with the classifier off the main thread while enforcing
 * [AksharSwipeTypingPolicy] layout gating and fusing Romanized Nepali swipe hypotheses through
 * Akshar's offline Architecture A transliterator (and contextual bigram reranking on English).
 */
class GlideTypingManager(context: Context) : GlideTypingGesture.Listener {
    companion object {
        private const val MAX_SUGGESTION_COUNT = 8
        private const val DEBUG_TAG = "AksharGlide"
    }

    private val appContext = context.applicationContext ?: context
    private val prefs by FlorisPreferenceStore
    private val editorInstance by context.editorInstance()
    private val keyboardManager by context.keyboardManager()
    private val nlpManager by context.nlpManager()
    private val subtypeManager by context.subtypeManager()

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var glideTypingClassifier = StatisticalGlideTypingClassifier(context)
    private val layoutInitSeq = AtomicLong(0L)
    private val gestureEvalSeq = AtomicLong(0L)

    @Volatile
    private var lastPreviewTime = 0L

    override fun onGlideComplete(data: GlideTypingGesture.Detector.PointerData) {
        if (AksharSwipeTypingPolicy.routingModeFor(subtypeManager.activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        data.positions.lastOrNull()?.let { finalPos ->
            glideTypingClassifier.finishGesturePoint(finalPos)
        }
        val snapshot = glideTypingClassifier.snapshotGesture()
        glideTypingClassifier.clear()
        if (snapshot.isEmpty) return
        updateSuggestionsAsync(snapshot, MAX_SUGGESTION_COUNT, commit = true)
    }

    override fun onGlideCancelled() {
        gestureEvalSeq.incrementAndGet()
        glideTypingClassifier.clear()
    }

    override fun onGlideAddPoint(point: GlideTypingGesture.Detector.Position) {
        if (AksharSwipeTypingPolicy.routingModeFor(subtypeManager.activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        val normalized = GlideTypingGesture.Detector.Position(point.x, point.y)
        glideTypingClassifier.addGesturePoint(normalized)

        val time = System.currentTimeMillis()
        if (prefs.glide.showPreview.get() && time - lastPreviewTime > prefs.glide.previewRefreshDelay.get()) {
            val snapshot = glideTypingClassifier.snapshotGesture()
            if (!snapshot.isEmpty) {
                updateSuggestionsAsync(snapshot, maxSuggestionsToShow = 3, commit = false)
                lastPreviewTime = time
            }
        }
    }

    /**
     * Initializes or updates the gesture classifier's key geometry and dictionary vocabulary
     * asynchronously off the main thread once real key bounds have been computed.
     * Clears any pending gesture state on suppressed layouts (Bakaman / Preeti / Phonetic / Alphabet).
     */
    fun setLayout(keys: List<TextKey>) {
        val activeSubtype = subtypeManager.activeSubtype
        if (AksharSwipeTypingPolicy.routingModeFor(activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        if (keys.isEmpty()) return
        val hasBounds = keys.any { it.visibleBounds.width > 0f && it.visibleBounds.height > 0f }
        if (!hasBounds) return

        val keysSnapshot = ArrayList(keys)
        val seq = layoutInitSeq.incrementAndGet()
        scope.launch(Dispatchers.Default) {
            // Ensure full offline English (58k SCOWL) & Nepali (136k AKD1) dictionaries are loaded
            // before building the swipe matcher so cold-start never caches an empty or starter list.
            AksharLinguisticsStore.ensureLoaded(appContext)
            if (layoutInitSeq.get() != seq) return@launch
            glideTypingClassifier.setLayout(keysSnapshot, activeSubtype)
        }
    }

    /**
     * Evaluates [gestureSnapshot] off the main thread, runs contextual English bigram reranking
     * or multi-hypothesis Architecture A Romanized Nepali transliteration fusion, updates the
     * Smartbar with tappable alternatives, and commits the top candidate when [commit] is true.
     */
    private fun updateSuggestionsAsync(
        gestureSnapshot: StatisticalGlideTypingClassifier.Gesture,
        maxSuggestionsToShow: Int,
        commit: Boolean,
    ) {
        val activeSubtype = subtypeManager.activeSubtype
        val routingMode = AksharSwipeTypingPolicy.routingModeFor(activeSubtype)
        if (routingMode == GlideRoutingMode.DISABLED || !glideTypingClassifier.ready) {
            return
        }

        val evalSeq = gestureEvalSeq.incrementAndGet()
        val (prevWord, prevPrevWord) = extractPreviousTwoWords(editorInstance.activeContent.textBeforeSelection)
        val allowPossiblyOffensive = !prefs.suggestion.blockPossiblyOffensive.get()
        val isPrivateSession = keyboardManager.activeState.isIncognitoMode ||
            editorInstance.activeInfo.imeOptions.flagNoPersonalizedLearning
        val privacyDecision = nlpManager.currentPrivacyDecision()
        val canUsePersonalData = privacyDecision.canUsePersonalData

        scope.launch(Dispatchers.Default) {
            AksharLinguisticsStore.ensureLoaded(appContext)
            glideTypingClassifier.ensureWordData(
                subtype = activeSubtype,
                includePersonalData = canUsePersonalData,
            )
            val isRomanized = routingMode == GlideRoutingMode.ROMANIZED_NEPALI
            val keyPathFallback = if (isRomanized) {
                glideTypingClassifier.extractKeyPathFallback(gestureSnapshot)
            } else {
                null
            }
            val scoredHypotheses = glideTypingClassifier.getScoredSuggestionsForGesture(
                gestureSnapshot = gestureSnapshot,
                maxSuggestionCount = MAX_SUGGESTION_COUNT,
                includeKeyPathFallback = isRomanized,
                precomputedKeyPath = keyPathFallback,
                includePersonalData = canUsePersonalData,
            )
            val overlay = if (canUsePersonalData) {
                AksharLinguisticsStore.syncedOverlay(activeSubtype.primaryLocale)
            } else {
                null
            }
            val trace = AksharSwipeTypingPolicy.evaluateScoredGlideSuggestions(
                hypotheses = scoredHypotheses,
                routingMode = routingMode,
                transliterator = AksharLinguisticsStore.romanizedTransliterator,
                previousWord = prevWord,
                previousPreviousWord = prevPrevWord,
                maxCandidates = MAX_SUGGESTION_COUNT,
                overlay = overlay,
                allowPossiblyOffensive = allowPossiblyOffensive,
                englishEngine = AksharLinguisticsStore.englishEngine,
                keyPathFallback = keyPathFallback,
                lexicon = AksharLinguisticsStore.nepaliLexicon,
            )
            if (BuildConfig.DEBUG && commit && !isPrivateSession && canUsePersonalData) {
                val topHyps = trace.classifierHypotheses.take(4).joinToString(",") { h ->
                    "${h.word}:${String.format(Locale.US, "%.2f", h.geometricScore)}"
                }
                Log.d(
                    DEBUG_TAG,
                    "mode=${trace.routingMode} keyPath=${trace.capturedKeyPath} " +
                        "hyps=[$topHyps] roman=${trace.chosenRomanToken} out=${trace.finalOutput}",
                )
            }
            val resolved = trace.resolvedResult

            withContext(Dispatchers.Main) {
                if (!commit && gestureEvalSeq.get() != evalSeq) return@withContext
                val allCandidates = resolved.candidates
                val startIndex = if (commit && allCandidates.isNotEmpty()) 1 else 0
                val endIndex = maxSuggestionsToShow.coerceAtMost(allCandidates.size)
                val suggestionList = if (startIndex < endIndex) {
                    allCandidates.subList(startIndex, endIndex).map { item ->
                        val displayText = if (routingMode == GlideRoutingMode.LATIN_DIRECT) {
                            keyboardManager.fixCase(item.text)
                        } else {
                            item.text
                        }
                        WordSuggestionCandidate(
                            text = displayText,
                            secondaryText = item.secondaryText,
                            confidence = item.confidence,
                            isEligibleForAutoCommit = !commit && item.isAutoCommit,
                            isEligibleForUserRemoval = !item.isVerbatim,
                            rawTypedText = resolved.rawSourceText?.takeIf { !item.isVerbatim },
                        )
                    }
                } else {
                    emptyList()
                }

                val primaryCommit = resolved.primaryCommitText
                if (commit && !primaryCommit.isNullOrEmpty()) {
                    if (routingMode == GlideRoutingMode.ROMANIZED_NEPALI) {
                        editorInstance.commitGesture(primaryCommit)
                    } else {
                        keyboardManager.commitGesture(primaryCommit)
                    }
                }
                nlpManager.suggestDirectly(suggestionList)
            }
        }
    }

    private fun extractPreviousTwoWords(textBeforeSelection: String): Pair<String?, String?> {
        val trimmed = textBeforeSelection.trimEnd()
        if (trimmed.isEmpty()) return null to null
        val breakChars = charArrayOf(' ', '\n', '\t', '.', '।', '॥', ',', '?', '!')
        val lastBreak = trimmed.lastIndexOfAny(breakChars)
        val prev = (if (lastBreak >= 0) trimmed.substring(lastBreak + 1) else trimmed).takeIf { it.isNotBlank() }
        if (prev == null || lastBreak <= 0) return prev to null
        if (trimmed[lastBreak] in charArrayOf('.', '।', '॥', '?', '!', '\n')) return prev to null
        val beforePrev = trimmed.substring(0, lastBreak).trimEnd()
        if (beforePrev.isEmpty()) return prev to null
        val prevBreak = beforePrev.lastIndexOfAny(breakChars)
        val prevPrev = (if (prevBreak >= 0) beforePrev.substring(prevBreak + 1) else beforePrev)
            .takeIf { it.isNotBlank() }
        return prev to prevPrev
    }
}
