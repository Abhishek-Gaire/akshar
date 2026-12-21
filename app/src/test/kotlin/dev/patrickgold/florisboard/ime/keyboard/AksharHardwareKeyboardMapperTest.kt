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

package dev.patrickgold.florisboard.ime.keyboard

import android.view.KeyEvent
import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.keyboard.AksharHardwareKeyboardMapper.HardwareKeyAction
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import kotlin.test.Test
import kotlin.test.assertEquals

class AksharHardwareKeyboardMapperTest {

    private fun resolve(
        keyCode: Int,
        unicodeChar: Int = 0,
        isShiftPressed: Boolean = false,
        hasShortcutModifier: Boolean = false,
        repeatCount: Int = 0,
        charactersLayoutId: String,
        keyboardMode: KeyboardMode = KeyboardMode.CHARACTERS,
        keyVariation: KeyVariation = KeyVariation.NORMAL,
        inputVariation: InputAttributes.Variation = InputAttributes.Variation.NORMAL,
    ): HardwareKeyAction = AksharHardwareKeyboardMapper.resolveKeyAction(
        keyCode = keyCode,
        unicodeChar = unicodeChar,
        isShiftPressed = isShiftPressed,
        hasShortcutModifier = hasShortcutModifier,
        repeatCount = repeatCount,
        charactersLayoutId = charactersLayoutId,
        keyboardMode = keyboardMode,
        keyVariation = keyVariation,
        inputVariation = inputVariation,
    )

    @Test
    fun englishQwertyAlwaysPassesThrough() {
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(KeyEvent.KEYCODE_A, unicodeChar = 'a'.code, charactersLayoutId = "qwerty"),
        )
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(KeyEvent.KEYCODE_DEL, charactersLayoutId = "qwerty"),
        )
    }

    @Test
    fun bakamanTraditionalMapsDevanagariCharactersAndConjuncts() {
        // a -> ब, s -> क, d -> म, f -> ा, g -> न
        assertEquals(HardwareKeyAction.CommitText("ब"), resolve(KeyEvent.KEYCODE_A, charactersLayoutId = "nepali_bakaman"))
        assertEquals(HardwareKeyAction.CommitText("क"), resolve(KeyEvent.KEYCODE_S, charactersLayoutId = "nepali_bakaman"))
        assertEquals(HardwareKeyAction.CommitText("म"), resolve(KeyEvent.KEYCODE_D, charactersLayoutId = "nepali_bakaman"))
        assertEquals(HardwareKeyAction.CommitText("ा"), resolve(KeyEvent.KEYCODE_F, charactersLayoutId = "nepali_bakaman"))
        assertEquals(HardwareKeyAction.CommitText("न"), resolve(KeyEvent.KEYCODE_G, charactersLayoutId = "nepali_bakaman"))
        // Shift+S on MPP Traditional = ङ्क
        assertEquals(
            HardwareKeyAction.CommitText("ङ्क"),
            resolve(KeyEvent.KEYCODE_S, isShiftPressed = true, charactersLayoutId = "nepali_bakaman"),
        )
        // Period = ।, Equals = ZWJ, Shift+Equals = ZWNJ
        assertEquals(HardwareKeyAction.CommitText("।"), resolve(KeyEvent.KEYCODE_PERIOD, charactersLayoutId = "nepali_bakaman"))
        assertEquals(HardwareKeyAction.CommitText("\u200D"), resolve(KeyEvent.KEYCODE_EQUALS, charactersLayoutId = "nepali_bakaman"))
        assertEquals(
            HardwareKeyAction.CommitText("\u200C"),
            resolve(KeyEvent.KEYCODE_EQUALS, isShiftPressed = true, charactersLayoutId = "nepali_bakaman"),
        )
    }

    @Test
    fun bakamanPreetiAppliesHalfConsonantShiftOverrides() {
        // Shift+S -> क्, Shift+D -> म्, Shift+G -> न्, Shift+; -> स्
        assertEquals(
            HardwareKeyAction.CommitText("क्"),
            resolve(KeyEvent.KEYCODE_S, isShiftPressed = true, charactersLayoutId = "nepali_bakaman_preeti"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("म्"),
            resolve(KeyEvent.KEYCODE_D, isShiftPressed = true, charactersLayoutId = "nepali_bakaman_preeti"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("स्"),
            resolve(KeyEvent.KEYCODE_SEMICOLON, isShiftPressed = true, charactersLayoutId = "nepali_bakaman_preeti"),
        )
    }

    @Test
    fun unicodePhoneticAndDirectAlphabetMapHardwareKeys() {
        assertEquals(HardwareKeyAction.CommitText("क"), resolve(KeyEvent.KEYCODE_K, charactersLayoutId = "nepali_unicode_phonetic"))
        assertEquals(
            HardwareKeyAction.CommitText("ख"),
            resolve(KeyEvent.KEYCODE_K, isShiftPressed = true, charactersLayoutId = "nepali_unicode_phonetic"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("्"),
            resolve(KeyEvent.KEYCODE_SLASH, charactersLayoutId = "nepali_unicode_phonetic"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("क"),
            resolve(KeyEvent.KEYCODE_1, charactersLayoutId = "nepali_alphabet"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("अ"),
            resolve(KeyEvent.KEYCODE_Q, isShiftPressed = true, charactersLayoutId = "nepali_alphabet"),
        )
    }

    @Test
    fun romanizedNepaliRoutesPrintableKeysAndBackspaceThroughImePipeline() {
        assertEquals(
            HardwareKeyAction.CommitText("n"),
            resolve(KeyEvent.KEYCODE_N, unicodeChar = 'n'.code, charactersLayoutId = "nepali_romanized"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("N"),
            resolve(KeyEvent.KEYCODE_N, unicodeChar = 'N'.code, isShiftPressed = true, charactersLayoutId = "nepali_romanized"),
        )
        assertEquals(
            HardwareKeyAction.CommitText("."),
            resolve(KeyEvent.KEYCODE_PERIOD, unicodeChar = '.'.code, charactersLayoutId = "nepali_romanized"),
        )
        assertEquals(
            HardwareKeyAction.Backspace,
            resolve(KeyEvent.KEYCODE_DEL, charactersLayoutId = "nepali_romanized"),
        )
        // Navigation keys (arrows, escape) must pass through untouched
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(KeyEvent.KEYCODE_DPAD_LEFT, charactersLayoutId = "nepali_romanized"),
        )
    }

    @Test
    fun shortcutModifiersAndSensitiveFieldsAlwaysPassThrough() {
        // Ctrl+C / Alt+S / Meta+A must never be hijacked
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(KeyEvent.KEYCODE_C, hasShortcutModifier = true, charactersLayoutId = "nepali_bakaman"),
        )
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(KeyEvent.KEYCODE_A, hasShortcutModifier = true, charactersLayoutId = "nepali_romanized"),
        )
        // Password fields must never remap physical keys
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(
                KeyEvent.KEYCODE_S,
                charactersLayoutId = "nepali_bakaman",
                keyVariation = KeyVariation.PASSWORD,
            ),
        )
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(
                KeyEvent.KEYCODE_N,
                unicodeChar = 'n'.code,
                charactersLayoutId = "nepali_romanized",
                inputVariation = InputAttributes.Variation.WEB_PASSWORD,
            ),
        )
        // Email fields pass through on all Nepali layouts; URI fields pass through on Romanized
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(
                KeyEvent.KEYCODE_A,
                unicodeChar = 'a'.code,
                charactersLayoutId = "nepali_romanized",
                keyVariation = KeyVariation.EMAIL_ADDRESS,
            ),
        )
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(
                KeyEvent.KEYCODE_H,
                unicodeChar = 'h'.code,
                charactersLayoutId = "nepali_romanized",
                keyVariation = KeyVariation.URI,
            ),
        )
        // Numeric / Phone fields pass through
        assertEquals(
            HardwareKeyAction.Passthrough,
            resolve(
                KeyEvent.KEYCODE_1,
                charactersLayoutId = "nepali_bakaman",
                keyboardMode = KeyboardMode.NUMERIC,
            ),
        )
    }

    @Test
    fun languageSwitchKeyFiresOnceAndSwallowsRepeats() {
        assertEquals(
            HardwareKeyAction.LanguageSwitch,
            resolve(KeyEvent.KEYCODE_LANGUAGE_SWITCH, repeatCount = 0, charactersLayoutId = "qwerty"),
        )
        assertEquals(
            HardwareKeyAction.ConsumeNoOp,
            resolve(KeyEvent.KEYCODE_LANGUAGE_SWITCH, repeatCount = 1, charactersLayoutId = "qwerty"),
        )
    }
}
