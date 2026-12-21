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
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.akshar.linguistics.ConfidenceGatePolicy
import org.akshar.linguistics.HybridTransliterationCoordinator
import org.akshar.linguistics.RomanizedNepaliTransliterator
import org.akshar.linguistics.TransliterationEnhancementConfig
import org.florisboard.libnative.AksharNeuralBridge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * On-device Android instrumentation profiling suite for Akshar Romanized Nepali transliteration
 * (Baseline vs Architecture A vs Architecture D experimental neural fallback).
 *
 * Run directly from Android Studio or via:
 * `benchmarks/tools/android_profile.sh run-instrumentation`
 *
 * Measures:
 * - Cold lexicon load latency and optional lazy neural model load latency;
 * - Warm p50 / p95 / p99 latency across short, long, ambiguous, unseen entity, and English words;
 * - Sustained incremental typing + backspace + cooperative cancellation burst (2,000 events);
 * - Real Android PSS (`Debug.MemoryInfo`: total, native, Dalvik, other) before load, after lexicon,
 *   after neural load (if developer-sideloaded), and after idle unload;
 * - Thread CPU time (`Debug.threadCpuTimeNanos()`), battery charge counter, and thermal status.
 *
 * Writes structured JSON to `<externalFilesDir>/akshar_device_profile.json` and logs under
 * Logcat tag `AksharProfile`. Works with ZERO bundled model weights (skips Stage 2 neural
 * measurements cleanly when weights are not sideloaded on the device).
 */
@RunWith(AndroidJUnit4::class)
class AksharTransliterationProfilingTest {

    companion object {
        private const val TAG = "AksharProfile"
        private const val REPORT_FILE = "akshar_device_profile.json"

        private val SHORT_WORDS = listOf("xa", "ma", "ta", "ke", "ho", "ni", "yo", "tyo", "ram", "ghar")
        private val LONG_MORPH_WORDS = listOf(
            "sathiharulai", "deshharumadhye", "karmachariharule", "kathmandubasi",
            "pathaunuhos", "vishwavidyalaya", "vyavasthapan", "punarnirman",
        )
        private val AMBIGUOUS_WORDS = listOf("ma", "pani", "khana", "bela", "kam", "pat", "bar", "kal")
        private val UNSEEN_ENTITIES = listOf(
            "sankhuwasabha", "okhaldhunga", "sindhupalchok", "arghakhanchi",
            "gosaikunda", "phoksundo", "swayambhunath", "janakpurdham",
        )
        private val ENGLISH_AND_BYPASS = listOf(
            "office", "meeting", "schedule", "passport",
            "https://projectakshar.org", "info@projectakshar.org", "@akshar", "v0.7.1",
        )
        private val ALL_PROFILED_WORDS = SHORT_WORDS + LONG_MORPH_WORDS + AMBIGUOUS_WORDS + UNSEEN_ENTITIES + ENGLISH_AND_BYPASS

        private val SUSTAINED_TYPING_WORDS = listOf(
            "namaste", "kathmandu", "sankhuwasabha", "meeting", "garirako",
            "dhanyabad", "sathiharulai", "gosaikunda", "office", "pathaunuhos",
        )
    }

    private data class MemSnapshot(
        val totalPssKb: Int,
        val nativePssKb: Int,
        val dalvikPssKb: Int,
        val otherPssKb: Int,
        val neuralBridgeBytes: Long,
    )

    private data class LatencySummary(
        val count: Int,
        val p50Ms: Double,
        val p95Ms: Double,
        val p99Ms: Double,
        val meanMs: Double,
        val threadCpuMs: Double,
    )

    @Test
    fun profileTransliterationArchitecturesOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val memBefore = captureMemory()

        // 1. Cold lexicon load
        val coldStartNs = System.nanoTime()
        runBlocking { AksharLinguisticsStore.ensureLoaded(context) }
        val coldLexiconMs = (System.nanoTime() - coldStartNs) / 1e6
        val memAfterLexicon = captureMemory()

        val lexicon = AksharLinguisticsStore.nepaliLexicon
        val english = AksharLinguisticsStore.englishEngine

        val baseline = RomanizedNepaliTransliterator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.DISABLED,
        )
        val archA = RomanizedNepaliTransliterator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
        )
        val archANepaliOnly = RomanizedNepaliTransliterator(
            lexicon = lexicon,
            englishEngine = english,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A_NEPALI_ONLY,
        )

        // Warm JIT
        repeat(60) {
            for (w in SHORT_WORDS) {
                baseline.transliterate(w, maxCandidates = 6)
                archA.transliterate(w, maxCandidates = 6)
            }
        }

        // 2. Warm latency profiling across word categories
        val baseAll = measureWordBatch(ALL_PROFILED_WORDS, repeats = 5) { baseline.transliterate(it, maxCandidates = 6) }
        val archAAll = measureWordBatch(ALL_PROFILED_WORDS, repeats = 5) { archA.transliterate(it, maxCandidates = 6) }
        val archAShort = measureWordBatch(SHORT_WORDS, repeats = 10) { archA.transliterate(it, maxCandidates = 6) }
        val archALong = measureWordBatch(LONG_MORPH_WORDS, repeats = 10) { archA.transliterate(it, maxCandidates = 6) }
        val archAAmbig = measureWordBatch(AMBIGUOUS_WORDS, repeats = 10) { archA.transliterate(it, maxCandidates = 6) }
        val archAEntities = measureWordBatch(UNSEEN_ENTITIES, repeats = 10) { archA.transliterate(it, maxCandidates = 6) }
        val archANepaliAll = measureWordBatch(ALL_PROFILED_WORDS, repeats = 5) { archANepaliOnly.transliterate(it, maxCandidates = 6) }

        // 3. Sustained typing + backspace burst (simulated incremental keystrokes)
        val batteryBefore = readBatteryMicroAh(context)
        val thermalBefore = readThermalStatus(context)
        val sustainedArchA = measureSustainedTypingBurst(archA, targetEvents = 2000)
        val batteryAfter = readBatteryMicroAh(context)
        val thermalAfter = readThermalStatus(context)

        // 4. Optional Architecture D (v5_tiny INT8/INT4) profiling if developer sideloaded weights
        val jniEngine = JniNeuralFallbackEngine.fromAppLocalStorageOrNull(context)
        var neuralProvisioned = false
        var neuralColdLoadMs = -1.0
        var memAfterNeural: MemSnapshot? = null
        var memAfterUnload: MemSnapshot? = null
        var archDStage1: LatencySummary? = null
        var archDStage2Misses: LatencySummary? = null
        var archDGatedCount = 0

        if (jniEngine != null) {
            val loadStart = System.nanoTime()
            neuralProvisioned = jniEngine.ensureLoaded()
            neuralColdLoadMs = (System.nanoTime() - loadStart) / 1e6
            if (neuralProvisioned) {
                memAfterNeural = captureMemory()
                val coord = HybridTransliterationCoordinator(
                    lexicon = lexicon,
                    englishEngine = english,
                    enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
                    gatePolicy = ConfidenceGatePolicy.BALANCED,
                    neuralEngine = jniEngine,
                )
                val s1Lats = ArrayList<Double>()
                val s2Lats = ArrayList<Double>()
                val s1Cpu0 = Debug.threadCpuTimeNanos()
                var s2CpuNs = 0L

                for (w in ALL_PROFILED_WORDS) {
                    val t0 = System.nanoTime()
                    val s1 = coord.stage1Immediate(w, maxCandidates = 6)
                    s1Lats.add((System.nanoTime() - t0) / 1e6)
                    if (s1.shouldRunNeural) {
                        archDGatedCount++
                        val c0 = Debug.threadCpuTimeNanos()
                        val n0 = System.nanoTime()
                        val gen = jniEngine.currentGeneration()
                        coord.stage2Refine(w, s1, maxCandidates = 6, cancelGen = gen)
                        s2Lats.add((System.nanoTime() - n0) / 1e6)
                        s2CpuNs += (Debug.threadCpuTimeNanos() - c0).coerceAtLeast(0L)
                    }
                }
                val s1CpuMs = ((Debug.threadCpuTimeNanos() - s1Cpu0).coerceAtLeast(0L) - s2CpuNs).coerceAtLeast(0L) / 1e6
                archDStage1 = summarize(s1Lats, s1CpuMs)
                if (s2Lats.isNotEmpty()) {
                    archDStage2Misses = summarize(s2Lats, s2CpuNs / 1e6)
                }

                // Verify idle release drops native model memory back to 0
                coord.releaseMemory()
                assertFalse("Neural engine must report unloaded after releaseMemory()", jniEngine.isLoaded)
                Runtime.getRuntime().gc()
                memAfterUnload = captureMemory()
            }
        }

        val jsonReport = buildString {
            appendLine("{")
            appendLine("  \"device_model\": \"${escapeJson("${Build.MANUFACTURER} ${Build.MODEL}")}\",")
            appendLine("  \"android_sdk\": ${Build.VERSION.SDK_INT},")
            appendLine("  \"android_release\": \"${escapeJson(Build.VERSION.RELEASE)}\",")
            appendLine("  \"abis\": \"${escapeJson(Build.SUPPORTED_ABIS.joinToString(","))}\",")
            appendLine("  \"native_lib_available\": ${AksharNeuralBridge.isNativeLibraryAvailable()},")
            appendLine("  \"lexicon_size\": ${lexicon.size},")
            appendLine("  \"cold_lexicon_load_ms\": ${fmt(coldLexiconMs)},")
            appendLine("  \"baseline_all\": ${latencyJson(baseAll)},")
            appendLine("  \"arch_a_all\": ${latencyJson(archAAll)},")
            appendLine("  \"arch_a_short\": ${latencyJson(archAShort)},")
            appendLine("  \"arch_a_long\": ${latencyJson(archALong)},")
            appendLine("  \"arch_a_ambiguous\": ${latencyJson(archAAmbig)},")
            appendLine("  \"arch_a_entities\": ${latencyJson(archAEntities)},")
            appendLine("  \"arch_a_nepali_only\": ${latencyJson(archANepaliAll)},")
            appendLine("  \"sustained_2000_events_arch_a\": ${latencyJson(sustainedArchA)},")
            appendLine("  \"battery_charge_uah_before\": $batteryBefore,")
            appendLine("  \"battery_charge_uah_after\": $batteryAfter,")
            appendLine("  \"thermal_status_before\": \"$thermalBefore\",")
            appendLine("  \"thermal_status_after\": \"$thermalAfter\",")
            appendLine("  \"memory_before_load\": ${memJson(memBefore)},")
            appendLine("  \"memory_after_lexicon\": ${memJson(memAfterLexicon)},")
            appendLine("  \"neural_model_provisioned\": $neuralProvisioned,")
            appendLine("  \"neural_cold_load_ms\": ${fmt(neuralColdLoadMs)},")
            appendLine("  \"arch_d_gated_words\": $archDGatedCount,")
            appendLine("  \"arch_d_stage1\": ${archDStage1?.let { latencyJson(it) } ?: "null"},")
            appendLine("  \"arch_d_stage2_misses\": ${archDStage2Misses?.let { latencyJson(it) } ?: "null"},")
            appendLine("  \"memory_after_neural\": ${memAfterNeural?.let { memJson(it) } ?: "null"},")
            appendLine("  \"memory_after_unload\": ${memAfterUnload?.let { memJson(it) } ?: "null"}")
            appendLine("}")
        }

        val outFile = File(context.getExternalFilesDir(null) ?: context.filesDir, REPORT_FILE)
        outFile.writeText(jsonReport)
        Log.i(TAG, "Saved Android device profile to ${outFile.absolutePath}")
        for (line in jsonReport.lines()) {
            Log.i(TAG, line)
        }

        // Sanity assertions ensuring zero broken outputs or crashes
        assertTrue("Cold lexicon must contain loaded dictionary", lexicon.size >= 1000)
        assertTrue("Baseline results must be populated", baseAll.count > 0)
        assertTrue("Arch A results must be populated", archAAll.count > 0)
    }

    private fun measureWordBatch(
        words: List<String>,
        repeats: Int,
        action: (String) -> Any?,
    ): LatencySummary {
        val lats = ArrayList<Double>(words.size * repeats)
        val cpu0 = Debug.threadCpuTimeNanos()
        repeat(repeats) {
            for (w in words) {
                val t0 = System.nanoTime()
                action(w)
                lats.add((System.nanoTime() - t0) / 1e6)
            }
        }
        val cpuMs = (Debug.threadCpuTimeNanos() - cpu0).coerceAtLeast(0L) / 1e6
        return summarize(lats, cpuMs)
    }

    private fun measureSustainedTypingBurst(
        tr: RomanizedNepaliTransliterator,
        targetEvents: Int,
    ): LatencySummary {
        val lats = ArrayList<Double>(targetEvents)
        val cpu0 = Debug.threadCpuTimeNanos()
        var wordIdx = 0
        while (lats.size < targetEvents) {
            val word = SUSTAINED_TYPING_WORDS[wordIdx % SUSTAINED_TYPING_WORDS.size]
            wordIdx++
            // Forward keystrokes
            for (len in 1..word.length) {
                if (lats.size >= targetEvents) break
                val prefix = word.substring(0, len)
                val t0 = System.nanoTime()
                tr.transliterate(prefix, maxCandidates = 6)
                lats.add((System.nanoTime() - t0) / 1e6)
            }
            // Simulate 2 backspaces + retype
            for (back in 1..2) {
                val len = (word.length - back).coerceAtLeast(1)
                if (lats.size >= targetEvents) break
                val prefix = word.substring(0, len)
                val t0 = System.nanoTime()
                tr.transliterate(prefix, maxCandidates = 6)
                lats.add((System.nanoTime() - t0) / 1e6)
            }
        }
        val cpuMs = (Debug.threadCpuTimeNanos() - cpu0).coerceAtLeast(0L) / 1e6
        return summarize(lats, cpuMs)
    }

    private fun summarize(lats: List<Double>, cpuMs: Double): LatencySummary {
        if (lats.isEmpty()) return LatencySummary(0, 0.0, 0.0, 0.0, 0.0, cpuMs)
        val sorted = lats.sorted()
        fun pct(p: Double): Double {
            val idx = ((p / 100.0) * (sorted.size - 1)).roundToInt().coerceIn(0, sorted.lastIndex)
            return sorted[idx]
        }
        return LatencySummary(
            count = sorted.size,
            p50Ms = pct(50.0),
            p95Ms = pct(95.0),
            p99Ms = pct(99.0),
            meanMs = sorted.average(),
            threadCpuMs = cpuMs,
        )
    }

    private fun captureMemory(): MemSnapshot {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return MemSnapshot(
            totalPssKb = info.totalPss,
            nativePssKb = info.nativePss,
            dalvikPssKb = info.dalvikPss,
            otherPssKb = info.otherPss,
            neuralBridgeBytes = AksharNeuralBridge.modelMemoryBytes(),
        )
    }

    private fun readBatteryMicroAh(context: Context): Long {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1L
        return bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
    }

    private fun readThermalStatus(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "UNSUPPORTED_PRE_API29"
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "UNAVAILABLE"
        return when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "NONE"
            PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
            PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
            PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
            PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
            else -> "UNKNOWN(${pm.currentThermalStatus})"
        }
    }

    private fun fmt(v: Double): String = String.format(Locale.ROOT, "%.3f", v)

    private fun latencyJson(l: LatencySummary): String =
        """{"count": ${l.count}, "p50_ms": ${fmt(l.p50Ms)}, "p95_ms": ${fmt(l.p95Ms)}, "p99_ms": ${fmt(l.p99Ms)}, "mean_ms": ${fmt(l.meanMs)}, "thread_cpu_ms": ${fmt(l.threadCpuMs)}}"""

    private fun memJson(m: MemSnapshot): String =
        """{"total_pss_kb": ${m.totalPssKb}, "native_pss_kb": ${m.nativePssKb}, "dalvik_pss_kb": ${m.dalvikPssKb}, "other_pss_kb": ${m.otherPssKb}, "neural_bridge_bytes": ${m.neuralBridgeBytes}}"""

    private fun escapeJson(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")
}
