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

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NepaliArtTextStickersTest {

    private fun resolveAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.firstOrNull {
            File(it, "src/main/res/values/strings.xml").isFile
        } ?: error("Could not locate app module directory from ${File(".").absolutePath}")
    }

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val out = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name").orEmpty()
            if (name.isNotBlank()) out[name] = el.textContent.orEmpty()
        }
        return out
    }

    @Test
    fun artTextCatalogCoversAll116UniqueNepaliPhrasesAcrossCategoriesFontsAndDesigns() {
        val stickers = NepaliArtTextStickers.all
        assertEquals(116, stickers.size)
        assertEquals(stickers.size, stickers.map { it.id }.toSet().size, "Duplicate artistic sticker IDs")
        assertEquals(stickers.size, stickers.map { it.text }.toSet().size, "Duplicate artistic sticker texts")
        // Verify removed near-duplicate stays out
        assertTrue(NepaliArtTextStickers.byId("art_chup_laga") == null)
        assertNotNull(NepaliArtTextStickers.byId("art_chup_lag"))

        for (cat in ArtisticTextCategory.entries) {
            assertTrue(NepaliArtTextStickers.forCategory(cat).isNotEmpty(), "Empty category $cat")
        }
        for (font in ArtisticFontStyle.entries) {
            assertTrue(stickers.any { it.fontStyle == font }, "Unused artistic font $font")
        }
        for (design in ArtisticTextDesign.entries) {
            assertTrue(stickers.any { it.design == design }, "Unused artistic design $design")
        }

        val spotChecks = listOf(
            "नमस्ते!", "धन्यवाद!", "शुभप्रभात", "शुभरात्रि", "बधाइ छ", "जय नेपाल!",
            "बबाल", "दामी", "खतरा", "गज्जब", "झकास", "चिल हान", "बालै भएन",
            "के मतलब?", "के हो पारा?", "के छ ब्रो?", "जिग्री", "र्‍याग नगर", "कस्तो तोरी", "तोरी लाहुरे",
            "लट्ठक", "तनाव छ", "के बक्दै छस्?", "चुप लाग्", "ह्या यार!", "हरे शिव!", "राम! राम!",
            "मन पर्‍यो", "लौ मार्‍यो", "चिया खाऔँ", "मःमः खाऔँ", "चिया हानौँ", "मःमः हानौँ",
            "मु*#", "साला*#", "पैसा छैन", "लभ पर्‍यो", "धोका भयो", "सिङ्गल जिन्दावाद!",
        )
        val allTexts = stickers.map { it.text }.toSet()
        for (phrase in spotChecks) {
            assertTrue(phrase in allTexts, "Missing required artistic text sticker: $phrase")
        }
        for (sticker in stickers) {
            assertTrue(sticker.text.any { it in '\u0900'..'\u097F' }, "Sticker must be Devanagari: ${sticker.id}")
            assertNotNull(NepaliArtTextStickers.byId(sticker.id))
        }
    }

    @Test
    fun bundledOflDisplayFontFilesExistAndHaveValidTrueTypeHeaders() {
        val appDir = resolveAppDir()
        val fontDir = File(appDir, "src/main/res/font")
        for (fileName in listOf(
            "akshar_art_yatra_one.ttf",
            "akshar_art_kalam_bold.ttf",
            "akshar_art_rozha_one.ttf",
        )) {
            val file = File(fontDir, fileName)
            assertTrue(file.isFile && file.length() > 100_000L, "Missing or truncated font file: ${file.path}")
            val header = file.inputStream().use { it.readNBytes(4) }
            assertEquals(0x00, header[0].toInt() and 0xFF)
            assertEquals(0x01, header[1].toInt() and 0xFF)
            assertEquals(0x00, header[2].toInt() and 0xFF)
            assertEquals(0x00, header[3].toInt() and 0xFF)
        }
    }

    @Test
    fun displayTextSizeScalesDownForLongerPhrases() {
        val shortSize = NepaliArtTextStickers.displayTextSizePx("बबाल")
        val mediumSize = NepaliArtTextStickers.displayTextSizePx("चिया खाऔँ")
        val longSize = NepaliArtTextStickers.displayTextSizePx("सिङ्गल जिन्दावाद")
        assertTrue(shortSize > mediumSize)
        assertTrue(mediumSize > longSize)
        assertTrue(longSize >= 76f)
    }

    @Test
    fun extrusionAndStrokeMetricsStayTightlyBoundedForReadability() {
        val sampleSizes = listOf(56f, 76f, 88f, 104f, 124f, 148f)
        for (design in ArtisticTextDesign.entries) {
            for (size in sampleSizes) {
                val m = NepaliArtTextStickers.extrusionMetrics(design, size)
                assertTrue(m.depth in 3..6, "Unexpected extrusion depth ${m.depth} for $design")
                assertTrue(m.strokeWidth in 9f..17f, "Stroke ${m.strokeWidth} out of legible range for $design @ $size")
                assertTrue(
                    m.totalOffsetY <= size * 0.10f,
                    "Shadow drop ${m.totalOffsetY}px too far from text at size $size for $design",
                )
                if (design == ArtisticTextDesign.ROYAL_SEAL) {
                    assertEquals(4, m.depth)
                    assertTrue(
                        m.totalOffsetY <= size * 0.065f,
                        "Royal seal shadow drop ${m.totalOffsetY}px must stay tight at size $size",
                    )
                }
            }
        }
    }

    @Test
    fun animatedAndArtTextStringsExistInEnglishAndNepaliWithoutEmDashes() {
        val appDir = resolveAppDir()
        val en = parseStrings(File(appDir, "src/main/res/values/strings.xml"))
        val ne = parseStrings(File(appDir, "src/main/res/values-ne/strings.xml"))
        val keys = listOf(
            "akshar__stickers__mode_characters",
            "akshar__stickers__mode_art_text",
            "akshar__stickers__art_text_title",
            "akshar__stickers__delivery_animated",
            "akshar__stickers__delivery_static",
            "akshar__stickers__delivery_static_auto",
        )
        for (key in keys) {
            val enVal = assertNotNull(en[key], "Missing EN string $key")
            val neVal = assertNotNull(ne[key], "Missing NE string $key")
            assertTrue(enVal.isNotBlank())
            assertTrue(neVal.isNotBlank())
            assertFalse(enVal.contains('\u2014'), "Em dash forbidden in EN $key")
            assertFalse(neVal.contains('\u2014'), "Em dash forbidden in NE $key")
        }
    }
}
