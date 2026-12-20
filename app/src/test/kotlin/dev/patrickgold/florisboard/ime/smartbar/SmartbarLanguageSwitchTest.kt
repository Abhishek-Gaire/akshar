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

import dev.patrickgold.florisboard.app.settings.localization.AKSHAR_LAYOUT_CARD_SPECS
import dev.patrickgold.florisboard.ime.core.AksharDefaultSubtypes
import dev.patrickgold.florisboard.ime.core.AksharSubtypeDisplay
import dev.patrickgold.florisboard.ime.smartbar.quickaction.QuickAction
import dev.patrickgold.florisboard.ime.smartbar.quickaction.QuickActionArrangement
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SmartbarLanguageSwitchTest {

    @Test
    fun `default Smartbar arrangement keeps Voice Input mic sticky with dedicated Flag switch directly to its right`() {
        val defaultSticky = QuickActionArrangement.Default.stickyAction
        assertEquals(QuickAction.InsertKey(TextKeyData.VOICE_INPUT), defaultSticky)
        assertTrue(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = defaultSticky,
                smartbarLayout = SmartbarLayout.SUGGESTIONS_ACTIONS_SHARED,
            )
        )
        assertTrue(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = defaultSticky,
                smartbarLayout = SmartbarLayout.SUGGESTIONS_ACTIONS_EXTENDED,
            )
        )
    }

    @Test
    fun `dedicated Smartbar Flag switch avoids duplication if sticky action is already LANGUAGE_SWITCH`() {
        val langSticky = QuickAction.InsertKey(TextKeyData.LANGUAGE_SWITCH)
        assertFalse(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = langSticky,
                smartbarLayout = SmartbarLayout.SUGGESTIONS_ACTIONS_SHARED,
            )
        )
        assertFalse(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = langSticky,
                smartbarLayout = SmartbarLayout.SUGGESTIONS_ACTIONS_EXTENDED,
            )
        )
        // In SUGGESTIONS_ONLY and ACTIONS_ONLY, stickyAction is not rendered separately so dedicated Flag stays visible.
        assertTrue(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = langSticky,
                smartbarLayout = SmartbarLayout.SUGGESTIONS_ONLY,
            )
        )
        assertTrue(
            shouldShowDedicatedSmartbarLanguageSwitch(
                stickyAction = langSticky,
                smartbarLayout = SmartbarLayout.ACTIONS_ONLY,
            )
        )
    }

    @Test
    fun `computeSmartbarFlagBadgeFontSizeSp scales all Akshar flag badges cleanly for single-line Smartbar display`() {
        assertEquals(18, computeSmartbarFlagBadgeFontSizeSp(AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.TRADITIONAL_BAKAMAN)))
        assertEquals(18, computeSmartbarFlagBadgeFontSizeSp(AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.ENGLISH_QWERTY)))
        assertEquals(13, computeSmartbarFlagBadgeFontSizeSp(AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.UNICODE_PHONETIC)))
        assertEquals(13, computeSmartbarFlagBadgeFontSizeSp(AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET)))
        assertEquals(11, computeSmartbarFlagBadgeFontSizeSp(AksharSubtypeDisplay.flagBadge(AksharDefaultSubtypes.ROMANIZED_NEPALI)))
    }

    @Test
    fun `shared onboarding and settings layout checklist exposes all six Akshar presets including Unicode Phonetic`() {
        val specLayoutIds = AKSHAR_LAYOUT_CARD_SPECS.map { it.preset.layoutMap.characters.componentId }
        assertEquals(
            listOf(
                "nepali_bakaman",
                "nepali_romanized",
                "nepali_unicode_phonetic",
                "nepali_alphabet",
                "nepali_bakaman_preeti",
                "qwerty",
            ),
            specLayoutIds,
        )
        val unicodePhoneticSpec = AKSHAR_LAYOUT_CARD_SPECS.first {
            it.preset.layoutMap.characters.componentId == "nepali_unicode_phonetic"
        }
        assertTrue(unicodePhoneticSpec.badgeRes != null, "Unicode Phonetic card should retain its Community requested badge")
        assertTrue(unicodePhoneticSpec.shiftPreviewKeys != null, "Unicode Phonetic card should expose Shift preview")
        assertTrue(unicodePhoneticSpec.fullNormalRows != null && unicodePhoneticSpec.fullShiftRows != null)
    }

    @Test
    fun `default Smartbar quick action order places Patro Emoji TextEditing Clipboard before overflow and moves Handwriting to overflow`() {
        val topFive = QuickActionArrangement.Default.dynamicActions.take(5)
        assertEquals(
            listOf(
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_NEPALI_UTILITIES),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_MEDIA),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_TEXT_EDITING),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_CLIPBOARD),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_HANDWRITING),
            ),
            topFive,
        )
        assertEquals(QuickAction.InsertKey(TextKeyData.VOICE_INPUT), QuickActionArrangement.Default.stickyAction)
    }

    @Test
    fun `legacy handwriting-first Smartbar default migrates cleanly to emoji-first while preserving custom layouts`() {
        val legacy = QuickActionArrangement(
            stickyAction = QuickAction.InsertKey(TextKeyData.VOICE_INPUT),
            dynamicActions = listOf(
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_NEPALI_UTILITIES),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_HANDWRITING),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_TEXT_EDITING),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_CLIPBOARD),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_MEDIA),
                QuickAction.InsertKey(TextKeyData.UNDO),
            ),
            hiddenActions = emptyList(),
        )
        val migrated = legacy.migrateLegacyHandwritingFirstDefault()
        assertEquals(
            listOf(
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_NEPALI_UTILITIES),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_MEDIA),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_TEXT_EDITING),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_CLIPBOARD),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_HANDWRITING),
                QuickAction.InsertKey(TextKeyData.UNDO),
            ),
            migrated.dynamicActions,
        )
        // Idempotent on second call
        assertEquals(migrated, migrated.migrateLegacyHandwritingFirstDefault())

        // Custom user arrangement is left completely untouched
        val custom = QuickActionArrangement(
            stickyAction = QuickAction.InsertKey(TextKeyData.VOICE_INPUT),
            dynamicActions = listOf(
                QuickAction.InsertKey(TextKeyData.SETTINGS),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_HANDWRITING),
                QuickAction.InsertKey(TextKeyData.IME_UI_MODE_CLIPBOARD),
            ),
            hiddenActions = emptyList(),
        )
        assertEquals(custom, custom.migrateLegacyHandwritingFirstDefault())
    }
}
