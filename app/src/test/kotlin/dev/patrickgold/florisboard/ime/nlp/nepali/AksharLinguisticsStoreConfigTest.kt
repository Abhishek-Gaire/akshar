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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AksharLinguisticsStoreConfigTest {

    @Test
    fun romanizedTransliteratorActivatesArchitectureAWhilePreservingEnglishAndUrls() {
        val tr = AksharLinguisticsStore.romanizedTransliterator

        // Architecture A informal chat variants, elongation normalization & morphology
        assertEquals("त्यस्तो", tr.transliterate("testo").first().text)
        assertEquals("यस्तो", tr.transliterate("yesto").first().text)
        assertEquals("राम्रो", tr.transliterate("ramroooo").first().text)
        assertEquals("हुन्छ", tr.transliterate("hunxaaaa").first().text)
        assertEquals("नगर्ने", tr.transliterate("nagarne").first().text)
        assertFalse(tr.transliterate("rajnitile").first().text.contains("ज्ञ"))

        // Intentional English & URL bypass remain protected
        val office = tr.transliterate("office").first()
        assertEquals("office", office.text)
        assertTrue(office.isVerbatim)
        assertFalse(office.isAutoCommit)

        val url = tr.transliterate("https://projectakshar.org").first()
        assertEquals("https://projectakshar.org", url.text)
        assertTrue(url.isVerbatim)
    }
}
