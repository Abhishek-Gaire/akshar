/*
 * Copyright (C) 2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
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

import android.content.Context
import androidx.collection.LruCache
import androidx.collection.SparseArrayCompat
import androidx.collection.set
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.keyboard.CaseSelector
import dev.patrickgold.florisboard.ime.keyboard.KeyData
import dev.patrickgold.florisboard.ime.nlp.nepali.AksharLinguisticsStore
import dev.patrickgold.florisboard.ime.text.key.KeyCode
import dev.patrickgold.florisboard.ime.text.keyboard.TextKey
import dev.patrickgold.florisboard.nlpManager
import java.text.Normalizer
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private fun TextKey.baseCode(): Int {
    val direct = when (val keyData = data) {
        is KeyData -> keyData.code
        is CaseSelector -> (keyData.lower as? KeyData)?.code ?: KeyCode.UNSPECIFIED
        else -> KeyCode.UNSPECIFIED
    }
    if (direct > KeyCode.SPACE) {
        return Character.toLowerCase(direct)
    }
    val computed = computedData.code
    return if (computed > KeyCode.SPACE) Character.toLowerCase(computed) else direct
}

/**
 * Classifies gestures by comparing them with an "ideal gesture" in numerically stable log-space
 * (avoiding Float underflow on long English/Romanized Nepali words such as `kathmandu` and
 * `dhanyabad`) and emits normalized [ScoredGlideHypothesis] candidates for downstream
 * transliteration fusion or English bigram reranking.
 *
 * Based on Étienne Desticourt's write-up at https://github.com/AnySoftKeyboard/AnySoftKeyboard/pull/1870
 */
class StatisticalGlideTypingClassifier(context: Context) : GlideTypingClassifier {
    private val nlpManager by context.nlpManager()

    private val gestureLock = Any()
    private val classifierLock = Any()

    private val gesture = Gesture()
    private var keysByCharacter: SparseArrayCompat<TextKey> = SparseArrayCompat()
    private var words: List<String> = emptyList()
    private var keys: ArrayList<TextKey> = arrayListOf()
    private var pruner: Pruner? = null
    private var wordDataSubtype: Subtype? = null
    private var wordDataSize: Int = 0
    private var wordDataIncludesPersonal: Boolean = false
    private var wordDataOverlayVersion: Long = -1L
    private var layoutSubtype: Subtype? = null
    private var layoutGeometrySignature: Long = 0L
    @Volatile
    private var currentSubtype: Subtype? = null

    val ready: Boolean
        get() = synchronized(classifierLock) {
            currentSubtype != null &&
                currentSubtype == layoutSubtype &&
                wordDataSubtype == layoutSubtype &&
                words.isNotEmpty() &&
                pruner != null
        }

    private data class PrunerCacheKey(
        val subtypeId: Long,
        val geometrySignature: Long,
        val includesPersonal: Boolean,
        val overlayVersion: Long,
    )

    private data class SuggestionCacheKey(
        val gesture: Gesture,
        val maxSuggestionCount: Int,
        val includesPersonal: Boolean,
        val overlayVersion: Long,
    )

    private val prunerCache = LruCache<PrunerCacheKey, Pruner>(PRUNER_CACHE_SIZE)

    // Word-list version: changes only when personal words or shortcuts change, so committing a
    // word (usage learning) never forces a vocabulary and pruner rebuild on the next swipe.
    private fun currentOverlayVersion(includePersonalData: Boolean): Long =
        if (includePersonalData) AksharLinguisticsStore.userOverlay.snapshot.vocabularyVersion else -1L

    /**
     * The minimum distance squared between points to be added to a gesture.
     */
    @Volatile
    private var distanceThresholdSquared = 0

    companion object {
        private const val PRUNING_LENGTH_THRESHOLD = 8.42
        private const val SAMPLING_POINTS: Int = 200
        private const val SHAPE_STD = 22.08
        private const val LOCATION_STD = 0.5109
        private const val SUGGESTION_CACHE_SIZE = 5
        private const val PRUNER_CACHE_SIZE = 6
        private const val SCORE_TEMPERATURE = 6.0
    }

    override fun addGesturePoint(position: GlideTypingGesture.Detector.Position) {
        synchronized(gestureLock) {
            if (!gesture.isEmpty) {
                val dx = gesture.getLastX() - position.x
                val dy = gesture.getLastY() - position.y
                if (dx * dx + dy * dy > distanceThresholdSquared) {
                    gesture.addPoint(position.x, position.y)
                }
            } else {
                gesture.addPoint(position.x, position.y)
            }
        }
    }

    fun snapshotGesture(): Gesture = synchronized(gestureLock) {
        gesture.clone()
    }

    override fun setLayout(keyViews: List<TextKey>, subtype: Subtype) {
        val validKeys = keyViews.filter { it.visibleBounds.width > 0f && it.visibleBounds.height > 0f }
        if (validKeys.isEmpty()) return

        val geomSig = computeGeometrySignature(validKeys)
        val includePersonalData = nlpManager.currentPrivacyDecision().canUsePersonalData
        val loadedWords = nlpManager.getListOfWords(subtype, canUsePersonalData = includePersonalData)
        val overlayVersion = currentOverlayVersion(includePersonalData)

        synchronized(classifierLock) {
            val wordsChanged = wordDataSubtype != subtype ||
                wordDataIncludesPersonal != includePersonalData ||
                wordDataOverlayVersion != overlayVersion ||
                loadedWords.size != wordDataSize
            if (loadedWords.isNotEmpty() && wordsChanged) {
                this.words = loadedWords
                this.wordDataSubtype = subtype
                this.wordDataSize = loadedWords.size
                this.wordDataIncludesPersonal = includePersonalData
                this.wordDataOverlayVersion = overlayVersion
            }

            val layoutChanged = layoutSubtype != subtype || layoutGeometrySignature != geomSig
            if (!layoutChanged && !wordsChanged && pruner != null) {
                return
            }

            if (layoutChanged) {
                keysByCharacter.clear()
                keys.clear()
                validKeys.forEach {
                    val code = it.baseCode()
                    if (code > KeyCode.SPACE) {
                        keysByCharacter[code] = it
                        keys.add(it)
                    }
                }
                layoutSubtype = subtype
                layoutGeometrySignature = geomSig
                val threshold = (validKeys.first().visibleBounds.width / 4f).toInt().coerceAtLeast(1)
                distanceThresholdSquared = threshold * threshold
            }

            if (wordDataSubtype == layoutSubtype && this.words.isNotEmpty() && keys.isNotEmpty()) {
                initializePrunerLocked(invalidateCache = layoutChanged || wordsChanged)
                lruSuggestionCache.evictAll()
            }
        }
    }

    override fun setWordData(subtype: Subtype) {
        ensureWordData(subtype, includePersonalData = nlpManager.currentPrivacyDecision().canUsePersonalData)
    }

    fun ensureWordData(subtype: Subtype, includePersonalData: Boolean) {
        val currentVersion = currentOverlayVersion(includePersonalData)
        val needsReload = synchronized(classifierLock) {
            wordDataSubtype != subtype ||
                wordDataIncludesPersonal != includePersonalData ||
                wordDataOverlayVersion != currentVersion ||
                words.isEmpty()
        }
        if (!needsReload) return
        val loadedWords = nlpManager.getListOfWords(subtype, canUsePersonalData = includePersonalData)
        if (loadedWords.isEmpty()) return
        val loadedVersion = currentOverlayVersion(includePersonalData)
        synchronized(classifierLock) {
            val wordsChanged = wordDataSubtype != subtype ||
                wordDataIncludesPersonal != includePersonalData ||
                wordDataOverlayVersion != loadedVersion ||
                loadedWords.size != wordDataSize
            if (!wordsChanged) {
                return
            }
            this.words = loadedWords
            this.wordDataSubtype = subtype
            this.wordDataSize = loadedWords.size
            this.wordDataIncludesPersonal = includePersonalData
            this.wordDataOverlayVersion = loadedVersion
            if (wordDataSubtype == layoutSubtype && keys.isNotEmpty()) {
                initializePrunerLocked(invalidateCache = true)
                lruSuggestionCache.evictAll()
            }
        }
    }

    private fun computeGeometrySignature(keyViews: List<TextKey>): Long {
        var acc = keyViews.size.toLong() * 31L
        val first = keyViews.first().visibleBounds
        val last = keyViews.last().visibleBounds
        acc = acc * 31L + first.width.roundToInt()
        acc = acc * 31L + first.height.roundToInt()
        acc = acc * 31L + last.right.roundToInt()
        acc = acc * 31L + last.bottom.roundToInt()
        return acc
    }

    private fun initializePrunerLocked(invalidateCache: Boolean) {
        val activeSubtype = this.layoutSubtype ?: return
        val cacheKey = PrunerCacheKey(
            subtypeId = activeSubtype.id,
            geometrySignature = layoutGeometrySignature,
            includesPersonal = wordDataIncludesPersonal,
            overlayVersion = wordDataOverlayVersion,
        )
        val cached = if (invalidateCache) null else prunerCache.get(cacheKey)
        if (cached == null) {
            val created = Pruner(PRUNING_LENGTH_THRESHOLD, this.words, keysByCharacter)
            this.pruner = created
            prunerCache.put(cacheKey, created)
        } else {
            this.pruner = cached
        }
        this.currentSubtype = activeSubtype
    }

    override fun initGestureFromPointerData(pointerData: GlideTypingGesture.Detector.PointerData) {
        synchronized(gestureLock) {
            for (position in pointerData.positions) {
                if (!gesture.isEmpty) {
                    val dx = gesture.getLastX() - position.x
                    val dy = gesture.getLastY() - position.y
                    if (dx * dx + dy * dy > distanceThresholdSquared) {
                        gesture.addPoint(position.x, position.y)
                    }
                } else {
                    gesture.addPoint(position.x, position.y)
                }
            }
        }
    }

    private val lruSuggestionCache =
        LruCache<SuggestionCacheKey, List<ScoredGlideHypothesis>>(SUGGESTION_CACHE_SIZE)

    override fun getSuggestions(maxSuggestionCount: Int, gestureCompleted: Boolean): List<String> {
        val includePersonalData = nlpManager.currentPrivacyDecision().canUsePersonalData
        return getScoredSuggestionsForGesture(
            gestureSnapshot = snapshotGesture(),
            maxSuggestionCount = maxSuggestionCount,
            includePersonalData = includePersonalData,
        ).map { it.word }
    }

    fun getScoredSuggestionsForGesture(
        gestureSnapshot: Gesture,
        maxSuggestionCount: Int,
        includePersonalData: Boolean = true,
    ): List<ScoredGlideHypothesis> {
        if (gestureSnapshot.isEmpty || maxSuggestionCount <= 0) return emptyList()
        val overlayVersion = currentOverlayVersion(includePersonalData)
        val cacheKey = SuggestionCacheKey(gestureSnapshot, maxSuggestionCount, includePersonalData, overlayVersion)
        lruSuggestionCache.get(cacheKey)?.let { return it }
        val computed = unCachedGetScoredSuggestions(gestureSnapshot, maxSuggestionCount, includePersonalData)
        lruSuggestionCache.put(
            SuggestionCacheKey(gestureSnapshot.clone(), maxSuggestionCount, includePersonalData, overlayVersion),
            computed,
        )
        return computed
    }

    /**
     * Extracts a compact sequence of distinct ASCII letters (`a..z`) anchored at the start,
     * direction-change turns, and end of [gestureSnapshot]. Used as an OOV transliteration
     * fallback on Romanized Nepali when a swiped proper noun or chat spelling is outside the
     * static swipe dictionary.
     */
    fun extractKeyPathFallback(gestureSnapshot: Gesture): String? = synchronized(classifierLock) {
        if (gestureSnapshot.isEmpty || keys.isEmpty()) return@synchronized null
        val sampled = gestureSnapshot.resample(32)
        if (sampled.isEmpty) return@synchronized null
        val rawSeq = ArrayList<Pair<Char, Int>>(16)
        for (i in 0 until sampled.pointCount) {
            val code = findClosestKeyCode(sampled.getX(i), sampled.getY(i), keys) ?: continue
            if (code !in 'a'.code..'z'.code) continue
            val ch = code.toChar()
            if (rawSeq.isNotEmpty() && rawSeq.last().first == ch) {
                rawSeq[rawSeq.lastIndex] = ch to (rawSeq.last().second + 1)
            } else {
                rawSeq.add(ch to 1)
            }
        }
        if (rawSeq.isEmpty()) return@synchronized null
        val sb = StringBuilder(rawSeq.size)
        for ((idx, pair) in rawSeq.withIndex()) {
            val (ch, dwell) = pair
            if (idx == 0 || idx == rawSeq.lastIndex || dwell >= 2) {
                sb.append(ch)
            }
        }
        val token = sb.toString()
        token.takeIf { it.length in 2..20 }
    }

    private fun unCachedGetScoredSuggestions(
        gestureSnapshot: Gesture,
        maxSuggestionCount: Int,
        includePersonalData: Boolean,
    ): List<ScoredGlideHypothesis> {
        val activePruner: Pruner
        val activeKeys: List<TextKey>
        val activeKeyMap: SparseArrayCompat<TextKey>
        val activeSubtype: Subtype
        synchronized(classifierLock) {
            activePruner = pruner ?: return emptyList()
            activeSubtype = currentSubtype ?: return emptyList()
            if (keys.isEmpty()) return emptyList()
            activeKeys = ArrayList(keys)
            activeKeyMap = keysByCharacter.clone()
        }

        val key = activeKeys.firstOrNull() ?: return emptyList()
        val radius = min(key.visibleBounds.height, key.visibleBounds.width)
        if (radius <= 0f) return emptyList()

        val userGesture = gestureSnapshot.resample(SAMPLING_POINTS)
        if (userGesture.isEmpty) return emptyList()
        val normalizedUserGesture: Gesture = userGesture.normalizeByBoxSide()

        var remainingWords = activePruner.pruneByExtremities(gestureSnapshot, activeKeys)
        remainingWords = activePruner.pruneByLength(gestureSnapshot, remainingWords, activeKeyMap, activeKeys)
        if (remainingWords.isEmpty()) return emptyList()

        val candidates = ArrayList<String>(maxSuggestionCount + 1)
        val candidateLogScores = ArrayList<Double>(maxSuggestionCount + 1)
        val locSigma = (LOCATION_STD * radius).coerceAtLeast(1.0)

        for (i in remainingWords.indices) {
            val word = remainingWords[i]
            val idealGestures = Gesture.generateIdealGestures(word, activeKeyMap)
            val freq = max(
                255.0 * nlpManager.getFrequencyForWord(activeSubtype, word, canUsePersonalData = includePersonalData),
                0.01,
            )
            val logFreq = ln(freq)

            for (idealGesture in idealGestures) {
                if (idealGesture.isEmpty) continue
                val wordGesture = idealGesture.resample(SAMPLING_POINTS)
                if (wordGesture.isEmpty) continue
                val normalizedGesture: Gesture = wordGesture.normalizeByBoxSide()
                val shapeDistance = calcShapeDistance(normalizedGesture, normalizedUserGesture).toDouble()
                val locationDistance = calcLocationDistance(wordGesture, userGesture).toDouble()
                if (!shapeDistance.isFinite() || !locationDistance.isFinite()) continue

                val logShape = -0.5 * (shapeDistance / SHAPE_STD).pow(2.0)
                val logLoc = -0.5 * (locationDistance / locSigma).pow(2.0)
                val logScore = logShape + logLoc + logFreq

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
        }

        if (candidates.isEmpty()) return emptyList()
        val bestLog = candidateLogScores.first()
        return candidates.indices.map { idx ->
            val rel = exp((candidateLogScores[idx] - bestLog) / SCORE_TEMPERATURE).coerceIn(0.05, 1.0)
            ScoredGlideHypothesis(word = candidates[idx], geometricScore = rel)
        }
    }

    override fun clear() {
        synchronized(gestureLock) {
            gesture.clear()
        }
    }

    private fun findClosestKeyCode(x: Float, y: Float, keyList: List<TextKey>): Int? {
        var bestCode: Int? = null
        var bestDist = Float.POSITIVE_INFINITY
        for (key in keyList) {
            val c = key.visibleBounds.center
            val d = Gesture.distance(c.x, c.y, x, y)
            if (d < bestDist) {
                bestDist = d
                bestCode = key.baseCode()
            }
        }
        return bestCode
    }

    private fun calcLocationDistance(gesture1: Gesture, gesture2: Gesture): Float {
        var totalDistance = 0.0f
        for (i in 0 until SAMPLING_POINTS) {
            val x1 = gesture1.getX(i)
            val x2 = gesture2.getX(i)
            val y1 = gesture1.getY(i)
            val y2 = gesture2.getY(i)
            val distance = abs(x1 - x2) + abs(y1 - y2)
            totalDistance += distance
        }
        return totalDistance / SAMPLING_POINTS / 2
    }

    private fun calcShapeDistance(gesture1: Gesture, gesture2: Gesture): Float {
        var distance: Float
        var totalDistance = 0.0f
        for (i in 0 until SAMPLING_POINTS) {
            val x1 = gesture1.getX(i)
            val x2 = gesture2.getX(i)
            val y1 = gesture1.getY(i)
            val y2 = gesture2.getY(i)
            distance = Gesture.distance(x1, y1, x2, y2)
            totalDistance += distance
        }
        return totalDistance
    }

    class Pruner(
        private val lengthThreshold: Double,
        words: List<String>,
        keysByCharacter: SparseArrayCompat<TextKey>,
    ) {
        private val wordTree = Collections.synchronizedMap(HashMap<Pair<Int, Int>, ArrayList<String>>())

        fun pruneByExtremities(
            userGesture: Gesture,
            keys: Iterable<TextKey>,
        ): ArrayList<String> {
            val remainingWords = ArrayList<String>()
            val startX = userGesture.getFirstX()
            val startY = userGesture.getFirstY()
            val endX = userGesture.getLastX()
            val endY = userGesture.getLastY()
            val startKeys = findNClosestKeys(startX, startY, 2, keys)
            val endKeys = findNClosestKeys(endX, endY, 2, keys)
            for (startKey in startKeys) {
                for (endKey in endKeys) {
                    val keyPair = Pair(startKey, endKey)
                    val wordsForKeys = synchronized(wordTree) { wordTree[keyPair] }
                    if (wordsForKeys != null) {
                        remainingWords.addAll(wordsForKeys)
                    }
                }
            }
            return remainingWords
        }

        fun pruneByLength(
            userGesture: Gesture,
            words: ArrayList<String>,
            keysByCharacter: SparseArrayCompat<TextKey>,
            keys: List<TextKey>,
        ): ArrayList<String> {
            val remainingWords = ArrayList<String>()

            val key = keys.firstOrNull() ?: return arrayListOf()
            val radius = min(key.visibleBounds.height, key.visibleBounds.width)
            val userLength = userGesture.getLength()
            for (word in words) {
                val idealGestures = Gesture.generateIdealGestures(word, keysByCharacter)
                for (idealGesture in idealGestures) {
                    val wordIdealLength = getCachedIdealLength(word, idealGesture)
                    if (abs(userLength - wordIdealLength) < lengthThreshold * radius) {
                        remainingWords.add(word)
                        break
                    }
                }
            }
            return remainingWords
        }

        private val cachedIdealLength = ConcurrentHashMap<String, Float>()
        private fun getCachedIdealLength(word: String, idealGesture: Gesture): Float {
            return cachedIdealLength.getOrPut(word) { idealGesture.getLength() }
        }

        companion object {
            private fun getFirstKeyLastKey(
                word: String,
                keysByCharacter: SparseArrayCompat<TextKey>,
            ): Pair<Int, Int>? {
                if (word.isEmpty()) return null
                val firstLetter = Character.toLowerCase(word[0])
                val lastLetter = Character.toLowerCase(word[word.length - 1])
                val firstBaseChar = Normalizer.normalize(firstLetter.toString(), Normalizer.Form.NFD)[0]
                val lastBaseChar = Normalizer.normalize(lastLetter.toString(), Normalizer.Form.NFD)[0]
                val firstKey = keysByCharacter[firstBaseChar.code] ?: return null
                val lastKey = keysByCharacter[lastBaseChar.code] ?: return null
                return firstKey.baseCode() to lastKey.baseCode()
            }

            private fun findNClosestKeys(
                x: Float, y: Float, n: Int, keys: Iterable<TextKey>,
            ): Iterable<Int> {
                val keyDistances = HashMap<TextKey, Float>()
                for (key in keys) {
                    val visibleBoundsCenter = key.visibleBounds.center
                    val distance = Gesture.distance(
                        visibleBoundsCenter.x,
                        visibleBoundsCenter.y,
                        x,
                        y,
                    )
                    keyDistances[key] = distance
                }

                return keyDistances.entries.sortedWith { c1, c2 -> c1.value.compareTo(c2.value) }.take(n)
                    .map { it.key.baseCode() }
            }
        }

        init {
            synchronized(wordTree) {
                for (word in words) {
                    val keyPair = getFirstKeyLastKey(word, keysByCharacter)
                    keyPair?.let {
                        wordTree.getOrPut(keyPair) { arrayListOf() }.add(word)
                    }
                }
            }
        }
    }

    class Gesture(
        private val xs: FloatArray = FloatArray(MAX_SIZE),
        private val ys: FloatArray = FloatArray(MAX_SIZE),
        private var size: Int = 0,
    ) {
        companion object {
            private const val MAX_SIZE = 500

            fun generateIdealGestures(word: String, keysByCharacter: SparseArrayCompat<TextKey>): List<Gesture> {
                val idealGesture = Gesture()
                val idealGestureWithLoops = Gesture()
                var previousLetter = '\u0000'
                var hasLoops = false

                for (c in word) {
                    val lc = Character.toLowerCase(c)
                    var key = keysByCharacter[lc.code]
                    if (key == null) {
                        val baseCharacter: Char = Normalizer.normalize(lc.toString(), Normalizer.Form.NFD)[0]
                        key = keysByCharacter[baseCharacter.code]
                        if (key == null) {
                            continue
                        }
                    }
                    val visibleBoundsCenter = key.visibleBounds.center

                    if (previousLetter == lc) {
                        idealGestureWithLoops.addPoint(
                            visibleBoundsCenter.x + key.visibleBounds.width / 4.0f,
                            visibleBoundsCenter.y + key.visibleBounds.height / 4.0f,
                        )
                        idealGestureWithLoops.addPoint(
                            visibleBoundsCenter.x + key.visibleBounds.width / 4.0f,
                            visibleBoundsCenter.y - key.visibleBounds.height / 4.0f,
                        )
                        idealGestureWithLoops.addPoint(
                            visibleBoundsCenter.x - key.visibleBounds.width / 4.0f,
                            visibleBoundsCenter.y - key.visibleBounds.height / 4.0f,
                        )
                        idealGestureWithLoops.addPoint(
                            visibleBoundsCenter.x - key.visibleBounds.width / 4.0f,
                            visibleBoundsCenter.y + key.visibleBounds.height / 4.0f,
                        )
                        hasLoops = true

                        idealGesture.addPoint(
                            visibleBoundsCenter.x,
                            visibleBoundsCenter.y,
                        )
                    } else {
                        idealGesture.addPoint(
                            visibleBoundsCenter.x,
                            visibleBoundsCenter.y,
                        )
                        idealGestureWithLoops.addPoint(
                            visibleBoundsCenter.x,
                            visibleBoundsCenter.y,
                        )
                    }
                    previousLetter = lc
                }
                return when (hasLoops) {
                    true -> listOf(idealGesture, idealGestureWithLoops)
                    false -> listOf(idealGesture)
                }
            }

            fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
                return sqrt((x1 - x2).pow(2) + (y1 - y2).pow(2))
            }
        }

        val isEmpty: Boolean
            get() = size == 0

        val pointCount: Int
            get() = size

        fun addPoint(x: Float, y: Float) {
            if (size >= MAX_SIZE) {
                return
            }
            xs[size] = x
            ys[size] = y
            size += 1
        }

        fun resample(numPoints: Int): Gesture {
            val resampledGesture = Gesture()
            if (this.size == 0 || numPoints <= 0) {
                return resampledGesture
            }
            val totalLength = getLength()
            if (this.size == 1 || totalLength < 1e-4f) {
                for (i in 0 until numPoints) {
                    resampledGesture.addPoint(xs[0], ys[0])
                }
                return resampledGesture
            }

            val interpointDistance = totalLength / numPoints
            resampledGesture.addPoint(xs[0], ys[0])
            var lastX = xs[0]
            var lastY = ys[0]
            var cumulativeError = 0.0f

            for (i in 0 until size - 1) {
                var dx = xs[i + 1] - xs[i]
                var dy = ys[i + 1] - ys[i]
                val norm = sqrt(dx.pow(2.0f) + dy.pow(2.0f))
                if (norm < 1e-5f) continue
                dx /= norm
                dy /= norm

                var numNewPoints = norm / interpointDistance
                cumulativeError += numNewPoints - numNewPoints.toInt()
                if (cumulativeError > 1f) {
                    numNewPoints = (numNewPoints.toInt() + cumulativeError.toInt()).toFloat()
                    cumulativeError %= 1f
                }
                for (j in 0 until numNewPoints.toInt()) {
                    val newX = lastX + dx * interpointDistance
                    val newY = lastY + dy * interpointDistance
                    lastX = newX
                    lastY = newY
                    resampledGesture.addPoint(newX, newY)
                    if (resampledGesture.size >= numPoints) break
                }
                if (resampledGesture.size >= numPoints) break
            }
            while (resampledGesture.size < numPoints) {
                resampledGesture.addPoint(xs[size - 1], ys[size - 1])
            }
            return resampledGesture
        }

        fun normalizeByBoxSide(): Gesture {
            val normalizedGesture = Gesture()
            if (size == 0) return normalizedGesture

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
                val x = xs[i] / longestSide - centroidX
                val y = ys[i] / longestSide - centroidY
                normalizedGesture.addPoint(x, y)
            }

            return normalizedGesture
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
            this.size = 0
        }

        fun getX(i: Int): Float = xs.getOrElse(i) { 0f }
        fun getY(i: Int): Float = ys.getOrElse(i) { 0f }

        fun clone(): Gesture {
            return Gesture(xs.clone(), ys.clone(), size)
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Gesture

            if (this.size != other.size) return false

            for (i in 0 until size) {
                if (xs[i] != other.xs[i] || ys[i] != other.ys[i]) return false
            }

            return true
        }

        override fun hashCode(): Int {
            var result = xs.contentHashCode()
            result = 31 * result + ys.contentHashCode()
            result = 31 * result + size
            return result
        }
    }
}
