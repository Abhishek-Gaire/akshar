# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

- Ongoing Wave 2/3 work: expanded human-verified Nepali frequency/Romanized datasets via Akshar Corpus & Lab, physical-device QA matrix, and permanent release signing pipeline.

### [0.4.0-alpha.1] - 2026-12-19

- **Reproducible Vocabulary Pipeline & `AKD1` v1 Compiler (`tools/dict-pipeline/`):**
- Added `process_vocabulary.py` supporting `.txt`, `.json` (headword-only extraction), `.jsonl`, `.tsv`, and `.csv` with NFC + canonical Devanagari hygiene, contextual `ZWJ`/`ZWNJ` preservation, safe slash-variant expansion, single/compound/MWE separation, rejection reports, and `PROVENANCE_TEMPLATE.json` (`redistribution_confirmed: false` by default).
- Added `akd_compiler.py` compiling deterministic, IEEE 802.3 CRC-32 verified `AKD1` v1 binary lexicons with front-coded 16-entry UTF-8 blocks, pre-sorted Roman loose-key, consonant-skeleton, Devanagari phonetic-skeleton, and MWE continuation tables; integrated into `build_dictionaries.py` to compile public LGPL-2.1 `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd` (`50,000` words, `1,327.2 KB` raw / `626.7 KB` gzip-9).
- Added gitignored `local-datasets/` boundary and optional local-only `-Pakshar.localNepaliAkd` Gradle property so unconfirmed external headword datasets are never committed to Git or bundled into public APKs.
- **Akshar Engine (`:core:nepali-linguistics`, 129 tests passing):**
- Implemented pure KMP `AksharBinaryLexicon` (`fromBytes`, `encode`, `devanagariSkeleton`, IEEE CRC-32) with zero per-word allocations on open, cutting JVM heap RSS from `33.45 MB` to `9.39 MB` (-71.9%), cold-start from `2,640 ms` to `979 ms` (2.7x faster), and Devanagari autocorrect p50 from `31.84 ms` to `1.55 ms` (20.5x faster).
- Added tiered core-vs-`FLAG_EXTENDED_VOCABULARY` ranking without invented frequencies, Romanized typo recovery + OOV fallback, `े↔ै` / `ो↔ौ` confusion rules, MWE next-word boosts, and privacy-gated `UserLexiconOverlay.recordCommittedWord` (LRU cap 1024) + `clearLearnedHistory()`.
- **Android Binary Store & Privacy Controls (`app/`):**
- Wired `AksharLinguisticsStore` to load `akshar_ne_v1.akd` on `Dispatchers.IO` (with TSV fallback), hardened `notifySuggestionReverted` and `notifySuggestionAccepted` across `NepaliDevanagariProvider` / `NepaliRomanizedProvider` with `isPrivateOrSensitiveInput()`, and added **Settings -> Typing -> Dictionary -> Clear learned typing data**.
- **Direct Nepali Unicode Phonetic Keyboard (`app/`, `website/`, `docs/`, `wiki/`):**
- *…and 5 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
