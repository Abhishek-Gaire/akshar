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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.sp

/** Light "sticker paper" backing so dark-outlined artwork reads on both light and dark keyboard themes. */
private val StickerPaper = Color(0xFFFFFBF4)
private val NeonStickerCardBg = Color(0xFF1A1429)

/**
 * Reusable character sticker grid tile: shows the original VectorDrawable Nepali character
 * illustration over a bold Devanagari caption pill on a subtle die-cut style card.
 *
 * When [showAnimatedBadge] is `true`, renders a subtle `✦` sparkle pill indicating that the
 * sticker will send as a looping animated GIF in the current app.
 */
@Composable
fun NepaliStickerTile(
    sticker: NepaliStickerItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAnimatedBadge: Boolean = false,
) {
    val style = sticker.defaultStyle
    val isCouple = sticker.packId == NepaliStickerPacks.MOMO_COUPLE_PACK_ID
    val coupleFontFamily = remember(isCouple) {
        if (isCouple) FontFamily(Font(ArtisticFontStyle.BRUSH.fontRes)) else null
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = StickerPaper,
        border = BorderStroke(1.5.dp, Color(style.bgTopArgb).copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
        modifier = modifier
            .width(98.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${sticker.text} ${sticker.subtitle}"
                role = Role.Button
            },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 7.dp),
            ) {
                val artwork = sticker.drawableRes
                if (artwork != null) {
                    Image(
                        painter = painterResource(artwork),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                }
                if (isCouple) {
                    Text(
                        text = sticker.text,
                        color = Color(style.bgBottomArgb),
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
                                brush = Brush.verticalGradient(listOf(Color(style.bgTopArgb), Color(style.bgBottomArgb))),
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
                    accentColor = Color(style.bgTopArgb),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                )
            }
        }
    }
}

/**
 * Reusable artistic Devanagari text-only sticker tile rendered with its actual bundled SIL OFL 1.1
 * artistic display font (Yatra One, Kalam Bold, or Rozha One) and sculptural drop shadow.
 */
@Composable
fun NepaliArtTextStickerTile(
    sticker: NepaliArtTextSticker,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAnimatedBadge: Boolean = false,
) {
    val palette = sticker.palette
    val fontFamily = remember(sticker.fontStyle) {
        FontFamily(Font(sticker.fontStyle.fontRes))
    }
    val isNeon = sticker.design == ArtisticTextDesign.NEON_VIBE
    val containerColor = if (isNeon) NeonStickerCardBg else StickerPaper
    val textColor = if (isNeon) Color(palette.fillTopArgb) else Color(palette.fillBottomArgb)
    val borderColor = if (isNeon) {
        Color(palette.fillBottomArgb).copy(alpha = 0.7f)
    } else {
        Color(palette.fillBottomArgb).copy(alpha = 0.42f)
    }
    val fontSize = when {
        sticker.text.length <= 5 -> 20.sp
        sticker.text.length <= 10 -> 17.sp
        else -> 15.sp
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = 1.dp,
        modifier = modifier
            .defaultMinSize(minWidth = 88.dp, minHeight = 52.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = sticker.text
                role = Role.Button
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = sticker.text,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value + 4f).sp,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = if (isNeon) {
                            Color(palette.fillBottomArgb).copy(alpha = 0.7f)
                        } else {
                            Color(palette.extrusionArgb).copy(alpha = 0.35f)
                        },
                        offset = Offset(1.5f, 2f),
                        blurRadius = if (isNeon) 6f else 2f,
                    ),
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    rotationZ = sticker.tiltDeg * 0.4f
                },
            )
            if (showAnimatedBadge) {
                Text(
                    text = "✦",
                    color = Color(palette.accentArgb),
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}

@Composable
private fun AnimatedSparkleBadge(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.9f),
        modifier = modifier,
    ) {
        Text(
            text = "✦",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}
