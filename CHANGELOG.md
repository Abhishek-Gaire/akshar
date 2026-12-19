# Changelog

All notable changes to **Akshar (अक्षर)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) once public releases begin.

---

## [Unreleased]

### Phase 0 — Project Foundation (Akshar)

#### Added
- Initialized the **Akshar (अक्षर)** repository derived from [FlorisBoard](https://github.com/florisboard/florisboard) commit `2a44855c7fcce943a2d3b2092fe45808037ad258` (2026-07-01, post-`v0.6.0-alpha02`) with full upstream Git history preserved and `upstream` remote configured.
- Established Akshar project identity (*"Your language. Your keyboard. Your privacy."*), original Akshar adaptive vector app icon, configurable working development package ID (`org.akshar.keyboard.dev`) for side-by-side coexistence with upstream FlorisBoard, and isolated `ui://akshar/` deep links.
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
