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

package dev.patrickgold.florisboard.ime.handwriting

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure-Kotlin, 100% offline FOSS geometric handwriting recognizer inspired by the `$P` point-cloud
 * recognizer, augmented with aspect-ratio, stroke-count, closure-ratio, spatial density grid, and
 * Devanagari shirorekha (top horizontal bar) detection.
 *
 * Works identically in both Offline and Full editions with zero native/network dependencies.
 */
class StrokeTemplateHandwritingRecognizer : HandwritingRecognizer {
    override val engineName: String = "Akshar Geometric Stroke Recognizer (Offline)"

    internal data class NormalizedPoint(
        val x: Float,
        val y: Float,
        val strokeId: Int,
    )

    internal class NormalizedShape(
        val points: List<NormalizedPoint>,
        val strokeCount: Int,
        val aspectRatio: Float,
        val hasShirorekha: Boolean,
        val closureRatio: Float,
        val mainDirX: Float,
        val mainDirY: Float,
        val grid16: FloatArray,
    )

    private data class CharacterTemplate(
        val label: String,
        val shape: NormalizedShape,
    )

    private val nepaliTemplates: List<CharacterTemplate> by lazy { buildNepaliTemplates() }
    private val englishTemplates: List<CharacterTemplate> by lazy { buildEnglishTemplates() }

    override suspend fun recognize(
        strokes: List<InkStroke>,
        language: HandwritingLanguage,
        maxCandidates: Int,
    ): List<String> {
        if (maxCandidates <= 0) return emptyList()
        val query = normalizeStrokes(strokes) ?: return emptyList()
        val templates = when (language) {
            HandwritingLanguage.NEPALI -> nepaliTemplates
            HandwritingLanguage.ENGLISH -> englishTemplates
        }

        val bestScoreByLabel = LinkedHashMap<String, Float>(templates.size)
        for (template in templates) {
            val score = computeDistance(query, template.shape, language)
            val prev = bestScoreByLabel[template.label]
            if (prev == null || score < prev) {
                bestScoreByLabel[template.label] = score
            }
        }

        return bestScoreByLabel.entries
            .sortedBy { it.value }
            .take(maxCandidates)
            .map { it.key }
    }

    override fun close() {
        // Pure in-memory recognizer; no external resources to release.
    }

    internal fun normalizeStrokes(strokes: List<InkStroke>): NormalizedShape? {
        val validStrokes = strokes.filter { it.points.isNotEmpty() }
        if (validStrokes.isEmpty()) return null

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (stroke in validStrokes) {
            for (pt in stroke.points) {
                if (pt.x < minX) minX = pt.x
                if (pt.x > maxX) maxX = pt.x
                if (pt.y < minY) minY = pt.y
                if (pt.y > maxY) maxY = pt.y
            }
        }

        val rawW = (maxX - minX).coerceAtLeast(0f)
        val rawH = (maxY - minY).coerceAtLeast(0f)
        val scale = max(rawW, rawH).coerceAtLeast(1e-3f)
        val aspectRatio = (rawW / rawH.coerceAtLeast(1e-3f)).coerceIn(0.05f, 20f)
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f

        val normalizedRawStrokes = validStrokes.map { stroke ->
            stroke.points.map { pt ->
                Point2D(
                    x = (pt.x - cx) / scale + 0.5f,
                    y = (pt.y - cy) / scale + 0.5f,
                )
            }
        }

        val shirorekhaIndex = detectShirorekhaStrokeIndex(normalizedRawStrokes)
        val hasShirorekha = shirorekhaIndex >= 0

        val strokeLengths = normalizedRawStrokes.map { pathLength(it) }
        val allocations = allocatePointsPerStroke(strokeLengths, RESAMPLE_COUNT)

        val resampled = ArrayList<NormalizedPoint>(RESAMPLE_COUNT)
        for (strokeIdx in normalizedRawStrokes.indices) {
            val pts = resamplePolyline(normalizedRawStrokes[strokeIdx], allocations[strokeIdx])
            for (p in pts) {
                resampled.add(NormalizedPoint(p.x, p.y, strokeIdx))
            }
        }

        // Main stroke (longest non-shirorekha stroke) drives closure and net direction descriptors.
        var mainIdx = 0
        var bestLen = -1f
        for (i in normalizedRawStrokes.indices) {
            if (i == shirorekhaIndex && normalizedRawStrokes.size > 1) continue
            val len = strokeLengths[i]
            if (len > bestLen) {
                bestLen = len
                mainIdx = i
            }
        }
        val mainStroke = normalizedRawStrokes[mainIdx]
        val mainFirst = mainStroke.first()
        val mainLast = mainStroke.last()
        val dx = mainLast.x - mainFirst.x
        val dy = mainLast.y - mainFirst.y
        val endDist = hypot(dx, dy)
        val mainLen = strokeLengths[mainIdx]
        val closureRatio = if (mainLen > 1e-3f) (endDist / mainLen).coerceIn(0f, 1f) else 1f
        val mainDirX = if (endDist > 1e-3f) dx / endDist else 0f
        val mainDirY = if (endDist > 1e-3f) dy / endDist else 0f

        val grid = FloatArray(16)
        val invCount = 1f / resampled.size.coerceAtLeast(1)
        for (p in resampled) {
            val gx = (p.x * 4f).toInt().coerceIn(0, 3)
            val gy = (p.y * 4f).toInt().coerceIn(0, 3)
            grid[gy * 4 + gx] += invCount
        }

        return NormalizedShape(
            points = resampled,
            strokeCount = validStrokes.size,
            aspectRatio = aspectRatio,
            hasShirorekha = hasShirorekha,
            closureRatio = closureRatio,
            mainDirX = mainDirX,
            mainDirY = mainDirY,
            grid16 = grid,
        )
    }

    private fun detectShirorekhaStrokeIndex(strokes: List<List<Point2D>>): Int {
        if (strokes.size < 2) return -1
        for (i in strokes.indices) {
            val s = strokes[i]
            if (s.size < 2) continue
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var sumY = 0f
            for (p in s) {
                if (p.x < minX) minX = p.x
                if (p.x > maxX) maxX = p.x
                if (p.y < minY) minY = p.y
                if (p.y > maxY) maxY = p.y
                sumY += p.y
            }
            val avgY = sumY / s.size
            val dx = maxX - minX
            val dy = maxY - minY
            if (avgY <= 0.30f && dx >= 0.36f && dy <= 0.28f * dx) {
                return i
            }
        }
        return -1
    }

    private fun computeDistance(
        query: NormalizedShape,
        template: NormalizedShape,
        language: HandwritingLanguage,
    ): Float {
        val cloudAB = cloudDistance(query.points, template.points)
        val cloudBA = cloudDistance(template.points, query.points)
        val cloudDist = 0.5f * (cloudAB + cloudBA)

        var gridDist = 0f
        for (i in 0 until 16) {
            gridDist += abs(query.grid16[i] - template.grid16[i])
        }

        val aspectPenalty = abs(ln(query.aspectRatio) - ln(template.aspectRatio))
        val strokePenalty = abs(query.strokeCount - template.strokeCount).toFloat()
        val closurePenalty = abs(query.closureRatio - template.closureRatio)

        val dirPenalty = if (query.closureRatio > 0.20f && template.closureRatio > 0.20f) {
            val dot = (query.mainDirX * template.mainDirX + query.mainDirY * template.mainDirY)
                .coerceIn(-1f, 1f)
            (1f - dot) * 0.08f
        } else {
            0f
        }

        val shirorekhaAdj = if (language == HandwritingLanguage.NEPALI) {
            when {
                query.hasShirorekha && template.hasShirorekha -> -0.04f
                query.hasShirorekha != template.hasShirorekha -> 0.08f
                else -> 0f
            }
        } else {
            0f
        }

        return cloudDist +
            0.22f * gridDist +
            0.22f * aspectPenalty +
            0.07f * strokePenalty +
            0.20f * closurePenalty +
            dirPenalty +
            shirorekhaAdj
    }

    private fun cloudDistance(
        ptsA: List<NormalizedPoint>,
        ptsB: List<NormalizedPoint>,
    ): Float {
        val n = min(ptsA.size, ptsB.size)
        if (n == 0) return Float.POSITIVE_INFINITY
        var best = Float.POSITIVE_INFINITY
        val step = max(1, n / 2)
        var start = 0
        while (start < n) {
            val matched = BooleanArray(n)
            var sum = 0f
            var i = start
            var count = 0
            while (count < n) {
                val a = ptsA[i]
                var minDist = Float.POSITIVE_INFINITY
                var minIdx = -1
                for (j in 0 until n) {
                    if (!matched[j]) {
                        val b = ptsB[j]
                        val d = hypot(a.x - b.x, a.y - b.y)
                        if (d < minDist) {
                            minDist = d
                            minIdx = j
                        }
                    }
                }
                if (minIdx >= 0) {
                    matched[minIdx] = true
                    sum += minDist
                }
                i = (i + 1) % n
                count++
            }
            val avg = sum / n
            if (avg < best) best = avg
            start += step
        }
        return best
    }

    private fun allocatePointsPerStroke(lengths: List<Float>, total: Int): IntArray {
        val k = lengths.size
        val result = IntArray(k)
        if (k == 1) {
            result[0] = total
            return result
        }
        val minPerStroke = if (k * 2 <= total) 2 else 1
        var remaining = total - k * minPerStroke
        for (i in 0 until k) result[i] = minPerStroke

        val totalLen = lengths.sum().coerceAtLeast(1e-4f)
        if (remaining > 0) {
            val remainders = FloatArray(k)
            var assigned = 0
            for (i in 0 until k) {
                val exact = remaining * (lengths[i] / totalLen)
                val whole = exact.toInt()
                result[i] += whole
                remainders[i] = exact - whole
                assigned += whole
            }
            var leftover = remaining - assigned
            while (leftover > 0) {
                var bestIdx = 0
                var bestRem = -1f
                for (i in 0 until k) {
                    if (remainders[i] > bestRem) {
                        bestRem = remainders[i]
                        bestIdx = i
                    }
                }
                result[bestIdx] += 1
                remainders[bestIdx] = -1f
                leftover--
            }
        }
        return result
    }

    private fun pathLength(points: List<Point2D>): Float {
        var length = 0f
        for (i in 1 until points.size) {
            length += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return length
    }

    private fun resamplePolyline(points: List<Point2D>, targetCount: Int): List<Point2D> {
        if (targetCount <= 0) return emptyList()
        if (points.size == 1 || targetCount == 1) {
            return List(targetCount) { points.first() }
        }
        val totalLen = pathLength(points)
        if (totalLen < 1e-4f) {
            return List(targetCount) { points.first() }
        }

        val interval = totalLen / (targetCount - 1)
        val out = ArrayList<Point2D>(targetCount)
        out.add(points.first())

        var accumulated = 0f
        var prev = points.first()
        var idx = 1
        while (idx < points.size && out.size < targetCount) {
            val curr = points[idx]
            val segLen = hypot(curr.x - prev.x, curr.y - prev.y)
            if (segLen < 1e-6f) {
                idx++
                continue
            }
            if (accumulated + segLen >= interval) {
                val t = ((interval - accumulated) / segLen).coerceIn(0f, 1f)
                val interp = Point2D(
                    x = prev.x + t * (curr.x - prev.x),
                    y = prev.y + t * (curr.y - prev.y),
                )
                out.add(interp)
                prev = interp
                accumulated = 0f
            } else {
                accumulated += segLen
                prev = curr
                idx++
            }
        }
        while (out.size < targetCount) {
            out.add(points.last())
        }
        return out
    }

    private data class Point2D(val x: Float, val y: Float)

    private fun tpl(label: String, vararg strokeDefs: List<Pair<Float, Float>>): CharacterTemplate {
        val strokes = strokeDefs.map { pts ->
            InkStroke(pts.mapIndexed { idx, (x, y) -> InkPoint(x, y, idx * 10L) })
        }
        val shape = requireNotNull(normalizeStrokes(strokes)) { "Invalid empty template for $label" }
        return CharacterTemplate(label = label, shape = shape)
    }

    private fun arc(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        startDeg: Float,
        endDeg: Float,
        steps: Int = 12,
    ): List<Pair<Float, Float>> {
        return (0..steps).map { i ->
            val deg = startDeg + (endDeg - startDeg) * (i.toFloat() / steps)
            val rad = deg * (PI / 180.0)
            (cx + rx * cos(rad).toFloat()) to (cy + ry * sin(rad).toFloat())
        }
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float): List<Pair<Float, Float>> =
        listOf(x1 to y1, x2 to y2)

    private fun buildNepaliTemplates(): List<CharacterTemplate> {
        val shiro = line(0.10f, 0.16f, 0.90f, 0.16f)
        val rightStem = line(0.76f, 0.16f, 0.76f, 0.92f)

        return buildList {
            // --- Nepali Digits ०-९ ---
            add(tpl("०", arc(0.50f, 0.50f, 0.36f, 0.44f, -90f, 270f, 20)))
            add(tpl("१", listOf(
                0.36f to 0.28f, 0.24f to 0.22f, 0.32f to 0.10f, 0.48f to 0.14f,
                0.56f to 0.30f, 0.60f to 0.58f, 0.66f to 0.90f,
            )))
            add(tpl("१", listOf(
                0.26f to 0.26f, 0.44f to 0.12f, 0.54f to 0.26f, 0.58f to 0.60f, 0.64f to 0.90f,
            )))
            add(tpl("२", listOf(
                0.24f to 0.24f, 0.46f to 0.10f, 0.72f to 0.24f, 0.68f to 0.48f,
                0.36f to 0.66f, 0.24f to 0.56f, 0.46f to 0.66f, 0.74f to 0.90f,
            )))
            add(tpl("३", listOf(
                0.24f to 0.18f, 0.56f to 0.10f, 0.72f to 0.28f, 0.46f to 0.44f,
                0.76f to 0.58f, 0.66f to 0.78f, 0.32f to 0.74f, 0.58f to 0.94f,
            )))
            add(tpl("४", listOf(
                0.24f to 0.16f, 0.44f to 0.42f, 0.72f to 0.68f, 0.52f to 0.88f,
                0.26f to 0.72f, 0.48f to 0.46f, 0.76f to 0.18f,
            )))
            add(tpl("५", listOf(
                0.26f to 0.14f, 0.22f to 0.50f, 0.38f to 0.70f, 0.56f to 0.52f,
                0.68f to 0.36f, 0.76f to 0.60f, 0.70f to 0.90f,
            )))
            add(tpl("६", listOf(
                0.66f to 0.16f, 0.34f to 0.18f, 0.26f to 0.36f, 0.52f to 0.48f,
                0.24f to 0.64f, 0.38f to 0.86f, 0.72f to 0.80f, 0.64f to 0.58f,
            )))
            add(tpl("७", listOf(
                0.42f to 0.24f, 0.28f to 0.14f, 0.50f to 0.12f, 0.66f to 0.28f,
                0.56f to 0.62f, 0.34f to 0.82f, 0.70f to 0.88f,
            )))
            add(tpl("८", listOf(
                0.24f to 0.82f, 0.34f to 0.42f, 0.54f to 0.16f, 0.74f to 0.24f,
                0.64f to 0.50f, 0.44f to 0.68f, 0.76f to 0.86f,
            )))
            add(tpl("९", listOf(
                0.58f to 0.34f, 0.32f to 0.34f, 0.26f to 0.16f, 0.54f to 0.12f,
                0.70f to 0.32f, 0.52f to 0.56f, 0.42f to 0.90f,
            )))

            // --- Devanagari Punctuation ---
            add(tpl("।", line(0.50f, 0.06f, 0.50f, 0.94f)))

            // --- Core Devanagari Vowels: अ आ इ उ ए ओ ---
            val aLeftBody = listOf(
                0.16f to 0.26f, 0.42f to 0.22f, 0.50f to 0.36f, 0.32f to 0.50f,
                0.54f to 0.62f, 0.46f to 0.84f, 0.18f to 0.78f,
            )
            val aBridge = line(0.48f, 0.52f, 0.76f, 0.52f)
            add(tpl("अ", aLeftBody, aBridge, rightStem, shiro))
            add(tpl("अ", aLeftBody, aBridge, rightStem))
            add(tpl("आ", aLeftBody, aBridge, line(0.70f, 0.16f, 0.70f, 0.92f), line(0.88f, 0.16f, 0.88f, 0.92f), shiro))
            add(tpl(
                "इ",
                listOf(
                    0.56f to 0.16f, 0.56f to 0.30f, 0.28f to 0.36f, 0.30f to 0.52f,
                    0.66f to 0.60f, 0.58f to 0.78f, 0.28f to 0.74f, 0.64f to 0.94f,
                ),
                shiro,
            ))
            add(tpl(
                "उ",
                listOf(
                    0.22f to 0.24f, 0.56f to 0.20f, 0.66f to 0.36f, 0.42f to 0.50f,
                    0.74f to 0.64f, 0.64f to 0.88f, 0.24f to 0.82f,
                ),
                shiro,
            ))
            add(tpl(
                "ए",
                listOf(0.32f to 0.18f, 0.32f to 0.56f, 0.58f to 0.90f),
                listOf(0.70f to 0.18f, 0.70f to 0.52f, 0.46f to 0.58f),
                shiro,
            ))
            add(tpl(
                "ओ",
                aLeftBody,
                aBridge,
                line(0.70f, 0.18f, 0.70f, 0.92f),
                line(0.88f, 0.18f, 0.88f, 0.92f),
                line(0.86f, 0.18f, 0.58f, 0.02f),
                shiro,
            ))

            // --- High-Frequency Devanagari Consonants ---
            // क
            val kaStem = line(0.50f, 0.16f, 0.50f, 0.92f)
            val kaLoop = listOf(
                0.50f to 0.44f, 0.26f to 0.36f, 0.16f to 0.52f, 0.28f to 0.66f,
                0.50f to 0.54f, 0.74f to 0.42f, 0.86f to 0.56f, 0.72f to 0.76f,
            )
            add(tpl("क", kaStem, kaLoop, shiro))
            add(tpl("क", kaStem, kaLoop))

            // ख
            add(tpl(
                "ख",
                listOf(0.26f to 0.18f, 0.36f to 0.40f, 0.18f to 0.52f, 0.36f to 0.82f, 0.76f to 0.72f),
                arc(0.62f, 0.52f, 0.14f, 0.12f, 0f, 360f, 10),
                rightStem,
                shiro,
            ))

            // ग
            add(tpl(
                "ग",
                listOf(0.36f to 0.16f, 0.36f to 0.68f, 0.20f to 0.62f, 0.36f to 0.54f),
                line(0.72f, 0.16f, 0.72f, 0.92f),
                shiro,
            ))

            // घ
            add(tpl(
                "घ",
                listOf(
                    0.46f to 0.22f, 0.22f to 0.34f, 0.44f to 0.48f,
                    0.20f to 0.64f, 0.40f to 0.78f, 0.76f to 0.56f,
                ),
                rightStem,
                shiro,
            ))

            // च
            add(tpl(
                "च",
                listOf(0.14f to 0.44f, 0.44f to 0.44f, 0.32f to 0.68f, 0.54f to 0.74f, 0.76f to 0.52f),
                rightStem,
                shiro,
            ))

            // ज
            add(tpl(
                "ज",
                listOf(0.20f to 0.52f, 0.28f to 0.76f, 0.52f to 0.70f, 0.52f to 0.48f, 0.76f to 0.48f),
                rightStem,
                shiro,
            ))

            // ट
            add(tpl(
                "ट",
                listOf(
                    0.54f to 0.16f, 0.54f to 0.34f, 0.26f to 0.46f,
                    0.22f to 0.74f, 0.46f to 0.88f, 0.80f to 0.82f,
                ),
                shiro,
            ))

            // ठ
            add(tpl(
                "ठ",
                line(0.50f, 0.16f, 0.50f, 0.34f),
                arc(0.50f, 0.62f, 0.28f, 0.26f, -90f, 270f, 16),
                shiro,
            ))

            // ड
            add(tpl(
                "ड",
                listOf(
                    0.54f to 0.16f, 0.54f to 0.30f, 0.24f to 0.42f, 0.30f to 0.54f,
                    0.72f to 0.64f, 0.68f to 0.84f, 0.26f to 0.86f,
                ),
                shiro,
            ))

            // त
            add(tpl(
                "त",
                listOf(0.74f to 0.46f, 0.32f to 0.46f, 0.22f to 0.66f, 0.34f to 0.90f),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // थ
            add(tpl(
                "थ",
                listOf(
                    0.26f to 0.36f, 0.18f to 0.24f, 0.36f to 0.24f, 0.36f to 0.46f,
                    0.26f to 0.68f, 0.52f to 0.76f, 0.76f to 0.54f,
                ),
                rightStem,
                line(0.50f, 0.16f, 0.90f, 0.16f),
            ))

            // द
            add(tpl(
                "द",
                listOf(
                    0.56f to 0.16f, 0.56f to 0.32f, 0.24f to 0.48f, 0.34f to 0.72f,
                    0.60f to 0.68f, 0.48f to 0.76f, 0.66f to 0.92f,
                ),
                shiro,
            ))

            // ध
            add(tpl(
                "ध",
                listOf(
                    0.28f to 0.30f, 0.20f to 0.20f, 0.38f to 0.22f, 0.22f to 0.44f,
                    0.42f to 0.52f, 0.24f to 0.70f, 0.52f to 0.76f, 0.76f to 0.54f,
                ),
                rightStem,
                line(0.50f, 0.16f, 0.90f, 0.16f),
            ))

            // न
            add(tpl(
                "न",
                listOf(0.24f to 0.58f, 0.16f to 0.48f, 0.30f to 0.46f, 0.74f to 0.46f),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // प
            add(tpl(
                "प",
                listOf(0.28f to 0.16f, 0.28f to 0.60f, 0.50f to 0.64f, 0.74f to 0.60f),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // फ
            add(tpl(
                "फ",
                listOf(0.22f to 0.16f, 0.22f to 0.58f, 0.56f to 0.60f),
                line(0.56f, 0.16f, 0.56f, 0.92f),
                listOf(0.56f to 0.44f, 0.82f to 0.48f, 0.84f to 0.80f),
                shiro,
            ))

            // ब
            add(tpl(
                "ब",
                arc(0.48f, 0.54f, 0.24f, 0.20f, 0f, 360f, 14),
                line(0.32f, 0.42f, 0.62f, 0.66f),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // भ
            add(tpl(
                "भ",
                listOf(
                    0.26f to 0.24f, 0.36f to 0.28f, 0.36f to 0.68f,
                    0.20f to 0.60f, 0.36f to 0.52f, 0.76f to 0.52f,
                ),
                rightStem,
                line(0.50f, 0.16f, 0.90f, 0.16f),
            ))

            // म
            val maBody = listOf(
                0.30f to 0.16f, 0.30f to 0.66f, 0.18f to 0.60f, 0.32f to 0.52f, 0.74f to 0.52f,
            )
            add(tpl("म", maBody, line(0.74f, 0.16f, 0.74f, 0.92f), shiro))
            add(tpl("म", maBody, line(0.74f, 0.16f, 0.74f, 0.92f)))

            // य
            add(tpl(
                "य",
                listOf(
                    0.26f to 0.18f, 0.40f to 0.38f, 0.22f to 0.58f,
                    0.44f to 0.74f, 0.74f to 0.56f,
                ),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // र
            add(tpl(
                "र",
                listOf(
                    0.50f to 0.16f, 0.56f to 0.40f, 0.30f to 0.52f,
                    0.52f to 0.72f, 0.74f to 0.92f,
                ),
                shiro,
            ))

            // ल
            add(tpl(
                "ल",
                listOf(
                    0.26f to 0.84f, 0.18f to 0.56f, 0.38f to 0.46f,
                    0.52f to 0.62f, 0.74f to 0.46f,
                ),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // व
            add(tpl(
                "व",
                arc(0.48f, 0.54f, 0.24f, 0.18f, 0f, 360f, 14),
                line(0.74f, 0.16f, 0.74f, 0.92f),
                shiro,
            ))

            // स
            add(tpl(
                "स",
                listOf(0.32f to 0.16f, 0.38f to 0.42f, 0.18f to 0.52f, 0.44f to 0.88f),
                line(0.36f, 0.52f, 0.76f, 0.52f),
                rightStem,
                shiro,
            ))

            // ह
            add(tpl(
                "ह",
                listOf(
                    0.52f to 0.16f, 0.52f to 0.30f, 0.28f to 0.40f,
                    0.58f to 0.52f, 0.26f to 0.68f, 0.42f to 0.90f, 0.74f to 0.88f,
                ),
                shiro,
            ))
        }
    }

    private fun buildEnglishTemplates(): List<CharacterTemplate> = buildList {
        // --- Digits 0–9 ---
        add(tpl("0", arc(0.50f, 0.50f, 0.28f, 0.45f, -90f, 270f, 20)))
        add(tpl("1", line(0.50f, 0.08f, 0.50f, 0.92f)))
        add(tpl("1", listOf(0.38f to 0.22f, 0.50f to 0.08f, 0.50f to 0.92f)))
        add(tpl("2", listOf(
            0.22f to 0.26f, 0.48f to 0.10f, 0.76f to 0.24f, 0.68f to 0.48f,
            0.22f to 0.90f, 0.82f to 0.90f,
        )))
        add(tpl("3", listOf(
            0.24f to 0.16f, 0.62f to 0.10f, 0.76f to 0.28f, 0.46f to 0.48f,
            0.78f to 0.66f, 0.64f to 0.88f, 0.22f to 0.84f,
        )))
        add(tpl("4", listOf(0.64f to 0.10f, 0.18f to 0.62f, 0.84f to 0.62f), line(0.64f, 0.10f, 0.64f, 0.92f)))
        add(tpl("5", listOf(
            0.76f to 0.12f, 0.24f to 0.12f, 0.24f to 0.46f,
            0.64f to 0.46f, 0.78f to 0.68f, 0.56f to 0.90f, 0.22f to 0.84f,
        )))
        add(tpl("6", listOf(
            0.70f to 0.14f, 0.34f to 0.24f, 0.20f to 0.62f, 0.38f to 0.90f,
            0.74f to 0.80f, 0.74f to 0.54f, 0.42f to 0.48f, 0.22f to 0.62f,
        )))
        add(tpl("7", listOf(0.18f to 0.12f, 0.82f to 0.12f, 0.34f to 0.90f)))
        add(tpl("8", listOf(
            0.50f to 0.10f, 0.26f to 0.24f, 0.50f to 0.48f, 0.76f to 0.70f,
            0.50f to 0.90f, 0.24f to 0.70f, 0.50f to 0.48f, 0.74f to 0.24f, 0.50f to 0.10f,
        )))
        add(tpl("9", listOf(
            0.74f to 0.34f, 0.50f to 0.10f, 0.24f to 0.28f, 0.48f to 0.48f,
            0.74f to 0.34f, 0.66f to 0.90f,
        )))

        // --- Uppercase Latin Letters A–Z ---
        add(tpl("A", listOf(0.16f to 0.90f, 0.50f to 0.10f, 0.84f to 0.90f), line(0.28f, 0.60f, 0.72f, 0.60f)))
        add(tpl(
            "B",
            line(0.24f, 0.10f, 0.24f, 0.90f),
            listOf(
                0.24f to 0.10f, 0.66f to 0.14f, 0.72f to 0.34f, 0.24f to 0.48f,
                0.76f to 0.58f, 0.74f to 0.82f, 0.24f to 0.90f,
            ),
        ))
        add(tpl("C", arc(0.54f, 0.50f, 0.36f, 0.40f, -45f, -315f, 16)))
        add(tpl("D", line(0.24f, 0.10f, 0.24f, 0.90f), listOf(0.24f to 0.10f, 0.68f to 0.22f, 0.78f to 0.50f, 0.68f to 0.78f, 0.24f to 0.90f)))
        add(tpl("E", listOf(0.76f to 0.12f, 0.24f to 0.12f, 0.24f to 0.88f, 0.76f to 0.88f), line(0.24f, 0.50f, 0.66f, 0.50f)))
        add(tpl("F", listOf(0.76f to 0.12f, 0.24f to 0.12f, 0.24f to 0.90f), line(0.24f, 0.48f, 0.66f, 0.48f)))
        add(tpl("G", listOf(
            0.76f to 0.22f, 0.48f to 0.10f, 0.18f to 0.36f, 0.20f to 0.72f,
            0.52f to 0.90f, 0.80f to 0.74f, 0.80f to 0.52f, 0.52f to 0.52f,
        )))
        add(tpl("H", line(0.22f, 0.10f, 0.22f, 0.90f), line(0.78f, 0.10f, 0.78f, 0.90f), line(0.22f, 0.50f, 0.78f, 0.50f)))
        add(tpl("I", line(0.30f, 0.12f, 0.70f, 0.12f), line(0.50f, 0.12f, 0.50f, 0.88f), line(0.30f, 0.88f, 0.70f, 0.88f)))
        add(tpl("J", listOf(0.68f to 0.12f, 0.68f to 0.74f, 0.48f to 0.90f, 0.24f to 0.78f)))
        add(tpl("K", line(0.24f, 0.10f, 0.24f, 0.90f), listOf(0.78f to 0.12f, 0.24f to 0.50f, 0.80f to 0.90f)))
        add(tpl("L", listOf(0.22f to 0.10f, 0.22f to 0.88f, 0.80f to 0.88f)))
        add(tpl("M", listOf(0.14f to 0.90f, 0.14f to 0.12f, 0.50f to 0.56f, 0.86f to 0.12f, 0.86f to 0.90f)))
        add(tpl("N", listOf(0.20f to 0.90f, 0.20f to 0.12f, 0.80f to 0.88f, 0.80f to 0.12f)))
        add(tpl("O", arc(0.50f, 0.50f, 0.40f, 0.40f, -90f, 270f, 20)))
        add(tpl("P", line(0.24f, 0.10f, 0.24f, 0.90f), listOf(0.24f to 0.12f, 0.70f to 0.16f, 0.76f to 0.36f, 0.66f to 0.52f, 0.24f to 0.52f)))
        add(tpl("Q", arc(0.48f, 0.46f, 0.36f, 0.36f, -90f, 270f, 18), line(0.56f, 0.62f, 0.86f, 0.92f)))
        add(tpl(
            "R",
            line(0.24f, 0.10f, 0.24f, 0.90f),
            listOf(0.24f to 0.12f, 0.68f to 0.16f, 0.72f to 0.38f, 0.24f to 0.50f, 0.78f to 0.90f),
        ))
        add(tpl("S", listOf(
            0.76f to 0.20f, 0.50f to 0.10f, 0.24f to 0.26f, 0.50f to 0.50f,
            0.78f to 0.72f, 0.50f to 0.90f, 0.22f to 0.78f,
        )))
        add(tpl("T", line(0.16f, 0.12f, 0.84f, 0.12f), line(0.50f, 0.12f, 0.50f, 0.90f)))
        add(tpl("U", listOf(0.20f to 0.12f, 0.20f to 0.70f, 0.50f to 0.90f, 0.80f to 0.70f, 0.80f to 0.12f)))
        add(tpl("V", listOf(0.18f to 0.12f, 0.50f to 0.90f, 0.82f to 0.12f)))
        add(tpl("W", listOf(0.10f to 0.14f, 0.28f to 0.88f, 0.50f to 0.42f, 0.72f to 0.88f, 0.90f to 0.14f)))
        add(tpl("X", line(0.18f, 0.12f, 0.82f, 0.88f), line(0.82f, 0.12f, 0.18f, 0.88f)))
        add(tpl("Y", listOf(0.18f to 0.12f, 0.50f to 0.50f, 0.82f to 0.12f), line(0.50f, 0.50f, 0.50f, 0.90f)))
        add(tpl("Z", listOf(0.18f to 0.14f, 0.82f to 0.14f, 0.18f to 0.86f, 0.82f to 0.86f)))

        // --- Lowercase Latin Letters a–z ---
        add(tpl("a", listOf(
            0.70f to 0.38f, 0.44f to 0.30f, 0.22f to 0.54f, 0.36f to 0.84f,
            0.70f to 0.72f, 0.72f to 0.34f, 0.74f to 0.88f,
        )))
        add(tpl("b", listOf(
            0.24f to 0.10f, 0.24f to 0.88f, 0.24f to 0.52f,
            0.66f to 0.44f, 0.76f to 0.68f, 0.56f to 0.88f, 0.24f to 0.86f,
        )))
        add(tpl("c", arc(0.56f, 0.52f, 0.32f, 0.34f, -45f, -315f, 14)))
        add(tpl("d", listOf(
            0.72f to 0.50f, 0.38f to 0.44f, 0.22f to 0.68f, 0.44f to 0.88f,
            0.72f to 0.76f, 0.72f to 0.10f, 0.72f to 0.88f,
        )))
        add(tpl("e", listOf(
            0.24f to 0.54f, 0.76f to 0.54f, 0.66f to 0.26f, 0.34f to 0.28f,
            0.20f to 0.56f, 0.38f to 0.86f, 0.76f to 0.80f,
        )))
        add(tpl("f", listOf(0.72f to 0.14f, 0.50f to 0.10f, 0.42f to 0.30f, 0.42f to 0.90f), line(0.24f, 0.44f, 0.66f, 0.44f)))
        add(tpl("g", listOf(
            0.72f to 0.34f, 0.42f to 0.20f, 0.22f to 0.42f, 0.44f to 0.58f,
            0.72f to 0.44f, 0.72f to 0.82f, 0.46f to 0.94f, 0.24f to 0.84f,
        )))
        add(tpl("h", listOf(
            0.24f to 0.10f, 0.24f to 0.90f, 0.24f to 0.52f,
            0.54f to 0.40f, 0.74f to 0.54f, 0.74f to 0.90f,
        )))
        add(tpl("i", line(0.50f, 0.36f, 0.50f, 0.90f), listOf(0.48f to 0.14f, 0.52f to 0.18f)))
        add(tpl("j", listOf(0.58f to 0.34f, 0.58f to 0.82f, 0.40f to 0.92f, 0.26f to 0.82f), listOf(0.56f to 0.14f, 0.60f to 0.18f)))
        add(tpl("k", line(0.24f, 0.10f, 0.24f, 0.90f), listOf(0.72f to 0.38f, 0.24f to 0.62f, 0.76f to 0.90f)))
        add(tpl("l", listOf(0.48f to 0.10f, 0.48f to 0.86f, 0.58f to 0.90f)))
        add(tpl("m", listOf(
            0.14f to 0.86f, 0.14f to 0.34f, 0.36f to 0.30f, 0.48f to 0.52f,
            0.48f to 0.86f, 0.48f to 0.46f, 0.72f to 0.30f, 0.86f to 0.50f, 0.86f to 0.86f,
        )))
        add(tpl("n", listOf(0.22f to 0.86f, 0.22f to 0.32f, 0.52f to 0.28f, 0.76f to 0.48f, 0.76f to 0.86f)))
        add(tpl("o", arc(0.50f, 0.54f, 0.32f, 0.32f, -90f, 270f, 18)))
        add(tpl("p", listOf(
            0.24f to 0.22f, 0.24f to 0.92f, 0.24f to 0.30f,
            0.66f to 0.24f, 0.76f to 0.44f, 0.58f to 0.60f, 0.24f to 0.58f,
        )))
        add(tpl("q", listOf(
            0.72f to 0.30f, 0.38f to 0.22f, 0.22f to 0.44f, 0.46f to 0.58f,
            0.72f to 0.48f, 0.72f to 0.92f,
        )))
        add(tpl("r", listOf(0.28f to 0.88f, 0.28f to 0.30f, 0.48f to 0.24f, 0.74f to 0.32f)))
        add(tpl("s", listOf(
            0.70f to 0.32f, 0.48f to 0.22f, 0.28f to 0.38f, 0.52f to 0.56f,
            0.72f to 0.72f, 0.48f to 0.86f, 0.26f to 0.78f,
        )))
        add(tpl("t", listOf(0.46f to 0.10f, 0.46f to 0.80f, 0.66f to 0.88f), line(0.24f, 0.36f, 0.70f, 0.36f)))
        add(tpl("u", listOf(0.22f to 0.30f, 0.22f to 0.74f, 0.46f to 0.88f, 0.72f to 0.70f, 0.74f to 0.30f, 0.76f to 0.88f)))
        add(tpl("v", listOf(0.22f to 0.30f, 0.50f to 0.86f, 0.78f to 0.30f)))
        add(tpl("w", listOf(0.12f to 0.32f, 0.28f to 0.86f, 0.50f to 0.48f, 0.72f to 0.86f, 0.88f to 0.32f)))
        add(tpl("x", line(0.22f, 0.30f, 0.78f, 0.86f), line(0.78f, 0.30f, 0.22f, 0.86f)))
        add(tpl("y", listOf(0.22f to 0.26f, 0.48f to 0.60f), listOf(0.78f to 0.26f, 0.32f to 0.92f)))
        add(tpl("z", listOf(0.22f to 0.32f, 0.78f to 0.32f, 0.22f to 0.86f, 0.78f to 0.86f)))
    }

    companion object {
        internal const val RESAMPLE_COUNT = 32
    }
}
