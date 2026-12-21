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

import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.editor.OperationUnit
import dev.patrickgold.florisboard.ime.nlp.AksharInputPolicy
import dev.patrickgold.florisboard.ime.nlp.latin.LatinLanguageProvider
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import org.akshar.linguistics.AksharDictionaryLoader
import org.akshar.linguistics.EnglishWordEngine
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.RomanizedNepaliTransliterator
import org.akshar.linguistics.TransliterationEnhancementConfig
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Comprehensive P0 regression test suite verifying that Romanized Nepali transliteration acts
 * as a fundamental input method independent of `TYPE_TEXT_FLAG_NO_SUGGESTIONS`, search IME
 * actions, composition-disabled editors, hidden Smartbar/suggestions, autocorrect toggle,
 * and Incognito mode — while preserving English, sensitive field guards, and other layouts.
 */
class RomanizedSearchInputRegressionTest {

    private companion object {
        private val transliterator: RomanizedNepaliTransliterator by lazy {
            val appDir = listOf(File("."), File("app")).firstOrNull {
                File(it, "src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd").isFile
            } ?: error("Could not locate app directory from ${File(".").absolutePath}")
            val akdBytes = File(appDir, "src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd").readBytes()
            val lexicon = AksharDictionaryLoader.loadNepaliBinaryLexicon(
                bytes = akdBytes,
                base = NepaliCoreLexicon.default(),
                verifyChecksum = true,
            )
            val enTsv = File(appDir, "src/main/assets/ime/dict/en_US/akshar_en_v1.tsv").readText()
            val english = EnglishWordEngine.fromTsv(enTsv)
            RomanizedNepaliTransliterator(
                lexicon = lexicon,
                englishEngine = english,
                enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            )
        }

        private val englishEngine: EnglishWordEngine by lazy {
            val appDir = listOf(File("."), File("app")).firstOrNull {
                File(it, "src/main/assets/ime/dict/en_US/akshar_en_v1.tsv").isFile
            } ?: error("Could not locate app directory from ${File(".").absolutePath}")
            EnglishWordEngine.fromTsv(File(appDir, "src/main/assets/ime/dict/en_US/akshar_en_v1.tsv").readText())
        }
    }

    /**
     * Simulates typing a Romanized phrase character-by-character into an editor whose policy is
     * governed by [AksharInputPolicy] and [RomanizedComposingTracker], ending with either
     * Space, Punctuation, or a Search/Enter submission (no trailing space).
     */
    private fun simulateRomanizedInput(
        phrase: String,
        isRichInputEditor: Boolean,
        flagTextNoSuggestions: Boolean,
        hasValidSelection: Boolean = isRichInputEditor,
        inputType: InputAttributes.Type = InputAttributes.Type.TEXT,
        keyVariation: KeyVariation = KeyVariation.NORMAL,
        inputVariation: InputAttributes.Variation = InputAttributes.Variation.NORMAL,
        submitWithSearchAction: Boolean = true,
        trailingPunctuation: String? = null,
    ): String {
        val providerId = NepaliRomanizedProvider.ProviderId
        val trackRich = AksharInputPolicy.shouldTrackComposingWord(
            isRichInputEditor = isRichInputEditor,
            flagTextNoSuggestions = flagTextNoSuggestions,
            inputType = inputType,
            keyVariation = keyVariation,
            inputVariation = inputVariation,
            suggestionProviderId = providerId,
        )
        val useShadow = AksharInputPolicy.shouldUseShadowComposingFallback(
            isRichInputEditor = isRichInputEditor,
            hasValidSelection = hasValidSelection,
            inputType = inputType,
            keyVariation = keyVariation,
            inputVariation = inputVariation,
            suggestionProviderId = providerId,
        )
        val allowAutoCommit = AksharInputPolicy.isAutoCommitAllowedForField(
            keyVariation = keyVariation,
            inputVariation = inputVariation,
            inputType = inputType,
        )

        val editorText = StringBuilder()
        val shadow = RomanizedComposingTracker()
        var richComposingStart = -1

        fun currentComposing(): String {
            return when {
                trackRich && richComposingStart >= 0 && richComposingStart <= editorText.length -> {
                    editorText.substring(richComposingStart)
                }
                useShadow -> shadow.currentToken
                else -> ""
            }
        }

        fun previousWord(composing: String): String? {
            if (useShadow && !trackRich) return shadow.previousCommittedWord
            val prefix = editorText.toString().removeSuffix(composing).trimEnd()
            if (prefix.isEmpty()) return null
            val idx = prefix.lastIndexOfAny(charArrayOf(' ', '\n', '\t', '.', '।', '॥', ',', '?', '!'))
            return (if (idx >= 0) prefix.substring(idx + 1) else prefix).takeIf { it.isNotBlank() }
        }

        fun commitTopAutoCommitCandidate() {
            if (!allowAutoCommit) return
            val raw = currentComposing()
            if (raw.isEmpty()) return
            val prev = previousWord(raw)
            val top = transliterator.transliterate(
                romanizedWord = raw,
                previousNepaliWord = prev,
                maxCandidates = 4,
                englishEngine = englishEngine,
            ).firstOrNull() ?: return
            if (!top.isAutoCommit) {
                if (useShadow) shadow.onCandidateCommitted(raw)
                richComposingStart = -1
                return
            }
            // Mirrors atomic deleteSurroundingText(raw.length, 0) + commitText(top.text, 1)
            editorText.delete(editorText.length - raw.length, editorText.length)
            editorText.append(top.text)
            richComposingStart = -1
            if (useShadow) shadow.onCandidateCommitted(top.text)
        }

        for (ch in phrase) {
            val s = ch.toString()
            if (ch == ' ') {
                commitTopAutoCommitCandidate()
                editorText.append(' ')
                richComposingStart = -1
                if (useShadow) shadow.onTextCommitted(" ")
            } else {
                val activeComp = currentComposing()
                if (AksharInputPolicy.shouldAutoCommitBeforeChar(s, activeComp, keyVariation, inputVariation, inputType)) {
                    commitTopAutoCommitCandidate()
                }
                if (trackRich) {
                    if (AksharInputPolicy.isRomanizedTokenChar(ch)) {
                        if (richComposingStart < 0) richComposingStart = editorText.length
                    } else {
                        richComposingStart = -1
                    }
                }
                editorText.append(ch)
                if (useShadow) shadow.onTextCommitted(s)
            }
        }

        if (trailingPunctuation != null) {
            val activeComp = currentComposing()
            if (AksharInputPolicy.shouldAutoCommitBeforeChar(
                    trailingPunctuation,
                    activeComp,
                    keyVariation,
                    inputVariation,
                    inputType,
                )
            ) {
                commitTopAutoCommitCandidate()
            }
            editorText.append(trailingPunctuation)
            richComposingStart = -1
            if (useShadow) shadow.onTextCommitted(trailingPunctuation)
        }

        if (submitWithSearchAction) {
            // Mirrors KeyboardManager.handleEnter() committing Romanized before IME_ACTION_SEARCH
            commitTopAutoCommitCandidate()
            if (useShadow) shadow.onReset()
        }

        return editorText.toString()
    }

    @Test
    fun `Romanized Nepali tracks composing words in search and no-suggestions fields across input variations`() {
        val searchAndProseVariations = listOf(
            InputAttributes.Variation.NORMAL,
            InputAttributes.Variation.FILTER,
            InputAttributes.Variation.WEB_EDIT_TEXT,
            InputAttributes.Variation.SHORT_MESSAGE,
            InputAttributes.Variation.LONG_MESSAGE,
            InputAttributes.Variation.PERSON_NAME,
            InputAttributes.Variation.POSTAL_ADDRESS,
            InputAttributes.Variation.EMAIL_SUBJECT,
        )
        for (variation in searchAndProseVariations) {
            for (flagNoSuggestions in listOf(false, true)) {
                assertTrue(
                    AksharInputPolicy.shouldTrackComposingWord(
                        isRichInputEditor = true,
                        flagTextNoSuggestions = flagNoSuggestions,
                        inputType = InputAttributes.Type.TEXT,
                        keyVariation = KeyVariation.NORMAL,
                        inputVariation = variation,
                        suggestionProviderId = NepaliRomanizedProvider.ProviderId,
                    ),
                    "Romanized Nepali must remain active for variation=$variation flagNoSuggestions=$flagNoSuggestions",
                )
                assertEquals(
                    !flagNoSuggestions,
                    AksharInputPolicy.shouldSendEditorComposingSpan(
                        isRichInputEditor = true,
                        flagTextNoSuggestions = flagNoSuggestions,
                    ),
                    "Editor composing span must be skipped when flagNoSuggestions=true to avoid host TextWatcher conflicts",
                )
            }
        }
    }

    @Test
    fun `Facebook and Messenger style no-suggestions search fields transliterate all core Nepali phrases before Search submission`() {
        val searchConfigs = listOf(
            Triple(true, true, InputAttributes.Variation.NORMAL),          // Facebook/Messenger Search (NO_SUGGESTIONS)
            Triple(true, true, InputAttributes.Variation.FILTER),          // Android SearchView / Contacts Filter
            Triple(true, true, InputAttributes.Variation.WEB_EDIT_TEXT),   // Chrome / WebView <input type="search">
            Triple(true, false, InputAttributes.Variation.NORMAL),         // Standard EditText / Compose TextField
            Triple(false, false, InputAttributes.Variation.NORMAL),        // Raw TYPE_NULL custom search editor
        )

        for ((isRich, noSuggestions, variation) in searchConfigs) {
            assertEquals(
                "नमस्ते",
                simulateRomanizedInput("namaste", isRich, noSuggestions, inputVariation = variation),
                "Failed namaste for rich=$isRich noSugg=$noSuggestions var=$variation",
            )
            assertEquals(
                "हाम्रो नेपाल",
                simulateRomanizedInput("hamro nepal", isRich, noSuggestions, inputVariation = variation),
                "Failed hamro nepal for rich=$isRich noSugg=$noSuggestions var=$variation",
            )
            assertEquals(
                "काठमाडौं",
                simulateRomanizedInput("kathmandu", isRich, noSuggestions, inputVariation = variation),
                "Failed kathmandu for rich=$isRich noSugg=$noSuggestions var=$variation",
            )
            assertEquals(
                "नेपाली साहित्य",
                simulateRomanizedInput("nepali sahitya", isRich, noSuggestions, inputVariation = variation),
                "Failed nepali sahitya for rich=$isRich noSugg=$noSuggestions var=$variation",
            )
            assertEquals(
                "म घर जाँदै छु।",
                simulateRomanizedInput(
                    "ma ghar jadai chu",
                    isRich,
                    noSuggestions,
                    inputVariation = variation,
                    submitWithSearchAction = false,
                    trailingPunctuation = "।",
                ),
                "Failed ma ghar jadai chu। for rich=$isRich noSugg=$noSuggestions var=$variation",
            )
        }
    }

    @Test
    fun `selection-less WebView or React Native search editors use shadow composing fallback cleanly`() {
        // Editor is TYPE_CLASS_TEXT, NO_SUGGESTIONS, but reports selection.isNotValid (-1, -1)
        assertTrue(
            AksharInputPolicy.shouldUseShadowComposingFallback(
                isRichInputEditor = true,
                hasValidSelection = false,
                inputType = InputAttributes.Type.TEXT,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.WEB_EDIT_TEXT,
                suggestionProviderId = NepaliRomanizedProvider.ProviderId,
            )
        )
        assertEquals(
            "हाम्रो नेपाल",
            simulateRomanizedInput(
                phrase = "hamro nepal",
                isRichInputEditor = true,
                flagTextNoSuggestions = true,
                hasValidSelection = false,
                inputVariation = InputAttributes.Variation.WEB_EDIT_TEXT,
                submitWithSearchAction = true,
            )
        )
    }

    @Test
    fun `English preservation and mixed Nepali-English search queries stay intact in no-suggestions search fields`() {
        assertEquals(
            "facebook",
            simulateRomanizedInput("facebook", isRichInputEditor = true, flagTextNoSuggestions = true),
        )
        assertEquals(
            "hello youtube",
            simulateRomanizedInput("hello youtube", isRichInputEditor = true, flagTextNoSuggestions = true),
        )
        assertEquals(
            "नेपाल news",
            simulateRomanizedInput("nepal news", isRichInputEditor = true, flagTextNoSuggestions = true),
        )
        assertEquals(
            "काठमाडौं weather",
            simulateRomanizedInput("kathmandu weather", isRichInputEditor = true, flagTextNoSuggestions = true),
        )
    }

    @Test
    fun `sensitive and specialized fields block Romanized transliteration and shadow fallback`() {
        data class ProtectedField(
            val label: String,
            val type: InputAttributes.Type,
            val keyVar: KeyVariation,
            val inputVar: InputAttributes.Variation,
        )

        val protectedFields = listOf(
            ProtectedField("PASSWORD", InputAttributes.Type.TEXT, KeyVariation.PASSWORD, InputAttributes.Variation.PASSWORD),
            ProtectedField("VISIBLE_PASSWORD", InputAttributes.Type.TEXT, KeyVariation.PASSWORD, InputAttributes.Variation.VISIBLE_PASSWORD),
            ProtectedField("WEB_PASSWORD", InputAttributes.Type.TEXT, KeyVariation.PASSWORD, InputAttributes.Variation.WEB_PASSWORD),
            ProtectedField("EMAIL_ADDRESS", InputAttributes.Type.TEXT, KeyVariation.EMAIL_ADDRESS, InputAttributes.Variation.EMAIL_ADDRESS),
            ProtectedField("WEB_EMAIL", InputAttributes.Type.TEXT, KeyVariation.EMAIL_ADDRESS, InputAttributes.Variation.WEB_EMAIL_ADDRESS),
            ProtectedField("URI", InputAttributes.Type.TEXT, KeyVariation.URI, InputAttributes.Variation.URI),
            ProtectedField("NUMBER", InputAttributes.Type.NUMBER, KeyVariation.NORMAL, InputAttributes.Variation.NORMAL),
            ProtectedField("NUMBER_PASSWORD_PIN", InputAttributes.Type.NUMBER, KeyVariation.NORMAL, InputAttributes.Variation.PASSWORD),
            ProtectedField("PHONE", InputAttributes.Type.PHONE, KeyVariation.NORMAL, InputAttributes.Variation.NORMAL),
            ProtectedField("DATETIME", InputAttributes.Type.DATETIME, KeyVariation.NORMAL, InputAttributes.Variation.DATE),
        )

        for (field in protectedFields) {
            assertFalse(
                AksharInputPolicy.isAutoCommitAllowedForField(field.keyVar, field.inputVar, field.type),
                "Auto-commit must be blocked in ${field.label}",
            )
            assertFalse(
                AksharInputPolicy.shouldUseShadowComposingFallback(
                    isRichInputEditor = false,
                    hasValidSelection = false,
                    inputType = field.type,
                    keyVariation = field.keyVar,
                    inputVariation = field.inputVar,
                    suggestionProviderId = NepaliRomanizedProvider.ProviderId,
                ),
                "Shadow fallback must be blocked in ${field.label}",
            )
            assertEquals(
                "namaste",
                simulateRomanizedInput(
                    phrase = "namaste",
                    isRichInputEditor = true,
                    flagTextNoSuggestions = true,
                    inputType = field.type,
                    keyVariation = field.keyVar,
                    inputVariation = field.inputVar,
                    submitWithSearchAction = true,
                ),
                "Raw input must remain untouched in ${field.label}",
            )
        }
    }

    @Test
    fun `non-transliteration layouts remain unaffected and honor flagTextNoSuggestions`() {
        for (providerId in listOf(LatinLanguageProvider.ProviderId, NepaliDevanagariProvider.ProviderId)) {
            assertFalse(AksharInputPolicy.isTransliterationInputMethod(providerId))
            assertFalse(
                AksharInputPolicy.shouldTrackComposingWord(
                    isRichInputEditor = true,
                    flagTextNoSuggestions = true,
                    inputType = InputAttributes.Type.TEXT,
                    keyVariation = KeyVariation.NORMAL,
                    inputVariation = InputAttributes.Variation.NORMAL,
                    suggestionProviderId = providerId,
                ),
                "Optional suggestion provider $providerId must continue honoring flagTextNoSuggestions",
            )
            assertTrue(
                AksharInputPolicy.shouldTrackComposingWord(
                    isRichInputEditor = true,
                    flagTextNoSuggestions = false,
                    inputType = InputAttributes.Type.TEXT,
                    keyVariation = KeyVariation.NORMAL,
                    inputVariation = InputAttributes.Variation.NORMAL,
                    suggestionProviderId = providerId,
                ),
                "Optional suggestion provider $providerId must still work in normal fields",
            )
            assertFalse(
                AksharInputPolicy.shouldUseShadowComposingFallback(
                    isRichInputEditor = false,
                    hasValidSelection = false,
                    inputType = InputAttributes.Type.NULL,
                    keyVariation = KeyVariation.NORMAL,
                    inputVariation = InputAttributes.Variation.NORMAL,
                    suggestionProviderId = providerId,
                ),
                "Shadow composing fallback must only activate for transliteration input methods",
            )
        }
    }

    @Test
    fun `Incognito and flagNoPersonalizedLearning disable learning but keep Romanized transliteration enabled`() {
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = true,
                flagNoPersonalizedLearning = false,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.NORMAL,
            )
        )
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = true,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.FILTER,
            )
        )
        // Transliteration word tracking and auto-commit remain ON in ordinary/search Incognito fields
        assertTrue(
            AksharInputPolicy.shouldTrackComposingWord(
                isRichInputEditor = true,
                flagTextNoSuggestions = true,
                inputType = InputAttributes.Type.TEXT,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.FILTER,
                suggestionProviderId = NepaliRomanizedProvider.ProviderId,
            )
        )
        assertTrue(
            AksharInputPolicy.isAutoCommitAllowedForField(
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.FILTER,
                inputType = InputAttributes.Type.TEXT,
            )
        )
    }

    @Test
    fun `RomanizedComposingTracker tracks multi-word typing, backspace, punctuation, overflow, and reset cleanly`() {
        val tracker = RomanizedComposingTracker()
        assertFalse(tracker.hasActiveToken())
        assertNull(tracker.syntheticEditorContent())

        for (ch in "namaste") {
            tracker.onTextCommitted(ch.toString())
        }
        assertEquals("namaste", tracker.currentToken)
        val content1 = assertNotNull(tracker.syntheticEditorContent())
        assertEquals("namaste", content1.composingText)
        assertEquals("namaste", content1.textBeforeSelection)

        // Backspace trims last char
        tracker.onBackspace(OperationUnit.CHARACTERS)
        assertEquals("namast", tracker.currentToken)
        tracker.onTextCommitted("e")
        assertEquals("namaste", tracker.currentToken)

        // Candidate commit saves previous word for bigram context and clears active token
        tracker.onCandidateCommitted("नमस्ते")
        assertEquals("", tracker.currentToken)
        assertEquals("नमस्ते", tracker.previousCommittedWord)
        assertNull(tracker.syntheticEditorContent())

        // Space preserves previous word, next word carries bigram context
        tracker.onTextCommitted(" ")
        for (ch in "nepal") {
            tracker.onTextCommitted(ch.toString())
        }
        val content2 = assertNotNull(tracker.syntheticEditorContent())
        assertEquals("nepal", content2.composingText)
        assertEquals("नमस्ते nepal", content2.textBeforeSelection)

        // Sentence punctuation clears context
        tracker.onTextCommitted("।")
        assertEquals("", tracker.currentToken)
        assertNull(tracker.previousCommittedWord)

        // Word backspace and reset clear cleanly (layout switch / cursor jump)
        tracker.onTextCommitted("hamro")
        tracker.onBackspace(OperationUnit.WORDS)
        assertFalse(tracker.hasActiveToken())

        tracker.onTextCommitted("kathmandu")
        tracker.onReset()
        assertFalse(tracker.hasActiveToken())
        assertNull(tracker.previousCommittedWord)

        // Exceeding MAX_TOKEN_LENGTH stops tracking safely
        tracker.onTextCommitted("a".repeat(RomanizedComposingTracker.MAX_TOKEN_LENGTH + 5))
        assertFalse(tracker.hasActiveToken())
    }
}
