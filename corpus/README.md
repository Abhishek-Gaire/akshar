# Akshar Corpus (अक्षर कर्पस)

> **Independent, community-driven, open-source Nepali language dataset repository and verification framework for Akshar (अक्षर).**

Akshar Corpus provides clean schemas, cryptographic provenance manifests, strict license separation, automated PII filtering, and reproducible build tooling to grow high-quality open Nepali linguistic datasets without ever mixing unverified, generated, or legally ambiguous data into verified dictionaries.

> [!IMPORTANT]
> **Truth & Provenance Disclosure:**
> - Akshar's compiled `akshar_ne_v1.akd` (`193,423` Nepali words + `8,324` MWE/bigram heads) merges the verified 50,000-word `ne_NP` base (LibreOffice / Madan Puraskar Pustakalaya, `LGPL-2.1-only`) with normalized, deduplicated word-only entries (`113,403` single headwords + `14` compounds + `9,966` MWEs integrated on `2026-12-19`, plus `61,010` inflected single word forms appearing in definition text integrated on `2026-12-22`; word forms only, zero definitions/editorial content) derived from `bikashpadhikari/nepali-brihat-sabdakosh-json` (underlying: Nepal Academy's *Nepali Brihat Sabdakosh*, extracted from a third-party Android app; repository MIT covers code only, dictionary data license is unknown, no redistribution permission obtained, tracked as an owner-approved compliance exception separately from verified licensing facts, and excluded from official F-Droid pure-FOSS builds).
> - Independent empirical Nepali word frequencies (`20,493` attested entries) and adjacent bigrams (`12,000` pairs) are calibrated from **University of Leipzig Corpora Collection (`nep_news_2020_100K`, `CC-BY-4.0`)** (aggregate statistics only, zero raw sentences). The 58,000-word `en_US` lexicon uses SCOWL Size 60 (`SCOWL-Permissive`).
> - Every count listed below distinguishes **verified current inventory** from **future collection targets**.

---

## 1. License Tiers

Akshar Corpus enforces strict license boundaries so downstream keyboards, NLP libraries, academic researchers, and F-Droid builds remain legally clean:

| License Tier | Applies To | License | Redistribution Rule |
| :--- | :--- | :--- | :--- |
| **Original Community Contributions** | Vocabularies, Romanized pairs, natural/code-mixed sentences, spelling corrections, normalization tests authored for Akshar Corpus | **`CC0-1.0`** (Public Domain Dedication) | Unrestricted reuse across Akshar data packs and the wider Nepali NLP ecosystem. |
| **Imported Permissive Third-Party** | SCOWL `en_US`, IndicCorp aggregate statistics (`MIT`), Leipzig Corpora (`CC-BY-4.0`), Unicode CLDR (`Unicode-3.0`) | Upstream license preserved (`MIT`, `CC-BY-4.0`, `Unicode-3.0`) | Attribution and upstream license metadata retained in manifests and `THIRD_PARTY_NOTICES.md`. |
| **Imported Weak-Copyleft / ShareAlike** | MPP / LibreOffice `ne_NP` Hunspell (`LGPL-2.1-only`), Wikipedia / Wiktionary dumps (`CC-BY-SA-4.0`) | Upstream license preserved (`LGPL-2.1-only`, `CC-BY-SA-4.0`) | Shipped strictly as **separable linguistic data packs** with full license text and source recipe; NEVER pasted into `Apache-2.0` code. |
| **Prohibited / Rejected** | Non-commercial (`CC-BY-NC`), proprietary freeware (`Preeti.ttf`), raw scraped Nepali web pages, undocumented datasets | Rejected by `akshar_corpus.py validate` | **Never ingested, never hosted, never redistributed.** Public Nepali web pages are NOT assumed to be freely redistributable. |

---

## 2. Provenance & Verification Tiers

Every dataset and every record carries an explicit `verification_tier` enforced by [`tools/corpus/akshar_corpus.py`](../tools/corpus/akshar_corpus.py):

| Tier | Trust Rank | Meaning | Eligible for Default `merge` / Production Package? |
| :--- | :---: | :--- | :--- |
| **`human-verified`** | 4 (Highest) | Directly authored or audited and signed off by native Nepali linguistic reviewers; PII-scrubbed; NFC-canonical. | **Yes** |
| **`imported`** | 3 | Audited third-party open-source dataset with preserved license, attribution, upstream URL, and SHA-256 verification. | **Yes** (respecting license boundaries) |
| **`generated`** | 2 | Provisional, heuristic, or auto-generated assets (e.g., Phase 1 starter lexicon). | **NO** - blocked unless explicitly forced with `--include-provisional` (permanently flags output as provisional). |
| **`experimental`** | 1 (Lowest) | Unvetted prototypes, research drafts, or extraction candidates. | **NO** - never eligible for production dictionary releases. |

---

## 3. Adjustable Collection Targets vs. Current Honest Status

> **Note:** The numbers in the **Target** column are **adjustable long-term community collection goals**, NOT completed dataset counts.

| Dataset Category | Long-Term Collection Target | Current `human-verified` | Current `imported` | Current `generated` (Provisional) | Tracking Manifest(s) |
| :--- | ---: | ---: | ---: | ---: | :--- |
| **Unique Nepali Words** | `100,000` | `0` | `50,000` *(provisional freq.)* | `1,575` *(starter fallback)* | `mpp-ne-np-v1`, `akshar-starter-lexicon-v1` |
| **Romanized ↔ Devanagari Pairs** | `200,000` | `0` | `0` | `0` | `community-romanized-v0` *(empty CC0 seed)* |
| **Nepali & Code-Mixed Sentence Pairs** | `50,000` | `0` | `0` | `0` | `community-sentences-v0` *(empty CC0 seed)* |
| **Contextual N-gram Sequences** | `1,000,000` | `0` | `0` | `110` *(starter bigrams)* | `akshar-starter-lexicon-v1` *(bigrams)* |
| **Human-Verified Benchmarks & Reference Sets** | `5,000` | `20` *(Unicode norm `seed_v1`)* | `0` | `0` | `unicode-normalization-seed-v1` |
| **English Code-Switch / Secondary Lexicon** | *(maintained via SCOWL)* | `0` | `58,000` *(provisional freq.)* | `0` | `scowl-en-us-v1` |

---

## 4. Repository Structure

```text
corpus/
├── README.md                             # This overview
├── schemas/                              # JSON Schema Draft 2020-12 definitions (10 schemas)
│   ├── vocabulary.schema.json            # Normalized vocabulary records
│   ├── romanized_pair.schema.json        # Multi-variant Romanized -> Devanagari mappings
│   ├── sentence_pair.schema.json         # Natural Nepali & Nepali-English code-mixed sentences
│   ├── ngram.schema.json                 # Contextual bigrams (n=2) & trigrams (n=3)
│   ├── nepali_morphology.schema.json     # Nepali roots/stems, POS, inflected forms & vibhakti/suffixes
│   ├── contextual_ngrams.schema.json     # Contextual bigrams/trigrams with domain & 1..100 weights
│   ├── correction_pair.schema.json       # Common Nepali spelling mistakes & living variants
│   ├── normalization.schema.json         # Devanagari Unicode normalization reference vectors
│   ├── dataset_manifest.schema.json      # Dataset provenance, license, SHA-256 & tier manifest
│   └── dictionary_package.schema.json    # Exported offline dictionary package & bundle manifest
├── manifests/
│   ├── catalog.json                      # Master honest catalog of all current corpus datasets
│   ├── mpp-ne-np-v1.manifest.json        # Imported MPP ne_NP (LGPL-2.1-only, 50,000 words)
│   ├── scowl-en-us-v1.manifest.json      # Imported SCOWL en_US (SCOWL-Permissive / MIT, 58,000 words)
│   ├── akshar-starter-lexicon-v1.manifest.json  # Provisional generated starter lexicon (1,575 words)
│   ├── unicode-normalization-seed-v1.manifest.json # Human-verified CC0 seed_v1 (20 vectors)
│   ├── community-romanized-v0.manifest.json     # Empty-ready CC0 seed (0 records)
│   ├── community-sentences-v0.manifest.json     # Empty-ready CC0 seed (0 records)
│   └── community-corrections-v0.manifest.json   # Empty-ready CC0 seed (0 records)
└── datasets/
    ├── human-verified/
    │   ├── README.md
    │   └── unicode_normalization.jsonl   # 20 curated Devanagari Unicode normalization vectors (seed_v1)
    ├── imported/
    │   └── README.md                     # References app/src/main/assets/ime/dict/ without duplicating TSVs
    ├── generated/
    │   └── README.md                     # Documents provisional generated assets & merge restrictions
    └── experimental/
        └── README.md                     # Sandbox tier rules
```

---

## 5. Validation & Tooling

Validate the entire corpus (schemas, manifests, SHA-256 checksums, NFC compliance, PII screening, and strict tier separation) using Python 3 standard library only:

```bash
python3 tools/corpus/akshar_corpus.py validate --corpus-dir corpus
```

See [`tools/corpus/README.md`](../tools/corpus/README.md) for importing future owner-supplied wordlists (CSV/TSV/JSON/JSONL/TXT), merging tiers, and exporting `akshar-dict-v1` packages compatible with `tools/dict-pipeline/build_dictionaries.py`. See [`docs/CORPUS_GOVERNANCE.md`](../docs/CORPUS_GOVERNANCE.md) for full licensing, privacy, verification, and release governance.
