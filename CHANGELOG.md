# Changelog

All notable changes to **Akshar (अक्षर)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Akshar Ecosystem Expansion & Phase 2 / Phase 3 Implementation

#### Added — Akshar Engine (`:core:nepali-linguistics`, 104 tests) & Verified Dictionaries
- Built reproducible, license-audited dictionary pipeline (`tools/dict-pipeline/`) generating **50,000-word Nepali** (`ne_NP/akshar_ne_v1.tsv`, LibreOffice/MPP, LGPL-2.1) and **58,000-word English** (`en_US/akshar_en_v1.tsv`, SCOWL, Permissive) dictionaries with SHA-256 `PROVENANCE.json`, bundled notices, AboutLibraries entries, and `--extra-nepali`/`--extra-bigrams`/`--blocklist` flags for future curated imports.
- Replaced unattributed upstream `app/src/main/assets/ime/dict/data.json` with SCOWL-derived JSON.
- Upgraded `:core:nepali-linguistics` with `XCFramework("NepaliLinguisticsKit")` (`iosX64`, `iosArm64`, `iosSimulatorArm64`), `AksharDictionaryLoader`, binary-search sorted prefix indices, `UserLexiconOverlay` (personal words, shortcuts, blocklist, private-session-safe rejection learning), `EnglishWordEngine`, conservative `NepaliAutocorrectEngine`, `BikramSambatCalendar` (1970–2100 BS), clean-room `PreetiUnicodeConverter`, and `NepaliSnippets`.
- Added `-Pakshar.kmpOnly=true` in `settings.gradle.kts` and a `macos-latest` GitHub Actions job compiling `iosArm64`, running `iosSimulatorArm64Test`, and linking `NepaliLinguisticsKit`.

#### Added — Android Keyboard UX, Language Intelligence & Productivity
- Replaced the bottom-row monochrome Globe icon with Akshar's **Flag Language Switch button** (`🇳🇵` Traditional Bakaman/Preeti, `🇺🇸→🇳🇵` Romanized Nepali, `🇳🇵अ` Direct Nepali Alphabet, `🇺🇸` English QWERTY) that 1-tap cycles Akshar layouts and long-press opens Akshar's flag-labeled Subtype Picker, while long-pressing Spacebar opens Android's System Keyboard Picker (`SHOW_INPUT_METHOD_PICKER`). Distinguished Spacebar labels across all Nepali modes (`AksharSubtypeDisplay`).
- Wired `AksharLinguisticsStore`, `NepaliRomanizedProvider`, `NepaliDevanagariProvider`, and `LatinLanguageProvider` to the expanded 50k Nepali & 58k English engines plus live-synced Room/System Personal Dictionary (`DictionaryManager`, `UserDictionary`, `UserDictionaryScreen`).
- Implemented race-free 1-tap Backspace correction/transliteration undo (`EditorInstance.tryRevertLastCommittedCandidate`, `AbstractEditorInstance.replaceTextBeforeCursor`), reverted-word auto-commit suppression, and real `prefs.correction.autoCorrect` toggle (replacing upstream's placeholder toast).
- Implemented flavor-isolated **Voice Typing** (`VoiceInputPanel`, `VoiceInputController`, `VoicePermissionActivity`; `RECORD_AUDIO` declared exclusively in `app/src/full/AndroidManifest.xml`, blocked in password fields, strict-offline notice + system voice handoff in `offline`).
- Implemented 100% offline pure-Kotlin **Handwriting Recognition** (`HandwritingInputPanel`, `StrokeTemplateHandwritingRecognizer` + tests).
- Implemented Devanagari akshara-safe **Text Editing Panel** (`TextEditingPanel`) and **Nepali Utilities Panel** (`NepaliUtilitiesPanel`: Bikram Sambat date picker, Nepali snippets, `१२३↔123` numeral converter, clean-room Preeti↔Unicode converter).

#### Security & Privacy Hardening
- Suppressed clipboard history persistence, media URI cloning, and smartbar clipboard suggestions in Incognito mode, `IME_FLAG_NO_PERSONALIZED_LEARNING`, password/PIN fields, and `EXTRA_IS_SENSITIVE` (API 26–32 compat + API 33+).
- Hardened `ZipUtils` against Zip-Slip path traversal and streamed Zip-Bombs (`MAX_ENTRIES`, `MAX_ENTRY_BYTES`, `MAX_TOTAL_UNCOMPRESSED_BYTES`, `MAX_READ_FILE_BYTES`) with `ZipUtilsSecurityTest`.
- Excluded `floris_user_dictionary` from Android cloud backups in `res/xml/backup_rules.xml` and `res/xml-v31/backup_rules.xml`.
- Guarded all `Devtools` routes, `ui://akshar/devtools` and `ui://akshar/export-debug-log` deep links, `OtherScreen` entry, and `DevtoolsOverlay` behind `BuildConfig.DEBUG`.

#### Added — Akshar Ecosystem Components
- **Akshar Corpus (`corpus/`, `tools/corpus/`, `docs/CORPUS_GOVERNANCE.md`):** 8 JSON Schemas, 4-tier provenance separation, 7 dataset manifests, and multi-format CSV/TSV/JSON/JSONL/TXT import/validate/merge/export CLI (19 unit tests).
- **Akshar Benchmark (`benchmarks/`, `docs/BENCHMARK_METHODOLOGY.md`):** 16-category protocol targeting Google Gboard as external benchmark, 215 curated seed items across 4 JSONL suites, leakage checker, and CER/WER/Top-1/Top-3/FAR evaluator (17 unit tests).
- **Official Website & Akshar Lab (`website/`, `docs/LAB_MODERATION.md`):** Bilingual Nepali/English SvelteKit + TypeScript + PostgreSQL + Docker app with all 21 routes, env-configurable URLs, Cloudflare Turnstile, rate limiting, PII validation, moderation workflow, protected `/admin` dashboard, interactive `/playground` with engine parity tests, and Vitest test suite.
- **Akshar SDK & iOS Architecture (`sdk/`, `ios/`):** SDK documentation, SemVer stability policy, licensing playbooks, Kotlin & Swift integration examples, and `NepaliLinguisticsKit` Swift bridge scaffold.
- Added root `ARCHITECTURE.md` and synchronized `README.md`, `ROADMAP.md`, `CONTRIBUTING.md`, `GOVERNANCE.md`, `AI_POLICY.md`, `PRIVACY.md`, `SECURITY.md`, and `THIRD_PARTY_NOTICES.md` with the 6-pillar ecosystem.

---

## [0.1.0-alpha.1] — 2026-12-19

First installable public Android Alpha pre-release published directly on [GitHub Releases](https://github.com/Rajsitaula/akshar/releases/tag/v0.1.0-alpha.1) with Strict Offline (`akshar-v0.1.0-alpha.1-offline-debug.apk`) and Full (`akshar-v0.1.0-alpha.1-full-debug.apk`) APKs plus `SHA256SUMS.txt`.

### Phase 1 — Functional Android Alpha (Akshar)

#### Added
- Created shared Kotlin Multiplatform linguistic core `:core:nepali-linguistics` (JVM 11 + iOS target definitions) with 50 automated unit tests covering `DevanagariScript`, `DevanagariUnicodeComposer`, `DevanagariDeletionEngine`, `BakamanKeyMapper`, provisional starter `NepaliCoreLexicon` (~1,580 words + 110 bigrams), `RomanizedNepaliTransliterator`, and `NepaliWordPredictor`.
- Added Traditional Nepali Bakaman (`nepali_bakaman` + `nepali_bakaman_preeti`), Romanized Nepali (`nepali_romanized`), Direct Nepali Alphabet (`nepali_alphabet`), Nepali numeral/symbol layouts, Nepalese Rupee currency set, first-launch `AksharDefaultSubtypes`, 4 original Akshar Snygg v2 themes, and complete Nepali companion app localization (`values-ne/strings.xml`, 1,015 entries).
- Configured `offline` and `full` Gradle product flavors (`org.akshar.keyboard` / `.debug`), automated GitHub Release workflow (`.github/workflows/release.yml`), and independent `AI_POLICY.md`.

#### Removed
- Removed inherited `app/src/main/assets/ime/languagepack/org.florisboard.hanshapebasedbasicpack/` (7.43 MB `han.sqlite3` with conflicting GPL/Apache provenance) and `HanShapeBasedLanguageProvider`.

### Phase 0 — Project Foundation (Akshar)

#### Added
- Initialized the **Akshar (अक्षर)** repository derived from [FlorisBoard](https://github.com/florisboard/florisboard) commit `2a44855c7fcce943a2d3b2092fe45808037ad258` (2026-07-01, post-`v0.6.0-alpha02`) with full upstream Git history preserved and `upstream` remote configured.
- Established Akshar identity, adaptive icon, coexistence ID, `ui://akshar/` deep links, public docs, technical specifications, ADRs `0001`–`0004`, GitHub Actions CI, and structured issue/PR templates.
