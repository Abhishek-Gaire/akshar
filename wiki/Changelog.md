# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

See [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) for complete details.

### [0.7.1-alpha.1] - 2026-12-21

- **Native library size optimization & zero-weight experimental Rust JNI runtime (`lib/native/src/main/rust/{Cargo.toml,CMakeLists.txt,exports.map,src/neural_fallback.rs,src/lib.rs}`, `AksharNeuralBridge`):** Added `[profile.release]` (`opt-level="z"`, LTO, `codegen-units=1`, `panic="abort"`, `strip="symbols"`), symbol export map, and `--gc-sections`/`--strip-all` shrinking ARM64 `libfl_native.so` from 1,454 KB down to 399 KB raw (180 KB compressed) while adding an experimental, zero-dependency INT8/INT4 NEON transformer runtime with cooperative atomic cancellation and zero bundled weights.
- **Optimized Architecture A & typing modes (`TransliterationEnhancementConfig`, `TransliterationMode`, `NikitInspiredEnhancements`, `DirectNepaliAliasesData`):** Optimized hot paths bringing `0.1.0-seed` `romanized_words.latency.p95_ms` to **3.86 ms** (passing the ≤ 5.0 ms CI gate; Nepalipi 4,092 p95 **3.69 ms**, zero accuracy loss), added explicit `BILINGUAL_MIXED` vs `NEPALI_ONLY` modes, and kept `TransliterationEnhancementConfig.DISABLED` as the default (byte-identical to `v0.7.0`).
- **Experimental Architecture D async hybrid pipeline (`HybridNeuralTransliterator`, `AksharExperimentalNeuralFallback`):** Added KMP `NeuralFallbackEngine`, `ConfidenceGatePolicy`, `HybridTransliterationCoordinator` (bounded LRU cache, lazy init, cooperative cancellation, idle `releaseMemory()`), and opt-in Android `AsyncHybridSuggestionController` (disabled by default; zero main-thread inference).
- **Conservative non-destructive grammar API (`NepaliGrammarPostProcessor`):** Added `suggestConservativeCorrections` returning optional suggestions without ever mutating previously committed user text; not wired into the keyboard.
- **Independent held-out benchmark & Android Studio profiling suite:** Added zero-overlap [`benchmarks/datasets/v3_heldout/`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/v3_heldout/MANIFEST.json) (178 words + 35 sentences), `AksharTransliterationProfilingTest`, `benchmarks/tools/android_profile.sh`, [`docs/research/ANDROID_STUDIO_PROFILING_GUIDE.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/research/ANDROID_STUDIO_PROFILING_GUIDE.md), `benchmarks/tools/compare_nikit_akshar.py`, and [`benchmarks/reports/nikit-vs-akshar.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/nikit-vs-akshar.md).
- **Docs & ADR-0005:** Updated [ADR-0005](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0005-nikit-transliteration-integration.md) for revised owner priorities (Accuracy > Responsiveness > Privacy/Offline > CPU/RAM/Battery > Maintainability > APK size) and added [`docs/research/AKSHAR_OWNED_MODEL_TRAINING_PLAN.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/research/AKSHAR_OWNED_MODEL_TRAINING_PLAN.md). No neural weights are committed or shipped.
- **Licensing:** Added the NikitHamal/transliteration MIT notice to `NOTICE`, `app/src/main/assets/license/notice.txt` and `THIRD_PARTY_NOTICES.md`.
- **Theme-Aware 9-Step Interactive Tour (`AksharGuideScreen`, `AksharTour`, `GuideSpotlight`, `AksharKeyboardIllustration`, `ThemePreviewCard`):**
- Replaced the static guide list with a 9-step graphical tour drawn on an interactive keyboard illustration rendered in the user's active theme with spotlight callouts and font-scale-safe labels.
- Walks through the keyboard overview, Flag layout switcher, Bikram Sambat (BS) calendar & date converter, Wakyansa pre-formatted snippets, long-press Enter (`Shift+Enter`), Nepali themes, offline Nepali/Romanized/English emoji search, offline Preeti <-> Unicode converter, and Devanagari `▸|◂` ZWJ / `◂|▸` ZWNJ joiner key.
- *…and 13 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
