# Development Progress

This page provides an honest, auditable engineering snapshot of **Akshar (अक्षर)** across all six ecosystem pillars.

> [!IMPORTANT]
> **Truthfulness & Maturity Statement:**
> Akshar is in **active Alpha development** and is **NOT yet production-ready**. Passing unit tests across Kotlin, Python, and TypeScript validates implemented code paths, but does **not** constitute production readiness: broad physical-device OEM/app QA, corpus frequency calibration with human-verified Nepali data, physical-device latency/memory benchmarks against Google Gboard, public website deployment, and native iOS UI remain incomplete or planned.

---

## Status Vocabulary

- **`Completed`** - Implemented, verified in automated CI, and merged on `main`.
- **`In development`** - Core code landed or actively being built; calibration, QA, or integration work remains.
- **`Experimental`** - Early working feature shipped for testing with known limitations.
- **`Planned`** - Scoped on the [Roadmap](Roadmap); implementation not yet started.
- **`Blocked`** - Waiting on explicit owner approval, external infrastructure, or physical hardware measurements.
- **`Deprecated`** - Scheduled for removal or replacement.

---

## Live Verified Metrics & Milestones Snapshot

<!-- AKSHAR:GENERATED:START id="development-progress-snapshot" -->
| Area | Current Verified State | Source |
| :--- | :--- | :--- |
| **App Version & Editions** | `0.8.0-alpha.1` (`offline` Strict Offline + `full` Full Edition, `minSdk` `26`) | [`gradle.properties`](https://github.com/Rajsitaula/akshar/blob/main/gradle.properties) |
| **Default Keyboard Modes** | 6 default subtypes (`nepali_bakaman`, `nepali_romanized`, `nepali_alphabet`, `qwerty`, `nepali_unicode_phonetic`, `nepali_bakaman_preeti`) | [`AksharDefaultSubtypes.kt`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/kotlin/dev/patrickgold/florisboard/ime/core/AksharDefaultSubtypes.kt) |
| **Shared KMP Engine** | 31 public APIs (`JVM` + `NepaliLinguisticsKit` Apple XCFramework) | [`core/nepali-linguistics/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/build.gradle.kts) |
| **Bundled Dictionaries** | 193,423 Nepali (50,000 MPP LGPL-2.1 base + extended headwords & word forms, Leipzig CC-BY-4.0 frequencies) + 58,000 English (SCOWL) | [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json) |
| **Corpus Human-Verified Nepali Words** | 0 / 100,000 target (imported: 50,000) | [`corpus/manifests/catalog.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/catalog.json) |
| **Benchmark Seed Dataset** | 215 / 5,000 target (`seed-v1`, provisional awaiting linguist review) | [`benchmarks/datasets/MANIFEST.json`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/MANIFEST.json) |
| **Automated Tests** | 73 test files (626 test cases) | [`Akshar CI`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/android.yml) |
<!-- AKSHAR:GENERATED:END id="development-progress-snapshot" -->

---

## Ecosystem Pillar Status Breakdown

*(Human-maintained qualitative engineering breakdown; preserved across automatic Wiki synchronizations.)*

| Ecosystem Pillar / Component | Status | Verified State on `main` | Remaining Gaps / Next Gates |
| :--- | :--- | :--- | :--- |
| **Akshar Keyboard - Android Core (`app/`)** | `In development` | Permanently signed Android Alpha (`v0.8.0-alpha.1`, `org.projectakshar.keyboard`, Google Play Closed Testing + self-hosted F-Droid repo); 5 Nepali layouts + English QWERTY, BS month calendar (keyboard + in-app, Saturday and Sunday in red) + home screen date widget, physical keyboard Nepali mapping, 1-step onboarding wizard + live `EN \| ने` toggle, 9-step graphical Quick Guide tour, 10 built-in Nepali themes (6 art + 4 classic), larger 7-8/row emoji grid, animated 24 Nepali character + 116 artistic Devanagari text stickers (auto GIF/PNG delivery), 1-tap Smartbar selection actions, English & Romanized swipe typing, offline CLDR v48 emoji search, 1-tap Undo, stylish text, offline phrase translation, Nepali Utilities, Text Editing, flavor-isolated Voice Typing (`full`, `RECORD_AUDIO` only), clipboard/ZipUtils/Devtools/backup hardening; CI verifies zero `INTERNET`/`RECORD_AUDIO` in `offline` | Broad physical-device QA matrix (OEMs, WebView, WhatsApp/Messenger/banking apps), full TalkBack accessibility audit, Official F-Droid.org main repo submission |
| **Akshar Keyboard - Offline Handwriting** | `Experimental` | Pure-Kotlin `$P`-style multi-stroke Devanagari & English canvas recognizer (`StrokeTemplateHandwritingRecognizer` + unit tests) | Accuracy tuning on complex Devanagari strokes & physical-device ergonomics |
| **Akshar Keyboard - iOS (`ios/`)** | `Early Prototype` | SwiftUI companion app + UIKit keyboard extension (Bakaman, Romanized, Direct Alphabet, English) over the shared KMP `NepaliLinguisticsKit`; CI builds the KMP framework, runs its iOS tests and builds the app for the iOS Simulator | Not yet tested on physical iPhones or released; no planned maintainer time until Android v1.0 (Milestones 7-8 remain open without dates) |
| **Akshar Engine (`core/nepali-linguistics/`)** | `In development` | Compact `AKD1` v1 binary lexicon (`193,423` Nepali words + `8,324` MWE/bigram heads calibrated with Leipzig `CC-BY-4.0` frequencies), active Architecture A Romanized Nepali transliteration (`x -> छ` / `क्ष`, `NepaliMorphologyEngine`, virama/nasal/conjunct autocorrect), experimental opt-in Architecture D hybrid controller (zero bundled neural weights); all unit tests passing on Linux JVM & macOS iOS Simulator; zero `java.*` imports in `commonMain` | Ongoing Romanized & next-word Top-1 refinement with community-verified corpus data and physical-device Android Studio profiling of experimental neural fallback |
| **Akshar Corpus & Dictionaries (`corpus/`, `tools/`)** | `In development` | 10 JSON Schemas (including morphology & contextual n-grams), 4 trust tiers, 7 manifests, `import-variants` & `compile-bundle` CLI; imported 50k MPP `ne_NP` (LGPL-2.1) & 58k SCOWL `en_US` (Permissive) replacing unattributed `data.json` | **Provisional data notice:** starter lexicon is provisional/generated; 50k MPP & 58k SCOWL frequencies are provisional; 0 human-verified community words/pairs/sentences ingested yet; awaiting future owner-supplied & community-verified datasets |
| **Akshar Lab & Website (`website/`)** | `Blocked` *(Code: `Completed`, Hosting: `Blocked`)* | Bilingual SvelteKit 2 + Svelte 5 + TypeScript + PostgreSQL + Docker app with 21 page routes, 9 API endpoints, Turnstile, rate limiter, PII filter, moderation state machine, `/admin`, upgraded `/playground` + 1-click error reporting, passing CI (`check`/`test`/`build`) | Public production deployment awaits project owner domain selection and hosting infrastructure approval |
| **Akshar Benchmark (`benchmarks/`)** | `In development` | JVM CLI runner (`:core:nepali-linguistics:runBenchmark`) wired into CI with 9 automated non-regression gates and published Wave 1 comparison report ([`wave1-vs-v0.2.0-baseline.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/wave1-vs-v0.2.0-baseline.md)) on **215 curated seed items** (`0.1.0-seed`, CC0-1.0, `provisional_seed_awaiting_linguist_review`), leakage checker, CER/WER/Top-1/Top-3/Top-5/FAR evaluator | Linguist review & expansion from 215 seed items toward 5,000 target; physical-device Akshar Offline vs. Google Gboard (Offline/Online separate) runs (`NOT_MEASURED` today) |
| **Akshar SDK (`sdk/`)** | `In development` | `README.md`, `API_STABILITY.md`, `LICENSING.md`, Kotlin/JVM & Swift integration examples, static `NepaliLinguisticsKit.xcframework` | `0.x` API stabilization; Kotlin Binary Compatibility Validator; Maven Central / Swift Package publishing (`1.0` target) |
| **Android Macrobenchmark (`:benchmark`)** | `Blocked` | Commented out in `settings.gradle.kts`; currently targets `compileSdk = 34` / Java 8 | Upgrade to `compileSdk = 36` / AGP `9.0.0` / JVM 11 and execute on physical Android hardware |

---

## Key Epistemic Disclosures

1. **Dictionaries & Lexicon Provenance:**
   - The compiled offline `akshar_ne_v1.akd` (`193,423` words + `8,324` MWE/bigram heads) combines the 50,000-word Madan Puraskar Pustakalaya `ne_NP` base (`LGPL-2.1-only`), normalized word-only vocabulary (`113,403` headwords + `14` compounds + `9,966` MWEs integrated `2026-12-19`, plus `61,010` inflected single word forms appearing in definition text integrated `2026-12-22`; word forms only, zero definitions) from `bikashpadhikari/nepali-brihat-sabdakosh-json` (underlying: Nepal Academy's *Nepali Brihat Sabdakosh* from a third-party Android app; MIT covers code only, dictionary data license unknown, no redistribution permission obtained, excluded from official F-Droid pure-FOSS builds), and independent empirical frequencies + 12,000 bigrams from University of Leipzig (`nep_news_2020_100K`, `CC-BY-4.0`).
   - The built-in starter fallback lexicon (`akshar-starter-lexicon-v1`) is **provisional / generated** (`generated` tier).
   - The bundled 58,000-word English (`scowl-en-us-v1`, SCOWL Permissive) dictionary provides bilingual English completions and code-switching.
2. **Benchmarks & Google Gboard Comparisons:**
   - Zero physical-device Akshar vs. Gboard accuracy, latency, memory, or battery numbers have been measured yet. Every unmeasured metric stays strictly `NOT_MEASURED`.
3. **Website & Akshar Lab Hosting:**
   - `website/` is fully implemented and verified in CI, but is **not yet deployed** on a live public domain.
4. **GitHub Wiki & Project Tracking Status:**
   - All 41 canonical bilingual Wiki pages (`_Sidebar.md` and `_Footer.md` included) synchronize automatically from `wiki/` via [`.github/workflows/wiki-sync.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/wiki-sync.yml) using GitHub Actions `GITHUB_TOKEN`.
   - Repository labels (49), milestones (`Milestone 1` through `Milestone 10`), parent Epics (7), linked Sub-Issues (31), and the public GitHub Project v2 **[Akshar - Development & Ecosystem](https://github.com/users/Rajsitaula/projects/1)** are live on `Rajsitaula/akshar` with automatic lifecycle synchronization ([`.github/workflows/project-sync.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/project-sync.yml)) and daily non-destructive reconciliation ([`.github/workflows/project-reconcile.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/project-reconcile.yml)). See [`docs/PROJECT_MANAGEMENT.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/PROJECT_MANAGEMENT.md).

---

## Related Wiki Pages & Source Links

- **Wiki:** [Roadmap](Roadmap) · [Releases](Releases) · [Changelog](Changelog) · [Testing](Testing) · [Akshar Benchmark](Akshar-Benchmark)
- **Repository & Tracking:** [GitHub Project Board](https://github.com/users/Rajsitaula/projects/1) · [GitHub Milestones](https://github.com/Rajsitaula/akshar/milestones) · [`docs/PROJECT_MANAGEMENT.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/PROJECT_MANAGEMENT.md) · [`README.md`](https://github.com/Rajsitaula/akshar/blob/main/README.md) · [`ROADMAP.md`](https://github.com/Rajsitaula/akshar/blob/main/ROADMAP.md) · [`corpus/manifests/catalog.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/catalog.json) · [`benchmarks/datasets/MANIFEST.json`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/MANIFEST.json)
