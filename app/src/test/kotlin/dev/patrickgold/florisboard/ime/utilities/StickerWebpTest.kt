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
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StickerWebpTest {

    private fun le32(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte(),
    )

    private fun le24At(bytes: ByteArray, at: Int): Int {
        return (bytes[at].toInt() and 0xFF) or
            ((bytes[at + 1].toInt() and 0xFF) shl 8) or
            ((bytes[at + 2].toInt() and 0xFF) shl 16)
    }

    private fun le32At(bytes: ByteArray, at: Int): Int {
        return le24At(bytes, at) or ((bytes[at + 3].toInt() and 0xFF) shl 24)
    }

    private fun ascii(bytes: ByteArray, at: Int): String = String(bytes, at, 4, Charsets.US_ASCII)

    /** One RIFF chunk with its padding byte, as the WebP container specification lays it out. */
    private fun chunk(name: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(name.toByteArray(Charsets.US_ASCII))
        out.write(le32(payload.size))
        out.write(payload)
        if (payload.size % 2 == 1) out.write(0)
        return out.toByteArray()
    }

    private fun riff(vararg chunks: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        body.write("WEBP".toByteArray(Charsets.US_ASCII))
        for (c in chunks) body.write(c)
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(le32(body.size()))
        out.write(body.toByteArray())
        return out.toByteArray()
    }

    private fun vp8xPayload(width: Int, height: Int, flags: Int): ByteArray {
        val w = width - 1
        val h = height - 1
        return byteArrayOf(
            flags.toByte(), 0, 0, 0,
            (w and 0xFF).toByte(), ((w ushr 8) and 0xFF).toByte(), ((w ushr 16) and 0xFF).toByte(),
            (h and 0xFF).toByte(), ((h ushr 8) and 0xFF).toByte(), ((h ushr 16) and 0xFF).toByte(),
        )
    }

    @Test
    fun frameDataKeepsOnlyPictureChunksPaddedToEvenLength() {
        val alph = chunk("ALPH", byteArrayOf(1, 2, 3))
        val vp8 = chunk("VP8 ", byteArrayOf(4, 5, 6, 7, 8))
        val still = riff(
            chunk("VP8X", vp8xPayload(512, 512, flags = 0x10)),
            alph,
            vp8,
            chunk("EXIF", byteArrayOf(9, 9)),
        )
        val data = assertNotNull(StickerWebp.frameData(still))
        assertContentEquals(alph + vp8, data)
        assertEquals(0, data.size % 2)
    }

    @Test
    fun frameDataAcceptsSimpleLossyAndLosslessStills() {
        val lossy = chunk("VP8 ", byteArrayOf(1, 2, 3, 4))
        assertContentEquals(lossy, StickerWebp.frameData(riff(lossy)))
        val lossless = chunk("VP8L", byteArrayOf(0x2F, 1, 2))
        assertContentEquals(lossless, StickerWebp.frameData(riff(lossless)))
    }

    @Test
    fun frameDataRejectsMalformedInput() {
        assertNull(StickerWebp.frameData(ByteArray(0)))
        assertNull(StickerWebp.frameData("RIFF0000WAVE".toByteArray(Charsets.US_ASCII)))
        // Alpha alone is not a picture.
        assertNull(StickerWebp.frameData(riff(chunk("ALPH", byteArrayOf(1, 2)))))
        // A chunk claiming more bytes than the file holds (24-byte file cut to 22).
        val truncated = riff(chunk("VP8 ", byteArrayOf(1, 2, 3, 4))).copyOf(22)
        assertNull(StickerWebp.frameData(truncated))
    }

    @Test
    fun assembleAnimatedWritesLoopingFullCanvasFrames() {
        val first = chunk("ALPH", byteArrayOf(1, 2, 3)) + chunk("VP8 ", byteArrayOf(4, 5))
        val second = chunk("VP8L", byteArrayOf(0x2F, 6, 7, 8))
        val frames = listOf(StickerWebp.Frame(first, 100), StickerWebp.Frame(second, 250))
        val webp = StickerWebp.assembleAnimated(512, 512, frames)

        assertEquals(StickerWebp.animatedSizeBytes(frames), webp.size)
        assertEquals("RIFF", ascii(webp, 0))
        assertEquals(webp.size - 8, le32At(webp, 4))
        assertEquals("WEBP", ascii(webp, 8))
        assertEquals("VP8X", ascii(webp, 12))
        assertEquals(10, le32At(webp, 16))
        assertEquals(0x12, webp[20].toInt() and 0xFF, "VP8X must flag animation and alpha")
        assertEquals(511, le24At(webp, 24))
        assertEquals(511, le24At(webp, 27))
        assertEquals("ANIM", ascii(webp, 30))
        assertEquals(6, le32At(webp, 34))
        assertEquals(0, le32At(webp, 38), "background must be transparent")
        assertEquals(0, (webp[42].toInt() and 0xFF) or ((webp[43].toInt() and 0xFF) shl 8), "must loop for ever")

        var pos = 44
        for (frame in frames) {
            assertEquals("ANMF", ascii(webp, pos))
            assertEquals(16 + frame.data.size, le32At(webp, pos + 4))
            assertEquals(0, le24At(webp, pos + 8))
            assertEquals(0, le24At(webp, pos + 11))
            assertEquals(511, le24At(webp, pos + 14))
            assertEquals(511, le24At(webp, pos + 17))
            assertEquals(frame.durationMs, le24At(webp, pos + 20))
            assertEquals(0x02, webp[pos + 23].toInt() and 0xFF, "frames must replace, not blend")
            assertContentEquals(frame.data, webp.copyOfRange(pos + 24, pos + 24 + frame.data.size))
            pos += 24 + frame.data.size
        }
        assertEquals(webp.size, pos)
        assertEquals(512 to 512, StickerWebp.canvasSize(webp))
    }

    @Test
    fun assembleAnimatedRejectsFramesWhatsAppWouldNotPlay() {
        val data = chunk("VP8 ", byteArrayOf(1, 2))
        assertFailsWith<IllegalArgumentException> { StickerWebp.assembleAnimated(512, 512, emptyList()) }
        assertFailsWith<IllegalArgumentException> {
            StickerWebp.assembleAnimated(512, 512, listOf(StickerWebp.Frame(data, StickerWebp.MIN_FRAME_MS - 1)))
        }
        assertFailsWith<IllegalArgumentException> {
            StickerWebp.assembleAnimated(512, 512, List(11) { StickerWebp.Frame(data, 1_000) })
        }
        assertFailsWith<IllegalArgumentException> {
            StickerWebp.assembleAnimated(512, 512, listOf(StickerWebp.Frame(byteArrayOf(1, 2, 3), 100)))
        }
    }

    @Test
    fun pictureBudgetKeepsEveryAnimationWithinWhatsAppLimit() {
        for (count in 1..60) {
            val budget = StickerWebp.pictureBudgetBytes(count)
            // The renderer splits the budget unevenly between frames, so only the total matters.
            val evenBudget = budget - budget % 2
            val sizes = IntArray(count) { 2 }
            sizes[0] = evenBudget - 2 * (count - 1)
            val frames = sizes.map { StickerWebp.Frame(ByteArray(it), 100) }
            val total = StickerWebp.animatedSizeBytes(frames)
            assertTrue(total <= StickerWebp.ANIMATED_BUDGET_BYTES, "$count frames using the whole budget must fit")
            assertTrue(total > StickerWebp.ANIMATED_BUDGET_BYTES - 2, "$count frames must get the whole budget")
        }
        assertTrue(StickerWebp.ANIMATED_BUDGET_BYTES < StickerWebp.MAX_ANIMATED_BYTES)
        assertTrue(StickerWebp.STILL_BUDGET_BYTES < StickerWebp.MAX_STILL_BYTES)
        assertFailsWith<IllegalArgumentException> { StickerWebp.pictureBudgetBytes(0) }
    }

    @Test
    fun canvasSizeReadsStillLayouts() {
        val extended = riff(chunk("VP8X", vp8xPayload(512, 512, flags = 0x10)), chunk("VP8 ", ByteArray(10)))
        assertEquals(512 to 512, StickerWebp.canvasSize(extended))

        // Simple lossy: 3-byte frame tag, start code, then 14-bit width and height.
        val lossyPayload = byteArrayOf(0, 0, 0, 0x9D.toByte(), 0x01, 0x2A, 0x00, 0x02, 0x00, 0x02)
        assertEquals(512 to 512, StickerWebp.canvasSize(riff(chunk("VP8 ", lossyPayload))))

        // Lossless: signature byte, then 14-bit width-1 and height-1.
        val bits = 511 or (511 shl 14)
        val losslessPayload = byteArrayOf(0x2F) + le32(bits) + byteArrayOf(0, 0, 0, 0, 0)
        assertEquals(512 to 512, StickerWebp.canvasSize(riff(chunk("VP8L", losslessPayload))))

        assertNull(StickerWebp.canvasSize(ByteArray(40)))
    }
}
