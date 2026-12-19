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

package dev.patrickgold.florisboard.ime.utilities

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AksharTranslationEngineTest {

    private val offlineEngine = AksharTranslationEngine(isOfflineEdition = true)
    private val fullEngine = AksharTranslationEngine(isOfflineEdition = false)

    @Test
    fun `built-in offline phrasebook contains 120+ practical Nepali and English entries`() {
        assertTrue(
            OfflineNepaliPhraseTranslator.BUILT_IN_PHRASES.size >= 120,
            "Expected at least 120 curated phrases, got ${OfflineNepaliPhraseTranslator.BUILT_IN_PHRASES.size}",
        )
    }

    @Test
    fun `translates Nepali Devanagari and Romanized Nepali phrases to English offline`() {
        val namaste = offlineEngine.translateOnDemand(TranslationRequest("नमस्ते।"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, namaste.matchType)
        assertEquals("Hello", namaste.translatedText)
        assertEquals(TranslationDirection.NEPALI_TO_ENGLISH, namaste.detectedDirection)
        assertTrue(namaste.isOffline)

        val howAreYou = offlineEngine.translateOnDemand(TranslationRequest("तपाईंलाई कस्तो छ?"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, howAreYou.matchType)
        assertEquals("How are you", howAreYou.translatedText)

        val birthday = offlineEngine.translateOnDemand(TranslationRequest("जन्मदिनको शुभकामना"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, birthday.matchType)
        assertEquals("Happy birthday", birthday.translatedText)

        val romanized = offlineEngine.translateOnDemand(TranslationRequest("dhanyabad"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, romanized.matchType)
        assertEquals("Thank you", romanized.translatedText)
        assertEquals(TranslationDirection.NEPALI_TO_ENGLISH, romanized.detectedDirection)
    }

    @Test
    fun `translates English phrases and words to Devanagari Nepali offline`() {
        val thanks = offlineEngine.translateOnDemand(TranslationRequest("Thank you!"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, thanks.matchType)
        assertEquals("धन्यवाद", thanks.translatedText)
        assertEquals(TranslationDirection.ENGLISH_TO_NEPALI, thanks.detectedDirection)

        val morning = offlineEngine.translateOnDemand(TranslationRequest("good morning"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, morning.matchType)
        assertEquals("शुभ बिहानी", morning.translatedText)

        val help = offlineEngine.translateOnDemand(TranslationRequest("I need help"))
        assertEquals(TranslationMatchType.EXACT_PHRASE, help.matchType)
        assertEquals("मलाई मद्दत चाहिन्छ", help.translatedText)

        val wordByWord = offlineEngine.translateOnDemand(
            TranslationRequest("Today Good", direction = TranslationDirection.ENGLISH_TO_NEPALI),
        )
        assertEquals(TranslationMatchType.WORD_BY_WORD, wordByWord.matchType)
        assertEquals("आज राम्रो", wordByWord.translatedText)

        val unknown = offlineEngine.translateOnDemand(TranslationRequest("xyzzyquux"))
        assertEquals(TranslationMatchType.NOT_FOUND, unknown.matchType)
        assertEquals("", unknown.translatedText)
    }

    @Test
    fun `privacy gate blocks sensitive password and incognito sessions before invoking any provider`() {
        var providerInvocations = 0
        val spyProvider = object : AksharTranslationProvider {
            override val providerId = "org.akshar.test.spy"
            override val displayName = "Spy Provider"
            override val isOfflineOnly = true
            override fun supports(direction: TranslationDirection) = true
            override fun translate(request: TranslationRequest): TranslationResult {
                providerInvocations++
                return TranslationResult(
                    sourceText = request.text,
                    translatedText = "SHOULD_NOT_HAPPEN",
                    detectedDirection = request.direction,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = true,
                    matchType = TranslationMatchType.EXACT_PHRASE,
                )
            }
        }
        val engine = AksharTranslationEngine(isOfflineEdition = false, defaultProvider = spyProvider)

        val passwordResult = engine.translateOnDemand(
            TranslationRequest(text = "secret123", isSensitiveField = true),
        )
        assertEquals(TranslationMatchType.BLOCKED_PRIVACY, passwordResult.matchType)
        assertEquals("", passwordResult.translatedText)

        val incognitoResult = engine.translateOnDemand(
            TranslationRequest(text = "नमस्ते", isIncognitoSession = true),
        )
        assertEquals(TranslationMatchType.BLOCKED_PRIVACY, incognitoResult.matchType)
        assertEquals("", incognitoResult.translatedText)

        assertEquals(0, providerInvocations, "Provider MUST NEVER be invoked in password or incognito contexts")
    }

    @Test
    fun `strict offline edition rejects non-offline providers while full edition supports opt-in plugins`() {
        val networkLikeProvider = object : AksharTranslationProvider {
            override val providerId = "org.akshar.test.optin.remote"
            override val displayName = "Opt-In External Provider"
            override val isOfflineOnly = false
            override fun supports(direction: TranslationDirection) = true
            override fun translate(request: TranslationRequest): TranslationResult {
                return TranslationResult(
                    sourceText = request.text,
                    translatedText = "plugin:${request.text}",
                    detectedDirection = TranslationDirection.ENGLISH_TO_NEPALI,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = false,
                    matchType = TranslationMatchType.EXACT_PHRASE,
                )
            }
        }

        // Strict Offline Edition MUST refuse non-offline providers
        assertFalse(offlineEngine.registerProvider(networkLikeProvider))
        assertFalse(offlineEngine.selectProvider(networkLikeProvider.providerId))
        assertEquals(OfflineNepaliPhraseTranslator.PROVIDER_ID, offlineEngine.activeProvider().providerId)
        assertFailsWith<IllegalArgumentException> {
            AksharTranslationEngine(isOfflineEdition = true, defaultProvider = networkLikeProvider)
        }

        // Full Edition defaults to offline phrasebook and allows opt-in plugin registration
        assertEquals(OfflineNepaliPhraseTranslator.PROVIDER_ID, fullEngine.activeProvider().providerId)
        assertTrue(fullEngine.registerProvider(networkLikeProvider))
        assertTrue(fullEngine.selectProvider(networkLikeProvider.providerId))
        val customResult = fullEngine.translateOnDemand(TranslationRequest("hello"))
        assertEquals("plugin:hello", customResult.translatedText)
        assertEquals(networkLikeProvider.providerId, customResult.providerId)

        // Even with a Full-edition plugin selected, privacy gate still blocks sensitive fields
        val blockedCustom = fullEngine.translateOnDemand(
            TranslationRequest("my-pin", isSensitiveField = true),
        )
        assertEquals(TranslationMatchType.BLOCKED_PRIVACY, blockedCustom.matchType)
        assertEquals("", blockedCustom.translatedText)
    }
}
