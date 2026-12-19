<!--
  Copyright (C) 2026 The Akshar Contributors

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

  http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# Akshar SDK (`:core:nepali-linguistics`)

**Akshar SDK** exposes Akshar's shared, offline-first Nepali language engine - powered directly by the Kotlin Multiplatform module [`:core:nepali-linguistics`](../core/nepali-linguistics) (`org.akshar.linguistics.*`) - so third-party applications, editors, keyboards, and language tools can ship accurate Nepali Unicode composition, Bakaman mapping, Romanized transliteration, and Devanagari prediction without reimplementing linguistic logic.

> **Single Source of Truth:** Neither `sdk/` nor `ios/` duplicates linguistic engine code. Every platform target consumes `:core:nepali-linguistics` directly (as a Kotlin/JVM or Android library on JVM/Android, and as static `NepaliLinguisticsKit.xcframework` on Apple platforms).

---

## Current Status (Verified)

| Surface | Status | Details |
| :--- | :--- | :--- |
| **Kotlin Multiplatform Core (`:core:nepali-linguistics`)** | **Active (`0.1.0-alpha.1`)** | Pure Kotlin `commonMain` engine under `org.akshar.linguistics.*`; JVM unit/property tests run on Linux CI (`./gradlew :core:nepali-linguistics:jvmTest`). |
| **Android Integration** | **Active (Gradle module)** | Consumed directly inside `:app` via Gradle project dependency (`implementation(projects.core.nepaliLinguistics)`). |
| **iOS XCFramework (`NepaliLinguisticsKit`)** | **KMP Target Configured (`macos-latest` CI)** | Targets `iosArm64`, `iosSimulatorArm64`, and `iosX64` as a static XCFramework via `./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitXCFramework`. Native SwiftUI/UIKit iOS keyboard is currently a Weeks 6–10 architecture scaffold in [`ios/`](../ios/README.md), **not** yet an App Store release. |
| **Maven Central / Swift Package Registry Publishing** | **Planned (`0.x` stabilization)** | Until `0.x` APIs settle, consume `:core:nepali-linguistics` via Git submodule, Gradle composite build (`includeBuild`), or locally assembled XCFramework. |

---

## Zero-Network, Offline-First Guarantee

Akshar SDK is designed as core language infrastructure that respects user privacy by architecture, not just by policy:

- **Zero network I/O:** `:core:nepali-linguistics` contains no HTTP client, no telemetry hooks, no analytics, and no remote endpoints. Its only `commonMain` dependency beyond the Kotlin standard library is `kotlinx-serialization-json`.
- **100% on-device execution:** Devanagari Unicode composition, akshara boundary navigation, Bakaman key mapping, Romanized transliteration, word completion, conservative autocorrection, Bikram Sambat conversion, and Preeti conversion all run deterministically in local memory.
- **No silent learning in private sessions:** `UserLexiconOverlay.recordRejection(..., isPrivateSession = true)` is a strict no-op, ensuring password/incognito contexts never persist personal data.
- **Compact memory profile:** Lexicon prefix queries use binary search over sorted arrays (`O(log n + matches)`), and Romanized phonetic indices are lazily initialized only when Romanized lookup is first invoked - keeping memory footprints viable even inside iOS keyboard extensions (~30–48 MB Jetsam ceiling).

---

## Target Use Cases

| Domain | How Akshar SDK Helps |
| :--- | :--- |
| **Third-Party Keyboards** | Drop-in Devanagari Unicode composition (logical order + opt-in Preeti `ि` reorder), Bakaman 47-key mapping, hybrid Romanized transliteration, per-unit backspace, and conservative autocorrection across Android and iOS. |
| **Nepali Text Editors & Word Processors** | Canonical Devanagari normalization (`normalizeDevanagari`), preferred eyelash-ra (`र्‍`) canonicalization, akshara-safe cursor/selection boundaries (`previousAksharaBoundary` / `nextAksharaBoundary`), and clean-room Preeti ↔ Unicode document conversion. |
| **Spellcheckers & Editorial Tools** | Weighted Nepali confusion modeling (`ब↔व`, `स↔श↔ष`, `ि↔ी`, `ु↔ू`, `ण↔न`, `ं↔ँ`), Bakaman adjacent-key error weights, living spelling variant preservation (`FLAG_SECONDARY_VARIANT`), and personal/institutional dictionaries (`UserLexiconOverlay`). |
| **Educational & Literacy Apps** | Interactive Bakaman typing drills (`BakamanKeyMapper` with MPP Traditional and Preeti Half-Consonant variants), immediate Devanagari syllable segmentation, and Romanized-to-Devanagari phonetic feedback. |
| **Publishing Platforms & Newsrooms** | Bulk migration of legacy Preeti copy into canonical NFC Unicode (`PreetiUnicodeConverter`), consistent Bikram Sambat date formatting (`BikramSambatCalendar`, BS 1970–2100), and administrative/formal Nepali snippets (`NepaliSnippets`). |
| **Search Engines & Indexing Pipelines** | Query and document canonicalization (NFC nukta handling, combining-mark ordering, `ऱ्` → `र्‍` normalization) plus Romanized phonetic matching for Nepali-English queries. |
| **OCR Post-Processing** | Post-OCR combining-mark canonicalization (`normalizeDevanagari`) and weighted Nepali character-confusion correction (`NepaliAutocorrectEngine.corrections`) against domain lexicons loaded via `AksharDictionaryLoader`. |
| **Accessibility Tools & Screen Readers** | Akshara boundary segmentation (`DevanagariDeletionEngine`), canonical Unicode text cleanup prior to TTS synthesis, and bidirectional Nepali (`०–९`) ↔ ASCII (`0–9`) numeral conversion (`DevanagariScript`). |
| **Nepali AI & NLP Applications** | Deterministic offline text normalization, code-switched Nepali–English token detection (`EnglishWordEngine`, `isBypassedToken`), and clean lexicon/bigram loading (`akshar-dict-v1`) as an on-device preprocessing layer. |

---

## Public API Overview (`org.akshar.linguistics`)

All classes below live in `:core:nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/`.

### Phase 1 Core Linguistic APIs (Verified)

| API | Responsibility |
| :--- | :--- |
| `DevanagariScript` | Devanagari BMP character classifiers (`isConsonant`, `isDependentVowel`, `isCombiningMark`, `isJoiner`), Unicode constants (`VIRAMA`, `NUKTA`, `REPH`, `RAKAR`, `EYELASH_RA`), and numeral conversion (`toNepaliDigits`, `toAsciiDigits`). |
| `DevanagariUnicodeComposer` + `ComposeAction` | Stateless Unicode Devanagari composer returning editor-agnostic `ComposeAction(deleteCharsBeforeCursor, insertText)`: canonical combining-mark ordering, NFC nukta normalization, double-virama guard, `toPreferredEyelashRa`, and opt-in Preeti visual-order `ि` reorder. |
| `DevanagariDeletionEngine` | Per-unit Devanagari backspace (`charsToDeleteBeforeCursor`, returning `null` on non-Devanagari/emoji so hosts keep ICU grapheme deletion intact) and UTF-16 akshara cursor navigation (`previousAksharaBoundary`, `nextAksharaBoundary`). |
| `BakamanKeyMapper` | 47-key hardware/ASCII traditional Bakaman layout mapper generated from `specs/layouts/bakaman_mpp_traditional.json`, supporting `Variant.MPP_TRADITIONAL` and `Variant.PREETI_HALF_CONSONANT`. |
| `RomanizedNepaliTransliterator` + `TransliterationCandidate` | Hybrid lexicon + phonetic syllable-lattice Romanized Nepali transliterator with contextual bigram boosting, URL/email/handle/identifier bypass (`isBypassedToken`), and natural Nepali–English code-switching preservation. |
| `NepaliWordPredictor` | Conservative Devanagari prefix completion (`predictCompletions`) and contextual next-word prediction (`predictNextWords`); never auto-commits. |
| `NepaliCoreLexicon` | Immutable, thread-safe Nepali lexicon with sorted-array binary-search prefix index, bigram weights, and lazy Romanized phonetic index. `NepaliCoreLexicon.default()` provides a built-in provisional offline starter lexicon (~1.5k–2.5k entries). |

### Phase 2 KMP Language Intelligence & Utility APIs

| API | Responsibility |
| :--- | :--- |
| `AksharDictionaryLoader` + `DictionaryRow` | Parses `akshar-dict-v1` TSV dictionaries (1..255 quantized weights auto-scaled to 1..1000, bit flags `FLAG_POSSIBLY_OFFENSIVE` and `FLAG_SECONDARY_VARIANT`), user wordlists, and bigram TSVs; merges cleanly into `NepaliCoreLexicon`. |
| `UserLexiconOverlay` | Lock-free copy-on-write (`AtomicReference<Snapshot>`) personal dictionary, text-expansion shortcuts, blocked words, rejection learning (respecting `isPrivateSession`), and `# akshar-user-lexicon v1` TSV import/export. |
| `EnglishWordEngine` | Pure-Kotlin English completion, bigram next-word prediction, and conservative QWERTY-weighted auto-correction backed by SCOWL-derived `akshar_en_v1.tsv` (or a ~400-word built-in offline starter via `EnglishWordEngine.builtIn()`). |
| `NepaliAutocorrectEngine` | Weighted Damerau-Levenshtein Devanagari spelling correction modeling Nepali phonetic confusions (`0.35`) and Bakaman adjacent-key slips (`0.50`). Suggestions-only by default; strictly gated opt-in `conservativeAutocorrectOptIn`. |
| `BikramSambatCalendar` + `BsDate` + `AdDate` | Pure-Kotlin Bikram Sambat ↔ Gregorian conversion (BS `1970..2100` / AD `1913-04-13..2044-04-12`) with Nepali/English month, weekday, and numeral formatting (no `java.time` dependency). |
| `PreetiUnicodeConverter` | Clean-room algorithmic converter (`preetiToUnicode`, `unicodeToPreeti`) for migrating legacy Preeti text documents without bundling proprietary `.ttf` fonts. |
| `NepaliSnippets` | Categorized Nepali greetings, honorifics, formal letter templates, administrative phrases, and punctuation shortcuts with Devanagari and Romanized hint search. |

---

## Integration Quickstart

### 1. Kotlin / JVM & Android (Gradle)

Inside this repository (or via Gradle composite build `includeBuild("../akshar")`):

```kotlin
dependencies {
    implementation(projects.core.nepaliLinguistics)
}
```

See the complete, runnable walkthrough in [`examples/kotlin-jvm/AksharEngineQuickstart.kt`](./examples/kotlin-jvm/AksharEngineQuickstart.kt).

### 2. Apple Platforms / iOS (Swift + XCFramework)

Build the static Apple XCFramework on macOS (Xcode 16+, JDK 17):

```bash
./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitXCFramework
```

Link `core/nepali-linguistics/build/XCFrameworks/release/NepaliLinguisticsKit.xcframework` into your Xcode target (set to **Do Not Embed** because `isStatic = true`).

- Standalone Swift usage example: [`examples/ios-swift/AksharEngineSwiftExample.swift`](./examples/ios-swift/AksharEngineSwiftExample.swift)
- Full iOS Keyboard Extension architecture & Swifty bridge wrapper: [`ios/README.md`](../ios/README.md) and [`ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift`](../ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift)

---

## Current Platform Support & Future Language Bindings

### Currently Configured Targets

| Target | Gradle Target | Output Artifact | CI Verification |
| :--- | :--- | :--- | :--- |
| **JVM (Java 11+)** | `jvm()` | JVM JAR (`org.akshar.linguistics`) | Verified on Linux CI (`jvmTest`) |
| **Android (API 26+)** | via `jvm()` KMP target | Linked into `:app` (`offline` & `full`) | Verified on Linux CI (`assembleOfflineDebug`, `testOfflineDebugUnitTest`) |
| **iOS Device & Simulator** | `iosArm64()`, `iosSimulatorArm64()`, `iosX64()` | `NepaliLinguisticsKit.xcframework` (static) | Built & tested on `macos-latest` CI |

### Pragmatic Evaluation Criteria Before Adding JS/WASM, Python, or C-ABI Bindings

Akshar deliberately keeps its platform matrix focused rather than shipping unmaintained bindings. Before proposing or merging **Kotlin/JS**, **Kotlin/Wasm**, **Python**, or **C-ABI** (`kotlin-native` static/shared library) bindings, a proposal MUST satisfy all five criteria:

1. **Concrete Downstream Integrator Demand:** At least one real project, product, or active community workflow needs the target (for example, a browser-based Nepali editor for Wasm, a Nepali NLP/OCR evaluation pipeline for Python, or a Linux IBus/Fcitx5/Wayland input method for C-ABI) - no speculative bindings.
2. **Zero Linguistic Logic Duplication:** New bindings MUST compile directly from `:core:nepali-linguistics` (`commonMain`) or wrap a generated C-ABI boundary. Hand-porting Devanagari composition, Bakaman maps, or transliteration lattices into Python, JS, or C is explicitly rejected because behavioral drift breaks cross-platform consistency.
3. **Full Test & Regression Parity in CI:** The target must execute the full `commonTest` linguistic test suite (including all 19 complex Devanagari validation words, Preeti reorder rules, deletion edge cases, and Romanized code-switching benchmarks) in GitHub Actions without slowing down or destabilizing JVM/Android/iOS builds.
4. **Measured Footprint & Resource Discipline:** Proposals must document artifact size, startup latency, and memory characteristics (e.g., gzipped Wasm bundle size for web; explicit UTF-8/UTF-16 ownership and free functions with leak checks for C-ABI).
5. **Clear Maintainer Ownership & Stability Commitment:** At least one maintainer commits to keeping the binding green across Kotlin upgrades and adhering to [`API_STABILITY.md`](./API_STABILITY.md).

---

## Additional Documentation

- **SemVer, Deprecation & Dictionary Schema Stability:** [`sdk/API_STABILITY.md`](./API_STABILITY.md)
- **Code vs. Dictionary Data Licensing Guide:** [`sdk/LICENSING.md`](./LICENSING.md)
- **Kotlin/JVM Quickstart Example:** [`sdk/examples/kotlin-jvm/AksharEngineQuickstart.kt`](./examples/kotlin-jvm/AksharEngineQuickstart.kt)
- **iOS Swift Quickstart Example:** [`sdk/examples/ios-swift/AksharEngineSwiftExample.swift`](./examples/ios-swift/AksharEngineSwiftExample.swift)
- **iOS Native Keyboard Architecture & Bridge:** [`ios/README.md`](../ios/README.md)
