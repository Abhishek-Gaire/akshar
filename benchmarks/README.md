# Akshar (अक्षर) Benchmark Suite

Reproducible, dependency-free (Python 3 stdlib) evaluation harness, curated seed benchmark datasets, and leakage-prevention tooling for **Akshar (अक्षर)** — evaluated against human-verified Nepali linguistic ground truth with **Google Gboard** as the primary external black-box quality comparator.

> [!IMPORTANT]
> **Dataset Status (`0.1.0-seed` / `seed-v1`):** The datasets currently in [`datasets/`](datasets/) contain **215 curated seed items** (`status: provisional_seed_awaiting_linguist_review`, license `CC0-1.0`). This is an **initial curated seed** toward Akshar's **5,000-example human-verified benchmark target** — not a completed 5,000-example benchmark.
>
> **Integrity Rule:** Never use Google Gboard outputs as ground truth, never scrape proprietary suggestions, and never fabricate scores. Unmeasured metrics MUST remain `NOT_MEASURED`. See [`docs/BENCHMARK_METHODOLOGY.md`](../docs/BENCHMARK_METHODOLOGY.md) for the full 16-category protocol.

---

## Directory Layout

```text
benchmarks/
├── README.md                              # Operational usage guide (this file)
├── datasets/                              # Evaluation-only CC0-1.0 seed datasets (NEVER mix with training data)
│   ├── MANIFEST.json                      # Version 0.1.0-seed metadata, exact counts & SHA-256 digests
│   ├── romanized_words.jsonl              # 120 single-token Romanized Nepali & English preservation cases
│   ├── romanized_sentences.jsonl          # 30 word-aligned Nepali & mixed Nepali–English sentences
│   ├── spelling_correction.jsonl          # 40 Devanagari cases (20 typos + 20 must_not_autocorrect FAR checks)
│   └── unicode_composition.jsonl          # 25 Devanagari conjunct, eyelash-ra, Preeti ि reorder & deletion cases
├── reports/
│   └── REPORT_TEMPLATE.md                 # Honest side-by-side publication template (Akshar vs Gboard)
└── tools/                                 # Pure Python 3 stdlib evaluation & verification tools (Apache-2.0)
    ├── __init__.py
    ├── metrics.py                         # Levenshtein, CER, WER, Top-k, FAR, English preservation, percentiles
    ├── check_leakage.py                   # Schema, NFC, duplicate, manifest SHA-256 & training-pair leakage checks
    ├── evaluate.py                        # Deterministic JSON / Markdown evaluator (emits NOT_MEASURED honestly)
    └── test_benchmark.py                  # Full unittest suite
```

---

## Seed Dataset Inventory (`0.1.0-seed`)

| File | Items | Breakdown | License |
| :--- | ---: | :--- | :--- |
| [`datasets/romanized_words.jsonl`](datasets/romanized_words.jsonl) | 120 | `standard_nepali` (38), `romanized_variation` (30), `ambiguous` (12), `complex_conjuncts_and_geography` (24), `english_preservation` (16) | `CC0-1.0` |
| [`datasets/romanized_sentences.jsonl`](datasets/romanized_sentences.jsonl) | 30 | `mixed_nepali_english` (10), `colloquial_chat` (8), `formal_and_greetings` (6), `questions_and_dates` (6) | `CC0-1.0` |
| [`datasets/spelling_correction.jsonl`](datasets/spelling_correction.jsonl) | 40 | `typo_correction` (20) + protected `must_not_autocorrect: true` valid words (20: proper nouns, cultural, colloquial, literary) | `CC0-1.0` |
| [`datasets/unicode_composition.jsonl`](datasets/unicode_composition.jsonl) | 25 | `devanagari_conjunct` (8), `eyelash_ra` (5), `preeti_ikar_reorder` (6), `akshara_deletion` (6) | `CC0-1.0` |
| **Total** | **215** | Initial curated seed (`provisional_seed_awaiting_linguist_review`) | `CC0-1.0` |

---

## Quickstart Commands

All tools require **Python 3.9+** standard library only (zero external packages).

### 1. Validate Datasets, Manifest SHA-256, and Training Leakage

```bash
# Basic manifest, schema, UTF-8 NFC, and duplicate validation
python3 benchmarks/tools/check_leakage.py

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
# Markdown report to stdout
python3 benchmarks/tools/evaluate.py \
  --predictions path/to/predictions.jsonl \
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
python3 -B -m unittest -v benchmarks/tools/test_benchmark.py
```

---

## Publishing Comparison Reports

When publishing side-by-side physical-device measurements of Akshar (Offline) against Google Gboard (Offline and, optionally, Online in a separate column), use [`reports/REPORT_TEMPLATE.md`](reports/REPORT_TEMPLATE.md) and follow every fairness and disclosure rule in [`docs/BENCHMARK_METHODOLOGY.md`](../docs/BENCHMARK_METHODOLOGY.md).
