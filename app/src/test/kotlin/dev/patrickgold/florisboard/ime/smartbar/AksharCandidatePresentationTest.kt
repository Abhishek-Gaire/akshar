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

import dev.patrickgold.florisboard.ime.core.AksharDefaultSubtypes
import dev.patrickgold.florisboard.ime.core.AksharSubtypeDisplay
import dev.patrickgold.florisboard.ime.media.emoji.Emoji
import dev.patrickgold.florisboard.ime.nlp.EmojiSuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AksharCandidatePresentationTest {

    @Test
    fun `classifyRole distinguishes primary auto-commit, secondary, verbatim, and emoji`() {
        val primary = WordSuggestionCandidate(
            text = "नमस्ते",
            secondaryText = "namaste",
            confidence = 0.95,
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
        )
        val secondary = WordSuggestionCandidate(
            text = "नमस्कार",
            secondaryText = "namaste",
            confidence = 0.65,
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = true,
        )
        val verbatim = WordSuggestionCandidate(
            text = "namaste",
            secondaryText = null,
            confidence = 0.25,
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = false,
        )
        val emoji = EmojiSuggestionCandidate(
            emoji = Emoji("🙏", "नमस्ते", listOf("namaste")),
            showName = true,
        )

        assertEquals(CandidateVisualRole.PRIMARY_AUTO_COMMIT, AksharCandidatePresentation.classifyRole(primary))
        assertEquals(CandidateVisualRole.SECONDARY, AksharCandidatePresentation.classifyRole(secondary))
        assertEquals(CandidateVisualRole.VERBATIM, AksharCandidatePresentation.classifyRole(verbatim))
        assertEquals(CandidateVisualRole.EMOJI, AksharCandidatePresentation.classifyRole(emoji))
    }

    @Test
    fun `formatDisplayLabel quotes verbatim tokens without altering suggestion labels`() {
        val primary = WordSuggestionCandidate(
            text = "नेपाल",
            secondaryText = "nepal",
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
        )
        val verbatim = WordSuggestionCandidate(
            text = "nepal",
            secondaryText = null,
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = false,
        )

        assertEquals("नेपाल", AksharCandidatePresentation.formatDisplayLabel(primary))
        assertEquals("\u201Cnepal\u201D", AksharCandidatePresentation.formatDisplayLabel(verbatim))
    }

    @Test
    fun `shouldShowSecondaryText prevents narrow-screen crowding in classic 3-column mode`() {
        val primary = WordSuggestionCandidate(
            text = "नमस्ते",
            secondaryText = "namaste",
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
        )
        val secondary = WordSuggestionCandidate(
            text = "नमस्तै",
            secondaryText = "namaste",
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = true,
        )
        val identicalSecondary = WordSuggestionCandidate(
            text = "नेपाल",
            secondaryText = "नेपाल",
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
        )

        assertTrue(
            AksharCandidatePresentation.shouldShowSecondaryText(
                candidate = primary,
                displayMode = CandidatesDisplayMode.CLASSIC,
                totalVisibleCandidates = 3,
            )
        )
        assertFalse(
            AksharCandidatePresentation.shouldShowSecondaryText(
                candidate = secondary,
                displayMode = CandidatesDisplayMode.CLASSIC,
                totalVisibleCandidates = 3,
            )
        )
        assertTrue(
            AksharCandidatePresentation.shouldShowSecondaryText(
                candidate = secondary,
                displayMode = CandidatesDisplayMode.DYNAMIC_SCROLLABLE,
                totalVisibleCandidates = 3,
            )
        )
        assertFalse(
            AksharCandidatePresentation.shouldShowSecondaryText(
                candidate = identicalSecondary,
                displayMode = CandidatesDisplayMode.DYNAMIC,
                totalVisibleCandidates = 2,
            )
        )
    }

    @Test
    fun `duplicate, case-variant, or same-script prefix secondary text is never emitted or rendered`() {
        val caseDuplicate = WordSuggestionCandidate(
            text = "Hello",
            secondaryText = "hello",
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
        )
        val trimmedCaseDuplicate = WordSuggestionCandidate(
            text = "Nepal",
            secondaryText = " nepal ",
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = true,
        )
        val englishPrefixDuplicate = WordSuggestionCandidate(
            text = "hello",
            secondaryText = "hel",
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = true,
        )
        val devanagariPrefixDuplicate = WordSuggestionCandidate(
            text = "नेपाल",
            secondaryText = "नेपा",
            isEligibleForAutoCommit = false,
            isEligibleForUserRemoval = true,
        )
        val cleanSingleLineEnglish = WordSuggestionCandidate(
            text = "because",
            secondaryText = null,
            isEligibleForAutoCommit = true,
            isEligibleForUserRemoval = true,
            rawTypedText = "becuase",
        )
        val emojiWithName = EmojiSuggestionCandidate(
            emoji = Emoji("🙏", "नमस्ते", listOf("namaste")),
            showName = true,
        )

        for (mode in CandidatesDisplayMode.entries) {
            assertFalse(
                AksharCandidatePresentation.shouldShowSecondaryText(caseDuplicate, displayMode = mode),
                "Case-only duplicate must never render secondary text in $mode",
            )
            assertFalse(
                AksharCandidatePresentation.shouldShowSecondaryText(trimmedCaseDuplicate, displayMode = mode),
                "Trimmed case-only duplicate must never render secondary text in $mode",
            )
            assertFalse(
                AksharCandidatePresentation.shouldShowSecondaryText(englishPrefixDuplicate, displayMode = mode),
                "Same-script English prefix must never stack below completion in $mode",
            )
            assertFalse(
                AksharCandidatePresentation.shouldShowSecondaryText(devanagariPrefixDuplicate, displayMode = mode),
                "Same-script Devanagari prefix must never stack below completion in $mode",
            )
            assertFalse(
                AksharCandidatePresentation.shouldShowSecondaryText(cleanSingleLineEnglish, displayMode = mode),
                "Single-line English suggestion must not render secondary text in $mode",
            )
        }

        // rawTypedText remains intact for undo / rejection learning even when secondaryText is null
        assertEquals("becuase", cleanSingleLineEnglish.rawTypedText)

        // Provider-level helper suppresses duplicates and English code-switch matches while keeping cross-script hints
        assertEquals(
            "namaste",
            AksharCandidatePresentation.romanizedSecondaryText("नमस्ते", "namaste", isVerbatim = false),
        )
        assertEquals(
            null,
            AksharCandidatePresentation.romanizedSecondaryText("namaste", "namaste", isVerbatim = true),
        )
        assertEquals(
            null,
            AksharCandidatePresentation.romanizedSecondaryText("Hello", "hello", isVerbatim = false),
        )
        assertEquals(
            null,
            AksharCandidatePresentation.romanizedSecondaryText("office", "office", isVerbatim = false),
        )
        assertEquals(
            null,
            AksharCandidatePresentation.romanizedSecondaryText("meeting", "meet", isVerbatim = false),
        )

        // Emoji name still renders as descriptive secondary text
        assertTrue(AksharCandidatePresentation.shouldShowSecondaryText(emojiWithName))
    }

    @Test
    fun `formatUndoChipSummary formats concise undo text and abbreviates long tokens`() {
        assertEquals(
            "नमस्ते \u2192 namaste",
            AksharCandidatePresentation.formatUndoChipSummary("नमस्ते", "namaste"),
        )
        val longSummary = AksharCandidatePresentation.formatUndoChipSummary(
            committedText = "विश्वविद्यालयहरूमा",
            rawTypedText = "bishwabidyalayaharuma",
            maxTokenChars = 10,
        )
        assertTrue(longSummary.contains("\u2192"))
        assertTrue(longSummary.contains("\u2026"))
        assertTrue(longSummary.length <= 25)
    }

    @Test
    fun `accessibilityLabel provides clean TalkBack descriptions without raw flag emojis`() {
        val subtypes = listOf(
            AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            AksharDefaultSubtypes.ROMANIZED_NEPALI,
            AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
            AksharDefaultSubtypes.ENGLISH_QWERTY,
        )
        for (subtype in subtypes) {
            val label = AksharSubtypeDisplay.accessibilityLabel(subtype)
            assertTrue(label.isNotBlank(), "Accessibility label must not be blank for $subtype")
            assertFalse(label.contains(AksharSubtypeDisplay.FLAG_NEPAL), "TalkBack label should not contain raw flag emoji: $label")
            assertFalse(label.contains(AksharSubtypeDisplay.FLAG_US), "TalkBack label should not contain raw flag emoji: $label")
        }
        assertTrue(AksharSubtypeDisplay.accessibilityLabel(AksharDefaultSubtypes.TRADITIONAL_BAKAMAN).contains("Bakaman"))
        assertTrue(AksharSubtypeDisplay.accessibilityLabel(AksharDefaultSubtypes.ROMANIZED_NEPALI).contains("Romanized"))
        assertTrue(AksharSubtypeDisplay.accessibilityLabel(AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET).contains("Alphabet"))
    }
}
