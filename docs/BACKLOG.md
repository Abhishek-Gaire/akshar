# Akshar (अक्षर) — Feature Inventory, Gap Matrix & Parallel Execution Backlog

> **Akshar (अक्षर)** — *"Your language. Your keyboard. Your privacy."*  
> Repository: `https://github.com/Rajsitaula/akshar`  
> Execution Model: **16 Parallel Workstreams** with strict module/file boundaries, shared Kotlin Multiplatform (`:core:nepali-linguistics`) engine, and milestone-gated delivery from Day 1 through Weeks 10–14.

---

## Epistemic Status Legend

| Tag | Meaning |
| --- | --- |
| **[VERIFIED BASELINE]** | Code-verified capability state in FlorisBoard commit `2a44855c7fcce943a2d3b2092fe45808037ad258`. |
| **[PLANNED / TARGET]** | Planned Akshar capability, milestone schedule, ownership boundary, or acceptance gate. |

---

## 1. Verified Baseline Feature Inventory (`2a44855c`) **[VERIFIED BASELINE]**

Every row below reflects direct source inspection of FlorisBoard `2a44855c` (no assumptions from README/marketing copy):

| Subsystem / Capability | Status in `2a44855c` | Code-Verified Evidence | Action for Akshar |
| --- | --- | --- | --- |
| **JSON Keyboard Layouts & Popup Mappings** | **Working** | `app/src/main/assets/ime/keyboard/org.florisboard.{layouts,localization}/` + `LayoutManager` | Reuse engine; add Nepali Bakaman, Nepali Romanized, Nepali symbols, currency sets (`रू`/`Rs.`) |
| **Snygg v2 Theming & Material You** | **Working** | `:lib:snygg`, `material-kolor 4.1.1`, `org.florisboard.themes/` | Reuse engine; ship Akshar signature & Nepali heritage themes |
| **Room Clipboard History (Text + Media)** | **Working** *(Security Gap)* | `ClipboardManager.kt`, `ClipboardHistoryDatabase`, `ClipboardMediaProvider`, `EXTRA_IS_SENSITIVE`, auto-expiry | Keep; **fix Gap #1** (suppress capture during Incognito & sensitive fields) |
| **CLDR v48 Emoji & Emoticons + Search** | **Working** | `assets/ime/media/emoji/*.txt`, `EmojiSuggestionProvider`, `emoticons.json` | Keep; add CLDR Unicode-3.0 attribution + Nepali emoji keyword index (`ne.txt`) |
| **Floating / One-Handed / Resize / Tablet Windowing** | **Working** | `ImeWindowController.kt`, `androidx.window:window-core` | Keep & test Devanagari scaling across all form factors |
| **Smartbar & QuickActions** | **Working** | `ime/smartbar/`, quick-action tiles & ribbon | Extend with Nepali mode toggle (`ने/En`), Bikram Sambat utility, sticker/translate/voice tiles |
| **AboutLibraries License UI & JetPref Settings** | **Working** | `mikepenz:aboutlibraries 14.0.1`, `jetpref 0.3.0`, `ThirdPartyLicensesScreen` | Fix `icu4c.json` typo, add CLDR/Akshar attributions, add Privacy Dashboard |
| **Hardware / Physical Keyboard Support** | **Working** | `PhysicalKeyboardScreen.kt` + key event mapping pipeline | Extend with Nepali Bakaman physical keyboard map |
| **Extension `.flex` Packaging** | **Working** *(Security Gap)* | `ExtensionManager.kt`, `ZipUtils.kt` | Keep; **fix Gap #2** (streaming Zip-Bomb guard, fail-closed Zip-Slip, SHA-256 verification) |
| **Direct Boot Awareness** | **Working** | `FlorisImeService` `android:directBootAware="true"` | Preserve |
| **`UserDictionary` Room Database** | **Partial / Unwired** | `UserDictionary.kt` (`floris_user_dictionary`) + `UserDictionaryScreen.kt` exist, but **unwired** from active NLP suggestions; backed up to cloud by default | Wire into Nepali/English `NlpManager` ranker; **exclude from cloud backup (Gap #3)** |
| **`NlpManager` & `LatinLanguageProvider`** | **Stubbed** | `LatinLanguageProvider.kt` loads unattributed `data.json` (49,981 words); `spell()` is a demo stub matching only `"typo"` / `"gerror"` | Replace `data.json` (license); build real Nepali + English Trie/FST + n-gram + spellcheck |
| **`HanShapeBasedLanguageProvider`** | **Flagged for Removal** | `han.sqlite3` (`7.1 MiB`) has conflicting Apache-2.0 vs GPL-3.0 / Boshiamy provenance | **Delete in Phase 1** (Days 2–7) |
| **Voice Input Key** | **External Switch Only** | Triggers external Android Voice IME switch only; no integrated `SpeechRecognizer` | Keep external switch for Offline Edition; add opt-in `SpeechRecognizer` (`ne-NP`) in Full Edition |
| **`:benchmark` Macrobenchmark Module** | **Disabled** | Directory `benchmark/` exists, but `//include(":benchmark")` is commented out in `settings.gradle.kts` | Re-enable & capture `2a44855c` baseline |
| **`GlideTypingManager`** | **Disabled / Unpolished** | `GlideTypingManager.kt` + `StatisticalGlideTypingClassifier.kt` exist, disabled/unready for production | Evaluate & enable English first, then Nepali Romanized swipe typing in Weeks 6–8 |
| **`:lib:native` Rust Stub** | **Stub** | `fl_native_rust` links `dummy` crate + `jni 0.21.1`; no active native feature | Drop stub in Phase 1 unless Rust NLP core is selected (if kept, add `cargo-deny` + attribution) |
| **Nepali Bakaman Layout** | **Absent** | None | Build in Days 2–7 (Alpha) |
| **Nepali Romanized Transliteration Engine** | **Absent** | None | Build in Days 2–7 (Alpha) → refine Week 2 |
| **Devanagari Unicode Composer & Grapheme Editor** | **Absent** | Standard Latin editor logic only | Build in Days 2–7 (Alpha) — 19 golden complex Nepali words + grapheme backspace |
| **Nepali Dictionary, N-Gram, Spellcheck & Code-Switching** | **Absent** | None | Build in Week 2 (Nepali Engine) + Week 3 (English + Mixed) |
| **Handwriting (`ne-NP` ML Kit Digital Ink)** | **Absent** | None | Build in Week 4 (Full Edition opt-in module ONLY) |
| **Offline Nepali Stickers, Text-to-Sticker & `GifProvider`** | **Absent** | None | Build in Week 5 (Offline Stickers first; `GifProvider` BYO-key abstraction) |
| **Translation Panel (IndicTrans2 / BYO-Key / LibreTranslate)** | **Absent** | None | Build in Weeks 6–8 (On-device MIT/CC-BY-4.0 primary + BYO-key Full Edition) |
| **Stylish Unicode Text & Nepali Utilities (BS Date, `रू`, Numerals)** | **Absent** | None | Build in Week 4 / Week 5 |
| **iOS Keyboard Extension & KMP Shared Core** | **Absent** | Android-only Gradle build | KMP `:core:nepali-linguistics` in Days 2–7; iOS Alpha Weeks 6–10; iOS Beta Weeks 10–14 |

---

## 2. Feature Gap Matrix & Accelerated Milestone Mapping **[PLANNED / TARGET]**

### Phase-to-Accelerated-Milestone Alignment

| Accelerated Milestone | Calendar Target | Corresponding Plan Phase(s) | Release Gate Deliverable |
| --- | --- | --- | --- |
| **M0 — Foundation & Audit** | **Day 1** | Phase 0 | Licensing, Threat Model, External Services, Testing & Backlog docs; `NOTICE`; `icu4c.json` typo fixed |
| **M1 — Android Alpha (Core Nepali)** | **Days 2–7** | Phase 1 | Complete Akshar rebrand; Offline/Full flavors; GPL `han.sqlite3` removed; Security Gaps #1–#5 fixed; `:core:nepali-linguistics` KMP core; Bakaman + Romanized v1 + Devanagari grapheme composer |
| **M2 — Nepali Linguistic Engine** | **Week 2** | Phase 2 | Verified Nepali frequency lexicon + n-grams + user dictionary wired + transliteration v2 (≥90% Top-1 target) + replacement open English wordlist (`data.json` removed) |
| **M3 — Bilingual Polish & Core UX** | **Week 3** | Phase 2–3 | Seamless Nepali–English code-switching, Smartbar polish, Nepali UI localization (`values-ne`), Privacy Dashboard, Nepali emoji search, `:benchmark` baseline |
| **M4 — Voice, Handwriting & Nepali Utilities** | **Week 4** | Phase 4 | Integrated `SpeechRecognizer` (`ne-NP`, Full opt-in) + offline fallback; ML Kit Digital Ink (`ne-NP`, Full opt-in); Bikram Sambat date/time, `रू`/`Rs.`, Nepali numerals, Stylish Unicode text |
| **M5 — Expressive & Themes** | **Week 5** | Phase 5 | Original offline Nepali cultural sticker packs (Dashain/Tihar/everyday), Offline Text-to-Sticker, Akshar & Nepali Heritage Snygg themes, `GifProvider` interface (off by default) |
| **M6 — Translation, Glide & Android 1.0 RC** | **Weeks 6–8** | Phase 6–7 | On-device IndicTrans2/OPUS-MT translation pack + BYO-key/LibreTranslate adapter, Glide typing polish, 15-app compatibility sign-off, F-Droid Offline & Play Full release candidates |
| **M7 — iOS Companion Alpha** | **Weeks 6–10 (iOS)** | Phase 8 | KMP `AksharCore.xcframework` consumed by SwiftUI host + `UIInputViewController` Keyboard Extension (Bakaman + Romanized + Devanagari within iOS 48 MB RAM budget) |
| **M8 — iOS Companion Beta & GA** | **Weeks 10–14 (iOS)** | Phase 9 | Nepali/English predictions, themes, Nepali utilities, privacy compliance, TestFlight & App Store submission |

### Comprehensive Feature Gap Matrix

| ID | Capability | Baseline (`2a44855c`) | Target Milestone | Phase | Owner WS | Hard Dependencies | Measurable Acceptance Criteria |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **FG-01** | Brand, Package, Manifest & Dual Flavor (`offline` / `full`) | Phase 0 working dev ID `org.akshar.keyboard.dev` & `ui://akshar/` set; single flavor | **Days 2–7** | Phase 1 | WS-01 | Day 1 Docs | Dual flavors (`offline`, `full`) configured; owner-approved production `applicationId` finalized; `offline` APK has 0 `INTERNET` permission |
| **FG-02** | License Cleanup (`han.sqlite3` delete, CLDR attribution, `data.json` replace, SBOM) | Conflicting/unattributed assets | **Days 2–7** / **Week 2** | Phase 1–2 | WS-13 | WS-01 | `han.sqlite3` gone (Alpha); `data.json` replaced with documented FOSS list (Week 2); CycloneDX SBOM builds |
| **FG-03** | Security Hardening (Clipboard Incognito, Zip-Bomb/Slip, Cloud Backup, Devtools Deep Link, Log Scrubber) | 5 verified gaps | **Days 2–7** | Phase 1 | WS-12 | WS-01 | All 5 security regression tests pass in CI |
| **FG-04** | Shared KMP `:core:nepali-linguistics` Module | Absent | **Days 2–7** | Phase 1 | WS-02 | WS-01 | Compiles JVM + iOS targets; `commonTest` passes in CI |
| **FG-05** | Devanagari Unicode Composer & Grapheme-Aware Editor | Absent | **Days 2–7** | Phase 1 | WS-02 | WS-04 | 19/19 golden complex Nepali words + pre-base `ि`, reph, `र्‍` ZWJ, backspace/cursor tests pass |
| **FG-06** | Nepali Traditional (Bakaman) On-Screen & Physical Layout | Absent | **Days 2–7** | Phase 1 | WS-03 | WS-02 | 100% key mapping test pass (Normal, Shift, Long-Press, Symbols, Hardware) |
| **FG-07** | Nepali Romanized Transliteration Engine (v1 → v2) | Absent | **Days 2–7** → **Week 2** | Phase 1–2 | WS-03 | WS-02, WS-04 | Alpha ≥80% Top-1; Week 2 ≥90% Top-1 / ≥97% Top-3; URL/email/password bypass 100% |
| **FG-08** | Nepali + English Trie/FST Lexicon, N-Gram & Spellcheck + `UserDictionary` Wiring | Stub `LatinLanguageProvider`, unwired Room DB | **Week 2** | Phase 2 | WS-04 | WS-02, WS-13 | `<30 ms` p95 suggestion latency; `<2%` false autocorrect; `≤8 MB` compressed assets; `UserDictionary` wired |
| **FG-09** | Mixed Nepali-English Code-Switching & Instant `ने/En` Toggle | Absent | **Week 3** | Phase 3 | WS-04, WS-05 | WS-03, WS-04 | Bilingual test sentences preserve English tokens cleanly without corrupting Devanagari |
| **FG-10** | Nepali UI Localization (`values-ne`), Onboarding & Privacy Dashboard | English/other locales only | **Week 3** | Phase 3 | WS-05 | WS-01, WS-12 | 100% core settings/onboarding strings translated to Nepali; Privacy Dashboard shows edition & offline proof |
| **FG-11** | Nepali Emoji Keyword Search (`ne.txt`) | 7 non-Nepali locales only | **Week 3** | Phase 3 | WS-05 | WS-04 | Searching Devanagari & Romanized Nepali keywords (`माया`, `खुसी`, `चिया`, `दशैं`) returns relevant emojis |
| **FG-12** | Voice Typing (`ne-NP` `SpeechRecognizer` + Offline Fallback) | External IME switch only | **Week 4** | Phase 4 | WS-06 | WS-01, WS-12 | Full Edition JIT `RECORD_AUDIO` + disclosure + visible indicator + fallback; Offline stays zero-`INTERNET` |
| **FG-13** | Handwriting (`ne-NP` ML Kit Digital Ink — Full Edition Opt-In Only) | Absent | **Week 4** | Phase 4 | WS-07 | WS-01, WS-13 | Isolated to `:feature:handwriting-mlkit` in `full` flavor only; ~20 MB opt-in download; absent from `offline` APK |
| **FG-14** | Nepali Utilities (Bikram Sambat Date/Time, `रू`/`Rs.`, Numeral Toggle, Stylish Unicode Text) | Absent | **Week 4** | Phase 4 | WS-08 | WS-02, WS-05 | Accurate BS ↔ AD conversion (1970–2100 BS verified); instant 1-tap insert from Smartbar |
| **FG-15** | Original Offline Nepali Stickers, Text-to-Sticker & `GifProvider` Interface | Absent | **Week 5** | Phase 5 | WS-09 | WS-01, WS-05 | ≥3 original Apache-2.0/CC-BY-4.0 cultural packs + offline Text-to-Sticker via `commitContent()`; `GifProvider` off by default, zero ads |
| **FG-16** | Akshar Signature & Nepali Heritage Snygg Themes | FlorisBoard default themes | **Week 5** | Phase 5 | WS-10 | WS-01 | ≥6 curated light/dark/AMOLED/Dhaka/Himalayan themes; screenshot-verified zero Devanagari clipping |
| **FG-17** | Privacy-First Translation Panel (On-Device IndicTrans2/OPUS-MT + BYO-Key / LibreTranslate) | Absent | **Weeks 6–8** | Phase 6 | WS-11 | WS-01, WS-12, WS-13 | Explicit box text ONLY transmitted; zero NLLB-200 (`CC BY-NC`) or unauthorized scraping |
| **FG-18** | Glide Typing Polish (English + Romanized Nepali) | Disabled stub | **Weeks 6–8** | Phase 6 | WS-04 | WS-08 | Opt-in gesture typing meeting `<16.6 ms` frame budget |
| **FG-19** | CI Pipeline, Macrobenchmarks (`:benchmark`), 15-App Compatibility & Release Engineering | Minimal `assembleDebug` CI; `:benchmark` disabled | **Days 2–7** → **Weeks 6–8** | Phase 1–7 | WS-14 | All Android WS | Full CI checks green; `<16.6 ms` keypress p95 vs `2a44855c` baseline; 15/15 apps verified |
| **FG-20** | iOS Shared XCFramework + Swift Keyboard Extension (Alpha → Beta) | Absent | **Weeks 6–10** → **10–14** | Phase 8–9 | WS-15, WS-16 | WS-02, WS-03, WS-04 | Runs under 48 MB iOS extension RAM cap; passes shared KMP Nepali golden suite; TestFlight ready |

---

## 3. 16 Parallel Workstreams Coordination Tracker **[PLANNED / TARGET]**

To allow multiple engineers or autonomous agents to execute in parallel with **zero merge conflicts**, every workstream owns strictly disjoint paths and integrates through frozen interface contracts.

### Parallel Dependency Graph

```mermaid
flowchart LR
    WS01["WS-01: Platform, Flavors & Rebrand"]
    WS02["WS-02: KMP Nepali Core & Devanagari Composer"]
    WS03["WS-03: Bakaman & Romanized Transliterator"]
    WS04["WS-04: Lexicon, N-Gram, Spellcheck & Glide"]
    WS05["WS-05: IME UX, Smartbar, Onboarding & L10n"]
    WS06["WS-06: Voice Typing (ne-NP)"]
    WS07["WS-07: Handwriting (ML Kit Full-Only)"]
    WS08["WS-08: Nepali Utilities & Stylish Text"]
    WS09["WS-09: Offline Stickers & GifProvider"]
    WS10["WS-10: Snygg Themes & Visual Polish"]
    WS11["WS-11: Translation Engine & Panel"]
    WS12["WS-12: Security & Privacy Hardening"]
    WS13["WS-13: Licensing, Provenance & SBOM"]
    WS14["WS-14: CI, Benchmarks & 15-App QA"]
    WS15["WS-15: iOS KMP Bridge & Host App"]
    WS16["WS-16: iOS Swift Keyboard Extension"]

    WS01 --> WS02
    WS01 --> WS05
    WS01 --> WS06
    WS01 --> WS07
    WS01 --> WS09
    WS01 --> WS10
    WS01 --> WS11
    WS01 --> WS12
    WS01 --> WS13
    WS01 --> WS14
    WS02 --> WS03
    WS02 --> WS04
    WS02 --> WS08
    WS03 --> WS04
    WS04 --> WS05
    WS02 --> WS15
    WS03 --> WS15
    WS04 --> WS15
    WS15 --> WS16
```

### Workstream Ownership, File Boundaries & Contracts

| WS | Workstream Name | Owned Modules / Directories (Exclusive Write Scope) | Git Branch / Worktree Pattern | Interface Contracts Published / Consumed |
| --- | --- | --- | --- | --- |
| **WS-01** | **Platform, Rebrand & Build Flavors** | `settings.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/{main,offline,full}/AndroidManifest.xml`, `app/src/main/res/mipmap*`, root `README.md` | `ws01/<task>` | Publishes `offline`/`full` flavor contract & `AksharBuildConfig` |
| **WS-02** | **KMP Nepali Core & Devanagari Composer** | `core/nepali-linguistics/src/{commonMain,commonTest}/.../devanagari/` & `.../api/` | `ws02/<task>` | Publishes `DevanagariComposer`, `GraphemeClusterEditor`, `NepaliEngineApi` |
| **WS-03** | **Bakaman Layout & Romanized Transliterator** | `core/nepali-linguistics/.../transliteration/`, `app/src/main/assets/ime/keyboard/org.akshar.layouts/` | `ws03/<task>` | Publishes `RomanizedTransliterator`, Bakaman JSON & hardware keymaps |
| **WS-04** | **Lexicon, N-Gram, Spellcheck & Glide** | `core/nepali-linguistics/.../lexicon/`, `app/.../ime/nlp/`, `app/src/main/assets/ime/dict/` | `ws04/<task>` | Consumes `NepaliEngineApi`; publishes `AksharNepaliNlpProvider`, `AksharEnglishNlpProvider` |
| **WS-05** | **IME UX, Smartbar, Onboarding, L10n & Emoji NE** | `app/.../app/setup/`, `app/.../app/settings/`, `app/.../ime/smartbar/`, `app/src/main/res/values-ne/`, `assets/ime/media/emoji/ne.txt` | `ws05/<task>` | Consumes NLP, Privacy, Utilities state flows |
| **WS-06** | **Voice Typing (`ne-NP`)** | `feature/voice/` (or `app/src/{offline,full}/kotlin/.../voice/`) | `ws06/<task>` | Publishes `VoiceInputProvider` (`OfflineExternalVoiceProvider` vs `FullSpeechRecognizerProvider`) |
| **WS-07** | **Handwriting Recognition (Full-Only)** | `feature/handwriting-mlkit/` (`fullImplementation` ONLY), `feature/handwriting-api/` | `ws07/<task>` | Publishes `HandwritingProvider` (No-op stub in `offline`, ML Kit in `full`) |
| **WS-08** | **Nepali Utilities & Stylish Unicode Text** | `core/nepali-linguistics/.../utilities/`, `app/.../ime/utilities/` | `ws08/<task>` | Publishes `BikramSambatCalendar`, `NepaliNumeralFormatter`, `StylishTextTransformer` |
| **WS-09** | **Offline Nepali Stickers, Text-to-Sticker & `GifProvider`** | `feature/expressive/`, `app/src/main/assets/ime/stickers/` | `ws09/<task>` | Publishes `StickerRepository`, `TextToStickerRenderer`, `GifProvider` (off by default) |
| **WS-10** | **Snygg Themes & Visual Polish** | `app/src/main/assets/ime/theme/org.akshar.themes/`, `lib/snygg/` enhancements | `ws10/<task>` | Publishes curated Akshar Snygg stylesheets |
| **WS-11** | **Privacy-First Translation Engine & Panel** | `feature/translation-api/`, `feature/translation-ondevice/`, `feature/translation-cloud/` (`full` only) | `ws11/<task>` | Publishes `TranslationProvider` (IndicTrans2/OPUS-MT + BYO-Key Google Cloud / LibreTranslate) |
| **WS-12** | **Security & Privacy Hardening** | `app/.../ime/clipboard/ClipboardManager.kt`, `app/.../lib/io/ZipUtils.kt`, `app/src/main/res/xml/{backup_rules,data_extraction_rules}.xml`, `app/.../lib/crashutility/`, `app/.../app/Routes.kt` deep-link guards | `ws12/<task>` | Publishes `SensitiveContextGuard`, `CrashReportSanitizer`, hardened `ZipUtils` |
| **WS-13** | **Licensing, Asset Provenance & SBOM** | `NOTICE`, `app/src/main/config/`, `docs/ASSET_PROVENANCE.json`, asset cleanup (`han.sqlite3` removal) | `ws13/<task>` | Publishes verified SBOM & license compliance scripts |
| **WS-14** | **CI, Macrobenchmarks & 15-App QA** | `.github/workflows/`, `benchmark/`, `app/src/test/.../security/ManifestAuditTest.kt` | `ws14/<task>` | Enforces all automated merge & release gates |
| **WS-15** | **iOS KMP Bridge & Companion Host App** | `ios/AksharHost/`, `core/nepali-linguistics/src/iosMain/` | `ws15/<task>` | Packages `AksharCore.xcframework` + iOS Settings/Onboarding |
| **WS-16** | **iOS Swift Keyboard Extension** | `ios/AksharKeyboardExtension/` | `ws16/<task>` | Consumes `AksharCore.xcframework` inside `UIInputViewController` (<48 MB RAM) |

### Git Worktree & Merge Coordination Protocol
1. Every workstream operates in an isolated Git worktree: `git worktree add ../wt-wsXX-slug -b wsXX/slug main`.
2. **Contract-First Rule**: Interface changes in `core/nepali-linguistics/.../api/` or `feature/*-api/` merge to `main` first via small, reviewable PRs before downstream consumers branch off them.
3. **Zero Cross-Boundary Edits**: An agent assigned to WS-03 MUST NOT edit `ClipboardManager.kt` (WS-12) or `app/build.gradle.kts` (WS-01) in the same PR. File a dependency ticket or rebase after the owning workstream merges.
4. **PR Merge Gate**: Green build (`offline` + `full`), unit/KMP tests, zero lint/security regressions, Apache-2.0 §4(b) modification header on any edited upstream file.

---

## 4. Prioritized Next-Sprint Backlog — Days 2–7 (M1 Android Alpha) **[PLANNED / TARGET]**

These granular tickets are sequenced for **immediate parallel execution** right after Phase 0 completes.

### Wave A — Day 2 Unblockers (Run Immediately in Parallel)

| Ticket | Priority | WS | Title & Concrete Deliverables | Target Files / Modules | Verification Gate |
| --- | --- | --- | --- | --- | --- |
| **AKSH-001** | **P0** | WS-01 | **Dual Edition Flavors (`offline` / `full`) & Final Brand Polish**: Add `flavorDimensions += "edition"` (`offline`, `full`) on top of Phase 0's `org.akshar.keyboard.dev` & `ui://akshar/` setup (ready to swap to owner-approved production `applicationId`), complete adaptive icons & remaining FlorisBoard resource/store URL cleanup, preserve upstream copyright notices. | `settings.gradle.kts`, `app/build.gradle.kts`, `app/src/{main,offline,full}/AndroidManifest.xml`, `app/src/main/res/values/strings.xml` | `./gradlew assembleOfflineDebug assembleFullDebug` succeeds |
| **AKSH-002** | **P0** | WS-13 | **Remove Flagged GPL/Boshiamy `han.sqlite3` & Complete Phase 1 Attribution Cleanup**: Delete `org.florisboard.hanshapebasedbasicpack/` (~7.1 MiB) and remove `HanShapeBasedLanguageProvider` registration; verify zero ICU4C native linkage & delete stale `icu4c.json` entries (building on Phase 0's `NOTICE`, `THIRD_PARTY_NOTICES.md`, `unicode-cldr.json`, `rust-jni.json`); decide & execute `:lib:native` dummy stub removal or `cargo-deny` CI enforcement. | `app/src/main/assets/ime/languagepack/org.florisboard.hanshapebasedbasicpack/`, `app/src/main/config/`, `NlpManager.kt` | APK size drops ~7 MB; `ThirdPartyLicensesScreen` renders CLDR v48 cleanly; build passes |
| **AKSH-003** | **P0** | WS-12 | **Fix Security Gap #1 — Suppress Clipboard Persistence in Incognito & Sensitive Fields**: Add `SensitiveContextGuard` checking manual Incognito + `InputAttributes` password/PIN/`IME_FLAG_NO_PERSONALIZED_LEARNING`; short-circuit `ClipboardManager.onPrimaryClipChanged()` so zero DB writes occur; enforce ephemeral RAM-only TTL for `EXTRA_IS_SENSITIVE`. | `app/.../ime/clipboard/ClipboardManager.kt`, `app/.../ime/editor/InputAttributes.kt`, new Kotest suite | New Kotest tests prove 0 Room DB inserts in Incognito & password fields |
| **AKSH-004** | **P0** | WS-12 | **Fix Security Gap #2 — Harden `ZipUtils.unzip()` Against Zip-Bomb & Zip-Slip**: Replace untrusted `srcEntry.size` check with streaming byte-counter (20 MB/file, 50 MB cumulative, 500 entries max, 100:1 ratio cap); fail closed & purge temp dir on traversal; reject executable extensions (`.dex`, `.so`, `.jar`, `.apk`, `.sh`); compute SHA-256 for import confirmation UI. | `app/.../lib/io/ZipUtils.kt`, `app/.../lib/ext/ExtensionManager.kt`, new adversarial Kotest suite | Adversarial Zip-Slip / Zip-Bomb / `.dex` tests reject and leave 0 temp files |
| **AKSH-005** | **P1** | WS-12 | **Fix Security Gaps #3, #4, #5 — Cloud Backup Exclusion, Devtools Deep-Link Lock & Crash Sanitizer**: Add API 31+ `data_extraction_rules.xml` + update `backup_rules.xml` excluding `floris_user_dictionary` and clipboard DBs from cloud backup; strip `Devtools.*` deep links in non-debug builds (`Routes.kt`); add `CrashReportSanitizer` & zero-keystroke logging policy. | `app/src/main/res/xml/{backup_rules,data_extraction_rules}.xml`, `app/.../app/Routes.kt`, `app/.../lib/crashutility/` | Unit/XML verification tests pass |
| **AKSH-006** | **P0** | WS-02 | **Bootstrap KMP `:core:nepali-linguistics` Module & Public Interfaces**: Add Kotlin Multiplatform module (`jvm` + `iosArm64` + `iosSimulatorArm64`) with `DevanagariComposer`, `GraphemeClusterEditor`, `RomanizedTransliterator`, and `LexiconEngine` interfaces + Kotest/kotlin-test harness. | `core/nepali-linguistics/build.gradle.kts`, `core/nepali-linguistics/src/commonMain/...` | `./gradlew :core:nepali-linguistics:jvmTest` passes |
| **AKSH-007** | **P0** | WS-14 | **Upgrade GitHub Actions CI + Merged-Manifest Offline Permission Gate**: Expand `.github/workflows/android.yml` to build both flavors, run JVM + KMP unit tests + Kover, run Android Lint, and run automated `ManifestAuditTest` asserting zero `INTERNET` permission in `offline` merged manifest; re-enable `:benchmark` module in `settings.gradle.kts`. | `.github/workflows/android.yml`, `app/src/test/.../ManifestAuditTest.kt`, `settings.gradle.kts` | CI workflow passes end-to-end on PR |

### Wave B — Days 3–5 Core Nepali Engine & Layouts (Parallel After Wave A Contracts)

| Ticket | Priority | WS | Title & Concrete Deliverables | Target Files / Modules | Verification Gate |
| --- | --- | --- | --- | --- | --- |
| **AKSH-008** | **P0** | WS-02 | **Devanagari Unicode Composer & Grapheme-Aware Backspace/Cursor Engine**: Implement canonical logical-order composition for pre-base `ि` (`U+093F`), reph (`र्+C`), rakar (`C+्र`), eyelash-ra (`र्‍` `U+0930 U+094D U+200D`), halanta conjuncts, ZWJ/ZWNJ, and grapheme-cluster deletion (leaving zero dangling ZWJ/matras). | `core/nepali-linguistics/.../devanagari/` | 19/19 golden Nepali complex words + Kotest property fuzzing pass 100% |
| **AKSH-009** | **P0** | WS-03 | **Nepali Traditional (Bakaman) On-Screen & Physical Keyboard Layout**: Author canonical Nepali Bakaman JSON layouts (Normal, Shift, Symbols, Nepali/ASCII digits, `रू`/`Rs.` currency set, popup mappings) and physical hardware keymap + wire into Akshar subtype defaults. | `app/src/main/assets/ime/keyboard/org.akshar.layouts/`, `core/nepali-linguistics/.../bakaman/` | Exhaustive every-key mapping unit test passes 100% |
| **AKSH-010** | **P0** | WS-03 | **Nepali Romanized Phonetic Transliteration Engine v1**: Implement deterministic phonetic FST/rule-based + ambiguity-expansion transliterator (`namaste → नमस्ते`, `kathmandu → काठमाडौं`, `x/chh`, `v/bh`, `ksh/gy/shr`, `rri`, eyelash-ra `garyo → गर्‍यो`), strict URL/email/hashtag/password bypass, returning ranked Top-5 candidates in `<10 ms`. | `core/nepali-linguistics/.../transliteration/`, `transliteration_golden.json` | ≥80% Top-1 / ≥95% Top-3 on Alpha golden suite; 100% URL/email bypass |
| **AKSH-011** | **P0** | WS-04 | **Wire `:core:nepali-linguistics` into Android IME Editor & `NlpManager`**: Connect `DevanagariComposer` and `RomanizedTransliterator` to `EditorInstance` / `FlorisImeService` composing span lifecycle + Smartbar candidate bar with instant Latin verbatim chip (preserving English words cleanly). | `app/.../ime/nlp/nepali/`, `app/.../ime/editor/` | Integration unit tests with fake `InputConnection` pass |
| **AKSH-012** | **P1** | WS-05 | **Nepali-First Default Subtypes & 1-Tap `ने / रो / En` Switcher**: Configure first-run defaults (Nepali Bakaman + Nepali Romanized + English), add clear mode indicator on spacebar/Smartbar, and update Setup screen branding to Akshar. | `app/.../app/setup/`, `app/.../ime/smartbar/`, `app/src/main/res/values/` | Setup flow boots directly to Nepali-ready keyboard |

### Wave C — Days 6–7 Alpha Stabilization & Week 2 Handoff

| Ticket | Priority | WS | Title & Concrete Deliverables | Target Files / Modules | Verification Gate |
| --- | --- | --- | --- | --- | --- |
| **AKSH-013** | **P0** | WS-14 | **Alpha End-to-End Verification & Device Smoke Run**: Execute full Kotest + KMP + Security + Manifest suites, build `akshar-offline-alpha.apk` & `akshar-full-alpha.apk`, run smoke checklist across `EditText`, Compose `TextField`, Chrome, and WhatsApp on a physical Android device; log real latency measurements. | `docs/BENCHMARKS.md` (initial real measurements), CI release draft | Zero P0 crashes; Bakaman & Romanized typing verified on real phone |
| **AKSH-014** | **P1** | WS-13 / WS-04 | **Prep Week 2 Verified Open Lexicon Pipeline**: Audit & select permissively licensed Nepali corpus + replacement English wordlist (replacing unattributed `data.json`), define frozen 80/10/10 train/val/test split with SHA-256 manifest, and author binary Trie/FST compiler script. | `utils/lexicon-builder/`, `docs/ASSET_PROVENANCE.json` | Schema & license validation pass; zero unattributed corpora admitted |

---

## 5. Sprint Exit Criteria for M1 (Android Alpha — Day 7)

M1 Android Alpha is **DONE** only when ALL of the following hold simultaneously:
1. Both `offline` and `full` APKs build cleanly in CI under Akshar branding with zero FlorisBoard trademark conflicts and proper Apache-2.0 §4(b) + `NOTICE` compliance.
2. `han.sqlite3` (GPL/Boshiamy risk) is completely removed from the repository.
3. Security Gaps #1–#5 (Incognito/sensitive clipboard capture, Zip-Bomb/Zip-Slip, Cloud Backup dictionary exclusion, Release devtools deep-link restriction, Crash sanitizer) are fixed and covered by passing automated tests.
4. `ManifestAuditTest` proves **zero `android.permission.INTERNET`** in the `offline` APK.
5. `:core:nepali-linguistics` KMP module passes 100% of the **19 complex Nepali Devanagari words**, grapheme-aware backspace tests, exhaustive Bakaman keymap tests, and Alpha Romanized transliteration golden tests (`≥80%` Top-1).
6. Real typing verified on an Android device with honest, reproducible performance notes.
