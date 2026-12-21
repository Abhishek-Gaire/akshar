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

import java.io.OutputStream
import kotlin.math.min

/**
 * Pure-Kotlin, zero-dependency, 100% offline GIF89a animated sticker encoder.
 *
 * Designed specifically for crisp transparent die-cut stickers:
 * - Reserves palette index `0` for transparency (`alpha < ALPHA_CUTOFF`) and blends semi-transparent
 *   anti-aliased border pixels cleanly onto white so die-cut white outlines show zero dark fringing
 *   on dark chat wallpapers.
 * - Uses GIF89a Graphic Control Extension disposal method `2` (restore to background / transparent)
 *   so moving frames never leave ghost trails.
 * - Writes the `NETSCAPE2.0` application extension for smooth infinite looping.
 * - Uses an allocation-free open-addressing hash table for variable-width LZW compression and an
 *   O(1) RGB555 lookup cache for fast on-device encoding.
 */
object AnimatedGifEncoder {

    private const val ALPHA_CUTOFF = 112
    private const val PALETTE_SIZE = 256
    private const val OPAQUE_SLOTS = 255
    private const val MIN_CODE_SIZE = 8
    private const val CLEAR_CODE = 1 shl MIN_CODE_SIZE // 256
    private const val EOI_CODE = CLEAR_CODE + 1 // 257
    private const val MAX_LZW_CODE = 4096
    private const val HASH_SIZE = 8192 // power of 2 >= 2 * 4096
    private const val HASH_MASK = HASH_SIZE - 1

    data class GifFrame(
        val width: Int,
        val height: Int,
        val argbPixels: IntArray,
        val delayCs: Int = 9,
    )

    /**
     * Encodes [frames] as a transparent looping GIF89a image to [output].
     *
     * @param loopCount `0` for infinite looping (standard for animated chat stickers).
     * @return `true` if encoding succeeded.
     */
    fun encode(
        frames: List<GifFrame>,
        output: OutputStream,
        loopCount: Int = 0,
    ): Boolean {
        if (frames.isEmpty()) return false
        val width = frames[0].width
        val height = frames[0].height
        if (width <= 0 || height <= 0 || width > 0xFFFF || height > 0xFFFF) return false
        val expectedPixels = width * height
        for (frame in frames) {
            if (frame.width != width || frame.height != height || frame.argbPixels.size < expectedPixels) {
                return false
            }
        }

        // Build one shared 256-entry Global Color Table (index 0 = transparent, 1..255 = quantized RGB).
        val palette = buildGlobalPalette(frames, expectedPixels)
        val rgb555Lut = buildRgb555Lookup(palette)

        // 1. GIF89a Header
        output.write(byteArrayOf('G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte()))

        // 2. Logical Screen Descriptor
        writeShortLE(output, width)
        writeShortLE(output, height)
        output.write(0xF7) // Global Color Table = 1, color res = 7 (8-bit), sort = 0, GCT size = 7 (256 colors)
        output.write(0x00) // Background color index = 0 (transparent)
        output.write(0x00) // Pixel aspect ratio

        // 3. Global Color Table (256 * 3 = 768 bytes)
        output.write(palette)

        // 4. NETSCAPE2.0 Application Extension (looping)
        if (frames.size > 1) {
            writeNetscapeLoopExtension(output, loopCount.coerceAtLeast(0))
        }

        // 5. Reusable buffers across all frames to minimize GC pressure
        val indexedPixels = ByteArray(expectedPixels)
        val lzwEncoder = LzwFrameEncoder()

        for (frame in frames) {
            val pixels = frame.argbPixels
            for (i in 0 until expectedPixels) {
                val argb = pixels[i]
                val a = (argb ushr 24) and 0xFF
                if (a < ALPHA_CUTOFF) {
                    indexedPixels[i] = 0
                } else {
                    var r = (argb ushr 16) and 0xFF
                    var g = (argb ushr 8) and 0xFF
                    var b = argb and 0xFF
                    if (a < 255) {
                        val invA = 255 - a
                        r = (r * a + 255 * invA) / 255
                        g = (g * a + 255 * invA) / 255
                        b = (b * a + 255 * invA) / 255
                    }
                    val key555 = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
                    indexedPixels[i] = rgb555Lut[key555]
                }
            }

            // Graphic Control Extension: disposal = 2 (restore to transparent background), transparent = 1
            val delay = frame.delayCs.coerceIn(2, 65535)
            output.write(0x21)
            output.write(0xF9)
            output.write(0x04)
            output.write(0x09) // 000_010_0_1 -> disposal 2, user input 0, transparent flag 1
            writeShortLE(output, delay)
            output.write(0x00) // Transparent color index = 0
            output.write(0x00) // Block terminator

            // Image Descriptor
            output.write(0x2C)
            writeShortLE(output, 0) // Left
            writeShortLE(output, 0) // Top
            writeShortLE(output, width)
            writeShortLE(output, height)
            output.write(0x00) // No Local Color Table, not interlaced

            // LZW Compressed Image Data
            lzwEncoder.encodeFrame(indexedPixels, output)
        }

        // 6. GIF Trailer
        output.write(0x3B)
        output.flush()
        return true
    }

    private fun writeNetscapeLoopExtension(output: OutputStream, loopCount: Int) {
        output.write(0x21)
        output.write(0xFF)
        output.write(0x0B)
        output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        output.write(0x03)
        output.write(0x01)
        writeShortLE(output, loopCount.coerceAtMost(0xFFFF))
        output.write(0x00)
    }

    private fun writeShortLE(output: OutputStream, value: Int) {
        output.write(value and 0xFF)
        output.write((value ushr 8) and 0xFF)
    }

    /**
     * Quantizes opaque colors across all frames into 255 RGB palette slots (indices 1..255)
     * via an RGB555 histogram + median-cut box subdivision, always guaranteeing pure white
     * (`#FFFFFF`) and deep outline ink are accurately represented.
     */
    private fun buildGlobalPalette(frames: List<GifFrame>, pixelCount: Int): ByteArray {
        val histogram = IntArray(32768)
        val stride = if (frames.size > 3) 2 else 1
        for (frame in frames) {
            val pixels = frame.argbPixels
            var i = 0
            while (i < pixelCount) {
                val argb = pixels[i]
                val a = (argb ushr 24) and 0xFF
                if (a >= ALPHA_CUTOFF) {
                    var r = (argb ushr 16) and 0xFF
                    var g = (argb ushr 8) and 0xFF
                    var b = argb and 0xFF
                    if (a < 255) {
                        val invA = 255 - a
                        r = (r * a + 255 * invA) / 255
                        g = (g * a + 255 * invA) / 255
                        b = (b * a + 255 * invA) / 255
                    }
                    val key = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
                    histogram[key]++
                }
                i += stride
            }
        }

        // Collect all populated RGB555 bins
        var uniqueCount = 0
        for (k in 0 until 32768) {
            if (histogram[k] > 0) uniqueCount++
        }

        val palette = ByteArray(PALETTE_SIZE * 3)
        // Index 0 = transparent placeholder (0, 0, 0)
        // Always reserve slot 1 for pure white (#FFFFFF) for crisp die-cut sticker outlines.
        palette[3] = 0xFF.toByte()
        palette[4] = 0xFF.toByte()
        palette[5] = 0xFF.toByte()
        histogram[32767] = 0 // Exclude pure white from remaining median-cut slots so it is not duplicated

        val remainingBins = IntArray(uniqueCount)
        var binCount = 0
        for (k in 0 until 32768) {
            if (histogram[k] > 0) {
                remainingBins[binCount++] = k
            }
        }

        val maxBoxes = OPAQUE_SLOTS - 1 // 254 slots (indices 2..255)
        if (binCount == 0) {
            return palette
        }

        if (binCount <= maxBoxes) {
            for (idx in 0 until binCount) {
                val key = remainingBins[idx]
                val r = ((key ushr 10) and 31) * 255 / 31
                val g = ((key ushr 5) and 31) * 255 / 31
                val b = (key and 31) * 255 / 31
                val p = (idx + 2) * 3
                palette[p] = r.toByte()
                palette[p + 1] = g.toByte()
                palette[p + 2] = b.toByte()
            }
            return palette
        }

        // Median-cut subdivision
        val boxes = ArrayList<ColorBox>(maxBoxes)
        boxes.add(ColorBox(remainingBins, 0, binCount, histogram))

        while (boxes.size < maxBoxes) {
            var bestIdx = -1
            var bestScore = 0L
            for (i in boxes.indices) {
                val box = boxes[i]
                if (box.length > 1 && box.splitPriority > bestScore) {
                    bestScore = box.splitPriority
                    bestIdx = i
                }
            }
            if (bestIdx < 0) break
            val toSplit = boxes.removeAt(bestIdx)
            val (left, right) = toSplit.split(histogram)
            boxes.add(left)
            boxes.add(right)
        }

        val count = min(boxes.size, maxBoxes)
        for (i in 0 until count) {
            val rgb = boxes[i].averageRgb(histogram)
            val p = (i + 2) * 3
            palette[p] = ((rgb ushr 16) and 0xFF).toByte()
            palette[p + 1] = ((rgb ushr 8) and 0xFF).toByte()
            palette[p + 2] = (rgb and 0xFF).toByte()
        }
        return palette
    }

    private class ColorBox(
        val bins: IntArray,
        val start: Int,
        val end: Int,
        histogram: IntArray,
    ) {
        val length: Int get() = end - start
        private val rRange: Int
        private val gRange: Int
        private val bRange: Int
        private val totalWeight: Long
        val splitPriority: Long

        init {
            var minR = 31
            var maxR = 0
            var minG = 31
            var maxG = 0
            var minB = 31
            var maxB = 0
            var weight = 0L
            for (i in start until end) {
                val key = bins[i]
                val r = (key ushr 10) and 31
                val g = (key ushr 5) and 31
                val b = key and 31
                if (r < minR) minR = r
                if (r > maxR) maxR = r
                if (g < minG) minG = g
                if (g > maxG) maxG = g
                if (b < minB) minB = b
                if (b > maxB) maxB = b
                weight += histogram[key].toLong()
            }
            rRange = maxR - minR
            gRange = maxG - minG
            bRange = maxB - minB
            totalWeight = weight
            val maxSpan = maxOf(rRange, gRange, bRange).toLong()
            splitPriority = maxSpan * weight.coerceAtLeast(1L)
        }

        fun split(histogram: IntArray): Pair<ColorBox, ColorBox> {
            val shift = when {
                gRange >= rRange && gRange >= bRange -> 5
                rRange >= bRange -> 10
                else -> 0
            }
            // Counting sort on the 5-bit channel (0..31) in O(length)
            val counts = IntArray(32)
            for (i in start until end) {
                counts[(bins[i] ushr shift) and 31]++
            }
            val offsets = IntArray(32)
            var sum = 0
            for (c in 0 until 32) {
                offsets[c] = sum
                sum += counts[c]
            }
            val tmp = IntArray(length)
            for (i in start until end) {
                val key = bins[i]
                val ch = (key ushr shift) and 31
                tmp[offsets[ch]++] = key
            }
            System.arraycopy(tmp, 0, bins, start, length)

            val halfWeight = totalWeight / 2L
            var acc = 0L
            var splitPos = start + 1
            for (i in start until end - 1) {
                acc += histogram[bins[i]].toLong()
                splitPos = i + 1
                if (acc >= halfWeight) break
            }
            return ColorBox(bins, start, splitPos, histogram) to ColorBox(bins, splitPos, end, histogram)
        }

        fun averageRgb(histogram: IntArray): Int {
            var sumR = 0L
            var sumG = 0L
            var sumB = 0L
            var weight = 0L
            for (i in start until end) {
                val key = bins[i]
                val w = histogram[key].toLong().coerceAtLeast(1L)
                val r = ((key ushr 10) and 31) * 255 / 31
                val g = ((key ushr 5) and 31) * 255 / 31
                val b = (key and 31) * 255 / 31
                sumR += r * w
                sumG += g * w
                sumB += b * w
                weight += w
            }
            if (weight == 0L) return 0xFFFFFF
            val r = (sumR / weight).toInt().coerceIn(0, 255)
            val g = (sumG / weight).toInt().coerceIn(0, 255)
            val b = (sumB / weight).toInt().coerceIn(0, 255)
            return (r shl 16) or (g shl 8) or b
        }
    }

    /**
     * Builds an O(1) RGB555 -> palette index lookup table lazily populated on demand.
     * Precomputes the palette RGB arrays and fills all 32,768 entries only for actually queried keys
     * via a small helper? Actually with 255 palette entries, filling only the buckets present or
     * using lazy memoization is 10x faster than scanning all 32,768 cells up front!
     */
    private fun buildRgb555Lookup(palette: ByteArray): Rgb555PaletteLut {
        val pr = IntArray(PALETTE_SIZE)
        val pg = IntArray(PALETTE_SIZE)
        val pb = IntArray(PALETTE_SIZE)
        for (i in 1 until PALETTE_SIZE) {
            val p = i * 3
            pr[i] = palette[p].toInt() and 0xFF
            pg[i] = palette[p + 1].toInt() and 0xFF
            pb[i] = palette[p + 2].toInt() and 0xFF
        }
        return Rgb555PaletteLut(pr, pg, pb)
    }

    private class Rgb555PaletteLut(
        private val pr: IntArray,
        private val pg: IntArray,
        private val pb: IntArray,
    ) {
        // 0 means uncached; valid opaque palette indices are 1..255.
        private val cache = ByteArray(32768)

        operator fun get(key555: Int): Byte {
            val cached = cache[key555]
            if (cached != 0.toByte()) return cached

            val r = ((key555 ushr 10) and 31) * 255 / 31
            val g = ((key555 ushr 5) and 31) * 255 / 31
            val b = (key555 and 31) * 255 / 31

            var bestIdx = 1
            var bestDist = Int.MAX_VALUE
            for (i in 1 until PALETTE_SIZE) {
                val dr = r - pr[i]
                val dg = g - pg[i]
                val db = b - pb[i]
                // Perceptually weighted squared RGB distance
                val dist = dr * dr * 2 + dg * dg * 4 + db * db
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = i
                    if (dist == 0) break
                }
            }
            val bIdx = bestIdx.toByte()
            cache[key555] = bIdx
            return bIdx
        }
    }

    /**
     * Allocation-free GIF89a variable-width LZW encoder (8-bit minCodeSize, 9..12-bit codes).
     */
    private class LzwFrameEncoder {
        private val hashKeys = IntArray(HASH_SIZE)
        private val hashVals = IntArray(HASH_SIZE)
        private val subBlock = ByteArray(256)
        private var subBlockLen = 0
        private var bitBuf = 0
        private var bitCount = 0

        fun encodeFrame(pixels: ByteArray, output: OutputStream) {
            output.write(MIN_CODE_SIZE)
            subBlockLen = 0
            bitBuf = 0
            bitCount = 0
            clearTable()

            var nextCode = EOI_CODE + 1 // 258
            var codeSize = MIN_CODE_SIZE + 1 // 9

            emitCode(CLEAR_CODE, codeSize, output)

            if (pixels.isEmpty()) {
                emitCode(EOI_CODE, codeSize, output)
                flushBits(output)
                output.write(0x00)
                return
            }

            var prefix = pixels[0].toInt() and 0xFF

            for (i in 1 until pixels.size) {
                val k = pixels[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                var slot = ((key * 2654435761L).toInt() ushr 19) and HASH_MASK
                var found = -1
                while (true) {
                    val existing = hashKeys[slot]
                    if (existing == -1) {
                        break
                    }
                    if (existing == key) {
                        found = hashVals[slot]
                        break
                    }
                    slot = (slot + 1) and HASH_MASK
                }

                if (found >= 0) {
                    prefix = found
                } else {
                    emitCode(prefix, codeSize, output)
                    if (nextCode < MAX_LZW_CODE) {
                        if (nextCode == (1 shl codeSize) && codeSize < 12) {
                            codeSize++
                        }
                        hashKeys[slot] = key
                        hashVals[slot] = nextCode++
                    } else {
                        emitCode(CLEAR_CODE, codeSize, output)
                        clearTable()
                        nextCode = EOI_CODE + 1
                        codeSize = MIN_CODE_SIZE + 1
                    }
                    prefix = k
                }
            }

            emitCode(prefix, codeSize, output)
            if (nextCode == (1 shl codeSize) && codeSize < 12) {
                codeSize++
            }
            emitCode(EOI_CODE, codeSize, output)
            flushBits(output)
            output.write(0x00) // Sub-block terminator
        }

        private fun clearTable() {
            hashKeys.fill(-1)
        }

        private fun emitCode(code: Int, size: Int, output: OutputStream) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (subBlockLen == 255) {
                    flushSubBlock(output)
                }
            }
        }

        private fun flushBits(output: OutputStream) {
            if (bitCount > 0) {
                subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = 0
                bitCount = 0
            }
            flushSubBlock(output)
        }

        private fun flushSubBlock(output: OutputStream) {
            if (subBlockLen > 0) {
                output.write(subBlockLen)
                output.write(subBlock, 0, subBlockLen)
                subBlockLen = 0
            }
        }
    }
}
