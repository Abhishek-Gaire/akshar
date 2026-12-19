# Human-Verified Datasets (`corpus/datasets/human-verified/`)

Datasets in this directory carry the **highest provenance trust tier (`human-verified`)**.

## Admission Rules
1. Every record must be directly reviewed by human Nepali linguists or Akshar corpus maintainers.
2. Original Akshar community contributions are dedicated under **CC0-1.0** (`SPDX: CC0-1.0`).
3. **Zero PII:** Every record must pass automated PII checks (`tools/corpus/akshar_corpus.py validate`) and manual inspection.
4. **Strict Tier Separation:** `generated`, `experimental`, or unreviewed third-party records MUST NEVER be placed here or silently promoted into this directory.

## Current Contents (Honest Status)
| File | Dataset ID | Tag | Records | License | Notes |
| :--- | :--- | :--- | ---: | :--- | :--- |
| `unicode_normalization.jsonl` | `unicode-normalization-seed-v1` | `seed_v1` | 20 | `CC0-1.0` | Curated, programmatically verifiable Devanagari Unicode normalization reference vectors (NFC nukta composition & exclusions, combining mark ordering, eyelash-ra ZWJ, Preeti ikar logical order, chandrabindu/anusvara order, fake vowels, visarga colon, BOM/control stripping). |

> **Truth Notice:** No personal Nepali dictionary from the project owner has been supplied yet, and no human-verified community vocabulary/romanized/sentence corpus has been published yet (`community-*-v0` manifests are intentionally empty-ready at `0` records).
