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

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.patrickgold.florisboard.ime.editor.FlorisEditorInfo
import dev.patrickgold.florisboard.ime.editor.ImeOptions
import dev.patrickgold.florisboard.ime.nlp.AksharInputPolicy
import dev.patrickgold.florisboard.ime.nlp.latin.LatinLanguageProvider
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android instrumentation test verifying real [EditorInfo] flag parsing ([FlorisEditorInfo],
 * [InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS], [InputType.TYPE_TEXT_VARIATION_FILTER],
 * [EditorInfo.IME_ACTION_SEARCH]) and end-to-end offline transliteration using the APK's
 * bundled `akshar_ne_v1.akd` and `akshar_en_v1.tsv` dictionaries on Android.
 */
@RunWith(AndroidJUnit4::class)
class RomanizedSearchInputInstrumentedTest {

    @Test
    fun searchFieldsWithNoSuggestionsRemainEnabledForRomanizedNepaliOnAndroid() {
        val searchEditorInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_VARIATION_FILTER
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            initialSelStart = 0
            initialSelEnd = 0
        }
        val wrapped = FlorisEditorInfo.wrap(searchEditorInfo)

        assertTrue(wrapped.isRichInputEditor)
        assertTrue(wrapped.inputAttributes.flagTextNoSuggestions)
        assertEquals(ImeOptions.Action.SEARCH, wrapped.imeOptions.action)

        assertTrue(
            AksharInputPolicy.shouldTrackComposingWord(
                isRichInputEditor = wrapped.isRichInputEditor,
                flagTextNoSuggestions = wrapped.inputAttributes.flagTextNoSuggestions,
                inputType = wrapped.inputAttributes.type,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = wrapped.inputAttributes.variation,
                suggestionProviderId = NepaliRomanizedProvider.ProviderId,
            )
        )
        assertFalse(
            AksharInputPolicy.shouldSendEditorComposingSpan(
                isRichInputEditor = wrapped.isRichInputEditor,
                flagTextNoSuggestions = wrapped.inputAttributes.flagTextNoSuggestions,
            )
        )
        assertTrue(
            AksharInputPolicy.isAutoCommitAllowedForField(
                keyVariation = KeyVariation.NORMAL,
                inputVariation = wrapped.inputAttributes.variation,
                inputType = wrapped.inputAttributes.type,
            )
        )
        // English & direct Devanagari still honor TYPE_TEXT_FLAG_NO_SUGGESTIONS
        assertFalse(
            AksharInputPolicy.shouldTrackComposingWord(
                isRichInputEditor = wrapped.isRichInputEditor,
                flagTextNoSuggestions = wrapped.inputAttributes.flagTextNoSuggestions,
                inputType = wrapped.inputAttributes.type,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = wrapped.inputAttributes.variation,
                suggestionProviderId = LatinLanguageProvider.ProviderId,
            )
        )
    }

    @Test
    fun passwordEmailUriAndNumericAndroidEditorInfosStayProtected() {
        val protectedInputTypes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD to KeyVariation.PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD to KeyVariation.PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD to KeyVariation.PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to KeyVariation.EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI to KeyVariation.URI,
            InputType.TYPE_CLASS_NUMBER to KeyVariation.NORMAL,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD to KeyVariation.NORMAL,
            InputType.TYPE_CLASS_PHONE to KeyVariation.NORMAL,
        )
        for ((rawType, keyVar) in protectedInputTypes) {
            val wrapped = FlorisEditorInfo.wrap(EditorInfo().apply { inputType = rawType })
            assertFalse(
                "Expected auto-commit disabled for inputType=$rawType",
                AksharInputPolicy.isAutoCommitAllowedForField(
                    keyVariation = keyVar,
                    inputVariation = wrapped.inputAttributes.variation,
                    inputType = wrapped.inputAttributes.type,
                ),
            )
        }
    }

    @Test
    fun bundledAndroidAssetsTransliterateCoreNepaliSearchQueriesOffline() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AksharLinguisticsStore.ensureLoaded(context)
        val tr = AksharLinguisticsStore.romanizedTransliterator
        val en = AksharLinguisticsStore.englishEngine

        val cases = listOf(
            "namaste" to "नमस्ते",
            "hamro" to "हाम्रो",
            "nepal" to "नेपाल",
            "kathmandu" to "काठमाडौं",
            "nepali" to "नेपाली",
            "sahitya" to "साहित्य",
        )
        for ((input, expected) in cases) {
            val top = tr.transliterate(input, maxCandidates = 4, englishEngine = en).first()
            assertTrue("Expected auto-commit for '$input'", top.isAutoCommit)
            assertEquals(expected, top.text)
        }

        // Intentional English remains verbatim
        val englishTop = tr.transliterate("facebook", maxCandidates = 4, englishEngine = en).first()
        assertFalse(englishTop.isAutoCommit)
        assertEquals("facebook", englishTop.text)
    }
}
