# Contributing to Akshar

Thank you for helping build the **Akshar (अक्षर) Nepali Language Technology Ecosystem** - *"Your language. Your keyboard. Your privacy."*

We welcome contributions from Nepali speakers, linguists, writers, teachers, experienced Bakaman typists, Android/Kotlin/KMP/Swift/SvelteKit/Python engineers, designers, translators, accessibility advocates, security reviewers, and everyday device testers.

By participating, you agree to our [Code of Conduct](https://github.com/Rajsitaula/akshar/blob/main/CODE_OF_CONDUCT.md), [Governance](Governance), and [AI-Assisted Development Policy](AI-Assisted-Development).

---

## Ways to Contribute

### 1. Linguistic & Nepali Community Contributions (No Coding Needed!)
- Submit or verify Romanized ↔ Devanagari pairs (including everyday chat variants like `chha`/`cha`/`xa`), Nepali vocabulary, natural Nepali and mixed Nepali–English sentences, or Bakaman layout feedback.
- See our bilingual guides: **[Linguistic Contributions (English)](Linguistic-Contributions)** | **[नेपाली भाषागत योगदान गाइड](Linguistic-Contributions-ne)**.

### 2. Physical-Device QA & Bug Reports
- Install the latest Android Alpha APK from [Releases](Releases) (`org.projectakshar.keyboard.debug`) and test Bakaman typing, Romanized transliteration, Flag Language Switch, clipboard privacy, and multi-app compatibility.
- File structured reports via our [GitHub Issue Templates](https://github.com/Rajsitaula/akshar/issues/new/choose).
- **Privacy rule:** Never include real passwords, OTPs, banking credentials, or private conversations in bug reports or screenshots.

### 3. Code & Engineering Contributions
- **Akshar Keyboard & Akshar Engine (`app/`, `core/nepali-linguistics/`):** Kotlin, Jetpack Compose, KMP, Android IME UX, accessibility (TalkBack), and Devanagari linguistics. See [Android Development](Android-Development) and [Akshar Engine](Akshar-Engine).
- **iOS & Akshar SDK (`ios/`, `sdk/`):** Native Swift `UIInputViewController`, SwiftUI companion app, `NepaliLinguisticsKit.xcframework` integration, and developer examples. See [iOS Development](iOS-Development) and [Akshar SDK](Akshar-SDK).
- **Akshar Corpus & Dictionary Pipeline (`corpus/`, `tools/corpus/`, `tools/dict-pipeline/`):** Pure Python 3 stdlib ingestion, validation, NFC normalization, and provenance tooling. See [Akshar Corpus](Akshar-Corpus).
- **Akshar Benchmark (`benchmarks/`):** Pure Python 3 stdlib evaluation metrics, JVM engine runner integration, and human-verified evaluation cases. See [Akshar Benchmark](Akshar-Benchmark).
- **Official Website & Akshar Lab (`website/`):** SvelteKit 2, Svelte 5, TypeScript, PostgreSQL, bilingual Nepali/English UI, and moderation workflows. See [Akshar Lab](Akshar-Lab).

### 4. Design, Themes, Stickers, Translations & Security Reviews
- Craft Snygg v2 themes, original open-licensed Nepali cultural stickers, `values-ne` UI refinements, or responsible security reviews ([Security](Security)).

---

## Local Verification Before Opening a Pull Request

See [Build From Source](Build-From-Source) and [Testing](Testing) for full commands. Run the suites matching the areas you touched:

```bash
# Android & Akshar Engine (JVM)
./gradlew :core:nepali-linguistics:jvmTest :lib:kotlin:test
./gradlew assembleOfflineDebug assembleFullDebug
./gradlew :app:testOfflineDebugUnitTest :app:testFullDebugUnitTest

# Apple KMP Core (macOS only, no Android SDK required)
./gradlew -Pakshar.kmpOnly=true \
  :core:nepali-linguistics:compileKotlinIosArm64 \
  :core:nepali-linguistics:iosSimulatorArm64Test

# Dictionary Pipeline, Akshar Corpus & Akshar Benchmark (Python 3 stdlib)
python3 tools/dict-pipeline/build_dictionaries.py --verify-only
python3 -B -m unittest -v tools/dict-pipeline/test_pipeline.py
python3 -B tools/corpus/akshar_corpus.py validate --corpus-dir corpus
python3 -B -m unittest -v tools/corpus/test_corpus.py
python3 benchmarks/tools/check_leakage.py
python3 -B -m unittest -v benchmarks/tools/test_benchmark.py

# Website & Akshar Lab (Node 22+)
cd website && npm ci && npm run check && npm test && npm run build
```

---

## Mandatory Engineering, Licensing, Privacy & AI Rules

1. **Coding Standards:** Follow official Kotlin style (`kotlin.code.style=official`) and TypeScript strict mode. Keep platform-independent Nepali logic inside `:core:nepali-linguistics` (`commonMain`, zero `java.*` imports). Never commit fake buttons, placeholder functionality claimed as complete, fabricated benchmark numbers, or secrets.
2. **Licensing & Copyright Headers:**
   - **New files:** `Copyright (C) 2026 The Akshar Contributors` (Apache-2.0 header).
   - **Modified upstream FlorisBoard files:** Preserve all original `The FlorisBoard Contributors` / AOSP copyright headers verbatim and add `Modified 2026 by The Akshar Contributors` directly beneath (Apache-2.0 §4(b)).
   - **Linguistic data:** Original Akshar community data uses **`CC0-1.0`**. Imported third-party datasets preserve their upstream licenses (`LGPL-2.1`, `SCOWL`, etc.) in separate packs. Never copy proprietary dictionaries, Gboard outputs, scraped news/books, or proprietary `Preeti.ttf` files.
3. **Privacy & Security:** Zero ads, analytics, or keystroke telemetry; keep `offline` strictly free of `INTERNET` and `RECORD_AUDIO`; respect Incognito, `IME_FLAG_NO_PERSONALIZED_LEARNING`, password/PIN fields, and `EXTRA_IS_SENSITIVE`.
4. **AI-Assisted Contributions:** **Built with AI. Maintained by humans. Open to everyone.** Both human-written and AI-assisted PRs are welcome under [AI-Assisted Development](AI-Assisted-Development), with full human accountability, automated testing, and strict prohibition against submitting AI-generated PRs upstream to `florisboard/florisboard`.

---

## Pull Request Checklist

- [ ] Relevant automated checks pass (Android/KMP, Corpus/Benchmark Python suites, and/or Website `check`/`test`/`build`).
- [ ] Regression tests cover new or changed behavior.
- [ ] Upstream copyright headers preserved and modification notices added where applicable.
- [ ] Dataset provenance, licensing, and [`THIRD_PARTY_NOTICES.md`](https://github.com/Rajsitaula/akshar/blob/main/THIRD_PARTY_NOTICES.md) updated for any new library or data source.
- [ ] Zero secrets, signing keys, PII, or private typing data committed.
- [ ] Canonical docs (`README.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `CHANGELOG.md`) stay synchronized with actual behavior.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Linguistic Contributions](Linguistic-Contributions) · [नेपाली भाषागत योगदान](Linguistic-Contributions-ne) · [AI-Assisted Development](AI-Assisted-Development) · [Governance](Governance) · [Licensing](Licensing)
- **Repository & Tracking:** [`CONTRIBUTING.md`](https://github.com/Rajsitaula/akshar/blob/main/CONTRIBUTING.md) · [`docs/PROJECT_MANAGEMENT.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/PROJECT_MANAGEMENT.md) · [`CODE_OF_CONDUCT.md`](https://github.com/Rajsitaula/akshar/blob/main/CODE_OF_CONDUCT.md) · [GitHub Project Board](https://github.com/users/Rajsitaula/projects/1) · [GitHub Milestones](https://github.com/Rajsitaula/akshar/milestones) · [GitHub Discussions](https://github.com/Rajsitaula/akshar/discussions)
