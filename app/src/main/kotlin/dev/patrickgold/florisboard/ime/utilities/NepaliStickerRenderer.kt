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
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 100% offline Android Canvas renderer for Akshar Nepali stickers.
 *
 * Curated stickers draw their original VectorDrawable character illustration large in the upper
 * part of a transparent 512x512 ARGB_8888 canvas with a bold Devanagari caption ribbon below.
 * Custom text stickers become a comic speech bubble. Both get a Viber-style white die-cut
 * outline and a soft drop shadow so they pop on light and dark chat wallpapers.
 *
 * Uses [StaticLayout] so Android's HarfBuzz shaping handles Devanagari conjuncts, matras,
 * reph, rakar, and ZWJ/ZWNJ eyelash-ra properly using the device's system Devanagari font.
 * Output PNGs live strictly in the app cache directory under `stickers/` and are served
 * via the existing [FileProvider].
 */
object NepaliStickerRenderer {

    private const val OUTLINE_ARGB = 0xFF3A2216.toInt()
    private const val SHADOW_ARGB = 0x4A000000
    private const val DIE_CUT_RADIUS_PX = 11f
    private const val DIE_CUT_STEPS = 28
    private const val SHADOW_BLUR_PX = 12f
    private const val SHADOW_OFFSET_Y_PX = 6f

    /** Keeps everything (art + die-cut + shadow) inside the canvas. */
    private const val SAFE_MARGIN_PX = 26f

    fun renderToContentUri(
        context: Context,
        stickerId: String,
        rawText: String,
        subtitle: String,
        style: NepaliStickerStyle,
        @DrawableRes artworkResId: Int? = NepaliStickerPacks.stickerById(stickerId)?.drawableRes,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(rawText)
        if (text.isEmpty()) return null

        val dir = File(context.cacheDir, NepaliStickerPacks.STICKER_CACHE_SUBDIR)
        if (!dir.exists() && !dir.mkdirs()) return null

        val fileName = NepaliStickerPacks.safeFileName(stickerId, style, text)
        val isCustom = stickerId.equals(NepaliStickerPacks.CUSTOM_STICKER_ID, ignoreCase = true)
        val outFile = File(dir, fileName)
        if (isCustom || !outFile.exists() || outFile.length() == 0L) {
            val artwork = artworkResId?.let { resId ->
                runCatching { ContextCompat.getDrawable(context, resId) }.getOrNull()
            }
            val bitmap = renderBitmap(text, subtitle, style, artwork)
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
        artwork: Drawable?,
    ): Bitmap {
        val size = NepaliStickerPacks.STICKER_SIZE_PX
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        if (artwork != null) {
            drawCharacterSticker(canvas, size, artwork, text, style)
        } else {
            drawSpeechBubbleSticker(canvas, size, text, subtitle, style)
        }
        val result = applyDieCut(content)
        content.recycle()
        return result
    }

    // ---------------------------------------------------------------------------------------
    // Illustrated character sticker: artwork on top, caption ribbon at the bottom
    // ---------------------------------------------------------------------------------------

    private fun drawCharacterSticker(
        canvas: Canvas,
        size: Int,
        artwork: Drawable,
        text: String,
        style: NepaliStickerStyle,
    ) {
        val textPaint = captionPaint(style, NepaliStickerPacks.captionTextSizePx(text))
        val maxTextWidth = (size - 2 * SAFE_MARGIN_PX - 64f).toInt()
        var layout = buildStaticLayout(text, textPaint, maxTextWidth)
        while ((layout.lineCount > 2 || layout.height > 150) && textPaint.textSize > 28f) {
            textPaint.textSize -= 3f
            textPaint.strokeWidth = textPaint.textSize * 0.2f
            layout = buildStaticLayout(text, textPaint, maxTextWidth)
        }

        val padH = 30f
        val padV = 12f
        val ribbonHeight = layout.height + 2 * padV
        val ribbonWidth = min(size - 2 * SAFE_MARGIN_PX, max(220f, maxLineWidth(layout) + 2 * padH))
        val ribbonBottom = size - SAFE_MARGIN_PX
        val ribbonTop = ribbonBottom - ribbonHeight
        val ribbon = RectF((size - ribbonWidth) / 2f, ribbonTop, (size + ribbonWidth) / 2f, ribbonBottom)

        // Artwork: as large as possible in the upper ~70%, overlapping the ribbon slightly.
        val overlap = 26f
        val artTop = SAFE_MARGIN_PX - 8f
        val artSide = min(min(368f, ribbonTop + overlap - artTop), size - 2 * SAFE_MARGIN_PX).toInt()
        val artLeft = ((size - artSide) / 2f).toInt()
        artwork.setBounds(artLeft, artTop.toInt(), artLeft + artSide, artTop.toInt() + artSide)
        artwork.draw(canvas)

        // Slightly tilted comic ribbon with the brand gradient and a cartoon outline.
        canvas.save()
        canvas.rotate(-2.5f, ribbon.centerX(), ribbon.centerY())
        val radius = min(ribbonHeight / 2f, 40f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, ribbon.top, 0f, ribbon.bottom,
                style.bgTopArgb, style.bgBottomArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(ribbon, radius, radius, fill)
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
        val shineRect = RectF(
            ribbon.left + 14f, ribbon.top + 6f, ribbon.right - 14f, ribbon.top + ribbonHeight * 0.42f,
        )
        canvas.drawRoundRect(shineRect, radius * 0.7f, radius * 0.7f, shine)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            this.style = Paint.Style.STROKE
            strokeWidth = 7f
        }
        canvas.drawRoundRect(ribbon, radius, radius, outline)
        val textLeft = ribbon.centerX() - maxTextWidth / 2f
        drawOutlinedText(canvas, layout, textPaint, style, textLeft, ribbon.top + padV)
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------
    // Custom text sticker: comic speech bubble with sparkles
    // ---------------------------------------------------------------------------------------

    private fun drawSpeechBubbleSticker(
        canvas: Canvas,
        size: Int,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
    ) {
        val textPaint = captionPaint(style, NepaliStickerPacks.recommendedTextSizePx(text))
        val maxTextWidth = (size - 2 * SAFE_MARGIN_PX - 92f).toInt()
        var layout = buildStaticLayout(text, textPaint, maxTextWidth)
        while (layout.height > 250 && textPaint.textSize > 28f) {
            textPaint.textSize -= 4f
            textPaint.strokeWidth = textPaint.textSize * 0.2f
            layout = buildStaticLayout(text, textPaint, maxTextWidth)
        }
        val cleanSubtitle = subtitle.trim()
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.subtitleArgb
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 22f
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
        }
        val subtitleBlock = if (cleanSubtitle.isNotEmpty()) 34f else 0f

        val padH = 40f
        val padV = 34f
        val bubbleWidth = min(size - 2 * SAFE_MARGIN_PX, max(250f, maxLineWidth(layout) + 2 * padH))
        val bubbleHeight = layout.height + subtitleBlock + 2 * padV
        val tailHeight = 54f
        val top = ((size - bubbleHeight - tailHeight) / 2f).coerceAtLeast(SAFE_MARGIN_PX)
        val bubble = RectF((size - bubbleWidth) / 2f, top, (size + bubbleWidth) / 2f, top + bubbleHeight)
        val radius = min(bubbleHeight / 2f, 64f)

        val body = Path().apply { addRoundRect(bubble, radius, radius, Path.Direction.CW) }
        val tailBaseX = bubble.left + bubble.width() * 0.30f
        val tail = Path().apply {
            moveTo(tailBaseX - 26f, bubble.bottom - 12f)
            lineTo(tailBaseX + 30f, bubble.bottom - 12f)
            quadTo(tailBaseX - 4f, bubble.bottom + tailHeight * 0.45f, tailBaseX - 44f, bubble.bottom + tailHeight)
            quadTo(tailBaseX - 22f, bubble.bottom + tailHeight * 0.4f, tailBaseX - 26f, bubble.bottom - 12f)
            close()
        }
        body.op(tail, Path.Op.UNION)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, bubble.top, 0f, bubble.bottom + tailHeight,
                style.bgTopArgb, style.bgBottomArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(body, fill)
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFFFFFF }
        val shineRect = RectF(
            bubble.left + 22f, bubble.top + 10f, bubble.right - 22f, bubble.top + bubbleHeight * 0.4f,
        )
        canvas.drawRoundRect(shineRect, radius * 0.8f, radius * 0.8f, shine)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            this.style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(body, outline)

        // Festive sparkles around the bubble's upper-right corner.
        val sparkleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.borderArgb }
        val sparkleOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            this.style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeJoin = Paint.Join.ROUND
        }
        drawSparkle(canvas, bubble.right - 6f, bubble.top + 4f, 22f, sparkleFill, sparkleOutline)
        drawSparkle(canvas, bubble.right + 4f, bubble.top + 52f, 12f, sparkleFill, sparkleOutline)
        drawSparkle(canvas, bubble.left + 10f, bubble.top + 2f, 13f, sparkleFill, sparkleOutline)

        drawOutlinedText(canvas, layout, textPaint, style, (size - maxTextWidth) / 2f, bubble.top + padV)
        if (cleanSubtitle.isNotEmpty()) {
            canvas.drawText(cleanSubtitle, size / 2f, bubble.top + padV + layout.height + 28f, subPaint)
        }
    }

    // ---------------------------------------------------------------------------------------
    // Shared helpers
    // ---------------------------------------------------------------------------------------

    private fun captionPaint(style: NepaliStickerStyle, textSizePx: Float): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textArgb
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = textSizePx
            strokeWidth = textSizePx * 0.2f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    }

    /**
     * Bold comic caption: a thick contrasting outer stroke pass followed by the fill pass, both
     * through the same HarfBuzz-shaped [StaticLayout] so conjuncts stay intact.
     */
    private fun drawOutlinedText(
        canvas: Canvas,
        layout: StaticLayout,
        paint: TextPaint,
        style: NepaliStickerStyle,
        left: Float,
        top: Float,
    ) {
        val fillColor = style.textArgb
        val strokeColor = if (isLight(fillColor)) OUTLINE_ARGB else Color.WHITE
        canvas.save()
        canvas.translate(left, top)
        paint.style = Paint.Style.STROKE
        paint.color = strokeColor
        layout.draw(canvas)
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        layout.draw(canvas)
        canvas.restore()
    }

    private fun isLight(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) > 150.0
    }

    private fun maxLineWidth(layout: StaticLayout): Float {
        var widest = 0f
        for (line in 0 until layout.lineCount) {
            widest = max(widest, layout.getLineWidth(line))
        }
        return widest
    }

    private fun drawSparkle(canvas: Canvas, cx: Float, cy: Float, r: Float, fill: Paint, outline: Paint) {
        val k = r * 0.22f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + k, cy - k, cx + r, cy)
            quadTo(cx + k, cy + k, cx, cy + r)
            quadTo(cx - k, cy + k, cx - r, cy)
            quadTo(cx - k, cy - k, cx, cy - r)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, outline)
    }

    /**
     * Viber-style die-cut: dilates the content silhouette into a white border, adds a soft
     * blurred drop shadow underneath and draws the original content on top. The background
     * stays fully transparent.
     */
    private fun applyDieCut(content: Bitmap): Bitmap {
        val size = content.width
        val mask = content.extractAlpha()
        val silhouette = Bitmap.createBitmap(size, content.height, Bitmap.Config.ARGB_8888)
        val silhouetteCanvas = Canvas(silhouette)
        val white = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
        silhouetteCanvas.drawBitmap(mask, 0f, 0f, white)
        for (ring in 1..2) {
            val r = DIE_CUT_RADIUS_PX * ring / 2f
            val steps = if (ring == 1) DIE_CUT_STEPS / 2 else DIE_CUT_STEPS
            for (i in 0 until steps) {
                val angle = 2.0 * Math.PI * i / steps
                silhouetteCanvas.drawBitmap(mask, (cos(angle) * r).toFloat(), (sin(angle) * r).toFloat(), white)
            }
        }
        mask.recycle()

        val out = Bitmap.createBitmap(size, content.height, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val blur = Paint().apply { maskFilter = BlurMaskFilter(SHADOW_BLUR_PX, BlurMaskFilter.Blur.NORMAL) }
        val offset = IntArray(2)
        val shadow = silhouette.extractAlpha(blur, offset)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = SHADOW_ARGB }
        outCanvas.drawBitmap(shadow, offset[0].toFloat(), offset[1] + SHADOW_OFFSET_Y_PX, shadowPaint)
        shadow.recycle()
        outCanvas.drawBitmap(silhouette, 0f, 0f, null)
        silhouette.recycle()
        outCanvas.drawBitmap(content, 0f, 0f, null)
        return out
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(true)
            .build()
    }

    private fun pruneCache(dir: File) {
        dir.listFiles { file -> file.isFile && NepaliStickerPacks.isStaleCacheFile(file.name) }
            ?.forEach { stale -> runCatching { stale.delete() } }
        val pngs = dir.listFiles { file -> file.isFile && file.name.endsWith(".png") }
            ?.sortedBy { it.lastModified() }
            ?: return
        val toRemove = NepaliStickerPacks.selectFilesToPrune(pngs.map { it.name })
        for (name in toRemove) {
            runCatching { File(dir, name).delete() }
        }
    }
}
