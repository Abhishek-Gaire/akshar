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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * 100% offline Android Canvas renderer for Akshar Nepali stickers.
 *
 * Uses [StaticLayout] so Android's HarfBuzz shaping handles Devanagari conjuncts, matras,
 * reph, rakar, and ZWJ/ZWNJ eyelash-ra properly using the device's system Devanagari font.
 * Output PNGs live strictly in the app cache directory under `stickers/` and are served
 * via the existing [FileProvider].
 */
object NepaliStickerRenderer {

    fun renderToContentUri(
        context: Context,
        stickerId: String,
        rawText: String,
        subtitle: String,
        style: NepaliStickerStyle,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(rawText)
        if (text.isEmpty()) return null

        val dir = File(context.cacheDir, NepaliStickerPacks.STICKER_CACHE_SUBDIR)
        if (!dir.exists() && !dir.mkdirs()) return null

        val fileName = NepaliStickerPacks.safeFileName(stickerId, style, text)
        val isCustom = stickerId.equals(NepaliStickerPacks.CUSTOM_STICKER_ID, ignoreCase = true)
        val outFile = File(dir, fileName)
        if (isCustom || !outFile.exists() || outFile.length() == 0L) {
            val bitmap = renderBitmap(text, subtitle, style)
            val tempFile = File(dir, "$fileName.tmp")
            try {
                FileOutputStream(tempFile).use { stream ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        return null
                    }
                    stream.flush()
                }
                if (outFile.exists()) outFile.delete()
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
            } finally {
                bitmap.recycle()
                if (tempFile.exists()) tempFile.delete()
            }
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }

        val authority = "${context.packageName}.provider.file"
        return FileProvider.getUriForFile(context, authority, outFile)
    }

    private fun renderBitmap(
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
    ): Bitmap {
        val size = NepaliStickerPacks.STICKER_SIZE_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Outer rounded sticker badge with vertical gradient background
        val outerRect = RectF(18f, 18f, size - 18f, size - 18f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, outerRect.top, 0f, outerRect.bottom,
                style.bgTopArgb, style.bgBottomArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(outerRect, 76f, 76f, bgPaint)

        // Decorative inner border frame
        val innerRect = RectF(38f, 38f, size - 38f, size - 38f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.borderArgb
            this.style = Paint.Style.STROKE
            strokeWidth = 6f
            alpha = 210
        }
        canvas.drawRoundRect(innerRect, 58f, 58f, borderPaint)

        // Subtle original geometric diamond ornaments at top and bottom center
        val ornamentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.borderArgb
            this.style = Paint.Style.FILL
            alpha = 235
        }
        drawDiamond(canvas, size / 2f, 68f, 9f, ornamentPaint)
        drawDiamond(canvas, size / 2f, size - 68f, 9f, ornamentPaint)

        // Main Devanagari text shaped via StaticLayout (HarfBuzz)
        val maxTextWidth = size - 112
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textArgb
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = NepaliStickerPacks.recommendedTextSizePx(text)
        }
        var layout = buildStaticLayout(text, textPaint, maxTextWidth)
        val maxHeight = size - 210
        while (layout.height > maxHeight && textPaint.textSize > 28f) {
            textPaint.textSize -= 4f
            layout = buildStaticLayout(text, textPaint, maxTextWidth)
        }

        val cleanSubtitle = subtitle.trim()
        val totalBlockHeight = if (cleanSubtitle.isNotEmpty()) layout.height + 38f else layout.height.toFloat()
        val textTop = (size - totalBlockHeight) / 2f

        canvas.save()
        canvas.translate((size - maxTextWidth) / 2f, textTop)
        layout.draw(canvas)
        canvas.restore()

        // Optional uppercase caption underneath
        if (cleanSubtitle.isNotEmpty()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.subtitleArgb
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 22f
                letterSpacing = 0.14f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(cleanSubtitle, size / 2f, textTop + layout.height + 32f, subPaint)
        }

        return bitmap
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.08f)
            .setIncludePad(true)
            .build()
    }

    private fun drawDiamond(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius, cy)
            lineTo(cx, cy + radius)
            lineTo(cx - radius, cy)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun pruneCache(dir: File) {
        val pngs = dir.listFiles { file -> file.isFile && file.name.endsWith(".png") }
            ?.sortedBy { it.lastModified() }
            ?: return
        val toRemove = NepaliStickerPacks.selectFilesToPrune(pngs.map { it.name })
        for (name in toRemove) {
            runCatching { File(dir, name).delete() }
        }
    }
}
