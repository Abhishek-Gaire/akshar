# Akshar (अक्षर) Reproducible Dictionary Pipeline

> Pure Python 3 standard-library pipeline (zero `pip` dependencies) that builds, cleans, normalizes, and cryptographically verifies Akshar's bundled Nepali (`ne_NP`) and English (`en_US`) dictionary assets.

## 1. Quick Start - Reproducible Build & Verification

Run from the repository root:

```bash
# Build all dictionary assets from pinned sources.json (downloads cached outside repo)
python3 tools/dict-pipeline/build_dictionaries.py

# Verify generated assets and PROVENANCE.json SHA-256 checksums (zero network access)
python3 tools/dict-pipeline/build_dictionaries.py --verify-only

# Run the automated pipeline & asset verification test suite
python3 -m unittest tools/dict-pipeline/test_pipeline.py
```

Raw upstream `.dic`/`.aff`/license files are downloaded into `--cache-dir` (default: `/tmp/akshar-dict-cache`) and verified against pinned SHA-256 checksums in `tools/dict-pipeline/sources.json`, so temporary upstream files are never left untracked inside the repository.

For offline rebuilds using an already-populated cache:

```bash
python3 tools/dict-pipeline/build_dictionaries.py --cache-dir /tmp/akshar-dict-cache --no-download
```

## 2. Importing Curated Nepali Wordlists, Bigrams & Blocklists

The pipeline supports clean, repeatable overlays for owner-curated or community-reviewed Nepali wordlists without modifying upstream Hunspell files:

### Custom Nepali Unigram Wordlist (`--extra-nepali`)
Pass `--extra-nepali` one or more times with either:
- **TSV format (`word<TAB>freq[<TAB>flags]`)** - sets/overrides the entry's quantized frequency (`1..255`) and ORs any optional flags bitmask:
  ```tsv
  # Comment lines starting with # are ignored
  मुस्ताङ	225	0
  राराताल	215	0
  अक्षर	250	0
  ```
- **Plain text format (`.txt`, one word per line)** - inserts new words at frequency `210` or boosts existing words to at least `210`:
  ```text
  मुस्ताङ
  राराताल
  ```

Example command:

```bash
python3 tools/dict-pipeline/build_dictionaries.py \
  --extra-nepali /path/to/my_words.tsv \
  --extra-nepali /path/to/regional_terms.txt
```

All imported words undergo strict **Unicode NFC normalization**, legacy fake-vowel canonicalization (`अा→आ`, `अो→ओ`, `अौ→औ`), and Devanagari orthographic validation before merge.

### Optional Nepali Bigrams (`--extra-bigrams`)
Pass `--extra-bigrams <path>` (repeatable) with UTF-8 TSV rows `word1<TAB>word2<TAB>freq` (`1..255`). When provided, the pipeline writes `app/src/main/assets/ime/dict/ne_NP/akshar_ne_bigrams_v1.tsv` sorted by `(-freq, word1, word2)` and records its SHA-256 in `ne_NP/PROVENANCE.json`.

### Optional Nepali Trigrams (`--extra-trigrams`)
Pass `--extra-trigrams <path>` (repeatable) with UTF-8 TSV rows `prev_prev<TAB>prev<TAB>next<TAB>weight` (`1..255`, directly compatible with `akshar_trigrams_v1.tsv` from `akshar_corpus.py compile-bundle`). When provided, the pipeline writes `app/src/main/assets/ime/dict/ne_NP/akshar_ne_trigrams_v1.tsv` sorted by `(-weight, prev_prev, prev, next)` and records its SHA-256 in `ne_NP/PROVENANCE.json`.

### Optional Nepali Romanized Aliases (`--extra-romanized`)
Pass `--extra-romanized <path>` (repeatable) with UTF-8 TSV rows `nepali_word<TAB>frequency<TAB>alias1,alias2,...` (directly compatible with `akshar_romanized_v1.tsv` from `akshar_corpus.py compile-bundle`) or 2-column `nepali_word<TAB>alias1|alias2`. When provided, the pipeline writes `app/src/main/assets/ime/dict/ne_NP/akshar_ne_romanized_v1.tsv` sorted by `(-frequency, nepali_word)` and records its SHA-256 in `ne_NP/PROVENANCE.json`.

### Optional Offensive / Unsolicited-Filter Blocklist (`--blocklist`)
Pass `--blocklist <path>` (repeatable, one word per line) to tag matching Nepali or English words with **bit 0 (`flags |= 1`, `FLAG_OFFENSIVE`)**.

> **Non-Censorship Policy:** Flagged entries are **never deleted** from the dictionary. Runtime NLP suppresses bit-`1` entries from unsolicited next-word/autocorrect predictions when offensive filtering is enabled, while never blocking a word the user explicitly types.

## 3. License Separation & Provenance Rules

Akshar maintains strict license boundary separation between application source code and bundled linguistic data packs:

| Asset Directory / File | Upstream Source | License | Separation Rule |
| :--- | :--- | :--- | :--- |
| `app/src/main/assets/ime/dict/ne_NP/*` | Madan Puraskar Pustakalaya (MPP) Nepali Hunspell `ne_NP` (Release 1.1, 2006-10-17) via LibreOffice dictionaries | **LGPL-2.1** (`LGPL-2.1-only`) | Shipped strictly as a separable linguistic data pack accompanied by `README_ne_NP.txt`, full verbatim `LICENSE_LGPL-2.1.txt`, `PROVENANCE.json`, and AboutLibraries entries (`nepali-hunspell-mpp.json`, `lgpl-2.1.json`). **Never** copy LGPL-2.1 lexicon rows into `Apache-2.0` Kotlin/Swift source files. |
| `app/src/main/assets/ime/dict/en_US/*` & `app/src/main/assets/ime/dict/data.json` | SCOWL `en_US` Size 60 (Version 2020.12.07, Kevin Atkinson) + Ispell BSD `en_US.aff` via LibreOffice dictionaries | **SCOWL Permissive (MIT/BSD-style)** | Replaces upstream FlorisBoard's unattributed `data.json` with a 100% SCOWL-derived, license-audited English lexicon accompanied by `README_en_US.txt`, `PROVENANCE.json`, and AboutLibraries entry (`scowl-en-us.json`). |
| `tools/dict-pipeline/*` & Kotlin/Swift code | Akshar Contributors | **Apache-2.0** | Build scripts and runtime engine code remain `Apache-2.0`, loading data packs cleanly at runtime from assets. |

## 4. Output File Schemas

### `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.tsv`
- Encoding: UTF-8 (no BOM), Unix `\n` line endings, Unicode **NFC**.
- Line 1 header:
  ```text
  # akshar-dict-v1 locale=ne-NP license=LGPL-2.1-data
  ```
- Data rows (`word<TAB>freq<TAB>flags`), deterministically sorted by `(-freq, word)`:
  - `word`: Strictly valid NFC Devanagari (`U+0900..U+097F` plus valid medial `U+200C`/`U+200D` such as eyelash-ra `र्‍`). Zero Latin characters, zero HTML/ASCII punctuation, zero fake vowels or double matras.
  - `freq`: Integer `1..255` quantized log-frequency tier. Currently `"provisional_frequencies": true` pending future open-corpus calibration (IndicCorp / Leipzig).
  - `flags`: Integer bitmask:
    - `0` - standard dictionary entry
    - `1` (`1 << 0`) - `OFFENSIVE_OR_NOSUGGEST` (suppress from unsolicited predictions)
    - `2` (`1 << 1`) - `LIVING_VARIANT` (secondary living orthographic variant retained alongside standard Nepal Academy form)

### `app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv`
- Encoding: UTF-8 (no BOM), Unix `\n` line endings.
- Line 1 header:
  ```text
  # akshar-dict-v1 locale=en-US license=SCOWL-Permissive
  ```
- Data rows (`word<TAB>freq<TAB>flags`), deterministically sorted by `(-freq, word)`:
  - `word`: Clean SCOWL-derived alphabetic/contraction word matching `^[A-Za-z][A-Za-z'-]*$`, deduplicated case-insensitively while preserving proper-case display (e.g. `I`, `I'm`, `Nepal`, `Nepali`, `Kathmandu`, `Monday`).
  - `freq`: Integer `1..255` tiered frequency weighting strictly over SCOWL entries.
  - `flags`: Bit `1` (`FLAG_OFFENSIVE`) propagated from SCOWL's `NOSUGGEST` (`!`) affix flag and optional `--blocklist`.

### `app/src/main/assets/ime/dict/data.json`
- Compact UTF-8 JSON object `{ "word": freq_1_to_255 }` with lowercase keys derived 100% from SCOWL `en_US` (excluding `NOSUGGEST`-flagged words), preserving compatibility with FlorisBoard `LatinLanguageProvider` callers and tests with full provenance tracked in `en_US/PROVENANCE.json`.

## 5. Vocabulary Processing Pipeline (`process_vocabulary.py`) & Compact Binary Lexicon (`akd_compiler.py`)

### Processing Raw Headword Files (`.txt`, `.json`, `.jsonl`, `.tsv`, `.csv`)
Use `process_vocabulary.py` to normalize, validate, deduplicate, and classify raw Nepali vocabulary files without modifying the original input:

```bash
python3 tools/dict-pipeline/process_vocabulary.py \
  --input /path/to/nepali_headwords.txt \
  --output-dir local-datasets/my-dataset
```

- Preserves the original source file untouched and records its SHA-256 hash.
- For JSON dictionary arrays, extracts **headwords only** (never copies definitions or prose).
- Normalizes to Unicode NFC, strips BOM/NBSP/ZWSP/control chars, fixes legacy fake vowels, preserves valid contextual `ZWJ`/`ZWNJ` adjacent to Halant (`्`), safely expands valid full-word slash variants while rejecting truncated suffix fragments, preserves short particles and uncommon/literary/Sanskrit words, and outputs:
  - `single_words.txt`, `compounds.txt`, `multi_word_expressions.txt`, `rejected.tsv`, `processing_report.json`, `processing_report.md`, and `PROVENANCE_TEMPLATE.json` (`"redistribution_confirmed": false` by default).

### Compiling & Verifying Compact `AKD1` v1 Binary Lexicons (`.akd`)
`build_dictionaries.py` compiles `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd` (`193,423` Nepali words, `8,324` MWE/bigram heads) by merging the `50,000`-word MPP `LGPL-2.1` base (`akshar_ne_v1.tsv`) with the normalized word-only extended sources (`extended_headwords.txt.gz`, `extended_definition_words.txt.gz`, `extended_compounds.txt.gz`, `extended_mwe.txt.gz`) and Leipzig `nep_news_2020_100K` (`CC-BY-4.0`) aggregate frequency/bigram tables under `tools/dict-pipeline/sources/nepali_extended/` (see `sources/nepali_extended/README.md` for concise provenance). To rebuild only `akshar_ne_v1.akd` offline from committed sources:

```bash
python3 tools/dict-pipeline/build_dictionaries.py --rebuild-akd-only

# Official F-Droid pure-FOSS build (excludes all four unknown-license extended_*.txt.gz files -> 50,000 words)
python3 tools/dict-pipeline/build_dictionaries.py --rebuild-akd-only --foss-only
```

To compile or verify a standalone local `.akd` overlay:

```bash
python3 tools/dict-pipeline/akd_compiler.py \
  --base-tsv app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.tsv \
  --extra-words local-datasets/my-dataset/single_words.txt \
  --extra-compounds local-datasets/my-dataset/compounds.txt \
  --extra-mwes local-datasets/my-dataset/multi_word_expressions.txt \
  --corpus-freq tools/dict-pipeline/sources/nepali_extended/leipzig_nep_news_2020_100k_freq.tsv.gz \
  --output local-datasets/my-dataset/akshar_ne_local.akd \
  --verify
```

- **Empirical calibration with conservative fallback:** Words attested at threshold in Leipzig `nep_news_2020_100K` (`count >= 5`, or `>= 20` for 1-2 character extended headwords) receive empirical log-scaled frequencies (`1..1000`); unattested extended headwords keep a uniform neutral baseline weight (`35`) with `FLAG_EXTENDED_VOCABULARY` (`bit 2 = 4`) and optional `FLAG_COMPOUND` (`bit 3 = 8`).
- **Local-only Android build overlay (optional):** Pass `-Pakshar.localNepaliAkd=/abs/path/to/local.akd` to Gradle to bundle a private local overlay (`ime/dict/ne_NP/akshar_ne_local.akd`) without modifying `src/main/assets/`.

### `PROVENANCE.json` (in `ne_NP/` and `en_US/`)
Records upstream URLs, raw input SHA-256 hashes, output SHA-256 hashes (including `akshar_ne_v1.akd` CRC-32, byte sizes, and component counts), license metadata, attribution notices, and separate project-owner integration decision records.
