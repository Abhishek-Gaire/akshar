🌐 **Language:** **English** | [नेपाली](FAQ-ne)

# Frequently Asked Questions (FAQ)

---

## General & Project Status

### Is Akshar production-ready?
**Not yet.** Akshar is currently in **active Alpha development**. The [`v0.4.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.4.0-alpha.1) pre-release is live for Android testing with the compact `AKD1` v1 binary Nepali lexicon (69% lower engine heap, 604 ms CI cold start), community-requested `Nepali - Unicode Phonetic` direct layout with visual Settings preview cards, Clear learned typing data control, Wave 1 offline Romanized Nepali intelligence, consistent multi-layout keyboard height, Settings -> Keyboard -> Layout & Sizing controls, Flag Language Switch UX, English & Romanized swipe typing, offline CLDR Nepali emoji search, stylish text & offline phrase translation, Nepali utilities, offline handwriting, and clipboard privacy hardening. Broad physical-device QA, original stickers, and published physical-device comparative benchmarks are tracked on our **[Roadmap](Roadmap)**.

### Is Akshar completely free and ad-free?
**Yes - permanently.** Under [`GOVERNANCE.md`](https://github.com/Rajsitaula/akshar/blob/main/GOVERNANCE.md), Akshar will never include advertisements, subscriptions, paywalls, sponsored suggestions, promotional notifications, or mandatory user accounts.

### Does Akshar beat Google Gboard?
We do **not** claim to beat Gboard without published, reproducible evidence. Google Gboard is Akshar's **primary external quality benchmark**, evaluated honestly against human-verified Nepali ground truth in **[Akshar Benchmark](Akshar-Benchmark)**. Akshar never copies proprietary code, assets, or datasets from Gboard or any closed-source product.

### Is Akshar available on Google Play, F-Droid, or iOS?
- **Android today:** Direct `.apk` downloads are available on **[GitHub Releases](https://github.com/Rajsitaula/akshar/releases)** (see **[Installation](Installation)**). Google Play and F-Droid (Strict Offline Edition) submissions are **Planned** for Beta / v1.0.
- **iOS:** An early native iOS prototype (SwiftUI companion app + keyboard extension) is in `ios/`, built on the same Kotlin Multiplatform engine as Android. It is **not yet on TestFlight or the App Store**; developers can build it from source in Xcode. See **[iOS Development](iOS-Development)**.

---

## Installation & Everyday Usage

### Can I install Akshar side-by-side with Gboard and FlorisBoard?
**Yes.** Alpha debug builds use package ID `org.projectakshar.keyboard.debug`, which installs cleanly alongside Gboard, FlorisBoard, and other keyboards without conflicts.

### What is the difference between the Strict Offline Edition and the Full Edition?
Both editions are built from the same codebase and run **100% offline** for all core typing, transliteration, predictions, autocorrection, personal dictionary, handwriting, and Nepali utilities:
- **Strict Offline Edition (`offline`):** CI-verified to contain **zero `INTERNET`** and **zero `RECORD_AUDIO`** permissions. Recommended for maximum verifiable privacy.
- **Full Edition (`full`):** Declares `RECORD_AUDIO` strictly for optional tap-to-speak Voice Typing (`ne-NP` / `en-US`), and reserves optional future opt-in connected features (still zero `INTERNET` today, zero ads, zero telemetry).

See **[Offline & Privacy](Offline-Privacy)** for the full manifest permissions matrix.

### How do I switch between Nepali layouts and English - or back to another keyboard?
Since `v0.2.0-alpha.1` (including `v0.4.0-alpha.1`):
- **Tap the Flag Language Switch key** (`🇳🇵`, `🇺🇸→🇳🇵`, `🇳🇵य`, `🇳🇵अ`, `🇺🇸`) on the bottom row to cycle between Akshar layouts.
- **Long-press the Flag key** to open the **Akshar Subtype Picker** with clear flag-labeled mode names.
- **Long-press the Spacebar** to open the **Android System Keyboard Picker** and switch to Gboard or another installed keyboard anytime.

### Does Akshar support Preeti-style Bakaman typing?
**Yes - in two clean ways:**
1. **Live Unicode Typing (`nepali_bakaman_preeti`):** Add **`🇳🇵 नेपाली - प्रीति/बकमान (Preeti Half-Shift)`** in **Settings → Typing → Subtypes** to get the 11 Preeti-style half-consonants (`क्, म्, न्, ल्, स्, च्, त्, थ्, ध्, श्, ह्`) on Shift while still emitting clean standard Unicode.
2. **Legacy Preeti Text Conversion:** Open the **Nepali Utilities Panel → `Preeti ↔ यूनिकोड`** tab (`main`) to convert legacy Preeti-encoded text to/from Unicode 100% offline without polluting normal Unicode typing.

---

## Privacy, Dictionaries & Trust

### Why does Android show *"This input method may be able to collect all the text you type..."* when enabling Akshar?
Android displays this generic system warning for **every** third-party keyboard - even keyboards with zero network permissions. You can independently inspect Akshar's Strict Offline APK using `aapt2 dump permissions` to confirm that `android.permission.INTERNET` and `android.permission.RECORD_AUDIO` are completely absent. See **[Offline & Privacy](Offline-Privacy)**.

### Where do Akshar's Nepali and English dictionaries come from?
We document dictionary provenance transparently:
- The bundled **193,423-word Nepali binary lexicon** (`akshar_ne_v1.akd`) combines the **50,000-word LibreOffice / Madan Puraskar Pustakalaya (MPP) `ne_NP`** base (`LGPL-2.1`), normalized word-only vocabulary (`113,403` headwords + `14` compounds + `9,966` MWEs integrated `2026-12-19`, plus `61,010` inflected single word forms appearing in definition text integrated `2026-12-22`; word forms only, zero definitions) from `bikashpadhikari/nepali-brihat-sabdakosh-json` (underlying: Nepal Academy's *Nepali Brihat Sabdakosh* from a third-party Android app; MIT covers code only, dictionary data license unknown, no redistribution permission obtained, excluded from official F-Droid pure-FOSS builds), and empirical frequencies + 12,000 bigrams from **University of Leipzig `nep_news_2020_100K`** (`CC-BY-4.0`), alongside the **58,000-word English SCOWL `en_US`** dictionary (Permissive), all documented with SHA-256 hashes in `PROVENANCE.json`.
- The smaller ~1,580-word Phase 1 starter lexicon inside `:core:nepali-linguistics` is provisional / auto-generated.
- As Nepali speakers submit and verify words through **[Akshar Lab](Akshar-Lab)** and **[Akshar Corpus](Akshar-Corpus)**, human-verified frequency and Romanized datasets will cleanly upgrade dictionary accuracy with strict provenance separation.

### How is Akshar related to FlorisBoard?
Akshar is an **independent Apache-2.0 derivative** of **[FlorisBoard](https://github.com/florisboard/florisboard)** (baseline commit `2a44855c`). Akshar preserves FlorisBoard's full Git history and copyright headers, is not affiliated with or endorsed by FlorisBoard, and maintains its own independent governance and policies. See **[Upstream FlorisBoard](Upstream-FlorisBoard)**.

### What is Akshar's policy on AI-assisted development?
**Built with AI. Maintained by humans. Open to everyone.** Akshar uses AI-assisted development transparently to accelerate open Nepali language infrastructure, while maintaining strict human accountability, code review, automated tests, security checks, and licensing compliance. Unverified AI-generated vocabulary is **never** silently merged into production dictionaries. Read **[AI-Assisted Development](AI-Assisted-Development)** and [`AI_POLICY.md`](https://github.com/Rajsitaula/akshar/blob/main/AI_POLICY.md).

---

## Contributing

### I don't know how to code - can I still contribute?
**Absolutely!** Native Nepali speakers, teachers, writers, journalists, and Bakaman typists are vital to Akshar. You can test Alpha APKs, suggest missing Romanized pairs or Nepali words, improve Nepali wiki/app translations, or help verify entries in **[Linguistic Contributions](Linguistic-Contributions)** ([नेपालीमा](Linguistic-Contributions-ne)).
