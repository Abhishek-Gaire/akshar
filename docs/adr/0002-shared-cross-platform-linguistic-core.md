# ADR-0002: Shared Cross-Platform Linguistic Core (`:core:nepali-linguistics` in Kotlin Multiplatform)

- **Status**: Accepted
- **Date**: 2026-12-19
- **Deciders**: Akshar Architecture & Platform Engineering
- **Related Docs**: [ARCHITECTURE.md](../ARCHITECTURE.md), [IOS.md](../IOS.md), [ADR-0001](./0001-upstream-base-selection.md), [ADR-0004](./0004-distribution-variants-offline-vs-full.md)

---

## Context

Akshar launches on Android first, with iOS planned as a native Swift `UIInputViewController` keyboard extension plus SwiftUI companion app (see [IOS.md](../IOS.md)). Across both platforms, Nepali typing quality depends on exact, deterministic linguistic behavior:

1. **Nepali Layout Specifications & Key Mappings**: Bakaman/Traditional, Romanized phonetic, and Direct Alphabet (कखग) definitions and metadata.
2. **Devanagari Unicode Composition & Normalization**: Halanta/virama (`्`, U+094D) conjunct formation, half-forms, reph/rafar (`र` forms), matra attachment rules, chandrabindu (`ँ`) vs anusvara (`ं`), nukta handling, grapheme-aware backspace, and NFC normalization.
3. **Romanized Phonetic Transliteration**: Deterministic + ranked candidate generation (e.g., `namaste` -> `नमस्ते`, `nepal` -> `नेपाल`, `kasto` -> `कस्तो`, handling ambiguity such as `ta`/`Ta` -> `त`/`ट`, `sa`/`sha`/`Sha` -> `स`/`श`/`ष`).
4. **Compact Dictionary, Prefix Search & Prediction**: Memory-compact trie/FST lexicon lookup, bigram/trigram next-word prediction, user-learned local frequency weighting (strictly opt-in/on-device, disabled in incognito/private sessions), and conservative autocorrection that never corrupts valid Nepali words or Romanized English code-switching.
5. **Nepali Emoji Search & Stylish Unicode Text**: Bilingual Nepali (Devanagari + Romanized) and English emoji keyword lookup, plus Unicode stylish text transformations.
6. **Nepali Utilities**: Bikram Sambat (BS) <-> Gregorian (AD) calendar conversion, Nepali numeral conversion (`०-९` <-> `0-9`), and date/number helpers.

Reimplementing these algorithms independently in Kotlin (Android) and Swift (iOS) would inevitably introduce behavioral drift in conjuncts, transliteration ranking, and autocorrection, while doubling maintenance and QA effort.

---

## Verified Findings vs. Assumptions & Targets

### Verified Findings (Repository & Toolchain)
- The Android codebase runs on **Kotlin `2.3.20`**, **`kotlinx-serialization-json 1.11.0`**, **`kotlinx-coroutines 1.10.2`**, and **Kotest `6.1.11`** ([gradle/libs.versions.toml](../../gradle/libs.versions.toml)).
- Upstream includes `:lib:native` + `libnative/dummy/`, a CMake + Rust (`1.93.0`) + NDK (`29.0.14206865`) JNI bridge compiling `libfl_native.so` ([lib/native/build.gradle.kts](../../lib/native/build.gradle.kts)). Verified inspection of [libnative/dummy/src/lib.rs](../../libnative/dummy/src/lib.rs) and [lib/native/src/main/rust/src/lib.rs](../../lib/native/src/main/rust/src/lib.rs) confirms it currently exposes only a 3-line stub `dummyAdd(a, b) = a + b` invoked during startup in `FlorisApplication.kt`.
- The Android IME exposes clean Kotlin NLP and composition extension points: `NlpProvider`, `SuggestionProvider`, `SpellingProvider` ([NlpProviders.kt](../../app/src/main/kotlin/dev/patrickgold/florisboard/ime/nlp/NlpProviders.kt)) and `Composer` ([Composer.kt](../../app/src/main/kotlin/dev/patrickgold/florisboard/ime/text/composing/Composer.kt)).

### Assumptions & Targets
- **Latency Target**: < 30 ms p95 candidate generation / transliteration on entry-level Android devices (2–4 GB RAM) and < 16 ms keystroke composition path.
- **Memory Target**: iOS keyboard extensions face an enforced Jetsam physical RAM ceiling of roughly **30–60 MB** total process memory (see [IOS.md](../IOS.md)). The shared linguistic core plus loaded lexicon must stay within a strict **<= 10–15 MB** steady-state RAM budget (preferring memory-mapped or lazily paged compact binary tries over large heap object graphs).
- **FOSS Reproducibility Target**: The `offline` Android flavor ([ADR-0004](./0004-distribution-variants-offline-vs-full.md)) should build reproducibly on F-Droid without exotic cross-compilation toolchains whenever avoidable.

---

## Options Considered

| Criterion | Option 1: Kotlin Multiplatform (`:core:nepali-linguistics`) - **Selected** | Option 2: Rust Core (JNI + UniFFI / Swift C-FFI) | Option 3: C++ Core (JNI + Objective-C++) | Option 4: Separate Kotlin + Swift Engines |
| :--- | :--- | :--- | :--- | :--- |
| **Android Integration** | Zero JNI/FFI boundary; direct Kotlin calls into `:app` `NlpManager` & `Composer` | JNI bridge overhead + NDK + Rust cross-targets for 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) | JNI + CMake + NDK across 4 ABIs | Native |
| **iOS Integration** | Compiles via Kotlin/Native to `NepaliLinguisticsKit.xcframework` consumed by Swift `UIInputViewController` | Static library + XCFramework + UniFFI/C bindings | Objective-C++ wrapper + XCFramework | Native |
| **Memory & Jetsam Control** | Good with disciplined primitive arrays / byte buffers / `mmap` binary trie readers; Kotlin/Native runtime overhead (~2–4 MB) must be profiled | Best-in-class minimal runtime footprint & zero GC pauses | Best-in-class minimal footprint; high memory-safety bug risk | Lowest runtime overhead |
| **Code & Tooling Reuse** | Direct reuse of Kotlin `2.3.20`, `kotlinx-serialization`, `kotlinx-coroutines`, and Kotest property tests | Separate Cargo workspace, Rust toolchain (`1.93.0`), UniFFI maintenance | Separate CMake/C++ build, GoogleTest/Catch2 | Zero code reuse |
| **Contributor Ergonomics** | Single language (Kotlin) for Android + core linguistic contributors; fast onboarding | Higher barrier for Android-first contributors; dual-language debugging | Highest maintenance/security risk (manual memory management in an IME) | High risk of linguistic divergence |
| **F-Droid / CI Build Simplicity** | Pure JVM/Gradle on Android (no NDK/Rust needed if `:lib:native` stub is removed!) | Requires pinned Rust + NDK + Cargo vendor auditing for F-Droid | Requires pinned NDK + CMake | Simple per platform, doubled work |

---

## Decision

We select **Kotlin Multiplatform (KMP)** via a dedicated Gradle module **`:core:nepali-linguistics`** as Akshar's primary shared cross-platform linguistic engine.

```mermaid
flowchart TD
    Core["Shared Module: :core:nepali-linguistics (Kotlin Multiplatform commonMain)"]
    Core --> Layouts["Layout Metadata & Key Specs (Bakaman, Romanized, Direct)"]
    Core --> Comp["Devanagari Composer & Unicode Normalizer"]
    Core --> Translit["Romanized Phonetic Transliterator"]
    Core --> Dict["Compact Trie / FST Lexicon & Predictor"]
    Core --> Utils["Emoji Search, Stylish Text, BS Calendar & Numerals"]

    Core -->|"Direct Gradle Project Dependency (Zero JNI)"| AndroidApp["Android :app (NlpManager, Composer, UI)"]
    Core -->|"Kotlin/Native XCFramework"| iOSExt["iOS AksharKeyboardExtension (Swift UIInputViewController)"]
    Core -->|"Kotlin/Native XCFramework"| iOSApp["iOS AksharApp (SwiftUI Companion)"]
```

### Design Rules for `:core:nepali-linguistics`
1. **Strict `commonMain` Purity**: Zero Android (`android.*`) or UIKit/Foundation imports in `commonMain`. Platform-specific file/asset mapping (e.g., `AssetManager` / `FileChannel.map` on Android, `NSBundle` / `mmap` on iOS) sits behind tiny `expect`/`actual` byte-buffer readers.
2. **Binary-First, Allocation-Light Data Structures**: Lexicon dictionaries, n-gram tables, and transliteration graphs MUST be stored as compact, versioned binary blobs queried via indexed `ByteArray` / primitive `IntArray` or memory-mapped readers - NEVER deserialized into tens of thousands of boxed Kotlin objects on startup.
3. **Deterministic Golden Test Suite**: Every Devanagari composition rule, Romanized transliteration case, backspace boundary, and BS calendar date conversion is verified by platform-independent Kotest / `kotlin.test` suites run on both JVM and Apple targets.
4. **Optional Native Escape Hatch (Rust/C++)**: Rust (or C++) is explicitly **not** adopted as the primary core today. It remains a documented performance escape hatch **only if** real-device profiling demonstrates that an allocation-tuned KMP engine cannot satisfy either:
   - The **< 30 ms** p95 suggestion/transliteration latency target on entry-level Android hardware, or
   - The **~30–60 MB** total extension RSS Jetsam ceiling on physical iOS devices.

---

## Consequences & Mitigations

### Positive
- Eliminates JNI serialization overhead and crash surfaces on Android while keeping a single primary language (Kotlin) for Android IME and linguistic contributors.
- Enables clean, version-locked sharing of Nepali linguistics with iOS via `XCFramework` without duplicating rules in Swift.
- Simplifies F-Droid reproducible builds on Android (and creates the option to remove the unused `:lib:native` Rust dummy stub if no native code is needed).
- Makes migrating the Android shell (for instance, to a future stabilized upstream `k3lp` layout engine) low-risk because all Nepali intelligence lives outside upstream packages.

### Negative & Mitigations
- **Kotlin/Native binary size & Obj-C/Swift interop ergonomics**: KMP exports Objective-C-compatible headers to Swift. Mitigated by exposing a thin, Swift-friendly facade API (flat value types, `SKIE` or thin Swift wrapper structs, avoiding generic-heavy exported signatures) and monitoring XCFramework binary size + RSS on physical iPhones.
- **GC / memory pressure under iOS Jetsam**: Mitigated by forbidding large JSON dictionary deserialization at runtime, using compact indexed binary structures, and adding automated memory-footprint benchmarks before iOS beta release.
- **Shared resource versioning**: Both Android assets and iOS bundles consume the same versioned binary dictionary/metadata schema; schema versions are validated at load time with explicit major/minor compatibility checks.
