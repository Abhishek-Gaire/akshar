# Akshar (अक्षर) Benchmark Suite

Reproducible, dependency-free (Python 3 stdlib) evaluation harness, curated seed benchmark datasets, and leakage-prevention tooling for **Akshar (अक्षर)** - evaluated against human-verified Nepali linguistic ground truth with **Google Gboard** as the primary external black-box quality comparator.

> [!IMPORTANT]
> **Dataset Status:**
> - **Frozen Seed (`0.1.0-seed` / `seed-v1`):** [`datasets/`](datasets/) contains **215 curated seed items** (`status: provisional_seed_awaiting_linguist_review`, license `CC0-1.0`). Kept strictly unmodified for historical reproducibility across releases.
> - **Expanded Real-World Suite (`0.2.0-expanded` / `v2-realworld`):** [`datasets/v2_realworld/`](datasets/v2_realworld/) contains **490 curated real-world Nepali items** (`status: provisional_curated_realworld_eval`, `human_verified: false`, `split: eval_v2`, license `CC0-1.0`), strictly disjoint from `0.1.0-seed` and training/lexicon data.
> - Both suites remain **provisional** steps toward Akshar's **5,000-example human-verified benchmark target** - not a completed 5,000-example benchmark.
>
> **Integrity Rule:** Never use Google Gboard outputs as ground truth, never scrape proprietary suggestions, and never fabricate scores. Unmeasured metrics MUST remain `NOT_MEASURED`. See [`docs/BENCHMARK_METHODOLOGY.md`](../docs/BENCHMARK_METHODOLOGY.md) for the full 16-category protocol.

---

## Directory Layout

```text
benchmarks/
├── README.md                              # Operational usage guide (this file)
├── ci_baseline.json                       # Reference run and CI limits for the frozen seed
├── datasets/                              # Evaluation-only CC0-1.0 datasets (NEVER mix with training data)
│   ├── MANIFEST.json                      # Version 0.1.0-seed metadata, SHA-256 digests & expanded_suites index
│   ├── romanized_words.jsonl              # 120 single-token Romanized Nepali & English preservation cases (frozen)
│   ├── romanized_sentences.jsonl          # 30 word-aligned Nepali & mixed Nepali-English sentences (frozen)
│   ├── spelling_correction.jsonl          # 40 Devanagari cases (20 typos + 20 must_not_autocorrect FAR checks)
│   ├── unicode_composition.jsonl          # 25 Devanagari conjunct, eyelash-ra, Preeti ि reorder & deletion cases
│   └── v2_realworld/                      # Expanded 0.2.0-expanded real-world suite (490 items, disjoint from seed)
│       ├── MANIFEST.json                  # Version 0.2.0-expanded metadata, exact counts & SHA-256 digests
│       ├── romanized_words.jsonl          # 270 colloquial, variant, proper noun, inflected, ambiguous & English cases
│       ├── romanized_sentences.jsonl      # 65 natural conversational & mixed Nepali-English sentences
│       ├── spelling_correction.jsonl      # 110 cases (60 typos + 50 protected must_not_autocorrect FAR checks)
│       └── contextual_prediction.jsonl    # 45 bigram & trigram contextual next-word prediction cases
├── reports/
│   ├── REPORT_TEMPLATE.md                 # Honest side-by-side publication template (Akshar vs Gboard)
│   ├── wave1-vs-v0.2.0-baseline.md        # Wave 1 vs v0.2.0 seed comparison report
│   ├── v2-realworld-evaluation.md         # Before/after evaluation on 0.2.0-expanded & 0.1.0-seed
│   └── nikit-vs-akshar.md                 # NikitHamal/transliteration feasibility: Akshar vs Arch A vs neural vs Arch D
└── tools/                                 # Pure Python 3 stdlib evaluation & verification tools (Apache-2.0)
    ├── __init__.py
    ├── metrics.py                         # Levenshtein, CER, WER, Top-k, FAR, English preservation, percentiles
    ├── check_leakage.py                   # Schema, NFC, duplicate, manifest SHA-256 & training-pair leakage checks
    ├── evaluate.py                        # Deterministic JSON / Markdown evaluator (emits NOT_MEASURED honestly)
    ├── check_regression.py                # Compare the seed report with the pinned run
    ├── compare_nikit_akshar.py            # Word/sentence/hybrid comparison of prediction TSVs (Akshar vs Nikit)
    ├── android_profile.sh                 # Host helper for APK/AAB size, sideloading test weights, dumpsys meminfo/battery/thermal
    ├── test_benchmark.py                  # Evaluator, integrity and metric tests
    ├── test_compare_nikit_akshar.py       # compare_nikit_akshar unit tests
    ├── test_regression.py                 # CI pass and failure cases
    └── jvm/AksharHybridRunner.java        # Host JVM driver: Akshar / Arch A / Arch D predictions & latency
```

---

## Seed Dataset Inventory (`0.1.0-seed`)

| File | Items | Breakdown | License |
| :--- | ---: | :--- | :--- |
| [`datasets/romanized_words.jsonl`](datasets/romanized_words.jsonl) | 120 | `standard_nepali` (38), `romanized_variation` (30), `ambiguous` (12), `complex_conjuncts_and_geography` (24), `english_preservation` (16) | `CC0-1.0` |
| [`datasets/romanized_sentences.jsonl`](datasets/romanized_sentences.jsonl) | 30 | `mixed_nepali_english` (10), `colloquial_chat` (8), `formal_and_greetings` (6), `questions_and_dates` (6) | `CC0-1.0` |
| [`datasets/spelling_correction.jsonl`](datasets/spelling_correction.jsonl) | 40 | `typo_correction` (20) + protected `must_not_autocorrect: true` valid words (20: proper nouns, cultural, colloquial, literary) | `CC0-1.0` |
| [`datasets/unicode_composition.jsonl`](datasets/unicode_composition.jsonl) | 25 | `devanagari_conjunct` (8), `eyelash_ra` (5), `preeti_ikar_reorder` (6), `akshara_deletion` (6) | `CC0-1.0` |
| **Total (`0.1.0-seed`)** | **215** | Initial curated seed (`provisional_seed_awaiting_linguist_review`) | `CC0-1.0` |

## Expanded Real-World Dataset Inventory (`0.2.0-expanded` / `v2_realworld`)

| File | Items | Breakdown | License |
| :--- | ---: | :--- | :--- |
| [`datasets/v2_realworld/romanized_words.jsonl`](datasets/v2_realworld/romanized_words.jsonl) | 270 | `colloquial_conversational` (60), `romanized_variation` (55), `nepali_proper_nouns` (40), `inflections_and_verbs` (45), `ambiguous_phonetic` (25), `english_preservation` (45) | `CC0-1.0` |
| [`datasets/v2_realworld/romanized_sentences.jsonl`](datasets/v2_realworld/romanized_sentences.jsonl) | 65 | `work_and_code_switch` (16), `daily_chat` (15), `travel_and_weather` (12), `food_and_family` (12), `formal_news_and_polite` (10) | `CC0-1.0` |
| [`datasets/v2_realworld/spelling_correction.jsonl`](datasets/v2_realworld/spelling_correction.jsonl) | 110 | `typo_correction` (60) + protected `must_not_autocorrect: true` / `is_valid_no_change: true` (50: inflections, proper nouns, colloquial, compounds) | `CC0-1.0` |
| [`datasets/v2_realworld/contextual_prediction.jsonl`](datasets/v2_realworld/contextual_prediction.jsonl) | 45 | `bigram_everyday_collocations` (13), `bigram_greetings_and_chat` (12), `trigram_conversational` (10), `trigram_realworld_challenge` (10) | `CC0-1.0` |
| **Total (`0.2.0-expanded`)** | **490** | Provisional curated real-world eval (`provisional_curated_realworld_eval`, strictly disjoint from `0.1.0-seed`) | `CC0-1.0` |

## Independent Held-Out Dataset Inventory (`0.3.0-heldout` / `v3_heldout`)

| File | Items | Breakdown | License |
| :--- | ---: | :--- | :--- |
| [`datasets/v3_heldout/romanized_words.jsonl`](datasets/v3_heldout/romanized_words.jsonl) | 178 | `colloquial_chat` (42), `inflected_morphology` (39), `geography_entities` (31), `formal_conjuncts` (40), `english_preservation` (22), `bypass_token` (4) | `CC0-1.0` |
| [`datasets/v3_heldout/romanized_sentences.jsonl`](datasets/v3_heldout/romanized_sentences.jsonl) | 35 | Geography, workplace/tech code-switching, formal news, daily chat, festivals, concessive & agreement evaluation | `CC0-1.0` |
| **Total (`0.3.0-heldout`)** | **213** | Independent zero-overlap held-out set (programmatically verified disjoint from `seed-v1`, `v2_realworld`, Section 9, and `DirectNepaliAliasesData`) | `CC0-1.0` |

---

## Quickstart Commands

All tools require **Python 3.9+** standard library only (zero external packages).

### 1. Validate Datasets, Manifest SHA-256, and Training Leakage

```bash
# Basic manifest, schema, UTF-8 NFC, duplicate, and cross-suite disjointness validation
# (automatically validates both 0.1.0-seed and registered 0.2.0-expanded under v2_realworld/)
python3 benchmarks/tools/check_leakage.py

# Validate 0.2.0-expanded directly
python3 benchmarks/tools/check_leakage.py --datasets-dir benchmarks/datasets/v2_realworld

# Include cross-dataset leakage verification against training pair files
# and informational unigram dictionary vocabulary coverage
python3 benchmarks/tools/check_leakage.py \
  --training-pairs path/to/train_pairs.tsv \
  --vocab-file path/to/ne_NP_unigrams.tsv
```

### 2. Evaluate Engine Predictions

Engine predictions must be provided as UTF-8 JSONL with one record per benchmark `id`:

```json
{"id": "rw-001", "candidates": ["नमस्ते", "नमश्ते", "नमस्कार"], "auto_commit": "नमस्ते", "latency_ms": 0.42}
```

- `id`: Benchmark item ID (must exist in `benchmarks/datasets/*.jsonl`).
- `candidates`: Ranked candidate strings produced by the engine (Top-1 is `candidates[0]`).
- `auto_commit`: String auto-committed on Space/delimiter, or `null` if the engine leaves typed text unchanged (used for False Autocorrection Rate).
- `latency_ms`: Optional per-query latency in milliseconds (`NOT_MEASURED` if omitted).

Run the evaluator:

```bash
# Markdown report to stdout (0.1.0-seed default, or pass --datasets-dir benchmarks/datasets/v2_realworld)
python3 benchmarks/tools/evaluate.py \
  --predictions path/to/predictions.jsonl \
  --datasets-dir benchmarks/datasets/v2_realworld \
  --format markdown

# Deterministic JSON report with physical-device metadata
python3 benchmarks/tools/evaluate.py \
  --predictions path/to/predictions.jsonl \
  --device-info path/to/device_info.json \
  --format json \
  --output path/to/report.json
```

Any hardware, memory, battery, dictionary-size, cold-start, or contextual next-word metric not supplied in `--device-info` is automatically emitted as `NOT_MEASURED`.

### 3. Run Tooling Unit Tests

```bash
python3 -B -m unittest discover -v -s benchmarks/tools -p 'test_*.py'
```

---

## Compare a pull request with the seed baseline

When CI runs the Android job, the offline JVM engine evaluates all 215 seed items.
Open the **Akshar benchmark changes**
table in the run summary or download `changes.md` from the `akshar-engine-benchmark-report` artifact.
Run the comparison from the repository root using the artifact's `report.json`.

```bash
python3 benchmarks/tools/check_regression.py path/to/report.json
```

The [baseline](ci_baseline.json) records measurements from [run 50515153804](https://github.com/Rajsitaula/akshar/actions/runs/50515153804).
Each key is a path under `results` in the evaluator output. The change is current minus baseline,
in percentage points for rates and milliseconds for timings. A lower false autocorrection rate (FAR),
word error rate or latency is better. A higher accuracy is better.

Only an explicit `min` or `max` can fail a measured result. For example, a drop in word Top-1
from 99.17% to 98.33% is visible but still passes the 98% minimum. The existing 5 ms word p95
ceiling still applies. A timing change from the baseline alone cannot fail the check.
The command exits 1 when a limit is breached and 2 for incomplete or incompatible input.
Use the regular evaluator for partial runs and the expanded suite.

To refresh the baseline, use a reviewed run on the same frozen seed. Set each baseline
`value` to the corresponding result in `report.json`. Update the run link and commit, then run the comparison
against that report and verify zero deltas. Review any change to limits separately.

---

## Publishing Comparison Reports

When publishing side-by-side physical-device measurements of Akshar (Offline) against Google Gboard (Offline and, optionally, Online in a separate column), use [`reports/REPORT_TEMPLATE.md`](reports/REPORT_TEMPLATE.md) and follow every fairness and disclosure rule in [`docs/BENCHMARK_METHODOLOGY.md`](../docs/BENCHMARK_METHODOLOGY.md).
