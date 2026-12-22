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

package org.akshar.linguistics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwipeLexiconApiTest {

    @Test
    fun binaryAndCoreLexiconTopEntriesPrioritizeHighFreqNonOffensiveCoreWords() {
        val rows = listOf(
            DictionaryRow("नेपाल", frequency = 950, flags = 0),
            DictionaryRow("राम्रो", frequency = 900, flags = 0),
            DictionaryRow("दुर्लभशब्द", frequency = 999, flags = DictionaryRow.FLAG_EXTENDED_VOCABULARY),
            DictionaryRow("अपशब्द", frequency = 1000, flags = DictionaryRow.FLAG_POSSIBLY_OFFENSIVE),
            DictionaryRow("घर", frequency = 800, flags = 0),
        )
        val binary = AksharBinaryLexicon.fromBytes(AksharBinaryLexicon.encode(rows))
        val topBinary = binary.topEntries(limit = 3)
        assertEquals(listOf("नेपाल", "राम्रो", "घर"), topBinary.map { it.word })
        assertFalse(topBinary.any { it.word == "अपशब्द" })

        val topAll = binary.topEntries(limit = 10)
        assertEquals(listOf("नेपाल", "राम्रो", "घर", "दुर्लभशब्द"), topAll.map { it.word })

        val mergedLexicon = NepaliCoreLexicon.default().withBinaryIndex(binary)
        val topMerged = mergedLexicon.topEntries(limit = 200)
        assertTrue(topMerged.any { it.word == "नेपाल" })
        assertTrue(topMerged.any { it.word == "राम्रो" })
        assertFalse(topMerged.any { it.word == "अपशब्द" })
    }

    @Test
    fun englishWordEngineTopWordsAndBigramWeightSupportContextualSwipes() {
        val engine = EnglishWordEngine.builtIn()
        val top = engine.topWords(limit = 300)
        assertTrue(top.isNotEmpty())
        assertTrue(top.all { (w, weight) -> w.length in 2..20 && w.all { it in 'a'..'z' } && weight in 0.05..1.0 })
        // Weights must be non-increasing
        for (i in 1 until top.size) {
            assertTrue(top[i - 1].second >= top[i].second, "Expected descending frequency at index $i")
        }
        assertTrue(engine.bigramWeight("good", "morning") > 0, "Expected 'good morning' starter bigram")
        assertTrue(engine.bigramWeight("thank", "you") > 0, "Expected 'thank you' starter bigram")
        assertEquals(0, engine.bigramWeight("good", "zzzzzz"))
    }

    @Test
    fun directRomanizedAliasesExposeCuratedNepaliChatWords() {
        val aliases = RomanizedNepaliTransliterator.curatedRomanizedAliases()
        assertTrue(aliases.size >= 300, "Expected curated Nepali alias set, got ${aliases.size}")
        assertTrue("testo" in aliases)
        assertTrue("yesto" in aliases)
        assertTrue("vayo" in aliases)
        assertTrue("xaina" in aliases)
        assertTrue("hunxa" in aliases)

        val testoCandidates = RomanizedNepaliTransliterator.directAliasCandidates("testo")
        assertTrue(testoCandidates != null && "त्यस्तो" in testoCandidates)
        assertEquals("namaste", RomanizedNepaliTransliterator.romanizeDevanagari("नमस्ते"))
    }

    @Test
    fun consonantClusterVerbInflectionsDecomposeWithAspirationFidelity() {
        val customLexicon = NepaliCoreLexicon.fromText(
            """
            फर्कनु 300
            पर्खनु 300
            सम्झनु 250
            बिर्सनु 200
            परिकार 600
            """.trimIndent(),
        )
        val transliterator = RomanizedNepaliTransliterator(
            lexicon = customLexicon,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
        )

        assertEquals("फर्केर", transliterator.transliterate("farkera").first().text)
        assertEquals("फर्केर", transliterator.transliterate("pharkera").first().text)
        assertEquals("पर्खेर", transliterator.transliterate("parkhera").first().text)
        assertEquals("सम्झेर", transliterator.transliterate("samjhera").first().text)
        assertEquals("बिर्सेर", transliterator.transliterate("birsera").first().text)
        assertTrue(NepaliMorphologyEngine.isValidInflectedDevanagari("फर्केर", customLexicon))
        assertTrue(NepaliMorphologyEngine.isValidInflectedDevanagari("पर्खेर", customLexicon))
    }

    @Test
    fun verbStemsTypedWithoutAspirationStillDecompose() {
        val customLexicon = NepaliCoreLexicon.fromText(
            """
            पढ्नु 400
            बुझ्नु 300
            देख्नु 350
            उठ्नु 250
            फर्कनु 300
            पर्खनु 300
            """.trimIndent(),
        )
        fun decomposed(latin: String): List<String> =
            NepaliMorphologyEngine.decomposeRomanizedInflection(latin, customLexicon).map { it.first }

        // Everyday tap typing leaves out the h of aspirates; these must still reach the right verb.
        val casual = listOf(
            "padena" to "पढेन",
            "bujena" to "बुझेन",
            "dekdaina" to "देख्दैन",
            "utnuhos" to "उठ्नुहोस्",
        )
        for ((latin, expected) in casual) {
            val forms = decomposed(latin)
            assertTrue(expected in forms, "$latin -> $forms")
        }
        // The fidelity floor still keeps a stem with a different aspiration pattern out.
        val parkhera = decomposed("parkhera")
        assertFalse("फर्केर" in parkhera, "parkhera -> $parkhera")
        assertTrue("पर्खेर" in parkhera, "parkhera -> $parkhera")
    }
}
