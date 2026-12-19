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

package dev.patrickgold.florisboard.app.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AksharGuideTopicsTest {

    @Test
    fun `Quick Guide covers all core Akshar shortcuts and features with distinct IDs and badges`() {
        val topics = AksharGuideTopics.ALL
        assertEquals(7, topics.size, "Expected 7 Quick Guide cards covering core keyboard features")
        val expectedIds = listOf(
            "flag_switch",
            "shift_enter",
            "zwj_zwnj",
            "bs_date",
            "preformatted_snippets",
            "emoji_search",
            "toolbar_tools",
        )
        assertEquals(expectedIds, topics.map { it.id })
        assertEquals(topics.size, topics.map { it.titleRes }.distinct().size)
        assertEquals(topics.size, topics.map { it.summaryRes }.distinct().size)
        for (topic in topics) {
            assertTrue(topic.badge.isNotBlank(), "Badge must not be blank for ${topic.id}")
        }
    }
}
