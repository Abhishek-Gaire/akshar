# Akshar System Architecture

This document defines the verified baseline architecture inherited from FlorisBoard (`2a44855c`) and the target modular architecture for **Akshar (अक्षर)** - *"Your language. Your keyboard. Your privacy."*

Every section explicitly distinguishes **Verified Current State** (confirmed in this repository) from **Planned Akshar Target Architecture**.

- **Related ADRs**: [ADR-0001 (Upstream Base)](./adr/0001-upstream-base-selection.md), [ADR-0002 (Shared KMP Core)](./adr/0002-shared-cross-platform-linguistic-core.md), [ADR-0003 (Branding & Coexistence)](./adr/0003-branding-and-coexistence.md), [ADR-0004 (Offline vs Full Variants)](./adr/0004-distribution-variants-offline-vs-full.md)
- **Related Guides**: [UPSTREAM.md](./UPSTREAM.md), [IOS.md](./IOS.md), [COMPATIBILITY.md](./COMPATIBILITY.md), [UI_UX_DESIGN.md](./UI_UX_DESIGN.md)

---

## 1. Architectural Principles

1. **Privacy-First by Construction**: Core typing, Nepali layouts, Devanagari composition, dictionaries, predictions, clipboard, emoji, static/text stickers, themes, and Bikram Sambat utilities execute **100% locally offline** with zero `INTERNET` permission in the `offline` flavor ([ADR-0004](./adr/0004-distribution-variants-offline-vs-full.md)). Both `offline` and `full` flavors strictly prohibit ads, tracking, and keystroke telemetry.
2. **Nepali-First Linguistic Fidelity**: Devanagari conjuncts, halanta composition, Bakaman/Traditional, Romanized phonetic transliteration, Direct Alphabet, and bilingual Nepali–English code-switching are first-class architectural primitives - not bolted-on afterthoughts.
3. **Platform-Shell vs. Linguistic-Core Separation**: All platform-independent Nepali linguistic logic lives in a shared Kotlin Multiplatform module (`:core:nepali-linguistics`, [ADR-0002](./adr/0002-shared-cross-platform-linguistic-core.md)), keeping Android IME services and the planned iOS `UIInputViewController` thin and synchronized.
4. **Low-Latency Keystroke Critical Path**: The key-tap -> composition -> `InputConnection` commit path must never block on disk I/O, network I/O, or heavy heap allocations.
5. **Data-Driven Extensibility (Zero Arbitrary Code Execution)**: Layouts, themes (Snygg v2 JSON), and language packs are declarative data formats validated on load - never dynamically executed scripts or dex payloads.
6. **Upstream-Friendly Boundaries**: Retaining existing internal Kotlin package paths (`dev.patrickgold.florisboard`) in derived `:app` files while placing new Akshar modules under `org.akshar.*` preserves clean cherry-picking from upstream ([ADR-0003](./adr/0003-branding-and-coexistence.md)).

---

## 2. Verified Current Repository Module Map (`2a44855c`)

Audited directly from [settings.gradle.kts](../settings.gradle.kts), [app/build.gradle.kts](../app/build.gradle.kts), [lib/native/build.gradle.kts](../lib/native/build.gradle.kts), and [benchmark/build.gradle.kts](../benchmark/build.gradle.kts):

| Module | Status in `settings.gradle.kts` | Namespace / Role | Verified Responsibilities & Engineering Notes |
| :--- | :--- | :--- | :--- |
| **`:app`** | Active | `dev.patrickgold.florisboard` (production `applicationId` configured as `org.projectakshar.keyboard` via `projectApplicationId`) | Android IME (`FlorisImeService`), spellchecker (`FlorisSpellCheckerService`), Jetpack Compose companion app (`FlorisAppActivity`), Room DBs (clipboard & user dictionary), `JetPref` datastore, `NlpManager`, `LayoutManager`, `KeyboardManager`, `EditorInstance`, `ImeWindowController`, `ThemeManager`, `ExtensionManager`, `FlorisEmojiCompat`. |
| **`:lib:android`** | Active | Android utility library | Android SDK version guards, system service wrappers (vibrator, clipboard, package manager helpers). |
| **`:lib:color`** | Active | Color & palette engine | Color models, WCAG/tonal utilities, Material You dynamic palette generation via `material-kolor` (`4.1.1`). |
| **`:lib:compose`** | Active | Compose UI primitives | Shared Compose components, modifiers, and geometry helpers used by both IME views and companion settings screens. |
| **`:lib:kotlin`** | Active | Pure Kotlin JVM library | Concurrency/locks, Kotlin Flow helpers, MIME/file/string utilities with zero Android SDK dependency. |
| **`:lib:native` + `libnative/dummy/`** | Active (Stub Only) | `org.florisboard.libnative` (`libfl_native.so`) | CMake (`4.1.2`) + NDK (`29.0.14206865`) + Rust (`1.93.0`) JNI bridge. **Verified finding**: currently exposes only a 3-line stub `dummyAdd(a, b) = a + b` ([libnative/dummy/src/lib.rs](../libnative/dummy/src/lib.rs)) loaded in `FlorisApplication.kt`. **Actionable architectural option**: either retain as a dormant hook for future native FST acceleration if benchmarks ever require it, OR remove `:lib:native` to eliminate NDK/CMake/Rust build complexity and simplify F-Droid reproducible builds. |
| **`:lib:snygg`** | Active | `org.florisboard.lib.snygg` | Snygg v2 CSS-like JSON stylesheet engine (`SnyggStylesheet`, `SnyggRule`, `SnyggPropertySet`, `SnyggTheme`) + Compose themed widgets. Strictly data-driven; zero executable code. |
| **`:benchmark`** | **Commented Out** (`//include(":benchmark")`) | `dev.patrickgold.florisboard.benchmark` | AndroidX Macrobenchmark module. **Verified finding**: currently pins `compileSdk = 34`, `targetSdk = 34`, `minSdk = 24`, Java 8 (`benchmark/build.gradle.kts`). Must be upgraded to `compileSdk = 36`, `targetSdk = 36`, JVM 11, and AGP `9.0.0` before running startup/frame benchmarks or Baseline Profile generation. |

---

## 3. Target Akshar Modular Architecture (Planned)

Akshar builds directly on the verified baseline by adding a pure Kotlin Multiplatform linguistic core and isolating optional online/ML capabilities into flavor-wired feature modules.

```mermaid
flowchart TD
    subgraph Platforms["Platform Shells"]
        AndroidIME["Android :app (FlorisImeService + FlorisAppActivity)"]
        iOSShell["iOS Shell, early prototype (Swift UIInputViewController + SwiftUI App)"]
    end

    subgraph SharedCore["Shared Cross-Platform Linguistic Core (KMP)"]
        KMP[":core:nepali-linguistics (org.akshar.linguistics, commonMain)"]
        KMP --> Layouts["Nepali Layout Specs (Bakaman, Romanized, Direct)"]
        KMP --> Composer["Devanagari Unicode Composer & Normalizer"]
        KMP --> Translit["Romanized Phonetic Transliterator"]
        KMP --> Lexicon["Compact Trie/FST Lexicon, Prediction & Autocorrect"]
        KMP --> Utilities["Nepali Emoji Search, Stylish Text, BS Calendar & Numerals"]
    end

    subgraph SupportLibs["Verified Support Libraries"]
        Snygg[":lib:snygg (Snygg v2 Theme Engine)"]
        ComposeLib[":lib:compose + :lib:color"]
        SysLib[":lib:android + :lib:kotlin"]
    end

    subgraph OptionalFeatures["Optional Isolated Feature Modules (full Flavor Only)"]
        FVoice[":feature:voice (SpeechRecognizer ne-NP, Opt-In)"]
        FHandwriting[":feature:handwriting (ML Kit Digital Ink, Opt-In)"]
        FTrans[":feature:translation (Pluggable Providers, Opt-In)"]
        FMedia[":feature:media (GIF Provider + MediaPipe Face Landmarker, Opt-In)"]
    end

    AndroidIME --> KMP
    AndroidIME --> Snygg
    AndroidIME --> ComposeLib
    AndroidIME --> SysLib
    AndroidIME -. "Wired in full flavor only (no-op stubs in offline)" .-> OptionalFeatures

    iOSShell -->|"XCFramework"| KMP
```

### Planned Module Responsibilities

| Planned Module | Target Flavor(s) | Package Namespace | Responsibility |
| :--- | :--- | :--- | :--- |
| **`:core:nepali-linguistics`** | `offline`, `full`, iOS XCFramework | `org.akshar.linguistics` | Zero-dependency (pure KMP) Nepali layout metadata, Devanagari composition, Romanized transliteration, compact dictionary/FST, next-word prediction, conservative autocorrection, Nepali/English emoji search metadata, stylish Unicode text, Bikram Sambat calendar & numeral utilities. |
| **`:feature:voice`** | `full` only (system handoff stub in `offline`) | `org.akshar.feature.voice` | Optional Android `SpeechRecognizer` (`ne-NP`) integration behind explicit user opt-in and transparent microphone/network disclosure. |
| **`:feature:handwriting`** | `full` only | `org.akshar.feature.handwriting` | Optional Devanagari handwriting canvas + on-demand downloadable recognizer (e.g., ML Kit Digital Ink) isolated behind an Akshar `HandwritingProvider` interface. |
| **`:feature:translation`** | `full` only | `org.akshar.feature.translation` | Optional pluggable translation provider interface (`TranslationProvider`) for user-triggered Nepali <-> English translation; never invoked automatically or in private fields. |
| **`:feature:media`** | `full` only | `org.akshar.feature.media` | Optional GIF search provider (opt-in, query-only, zero prefetch) and optional on-device MediaPipe Face Landmarker effects (local inference only, zero frame uploads). |

---

## 4. Keystroke-to-Commit Runtime Pipeline (Android IME)

Every touch event passes through a tightly bounded runtime pipeline inside `FlorisImeService` to guarantee crisp visual feedback and accurate Devanagari output.

```mermaid
sequenceDiagram
    participant User as User Touch
    participant UI as TextKeyboardLayout (Compose + Snygg)
    participant KM as KeyboardManager & LayoutManager
    participant Core as Composer & :core:nepali-linguistics
    participant EI as EditorInstance (InputConnection)
    participant NLP as NlpManager & DictionaryManager
    participant Bar as Smartbar Candidates UI

    User->>UI: Tap / Long-Press / Swipe key
    UI->>KM: Dispatch TextKeyData / MultiTextKeyData / Popup action
    KM->>Core: Compose Devanagari / Transliterate Romanized token
    Core-->>KM: Action (charsToDelete, composedUnicodeText)
    KM->>EI: commitText / setComposingText (batch edit)
    EI->>EI: Sync EditorContent & cursor context
    EI-->>NLP: Content changed event (async coroutine, Default dispatcher)
    NLP->>Core: Query trie/FST + transliteration candidates + user dictionary
    Core-->>NLP: Ranked SuggestionCandidate list (respecting incognito flag)
    NLP-->>Bar: StateFlow update (candidates + emoji matches)
```

### Key Runtime Characteristics
- **Verified Layout Primitives** ([TextKeyData.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/text/keyboard/TextKeyData.kt), [KeyData.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/keyboard/KeyData.kt), [LayoutType.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/keyboard/LayoutType.kt)):
  - `MultiTextKeyData`: emits multi-codepoint sequences in a single key tap - essential for Devanagari conjuncts like `क्ष` (`[2325, 2381, 2359]`), `त्र`, and `ज्ञ` (`[2332, 2381, 2334]`), already proven in upstream's [hindi_in.json](../app/src/main/assets/ime/keyboard/org.florisboard.layouts/layouts/characters/hindi_in.json).
  - `CaseSelector`: maps normal vs Shift key outputs cleanly for Bakaman and Direct Alphabet secondary consonants/vowels/matras.
  - `PopupMappingComponent`: powers long-press variant popups (e.g., vowel signs, nukta forms, Nepali punctuation, Devanagari numerals).
  - `charactersMod` (`LayoutType.CHARACTERS_MOD`): defines modifier/functional key overlays around character grids.
- **Verified Composer Hook** ([Composer.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/text/composing/Composer.kt)):
  - `Composer.getActions(precedingText, toInsert)` returns `Pair<Int, String>` (`charsToDelete to replacementText`), supporting both declarative `WithRules` maps and custom Kotlin implementations (such as an Akshar `DevanagariComposer` / `NepaliRomanizedComposer` delegating to `:core:nepali-linguistics`).
- **Verified NLP Hook** ([NlpProviders.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/nlp/NlpProviders.kt), [NlpManager.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/nlp/NlpManager.kt)):
  - `SuggestionProvider` and `SpellingProvider` run asynchronously under `NlpManager` coroutines and receive `isPrivateSession: Boolean`, ensuring incognito/password sessions are strictly read-only.

---

## 5. Core Subsystems Breakdown

| Subsystem | Verified Upstream Components (`2a44855c`) | Planned Akshar Extensions |
| :--- | :--- | :--- |
| **Input & Layouts** | `LayoutManager`, `KeyboardManager`, `TextKeyboardLayout`, `TextKeyData`, `MultiTextKeyData`, `CaseSelector`, `PopupMappingComponent`, `SwipeGesture`, `GlideTypingManager`, `SubtypeEditorScreen` | Bundle first-class Nepali layouts (`nepali_bakaman`, `nepali_romanized`, `nepali_direct`) alongside English QWERTY; seamless one-tap mode switching; Devanagari grapheme-aware backspace. |
| **NLP & Dictionaries** | `NlpManager`, `NlpProviders`, `DictionaryManager`, `UserDictionary` (Room DB), `FlorisSpellCheckerService` | Implement `NepaliSuggestionProvider` & `NepaliSpellingProvider` backed by `:core:nepali-linguistics` compact binary trie/FST + bilingual Nepali/English code-switching support. |
| **Editor Bridge** | `EditorInstance`, `AbstractEditorInstance`, `FlorisEditorInfo`, `InputAttributes`, `InputConnectionCompat.commitContent()` | Cherry-pick `#3384` web editor fixes; add MIME capability probing before rich media commits; enforce Devanagari composing-span integrity across EditText/Compose/WebView. |
| **Windowing & Form Factors** | `ImeWindowController`, `ImeWindowMode` (`FIXED`: `NORMAL`/`COMPACT`, `FLOATING`: `NORMAL`), `ImeFormFactor` (`PHONE_PORTRAIT`..`DESKTOP`), `ImeInsets`, `ImeSystemUi` | Preserve full floating/one-handed/resizable windowing; refine edge-to-edge inset handling (API 35–36), foldable transitions, and tablet ergonomics ([COMPATIBILITY.md](./COMPATIBILITY.md)). |
| **Theming & Extensions** | `:lib:snygg` (Snygg v2), `ThemeManager`, `ExtensionManager`, `ExtensionValidation`, `org.florisboard.themes` | Ship original Akshar free theme pack (`org.akshar.themes`: Parchment, Himalayan Night, AMOLED, Material You, Monochrome, Pastel, Gradient) + SIL OFL Devanagari font pairing ([UI_UX_DESIGN.md](./UI_UX_DESIGN.md)). |
| **Smartbar & Toolbar** | `QuickAction`, `QuickActionArrangement`, `QuickActionsRow`, `QuickActionsOverflowPanel`, `QuickActionsEditorPanel` | Progressive-disclosure default row (4–5 primary actions + expandable overflow), reorder/pin/hide editor, quick entries for BS Date Converter, Stylish Text, and Nepali mode toggle. |
| **Clipboard & Media** | `ClipboardManager`, `ClipboardDatabase` (Room), `ClipboardMediaProvider`, `FlorisCopyToClipboardActivity`, `EmojiPaletteView`, `FlorisEmojiCompat`, CLDR v48 emoji assets | Cherry-pick `#3303`, `#3375`, `#3378`; add Nepali + Romanized emoji search index; add offline static & custom text stickers; guard media insertion by target MIME support. |
| **Companion App & Storage** | `FlorisAppActivity`, `JetPref` datastore + KSP processor, `SetupScreen`, `HomeScreen`, backup/restore screens | Bilingual Nepali (`ne`) + English (`en`) UI; guided onboarding wizard with transparent privacy explainer; backup/restore including user dictionary & custom themes. |

---

## 6. Privacy & Security Architecture Boundaries

Akshar enforces privacy through **technical boundaries**, not merely policy text:

1. **Incognito & Password Field Hard-Stop**:
   - `InputAttributes` and `FlorisEditorInfo` inspect Android `EditorInfo.inputType` (password, visible password, web password, PIN) and `IME_FLAG_NO_PERSONALIZED_LEARNING` (browser incognito, private chats), plus manual user incognito mode (`IncognitoMode`).
   - When active: `isPrivateSession = true` propagates to `NlpManager` (zero dictionary learning, zero frequency updates), clipboard history pauses recording, and all optional online tools in the `full` flavor are disabled.
2. **OS-Enforced Network Isolation (`offline` Flavor)**:
   - The `offline` flavor omits `android.permission.INTERNET` and `ACCESS_NETWORK_STATE` from its merged manifest, verified automatically in CI ([ADR-0004](./adr/0004-distribution-variants-offline-vs-full.md)). Even a coding bug cannot open a socket.
3. **Explicit Opt-In Isolation (`full` Flavor)**:
   - Network-capable or model-download providers live exclusively inside `:feature:*` modules, default to **OFF**, require explicit user consent with clear data-flow explanation, and execute only on direct user invocation (never background keystroke streaming).
4. **Local-Only Persistence & Scoped Backup**:
   - Clipboard history (`ClipboardDatabase`) and learned user words (`UserDictionary`) reside exclusively in app-private storage (`Context.getDatabasePath` / `filesDir`).
   - Sensitive clipboard items (`ClipDescription.EXTRA_IS_SENSITIVE` on Android 13+) are masked/excluded according to user preference.
   - `app/src/main/res/xml/backup_rules.xml` is audited so sensitive clipboard entries are never leaked unexpectedly to cloud backup providers.
5. **Safe Data-Driven Extensions**:
   - Snygg themes and keyboard/language extensions are pure JSON/binary data assets validated by `ExtensionValidation`. No JavaScript, Lua, or dynamic DEX execution is permitted.

---

## 7. Performance, Memory & Benchmarking Targets

> [!NOTE]
> The numbers below are **Engineering Targets** (not yet measured on Akshar's Nepali modules). They will be enforced once `:benchmark` is upgraded from `compileSdk = 34` to `compileSdk = 36` / AGP `9.0.0` and re-enabled in [settings.gradle.kts](../settings.gradle.kts).

| Metric | Target | Measurement Plan |
| :--- | :--- | :--- |
| **Key Tap -> Visual Feedback** | `< 16 ms` (60 fps; `< 8.3 ms` on 120 Hz panels) | AndroidX Macrobenchmark `FrameTimingMetric` + Compose layout inspector |
| **Devanagari Composition / Romanized Transliteration** | `< 5 ms` p95 (pure deterministic composition), `< 30 ms` p95 (ranked lexicon suggestions) | Kotest/JMH microbenchmarks + low-end Android device trace (2–4 GB RAM) |
| **IME Cold Start (First `onStartInputView`)** | `< 250 ms` on mid-range, `< 400 ms` on low-end devices | Macrobenchmark `StartupTimingMetric` + `androidx.profileinstaller` Baseline Profiles |
| **Android IME Steady-State RAM (PSS)** | `< 70 MB` active typing (excluding lazily opened media panels) | `dumpsys meminfo` on Android 10–16 devices (2–4 GB RAM tier) |
| **Shared KMP Core + Lexicon Footprint** | `<= 10–15 MB` RSS (mmap/binary trie) | JVM + iOS Instruments Allocations/VM Tracker (critical for iOS Jetsam limit) |
| **Release APK Size (`offline` universal / per-ABI)** | Keep lean via R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) + compact binary tries | CI APK size tracking per commit |

### Immediate Pre-Benchmark Engineering Tasks
1. Modernize [benchmark/build.gradle.kts](../benchmark/build.gradle.kts) to `compileSdk = 36`, `targetSdk = 36`, JVM 11, and AGP `9.0.0`, then re-enable `include(":benchmark")` in [settings.gradle.kts](../settings.gradle.kts).
2. Decide on `:lib:native` (`dummyAdd` stub): remove if pure KMP satisfies all latency/memory targets, eliminating NDK/CMake/Rust build time and binary overhead.
3. Audit `FlorisEmojiCompat` dual-instance memory usage (flagged in existing upstream `TODO` comments inside [FlorisEmojiCompat.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/media/emoji/FlorisEmojiCompat.kt)).
