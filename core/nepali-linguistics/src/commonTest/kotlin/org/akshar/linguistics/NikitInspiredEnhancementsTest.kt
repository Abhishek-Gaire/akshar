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

class NikitInspiredEnhancementsTest {

    private val baseline = RomanizedNepaliTransliterator(
        lexicon = NepaliCoreLexicon.default(),
        englishEngine = EnglishWordEngine.builtIn(),
        enhancementConfig = TransliterationEnhancementConfig.DISABLED,
    )

    private val enhanced = RomanizedNepaliTransliterator(
        lexicon = NepaliCoreLexicon.default(),
        englishEngine = EnglishWordEngine.builtIn(),
        enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
    )

    @Test
    fun defaultConstructorPreservesBaselineBehavior() {
        // Omitting `enhancementConfig` must be identical to passing DISABLED, both for the
        // no-argument constructor and for the production (lexicon + English engine) wiring.
        // (Instances must share the same englishEngine: the no-arg constructor has none, which
        // legitimately changes where the verbatim candidate ranks.)
        val defaultNoArgs = RomanizedNepaliTransliterator()
        val disabledNoArgs = RomanizedNepaliTransliterator(enhancementConfig = TransliterationEnhancementConfig.DISABLED)
        val defaultProduction = RomanizedNepaliTransliterator(
            lexicon = NepaliCoreLexicon.default(),
            englishEngine = EnglishWordEngine.builtIn(),
        )
        val words = listOf(
            "namaste", "dhanyabad", "ramro", "kathmandu", "office", "meeting",
            "hunxaaaa", "testo", "rajnitile", "nagarne", "garam", "https://projectakshar.org",
        )
        for (word in words) {
            assertEquals(
                disabledNoArgs.transliterate(word).map { it.text },
                defaultNoArgs.transliterate(word).map { it.text },
                "No-arg default must match DISABLED config for '$word'",
            )
            assertEquals(
                baseline.transliterate(word).map { it.text },
                defaultProduction.transliterate(word).map { it.text },
                "Production default must match DISABLED config for '$word'",
            )
        }
        assertFalse(TransliterationEnhancementConfig().enabled, "Default config must be disabled")
    }

    @Test
    fun elongationAndChatNormalizationHandleInformalTyping() {
        assertEquals("paraa", NikitInspiredEnhancements.normalizeElongation("paraaaaa"))
        assertEquals("ramro", NikitInspiredEnhancements.normalizeElongation("ramroooo"))
        // Long-vowel runs collapse to a two-letter vowel (upstream `norm_roman` parity:
        // `paraaaaa` -> `paraa`); the lexicon's vowel-length folding then recovers `हुन्छ` below.
        assertEquals("hunxaa", NikitInspiredEnhancements.normalizeElongation("hunxaaaa"))
        assertEquals("yasto", NikitInspiredEnhancements.chatAltRoman("yesto"))
        assertEquals("tyasto", NikitInspiredEnhancements.chatAltRoman("testo"))
        assertEquals("bhayo", NikitInspiredEnhancements.chatAltRoman("vayo"))
        assertEquals("gariraheko", NikitInspiredEnhancements.chatAltRoman("garirakheko"))

        assertEquals("त्यस्तो", enhanced.transliterate("testo").first().text)
        assertEquals("यस्तो", enhanced.transliterate("yesto").first().text)
        assertEquals("राम्रो", enhanced.transliterate("ramroooo").first().text)
        assertEquals("हुन्छ", enhanced.transliterate("hunxaaaa").first().text)
        assertTrue(enhanced.transliterate("garirakheko").map { it.text }.contains("गरिरहेको"))
    }

    @Test
    fun enhancedLatticeAndMorphologyFixKnownFailureModes() {
        // Fix mid-word `jn` -> `ज्ञ` bug (`rajnitile` must not become `रज्ञितिले`)
        val rajnitiTop = enhanced.transliterate("rajnitile").first().text
        assertFalse(rajnitiTop.contains("ज्ञ"), "rajnitile must not collapse j+n into ज्ञ, got: $rajnitiTop")
        assertTrue(
            enhanced.transliterate("rajnitile").map { it.text }.any { it == "राजनीतिले" },
            "Expected राजनीतिले in candidates for rajnitile",
        )

        // Nepal Academy standard plural `हरू` instead of `हरु`
        assertEquals("व्यक्तिहरूमध्ये", enhanced.transliterate("wyaktiharumadhye").first().text)

        // Negative verb prefix `na-` and verb + postposition
        assertEquals("नगर्ने", enhanced.transliterate("nagarne").first().text)
        assertEquals("नभएको", enhanced.transliterate("nabhaeko").first().text)
        assertEquals("नखानेले", enhanced.transliterate("nakhanele").first().text)

        // Missing verb endings (`-dainau`, `-nubhaeko`)
        assertEquals("आउँदैनौ", enhanced.transliterate("aaudainau").first().text)
        assertEquals("पाउनुभएको", enhanced.transliterate("paunubhaeko").first().text)

        // Final `ा` preservation on multi-syllable postpositions
        assertEquals("गर्नुपरेकोमा", enhanced.transliterate("garnuparekoma").first().text)

        // Aspiration fidelity: `garam` -> `गरम` (not `घरमा`)
        assertEquals("गरम", enhanced.transliterate("garam").first().text)
    }

    @Test
    fun englishCodeSwitchingAndBypassTokensRemainProtected() {
        for (en in listOf("office", "meeting", "deadline", "weekend", "computer", "github", "whatsapp")) {
            val top = enhanced.transliterate(en).first()
            assertEquals(en, top.text, "Intentional English '$en' must stay verbatim Top-1")
            assertTrue(top.isVerbatim)
            assertFalse(top.isAutoCommit)
        }
        for (bypass in listOf("https://projectakshar.org", "user@example.com", "@akshar", "#nepali")) {
            val top = enhanced.transliterate(bypass).first()
            assertEquals(bypass, top.text)
            assertTrue(top.isVerbatim)
            assertFalse(top.isAutoCommit)
        }
    }

    @Test
    fun orthographicKeyFoldsVowelLengthSibilantsAndNasals() {
        assertEquals(
            NikitInspiredEnhancements.orthographicKey("रुपरेखा"),
            NikitInspiredEnhancements.orthographicKey("रूपरेखा"),
        )
        assertEquals(
            NikitInspiredEnhancements.orthographicKey("व्यक्तिहरुमध्ये"),
            NikitInspiredEnhancements.orthographicKey("व्यक्तिहरूमध्ये"),
        )
        assertEquals(
            NikitInspiredEnhancements.orthographicKey("सञ्चै"),
            NikitInspiredEnhancements.orthographicKey("सन्चै"),
        )
    }

    @Test
    fun grammarPostProcessorHandlesAgreementAndAvoidsConcessiveFalsePositive() {
        val lex = NepaliCoreLexicon.default()

        // 1st-person plural agreement: हामी ... राख्यौ -> राख्यौँ
        val p1 = listOf(
            NepaliGrammarPostProcessor.TokenSpan("hami", "हामी", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("rakhyau", "राख्यौ", true),
        )
        assertEquals("हामी राख्यौँ", NepaliGrammarPostProcessor.postProcess(p1, lex, joinPostpositions = false))

        // 1st-person singular agreement: मैले भात पकाए -> मैले भात पकाएँ
        val s1 = listOf(
            NepaliGrammarPostProcessor.TokenSpan("maile", "मैले", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("bhaat", "भात", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("pakaaye", "पकाए", true),
        )
        assertEquals("मैले भात पकाएँ", NepaliGrammarPostProcessor.postProcess(s1, lex, joinPostpositions = false))

        // Concessive regression guard: `बत्ती गए पनि` must NOT become `बत्ती गएँ पानी`
        val conc = listOf(
            NepaliGrammarPostProcessor.TokenSpan("batti", "बत्ती", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("gaye", "गए", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("pani", "पनि", true),
        )
        assertEquals("बत्ती गए पनि", NepaliGrammarPostProcessor.postProcess(conc, lex, joinPostpositions = false))

        // Padayog joining: `हामी ले ठाउँ मा` -> `हामीले ठाउँमा`
        val pad = listOf(
            NepaliGrammarPostProcessor.TokenSpan("hami", "हामी", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("le", "ले", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("thau", "ठाउँ", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("ma", "मा", true),
        )
        assertEquals("हामीले ठाउँमा", NepaliGrammarPostProcessor.postProcess(pad, lex, joinPostpositions = true))
    }

    @Test
    fun userOverlayAndIncognitoPoliciesRemainRespected() {
        val overlay = UserLexiconOverlay()
        overlay.blockWord("नमस्ते")
        assertFalse(enhanced.transliterate("namaste", overlay = overlay).any { it.text == "नमस्ते" })

        val recordedPrivate = overlay.recordRejection("ramro", "राम्रो", isPrivateSession = true)
        assertFalse(recordedPrivate)
        assertTrue(enhanced.transliterate("ramro", overlay = overlay).first().isAutoCommit)

        val recordedNormal = overlay.recordRejection("ramro", "राम्रो", isPrivateSession = false)
        assertTrue(recordedNormal)
        assertFalse(enhanced.transliterate("ramro", overlay = overlay).first().isAutoCommit)
    }
}
