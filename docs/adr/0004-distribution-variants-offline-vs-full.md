# ADR-0004: Dual Distribution Variants (`offline` vs `full` Product Flavors)

- **Status**: Accepted
- **Date**: 2026-12-19
- **Deciders**: Akshar Architecture & Platform Engineering
- **Related Docs**: [ARCHITECTURE.md](../ARCHITECTURE.md), [COMPATIBILITY.md](../COMPATIBILITY.md), [UI_UX_DESIGN.md](../UI_UX_DESIGN.md), [ADR-0002](./0002-shared-cross-platform-linguistic-core.md)

---

## Context

Akshar's promise is *"Your language. Your keyboard. Your privacy."* Keyboards observe everything a person writes — messages, searches, notes, and personal correspondence — making trust and verifiability paramount.

At the same time, Nepali keyboard users span two legitimate needs:
1. **Strict Offline / FOSS / Zero-Network Users**: Users installing via F-Droid, IzzyOnDroid, or GitHub Releases who want cryptographic and OS-enforced proof that the keyboard holds **no `INTERNET` permission** and bundles **no proprietary SDKs**.
2. **Mainstream Convenience Users**: Users who still refuse ads, tracking, and keystroke telemetry, but wish to **explicitly opt in** to optional productivity features that require either network access or downloadable ML models — such as Nepali online voice recognition (`ne-NP`), Devanagari handwriting recognition, in-keyboard translation, GIF search, or on-device face-landmark emoji effects.

Forcing `INTERNET` permission or proprietary binaries onto all users would violate F-Droid inclusion rules and erode privacy-first trust. Conversely, banning optional opt-in tools outright would force mainstream Nepali users back toward ad-supported, closed-source keyboards.

---

## Verified Findings vs. Assumptions & Targets

### Verified Findings (Baseline `2a44855c`)
- [app/src/main/AndroidManifest.xml](../../app/src/main/AndroidManifest.xml) currently declares **only** `android.permission.VIBRATE` and `android.permission.POST_NOTIFICATIONS`. It declares **zero `INTERNET` permission** and **zero `ACCESS_NETWORK_STATE` permission**.
- [app/build.gradle.kts](../../app/build.gradle.kts) currently defines four `buildTypes` (`debug`, `beta`, `release`, `benchmark`), zero `productFlavors`, and explicitly sets `bundle.language.enableSplit = false` to avoid Google Play Services runtime dependencies.
- All core libraries in [gradle/libs.versions.toml](../../gradle/libs.versions.toml) are open-source Maven Central / Google Maven AndroidX / Kotlin libraries with no proprietary Play Services or Firebase SDKs.

### Assumptions & Targets
- **Privacy Invariant (Both Flavors)**: Zero advertisements, zero analytics/behavioral telemetry, zero keystroke logging, zero hidden background network requests, and strict incognito/password field isolation in **both** `offline` and `full` builds.
- **F-Droid / IzzyOnDroid Target**: The `offline` flavor must satisfy F-Droid's Inclusion Policy (100% FOSS dependencies, zero proprietary blobs, reproducible builds, no `INTERNET` permission).
- **Opt-In Guarantee (`full` Flavor)**: Every network-capable or model-download feature in `full` starts **disabled by default**, presents a plain-language Nepali + English data-flow disclosure before activation, and operates strictly on explicit user action.

---

## Decision

We adopt a Gradle `distribution` flavor dimension with two product flavors — **`offline`** and **`full`** — wired cleanly through provider interfaces so core keyboard code never hard-codes proprietary or network dependencies.

```mermaid
flowchart TD
    Core["Core IME :app + :core:nepali-linguistics (100% Offline, FOSS)"]
    Interfaces["Provider Interfaces (Voice, Handwriting, Translation, Media)"]
    Core --> Interfaces

    Interfaces --> OfflineFlavor["offline Flavor (FOSS / F-Droid / Zero INTERNET)"]
    Interfaces --> FullFlavor["full Flavor (Opt-In Optional Providers)"]

    OfflineFlavor --> Stubs["No-Op / System-Intent Stubs Only"]
    FullFlavor --> ModVoice[":feature:voice (SpeechRecognizer ne-NP, Opt-In)"]
    FullFlavor --> ModHW[":feature:handwriting (ML Kit Digital Ink, Opt-In Download)"]
    FullFlavor --> ModTrans[":feature:translation (Pluggable Providers, Opt-In)"]
    FullFlavor --> ModMedia[":feature:media (GIF Provider + MediaPipe Face Landmarker, Opt-In)"]
```

### Feature Comparison Matrix

| Capability | `offline` Flavor (FOSS Default) | `full` Flavor (Optional Opt-In) |
| :--- | :--- | :--- |
| **Android `INTERNET` Permission** | **Absent (OS-enforced zero network)** | Present (strictly gated behind user opt-in features) |
| **Proprietary SDKs / Binary Blobs** | **None (100% FOSS)** | Optional isolated modules (e.g., ML Kit Digital Ink, MediaPipe) |
| **Distribution Channels** | F-Droid, IzzyOnDroid, GitHub Releases, Direct APK | GitHub Releases, Google Play (pending owner approval) |
| **Nepali Layouts (Bakaman, Romanized, Direct) + English** | Full, 100% offline | Full, 100% offline |
| **Devanagari Unicode Composition & Normalization** | Full, 100% offline | Full, 100% offline |
| **On-Device Nepali/English Dictionary, Prediction & Conservative Autocorrect** | Full, 100% offline | Full, 100% offline |
| **Clipboard Manager & Room Local History** | Full, 100% offline | Full, 100% offline |
| **CLDR v48 Emoji Palette + Nepali/English Emoji Search** | Full, 100% offline | Full, 100% offline |
| **Static Stickers & Custom Text Stickers** | Full, 100% offline | Full, 100% offline |
| **All Snygg v2 Themes, Editor & Import/Export** | Full, 100% offline | Full, 100% offline |
| **Bikram Sambat (BS) Calendar, Nepali Numerals & Stylish Text** | Full, 100% offline | Full, 100% offline |
| **Voice Input (`ne-NP`)** | System voice-input handoff only (only if user has an installed on-device/system voice IME) | Optional `SpeechRecognizer` (`ne-NP` online or device-installed, explicit opt-in) |
| **Devanagari Handwriting Recognition** | Not bundled | Optional `:feature:handwriting` (e.g., ML Kit Digital Ink model downloaded only on user request) |
| **In-Keyboard Translation** | Not bundled | Optional `:feature:translation` behind pluggable provider abstraction (explicit opt-in + disclosure) |
| **Online GIF Search** | Not bundled | Optional `:feature:media` GIF provider (explicit opt-in, query sent only on user search, never prefetched) |
| **Face-Landmark Emoji / AR Effects** | Not bundled | Optional MediaPipe Face Landmarker (explicit opt-in, on-device camera processing only, zero uploads) |
| **Ads, Trackers, Keystroke Telemetry** | **NEVER** | **NEVER** |

### Architectural & CI Enforcement Guardrails
1. **Manifest Verification Gate in CI**: Automated Gradle/CI checks parse the merged `AndroidManifest.xml` of `offlineRelease` and **fail the build** if `android.permission.INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, or `RECORD_AUDIO` appears in the `offline` flavor.
2. **Dependency Audit Gate in CI**: Automated checks verify that `offlineRelease` runtime dependencies contain zero closed-source Play Services, ML Kit, Firebase, or analytics artifacts.
3. **Clean UI Degradation**: In `offline` builds, optional online feature entries are omitted cleanly from Settings and the Smartbar toolbar (no disabled "upgrade/paywall" nags). In `full` builds, each optional feature sits inside an **Optional Online & AI Tools** settings section, defaulted to **OFF**, with clear per-feature privacy summaries.
4. **Incognito & Password Hard-Stop**: Even when opted in under `full`, online translation, GIF search, and voice tools are automatically disabled or blocked in password fields and incognito sessions.

---

## Consequences & Mitigations

### Positive
- Delivers verifiable, OS-enforced offline privacy for security-conscious users and full eligibility for F-Droid and IzzyOnDroid.
- Preserves feature parity for all core Nepali typing, theming, emoji, stickers, clipboard, and utilities across both flavors — users never pay a "core typing tax" for choosing `offline`.
- Isolates third-party SDK churn and licensing differences cleanly inside optional `:feature:*` modules in `full`.

### Negative & Mitigations
- **Doubled build matrix (`offline` / `full` x `debug` / `beta` / `release`)**: Mitigated by keeping the divergence thin (only provider bindings and optional `:feature:*` dependencies differ) and running shared core + unit tests once per commit while verifying both flavor assemblies in CI.
- **User confusion about which APK to install**: Mitigated by crystal-clear naming on GitHub Releases (`Akshar-offline` vs `Akshar-full`) and a concise comparison table in the README and download documentation.
- **Flavor `applicationId` coexistence considerations**: Whether `offline` and `full` share the final production `applicationId` (mutually exclusive) or use distinct suffixes will be finalized with the project owner alongside production store identity approval ([ADR-0003](./0003-branding-and-coexistence.md)).
