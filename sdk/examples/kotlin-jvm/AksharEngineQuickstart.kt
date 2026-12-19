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

package org.akshar.sdk.examples

import org.akshar.linguistics.AdDate
import org.akshar.linguistics.AksharDictionaryLoader
import org.akshar.linguistics.BakamanKeyMapper
import org.akshar.linguistics.BikramSambatCalendar
import org.akshar.linguistics.ComposeAction
import org.akshar.linguistics.DevanagariDeletionEngine
import org.akshar.linguistics.DevanagariUnicodeComposer
import org.akshar.linguistics.EnglishWordEngine
import org.akshar.linguistics.NepaliAutocorrectEngine
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.NepaliSnippets
import org.akshar.linguistics.NepaliWordPredictor
import org.akshar.linguistics.PreetiUnicodeConverter
import org.akshar.linguistics.RomanizedNepaliTransliterator
import org.akshar.linguistics.UserLexiconOverlay

/**
 * Akshar SDK Kotlin/JVM Quickstart.
 *
 * Demonstrates consuming `:core:nepali-linguistics` (`org.akshar.linguistics.*`) directly with zero
 * network access and zero Android dependencies. Add the Gradle project dependency:
 *
 * ```kotlin
 * dependencies {
 *     implementation(projects.core.nepaliLinguistics)
 * }
 * ```
 */
fun main() {
    demoUnicodeComposition()
    demoDeletionAndAksharaBoundaries()
    demoBakamanKeyMapper()
    demoRomanizedTransliterator()
    demoNepaliWordPredictor()
    demoPhase2KmpApis()
}

private fun applyAction(buffer: String, action: ComposeAction): String =
    buffer.dropLast(action.deleteCharsBeforeCursor) + action.insertText

private fun typeSequence(inputs: List<String>, preetiIkarReorder: Boolean = false): String {
    var text = ""
    for (piece in inputs) {
        val action = DevanagariUnicodeComposer.compose(
            precedingText = text,
            toInsert = piece,
            preetiIkarReorder = preetiIkarReorder,
        )
        text = applyAction(text, action)
    }
    return text
}

/**
 * 1. Devanagari Unicode Composition (Logical Order + Opt-In Preeti `ि` Reorder).
 */
private fun demoUnicodeComposition() {
    println("=== 1. DevanagariUnicodeComposer ===")

    // Standard logical-order typing: consonant followed by matra, double-virama guard, canonical mark sorting.
    val logical = typeSequence(listOf("व", "ि", "द्य", "ा", "र्", "थ", "ी"))
    println("Logical entry       : $logical") // विद्यार्थी

    val doubleViramaGuarded = typeSequence(listOf("क", "्", "्", "ष"))
    println("Double-virama guard : $doubleViramaGuarded") // क्ष

    // Canonicalization fixes out-of-order combining marks (e.g. anusvara typed before aa-matra).
    val normalized = DevanagariUnicodeComposer.normalizeDevanagari("कंा")
    println("Canonical mark sort : $normalized") // कां

    // Preferred Nepali eyelash-ra (RA + VIRAMA + ZWJ) for consistent search & deduplication.
    val eyelashRa = DevanagariUnicodeComposer.toPreferredEyelashRa("गऱ्यो")
    println("Preferred eyelash-ra: $eyelashRa") // गर्‍यो

    // Opt-in Preeti visual-order `ि` reorder: users press `ि` BEFORE the consonant cluster.
    val preetiSthiti = typeSequence(
        inputs = listOf("ि", "स", "्", "थ", "ि", "त"),
        preetiIkarReorder = true,
    )
    println("Preeti `ि` reorder  : $preetiSthiti") // स्थिति

    // Pending `ि` after an existing consonant uses a visibly detached ZWNJ + ि until the next consonant arrives.
    val pendingAction = DevanagariUnicodeComposer.compose("व्य", "ि", preetiIkarReorder = true)
    val resolvedAction = DevanagariUnicodeComposer.compose(
        applyAction("व्य", pendingAction),
        "क",
        preetiIkarReorder = true,
    )
    println("Pending -> resolved : ${applyAction(applyAction("व्य", pendingAction), resolvedAction)}") // व्यकि
}

/**
 * 2. Per-Unit Devanagari Backspace & Akshara Cursor Boundaries.
 */
private fun demoDeletionAndAksharaBoundaries() {
    println("\n=== 2. DevanagariDeletionEngine ===")

    // Per-unit backspace peels off one logical editing step at a time (matra, virama, consonant).
    var text = "नमस्ते"
    val steps = mutableListOf(text)
    while (text.isNotEmpty()) {
        val count = DevanagariDeletionEngine.charsToDeleteBeforeCursor(text) ?: break
        text = text.dropLast(count)
        steps += text
    }
    println("Backspace steps     : ${steps.joinToString(" -> ")}") // नमस्ते -> नमस्त -> नमस् -> नमस -> नम -> न ->

    // Virama + ZWJ/ZWNJ pairs are deleted atomically so no orphan joiner remains.
    val eyelashHalf = "गर्\u200D"
    println("Delete virama+ZWJ   : ${DevanagariDeletionEngine.charsToDeleteBeforeCursor(eyelashHalf)} UTF-16 units") // 2

    // Non-Devanagari / emoji returns null so hosts delegate to platform ICU grapheme deletion.
    println("Flag emoji delegate : ${DevanagariDeletionEngine.charsToDeleteBeforeCursor("🇳🇵")}") // null

    // Akshara boundary segmentation groups full conjuncts + matras + modifiers for cursor navigation.
    val word = "राष्ट्रियता"
    val aksharas = mutableListOf<String>()
    var cursor = 0
    while (cursor < word.length) {
        val next = DevanagariDeletionEngine.nextAksharaBoundary(word, cursor)
        aksharas += word.substring(cursor, next)
        cursor = next
    }
    val prevFromEnd = DevanagariDeletionEngine.previousAksharaBoundary(word, word.length)
    println("Akshara segments    : ${aksharas.joinToString(" | ")}") // रा | ष्ट्रि | य | ता
    println("Prev boundary of end: index $prevFromEnd ('${word.substring(prevFromEnd)}')") // 9 ('ता')
}

/**
 * 3. Traditional Bakaman Hardware/ASCII Key Mapping (MPP Traditional & Preeti Half-Consonant Variants).
 */
private fun demoBakamanKeyMapper() {
    println("\n=== 3. BakamanKeyMapper ===")

    val mppKeyS = BakamanKeyMapper.mapAsciiKey('S', BakamanKeyMapper.Variant.MPP_TRADITIONAL)
    val preetiKeyS = BakamanKeyMapper.mapAsciiKey('S', BakamanKeyMapper.Variant.PREETI_HALF_CONSONANT)
    println("Shift+S (MPP)       : $mppKeyS") // ङ्क
    println("Shift+S (Preeti)    : $preetiKeyS") // क्

    val swatantrata = BakamanKeyMapper.typeSequence(";\\jtg\\qtf")
    val nepal = BakamanKeyMapper.typeSequence("g]kfn g]kfnL")
    val preetiCluster = BakamanKeyMapper.typeSequence("St", BakamanKeyMapper.Variant.PREETI_HALF_CONSONANT)
    println("MPP sequence        : $swatantrata | $nepal") // स्वतन्त्रता | नेपाल नेपाली
    println("Preeti half-form    : $preetiCluster") // क्त
}

/**
 * 4. Hybrid Romanized Nepali Transliteration (Including Mixed Nepali–English Preservation & Bypass).
 */
private fun demoRomanizedTransliterator() {
    println("\n=== 4. RomanizedNepaliTransliterator ===")

    val transliterator = RomanizedNepaliTransliterator()

    val namaste = transliterator.transliterate("namaste")
    println("namaste -> ${namaste.joinToString { "${it.text}(auto=${it.isAutoCommit}, verbatim=${it.isVerbatim})" }}")

    // Bigram context boosts likely continuations ("मेरो" -> "नाम").
    val contextual = transliterator.transliterate("naam", previousNepaliWord = "मेरो")
    println("मेरो + naam -> ${contextual.first().text}") // नाम

    // URLs, emails, handles, hashtags, numbers, and camelCase/snake_case identifiers pass through untouched.
    val url = "https://akshar.org"
    println("Bypassed '$url': ${transliterator.isBypassedToken(url)}") // true

    // Mixed Nepali–English sentence: everyday English words ("office") stay verbatim without auto-commit.
    val tokens = listOf("aaja", "office", "jaana", "ali", "dhila", "hunchha")
    var previousNepali: String? = null
    val output = tokens.map { token ->
        val candidates = transliterator.transliterate(token, previousNepaliWord = previousNepali)
        val chosen = candidates.firstOrNull { it.isAutoCommit } ?: candidates.first()
        if (!chosen.isVerbatim) previousNepali = chosen.text
        chosen.text
    }
    println("Mixed sentence      : ${output.joinToString(" ")}") // आज office जान अलि ढिला हुन्छ
}

/**
 * 5. Conservative Devanagari Word Completion & Next-Word Prediction.
 */
private fun demoNepaliWordPredictor() {
    println("\n=== 5. NepaliWordPredictor ===")

    val predictor = NepaliWordPredictor()

    val completions = predictor.predictCompletions("नम", maxCandidates = 4)
    println("Completions('नम')   : ${completions.map { it.text }}") // e.g. [नमस्ते, नमस्कार, ...]

    val contextCompletions = predictor.predictCompletions("न", previousNepaliWord = "मेरो", maxCandidates = 3)
    println("मेरो + 'न'          : ${contextCompletions.map { it.text }}") // first: नाम

    val nextWords = predictor.predictNextWords("मेरो", maxCandidates = 4)
    println("Next after 'मेरो'   : ${nextWords.map { it.text }}") // e.g. [नाम, देश, घर, ...]
}

/**
 * 6. Phase 2 KMP APIs in `:core:nepali-linguistics`.
 *
 * Demonstrates external `akshar-dict-v1` loading, `UserLexiconOverlay`, `EnglishWordEngine`,
 * `NepaliAutocorrectEngine`, `BikramSambatCalendar`, `PreetiUnicodeConverter`, and `NepaliSnippets`.
 */
private fun demoPhase2KmpApis() {
    println("\n=== 6. Phase 2 KMP APIs ===")

    // (a) AksharDictionaryLoader: merge an `akshar-dict-v1` TSV pack on top of the built-in starter lexicon.
    val sampleTsv = """
        # akshar-dict-v1 locale=ne-NP license=CC0-1.0
        अक्षर	250	0
        राराताल	215	0
        तपाई	172	2
    """.trimIndent()
    val enrichedLexicon: NepaliCoreLexicon = AksharDictionaryLoader.loadNepaliLexicon(sampleTsv)
    println("Merged lexicon size : ${enrichedLexicon.size} (contains 'अक्षर': ${"अक्षर" in enrichedLexicon})")

    // (b) UserLexiconOverlay: personal words, shortcuts, and rejection learning (strict no-op in private sessions).
    val overlay = UserLexiconOverlay()
    overlay.addWord("अक्षर", frequency = 900, localeTag = "ne")
    overlay.addShortcut("नम", "नमस्ते, आरामै हुनुहुन्छ?")
    overlay.recordRejection(rawTyped = "बिद्यार्थी", rejectedText = "विद्यार्थी", isPrivateSession = false)

    // (c) NepaliAutocorrectEngine: suggestions-only by default; strictly gated conservative opt-in.
    val autocorrect = NepaliAutocorrectEngine(enrichedLexicon)
    val defaultSuggestions = autocorrect.suggest("बिद्यार्थी")
    println("Autocorrect default : ${defaultSuggestions.first().text} (autoCommit=${defaultSuggestions.first().isAutoCommit})")
    val suppressedAfterReject = autocorrect.suggest(
        typed = "बिद्यार्थी",
        conservativeAutocorrectOptIn = true,
        overlay = overlay,
    )
    println("After 1 rejection   : autoCommit=${suppressedAfterReject.any { it.isAutoCommit }}") // false

    // (d) EnglishWordEngine: bilingual English completion & conservative QWERTY typo correction.
    val english = EnglishWordEngine.builtIn()
    val englishCandidates = english.suggest("teh", autocorrectEnabled = true, overlay = overlay)
    println("English 'teh'       : ${englishCandidates.first().text} (autoCommit=${englishCandidates.first().isAutoCommit})")

    // (e) BikramSambatCalendar: pure-Kotlin BS <-> AD conversion (BS 1970..2100).
    val newYear2083 = BikramSambatCalendar.adToBs(AdDate(2026, 4, 14))
    println("BS 2083 New Year    : ${BikramSambatCalendar.formatNepaliWithWeekday(newYear2083)}") // मंगलबार, २०८३ बैशाख १

    // (f) PreetiUnicodeConverter: clean-room document converter (no proprietary Preeti.ttf needed).
    val unicodeFromPreeti = PreetiUnicodeConverter.preetiToUnicode("ljBfyL{ sfo{qmd")
    println("Preeti -> Unicode   : $unicodeFromPreeti") // विद्यार्थी कार्यक्रम

    // (g) NepaliSnippets: ready-made Nepali phrases searchable in Devanagari or Romanized hints.
    val greetingSnippets = NepaliSnippets.search("namaste").map { it.text }
    println("Snippets('namaste') : $greetingSnippets")
}
