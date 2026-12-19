<p align="center">
  <img src=".github/akshar-logo.svg" alt="Akshar (अक्षर) Logo" width="96" height="96">
</p>

<h1 align="center">Akshar (अक्षर)</h1>

<p align="center">
  <strong>Your language. Your keyboard. Your privacy.</strong><br>
  A modern, free, open-source, advertisement-free, and privacy-first Nepali keyboard.
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License: Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20%7C%20iOS%20(KMP%20Core%20Verified)-3DDC84.svg" alt="Platform: Android 8.0+ | iOS (Planned)">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF.svg" alt="Language: Kotlin">
  <a href="https://github.com/Rajsitaula/akshar/actions/workflows/android.yml"><img src="https://github.com/Rajsitaula/akshar/actions/workflows/android.yml/badge.svg" alt="Akshar CI"></a>
  <a href="https://github.com/Rajsitaula/akshar/releases/tag/v0.1.0-alpha.1"><img src="https://img.shields.io/badge/Pre--Release-v0.1.0--alpha.1-orange.svg" alt="Pre-Release: v0.1.0-alpha.1"></a>
</p>

> [!TIP]
> ### Download Android Alpha (`v0.1.0-alpha.1` Pre-Release)
> Install Akshar directly on Android 8.0+ (`org.akshar.keyboard.debug` — coexists cleanly alongside FlorisBoard and other keyboards):
> - **[Download Strict Offline Edition APK (`akshar-v0.1.0-alpha.1-offline-debug.apk`)](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-offline-debug.apk)** *(Recommended — zero `INTERNET` permission)*
> - **[Download Full Edition APK (`akshar-v0.1.0-alpha.1-full-debug.apk`)](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-full-debug.apk)**
> - **[View Release Notes, Known Limitations & SHA-256 Checksums (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/releases/tag/v0.1.0-alpha.1)**

---

> [!NOTE]
> **Project status:** Akshar is currently in **Phase 1 (Android Alpha)** — installable `offline` and `full` debug APKs are generated via CI with Traditional Bakaman, Romanized Nepali, Direct Nepali Alphabet, English QWERTY, Devanagari Unicode composition, Nepali numerals/symbols, Akshar Snygg themes, and full Nepali UI localization (`values-ne`). Physical-device validation and Week 2 language-intelligence expansion are in progress; it is **not yet production-ready**.

## Table of Contents

- [About](#about)
- [Why Akshar?](#why-akshar)
- [Our Principles](#our-principles)
- [Why FlorisBoard?](#why-florisboard)
- [How Akshar Works](#how-akshar-works)
- [Features](#features)
- [Supported Keyboard Layouts](#supported-keyboard-layouts)
- [Privacy](#privacy)
- [Installation](#installation)
- [Building from Source](#building-from-source)
- [Project Architecture](#project-architecture)
- [Nepali Language Engine](#nepali-language-engine)
- [Accelerated Development Roadmap](#accelerated-development-roadmap)
- [AI-Assisted Development](#ai-assisted-development)
- [Contributing & Open Invitation](#contributing--open-invitation)
- [Reporting Bugs](#reporting-bugs)
- [Security](#security)
- [Upstream Acknowledgment](#upstream-acknowledgment)
- [License](#license)
- [Acknowledgments](#acknowledgments)

---

## About

**Akshar (अक्षर)** is an independent, community-driven, open-source Nepali-first keyboard designed to deliver traditional Nepali typing precision, modern everyday usability, and uncompromising privacy—without advertisements, promotional notifications, mandatory accounts, or unrelated super-app clutter.

Akshar is built initially for **Android (8.0+ / API 26+)** as an independent derivative of [FlorisBoard](https://github.com/florisboard/florisboard), and is architected from day one around a shared cross-platform Nepali linguistic core to power a future **native iOS keyboard** (Swift / `UIInputViewController` + SwiftUI).

Akshar aims to serve casual typists, students, teachers, writers, journalists, editors, government employees, and Nepali-speaking communities worldwide.

---

## Why Akshar?

Nepali users today often face an unnecessary trade-off when choosing a mobile keyboard:

- **Traditional Nepali typing deserves first-class support.** Millions of experienced Nepali typists rely on the traditional **Bakaman (बकमान)** layout for speed and accuracy, yet many modern keyboards omit Bakaman or treat it as an afterthought.
- **Nepali users deserve linguistically accurate suggestions.** Weak dictionaries, broken Devanagari conjunct handling, and overly aggressive autocorrection disrupt natural Nepali writing—especially formal, literary, and bilingual Nepali–English text.
- **Modern productivity and expressive features should not cost your privacy.** Clipboard history, text editing, emoji search, Nepali stickers, voice input, and handwriting should work without keystroke tracking or ad-tech SDKs.
- **Typing in your own language should never come with advertisements.** A keyboard is core system infrastructure, not an ad surface or a super app.
- **Nepali language technology thrives through open collaboration.** Open dictionaries, transparent transliteration rules, and public linguistic benchmarks let Nepali linguists, writers, and engineers improve Nepali typing together for everyone.

---

## Our Principles

Akshar is governed by permanent product commitments documented in [GOVERNANCE.md](GOVERNANCE.md):

- **Free forever** — free to download and free to use, with no subscriptions, paywalls, or paid theme packs.
- **No advertisements** — never display ads, sponsored word suggestions, or ad-injected GIF/media feeds.
- **No mandatory accounts** — install and type immediately with zero registration.
- **No promotional notifications** — notifications are restricted strictly to essential user-triggered system/error workflows.
- **No keystroke tracking** — zero analytics SDKs, zero keystroke telemetry, and zero background data harvesting.
- **Offline-first** — all normal Nepali and English typing, Unicode composition, layouts, predictions, and personalization work without an internet connection.
- **Community-driven and open-source** — developed transparently under Apache License 2.0 with open linguistic review.

*Note: Optional internet-dependent capabilities planned for later milestones (such as online voice recognition via Android's installed speech service or optional external translation providers) are strictly opt-in, disabled in offline mode, and subject to the availability and policies of their independent providers.*

---

## Why FlorisBoard?

Rather than rebuilding a native Android `InputMethodService` from scratch or wrapping a web/cross-platform UI framework, Akshar builds upon [FlorisBoard](https://github.com/florisboard/florisboard) (baseline commit [`2a44855c`](docs/UPSTREAM.md)):

- **Mature native Android IME foundation** written in Kotlin and Jetpack Compose.
- **Privacy-first architecture** with **zero `INTERNET` permission** in the baseline manifest and zero tracking SDKs.
- **Proven customization and theming engine** (`Snygg v2` data-driven JSON stylesheets + Material You dynamic colors).
- **Working core infrastructure** including multi-layout JSON definitions, floating/one-handed/resizable window modes (`ImeWindowController`), Room-backed clipboard manager with sensitive-item masking, CLDR v48 emoji palette, and AboutLibraries open-source license reporting.
- **Permissive Apache License 2.0** enabling transparent derivative development and upstream collaboration.

Akshar preserves FlorisBoard's Git history and copyright attribution, reuses working upstream subsystems, and focuses downstream engineering on **Nepali typing layouts (Bakaman, Romanized, Direct Alphabet), Devanagari Unicode composition, the shared Nepali language intelligence engine, and modern productivity/expressive features**. See [docs/UPSTREAM.md](docs/UPSTREAM.md) for a full breakdown of what is upstream versus independently developed.

---

## How Akshar Works

Akshar separates **on-device core typing** (100% offline, zero network access) from **optional user-triggered external services** (strictly opt-in and isolated into a separate Full distribution variant, while a Strict Offline Edition omits the `INTERNET` permission altogether):

```mermaid
flowchart TD
    User["User Input (Touch, Hardware Key, Optional Voice/Handwriting)"] --> IME["Native Android IME Service (FlorisBoard Base)"]
    IME --> Layout["Keyboard Layout Engine (Bakaman, Romanized, Direct, QWERTY, Numpad)"]
    Layout --> Core["Shared Nepali Linguistic Core (KMP — Planned :core:nepali-linguistics)"]

    subgraph Offline["100% On-Device / Offline Core"]
        Core --> Unicode["Devanagari Unicode Composer (Matras, Halanta, Reph, Rakar, ZWJ/ZWNJ)"]
        Core --> Translit["Romanized Nepali Transliteration (FST + Dictionary + Context)"]
        Core --> Predict["Offline Dictionary, N-gram Prediction & Conservative Autocorrect"]
        Core --> Personal["Local Personal Dictionary & Learning (Disabled in Sensitive Fields)"]
        IME --> LocalTools["Local Clipboard, Text Editing, CLDR Emoji, Offline Stickers & Snygg Themes"]
    end

    Unicode --> IC["Android InputConnection (Target App)"]
    Translit --> IME
    Predict --> IME

    subgraph Optional["Optional Opt-In Services (Full Edition Only — Explicit User Trigger)"]
        Voice["Android SpeechRecognizer (ne-NP)"]
        Translate["Translation Provider Abstraction (On-Device MIT/CC-BY or User API Key)"]
        Handwriting["On-Device Handwriting Model (Opt-In Download)"]
    end

    IME -. "Explicit user tap only" .-> Optional
```

- **Stays strictly on device:** Every keystroke, Devanagari composition buffer, Romanized transliteration, offline dictionary lookup, personal dictionary, clipboard history, custom themes, text stickers, and preferences.
- **Never leaves device in sensitive fields:** Password, PIN, and `IME_FLAG_NO_PERSONALIZED_LEARNING` fields disable personalization, clipboard capture, suggestions, and external tools.
- **External transmission (future opt-in features only):** Only explicitly spoken audio (when tapping Voice) or explicitly selected/entered text (when invoking an online Translation provider) is transmitted—never background keystrokes or surrounding conversations.

---

## Features

Statuses reflect the **verified state of this repository today** (`Available` = implemented and present in the current codebase; `In development` = active current/next milestone; `Planned` = scheduled; `Experimental` = early/disabled; `Device-dependent` / `Platform-restricted` = subject to OS/hardware rules).

| Feature | Android Status | iOS Status | Offline Availability | Notes |
| --- | --- | --- | --- | --- |
| **Native IME & Settings App** | Available *(upstream base)* | Planned | 100% Offline | Reused from FlorisBoard (`2a44855c`), rebranded for Akshar coexistence |
| **English QWERTY** | Available *(upstream base)* | Planned | 100% Offline | Layouts, shift/caps, popups, symbols; predictions planned in Week 2 |
| **Traditional Nepali Bakaman (बकमान)** | Available *(Alpha — needs device QA)* | Planned | 100% Offline | 4-row MPP/LTK layout + Preeti half-consonant shift variant + popups + unit-tested 47-key mapper |
| **Romanized Nepali Transliteration** | Available *(Alpha — provisional starter lexicon)* | Planned | 100% Offline | Hybrid phonetic lattice + provisional starter lexicon + bigrams + mixed Nepali–English & URL/email guard; full open dictionary & updatable imports in Phase 2 |
| **Direct Nepali Alphabet Layout** | Available *(Alpha — needs device QA)* | Planned | 100% Offline | Beginner-friendly Varnamala (`सरल नेपाली वर्णमाला`) layout with Danda & popups |
| **Devanagari Unicode Composition** | Available *(Alpha — unit-tested)* | Planned | 100% Offline | Code-point-step Devanagari deletion (atomic emoji preserved), NFC, optional Preeti `ि` reorder, 19-word test suite |
| **Nepali Dictionary & Predictions** | Experimental *(provisional ~1.5k Alpha)* / In development *(Phase 2 pipeline)* | Planned | 100% Offline | Current starter wordlist is provisional; reproducible open-dictionary pipeline & future curated dictionary imports in Phase 2 |
| **Conservative Autocorrection** | Planned | Planned | 100% Offline | Bakaman defaults to suggestions-only; Week 2 |
| **Personal Dictionary & Text Expansion** | Experimental *(Room DB exists, unwired)* | Planned | 100% Offline | Upstream Room DB to be wired & hardened in Week 2 |
| **Bilingual Nepali–English Typing** | Planned | Planned | 100% Offline | Mixed-script preservation + URL/email guard; Week 2 |
| **Number Pad & Nepali Numerals (०–९)** | Available *(Alpha)* | Planned | 100% Offline | Dedicated Nepali numeric, numericAdvanced, numericRow (`devanagari`), and Nepali symbol layers (`।`, `॥`, `₨`) |
| **Clipboard Manager** | Available *(upstream base)* | Platform-restricted | 100% Offline | Room DB, pins, sensitive masking; incognito capture hardening in Week 3 |
| **Text Editing Panel & Smartbar** | Available *(upstream base)* | Planned | 100% Offline | Arrows, copy/cut/paste/undo/redo, customizable QuickActions; Devanagari refinement Week 3 |
| **Gesture Typing & Spacebar Cursor** | Available *(cursor/delete)* / Planned *(swipe typing)* | Planned | 100% Offline | Spacebar cursor & backspace swipe work; glide typing disabled upstream, planned Week 3 |
| **Voice Typing (`ne-NP`)** | Device-dependent *(external IME switch only today)* | Platform-restricted | Online *(Google `ne-NP` lacks guaranteed offline pack)* | Integrated `SpeechRecognizer` planned Week 3; see [docs/EXTERNAL_SERVICES.md](docs/EXTERNAL_SERVICES.md) |
| **Handwriting Recognition** | Planned | Planned | On-device opt-in *(Full Edition)* | Evaluates ML Kit Digital Ink (`ne-NP`) isolated from Strict Offline Edition; Week 3 |
| **Emoji Keyboard & Nepali Search** | Available *(CLDR v48 palette)* / Planned *(Nepali search)* | Planned | 100% Offline | Emoji2 palette works; CLDR `ne.xml` Nepali search planned Week 4 |
| **Nepali Stickers & Text-to-Sticker** | Planned | Platform-restricted | 100% Offline | Original Nepali cultural packs + offline Devanagari PNG/WebP generator; Week 4 |
| **GIF Keyboard** | Planned *(provider gated)* | Platform-restricted | Online *(opt-in)* | Tenor shut down June 2026; ad-free replaceable provider interface only; see [docs/EXTERNAL_SERVICES.md](docs/EXTERNAL_SERVICES.md) |
| **Translation Panel** | Planned | Platform-restricted | On-device opt-in or User API | IndicTrans2 (MIT) / OPUS-MT (CC-BY) / user API key abstraction; Week 4 |
| **Stylish English Unicode Text** | Planned | Planned | 100% Offline | Latin-only Unicode transforms with accessibility warnings; Week 4 |
| **Nepali Utilities (BS Date, Preeti Conv.)** | Planned | Planned | 100% Offline | Bikram Sambat 1970–2100 lookup & separate Preeti↔Unicode converter; Week 3 |
| **Themes & Customization (Snygg v2)** | Available *(4 Akshar + 6 upstream themes)* | Planned | 100% Offline | Akshar Parchment Day, Himalayan Night, Rhododendron Day, AMOLED Night + Material You + editor |
| **Floating, One-Handed & Tablet Modes** | Available *(upstream base)* | Planned | 100% Offline | `ImeWindowController` floating, drag-to-dock, resize, compact, tablet `ImeFormFactor` |
| **Animated Stickers & Avatars** | Planned | Planned | On-device opt-in | Simple animated stickers first; optional Apache-2.0 MediaPipe in companion activity; Week 5 |
| **Strict Offline Edition (No `INTERNET`)** | Available *(`offline` & `full` Gradle flavors)* | Core works without Full Access | 100% Offline | Single codebase with `offline` (CI-verified zero `INTERNET`) and `full` flavors ([ADR-0004](docs/adr/0004-distribution-variants-offline-vs-full.md)) |

See [ROADMAP.md](ROADMAP.md) and [docs/BACKLOG.md](docs/BACKLOG.md) for the complete 29-feature matrix and detailed status breakdown.

---

## Supported Keyboard Layouts

Akshar is designed around four primary typing layouts plus dedicated numeric/symbol panels:

1. **Traditional Nepali Bakaman (बकमान)** — First-class MPP/LTK Traditional Unicode layout preserving `ब क म ा न` home-row muscle memory, complete matras, halanta, reph, rakar, conjuncts, Nepali numerals (`०–९`), danda (`।`), double danda (`॥`), ZWJ/ZWNJ, long-press popups, and hardware keyboard mapping. *(Specification completed in [docs/NEPALI_LAYOUTS.md](docs/NEPALI_LAYOUTS.md) and [specs/layouts/bakaman_mpp_traditional.json](specs/layouts/bakaman_mpp_traditional.json); implementation in Days 2–7.)*
2. **Romanized Nepali** — Phonetic Latin-to-Devanagari transliteration with dictionary ranking, ambiguous spelling support, and mixed Nepali–English preservation (e.g., `namaste → नमस्ते`, `kathmandu → काठमाडौं`, `ma ghar janchhu → म घर जान्छु`). *(Architecture in [docs/LANGUAGE_ENGINE.md](docs/LANGUAGE_ENGINE.md); implementation in Days 2–7 & Week 2.)*
3. **Direct Nepali Alphabet** — Beginner-friendly vowel/consonant layout designed for children, elderly users, and typists unfamiliar with Bakaman or Romanized input. *(Days 2–7.)*
4. **English QWERTY** — Full-featured English keyboard inherited from FlorisBoard and enhanced with bilingual prediction, autocorrection, and gesture typing. *(Base layout available now.)*
5. **Numeric & Symbol Layouts** — Calculator-style number pad, phone/PIN layouts, and quick switching between Nepali (`०–९`) and English (`0–9`) numerals.

*Screenshots will be added once the initial Nepali layouts are implemented and verified on physical Android devices.*

---

## Privacy

A keyboard sees almost everything you type. Akshar treats privacy as an architectural invariant:

- **Zero `INTERNET` permission** in the current baseline and in the permanent **Strict Offline Edition**.
- **Zero advertising SDKs, analytics SDKs, or keystroke logging.**
- **No mandatory accounts** and no cloud keystroke sync.
- **Local-only dictionary, personalization, and clipboard history**, with one-tap clear/reset controls.
- **Sensitive-field protection:** Detects password, PIN, and `IME_FLAG_NO_PERSONALIZED_LEARNING` fields to disable learning, suggestions, clipboard capture, and external tools.
- **Transparent opt-in disclosures** for any future optional speech, handwriting, or translation providers.

Read the full truthful privacy documentation in [PRIVACY.md](PRIVACY.md) and our security analysis in [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md).

---

## Installation

Akshar is currently in **Android Alpha (Pre-Release)**—not yet production-ready.

- **GitHub Releases (Direct Installable APKs — Available Now):**
  - **[`akshar-v0.1.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-offline-debug.apk)** *(Strict Offline Edition — zero `INTERNET` permission)*
  - **[`akshar-v0.1.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-full-debug.apk)** *(Full Edition)*
  - **[All Releases & SHA-256 Checksums](https://github.com/Rajsitaula/akshar/releases)**
- **Google Play:** Planned after Android v1.0 release gates are satisfied.
- **F-Droid:** Strict Offline Edition will be evaluated for F-Droid submission prior to Android v1.0.
- **Enabling Akshar on Android 8.0+:**
  1. Download and install one of the `.apk` files above *(installs as `org.akshar.keyboard.debug`, cleanly alongside FlorisBoard and other keyboards)*.
  2. Open **Akshar (अक्षर)** and follow the onboarding wizard, or go to **Android Settings → System → Languages & input → On-screen keyboard → Manage on-screen keyboards** and enable **Akshar Debug**.
  3. Select **Akshar Debug** from the system input method picker.

*Android displays a standard operating-system security warning whenever you enable any third-party keyboard. Akshar never attempts to bypass OS confirmations; you can verify Akshar's permissions and source code directly in this repository.*

---

## Building from Source

> [!NOTE]
> Build requirements below are verified directly against [`gradle/tools.versions.toml`](gradle/tools.versions.toml), [`gradle/libs.versions.toml`](gradle/libs.versions.toml), [`gradle.properties`](gradle.properties), and [`.github/workflows/android.yml`](.github/workflows/android.yml). CI builds are verified automatically on GitHub Actions (`ubuntu-latest`); local device/emulator testing should be performed on a capable Android development machine.

### Prerequisites

| Tool | Required Version | Source of Truth |
| --- | --- | --- |
| **JDK** | JDK 17 (Temurin recommended; JVM target 11) | `gradle/tools.versions.toml` |
| **Android SDK** | `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` | `gradle.properties` |
| **Android Build Tools** | `36.0.0` | `gradle/tools.versions.toml` |
| **Android NDK** | `29.0.14206865` | `gradle/tools.versions.toml` |
| **CMake** | `4.1.2` (with Ninja) | `gradle/tools.versions.toml` |
| **Rust & `rustup`** | Rust `1.93.0` (`rustup` adds Android targets automatically via CMake) | `gradle/tools.versions.toml`, `lib/native/src/main/rust/CMakeLists.txt` |
| **Gradle** | `9.4.1` (provided via `./gradlew`) | `gradle/wrapper/gradle-wrapper.properties` |
| **AGP / Kotlin** | AGP `9.0.0` / Kotlin `2.3.20` | `gradle/libs.versions.toml` |

*System note: A Linux, macOS, or Windows (WSL2) x86_64/arm64 workstation with at least 16 GB RAM is recommended for Android Studio + Gradle builds.*

### Clone and Build

```bash
# 1. Clone Akshar
git clone https://github.com/Rajsitaula/akshar.git
cd akshar

# 2. (Optional) Add upstream FlorisBoard remote for tracking upstream fixes
git remote add upstream https://github.com/florisboard/florisboard.git

# 3. Build Strict Offline or Full debug APKs (applicationId: org.akshar.keyboard.debug)
./gradlew assembleOfflineDebug assembleFullDebug

# 4. Run KMP Nepali linguistic tests & Android/Kotlin unit tests
./gradlew :core:nepali-linguistics:jvmTest :lib:kotlin:test :app:testOfflineDebugUnitTest
```

### Debug APK Output Paths

```text
app/build/outputs/apk/offline/debug/app-offline-debug.apk
app/build/outputs/apk/full/debug/app-full-debug.apk
```

### Reproducible Container Build

Upstream FlorisBoard includes a reproducible Debian Docker build environment in [`utils/repr_build/`](utils/repr_build/Dockerfile) that installs the exact SDK, NDK, CMake, JDK, and Rust versions pinned in `gradle/tools.versions.toml`.

### Troubleshooting

- **`Rust toolchain not found`:** Ensure `~/.cargo/bin` (`rustup` and `cargo`) is on `PATH`. CMake automatically invokes `rustup target add` for the Android ABIs.
- **AGP 9.0 in IntelliJ IDEA:** Use Android Studio (2025/2026+) or enable `Future AGP Versions` in IntelliJ IDEA settings.
- **Coexistence / Custom Package ID:** Override `projectApplicationId` in `gradle.properties` or pass `-PprojectApplicationId=your.dev.id` during local builds.

---

## Project Architecture

Akshar retains FlorisBoard's modular native Android structure and introduces clean boundaries for Nepali language intelligence and future cross-platform reuse:

| Module / Directory | Origin | Role |
| --- | --- | --- |
| `:app` | Upstream (extended) | Android `InputMethodService`, `SpellCheckerService`, Compose companion settings app, Room DBs (clipboard & user dictionary), layout/NLP/window/theme controllers |
| `:lib:android` | Upstream | Android SDK compatibility wrappers and API-level guards |
| `:lib:color` | Upstream | Dynamic Material You (`material-kolor`) and color palettes |
| `:lib:compose` | Upstream | Shared Jetpack Compose UI primitives and modifiers |
| `:lib:kotlin` | Upstream | Pure Kotlin JVM utilities (locks, flows, I/O, strings) |
| `:lib:native` + `libnative/` | Upstream | CMake + Rust JNI bridge (currently a minimal stub; evaluated for removal or future native acceleration) |
| `:lib:snygg` | Upstream | Data-driven Snygg v2 CSS-like JSON theme engine |
| `specs/layouts/` | **Akshar original** | Machine-readable Nepali layout definitions (starting with MPP Traditional Bakaman) |
| `:core:nepali-linguistics` | **Akshar original (KMP)** | Platform-independent Kotlin Multiplatform Devanagari Unicode composer, deletion engine, Bakaman mapper, Romanized transliterator, core Nepali lexicon & word predictor (JVM/Android + iOS targets) |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/adr/README.md](docs/adr/README.md) for architecture diagrams and Architecture Decision Records.

---

## Nepali Language Engine

Akshar's long-term focus is a dedicated, open, linguistically accurate Nepali language engine rather than bolted-on generic predictions:

- **Devanagari Unicode composition:** Proper handling of pre-base `ि`, post-base matras, halanta (`्`), reph (`र्`), rakar (`्र`), conjuncts, ZWJ/ZWNJ, NFC normalization, and Devanagari-aware deletion/cursor movement.
- **Multi-stage Romanized transliteration:** Deterministic phonetic lattice generation + dictionary lookup + bigram/trigram contextual ranking + code-switching preservation (never mangling URLs, emails, or intentional English words).
- **Compact offline dictionaries & statistical prediction:** Reproducible, license-audited pipeline built exclusively from legally usable open sources (MPP `ne_NP` Hunspell, Wikimedia Nepali dumps, IndicCorp, Leipzig Corpora, and community review — see [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md)).
- **Conservative autocorrection:** Suggestions-only by default for Traditional Bakaman; confidence-gated corrections with 1-tap undo and zero aggressive replacement of valid Nepali or proper nouns.
- **Public linguistic benchmarks:** Versioned evaluation suite separated from training data measuring Top-1/Top-3 accuracy, transliteration accuracy, false autocorrection rate, latency (<30 ms target), and memory footprint.

Read the complete specification in [docs/LANGUAGE_ENGINE.md](docs/LANGUAGE_ENGINE.md) and [docs/TESTING.md](docs/TESTING.md).

---

## Accelerated Development Roadmap

Akshar follows an **accelerated, milestone-driven, parallel development strategy** combining frontier AI-assisted engineering with strict human architectural review, automated testing, and linguistic validation. Timelines below are **ambitious development targets, not rigid commitments**—milestones ship as soon as quality gates pass, and quality/privacy are never sacrificed for dates.

| Target Window | Milestone | Key Deliverables |
| --- | --- | --- |
| **Day 1** *(Completed)* | **Project Foundation (Phase 0)** | FlorisBoard-derived repo (`2a44855c`), preserved history & Apache 2.0 licensing, Akshar branding/coexistence, CI pipeline, architecture/ADRs, Bakaman spec, data/service/security audits, public documentation |
| **Days 2–7** | **Functional Android Alpha** | Traditional Bakaman, Romanized Nepali, Direct Nepali Alphabet, English QWERTY, Devanagari Unicode composition, language switching, Nepali/English numpad, initial Akshar themes, installable Android APK |
| **Week 2** | **Nepali Language Intelligence** | Reproducible dictionary pipeline, word completion, context-aware suggestions, Romanized candidate ranking, conservative autocorrection, personal dictionary, bilingual typing, linguistic regression suite |
| **Week 3** | **Productivity** | Hardened clipboard (incognito suppression), Devanagari-safe text editing, voice typing (`ne-NP`), opt-in handwriting, gesture typing, text expansion, Nepali utilities (BS date, Preeti↔Unicode) |
| **Week 4** | **Modern Expressive Features** | CLDR Nepali emoji search, original Nepali cultural stickers, custom sticker creator, offline text-to-sticker generator, stylish English Unicode text, opt-in translation abstraction, customizable toolbar, ad-free GIF provider interface |
| **Week 5** | **Advanced Functionality** | Animated reaction stickers, optional MediaPipe companion avatars, advanced themes, one-handed/floating/tablet polish, accessibility audit, low-end performance optimization |
| **Weeks 6–8** | **Android Stable v1.0** | Public beta, Nepali linguist & typist validation, physical-device compatibility matrix, security/privacy/license audits, SBOM, Google Play & GitHub Releases, F-Droid Strict Offline evaluation |
| **Weeks 6–10** *(Parallel)* | **Native iOS Foundation** | Swift `UIInputViewController` + SwiftUI companion app + KMP shared linguistic XCFramework (Bakaman, Romanized, Direct, English, Unicode, offline predictions without requiring Full Access) |
| **Weeks 10–14** | **iOS Beta & Stable v1.0** | TestFlight beta, Jetsam memory profiling, iOS privacy & App Store compliance review, native iOS v1.0 release with shared cross-platform linguistic resources |

See [ROADMAP.md](ROADMAP.md) for the detailed milestone tracker, release gates, and platform parity details.

---

## AI-Assisted Development

**Built with AI. Maintained by humans. Open to everyone.**

Akshar embraces responsible AI-assisted software development to accelerate innovation and make Nepali language technology more accessible. We welcome both human-written and AI-assisted contributions, with an emphasis on correctness, security, privacy, and maintainability.

AI-assisted engineering in Akshar is a transparent development methodology—never a substitute for human accountability, code review, automated testing, security verification, or licensing compliance. Contributors remain responsible for everything they submit and must never expose secrets or private user data to AI services.

We respect [FlorisBoard's independent upstream AI policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) (preserved in Git history at our upstream baseline commit `2a44855c`), do not submit AI-generated changes upstream in violation of its rules, and gratefully acknowledge FlorisBoard's contributors for providing the foundation upon which Akshar is built.

Read Akshar's full policy in [AI_POLICY.md](AI_POLICY.md).

---

## Contributing & Open Invitation

**Akshar is an open invitation to everyone who cares about Nepali in the digital age.** You do not need to be an Android engineer to make a massive impact:

- **Nepali linguists, writers, editors, and teachers:** Validate Traditional Bakaman ergonomics, review Nepali dictionary words, refine spelling variations, and evaluate transliteration quality.
- **Experienced Bakaman & Romanized typists:** Test alpha APKs, report muscle-memory discrepancies, and benchmark everyday typing speed.
- **Android (Kotlin/Compose) & iOS (Swift/SwiftUI) engineers:** Build layouts, KMP linguistic modules, IME polish, and automated tests.
- **Designers & illustrators:** Craft Nepali-inspired Snygg themes, icons, and original open-licensed Nepali cultural sticker packs.
- **Translators & documentation writers:** Translate the companion app UI into natural Nepali (`values-ne`) and keep guides accessible.
- **Security & accessibility reviewers:** Audit privacy guarantees, TalkBack labels, and compatibility across Android devices and apps.

Start here:

- Read [CONTRIBUTING.md](CONTRIBUTING.md) for workflow, coding standards, linguistic contribution rules, and PR checklists.
- Review [AI_POLICY.md](AI_POLICY.md) for Akshar's responsible AI-assisted development policy.
- Review [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) for community expectations.
- Join [GitHub Discussions](https://github.com/Rajsitaula/akshar/discussions) to introduce yourself, propose ideas, or coordinate on one of our [16 parallel workstreams](docs/BACKLOG.md).

---

## Reporting Bugs

Please open an issue using our structured [GitHub Issue Templates](https://github.com/Rajsitaula/akshar/issues/new/choose):

- **Traditional Bakaman layout mapping issue** — wrong key position, shift output, conjunct, or muscle-memory break
- **Romanized transliteration issue** — missing or poorly ranked Devanagari candidate
- **Nepali word suggestion / autocorrection issue** — missing word, wrong inflection, or unwanted replacement
- **General bug / crash / Unicode composition / compatibility / performance report**

> [!WARNING]
> **Protect your privacy when filing issues:** Never include passwords, OTPs, banking details, private messages, or personal typing history in bug reports, screenshots, or logs.

---

## Security

Akshar treats keyboard software as security-critical infrastructure. If you discover a security or privacy vulnerability, please report it privately rather than opening a public issue.

See [SECURITY.md](SECURITY.md) for responsible disclosure instructions via GitHub Private Vulnerability Reporting and [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md) for our threat model.

---

## Upstream Acknowledgment

Akshar (अक्षर) is an independent derivative of **[FlorisBoard](https://github.com/florisboard/florisboard)**, a free and open-source Android keyboard licensed under the [Apache License 2.0](https://github.com/florisboard/florisboard/blob/main/LICENSE).

We are deeply grateful to Patrick Goldinger, the FlorisBoard contributors, and the wider open-source community whose engineering provides the Android IME foundation for this project.

- **Original upstream repository:** https://github.com/florisboard/florisboard
- **Official upstream website:** https://florisboard.org
- **Upstream license:** Apache License 2.0

*Akshar is independently developed and maintained and is not affiliated with, sponsored by, or endorsed by the FlorisBoard project or its maintainers.*

---

## License

Akshar's source code is distributed under the **[Apache License, Version 2.0](LICENSE)**, preserving all upstream FlorisBoard copyright notices and adding modification notices on changed files.

Included third-party libraries, linguistic datasets, emoji metadata, fonts, artwork, and optional on-device models may be distributed under their own separate open-source or data licenses and are **not** automatically assumed to share Apache License 2.0.

Please consult:

- [LICENSE](LICENSE) — Complete Apache License 2.0 text
- [NOTICE](NOTICE) — Required attribution and derivative notices
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) — Audited third-party dependencies, native crates, and bundled assets
- [docs/LICENSING.md](docs/LICENSING.md) — Licensing compliance framework, audit status, and SBOM policy
- [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md) — Linguistic dataset, dictionary, font, and model provenance

---

### Contributors

Akshar preserves FlorisBoard's original Git history to respect upstream authorship and maintain transparent development practices. As a result, GitHub's contributor count includes historical FlorisBoard contributors alongside Akshar's own contributors.

We gratefully acknowledge their foundational work and welcome new contributors to the Akshar community. See [AUTHORS.md](AUTHORS.md) for project credits.

---

## Acknowledgments

Akshar gratefully acknowledges:

- **The FlorisBoard Contributors** — for creating and maintaining the Apache-2.0 Android keyboard architecture upon which Akshar builds.
- **Open-source library maintainers** — AndroidX/Jetpack, Kotlin, Compose, JetPref, Coil, MaterialKolor, Cache4k, AboutLibraries, Kotest, Turbine, and Rust `jni-rs`.
- **Madan Puraskar Pustakalaya (MPP) & Language Technology Kendra (LTK)** — for pioneering Nepali Traditional Unicode layout standardization and open Nepali localization standards.
- **The Unicode Consortium (CLDR)** — for standardized Devanagari Unicode specifications and CLDR emoji metadata.
- **The SIL Keyman & FreeDesktop XKB communities** — for open-source keyboard layout references used during cross-verification.

*(Additional community contributors, Nepali linguists, dictionary reviewers, and designers will be credited in [AUTHORS.md](AUTHORS.md) as their verified contributions land.)*
