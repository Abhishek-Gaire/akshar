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

package dev.patrickgold.florisboard.ime.keyboard

import dev.patrickgold.florisboard.ime.core.AksharDefaultSubtypes
import dev.patrickgold.florisboard.ime.popup.PopupMapping
import dev.patrickgold.florisboard.ime.text.composing.DevanagariUnicodeComposer
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import dev.patrickgold.florisboard.ime.text.keyboard.MultiTextKeyData
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyData
import dev.patrickgold.florisboard.lib.io.loadJsonAsset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.akshar.linguistics.DevanagariDeletionEngine
import org.akshar.linguistics.DevanagariUnicodeComposer as CoreDevanagariComposer
import java.io.File
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NepaliUnicodePhoneticLayoutTest {

    companion object {
        private const val DOTTED_CIRCLE_CODE = 0x25CC
        private const val DOTTED_CIRCLE_CHAR = '\u25CC'

        private data class ExpectedKeyPair(
            val normalCode: Int,
            val normalLabel: String,
            val shiftCode: Int,
            val shiftLabel: String,
        )

        private val EXPECTED_ROWS: List<List<ExpectedKeyPair>> = listOf(
            // Row 1 (11 keys)
            listOf(
                ExpectedKeyPair(2335, "ट", 2336, "ठ"),
                ExpectedKeyPair(2380, "◌ौ", 2324, "औ"),
                ExpectedKeyPair(2375, "◌े", 2376, "◌ै"),
                ExpectedKeyPair(2352, "र", 2371, "◌ृ"),
                ExpectedKeyPair(2340, "त", 2341, "थ"),
                ExpectedKeyPair(2351, "य", 2334, "ञ"),
                ExpectedKeyPair(2369, "◌ु", 2370, "◌ू"),
                ExpectedKeyPair(2367, "◌ि", 2368, "◌ी"),
                ExpectedKeyPair(2379, "◌ो", 2323, "ओ"),
                ExpectedKeyPair(2346, "प", 2347, "फ"),
                ExpectedKeyPair(2311, "इ", 2312, "ई"),
            ),
            // Row 2 (11 keys)
            listOf(
                ExpectedKeyPair(2366, "◌ा", 2310, "आ"),
                ExpectedKeyPair(2360, "स", 2358, "श"),
                ExpectedKeyPair(2342, "द", 2343, "ध"),
                ExpectedKeyPair(2313, "उ", 2314, "ऊ"),
                ExpectedKeyPair(2327, "ग", 2328, "घ"),
                ExpectedKeyPair(2361, "ह", 2309, "अ"),
                ExpectedKeyPair(2332, "ज", 2333, "झ"),
                ExpectedKeyPair(2325, "क", 2326, "ख"),
                ExpectedKeyPair(2354, "ल", 2405, "॥"),
                ExpectedKeyPair(2319, "ए", 2320, "ऐ"),
                ExpectedKeyPair(2384, "ॐ", 2307, "◌ः"),
            ),
            // Row 3 (8 keys)
            listOf(
                ExpectedKeyPair(2359, "ष", 2315, "ऋ"),
                ExpectedKeyPair(2337, "ड", 2338, "ढ"),
                ExpectedKeyPair(2330, "च", 2331, "छ"),
                ExpectedKeyPair(2357, "व", 2305, "◌ँ"),
                ExpectedKeyPair(2348, "ब", 2349, "भ"),
                ExpectedKeyPair(2344, "न", 2339, "ण"),
                ExpectedKeyPair(2350, "म", 2306, "◌ं"),
                ExpectedKeyPair(2381, "◌्", 2329, "ङ"),
            ),
        )

        private val REQUIRED_NEPALI_WORDS: List<String> = listOf(
            "हाम्रो",
            "नेपाली",
            "अक्षर",
            "काठमाडौं",
            "संस्कृति",
            "साहित्य",
            "विद्यालय",
            "श्रद्धा",
            "दृष्टि",
            "ज्ञान",
            "क्षेत्र",
            "राष्ट्र",
            "कृष्ण",
            "प्रज्ञा",
            "स्वास्थ्य",
            "सङ्गीत",
            "संविधान",
            "स्वाधीनता",
            "विश्वविद्यालय",
            "चन्द्रबिन्दु",
        )
    }

    private fun resolveAssetFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate asset file $relativePath from ${File(".").absolutePath}")
    }

    private fun loadPhoneticLayout(): LayoutArrangement {
        val json = resolveAssetFile(
            "ime/keyboard/org.florisboard.layouts/layouts/characters/nepali_unicode_phonetic.json"
        ).readText(Charsets.UTF_8)
        return loadJsonAsset<LayoutArrangement>(json).getOrThrow()
    }

    private fun loadPhoneticPopupMapping(): PopupMapping {
        val json = resolveAssetFile(
            "ime/keyboard/org.florisboard.localization/popupMappings/ne-unicode-phonetic.json"
        ).readText(Charsets.UTF_8)
        return loadJsonAsset<PopupMapping>(json).getOrThrow()
    }

    private fun composeViaComposer(keys: List<TextKeyData>): String {
        val buffer = StringBuilder()
        for (key in keys) {
            val committed = key.asString(isForDisplay = false)
            assertFalse(
                committed.contains(DOTTED_CIRCLE_CHAR),
                "Key ${key.label} must never emit dotted circle U+25CC when committed",
            )
            val preceding = buffer.toString().takeLast(DevanagariUnicodeComposer.toRead)
            val action = CoreDevanagariComposer.compose(
                precedingText = preceding,
                toInsert = committed,
                preetiIkarReorder = false,
            )
            if (action.deleteCharsBeforeCursor > 0) {
                buffer.delete(buffer.length - action.deleteCharsBeforeCursor, buffer.length)
            }
            buffer.append(action.insertText)
        }
        return buffer.toString()
    }

    @Test
    fun `layout matches exact 3-row 11-11-8 specification and never commits dotted circle`() {
        val arrangement = loadPhoneticLayout()
        assertEquals(3, arrangement.size, "Expected 3 character rows")
        assertEquals(listOf(11, 11, 8), arrangement.map { it.size }, "Expected 11-11-8 key row sizes")

        var dottedLabelKeyCount = 0
        for (rowIdx in EXPECTED_ROWS.indices) {
            val actualRow = arrangement[rowIdx]
            val expectedRow = EXPECTED_ROWS[rowIdx]
            for (colIdx in expectedRow.indices) {
                val selector = actualRow[colIdx] as? CaseSelector
                    ?: error("Row $rowIdx col $colIdx must be a CaseSelector")
                val lower = selector.lower as? TextKeyData
                    ?: error("Row $rowIdx col $colIdx lower must be TextKeyData")
                val upper = selector.upper as? TextKeyData
                    ?: error("Row $rowIdx col $colIdx upper must be TextKeyData")
                val expected = expectedRow[colIdx]

                assertEquals(expected.normalCode, lower.code, "Normal code mismatch at [$rowIdx,$colIdx]")
                assertEquals(expected.normalLabel, lower.label, "Normal label mismatch at [$rowIdx,$colIdx]")
                assertEquals(expected.shiftCode, upper.code, "Shift code mismatch at [$rowIdx,$colIdx]")
                assertEquals(expected.shiftLabel, upper.label, "Shift label mismatch at [$rowIdx,$colIdx]")

                for (key in listOf(lower, upper)) {
                    assertTrue(key.code != DOTTED_CIRCLE_CODE, "Key code must never be U+25CC")
                    val commitStr = key.asString(isForDisplay = false)
                    assertFalse(
                        commitStr.contains(DOTTED_CIRCLE_CHAR),
                        "Committed string for ${key.label} must not contain U+25CC",
                    )
                    assertEquals(
                        String(Character.toChars(key.code)),
                        commitStr,
                        "Committed string must equal exact Unicode code point for ${key.label}",
                    )
                    if (key.label.startsWith(DOTTED_CIRCLE_CHAR)) {
                        dottedLabelKeyCount++
                        assertEquals(
                            "$DOTTED_CIRCLE_CHAR${String(Character.toChars(key.code))}",
                            key.label,
                            "Dotted label must match U+25CC + code point",
                        )
                    }
                }
            }
        }
        // 7 normal + 7 shift = 14 combining/dependent vowel keys with dotted-circle display labels
        assertEquals(14, dottedLabelKeyCount, "Expected 14 dotted-circle display keys across Normal+Shift")
    }

    @Test
    fun `layouts extension registers nepali_unicode_phonetic and preserves all existing layouts`() {
        val json = resolveAssetFile("ime/keyboard/org.florisboard.layouts/extension.json")
            .readText(Charsets.UTF_8)
        val root = Json.parseToJsonElement(json).jsonObject
        val characters = root["layouts"]!!.jsonObject["characters"]!!.jsonArray
        val byId = characters.associateBy { it.jsonObject["id"]!!.jsonPrimitive.content }

        for (requiredId in listOf(
            "nepali_bakaman",
            "nepali_bakaman_preeti",
            "nepali_romanized",
            "nepali_alphabet",
            "nepali_unicode_phonetic",
            "qwerty",
        )) {
            assertTrue(requiredId in byId, "Missing character layout registration: $requiredId")
        }

        val phoneticMeta = byId["nepali_unicode_phonetic"]!!.jsonObject
        assertEquals(
            "org.florisboard.layouts:nepali_bakaman",
            phoneticMeta["modifier"]?.jsonPrimitive?.content,
        )
        assertEquals("ltr", phoneticMeta["direction"]?.jsonPrimitive?.content)
        assertEquals(
            "Nepali Unicode Phonetic (ट ौ े र त य)",
            phoneticMeta["label"]?.jsonPrimitive?.content,
        )
    }

    @Test
    fun `localization extension registers ne-unicode-phonetic popup and subtypePreset`() {
        val json = resolveAssetFile("ime/keyboard/org.florisboard.localization/extension.json")
            .readText(Charsets.UTF_8)
        val root = Json.parseToJsonElement(json).jsonObject

        val popupIds = root["popupMappings"]!!.jsonArray
            .map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertTrue("ne-unicode-phonetic" in popupIds, "Popup mapping ne-unicode-phonetic not registered")
        assertTrue("ne-bakaman" in popupIds, "Existing ne-bakaman popup mapping must be preserved")
        assertTrue("ne-romanized" in popupIds, "Existing ne-romanized popup mapping must be preserved")
        assertTrue("ne-alphabet" in popupIds, "Existing ne-alphabet popup mapping must be preserved")

        val presets = root["subtypePresets"]!!.jsonArray
        val phoneticPreset = presets.firstOrNull {
            it.jsonObject["preferred"]?.jsonObject?.get("characters")?.jsonPrimitive?.content ==
                "org.florisboard.layouts:nepali_unicode_phonetic"
        }?.jsonObject
        assertNotNull(phoneticPreset, "Expected subtypePreset for nepali_unicode_phonetic")
        assertEquals("ne-NP", phoneticPreset["languageTag"]!!.jsonPrimitive.content)
        assertEquals(
            "org.florisboard.composers:devanagari-unicode",
            phoneticPreset["composer"]!!.jsonPrimitive.content,
        )
        val nlp = phoneticPreset["nlpProviders"]!!.jsonObject
        assertEquals("org.akshar.nlp.providers.nepali.devanagari", nlp["spelling"]!!.jsonPrimitive.content)
        assertEquals("org.akshar.nlp.providers.nepali.devanagari", nlp["suggestion"]!!.jsonPrimitive.content)
        assertEquals(
            "org.florisboard.currencysets:nepalese_rupee",
            phoneticPreset["currencySet"]!!.jsonPrimitive.content,
        )
        assertEquals(
            "org.florisboard.localization:ne-unicode-phonetic",
            phoneticPreset["popupMapping"]!!.jsonPrimitive.content,
        )
        val preferred = phoneticPreset["preferred"]!!.jsonObject
        assertEquals("org.florisboard.layouts:nepali", preferred["symbols"]!!.jsonPrimitive.content)
        assertEquals("org.florisboard.layouts:nepali", preferred["symbols2"]!!.jsonPrimitive.content)
        assertEquals("org.florisboard.layouts:nepali", preferred["numeric"]!!.jsonPrimitive.content)
        assertEquals("org.florisboard.layouts:nepali", preferred["numericAdvanced"]!!.jsonPrimitive.content)
        assertEquals("org.florisboard.layouts:devanagari", preferred["numericRow"]!!.jsonPrimitive.content)
    }

    @Test
    fun `popup mapping matches layout key labels, provides row-1 digits, and never emits U+25CC`() {
        val arrangement = loadPhoneticLayout()
        val popupMapping = loadPhoneticPopupMapping()
        val allPopups = popupMapping[KeyVariation.ALL]
        assertNotNull(allPopups, "Expected KeyVariation.ALL section in ne-unicode-phonetic.json")

        val layoutLowerLabels = arrangement.flatten()
            .map { ((it as CaseSelector).lower as TextKeyData).label }
            .toSet()

        val specialKeys = setOf(",", "~right")
        for (popupKey in allPopups.keys) {
            assertTrue(
                popupKey in layoutLowerLabels || popupKey in specialKeys,
                "Popup key '$popupKey' does not match any lower-layer label in nepali_unicode_phonetic.json",
            )
        }

        // Verify Row 1 keys 1..10 have Nepali digits १..० as main and Western 1..0 in relevant
        val expectedNepaliDigits = listOf("१", "२", "३", "४", "५", "६", "७", "८", "९", "०")
        val expectedAsciiDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        for (i in 0 until 10) {
            val row1Label = ((arrangement[0][i] as CaseSelector).lower as TextKeyData).label
            val popupSet = allPopups[row1Label]
            assertNotNull(popupSet, "Missing popup entry for Row 1 key $row1Label")
            val mainKey = popupSet.main as? TextKeyData
            assertNotNull(mainKey, "Missing main popup for Row 1 key $row1Label")
            assertEquals(expectedNepaliDigits[i], mainKey.label, "Row 1 key $i main digit mismatch")
            assertTrue(
                popupSet.relevant.any { (it as? TextKeyData)?.label == expectedAsciiDigits[i] },
                "Row 1 key $row1Label missing Western digit ${expectedAsciiDigits[i]}",
            )
        }

        // Verify URI popups for Danda (~right) include .np domains
        val uriRight = popupMapping[KeyVariation.URI]?.get("~right")
        assertNotNull(uriRight, "Expected uri ~right popup mapping")
        assertEquals(".np", (uriRight.main as? TextKeyData)?.label)

        // Verify no popup ever commits U+25CC
        for ((_, keyMap) in popupMapping) {
            for ((_, popupSet) in keyMap) {
                val allItems = listOfNotNull(popupSet.main) + popupSet.relevant
                for (item in allItems) {
                    when (item) {
                        is TextKeyData -> {
                            assertTrue(item.code != DOTTED_CIRCLE_CODE)
                            if (item.code >= 32) {
                                assertFalse(item.asString(isForDisplay = false).contains(DOTTED_CIRCLE_CHAR))
                            }
                        }
                        is MultiTextKeyData -> {
                            assertFalse(DOTTED_CIRCLE_CODE in item.codePoints)
                            assertFalse(item.asString(isForDisplay = false).contains(DOTTED_CIRCLE_CHAR))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `all 20 required Nepali words compose directly into exact NFC Unicode from layout keys`() {
        val arrangement = loadPhoneticLayout()
        val keyByCodePoint = mutableMapOf<Int, TextKeyData>()
        for (row in arrangement) {
            for (cell in row) {
                val selector = cell as CaseSelector
                val lower = selector.lower as TextKeyData
                val upper = selector.upper as TextKeyData
                keyByCodePoint[lower.code] = lower
                keyByCodePoint[upper.code] = upper
            }
        }

        for (targetWord in REQUIRED_NEPALI_WORDS) {
            val expectedCodePoints = targetWord.codePoints().toArray().toList()
            val keystrokes = expectedCodePoints.map { cp ->
                keyByCodePoint[cp]
                    ?: error("Word '$targetWord' requires U+${cp.toString(16).uppercase()} which is missing from layout")
            }
            val composed = composeViaComposer(keystrokes)
            assertEquals(targetWord, composed, "Direct composition mismatch for '$targetWord'")
            assertEquals(
                expectedCodePoints,
                composed.codePoints().toArray().toList(),
                "Exact code point sequence mismatch for '$targetWord'",
            )
            assertEquals(
                Normalizer.normalize(composed, Normalizer.Form.NFC),
                composed,
                "Composed word '$targetWord' must be in Unicode NFC form",
            )
            assertFalse(composed.contains(DOTTED_CIRCLE_CHAR))
        }
    }

    @Test
    fun `Preeti ikar reorder is strictly disabled for Unicode Phonetic and Alphabet`() {
        assertFalse(DevanagariUnicodeComposer.supportsPreetiIkarReorder("nepali_unicode_phonetic"))
        assertFalse(DevanagariUnicodeComposer.supportsPreetiIkarReorder("nepali_alphabet"))
        assertTrue(DevanagariUnicodeComposer.supportsPreetiIkarReorder("nepali_bakaman"))
        assertTrue(DevanagariUnicodeComposer.supportsPreetiIkarReorder("nepali_bakaman_preeti"))

        // Even directly invoking getActionsForLayout for nepali_unicode_phonetic must commit logical 'ि'
        val (deleteCount, insertText) = DevanagariUnicodeComposer.getActionsForLayout(
            precedingText = "क",
            toInsert = "\u093F",
            charactersLayoutId = "nepali_unicode_phonetic",
        )
        assertEquals(0, deleteCount)
        assertEquals("\u093F", insertText)
        assertFalse(insertText.contains('\u200C'), "Must not insert Preeti pending ZWNJ marker")
    }

    @Test
    fun `DevanagariDeletionEngine deletes composed words cleanly step-by-step and by akshara`() {
        var text = "काठमाडौं"
        val steps = mutableListOf<String>()
        while (text.isNotEmpty()) {
            val toDelete = DevanagariDeletionEngine.charsToDeleteBeforeCursor(text) ?: 1
            assertTrue(toDelete > 0)
            text = text.dropLast(toDelete)
            steps.add(text)
        }
        assertEquals(listOf("काठमाडौ", "काठमाड", "काठमा", "काठम", "काठ", "का", "क", ""), steps)

        val word = "विद्यालय"
        val boundary = DevanagariDeletionEngine.previousAksharaBoundary(word, word.length)
        assertEquals("विद्याल", word.substring(0, boundary))
        val dyaStart = DevanagariDeletionEngine.previousAksharaBoundary("विद्य", "विद्य".length)
        assertEquals("वि", "विद्य".substring(0, dyaStart))
    }

    @Test
    fun `keyboard height sizing remains invariant and mixed Nepali-English text stays NFC clean`() {
        assertEquals(4, FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled = false))
        assertEquals(5, FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled = true))

        val arrangement = loadPhoneticLayout()
        val keyByCode = arrangement.flatten().flatMap { cell ->
            val sel = cell as CaseSelector
            listOf(sel.lower as TextKeyData, sel.upper as TextKeyData)
        }.associateBy { it.code }

        val nepaliPrefix = composeViaComposer("हाम्रो".codePoints().toArray().map { keyByCode.getValue(it) })
        val nepaliSuffix = composeViaComposer("काठमाडौं".codePoints().toArray().map { keyByCode.getValue(it) })
        val mixed = "$nepaliPrefix Akshar 2026 $nepaliSuffix"
        assertEquals("हाम्रो Akshar 2026 काठमाडौं", mixed)
        assertEquals(Normalizer.normalize(mixed, Normalizer.Form.NFC), mixed)
    }

    @Test
    fun `default first-launch subtypes remain unchanged while known presets include Unicode Phonetic`() {
        assertEquals(
            listOf(
                "nepali_bakaman",
                "nepali_romanized",
                "nepali_alphabet",
                "qwerty",
            ),
            AksharDefaultSubtypes.ALL.map { it.layoutMap.characters.componentId },
            "AksharDefaultSubtypes.ALL must remain unchanged so existing upgrades are not forced",
        )
        assertEquals(
            listOf(
                "nepali_bakaman",
                "nepali_romanized",
                "nepali_unicode_phonetic",
                "nepali_alphabet",
                "nepali_bakaman_preeti",
                "qwerty",
            ),
            AksharDefaultSubtypes.ALL_KNOWN_PRESETS.map { it.layoutMap.characters.componentId },
        )
        assertEquals(
            AksharDefaultSubtypes.ALL_KNOWN_PRESETS.size,
            AksharDefaultSubtypes.ALL_KNOWN_PRESETS.map { it.id }.distinct().size,
            "All known preset subtypes must have strictly distinct IDs",
        )
    }
}
