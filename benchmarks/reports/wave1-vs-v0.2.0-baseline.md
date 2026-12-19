# Akshar Engine Benchmark Comparison: `v0.2.0-alpha.1` Baseline vs. Wave 1 (`v0.3.0-alpha.1` Candidate)

> **Benchmark Provenance Notice:** All numbers below were measured reproducibly on GitHub Actions (`ubuntu-latest`, JDK 17) via `:core:nepali-linguistics:runBenchmark` and `benchmarks/tools/evaluate.py` against the frozen `0.1.0-seed` dataset (215 items across 4 tracks) with the bundled 50,234-word Nepali (`akshar_ne_v1.tsv`) and 58,000-word English (`akshar_en_v1.tsv`) offline dictionaries. The `0.1.0-seed` dataset is a provisional developer-curated seed benchmark and is strictly separated from training/lexicon sources (`benchmarks/tools/check_leakage.py` PASS). External Gboard comparison numbers are intentionally not included here until physical-device human-verified benchmark evaluations are recorded.

## Measured Runs

| Run | Git Commit | CI Workflow Run | Scope |
|---|---|---|---|
| **Baseline (`v0.2.0-alpha.1` unmodified engine)** | `df8aec50` | [50476838750](https://github.com/Rajsitaula/akshar/actions/runs/50476838750) | Pre-Wave 1 KMP engine |
| **Wave 1 Upgraded Engine (`v0.3.0-alpha.1` candidate)** | `529d006c` | [50481375230](https://github.com/Rajsitaula/akshar/actions/runs/50481375230) | Dual-path `x -> छ` / `क्ष`, Nepali morphology engine, 2-word trigram context, expanded bigrams, local user bigram learning, virama/nasal/conjunct autocorrect |

## Side-by-Side Metrics

| Category / Metric | Baseline (`df8aec50`) | Wave 1 (`529d006c`) | Change |
|---|---:|---:|---:|
| **Romanized Words Top-1** | 98.33% | **99.17%** | +0.84 pp |
| **Romanized Words Top-3** | 99.17% | **100.00%** | +0.83 pp |
| **Romanized Words Top-5** | 99.17% | **100.00%** | +0.83 pp |
| - `standard_nepali` Top-1 | 100.00% | **100.00%** | 0.00 pp |
| - `romanized_variation` Top-1 | 96.67% | **100.00%** | +3.33 pp |
| - `complex_conjuncts_and_geography` Top-1 | 100.00% | **100.00%** | 0.00 pp |
| - `ambiguous` Top-1 | 91.67% | **91.67%** | 0.00 pp |
| - `english_preservation` Top-1 | 100.00% | **100.00%** | 0.00 pp |
| **Romanized Words CER** | 0.0093 | **0.0046** | -50.2% error |
| **Romanized Sentences Top-1** | 73.33% | **86.67%** | **+13.34 pp** |
| **Romanized Sentences Top-3** | 73.33% | **86.67%** | **+13.34 pp** |
| **Romanized Sentences WER** | 0.0625 | **0.0347** | **-44.4% error** |
| **Romanized Sentences CER** | 0.0247 | **0.0123** | **-50.1% error** |
| **Spelling Correction Top-1** | 65.00% | **95.00%** | **+30.00 pp** |
| **Spelling Correction Top-3** | 75.00% | **95.00%** | **+20.00 pp** |
| **False Autocorrection Rate (FAR)** | 0.00% | **0.00%** | 0.00 pp (Zero) |
| **Unicode Composition Exact Match** | 100.00% | **100.00%** | 0.00 pp (100%) |
| **Contextual Next-Word Top-3** | 11.70% | **13.83%** | +2.13 pp |
| **Contextual Next-Word Top-1** | 8.51% | 7.45% | -1.06 pp (see notes) |
| **Transliteration Latency `p50` / `p95`** | 0.21 ms / 0.44 ms | **0.30 ms / 0.59 ms** | +0.09 / +0.15 ms (<0.6 ms) |
| **JVM Heap (108k words loaded)** | 32.58 MB | **32.86 MB** | +0.28 MB |
| **Cold Start `p50`** | 793.35 ms | 1207.42 ms | +414.07 ms (runner variance + trigram/morphology init) |

## Honest Analysis of Regressions & Remaining Weaknesses

1. **Contextual Next-Word Top-1 dipped slightly (-1.06 pp: 8.51% -> 7.45%), while Top-3 rose (+2.13 pp: 11.70% -> 13.83%):**
   - Expanding general Nepali bigrams from 110 to 239 and adding 171 general trigrams broadened next-word recall (lifting Top-3), while introducing competing frequent continuations for short pronouns/nouns in out-of-domain seed sentences. Genuine human-verified corpus n-grams from Akshar Corpus / Akshar Lab will be required to lift Top-1 next-word accuracy substantially above ~15-30%.
2. **Cold Start increased on CI runner (793 ms -> 1207 ms):**
   - Loading 50k Nepali + 58k English entries plus initializing the expanded bigram/trigram tables on GitHub's shared runner measured ~1.2 s. Future optimization (compact binary trie/FST dictionary format) is tracked for Wave 2.
3. **Ambiguous Words remain at 91.67% Top-1:**
   - Context-free ambiguous Romanized pairs (`pani` -> `पनि` vs `पानी`, `kam` -> `काम` vs `कम`) cannot exceed ~92% in isolation without preceding sentence context; contextual sentence accuracy rose from 73.33% to 86.67%.
4. **Provisional Dataset Scope:**
   - The `0.1.0-seed` dataset covers 215 items and is not yet a substitute for the target 5,000-item human-verified Nepali benchmark suite or physical-device comparison against Gboard.
