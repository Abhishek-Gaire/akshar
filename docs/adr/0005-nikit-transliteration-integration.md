# ADR-0005: Integrating Ideas and Models from NikitHamal/transliteration

- **Status**: Accepted for Experimental Development (Production Activation Pending Android Device Validation)
- **Date**: 2026-12-21 (Revised per Owner Architectural Priorities)
- **Deciders**: Project Owner; Akshar Architecture & Linguistics Engineering
- **Related Docs**: [Feasibility study](../research/NIKIT_TRANSLITERATION_FEASIBILITY.md), [Benchmark report](../../benchmarks/reports/nikit-vs-akshar.md), [Android Studio profiling guide](../research/ANDROID_STUDIO_PROFILING_GUIDE.md), [Akshar-owned model training plan](../research/AKSHAR_OWNED_MODEL_TRAINING_PLAN.md), [ADR-0002](./0002-shared-cross-platform-linguistic-core.md), [ADR-0004](./0004-distribution-variants-offline-vs-full.md), [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md)

---

## Context

[`NikitHamal/transliteration`](https://github.com/NikitHamal/transliteration) (MIT, studied at `a555f6d3eb253aa35449f85121d07bf9aeda4722`) is a Rust Romanized-Nepali engine combining skeleton-key lexicon lookup with a compact INT8 character seq2seq transformer and sentence-level grammar rules. The upstream author has approved collaboration with Akshar.

Empirical benchmarks confirmed that Akshar's deterministic engine dominates everyday typing (98.5–99.2% Top-1) and bilingual English preservation (100%), whereas a compact neural model (`v5_tiny` INT8) provides dramatic gains on unseen open-vocabulary words, informal chat variants, and named entities (+15 to +20 pp Top-1 on Nepalipi; +6 to +8 pp on an independent zero-overlap held-out suite).

Following review of the initial feasibility report, the project owner revised Akshar's architectural priorities:

### Revised Priority Ranking (in strict order)
1. **Transliteration accuracy**
2. **Typing responsiveness**
3. **Privacy and offline functionality**
4. **Low CPU, RAM and battery consumption**
5. **Maintainability**
6. **APK size**

### Revised APK Size Policy
- An additional **1–2 MB** net APK increase after native-library optimization is **completely acceptable** (and up to **~3 MB** is acceptable when it delivers substantial accuracy improvements).
- Linguistic quality must **not** be sacrificed solely to minimize APK size, nor should disproportionate engineering effort be spent trying to reproduce neural generalization via brittle hardcoded rules.

---

## Verified Findings vs. Pending Device Validation

### Verified Findings (Host ARM64 Cortex-A76 Linux; see [nikit-vs-akshar.md](../../benchmarks/reports/nikit-vs-akshar.md))

- **Native library optimization (`libfl_native.so`):** Adding `[profile.release]` (`opt-level="z"`, `lto=true`, `codegen-units=1`, `panic="abort"`, `strip="symbols"`, `debug=false`), `exports.map`, `--gc-sections`, and `--strip-all` shrunk ARM64 `libfl_native.so` from **1,454,320 B** (old 3-line `dummyAdd` stub) to **398,840 B raw / 180,462 B DEFLATE-6** *even with the full INT8/INT4 NEON transformer and JNI bridge compiled in* — reclaiming **~4.0 MB** across all four Android ABIs in Universal/Offline APKs.
- **Optimized Architecture A latency:** Bounding `canonicalizeOrthography` to top-8 non-exact candidates, caching query fine keys, and skipping redundant morphology/alternate-probe rescans on explicit alias/exact matches brought `0.1.0-seed` `romanized_words.latency.p95_ms` down from **6.3–7.3 ms → 3.86 ms** (now **PASSING** the ≤ 5.0 ms CI regression gate; `prefix_p95 = 1.06 ms`, `suggest_p95 = 3.14 ms`) and `Nepalipi` 4,092 warm p95 to **3.69 ms** (mean 1.65 ms, p50 1.29 ms), with **0.00 pp accuracy loss** on seed (99.17%), v2 (98.89%), and Nepalipi (40.49% / 53.52%).
- **Independent zero-overlap held-out benchmark (`v3_heldout`: 178 words + 35 sentences, 0% overlap with seed/v2/Section 9/DirectAliases):**
  - Current Akshar v0.7.0: **82.58% T1 / 91.01% T5** (sentences: 62.86% exact, 8.33% WER).
  - Optimized Arch A (Bilingual): **87.64% T1 / 94.38% T5** (+5.06 pp; morphology +10.25 pp, geography/entities 100%; sentences: 68.57% exact, 6.58% WER).
  - Arch D (`v5_tiny` INT8 + Akshar AKD, gate f200/c0.5): **93.82% T1 / 97.19% T5** (+11.24 pp over baseline; 96.05% on Nepali words; sentences: **77.14% exact**, 3.56% CER) with neural fallback triggered on only **4.8–12.7%** of running sentence tokens.
  - **Lexicon reuse proven:** `Arch D (v5_tiny INT8 + Akshar AKD)` matched `Arch D (v5_tiny INT8 + Nikit 147k Lex)` **identically to two decimal places (93.82% T1 / 97.19% T5)** on `v3_heldout`, eliminating any need to ship a duplicate lexicon.
  - **INT8 vs. INT4 (`v5_tiny`):** INT8 beats INT4-sim on Nepalipi 4,092 (+0.79 pp T1 / +0.97 pp T5), beats INT4-sim on `v3_heldout` Top-3/Top-5 and sentence WER/CER, and runs directly on ARM64 NEON `vmull_s8/vpadalq_s16` without nibble unpacking. INT8 is retained as primary experimental fallback; packed INT4 (`TLW4`, kind=3) remains supported in Rust as an optional size-constrained alternative.
- **Backward compatibility:** Default `TransliterationEnhancementConfig.DISABLED` remains byte-identical to v0.7.0 across seed, v2, and Nepalipi 4,092 words.
- **Provenance & F-Droid:** Third-party `s2s.tlmw` weights and `lex_ne.tsv` still lack published training scripts and dataset licenses (`lex_ne.tsv` exhibits Nepali Wikipedia CC BY-SA 4.0 artifacts); `NikitHamal/Keyboard` has no license and must not be used.

### Pending Physical Android Device Validation (`NOT_MEASURED` on Linux Host)

- Real Android APK/AAB sizes across all 4 ABIs after CI/NDK build.
- Real Android PSS (`Debug.MemoryInfo` / `dumpsys meminfo`), cold startup, warm/sustained latency, CPU flame graphs, battery mAh (`dumpsys batterystats`), and thermal impact (`dumpsys thermalservice`) on low- and mid-end Android phones via Android Studio (`AksharTransliterationProfilingTest` + `benchmarks/tools/android_profile.sh`).

---

## Decision

Adopt a **parallel hybrid strategy** centered on **Akshar's lightweight deterministic KMP engine as the primary engine, combined with a compact asynchronous neural fallback (`v5_tiny` INT8) for difficult, ambiguous, and unfamiliar Romanized Nepali words**:

1. **Native library size optimization (immediate, all editions):**
   - Ship size-optimized `libfl_native.so` (`opt-level="z"`, `lto=true`, `codegen-units=1`, `panic="abort"`, `strip="symbols"`, `exports.map`, `--gc-sections`, `--strip-all`) across all four ABIs, keeping `dummyAdd` intact and compiling the zero-dependency Rust INT8/INT4 inference runtime (`neural_fallback.rs` + `AksharNeuralBridge`) with **zero bundled weights**.
2. **Parallel Track A — Optimize deterministic KMP engine (all editions incl. F-Droid):**
   - Keep `TransliterationEnhancementConfig.ARCHITECTURE_A` opt-in until Android Studio device profiling confirms warm p95 < 5 ms and no regressions.
   - Do **not** over-engineer hardcoded rules to mimic open-vocabulary neural generalization.
   - Support explicit `TransliterationMode.BILINGUAL_MIXED` (default, 100% intentional English preservation) and `TransliterationMode.NEPALI_ONLY` (Devanagari-first on English collisions, keeping bypass tokens & verbatim fallback intact).
   - Keep sentence grammar adjustments strictly conservative and non-destructive (`NepaliGrammarPostProcessor.suggestConservativeCorrections`); **never silently rewrite previously committed user text**.
3. **Parallel Track D — Experimental asynchronous neural fallback (`v5_tiny` INT8 primary):**
   - Reuse Akshar's existing `NepaliCoreLexicon` (AKD), `NepaliMorphologyEngine`, `EnglishWordEngine`, `UserLexiconOverlay`, and ranking/privacy guards (`HybridTransliterationCoordinator`).
   - Run Stage 1 deterministic suggestions immediately (< 5 ms). Only when `ConfidenceGatePolicy` detects an unattested/low-confidence non-English, non-bypass, non-private token (`len >= 3`), schedule Stage 2 on a dedicated single-threaded background dispatcher (`AsyncHybridSuggestionController`) with debouncing, instant coroutine + native atomic-generation cancellation on every keystroke/backspace, bounded LRU cache (`maxCacheEntries = 512`), lazy model loading, and idle memory unloading (`releaseMemory()`).
   - **Zero main-thread inference** and **zero network requests** (Strict Offline preserved).
   - Retain **INT8** as primary fallback; keep packed **INT4 (`TLW4`)** available in Rust for comparison or future QAT-trained models.
4. **Strict provenance & F-Droid boundary:**
   - **Zero third-party neural weights** may be committed to git or bundled in production or F-Droid builds until training-data and licensing provenance are clarified.
   - Experimental device profiling uses developer-sideloaded local files (`filesDir/experimental_models/v5_tiny/`) via `benchmarks/tools/android_profile.sh push-model`.
   - In parallel, pursue an **Akshar-owned compact model** trained reproducibly from openly licensed corpora (Leipzig CC BY 4.0, open wordlists, and future Akshar Lab community datasets) per [AKSHAR_OWNED_MODEL_TRAINING_PLAN.md](../research/AKSHAR_OWNED_MODEL_TRAINING_PLAN.md).
5. **Production activation gate:**
   - Neither Arch A default-on nor Arch D neural activation merges into `main` or ships in a release until physical Android Studio profiling validates APK/AAB size, Android PSS (< 10 MB incremental), latency, CPU, battery, and thermals.

---

## Consequences & Mitigations

- **Positive:** Achieves the best of both worlds—1.3–1.5 ms deterministic responsiveness + 100% English preservation + up to +11–20 pp open-vocabulary accuracy lift—while reclaiming ~4 MB of existing native bloat so the net APK impact stays within ~1–2 MB (or smaller than v0.7.0 in universal APKs).
- **Negative:** Adds a Rust JNI inference runtime to maintain alongside KMP, and production rollout of Track D weights depends on either upstream provenance clarification or completing an Akshar-owned training run.
- **Compatibility:** `RomanizedNepaliTransliterator(lexicon, englishEngine)` binary compatibility is preserved; default `DISABLED` output is byte-identical to `0.7.0-alpha.1`; all new APIs are additive and feature-flagged.
- **Strict Offline & F-Droid:** Zero `INTERNET` permission, zero network code, zero bundled weights, zero new Cargo crates (`Cargo.lock` unchanged). Both `validate_compliance.py` and `validate_fdroid.py` remain green.
- **Reversibility:** Every experimental feature sits behind explicit flags (`TransliterationEnhancementConfig.DISABLED`, `AsyncHybridSuggestionController.enabled = false`) and can be disabled cleanly without data migration.
