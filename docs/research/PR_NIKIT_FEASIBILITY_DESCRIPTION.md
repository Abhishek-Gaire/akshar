# PR: NikitHamal/transliteration Feasibility Study, Optimized `libfl_native.so`, Arch A Optimization & Experimental Arch D Pipeline

**Branch:** `feat/nikit-transliteration-feasibility` → `main` (do not merge without owner review & Android device validation)

## Summary

Implements the owner-approved parallel **Architecture A + Architecture D experimental track** alongside the exhaustive feasibility study of [NikitHamal/transliteration](https://github.com/NikitHamal/transliteration) (MIT, commit `a555f6d3`):

1. **Native library size optimization (`lib/native`):** Added `[profile.release]` (`opt-level="z"`, `lto=true`, `codegen-units=1`, `panic="abort"`, `strip="symbols"`, `debug=false`), `exports.map`, `--gc-sections`, and `--strip-all`. Shrinks ARM64 `libfl_native.so` from **1,454,320 B** (old 3-line stub) to **398,840 B raw / 180,462 B DEFLATE-6** *even with the full zero-dependency Rust INT8/INT4 NEON transformer & JNI bridge compiled in* (reclaiming ~4.0 MB across 4 ABIs). Zero new Cargo crates (`Cargo.lock` unchanged); zero weights bundled.
2. **Optimized Architecture A (opt-in, default `DISABLED`):** Brought `0.1.0-seed` `romanized_words.latency.p95_ms` down to **`3.86 ms`** (passing the ≤ 5.0 ms CI gate; Nepalipi 4,092 p95 **`3.69 ms`**, mean `1.65 ms`) with zero accuracy loss; added explicit `TransliterationMode` (`BILINGUAL_MIXED` vs `NEPALI_ONLY`) and non-destructive `NepaliGrammarPostProcessor.suggestConservativeCorrections` (never silently rewrites committed user text).
3. **Experimental Architecture D two-stage async hybrid pipeline (opt-in, `enabled = false`):** Added KMP `NeuralFallbackEngine`, `ConfidenceGatePolicy`, `HybridTransliterationCoordinator` (bounded LRU cache, cooperative atomic cancellation, lazy init, idle `releaseMemory()`), and Android `JniNeuralFallbackEngine` + `AsyncHybridSuggestionController` (dedicated single-threaded background dispatcher, 35 ms debounce, zero main-thread inference, zero bundled weights).
4. **Independent zero-overlap held-out benchmark (`benchmarks/datasets/v3_heldout`):** 178 words + 35 sentences programmatically verified to have 0% overlap with `seed-v1`, `v2_realworld`, Section 9, and `DirectNepaliAliasesData.kt`.
5. **Android Studio device profiling suite:** Added `AksharTransliterationProfilingTest.kt`, `benchmarks/tools/android_profile.sh`, and `docs/research/ANDROID_STUDIO_PROFILING_GUIDE.md` so the owner can measure real APK/AAB size, Android PSS, CPU, cold start, sustained typing, battery, and thermals on a physical phone.
6. **Updated ADR-0005 & Akshar-Owned Model Training Plan:** Updated [ADR-0005](docs/adr/0005-nikit-transliteration-integration.md) for the revised priority order (Accuracy > Responsiveness > Privacy/Offline > CPU/RAM/Battery > Maintainability > APK size; 1–2 MB net target) and added [AKSHAR_OWNED_MODEL_TRAINING_PLAN.md](docs/research/AKSHAR_OWNED_MODEL_TRAINING_PLAN.md).

Production typing behavior is **unchanged** (`TransliterationEnhancementConfig.DISABLED` produces byte-identical output to v0.7.0). Zero third-party model weights, APKs, or unlicensed assets are committed.

## Key Host Measurements (Raspberry Pi 5, ARM64 Cortex-A76 Linux)

*All physical Android device metrics remain `NOT_MEASURED` pending Android Studio profiling.*

| Variant | seed 120 T1 / p95 | v2 270 T1 / p95 | `v3_heldout` 178w T1 / T5 | `v3_heldout` 35 sents Exact / WER | Nepalipi 4,092 T1 / T5 |
| :--- | ---: | ---: | ---: | ---: | ---: |
| **Current Akshar v0.7.0** | 99.17% / 4.50 ms | 98.52% | 82.58% / 91.01% | 62.86% / 8.33% | 36.34% / 48.92% |
| **Arch A Opt (Bilingual)** | **99.17% / 3.86 ms** | **98.89%** | **87.64% / 94.38%** | 68.57% / 6.58% | 40.49% / 53.52% |
| `v5_tiny` INT8 + AKD (raw) | 84.17% | 77.78% | 78.65% / 84.27% (0% Eng) | — | 66.96% / 86.27% |
| **Arch D (`v5_tiny` INT8 + AKD, OOV-only)** | 99.17% | 98.89% | **91.57% / 96.07%** (20.2% gated) | **74.29% / 5.70%** (4.8% gated) | 51.81% |
| **Arch D (`v5_tiny` INT8 + AKD, f200/c0.5)** | 99.17% | 98.15% | **93.82% / 97.19%** (32.0% gated) | **77.14% / 6.14%** (12.7% gated) | 56.31% |
| Arch D (`v5_tiny` INT4 + AKD, f200/c0.5) | — | — | 95.51% / 96.63% | 77.14% / 6.14% | — |

## Strict Offline & F-Droid Compliance

- Zero `INTERNET` permission, zero network calls, zero bundled `.tlmw`/`.onnx` weights, zero new Rust crates.
- `tools/sbom/validate_compliance.py` and `tools/fdroid/validate_fdroid.py` both pass.
- MIT attribution for `NikitHamal/transliteration` is preserved in `NOTICE`, `app/src/main/assets/license/notice.txt`, `THIRD_PARTY_NOTICES.md`, and adapted source headers.

## Verification

- `./gradlew -Pakshar.kmpOnly=true :core:nepali-linguistics:jvmTest` (all 153+ tests pass)
- `AKSHAR_TEST_V5_TINY_DIR=... cargo test --locked` in `lib/native/src/main/rust` (4/4 Rust tests pass)
- `python3 -m unittest discover -s benchmarks/tools -p 'test_*.py'`
- `python3 -m unittest discover -s tools/themes -p 'test_*.py'`
- `python3 scripts/wiki/validate.py` & `scripts/wiki/check_docs_impact.py`
- `python3 tools/sbom/validate_compliance.py` & `tools/fdroid/validate_fdroid.py`
