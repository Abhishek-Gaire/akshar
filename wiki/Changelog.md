# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

- **Deterministic CycloneDX 1.5 SBOM Pipeline (`tools/sbom/`, `app/build.gradle.kts`, `.github/workflows/{android,release}.yml`):**
- Added configuration-cache-safe AGP 9 / Gradle 9 `:app:exportSbomGraph<Variant>` tasks exporting exact resolved runtime Maven dependencies, SHA-256 digests, internal modules, and dependency edges separately for `offline` and `full` variants.
- Added pure-stdlib `tools/sbom/generate_sbom.py` producing byte-for-byte reproducible CycloneDX 1.5 JSON SBOMs for **Strict Offline Android**, **Full Android**, **Rust Cargo (`Cargo.lock`)**, and **Website npm (`package-lock.json`)**, wired into both `android.yml` CI and `release.yml` (attached alongside APKs and covered by `SHA256SUMS.txt`).
- Added `docs/ASSET_PROVENANCE.json` accounting for 100% of `app/src/main/assets/` (confirming zero bundled fonts, zero bundled stickers, zero `han.sqlite3`) and `tools/sbom/validate_compliance.py` + `tools/sbom/test_sbom.py` validating CycloneDX 1.5 schemas, Offline/Full manifest guarantees, AboutLibraries configs, notice sync, and shipped APK packaging.
- **In-App Licensing & Notice Completeness (`app/`):**
- Removed stale unused `app/src/main/config/{libraries,licenses}/icu4c.json`; added explicit in-app AboutLibraries acknowledgements for FlorisBoard (`florisboard-upstream`), AOSP (`aosp-components`), full Android-linked Rust Cargo crates (`rust-jni-rs`), CLDR v48 emoji + Nepali annotations (`unicode-cldr-v48`), and accurate `unknown-data-license` provenance disclosure for the owner-authorized headword-only vocabulary (`nepali-extended-headwords`).
- Bundled verbatim Apache-2.0 `NOTICE` at `app/src/main/assets/license/notice.txt` and surfaced it in **Settings -> About -> Project license** (`ProjectLicenseScreen` / `AksharLicensePresentation`), verified by `AksharLicensingComplianceTest`.
- **Expanded `akshar_ne_v1.akd` (`136,940` words, `8,324` MWE/bigram heads; `4,255.1 KB` raw / `1,995.3 KB` gzip-9):**
- Merged the 50,000-word Madan Puraskar Pustakalaya (`LGPL-2.1-only`) base with normalized headword-only Nepali vocabulary (`word` field strictly; zero definitions, meanings, examples, grammar, or etymology) extracted from `bikashpadhikari/nepali-brihat-sabdakosh-json` (underlying work: Nepal Academy's *Nepali Brihat Sabdakosh* from a third-party Android app; MIT covers code only, dictionary data license unknown; integrated by explicit project-owner decision on `2026-12-19`, recorded separately in `app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json`).
- Calibrated word frequencies (`20,493` attested entries) and added `12,000` adjacent contextual bigrams from University of Leipzig Corpora Collection `nep_news_2020_100K` (`CC-BY-4.0`, aggregate counts only, zero raw sentences) plus AboutLibraries attribution (`leipzig-nepali-corpora.json`, `cc-by-4.0.json`).
- *…and 8 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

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
