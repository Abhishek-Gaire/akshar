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

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin WebP container helpers for real WhatsApp stickers sent from the keyboard.
 *
 * WhatsApp only posts a picture handed over by a keyboard as a sticker when it arrives under its
 * own `image/webp.wasticker` type and keeps to WhatsApp's sticker rules: an exactly 512 x 512 WebP
 * of at most 100 KB (still) or 500 KB (animated), every frame shown for at least 8 ms and the whole
 * loop no longer than 10 s. Otherwise WhatsApp refuses the file or shows it frozen on its first frame.
 *
 * Android can encode one bitmap as a still WebP but has no animated WebP encoder, so each animation
 * frame is encoded on its own and [assembleAnimated] wraps the frames' picture chunks (`ALPH` plus
 * `VP8 `, or `VP8L`) into an endlessly looping animated WebP (`VP8X`, `ANIM`, `ANMF`), following the
 * WebP container specification. Nothing here touches the Android framework, so the byte layout is
 * covered by plain JVM unit tests.
 */
object StickerWebp {
    /** Edge of the square canvas WhatsApp requires, in pixels. */
    const val SIDE = 512

    /** WhatsApp's size limit for a still sticker. */
    const val MAX_STILL_BYTES = 100 * 1024

    /** WhatsApp's size limit for an animated sticker. */
    const val MAX_ANIMATED_BYTES = 500_000

    /** Room kept under each limit, because WhatsApp adds its own metadata to the file it sends. */
    const val HEADROOM_BYTES = 4_000

    /** Largest still sticker this keyboard sends. */
    const val STILL_BUDGET_BYTES = MAX_STILL_BYTES - HEADROOM_BYTES

    /** Largest animated sticker this keyboard sends. */
    const val ANIMATED_BUDGET_BYTES = MAX_ANIMATED_BYTES - HEADROOM_BYTES

    /** Shortest frame WhatsApp plays. */
    const val MIN_FRAME_MS = 8

    /** Longest loop WhatsApp plays. */
    const val MAX_LOOP_MS = 10_000

    /** Bytes an `ANMF` chunk adds around one frame's picture chunks (chunk header plus frame header). */
    const val ANMF_OVERHEAD_BYTES = 24

    private const val CHUNK_HEADER_BYTES = 8
    private const val RIFF_HEADER_BYTES = 12
    private const val VP8X_CHUNK_BYTES = 18
    private const val ANIM_CHUNK_BYTES = 14
    private const val VP8X_PAYLOAD_BYTES = 10
    private const val ANIM_PAYLOAD_BYTES = 6
    private const val ANMF_HEADER_BYTES = 16
    private const val MAX_24_BIT = 0xFFFFFF

    private const val VP8X_FLAG_ANIMATION = 0x02
    private const val VP8X_FLAG_ALPHA = 0x10

    /** `ANMF` flags: do not blend with the previous frame (bit 1 set), do not dispose (bit 0 clear). */
    private const val ANMF_FLAGS_REPLACE = 0x02

    private val PICTURE_CHUNKS = setOf("ALPH", "VP8 ", "VP8L")
    private val BITSTREAM_CHUNKS = setOf("VP8 ", "VP8L")

    /** One animation frame: the picture chunks of a still WebP and how long it stays on screen. */
    class Frame(val data: ByteArray, val durationMs: Int)

    /**
     * Picture-chunk bytes that all [frameCount] frames of an animation may use together and still
     * stay within [ANIMATED_BUDGET_BYTES] once [assembleAnimated] has added its container and the
     * `ANMF` header of every frame.
     */
    fun pictureBudgetBytes(frameCount: Int): Int {
        require(frameCount > 0) { "frameCount must be positive" }
        val containerBytes = RIFF_HEADER_BYTES + VP8X_CHUNK_BYTES + ANIM_CHUNK_BYTES
        return ANIMATED_BUDGET_BYTES - containerBytes - frameCount * ANMF_OVERHEAD_BYTES
    }

    /**
     * The picture chunks (`ALPH`, `VP8 `, `VP8L`) of a still WebP such as Android's `Bitmap.compress`
     * writes, each padded to an even length, ready to sit inside an `ANMF` chunk. Returns `null` when
     * [still] is not a well-formed WebP with a picture bitstream.
     */
    fun frameData(still: ByteArray): ByteArray? {
        if (!isWebp(still)) return null
        val out = ByteArrayOutputStream(still.size)
        var hasBitstream = false
        var pos = RIFF_HEADER_BYTES
        while (pos + CHUNK_HEADER_BYTES <= still.size) {
            val name = fourCc(still, pos)
            val length = readLe32(still, pos + 4).toLong() and 0xFFFFFFFFL
            val payloadStart = pos + CHUNK_HEADER_BYTES
            if (payloadStart + length > still.size) return null
            val payloadLength = length.toInt()
            if (name in PICTURE_CHUNKS) {
                out.write(still, pos, CHUNK_HEADER_BYTES + payloadLength)
                if (payloadLength % 2 == 1) out.write(0)
                if (name in BITSTREAM_CHUNKS) hasBitstream = true
            }
            pos = payloadStart + payloadLength + payloadLength % 2
        }
        return if (hasBitstream) out.toByteArray() else null
    }

    /** Total size of the file [assembleAnimated] writes for [frames]. */
    fun animatedSizeBytes(frames: List<Frame>): Int {
        return RIFF_HEADER_BYTES + VP8X_CHUNK_BYTES + ANIM_CHUNK_BYTES +
            frames.sumOf { ANMF_OVERHEAD_BYTES + it.data.size }
    }

    /**
     * An endlessly looping animated WebP of [frames] on a transparent [width] x [height] canvas.
     * Every frame covers the whole canvas and replaces the one before it.
     */
    fun assembleAnimated(width: Int, height: Int, frames: List<Frame>): ByteArray {
        require(width in 1..MAX_24_BIT + 1 && height in 1..MAX_24_BIT + 1) { "invalid canvas size" }
        require(frames.isNotEmpty()) { "an animation needs at least one frame" }
        require(frames.all { it.durationMs in MIN_FRAME_MS..MAX_24_BIT }) { "frame duration out of range" }
        require(frames.sumOf { it.durationMs } <= MAX_LOOP_MS) { "loop longer than $MAX_LOOP_MS ms" }
        require(frames.all { it.data.isNotEmpty() && it.data.size % 2 == 0 }) {
            "frame data must be even-padded picture chunks"
        }
        val total = animatedSizeBytes(frames)
        val out = ByteArrayOutputStream(total)
        writeAscii(out, "RIFF")
        writeLe32(out, total - CHUNK_HEADER_BYTES)
        writeAscii(out, "WEBP")

        writeAscii(out, "VP8X")
        writeLe32(out, VP8X_PAYLOAD_BYTES)
        out.write(VP8X_FLAG_ANIMATION or VP8X_FLAG_ALPHA)
        writeLe24(out, 0)
        writeLe24(out, width - 1)
        writeLe24(out, height - 1)

        writeAscii(out, "ANIM")
        writeLe32(out, ANIM_PAYLOAD_BYTES)
        writeLe32(out, 0) // Transparent background colour.
        writeLe16(out, 0) // Loop for ever.

        for (frame in frames) {
            writeAscii(out, "ANMF")
            writeLe32(out, ANMF_HEADER_BYTES + frame.data.size)
            writeLe24(out, 0) // X offset / 2
            writeLe24(out, 0) // Y offset / 2
            writeLe24(out, width - 1)
            writeLe24(out, height - 1)
            writeLe24(out, frame.durationMs)
            out.write(ANMF_FLAGS_REPLACE)
            out.write(frame.data, 0, frame.data.size)
        }
        return out.toByteArray()
    }

    /**
     * Canvas size of a still or animated WebP in any of the three layouts (`VP8 `, `VP8L`, `VP8X`),
     * or `null` when [webp] is not a WebP this can read.
     */
    fun canvasSize(webp: ByteArray): Pair<Int, Int>? {
        if (!isWebp(webp) || webp.size < 30) return null
        return when (fourCc(webp, RIFF_HEADER_BYTES)) {
            "VP8X" -> (readLe24(webp, 24) + 1) to (readLe24(webp, 27) + 1)
            "VP8 " -> (readLe16(webp, 26) and 0x3FFF) to (readLe16(webp, 28) and 0x3FFF)
            "VP8L" -> {
                val bits = readLe32(webp, 21)
                ((bits and 0x3FFF) + 1) to (((bits ushr 14) and 0x3FFF) + 1)
            }
            else -> null
        }
    }

    private fun isWebp(bytes: ByteArray): Boolean {
        return bytes.size >= RIFF_HEADER_BYTES && fourCc(bytes, 0) == "RIFF" && fourCc(bytes, 8) == "WEBP"
    }

    private fun fourCc(bytes: ByteArray, at: Int): String = String(bytes, at, 4, Charsets.US_ASCII)

    private fun readLe16(bytes: ByteArray, at: Int): Int {
        return (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)
    }

    private fun readLe24(bytes: ByteArray, at: Int): Int {
        return readLe16(bytes, at) or ((bytes[at + 2].toInt() and 0xFF) shl 16)
    }

    private fun readLe32(bytes: ByteArray, at: Int): Int {
        return readLe24(bytes, at) or ((bytes[at + 3].toInt() and 0xFF) shl 24)
    }

    private fun writeAscii(out: ByteArrayOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        out.write(bytes, 0, bytes.size)
    }

    private fun writeLe16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeLe24(out: ByteArrayOutputStream, value: Int) {
        writeLe16(out, value)
        out.write((value ushr 16) and 0xFF)
    }

    private fun writeLe32(out: ByteArrayOutputStream, value: Int) {
        writeLe24(out, value)
        out.write((value ushr 24) and 0xFF)
    }
}
