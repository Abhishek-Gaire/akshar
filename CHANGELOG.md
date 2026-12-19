# Changelog

All notable changes to **Akshar (अक्षर)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) once public releases begin.

---

## [Unreleased]

### Phase 1 — Functional Android Alpha (Akshar)

#### Added
- Created shared Kotlin Multiplatform linguistic core `:core:nepali-linguistics` (JVM 11 + iOS target definitions) with 50 automated unit tests covering:
  - `DevanagariScript`, `DevanagariUnicodeComposer` (NFC canonicalization, optional Preeti visual-order pre-base `ि` reorder including conjuncts, accidental double-virama guard), and `DevanagariDeletionEngine` (code-point-step Devanagari deletion preserving atomic Emoji ZWJ/flag deletion, plus akshara cursor boundaries).
  - `BakamanKeyMapper` covering all 47 MPP/LTK Traditional normal+shift mappings and 11 Preeti half-consonant shift overrides.
  - `NepaliCoreLexicon` (~1,580 everyday/formal/literary/place-name Nepali words + 110 bigrams), `RomanizedNepaliTransliterator` (hybrid phonetic syllable lattice + lexicon + code-switching preservation + URL/email/handle bypass), and conservative `NepaliWordPredictor`.
- Added Nepali keyboard layouts and assets:
  - Traditional Nepali Bakaman (`nepali_bakaman`) and Preeti half-consonant variant (`nepali_bakaman_preeti`) with Danda modifier bar (`charactersMod/nepali_bakaman.json`) and `ne-bakaman` popups.
  - Romanized Nepali (`nepali_romanized`) with `NepaliRomanizedProvider` (real-time transliteration candidates + auto-commit on space/punctuation/enter + verbatim Latin option).
  - Direct Nepali Alphabet (`nepali_alphabet`) with Danda modifier bar and `ne-alphabet` popups.
  - Dedicated Nepali numeral (`numeric/nepali.json`, `numericAdvanced/nepali.json`), symbol (`symbols/nepali.json`, `symbols2/nepali.json`), and Nepalese Rupee currency set (`nepalese_rupee`).
- Pre-configured first-launch Akshar default subtypes (`AksharDefaultSubtypes`: Traditional Bakaman, Romanized Nepali, Direct Nepali Alphabet, English QWERTY) with one-tap globe switching and `ne-NP` preset pinning.
- Fixed upstream Devanagari IME bugs: added `"ne"` to `FlorisLocale.supportsCapitalization = false`, decoupled `isComposingEnabled` from `prefs.suggestion.enabled` for forced-suggestion providers, allowed `DevanagariUnicodeComposer` for multi-codepoint conjunct keys, fixed phantom space after Devanagari combining marks, and added Settings toggle for Preeti-order `ि` reordering.
- Configured single-codebase `edition` Gradle product flavors (`offline` with CI-verified zero `INTERNET` permission, and `full`) using proposed production `applicationId = org.akshar.keyboard` (retaining `.debug` suffix on debug builds).
- Added 4 original Nepali-inspired Akshar Snygg v2 themes (`akshar_parchment_day`, `akshar_himalayan_night`, `akshar_crimson_day`, `akshar_amoled_night`) and complete Nepali companion app localization (`app/src/main/res/values-ne/strings.xml`, 1,015/1,015 translatable entries).
- Created Akshar's independent `AI_POLICY.md` (*"Built with AI. Maintained by humans. Open to everyone."*) and updated `README.md`, `CONTRIBUTING.md`, `GOVERNANCE.md`, and `docs/UPSTREAM.md`.

#### Removed
- Removed inherited `app/src/main/assets/ime/languagepack/org.florisboard.hanshapebasedbasicpack/` (7.43 MB `han.sqlite3` with conflicting GPL/Apache provenance) and `HanShapeBasedLanguageProvider`.

### Phase 0 — Project Foundation (Akshar)

#### Added
- Initialized the **Akshar (अक्षर)** repository derived from [FlorisBoard](https://github.com/florisboard/florisboard) commit `2a44855c7fcce943a2d3b2092fe45808037ad258` (2026-07-01, post-`v0.6.0-alpha02`) with full upstream Git history preserved and `upstream` remote configured.
- Established Akshar project identity (*"Your language. Your keyboard. Your privacy."*), original Akshar adaptive vector app icon, configurable working development package ID (`org.akshar.keyboard`) for side-by-side coexistence with upstream FlorisBoard, and isolated `ui://akshar/` deep links.
- Added prominent FlorisBoard upstream acknowledgment on the companion app About screen and explicit Unicode CLDR v48 + Rust `jni` attribution entries in AboutLibraries configuration.
- Created public project documentation: `README.md`, `NOTICE`, `THIRD_PARTY_NOTICES.md`, `AUTHORS.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `PRIVACY.md`, `ROADMAP.md`, `GOVERNANCE.md`, and `CHANGELOG.md`.
- Created technical foundation documentation and Architecture Decision Records (`docs/UPSTREAM.md`, `docs/ARCHITECTURE.md`, `docs/LICENSING.md`, `docs/DATA_SOURCES.md`, `docs/NEPALI_LAYOUTS.md`, `docs/LANGUAGE_ENGINE.md`, `docs/IOS.md`, `docs/THREAT_MODEL.md`, `docs/TESTING.md`, `docs/EXTERNAL_SERVICES.md`, `docs/COMPATIBILITY.md`, `docs/UI_UX_DESIGN.md`, `docs/BACKLOG.md`, and `docs/adr/0001`–`0004`).
- Created verified, machine-readable Traditional Nepali Bakaman (MPP/LTK) layout specification at `specs/layouts/bakaman_mpp_traditional.json`.
- Configured Akshar GitHub Actions CI (`.github/workflows/android.yml`), structured issue templates (general bug, crash, Traditional Bakaman mapping, Romanized transliteration, Nepali suggestions, feature request), and PR template.

#### Changed
- Updated default app display strings, repository/privacy/changelog URLs, and backup restore package validation to use Akshar's configurable application ID.
- Fixed JSON key typo (`"url:"` → `"url"`) in `app/src/main/config/licenses/icu4c.json`.

#### Removed
- Removed upstream FlorisBoard personal funding config (`.github/FUNDING.yml`), upstream Crowdin sync workflow (`.github/workflows/crowdin-upload.yml`), and upstream no-translation-PR blocker (`.github/workflows/validate-strings-no-translations.yml`) so Akshar can accept community Nepali/English translations directly.
