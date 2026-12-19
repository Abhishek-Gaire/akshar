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

import dev.patrickgold.florisboard.ime.input.InputEventDispatcher
import dev.patrickgold.florisboard.ime.popup.ExceptionsForKeyCodes
import dev.patrickgold.florisboard.ime.text.key.KeyCode
import dev.patrickgold.florisboard.ime.text.key.KeyType
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyData
import dev.patrickgold.florisboard.ime.text.keyboard.shouldCancelTouchUpAfterLongPress
import dev.patrickgold.florisboard.ime.text.keyboard.shouldIgnoreTouchMoveAfterLongPress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AksharEnterLongPressTest {

    @Test
    fun `SHIFT_ENTER key code and predefined TextKeyData are registered cleanly`() {
        assertEquals(-14, KeyCode.SHIFT_ENTER)
        assertNotEquals(KeyCode.ENTER, KeyCode.SHIFT_ENTER)
        assertTrue(KeyCode.SHIFT_ENTER in KeyCode.Spec.INTERNAL)

        assertEquals(KeyCode.SHIFT_ENTER, TextKeyData.SHIFT_ENTER.code)
        assertEquals(KeyType.ENTER_EDITING, TextKeyData.SHIFT_ENTER.type)
        assertEquals("shift_enter", TextKeyData.SHIFT_ENTER.label)
        assertEquals(
            TextKeyData.SHIFT_ENTER,
            TextKeyData.getCodeInfoAsTextKeyData(KeyCode.SHIFT_ENTER),
            "InternalKeys lookup must resolve KeyCode.SHIFT_ENTER to TextKeyData.SHIFT_ENTER",
        )
    }

    @Test
    fun `ENTER is excluded from popup exceptions so long-press directly dispatches Shift+Enter`() {
        assertFalse(
            KeyCode.ENTER in ExceptionsForKeyCodes,
            "KeyCode.ENTER must not be in ExceptionsForKeyCodes so long-press Enter directly dispatches Shift+Enter",
        )
    }

    @Test
    fun `long-press Enter cancels finger-up and ignores thumb drift so regular Enter never double-fires`() {
        assertTrue(
            shouldCancelTouchUpAfterLongPress(isUpBlocked = true, isShowingExtendedPopup = false),
            "Finger lift after direct Shift+Enter long-press must cancel Enter instead of firing key-up",
        )
        assertTrue(
            shouldIgnoreTouchMoveAfterLongPress(isUpBlocked = true, isShowingExtendedPopup = false),
            "Thumb drift after Shift+Enter long-press must not cancel and re-press Enter",
        )
        assertFalse(
            shouldCancelTouchUpAfterLongPress(isUpBlocked = false, isShowingExtendedPopup = false),
            "Normal tap on Enter (not blocked by long-press) must dispatch regular Enter normally",
        )
        assertFalse(
            shouldIgnoreTouchMoveAfterLongPress(isUpBlocked = false, isShowingExtendedPopup = false),
            "Normal touch move before long-press must remain enabled",
        )
        assertFalse(
            shouldCancelTouchUpAfterLongPress(isUpBlocked = true, isShowingExtendedPopup = true),
            "Character keys with an open extended popup must still commit the selected popup key on finger lift",
        )
        assertFalse(
            shouldIgnoreTouchMoveAfterLongPress(isUpBlocked = true, isShowingExtendedPopup = true),
            "Extended popup drag selection must still track finger movement",
        )
    }

    @Test
    fun `PressedKeyInfo blockUp defaults false and marks up blocked immediately`() {
        val info = InputEventDispatcher.PressedKeyInfo(eventTimeDown = 1234L)
        assertFalse(info.blockUp)
        info.blockUp = true
        assertTrue(info.blockUp)
    }
}
