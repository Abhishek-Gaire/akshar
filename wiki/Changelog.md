# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

See [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) for complete details.

### [0.5.0-alpha.1] - 2026-12-19

- **Dedicated ZWJ / ZWNJ Button Left of Enter (`charactersMod/nepali_{bakaman,alphabet}.json`, `KeyCode`, `ComputingEvaluator`, `TextKey`, `TextKeyboardLayout`):**
- Added a dedicated joiner/disjoiner key immediately to the left of Enter on all 4 direct Devanagari layouts (`nepali_bakaman`, `nepali_bakaman_preeti`, `nepali_unicode_phonetic`, `nepali_alphabet`), strictly excluded from English QWERTY (`qwerty`) and Nepali - Romanized (`nepali_romanized`).
- Tap inserts **ZWJ (`U+200D`, `▸|◂`)** for Nepali eyelash-ra (`गर्‍यो`) and half-forms; long-press or Shift inserts **ZWNJ (`U+200C`, `◂|▸`)** for explicit halanta (`क्‌ष`), with persistent corner hints, custom `U+200C` label rendering (preserving Persian `half_space`), and bilingual English/Nepali TalkBack descriptions (`AksharMultiLayoutHeightConsistencyTest`).
- **Long-Press Enter = `Shift+Enter` (`EditorInstance`, `KeyboardManager`, `TextKeyboardLayout`, `PopupUiController`):**
- Normal tap on Enter keeps its standard action unchanged; long-pressing Enter (and physical hardware `Shift+Enter`) finishes composing text and dispatches `KEYCODE_ENTER` with Shift modifier (`KeyCode.SHIFT_ENTER`) for word-processor soft line breaks and chat newlines without sending (`AksharEnterLongPressTest`).
- **Deterministic CycloneDX 1.5 SBOM Pipeline (`tools/sbom/`, `app/build.gradle.kts`, `.github/workflows/{android,release}.yml`):**
- Added configuration-cache-safe AGP 9 / Gradle 9 `:app:exportSbomGraph<Variant>` tasks exporting exact resolved runtime Maven dependencies, SHA-256 digests, internal modules, and dependency edges separately for `offline` and `full` variants.
- Added pure-stdlib `tools/sbom/generate_sbom.py` producing byte-for-byte reproducible CycloneDX 1.5 JSON SBOMs for **Strict Offline Android**, **Full Android**, **Rust Cargo (`Cargo.lock`)**, and **Website npm (`package-lock.json`)**, wired into both `android.yml` CI and `release.yml` (attached alongside APKs and covered by `SHA256SUMS.txt`).
- Added `docs/ASSET_PROVENANCE.json` accounting for 100% of `app/src/main/assets/` (confirming zero bundled fonts, zero bundled stickers, zero `han.sqlite3`) and `tools/sbom/validate_compliance.py` + `tools/sbom/test_sbom.py` validating CycloneDX 1.5 schemas, Offline/Full manifest guarantees, AboutLibraries configs, notice sync, and shipped APK packaging.
- **In-App Licensing & Notice Completeness (`app/`):**
- *…and 13 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
