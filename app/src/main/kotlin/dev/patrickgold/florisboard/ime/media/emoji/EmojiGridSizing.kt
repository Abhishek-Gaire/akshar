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

import kotlin.math.floor

/**
 * Column count and glyph size for one emoji palette grid.
 *
 * @property columns Number of emoji cells per row.
 * @property cellWidthDp Width (and height, cells are square) of one emoji cell in dp.
 * @property glyphSizeDp Rendered emoji glyph size in dp (converted to sp at draw time so
 *   the emoji never grows past its cell when the system font scale is large).
 */
data class EmojiGridSpec(
    val columns: Int,
    val cellWidthDp: Float,
    val glyphSizeDp: Float,
)

/**
 * Pure-Kotlin sizing policy for the emoji palette grid.
 *
 * The upstream FlorisBoard grid used `GridCells.Adaptive(42.dp)` with a 22sp glyph, which packs
 * 9-10 small emojis into one row on a standard 360-412dp phone. Akshar targets roughly
 * **7 emojis per row on 360-392dp phones and 8 per row on 400-412dp phones**, giving larger,
 * crisper glyphs and comfortable (>= 48dp) touch targets, while narrow, landscape and tablet
 * widths keep a sensible cell size instead of stretching or squashing.
 */
object EmojiGridSizing {
    /** Desired minimum cell width; 360dp / 50dp = 7 columns, 412dp / 50dp = 8 columns. */
    const val TARGET_MIN_CELL_WIDTH_DP = 50f

    /** Never fewer than this many columns, even on very narrow (split-screen / 280dp) widths. */
    const val MIN_COLUMNS = 5

    /** Upper bound so very wide tablets / landscape screens do not render tiny far-apart rows. */
    const val MAX_COLUMNS = 16

    /** Glyph size as a fraction of the cell width. */
    const val GLYPH_TO_CELL_RATIO = 0.58f

    const val MIN_GLYPH_SIZE_DP = 24f
    const val MAX_GLYPH_SIZE_DP = 34f

    /** Fallback used before the first layout pass reports a real width. */
    const val FALLBACK_WIDTH_DP = 392f

    fun columnCount(availableWidthDp: Float): Int {
        val width = sanitizeWidth(availableWidthDp)
        val raw = floor(width / TARGET_MIN_CELL_WIDTH_DP).toInt()
        return raw.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun glyphSizeDp(cellWidthDp: Float): Float {
        if (cellWidthDp.isNaN() || cellWidthDp <= 0f) return MIN_GLYPH_SIZE_DP
        return (cellWidthDp * GLYPH_TO_CELL_RATIO).coerceIn(MIN_GLYPH_SIZE_DP, MAX_GLYPH_SIZE_DP)
    }

    fun compute(availableWidthDp: Float): EmojiGridSpec {
        val width = sanitizeWidth(availableWidthDp)
        val columns = columnCount(width)
        val cellWidth = width / columns
        return EmojiGridSpec(
            columns = columns,
            cellWidthDp = cellWidth,
            glyphSizeDp = glyphSizeDp(cellWidth),
        )
    }

    private fun sanitizeWidth(widthDp: Float): Float {
        return if (widthDp.isNaN() || widthDp.isInfinite() || widthDp <= 0f) FALLBACK_WIDTH_DP else widthDp
    }
}
