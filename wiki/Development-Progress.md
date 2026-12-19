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
| **App Version & Editions** | `0.4.0-alpha.1` (`offline` Strict Offline + `full` Full Edition, `minSdk` `26`) | [`gradle.properties`](https://github.com/Rajsitaula/akshar/blob/main/gradle.properties) |
| **Default Keyboard Modes** | 6 default subtypes (` - `, ` - `, ` - `, ` - `, ` - `, ` - `) | [`AksharDefaultSubtypes.kt`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/kotlin/dev/patrickgold/florisboard/ime/core/AksharDefaultSubtypes.kt) |
| **Shared KMP Engine** | 21 public APIs (`JVM` + `NepaliLinguisticsKit` Apple XCFramework) | [`core/nepali-linguistics/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/build.gradle.kts) |
| **Bundled Dictionaries** | 50,000 Nepali (imported MPP, LGPL-2.1) + 58,000 English (SCOWL) - provisional frequencies | [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json) |
| **Corpus Human-Verified Nepali Words** | 0 / 100,000 target (imported: 50,000) | [`corpus/manifests/catalog.json`](https://github.com/Rajsitaula/akshar/blob/main/corpus/manifests/catalog.json) |
| **Benchmark Seed Dataset** | 215 / 5,000 target (`seed-v1`, provisional awaiting linguist review) | [`benchmarks/datasets/MANIFEST.json`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/datasets/MANIFEST.json) |
| **Automated Tests** | 40 test files (363 test cases) | [`Akshar CI`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/android.yml) |
| **Last Completed `Akshar CI` (`main`)** | [`success`](https://github.com/Rajsitaula/akshar/actions/runs/50492697360) at `0ec8ddf5` (2026-12-19) | [`Akshar CI`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/android.yml) |
| **Tracked Open Issues** | 38 open (7 `release-blocker`, 2 `good first issue`, 3 `help wanted`) | [GitHub Issues](https://github.com/Rajsitaula/akshar/issues) |

### GitHub Milestones Snapshot

| Milestone | State | Open | Closed | Tracked Progress |
| :--- | :--- | ---: | ---: | ---: |
| [Milestone 1 - Android Alpha Foundation (v0.1.0)](https://github.com/Rajsitaula/akshar/milestone/1) | `open` | 1 | 0 | 0% |
| [Milestone 2 - Language Intelligence & Dictionaries (v0.2.0)](https://github.com/Rajsitaula/akshar/milestone/2) | `open` | 5 | 0 | 0% |
| [Milestone 3 - Android Expressive & Keyboard Experience (v0.3.0)](https://github.com/Rajsitaula/akshar/milestone/3) | `open` | 9 | 0 | 0% |
| [Milestone 4 - Community Ecosystem: Corpus, Lab & Website](https://github.com/Rajsitaula/akshar/milestone/4) | `open` | 4 | 0 | 0% |
| [Milestone 5 - Akshar Benchmark & Comparative Quality](https://github.com/Rajsitaula/akshar/milestone/5) | `open` | 5 | 0 | 0% |
| [Milestone 6 - Android Public Beta & Release Operations (v0.5.0)](https://github.com/Rajsitaula/akshar/milestone/6) | `open` | 5 | 0 | 0% |
| [Milestone 7 - Native iOS Alpha (v0.6.0)](https://github.com/Rajsitaula/akshar/milestone/7) | `open` | 3 | 0 | 0% |
| [Milestone 8 - Native iOS Public Beta (v0.8.0)](https://github.com/Rajsitaula/akshar/milestone/8) | `open` | 1 | 0 | 0% |
| [Milestone 9 - Akshar SDK v1.0 Distribution](https://github.com/Rajsitaula/akshar/milestone/9) | `open` | 1 | 0 | 0% |
| [Milestone 10 - Akshar 1.0 Release](https://github.com/Rajsitaula/akshar/milestone/10) | `open` | 4 | 0 | 0% |

*Note: Milestone issue completion percentages reflect tracked GitHub issue completion, not overall product quality or release readiness.*
<!-- AKSHAR:GENERATED:END id="development-progress-snapshot" -->

---

## Ecosystem Pillar Status Breakdown

*(Human-maintained qualitative engineering breakdown; preserved across automatic Wiki synchronizations.)*

| Ecosystem Pillar / Component | Status | Verified State on `main` | Remaining Gaps / Next Gates |
| :--- | :--- | :--- | :--- |
| **Akshar Keyboard - Android Core (`app/`)** | `In development` | Android Alpha (`v0.1.0-alpha.1`, `v0.2.0-alpha.1`, `v0.3.0-alpha.1` published); Bakaman + Preeti shift variant, Romanized, Direct Alphabet, English QWERTY, Flag Language Switch, consistent multi-layout keyboard height, Settings Height/Width/Layout Mode controls synced with `ImeWindowConfig`, English & Romanized swipe typing, offline CLDR v48 Nepali emoji search, 1-tap Smartbar Undo chip, stylish text & offline phrase translation, personal dictionary bridge, Nepali Utilities, Text Editing Panel, flavor-isolated Voice Typing (`full`), clipboard/ZipUtils/Devtools/backup hardening; CI builds `offlineDebug` & `fullDebug` with zero `INTERNET`/`RECORD_AUDIO` verified in `offline` | Broad physical-device QA matrix (OEMs, WebView, WhatsApp/Messenger/banking apps), original Nepali sticker packs, full TalkBack audit, release signing |
| **Akshar Keyboard - Offline Handwriting** | `Experimental` | Pure-Kotlin `$P`-style multi-stroke Devanagari & English canvas recognizer (`StrokeTemplateHandwritingRecognizer` + unit tests) | Accuracy tuning on complex Devanagari strokes & physical-device ergonomics |
| **Akshar Keyboard - iOS (`ios/`)** | `Deferred` | Shared KMP `NepaliLinguisticsKit` compatibility preserved (`iosArm64` + `iosSimulatorArm64Test`) alongside existing Swift bridge scaffolds (`AksharLinguisticsBridge.swift`, `AksharKeyboardViewModel.swift`); active iOS development deferred under Android-first policy | Deferred until Android v1.0, mature offline Romanized/prediction accuracy, operational Corpus/Lab/Website, and explicit project-owner authorization (Milestones 7-8 remain open without dates) |
| **Akshar Engine (`core/nepali-linguistics/`)** | `In development` | Wave 1 engine (`x -> छ` / `क्ष` dual-path, `NepaliMorphologyEngine` vibhakti & verb participles, 171 trigrams, 239 bigrams, local bigram learning, virama/nasal/conjunct autocorrect); all unit tests passing on Linux JVM & macOS iOS Simulator; zero `java.*` imports in `commonMain` | Ongoing Romanized & next-word Top-1 refinement once human-verified corpus & frequency calibration arrive; planned `.akd` binary `mmap` trie for faster cold-start (<1s) |
| **Akshar Corpus & Dictionaries (`corpus/`, `tools/`)** | `In development` | 10 JSON Schemas (including morphology & contextual n-grams), 4 trust tiers, 7 manifests, `import-variants` & `compile-bundle` CLI; imported 50k MPP `ne_NP` (LGPL-2.1) & 58k SCOWL `en_US` (Permissive) replacing unattributed `data.json` | **Provisional data notice:** starter lexicon is provisional/generated; 50k MPP & 58k SCOWL frequencies are provisional; 0 human-verified community words/pairs/sentences ingested yet; awaiting future owner-supplied & community-verified datasets |
| **Akshar Lab & Website (`website/`)** | `Blocked` *(Code: `Completed`, Hosting: `Blocked`)* | Bilingual SvelteKit 2 + Svelte 5 + TypeScript + PostgreSQL + Docker app with 21 page routes, 9 API endpoints, Turnstile, rate limiter, PII filter, moderation state machine, `/admin`, upgraded `/playground` + 1-click error reporting, passing CI (`check`/`test`/`build`) | Public production deployment awaits project owner domain selection and hosting infrastructure approval |
| **Akshar Benchmark (`benchmarks/`)** | `In development` | JVM CLI runner (`:core:nepali-linguistics:runBenchmark`) wired into CI with 9 automated non-regression gates and published Wave 1 comparison report ([`wave1-vs-v0.2.0-baseline.md`](https://github.com/Rajsitaula/akshar/blob/main/benchmarks/reports/wave1-vs-v0.2.0-baseline.md)) on **215 curated seed items** (`0.1.0-seed`, CC0-1.0, `provisional_seed_awaiting_linguist_review`), leakage checker, CER/WER/Top-1/Top-3/Top-5/FAR evaluator | Linguist review & expansion from 215 seed items toward 5,000 target; physical-device Akshar Offline vs. Google Gboard (Offline/Online separate) runs (`NOT_MEASURED` today) |
| **Akshar SDK (`sdk/`)** | `In development` | `README.md`, `API_STABILITY.md`, `LICENSING.md`, Kotlin/JVM & Swift integration examples, static `NepaliLinguisticsKit.xcframework` | `0.x` API stabilization; Kotlin Binary Compatibility Validator; Maven Central / Swift Package publishing (`1.0` target) |
| **Android Macrobenchmark (`:benchmark`)** | `Blocked` | Commented out in `settings.gradle.kts`; currently targets `compileSdk = 34` / Java 8 | Upgrade to `compileSdk = 36` / AGP `9.0.0` / JVM 11 and execute on physical Android hardware |

---

## Key Epistemic Disclosures

1. **Dictionaries & Lexicon Provenance:**
   - No personal Nepali dictionary has been supplied by the project owner yet.
   - The built-in ~1,575-word starter lexicon (`akshar-starter-lexicon-v1`) is **provisional / generated** (`generated` tier).
   - The bundled 50,000-word Nepali (`mpp-ne-np-v1`, LGPL-2.1-only) and 58,000-word English (`scowl-en-us-v1`, SCOWL Permissive) dictionaries are **imported** third-party datasets carrying `"provisional_frequencies": true` until calibrated with open/verified corpora.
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
