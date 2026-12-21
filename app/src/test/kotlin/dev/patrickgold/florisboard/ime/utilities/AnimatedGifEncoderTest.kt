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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimatedGifEncoderTest {

    @Test
    fun rejectsEmptyOrMismatchedFrames() {
        val out = ByteArrayOutputStream()
        assertFalse(AnimatedGifEncoder.encode(emptyList(), out))
        assertFalse(
            AnimatedGifEncoder.encode(
                listOf(AnimatedGifEncoder.GifFrame(0, 10, IntArray(0))),
                out,
            ),
        )
        assertFalse(
            AnimatedGifEncoder.encode(
                listOf(
                    AnimatedGifEncoder.GifFrame(8, 8, IntArray(64)),
                    AnimatedGifEncoder.GifFrame(10, 8, IntArray(80)),
                ),
                out,
            ),
        )
    }

    @Test
    fun encodesValidLoopingTransparentMultiFrameGif89aAndRoundTripsLzw() {
        val w = 24
        val h = 24
        val frames = (0 until 4).map { f ->
            val pixels = IntArray(w * h) { 0x00000000 } // transparent background
            val offset = f * 2
            for (y in 4 until 16) {
                for (x in (4 + offset) until (14 + offset)) {
                    pixels[y * w + x] = when {
                        x == 4 + offset || y == 4 -> 0xFFFFFFFF.toInt() // white die-cut edge
                        (x + y) % 2 == 0 -> 0xFFE63946.toInt() // crimson
                        else -> 0xFFFFD166.toInt() // marigold
                    }
                }
            }
            AnimatedGifEncoder.GifFrame(w, h, pixels, delayCs = 9)
        }

        val out = ByteArrayOutputStream()
        assertTrue(AnimatedGifEncoder.encode(frames, out, loopCount = 0))
        val bytes = out.toByteArray()

        val parsed = parseAndDecodeGif(bytes)
        assertEquals("GIF89a", parsed.header)
        assertEquals(w, parsed.width)
        assertEquals(h, parsed.height)
        assertTrue(parsed.hasNetscapeLoop, "Multi-frame animated sticker GIF must include NETSCAPE2.0 loop block")
        assertEquals(0, parsed.loopCount)
        assertEquals(4, parsed.frames.size)

        for ((frameIndex, decoded) in parsed.frames.withIndex()) {
            assertEquals(9, decoded.delayCs)
            assertEquals(2, decoded.disposalMethod, "Disposal must be 2 (restore to transparent background)")
            assertTrue(decoded.hasTransparency)
            assertEquals(0, decoded.transparentIndex)
            assertEquals(w * h, decoded.indices.size)
            // Corner pixel (0, 0) must stay transparent (index 0)
            assertEquals(0, decoded.indices[0])
            // Interior animated pixel must be non-transparent
            val interiorX = 6 + frameIndex * 2
            val interiorIdx = decoded.indices[8 * w + interiorX]
            assertTrue(interiorIdx in 1..255, "Expected opaque interior pixel at frame $frameIndex")
        }
    }

    @Test
    fun handlesLargeMultiColorFramesCrossingAllLzwBitWidthAndClearCodeBoundaries() {
        // 96x96 = 9,216 pixels of rich varying pattern forces 9->10->11->12 bit bumps and clear-code resets
        val w = 96
        val h = 96
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (x < 6 || y < 6) {
                    pixels[y * w + x] = 0x00000000 // transparent border
                } else {
                    val r = (x * 7 + y * 3) and 0xFF
                    val g = (x * 5 + y * 11) and 0xFF
                    val b = (x * 13 + y * 2) and 0xFF
                    pixels[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        val out = ByteArrayOutputStream()
        assertTrue(
            AnimatedGifEncoder.encode(
                listOf(
                    AnimatedGifEncoder.GifFrame(w, h, pixels, delayCs = 10),
                    AnimatedGifEncoder.GifFrame(w, h, pixels.reversedArray(), delayCs = 10),
                ),
                out,
            ),
        )
        val parsed = parseAndDecodeGif(out.toByteArray())
        assertEquals(2, parsed.frames.size)
        assertEquals(w * h, parsed.frames[0].indices.size)
        assertEquals(w * h, parsed.frames[1].indices.size)
        assertEquals(0, parsed.frames[0].indices[0])
        assertEquals(0, parsed.frames[1].indices[w * h - 1])
    }

    // -------------------------------------------------------------------------
    // Minimal strict GIF89a parser + LZW decoder for round-trip verification
    // -------------------------------------------------------------------------

    private data class DecodedFrame(
        val delayCs: Int,
        val disposalMethod: Int,
        val hasTransparency: Boolean,
        val transparentIndex: Int,
        val indices: IntArray,
    )

    private data class ParsedGif(
        val header: String,
        val width: Int,
        val height: Int,
        val hasNetscapeLoop: Boolean,
        val loopCount: Int,
        val frames: List<DecodedFrame>,
    )

    private fun parseAndDecodeGif(data: ByteArray): ParsedGif {
        var pos = 0
        fun u8() = data[pos++].toInt() and 0xFF
        fun u16() = u8() or (u8() shl 8)

        val header = String(data, 0, 6, Charsets.US_ASCII)
        pos = 6
        val width = u16()
        val height = u16()
        val packed = u8()
        u8() // bg index
        u8() // aspect
        if ((packed and 0x80) != 0) {
            val gctSize = 1 shl ((packed and 0x07) + 1)
            pos += gctSize * 3
        }

        var hasNetscape = false
        var loopCount = -1
        var gceDelay = 0
        var gceDisposal = 0
        var gceTrans = false
        var gceTransIdx = 0
        val frames = mutableListOf<DecodedFrame>()

        while (pos < data.size) {
            when (val block = u8()) {
                0x3B -> break // Trailer
                0x21 -> { // Extension
                    when (u8()) {
                        0xF9 -> { // GCE
                            assertEquals(4, u8())
                            val gcePacked = u8()
                            gceDisposal = (gcePacked ushr 2) and 0x07
                            gceTrans = (gcePacked and 0x01) != 0
                            gceDelay = u16()
                            gceTransIdx = u8()
                            assertEquals(0, u8())
                        }
                        0xFF -> { // Application extension
                            val len = u8()
                            val appId = String(data, pos, len, Charsets.US_ASCII)
                            pos += len
                            if (appId == "NETSCAPE2.0") {
                                hasNetscape = true
                                val subLen = u8()
                                assertEquals(3, subLen)
                                assertEquals(1, u8())
                                loopCount = u16()
                                assertEquals(0, u8())
                            } else {
                                while (true) {
                                    val sub = u8()
                                    if (sub == 0) break
                                    pos += sub
                                }
                            }
                        }
                        else -> {
                            while (true) {
                                val sub = u8()
                                if (sub == 0) break
                                pos += sub
                            }
                        }
                    }
                }
                0x2C -> { // Image Descriptor
                    u16() // left
                    u16() // top
                    val iw = u16()
                    val ih = u16()
                    val ipacked = u8()
                    if ((ipacked and 0x80) != 0) {
                        val lctSize = 1 shl ((ipacked and 0x07) + 1)
                        pos += lctSize * 3
                    }
                    val minCodeSize = u8()
                    val compressed = ByteArrayOutputStream()
                    while (true) {
                        val subLen = u8()
                        if (subLen == 0) break
                        compressed.write(data, pos, subLen)
                        pos += subLen
                    }
                    val decoded = decodeLzw(compressed.toByteArray(), minCodeSize, iw * ih)
                    frames.add(DecodedFrame(gceDelay, gceDisposal, gceTrans, gceTransIdx, decoded))
                }
                else -> error("Unexpected GIF block 0x${block.toString(16)} at pos ${pos - 1}")
            }
        }
        return ParsedGif(header, width, height, hasNetscape, loopCount, frames)
    }

    private fun decodeLzw(stream: ByteArray, minCodeSize: Int, expectedPixels: Int): IntArray {
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        var codeSize = minCodeSize + 1
        var nextCode = eoiCode + 1

        val prefix = IntArray(4096)
        val suffix = IntArray(4096)
        val stack = IntArray(4096)
        for (i in 0 until clearCode) {
            suffix[i] = i
        }

        val out = IntArray(expectedPixels)
        var outPos = 0
        var bitPos = 0
        fun readCode(): Int {
            var code = 0
            for (b in 0 until codeSize) {
                val byteIdx = (bitPos + b) ushr 3
                val bitIdx = (bitPos + b) and 7
                if (byteIdx < stream.size && ((stream[byteIdx].toInt() ushr bitIdx) and 1) != 0) {
                    code = code or (1 shl b)
                }
            }
            bitPos += codeSize
            return code
        }

        var prevCode = -1
        var firstChar = 0
        while (outPos < expectedPixels) {
            val code = readCode()
            if (code == clearCode) {
                codeSize = minCodeSize + 1
                nextCode = eoiCode + 1
                prevCode = -1
                continue
            }
            if (code == eoiCode) break

            var cur = code
            var sp = 0
            if (cur >= nextCode) {
                assertEquals(nextCode, cur, "LZW stream produced out-of-range code $cur (nextCode=$nextCode)")
                stack[sp++] = firstChar
                cur = prevCode
            }
            while (cur >= clearCode) {
                stack[sp++] = suffix[cur]
                cur = prefix[cur]
            }
            firstChar = suffix[cur]
            stack[sp++] = firstChar
            while (sp > 0 && outPos < expectedPixels) {
                out[outPos++] = stack[--sp]
            }

            if (prevCode != -1 && nextCode < 4096) {
                prefix[nextCode] = prevCode
                suffix[nextCode] = firstChar
                nextCode++
                if (nextCode == (1 shl codeSize) && codeSize < 12) {
                    codeSize++
                }
            }
            prevCode = code
        }
        return out
    }
}
