# Akshar Corpus (अक्षर कर्पस)

**Akshar Corpus** (`corpus/`, `tools/corpus/`, `tools/dict-pipeline/`) is Akshar's open, versioned, provenance-separated Nepali and English linguistic dataset framework and reproducible packaging pipeline.

It exists to solve a core problem in Nepali language technology: growing high-quality open dictionaries, Romanized mappings, contextual n-grams, and natural sentences **without ever mixing unverified, AI-generated, PII-containing, or legally ambiguous data into verified production packages**.

> [!IMPORTANT]
> **Provenance & Data Boundary Summary:**
> - **Bundled Offline Lexicon (`akshar_ne_v1.akd`, `193,423` Nepali words + `8,324` MWE/bigram heads):** combines the `50,000`-word Madan Puraskar Pustakalaya (`LGPL-2.1-only`) base (`akshar_ne_v1.tsv`), normalized word-only Nepali vocabulary (`113,403` single headwords + `14` compounds + `9,966` MWEs integrated on `2026-12-19`, plus `61,010` inflected single word forms appearing in definition text integrated on `2026-12-22`; word forms only, zero definitions) from `bikashpadhikari/nepali-brihat-sabdakosh-json` (underlying work: Nepal Academy's *Nepali Brihat Sabdakosh* extracted from a third-party Android app; MIT covers code only, dictionary data license unknown, no redistribution permission obtained, tracked as an owner-approved compliance exception separately in [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json), and excluded from official F-Droid pure-FOSS builds), and empirical frequencies + `12,000` adjacent bigrams from University of Leipzig `nep_news_2020_100K` (`CC-BY-4.0`, aggregate counts only).
> - **English & Starter Fallback:** bundled `58,000`-word English dictionary (`en_US/akshar_en_v1.tsv`, SCOWL Size 60, permissive) and the Phase 1 starter fallback (`1,575` Nepali words + `110` bigrams, `generated` / provisional).
> - Long-term community targets (`100k` human-verified Nepali words, `200k` Romanized pairs, `50k` sentences, `1M` n-grams, `5k` benchmarks) are **adjustable collection goals**, not completed counts.

---

## Four-Tier Provenance Separation

Every dataset manifest and every individual record declares one of four mutually exclusive trust tiers enforced automatically by [`tools/corpus/akshar_corpus.py`](https://github.com/Rajsitaula/akshar/blob/main/tools/corpus/akshar_corpus.py):

| Tier | Trust Rank | Required `verification_status` | Directory | Default Production Merge? |
| :--- | :---: | :--- | :--- | :--- |
| **`human-verified`** | 4 | `human-verified` *(or `unverified-seed` strictly when `record_count == 0`)* | `corpus/datasets/human-verified/` | **Eligible** |
| **`imported`** | 3 | `imported-upstream-verified` | `corpus/datasets/imported/` *(or referenced in `app/src/main/assets/ime/dict/`)* | **Eligible** *(respecting license boundaries)* |
| **`generated`** | 2 | `provisional-generated` | `corpus/datasets/generated/` | **BLOCKED** *(requires explicit `--include-provisional`, which permanently marks output provisional)* |
| **`experimental`** | 1 | `experimental-draft` | `corpus/datasets/experimental/` | **BLOCKED** *(never eligible for production releases)* |

Key automated invariants:
- **No silent promotion:** A `generated` or `experimental` record inside a `human-verified` or `imported` file fails validation immediately.
- **Downward tier propagation on merge:** Merging tiers assigns the **lowest** contributing tier to the output manifest.
- **Deterministic conflict resolution:** Explicit override (`--override-file`) > higher trust tier > higher frequency > deterministic lexicographical tie-breaker; `flags` bitmasks are OR'd on same-tier vocabulary merges so `FLAG_OFFENSIVE = 1` is never silently dropped.
- **Incompatible copyleft protection:** `merge` refuses combining `LGPL-2.1-only` datasets with `CC-BY-SA-4.0` datasets into one artifact; incompatible copyleft packs remain separate.

---

## Current Dataset Catalog & Collection Targets

<!-- AKSHAR:GENERATED:START id="corpus-catalog" -->
> This catalog reports exact, verifiable counts and provenance separately from project-owner integration decisions. Akshar's compiled akshar_ne_v1.akd (193,423 words + 8,324 MWE/bigram heads) merges the 50,000-word Madan Puraskar Pustakalaya ne_NP base (LGPL-2.1) with 113,403 normalized headwords, 61,010 inflected word forms appearing in definition text, 14 compounds, and 9,966 MWEs (word forms only; zero definitions/editorial content) derived from bikashpadhikari/nepali-brihat-sabdakosh-json (underlying: Nepal Academy's Nepali Brihat Sabdakosh from a third-party Android app; MIT covers code only, dictionary data license unknown, no redistribution permission obtained; integrated by explicit project-owner decisions on 2026-12-19 and 2026-12-22 and excluded from official F-Droid pure-FOSS builds), calibrated with independent empirical frequencies and 12,000 bigrams from University of Leipzig nep_news_2020_100K (CC-BY-4.0).

### Collection Targets vs. Verified Counts

| Metric | Long-Term Target | Human-Verified | Imported | Provisional Generated |
| :--- | ---: | ---: | ---: | ---: |
| Unique Nepali Words | 100,000 | 0 | 50,000 | 1,575 |
| Romanized Pairs | 200,000 | 0 | 0 | 0 |
| Sentence Pairs | 50,000 | 0 | 0 | 0 |
| Contextual Ngram Sequences | 1,000,000 | 0 | 0 | 110 |
| Human Verified Benchmarks | 5,000 | 20 | 0 | 0 |

### Registered Datasets

| Dataset ID | Locale | Tier | License | Records | Manifest |
| :--- | :--- | :--- | :--- | ---: | :--- |
| `mpp-ne-np-v1` | `ne-NP` | `imported` | `LGPL-2.1-only` | 50,000 | [`mpp-ne-np-v1.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/mpp-ne-np-v1.manifest.json) |
| `scowl-en-us-v1` | `en-US` | `imported` | `SCOWL-Permissive` | 58,000 | [`scowl-en-us-v1.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/scowl-en-us-v1.manifest.json) |
| `akshar-starter-lexicon-v1` | `ne-NP` | `generated` | `Apache-2.0` | 1,575 | [`akshar-starter-lexicon-v1.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/akshar-starter-lexicon-v1.manifest.json) |
| `unicode-normalization-seed-v1` | `ne-NP` | `human-verified` | `CC0-1.0` | 20 | [`unicode-normalization-seed-v1.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/unicode-normalization-seed-v1.manifest.json) |
| `community-romanized-v0` | `ne-NP` | `human-verified` | `CC0-1.0` | 0 | [`community-romanized-v0.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/community-romanized-v0.manifest.json) |
| `community-sentences-v0` | `ne-NP` | `human-verified` | `CC0-1.0` | 0 | [`community-sentences-v0.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/community-sentences-v0.manifest.json) |
| `community-corrections-v0` | `ne-NP` | `human-verified` | `CC0-1.0` | 0 | [`community-corrections-v0.manifest.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/community-corrections-v0.manifest.json) |

### Bundled Keyboard Dictionary Packs

| Locale | Dictionary Version | Words | License | Provisional Frequencies | Provenance |
| :--- | :--- | ---: | :--- | :--- | :--- |
| `en-US` | `akshar_en_v1` | 58,000 | `MIT` | Yes | [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/en_US/PROVENANCE.json) |
| `ne-NP` | `akshar_ne_v1` | 193,423 (`AKD1`; 50,000 MPP TSV) | `LGPL-2.1-only` | No (Leipzig CC-BY-4.0) | [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json) |

*Catalog source: [`corpus/manifests/catalog.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/catalog.json)*
<!-- AKSHAR:GENERATED:END id="corpus-catalog" -->

---

## Schemas, Normalization & PII Scrubbing

[`corpus/schemas/`](https://github.com/Rajsitaula/akshar/tree/main/corpus/schemas) defines **8 JSON Schema Draft 2020-12 files**: `vocabulary`, `romanized_pair`, `sentence_pair`, `ngram`, `correction_pair`, `normalization`, `dataset_manifest`, and `dictionary_package`.

Every import and validation pass enforces:
- **Unicode NFC & Devanagari Orthographic Hygiene:** Repairs legacy fake vowels (`अा→आ`, `अो→ओ`, `अौ→औ`) and ASCII visarga colons (`दु:ख→दुःख`); preserves valid medial `ZWJ`/`ZWNJ` after halanta before a consonant (essential for Nepali eyelash-ra `गर्‍यो`, `भर्‍याङ` and explicit halanta `क्‌ष`); strips UTF-8 BOM, control characters, zero-width spaces, and stray joiners.
- **Living Orthographic Variants (`FLAG_VARIANT = 2`):** Retains widely typed living Nepali spellings (`तपाई`, `सन्चै`, `ठिक`) alongside Nepal Academy forms (`तपाईं`, `सञ्चै`, `ठीक`) so Akshar never aggressively overwrites valid usage.
- **Non-Censorship Offensive Flag (`FLAG_OFFENSIVE = 1`):** Suppresses flagged entries from unsolicited predictions without ever censoring a word the user explicitly types.
- **Automated PII Rejection:** Screens all fields across ASCII (`0–9`) and Devanagari (`०–९`) digits for emails, URLs, Nepal/international phone numbers (`+977`, `98xxxxxxxx`, `९८xxxxxxxx`), and 13–19 digit payment/card numbers.
- **Strict Licensing Rules:** Original Akshar Corpus contributions use **`CC0-1.0`**. Non-commercial (`CC-BY-NC-*`), proprietary (`Preeti.ttf`), and raw scraped Nepali web pages are permanently rejected.

---

## Importing Future Owner or Community Dictionaries

Both [`tools/corpus/akshar_corpus.py`](https://github.com/Rajsitaula/akshar/blob/main/tools/corpus/akshar_corpus.py) (19 unit tests) and [`tools/dict-pipeline/build_dictionaries.py`](https://github.com/Rajsitaula/akshar/blob/main/tools/dict-pipeline/build_dictionaries.py) (6 unit tests) use **Python 3 standard library only** (zero `pip` dependencies):

```bash
# 1. Import a future curated wordlist (supports CSV, TSV, JSON, JSONL, TXT)
python3 tools/corpus/akshar_corpus.py import \
  --input /path/to/curated_nepali_words.csv \
  --output-dir /tmp/akshar-stage/owner-ne-v1 \
  --dataset-id owner-nepali-v1 \
  --source "Curated Nepali Wordlist" \
  --license CC0-1.0 \
  --tier human-verified

# 2. Validate schemas, NFC compliance, PII cleanliness & SHA-256 checksums
python3 tools/corpus/akshar_corpus.py validate --corpus-dir corpus

# 3. Export a versioned akshar-dict-v1 package with rollback metadata
python3 tools/corpus/akshar_corpus.py export-package \
  --manifest /tmp/akshar-stage/owner-ne-v1/owner-nepali-v1.manifest.json \
  --output-dir /tmp/akshar-pkg/owner-ne-v1 \
  --version 1.0.0 \
  --min-engine-version 1.0.0 \
  --changelog "Curated Nepali vocabulary overlay" \
  --rollback-from akshar_ne_v1

# 4. Overlay into Akshar's bundled dictionary pipeline without editing upstream Hunspell files
python3 tools/dict-pipeline/build_dictionaries.py \
  --extra-nepali /tmp/akshar-pkg/owner-ne-v1/akshar_ne_1.0.0.tsv \
  --no-download
```

Exported packages include a deterministic `package_manifest.json` with `sha256`, `source_manifest`, `min_engine_version`, `validation_results`, `changelog`, and `rollback_from` so faulty packs can always be rolled back safely via monotonically increasing hotfix versions.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Akshar Lab](Akshar-Lab) · [Akshar Engine](Akshar-Engine) · [Linguistic Contributions](Linguistic-Contributions) · [नेपालीमा भाषागत योगदान](Linguistic-Contributions-ne) · [Licensing](Licensing)
- **Repository:** [`corpus/README.md`](https://github.com/Rajsitaula/akshar/blob/main/corpus/README.md) · [`docs/CORPUS_GOVERNANCE.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/CORPUS_GOVERNANCE.md) · [`tools/corpus/README.md`](https://github.com/Rajsitaula/akshar/blob/main/tools/corpus/README.md) · [`tools/dict-pipeline/README.md`](https://github.com/Rajsitaula/akshar/blob/main/tools/dict-pipeline/README.md) · [`corpus/manifests/catalog.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/catalog.json)
