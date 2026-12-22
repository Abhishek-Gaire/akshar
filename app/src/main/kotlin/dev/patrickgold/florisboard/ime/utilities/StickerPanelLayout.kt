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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Column count of the sticker grids, so every row reaches both edges of the panel. */
internal object StickerGridSizing {
    /**
     * How many equal columns, each at least [minCellWidthDp] wide with [spacingDp] between them,
     * fit in [availableWidthDp], kept within [minColumns]..[maxColumns]. Widths in dp.
     */
    fun columnCount(
        availableWidthDp: Float,
        minCellWidthDp: Float,
        spacingDp: Float,
        minColumns: Int,
        maxColumns: Int,
    ): Int {
        require(minColumns in 1..maxColumns) { "need 1 <= minColumns <= maxColumns" }
        if (!availableWidthDp.isFinite() || availableWidthDp <= 0f || minCellWidthDp <= 0f) return minColumns
        val spacing = spacingDp.coerceAtLeast(0f)
        val fitting = ((availableWidthDp + spacing) / (minCellWidthDp + spacing)).toInt()
        return fitting.coerceIn(minColumns, maxColumns)
    }
}

/**
 * Text colours for sticker tiles that sit on the keyboard theme's card colour, so captions and
 * artistic text stay readable on light and dark themes alike.
 */
internal object StickerTileColors {
    /** WCAG AA contrast for large or bold text. */
    const val MIN_TEXT_CONTRAST = 3.0

    /** WCAG relative luminance of the sRGB colour [argb] (alpha ignored), from 0 (black) to 1 (white). */
    fun relativeLuminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((argb ushr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /** WCAG contrast ratio of two colours, from 1 (identical) to 21 (black on white). */
    fun contrastRatio(argbA: Int, argbB: Int): Double {
        val a = relativeLuminance(argbA)
        val b = relativeLuminance(argbB)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /**
     * The first of [candidates] with at least [minContrast] against [backgroundArgb], or the one
     * with the most contrast when none has enough.
     */
    fun pickReadable(
        backgroundArgb: Int,
        candidates: List<Int>,
        minContrast: Double = MIN_TEXT_CONTRAST,
    ): Int {
        require(candidates.isNotEmpty()) { "no candidate colours" }
        return candidates.firstOrNull { contrastRatio(it, backgroundArgb) >= minContrast }
            ?: candidates.maxBy { contrastRatio(it, backgroundArgb) }
    }

    /**
     * Text and glow colours of an artistic text tile on [backgroundArgb]: the sticker's own colours
     * when one of them reads well there, else [fallbackArgb] (the theme's text colour).
     */
    fun artText(
        palette: ArtisticTextPalette,
        isNeon: Boolean,
        backgroundArgb: Int,
        fallbackArgb: Int,
    ): ArtTextTileColors {
        val candidates = if (isNeon) {
            listOf(palette.fillTopArgb, palette.fillBottomArgb, palette.extrusionArgb, palette.outlineArgb)
        } else {
            listOf(palette.fillBottomArgb, palette.fillTopArgb, palette.extrusionArgb, palette.outlineArgb)
        }
        val text = pickReadable(backgroundArgb, candidates + fallbackArgb)
        val glow = when {
            !isNeon -> palette.extrusionArgb
            text == palette.fillTopArgb -> palette.fillBottomArgb
            else -> palette.fillTopArgb
        }
        return ArtTextTileColors(textArgb = text, glowArgb = glow)
    }
}

/** Text colour and glow (shadow) colour of an artistic text sticker tile. */
internal data class ArtTextTileColors(val textArgb: Int, val glowArgb: Int)

/**
 * A grid of sticker tiles whose columns stretch to fill the panel width: as many columns as fit
 * at [minCellWidth] each (within [minColumns]..[maxColumns]), every cell the same width, and the
 * last row padded so its cells line up with the rows above. [cell] gets the modifier that sizes
 * its tile. With [equalRowHeights] every tile of a row is as tall as the tallest one.
 */
@Composable
internal fun <T> StickerGrid(
    items: List<T>,
    minCellWidth: Dp,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    minColumns: Int = 3,
    maxColumns: Int = 8,
    equalRowHeights: Boolean = false,
    cell: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = StickerGridSizing.columnCount(
            availableWidthDp = maxWidth.value,
            minCellWidthDp = minCellWidth.value,
            spacingDp = spacing.value,
            minColumns = minColumns,
            maxColumns = maxColumns,
        )
        val rows = remember(items, columns) { items.chunked(columns) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            for (rowItems in rows) {
                val rowModifier = if (equalRowHeights) {
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max)
                } else {
                    Modifier.fillMaxWidth()
                }
                Row(
                    modifier = rowModifier,
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    for (item in rowItems) {
                        val cellModifier = if (equalRowHeights) {
                            Modifier.weight(1f).fillMaxHeight()
                        } else {
                            Modifier.weight(1f)
                        }
                        cell(item, cellModifier)
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
