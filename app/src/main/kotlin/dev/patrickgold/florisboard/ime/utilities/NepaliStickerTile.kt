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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Light "sticker paper" backing so dark-outlined artwork reads on both light and dark keyboard themes. */
private val StickerPaper = Color(0xFFFFFBF4)

/**
 * Reusable sticker grid tile: the sticker's original VectorDrawable character illustration
 * over a bold Devanagari caption pill on a subtle die-cut style card.
 *
 * Sticker-panel agnostic on purpose so it can be dropped into any sticker grid (utilities
 * panel today, the emoji/media sticker tab later). Text-only items without [NepaliStickerItem.drawableRes]
 * fall back to a caption-only tile.
 */
@Composable
fun NepaliStickerTile(
    sticker: NepaliStickerItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = sticker.defaultStyle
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
}
