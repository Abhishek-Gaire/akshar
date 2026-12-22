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

import dev.patrickgold.florisboard.ime.editor.FlorisEditorInfo
import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.keyboard.IncognitoMode
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import org.akshar.linguistics.DevanagariScript
import org.akshar.linguistics.SensitiveTokenFilter

/**
 * Immutable privacy decision for personalization in the active editor session.
 *
 * @property canLearn Whether typing or suggestion actions in this field may update personal or
 *  learned data (in RAM or on disk), including usage counts, bigrams, rejections, blocked words,
 *  and emoji usage history.
 * @property canUsePersonalData Whether suggestion, transliteration, spell-check, and glide engines
 *  may read from the user's personal overlay (manual personal dictionary words, shortcuts, learned
 *  usage, and rejections) in this field.
 */
data class PersonalizationPrivacyDecision(
    val canLearn: Boolean,
    val canUsePersonalData: Boolean,
) {
    /**
     * Convenience flag matching [SuggestionProvider]'s `isPrivateSession` contract: `true` whenever
     * learning and retention must be disabled in this session.
     */
    val isPrivateSession: Boolean
        get() = !canLearn

    companion object {
        val ALLOW_ALL = PersonalizationPrivacyDecision(canLearn = true, canUsePersonalData = true)
        val READ_ONLY = PersonalizationPrivacyDecision(canLearn = false, canUsePersonalData = true)
        val BLOCK_ALL = PersonalizationPrivacyDecision(canLearn = false, canUsePersonalData = false)
    }
}

/**
 * Single source of truth deciding whether the active editor field may update learned/personal data
 * ([PersonalizationPrivacyDecision.canLearn]) and whether suggestions may read from the personal
 * overlay ([PersonalizationPrivacyDecision.canUsePersonalData]).
 *
 * Pure Kotlin over plain values so every rule and edge case is directly unit-tested on the JVM
 * without Android framework stubs.
 */
object PersonalizationPrivacyGate {
    /**
     * Whole-word markers indicating OTP, PIN, passcode, password, or payment security fields.
     *
     * Matched strictly on full tokens (never as substrings of ordinary words such as "spinning",
     * "opinion", "desktop", or "पिनास"). Covers plain-text fields that apps label as password or
     * mobile banking PIN (MPIN, TPIN) without using a password input type.
     */
    val SENSITIVE_SINGLE_TOKEN_MARKERS: Set<String> = setOf(
        "otp",
        "passcode",
        "password",
        "passphrase",
        "pin",
        "mpin",
        "tpin",
        "pincode",
        "cvv",
        "cvc",
        "expiry",
        "iban",
        "ओटीपी",
        "ओटिपी",
        "पिन",
        "पासवर्ड",
    )

    /**
     * Consecutive two-word phrase markers indicating OTP, verification code, or payment fields.
     * Separators (spaces, hyphens, underscores, camelCase boundaries) normalize into token pairs,
     * so "one-time", "one time", and "OneTime" all match `("one", "time")`.
     */
    val SENSITIVE_PHRASE_MARKERS: Set<Pair<String, String>> = setOf(
        "one" to "time",
        "verification" to "code",
        "pass" to "code",
        "card" to "number",
        "credit" to "card",
        "debit" to "card",
        "routing" to "number",
        "account" to "number",
        "security" to "code",
        "secret" to "key",
        "secret" to "code",
        "recovery" to "phrase",
        "seed" to "phrase",
    )

    /** Most space-separated words one recordable candidate may hold (multi-word expressions). */
    private const val MAX_RECORDABLE_WORDS: Int = 4

    /** Longest short everyday word that [isRecordableText] keeps although it is too short to learn. */
    private const val MAX_SHORT_WORD_LENGTH: Int = 4

    /**
     * Returns `true` when [text] may be kept in the in-memory word usage, next-word, and rejection
     * records.
     *
     * Every space-separated word must pass [SensitiveTokenFilter.isLearnable] (no digits, email or
     * web addresses, symbols, mixed scripts, or code-like tokens) or be a short everyday word that
     * is too short to learn as vocabulary, such as म, छ, हो, ok, or hi. An OTP, phone number,
     * email address, or password typed in an ordinary text field is therefore never recorded and
     * never comes back as a next-word prediction.
     */
    fun isRecordableText(text: String): Boolean {
        val words = text.trim().split(' ').filter { it.isNotEmpty() }
        return words.isNotEmpty() && words.size <= MAX_RECORDABLE_WORDS && words.all { isRecordableWord(it) }
    }

    private fun isRecordableWord(word: String): Boolean {
        if (SensitiveTokenFilter.isLearnable(word)) return true
        if (word.length > MAX_SHORT_WORD_LENGTH) return false
        if (word.all { isAsciiLetter(it) }) return word.length < SensitiveTokenFilter.MIN_LATIN_LETTERS
        val first = word[0]
        return (DevanagariScript.isConsonant(first) || DevanagariScript.isIndependentVowel(first)) &&
            word.drop(1).all { DevanagariScript.isCombiningMark(it) }
    }

    /**
     * Evaluates personalization permissions for the active input session from plain values.
     *
     * Decision rules (applied in order):
     * 1. Password fields (all password variations, including numeric PIN
     *    `TYPE_NUMBER_VARIATION_PASSWORD`): both flags `false`.
     * 2. Effective incognito (`IncognitoMode.FORCE_ON`, or `IncognitoMode.DYNAMIC_ON_OFF` when
     *    `flagNoPersonalizedLearning` is set or the user toggled incognito): both flags `false`.
     * 3. OTP / PIN / payment fields detected conservatively from plain-text hints: both flags
     *    `false`.
     * 4. `IME_FLAG_NO_PERSONALIZED_LEARNING` with `IncognitoMode.FORCE_OFF`: `canLearn = false`
     *    (honors the Android no-learning contract), `canUsePersonalData = personalizedSuggestionsEnabledByUser`.
     * 5. Email, web email, URI, number, phone, datetime, and raw (`TYPE_NULL`) editors:
     *    `canLearn = false`, `canUsePersonalData = personalizedSuggestionsEnabledByUser`.
     * 6. Ordinary text fields: respects [learningEnabledByUser] and
     *    [personalizedSuggestionsEnabledByUser].
     */
    fun evaluate(
        inputType: InputAttributes.Type,
        inputVariation: InputAttributes.Variation,
        keyVariation: KeyVariation,
        flagNoPersonalizedLearning: Boolean,
        incognitoMode: IncognitoMode,
        isUserIncognitoToggled: Boolean,
        hintText: String? = null,
        privateImeOptions: String? = null,
        fieldName: String? = null,
        label: String? = null,
        learningEnabledByUser: Boolean = true,
        personalizedSuggestionsEnabledByUser: Boolean = true,
    ): PersonalizationPrivacyDecision {
        // Rule 1: Password fields (including numeric PIN TYPE_NUMBER_VARIATION_PASSWORD).
        if (AksharInputPolicy.isPasswordField(keyVariation, inputVariation)) {
            return PersonalizationPrivacyDecision.BLOCK_ALL
        }

        // Rule 2: Effective incognito session.
        val isEffectiveIncognito = when (incognitoMode) {
            IncognitoMode.FORCE_ON -> true
            IncognitoMode.FORCE_OFF -> false
            IncognitoMode.DYNAMIC_ON_OFF -> flagNoPersonalizedLearning || isUserIncognitoToggled
        }
        if (isEffectiveIncognito) {
            return PersonalizationPrivacyDecision.BLOCK_ALL
        }

        // Rule 5 (checked before Rules 3 and 4 so OTP/PIN/payment fields always suppress
        // personal data even when declared as numeric or combined with FORCE_OFF):
        if (hasSensitiveFieldHint(
                hintText = hintText,
                privateImeOptions = privateImeOptions,
                fieldName = fieldName,
                label = label,
            )
        ) {
            return PersonalizationPrivacyDecision.BLOCK_ALL
        }

        // Rule 3: IME_FLAG_NO_PERSONALIZED_LEARNING with IncognitoMode.FORCE_OFF.
        if (flagNoPersonalizedLearning) {
            return PersonalizationPrivacyDecision(
                canLearn = false,
                canUsePersonalData = personalizedSuggestionsEnabledByUser,
            )
        }

        // Rule 4: Email, web email, URI, number, phone, datetime, and raw TYPE_NULL editors.
        val isStructuredOrRawField = inputType == InputAttributes.Type.NULL ||
            AksharInputPolicy.isNonTextField(inputType) ||
            AksharInputPolicy.isEmailField(keyVariation, inputVariation) ||
            AksharInputPolicy.isUriField(keyVariation, inputVariation)
        if (isStructuredOrRawField) {
            return PersonalizationPrivacyDecision(
                canLearn = false,
                canUsePersonalData = personalizedSuggestionsEnabledByUser,
            )
        }

        // Rule 6: Ordinary text fields.
        return PersonalizationPrivacyDecision(
            canLearn = learningEnabledByUser,
            canUsePersonalData = personalizedSuggestionsEnabledByUser,
        )
    }

    /**
     * Convenience wrapper for Android runtime callers holding a [FlorisEditorInfo].
     */
    fun evaluate(
        editorInfo: FlorisEditorInfo,
        keyVariation: KeyVariation,
        incognitoMode: IncognitoMode,
        isUserIncognitoToggled: Boolean,
        learningEnabledByUser: Boolean = true,
        personalizedSuggestionsEnabledByUser: Boolean = true,
    ): PersonalizationPrivacyDecision {
        return evaluate(
            inputType = editorInfo.inputAttributes.type,
            inputVariation = editorInfo.inputAttributes.variation,
            keyVariation = keyVariation,
            flagNoPersonalizedLearning = editorInfo.imeOptions.flagNoPersonalizedLearning,
            incognitoMode = incognitoMode,
            isUserIncognitoToggled = isUserIncognitoToggled,
            hintText = editorInfo.hintText,
            privateImeOptions = editorInfo.privateImeOptions,
            fieldName = editorInfo.fieldName,
            label = editorInfo.label,
            learningEnabledByUser = learningEnabledByUser,
            personalizedSuggestionsEnabledByUser = personalizedSuggestionsEnabledByUser,
        )
    }

    /**
     * Returns `true` if any of the supplied plain-text editor metadata strings contains a clear
     * OTP, PIN, passcode, or payment marker. Each metadata string is inspected independently so
     * unrelated words across different fields cannot accidentally form a phrase match.
     */
    fun hasSensitiveFieldHint(
        hintText: String? = null,
        privateImeOptions: String? = null,
        fieldName: String? = null,
        label: String? = null,
    ): Boolean {
        return matchesSensitiveHint(hintText) ||
            matchesSensitiveHint(privateImeOptions) ||
            matchesSensitiveHint(fieldName) ||
            matchesSensitiveHint(label)
    }

    private fun matchesSensitiveHint(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val tokens = tokenizeHint(raw)
        if (tokens.isEmpty()) return false
        for (i in tokens.indices) {
            val token = tokens[i]
            if (token in SENSITIVE_SINGLE_TOKEN_MARKERS) {
                return true
            }
            if (i + 1 < tokens.size && (token to tokens[i + 1]) in SENSITIVE_PHRASE_MARKERS) {
                return true
            }
        }
        return false
    }

    /**
     * Splits [raw] into lowercase ASCII word tokens (splitting camelCase and acronym boundaries so
     * identifiers like `userPin`, `cardNumber`, and `OTPCode` tokenize cleanly) and Devanagari
     * word tokens, treating spaces, digits, and punctuation as token boundaries.
     */
    internal fun tokenizeHint(raw: String): List<String> {
        val tokens = ArrayList<String>()
        val len = raw.length
        var i = 0
        while (i < len) {
            val c = raw[i]
            when {
                isAsciiLetter(c) -> {
                    val start = i
                    i++
                    while (i < len && isAsciiLetter(raw[i])) {
                        val prev = raw[i - 1]
                        val curr = raw[i]
                        val nextIsLower = i + 1 < len && raw[i + 1] in 'a'..'z'
                        val camelBoundary = (prev in 'a'..'z' && curr in 'A'..'Z') ||
                            (prev in 'A'..'Z' && curr in 'A'..'Z' && nextIsLower)
                        if (camelBoundary) break
                        i++
                    }
                    tokens.add(asciiLowercase(raw, start, i))
                }
                AksharInputPolicy.isDevanagariWordChar(c) -> {
                    val start = i
                    i++
                    while (i < len) {
                        val ch = raw[i]
                        if (AksharInputPolicy.isDevanagariWordChar(ch) ||
                            ch == DevanagariScript.ZWJ ||
                            ch == DevanagariScript.ZWNJ
                        ) {
                            i++
                        } else {
                            break
                        }
                    }
                    var end = i
                    while (end > start &&
                        (raw[end - 1] == DevanagariScript.ZWJ || raw[end - 1] == DevanagariScript.ZWNJ)
                    ) {
                        end--
                    }
                    if (end > start) {
                        tokens.add(raw.substring(start, end))
                    }
                }
                else -> i++
            }
        }
        return tokens
    }

    private fun isAsciiLetter(c: Char): Boolean = (c in 'a'..'z') || (c in 'A'..'Z')

    private fun asciiLowercase(source: String, start: Int, end: Int): String {
        val sb = StringBuilder(end - start)
        for (idx in start until end) {
            val ch = source[idx]
            sb.append(if (ch in 'A'..'Z') (ch.code + 32).toChar() else ch)
        }
        return sb.toString()
    }
}
