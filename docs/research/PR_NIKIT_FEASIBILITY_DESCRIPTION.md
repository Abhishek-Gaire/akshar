# PR: NikitHamal/transliteration feasibility study + opt-in Architecture A PoC

**Branch:** `feat/nikit-transliteration-feasibility` → `main` (do not merge without owner review)

## Summary

This PR checks whether ideas, data or models from [NikitHamal/transliteration](https://github.com/NikitHamal/transliteration) (MIT, commit `a555f6d3`) can improve Akshar's Romanized Nepali engine without breaking Strict Offline or licensing rules. It adds:

- **An opt-in, model-free "Architecture A" rules PoC.** It is disabled by default, and production output is byte-identical to `v0.7.0-alpha.1`.
- **An opt-in sentence grammar post-processor.**
- **A reproducible comparison harness and report** covering current Akshar, Arch A, Nikit `v6_pro`/`v5_tiny` (INT8/INT4-sim) and an Arch D hybrid.
- **A feasibility study and ADR-0005 (Proposed).** It recommends a two-track rollout.

No neural weights, APKs, scratch harnesses or third-party datasets are committed. Nothing was published, and the upstream author was not contacted.

## What changed

| Area | Files |
| :--- | :--- |
| Engine (opt-in) | `NikitInspiredEnhancements.kt` (`TransliterationEnhancementConfig`), `DirectNepaliAliasesData.kt`, `NepaliGrammarPostProcessor.kt`; hooks in `RomanizedNepaliTransliterator.kt`, `NepaliMorphologyEngine.kt`, `NepaliPhonetics.kt`, `PhoneticSyllableLattice.kt`; `--enhanced-rules` in `AksharBenchmarkCli.kt` |
| Compatibility | Explicit `RomanizedNepaliTransliterator(lexicon, englishEngine)` constructor keeps JVM descriptors and the Swift/ObjC selector |
| Tests | `NikitInspiredEnhancementsTest.kt`; `benchmarks/tools/test_compare_nikit_akshar.py` (19 tests) |
| Benchmarks | `benchmarks/tools/compare_nikit_akshar.py`, `benchmarks/tools/jvm/AksharHybridRunner.java`, `benchmarks/reports/nikit-vs-akshar.md` |
| Docs | `docs/research/NIKIT_TRANSLITERATION_FEASIBILITY.md`, `docs/adr/0005-nikit-transliteration-integration.md`, ADR index, `CHANGELOG.md`, `sdk/API_STABILITY.md`, `benchmarks/README.md`, `wiki/Akshar-Engine.md` |
| Licensing | MIT notice for NikitHamal/transliteration in `NOTICE`, `app/src/main/assets/license/notice.txt`, `THIRD_PARTY_NOTICES.md` |

## Measured results (host only: Raspberry Pi 5, Cortex-A76, Linux aarch64)

Android device and emulator metrics are `NOT_MEASURED`.

**Word Top-1:**

| Variant | seed 120 | v2 270 | Section 9 (56, in-sample) | Nepalipi 4,092 (T1 / T5) |
| :--- | ---: | ---: | ---: | ---: |
| Current Akshar | 99.17% | 98.52% | 75.00% | 36.34% / 48.92% |
| Arch A | 99.17% | 98.89% | 98.21% | 40.49% / 53.52% |
| Nikit `v6_pro` (raw) | 85.83% | 78.52% | 83.93% | 69.31% / 87.61% |
| `v5_tiny` INT8 + AKD | 84.17% | 77.78% | 82.14% | 66.96% / 86.27% |
| Arch D, g = 0 | 99.17% | 98.89% | 100.00% | 51.81% |
| Arch D, g = 0.5 | 99.17% | 98.15% | 100.00% | 56.31% |

**English preservation:** 100% for Akshar, Arch A and Arch D; 0% for raw neural output.

**Nepalipi 120 sentences (WER):**

| Variant | WER |
| :--- | ---: |
| Current Akshar | 18.11% (corrected from 20.39% after a danda bug in the old driver) |
| Arch A + grammar | 16.48% |
| Arch D, g = 0.5 | 14.62% |
| `v6_pro` editor | 11.09% |

**Latency (Nepalipi mean / p95):**

| Variant | Mean | p95 |
| :--- | ---: | ---: |
| Current Akshar | 0.88 ms | 1.88 ms |
| Arch A | 1.77 ms | 3.95 ms |
| Arch D, g = 0 | 7.25 ms | 20.59 ms |

Arch A's seed p95 is 6.3 ms, which is above the 5 ms CI ceiling. This is one reason it stays opt-in.

**Size:**

| Item | Delta |
| :--- | ---: |
| Arch A | +50,411 B compressed JVM bytecode |
| `v5_tiny` fallback | about +2.8 MB compressed |

The existing `libfl_native.so` stub already ships 5.5 MB uncompressed across 4 ABIs. A size-optimized release profile would shrink it independently of this work.

## Backward compatibility

- Default `DISABLED` output shows 0 diffs against saved `v0.7.0` predictions on seed, v2 and Nepalipi 4,092.
- `check_regression.py` reports +0.00 pp.
- `jvmTest` is green.

## Strict Offline / F-Droid

- Arch A is pure Kotlin, so it adds no network access, no permissions and no binary blobs. It is compatible with F-Droid.
- Any neural track (Arch D) stays out of the F-Droid build until the weights have reproducible provenance. That track needs owner approval.

## Verification

- `./gradlew -Pakshar.kmpOnly=true :core:nepali-linguistics:jvmTest`
- `python3 -B -m unittest discover -s benchmarks/tools -p 'test_*.py'`
- `python3 scripts/wiki/validate.py`
- `python3 tools/sbom/validate_compliance.py`
- `python3 tools/fdroid/validate_fdroid.py`

## Owner decisions needed

See §19 of the feasibility study:

1. Track 1 default-on criteria.
2. Upstream provenance outreach, or an Akshar-trained model.
3. Whether non-F-Droid builds may bundle third-party weights.
4. The native-library size fix.

🤖 Generated with [Claude Code](https://claude.com/claude-code)
