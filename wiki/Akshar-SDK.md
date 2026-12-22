# Akshar SDK

**Akshar SDK** (`sdk/` wrapping [`:core:nepali-linguistics`](Akshar-Engine)) exposes Akshar's shared, 100% offline Nepali linguistic engine for reuse in third-party keyboards, Nepali text editors, spellcheckers, educational apps, newsroom Preeti migration tools, search/OCR pipelines, accessibility tools, and NLP preprocessing workflows.

> **Single Source of Truth:** Neither `sdk/` nor `ios/` duplicates engine logic. Every consumer compiles directly against `:core:nepali-linguistics` (`org.akshar.linguistics.*`) as a JVM/Android library or as static `NepaliLinguisticsKit.xcframework` on Apple platforms.

---

## Current Availability & Consumption

| Surface | Status | How to Consume Today |
| :--- | :--- | :--- |
| **Kotlin / JVM & Android (`:core:nepali-linguistics`)** | **Active (`0.x` Alpha)** | Gradle composite build (`includeBuild("../akshar")`) or Git submodule (`implementation(projects.core.nepaliLinguistics)`) |
| **Apple Platforms (`NepaliLinguisticsKit.xcframework`)** | **KMP Target Configured & CI-Verified (`macos-latest`)** | Build locally with `./gradlew -Pakshar.kmpOnly=true :core:nepali-linguistics:assembleNepaliLinguisticsKitReleaseXCFramework` and link as **Do Not Embed** (`isStatic = true`) |
| **Maven Central / Swift Package Registry** | **Planned** | Scheduled once `0.x` APIs stabilize toward `1.0` |

---

## Public SDK API Surface

<!-- AKSHAR:GENERATED:START id="sdk-apis" -->
- **Current SDK Version:** `0.7.1-alpha.1` (pre-`1.0` alpha - see [`sdk/API_STABILITY.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/API_STABILITY.md))
- **Package:** `org.akshar.linguistics.*` (33 public declarations)
- **Artifacts:** Gradle module `:core:nepali-linguistics` (`JVM_11`) & Apple `NepaliLinguisticsKit.xcframework` (`iosArm64`, `iosSimulatorArm64`, `iosX64`)
- **SDK Documentation:** [`sdk/README.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/README.md) · [`sdk/API_STABILITY.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/API_STABILITY.md) · [`sdk/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/LICENSING.md)

| Public Type | Kind | Source |
| :--- | :--- | :--- |
| `AksharBinaryLexicon` | `class` | [`AksharBinaryLexicon.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/AksharBinaryLexicon.kt) |
| `DictionaryRow` | `data class` | [`AksharDictionaryLoader.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/AksharDictionaryLoader.kt) |
| `AksharDictionaryLoader` | `object` | [`AksharDictionaryLoader.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/AksharDictionaryLoader.kt) |
| `BakamanKeyMapper` | `object` | [`BakamanKeyMapper.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/BakamanKeyMapper.kt) |
| `BsDate` | `data class` | [`BikramSambatCalendar.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/BikramSambatCalendar.kt) |
| `AdDate` | `data class` | [`BikramSambatCalendar.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/BikramSambatCalendar.kt) |
| `BikramSambatCalendar` | `object` | [`BikramSambatCalendar.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/BikramSambatCalendar.kt) |
| `ComposeAction` | `data class` | [`ComposeAction.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/ComposeAction.kt) |
| `DevanagariDeletionEngine` | `object` | [`DevanagariDeletionEngine.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/DevanagariDeletionEngine.kt) |
| `DevanagariScript` | `object` | [`DevanagariScript.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/DevanagariScript.kt) |
| `DevanagariUnicodeComposer` | `object` | [`DevanagariUnicodeComposer.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/DevanagariUnicodeComposer.kt) |
| `EnglishWordEngine` | `class` | [`EnglishWordEngine.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/EnglishWordEngine.kt) |
| `NeuralFallbackEngine` | `interface` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `GateSkipReason` | `enum class` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `ConfidenceGatePolicy` | `data class` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `Stage1Result` | `data class` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `Stage2Result` | `data class` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `HybridTransliterationCoordinator` | `class` | [`HybridNeuralTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/HybridNeuralTransliterator.kt) |
| `NepaliAutocorrectEngine` | `class` | [`NepaliAutocorrectEngine.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliAutocorrectEngine.kt) |
| `NepaliCoreLexicon` | `class` | [`NepaliCoreLexicon.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliCoreLexicon.kt) |
| `NepaliGrammarPostProcessor` | `object` | [`NepaliGrammarPostProcessor.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliGrammarPostProcessor.kt) |
| `NepaliHardwareKeyMapper` | `object` | [`NepaliHardwareKeyMapper.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliHardwareKeyMapper.kt) |
| `NepaliMorphologyEngine` | `object` | [`NepaliMorphologyEngine.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliMorphologyEngine.kt) |
| `NepaliSnippets` | `object` | [`NepaliSnippets.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliSnippets.kt) |
| `NepaliWordPredictor` | `class` | [`NepaliWordPredictor.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NepaliWordPredictor.kt) |
| `TransliterationMode` | `enum class` | [`NikitInspiredEnhancements.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NikitInspiredEnhancements.kt) |
| `TransliterationEnhancementConfig` | `data class` | [`NikitInspiredEnhancements.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/NikitInspiredEnhancements.kt) |
| `PersonalizationNormalizer` | `object` | [`PersonalizationNormalizer.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/PersonalizationNormalizer.kt) |
| `PreetiUnicodeConverter` | `object` | [`PreetiUnicodeConverter.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/PreetiUnicodeConverter.kt) |
| `RomanizedNepaliTransliterator` | `class` | [`RomanizedNepaliTransliterator.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/RomanizedNepaliTransliterator.kt) |
| `SensitiveTokenFilter` | `object` | [`SensitiveTokenFilter.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/SensitiveTokenFilter.kt) |
| `TransliterationCandidate` | `data class` | [`TransliterationCandidate.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/TransliterationCandidate.kt) |
| `UserLexiconOverlay` | `class` | [`UserLexiconOverlay.kt`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/UserLexiconOverlay.kt) |
<!-- AKSHAR:GENERATED:END id="sdk-apis" -->

---

## API Stability & Dictionary Schema Policy

Full specification: [`sdk/API_STABILITY.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/API_STABILITY.md).

- **SemVer 2.0.0 (`0.x` vs. `1.0+`):**
  - During `0.x` Alpha, signatures and Swift/ObjC export shapes may evolve (preferring additive default parameters where possible, with breaking changes noted in [Changelog](Changelog)).
  - Post-`1.0.0`, `PATCH` and `MINOR` bumps guarantee 100% source and binary compatibility on JVM (using explicit overloads instead of mutating default-parameter JVM descriptors) and Objective-C/Swift selector preservation (integrators are advised to wrap `NepaliLinguisticsKit` behind a thin Swift protocol like [`AksharLinguisticsBridge.swift`](https://github.com/Rajsitaula/akshar/blob/main/ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift)).
  - Post-`1.0.0` deprecations carry a minimum window of **1 full `MINOR` release AND 90 calendar days** before removal in the next `MAJOR` release.
- **Dictionary Schema (`akshar-dict-v1`):**
  - UTF-8 (no BOM), Unix `\n`, NFC Devanagari/Latin, `# akshar-dict-v1 locale=<locale> license=<license>` header, 3-column `word<TAB>freq<TAB>flags` (`1..255` quantized weights auto-scaled to `1..1000`).
  - Immutable packs identified by SHA-256 in `PROVENANCE.json`; hosts must validate schema + digest before atomic swap and fall back safely to the prior pack or built-in starter lexicons (`NepaliCoreLexicon.default()` / `EnglishWordEngine.builtIn()`) without touching `UserLexiconOverlay`.

---

## Clean Code vs. Data Licensing for Integrators

Full playbook: [`sdk/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/LICENSING.md). Because Akshar strictly separates Apache-2.0 engine code from external runtime TSV dictionaries, third-party integrators can choose the path matching their compliance needs:

| Integration Path | What You Ship | License Obligations |
| :--- | :--- | :--- |
| **Path A - Code-Only** | `:core:nepali-linguistics` / `NepaliLinguisticsKit.xcframework` + optional built-in starter lexicons | **100% Apache-2.0** (`LICENSE` + `NOTICE`). Zero LGPL obligations. |
| **Path B - Code + Full Akshar Dictionaries** | Engine + separable `akshar_ne_v1.tsv` (`LGPL-2.1-only`) + `akshar_en_v1.tsv` (SCOWL Permissive) | Apache-2.0 `LICENSE`/`NOTICE` + bundled `LICENSE_LGPL-2.1.txt`, `README_ne_NP.txt`, `ne_NP/PROVENANCE.json` (+ source offer for `.dic`/`.aff` & pipeline) + `README_en_US.txt` & `en_US/PROVENANCE.json`. |
| **Path C - Code + `CC0-1.0` / Custom Data** | Engine + Akshar `CC0-1.0` community wordlists or your own `akshar-dict-v1` TSV | Apache-2.0 `LICENSE`/`NOTICE` + your own data license. Zero LGPL obligations. |

---

## Pragmatic Criteria for Future Bindings (JS/Wasm, Python, C-ABI)

Akshar avoids speculative, unmaintained language bindings. Any proposal to add Kotlin/JS, Kotlin/Wasm, Python, or C-ABI bindings must satisfy all five criteria from [`sdk/README.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/README.md): concrete downstream demand, zero hand-ported logic duplication, full `commonTest` parity in CI, measured footprint/memory discipline, and committed maintainer ownership.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Akshar Engine](Akshar-Engine) · [iOS Development](iOS-Development) · [Licensing](Licensing) · [Architecture](Architecture)
- **Repository:** [`sdk/README.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/README.md) · [`sdk/API_STABILITY.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/API_STABILITY.md) · [`sdk/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/LICENSING.md)
