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

package dev.patrickgold.florisboard.ime.text.gestures

import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure-Kotlin geometry snapshot for a single alphabetic key on the active keyboard layout.
 * Has no Android framework dependencies so gesture matching and key-path extraction run
 * identically on-device and in JVM unit tests.
 */
data class GlideKeyGeometry(
    val code: Int,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
)

/**
 * Pure-Kotlin 2D touch polyline with exact monotonic arc-length resampling and bounding-box
 * normalization.
 */
class GlideGesturePath(
    private val xs: FloatArray = FloatArray(MAX_SIZE),
    private val ys: FloatArray = FloatArray(MAX_SIZE),
    private var size: Int = 0,
) {
    companion object {
        const val MAX_SIZE: Int = 500

        fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
            return sqrt((x1 - x2).pow(2) + (y1 - y2).pow(2))
        }

        fun generateIdealPaths(
            word: String,
            keysByCode: Map<Int, GlideKeyGeometry>,
        ): List<GlideGesturePath> {
            val ideal = GlideGesturePath()
            val idealWithLoops = GlideGesturePath()
            var previousLetter = '\u0000'
            var hasLoops = false

            for (c in word) {
                val lc = Character.toLowerCase(c)
                var key = keysByCode[lc.code]
                if (key == null) {
                    val baseChar = Normalizer.normalize(lc.toString(), Normalizer.Form.NFD)[0]
                    key = keysByCode[baseChar.code] ?: continue
                }

                if (previousLetter == lc) {
                    val dx = key.width / 4.0f
                    val dy = key.height / 4.0f
                    idealWithLoops.addPoint(key.centerX + dx, key.centerY + dy)
                    idealWithLoops.addPoint(key.centerX + dx, key.centerY - dy)
                    idealWithLoops.addPoint(key.centerX - dx, key.centerY - dy)
                    idealWithLoops.addPoint(key.centerX - dx, key.centerY + dy)
                    hasLoops = true
                    ideal.addPoint(key.centerX, key.centerY)
                } else {
                    ideal.addPoint(key.centerX, key.centerY)
                    idealWithLoops.addPoint(key.centerX, key.centerY)
                }
                previousLetter = lc
            }
            return if (hasLoops) listOf(ideal, idealWithLoops) else listOf(ideal)
        }
    }

    val isEmpty: Boolean
        get() = size == 0

    val pointCount: Int
        get() = size

    fun addPoint(x: Float, y: Float) {
        if (size >= MAX_SIZE) return
        xs[size] = x
        ys[size] = y
        size += 1
    }

    fun addPointFiltered(x: Float, y: Float, minDistanceSquared: Float) {
        if (size == 0) {
            addPoint(x, y)
            return
        }
        val dx = xs[size - 1] - x
        val dy = ys[size - 1] - y
        if (dx * dx + dy * dy > minDistanceSquared) {
            addPoint(x, y)
        }
    }

    /**
     * Appends the final lift-off point even when it lies within the regular move threshold,
     * preventing end-key clipping when a gesture ends shortly after the previous move sample.
     */
    fun addFinalPointIfDistinct(x: Float, y: Float) {
        if (size == 0) {
            addPoint(x, y)
            return
        }
        val dx = xs[size - 1] - x
        val dy = ys[size - 1] - y
        if (dx * dx + dy * dy > 1.0f) {
            addPoint(x, y)
        }
    }

    /**
     * Resamples this polyline into [numPoints] uniformly spaced points along exact cumulative
     * arc length, preserving exact start and end coordinates with zero cumulative drift.
     */
    fun resample(numPoints: Int): GlideGesturePath {
        val out = GlideGesturePath()
        if (size == 0 || numPoints <= 0) return out

        val cumulative = FloatArray(size)
        var totalLength = 0.0f
        for (i in 1 until size) {
            totalLength += distance(xs[i - 1], ys[i - 1], xs[i], ys[i])
            cumulative[i] = totalLength
        }
        if (size == 1 || totalLength < 1e-4f) {
            for (i in 0 until numPoints) {
                out.addPoint(xs[0], ys[0])
            }
            return out
        }
        if (numPoints == 1) {
            out.addPoint(xs[0], ys[0])
            return out
        }

        val step = totalLength / (numPoints - 1)
        var seg = 0
        for (k in 0 until numPoints) {
            val target = if (k == numPoints - 1) totalLength else step * k
            while (seg + 1 < size - 1 && cumulative[seg + 1] < target) {
                seg++
            }
            val d0 = cumulative[seg]
            val segLen = cumulative[seg + 1] - d0
            val t = if (segLen < 1e-6f) 0.0f else ((target - d0) / segLen).coerceIn(0.0f, 1.0f)
            val x = xs[seg] + (xs[seg + 1] - xs[seg]) * t
            val y = ys[seg] + (ys[seg + 1] - ys[seg]) * t
            out.addPoint(x, y)
        }
        return out
    }

    fun normalizeByBoxSide(): GlideGesturePath {
        val normalized = GlideGesturePath()
        if (size == 0) return normalized

        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY

        for (i in 0 until size) {
            maxX = max(xs[i], maxX)
            maxY = max(ys[i], maxY)
            minX = min(xs[i], minX)
            minY = min(ys[i], minY)
        }

        val width = maxX - minX
        val height = maxY - minY
        val longestSide = max(max(width, height), 0.00001f)
        val centroidX = (width / 2f + minX) / longestSide
        val centroidY = (height / 2f + minY) / longestSide

        for (i in 0 until size) {
            normalized.addPoint(xs[i] / longestSide - centroidX, ys[i] / longestSide - centroidY)
        }
        return normalized
    }

    fun getFirstX(): Float = xs.getOrElse(0) { 0f }
    fun getFirstY(): Float = ys.getOrElse(0) { 0f }
    fun getLastX(): Float = xs.getOrElse(size - 1) { 0f }
    fun getLastY(): Float = ys.getOrElse(size - 1) { 0f }

    fun getLength(): Float {
        var length = 0f
        for (i in 1 until size) {
            length += distance(xs[i - 1], ys[i - 1], xs[i], ys[i])
        }
        return length
    }

    fun clear() {
        size = 0
    }

    fun getX(i: Int): Float = xs.getOrElse(i) { 0f }
    fun getY(i: Int): Float = ys.getOrElse(i) { 0f }

    fun clone(): GlideGesturePath = GlideGesturePath(xs.clone(), ys.clone(), size)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as GlideGesturePath
        if (size != other.size) return false
        for (i in 0 until size) {
            if (xs[i] != other.xs[i] || ys[i] != other.ys[i]) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = size
        for (i in 0 until size) {
            result = 31 * result + xs[i].toBits()
            result = 31 * result + ys[i].toBits()
        }
        return result
    }
}

/**
 * Pure-Kotlin statistical glide matcher combining:
 * - letter-only key filtering (ignoring digit rows and punctuation),
 * - extremity and length pruning with explicit start/end key proximity likelihood,
 * - exact arc-length resampling and calibrated shape/location/frequency log-space scoring,
 * - corner-based Ramer-Douglas-Peucker key-path extraction (ignoring straight pass-through keys)
 *   with optional OOV geometric scoring.
 */
class GlideGestureMatcher(
    keys: List<GlideKeyGeometry>,
    words: List<String>,
    private val frequencyProvider: (String) -> Double,
) {
    companion object {
        private const val PRUNING_LENGTH_THRESHOLD = 8.42
        private const val SAMPLING_POINTS = 200
        private const val SHAPE_STD = 16.0
        private const val LOCATION_STD = 0.38
        private const val EXTREMITY_STD = 0.55
        private const val FREQ_WEIGHT = 0.45
        private const val SCORE_TEMPERATURE = 3.0
        private const val OOV_FALLBACK_PRIOR = 0.06
        private const val RDP_EPSILON_FACTOR = 0.42f
        private const val MIN_CORNER_COS = 0.85f
    }

    val letterKeys: List<GlideKeyGeometry>
    val keysByCode: Map<Int, GlideKeyGeometry>
    val keyRadius: Float
    val distanceThresholdPx: Int

    private val wordTree: Map<Pair<Int, Int>, List<String>>
    private val cachedIdealLength = ConcurrentHashMap<String, Float>()

    init {
        val filtered = ArrayList<GlideKeyGeometry>(keys.size)
        val byCode = HashMap<Int, GlideKeyGeometry>(keys.size * 2)
        for (k in keys) {
            if (k.width <= 0f || k.height <= 0f) continue
            val lc = Character.toLowerCase(k.code)
            if (!Character.isLetter(lc)) continue
            val normalized = if (lc == k.code) k else k.copy(code = lc)
            if (lc !in byCode) {
                byCode[lc] = normalized
                filtered.add(normalized)
            }
        }
        letterKeys = filtered
        keysByCode = byCode

        val medianWidth = medianOf(filtered.map { it.width })
        val medianHeight = medianOf(filtered.map { it.height })
        keyRadius = min(medianWidth, medianHeight)
        distanceThresholdPx = (medianWidth / 8.0f).toInt().coerceAtLeast(1)

        val tree = HashMap<Pair<Int, Int>, ArrayList<String>>(512)
        for (word in words) {
            val pair = firstLastKeyPair(word, byCode) ?: continue
            tree.getOrPut(pair) { ArrayList() }.add(word)
        }
        wordTree = tree
    }

    val isReady: Boolean
        get() = letterKeys.isNotEmpty() && keyRadius > 0f && wordTree.isNotEmpty()

    /**
     * Extracts a compact lowercase ASCII (`a..z`) key path anchored at the start, genuine
     * direction-change turns/reversals, and end of [gesture]. Straight pass-through keys
     * crossed between corners (such as `s` on `a -> r` in `ghar`) are excluded.
     */
    fun extractKeyPath(gesture: GlideGesturePath): String? {
        val n = gesture.pointCount
        if (n == 0 || letterKeys.isEmpty() || keyRadius <= 0f) return null

        val sx = FloatArray(n)
        val sy = FloatArray(n)
        sx[0] = gesture.getX(0)
        sy[0] = gesture.getY(0)
        for (i in 1 until n - 1) {
            sx[i] = 0.2f * gesture.getX(i - 1) + 0.6f * gesture.getX(i) + 0.2f * gesture.getX(i + 1)
            sy[i] = 0.2f * gesture.getY(i - 1) + 0.6f * gesture.getY(i) + 0.2f * gesture.getY(i + 1)
        }
        if (n > 1) {
            sx[n - 1] = gesture.getX(n - 1)
            sy[n - 1] = gesture.getY(n - 1)
        }

        val rdp = rdpIndices(sx, sy, n, epsilon = RDP_EPSILON_FACTOR * keyRadius)
        if (rdp.isEmpty()) return null

        val corners = ArrayList<Int>(rdp.size)
        corners.add(rdp[0])
        for (k in 1 until rdp.size - 1) {
            val prevIdx = corners[corners.lastIndex]
            val curIdx = rdp[k]
            val nextIdx = rdp[k + 1]
            val v1x = sx[curIdx] - sx[prevIdx]
            val v1y = sy[curIdx] - sy[prevIdx]
            val v2x = sx[nextIdx] - sx[curIdx]
            val v2y = sy[nextIdx] - sy[curIdx]
            val l1 = sqrt(v1x * v1x + v1y * v1y)
            val l2 = sqrt(v2x * v2x + v2y * v2y)
            if (l1 < 1e-4f || l2 < 1e-4f) continue
            val cosAngle = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1.0f, 1.0f)
            if (cosAngle <= MIN_CORNER_COS) {
                corners.add(curIdx)
            }
        }
        if (rdp.size > 1 && corners[corners.lastIndex] != rdp[rdp.lastIndex]) {
            corners.add(rdp[rdp.lastIndex])
        }

        val sb = StringBuilder(corners.size)
        for (idx in corners) {
            val code = findClosestKeyCode(sx[idx], sy[idx]) ?: continue
            if (code !in 'a'.code..'z'.code) continue
            val ch = code.toChar()
            if (sb.isEmpty() || sb[sb.length - 1] != ch) {
                sb.append(ch)
            }
        }
        val token = sb.toString()
        return token.takeIf { it.length in 2..20 }
    }

    /**
     * Ranks up to [maxSuggestionCount] vocabulary hypotheses against [gesture]. When
     * [includeKeyPathFallback] is `true`, an out-of-vocabulary corner-extracted key path is
     * scored with the same geometric likelihood using a conservative OOV prior so unseen
     * words can beat poor dictionary mismatches without displacing accurate dictionary hits.
     */
    fun match(
        gesture: GlideGesturePath,
        maxSuggestionCount: Int,
        includeKeyPathFallback: Boolean = false,
        precomputedKeyPath: String? = null,
    ): List<ScoredGlideHypothesis> {
        if (gesture.isEmpty || maxSuggestionCount <= 0 || !isReady) return emptyList()

        val userGesture = gesture.resample(SAMPLING_POINTS)
        if (userGesture.isEmpty) return emptyList()
        val normalizedUser = userGesture.normalizeByBoxSide()
        val userFirstX = gesture.getFirstX()
        val userFirstY = gesture.getFirstY()
        val userLastX = gesture.getLastX()
        val userLastY = gesture.getLastY()
        val userLength = gesture.getLength()

        val startKeys = findNClosestKeyCodes(userFirstX, userFirstY, 2)
        val endKeys = findNClosestKeyCodes(userLastX, userLastY, 2)

        val seenWords = HashSet<String>(256)
        val remainingWords = ArrayList<String>(256)
        val maxLenDiff = PRUNING_LENGTH_THRESHOLD * keyRadius

        for (sk in startKeys) {
            for (ek in endKeys) {
                val bucket = wordTree[sk to ek] ?: continue
                for (word in bucket) {
                    if (!seenWords.add(word)) continue
                    val idealLen = cachedIdealLength.getOrPut(word) {
                        val paths = GlideGesturePath.generateIdealPaths(word, keysByCode)
                        paths.firstOrNull()?.getLength() ?: 0f
                    }
                    if (abs(userLength - idealLen) < maxLenDiff) {
                        remainingWords.add(word)
                    } else if (hasConsecutiveDuplicate(word)) {
                        val paths = GlideGesturePath.generateIdealPaths(word, keysByCode)
                        if (paths.size > 1 && abs(userLength - paths[1].getLength()) < maxLenDiff) {
                            remainingWords.add(word)
                        }
                    }
                }
            }
        }

        val locSigma = (LOCATION_STD * keyRadius).coerceAtLeast(1.0)
        val extSigma = (EXTREMITY_STD * keyRadius).coerceAtLeast(1.0)

        val candidates = ArrayList<String>(maxSuggestionCount + 1)
        val candidateLogScores = ArrayList<Double>(maxSuggestionCount + 1)

        fun insertScored(word: String, logScore: Double) {
            if (!logScore.isFinite()) return
            var insertIndex = 0
            var duplicateIndex = Int.MAX_VALUE
            while (insertIndex < candidateLogScores.size && candidateLogScores[insertIndex] >= logScore) {
                if (candidates[insertIndex].contentEquals(word)) {
                    duplicateIndex = insertIndex
                }
                insertIndex++
            }
            if (insertIndex < maxSuggestionCount && insertIndex <= duplicateIndex) {
                if (duplicateIndex < Int.MAX_VALUE) {
                    candidateLogScores.removeAt(duplicateIndex)
                    candidates.removeAt(duplicateIndex)
                } else {
                    val laterDup = candidates.indexOf(word)
                    if (laterDup >= 0) {
                        candidateLogScores.removeAt(laterDup)
                        candidates.removeAt(laterDup)
                    }
                }
                candidateLogScores.add(insertIndex, logScore)
                candidates.add(insertIndex, word)
                if (candidateLogScores.size > maxSuggestionCount) {
                    candidateLogScores.removeAt(maxSuggestionCount)
                    candidates.removeAt(maxSuggestionCount)
                }
            }
        }

        fun evaluateWord(word: String, wordWeight: Double) {
            val idealPaths = GlideGesturePath.generateIdealPaths(word, keysByCode)
            val freq = max(255.0 * wordWeight, 0.01)
            val logFreq = FREQ_WEIGHT * ln(freq)

            for (ideal in idealPaths) {
                if (ideal.isEmpty) continue
                val wordGesture = ideal.resample(SAMPLING_POINTS)
                if (wordGesture.isEmpty) continue
                val normalizedIdeal = wordGesture.normalizeByBoxSide()
                val shapeDist = calcShapeDistance(normalizedIdeal, normalizedUser).toDouble()
                val locDist = calcLocationDistance(wordGesture, userGesture).toDouble()
                if (!shapeDist.isFinite() || !locDist.isFinite()) continue

                val startDist = GlideGesturePath.distance(
                    ideal.getFirstX(), ideal.getFirstY(), userFirstX, userFirstY,
                ).toDouble()
                val endDist = GlideGesturePath.distance(
                    ideal.getLastX(), ideal.getLastY(), userLastX, userLastY,
                ).toDouble()

                val logShape = -0.5 * (shapeDist / SHAPE_STD).pow(2.0)
                val logLoc = -0.5 * (locDist / locSigma).pow(2.0)
                val logExt = -0.5 * (startDist / extSigma).pow(2.0) - 0.5 * (endDist / extSigma).pow(2.0)
                insertScored(word, logShape + logLoc + logExt + logFreq)
            }
        }

        for (i in remainingWords.indices) {
            val word = remainingWords[i]
            evaluateWord(word, frequencyProvider(word))
        }

        if (includeKeyPathFallback) {
            val fallback = precomputedKeyPath ?: extractKeyPath(gesture)
            if (fallback != null && fallback !in seenWords && fallback.all { it.code in keysByCode }) {
                evaluateWord(fallback, OOV_FALLBACK_PRIOR)
            }
        }

        if (candidates.isEmpty()) return emptyList()
        val bestLog = candidateLogScores.first()
        return candidates.indices.map { idx ->
            val rel = exp((candidateLogScores[idx] - bestLog) / SCORE_TEMPERATURE).coerceIn(0.05, 1.0)
            ScoredGlideHypothesis(word = candidates[idx], geometricScore = rel)
        }
    }

    private fun findClosestKeyCode(x: Float, y: Float): Int? {
        var bestCode: Int? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        for (key in letterKeys) {
            val dx = key.centerX - x
            val dy = key.centerY - y
            val dSq = dx * dx + dy * dy
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                bestCode = key.code
            }
        }
        return bestCode
    }

    private fun findNClosestKeyCodes(x: Float, y: Float, n: Int): IntArray {
        val count = min(n, letterKeys.size)
        if (count <= 0) return IntArray(0)
        val bestCodes = IntArray(count)
        val bestDists = FloatArray(count) { Float.POSITIVE_INFINITY }
        for (key in letterKeys) {
            val dx = key.centerX - x
            val dy = key.centerY - y
            val dSq = dx * dx + dy * dy
            var pos = -1
            for (j in 0 until count) {
                if (dSq < bestDists[j]) {
                    pos = j
                    break
                }
            }
            if (pos >= 0) {
                for (j in count - 1 downTo pos + 1) {
                    bestDists[j] = bestDists[j - 1]
                    bestCodes[j] = bestCodes[j - 1]
                }
                bestDists[pos] = dSq
                bestCodes[pos] = key.code
            }
        }
        return bestCodes
    }

    private fun calcLocationDistance(g1: GlideGesturePath, g2: GlideGesturePath): Float {
        var total = 0.0f
        for (i in 0 until SAMPLING_POINTS) {
            total += abs(g1.getX(i) - g2.getX(i)) + abs(g1.getY(i) - g2.getY(i))
        }
        return total / SAMPLING_POINTS / 2.0f
    }

    private fun calcShapeDistance(g1: GlideGesturePath, g2: GlideGesturePath): Float {
        var total = 0.0f
        for (i in 0 until SAMPLING_POINTS) {
            total += GlideGesturePath.distance(g1.getX(i), g1.getY(i), g2.getX(i), g2.getY(i))
        }
        return total
    }

    private fun firstLastKeyPair(word: String, byCode: Map<Int, GlideKeyGeometry>): Pair<Int, Int>? {
        if (word.isEmpty()) return null
        val firstLetter = Character.toLowerCase(word[0])
        val lastLetter = Character.toLowerCase(word[word.length - 1])
        val firstBase = Normalizer.normalize(firstLetter.toString(), Normalizer.Form.NFD)[0]
        val lastBase = Normalizer.normalize(lastLetter.toString(), Normalizer.Form.NFD)[0]
        val firstKey = byCode[firstBase.code] ?: return null
        val lastKey = byCode[lastBase.code] ?: return null
        return firstKey.code to lastKey.code
    }

    private fun hasConsecutiveDuplicate(word: String): Boolean {
        for (i in 1 until word.length) {
            if (word[i] == word[i - 1]) return true
        }
        return false
    }

    private fun medianOf(values: List<Float>): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.sorted()
        return sorted[sorted.size / 2]
    }

    private fun rdpIndices(xs: FloatArray, ys: FloatArray, n: Int, epsilon: Float): IntArray {
        if (n <= 2) return IntArray(n) { it }
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        val stackLo = IntArray(n * 2)
        val stackHi = IntArray(n * 2)
        var top = 0
        stackLo[top] = 0
        stackHi[top] = n - 1
        top++

        while (top > 0) {
            top--
            val lo = stackLo[top]
            val hi = stackHi[top]
            if (hi <= lo + 1) continue
            val ax = xs[lo]
            val ay = ys[lo]
            val bx = xs[hi]
            val by = ys[hi]
            var maxDist = -1.0f
            var maxIdx = -1
            for (i in lo + 1 until hi) {
                val d = pointToSegmentDistance(xs[i], ys[i], ax, ay, bx, by)
                if (d > maxDist) {
                    maxDist = d
                    maxIdx = i
                }
            }
            if (maxDist > epsilon && maxIdx > lo) {
                keep[maxIdx] = true
                stackLo[top] = lo
                stackHi[top] = maxIdx
                top++
                stackLo[top] = maxIdx
                stackHi[top] = hi
                top++
            }
        }

        var count = 0
        for (i in 0 until n) if (keep[i]) count++
        val result = IntArray(count)
        var pos = 0
        for (i in 0 until n) if (keep[i]) result[pos++] = i
        return result
    }

    private fun pointToSegmentDistance(
        px: Float, py: Float,
        ax: Float, ay: Float,
        bx: Float, by: Float,
    ): Float {
        val vx = bx - ax
        val vy = by - ay
        val wx = px - ax
        val wy = py - ay
        val lenSq = vx * vx + vy * vy
        if (lenSq < 1e-6f) {
            return sqrt(wx * wx + wy * wy)
        }
        val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0.0f, 1.0f)
        val projX = ax + t * vx
        val projY = ay + t * vy
        val dx = px - projX
        val dy = py - projY
        return sqrt(dx * dx + dy * dy)
    }
}
