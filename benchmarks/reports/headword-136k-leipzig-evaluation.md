# Akshar Engine Evaluation - 136,940-Word Headword Lexicon + Leipzig CC-BY-4.0 Calibration

- **Date:** 2026-12-19
- **Engine:** `:core:nepali-linguistics` (`0.4.0-alpha.1` + headword lexicon integration + O(1) `AKD1` `wordMetaTable` index)
- **Hardware (local reproducible run):** Linux ARM64 JVM (OpenJDK 17, Raspberry Pi class); GitHub Actions `ubuntu-latest` x86_64 results are published automatically in CI job summaries
- **Evaluated Suites:**
  - Frozen `0.1.0-seed` (`benchmarks/datasets/`, 215 items)
  - Disjoint `0.2.0-expanded` (`benchmarks/datasets/v2_realworld/`, 490 items)
  - Total: **705 benchmark items** + empirical out-of-sample vocabulary coverage over University of Leipzig `nep_news_2020_100K` (`CC-BY-4.0`, 1,308,694 running Devanagari tokens / 104,622 unique types)

## 1. Lexicon Composition & Provenance Summary

| Component | Baseline (`50k AKD1`) | Upgraded (`136k + Leipzig AKD1`) | Delta |
| :--- | ---: | ---: | ---: |
| **Compiled Nepali Words (`akshar_ne_v1.akd`)** | 50,000 | **136,940** | +86,940 (2.74x) |
| **MWE / Contextual Bigram Heads** | 0 | **8,324** (12,000 Leipzig bigrams + 9,966 MWEs) | +8,324 |
| **Raw `akshar_ne_v1.akd` Size** | 1,327.2 KB | **4,255.1 KB** | +2,927.9 KB |
| **Gzip-9 Compressed Size (APK impact)** | 626.7 KB | **1,995.3 KB** (~1.95 MiB) | +1,368.6 KB (~1.34 MiB) |
| **Definitions / Meanings / Examples in Asset** | 0 | **0** (all 136,940 entries verified pure NFC Devanagari `<= 64` chars) | 0 |
| **Frequency Calibration** | Provisional (Hunspell heuristics) | **Empirical** (`nep_news_2020_100K`, `CC-BY-4.0`, 20,493 attested entries; unattested extended headwords remain `FLAG_EXTENDED_VOCABULARY`) | Empirical |

**Provenance separation (factual):**
- Base 50,000 words: Madan Puraskar Pustakalaya (MPP) / LibreOffice `ne_NP` (`LGPL-2.1-only`).
- Extended headword-only vocabulary (`word` field strictly; zero definitions, meanings, examples, grammar, or etymology): extracted from [`bikashpadhikari/nepali-brihat-sabdakosh-json`](https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json) (underlying work: Nepal Academy's *Nepali Brihat Sabdakosh*, extracted from a third-party Android app; repository MIT covers code only, dictionary data license unknown, no written permission obtained). Integrated by explicit project-owner decision (`2026-12-19`), recorded separately from verified licensing facts in [`app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json`](../../app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json).
- Empirical word frequencies & 12,000 adjacent bigrams (aggregate counts only, zero raw sentences): University of Leipzig Corpora Collection `nep_news_2020_100K` (`CC-BY-4.0`).

## 2. Empirical Vocabulary Coverage (Leipzig `nep_news_2020_100K`)

Measured across all **1,308,694** Devanagari running tokens (**104,622** unique Devanagari word types) in `nep_news_2020_100K-words.txt`:

| Lexicon | Attested Unique Types | Type Coverage | Covered Running Tokens | Token Coverage |
| :--- | ---: | ---: | ---: | ---: |
| **Baseline (`50,000` MPP)** | 14,229 | 13.60% | 856,967 | 65.48% |
| **Upgraded (`136,940` Merged Union)** | **19,305** | **18.45%** | **907,641** | **69.35%** |
| **Net Gain** | **+5,076 types (+35.7% rel.)** | **+4.85 pp** | **+50,674 tokens** | **+3.87 pp** |

## 3. Linguistic Benchmark Results (705 Items Total)

### 3.1 Frozen `0.1.0-seed` Suite (215 Items)

| Metric | Baseline (`50k AKD1`) | Upgraded (`136k + Leipzig AKD1`) | Delta |
| :--- | ---: | ---: | ---: |
| Romanized Words Top-1 (120) | 99.17% | **99.17%** | 0.00 pp |
| Romanized Words Top-3 / Top-5 | 100.00% / 100.00% | **100.00% / 100.00%** | 0.00 pp |
| English Code-Switch Preservation | 100.00% | **100.00%** | 0.00 pp |
| Romanized Sentences Top-1 (30) | 100.00% | **100.00%** | 0.00 pp |
| Romanized Sentences WER / CER | 0.00% / 0.00% | **0.00% / 0.00%** | 0.00 pp |
| Spelling Correction Top-1 (20 typos) | 95.00% | **95.00%** | 0.00 pp |
| False Autocorrection Rate (20 protected) | 0.00% | **0.00%** | 0.00 pp |
| Unicode Composition Exact (25) | 100.00% | **100.00%** | 0.00 pp |
| **Open-Domain Next-Word Prediction Top-1** | 7.45% | **10.64%** | **+3.19 pp (+42.8% rel.)** |
| **Open-Domain Next-Word Prediction Top-3** | 15.96% | **18.09%** | **+2.13 pp (+13.3% rel.)** |

### 3.2 Disjoint `0.2.0-expanded` Real-World Suite (490 Items)

| Metric | Baseline (`50k AKD1`) | Upgraded (`136k + Leipzig AKD1`) | Delta |
| :--- | ---: | ---: | ---: |
| Romanized Words Top-1 (270) | 98.52% | **98.52%** | 0.00 pp |
| Romanized Words Top-3 / Top-5 | 99.63% / 100.00% | **99.63% / 100.00%** | 0.00 pp |
| English Code-Switch Preservation | 100.00% | **100.00%** | 0.00 pp |
| Romanized Sentences Top-1 (65) | 98.46% | **98.46%** | 0.00 pp |
| Romanized Sentences WER / CER | 0.34% / 0.13% | **0.34% / 0.13%** | 0.00 pp |
| Spelling Correction Top-1 (60 typos) | 100.00% | **100.00%** | 0.00 pp |
| False Autocorrection Rate (50 protected) | 0.00% | **0.00%** | 0.00 pp |
| Contextual Prediction Top-1 / Top-3 (45) | 93.33% / 95.56% | **93.33% / 95.56%** | 0.00 pp |
| **Open-Domain Next-Word Prediction Top-1** | 9.47% | **10.53%** | **+1.05 pp (+11.1% rel.)** |
| **Open-Domain Next-Word Prediction Top-3** | 11.58% | **14.21%** | **+2.63 pp (+22.7% rel.)** |

## 4. Latency, Memory & Engineering Guardrails

Measured on the same ARM64 JVM host (pre- vs post-upgrade, including the new lazy O(1) `wordMetaTable` optimization in `AksharBinaryLexicon.kt`):

| Resource / Latency Metric | Baseline (`50k AKD1`) | Upgraded (`136k + Leipzig AKD1`) | Notes |
| :--- | ---: | ---: | :--- |
| JVM Heap RSS (Engine + Dictionaries) | 9.17 - 9.20 MB | **13.67 MB** | +4.47 MB (still -59% vs legacy 33.45 MB TSV loader) |
| Cold-Start Load p50 | 956 - 985 ms | **1,007 - 1,055 ms** | +51 - 70 ms |
| `0.1.0-seed` Romanized Word p50 / p95 | 1.14 / 2.99 ms | **1.65 / 3.26 ms** | O(1) `wordMetaTable` cut p95 from 8.44 ms to 3.26 ms (2.6x speedup) |
| `0.2.0-expanded` Romanized Word p50 / p95 | 1.23 / 3.64 ms | **1.33 / 4.61 ms** | Well within real-time typing budget |
| `0.1.0-seed` Spelling Correction p50 / p99 | 2.08 / 12.61 ms | **1.74 / 7.76 ms** | Faster than 50k baseline despite 2.74x larger lexicon |
| `0.2.0-expanded` Spelling Correction p50 / p95 | 2.17 / 5.56 ms | **1.84 / 4.53 ms** | Faster than 50k baseline despite 2.74x larger lexicon |
| Prefix Lookup p95 (microbenchmark) | ~0.9 - 1.1 ms | **1.03 - 1.13 ms** | Sub-1.2 ms across 136,940 words |

### Guardrails Added During Integration
1. **Empirical corpus attestation thresholds (`akd_compiler.py`):** Extended headwords require `count >= 5` (`>= 20` for 1-2 character words) in Leipzig `nep_news_2020_100K` before promotion out of `FLAG_EXTENDED_VOCABULARY`, preventing rare OCR/letter artifacts from overriding core everyday vocabulary.
2. **Unranked short extended fragment protection (`RomanizedNepaliTransliterator.kt`):** Bare 1-2 character dictionary headwords (`ठ`, `थ`, `था`) with `FLAG_EXTENDED_VOCABULARY` remain selectable in the candidate strip without hijacking Top-1 over core words (`थाहा`).
3. **Conservative suggestion for archaic extended variants (`NepaliAutocorrectEngine.kt`):** Unranked `FLAG_EXTENDED_VOCABULARY` spellings (`निर्नय`, `कारन`, `कोथा`) remain valid (`isValidWord = true`, `isAutoCommit = false`, 0.00% FAR) while surfacing high-frequency standard core corrections (`निर्णय`, `कारण`, `कोठा`) as a 1-tap suggestion with the verbatim word beside it.
4. **O(1) `wordMetaTable` (`AksharBinaryLexicon.kt`):** Eliminated repeated front-coded block decoding during posting-list and Romanized prefix ranking, cutting 136k Romanized p95 latency by 2.6x with zero changes to the `AKD1` v1 binary format.
