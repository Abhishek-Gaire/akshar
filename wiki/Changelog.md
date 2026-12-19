# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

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

### [0.3.0-alpha.1] - 2026-12-19

- **Fixed Multi-Layout Keyboard Height Jumping (`FlorisImeSizing`, `TextKeyboardLayout`):** Made keyboard container height layout-invariant (`effectiveSizingRowCount` depends strictly on user height preference and Number Row toggle rather than jumping between 4-row English/Romanized and 5-row Bakaman/Preeti/Alphabet layouts), with proportional vertical key margin scaling on 5-6 row layouts.
- **Settings -> Keyboard -> Layout & Sizing (`KeyboardHeightControls`, `AksharWindowConfigHelper`):** Added independent Portrait & Landscape Keyboard Height sliders with percentage readout, live animated preview, live keyboard sync, and Reset to Default; added Layout Mode selector (Standard, One-Handed Left, One-Handed Right, Floating), Portrait/Landscape Keyboard Width slider, live interactive Resize launcher, and full layout reset - all using `ImeWindowConfig` as the single source of truth with full unit tests (`AksharWindowConfigHelperTest`).
- **Settings & Discoverability Overhaul:** Re-enabled Swipe (glide) typing controls in `GesturesScreen` + shortcut in `TypingScreen`; consolidated Privacy & Edition disclosure in `TypingScreen`; added Nepali (`ne`) at the top of the app UI language picker (`OtherScreen`); replaced duplicate `"Nepali (Nepal)"` labels in `LocalizationScreen` with `AksharSubtypeDisplay.pickerDisplayName`, added `nepali_bakaman_preeti` preset, and added **Restore default Nepali & English layouts**; added live Sound/Vibration summaries and fixed upstream audio/haptic copy-paste labels (`InputFeedbackScreen`); added **Clear clipboard history** (`ClipboardScreen`) and **Reset Smartbar quick actions** (`SmartbarScreen`); added `HomeScreen` summaries; localized hardcoded strings; and hid external store/update links in Strict Offline Edition (`AddonBox`).
- **Akshar Engine (`:core:nepali-linguistics`, refs #12, #13, #14):**
- Added dual-path `x -> छ` Nepali chat vs Sanskrit `क्ष` phonetic lookup and context-sensitive `PhoneticSyllableLattice` (including `ae`/`ao`/`ia`/`iu`/`ui`/`eo`/`oe` digraphs and Nepali nasalized vowel endings).
- Implemented `NepaliMorphologyEngine` for single/chained nominal vibhakti (`-ko`, `-le`, `-lai`, `-ma`, `-bata`, `-sanga`, `-haru`, `-harulai`, etc.) and productive verb inflections/participles (preferring longer verb participle suffixes over shorter nominal postposition collisions and chained `<postposition> + नै`), wired into both `RomanizedNepaliTransliterator` and `NepaliAutocorrectEngine.isValidWord()` to protect valid inflected words from false autocorrection.
- Added `LexiconTrigrams` (171 trigrams), expanded `LexiconBigrams` (239 bigrams), 2-word trigram context support across transliteration/prediction/autocorrection, and private-session-safe local user bigram learning (`UserLexiconOverlay.recordCommittedBigram`).
- Improved `NepaliAutocorrectEngine` typo recall with lower Devanagari virama (`0.45`) and nasal (`0.55`) edit costs plus single-step visual/phonetic conjunct rewrites (`ध↔द्य`, `द↔द्व`, `त↔त्त`, `क↔क्क`, `छ↔क्ष`, `ग्य↔ज्ञ`) while preserving `0.00%` False Autocorrection Rate.
- **Akshar Benchmark (`:core:nepali-linguistics:runBenchmark`, `benchmarks/`, refs #26, #29):**
- Implemented JVM benchmark CLI executing `:core:nepali-linguistics` directly against `benchmarks/datasets/` with real 50k Nepali + 58k English dictionaries, cold-start/latency/heap metrics, Top-5 accuracy, `benchmarks/reports/wave1-vs-v0.2.0-baseline.md`, and 9 automated CI non-regression gates.
- *…and 10 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
