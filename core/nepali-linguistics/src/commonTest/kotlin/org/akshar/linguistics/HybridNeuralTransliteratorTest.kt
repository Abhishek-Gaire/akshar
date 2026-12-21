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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HybridNeuralTransliteratorTest {

    private class FakeNeuralEngine(
        private val responses: Map<String, List<Pair<String, Double>>> = emptyMap(),
        private val loadSucceeds: Boolean = true,
    ) : NeuralFallbackEngine {
        override var isLoaded: Boolean = false
            private set
        var loadCalls: Int = 0
        var unloadCalls: Int = 0
        var beamCalls: Int = 0
        private var gen: Long = 1L

        override fun ensureLoaded(): Boolean {
            loadCalls++
            if (!loadSucceeds) return false
            isLoaded = true
            return true
        }

        override fun releaseMemory() {
            unloadCalls++
            isLoaded = false
        }

        override fun estimatedMemoryBytes(): Long = if (isLoaded) 3_200_000L else 0L

        override fun cancelInFlight(): Long {
            gen++
            return gen
        }

        override fun currentGeneration(): Long = gen

        override fun beamSearch(
            roman: String,
            beamSize: Int,
            maxResults: Int,
            cancelGen: Long,
        ): List<Pair<String, Double>> {
            if (cancelGen != 0L && cancelGen != gen) return emptyList()
            beamCalls++
            return responses[roman].orEmpty().take(maxResults)
        }

        override fun scoreCandidates(
            roman: String,
            candidates: List<String>,
            cancelGen: Long,
        ): DoubleArray {
            if (cancelGen != 0L && cancelGen != gen) return DoubleArray(0)
            return DoubleArray(candidates.size) { -1.0 }
        }
    }

    private val lexicon = NepaliCoreLexicon.default()
    private val english = EnglishWordEngine.builtIn()

    @Test
    fun confidenceGateSkipsPrivateBypassShortEnglishAndHighConfidenceCoreWords() {
        val fake = FakeNeuralEngine(mapOf("kathmandu" to listOf("काठमाडौं" to -0.1)))
        val coord = HybridTransliterationCoordinator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            gatePolicy = ConfidenceGatePolicy.BALANCED,
            neuralEngine = fake,
        )

        // Private / Incognito session must NEVER invoke neural
        val priv = coord.stage1Immediate("unseenentityword", isPrivateSession = true)
        assertFalse(priv.shouldRunNeural)
        assertEquals(GateSkipReason.PRIVACY_OR_SENSITIVE, priv.skipReason)

        // Bypass tokens (URL / email / digits) must NEVER invoke neural
        val url = coord.stage1Immediate("https://projectakshar.org")
        assertFalse(url.shouldRunNeural)
        assertEquals(GateSkipReason.BYPASSED_TOKEN, url.skipReason)

        // Short prefixes (< 3 chars) must NEVER invoke neural
        val shortTok = coord.stage1Immediate("ka")
        assertFalse(shortTok.shouldRunNeural)
        assertEquals(GateSkipReason.TOO_SHORT, shortTok.skipReason)

        // Intentional English word in BILINGUAL_MIXED mode stays verbatim without neural
        val eng = coord.stage1Immediate("meeting")
        assertFalse(eng.shouldRunNeural)
        assertEquals(GateSkipReason.INTENTIONAL_ENGLISH, eng.skipReason)
        assertEquals("meeting", eng.candidates.first().text)

        // High-confidence frequent core word skips neural
        val frequent = coord.stage1Immediate("namaste")
        assertFalse(frequent.shouldRunNeural)
        assertEquals(GateSkipReason.HIGH_CONFIDENCE_EXACT_MATCH, frequent.skipReason)
        assertEquals("नमस्ते", frequent.candidates.first().text)

        // Zero lazy loads occurred because none of the above needed neural fallback
        assertFalse(fake.isLoaded)
        assertEquals(0, fake.loadCalls)
        assertEquals(0, fake.beamCalls)
    }

    @Test
    fun stage2RefinesUnseenEntityCachesResultAndSupportsLazyInitAndIdleUnload() {
        val fake = FakeNeuralEngine(
            responses = mapOf(
                "sagarmathaksetra" to listOf("सगरमाथाक्षेत्र" to -0.25, "सागरमाथाक्षेत्र" to -1.8),
            ),
        )
        val coord = HybridTransliterationCoordinator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            gatePolicy = ConfidenceGatePolicy.BALANCED.copy(maxCacheEntries = 2),
            neuralEngine = fake,
        )

        val s1 = coord.stage1Immediate("sagarmathaksetra")
        assertTrue(s1.shouldRunNeural, "Unseen compound/entity should pass confidence gate")
        assertFalse(fake.isLoaded, "Stage 1 must never eagerly load neural weights")

        val gen = fake.currentGeneration()
        val s2 = coord.stage2Refine("sagarmathaksetra", s1, cancelGen = gen)
        assertTrue(s2.neuralExecuted)
        assertFalse(s2.cancelled)
        assertTrue(fake.isLoaded)
        assertEquals(1, fake.loadCalls)
        assertEquals(1, fake.beamCalls)
        assertEquals("सगरमाथाक्षेत्र", s2.candidates.first().text)
        assertTrue(s2.candidates.any { it.isVerbatim && it.text == "sagarmathaksetra" })

        // Subsequent lookup hits bounded LRU cache in Stage 1 without re-running neural
        val cached = coord.stage1Immediate("sagarmathaksetra")
        assertTrue(cached.servedFromCache)
        assertFalse(cached.shouldRunNeural)
        assertEquals(GateSkipReason.CACHE_HIT, cached.skipReason)
        assertEquals("सगरमाथाक्षेत्र", cached.candidates.first().text)
        assertEquals(1, fake.beamCalls)

        // Idle memory release clears cache and unloads weights cleanly
        coord.releaseMemory()
        assertEquals(0, coord.cacheSize())
        assertFalse(fake.isLoaded)
        assertEquals(1, fake.unloadCalls)
    }

    @Test
    fun staleGenerationCancelsStage2CleanlyAndGracefulFallbackWorksWithoutWeights() {
        val fake = FakeNeuralEngine(mapOf("mustangbasi" to listOf("मुस्ताङबासी" to -0.2)))
        val coord = HybridTransliterationCoordinator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            neuralEngine = fake,
        )

        val s1 = coord.stage1Immediate("mustangbasi")
        assertTrue(s1.shouldRunNeural)
        val staleGen = fake.currentGeneration()
        val newerGen = coord.cancelPending()
        assertNotEquals(staleGen, newerGen)

        val cancelled = coord.stage2Refine("mustangbasi", s1, cancelGen = staleGen)
        assertTrue(cancelled.cancelled)
        assertFalse(cancelled.neuralExecuted)
        assertEquals(0, fake.beamCalls)

        // Missing weights file degrades cleanly to Stage 1 deterministic candidates
        val missingWeights = FakeNeuralEngine(loadSucceeds = false)
        val fallbackCoord = HybridTransliterationCoordinator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            neuralEngine = missingWeights,
        )
        val f1 = fallbackCoord.stage1Immediate("mustangbasi")
        val f2 = fallbackCoord.stage2Refine("mustangbasi", f1)
        assertFalse(f2.neuralExecuted)
        assertFalse(f2.cancelled)
        assertEquals(f1.candidates, f2.candidates)
    }

    @Test
    fun nepaliOnlyModeVsBilingualMixedModeDifferOnEnglishCollisionsOnly() {
        val bilingual = RomanizedNepaliTransliterator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
        )
        val nepaliOnly = RomanizedNepaliTransliterator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A_NEPALI_ONLY,
        )

        // Bilingual preserves intentional English at rank #1; Nepali-only yields Devanagari at rank #1
        val bRes = bilingual.transliterate("office")
        val nRes = nepaliOnly.transliterate("office")
        assertEquals("office", bRes.first().text)
        assertTrue(bRes.first().isVerbatim)
        assertFalse(nRes.first().isVerbatim, "Nepali-only mode must rank Devanagari first")
        assertTrue(nRes.any { it.isVerbatim && it.text == "office" }, "Verbatim fallback must remain available")

        // Bypass tokens (URLs, emails, handles) stay verbatim in BOTH modes
        for (tok in listOf("https://projectakshar.org", "dev@projectakshar.org", "@akshar")) {
            assertEquals(tok, bilingual.transliterate(tok).first().text)
            assertEquals(tok, nepaliOnly.transliterate(tok).first().text)
        }
    }

    @Test
    fun conservativeGrammarSuggestionsAreNonDestructiveAndRespectConcessiveClauses() {
        val tokens = listOf(
            NepaliGrammarPostProcessor.TokenSpan("maile", "मैले", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("bhat", "भात", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("pakae", "पकाए", true),
        )
        val suggestions = NepaliGrammarPostProcessor.suggestConservativeCorrections(tokens, lexicon)
        assertEquals(1, suggestions.size)
        assertEquals(4, suggestions[0].tokenIndex)
        assertEquals("पकाए", suggestions[0].original)
        assertEquals("पकाएँ", suggestions[0].suggested)
        assertEquals(NepaliGrammarPostProcessor.GrammarSuggestionReason.SUBJECT_VERB_AGREEMENT, suggestions[0].reason)
        // Original input list must NEVER be mutated
        assertEquals("पकाए", tokens[4].output)

        // Concessive `बत्ती गए पनि` must produce ZERO false-positive suggestions
        val concessive = listOf(
            NepaliGrammarPostProcessor.TokenSpan("maile", "मैले", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("batti", "बत्ती", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("gaye", "गए", true),
            NepaliGrammarPostProcessor.TokenSpan(" ", " ", false),
            NepaliGrammarPostProcessor.TokenSpan("pani", "पनि", true),
        )
        assertTrue(NepaliGrammarPostProcessor.suggestConservativeCorrections(concessive, lexicon).isEmpty())
    }
}
