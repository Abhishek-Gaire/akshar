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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NepaliStickerPacksTest {

    @Test
    fun curatedPackHasUniqueIdsAndApacheProvenance() {
        val stickers = NepaliStickerPacks.curatedStickers
        assertTrue(stickers.isNotEmpty())
        assertEquals(stickers.size, stickers.map { it.id }.toSet().size)
        for (sticker in stickers) {
            assertEquals("Apache-2.0", sticker.license)
            assertEquals(NepaliStickerPacks.PACK_ID, sticker.packId)
            assertTrue("Sticker text should not be blank: ${sticker.id}", sticker.text.isNotBlank())
            assertTrue(
                "Curated sticker should contain Devanagari: ${sticker.text}",
                sticker.text.any { it in '\u0900'..'\u097F' },
            )
        }
    }

    @Test
    fun everyCategoryHasAtLeastOneSticker() {
        for (category in NepaliStickerCategory.entries) {
            assertTrue(
                "Category $category must contain stickers",
                NepaliStickerPacks.stickersForCategory(category).isNotEmpty(),
            )
        }
    }

    @Test
    fun normalizeStickerTextTrimsCollapsesAndClamps() {
        assertEquals("", NepaliStickerPacks.normalizeStickerText("   \n\t  "))
        assertEquals("नमस्ते साथी", NepaliStickerPacks.normalizeStickerText("  नमस्ते   \n  साथी  "))
        val longInput = "क".repeat(120)
        assertEquals(
            NepaliStickerPacks.MAX_CUSTOM_TEXT_LENGTH,
            NepaliStickerPacks.normalizeStickerText(longInput).length,
        )
    }

    @Test
    fun supportsImageMimeTypeChecksCommitContentSupport() {
        assertFalse(NepaliStickerPacks.supportsImageMimeType(null))
        assertFalse(NepaliStickerPacks.supportsImageMimeType(emptyArray()))
        assertFalse(NepaliStickerPacks.supportsImageMimeType(arrayOf("text/plain")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("image/png")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("text/plain", "image/*")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("*/*")))
    }

    @Test
    fun safeFileNameIsDeterministicAndSanitized() {
        val first = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        val second = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        val differentStyle = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.MARIGOLD_TIHAR, "नमस्ते")

        assertEquals(first, second)
        assertTrue(first != differentStyle)
        assertTrue(first.matches(Regex("^sticker_[a-z0-9_]+\\.png$")))
        assertFalse(first.contains(".."))
        assertFalse(first.contains("/"))
    }

    @Test
    fun selectFilesToPruneRemovesOldestBeyondBudget() {
        assertEquals(emptyList<String>(), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b"), 3))
        assertEquals(emptyList<String>(), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b", "c"), 3))
        assertEquals(listOf("a", "b"), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b", "c", "d"), 2))
    }

    @Test
    fun recommendedTextSizeShrinksForLongerPhrases() {
        val shortSize = NepaliStickerPacks.recommendedTextSizePx("नमस्ते")
        val mediumSize = NepaliStickerPacks.recommendedTextSizePx("दशैंको शुभकामना")
        val longSize = NepaliStickerPacks.recommendedTextSizePx("तपाईंलाई र तपाईंको परिवारलाई हार्दिक शुभकामना")
        assertTrue(shortSize > mediumSize)
        assertTrue(mediumSize > longSize)
    }
}
