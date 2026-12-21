# Android Studio Real-Device Profiling Guide (Architecture A & Architecture D)

This guide enables the project owner to measure **real physical Android hardware metrics**—APK/AAB size, Android PSS memory, CPU usage, cold startup, sustained typing latency, battery consumption, and thermal impact—before deciding whether to enable Architecture A by default or adopt an optional Architecture D neural fallback.

> **Strict Offline & Weight Policy:** Zero third-party model weights are committed to this repository or bundled in any APK/AAB/F-Droid build. To benchmark Architecture D (`v5_tiny` INT8 or INT4) on your phone, push local weights temporarily to app-specific external storage via `adb push` and delete them after profiling.

---

## 1. Prerequisites

- Android Studio (Koala / Ladybug / Meerkat or newer) with NDK & Rust targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `i686-linux-android`, `x86_64-linux-android`).
- A physical Android test device (ideally a low-end or mid-range ARM64 phone with 3–4 GB RAM) connected over USB with **USB Debugging** enabled.
- Verify connection:
  ```bash
  adb devices
  ```

---

## 2. Measure Actual APK & AAB Sizes (Including `libfl_native.so` Optimization)

Build the Offline and Full release artifacts (or Play AAB):

```bash
./gradlew :app:assembleOfflineRelease :app:assembleFullRelease :app:bundleOfflineRelease
```

Dissect exact compressed/uncompressed sizes across ABIs, `libfl_native.so`, dictionaries, and DEX:

```bash
chmod +x benchmarks/tools/android_profile.sh
benchmarks/tools/android_profile.sh apk-size app/build/outputs/apk/offline/release/app-offline-release.apk
benchmarks/tools/android_profile.sh apk-size app/build/outputs/bundle/offlineRelease/app-offline-release.aab
```

In Android Studio, you can also inspect **Build → Analyze APK…** to confirm:
1. `lib/arm64-v8a/libfl_native.so` dropped from **1,454 KB** (v0.7.0 debug stub) down to **~390–400 KB** raw (~180 KB compressed) across ABIs.
2. Zero `.tlmw` or `.onnx` files exist under `assets/`.
3. `offline` merged `AndroidManifest.xml` declares **zero** `android.permission.INTERNET` and **zero** `android.permission.RECORD_AUDIO`.

---

## 3. Run the Automated On-Device Instrumentation Benchmark

### A. Without neural weights (Baseline vs Optimized Architecture A)

Run directly in Android Studio by opening:
[`app/src/androidTest/kotlin/dev/patrickgold/florisboard/ime/nlp/nepali/AksharTransliterationProfilingTest.kt`](../../app/src/androidTest/kotlin/dev/patrickgold/florisboard/ime/nlp/nepali/AksharTransliterationProfilingTest.kt)
and clicking the green **Run** icon next to `profileTransliterationArchitecturesOnDevice`, **or** from the terminal:

```bash
benchmarks/tools/android_profile.sh run-instrumentation :app:connectedOfflineDebugAndroidTest
```

### B. With developer-sideloaded `v5_tiny` INT8 (or INT4) weights (Architecture D)

1. Push your local `s2s.tlmw` + `model.meta` temporarily to the device (never inside the APK):
   ```bash
   benchmarks/tools/android_profile.sh push-model /path/to/local/v5_tiny_data
   ```
   *(If testing the debug build suffix, set `AKSHAR_PACKAGE=org.projectakshar.keyboard.debug` before running `push-model`, `run-instrumentation`, and `clean-model`.)*
2. Re-run the instrumentation test:
   ```bash
   benchmarks/tools/android_profile.sh run-instrumentation :app:connectedOfflineDebugAndroidTest
   ```
3. Inspect the pulled `build/android-profile-*/akshar_device_profile.json` and Logcat filter `AksharProfile`:
   - `cold_lexicon_load_ms` & `neural_cold_load_ms`
   - `baseline_all` vs `arch_a_all` vs `arch_a_{short,long,ambiguous,entities,nepali_only}` (p50, p95, p99, mean, thread CPU ms)
   - `sustained_2000_events_arch_a` (incremental prefix typing + backspaces)
   - `arch_d_stage1`, `arch_d_stage2_misses`, `arch_d_gated_words`
   - `memory_before_load` → `memory_after_lexicon` → `memory_after_neural` → `memory_after_unload` (`total_pss_kb`, `native_pss_kb`, `dalvik_pss_kb`, `neural_bridge_bytes`)
   - `battery_charge_uah_before/after` & `thermal_status_before/after`
4. Clean up temporary weights after profiling:
   ```bash
   benchmarks/tools/android_profile.sh clean-model
   ```

---

## 4. Android Studio Profiler Checklist (Visual Verification)

1. **CPU Profiler (Sample Java/Kotlin + Native Callstack):**
   - Open a chat app (e.g., Notes/Messages), activate Akshar Romanized Nepali, and type 50 mixed English/Nepali sentences.
   - Verify **0 ms** of `RomanizedNepaliTransliterator.transliterate` or `AksharNeuralBridge.nativeBeamSearch` executes on the Android **main UI thread**.
   - Verify Stage 1 candidate latency stays **< 5 ms p95** on low-end ARM64.
2. **Memory Profiler + `dumpsys meminfo`:**
   - Capture heap + native allocation dump while idle, after 5 minutes of typing, and 65 seconds after closing the keyboard.
   - Confirm total incremental warm PSS remains **< 10 MB** for Architecture D and returns to lexicon-only PSS after `onKeyboardIdle()` unloads the model.
3. **Energy & Thermal Profiling:**
   - Disconnect USB power (use wireless ADB `adb connect`) for a 15-minute sustained typing session; inspect `dumpsys batterystats org.projectakshar.keyboard` and `dumpsys thermalservice` to confirm zero thermal throttling (`THERMAL_STATUS_NONE` or `LIGHT`) and negligible mAh drain.

---

## 5. Production Activation Gate Criteria

Do **not** promote Architecture A or Architecture D to production default until physical device results confirm:

| Metric | Gate Target |
|---|---|
| Stage 1 deterministic warm p95 (mid/low-end phone) | < 5 ms (hard ceiling < 10 ms on low-end) |
| Stage 2 neural miss p95 (async, off main thread) | < 25 ms |
| Incremental warm Android PSS (Arch D over Arch A) | < 10 MB |
| Native memory after idle unload | 0 B (model weights released) |
| Main-thread inference | 0 ms |
| Network calls / `INTERNET` permission (Offline) | 0 |
| Sustained 2,000-event thermal state | `NONE` or `LIGHT` |
