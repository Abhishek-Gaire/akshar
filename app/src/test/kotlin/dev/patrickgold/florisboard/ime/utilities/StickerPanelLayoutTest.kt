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

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StickerPanelLayoutTest {

    private fun columns(widthDp: Float, minCellDp: Float) = StickerGridSizing.columnCount(
        availableWidthDp = widthDp,
        minCellWidthDp = minCellDp,
        spacingDp = 8f,
        minColumns = 3,
        maxColumns = 8,
    )

    @Test
    fun characterGridFillsTypicalAndSmallPhones() {
        // Typical phone (about 412 dp wide, minus the panel's 2 x 10 dp padding): four tiles a row,
        // where the old fixed 98 dp tiles left the right edge empty after three.
        assertEquals(4, columns(392f, 84f))
        assertEquals(4, columns(416f, 84f))
        // Small 360 dp phone: three wider tiles that still reach both edges.
        assertEquals(3, columns(340f, 84f))
        // Landscape and tablets add columns up to the cap.
        assertEquals(8, columns(780f, 84f))
        assertEquals(8, columns(2000f, 84f))
    }

    @Test
    fun artTextGridKeepsFourColumnsOnSmallPhones() {
        assertEquals(4, columns(340f, 76f))
        assertEquals(4, columns(392f, 76f))
        assertEquals(5, columns(440f, 76f))
    }

    @Test
    fun columnCountStaysInRangeForOddWidths() {
        assertEquals(3, columns(0f, 84f))
        assertEquals(3, columns(-5f, 84f))
        assertEquals(3, columns(Float.NaN, 84f))
        assertEquals(3, columns(Float.POSITIVE_INFINITY, 84f))
        assertEquals(3, columns(100f, 84f))
        assertEquals(3, columns(400f, 0f))
        assertFailsWith<IllegalArgumentException> {
            StickerGridSizing.columnCount(400f, 84f, 8f, minColumns = 0, maxColumns = 8)
        }
        assertFailsWith<IllegalArgumentException> {
            StickerGridSizing.columnCount(400f, 84f, 8f, minColumns = 5, maxColumns = 4)
        }
    }

    @Test
    fun cellsOfTheChosenColumnCountAreNeverNarrowerThanTheMinimum() {
        for (width in 260..1200 step 7) {
            val count = columns(width.toFloat(), 84f)
            val cellWidth = (width - 8f * (count - 1)) / count
            if (count > 3) {
                assertTrue(cellWidth >= 84f, "$count columns in $width dp give $cellWidth dp cells")
            }
            if (count < 8) {
                val oneMore = (width - 8f * count) / (count + 1)
                assertTrue(oneMore < 84f, "$width dp has room for ${count + 1} columns")
            }
        }
    }

    @Test
    fun contrastRatioFollowsWcag() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertTrue(abs(StickerTileColors.contrastRatio(black, white) - 21.0) < 0.01)
        assertTrue(abs(StickerTileColors.contrastRatio(white, black) - 21.0) < 0.01)
        assertTrue(abs(StickerTileColors.contrastRatio(0xFF777777.toInt(), 0xFF777777.toInt()) - 1.0) < 1e-9)
        // Mid grey #777777 on white sits just under the 4.5:1 body-text line.
        val grey = StickerTileColors.contrastRatio(0xFF777777.toInt(), white)
        assertTrue(grey > 4.4 && grey < 4.5, "got $grey")
    }

    @Test
    fun pickReadablePrefersEarlierCandidatesThatReadWell() {
        val white = 0xFFFFFFFF.toInt()
        val paleYellow = 0xFFFFF3B0.toInt()
        val crimson = 0xFFB0122E.toInt()
        val navy = 0xFF14213D.toInt()
        // The first candidate with enough contrast wins, even if a later one has more.
        assertEquals(crimson, StickerTileColors.pickReadable(white, listOf(paleYellow, crimson, navy)))
        // When none reaches the minimum, the one with the most contrast wins.
        assertEquals(
            0xFFDDDDDD.toInt(),
            StickerTileColors.pickReadable(white, listOf(0xFFF5F5F5.toInt(), 0xFFDDDDDD.toInt())),
        )
        assertFailsWith<IllegalArgumentException> { StickerTileColors.pickReadable(white, emptyList()) }
    }

    @Test
    fun artTextTilesReadOnLightAndDarkThemes() {
        // Light and dark keyboard card colours, each with its theme text colour as the fallback.
        val themes = listOf(
            0xFFF4F1EA.toInt() to 0xFF1B2A4A.toInt(),
            0xFFFFFFFF.toInt() to 0xFF202124.toInt(),
            0xFF1E1F22.toInt() to 0xFFE8EAED.toInt(),
            0xFF000000.toInt() to 0xFFFFFFFF.toInt(),
            0xFF2B1B2E.toInt() to 0xFFF7E9F2.toInt(),
        )
        for (palette in ArtisticTextPalette.entries) {
            for (isNeon in listOf(false, true)) {
                for ((background, fallback) in themes) {
                    val colors = StickerTileColors.artText(palette, isNeon, background, fallback)
                    val contrast = StickerTileColors.contrastRatio(colors.textArgb, background)
                    assertTrue(
                        contrast >= StickerTileColors.MIN_TEXT_CONTRAST,
                        "${palette.id} neon=$isNeon on ${Integer.toHexString(background)}: $contrast",
                    )
                    if (isNeon) {
                        assertTrue(colors.glowArgb == palette.fillTopArgb || colors.glowArgb == palette.fillBottomArgb)
                    } else {
                        assertEquals(palette.extrusionArgb, colors.glowArgb)
                    }
                }
            }
        }
    }

    @Test
    fun artTextKeepsTheStickersOwnColourWhenItReads() {
        val white = 0xFFFFFFFF.toInt()
        val fallback = 0xFF202124.toInt()
        for (palette in ArtisticTextPalette.entries) {
            val colors = StickerTileColors.artText(
                palette = palette,
                isNeon = false,
                backgroundArgb = white,
                fallbackArgb = fallback,
            )
            val ownColourReads = StickerTileColors.contrastRatio(palette.fillBottomArgb, white) >=
                StickerTileColors.MIN_TEXT_CONTRAST
            if (ownColourReads) {
                assertEquals(palette.fillBottomArgb, colors.textArgb, palette.id)
            }
        }
    }
}
