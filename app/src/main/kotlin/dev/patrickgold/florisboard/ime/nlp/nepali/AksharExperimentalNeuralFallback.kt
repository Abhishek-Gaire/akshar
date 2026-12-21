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

package dev.patrickgold.florisboard.ime.nlp.nepali

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.akshar.linguistics.ConfidenceGatePolicy
import org.akshar.linguistics.HybridTransliterationCoordinator
import org.akshar.linguistics.NeuralFallbackEngine
import org.akshar.linguistics.Stage1Result
import org.akshar.linguistics.TransliterationCandidate
import org.akshar.linguistics.TransliterationEnhancementConfig
import org.akshar.linguistics.UserLexiconOverlay
import org.florisboard.libnative.AksharNeuralBridge
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Android JNI adapter for [NeuralFallbackEngine] backed by `libfl_native.so`.
 *
 * Strictly offline and zero-asset by default: looks only at explicit local files under
 * `<appExternalOrInternal>/experimental_models/v5_tiny/{s2s.tlmw,model.meta}` (sideloaded by a
 * developer for Android Studio device profiling or a future openly-licensed Akshar model).
 * Never bundles third-party weights in the APK and never performs network requests.
 */
class JniNeuralFallbackEngine(
    private val weightsFile: File,
    private val metaFile: File,
) : NeuralFallbackEngine {

    private val loadLock = Any()

    override val isLoaded: Boolean
        get() = AksharNeuralBridge.isModelLoaded()

    override fun ensureLoaded(): Boolean {
        if (AksharNeuralBridge.isModelLoaded()) return true
        if (!AksharNeuralBridge.isNativeLibraryAvailable()) return false
        if (!weightsFile.isFile || !metaFile.isFile) return false
        return synchronized(loadLock) {
            if (AksharNeuralBridge.isModelLoaded()) {
                true
            } else {
                AksharNeuralBridge.loadModel(weightsFile.absolutePath, metaFile.absolutePath)
            }
        }
    }

    override fun releaseMemory() {
        synchronized(loadLock) {
            AksharNeuralBridge.unloadModel()
        }
    }

    override fun estimatedMemoryBytes(): Long = AksharNeuralBridge.modelMemoryBytes()

    override fun cancelInFlight(): Long = AksharNeuralBridge.cancelAll()

    override fun currentGeneration(): Long = AksharNeuralBridge.currentGeneration()

    override fun beamSearch(
        roman: String,
        beamSize: Int,
        maxResults: Int,
        cancelGen: Long,
    ): List<Pair<String, Double>> =
        AksharNeuralBridge.beamSearch(roman, beamSize, maxResults, cancelGen)

    override fun scoreCandidates(
        roman: String,
        candidates: List<String>,
        cancelGen: Long,
    ): DoubleArray =
        AksharNeuralBridge.scoreCandidates(roman, candidates, cancelGen)

    companion object {
        const val EXPERIMENTAL_MODEL_SUBDIR = "experimental_models/v5_tiny"
        const val WEIGHTS_FILE_NAME = "s2s.tlmw"
        const val META_FILE_NAME = "model.meta"

        /**
         * Resolves a developer-sideloaded model directory strictly from app-local storage
         * (internal `filesDir` first, then app-specific `externalFilesDir`), returning `null`
         * when no experimental weights are present on the device.
         */
        fun fromAppLocalStorageOrNull(context: Context): JniNeuralFallbackEngine? {
            val candidates = listOfNotNull(
                File(context.filesDir, EXPERIMENTAL_MODEL_SUBDIR),
                context.getExternalFilesDir(null)?.let { File(it, EXPERIMENTAL_MODEL_SUBDIR) },
            )
            for (dir in candidates) {
                val w = File(dir, WEIGHTS_FILE_NAME)
                val m = File(dir, META_FILE_NAME)
                if (w.isFile && m.isFile) {
                    return JniNeuralFallbackEngine(w, m)
                }
            }
            return null
        }
    }
}

/**
 * Experimental two-stage asynchronous suggestion controller (Architecture D).
 *
 * - **Disabled by default ([enabled] = false)**: production keyboard typing uses the deterministic
 *   engine unchanged until Android device profiling validates latency, PSS, battery and thermals.
 * - **Zero main-thread inference**: Stage 2 runs exclusively on a dedicated single-threaded
 *   background dispatcher (`limitedParallelism(1)`).
 * - **Instant cancellation + debounce**: every keystroke cancels any stale in-flight coroutine and
 *   bumps the native atomic cancellation generation; rapid typing is debounced (`debounceMs = 35`)
 *   so intermediate keystrokes never trigger unnecessary neural runs.
 * - **Idle memory release**: [onKeyboardIdle] unloads weights after [idleUnloadMs] so RAM drops
 *   back to zero when the user stops typing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AsyncHybridSuggestionController(
    private val coordinator: HybridTransliterationCoordinator,
    @Volatile var enabled: Boolean = false,
    private val debounceMs: Long = 35L,
    private val idleUnloadMs: Long = 60_000L,
) {
    private val inferenceDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(inferenceDispatcher + SupervisorJob())
    private val requestSeq = AtomicLong(0L)

    @Volatile
    private var activeRefinementJob: Job? = null

    @Volatile
    private var idleUnloadJob: Job? = null

    /**
     * Immediately computes Stage 1 deterministic candidates and, ONLY when [enabled] is true and
     * the confidence gate requests refinement, schedules a debounced cancellable Stage 2 pass.
     */
    fun suggestTwoStage(
        romanizedWord: String,
        previousNepaliWord: String? = null,
        previousPreviousNepaliWord: String? = null,
        maxCandidates: Int = 5,
        overlay: UserLexiconOverlay? = null,
        allowPossiblyOffensive: Boolean = false,
        isPrivateSession: Boolean = false,
        onRefinedCandidates: (List<TransliterationCandidate>) -> Unit,
    ): Stage1Result {
        idleUnloadJob?.cancel()
        activeRefinementJob?.cancel()
        val cancelGen = coordinator.cancelPending()
        val seq = requestSeq.incrementAndGet()

        val stage1 = coordinator.stage1Immediate(
            romanizedWord = romanizedWord,
            previousNepaliWord = previousNepaliWord,
            maxCandidates = maxCandidates,
            overlay = overlay,
            allowPossiblyOffensive = allowPossiblyOffensive,
            isPrivateSession = isPrivateSession,
            previousPreviousNepaliWord = previousPreviousNepaliWord,
        )

        if (!enabled || !stage1.shouldRunNeural || isPrivateSession) {
            return stage1
        }

        activeRefinementJob = scope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            if (requestSeq.get() != seq) return@launch
            val stage2 = coordinator.stage2Refine(
                romanizedWord = romanizedWord,
                stage1 = stage1,
                previousNepaliWord = previousNepaliWord,
                maxCandidates = maxCandidates,
                overlay = overlay,
                allowPossiblyOffensive = allowPossiblyOffensive,
                isPrivateSession = isPrivateSession,
                cancelGen = cancelGen,
            )
            if (!stage2.cancelled && requestSeq.get() == seq && stage2.candidates != stage1.candidates) {
                onRefinedCandidates(stage2.candidates)
            }
        }
        return stage1
    }

    /** Cancels any active Stage 2 work immediately (e.g., on backspace, commit, or subtype switch). */
    fun cancelActiveRefinement() {
        requestSeq.incrementAndGet()
        activeRefinementJob?.cancel()
        activeRefinementJob = null
        coordinator.cancelPending()
    }

    /** Schedules bounded idle teardown so loaded neural weights are released when keyboard closes. */
    fun onKeyboardIdle() {
        cancelActiveRefinement()
        idleUnloadJob?.cancel()
        idleUnloadJob = scope.launch {
            if (idleUnloadMs > 0L) {
                delay(idleUnloadMs)
            }
            coordinator.releaseMemory()
        }
    }

    /** Immediately releases cache and native neural memory (e.g., on `onTrimMemory`). */
    fun releaseImmediately() {
        cancelActiveRefinement()
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        coordinator.releaseMemory()
    }

    companion object {
        fun createExperimentalForProfiling(
            context: Context,
            enhancementConfig: TransliterationEnhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
            gatePolicy: ConfidenceGatePolicy = ConfidenceGatePolicy.BALANCED,
            enabled: Boolean = false,
        ): AsyncHybridSuggestionController {
            val engine = JniNeuralFallbackEngine.fromAppLocalStorageOrNull(context)
            val coordinator = HybridTransliterationCoordinator(
                lexicon = AksharLinguisticsStore.nepaliLexicon,
                englishEngine = AksharLinguisticsStore.englishEngine,
                enhancementConfig = enhancementConfig,
                gatePolicy = gatePolicy,
                neuralEngine = engine,
            )
            return AsyncHybridSuggestionController(
                coordinator = coordinator,
                enabled = enabled && engine != null,
            )
        }
    }
}
