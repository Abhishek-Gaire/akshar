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

import dev.patrickgold.florisboard.ime.editor.EditorContent
import dev.patrickgold.florisboard.ime.editor.EditorRange
import dev.patrickgold.florisboard.ime.editor.OperationUnit
import dev.patrickgold.florisboard.ime.nlp.AksharInputPolicy

/**
 * Lightweight, bounded, pure-Kotlin shadow composing buffer for Romanized Nepali transliteration.
 *
 * Used strictly as a fallback when the host Android editor does not expose a usable rich text
 * window or selection state (for example `TYPE_NULL` raw editors, WebViews, or custom search
 * widgets returning `initialSelStart = -1` / `null` from `getTextBeforeCursor()`).
 *
 * Keeping this tracker pure Kotlin without Android framework dependencies allows deterministic
 * JVM unit tests of multi-word typing, deletion, punctuation, search submission, and layout
 * switching across composition-disabled and selection-less editors.
 */
class RomanizedComposingTracker {
    companion object {
        const val MAX_TOKEN_LENGTH: Int = 64
        private val SENTENCE_BREAK_CHARS = charArrayOf('.', '।', '॥', '?', '!', '\n')
    }

    private val tokenBuffer = StringBuilder()
    private var prevCommittedWord: String? = null

    @get:Synchronized
    val currentToken: String
        get() = tokenBuffer.toString()

    @get:Synchronized
    val previousCommittedWord: String?
        get() = prevCommittedWord

    @Synchronized
    fun hasActiveToken(): Boolean = tokenBuffer.isNotEmpty()

    /**
     * Records committed text from a key press when operating in shadow fallback mode.
     *
     * Token characters (Latin letters, digits, Romanized markers) extend the active Romanized
     * token; whitespace, punctuation, newlines, or non-token scripts terminate the active token.
     */
    @Synchronized
    fun onTextCommitted(text: String) {
        if (text.isEmpty()) return
        val allTokenChars = text.all { AksharInputPolicy.isRomanizedTokenChar(it) }
        if (allTokenChars) {
            if (tokenBuffer.length + text.length <= MAX_TOKEN_LENGTH) {
                tokenBuffer.append(text)
            } else {
                // Exceeded reasonable single-word length; stop tracking to avoid unsafe deletions.
                tokenBuffer.setLength(0)
                prevCommittedWord = null
            }
        } else {
            if (tokenBuffer.isNotEmpty()) {
                prevCommittedWord = tokenBuffer.toString().takeIf { it.isNotBlank() }
                tokenBuffer.setLength(0)
            }
            if (text.any { it in SENTENCE_BREAK_CHARS }) {
                prevCommittedWord = null
            }
        }
    }

    /**
     * Records that the active shadow token was replaced with [committedText] (for example `नमस्ते`).
     */
    @Synchronized
    fun onCandidateCommitted(committedText: String) {
        tokenBuffer.setLength(0)
        prevCommittedWord = committedText.trim().takeIf { it.isNotEmpty() }
    }

    /**
     * Updates the shadow buffer when Backspace is pressed in shadow fallback mode.
     */
    @Synchronized
    fun onBackspace(unit: OperationUnit) {
        when (unit) {
            OperationUnit.CHARACTERS -> {
                if (tokenBuffer.isNotEmpty()) {
                    tokenBuffer.setLength(tokenBuffer.length - 1)
                } else {
                    prevCommittedWord = null
                }
            }
            OperationUnit.WORDS -> {
                tokenBuffer.setLength(0)
                prevCommittedWord = null
            }
        }
    }

    /**
     * Clears both the active token and previous-word context (called on input session change,
     * cursor movement, selection change, layout switch, or Enter/Search submission).
     */
    @Synchronized
    fun onReset() {
        tokenBuffer.setLength(0)
        prevCommittedWord = null
    }

    /**
     * Builds a synthetic [EditorContent] representing the current shadow token (and preceding
     * committed word for bigram context, if any), or `null` when no token is active.
     */
    @Synchronized
    fun syntheticEditorContent(): EditorContent? {
        if (tokenBuffer.isEmpty()) return null
        val token = tokenBuffer.toString()
        val prev = prevCommittedWord
        val fullText = if (prev != null) "$prev $token" else token
        val tokenStart = fullText.length - token.length
        val tokenEnd = fullText.length
        val range = EditorRange(tokenStart, tokenEnd)
        return EditorContent(
            text = fullText,
            offset = 0,
            localSelection = EditorRange.cursor(tokenEnd),
            localComposing = range,
            localCurrentWord = range,
        )
    }
}
