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

package dev.patrickgold.florisboard.ime.smartbar

import dev.patrickgold.florisboard.ime.nlp.ClipboardSuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.EmojiSuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.SuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate

/**
 * Semantic presentation roles for items displayed in [CandidatesRow], enabling crisp visual
 * distinction between auto-commit primary suggestions, secondary suggestions, and verbatim
 * literal tokens while preserving clean readability on narrow (320-360dp) screens.
 */
enum class CandidateVisualRole {
    PRIMARY_AUTO_COMMIT,
    SECONDARY,
    VERBATIM,
    CLIPBOARD,
    EMOJI,
}

object AksharCandidatePresentation {
    private const val VERBATIM_OPEN_QUOTE = "\u201C"
    private const val VERBATIM_CLOSE_QUOTE = "\u201D"

    /**
     * Classifies a [SuggestionCandidate] into its visual and accessibility role.
     */
    fun classifyRole(candidate: SuggestionCandidate): CandidateVisualRole {
        return when (candidate) {
            is ClipboardSuggestionCandidate -> CandidateVisualRole.CLIPBOARD
            is EmojiSuggestionCandidate -> CandidateVisualRole.EMOJI
            else -> when {
                candidate.isEligibleForAutoCommit -> CandidateVisualRole.PRIMARY_AUTO_COMMIT
                candidate is WordSuggestionCandidate &&
                    !candidate.isEligibleForUserRemoval &&
                    candidate.secondaryText.isNullOrBlank() -> CandidateVisualRole.VERBATIM
                else -> CandidateVisualRole.SECONDARY
            }
        }
    }

    /**
     * Formats the display label shown on a candidate chip. Verbatim Latin/Devanagari tokens are
     * wrapped in subtle typographic quotes so users can immediately distinguish "keep literal"
     * from active transliteration or autocorrection suggestions without losing horizontal space.
     */
    fun formatDisplayLabel(
        candidate: SuggestionCandidate,
        role: CandidateVisualRole = classifyRole(candidate),
    ): String {
        val raw = candidate.text.toString()
        return if (role == CandidateVisualRole.VERBATIM && raw.isNotEmpty()) {
            "$VERBATIM_OPEN_QUOTE$raw$VERBATIM_CLOSE_QUOTE"
        } else {
            raw
        }
    }

    /**
     * Determines whether a candidate chip should render its secondary label. On narrow screens in
     * 3-column [CandidatesDisplayMode.CLASSIC] mode, suppressing redundant secondary text on
     * non-primary candidates avoids vertical crowding and clipping of tall Devanagari matras.
     */
    fun shouldShowSecondaryText(
        candidate: SuggestionCandidate,
        role: CandidateVisualRole = classifyRole(candidate),
        displayMode: CandidatesDisplayMode = CandidatesDisplayMode.DYNAMIC,
        totalVisibleCandidates: Int = 1,
    ): Boolean {
        val secondary = candidate.secondaryText?.toString()?.trim().orEmpty()
        if (secondary.isEmpty() || secondary == candidate.text.toString()) {
            return false
        }
        return when (role) {
            CandidateVisualRole.EMOJI -> true
            CandidateVisualRole.PRIMARY_AUTO_COMMIT -> true
            CandidateVisualRole.SECONDARY -> !(displayMode == CandidatesDisplayMode.CLASSIC && totalVisibleCandidates >= 3)
            CandidateVisualRole.VERBATIM, CandidateVisualRole.CLIPBOARD -> false
        }
    }

    /**
     * Formats a concise label for the 1-tap Undo chip after an automatic transliteration or
     * autocorrection commit so both committed and original tokens stay readable on narrow screens.
     */
    fun formatUndoChipSummary(committedText: String, rawTypedText: String, maxTokenChars: Int = 14): String {
        val committed = abbreviate(committedText, maxTokenChars)
        val raw = abbreviate(rawTypedText, maxTokenChars)
        return "$committed \u2192 $raw"
    }

    private fun abbreviate(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        return text.take((maxChars - 1).coerceAtLeast(1)) + "\u2026"
    }
}
