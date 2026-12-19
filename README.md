<p align="center">
  <img src=".github/akshar-logo.svg" alt="Akshar (अक्षर) Logo" width="96" height="96">
</p>

<h1 align="center">Akshar (अक्षर) - Nepali Language Technology Ecosystem</h1>

<p align="center">
  <strong>Your language. Your keyboard. Your privacy.</strong><br>
  An independent, community-driven, free, open-source, advertisement-free, and privacy-first <strong>Nepali language technology ecosystem</strong> - anchored by the flagship Akshar Keyboard.
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License: Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20%7C%20iOS%20(KMP%20Core)-3DDC84.svg" alt="Platform: Android 8.0+ | iOS (KMP Core)">
  <img src="https://img.shields.io/badge/Stack-Kotlin%20Multiplatform%20%7C%20SvelteKit%20%7C%20Python-7F52FF.svg" alt="Stack: Kotlin Multiplatform | SvelteKit | Python">
  <a href="https://github.com/Rajsitaula/akshar/actions/workflows/android.yml"><img src="https://github.com/Rajsitaula/akshar/actions/workflows/android.yml/badge.svg" alt="Akshar CI"></a>
  <a href="https://github.com/Rajsitaula/akshar/releases/tag/v0.3.0-alpha.1"><img src="https://img.shields.io/badge/Pre--Release-v0.3.0--alpha.1-orange.svg" alt="Pre-Release: v0.3.0-alpha.1"></a>
  <a href="https://github.com/Rajsitaula/akshar/wiki"><img src="https://img.shields.io/badge/Docs-Akshar%20Wiki%20(EN%20%2B%20%E0%A4%A8%E0%A5%87%E0%A4%AA%E0%A4%BE%E0%A4%B2%E0%A5%80)-0969DA.svg" alt="Akshar Wiki"></a>
</p>

<p align="center">
  <a href="https://github.com/Rajsitaula/akshar/wiki"><strong>Akshar Wiki (English & नेपाली)</strong></a> &middot;
  <a href="https://github.com/Rajsitaula/akshar/releases/tag/v0.3.0-alpha.1"><strong>Latest Alpha Release</strong></a> &middot;
  <a href="https://github.com/users/Rajsitaula/projects/1"><strong>Project Board</strong></a> &middot;
  <a href="https://github.com/Rajsitaula/akshar/milestones"><strong>Milestones</strong></a> &middot;
  <a href="https://github.com/Rajsitaula/akshar/discussions"><strong>Discussions</strong></a>
</p>

> [!TIP]
> ### Download Android Alpha (`v0.3.0-alpha.1` Pre-Release)
> Install Akshar directly on Android 8.0+ (`org.akshar.keyboard.debug` - installs cleanly side-by-side with FlorisBoard and Gboard):
> - **[Download Strict Offline Edition APK (`akshar-v0.3.0-alpha.1-offline-debug.apk`)](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-offline-debug.apk)** *(Recommended - zero `INTERNET` and zero `RECORD_AUDIO` permissions)*
> - **[Download Full Edition APK (`akshar-v0.3.0-alpha.1-full-debug.apk`)](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-full-debug.apk)** *(Adds optional in-IME Voice Typing)*
> - **[View Release Notes, Benchmarks, Known Limitations & SHA-256 Checksums (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/releases/tag/v0.3.0-alpha.1)** | **[All Releases](https://github.com/Rajsitaula/akshar/releases)** | **[Installation Guide (Wiki)](https://github.com/Rajsitaula/akshar/wiki/Installation)**

---

> [!NOTE]
> **Project status:** Akshar is in **active early development (Alpha)**. The `v0.3.0-alpha.1` pre-release APKs are live on GitHub Releases with Wave 1 offline Nepali language intelligence (dual-path `x -> छ` / `क्ष`, Nepali morphology & participle handling, 2-word trigram context, local bigram learning, 95% seed spelling correction at 0.00% false autocorrection, CI-enforced benchmarks), consistent multi-layout keyboard height, **Settings -> Keyboard -> Layout & Sizing** (independent Portrait/Landscape height & width sliders, live preview, layout mode, interactive Resize sync), English & Romanized swipe typing, 100% offline CLDR v48 Nepali emoji search, 1-tap Smartbar Undo chip, stylish text & offline phrase translation, and comprehensive Settings discoverability improvements. Active native iOS development is deferred until Android v1.0 maturity while shared KMP compatibility remains green in CI. Akshar is **not yet production-ready**.

## Table of Contents

- [About & Ecosystem Vision](#about--ecosystem-vision)
- [The Six Pillars of Akshar](#the-six-pillars-of-akshar)
- [Why Akshar?](#why-akshar)
- [Our Principles](#our-principles)
- [Why FlorisBoard?](#why-florisboard)
- [How the Ecosystem Works](#how-the-ecosystem-works)
- [Feature Availability](#feature-availability)
- [Supported Keyboard Layouts](#supported-keyboard-layouts)
- [Privacy & Ethical Data Collection](#privacy--ethical-data-collection)
- [Installation](#installation)
- [Building from Source](#building-from-source)
- [Project Architecture](#project-architecture)
- [Akshar Engine, Corpus & Benchmark](#akshar-engine-corpus--benchmark)
- [Accelerated Development Roadmap](#accelerated-development-roadmap)
- [AI-Assisted Development](#ai-assisted-development)
- [Contributing & Open Invitation](#contributing--open-invitation)
- [Reporting Bugs](#reporting-bugs)
- [Security](#security)
- [Upstream Acknowledgment](#upstream-acknowledgment)
- [License](#license)
- [Contributors](#contributors)
- [Acknowledgments](#acknowledgments)

---

## About & Ecosystem Vision

**Akshar (अक्षर)** is an independent, community-driven, open-source **Nepali language technology ecosystem** whose flagship consumer product is the **Akshar Keyboard**.

Our primary engineering quality benchmark is **Google Gboard** - not merely existing Nepali keyboards. We aim to deliver exceptional offline Romanized Nepali transliteration (handling natural everyday variations like `chha`/`cha`/`xa` → `छ`, `hunchha`/`huncha`/`hunxa` → `हुन्छ`, `janchhu`/`janchu`/`janxu` → `जान्छु`, `ramro`/`raamro` → `राम्रो`), faithful Traditional **Bakaman (बकमान)** typing, natural bilingual Nepali–English typing, and uncompromising privacy - completely free, open-source, and advertisement-free.

*(Akshar never copies proprietary code, assets, datasets, or suggestions from Gboard or any other closed-source product; Gboard is used strictly as an external functional and quality benchmark against human-verified Nepali ground truth.)*

---

## The Six Pillars of Akshar

All six components live cleanly inside this unified repository and share resources without unnecessary duplication:

| Component | Directory | Role |
| :--- | :--- | :--- |
| **Akshar Keyboard** | [`app/`](app/), [`ios/`](ios/), [`specs/`](specs/) | Flagship Android (8.0+) keyboard derived from FlorisBoard + planned native Swift/SwiftUI iOS keyboard extension & companion app |
| **Akshar Engine** | [`core/nepali-linguistics/`](core/nepali-linguistics/) | Shared offline Kotlin Multiplatform Nepali & bilingual language intelligence (JVM/Android + Apple `NepaliLinguisticsKit.xcframework`) |
| **Akshar Corpus** | [`corpus/`](corpus/), [`tools/corpus/`](tools/corpus/), [`tools/dict-pipeline/`](tools/dict-pipeline/) | Open, versioned, provenance-separated Nepali linguistic datasets, JSON schemas, and reproducible multi-format import/validation/export pipelines |
| **Akshar Lab & Website** | [`website/`](website/) | Bilingual Nepali/English SvelteKit + TypeScript + PostgreSQL community platform for submitting/verifying Romanized pairs, dictionary words, sentences, interactive transliteration playground, and moderated corpus exports |
| **Akshar Benchmark** | [`benchmarks/`](benchmarks/) | Reproducible public accuracy & performance benchmark harness (Top-1/Top-3, CER, WER, False Autocorrection Rate, English preservation, latency) with leakage detection |
| **Akshar SDK** | [`sdk/`](sdk/) | Reusable Kotlin Multiplatform & Swift interfaces, API stability guarantees, licensing playbooks, and examples for third-party developers |

---

## Why Akshar?

- **Traditional Nepali typing deserves first-class support.** Millions of experienced Nepali typists rely on **Bakaman (बकमान)** and Preeti-style muscle memory, yet modern keyboards frequently omit Bakaman or break Devanagari conjuncts and backspace behavior.
- **Everyday Romanized Nepali has no single spelling standard.** Nepali speakers naturally type `chha`, `cha`, or `xa`; `hunchha`, `huncha`, or `hunxa`; and switch fluidly into English (`aaja office jaana ali dhila hunchha`). Offline transliteration must handle these variations intelligently without mangling English words, URLs, or emails.
- **Modern productivity should not cost your privacy.** Clipboard management, text editing, voice input, handwriting, Bikram Sambat calendar tools, and emoji search should work without ad-tech SDKs, forced accounts, or keystroke telemetry.
- **Open Nepali language infrastructure benefits everyone.** Open corpora, transparent benchmarks, and a reusable KMP linguistic engine let linguists, teachers, writers, and developers improve Nepali technology together.

---

## Our Principles

Akshar is governed by permanent commitments in [GOVERNANCE.md](GOVERNANCE.md):

- **Free forever** - no subscriptions, paywalls, or paid feature tiers.
- **Zero advertisements** - no ad SDKs, sponsored suggestions, promotional notifications, or ad-injected feeds.
- **No mandatory accounts** - install and type immediately.
- **No keystroke tracking** - zero analytics SDKs and zero background telemetry.
- **Offline-first** - core typing, transliteration, predictions, autocorrection, personal dictionary, handwriting, and Nepali utilities operate 100% offline.
- **Strict Offline vs. Full Editions** - single codebase with `offline` (CI-verified zero `INTERNET`, zero `RECORD_AUDIO`) and `full` (optional opt-in connected features) Android flavors ([ADR-0004](docs/adr/0004-distribution-variants-offline-vs-full.md)).

---

## Why FlorisBoard?

Akshar builds its Android IME shell upon [FlorisBoard](https://github.com/florisboard/florisboard) (baseline commit [`2a44855c`](docs/UPSTREAM.md)) to reuse a mature, Apache-2.0, Kotlin/Jetpack Compose Android `InputMethodService`, data-driven `Snygg v2` theme engine, floating/one-handed/resizable window modes, CLDR v48 emoji palette, and Room clipboard infrastructure - while concentrating Akshar's engineering on **Akshar Engine, Nepali layouts, Devanagari Unicode composition, verified open dictionaries, productivity utilities, iOS KMP sharing, and the wider Nepali language ecosystem**.

---

## How the Ecosystem Works

```mermaid
flowchart TD
    Lab["Akshar Lab (Community Contributions + Verification)"] -->|"Human-Verified Only"| Corpus["Akshar Corpus (Versioned Datasets + SHA-256)"]
    Corpus -->|"Offline Package Compilation"| Engine["Akshar Engine (:core:nepali-linguistics - 100% Offline)"]
    Engine --> Android["Akshar Keyboard - Android (Strict Offline & Full)"]
    Engine --> iOS["Akshar Keyboard - iOS (NepaliLinguisticsKit XCFramework)"]
    Engine --> SDK["Akshar SDK (Third-Party Apps)"]
    Engine --> Bench["Akshar Benchmark (Reproducible Accuracy & Latency Gates)"]
```

---

## Feature Availability

Statuses reflect the **verified state of this repository on `main` today**:

| Feature | Android Status (`main`) | iOS Status | Offline? | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Traditional Nepali Bakaman (बकमान)** | Available *(Alpha - needs device QA)* | Planned *(KMP mapper ready)* | 100% Offline | 4-row MPP/LTK layout + Preeti half-consonant shift variant + 47-key mapper + popups |
| **Nepali - Unicode Phonetic (`ट ◌ौ ◌े र त य`)** | Available *(on `main` - Community requested)* | Planned *(KMP composer ready)* | 100% Offline | 30-key (11-11-8) direct MPP phonetic Unicode layout with visual-only dotted circles, Settings visual preview & logical Unicode order |
| **Romanized Nepali Transliteration** | Available *(Alpha - `AKD1` v1 binary lexicon + 58k English)* | Planned *(KMP engine ready)* | 100% Offline | Hybrid phonetic lattice + compact `AKD1` v1 binary lexicon (9.4 MB heap, 2.7x faster cold-start) + typo recovery & code-switching |
| **Direct Nepali Alphabet (वर्णमाला)** | Available *(Alpha)* | Planned | 100% Offline | Beginner-friendly Devanagari vowel/consonant layout with Danda & popups |
| **English QWERTY & Bilingual Typing** | Available *(Alpha - 58k SCOWL engine)* | Planned *(KMP engine ready)* | 100% Offline | Prefix completions, bigram next-word predictions, conservative autocorrection |
| **Flag Language Switch & Spacebar UX** | Available *(on `main`)* | Planned | 100% Offline | Flag switch key (`🇳🇵`, `🇺🇸→🇳🇵`, `🇳🇵य`, `🇳🇵अ`, `🇺🇸`) cycles Akshar layouts (long-press opens Akshar picker); long-press Spacebar opens Android system keyboard picker |
| **Devanagari Unicode Composition** | Available *(unit-tested)* | Verified in KMP core | 100% Offline | Per-step matra/virama backspace preserving atomic emoji, NFC, layout-scoped Preeti `ि` reorder, akshara navigation |
| **Conservative Autocorrection & 1-Tap Undo** | Available *(on `main`)* | Verified in KMP core | 100% Offline | O(1) Devanagari phonetic-skeleton index (`1.55 ms` p50), 0.00% FAR, 1-tap Backspace undo + clearable local learned history |
| **Personal Dictionary & Text Expansion** | Available *(wired & hardened on `main`)* | Verified in KMP core | 100% Offline | Room DB + Android UserDictionary bridged into `UserLexiconOverlay`, "Clear learned typing data" privacy control, excluded from cloud backup |
| **Clipboard Privacy & Sensitive-Field Protection** | Available *(hardened on `main`)* | Platform-restricted | 100% Offline | Suppresses capture, media cloning & smartbar suggestions in Incognito, password/PIN fields, and `EXTRA_IS_SENSITIVE` (API 26–36) |
| **Voice Typing (`ne-NP` & `en-US`)** | Available *(Full Edition only)* | Platform-restricted | Online (`ne-NP`) | `RECORD_AUDIO` strictly isolated to `full` flavor; `offline` flavor shows strict-offline notice + system voice IME handoff; blocked in password fields |
| **Offline Handwriting Recognition** | Available *(on `main` - experimental)* | Planned | 100% Offline | Pure-Kotlin `$P`-style multi-stroke Nepali & English canvas recognizer (no proprietary ML Kit SDK) |
| **Devanagari-Safe Text Editing Panel** | Available *(on `main`)* | Planned | 100% Offline | 4×4 cursor/selection/copy/cut/paste/undo/redo panel with Devanagari akshara-aware left/right movement |
| **Nepali Utilities (BS Date, Preeti, Snippets)** | Available *(on `main`)* | Verified in KMP core | 100% Offline | Bikram Sambat (1970–2100 BS) date picker, categorized Nepali snippets, `१२३↔123` converter, separate clean-room Preeti↔Unicode converter |
| **Themes & Window Modes (Snygg v2)** | Available *(4 Akshar + 6 upstream themes)* | Planned | 100% Offline | Parchment Day, Himalayan Night, Rhododendron Day, AMOLED Night + floating/one-handed/resize + full Nepali UI (`values-ne`) |
| **Strict Offline Edition (Zero `INTERNET`)** | Available *(CI-verified)* | Core works without Full Access | 100% Offline | Merged `offlineDebug` manifest verified in CI for zero `INTERNET` and zero `RECORD_AUDIO` |
| **Nepali Emoji Search, Stickers, Translation, GIFs** | Planned *(Phase 4–5)* | Planned | Mostly Offline | CLDR `ne.xml` emoji search, original Nepali stickers, offline text-to-sticker, stylish English text, opt-in translation |

See [ROADMAP.md](ROADMAP.md) for the complete milestone matrix.

---

## Supported Keyboard Layouts

> **All Nepali layouts in Akshar output standard Unicode Devanagari (NFC).** None use legacy non-Unicode Preeti ASCII encodings; they differ only in key arrangement and typing method.

1. **Nepali - Bakaman (`🇳🇵`, `nepali_bakaman`)** - MPP/LTK Traditional Unicode layout preserving `ब क म ा न` muscle memory, plus **Preeti / Bakaman (`nepali_bakaman_preeti`)** half-consonant shift variant, popups, and optional Preeti-order `ि` reordering.
2. **Nepali - Romanized (`🇺🇸→🇳🇵`, `nepali_romanized`)** - Real-time offline phonetic transliteration (`hamro -> हाम्रो`) backed by Akshar Engine with natural spelling variation support and seamless English code-switching.
3. **Nepali - Unicode Phonetic (`🇳🇵य`, `nepali_unicode_phonetic`)** *(Community requested)* - 30-key (11-11-8) direct Devanagari layout mapped phonetically onto QWERTY (`ट ◌ौ ◌े र त य` / Shift `ठ औ ◌ै ◌ृ थ ञ`, MPP Nepali Unicode Romanized mobile grid), with visual-only dotted circles and one-tap visual preview selection in **Settings -> Languages & Layouts**.
4. **Nepali - Alphabet (`🇳🇵अ`, `nepali_alphabet`)** - Simple वर्णमाला layout (`अ आ इ ई उ` / `क ख ग घ ङ`) for learners and casual typists.
5. **English - US (`🇺🇸`, `qwerty`)** - Full English QWERTY typing with SCOWL-backed completions, next-word predictions, and conservative autocorrection.
6. **Nepali & English Numeric / Symbol Panels** - Dedicated `०–९` / `0–9` numpads and Nepali punctuation (`।`, `॥`, `₨`).

---

## Privacy & Ethical Data Collection

Akshar's privacy guarantees are non-negotiable (see [PRIVACY.md](PRIVACY.md)):

- **Zero silent collection** of keystrokes, typed sentences, passwords, clipboard contents, personal dictionaries, private messages, financial data, contacts, or sensitive input fields.
- **Strict Offline Edition:** Verified in CI to contain zero `INTERNET` and zero `RECORD_AUDIO` permissions.
- **Hardened security:** Zip-Slip & streamed Zip-Bomb defenses in extension imports (`ZipUtils`), cloud-backup exclusion of personal dictionaries (`backup_rules.xml`), and release-build blocking of `devtools` routes/deep links.
- **Transparent community contributions (Akshar Lab):** Contributions on the public website require explicit user submission, `CC0-1.0` public-dataset consent, automated PII rejection, Cloudflare Turnstile verification, and human moderation - never background telemetry. Any future Full-edition in-app contribution feature will require explicit opt-in showing exact data, edit/remove controls, purpose, consent, sensitive-field blocking, and PII checks.

---

## Installation

Install the latest Android Alpha pre-release directly from GitHub Releases (no CI login required):

- **[`akshar-v0.3.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-offline-debug.apk)** *(Strict Offline Edition - zero `INTERNET` and zero `RECORD_AUDIO`)*
- **[`akshar-v0.3.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-full-debug.apk)** *(Full Edition)*
- **[All GitHub Releases & SHA-256 Checksums](https://github.com/Rajsitaula/akshar/releases)** | **[Bilingual Installation Guide (Wiki)](https://github.com/Rajsitaula/akshar/wiki/Installation)**

After installing (`org.akshar.keyboard.debug`), open **Akshar (अक्षर)** and follow the setup wizard (or enable **Akshar Debug** in **Android Settings → System → Languages & input → On-screen keyboard**).

---

## Building from Source

### 1. Android Keyboard & Akshar Engine (JVM/Android)

Prerequisites pinned in [`gradle/tools.versions.toml`](gradle/tools.versions.toml) & [`gradle/libs.versions.toml`](gradle/libs.versions.toml): JDK 17 (JVM target 11), Android SDK 36 (`minSdk = 26`), Build Tools `36.0.0`, NDK `29.0.14206865`, CMake `4.1.2`, Rust `1.93.0`, Gradle `9.4.1` (`./gradlew`).

```bash
git clone https://github.com/Rajsitaula/akshar.git
cd akshar

# Build Strict Offline and Full debug APKs
./gradlew assembleOfflineDebug assembleFullDebug

# Run shared KMP linguistic tests (129 tests) & Android/Kotlin unit tests
./gradlew :core:nepali-linguistics:jvmTest :lib:kotlin:test :app:testOfflineDebugUnitTest
```

### 2. Shared iOS XCFramework (`macos` / Xcode)

No Android SDK, NDK, or Rust toolchain is required when passing `-Pakshar.kmpOnly=true`:

```bash
./gradlew -Pakshar.kmpOnly=true \
  :core:nepali-linguistics:compileKotlinIosArm64 \
  :core:nepali-linguistics:iosSimulatorArm64Test \
  :core:nepali-linguistics:assembleNepaliLinguisticsKitDebugXCFramework
```

### 3. Dictionary Pipeline, Akshar Corpus & Akshar Benchmark (Python 3.12+)

```bash
# Verify bundled open dictionaries (LibreOffice/MPP ne_NP + SCOWL en_US)
python3 tools/dict-pipeline/build_dictionaries.py --verify-only
python3 -B -m unittest -v tools/dict-pipeline/test_pipeline.py

# Validate Akshar Corpus schemas, manifests & multi-format import/export CLI
python3 -B tools/corpus/akshar_corpus.py validate --corpus-dir corpus
python3 -B -m unittest -v tools/corpus/test_corpus.py

# Verify Akshar Benchmark seed datasets, leakage checks & metrics
python3 benchmarks/tools/check_leakage.py
python3 -B -m unittest -v benchmarks/tools/test_benchmark.py
```

### 4. Official Website & Akshar Lab (Node 22+ / Docker)

```bash
cd website
cp .env.example .env
npm ci
npm run check
npm test
npm run build
# Or launch with PostgreSQL via Docker:
docker compose up --build
```

---

## Project Architecture

See [ARCHITECTURE.md](ARCHITECTURE.md) for the complete 6-pillar ecosystem architecture and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for Android IME internals.

---

## Akshar Engine, Corpus & Benchmark

> [!IMPORTANT]
> **Dataset provenance transparency:** The project owner has not yet supplied a personal/curated Nepali dictionary. The Phase 1 ~1,580-word starter lexicon inside `:core:nepali-linguistics` is **provisional / auto-generated**, while the Phase 2 bundled **50,000-word Nepali** (`akshar_ne_v1.tsv`, LibreOffice/MPP, `LGPL-2.1`) and **58,000-word English** (`akshar_en_v1.tsv`, SCOWL, Permissive) dictionaries are **imported** third-party open-source datasets with provisional frequency weights. Both `tools/dict-pipeline/` and `tools/corpus/` are built specifically so future owner-supplied and community-verified datasets can be imported cleanly with full provenance tracking.

- **Akshar Engine** (`core/nepali-linguistics/`): Pure Kotlin Multiplatform, zero `java.*` dependencies, 104 unit tests passing, binary-search sorted indices (~59 µs prefix lookup on 50k words), `UserLexiconOverlay`, `EnglishWordEngine`, `NepaliAutocorrectEngine`, `BikramSambatCalendar`, `PreetiUnicodeConverter`, and `NepaliSnippets`.
- **Akshar Corpus** (`corpus/`, `tools/corpus/`, [docs/CORPUS_GOVERNANCE.md](docs/CORPUS_GOVERNANCE.md)): 8 JSON Schemas, strict 4-tier provenance separation (`human-verified`, `imported`, `generated`, `experimental`), multi-format CSV/TSV/JSON/JSONL/TXT import with NFC normalization & PII rejection, and SHA-256 package manifests with rollback support.
- **Akshar Benchmark** (`benchmarks/`, [docs/BENCHMARK_METHODOLOGY.md](docs/BENCHMARK_METHODOLOGY.md)): 16 evaluation categories, 215 curated seed cases (`0.1.0-seed`, clearly labeled as an initial seed toward the 5,000-example target), automated leakage checker, and side-by-side protocol for honest offline/online physical-device comparison against Google Gboard.

---

## Accelerated Development Roadmap

Akshar uses an accelerated, milestone-driven parallel development workflow prioritizing typing quality (~40% Romanized Nepali accuracy, ~25% prediction/autocorrection, ~15% keyboard UI/UX & performance, ~10% corpus/website, ~10% additional features). See [ROADMAP.md](ROADMAP.md) for the live tracker and release quality gates.

---

## AI-Assisted Development

**Built with AI. Maintained by humans. Open to everyone.**

Akshar embraces responsible AI-assisted software development to accelerate innovation and make Nepali language technology more accessible. We welcome both human-written and AI-assisted contributions, with an emphasis on correctness, security, privacy, and maintainability.

AI-assisted development in Akshar is a transparent engineering methodology - never a substitute for human accountability, review, testing, security verification, or licensing compliance. Unverified AI-generated vocabulary is never silently merged into production dictionaries.

We respect [FlorisBoard's independent upstream AI policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) (preserved in Git history at baseline commit `2a44855c`), do not submit AI-generated changes upstream in violation of its rules, and gratefully acknowledge FlorisBoard's contributors for providing the foundation upon which Akshar is built.

Read the complete policy in [AI_POLICY.md](AI_POLICY.md).

---

## Contributing & Open Invitation

**Akshar welcomes everyone who cares about Nepali language technology:**

- **Nepali speakers, teachers, writers & linguists:** Submit and verify Romanized pairs, words, and sentences via **Akshar Lab** (`website/`) or GitHub Issues - no programming knowledge needed.
- **Bakaman & Romanized typists:** Test Android Alpha APKs and report real-world layout ergonomics, transliteration ranking, or autocorrection feedback.
- **Kotlin / Android / Swift / iOS / SvelteKit / Python developers:** Contribute to Akshar Keyboard, Akshar Engine, Akshar Corpus, Akshar Lab, Akshar Benchmark, or Akshar SDK.
- **Designers, translators & security reviewers:** Create Nepali themes, original open-licensed stickers, Nepali UI translations, accessibility audits, and security reviews.

See [CONTRIBUTING.md](CONTRIBUTING.md), [AI_POLICY.md](AI_POLICY.md), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), [docs/CORPUS_GOVERNANCE.md](docs/CORPUS_GOVERNANCE.md), and [GitHub Discussions](https://github.com/Rajsitaula/akshar/discussions).

---

## Reporting Bugs

Use our [GitHub Issue Templates](https://github.com/Rajsitaula/akshar/issues/new/choose) for Bakaman mappings, Romanized transliteration, suggestions/autocorrection, crashes, or feature requests.

> [!WARNING]
> **Never include passwords, OTPs, banking details, private messages, or personal typing history in issues, screenshots, or logs.**

---

## Security

Report security or privacy vulnerabilities privately via [GitHub Security Advisories](https://github.com/Rajsitaula/akshar/security/advisories/new). See [SECURITY.md](SECURITY.md) and [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md).

---

## Upstream Acknowledgment

Akshar (अक्षर) is an independent derivative of **[FlorisBoard](https://github.com/florisboard/florisboard)**, a free and open-source Android keyboard licensed under the [Apache License 2.0](https://github.com/florisboard/florisboard/blob/main/LICENSE).

- **Original upstream repository:** https://github.com/florisboard/florisboard
- **Official upstream website:** https://florisboard.org
- **Upstream license:** Apache License 2.0

*Akshar is independently developed and maintained and is not affiliated with, sponsored by, or endorsed by the FlorisBoard project or its maintainers.*

---

## License

Akshar's source code is distributed under the **[Apache License, Version 2.0](LICENSE)**, preserving all upstream FlorisBoard copyright notices and adding modification notices on changed files.

Included third-party libraries, linguistic datasets (such as LibreOffice/MPP `ne_NP` under `LGPL-2.1`, SCOWL `en_US` under permissive terms, and original Akshar community datasets under `CC0-1.0`), emoji metadata, and fonts remain under their respective licenses. Consult:

- [LICENSE](LICENSE) - Apache License 2.0
- [NOTICE](NOTICE) - Required attribution and derivative notices
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) - Audited dependencies, dictionaries, and assets
- [docs/LICENSING.md](docs/LICENSING.md) - Licensing compliance framework
- [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md) - Dataset provenance & attribution
- [docs/CORPUS_GOVERNANCE.md](docs/CORPUS_GOVERNANCE.md) - Akshar Corpus licensing & verification rules

---

### Contributors

Akshar preserves FlorisBoard's original Git history to respect upstream authorship and maintain transparent development practices. As a result, GitHub's contributor count includes historical FlorisBoard contributors alongside Akshar's own contributors.

We gratefully acknowledge their foundational work and welcome new contributors to the Akshar community. See [AUTHORS.md](AUTHORS.md) for project credits.

---

## Acknowledgments

- **The FlorisBoard Contributors** - for the Apache-2.0 Android IME foundation.
- **Madan Puraskar Pustakalaya (MPP) & Language Technology Kendra (LTK)** - for pioneering Traditional Nepali Unicode layout standards and the open `ne_NP` Hunspell lexicon (LGPL-2.1).
- **Kevin Atkinson & the SCOWL Contributors** - for the openly licensed `en_US` wordlist.
- **The Unicode Consortium (CLDR)** - for Devanagari Unicode standards and CLDR v48 emoji metadata.
- **Open-source ecosystems** - Kotlin, Jetpack Compose, AndroidX, JetPref, SvelteKit, PostgreSQL, and Python.
