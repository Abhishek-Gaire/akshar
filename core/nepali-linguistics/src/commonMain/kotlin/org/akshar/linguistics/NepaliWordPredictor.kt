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

/**
 * Conservative Devanagari word completion and next-word prediction for the traditional (Bakaman)
 * layout. Suggestions are never auto-committed.
 */
class NepaliWordPredictor(private val lexicon: NepaliCoreLexicon = NepaliCoreLexicon.default()) {

    /**
     * Completions of the Devanagari word being typed. A blank prefix falls back to
     * [predictNextWords] when [previousNepaliWord] is known.
     */
    fun predictCompletions(
        devanagariPrefix: String,
        previousNepaliWord: String? = null,
        maxCandidates: Int = 5,
    ): List<TransliterationCandidate> {
        if (maxCandidates <= 0) return emptyList()
        val prefix = DevanagariUnicodeComposer.normalizeDevanagari(devanagariPrefix.trim())
        val previous = previousNepaliWord?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { DevanagariUnicodeComposer.normalizeDevanagari(it) }
        if (prefix.isEmpty()) {
            return if (previous != null) predictNextWords(previous, maxCandidates) else emptyList()
        }
        if (!DevanagariUnicodeComposer.containsDevanagari(prefix)) return emptyList()

        val scored = lexicon.wordsWithPrefix(prefix).map { e ->
            var s = 2.0 * frequencyNorm(e.frequency)
            if (e.word == prefix) s -= 0.5
            if (previous != null) {
                val bw = lexicon.bigramWeight(previous, e.word)
                if (bw > 0) s += 1.5 + bw / 100.0
            }
            e.word to s
        }.sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })
            .take(maxCandidates)

        val conf = softmax(scored.map { it.second })
        return scored.mapIndexed { i, (w, _) -> TransliterationCandidate(w, conf[i], isAutoCommit = false) }
    }

    /** Words that typically follow [previousNepaliWord], strongest first. */
    fun predictNextWords(previousNepaliWord: String, maxCandidates: Int = 5): List<TransliterationCandidate> {
        if (maxCandidates <= 0) return emptyList()
        val previous = DevanagariUnicodeComposer.normalizeDevanagari(previousNepaliWord.trim())
        if (previous.isEmpty()) return emptyList()
        val next = lexicon.nextWords(previous).take(maxCandidates)
        val total = next.sumOf { it.second }.toDouble()
        return next.map { (w, weight) ->
            TransliterationCandidate(w, if (total > 0) weight / total else 0.0, isAutoCommit = false)
        }
    }
}
