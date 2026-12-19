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
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.nepali.AksharLinguisticsStore
import dev.patrickgold.florisboard.ime.text.keyboard.TextKey
import dev.patrickgold.florisboard.keyboardManager
import dev.patrickgold.florisboard.nlpManager
import dev.patrickgold.florisboard.subtypeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Handles the [GlideTypingClassifier]. Responsible for linking [GlideTypingGesture.Detector]
 * with [GlideTypingClassifier] while enforcing [AksharSwipeTypingPolicy] layout gating and
 * routing Romanized Nepali glide outputs through Akshar's offline transliterator.
 */
class GlideTypingManager(context: Context) : GlideTypingGesture.Listener {
    companion object {
        private const val MAX_SUGGESTION_COUNT = 8
    }

    private val appContext = context.applicationContext ?: context
    private val prefs by FlorisPreferenceStore
    private val editorInstance by context.editorInstance()
    private val keyboardManager by context.keyboardManager()
    private val nlpManager by context.nlpManager()
    private val subtypeManager by context.subtypeManager()

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var glideTypingClassifier = StatisticalGlideTypingClassifier(context)
    private var lastTime = System.currentTimeMillis()

    override fun onGlideComplete(data: GlideTypingGesture.Detector.PointerData) {
        if (AksharSwipeTypingPolicy.routingModeFor(subtypeManager.activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        updateSuggestionsAsync(MAX_SUGGESTION_COUNT, true) {
            glideTypingClassifier.clear()
        }
    }

    override fun onGlideCancelled() {
        glideTypingClassifier.clear()
    }

    override fun onGlideAddPoint(point: GlideTypingGesture.Detector.Position) {
        if (AksharSwipeTypingPolicy.routingModeFor(subtypeManager.activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        val normalized = GlideTypingGesture.Detector.Position(point.x, point.y)

        this.glideTypingClassifier.addGesturePoint(normalized)

        val time = System.currentTimeMillis()
        if (prefs.glide.showPreview.get() && time - lastTime > prefs.glide.previewRefreshDelay.get()) {
            updateSuggestionsAsync(3, false) {}
            lastTime = time
        }
    }

    /**
     * Change the layout of the internal gesture classifier when glide typing is allowed for the
     * active subtype. Clears any pending gesture state on suppressed layouts (Bakaman / Alphabet).
     */
    fun setLayout(keys: List<TextKey>) {
        val activeSubtype = subtypeManager.activeSubtype
        if (AksharSwipeTypingPolicy.routingModeFor(activeSubtype) == GlideRoutingMode.DISABLED) {
            glideTypingClassifier.clear()
            return
        }
        if (keys.isNotEmpty()) {
            glideTypingClassifier.setLayout(keys, activeSubtype)
        }
    }

    /**
     * Asks gesture classifier for suggestions, routes Romanized Nepali outputs through
     * [AksharSwipeTypingPolicy.resolveGlideSuggestions], and updates the smartbar.
     * Also commits the top candidate if [commit] is set.
     */
    private fun updateSuggestionsAsync(maxSuggestionsToShow: Int, commit: Boolean, callback: (Boolean) -> Unit) {
        val activeSubtype = subtypeManager.activeSubtype
        val routingMode = AksharSwipeTypingPolicy.routingModeFor(activeSubtype)
        if (routingMode == GlideRoutingMode.DISABLED || !glideTypingClassifier.ready) {
            callback.invoke(false)
            return
        }

        val previousWord = extractPreviousWord(editorInstance.activeContent.textBeforeSelection)
        val allowPossiblyOffensive = !prefs.suggestion.blockPossiblyOffensive.get()

        scope.launch(Dispatchers.Default) {
            if (routingMode == GlideRoutingMode.ROMANIZED_NEPALI) {
                AksharLinguisticsStore.ensureLoaded(appContext)
            }
            val rawSuggestions = glideTypingClassifier.getSuggestions(MAX_SUGGESTION_COUNT, true)
            val resolved = AksharSwipeTypingPolicy.resolveGlideSuggestions(
                rawGlideWords = rawSuggestions,
                routingMode = routingMode,
                transliterator = AksharLinguisticsStore.romanizedTransliterator,
                previousNepaliWord = previousWord,
                maxCandidates = MAX_SUGGESTION_COUNT,
                overlay = AksharLinguisticsStore.syncedOverlay(activeSubtype.primaryLocale),
                allowPossiblyOffensive = allowPossiblyOffensive,
                englishEngine = AksharLinguisticsStore.englishEngine,
            )

            withContext(Dispatchers.Main) {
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
                        )
                    }
                } else {
                    emptyList()
                }

                nlpManager.suggestDirectly(suggestionList)
                val primaryCommit = resolved.primaryCommitText
                if (commit && !primaryCommit.isNullOrEmpty()) {
                    if (routingMode == GlideRoutingMode.ROMANIZED_NEPALI) {
                        editorInstance.commitGesture(primaryCommit)
                    } else {
                        keyboardManager.commitGesture(primaryCommit)
                    }
                }
                callback.invoke(true)
            }
        }
    }

    private fun extractPreviousWord(textBeforeSelection: String): String? {
        val trimmed = textBeforeSelection.trimEnd()
        if (trimmed.isEmpty()) return null
        val lastBreak = trimmed.lastIndexOfAny(charArrayOf(' ', '\n', '\t', '।', ',', '?', '!'))
        val token = if (lastBreak >= 0) trimmed.substring(lastBreak + 1) else trimmed
        return token.takeIf { it.isNotBlank() }
    }
}
