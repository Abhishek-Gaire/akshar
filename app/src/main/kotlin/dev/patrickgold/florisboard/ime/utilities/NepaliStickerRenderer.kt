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
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 100% offline Android Canvas + GIF89a + WebP renderer for Akshar Nepali stickers.
 *
 * Supports:
 * 1. **Curated illustrated character stickers** (24 original Apache-2.0 VectorDrawables):
 *    - Static 512x512 transparent die-cut PNGs for static-only apps.
 *    - Animated 320x320 transparent looping GIF89a stickers with character-matched motion
 *      choreography for animated-capable apps (WhatsApp, Viber, Telegram, Messenger, etc.).
 * 2. **Artistic Devanagari text-only stickers** (116 curated phrases rendered with bundled
 *    SIL OFL 1.1 display fonts: Yatra One, Kalam Bold, Rozha One):
 *    - Pure sculpted typography on a transparent canvas (3D extrusion, glyph gradients,
 *      calligraphic swash, neon glow, comic slam, brush slash, royal filigree) with Viber-style
 *      white die-cut outlines — both animated GIF and static PNG.
 * 3. **Custom user text stickers**: comic speech bubble with sparkles (animated GIF or static PNG).
 *
 * WhatsApp chat boxes get every kind of sticker as a real WhatsApp sticker instead: an exactly
 * 512x512 WebP within WhatsApp's size limits (looping animated WebP, or still WebP), sent under
 * WhatsApp's own `image/webp.wasticker` type and laid out by [StickerWebp].
 *
 * Uses [StaticLayout] so Android's HarfBuzz shaping handles Devanagari conjuncts, matras,
 * reph, rakar, and ZWJ/ZWNJ eyelash-ra accurately. Output files live strictly in the app cache
 * directory under `stickers/` and are served via [FileProvider].
 */
object NepaliStickerRenderer {

    private const val OUTLINE_ARGB = 0xFF3A2216.toInt()
    private const val SHADOW_ARGB = 0x4A000000
    private const val DIE_CUT_RADIUS_PX = 11f
    private const val COUPLE_DIE_CUT_RADIUS_PX = 13f
    private const val DIE_CUT_STEPS = 28
    private const val ANIM_DIE_CUT_RADIUS_PX = 7f
    private const val COUPLE_ANIM_DIE_CUT_RADIUS_PX = 8f
    private const val ANIM_DIE_CUT_STEPS = 16
    private const val SHADOW_BLUR_PX = 12f
    private const val SHADOW_OFFSET_Y_PX = 6f
    private const val ANIM_FRAME_COUNT = 10
    private const val ANIM_FRAME_DELAY_CS = 9 // 90 ms/frame (~0.9 s smooth loop)

    /** Keeps everything (art + die-cut + shadow) inside the 512px canvas. */
    private const val SAFE_MARGIN_PX = 26f

    /** Suffix of the temporary files that sticker writes go through before their rename. */
    private const val TEMP_FILE_SUFFIX = ".tmp"

    /** Age after which a leftover temporary sticker file is deleted (10 minutes). */
    private const val STALE_TEMP_FILE_AGE_MS = 10 * 60 * 1000L

    /** WebP qualities tried, best first, until a still WhatsApp sticker fits WhatsApp's size limit. */
    private val WHATSAPP_STILL_QUALITIES = intArrayOf(90, 82, 74, 66, 58, 50, 42)

    /**
     * WebP qualities tried for each frame of an animated WhatsApp sticker, best first. Once a frame
     * needed a lower quality the next frames start there, so the whole loop looks alike.
     */
    private val WHATSAPP_FRAME_QUALITIES = intArrayOf(80, 70, 60, 50, 42, 35)

    /**
     * Frame strides tried for an animated WhatsApp sticker: every frame first, then every other
     * frame shown twice as long when all of them cannot fit WhatsApp's size limit.
     */
    private val WHATSAPP_FRAME_STRIDES = intArrayOf(1, 2)

    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()

    // ---------------------------------------------------------------------------------------
    // Public entry points: static PNG, animated GIF & WhatsApp WebP stickers
    // ---------------------------------------------------------------------------------------

    /**
     * Renders a character, Momo Couple or custom sticker in [format] and returns its content URI,
     * or `null` when it cannot be rendered in that format.
     */
    fun renderForDelivery(
        context: Context,
        stickerId: String,
        rawText: String,
        subtitle: String,
        style: NepaliStickerStyle,
        format: StickerDeliveryFormat,
    ): Uri? = when (format) {
        StickerDeliveryFormat.ANIMATED_GIF ->
            renderAnimatedToContentUri(context, stickerId, rawText, subtitle, style)
        StickerDeliveryFormat.STATIC_PNG ->
            renderToContentUri(context, stickerId, rawText, subtitle, style)
        StickerDeliveryFormat.WHATSAPP_ANIMATED ->
            renderWhatsAppToContentUri(context, stickerId, rawText, subtitle, style, animated = true)
        StickerDeliveryFormat.WHATSAPP_STATIC ->
            renderWhatsAppToContentUri(context, stickerId, rawText, subtitle, style, animated = false)
    }

    /**
     * Renders an artistic text-only sticker in [format] and returns its content URI, or `null` when
     * it cannot be rendered in that format.
     */
    fun renderArtTextForDelivery(
        context: Context,
        sticker: NepaliArtTextSticker,
        format: StickerDeliveryFormat,
    ): Uri? = when (format) {
        StickerDeliveryFormat.ANIMATED_GIF -> renderArtTextToContentUri(context, sticker, animated = true)
        StickerDeliveryFormat.STATIC_PNG -> renderArtTextToContentUri(context, sticker, animated = false)
        StickerDeliveryFormat.WHATSAPP_ANIMATED -> renderArtTextWhatsAppToContentUri(context, sticker, animated = true)
        StickerDeliveryFormat.WHATSAPP_STATIC -> renderArtTextWhatsAppToContentUri(context, sticker, animated = false)
    }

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

        val dir = ensureCacheDir(context) ?: return null
        val fileName = NepaliStickerPacks.safeFileName(stickerId, style, text)
        val isCustom = stickerId.equals(NepaliStickerPacks.CUSTOM_STICKER_ID, ignoreCase = true)
        val outFile = File(dir, fileName)
        if (isCustom || !outFile.exists() || outFile.length() == 0L) {
            val bitmap = renderStaticStickerBitmap(context, stickerId, text, subtitle, style, artworkResId)
            val written = try {
                writePngAtomically(dir, outFile, bitmap)
            } finally {
                bitmap.recycle()
            }
            if (!written) return null
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }
        return toFileProviderUri(context, outFile)
    }

    /**
     * Renders an animated looping transparent GIF89a for a curated character sticker, an
     * animated Momo Couple sticker (2.4 s dual-keyframe seamless loop), or a custom comic
     * speech bubble when [artworkResId] is `null`.
     */
    fun renderAnimatedToContentUri(
        context: Context,
        stickerId: String,
        rawText: String,
        subtitle: String,
        style: NepaliStickerStyle,
        @DrawableRes artworkResId: Int? = NepaliStickerPacks.stickerById(stickerId)?.drawableRes,
        animationPreset: StickerAnimationPreset = NepaliStickerPacks.stickerById(stickerId)?.animationPreset
            ?: StickerAnimationPreset.BOUNCE_CHEER,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(rawText)
        if (text.isEmpty()) return null

        val dir = ensureCacheDir(context) ?: return null
        val fileName = NepaliStickerPacks.safeAnimatedFileName(stickerId, style, text)
        val isCustom = stickerId.equals(NepaliStickerPacks.CUSTOM_STICKER_ID, ignoreCase = true)
        val outFile = File(dir, fileName)
        if (isCustom || !outFile.exists() || outFile.length() == 0L) {
            val animation = stickerAnimation(context, stickerId, text, subtitle, style, artworkResId, animationPreset)
            val dieCutRadius = if (animation.isCouple) COUPLE_ANIM_DIE_CUT_RADIUS_PX else ANIM_DIE_CUT_RADIUS_PX
            val frames = renderGifFrames(animation, dieCutRadius)
            if (!writeGifAtomically(dir, outFile, frames)) return null
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }
        return toFileProviderUri(context, outFile)
    }

    /**
     * Renders a standalone artistic Devanagari text-only sticker using its bundled SIL OFL 1.1
     * display font — as an animated transparent GIF when [animated] is `true`, or as a high-res
     * 512x512 transparent static PNG when [animated] is `false`.
     */
    fun renderArtTextToContentUri(
        context: Context,
        sticker: NepaliArtTextSticker,
        animated: Boolean,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(sticker.text)
        if (text.isEmpty()) return null

        val dir = ensureCacheDir(context) ?: return null
        val fileName = NepaliStickerPacks.safeArtTextFileName(sticker, animated = animated)
        val outFile = File(dir, fileName)
        if (!outFile.exists() || outFile.length() == 0L) {
            val typeface = resolveArtTypeface(context, sticker.fontStyle)
            val ok = if (animated) {
                val frames = renderGifFrames(artTextAnimation(sticker, text, typeface), ANIM_DIE_CUT_RADIUS_PX)
                writeGifAtomically(dir, outFile, frames)
            } else {
                val bitmap = renderStaticArtTextBitmap(sticker, text, typeface)
                try {
                    writePngAtomically(dir, outFile, bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
            if (!ok) return null
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }
        return toFileProviderUri(context, outFile)
    }

    /**
     * Renders a character, Momo Couple or custom sticker as a real WhatsApp sticker: an exactly
     * 512x512 WebP within WhatsApp's size limits, looping when [animated] is `true`. Returns `null`
     * when the sticker cannot be made to fit those limits.
     */
    fun renderWhatsAppToContentUri(
        context: Context,
        stickerId: String,
        rawText: String,
        subtitle: String,
        style: NepaliStickerStyle,
        animated: Boolean,
        @DrawableRes artworkResId: Int? = NepaliStickerPacks.stickerById(stickerId)?.drawableRes,
        animationPreset: StickerAnimationPreset = NepaliStickerPacks.stickerById(stickerId)?.animationPreset
            ?: StickerAnimationPreset.BOUNCE_CHEER,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(rawText)
        if (text.isEmpty()) return null

        val dir = ensureCacheDir(context) ?: return null
        val fileName = NepaliStickerPacks.safeWhatsAppFileName(stickerId, style, text, animated)
        val isCustom = stickerId.equals(NepaliStickerPacks.CUSTOM_STICKER_ID, ignoreCase = true)
        val outFile = File(dir, fileName)
        if (isCustom || !outFile.exists() || outFile.length() == 0L) {
            val webp: ByteArray? = if (animated) {
                val animation =
                    stickerAnimation(context, stickerId, text, subtitle, style, artworkResId, animationPreset)
                val dieCutRadius = if (animation.isCouple) COUPLE_DIE_CUT_RADIUS_PX else DIE_CUT_RADIUS_PX
                encodeWhatsAppAnimation(animation, dieCutRadius)
            } else {
                val bitmap = renderStaticStickerBitmap(context, stickerId, text, subtitle, style, artworkResId)
                try {
                    encodeWhatsAppStill(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
            if (webp == null || !writeBytesAtomically(dir, outFile, webp)) return null
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }
        return toFileProviderUri(context, outFile)
    }

    /**
     * Renders an artistic text-only sticker as a real WhatsApp sticker, looping when [animated] is
     * `true` (see [renderWhatsAppToContentUri]).
     */
    fun renderArtTextWhatsAppToContentUri(
        context: Context,
        sticker: NepaliArtTextSticker,
        animated: Boolean,
    ): Uri? {
        val text = NepaliStickerPacks.normalizeStickerText(sticker.text)
        if (text.isEmpty()) return null

        val dir = ensureCacheDir(context) ?: return null
        val outFile = File(dir, NepaliStickerPacks.safeArtTextWhatsAppFileName(sticker, animated))
        if (!outFile.exists() || outFile.length() == 0L) {
            val typeface = resolveArtTypeface(context, sticker.fontStyle)
            val webp: ByteArray? = if (animated) {
                encodeWhatsAppAnimation(artTextAnimation(sticker, text, typeface), DIE_CUT_RADIUS_PX)
            } else {
                val bitmap = renderStaticArtTextBitmap(sticker, text, typeface)
                try {
                    encodeWhatsAppStill(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
            if (webp == null || !writeBytesAtomically(dir, outFile, webp)) return null
            pruneCache(dir)
        } else {
            outFile.setLastModified(System.currentTimeMillis())
        }
        return toFileProviderUri(context, outFile)
    }

    private fun resolveArtTypeface(context: Context, fontStyle: ArtisticFontStyle): Typeface {
        typefaceCache[fontStyle.fontRes]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, fontStyle.fontRes) }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        typefaceCache[fontStyle.fontRes] = loaded
        return loaded
    }

    // ---------------------------------------------------------------------------------------
    // Static 512px rendering
    // ---------------------------------------------------------------------------------------

    private fun loadDrawable(context: Context, @DrawableRes resId: Int): Drawable? {
        return runCatching { ContextCompat.getDrawable(context, resId) }.getOrNull()
    }

    /** The static 512px die-cut bitmap of a character, Momo Couple or custom sticker. */
    private fun renderStaticStickerBitmap(
        context: Context,
        stickerId: String,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        @DrawableRes artworkResId: Int?,
    ): Bitmap {
        val artwork = artworkResId?.let { loadDrawable(context, it) }
        return if (NepaliStickerPacks.isMomoCoupleSticker(stickerId) && artwork != null) {
            val typeface = resolveArtTypeface(context, ArtisticFontStyle.BRUSH)
            renderStaticCoupleBitmap(text, style, artwork, typeface)
        } else {
            renderStaticBitmap(text, subtitle, style, artwork)
        }
    }

    private fun renderStaticBitmap(
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        artwork: Drawable?,
    ): Bitmap {
        val size = NepaliStickerPacks.STICKER_SIZE_PX
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        if (artwork != null) {
            drawCharacterSticker(canvas, size, artwork, text, style, phase = 0f, preset = null)
        } else {
            drawSpeechBubbleSticker(canvas, size, text, subtitle, style, phase = 0f, animate = false)
        }
        val result = applyDieCut(content, dieCutRadius = DIE_CUT_RADIUS_PX, dieCutSteps = DIE_CUT_STEPS, withShadow = true)
        content.recycle()
        return result
    }

    private fun renderStaticArtTextBitmap(
        sticker: NepaliArtTextSticker,
        text: String,
        typeface: Typeface,
    ): Bitmap {
        val size = NepaliStickerPacks.STICKER_SIZE_PX
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        drawArtTextSticker(canvas, size, sticker, text, typeface, phase = 0f, animate = false)
        val result = applyDieCut(content, dieCutRadius = DIE_CUT_RADIUS_PX, dieCutSteps = DIE_CUT_STEPS, withShadow = true)
        content.recycle()
        return result
    }

    private fun renderStaticCoupleBitmap(
        text: String,
        style: NepaliStickerStyle,
        artwork: Drawable,
        typeface: Typeface,
    ): Bitmap {
        val size = NepaliStickerPacks.STICKER_SIZE_PX
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        drawMomoCoupleSticker(
            canvas = canvas,
            size = size,
            artwork = artwork,
            text = text,
            style = style,
            typeface = typeface,
            phase = 0f,
            preset = null,
        )
        val result = applyDieCut(
            content = content,
            dieCutRadius = COUPLE_DIE_CUT_RADIUS_PX,
            dieCutSteps = DIE_CUT_STEPS,
            withShadow = true,
        )
        content.recycle()
        return result
    }

    private fun shouldUseCoupleAltFrame(
        preset: StickerAnimationPreset,
        frameIndex: Int,
        frameCount: Int,
    ): Boolean {
        val p = frameIndex.toFloat() / frameCount.toFloat()
        return when (preset) {
            // Natural kawaii eye-blink cadence (brief cute blink twice in the 2.4 s loop)
            StickerAnimationPreset.COUPLE_POUT_PUFF,
            StickerAnimationPreset.COUPLE_ROSE_OFFER,
            StickerAnimationPreset.COUPLE_YEARNING,
            StickerAnimationPreset.COUPLE_SHARE_ACHAR -> {
                frameIndex in 9..11 || frameIndex in 21..22
            }
            // Rhythmic affectionate squeeze / smooch / playful tease / happy hop beat
            StickerAnimationPreset.COUPLE_HUG_HEARTS,
            StickerAnimationPreset.COUPLE_KISS_BLUSH,
            StickerAnimationPreset.COUPLE_TEASE_BLUSH,
            StickerAnimationPreset.COUPLE_SQUISH_HUG,
            StickerAnimationPreset.COUPLE_HIGH_FIVE,
            StickerAnimationPreset.COUPLE_HOLD_HANDS,
            StickerAnimationPreset.COUPLE_HEART_EYES -> {
                (p in 0.25f..0.46f) || (p in 0.75f..0.92f)
            }
            // Slow cozy sleeping breath swell over the middle half of the 2.4 s loop
            StickerAnimationPreset.COUPLE_SLEEP_COZY -> {
                p in 0.28f..0.72f
            }
            else -> frameIndex % 6 in 3..4
        }
    }

    /**
     * Draws one Momo Couple sticker frame: isolated transparent background, centered square 1:1
     * composition with generous safe margins, kawaii artwork above bold hand-lettered Kalam Bold
     * Nepali Devanagari typography (dark-brown cartoon outline + warm pastel-vibrant gradient fill,
     * no rectangular box or English text).
     */
    private fun drawMomoCoupleSticker(
        canvas: Canvas,
        size: Int,
        artwork: Drawable,
        text: String,
        style: NepaliStickerStyle,
        typeface: Typeface,
        phase: Float,
        preset: StickerAnimationPreset?,
    ) {
        val maxTextWidth = (size - 2 * SAFE_MARGIN_PX - 36f).toInt()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = coupleCaptionSizePx(text)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        var layout = buildStaticLayout(text, textPaint, maxTextWidth)
        while ((layout.lineCount > 2 || layout.height > 128) && textPaint.textSize > 34f) {
            textPaint.textSize -= 3f
            layout = buildStaticLayout(text, textPaint, maxTextWidth)
        }
        val textHeight = layout.height.toFloat()
        val textBottom = size - SAFE_MARGIN_PX - 4f
        val textTop = textBottom - textHeight
        val textLeft = (size - maxTextWidth) / 2f

        val artTop = SAFE_MARGIN_PX - 2f
        val artSide = min(min(368f, textTop + 18f - artTop), size - 2 * SAFE_MARGIN_PX).toInt()
        val artLeft = ((size - artSide) / 2f).toInt()
        val artCx = artLeft + artSide / 2f
        val artCy = artTop + artSide / 2f
        val artBottom = artTop + artSide

        val angle = 2.0 * PI * phase
        val s1 = sin(angle).toFloat()
        val c1 = cos(angle).toFloat()
        val s2 = sin(2.0 * angle).toFloat()
        val s4 = sin(4.0 * angle).toFloat()

        var artDx = 0f
        var artDy = 0f
        var artScaleX = 1f
        var artScaleY = 1f
        var artRot = 0f
        var textScale = 1f
        var textRot = -1.8f

        when (preset) {
            StickerAnimationPreset.COUPLE_HUG_HEARTS -> {
                val sway = s2
                val squish = 0.5f - 0.5f * cos(2.0 * angle).toFloat()
                artRot = sway * 3.8f
                artDy = -squish * 8f
                artScaleX = 1f - squish * 0.045f
                artScaleY = 1f + squish * 0.05f
                textScale = 1f + squish * 0.035f
                textRot = -1.8f + sway * 1.4f
            }
            StickerAnimationPreset.COUPLE_SQUISH_HUG -> {
                val squish = abs(s2)
                artDy = -squish * 12f
                artScaleX = 1.03f - squish * 0.09f
                artScaleY = 0.97f + squish * 0.10f
                artRot = s1 * 4.5f
                textScale = 1f + squish * 0.045f
                textRot = -1.8f - s2 * 1.8f
            }
            StickerAnimationPreset.COUPLE_KISS_BLUSH -> {
                val pulse = abs(s2)
                artDx = -pulse * 6f
                artDy = -pulse * 10f
                artScaleX = 1f + (1f - pulse) * 0.04f - pulse * 0.03f
                artScaleY = 1f - (1f - pulse) * 0.04f + pulse * 0.05f
                artRot = -pulse * 3.5f
                textScale = 1f + pulse * 0.04f
            }
            StickerAnimationPreset.COUPLE_POUT_PUFF -> {
                val huff = abs(s2)
                artDy = -huff * 9f
                artScaleX = 1f + huff * 0.06f
                artScaleY = 1f - huff * 0.04f
                artRot = s2 * 3.8f
                textRot = -1.8f + s2 * 2.0f
            }
            StickerAnimationPreset.COUPLE_ROSE_OFFER -> {
                val sway = s2
                artDx = sway * 7f
                artDy = -abs(s2) * 8f
                artScaleX = 1f - abs(s2) * 0.03f
                artScaleY = 1f + abs(s2) * 0.04f
                artRot = sway * 3.2f
                textScale = 1f + abs(s2) * 0.03f
            }
            StickerAnimationPreset.COUPLE_YEARNING -> {
                val bob = s2
                artDy = bob * 7f
                artScaleX = 1f + bob * 0.03f
                artScaleY = 1f - bob * 0.03f
                artRot = c1 * 2.4f
            }
            StickerAnimationPreset.COUPLE_HOLD_HANDS -> {
                val hop = abs(s2)
                artDy = -hop * 14f
                artScaleX = 1.04f - hop * 0.07f
                artScaleY = 0.96f + hop * 0.08f
                artRot = s2 * 3.2f
                textScale = 1f + hop * 0.04f
            }
            StickerAnimationPreset.COUPLE_TEASE_BLUSH -> {
                artDx = s2 * 8f
                artDy = -abs(s4) * 7f
                artRot = s2 * 4.2f
                artScaleX = 1f + abs(s2) * 0.035f
                artScaleY = 1f - abs(s2) * 0.025f
                textRot = -1.8f - s2 * 2.0f
            }
            StickerAnimationPreset.COUPLE_HEART_EYES -> {
                val floatBounce = abs(s2)
                artDy = -floatBounce * 13f
                artScaleX = 1.03f - floatBounce * 0.06f
                artScaleY = 0.97f + floatBounce * 0.08f
                artRot = s1 * 3.5f
                textScale = 1f + floatBounce * 0.05f
            }
            StickerAnimationPreset.COUPLE_SHARE_ACHAR -> {
                val hop = abs(s2)
                artDy = -hop * 10f
                artScaleX = 1.04f - hop * 0.06f
                artScaleY = 0.96f + hop * 0.07f
                artRot = s2 * 2.5f
                textScale = 1f + hop * 0.035f
            }
            StickerAnimationPreset.COUPLE_SLEEP_COZY -> {
                // Slow, calm, seamless breathing motion
                val breath = 0.5f - 0.5f * c1
                artDy = -breath * 5f
                artScaleX = 1f + breath * 0.035f
                artScaleY = 1f + breath * 0.045f
                artRot = s1 * 1.4f
                textRot = -1.2f + s1 * 0.8f
            }
            StickerAnimationPreset.COUPLE_HIGH_FIVE -> {
                val jump = abs(s2)
                artDy = -jump * 18f
                artScaleX = 1.05f - jump * 0.09f
                artScaleY = 0.95f + jump * 0.11f
                artRot = s2 * 4.0f
                textScale = 1f + jump * 0.05f
                textRot = -1.8f + s2 * 2.2f
            }
            else -> Unit
        }

        canvas.save()
        canvas.translate(artDx, artDy)
        canvas.rotate(artRot, artCx, artCy)
        canvas.scale(artScaleX, artScaleY, artCx, artBottom)
        artwork.setBounds(artLeft, artTop.toInt(), artLeft + artSide, artTop.toInt() + artSide)
        artwork.draw(canvas)
        canvas.restore()

        if (preset != null) {
            drawAnimatedCoupleParticles(canvas, size, preset, phase)
        }

        // Bold, playful, perfectly legible illustrated Devanagari caption (no rectangular box!)
        val (topColor, botColor) = coupleCaptionGradient(style)
        val strokeW = (textPaint.textSize * 0.22f).coerceIn(9f, 17f)
        canvas.save()
        canvas.rotate(textRot, size / 2f, textTop + textHeight / 2f)
        canvas.scale(textScale, textScale, size / 2f, textTop + textHeight / 2f)
        canvas.translate(textLeft, textTop)
        textPaint.shader = null
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeWidth = strokeW
        textPaint.color = OUTLINE_ARGB
        layout.draw(canvas)
        textPaint.style = Paint.Style.FILL
        textPaint.shader = LinearGradient(
            0f, 0f, 0f, textHeight.coerceAtLeast(1f),
            topColor, botColor,
            Shader.TileMode.CLAMP,
        )
        layout.draw(canvas)
        textPaint.shader = null
        canvas.restore()
    }

    private fun coupleCaptionSizePx(text: String): Float {
        val len = text.length
        return when {
            len <= 6 -> 74f
            len <= 10 -> 66f
            len <= 14 -> 58f
            else -> 50f
        }
    }

    private fun coupleCaptionGradient(style: NepaliStickerStyle): Pair<Int, Int> = when (style) {
        NepaliStickerStyle.CRIMSON_FESTIVE -> 0xFFFF758F.toInt() to 0xFFD6284F.toInt()
        NepaliStickerStyle.MARIGOLD_TIHAR -> 0xFFFFB74D.toInt() to 0xFFE65100.toInt()
        NepaliStickerStyle.HIMALAYAN_BLUE -> 0xFF81B2FF.toInt() to 0xFF3A5BA0.toInt()
        NepaliStickerStyle.FOREST_EMERALD -> 0xFFFFD54F.toInt() to 0xFFE67E22.toInt()
        else -> 0xFFFF758F.toInt() to 0xFFD6284F.toInt()
    }

    /**
     * Seamless 2.4-second floating secondary motion particles for Momo Couple stickers
     * (hearts, stars, sparkles, rose glints, cozy steam — strictly ZERO English text).
     */
    private fun drawAnimatedCoupleParticles(
        canvas: Canvas,
        size: Int,
        preset: StickerAnimationPreset,
        phase: Float,
    ) {
        val angle = 2.0 * PI * phase
        val twinkleA = 0.55f + 0.45f * sin(2.0 * angle).toFloat()
        val twinkleB = 0.55f + 0.45f * cos(2.0 * angle).toFloat()
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            strokeJoin = Paint.Join.ROUND
        }
        val redHeart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEE3355.toInt() }
        val pinkHeart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF7799.toInt() }
        val goldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFDD55.toInt() }

        when (preset) {
            StickerAnimationPreset.COUPLE_HUG_HEARTS,
            StickerAnimationPreset.COUPLE_SQUISH_HUG,
            StickerAnimationPreset.COUPLE_HEART_EYES -> {
                val p1 = phase
                val p2 = (phase + 0.5f) % 1f
                drawFloatingHeart(canvas, 84f + sin(angle).toFloat() * 12f, 160f - p1 * 76f, 14f + sin(p1 * PI).toFloat() * 6f, pinkHeart, outline)
                drawFloatingHeart(canvas, size - 84f - cos(angle).toFloat() * 12f, 170f - p2 * 82f, 15f + sin(p2 * PI).toFloat() * 6f, redHeart, outline)
                drawSparkle(canvas, 68f, 224f - twinkleA * 10f, 8f + twinkleA * 8f, goldFill, outline)
                drawSparkle(canvas, size - 68f, 220f - twinkleB * 10f, 8f + twinkleB * 8f, goldFill, outline)
            }
            StickerAnimationPreset.COUPLE_KISS_BLUSH,
            StickerAnimationPreset.COUPLE_ROSE_OFFER,
            StickerAnimationPreset.COUPLE_YEARNING -> {
                val p1 = phase
                val p2 = (phase + 0.5f) % 1f
                drawFloatingHeart(canvas, size / 2f + sin(2.0 * angle).toFloat() * 10f, 138f - p1 * 56f, 13f + sin(p1 * PI).toFloat() * 7f, redHeart, outline)
                drawFloatingHeart(canvas, 96f, 156f - p2 * 50f, 10f + sin(p2 * PI).toFloat() * 5f, pinkHeart, outline)
                drawSparkle(canvas, size - 82f, 142f - twinkleB * 10f, 9f + twinkleB * 7f, goldFill, outline)
            }
            StickerAnimationPreset.COUPLE_HOLD_HANDS,
            StickerAnimationPreset.COUPLE_TEASE_BLUSH -> {
                val p1 = phase
                drawFloatingHeart(canvas, size - 90f, 148f - p1 * 54f, 12f + sin(p1 * PI).toFloat() * 5f, pinkHeart, outline)
                drawSparkle(canvas, 80f, 134f - twinkleA * 10f, 9f + twinkleA * 8f, goldFill, outline)
                drawSparkle(canvas, size - 74f, 214f - twinkleB * 8f, 8f + twinkleB * 7f, goldFill, outline)
            }
            StickerAnimationPreset.COUPLE_POUT_PUFF -> {
                drawSparkle(canvas, 76f, 144f - twinkleA * 8f, 8f + twinkleA * 6f, pinkHeart, outline)
                drawSparkle(canvas, size - 78f, 128f - twinkleB * 10f, 9f + twinkleB * 7f, goldFill, outline)
            }
            StickerAnimationPreset.COUPLE_SHARE_ACHAR -> {
                val p1 = phase
                drawFloatingHeart(canvas, size / 2f, 124f - p1 * 48f, 12f + sin(p1 * PI).toFloat() * 5f, redHeart, outline)
                drawSparkle(canvas, 84f, 154f - twinkleA * 8f, 9f + twinkleA * 7f, goldFill, outline)
                drawSparkle(canvas, size - 84f, 154f - twinkleB * 8f, 9f + twinkleB * 7f, goldFill, outline)
            }
            StickerAnimationPreset.COUPLE_SLEEP_COZY -> {
                // Dreamy softly twinkling stars & floating dream heart — zero English letters!
                drawSparkle(canvas, 92f, 118f - twinkleA * 6f, 9f + twinkleA * 7f, goldFill, outline)
                drawSparkle(canvas, size - 76f, 148f - twinkleB * 6f, 8f + twinkleB * 7f, goldFill, outline)
                drawFloatingHeart(canvas, size * 0.62f, 136f - phase * 42f, 10f + sin(phase * PI).toFloat() * 4f, pinkHeart, outline)
            }
            StickerAnimationPreset.COUPLE_HIGH_FIVE -> {
                val bounceA = abs(sin(2.0 * angle).toFloat())
                val bounceB = abs(cos(2.0 * angle).toFloat())
                drawSparkle(canvas, 78f, 144f - bounceA * 18f, 12f + bounceA * 9f, goldFill, outline)
                drawSparkle(canvas, size - 78f, 144f - bounceB * 18f, 12f + bounceB * 9f, goldFill, outline)
                drawSparkle(canvas, size / 2f, 68f - bounceA * 14f, 10f + bounceB * 8f, goldFill, outline)
            }
            else -> Unit
        }
    }

    private fun drawFloatingHeart(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        s: Float,
        fill: Paint,
        outline: Paint,
    ) {
        val path = Path().apply {
            moveTo(cx, cy + s * 0.9f)
            cubicTo(cx - s * 1.25f, cy + s * 0.05f, cx - s * 0.95f, cy - s * 0.95f, cx, cy - s * 0.4f)
            cubicTo(cx + s * 0.95f, cy - s * 0.95f, cx + s * 1.25f, cy + s * 0.05f, cx, cy + s * 0.9f)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, outline)
    }

    // ---------------------------------------------------------------------------------------
    // Animation frames: 320px GIF and 512px WhatsApp WebP
    // ---------------------------------------------------------------------------------------

    /**
     * An animated sticker ready to render: its frame count, frame delay and [draw], which draws
     * frame `frameIndex` of the loop, at loop position `phase` from 0 (inclusive) to 1 (exclusive),
     * on a canvas `virtualSize` px a side.
     */
    private class StickerAnimation(
        val frameCount: Int,
        val frameDelayCs: Int,
        val isCouple: Boolean,
        val draw: (canvas: Canvas, virtualSize: Int, frameIndex: Int, phase: Float) -> Unit,
    )

    /**
     * The animation of a curated character sticker, a Momo Couple sticker (smooth, seamless 2.4 s
     * loop of 24 frames at 100 ms with natural dual-keyframe blinking and expression switching,
     * gentle squash-and-stretch body motion and floating secondary particles), or a custom comic
     * speech bubble when [artworkResId] is `null`.
     */
    private fun stickerAnimation(
        context: Context,
        stickerId: String,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        @DrawableRes artworkResId: Int?,
        preset: StickerAnimationPreset,
    ): StickerAnimation {
        val artwork = artworkResId?.let { loadDrawable(context, it) }
        val stickerMeta = NepaliStickerPacks.stickerById(stickerId)
        val isCouple = stickerMeta?.packId == NepaliStickerPacks.MOMO_COUPLE_PACK_ID || preset.isMomoCouplePreset
        if (isCouple && artwork != null) {
            val altArtwork = stickerMeta?.altDrawableRes?.let { loadDrawable(context, it) }
            val typeface = resolveArtTypeface(context, ArtisticFontStyle.BRUSH)
            val frameCount = NepaliStickerPacks.MOMO_COUPLE_FRAME_COUNT
            return StickerAnimation(
                frameCount = frameCount,
                frameDelayCs = NepaliStickerPacks.MOMO_COUPLE_FRAME_DELAY_CS,
                isCouple = true,
            ) { canvas, virtualSize, frameIndex, phase ->
                val useAlt = altArtwork != null && shouldUseCoupleAltFrame(preset, frameIndex, frameCount)
                drawMomoCoupleSticker(
                    canvas = canvas,
                    size = virtualSize,
                    artwork = if (useAlt && altArtwork != null) altArtwork else artwork,
                    text = text,
                    style = style,
                    typeface = typeface,
                    phase = phase,
                    preset = preset,
                )
            }
        }
        return StickerAnimation(
            frameCount = ANIM_FRAME_COUNT,
            frameDelayCs = ANIM_FRAME_DELAY_CS,
            isCouple = false,
        ) { canvas, virtualSize, _, phase ->
            if (artwork != null) {
                drawCharacterSticker(canvas, virtualSize, artwork, text, style, phase = phase, preset = preset)
            } else {
                drawSpeechBubbleSticker(canvas, virtualSize, text, subtitle, style, phase = phase, animate = true)
            }
        }
    }

    private fun artTextAnimation(
        sticker: NepaliArtTextSticker,
        text: String,
        typeface: Typeface,
    ): StickerAnimation {
        return StickerAnimation(
            frameCount = ANIM_FRAME_COUNT,
            frameDelayCs = ANIM_FRAME_DELAY_CS,
            isCouple = false,
        ) { canvas, virtualSize, _, phase ->
            drawArtTextSticker(canvas, virtualSize, sticker, text, typeface, phase = phase, animate = true)
        }
    }

    /**
     * Draws the frames of [animation] at [frameIndices] one by one on a [size] px canvas (scaled
     * from the 512px virtual canvas), gives each a white die-cut border and hands it to [onFrame].
     * The frame bitmap is recycled as soon as [onFrame] returns, so [onFrame] copies what it keeps.
     * Stops and returns `false` as soon as [onFrame] returns `false`.
     */
    private fun renderDieCutFrames(
        animation: StickerAnimation,
        size: Int,
        frameIndices: IntProgression,
        dieCutRadius: Float,
        dieCutSteps: Int,
        onFrame: (frameIndex: Int, frame: Bitmap) -> Boolean,
    ): Boolean {
        val virtualSize = NepaliStickerPacks.STICKER_SIZE_PX
        val scale = size.toFloat() / virtualSize.toFloat()
        for (i in frameIndices) {
            val phase = i.toFloat() / animation.frameCount.toFloat()
            val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(content)
            canvas.save()
            canvas.scale(scale, scale)
            animation.draw(canvas, virtualSize, i, phase)
            canvas.restore()
            // A sharp white die-cut without the PNG's fuzzy semi-transparent shadow gives
            // razor-clean edges on both dark and light chat wallpapers.
            val dieCut = applyDieCut(
                content = content,
                dieCutRadius = dieCutRadius,
                dieCutSteps = dieCutSteps,
                withShadow = false,
            )
            content.recycle()
            val keepGoing = try {
                onFrame(i, dieCut)
            } finally {
                dieCut.recycle()
            }
            if (!keepGoing) return false
        }
        return true
    }

    /** The 320px looping GIF89a frames of [animation]. */
    private fun renderGifFrames(
        animation: StickerAnimation,
        dieCutRadius: Float,
    ): List<AnimatedGifEncoder.GifFrame> {
        val size = NepaliStickerPacks.ANIMATED_STICKER_SIZE_PX
        val frames = ArrayList<AnimatedGifEncoder.GifFrame>(animation.frameCount)
        val frameIndices = 0 until animation.frameCount
        renderDieCutFrames(animation, size, frameIndices, dieCutRadius, ANIM_DIE_CUT_STEPS) { _, frame ->
            val pixels = IntArray(size * size)
            frame.getPixels(pixels, 0, size, 0, 0, size, size)
            frames.add(AnimatedGifEncoder.GifFrame(size, size, pixels, delayCs = animation.frameDelayCs))
            true
        }
        return frames
    }

    /**
     * A still WebP of the 512x512 [bitmap] within WhatsApp's still-sticker size limit, at the best
     * quality that fits, or `null` when none does.
     */
    private fun encodeWhatsAppStill(bitmap: Bitmap): ByteArray? {
        val side = StickerWebp.SIDE
        if (bitmap.width != side || bitmap.height != side) return null
        for (quality in WHATSAPP_STILL_QUALITIES) {
            val webp = compressWebp(bitmap, quality) ?: continue
            if (webp.size <= StickerWebp.STILL_BUDGET_BYTES && StickerWebp.canvasSize(webp) == side to side) {
                return webp
            }
        }
        return null
    }

    /**
     * A looping 512x512 animated WebP of [animation] within WhatsApp's animated-sticker size limit.
     * Frames are encoded one at a time, each within its share of what the earlier frames left of
     * the budget. When even the lowest quality does not fit, every other frame is kept and shown
     * twice as long. Returns `null` when that does not fit either.
     */
    private fun encodeWhatsAppAnimation(animation: StickerAnimation, dieCutRadius: Float): ByteArray? {
        val side = StickerWebp.SIDE
        val frameMs = animation.frameDelayCs * 10
        for (stride in WHATSAPP_FRAME_STRIDES) {
            val frameIndices = 0 until animation.frameCount step stride
            val keptCount = (animation.frameCount + stride - 1) / stride
            val frames = ArrayList<StickerWebp.Frame>(keptCount)
            var budgetLeft = StickerWebp.pictureBudgetBytes(keptCount)
            var qualityIndex = 0
            val fits = renderDieCutFrames(animation, side, frameIndices, dieCutRadius, DIE_CUT_STEPS) { i, frame ->
                val frameBudget = budgetLeft / (keptCount - frames.size)
                var picture: ByteArray? = null
                while (picture == null && qualityIndex < WHATSAPP_FRAME_QUALITIES.size) {
                    val data = compressWebp(frame, WHATSAPP_FRAME_QUALITIES[qualityIndex])
                        ?.let { StickerWebp.frameData(it) }
                    if (data != null && data.size <= frameBudget) {
                        picture = data
                    } else {
                        qualityIndex++
                    }
                }
                if (picture == null) return@renderDieCutFrames false
                budgetLeft -= picture.size
                val durationMs = (minOf(i + stride, animation.frameCount) - i) * frameMs
                frames.add(StickerWebp.Frame(picture, durationMs))
                true
            }
            if (fits && StickerWebp.animatedSizeBytes(frames) <= StickerWebp.ANIMATED_BUDGET_BYTES) {
                return StickerWebp.assembleAnimated(side, side, frames)
            }
        }
        return null
    }

    // ---------------------------------------------------------------------------------------
    // Illustrated character sticker: artwork on top, caption ribbon at the bottom + motion
    // ---------------------------------------------------------------------------------------

    private fun drawCharacterSticker(
        canvas: Canvas,
        size: Int,
        artwork: Drawable,
        text: String,
        style: NepaliStickerStyle,
        phase: Float,
        preset: StickerAnimationPreset?,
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

        val overlap = 26f
        val artTop = SAFE_MARGIN_PX - 4f
        val artSide = min(min(358f, ribbonTop + overlap - artTop), size - 2 * SAFE_MARGIN_PX).toInt()
        val artLeft = ((size - artSide) / 2f).toInt()
        val artCx = artLeft + artSide / 2f
        val artCy = artTop + artSide / 2f
        val artBottom = artTop + artSide

        val angle = 2.0 * PI * phase
        val s1 = sin(angle).toFloat()
        val c1 = cos(angle).toFloat()
        val s2 = sin(2.0 * angle).toFloat()

        // Compute character-matched animated transform
        var artDx = 0f
        var artDy = 0f
        var artScaleX = 1f
        var artScaleY = 1f
        var artRot = 0f
        var ribbonScale = 1f
        var ribbonRot = -2.5f

        when (preset) {
            StickerAnimationPreset.BOUNCE_CHEER -> {
                val hop = abs(s1)
                artDy = -hop * 22f
                artScaleX = 1f + (1f - hop) * 0.06f - hop * 0.04f
                artScaleY = 1f - (1f - hop) * 0.06f + hop * 0.07f
                artRot = s1 * 5f
                ribbonScale = 1f + hop * 0.045f
                ribbonRot = -2.5f - s1 * 2.5f
            }
            StickerAnimationPreset.NAMASTE_BOW -> {
                val bow = (1f - c1) * 0.5f
                artDy = bow * 10f
                artScaleX = 1f + bow * 0.03f
                artScaleY = 1f - bow * 0.04f
                artRot = s1 * 4f
                ribbonScale = 1f + bow * 0.03f
            }
            StickerAnimationPreset.SHOCK_SHAKE, StickerAnimationPreset.SLAM_SHAKE -> {
                artDx = s2 * 14f
                artDy = -abs(s1) * 10f
                artRot = s2 * 7.5f
                artScaleX = 1f + abs(s1) * 0.05f
                artScaleY = 1f + abs(s1) * 0.05f
                ribbonRot = -2.5f + s2 * 3f
            }
            StickerAnimationPreset.LAUGH_WIGGLE -> {
                artRot = s2 * 9f
                artDy = -abs(s2) * 16f
                artScaleX = 1f + abs(s1) * 0.06f
                artScaleY = 1f - abs(s1) * 0.04f
                ribbonRot = -2.5f - s2 * 3.5f
            }
            StickerAnimationPreset.SLEEPY_FLOAT -> {
                artScaleX = 1f + s1 * 0.04f
                artScaleY = 1f - s1 * 0.04f
                artDy = s1 * 8f
                artRot = c1 * 2.5f
            }
            StickerAnimationPreset.RUSH_DASH -> {
                val gallop = abs(s2)
                artDx = s1 * 18f
                artDy = -gallop * 14f
                artRot = 4f + s1 * 5f
                ribbonRot = -3.5f + s1 * 2f
            }
            StickerAnimationPreset.PEEK_SWAY -> {
                artDx = s1 * 16f
                artRot = s1 * 7f
                artDy = -abs(c1) * 6f
            }
            StickerAnimationPreset.STEAM_WARM, StickerAnimationPreset.WAVE_FLOAT -> {
                artDy = -s1 * 11f
                artRot = c1 * 3.5f
                artScaleX = 1f + s1 * 0.025f
                artScaleY = 1f + s1 * 0.025f
                ribbonScale = 1f + abs(s1) * 0.03f
            }
            StickerAnimationPreset.POP_ZOOM, StickerAnimationPreset.NEON_PULSE -> {
                val pulse = abs(s1)
                artScaleX = 0.96f + pulse * 0.10f
                artScaleY = 0.96f + pulse * 0.10f
                artRot = s1 * 4f
                ribbonScale = 1f + pulse * 0.05f
            }
            else -> Unit
        }

        // Draw animated VectorDrawable character
        canvas.save()
        canvas.translate(artDx, artDy)
        canvas.rotate(artRot, artCx, artCy)
        canvas.scale(artScaleX, artScaleY, artCx, artBottom)
        artwork.setBounds(artLeft, artTop.toInt(), artLeft + artSide, artTop.toInt() + artSide)
        artwork.draw(canvas)
        canvas.restore()

        // Draw animated floating mood particles around character when animating
        if (preset != null) {
            drawAnimatedCharacterParticles(canvas, size, preset, style, phase)
        }

        // Slightly tilted comic ribbon with the brand gradient and cartoon outline.
        canvas.save()
        canvas.rotate(ribbonRot, ribbon.centerX(), ribbon.centerY())
        canvas.scale(ribbonScale, ribbonScale, ribbon.centerX(), ribbon.centerY())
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
        drawOutlinedText(canvas, layout, textPaint, style.textArgb, textLeft, ribbon.top + padV)
        canvas.restore()
    }

    private fun drawAnimatedCharacterParticles(
        canvas: Canvas,
        size: Int,
        preset: StickerAnimationPreset,
        style: NepaliStickerStyle,
        phase: Float,
    ) {
        val angle = 2.0 * PI * phase
        val pulseA = 0.55f + 0.45f * sin(angle).toFloat()
        val pulseB = 0.55f + 0.45f * cos(angle).toFloat()
        val sparkleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.borderArgb }
        val sparkleOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            this.style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeJoin = Paint.Join.ROUND
        }

        when (preset) {
            StickerAnimationPreset.BOUNCE_CHEER, StickerAnimationPreset.POP_ZOOM, StickerAnimationPreset.NEON_PULSE -> {
                drawSparkle(canvas, 78f, 96f - pulseA * 14f, 12f + pulseA * 10f, sparkleFill, sparkleOutline)
                drawSparkle(canvas, size - 78f, 108f - pulseB * 14f, 10f + pulseB * 11f, sparkleFill, sparkleOutline)
                drawSparkle(canvas, size - 96f, 240f + pulseA * 10f, 8f + pulseB * 8f, sparkleFill, sparkleOutline)
            }
            StickerAnimationPreset.NAMASTE_BOW, StickerAnimationPreset.STEAM_WARM, StickerAnimationPreset.WAVE_FLOAT -> {
                val rise = phase * 38f
                drawSparkle(canvas, 84f, 140f - rise, 11f + pulseA * 7f, sparkleFill, sparkleOutline)
                drawSparkle(canvas, size - 84f, 165f - ((phase + 0.5f) % 1f) * 38f, 10f + pulseB * 8f, sparkleFill, sparkleOutline)
            }
            StickerAnimationPreset.SLEEPY_FLOAT -> {
                val zPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF90E0EF.toInt()
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 36f + pulseA * 8f
                    strokeWidth = 7f
                    strokeJoin = Paint.Join.ROUND
                }
                val rise = phase * 44f
                drawStrokedGlyph(canvas, "Z", size - 108f + sin(angle).toFloat() * 8f, 126f - rise, zPaint, OUTLINE_ARGB)
                zPaint.textSize = 26f + pulseB * 6f
                drawStrokedGlyph(canvas, "z", size - 74f - sin(angle).toFloat() * 6f, 92f - ((phase + 0.5f) % 1f) * 34f, zPaint, OUTLINE_ARGB)
            }
            StickerAnimationPreset.RUSH_DASH -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = style.borderArgb
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                }
                val shift = (phase * 36f) % 36f
                canvas.drawLine(46f - shift * 0.4f, 148f, 92f - shift * 0.4f, 148f, linePaint)
                canvas.drawLine(38f - shift * 0.5f, 194f, 88f - shift * 0.5f, 194f, linePaint)
                canvas.drawLine(50f - shift * 0.3f, 240f, 94f - shift * 0.3f, 240f, linePaint)
            }
            StickerAnimationPreset.SHOCK_SHAKE, StickerAnimationPreset.SLAM_SHAKE -> {
                val burstPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFFD166.toInt()
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 44f + pulseA * 10f
                    strokeWidth = 8f
                    strokeJoin = Paint.Join.ROUND
                }
                drawStrokedGlyph(canvas, "!", size - 90f, 114f - pulseA * 10f, burstPaint, OUTLINE_ARGB)
                drawSparkle(canvas, 82f, 112f + pulseB * 8f, 11f + pulseB * 8f, sparkleFill, sparkleOutline)
            }
            StickerAnimationPreset.LAUGH_WIGGLE -> {
                val tearFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }
                val spread = phase * 26f
                canvas.drawCircle(76f - spread * 0.5f, 138f - spread * 0.6f, 9f, tearFill)
                canvas.drawCircle(76f - spread * 0.5f, 138f - spread * 0.6f, 9f, sparkleOutline)
                canvas.drawCircle(size - 76f + spread * 0.5f, 138f - spread * 0.6f, 9f, tearFill)
                canvas.drawCircle(size - 76f + spread * 0.5f, 138f - spread * 0.6f, 9f, sparkleOutline)
            }
            StickerAnimationPreset.PEEK_SWAY -> {
                val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = style.borderArgb
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 44f + pulseA * 8f
                    strokeWidth = 8f
                    strokeJoin = Paint.Join.ROUND
                }
                drawStrokedGlyph(canvas, "?", size - 96f, 112f - pulseA * 12f, qPaint, OUTLINE_ARGB)
            }
            else -> Unit
        }
    }

    // ---------------------------------------------------------------------------------------
    // Artistic Devanagari text-only sticker (100% transparent, sculpted calligraphy/brush/poster)
    // ---------------------------------------------------------------------------------------

    private fun drawArtTextSticker(
        canvas: Canvas,
        size: Int,
        sticker: NepaliArtTextSticker,
        text: String,
        typeface: Typeface,
        phase: Float,
        animate: Boolean,
    ) {
        val pal = sticker.palette
        val maxTextWidth = (size - 2 * SAFE_MARGIN_PX - 44f).toInt()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = NepaliArtTextStickers.displayTextSizePx(text)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        var layout = buildArtStaticLayout(text, textPaint, maxTextWidth)
        val maxTextHeight = size - 2 * SAFE_MARGIN_PX - 110f
        while ((layout.height > maxTextHeight || layout.lineCount > 2) && textPaint.textSize > 48f) {
            textPaint.textSize -= 6f
            layout = buildArtStaticLayout(text, textPaint, maxTextWidth)
        }

        val textWidth = maxLineWidth(layout)
        val textHeight = layout.height.toFloat()
        val cx = size / 2f
        val cy = size / 2f
        val textLeft = cx - maxTextWidth / 2f
        val textTop = cy - textHeight / 2f

        val angle = 2.0 * PI * phase
        val s1 = if (animate) sin(angle).toFloat() else 0f
        val c1 = if (animate) cos(angle).toFloat() else 1f
        val s2 = if (animate) sin(2.0 * angle).toFloat() else 0f

        var dx = 0f
        var dy = 0f
        var scaleX = 1f
        var scaleY = 1f
        var rot = sticker.tiltDeg

        if (animate) {
            when (sticker.animation) {
                StickerAnimationPreset.BOUNCE_CHEER, StickerAnimationPreset.POP_ZOOM -> {
                    val hop = abs(s1)
                    dy = -hop * 18f
                    scaleX = 0.94f + hop * 0.13f
                    scaleY = 0.94f + hop * 0.13f
                    rot = sticker.tiltDeg + s1 * 4f
                }
                StickerAnimationPreset.SLAM_SHAKE, StickerAnimationPreset.SHOCK_SHAKE -> {
                    dx = s2 * 13f
                    dy = -abs(s1) * 10f
                    rot = sticker.tiltDeg + s2 * 6.5f
                    scaleX = 1f + abs(s1) * 0.06f
                    scaleY = 1f + abs(s1) * 0.06f
                }
                StickerAnimationPreset.LAUGH_WIGGLE -> {
                    rot = sticker.tiltDeg + s2 * 8f
                    dy = -abs(s2) * 14f
                    scaleX = 1f + abs(s1) * 0.05f
                    scaleY = 1f - abs(s1) * 0.04f
                }
                StickerAnimationPreset.NEON_PULSE -> {
                    val pulse = 0.5f + 0.5f * s1
                    scaleX = 0.96f + pulse * 0.09f
                    scaleY = 0.96f + pulse * 0.09f
                    rot = sticker.tiltDeg + c1 * 2.5f
                }
                StickerAnimationPreset.RUSH_DASH -> {
                    dx = s1 * 18f
                    dy = -abs(s2) * 10f
                    rot = sticker.tiltDeg - 2f + s1 * 4f
                }
                StickerAnimationPreset.SLEEPY_FLOAT -> {
                    dy = s1 * 12f
                    scaleX = 1f + s1 * 0.03f
                    scaleY = 1f - s1 * 0.03f
                    rot = sticker.tiltDeg + c1 * 2f
                }
                StickerAnimationPreset.PEEK_SWAY -> {
                    dx = s1 * 14f
                    rot = sticker.tiltDeg + s1 * 6f
                }
                StickerAnimationPreset.NAMASTE_BOW, StickerAnimationPreset.STEAM_WARM, StickerAnimationPreset.WAVE_FLOAT -> {
                    dy = -s1 * 12f
                    rot = sticker.tiltDeg + c1 * 3.5f
                    scaleX = 1f + abs(s1) * 0.04f
                    scaleY = 1f + abs(s1) * 0.04f
                }
                else -> {
                    dy = -s1 * 10f
                    rot = sticker.tiltDeg + c1 * 3f
                }
            }
        }

        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(rot, cx, cy)
        canvas.scale(scaleX, scaleY, cx, cy)

        // 1. Design-specific background decorative art accent (NO plain card box!)
        val accentHalfW = min(size * 0.42f, max(120f, textWidth * 0.54f))
        val accentHalfH = textHeight * 0.54f
        drawArtTextDesignBackdrop(
            canvas = canvas,
            design = sticker.design,
            pal = pal,
            cx = cx,
            cy = cy,
            halfW = accentHalfW,
            halfH = accentHalfH,
            phase = phase,
            animate = animate,
        )

        // 2. Tight, proportional 3D extrusion layers (keeps shadows hugging Devanagari glyphs)
        val metrics = NepaliArtTextStickers.extrusionMetrics(sticker.design, textPaint.textSize)
        val strokeW = metrics.strokeWidth
        textPaint.shader = null
        textPaint.maskFilter = null
        textPaint.strokeWidth = strokeW
        textPaint.style = Paint.Style.FILL_AND_STROKE
        textPaint.color = pal.extrusionArgb
        for (step in metrics.depth downTo 1) {
            canvas.save()
            canvas.translate(textLeft + step * metrics.stepX, textTop + step * metrics.stepY)
            layout.draw(canvas)
            canvas.restore()
        }

        // 3. Optional luminous neon aura behind letters
        if (sticker.design == ArtisticTextDesign.NEON_VIBE) {
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = strokeW * 1.75f
            textPaint.color = pal.accentArgb
            textPaint.alpha = if (animate) (170 + (75 * abs(s1)).toInt()).coerceAtMost(245) else 210
            canvas.save()
            canvas.translate(textLeft, textTop)
            layout.draw(canvas)
            canvas.restore()
            textPaint.alpha = 255
        }

        // 4. Crisp bold dark ink outline around every Devanagari glyph
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeWidth = strokeW
        textPaint.color = pal.outlineArgb
        textPaint.shader = null
        canvas.save()
        canvas.translate(textLeft, textTop)
        layout.draw(canvas)

        // 5. Vibrant vertical gradient fill INSIDE the Devanagari glyphs
        textPaint.style = Paint.Style.FILL
        textPaint.shader = LinearGradient(
            0f, 0f, 0f, textHeight.coerceAtLeast(1f),
            pal.fillTopArgb, pal.fillBottomArgb,
            Shader.TileMode.CLAMP,
        )
        layout.draw(canvas)
        textPaint.shader = null
        canvas.restore()

        // 6. Foreground animated decorative accents (sparkles, swashes, comic rays, hearts)
        drawArtTextDesignForeground(
            canvas = canvas,
            design = sticker.design,
            pal = pal,
            cx = cx,
            cy = cy,
            halfW = accentHalfW,
            halfH = accentHalfH,
            phase = phase,
            animate = animate,
        )

        canvas.restore()
    }

    private fun drawArtTextDesignBackdrop(
        canvas: Canvas,
        design: ArtisticTextDesign,
        pal: ArtisticTextPalette,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        phase: Float,
        animate: Boolean,
    ) {
        val pulse = if (animate) sin(2.0 * PI * phase).toFloat() else 0f
        when (design) {
            ArtisticTextDesign.BRUSH_SLASH -> {
                // Organic curved marker brush stroke behind the hand-lettered text
                val brushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.accentArgb
                    alpha = 185
                    style = Paint.Style.FILL
                }
                val slash = Path().apply {
                    val left = cx - halfW - 18f
                    val right = cx + halfW + 18f
                    val top = cy - halfH * 0.48f
                    val bot = cy + halfH * 0.56f
                    moveTo(left, top + 16f)
                    quadTo(cx, top - 16f + pulse * 6f, right, top + 4f)
                    lineTo(right - 12f, bot - 8f)
                    quadTo(cx, bot + 18f - pulse * 6f, left + 10f, bot + 4f)
                    close()
                }
                canvas.drawPath(slash, brushPaint)
                val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.outlineArgb
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(slash, outline)
            }
            ArtisticTextDesign.COMIC_SLAM -> {
                // Dynamic radial comic impact lines radiating behind the word
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.accentArgb
                    style = Paint.Style.STROKE
                    strokeWidth = 8f
                    strokeCap = Paint.Cap.ROUND
                }
                val rayOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.outlineArgb
                    style = Paint.Style.STROKE
                    strokeWidth = 14f
                    strokeCap = Paint.Cap.ROUND
                }
                val rays = 8
                for (i in 0 until rays) {
                    val a = (i * 360.0 / rays + 22.0) * PI / 180.0
                    val rIn = max(halfW, halfH) * 0.78f
                    val rOut = rIn + 26f + abs(pulse) * 14f
                    val x1 = cx + cos(a).toFloat() * rIn
                    val y1 = cy + sin(a).toFloat() * rIn * 0.72f
                    val x2 = cx + cos(a).toFloat() * rOut
                    val y2 = cy + sin(a).toFloat() * rOut * 0.72f
                    canvas.drawLine(x1, y1, x2, y2, rayOutline)
                    canvas.drawLine(x1, y1, x2, y2, rayPaint)
                }
            }
            else -> Unit
        }
    }

    private fun drawArtTextDesignForeground(
        canvas: Canvas,
        design: ArtisticTextDesign,
        pal: ArtisticTextPalette,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        phase: Float,
        animate: Boolean,
    ) {
        val angle = 2.0 * PI * phase
        val p1 = if (animate) 0.55f + 0.45f * sin(angle).toFloat() else 0.9f
        val p2 = if (animate) 0.55f + 0.45f * cos(angle).toFloat() else 0.85f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.accentArgb }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.outlineArgb
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeJoin = Paint.Join.ROUND
        }

        when (design) {
            ArtisticTextDesign.FESTIVAL_SWASH -> {
                // Calligraphic tapered ribbon swash underline + golden sparkles
                val y = cy + halfH + 14f
                val swash = Path().apply {
                    moveTo(cx - halfW * 0.82f, y + 6f)
                    quadTo(cx, y - 12f, cx + halfW * 0.86f, y + 2f)
                    quadTo(cx, y + 10f, cx - halfW * 0.82f, y + 6f)
                    close()
                }
                canvas.drawPath(swash, fill)
                canvas.drawPath(swash, outline)
                drawSparkle(canvas, cx + halfW * 0.78f, cy - halfH - 8f, 12f + p1 * 10f, fill, outline)
                drawSparkle(canvas, cx - halfW * 0.76f, cy - halfH + 4f, 9f + p2 * 8f, fill, outline)
            }
            ArtisticTextDesign.ROYAL_SEAL -> {
                // Ornamental twin lines + center diamond with clean vertical clearance above and below
                val topY = cy - halfH - 22f
                val botY = cy + halfH + 24f
                val lineFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.accentArgb
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                }
                val lineOut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.outlineArgb
                    strokeWidth = 13f
                    strokeCap = Paint.Cap.ROUND
                }
                val span = halfW * 0.65f
                canvas.drawLine(cx - span, topY, cx + span, topY, lineOut)
                canvas.drawLine(cx - span, topY, cx + span, topY, lineFill)
                canvas.drawLine(cx - span, botY, cx + span, botY, lineOut)
                canvas.drawLine(cx - span, botY, cx + span, botY, lineFill)
                drawSparkle(canvas, cx, topY, 13f + p1 * 7f, fill, outline)
                drawSparkle(canvas, cx, botY, 13f + p2 * 7f, fill, outline)
            }
            ArtisticTextDesign.POP_3D, ArtisticTextDesign.NEON_VIBE -> {
                drawSparkle(canvas, cx + halfW * 0.84f, cy - halfH - 4f, 14f + p1 * 11f, fill, outline)
                drawSparkle(canvas, cx - halfW * 0.82f, cy + halfH + 4f, 11f + p2 * 10f, fill, outline)
                drawSparkle(canvas, cx - halfW * 0.72f, cy - halfH - 12f, 8f + p2 * 7f, fill, outline)
            }
            ArtisticTextDesign.BRUSH_SLASH -> {
                drawSparkle(canvas, cx + halfW * 0.80f, cy - halfH - 6f, 11f + p1 * 9f, fill, outline)
                canvas.drawCircle(cx - halfW * 0.82f, cy + halfH * 0.65f, 8f + p2 * 4f, fill)
                canvas.drawCircle(cx - halfW * 0.82f, cy + halfH * 0.65f, 8f + p2 * 4f, outline)
            }
            ArtisticTextDesign.COMIC_SLAM -> {
                drawSparkle(canvas, cx + halfW * 0.85f, cy - halfH - 6f, 13f + p1 * 9f, fill, outline)
            }
        }
    }

    // ---------------------------------------------------------------------------------------
    // Custom text sticker: comic speech bubble with sparkles (static PNG or animated GIF)
    // ---------------------------------------------------------------------------------------

    private fun drawSpeechBubbleSticker(
        canvas: Canvas,
        size: Int,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        phase: Float,
        animate: Boolean,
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
        val subHeight = if (cleanSubtitle.isNotEmpty()) 36f else 0f

        val padH = 44f
        val padV = 34f
        val tailHeight = 56f
        val bubbleWidth = min(size - 2 * SAFE_MARGIN_PX - 12f, max(280f, maxLineWidth(layout) + 2 * padH))
        val bubbleHeight = min(size - 2 * SAFE_MARGIN_PX - tailHeight - 16f, max(168f, layout.height + subHeight + 2 * padV))
        val totalHeight = bubbleHeight + tailHeight
        val bubbleTop = (size - totalHeight) / 2f
        val bubble = RectF(
            (size - bubbleWidth) / 2f,
            bubbleTop,
            (size + bubbleWidth) / 2f,
            bubbleTop + bubbleHeight,
        )

        val angle = 2.0 * PI * phase
        val hop = if (animate) abs(sin(angle).toFloat()) else 0f
        val pulse = if (animate) 0.55f + 0.45f * sin(angle).toFloat() else 1f

        canvas.save()
        if (animate) {
            canvas.translate(0f, -hop * 14f)
            val s = 0.96f + hop * 0.08f
            canvas.scale(s, s, size / 2f, size / 2f)
            canvas.rotate(sin(angle).toFloat() * 3f, size / 2f, size / 2f)
        }

        val radius = min(bubbleHeight * 0.34f, 64f)
        val body = Path().apply { addRoundRect(bubble, radius, radius, Path.Direction.CW) }
        val tailBaseX = bubble.left + bubbleWidth * 0.34f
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

        val sparkleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.borderArgb }
        val sparkleOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = OUTLINE_ARGB
            this.style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeJoin = Paint.Join.ROUND
        }
        drawSparkle(canvas, bubble.right - 6f, bubble.top + 4f, 16f + pulse * 8f, sparkleFill, sparkleOutline)
        drawSparkle(canvas, bubble.right + 4f, bubble.top + 52f, 9f + (1.4f - pulse) * 6f, sparkleFill, sparkleOutline)
        drawSparkle(canvas, bubble.left + 10f, bubble.top + 2f, 10f + pulse * 6f, sparkleFill, sparkleOutline)

        drawOutlinedText(canvas, layout, textPaint, style.textArgb, (size - maxTextWidth) / 2f, bubble.top + padV)
        if (cleanSubtitle.isNotEmpty()) {
            canvas.drawText(cleanSubtitle, size / 2f, bubble.top + padV + layout.height + 28f, subPaint)
        }
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------
    // Shared drawing & file-IO helpers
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

    private fun drawOutlinedText(
        canvas: Canvas,
        layout: StaticLayout,
        paint: TextPaint,
        fillColor: Int,
        left: Float,
        top: Float,
    ) {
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

    private fun drawStrokedGlyph(
        canvas: Canvas,
        glyph: String,
        x: Float,
        y: Float,
        paint: TextPaint,
        strokeColor: Int,
    ) {
        val fillColor = paint.color
        paint.style = Paint.Style.STROKE
        paint.color = strokeColor
        canvas.drawText(glyph, x, y, paint)
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        canvas.drawText(glyph, x, y, paint)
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
     * Viber-style die-cut: dilates the content silhouette into a crisp white border, optionally
     * adds a soft blurred drop shadow underneath (for PNGs), and draws the original content on top.
     */
    private fun applyDieCut(
        content: Bitmap,
        dieCutRadius: Float,
        dieCutSteps: Int,
        withShadow: Boolean,
    ): Bitmap {
        val size = content.width
        val mask = content.extractAlpha()
        val silhouette = Bitmap.createBitmap(size, content.height, Bitmap.Config.ARGB_8888)
        val silhouetteCanvas = Canvas(silhouette)
        val white = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
        silhouetteCanvas.drawBitmap(mask, 0f, 0f, white)
        for (ring in 1..2) {
            val r = dieCutRadius * ring / 2f
            val steps = if (ring == 1) dieCutSteps / 2 else dieCutSteps
            for (i in 0 until steps) {
                val angle = 2.0 * PI * i / steps
                silhouetteCanvas.drawBitmap(mask, (cos(angle) * r).toFloat(), (sin(angle) * r).toFloat(), white)
            }
        }
        mask.recycle()

        val out = Bitmap.createBitmap(size, content.height, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        if (withShadow) {
            val blur = Paint().apply { maskFilter = BlurMaskFilter(SHADOW_BLUR_PX, BlurMaskFilter.Blur.NORMAL) }
            val offset = IntArray(2)
            val shadow = silhouette.extractAlpha(blur, offset)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = SHADOW_ARGB }
            outCanvas.drawBitmap(shadow, offset[0].toFloat(), offset[1] + SHADOW_OFFSET_Y_PX, shadowPaint)
            shadow.recycle()
        }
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

    private fun buildArtStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.14f)
            .setIncludePad(true)
            .build()
    }

    private fun ensureCacheDir(context: Context): File? {
        val dir = File(context.cacheDir, NepaliStickerPacks.STICKER_CACHE_SUBDIR)
        if (!dir.exists() && !dir.mkdirs()) return null
        return dir
    }

    private fun writePngAtomically(dir: File, outFile: File, bitmap: Bitmap): Boolean =
        writeAtomically(dir, outFile) { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }

    private fun writeGifAtomically(
        dir: File,
        outFile: File,
        frames: List<AnimatedGifEncoder.GifFrame>,
    ): Boolean = writeAtomically(dir, outFile) { stream -> AnimatedGifEncoder.encode(frames, stream, loopCount = 0) }

    private fun writeBytesAtomically(dir: File, outFile: File, bytes: ByteArray): Boolean =
        writeAtomically(dir, outFile) { stream ->
            stream.write(bytes)
            true
        }

    /**
     * Writes [outFile] through a temporary file and renames it into place. Every call gets its own
     * temporary file, so two quick taps on the same sticker never truncate each other's file, and
     * [outFile] is always either the previous complete file or the new complete file.
     */
    private fun writeAtomically(dir: File, outFile: File, write: (FileOutputStream) -> Boolean): Boolean {
        val tempFile = File.createTempFile(outFile.name, TEMP_FILE_SUFFIX, dir)
        return try {
            val written = FileOutputStream(tempFile).use { stream ->
                write(stream).also { ok -> if (ok) stream.flush() }
            }
            // A rename replaces an existing file in one step on Android, so there is no delete first.
            if (written && !tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
            }
            written
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /** A lossy WebP of [bitmap] at [quality] (0 to 100), or `null` when Android cannot encode it. */
    @Suppress("DEPRECATION")
    private fun compressWebp(bitmap: Bitmap, quality: Int): ByteArray? {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            // Before Android 11 there is only WEBP, which is lossy below quality 100.
            Bitmap.CompressFormat.WEBP
        }
        val out = ByteArrayOutputStream(64 * 1024)
        return if (bitmap.compress(format, quality, out)) out.toByteArray() else null
    }

    private fun toFileProviderUri(context: Context, outFile: File): Uri {
        val authority = "${context.packageName}.provider.file"
        return FileProvider.getUriForFile(context, authority, outFile)
    }

    private fun pruneCache(dir: File) {
        dir.listFiles { file -> file.isFile && NepaliStickerPacks.isStaleCacheFile(file.name) }
            ?.forEach { stale -> runCatching { stale.delete() } }
        // A temporary file outlives its write only when the process died during that write.
        val tempCutoff = System.currentTimeMillis() - STALE_TEMP_FILE_AGE_MS
        dir.listFiles { file ->
            file.isFile && file.name.endsWith(TEMP_FILE_SUFFIX) && file.lastModified() < tempCutoff
        }?.forEach { stale -> runCatching { stale.delete() } }
        val cached = dir.listFiles { file ->
            file.isFile && (file.name.endsWith(".png") || file.name.endsWith(".gif") || file.name.endsWith(".webp"))
        }?.sortedBy { it.lastModified() } ?: return
        val toRemove = NepaliStickerPacks.selectFilesToPrune(cached.map { it.name })
        for (name in toRemove) {
            runCatching { File(dir, name).delete() }
        }
    }
}
