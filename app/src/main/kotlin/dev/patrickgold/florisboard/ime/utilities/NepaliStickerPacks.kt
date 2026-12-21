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

import java.security.MessageDigest

/**
 * Color palette and visual style for offline generated Nepali stickers.
 */
enum class NepaliStickerStyle(
    val id: String,
    val labelEn: String,
    val labelNe: String,
    val bgTopArgb: Int,
    val bgBottomArgb: Int,
    val borderArgb: Int,
    val textArgb: Int,
    val subtitleArgb: Int,
) {
    CRIMSON_FESTIVE(
        id = "crimson",
        labelEn = "Crimson",
        labelNe = "सिन्दूर",
        bgTopArgb = 0xFF9B1B30.toInt(),
        bgBottomArgb = 0xFF6B0F21.toInt(),
        borderArgb = 0xFFF4C46B.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        subtitleArgb = 0xFFF9E4B7.toInt(),
    ),
    MARIGOLD_TIHAR(
        id = "marigold",
        labelEn = "Marigold",
        labelNe = "सयपत्री",
        bgTopArgb = 0xFFE68A00.toInt(),
        bgBottomArgb = 0xFFB85C00.toInt(),
        borderArgb = 0xFFFFF0C2.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        subtitleArgb = 0xFFFFF3D1.toInt(),
    ),
    HIMALAYAN_BLUE(
        id = "himalayan",
        labelEn = "Himal",
        labelNe = "हिमाल",
        bgTopArgb = 0xFF1D4E89.toInt(),
        bgBottomArgb = 0xFF113158.toInt(),
        borderArgb = 0xFFB9DCF7.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        subtitleArgb = 0xFFD9EEFF.toInt(),
    ),
    FOREST_EMERALD(
        id = "emerald",
        labelEn = "Forest",
        labelNe = "हरियो",
        bgTopArgb = 0xFF1B6B50.toInt(),
        bgBottomArgb = 0xFF0F4432.toInt(),
        borderArgb = 0xFFCDEBD9.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        subtitleArgb = 0xFFE2F5EA.toInt(),
    ),
    CHARCOAL_MODERN(
        id = "charcoal",
        labelEn = "Ink",
        labelNe = "मसी",
        bgTopArgb = 0xFF282D36.toInt(),
        bgBottomArgb = 0xFF161A20.toInt(),
        borderArgb = 0xFFE8B86D.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        subtitleArgb = 0xFFD0D5DD.toInt(),
    ),
    CREAM_CLASSIC(
        id = "cream",
        labelEn = "Paper",
        labelNe = "कागज",
        bgTopArgb = 0xFFFFFAF0.toInt(),
        bgBottomArgb = 0xFFF2E4C9.toInt(),
        borderArgb = 0xFF9B1B30.toInt(),
        textArgb = 0xFF2C1810.toInt(),
        subtitleArgb = 0xFF6B3A2A.toInt(),
    ),
}

enum class NepaliStickerCategory(
    val labelEn: String,
    val labelNe: String,
) {
    GREETINGS("Greetings", "अभिवादन"),
    FESTIVALS("Festivals", "चाडपर्व"),
    EVERYDAY("Everyday", "दैनिक"),
    TEA_FOOD("Tea & Food", "चिया खाजा"),
}

data class NepaliStickerItem(
    val id: String,
    val packId: String,
    val category: NepaliStickerCategory,
    val text: String,
    val subtitle: String,
    val defaultStyle: NepaliStickerStyle,
    val license: String = NepaliStickerPacks.PROVENANCE_LICENSE,
)

/**
 * Original Apache-2.0 Nepali cultural sticker pack catalog and pure helper functions
 * for offline Devanagari text-to-sticker generation.
 *
 * No third-party artwork or scraped assets are bundled; stickers are rendered locally
 * with Android Canvas and HarfBuzz Devanagari shaping.
 */
object NepaliStickerPacks {
    const val PACK_ID = "akshar_nepal_greetings_v1"
    const val PROVENANCE_LICENSE = "Apache-2.0"
    const val STICKER_SIZE_PX = 512
    const val STICKER_MIME_TYPE = "image/png"
    const val STICKER_CACHE_SUBDIR = "stickers"
    const val MAX_CUSTOM_TEXT_LENGTH = 64
    const val MAX_CACHED_STICKERS = 24
    const val DEFAULT_CUSTOM_SAMPLE = "नमस्ते!"
    const val CUSTOM_STICKER_ID = "custom"
    const val CUSTOM_EPHEMERAL_FILE_NAME = "sticker_custom_ephemeral.png"

    val curatedStickers: List<NepaliStickerItem> = listOf(
        // Greetings
        NepaliStickerItem(
            id = "greet_namaste",
            packId = PACK_ID,
            category = NepaliStickerCategory.GREETINGS,
            text = "नमस्ते",
            subtitle = "NAMASTE",
            defaultStyle = NepaliStickerStyle.CRIMSON_FESTIVE,
        ),
        NepaliStickerItem(
            id = "greet_morning",
            packId = PACK_ID,
            category = NepaliStickerCategory.GREETINGS,
            text = "शुभ बिहानी",
            subtitle = "GOOD MORNING",
            defaultStyle = NepaliStickerStyle.MARIGOLD_TIHAR,
        ),
        NepaliStickerItem(
            id = "greet_night",
            packId = PACK_ID,
            category = NepaliStickerCategory.GREETINGS,
            text = "शुभ रात्री",
            subtitle = "GOOD NIGHT",
            defaultStyle = NepaliStickerStyle.HIMALAYAN_BLUE,
        ),
        NepaliStickerItem(
            id = "greet_how_are_you",
            packId = PACK_ID,
            category = NepaliStickerCategory.GREETINGS,
            text = "सञ्चै हुनुहुन्छ?",
            subtitle = "HOW ARE YOU",
            defaultStyle = NepaliStickerStyle.FOREST_EMERALD,
        ),
        NepaliStickerItem(
            id = "greet_thanks",
            packId = PACK_ID,
            category = NepaliStickerCategory.GREETINGS,
            text = "धन्यवाद",
            subtitle = "THANK YOU",
            defaultStyle = NepaliStickerStyle.CREAM_CLASSIC,
        ),
        // Festivals
        NepaliStickerItem(
            id = "fest_dashain",
            packId = PACK_ID,
            category = NepaliStickerCategory.FESTIVALS,
            text = "दशैंको शुभकामना",
            subtitle = "HAPPY DASHAIN",
            defaultStyle = NepaliStickerStyle.CRIMSON_FESTIVE,
        ),
        NepaliStickerItem(
            id = "fest_tihar",
            packId = PACK_ID,
            category = NepaliStickerCategory.FESTIVALS,
            text = "तिहारको शुभकामना",
            subtitle = "HAPPY TIHAR",
            defaultStyle = NepaliStickerStyle.MARIGOLD_TIHAR,
        ),
        NepaliStickerItem(
            id = "fest_new_year",
            packId = PACK_ID,
            category = NepaliStickerCategory.FESTIVALS,
            text = "नयाँ वर्षको शुभकामना",
            subtitle = "HAPPY NEW YEAR",
            defaultStyle = NepaliStickerStyle.HIMALAYAN_BLUE,
        ),
        NepaliStickerItem(
            id = "fest_holi",
            packId = PACK_ID,
            category = NepaliStickerCategory.FESTIVALS,
            text = "होलीको शुभकामना",
            subtitle = "HAPPY HOLI",
            defaultStyle = NepaliStickerStyle.FOREST_EMERALD,
        ),
        // Everyday expressions
        NepaliStickerItem(
            id = "day_ramro",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "राम्रो छ!",
            subtitle = "NICE",
            defaultStyle = NepaliStickerStyle.FOREST_EMERALD,
        ),
        NepaliStickerItem(
            id = "day_pakka",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "पक्का",
            subtitle = "FOR SURE",
            defaultStyle = NepaliStickerStyle.CHARCOAL_MODERN,
        ),
        NepaliStickerItem(
            id = "day_ekchhin",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "एकछिन पर्खनुहोस्",
            subtitle = "ONE MOMENT",
            defaultStyle = NepaliStickerStyle.HIMALAYAN_BLUE,
        ),
        NepaliStickerItem(
            id = "day_on_way",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "बाटोमा छु",
            subtitle = "ON MY WAY",
            defaultStyle = NepaliStickerStyle.MARIGOLD_TIHAR,
        ),
        NepaliStickerItem(
            id = "day_congrats",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "बधाई छ!",
            subtitle = "CONGRATS",
            defaultStyle = NepaliStickerStyle.CRIMSON_FESTIVE,
        ),
        NepaliStickerItem(
            id = "day_has",
            packId = PACK_ID,
            category = NepaliStickerCategory.EVERYDAY,
            text = "हस्",
            subtitle = "OKAY",
            defaultStyle = NepaliStickerStyle.CREAM_CLASSIC,
        ),
        // Tea & Food
        NepaliStickerItem(
            id = "food_chiya",
            packId = PACK_ID,
            category = NepaliStickerCategory.TEA_FOOD,
            text = "चिया खाने हो?",
            subtitle = "TEA TIME",
            defaultStyle = NepaliStickerStyle.MARIGOLD_TIHAR,
        ),
        NepaliStickerItem(
            id = "food_momo",
            packId = PACK_ID,
            category = NepaliStickerCategory.TEA_FOOD,
            text = "म:म खाने?",
            subtitle = "MOMO TIME",
            defaultStyle = NepaliStickerStyle.CRIMSON_FESTIVE,
        ),
        NepaliStickerItem(
            id = "food_khana",
            packId = PACK_ID,
            category = NepaliStickerCategory.TEA_FOOD,
            text = "खाना खानुभयो?",
            subtitle = "HAD YOUR MEAL",
            defaultStyle = NepaliStickerStyle.CREAM_CLASSIC,
        ),
    )

    fun stickersForCategory(category: NepaliStickerCategory): List<NepaliStickerItem> {
        return curatedStickers.filter { it.category == category }
    }

    /**
     * Trims whitespace, collapses repeated whitespace runs to a single space, and clamps
     * output cleanly without splitting UTF-16 surrogate pairs.
     */
    fun normalizeStickerText(raw: String, maxChars: Int = MAX_CUSTOM_TEXT_LENGTH): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        if (collapsed.isEmpty() || maxChars <= 0) return ""
        if (collapsed.length <= maxChars) return collapsed
        var end = maxChars
        if (end > 0 && end < collapsed.length && collapsed[end - 1].isHighSurrogate()) {
            end -= 1
        }
        return collapsed.substring(0, end).trimEnd()
    }

    /**
     * Checks whether the active editor accepts PNG stickers via commitContent.
     */
    fun supportsImageMimeType(mimeTypes: Array<String>?): Boolean {
        if (mimeTypes.isNullOrEmpty()) return false
        return mimeTypes.any { raw ->
            val mime = raw.trim().lowercase()
            mime == STICKER_MIME_TYPE || mime == "image/*" || mime == "*/*"
        }
    }

    /**
     * Picks a recommended text size in pixels for a 512px sticker canvas based on string length.
     */
    fun recommendedTextSizePx(normalizedText: String): Float {
        val len = normalizedText.length
        return when {
            len <= 6 -> 92f
            len <= 12 -> 74f
            len <= 20 -> 58f
            len <= 34 -> 46f
            else -> 38f
        }
    }

    /**
     * Deterministic safe cache filename containing only lowercase hex/alphanumeric and underscores.
     *
     * Custom user-text stickers always reuse a single ephemeral filename ([CUSTOM_EPHEMERAL_FILE_NAME])
     * so custom user phrases are overwritten rather than accumulated across cache files on disk.
     */
    fun safeFileName(stickerId: String, style: NepaliStickerStyle, text: String): String {
        if (stickerId.equals(CUSTOM_STICKER_ID, ignoreCase = true)) {
            return CUSTOM_EPHEMERAL_FILE_NAME
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$stickerId|${style.id}|$text".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
        val cleanId = stickerId.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(24)
        return "sticker_${cleanId}_${style.id}_$hex.png"
    }

    /**
     * Returns the oldest filenames to delete so cached sticker count stays within [maxRetained].
     */
    fun selectFilesToPrune(oldestFirst: List<String>, maxRetained: Int = MAX_CACHED_STICKERS): List<String> {
        val safeMax = maxRetained.coerceAtLeast(0)
        if (oldestFirst.size <= safeMax) return emptyList()
        return oldestFirst.take(oldestFirst.size - safeMax)
    }
}
