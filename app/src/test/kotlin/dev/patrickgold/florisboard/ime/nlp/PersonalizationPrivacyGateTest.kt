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

package dev.patrickgold.florisboard.ime.nlp

import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.keyboard.IncognitoMode
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PersonalizationPrivacyGateTest {

    private fun eval(
        inputType: InputAttributes.Type = InputAttributes.Type.TEXT,
        inputVariation: InputAttributes.Variation = InputAttributes.Variation.NORMAL,
        keyVariation: KeyVariation = KeyVariation.NORMAL,
        flagNoPersonalizedLearning: Boolean = false,
        incognitoMode: IncognitoMode = IncognitoMode.DYNAMIC_ON_OFF,
        isUserIncognitoToggled: Boolean = false,
        hintText: String? = null,
        privateImeOptions: String? = null,
        fieldName: String? = null,
        label: String? = null,
        learningEnabledByUser: Boolean = true,
        personalizedSuggestionsEnabledByUser: Boolean = true,
    ): PersonalizationPrivacyDecision {
        return PersonalizationPrivacyGate.evaluate(
            inputType = inputType,
            inputVariation = inputVariation,
            keyVariation = keyVariation,
            flagNoPersonalizedLearning = flagNoPersonalizedLearning,
            incognitoMode = incognitoMode,
            isUserIncognitoToggled = isUserIncognitoToggled,
            hintText = hintText,
            privateImeOptions = privateImeOptions,
            fieldName = fieldName,
            label = label,
            learningEnabledByUser = learningEnabledByUser,
            personalizedSuggestionsEnabledByUser = personalizedSuggestionsEnabledByUser,
        )
    }

    @Test
    fun `rule 1 blocks learning and personal data for all password variations including numeric PIN`() {
        val passwordCases = listOf(
            eval(keyVariation = KeyVariation.PASSWORD),
            eval(inputVariation = InputAttributes.Variation.PASSWORD),
            eval(inputVariation = InputAttributes.Variation.VISIBLE_PASSWORD),
            eval(inputVariation = InputAttributes.Variation.WEB_PASSWORD),
            // TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD maps to Type.NUMBER + Variation.PASSWORD
            eval(
                inputType = InputAttributes.Type.NUMBER,
                inputVariation = InputAttributes.Variation.PASSWORD,
                keyVariation = KeyVariation.NORMAL,
            ),
            // Even when incognito is FORCE_OFF, password fields must stay completely blocked
            eval(
                inputType = InputAttributes.Type.NUMBER,
                inputVariation = InputAttributes.Variation.PASSWORD,
                incognitoMode = IncognitoMode.FORCE_OFF,
            ),
        )
        for (decision in passwordCases) {
            assertEquals(PersonalizationPrivacyDecision.BLOCK_ALL, decision)
            assertFalse(decision.canLearn)
            assertFalse(decision.canUsePersonalData)
            assertTrue(decision.isPrivateSession)
        }
    }

    @Test
    fun `rule 2 blocks learning and personal data under effective incognito`() {
        // FORCE_ON always blocks both
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(incognitoMode = IncognitoMode.FORCE_ON, isUserIncognitoToggled = false),
        )
        // DYNAMIC_ON_OFF with IME_FLAG_NO_PERSONALIZED_LEARNING blocks both
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(
                incognitoMode = IncognitoMode.DYNAMIC_ON_OFF,
                flagNoPersonalizedLearning = true,
                isUserIncognitoToggled = false,
            ),
        )
        // DYNAMIC_ON_OFF with manual user incognito toggle blocks both
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(
                incognitoMode = IncognitoMode.DYNAMIC_ON_OFF,
                flagNoPersonalizedLearning = false,
                isUserIncognitoToggled = true,
            ),
        )
        // DYNAMIC_ON_OFF with neither flag nor toggle allows both in normal text fields
        assertEquals(
            PersonalizationPrivacyDecision.ALLOW_ALL,
            eval(
                incognitoMode = IncognitoMode.DYNAMIC_ON_OFF,
                flagNoPersonalizedLearning = false,
                isUserIncognitoToggled = false,
            ),
        )
    }

    @Test
    fun `rule 3 honors IME_FLAG_NO_PERSONALIZED_LEARNING even when incognito is FORCE_OFF`() {
        val decision = eval(
            incognitoMode = IncognitoMode.FORCE_OFF,
            flagNoPersonalizedLearning = true,
            isUserIncognitoToggled = false,
        )
        assertEquals(PersonalizationPrivacyDecision.READ_ONLY, decision)
        assertFalse(decision.canLearn)
        assertTrue(decision.canUsePersonalData)
        assertTrue(decision.isPrivateSession)

        // FORCE_OFF ignores stale user toggle state for ordinary fields without the flag
        assertEquals(
            PersonalizationPrivacyDecision.ALLOW_ALL,
            eval(
                incognitoMode = IncognitoMode.FORCE_OFF,
                flagNoPersonalizedLearning = false,
                isUserIncognitoToggled = true,
            ),
        )

        // FORCE_OFF + flagNoPersonalizedLearning still blocks personal data if the field is an OTP/payment field
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(
                incognitoMode = IncognitoMode.FORCE_OFF,
                flagNoPersonalizedLearning = true,
                hintText = "Enter CVV",
            ),
        )
    }

    @Test
    fun `rule 4 disables learning but preserves personal overlay for email, URI, number, phone, datetime, and raw editors`() {
        val structuredFields = listOf(
            eval(keyVariation = KeyVariation.EMAIL_ADDRESS, inputVariation = InputAttributes.Variation.EMAIL_ADDRESS),
            eval(inputVariation = InputAttributes.Variation.EMAIL_ADDRESS),
            eval(inputVariation = InputAttributes.Variation.WEB_EMAIL_ADDRESS),
            eval(keyVariation = KeyVariation.URI, inputVariation = InputAttributes.Variation.URI),
            eval(inputVariation = InputAttributes.Variation.URI),
            eval(inputType = InputAttributes.Type.NUMBER, inputVariation = InputAttributes.Variation.NORMAL),
            eval(inputType = InputAttributes.Type.PHONE),
            eval(inputType = InputAttributes.Type.DATETIME, inputVariation = InputAttributes.Variation.DATE),
            eval(inputType = InputAttributes.Type.DATETIME, inputVariation = InputAttributes.Variation.TIME),
            eval(inputType = InputAttributes.Type.NULL),
        )
        for (decision in structuredFields) {
            assertEquals(PersonalizationPrivacyDecision.READ_ONLY, decision)
            assertFalse(decision.canLearn)
            assertTrue(decision.canUsePersonalData)
            assertTrue(decision.isPrivateSession)
        }
    }

    @Test
    fun `rule 5 blocks learning and personal data for OTP, PIN, and payment markers across editor metadata`() {
        val sensitiveHints = listOf(
            "Enter OTP",
            "6-digit OTP code",
            "One-time password",
            "One time code",
            "Verification code",
            "Passcode",
            "Enter your PIN",
            "mPIN",
            "CVV",
            "CVV2",
            "CVC",
            "Card number",
            "Credit card",
            "Debit card",
            "Expiry (MM/YY)",
            "IBAN",
            "Routing number",
            "Account number",
            "ओटीपी",
            "ओटीपी राख्नुहोस्",
            "ओटिपी कोड",
            "पिन",
            "४ अंकको पिन नम्बर",
            "Enter password",
            "Passphrase",
            "MPIN",
            "TPIN",
            "Security code",
            "Secret key",
            "Recovery phrase",
            "Seed phrase",
            "पासवर्ड",
        )
        for (hint in sensitiveHints) {
            assertEquals(
                PersonalizationPrivacyDecision.BLOCK_ALL,
                eval(hintText = hint),
                "Expected hintText='$hint' to block both learning and personal data",
            )
            // Numeric OTP/PIN fields without PASSWORD variation must also block personal data
            assertEquals(
                PersonalizationPrivacyDecision.BLOCK_ALL,
                eval(inputType = InputAttributes.Type.NUMBER, hintText = hint),
                "Expected numeric field with hintText='$hint' to block both learning and personal data",
            )
        }

        // Metadata in privateImeOptions, fieldName, and label
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(privateImeOptions = "com.example.bank.otp=true"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(fieldName = "cardNumber"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(fieldName = "userPin"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(fieldName = "OTPCode"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(fieldName = "routing_number"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(label = "CVV"),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(label = "पिन"),
        )
    }

    @Test
    fun `rule 5 avoids false positives on ordinary words containing pin or otp as substrings`() {
        val benignHints = listOf(
            "Spinning class notes",
            "Share your opinion",
            "Desktop or laptop",
            "Pine tree",
            "Hotspot name",
            "Shopping list",
            "Write a message",
            "Search",
            "पिनास उपचार",
            "गोपिनी गीत",
            "com.google.android.inputmethod.latin.noMicrophoneKey",
            "nm",
            "Security news",
            "Secret recipe",
            "Recovery tips",
            "Seed bank",
        )
        for (hint in benignHints) {
            assertEquals(
                PersonalizationPrivacyDecision.ALLOW_ALL,
                eval(hintText = hint),
                "Expected benign hintText='$hint' not to trigger sensitive hint block",
            )
        }

        // Separate metadata fields must not combine into a false phrase match
        assertEquals(
            PersonalizationPrivacyDecision.ALLOW_ALL,
            eval(hintText = "Step one", fieldName = "time"),
        )
    }

    @Test
    fun `isRecordableText keeps everyday words and drops codes, numbers, and addresses`() {
        val recordable = listOf(
            "नेपाल",
            "म",
            "छ",
            "हो",
            "ok",
            "Hi",
            "I",
            "travel",
            "don't",
            "नमस्ते हजुर",
            "गर्\u200Dयो",
        )
        for (text in recordable) {
            assertTrue(PersonalizationPrivacyGate.isRecordableText(text), "Expected '$text' to be recordable")
        }
        val notRecordable = listOf(
            "",
            "  ",
            "482910",
            "4829",
            "9841000000",
            "user@bank.com",
            "https://x.com",
            "Pass@123",
            "४८२९१०",
            "a1",
            "deadbeefcafe",
            "my otp 482910",
            "one two three four five",
        )
        for (text in notRecordable) {
            assertFalse(PersonalizationPrivacyGate.isRecordableText(text), "Expected '$text' not to be recordable")
        }
    }

    @Test
    fun `rule 6 allows both in ordinary text fields and respects user personalization toggle seam`() {
        val normalVariations = listOf(
            InputAttributes.Variation.NORMAL,
            InputAttributes.Variation.SHORT_MESSAGE,
            InputAttributes.Variation.LONG_MESSAGE,
            InputAttributes.Variation.FILTER,
            InputAttributes.Variation.WEB_EDIT_TEXT,
        )
        for (variation in normalVariations) {
            assertEquals(
                PersonalizationPrivacyDecision.ALLOW_ALL,
                eval(inputVariation = variation),
            )
        }

        // User toggles seam (for future Settings toggles)
        assertEquals(
            PersonalizationPrivacyDecision(canLearn = false, canUsePersonalData = true),
            eval(learningEnabledByUser = false, personalizedSuggestionsEnabledByUser = true),
        )
        assertEquals(
            PersonalizationPrivacyDecision(canLearn = true, canUsePersonalData = false),
            eval(learningEnabledByUser = true, personalizedSuggestionsEnabledByUser = false),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(learningEnabledByUser = false, personalizedSuggestionsEnabledByUser = false),
        )
        // Personalized suggestions disabled by user also applies to Rule 3 and Rule 4 fields
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(
                incognitoMode = IncognitoMode.FORCE_OFF,
                flagNoPersonalizedLearning = true,
                personalizedSuggestionsEnabledByUser = false,
            ),
        )
        assertEquals(
            PersonalizationPrivacyDecision.BLOCK_ALL,
            eval(
                inputVariation = InputAttributes.Variation.EMAIL_ADDRESS,
                personalizedSuggestionsEnabledByUser = false,
            ),
        )
    }

    @Test
    fun `AksharInputPolicy isPrivateOrSensitiveInput delegates consistently to PersonalizationPrivacyGate`() {
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = true,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.NORMAL,
                incognitoMode = IncognitoMode.FORCE_OFF,
            )
        )
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = false,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.EMAIL_ADDRESS,
            )
        )
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = false,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.NORMAL,
                inputType = InputAttributes.Type.NUMBER,
            )
        )
        assertTrue(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = false,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.NORMAL,
                hintText = "Enter OTP",
            )
        )
        assertFalse(
            AksharInputPolicy.isPrivateOrSensitiveInput(
                isIncognitoMode = false,
                flagNoPersonalizedLearning = false,
                keyVariation = KeyVariation.NORMAL,
                inputVariation = InputAttributes.Variation.NORMAL,
                hintText = "Write a note",
            )
        )
    }
}
