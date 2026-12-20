# Akshar Benchmark

**Akshar Benchmark** (`benchmarks/`) is Akshar's reproducible, pure-Python evaluation harness, curated evaluation dataset suite, and leakage-prevention framework for measuring Nepali typing quality and runtime performance transparently.

Akshar uses **Google Gboard** as its primary external quality comparator - evaluated strictly against **human-verified Nepali linguistic ground truth**, never by copying Gboard's outputs or scraping proprietary suggestions.

> [!CAUTION]
> **Strict Epistemic Integrity (Non-Negotiable):**
> - **Zero fabricated scores:** Akshar **never** invents, estimates, or extrapolates benchmark scores, latency percentiles, memory figures, or battery measurements.
> - **No unverified claims against Gboard:** Akshar does **not** claim to match or beat Google Gboard without published, reproducible, timestamped measurements taken on real hardware. Physical-device comparative runs against Gboard have **not yet been conducted** and remain `NOT_MEASURED`.
> - **Suite maturity disclosure (`0.1.0-seed` + `0.2.0-expanded`):** Alongside the frozen **215-item `0.1.0-seed`** suite, Akshar now evaluates on the disjoint **490-item `0.2.0-expanded`** real-world suite (`benchmarks/datasets/v2_realworld/`, `provisional_curated_realworld_eval`, `human_verified: false`, 705 combined provisional items toward the 5,000-example human-verified target). See [`benchmarks/reports/v2-realworld-evaluation.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/v2-realworld-evaluation.md) for reproducible before/after offline results.

---

## Seed Dataset Inventory (`benchmarks/datasets/`)

<!-- AKSHAR:GENERATED:START id="benchmark-datasets" -->
- **Suite:** `akshar-nepali-benchmark` (`0.1.0-seed` / `seed-v1`)
- **Status:** `provisional_seed_awaiting_linguist_review` · License: `CC0-1.0`
- **Seed Size vs. Target:** **215** curated seed items toward **5,000** full human-verified target

| Dataset | Items | Categories | SHA-256 (prefix) | File |
| :--- | ---: | :--- | :--- | :--- |
| `romanized_words` | 120 | standard_nepali: 38, romanized_variation: 30, ambiguous: 12, complex_conjuncts_and_geography: 24, english_preservation: 16 | `d60c04dda703` | [`romanized_words.jsonl`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/romanized_words.jsonl) |
| `romanized_sentences` | 30 | mixed_nepali_english: 10, colloquial_chat: 8, formal_and_greetings: 6, questions_and_dates: 6 | `4fddfdcce411` | [`romanized_sentences.jsonl`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/romanized_sentences.jsonl) |
| `spelling_correction` | 40 | typo_correction: 20, valid_proper_noun: 12, valid_cultural_term: 4, valid_colloquial: 3, valid_literary: 1 | `bebae80df26c` | [`spelling_correction.jsonl`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/spelling_correction.jsonl) |
| `unicode_composition` | 25 | devanagari_conjunct: 8, eyelash_ra: 5, preeti_ikar_reorder: 6, akshara_deletion: 6 | `6830930bdb07` | [`unicode_composition.jsonl`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/unicode_composition.jsonl) |

*Source: [`benchmarks/datasets/MANIFEST.json`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/MANIFEST.json)*
<!-- AKSHAR:GENERATED:END id="benchmark-datasets" -->

---

## 16-Category Evaluation Protocol

Full mathematical definitions live in [`docs/BENCHMARK_METHODOLOGY.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/BENCHMARK_METHODOLOGY.md). Any metric not executed in a run is emitted verbatim as **`NOT_MEASURED`** by `benchmarks/tools/evaluate.py`:

| # | Category | Metric / Engineering Target `[TARGET]` |
| :-: | :--- | :--- |
| 1 | **Romanized Word Transliteration** | Single-token isolation across standard, variation, ambiguous, conjuncts/geography, and English tokens |
| 2 | **Romanized Sentence Transliteration** | Full word-aligned Nepali & mixed Nepali–English sentences |
| 3 | **Top-1 Accuracy** | NFC match against `expected` ∪ `acceptable_alternatives` (`[TARGET] ≥ 90%` mature held-out; `≥ 80%` Alpha) |
| 4 | **Top-3 Accuracy** | Any top-3 candidate in NFC accepted set (`[TARGET] ≥ 97%` mature held-out) |
| 5 | **Character Error Rate (CER)** | Micro-averaged NFC codepoint Levenshtein distance / reference codepoints |
| 6 | **Word Error Rate (WER)** | Micro-averaged whitespace-token Levenshtein distance on sentences |
| 7 | **Nepali Spelling Correction** | Devanagari typo correction Top-1, Top-3, and CER |
| 8 | **False Autocorrection Rate (FAR)** | Rate of wrongly mutating protected valid Nepali proper nouns / cultural / colloquial words (`[TARGET] < 2.0%`) |
| 9 | **Mixed Nepali–English Typing** | English Preservation Rate + mixed-sentence WER/CER (100% bypass for URLs, emails, `@handles`, `#hashtags`) |
| 10 | **Contextual Prediction** | Homograph disambiguation (`पनि` vs `पानी`) & next-word prediction (`45`-item `contextual_prediction.jsonl` track in `0.2.0-expanded`) |
| 11 | **Offline vs. Online Separation** | Strict mode separation: **Akshar Offline vs. Gboard Offline (Airplane Mode)** primary; Gboard Online always in a separate labeled column |
| 12 | **Typing Latency (p50 / p95 / p99)** | Engine query latency (`[TARGET] p50 < 15 ms`, `p95 < 30 ms`) separated from device touch-to-frame time (`p95 < 16.6 ms`) |
| 13 | **Memory Consumption** | Android `dumpsys meminfo` PSS & iOS Xcode Instruments RSS (`[TARGET] ≤ 14 MB` engine+lexicon) |
| 14 | **Battery Consumption** | Standardized 5,000-keystroke / 30-min Airplane Mode `batterystats` comparison over ≥ 3 trials |
| 15 | **Dictionary Size** | Exact compressed & uncompressed bytes split by `ne_NP` / `en_US` (`[TARGET] ≤ 8 MiB` compressed combined) |
| 16 | **Cold-Start Performance** | Macrobenchmark TTID cold start (`[TARGET] p95 < 350 ms`) and warm open (`p50 < 80 ms`) |

Plus the **Bonus Verification Gate**: 100% strict codepoint exact match on `unicode_composition.jsonl` (conjuncts, eyelash-ra `र्‍`, ZWNJ, Preeti `ि` reorder, and akshara deletion boundaries).

---

## Leakage Prevention & Reproducible Execution

Training and evaluation data are strictly separated:
- **Pair-level / sentence-level training leakage (`--training-pairs`):** **Hard failure** (zero overlap allowed between `benchmarks/datasets/*.jsonl` and any supervised transliteration/correction/sentence training table).
- **Unigram vocabulary coverage (`--vocab-file`):** **Informational only (`vocab_coverage_ratio`)**, transparently separating in-vocabulary vs. out-of-vocabulary performance without conflating common Nepali dictionary words with supervised pair leakage.

Run locally with Python 3 standard library only (zero `pip` packages):

```bash
# 1. Verify manifest SHA-256 checksums, schemas, NFC compliance, duplicates & leakage
python3 benchmarks/tools/check_leakage.py

# 2. Run evaluator and regression tests
python3 -B -m unittest discover -v -s benchmarks/tools -p 'test_*.py'

# 3. Evaluate engine prediction JSONL into deterministic Markdown or JSON report
python3 benchmarks/tools/evaluate.py \
  --predictions path/to/engine_predictions.jsonl \
  --device-info path/to/device_info.json \
  --format markdown \
  --output benchmarks/reports/run_YYYYMMDD.md
```

Pull requests that change the engine, dictionaries or benchmark tools trigger the Android job. Its JVM benchmark evaluates the 215 frozen seed items. The summary shows the baseline, current result and change for each tracked metric. Download `report.json` to [replay the comparison](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/README.md#compare-a-pull-request-with-the-seed-baseline) or read the saved table in `changes.md`. Use the [report template](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/REPORT_TEMPLATE.md) for separate physical-device comparisons.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Akshar Engine](Akshar-Engine) · [Akshar Corpus](Akshar-Corpus) · [Testing](Testing) · [Development Progress](Development-Progress)
- **Repository:** [`benchmarks/README.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/README.md) · [`docs/BENCHMARK_METHODOLOGY.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/BENCHMARK_METHODOLOGY.md) · [`benchmarks/datasets/MANIFEST.json`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/MANIFEST.json) · [`benchmarks/reports/REPORT_TEMPLATE.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/REPORT_TEMPLATE.md)
