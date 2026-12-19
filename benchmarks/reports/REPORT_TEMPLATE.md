# Akshar (अक्षर) vs. Google Gboard — Benchmark Report Template

> **Template Notice:** Every metric cell below is initialized to `NOT_MEASURED`. Replace a cell **only** with real, reproducible empirical measurements produced by `benchmarks/tools/evaluate.py` and physical-device instrumentation under the protocol in [`docs/BENCHMARK_METHODOLOGY.md`](../../docs/BENCHMARK_METHODOLOGY.md). **Never fabricate, extrapolate, or merge offline and online scores.**

---

## 1. Run Metadata & Dataset Provenance

| Field | Value |
| :--- | :--- |
| **Report Date (UTC)** | `YYYY-MM-DDTHH:MM:SSZ` |
| **Operator / Auditor** | `NOT_MEASURED` |
| **Benchmark Dataset Version** | `0.1.0-seed` (`seed-v1`, 215 curated seed items toward 5,000-example target) |
| **Dataset Status** | `provisional_seed_awaiting_linguist_review` |
| **Manifest SHA-256 Verification** | `NOT_MEASURED` *(must show `PASS` from `check_leakage.py`)* |
| **Training-Pair Leakage Check** | `NOT_MEASURED` *(must show `0 findings` against active training pairs)* |
| **Unigram Vocab Coverage (Informational)** | `NOT_MEASURED` |

---

## 2. Device, Software & Test-Condition Matrix

Offline and online modes MUST be tested on the **same physical device** with identical input sequences and fresh profile state, and reported in strictly separate columns.

| Test Condition | Akshar (Offline) | Google Gboard (Offline) | Google Gboard (Online — Reference Only) |
| :--- | :--- | :--- | :--- |
| **Package / Bundle ID** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **App Version (`versionName` / `versionCode`)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **Git Commit SHA** | `NOT_MEASURED` | `N/A (proprietary)` | `N/A (proprietary)` |
| **Nepali Language Pack / Model Version** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **Input Mode Evaluated** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **Network Mode** | `offline_airplane_mode` | `offline_airplane_mode` | `online_wifi` |
| **Personalization / History State** | `fresh_install_zero_user_history` | `fresh_install_zero_user_history` | `fresh_install_zero_user_history` |
| **Physical Device Model** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **SoC & RAM** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **OS & Exact Build / API Level** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| **Display Refresh Rate / Battery Start %** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |

---

## 3. Side-by-Side Evaluation Results (All 16 Benchmark Categories)

> **Primary Apples-to-Apples Comparison:** **Akshar (Offline)** vs. **Google Gboard (Offline)**.  
> **Gboard (Online)** is listed strictly in an isolated column because cloud-assisted decoding has fundamentally different network and privacy properties.

| # | Benchmark Category / Metric | Akshar (Offline) | Gboard (Offline) | Gboard (Online — Ref.) | Notes / Scope |
| :-: | :--- | :---: | :---: | :---: | :--- |
| 1 | **Romanized Word Transliteration — Coverage** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | `romanized_words.jsonl` (120 seed items) |
| 2 | **Romanized Sentence Transliteration — Exact Match** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | `romanized_sentences.jsonl` (30 seed items) |
| 3 | **Top-1 Accuracy (Romanized Words)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | NFC + `acceptable_alternatives` |
| 4 | **Top-3 Accuracy (Romanized Words)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | NFC + `acceptable_alternatives` |
| 5 | **Character Error Rate (CER — Words / Sentences)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Corpus micro-average Levenshtein CER |
| 6 | **Word Error Rate (WER — Sentences)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Corpus micro-average token WER |
| 7 | **Nepali Spelling Correction (Top-1 / Top-3 / CER)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | 20 Devanagari typo cases (`spelling_correction.jsonl`) |
| 8 | **False Autocorrection Rate (FAR)** *(lower is better)* | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | 20 protected `must_not_autocorrect` Nepali words |
| 9 | **Mixed Nepali–English Typing (English Preservation / Mixed WER)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | 16 Latin/URL/email words + 10 mixed sentences |
| 10 | **Contextual Prediction (Next-Word Top-1 / Top-3 & Disambiguation)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | In-sentence `pani` + future `0.2.0` next-word split |
| 11 | **Offline vs. Online Delta** | `N/A (100% offline)` | `NOT_MEASURED` | `NOT_MEASURED` | Explicit separation verified |
| 12 | **Typing Latency — Engine / Touch-to-Frame (p50 / p95 / p99 ms)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Report engine & physical-device layers separately |
| 13 | **Memory Consumption (Idle / Peak / 15-min PSS or Dirty MB)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | `dumpsys meminfo` (Android) / Instruments (iOS) |
| 14 | **Battery Consumption (mAh & CPU ms per 5,000 keystrokes)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Controlled 30-min Airplane Mode workload |
| 15 | **Dictionary Size (Compressed Bytes / Uncompressed Bytes)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Split by `ne_NP` + `en_US` where observable |
| 16 | **Cold-Start Performance (Cold p50 / p95 ms; Warm p50 / p95 ms)** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | Macrobenchmark / SurfaceFlinger TTID (≥ 10 runs) |
| + | **Unicode Composition & Akshara Deletion Exact Match** | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` | `unicode_composition.jsonl` (25 seed items) |

---

## 4. Per-Category Linguistic Breakdown

### 4.1 Romanized Words Breakdown (`romanized_words.jsonl`)

| Sub-Category | Seed Items | Akshar Top-1 / Top-3 / CER | Gboard Offline Top-1 / Top-3 / CER | Gboard Online Top-1 / Top-3 / CER |
| :--- | ---: | :---: | :---: | :---: |
| `standard_nepali` | 38 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `romanized_variation` | 30 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `ambiguous` | 12 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `complex_conjuncts_and_geography` | 24 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `english_preservation` | 16 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |

### 4.2 Romanized Sentences Breakdown (`romanized_sentences.jsonl`)

| Sub-Category | Seed Items | Akshar Exact / CER / WER | Gboard Offline Exact / CER / WER | Gboard Online Exact / CER / WER |
| :--- | ---: | :---: | :---: | :---: |
| `mixed_nepali_english` | 10 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `colloquial_chat` | 8 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `formal_and_greetings` | 6 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |
| `questions_and_dates` | 6 | `NOT_MEASURED` | `NOT_MEASURED` | `NOT_MEASURED` |

---

## 5. Failure Analysis & Known Limitations

- **Top Failure Modes (Akshar):** `NOT_MEASURED` *(list specific missed item IDs and linguistic causes after measurement)*
- **Top Failure Modes (External Comparator):** `NOT_MEASURED`
- **Dataset Scope Caveat:** Remember that `0.1.0-seed` contains 215 curated seed items (`provisional_seed_awaiting_linguist_review`) toward the 5,000-example benchmark target. Results on `0.1.0-seed` are directional early diagnostics, not statistically final parity claims.

---

## 6. Reproducibility Artifacts & Integrity Attestation

### Commands Executed
```bash
python3 benchmarks/tools/check_leakage.py
python3 -B -m unittest -v benchmarks/tools/test_benchmark.py
python3 benchmarks/tools/evaluate.py --predictions <path> --device-info <path> --format json --output <path>
```

### Integrity Checklist (All Boxes Required Before Publication)
- [ ] Zero Gboard or proprietary IME outputs were used as ground truth or scraped into training/dictionary assets.
- [ ] `check_leakage.py` exited `0` with verified `MANIFEST.json` SHA-256 digests and zero training-pair overlap.
- [ ] Offline and online runs were executed separately and never merged.
- [ ] Exact device specs, OS version, keyboard versions, and Git SHA are disclosed above.
- [ ] Every unmeasured metric remains literally `NOT_MEASURED`.
- [ ] Raw prediction JSONL and JSON report artifacts are archived with SHA-256 checksums.
