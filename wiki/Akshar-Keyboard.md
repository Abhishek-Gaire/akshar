# Akshar Keyboard

**Akshar Keyboard** is the flagship consumer application of the **Akshar (अक्षर)** Nepali language technology ecosystem - *"Your language. Your keyboard. Your privacy."*

It brings together faithful Traditional Nepali **Bakaman (बकमान)** typing, natural offline **Romanized Nepali** transliteration, **Direct Nepali Alphabet (वर्णमाला)**, **English QWERTY**, Nepali productivity utilities, and strict privacy protections - free forever, open-source (Apache-2.0), and completely advertisement-free.

> [!NOTE]
> **Current Status:** Android Alpha (`v0.1.0-alpha.1` and `v0.2.0-alpha.1` pre-releases tagged on GitHub; active development on `main`). Broad physical-device QA across Android OEMs and target apps is ongoing. Akshar Keyboard is **not yet production-ready**. Native iOS UI is currently planned/scaffolded (`ios/`), backed by a CI-verified shared Apple KMP engine.

---

## Platform Overview

| Platform | Implementation | Status | Distribution Strategy |
| :--- | :--- | :--- | :--- |
| **Android (8.0+ / API 26–36)** | Kotlin + Jetpack Compose IME (`app/`, `lib/*`) derived from [FlorisBoard](Upstream-FlorisBoard) (`2a44855c`), powered by [Akshar Engine](Akshar-Engine) | **In development (Alpha)** | Two Gradle flavors from one codebase: **Strict Offline Edition** (`offline`) and **Full Edition** (`full`) |
| **iOS (Planned)** | Native Swift `UIInputViewController` keyboard extension + SwiftUI companion app (`ios/`) over static `NepaliLinguisticsKit.xcframework` | **Planned (Swift bridge scaffolded; KMP core CI-verified on macOS)** | Single offline-first app where core Nepali typing works 100% with **Allow Full Access OFF** |

For platform-specific engineering guides, see [Android Development](Android-Development) and [iOS Development](iOS-Development).

---

## Two Android Editions (`offline` vs. `full`)

Akshar maintains a single Android codebase with two Gradle product flavors defined in [`app/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/app/build.gradle.kts) (documented in [ADR-0004](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0004-distribution-variants-offline-vs-full.md)):

| Capability / Permission | Strict Offline Edition (`offline`) | Full Edition (`full`) |
| :--- | :--- | :--- |
| **Core Nepali & English Typing** | 100% Offline | 100% Offline |
| **Bundled 50k Nepali + 58k English Dictionaries** | Included (offline) | Included (offline) |
| **Offline Handwriting, Text Editing & Nepali Utilities** | Included (offline) | Included (offline) |
| **`android.permission.INTERNET`** | **ABSENT (CI-verified)** | **ABSENT today** *(reserved strictly for future opt-in connected features)* |
| **`android.permission.RECORD_AUDIO`** | **ABSENT (CI-verified)** | Declared *(opt-in runtime prompt for in-IME Voice Typing only)* |
| **Voice Typing Panel** | Strict-offline privacy notice + Android system voice IME handoff | Opt-in `SpeechRecognizer` (`ne-NP` & `en-US`) with explicit disclosure; blocked in password fields |
| **Ads, Analytics, Keystroke Telemetry** | **NEVER** | **NEVER** |

Both editions install cleanly side-by-side with upstream FlorisBoard and Google Gboard using `org.akshar.keyboard` (and `org.akshar.keyboard.debug` for debug/alpha previews).

---

## Typing Modes & Flag Language Switch UX

Akshar replaces the monochrome Globe key on the bottom row with its **Flag Language Switch button** (`AksharSubtypeDisplay`) so multilingual typists always know which layout is active:

| Badge | Mode | Spacebar Label | Highlights |
| :---: | :--- | :--- | :--- |
| **`🇳🇵`** | **Traditional Nepali Bakaman** | `नेपाली (Bakaman)` | MPP/LTK Traditional 4-row layout + Preeti half-consonant shift variant (`nepali_bakaman_preeti`), popups, Danda (`।`), optional Preeti-order `ि` reordering, suggestions-only default |
| **`🇺🇸→🇳🇵`** | **Romanized Nepali** | `Romanized → नेपाली` | Real-time offline phonetic transliteration handling everyday chat variations (`chha`/`cha`/`xa → छ`, `hunchha`/`hunxa → हुन्छ`), English code-switching, and URL/email bypass |
| **`🇳🇵अ`** | **Direct Nepali Alphabet** | `नेपाली (Alphabet)` | Beginner-friendly Varnamala layout for children, elderly users, and casual typists |
| **`🇺🇸`** | **English QWERTY** | `English (US)` | SCOWL-backed prefix completions, bigram next-word predictions, and conservative autocorrection |

- **Tap** the Flag key to cycle through your enabled Akshar layouts.
- **Long-press** the Flag key to open Akshar's own flag-labeled Subtype Picker.
- **Long-press Spacebar** to open Android's System Keyboard Picker (`SHOW_INPUT_METHOD_PICKER`) to switch between different keyboard apps.

For end-user guides to each layout, see [Keyboard Layouts](Keyboard-Layouts), [Bakaman Keyboard](Bakaman-Keyboard), and [Romanized Nepali](Romanized-Nepali).

---

## Implemented Android Capabilities (Verified on `main`)

- **Devanagari Unicode Composition & Akshara Editing:** Step-wise matra/virama deletion that preserves atomic ZWJ emoji sequences, NFC normalization, canonical eyelash-ra (`र्‍`), and Devanagari akshara-aware cursor movement in the 4×4 `TextEditingPanel`.
- **Verified Open Dictionaries & Personal Dictionary:** 50,000-word Nepali lexicon (`ne_NP/akshar_ne_v1.tsv`, LibreOffice/MPP, LGPL-2.1) and 58,000-word English lexicon (`en_US/akshar_en_v1.tsv`, SCOWL permissive - replacing unattributed upstream `data.json`), bridged with Room & Android System User Dictionaries via `UserLexiconOverlay` (excluded from Android cloud backups). *(Frequencies in both imported datasets are provisional; see [Akshar Corpus](Akshar-Corpus).)*
- **Conservative Autocorrection & 1-Tap Undo:** Real `prefs.correction.autoCorrect` toggle (replacing upstream's placeholder toast), race-free 1-tap Backspace undo of auto-committed corrections/transliterations, and private-session-safe rejection learning.
- **Nepali Utilities Panel (`NepaliUtilitiesPanel`):** Bikram Sambat (1970–2100 BS) ↔ Gregorian date picker, categorized Nepali snippets, `१२३ ↔ 123` numeral converter, and clean-room Preeti ↔ Unicode text converter (zero proprietary `.ttf` fonts).
- **Offline Handwriting Pad (Experimental):** Pure-Kotlin `$P`-style multi-stroke Devanagari & English canvas recognizer (`StrokeTemplateHandwritingRecognizer`) with zero proprietary ML SDKs.
- **Themes, Window Modes & Nepali UI:** 4 original Akshar Snygg v2 themes (`Akshar Parchment Day`, `Akshar Himalayan Night`, `Akshar Rhododendron Day`, `Akshar AMOLED Night`) alongside upstream themes, floating/one-handed/resizable windowing (`ImeWindowController`), and complete Nepali companion app localization (`values-ne/strings.xml`, 1,015 entries).
- **Hardened Privacy & Security:** Clipboard capture, media cloning, and smartbar clipboard suggestions suppressed in Incognito, `IME_FLAG_NO_PERSONALIZED_LEARNING`, password/PIN fields, and `EXTRA_IS_SENSITIVE` (API 26–36); Zip-Slip and streamed Zip-Bomb limits in `ZipUtils`; `Devtools` routes and debug overlays gated behind `BuildConfig.DEBUG`.

---

## Planned Next Capabilities (Phases 4–8)

- Gesture / swipe typing tuned for English and Romanized Nepali (without interfering with Bakaman taps).
- Nepali Emoji Search via Unicode CLDR v48 `annotations/ne.xml`.
- Original openly licensed Nepali cultural sticker packs, custom sticker creator, and offline Devanagari text-to-sticker generator (SIL OFL-1.1 fonts).
- Stylish English Unicode text converter (with accessibility warnings and Devanagari guard) and opt-in pluggable translation / ad-free GIF providers (`full` flavor only).
- Native Swift/SwiftUI iOS keyboard extension & companion app (Phases 6–8).

---

## Related Wiki Pages & Source Links

- **Wiki:** [Getting Started](Getting-Started) · [Installation](Installation) · [Features](Features) · [Offline Privacy](Offline-Privacy) · [Akshar Engine](Akshar-Engine) · [Releases](Releases) · [Roadmap](Roadmap)
- **Repository:** [`app/`](https://github.com/Rajsitaula/akshar/tree/main/app) · [`specs/layouts/`](https://github.com/Rajsitaula/akshar/tree/main/specs/layouts) · [`docs/ARCHITECTURE.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/ARCHITECTURE.md) · [`docs/NEPALI_LAYOUTS.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/NEPALI_LAYOUTS.md) · [`docs/UI_UX_DESIGN.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/UI_UX_DESIGN.md)
