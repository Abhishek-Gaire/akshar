# Roadmap

This roadmap tracks the milestone-driven evolution of the entire **Akshar (अक्षर) Nepali Language Technology Ecosystem** - **Akshar Keyboard**, **Akshar Engine**, **Akshar Corpus**, **Akshar Lab & Website**, **Akshar Benchmark**, and **Akshar SDK**.

> [!IMPORTANT]
> **Milestone-Driven Honesty:** Timelines are ambitious targets, not rigid promises. Linguistic accuracy, Devanagari correctness, privacy, and licensing compliance are never sacrificed for dates. Experimental features are never marketed as production-ready, and benchmark scores are never fabricated.

---

## Status Vocabulary

Akshar uses six consistent status labels across this roadmap and [Development Progress](Development-Progress):

- **`Completed`** - Implemented, verified by automated checks, and landed on `main` (or published where explicitly noted).
- **`In development`** - Core implementation landed or actively underway; remaining QA, calibration, or integration items open.
- **`Experimental`** - Working early implementation available for testing, with known limitations and active iteration.
- **`Planned`** - Designed or scoped for an upcoming milestone; implementation not yet started.
- **`Blocked`** - Waiting on an explicit prerequisite or owner approval (e.g., domain selection, hosting approval, hardware test runs).
- **`Deprecated`** - Scheduled for retirement or replacement.

---

## Engineering Attention Allocation (Android-First, iOS-Last)

- **~40%** - Offline Romanized Nepali transliteration accuracy & phonetic intelligence
- **~25%** - Nepali dictionary, contextual prediction, and conservative autocorrection
- **~15%** - Android keyboard UI/UX, daily typing responsiveness, and advanced features
- **~10%** - Linguistic benchmarks, regression testing, and performance
- **~10%** - Akshar Corpus, Website, and Akshar Lab
- **0%** - Active iOS development *(deferred until Android v1.0 & ecosystem maturity + explicit owner authorization)*

---

## Non-Negotiable Release Quality Gates (Toward Android v1.0)

1. **Correct Traditional Bakaman typing** validated by experienced Nepali typists.
2. **Reliable Devanagari Unicode composition** passing conjunct, matra, Preeti-order `ि`, deletion, and multi-app editing tests.
3. **Accurate Nepali & Romanized suggestions** with conservative autocorrection verified by public benchmarks (zero aggressive replacement of valid Nepali words or proper nouns; Google Gboard used strictly as an external black-box comparator against human-verified Nepali ground truth).
4. **Responsive performance** on affordable Android devices (`< 16.6 ms` keypress frame processing, `< 30 ms` local suggestion latency).
5. **Verified privacy protections** (zero keystroke telemetry, sensitive-field/Incognito isolation, CI-verified zero `INTERNET` / `RECORD_AUDIO` in Strict Offline Edition).
6. **Genuine working features** (zero placeholder UI or simulated metrics).
7. **Complete license & attribution compliance** (Apache-2.0, preserved FlorisBoard notices, audited third-party & dataset provenance).

---

## Ecosystem Milestones

### Phase 0 - Project Foundation - `Completed`
- Cloned FlorisBoard (`2a44855c`), preserved full Git history, configured `origin` (`Rajsitaula/akshar`) and `upstream` (`florisboard/florisboard`).
- Established **Akshar (अक्षर)** branding, adaptive icon, coexistence ID (`org.akshar.keyboard` / `.debug`), `ui://akshar/` deep links, independent [`AI_POLICY.md`](https://github.com/Rajsitaula/akshar/blob/main/AI_POLICY.md), governance/architecture/security/licensing docs, ADRs `0001`–`0004`, GitHub Actions CI, and issue/PR templates.

### Phase 1 - Functional Android Alpha (`v0.1.0-alpha.1`) - `Completed` *(Physical-Device QA: `In development`)*
- Removed license-conflicting `han.sqlite3` (7.43 MB) and configured `offline` / `full` Gradle product flavors.
- Built shared KMP `:core:nepali-linguistics` (`DevanagariScript`, `DevanagariUnicodeComposer`, `DevanagariDeletionEngine`, `BakamanKeyMapper`, provisional starter `NepaliCoreLexicon`, `RomanizedNepaliTransliterator`, `NepaliWordPredictor`).
- Shipped Traditional Bakaman (`nepali_bakaman` + `nepali_bakaman_preeti`), Romanized Nepali, Direct Nepali Alphabet, English QWERTY, Nepali numerals/symbols, 4 Akshar Snygg v2 themes, and complete Nepali UI localization (`values-ne`).
- Published GitHub Pre-Release [`v0.1.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.1.0-alpha.1) with APKs & `SHA256SUMS.txt`.
- *Ongoing:* Broad physical-device QA matrix across Android OEMs and target apps (`In development`).

### Phase 2 - Akshar Engine, Open Dictionaries & Language Intelligence - `In development` *(Core Implemented; Corpus Calibration Ongoing)*
- `Completed`: Reproducible dictionary pipeline (`tools/dict-pipeline/`) generating 50,000-word Nepali (MPP `ne_NP`, LGPL-2.1) and 58,000-word English (SCOWL `en_US`, Permissive) dictionaries (replacing unattributed upstream `data.json`), with `--extra-nepali`/`--extra-bigrams`/`--blocklist` hooks.
- `Completed`: Upgraded `:core:nepali-linguistics` with `AksharDictionaryLoader`, binary-search sorted prefix indices, `UserLexiconOverlay`, `EnglishWordEngine`, conservative `NepaliAutocorrectEngine`, `BikramSambatCalendar`, `PreetiUnicodeConverter`, `NepaliSnippets`, and `XCFramework("NepaliLinguisticsKit")` (104 tests verified on Linux JVM + `macos-latest` iOS).
- `Completed`: Wired `AksharLinguisticsStore`, Room/System personal dictionary bridge (excluded from cloud backup), 1-tap Backspace undo, real autocorrect toggle, and Flag Language Switch + Spacebar long-press picker UX.
- `In development`: Incorporate future owner-provided and community-verified Nepali frequency, Romanized, and bigram datasets via [Akshar Corpus](Akshar-Corpus) & [Akshar Lab](Akshar-Lab) to replace provisional imported frequency weights.

### Phase 3 - Productivity, Privacy Hardening & Nepali Utilities - `In development` *(Core Implemented; Swipe Typing Remaining)*
- `Completed`: Hardened Clipboard Manager & `NlpManager` (Incognito, `IME_FLAG_NO_PERSONALIZED_LEARNING`, password/PIN, `EXTRA_IS_SENSITIVE` API 26–36); hardened `ZipUtils` (Zip-Slip & streamed Zip-Bombs); gated `Devtools` routes/deep links/overlays behind `BuildConfig.DEBUG`.
- `Completed`: Flavor-isolated Voice Typing (`full` flavor only; strict-offline notice + system voice handoff in `offline`; blocked in password fields).
- `Completed`: Devanagari akshara-safe Text Editing Panel and Nepali Utilities Panel (BS date picker, snippets, `१२३↔123` converter, clean-room Preeti ↔ Unicode converter).
- `Experimental`: 100% offline pure-Kotlin multi-stroke Handwriting Recognition canvas (`StrokeTemplateHandwritingRecognizer`).
- `Planned`: Re-enable and tune Gesture / Swipe Typing for English and Romanized Nepali (without interfering with Bakaman taps).

### Ecosystem Infrastructure - Corpus, Lab/Website, Benchmark & SDK - `In development` *(Foundations Implemented)*
- `Completed`: [Akshar Corpus](Akshar-Corpus) (8 JSON Schemas, 4-tier provenance, multi-format CLI, 19 tests), [Akshar Benchmark](Akshar-Benchmark) (`0.1.0-seed` 215 items, leakage checker, evaluator, 17 tests), [Akshar SDK](Akshar-SDK) & `ios/` Swift bridge scaffold.
- `Completed` (Code/CI) / `Blocked` (Public Hosting): [Akshar Lab & Website](Akshar-Lab) (`website/` 21 routes + PostgreSQL + Docker passing CI; public deployment awaits owner domain selection & hosting approval).
- `Planned`: Wire JVM CLI benchmark runner executing `:core:nepali-linguistics` directly against `benchmarks/datasets/` in CI to publish baseline measured engine metrics.

### Phase 4 - Modern Expressive Features - `Planned`
- Nepali Emoji Search via Unicode CLDR v48 `annotations/ne.xml`.
- Original openly licensed Nepali cultural sticker packs, custom sticker creator, and offline Devanagari text-to-sticker generator (SIL OFL-1.1 fonts).
- Stylish English Unicode text converter (with accessibility warnings and Devanagari guard).
- Pluggable opt-in Translation panel (on-device IndicTrans2 MIT / OPUS-MT CC-BY or user API key) and ad-free replaceable GIF provider interface (`full` flavor only).

### Phase 5 - Polish, Accessibility & Android Stable v1.0 - `Planned`
- Animated reaction stickers, foldable/tablet/split-keyboard polish, full Nepali + English TalkBack accessibility audit, and low-end device profiling (`:benchmark` upgraded to `compileSdk = 36`).
- Physical-device comparative benchmark runs against Google Gboard (offline and online reported separately) with published reproducible reports.
- Public Android Beta, security/privacy/license audits, SBOM, Google Play, GitHub Release, and F-Droid Strict Offline submission → **Android v1.0**.

### Phases 6–8 - Native iOS App & iOS Stable v1.0 - `Deferred` *(Android-First Priority)*
- Active iOS development is **Deferred** until Android reaches stable v1.0, offline Romanized Nepali and predictions are mature, Akshar Corpus/Lab/Website are operational, and the project owner explicitly authorizes starting iOS. Existing `ios/` scaffolds and KMP compatibility in `:core:nepali-linguistics` remain preserved; Milestones 7–8 remain open without committed dates.
- Native Swift `UIInputViewController` keyboard extension + SwiftUI companion app over `NepaliLinguisticsKit.xcframework` (zero Full Access required for offline typing, `<= 15–20 MB` steady-state RSS inside Jetsam ceiling).
- TestFlight beta, App Store Review Guideline 4.4.1 compliance audit, and **iOS v1.0** sharing Akshar Corpus packages and cross-platform regression tests.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Development Progress](Development-Progress) · [Releases](Releases) · [Changelog](Changelog) · [Contributing](Contributing)
- **Repository & Tracking:** [GitHub Project Board](https://github.com/users/Rajsitaula/projects/1) · [GitHub Milestones](https://github.com/Rajsitaula/akshar/milestones) · [`docs/PROJECT_MANAGEMENT.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/PROJECT_MANAGEMENT.md) · [`ROADMAP.md`](https://github.com/Rajsitaula/akshar/blob/main/ROADMAP.md) · [`docs/BACKLOG.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/BACKLOG.md)
