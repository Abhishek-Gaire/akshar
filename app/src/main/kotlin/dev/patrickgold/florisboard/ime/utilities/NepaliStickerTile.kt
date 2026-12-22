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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Width of the white die-cut outline drawn around tile artwork, like on the sent sticker. */
private val ArtworkOutline = 1.5.dp
private const val ARTWORK_OUTLINE_STEPS = 12

/** Height of an artistic text tile; every tile is this tall so the rows line up. */
private val ArtTextTileHeight = 58.dp

/**
 * Character or Momo Couple sticker tile: the original VectorDrawable illustration with a thin
 * white die-cut outline, over its Devanagari caption, on the keyboard theme's card colour. The
 * tile fills the width (and, in an equal-height row, the height) its grid cell gives it; the
 * caption sits at the bottom so captions line up across a row.
 *
 * When [showAnimatedBadge] is `true`, shows a small `✦` pill: the sticker sends animated here.
 */
@Composable
internal fun NepaliStickerTile(
    sticker: NepaliStickerItem,
    palette: UtilitiesPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAnimatedBadge: Boolean = false,
) {
    val style = sticker.defaultStyle
    val isCouple = sticker.packId == NepaliStickerPacks.MOMO_COUPLE_PACK_ID
    val coupleFontFamily = remember(isCouple) {
        if (isCouple) FontFamily(Font(ArtisticFontStyle.BRUSH.fontRes)) else null
    }
    val tileBackground = palette.surface.compositeOver(palette.windowBg)
    val coupleCaptionColor = remember(style, tileBackground, palette.onSurface) {
        Color(
            StickerTileColors.pickReadable(
                backgroundArgb = tileBackground.toArgb(),
                candidates = listOf(style.bgBottomArgb, style.bgTopArgb, palette.onSurface.toArgb()),
            ),
        )
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        contentColor = palette.onSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "${sticker.text} ${sticker.subtitle}"
            role = Role.Button
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 7.dp),
            ) {
                val artwork = sticker.drawableRes
                if (artwork != null) {
                    DieCutArtwork(
                        artwork = artwork,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                }
                // Takes the spare height of an equal-height row, so captions line up at the bottom.
                Spacer(modifier = Modifier.weight(1f))
                if (isCouple) {
                    Text(
                        text = sticker.text,
                        color = coupleCaptionColor,
                        fontFamily = coupleFontFamily,
                        fontSize = if (sticker.text.length <= 10) 14.sp else 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.verticalGradient(
                                    listOf(Color(style.bgTopArgb), Color(style.bgBottomArgb)),
                                ),
                                shape = RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = sticker.text,
                            color = Color(style.textArgb),
                            fontSize = if (artwork != null) 12.sp else 15.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (showAnimatedBadge) {
                AnimatedSparkleBadge(
                    background = palette.accent,
                    foreground = palette.onAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                )
            }
        }
    }
}

/**
 * Artistic Devanagari text-only sticker tile, drawn with the sticker's bundled SIL OFL 1.1 display
 * font (Yatra One, Kalam Bold or Rozha One) on the keyboard theme's card colour. Every tile has the
 * same height and fills the width of its grid cell; the text shrinks to fit (at most two lines)
 * and takes whichever of the sticker's colours reads best on the theme.
 */
@Composable
internal fun NepaliArtTextStickerTile(
    sticker: NepaliArtTextSticker,
    palette: UtilitiesPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAnimatedBadge: Boolean = false,
) {
    val fontFamily = remember(sticker.fontStyle) {
        FontFamily(Font(sticker.fontStyle.fontRes))
    }
    val isNeon = sticker.design == ArtisticTextDesign.NEON_VIBE
    val tileBackground = palette.surface.compositeOver(palette.windowBg)
    val colors = remember(sticker.palette, isNeon, tileBackground, palette.onSurface) {
        StickerTileColors.artText(
            palette = sticker.palette,
            isNeon = isNeon,
            backgroundArgb = tileBackground.toArgb(),
            fallbackArgb = palette.onSurface.toArgb(),
        )
    }
    val textStyle = remember(fontFamily, colors, isNeon) {
        TextStyle(
            fontFamily = fontFamily,
            color = Color(colors.textArgb),
            lineHeight = 1.15.em,
            textAlign = TextAlign.Center,
            shadow = Shadow(
                color = Color(colors.glowArgb).copy(alpha = if (isNeon) 0.7f else 0.35f),
                offset = Offset(1.5f, 2f),
                blurRadius = if (isNeon) 6f else 2f,
            ),
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        contentColor = palette.onSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
            .height(ArtTextTileHeight)
            .semantics(mergeDescendants = true) {
                contentDescription = sticker.text
                role = Role.Button
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            BasicText(
                text = sticker.text,
                style = textStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 20.sp, stepSize = 1.sp),
                modifier = Modifier.graphicsLayer {
                    rotationZ = sticker.tiltDeg * 0.4f
                },
            )
            if (showAnimatedBadge) {
                Text(
                    text = "✦",
                    color = palette.accent,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}

/**
 * Sticker artwork with a thin white die-cut outline, the way the sent sticker looks, so dark
 * outlines and colours read on light and dark keyboard themes alike.
 */
@Composable
private fun DieCutArtwork(
    @DrawableRes artwork: Int,
    modifier: Modifier = Modifier,
) {
    val painter = painterResource(artwork)
    Canvas(modifier = modifier) {
        val outline = ArtworkOutline.toPx()
        val artSize = Size(size.width - 2 * outline, size.height - 2 * outline)
        if (artSize.width <= 0f || artSize.height <= 0f) return@Canvas
        val white = ColorFilter.tint(Color.White)
        translate(left = outline, top = outline) {
            for (i in 0 until ARTWORK_OUTLINE_STEPS) {
                val angle = 2.0 * PI * i / ARTWORK_OUTLINE_STEPS
                translate(left = (cos(angle) * outline).toFloat(), top = (sin(angle) * outline).toFloat()) {
                    with(painter) { draw(artSize, colorFilter = white) }
                }
            }
            with(painter) { draw(artSize) }
        }
    }
}

@Composable
private fun AnimatedSparkleBadge(
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = background.copy(alpha = 0.9f),
        modifier = modifier,
    ) {
        Text(
            text = "✦",
            color = foreground,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}
