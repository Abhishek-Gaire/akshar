# Contributing to Akshar (अक्षर)

Thank you for your interest in contributing to **Akshar (अक्षर)** — *"Your language. Your keyboard. Your privacy."*

Akshar is a community-driven open-source Nepali keyboard built for everyone. We welcome contributions from Android and iOS engineers, Nepali linguists, writers, editors, experienced Bakaman typists, designers, translators, accessibility advocates, security reviewers, and everyday testers.

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md) and permanent product principles in [GOVERNANCE.md](GOVERNANCE.md).

---

## Ways to Contribute

You do not need to write Kotlin or Swift to make Akshar dramatically better:

1. **Nepali Dictionary & Vocabulary Review** — Submit missing Nepali words, inflections, place names, or flag invalid/offensive unsolicited suggestions (must cite original knowledge or legally compatible open sources — never copy proprietary dictionaries or copyrighted archives).
2. **Romanized Nepali Transliteration** — Report missing phonetic mappings, ambiguous spellings, or poorly ranked candidates using the [Transliteration Issue Template](.github/ISSUE_TEMPLATE/transliteration.yml).
3. **Traditional Bakaman (बकमान) Layout Validation** — Review key positions, shifted outputs, matras, conjuncts, and mobile ergonomics against muscle memory using the [Bakaman Layout Issue Template](.github/ISSUE_TEMPLATE/bakaman_layout.yml).
4. **Source Code (Android / KMP / Future iOS)** — Implement layouts, Devanagari Unicode composition, prediction engine components, productivity tools, themes, accessibility improvements, and tests.
5. **UI Translations** — Help localize Akshar into natural Nepali (`values-ne`) and English directly via pull requests.
6. **Themes & Original Nepali Stickers** — Design data-driven Snygg themes or create original, openly licensed Nepali cultural sticker packs.
7. **Testing & Compatibility Reports** — Test alpha/beta APKs on physical Android devices across apps (WhatsApp, Messenger, Chrome, Gmail, Docs, SMS, Banking apps) and report real-world quirks.
8. **Documentation & Accessibility** — Improve guides, TalkBack descriptions, and developer onboarding docs.

---

## Development Setup

### Prerequisites (Verified Against `gradle/tools.versions.toml`)
- **JDK:** 17 (Temurin recommended; JVM target 11)
- **Android SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`, Build Tools `36.0.0`
- **Android NDK:** `29.0.14206865`
- **CMake:** `4.1.2` + Ninja
- **Rust:** `1.93.0` (`rustup` + `cargo` on `PATH`)
- **Gradle:** `9.4.1` (use `./gradlew`)
- **RAM:** 16 GB+ recommended for Android Studio / Gradle builds

### Getting Started
```bash
git clone https://github.com/Rajsitaula/akshar.git
cd akshar
git remote add upstream https://github.com/florisboard/florisboard.git

# Build debug APK (installs side-by-side as org.akshar.keyboard.debug)
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest :lib:kotlin:test
```

For reproducible container builds, see [`utils/repr_build/Dockerfile`](utils/repr_build/Dockerfile).

---

## Branching & Parallel Workstreams

Akshar organizes development into 16 independent workstreams tracked in [docs/BACKLOG.md](docs/BACKLOG.md).

- Branch from `main` using clear descriptive prefixes:
  - `feat/<workstream>-<short-name>`
  - `fix/<area>-<short-name>`
  - `lang/<dictionary-or-translit-change>`
  - `docs/<topic>`
- Keep pull requests focused on a single module or workstream to prevent overlapping edits.
- Check [GitHub Discussions](https://github.com/Rajsitaula/akshar/discussions) or [Issues](https://github.com/Rajsitaula/akshar/issues) before starting large work.

---

## Coding, Licensing & Privacy Standards

### Code Style & Architecture
- Follow official Kotlin coding conventions (`kotlin.code.style=official`) and `.editorconfig`.
- Reuse existing FlorisBoard subsystems where appropriate; avoid introducing duplicate frameworks or unnecessary dependencies.
- Keep platform-independent Nepali linguistic logic free of Android SDK dependencies so it can be shared with iOS via Kotlin Multiplatform (`:core:nepali-linguistics`).
- Never commit fake buttons, placeholder predictions, nonfunctional settings, or secrets/signing keys.

### License & Attribution Compliance (Apache License 2.0)
- **New original files:** Include the Akshar Apache-2.0 copyright header (`Copyright (C) 2026 The Akshar Contributors`).
- **Modified upstream FlorisBoard files:** **NEVER remove or replace** existing `The FlorisBoard Contributors` or AOSP copyright headers. Add a prominent Apache-2.0 §4(b) modification line directly beneath the original copyright notice:
  ```kotlin
  // Modified 2026 by The Akshar Contributors
  ```
- **Third-party libraries, datasets, fonts, and models:** Every new dependency or data asset MUST be audited and recorded in `THIRD_PARTY_NOTICES.md`, `docs/LICENSING.md`, and/or `docs/DATA_SOURCES.md` before merging. Never copy proprietary dictionaries, fonts (such as Preeti `.ttf`), artwork, or closed-source code.

### Privacy & Security Requirements
- Never add tracking, analytics, advertising SDKs, or unsolicited background network requests.
- Never log typed text, composing buffers, or clipboard contents.
- Ensure new typing/productivity features respect password fields, PIN fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, and Incognito mode.
- Keep all normal typing features 100% functional in the **Strict Offline Edition** (zero `INTERNET` permission).

### AI-Assisted Contributions & Human Accountability
- **Built with AI. Maintained by humans. Open to everyone.** Akshar openly embraces responsible AI-assisted software development—both human-written and AI-assisted contributions are welcome under [AI_POLICY.md](AI_POLICY.md):
  - Frontier AI models and autonomous coding agents may be used for implementation, testing, research, and documentation.
  - The submitting contributor remains 100% accountable for correctness, review, automated tests, security/privacy checks, and licensing compliance.
  - Contributors must **never** expose credentials, signing keys, or private user data to AI services.
  - Unreviewed or low-effort submissions with broken builds, fabricated results, or placeholder functionality will be rejected.
- **Respecting Upstream FlorisBoard's Independent Policy:** Upstream [FlorisBoard](https://github.com/florisboard/florisboard) enforces its own human-only [upstream AI Policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) (preserved in Git history at `2a44855c`). AI-generated contributions must **never** be submitted upstream to `florisboard/florisboard` in violation of its policy; any contribution sent upstream must be authored purely by a human. See [AI_POLICY.md](AI_POLICY.md) and [docs/UPSTREAM.md](docs/UPSTREAM.md).

---

## Pull Request Checklist

Before opening a pull request, verify:

- [ ] Code builds cleanly (`./gradlew assembleDebug`) and passes unit tests (`./gradlew testDebugUnitTest`).
- [ ] Every new/changed feature includes appropriate automated tests (including Devanagari Unicode or layout tests where relevant).
- [ ] Original upstream copyright headers are preserved and modified files carry modification notices.
- [ ] No secrets, signing keys, API keys, or personal data are committed.
- [ ] Privacy, accessibility (TalkBack labels), and offline-first invariants are respected.
- [ ] Relevant documentation (`README.md`, `ROADMAP.md`, `docs/`, `CHANGELOG.md`) is updated to match actual behavior.

---

## Bug Reports & Privacy Reminder

When filing bugs or linguistic issues:
- Use the matching template at [Issues → New Issue](https://github.com/Rajsitaula/akshar/issues/new/choose).
- **Never include passwords, OTPs, personal messages, or private typing history** in screenshots, issue descriptions, or crash logs.
