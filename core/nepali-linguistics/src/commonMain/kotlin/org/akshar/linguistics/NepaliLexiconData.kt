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

/**
 * Registry of the built-in lexicon text blocks. Each block is a separate constant kept well below
 * the JVM class-file limit of 65535 bytes per string constant, and parsing happens once, lazily,
 * inside [NepaliCoreLexicon.default] so no large method bodies are generated.
 */
internal object NepaliLexiconData {
    val entryChunks: List<String>
        get() = listOf(
            LexiconCoreWords.FUNCTION_WORDS,
            LexiconCoreWords.CONVERSATION_AND_PEOPLE,
            LexiconCoreWords.TIME_QUESTIONS_NUMBERS,
            LexiconEverydayWords.BODY_FOOD_HOME,
            LexiconEverydayWords.NATURE_PLACES_OBJECTS,
            LexiconEverydayWords.ADJECTIVES_FEELINGS,
            LexiconVerbs.CORE_VERBS,
            LexiconVerbs.COMMON_VERBS,
            LexiconVerbs.MORE_VERBS,
            LexiconFormalWords.ADMINISTRATION,
            LexiconFormalWords.EDUCATION_SOCIETY_TECH,
            LexiconFormalWords.LITERARY_CULTURE_CALENDAR,
            LexiconGeography.NEPAL_GEOGRAPHY,
            LexiconGeography.WORLD_AND_LOANWORDS,
        )

    val bigramChunks: List<String>
        get() = listOf(LexiconBigrams.BIGRAMS)
}
