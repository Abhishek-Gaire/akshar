# Roadmap — Akshar (अक्षर)

**Tagline:** *Your language. Your keyboard. Your privacy.*

This living roadmap documents Akshar's **Accelerated Frontier AI-Assisted Development Strategy**, milestone release gates, parallel workstreams, and Android + iOS feature availability.

> [!IMPORTANT]
> **Milestone-driven delivery:** Timelines below are **ambitious development targets**, not rigid waiting periods or guaranteed release dates. If a milestone satisfies its quality gates early, it ships early. If a linguistic defect, OS restriction, external dependency, or security issue arises, we document the blocker and never sacrifice correctness, privacy, or licensing compliance to meet a date.

---

## Release Quality Gates (Non-Negotiable)

Before any stable public release, Akshar must satisfy all seven release gates:

1. **Correct Traditional Nepali Bakaman typing** validated by experienced Nepali typists.
2. **Reliable Devanagari Unicode composition** passing all complex conjunct, matra, deletion, and multi-app editing tests.
3. **Accurate Nepali word suggestions & conservative autocorrection** backed by versioned benchmarks (no aggressive replacement of valid Nepali words).
4. **Responsive keyboard performance** on affordable Android devices (<16.6 ms keypress processing target, <30 ms local suggestion latency).
5. **Verified privacy protections** (zero keystroke telemetry, sensitive-field isolation, audited permissions, Strict Offline Edition verified without `INTERNET`).
6. **Genuine working features** (zero fake buttons, placeholder predictions, or nonfunctional settings in stable builds).
7. **Complete license & attribution compliance** (Apache 2.0, preserved FlorisBoard notices, clean third-party & dataset audit, release SBOM).

---

## Accelerated Development Timeline

### Day 1 — Project Foundation (Phase 0) — ✅ Completed
- [x] Clone [FlorisBoard](https://github.com/florisboard/florisboard) preserving full Git history and configure `upstream` remote.
- [x] Audit upstream codebase, dependencies, assets, and privacy surface; select stable pre-`k3lp` baseline commit `2a44855c` ([ADR-0001](docs/adr/0001-upstream-base-selection.md)).
- [x] Establish **Akshar (अक्षर)** branding, original adaptive vector icon, configurable coexistence package ID (`org.akshar.keyboard`), and `ui://akshar/` deep links.
- [x] Author public `README.md`, `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md`, `AUTHORS.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `PRIVACY.md`, `GOVERNANCE.md`, `CHANGELOG.md`, and `ROADMAP.md`.
- [x] Complete technical foundation docs: `ARCHITECTURE.md`, `UPSTREAM.md`, `LICENSING.md`, `DATA_SOURCES.md`, `NEPALI_LAYOUTS.md`, `specs/layouts/bakaman_mpp_traditional.json`, `LANGUAGE_ENGINE.md`, `IOS.md`, `THREAT_MODEL.md`, `TESTING.md`, `EXTERNAL_SERVICES.md`, `COMPATIBILITY.md`, `UI_UX_DESIGN.md`, `BACKLOG.md`, and ADRs `0001`–`0004`.
- [x] Configure GitHub Actions CI (`.github/workflows/android.yml`), issue/PR templates, labels, Issues, and Discussions on public repository `https://github.com/Rajsitaula/akshar`.
- [x] Verify green CI build (`assembleDebug` + `testDebugUnitTest`) on GitHub Actions upon initial push.

### Days 2–7 — Functional Android Alpha (Phase 1) — 🔄 Core Implemented (Pending Device QA)
- [x] Remove inherited `han.sqlite3` (7.43 MB license-conflicting Chinese pack) and audit merged manifest.
- [x] Configure single-codebase `offline` and `full` Gradle product flavors (`org.akshar.keyboard` / `.debug`).
- [x] Implement `:core:nepali-linguistics` Kotlin Multiplatform module (`commonMain` + `commonTest`, JVM + iOS targets; [ADR-0002](docs/adr/0002-shared-cross-platform-linguistic-core.md)).
- [x] Implement **Traditional Nepali Bakaman (बकमान)** layout (4-row touch + Preeti half-consonant shift variant + long-press popups + 47-key hardware mapper) + automated unit tests.
- [x] Implement **Devanagari Unicode Composition Engine** (code-point-step matra/virama backspace preserving atomic emoji deletion, optional Preeti `ि` reorder, reph/rakar, ZWJ/ZWNJ, NFC normalization, 19-word validation suite).
- [x] Implement **Romanized Nepali** layout + hybrid phonetic/lexicon transliteration engine (`NepaliRomanizedProvider`, mixed Nepali–English & URL/email bypass).
- [x] Implement **Direct Nepali Alphabet** beginner layout (`nepali_alphabet`).
- [x] Wire **English QWERTY**, first-launch default subtypes with globe/spacebar **language switching**, and dedicated **Nepali (`०–९`) / English (`0–9`) number pad & symbols**.
- [x] Add 4 **Nepali-inspired Akshar Snygg themes** (Parchment Day, Himalayan Night, Rhododendron Day, AMOLED Night) and full **Nepali UI localization** (`values-ne/strings.xml`).
- [ ] Verify physical-device typing across Android apps and publish tagged Android Alpha GitHub Release.

### Week 2 — Nepali Language Intelligence (Phase 2 — Critical Quality Gate)
- [ ] Build reproducible, license-audited **Nepali dictionary pipeline** (MPP `ne_NP` Hunspell LGPL-2.1 data module, Wikimedia Nepali, IndicCorp/Leipzig aggregate stats) + replace unverified upstream `dict/data.json` with verified open English wordlist.
- [ ] Implement compact platform-independent **trie/FST dictionary + frequency/bigram/trigram prediction engine** (<30 ms latency target).
- [ ] Upgrade **Romanized Nepali** to full hybrid FST + dictionary + context-aware candidate ranking + code-switching preservation + URL/email/handle bypass.
- [ ] Implement **conservative confidence-gated autocorrection** (Bakaman suggestions-only default, 1-tap undo, proper-noun preservation, rejection learning, sensitive-field isolation).
- [ ] Wire and harden **Personal Dictionary** (add/edit/delete, import/export, blocklist, reset, disable toggle, text expansion shortcuts, excluded from cloud backup by default).
- [ ] Implement **bilingual Nepali–English typing** intelligence.
- [ ] Publish versioned **linguistic regression & accuracy benchmark suite** (separate train/eval sets) and invite Nepali linguist & typist review.

### Week 3 — Productivity (Phase 3)
- [ ] Harden **Clipboard Manager** (suppress capture in Incognito and sensitive fields, search, edit, multiline snippets, retention controls).
- [ ] Upgrade **Text Editing Panel** for Devanagari akshara-safe cursor movement, selection, delete word, line/document navigation, undo/redo.
- [ ] Implement integrated **Voice Typing** (`Android SpeechRecognizer` for `ne-NP` & `en`, partial/final transcription, clear listening UI, permission & offline error handling, external voice IME fallback).
- [ ] Implement optional **Handwriting Recognition Panel** (multi-stroke canvas, finger/stylus, undo/clear; ML Kit Digital Ink `ne-NP` isolated strictly to opt-in Full Edition).
- [ ] Implement/re-enable **Gesture Typing** (English & Romanized swipe typing, path trail, sensitivity settings; never interfering with Bakaman).
- [ ] Implement **Nepali-Specific Utilities** (Nepali↔English numeral converter, danda/double-danda shortcuts, formal greetings/honorifics/administrative snippets, verified Bikram Sambat 1970–2100 & Gregorian date insertion, separate Preeti↔Unicode text converter).

### Week 4 — Modern Expressive Features (Phase 4)
- [ ] Add **Nepali Emoji Search** using Unicode CLDR v48 `annotations/ne.xml` (e.g., माया, खुसी, दुःख, हाँसो, फूल, नेपाल, दशैं, तिहार) + favorites & non-ASCII inline suggestions.
- [ ] Build **Original Nepali Cultural Sticker Packs** (नमस्ते, धन्यवाद, शुभ प्रभात, बधाई छ, दशैं, तिहार, होली, reactions) + local import/export + rich-content `commitContent()` detection/fallback.
- [ ] Build **Custom Sticker Creator** (system photo picker, crop, optional on-device background removal, text/outline/shadow, transparent PNG/WebP) and **Offline Text-to-Sticker Generator** (SIL OFL-1.1 Devanagari fonts: Noto Sans Devanagari, Mukta; zero Unicode corruption).
- [ ] Build **Stylish English Unicode Text** converter (Bold, Italic, Monospace, Script, Fraktur, Double-Struck, Circled, Fullwidth, Small-caps) with explicit accessibility warnings and Devanagari guard.
- [ ] Build **Translation Panel** behind replaceable `TranslationProvider` abstraction (optional on-device IndicTrans2 MIT / OPUS-MT CC-BY models, user-supplied Google Cloud Translation API key, or self-hosted LibreTranslate — never unauthorized scraping, never sending surrounding context).
- [ ] Implement **Expandable Customizable Toolbar** (progressive disclosure, reorder/pin/hide) and replaceable ad-free `GifProvider` interface (gated on owner-approved ad-free provider).

### Week 5 — Advanced Functionality & Polish (Phase 5)
- [ ] Add **Animated Reaction Stickers** first; evaluate optional **on-device MediaPipe Face Landmarker (Apache-2.0)** avatars inside a dedicated companion activity (strictly opt-in, visible camera only, zero cloud upload).
- [ ] Complete **Advanced Snygg Theme Suite** (Light, Dark, AMOLED, Material You, Minimal Monochrome, Pastel, Gradient, Nepali accents, background image/opacity, local import/export).
- [ ] Polish **One-handed, Floating, Resizable, Landscape, Foldable, Split (where feasible), and Tablet modes**.
- [ ] Complete **Accessibility Audit** (TalkBack Nepali & English labels, high-contrast themes, reduced motion, large targets, hardware keyboard navigation).
- [ ] Benchmark & optimize startup, keypress latency (<16.6 ms), and RAM on affordable Android devices against the `2a44855c` baseline.

### Weeks 6–8 — Android Public Beta & Stable v1.0 (Phase 5 Completion)
- [ ] Public Android Beta testing + physical-device compatibility matrix across 15+ target apps (WhatsApp, Messenger, Facebook, Instagram, Telegram, Gmail, Chrome, Firefox, Google Docs, Word, SMS, Banking, Compose/WebView).
- [ ] Community linguistic validation with Nepali writers, journalists, editors, and Bakaman typists.
- [ ] Security, privacy, merged-manifest, and license audits + automated CycloneDX SBOM.
- [ ] Configure permanent production branding, package ID, signing keys (owner-approved), Google Play Data Safety disclosures, GitHub Release checksums, and F-Droid Strict Offline submission.
- [ ] **Ship Android Akshar v1.0** (Full Edition + Strict Offline Edition).

### Weeks 6–10 — Parallel Native iOS Foundation (Phase 6)
*Starts as soon as `:core:nepali-linguistics` KMP engine and core typing behavior stabilize—without waiting for every Android expressive feature.*
- [ ] Package `:core:nepali-linguistics` as a native Apple **XCFramework** (`iosArm64` + `iosSimulatorArm64`) verified under Apple's 30–60 MB Jetsam memory ceiling ([docs/IOS.md](docs/IOS.md)).
- [ ] Build native **Swift `UIInputViewController`** keyboard extension + **SwiftUI** companion app.
- [ ] Deliver core offline typing **without requiring Full Access**: Traditional Bakaman, Romanized Nepali, Direct Nepali Alphabet, English QWERTY, Devanagari Unicode composition, local word suggestions, personal dictionary (App Group), themes, and platform-compatible productivity features.

### Weeks 10–14 — iOS Public Beta & Stable v1.0 (Phases 7–8)
- [ ] **Weeks 10–12 (iOS Public Beta):** TestFlight distribution, real iPhone/iPad testing, Jetsam memory profiling, iOS privacy & Full Access review, App Store Review Guidelines compliance.
- [ ] **Weeks 12–14 (iOS v1.0):** App Store submission (subject to Apple approval), shared Android + iOS linguistic resource updates, cross-platform regression tests, and unified public documentation.

### Ongoing — Long-Term Evolution (Phase 9)
- Improved Nepali language models, community dictionary updates, regional vocabulary, enhanced handwriting/avatars, upstream FlorisBoard synchronization, and ongoing security & OS compatibility maintenance.

---

## Public Feature Matrix (Android & iOS)

| Feature | Android Status | iOS Status | Target Milestone | Offline? | External Dependencies | Known Limitations | Testing Status |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Traditional Bakaman (बकमान)** | In development *(spec complete)* | Planned | Days 2–7 / Wks 6–10 | Yes | None | Mobile 4-row ergonomics require typist validation | Spec JSON verified |
| **Romanized Nepali** | Planned *(arch complete)* | Planned | Days 2–7 & Wk 2 / Wks 6–10 | Yes | Open Nepali lexicon | Ambiguous informal spellings require benchmark tuning | Planned |
| **Direct Nepali Alphabet** | Planned | Planned | Days 2–7 / Wks 6–10 | Yes | None | Balancing compactness vs minimal page switches | Planned |
| **English QWERTY** | Available *(base)* | Planned | Day 1 / Wk 2 predictions | Yes | Open English wordlist (Wk 2) | Upstream `dict/data.json` needs replacement | Upstream base |
| **Nepali Unicode Composition** | Planned *(arch complete)* | Planned | Days 2–7 / Wks 6–10 | Yes | None | Upstream ICU grapheme delete deletes whole aksharas | 19-word test spec ready |
| **Word Prediction** | Planned | Planned | Week 2 / Wks 6–10 | Yes | Audited Nepali & English datasets | Upstream FlorisBoard NLP is stubbed | Benchmark spec ready |
| **Conservative Autocorrection** | Planned | Planned | Week 2 / Wks 10–12 | Yes | Audited datasets | Bakaman defaults to suggestions-only | Planned |
| **Personal Dictionary** | Experimental *(DB unwired)* | Planned | Week 2 / Wks 10–12 | Yes | None | Upstream DB unwired; exclude from cloud backup | Planned |
| **Bilingual Typing** | Planned | Planned | Week 2 / Wks 10–12 | Yes | Nepali + English lexicons | Code-switching heuristics need chat/formal benchmarks | Planned |
| **Voice Typing** | Device-dependent *(IME switch only)* | Platform-restricted | Week 3 / Wks 10–12 | Online (`ne-NP`) | Android `SpeechRecognizer` / iOS companion fallback | Google `ne-NP` lacks guaranteed offline pack; iOS blocks mic in extension | Planned |
| **Handwriting Recognition** | Planned | Planned | Week 3 / Post-v1.0 iOS | On-device opt-in | ML Kit Digital Ink (Full Edition only) | Proprietary SDK excluded from Strict Offline / F-Droid | Planned |
| **Gesture Typing** | Available *(cursor/del)* / Planned *(glide)* | Planned | Week 3 / Post-v1.0 iOS | Yes | Lexicon | Must never interfere with Bakaman taps | Planned |
| **Clipboard Manager** | Available *(base)* | Platform-restricted | Day 1 / Hardened Wk 3 | Yes | None | Incognito capture suppression needed; iOS throttles pasteboard | Upstream base |
| **Text Editing Panel** | Available *(base)* | Planned | Day 1 / Devanagari Wk 3 | Yes | None | Target apps vary in undo/redo/select support | Upstream base |
| **Number Pad & Nepali Digits** | Available *(partial)* | Planned | Days 2–7 / Wks 6–10 | Yes | None | Dedicated Nepali/English digit switcher to be added | Planned |
| **Emoji Keyboard** | Available *(CLDR v48)* | Planned | Day 1 / Wks 10–12 | Yes | Unicode CLDR v48, Emoji2 | Cross-device emoji glyph support varies by OS | Upstream base |
| **Nepali Emoji Search** | Planned | Planned | Week 4 / Wks 10–12 | Yes | Unicode CLDR `annotations/ne.xml` | Upstream emoji search is ASCII-only | Planned |
| **GIF Keyboard** | Planned *(provider gated)* | Platform-restricted | Week 4 *(if provider approved)* | No (online opt-in) | Replaceable ad-free provider | Tenor discontinued June 2026; Klipy ad-supported rejected; app `commitContent` varies | Planned |
| **Stickers & Custom Creator** | Planned | Platform-restricted | Week 4 / Post-v1.0 iOS | Yes | Original Nepali art; optional on-device cutout | Rich-content insertion depends on receiving app | Planned |
| **Text-to-Sticker Generator** | Planned | Platform-restricted | Week 4 / Post-v1.0 iOS | Yes | SIL OFL-1.1 fonts (Noto Sans Devanagari, Mukta) | Requires receiving app PNG/WebP paste support | Planned |
| **Stylish English Text** | Planned | Planned | Week 4 / Wks 10–12 | Yes | None | Accessibility & screen-reader caveats; Latin only | Planned |
| **Translation Panel** | Planned | Platform-restricted | Week 4 / Post-v1.0 iOS | On-device opt-in or User API | IndicTrans2 (MIT) / OPUS-MT (CC-BY) / User Cloud API | NLLB-200 excluded (CC BY-NC); ML Kit lacks offline Nepali | Planned |
| **Animated Avatars / Stickers** | Planned | Planned | Week 5 / Post-v1.0 iOS | Yes (on-device) | MediaPipe Face Landmarker (Apache-2.0, opt-in) | Camera runs only in companion activity; stickers built first | Planned |
| **Themes (Snygg v2)** | Available *(base)* | Planned | Day 1 / Akshar themes Days 2–7 & Wk 5 | Yes | None | iOS requires native SwiftUI theme renderer over shared palette JSON | Upstream base |
| **One-Handed Mode** | Available *(base)* | Planned | Day 1 / Polish Wk 5 | Yes | None | — | Unit-tested upstream |
| **Floating Keyboard** | Available *(base)* | Platform-restricted | Day 1 / Polish Wk 5 | Yes | None | iOS system controls keyboard geometry | Unit-tested upstream |
| **Tablet & Foldable Support** | Available *(base)* | Planned | Day 1 / Polish Wk 5 | Yes | None | Split/thumbs layout still `TODO` upstream | Unit-tested upstream |
| **Accessibility (TalkBack/VoiceOver)** | Available *(partial)* | Planned | Week 5 / Wks 10–12 | Yes | None | Needs complete Nepali accessibility descriptions | Planned |
| **Strict Offline-Only Mode / Edition** | Available *(no `INTERNET` today)* | Core works without Full Access | Day 1 / Formal flavors Wk 1–3 | 100% Yes | Zero network / zero proprietary SDKs | Online voice/GIF/cloud translation unavailable by design | Manifest verified |
