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

import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.utilities.AksharTranslationEngine
import dev.patrickgold.florisboard.ime.utilities.NepaliStickerPacks
import dev.patrickgold.florisboard.ime.utilities.StylishTextStyle
import dev.patrickgold.florisboard.ime.utilities.TranslationDirection
import dev.patrickgold.florisboard.ime.utilities.TranslationMatchType
import dev.patrickgold.florisboard.ime.utilities.TranslationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectionActionsTest {

    private val engine = AksharTranslationEngine(isOfflineEdition = true)

    // ---- Eligibility & privacy gating ----

    @Test
    fun `normal text field with a non-empty selection is allowed`() {
        val ctx = SelectionActionsContext(selectedText = "Namaste")
        assertEquals(SelectionActionsGate.ALLOWED, SelectionActionsPolicy.evaluate(ctx))
        assertTrue(SelectionActionsPolicy.isAllowed(ctx))
    }

    @Test
    fun `empty or blank selections never show the bar`() {
        assertEquals(SelectionActionsGate.NO_SELECTION, SelectionActionsPolicy.evaluate(SelectionActionsContext("")))
        assertEquals(SelectionActionsGate.NO_SELECTION, SelectionActionsPolicy.evaluate(SelectionActionsContext("   \n")))
    }

    @Test
    fun `password and PIN fields are blocked even with a selection`() {
        val ctx = SelectionActionsContext(selectedText = "hunter2", isPasswordField = true)
        assertEquals(SelectionActionsGate.SENSITIVE_FIELD, SelectionActionsPolicy.evaluate(ctx))
        assertFalse(SelectionActionsPolicy.isAllowed(ctx))
    }

    @Test
    fun `number, phone and date fields are blocked`() {
        val ctx = SelectionActionsContext(selectedText = "123456", isNonTextField = true)
        assertEquals(SelectionActionsGate.NON_TEXT_FIELD, SelectionActionsPolicy.evaluate(ctx))
    }

    @Test
    fun `incognito and no-personalized-learning editors are blocked`() {
        assertEquals(
            SelectionActionsGate.INCOGNITO,
            SelectionActionsPolicy.evaluate(SelectionActionsContext("hello", isIncognito = true)),
        )
        assertEquals(
            SelectionActionsGate.INCOGNITO,
            SelectionActionsPolicy.evaluate(SelectionActionsContext("hello", noPersonalizedLearning = true)),
        )
    }

    @Test
    fun `raw input editors are blocked`() {
        assertEquals(
            SelectionActionsGate.RAW_INPUT_EDITOR,
            SelectionActionsPolicy.evaluate(SelectionActionsContext("ls -la", isRawInputEditor = true)),
        )
    }

    @Test
    fun `privacy gates take priority over selection checks`() {
        val ctx = SelectionActionsContext(
            selectedText = "x".repeat(SelectionActionsPolicy.MAX_SELECTION_CHARS + 10),
            isPasswordField = true,
            isIncognito = true,
        )
        assertEquals(SelectionActionsGate.SENSITIVE_FIELD, SelectionActionsPolicy.evaluate(ctx))
        val emptyIncognito = SelectionActionsContext(selectedText = "", isIncognito = true)
        assertEquals(SelectionActionsGate.INCOGNITO, SelectionActionsPolicy.evaluate(emptyIncognito))
    }

    @Test
    fun `very long selections are skipped to keep the UI responsive`() {
        val atLimit = SelectionActionsContext("a".repeat(SelectionActionsPolicy.MAX_SELECTION_CHARS))
        val overLimit = SelectionActionsContext("a".repeat(SelectionActionsPolicy.MAX_SELECTION_CHARS + 1))
        assertTrue(SelectionActionsPolicy.isAllowed(atLimit))
        assertEquals(SelectionActionsGate.SELECTION_TOO_LONG, SelectionActionsPolicy.evaluate(overLimit))
    }

    @Test
    fun `every password variation is detected`() {
        assertTrue(SelectionActionsPolicy.isPasswordVariation(InputAttributes.Variation.PASSWORD))
        assertTrue(SelectionActionsPolicy.isPasswordVariation(InputAttributes.Variation.VISIBLE_PASSWORD))
        assertTrue(SelectionActionsPolicy.isPasswordVariation(InputAttributes.Variation.WEB_PASSWORD))
        for (variation in InputAttributes.Variation.entries) {
            val expected = variation == InputAttributes.Variation.PASSWORD ||
                variation == InputAttributes.Variation.VISIBLE_PASSWORD ||
                variation == InputAttributes.Variation.WEB_PASSWORD
            assertEquals(expected, SelectionActionsPolicy.isPasswordVariation(variation), variation.name)
        }
    }

    @Test
    fun `only plain text editors count as text fields`() {
        assertTrue(SelectionActionsPolicy.isNonTextType(InputAttributes.Type.NUMBER))
        assertTrue(SelectionActionsPolicy.isNonTextType(InputAttributes.Type.PHONE))
        assertTrue(SelectionActionsPolicy.isNonTextType(InputAttributes.Type.DATETIME))
        assertFalse(SelectionActionsPolicy.isNonTextType(InputAttributes.Type.TEXT))
        assertFalse(SelectionActionsPolicy.isNonTextType(InputAttributes.Type.NULL))
    }

    @Test
    fun `actions are offered in sticker, style, translate, convert order`() {
        assertEquals(
            listOf(SelectionAction.STICKER, SelectionAction.STYLE, SelectionAction.TRANSLATE, SelectionAction.CONVERT),
            SelectionAction.ordered,
        )
        assertEquals(SelectionAction.entries.toSet(), SelectionAction.ordered.toSet())
    }

    // ---- Preeti <-> Unicode auto-direction & conversion ----

    @Test
    fun `devanagari selections convert to Preeti and Latin glyph text converts to Unicode`() {
        assertEquals(PreetiConvertDirection.UNICODE_TO_PREETI, SelectionTransforms.detectConvertDirection("नेपाल"))
        assertEquals(PreetiConvertDirection.UNICODE_TO_PREETI, SelectionTransforms.detectConvertDirection("नमस्ते Nepal"))
        assertEquals(PreetiConvertDirection.PREETI_TO_UNICODE, SelectionTransforms.detectConvertDirection("g]kfn"))
        assertEquals(PreetiConvertDirection.PREETI_TO_UNICODE, SelectionTransforms.detectConvertDirection("k|b]z"))
        assertEquals(PreetiConvertDirection.PREETI_TO_UNICODE, SelectionTransforms.detectConvertDirection(""))
    }

    @Test
    fun `direction toggles both ways`() {
        assertEquals(PreetiConvertDirection.UNICODE_TO_PREETI, PreetiConvertDirection.PREETI_TO_UNICODE.toggled())
        assertEquals(PreetiConvertDirection.PREETI_TO_UNICODE, PreetiConvertDirection.UNICODE_TO_PREETI.toggled())
    }

    @Test
    fun `conversion uses the offline Preeti converter in both directions`() {
        assertEquals("नेपाल", SelectionTransforms.convert("g]kfn", PreetiConvertDirection.PREETI_TO_UNICODE))
        assertEquals("g]kfn", SelectionTransforms.convert("नेपाल", PreetiConvertDirection.UNICODE_TO_PREETI))
        val auto = SelectionTransforms.detectConvertDirection("प्रदेश")
        assertEquals("k|b]z", SelectionTransforms.convert("प्रदेश", auto))
        assertEquals("", SelectionTransforms.convert("", PreetiConvertDirection.PREETI_TO_UNICODE))
    }

    // ---- Style ----

    @Test
    fun `style options only include styles that change English text`() {
        val options = SelectionTransforms.styleOptions("Hello")
        assertEquals(StylishTextStyle.entries.size, options.size)
        assertTrue(options.all { (_, converted) -> converted != "Hello" })
    }

    @Test
    fun `pure Devanagari selections have no style options and are never corrupted`() {
        assertTrue(SelectionTransforms.styleOptions("नमस्ते").isEmpty())
        assertTrue(SelectionTransforms.styleOptions("").isEmpty())
        val mixed = SelectionTransforms.styleOptions("Hi नेपाल")
        assertTrue(mixed.isNotEmpty())
        assertTrue(mixed.all { (_, converted) -> converted.endsWith(" नेपाल") })
    }

    // ---- Translate ----

    @Test
    fun `translation offers a replacement for known phrases`() {
        val toEnglish = SelectionTransforms.translate(engine, "नमस्ते", TranslationDirection.AUTO, false, false)
        assertEquals("Hello", SelectionTransforms.translationReplacement(toEnglish))

        val toNepali = SelectionTransforms.translate(engine, "Thank you", TranslationDirection.AUTO, false, false)
        assertEquals("धन्यवाद", SelectionTransforms.translationReplacement(toNepali))
    }

    @Test
    fun `translation is blocked for sensitive and incognito contexts`() {
        val sensitive = SelectionTransforms.translate(engine, "नमस्ते", TranslationDirection.AUTO, true, false)
        assertEquals(TranslationMatchType.BLOCKED_PRIVACY, sensitive.matchType)
        assertNull(SelectionTransforms.translationReplacement(sensitive))

        val incognito = SelectionTransforms.translate(engine, "नमस्ते", TranslationDirection.AUTO, false, true)
        assertEquals(TranslationMatchType.BLOCKED_PRIVACY, incognito.matchType)
        assertNull(SelectionTransforms.translationReplacement(incognito))
    }

    @Test
    fun `not found, blank and identical translations never replace text`() {
        fun result(source: String, translated: String, type: TranslationMatchType) = TranslationResult(
            sourceText = source,
            translatedText = translated,
            detectedDirection = TranslationDirection.ENGLISH_TO_NEPALI,
            providerId = "test",
            providerDisplayName = "Test",
            isOffline = true,
            matchType = type,
        )
        assertNull(SelectionTransforms.translationReplacement(result("zzz", "zzz", TranslationMatchType.NOT_FOUND)))
        assertNull(SelectionTransforms.translationReplacement(result("hi", "   ", TranslationMatchType.EXACT_PHRASE)))
        assertNull(SelectionTransforms.translationReplacement(result("hi", "hi", TranslationMatchType.WORD_BY_WORD)))
        assertEquals(
            "नमस्ते",
            SelectionTransforms.translationReplacement(result("hi", " नमस्ते ", TranslationMatchType.EXACT_PHRASE)),
        )
    }

    // ---- Sticker & preview helpers ----

    @Test
    fun `sticker text is normalized and clamped`() {
        assertEquals("शुभ दशैं", SelectionTransforms.stickerText("  शुभ \n दशैं  "))
        val long = "क".repeat(NepaliStickerPacks.MAX_CUSTOM_TEXT_LENGTH + 20)
        assertEquals(NepaliStickerPacks.MAX_CUSTOM_TEXT_LENGTH, SelectionTransforms.stickerText(long).length)
        assertEquals("", SelectionTransforms.stickerText("   "))
    }

    @Test
    fun `preview labels collapse whitespace and truncate with an ellipsis`() {
        assertEquals("a b", SelectionTransforms.previewLabel("  a \n b "))
        val label = SelectionTransforms.previewLabel("abcdefghij", maxChars = 4)
        assertEquals("abcd\u2026", label)
        assertEquals("", SelectionTransforms.previewLabel("abc", maxChars = 0))
        assertFalse(SelectionTransforms.previewLabel("x".repeat(100)).contains('\u2014'))
    }

    @Test
    fun `preview labels never split a surrogate pair`() {
        val emoji = "\uD83D\uDE00" // one emoji, two UTF-16 units
        val label = SelectionTransforms.previewLabel("ab$emoji$emoji", maxChars = 3)
        assertEquals("ab\u2026", label)
    }

    @Test
    fun `replacement must be meaningful`() {
        assertTrue(SelectionTransforms.isMeaningfulReplacement("a", "b"))
        assertFalse(SelectionTransforms.isMeaningfulReplacement("a", "a"))
        assertFalse(SelectionTransforms.isMeaningfulReplacement("a", " "))
        assertFalse(SelectionTransforms.isMeaningfulReplacement("a", ""))
    }

    @Test
    fun `translate direction chip cycles through all directions`() {
        var dir = TranslationDirection.AUTO
        val seen = mutableListOf<TranslationDirection>()
        repeat(3) {
            dir = SelectionTransforms.nextTranslationDirection(dir)
            seen.add(dir)
        }
        assertEquals(
            listOf(
                TranslationDirection.NEPALI_TO_ENGLISH,
                TranslationDirection.ENGLISH_TO_NEPALI,
                TranslationDirection.AUTO,
            ),
            seen,
        )
    }
}
