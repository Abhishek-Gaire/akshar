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
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.keyboard.CaseSelector
import dev.patrickgold.florisboard.ime.keyboard.KeyData
import dev.patrickgold.florisboard.ime.nlp.nepali.AksharLinguisticsStore
import dev.patrickgold.florisboard.ime.text.key.KeyCode
import dev.patrickgold.florisboard.ime.text.keyboard.TextKey
import dev.patrickgold.florisboard.nlpManager
import kotlin.math.roundToInt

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
 * Classifies gestures by comparing them with ideal paths in numerically stable log-space
 * via [GlideGestureMatcher] and emits normalized [ScoredGlideHypothesis] candidates for
 * downstream transliteration fusion or English bigram reranking.
 *
 * Based on Etienne Desticourt's write-up at https://github.com/AnySoftKeyboard/AnySoftKeyboard/pull/1870
 */
class StatisticalGlideTypingClassifier(context: Context) : GlideTypingClassifier {
    private val nlpManager by context.nlpManager()

    private val gestureLock = Any()
    private val classifierLock = Any()

    private val gesture = Gesture()
    private var keyGeometries: List<GlideKeyGeometry> = emptyList()
    private var words: List<String> = emptyList()
    private var matcher: GlideGestureMatcher? = null
    private var matcherIncludesPersonal: Boolean = false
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
                matcher?.isReady == true
        }

    private data class MatcherCacheKey(
        val subtypeId: Long,
        val geometrySignature: Long,
        val includesPersonal: Boolean,
        val overlayVersion: Long,
    )

    private data class SuggestionCacheKey(
        val gesture: Gesture,
        val maxSuggestionCount: Int,
        val includeKeyPathFallback: Boolean,
        val includesPersonal: Boolean,
        val overlayVersion: Long,
    )

    private val matcherCache = LruCache<MatcherCacheKey, GlideGestureMatcher>(MATCHER_CACHE_SIZE)
    private val lruSuggestionCache =
        LruCache<SuggestionCacheKey, List<ScoredGlideHypothesis>>(SUGGESTION_CACHE_SIZE)

    // Word-list version: changes only when personal words or shortcuts change, so committing a
    // word (usage learning) never forces a vocabulary and matcher rebuild on the next swipe.
    private fun currentOverlayVersion(includePersonalData: Boolean): Long =
        if (includePersonalData) AksharLinguisticsStore.userOverlay.snapshot.vocabularyVersion else -1L

    /**
     * The minimum distance squared between points to be added to a gesture.
     */
    @Volatile
    private var distanceThresholdSquared = 0

    companion object {
        private const val SUGGESTION_CACHE_SIZE = 5
        private const val MATCHER_CACHE_SIZE = 6
    }

    override fun addGesturePoint(position: GlideTypingGesture.Detector.Position) {
        synchronized(gestureLock) {
            gesture.path.addPointFiltered(position.x, position.y, distanceThresholdSquared.toFloat())
        }
    }

    /**
     * Preserves the final lift-off touch position even when it lies within the move threshold,
     * ensuring end-key geometry is never clipped at finger lift.
     */
    fun finishGesturePoint(position: GlideTypingGesture.Detector.Position) {
        synchronized(gestureLock) {
            gesture.path.addFinalPointIfDistinct(position.x, position.y)
        }
    }

    fun snapshotGesture(): Gesture = synchronized(gestureLock) {
        gesture.clone()
    }

    override fun setLayout(keyViews: List<TextKey>, subtype: Subtype) {
        val letterGeoms = ArrayList<GlideKeyGeometry>(keyViews.size)
        for (key in keyViews) {
            val bounds = key.visibleBounds
            if (bounds.width <= 0f || bounds.height <= 0f) continue
            val code = key.baseCode()
            if (code > KeyCode.SPACE && Character.isLetter(code)) {
                letterGeoms.add(
                    GlideKeyGeometry(
                        code = code,
                        centerX = bounds.center.x,
                        centerY = bounds.center.y,
                        width = bounds.width,
                        height = bounds.height,
                    ),
                )
            }
        }
        if (letterGeoms.isEmpty()) return

        val geomSig = computeGeometrySignature(letterGeoms)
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
            if (!layoutChanged && !wordsChanged && matcher != null) {
                return
            }

            if (layoutChanged) {
                this.keyGeometries = letterGeoms
                layoutSubtype = subtype
                layoutGeometrySignature = geomSig
            }

            if (wordDataSubtype == layoutSubtype && this.words.isNotEmpty() && this.keyGeometries.isNotEmpty()) {
                initializeMatcherLocked(invalidateCache = layoutChanged || wordsChanged)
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
            if (wordDataSubtype == layoutSubtype && keyGeometries.isNotEmpty()) {
                initializeMatcherLocked(invalidateCache = true)
                lruSuggestionCache.evictAll()
            }
        }
    }

    private fun computeGeometrySignature(keys: List<GlideKeyGeometry>): Long {
        var acc = keys.size.toLong() * 31L
        val first = keys.first()
        val last = keys.last()
        acc = acc * 31L + first.width.roundToInt()
        acc = acc * 31L + first.height.roundToInt()
        acc = acc * 31L + (last.centerX + last.width / 2f).roundToInt()
        acc = acc * 31L + (last.centerY + last.height / 2f).roundToInt()
        return acc
    }

    private fun initializeMatcherLocked(invalidateCache: Boolean) {
        val activeSubtype = this.layoutSubtype ?: return
        val includesPersonal = wordDataIncludesPersonal
        val cacheKey = MatcherCacheKey(
            subtypeId = activeSubtype.id,
            geometrySignature = layoutGeometrySignature,
            includesPersonal = includesPersonal,
            overlayVersion = wordDataOverlayVersion,
        )
        val cached = if (invalidateCache) null else matcherCache.get(cacheKey)
        val resolved = if (cached == null) {
            val created = GlideGestureMatcher(
                keys = this.keyGeometries,
                words = this.words,
                frequencyProvider = { word ->
                    nlpManager.getFrequencyForWord(activeSubtype, word, canUsePersonalData = includesPersonal)
                },
            )
            matcherCache.put(cacheKey, created)
            created
        } else {
            cached
        }
        this.matcher = resolved
        this.matcherIncludesPersonal = includesPersonal
        val threshold = resolved.distanceThresholdPx
        this.distanceThresholdSquared = threshold * threshold
        this.currentSubtype = activeSubtype
    }

    override fun initGestureFromPointerData(pointerData: GlideTypingGesture.Detector.PointerData) {
        synchronized(gestureLock) {
            val threshSq = distanceThresholdSquared.toFloat()
            for (position in pointerData.positions) {
                gesture.path.addPointFiltered(position.x, position.y, threshSq)
            }
            pointerData.positions.lastOrNull()?.let { last ->
                gesture.path.addFinalPointIfDistinct(last.x, last.y)
            }
        }
    }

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
        includeKeyPathFallback: Boolean = false,
        precomputedKeyPath: String? = null,
        includePersonalData: Boolean = true,
    ): List<ScoredGlideHypothesis> {
        if (gestureSnapshot.isEmpty || maxSuggestionCount <= 0) return emptyList()
        val cacheKey = SuggestionCacheKey(
            gesture = gestureSnapshot,
            maxSuggestionCount = maxSuggestionCount,
            includeKeyPathFallback = includeKeyPathFallback,
            includesPersonal = includePersonalData,
            overlayVersion = currentOverlayVersion(includePersonalData),
        )
        lruSuggestionCache.get(cacheKey)?.let { return it }
        val activeMatcher = synchronized(classifierLock) {
            // A matcher built from personal words never scores a gesture in an editor that may not
            // use personal data. ensureWordData normally swaps in a personal-free matcher first.
            if (matcherIncludesPersonal && !includePersonalData) null else matcher
        } ?: return emptyList()
        val computed = activeMatcher.match(
            gesture = gestureSnapshot.path,
            maxSuggestionCount = maxSuggestionCount,
            includeKeyPathFallback = includeKeyPathFallback,
            precomputedKeyPath = precomputedKeyPath,
        )
        lruSuggestionCache.put(cacheKey.copy(gesture = gestureSnapshot.clone()), computed)
        return computed
    }

    /**
     * Extracts a compact sequence of lowercase ASCII letters (`a..z`) anchored at the start,
     * direction-change turns/reversals, and end of [gestureSnapshot]. Straight pass-through keys
     * crossed between turns are ignored.
     */
    fun extractKeyPathFallback(gestureSnapshot: Gesture): String? {
        val activeMatcher = synchronized(classifierLock) { matcher } ?: return null
        return activeMatcher.extractKeyPath(gestureSnapshot.path)
    }

    override fun clear() {
        synchronized(gestureLock) {
            gesture.clear()
        }
    }

    class Gesture internal constructor(
        internal val path: GlideGesturePath,
    ) {
        constructor(
            xs: FloatArray = FloatArray(GlideGesturePath.MAX_SIZE),
            ys: FloatArray = FloatArray(GlideGesturePath.MAX_SIZE),
            size: Int = 0,
        ) : this(GlideGesturePath(xs, ys, size))

        companion object {
            fun generateIdealGestures(
                word: String,
                keysByCharacter: SparseArrayCompat<TextKey>,
            ): List<Gesture> {
                val map = HashMap<Int, GlideKeyGeometry>(keysByCharacter.size() * 2)
                for (i in 0 until keysByCharacter.size()) {
                    val code = keysByCharacter.keyAt(i)
                    val key = keysByCharacter.valueAt(i)
                    val b = key.visibleBounds
                    map[code] = GlideKeyGeometry(code, b.center.x, b.center.y, b.width, b.height)
                }
                return GlideGesturePath.generateIdealPaths(word, map).map { Gesture(it) }
            }

            fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float =
                GlideGesturePath.distance(x1, y1, x2, y2)
        }

        val isEmpty: Boolean get() = path.isEmpty
        val pointCount: Int get() = path.pointCount

        fun addPoint(x: Float, y: Float) = path.addPoint(x, y)
        fun resample(numPoints: Int): Gesture = Gesture(path.resample(numPoints))
        fun normalizeByBoxSide(): Gesture = Gesture(path.normalizeByBoxSide())
        fun getFirstX(): Float = path.getFirstX()
        fun getFirstY(): Float = path.getFirstY()
        fun getLastX(): Float = path.getLastX()
        fun getLastY(): Float = path.getLastY()
        fun getLength(): Float = path.getLength()
        fun clear() = path.clear()
        fun getX(i: Int): Float = path.getX(i)
        fun getY(i: Int): Float = path.getY(i)
        fun clone(): Gesture = Gesture(path.clone())

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as Gesture
            return path == other.path
        }

        override fun hashCode(): Int = path.hashCode()
    }
}
