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

package dev.patrickgold.florisboard.ime.media.emoji

import java.io.File
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NepaliEmojiSearchEngineTest {

    private fun resolveAssetFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate asset file $relativePath from ${File(".").absolutePath}")
    }

    private val engine: NepaliEmojiSearchEngine by lazy {
        val tsv = resolveAssetFile(NepaliEmojiSearchEngine.ASSET_PATH).readText(Charsets.UTF_8)
        NepaliEmojiSearchEngine.fromTsv(tsv)
    }

    @Test
    fun `bundled Nepali emoji index loads 200+ unique entries with valid Unicode-3 provenance`() {
        assertTrue(engine.size >= 200, "Expected at least 200 emoji entries, got ${engine.size}")
        assertEquals(engine.entries.map { it.emoji }.distinct().size, engine.size, "Duplicate emojis found")

        val provenance = resolveAssetFile("ime/emoji/PROVENANCE.json").readText(Charsets.UTF_8)
        assertTrue(provenance.contains("Unicode-3.0"), "Provenance must document Unicode-3.0 license")
        assertTrue(provenance.contains("annotations/ne.xml"), "Provenance must document CLDR annotations/ne.xml")
    }

    @Test
    fun `Devanagari Nepali queries return accurate top emoji matches`() {
        val expectedMatches = mapOf(
            "खुसी" to setOf("😀", "😃", "😄", "😊", "😂", "🥳"),
            "मुटु" to setOf("❤️", "💕", "💖", "🫶"),
            "नमस्ते" to setOf("🙏", "👋"),
            "नेपाल" to setOf("🇳🇵", "🏔️"),
            "चिया" to setOf("☕", "🍵"),
            "हिमाल" to setOf("🏔️", "⛰️"),
            "फूल" to setOf("🌸", "🌺", "🌻", "🌹", "🪷", "🌼"),
            "झण्डा" to setOf("🇳🇵", "🇮🇳", "🇺🇸"),
            "हाँसो" to setOf("😂", "🤣", "😀", "😆"),
            "माया" to setOf("❤️", "🥰", "😍", "😘", "🫶"),
            "खाना" to setOf("🍚", "🍛", "🥟", "🍜"),
            "म:म" to setOf("🥟"),
            "दियो" to setOf("🪔"),
            "जन्मदिन" to setOf("🎂", "🎉", "🥳", "🎁"),
        )

        for ((query, acceptable) in expectedMatches) {
            val results = engine.search(query, maxResults = 8).map { it.entry.emoji }
            assertTrue(results.isNotEmpty(), "Expected matches for Devanagari query '$query'")
            assertTrue(
                results.take(5).any { it in acceptable },
                "Expected one of $acceptable in top 5 for '$query', got $results",
            )
        }
    }

    @Test
    fun `Romanized Nepali queries return accurate top emoji matches`() {
        val expectedMatches = mapOf(
            "khusi" to setOf("😀", "😃", "😄", "😊", "🥳"),
            "mutu" to setOf("❤️", "💕", "💖", "🫶"),
            "namaste" to setOf("🙏", "👋"),
            "nepal" to setOf("🇳🇵", "🏔️"),
            "chiya" to setOf("☕", "🍵"),
            "himal" to setOf("🏔️", "⛰️"),
            "phul" to setOf("🌸", "🌺", "🌻", "🌹", "🪷"),
            "jhanda" to setOf("🇳🇵", "🇮🇳", "🇺🇸"),
            "haso" to setOf("😀", "😂", "🤣", "😆"),
            "maya" to setOf("❤️", "🥰", "😍", "🫶"),
            "khana" to setOf("🍚", "🍛", "🥟", "🍜"),
            "momo" to setOf("🥟"),
            "diyo" to setOf("🪔"),
            "janmadin" to setOf("🎂", "🎉", "🥳", "🎁"),
            "ramro" to setOf("👍", "👌", "😀", "😊", "💯"),
            "dhanyabad" to setOf("🙏", "😊", "🙌", "🫶"),
        )

        for ((query, acceptable) in expectedMatches) {
            val results = engine.search(query, maxResults = 8).map { it.entry.emoji }
            assertTrue(results.isNotEmpty(), "Expected matches for Romanized query '$query'")
            assertTrue(
                results.take(5).any { it in acceptable },
                "Expected one of $acceptable in top 5 for '$query', got $results",
            )
        }
    }

    @Test
    fun `English queries return accurate top emoji matches`() {
        val expectedMatches = mapOf(
            "happy" to setOf("😀", "😃", "😄", "😊"),
            "heart" to setOf("❤️", "🧡", "💛", "💚", "💙", "🫶"),
            "prayer" to setOf("🙏", "🕉️", "🛕"),
            "mountain" to setOf("🏔️", "⛰️", "🗻"),
            "tea" to setOf("☕", "🍵"),
            "flower" to setOf("🌸", "🌺", "🌻", "🌹", "🌷", "🪷"),
            "flag" to setOf("🇳🇵", "🇮🇳", "🇺🇸", "🇬🇧"),
            "fire" to setOf("🔥", "❤️‍🔥"),
            "cake" to setOf("🎂", "🍰"),
        )

        for ((query, acceptable) in expectedMatches) {
            val results = engine.search(query, maxResults = 8).map { it.entry.emoji }
            assertTrue(results.isNotEmpty(), "Expected matches for English query '$query'")
            assertTrue(
                results.take(5).any { it in acceptable },
                "Expected one of $acceptable in top 5 for '$query', got $results",
            )
        }
    }

    @Test
    fun `phonetic folding, orthographic variants, and NFC normalization match cleanly`() {
        // Romanized phonetic chat variants
        assertTrue(engine.search("khushi").any { it.entry.emoji == "😀" })
        assertTrue(engine.search("dhanyawad").any { it.entry.emoji == "🙏" })
        assertTrue(engine.search("himaal").any { it.entry.emoji == "🏔️" })
        assertTrue(engine.search("phool").any { it.entry.emoji == "🌸" })
        assertTrue(engine.search("ful").any { it.entry.emoji == "🌸" })

        // Devanagari orthographic variants (स/श, ण/न, colon/visarga)
        assertTrue(engine.search("खुशी").any { it.entry.emoji == "😀" })
        assertTrue(engine.search("झन्डा").any { it.entry.emoji == "🇳🇵" })
        assertTrue(engine.search("मम").any { it.entry.emoji == "🥟" })
        assertTrue(engine.search("मःम").any { it.entry.emoji == "🥟" })

        // NFD decomposed input normalizes cleanly via NFC
        val nfdNamaste = Normalizer.normalize("नमस्ते", Normalizer.Form.NFD)
        assertEquals("🙏", engine.search(nfdNamaste).firstOrNull()?.entry?.emoji)

        // Prefix search
        assertTrue(engine.search("namas").any { it.entry.emoji == "🙏" })
        assertTrue(engine.search("जन्म").any { it.entry.emoji == "🎂" })
    }

    @Test
    fun `empty, blank, and zero-limit queries are handled safely`() {
        assertTrue(engine.search("").isEmpty())
        assertTrue(engine.search("   ").isEmpty())
        assertTrue(engine.search("namaste", maxResults = 0).isEmpty())
        assertTrue(NepaliEmojiSearchEngine.fromTsv("# comment only\n\n").search("namaste").isEmpty())
    }
}
