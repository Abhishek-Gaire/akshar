# Akshar Corpus CLI Pipeline (`tools/corpus/`)

> Pure Python 3 standard-library pipeline (zero `pip` dependencies, Apache-2.0 licensed) for importing, normalizing, PII-filtering, validating, merging, and packaging Akshar Corpus datasets.

## Quick Start

Run from the repository root:

```bash
# Validate all schemas, manifests, SHA-256 checksums, NFC compliance, PII & tier rules
python3 -B tools/corpus/akshar_corpus.py validate --corpus-dir corpus

# Run the automated unittest suite
python3 -B -m unittest -v tools/corpus/test_corpus.py
```

---

## 1. Importing a Future Owner-Supplied Nepali Wordlist (CSV / TSV / JSON / JSONL / TXT)

> **Truth Notice:** No personal owner Nepali dictionary has been supplied yet. When one becomes available, ingest it cleanly through `akshar_corpus.py import` without editing upstream Hunspell files.

`import` automatically applies:
- **Unicode NFC normalization** + Devanagari combining-mark ordering + legacy fake-vowel repair (`अा→आ`, `अो→ओ`, `अौ→औ`) + visarga colon repair (`दु:ख→दुःख`).
- **Conjunct-aware ZWJ/ZWNJ hygiene** - preserves valid medial `ZWJ`/`ZWNJ` after halanta before a consonant (e.g. Nepali eyelash-ra `गर्‍यो`, `भर्‍याङ`, explicit halanta `क्‌ष`) while stripping UTF-8 BOM, control characters, zero-width space, and stray leading/trailing joiners.
- **Automated PII rejection** - rejects emails, URLs, phone numbers (ASCII & Devanagari digits), and 13–19 digit card numbers, logging counts in `<dataset_id>.import_report.json`.
- **Deterministic deduplication & conflict resolution** (`explicit_override` > higher trust tier > higher frequency > deterministic tie-break).
- **Manifest & SHA-256 generation** matching `corpus/schemas/dataset_manifest.schema.json`.

### Examples Across All 5 Formats

```bash
# 1. Plain text wordlist (one word per line, or "word freq flags")
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/owner_nepali_words.txt \
  --output-dir /tmp/akshar-stage/owner-ne-v1 \
  --dataset-id owner-nepali-v1 \
  --source "Project Owner Curated Nepali Wordlist" \
  --license CC0-1.0 \
  --tier human-verified \
  --locale ne-NP

# 2. CSV (with header "word,frequency,flags" or headerless)
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/owner_nepali_words.csv \
  --output-dir /tmp/akshar-stage/owner-ne-v1 \
  --dataset-id owner-nepali-v1 \
  --source "Project Owner Curated Nepali Wordlist" \
  --license CC0-1.0 \
  --tier human-verified

# 3. TSV (headerless akshar-dict-v1 or tabbed columns)
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/owner_nepali_words.tsv \
  --output-dir /tmp/akshar-stage/owner-ne-v1 \
  --dataset-id owner-nepali-v1 \
  --source "Project Owner Curated Nepali Wordlist" \
  --license CC0-1.0 \
  --tier human-verified

# 4. JSON (array of objects, array of strings, or {"word": freq} map)
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/owner_nepali_words.json \
  --output-dir /tmp/akshar-stage/owner-ne-v1 \
  --dataset-id owner-nepali-v1 \
  --source "Project Owner Curated Nepali Wordlist" \
  --license CC0-1.0 \
  --tier human-verified

# 5. JSONL (also supports --dataset-type romanized_pair | sentence_pair | ngram | correction_pair)
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/romanized_pairs.jsonl \
  --dataset-type romanized_pair \
  --output-dir /tmp/akshar-stage/community-rom-v1 \
  --dataset-id community-romanized-v1 \
  --source "Akshar Community Contributors" \
  --license CC0-1.0 \
  --tier human-verified
```

---

## 2. Validating Datasets & Enforcing Tier Separation

```bash
# Validate the full corpus/ repository
python3 tools/corpus/akshar_corpus.py validate --corpus-dir corpus --json

# Validate a newly imported dataset manifest
python3 tools/corpus/akshar_corpus.py validate \
  --manifest /tmp/akshar-stage/owner-ne-v1/owner-nepali-v1.manifest.json

# Validate an exported dictionary package_manifest.json + TSV SHA-256
python3 tools/corpus/akshar_corpus.py validate \
  --package-manifest /tmp/akshar-pkg/ne-v2/package_manifest.json
```

---

## 3. Merging Approved Datasets

By default, `merge` accepts ONLY `--allow-tiers human-verified,imported` and **refuses** `generated` or `experimental` manifests:

```bash
python3 tools/corpus/akshar_corpus.py merge \
  --manifest /tmp/akshar-stage/owner-ne-v1/owner-nepali-v1.manifest.json \
  --manifest corpus/manifests/mpp-ne-np-v1.manifest.json \
  --output-dir /tmp/akshar-stage/merged-ne-v2 \
  --output-id akshar-ne-merged-v2 \
  --allow-tiers human-verified,imported \
  --version 2.0.0
```

Outputs:
- `akshar-ne-merged-v2.jsonl` - deterministically sorted, deduplicated records
- `akshar-ne-merged-v2.manifest.json` - SHA-256 + contributing provenance + effective license (`LGPL-2.1-only` separable pack when combining `CC0-1.0` + `LGPL-2.1-only`)
- `akshar-ne-merged-v2.conflicts.json` - itemized conflict resolution report

> **Provisional Safeguard:** Merging a `generated` or `experimental` dataset requires explicitly passing `--include-provisional`. Doing so permanently sets `"contains_provisional": true` and downgrades `verification_tier`/`verification_status` so provisional data can never impersonate verified data.

---

## 4. Exporting an Offline Dictionary Package & Feeding `tools/dict-pipeline`

Export a validated vocabulary manifest to an `akshar-dict-v1` TSV + `package_manifest.json` (with `sha256`, `min_engine_version`, `compatibility`, `validation_results`, `changelog`, and `rollback_from`):

```bash
python3 tools/corpus/akshar_corpus.py export-package \
  --manifest /tmp/akshar-stage/owner-ne-v1/owner-nepali-v1.manifest.json \
  --output-dir /tmp/akshar-pkg/owner-ne-v1 \
  --version 1.0.0 \
  --min-engine-version 1.0.0 \
  --changelog "Initial human-verified owner Nepali vocabulary overlay" \
  --rollback-from akshar_ne_v1
```

Then feed the exported `akshar-dict-v1` TSV directly into `tools/dict-pipeline/build_dictionaries.py` as an overlay without modifying upstream MPP `.dic`/`.aff` files:

```bash
python3 tools/dict-pipeline/build_dictionaries.py \
  --extra-nepali /tmp/akshar-pkg/owner-ne-v1/akshar_ne_1.0.0.tsv \
  --no-download
```

The exported TSV uses `# akshar-dict-v1 locale=ne-NP license=...` and `word<TAB>freq<TAB>flags` (NFC, quantized `1..255`, sorted by `(-freq, word)`), making it directly compatible with both `tools/dict-pipeline/build_dictionaries.py` and `core/nepali-linguistics` `AksharDictionaryLoader.parseTsv()`.

---

## 5. Multi-Variant Romanized Ingestion (`import-variants`)

Ingest multi-variant Romanized-to-Nepali CSV/TSV/JSON/JSONL files where a single Nepali word may carry comma-, pipe-, or semicolon-separated spellings (`chha|cha|xa`, `chha,cha,xa`, or separate rows) with NFC normalization, ZWJ/ZWNJ hygiene, PII filtering, duplicate collapsing, and cross-source conflict detection (without silent overwrite):

```bash
python3 tools/corpus/akshar_corpus.py import-variants \
  --input /path/to/source_a.csv \
  --input /path/to/source_b.tsv \
  --output-dir /tmp/akshar-stage/owner-rom-v1 \
  --dataset-id owner-romanized-v1 \
  --source "Owner Romanized Curations" \
  --license CC0-1.0 \
  --tier human-verified
```

Conflicting primary Romanized-to-Nepali mappings across sources are flagged in `<dataset_id>.conflicts.json` without silently overwriting either Nepali entry (pass `--fail-on-conflict` to gate CI on unresolved conflicts).

---

## 6. Compiling a Multi-Artifact Offline Keyboard Bundle (`compile-bundle`)

Compile one or more validated corpus manifests (`vocabulary`, `romanized_pair`, `ngram`, `contextual_ngrams`, `nepali_morphology`) into a versioned offline keyboard package directory:

```bash
python3 tools/corpus/akshar_corpus.py compile-bundle \
  --manifest /tmp/akshar-stage/owner-ne-v1/owner-nepali-v1.manifest.json \
  --manifest /tmp/akshar-stage/owner-rom-v1/owner-romanized-v1.manifest.json \
  --manifest /tmp/akshar-stage/ctx-ngrams-v1/ctx-ngrams-v1.manifest.json \
  --output-dir /tmp/akshar-bundle/ne-v2 \
  --version 2.0.0 \
  --min-engine-version 1.0.0 \
  --max-engine-version 2.9.9 \
  --rollback-from 1.0.0
```

Emits:
- `akshar_ne_v1.tsv` (`# akshar-dict-v1`, quantized `1..255` weights + flag bitmask)
- `akshar_romanized_v1.tsv` (`nepali_word<TAB>frequency<TAB>alias1,alias2,...`, deterministically sorted)
- `akshar_bigrams_v1.tsv` (`prev<TAB>next<TAB>weight`)
- `akshar_trigrams_v1.tsv` (`prev_prev<TAB>prev<TAB>next<TAB>weight`)
- `package_manifest.json` (version, min/max Akshar Engine compatibility, per-artifact SHA-256 checksums, source provenance & licenses, rollback target version, and `contains_provisional` flag)

> **Strict Safety Gate:** `compile-bundle` refuses `generated` or `experimental` tier datasets by default unless `--allow-provisional` is explicitly passed (which permanently sets `"contains_provisional": true`).
