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

# Akshar for iOS — Native Architecture & KMP Bridge Scaffold

> [!IMPORTANT]
> **Honest Implementation Status (Verified):**
> - **What exists today:** The shared Kotlin Multiplatform linguistic core ([`:core:nepali-linguistics`](../core/nepali-linguistics)) targets Apple silicon & Intel simulators/devices (`iosArm64`, `iosSimulatorArm64`, `iosX64`), packages static `NepaliLinguisticsKit.xcframework`, and is built/tested on `macos-latest` CI. This `ios/` directory contains the **Weeks 6–10 Swift bridge and state-coordinator scaffold** ([`AksharLinguisticsBridge.swift`](./AksharKeyboard/Sources/AksharLinguisticsBridge.swift) and [`AksharKeyboardViewModel.swift`](./AksharKeyboard/Sources/AksharKeyboardViewModel.swift)).
> - **What does NOT exist yet:** There is **no Xcode project (`.xcodeproj` / `.xcworkspace`), UIKit keyboard view renderer, SwiftUI companion UI, TestFlight beta, or App Store build yet.** Native UIKit/SwiftUI wiring and physical-device Instruments profiling are scheduled for the Weeks 6–10 iOS foundation milestone.

For the full Apple platform feasibility analysis and Android-vs-iOS feature parity matrix, see [`docs/IOS.md`](../docs/IOS.md).

---

## 1. System Architecture

iOS isolates third-party keyboards inside a tightly sandboxed **App Extension** (`UIInputViewController`) with strict physical RAM ceilings and startup latency requirements. Akshar therefore pairs a **native Swift UIKit keyboard extension + SwiftUI companion app** with the shared **Kotlin Multiplatform XCFramework (`NepaliLinguisticsKit.xcframework`)** — **never** duplicating Nepali linguistic logic in Swift, and **never** embedding Compose Multiplatform inside the keyboard extension.

```mermaid
flowchart LR
    subgraph SharedCore["Shared KMP Core (Single Source of Truth)"]
        KMP[":core:nepali-linguistics\n(org.akshar.linguistics.*)"]
        XCF["NepaliLinguisticsKit.xcframework\n(Static: iosArm64 + iosSimulatorArm64 + iosX64)"]
        KMP --> XCF
    end

    subgraph Extension["AksharKeyboardExtension (Planned Native UIKit)"]
        VC["UIInputViewController\n(Keycaps, Popups, Candidate Bar, Globe Key)"]
        VM["AksharKeyboardViewModel\n(Mode State, Buffer, 1-Tap Revert)"]
        Bridge["AksharLinguisticsBridge\n(Swifty Protocol + KMP Adapter)"]
        BundledDict["Bundled Read-Only Dictionaries\n(akshar_ne_v1.tsv, akshar_en_v1.tsv)"]
        VC <--> VM
        VM <--> Bridge
        BundledDict -->|"Works WITHOUT Full Access"| Bridge
    end

    subgraph Companion["AksharApp (Planned SwiftUI Companion)"]
        AppUI["Onboarding, Typing Sandbox,\nTheme Studio, User Dictionary, BS Calendar"]
        AppGroup["App Group Container\n(group.org.akshar.keyboard.shared)\nUserLexiconOverlay TSV, Custom Themes, Prefs"]
        AppUI <--> AppGroup
    end

    XCF --> Bridge
    XCF --> AppUI
    Bridge -. "Optional Read/Write Sync\n(When Full Access Allowed)" .-> AppGroup
```

### Scaffolded Swift Modules (`ios/AksharKeyboard/Sources/`)

| File | Role | Status |
| :--- | :--- | :--- |
| [`AksharLinguisticsBridge.swift`](./AksharKeyboard/Sources/AksharLinguisticsBridge.swift) | Protocol (`AksharLinguisticsEngine`), Swifty value types (`AksharCandidate`, `AksharComposeResult`, `AksharInputMode`, `AksharBakamanVariant`), `#if canImport(NepaliLinguisticsKit)` KMP adapter (`KmpAksharLinguisticsBridge`), and explicit unlinked stub error (`AksharBridgeError.xcframeworkNotLinked`). | Scaffolded |
| [`AksharKeyboardViewModel.swift`](./AksharKeyboard/Sources/AksharKeyboardViewModel.swift) | Platform-independent Swift state coordinator for **Bakaman**, **Romanized Nepali**, **Direct Alphabet**, and **English** modes, `UITextDocumentProxy`-compatible composing buffer management, candidate selection, **1-tap auto-commit revert** with private-session-safe rejection learning, and memory-warning cache eviction. | Scaffolded (awaiting Xcode UIKit/SwiftUI view wiring) |

> **Why `UITextDocumentProxy` drives our composing buffer design:** Unlike Android's `InputConnection.setComposingText(...)`, Apple's `UITextDocumentProxy` exposes only `insertText(_:)`, `deleteBackward()`, and a limited `documentContextBeforeInput` window — with no native composing underline span. `AksharKeyboardViewModel` isolates all document mutations behind `AksharTextDocumentSink` (`applyComposeResult(_:)` and `deletePlatformBackward()`) using UTF-16 code unit counts matching Kotlin/ObjC `NSString` indexing.

---

## 2. Full Access Privacy Policy (Zero Full Access Required for Offline Typing!)

Akshar enforces a **non-negotiable iOS privacy guarantee**:

> **Core Nepali and English typing MUST work 100% with "Allow Full Access" turned OFF (`RequestsOpenAccess = NO` / user toggle disabled).**

### Capability Breakdown by Full Access State

| Capability | Full Access **OFF** (Default) | Full Access **ON** (Optional User Opt-In) |
| :--- | :---: | :---: |
| **Bakaman (MPP Traditional & Preeti Half-Consonant)** | Full | Full |
| **Romanized Nepali (with Nepali–English Code-Switching)** | Full | Full |
| **Direct Nepali Alphabet (कखग) & English QWERTY** | Full | Full |
| **Devanagari Unicode Composition & Per-Unit Backspace** | Full | Full |
| **Bundled On-Device Nepali & English Suggestions** | Full (read-only extension bundle) | Full |
| **Built-In Offline Themes, Bikram Sambat Dates & Snippets** | Full | Full |
| **Companion-Synced Personal Dictionary (`UserLexiconOverlay`)** | In-session / read-only defaults | Full cross-process App Group sync |
| **Keypress Haptics (`UIImpactFeedbackGenerator`)** | Unavailable (iOS platform rule) | Supported |
| **Sticker / Image Copy-Paste (`UIPasteboard`)** | Unavailable (iOS platform rule) | Explicit user-triggered copy + paste toast |
| **Keystroke Telemetry, Ads, or Background Network Calls** | **NEVER** | **NEVER** |

Additional iOS privacy & App Review commitments:
- **Secure Fields (`isSecureTextEntry`):** iOS automatically switches to the system keyboard on password fields. Whenever `textDidChange(_:)` fires, `AksharKeyboardViewModel.handleContextDidChange(isSecureTextEntry:)` clears the composing buffer and revert history immediately.
- **Private / Incognito Sessions:** When `isPrivateSession == true`, `UserLexiconOverlay.recordRejection` is a guaranteed no-op inside `:core:nepali-linguistics`.
- **Mandatory Globe Key (App Store Review Guideline 4.4.1):** The future `UIInputViewController` MUST inspect `needsInputModeSwitchKey` and render the system globe switcher (`advanceToNextInputMode()` / `handleInputModeList(from:with:)`) whenever `true`.

---

## 3. App Group Offline Dictionary Sharing Design

To keep offline typing functional without Full Access while still supporting user customization and companion-edited dictionaries when permitted:

1. **Tier 1 — Read-Only Extension Bundle (Works Without Full Access):**
   - `akshar_ne_v1.tsv` (separable LGPL-2.1 MPP pack — see [`sdk/LICENSING.md`](../sdk/LICENSING.md)) and `akshar_en_v1.tsv` (SCOWL Permissive) are copied into the `AksharKeyboardExtension` resource bundle at build time alongside `PROVENANCE.json` and license notices.
   - If no external TSV is present (e.g., code-only builds), `:core:nepali-linguistics` automatically serves its Apache-2.0 built-in starter lexicons (`NepaliCoreLexicon.default()` and `EnglishWordEngine.builtIn()`).
2. **Tier 2 — Shared App Group Container (`group.org.akshar.keyboard.shared`):**
   - *Note:* `group.org.akshar.keyboard.shared` is a placeholder identifier pending permanent Apple Developer Team & App Store bundle ID registration.
   - Stores:
     - `user_lexicon_v1.tsv` (`UserLexiconOverlay` `# akshar-user-lexicon v1` format: personal words, shortcuts, blocked words, auto-correct rejections);
     - `custom_packs/` (optional user-imported `akshar-dict-v1` domain wordlists + `PROVENANCE.json`);
     - `preferences.json` & user-created Snygg-subset theme palettes.
   - **Concurrency & Corruption Safety:** Companion app writes use `NSFileCoordinator` + atomic file replacement (`Data.write(to:options:.atomic)`). Before swapping an updated dictionary pack, the host validates UTF-8 integrity, `# akshar-dict-v1` header version, and SHA-256 checksum — rolling back to the bundled Tier-1 pack on any failure (see [`sdk/API_STABILITY.md`](../sdk/API_STABILITY.md)).
   - **No iCloud Keystroke Backup:** Personal dictionary files in the App Group container MUST set `URLResourceValues.isExcludedFromBackup = true` so user words are not uploaded to iCloud Backup without explicit opt-in.

---

## 4. iOS Keyboard Extension Memory Budget (~30–48 MB Strict Jetsam Limit)

Apple's kernel Jetsam daemon enforces a hard, undocumented physical memory ceiling on keyboard extensions (typically **~30–48 MB** on memory-constrained iPhones, up to ~48–60 MB on newer hardware). Breaching the ceiling causes an immediate, silent **`SIGKILL` (`EXC_RESOURCE`)**, dropping the user back to Apple's system keyboard mid-sentence.

### Akshar iOS Memory Targets & Mitigations

| Metric | Target | Enforcement / Mitigation |
| :--- | :--- | :--- |
| **Steady-State Extension RSS** | **<= 15–20 MB** | Native lightweight UIKit key views (no Compose Multiplatform, no WebViews, no retained off-screen sticker bitmaps). |
| **Peak Extension RSS** | **< 25 MB** | Static `NepaliLinguisticsKit.xcframework` + compact sorted-array binary-search lexicons. |
| **Bakaman-Only Footprint** | Zero Romanized index RAM | `NepaliCoreLexicon.romanIndex` is lazily built on first Romanized query; Bakaman users never allocate phonetic hash tables. |
| **Large Lexicon Scaling (50k+ words)** | Read-only OS-pageable memory | Planned `.akd` binary trie/FST loaded via `mmap` read-only pages (Phase 6) so the OS can evict clean pages instead of counting them as dirty heap RAM. |
| **Memory Pressure Eviction** | Immediate cache purge | `UIInputViewController.didReceiveMemoryWarning()` calls `viewModel.handleMemoryWarning()` → `bridge.purgeTransientCaches()`, releasing transient autocorrect length-buckets and candidate caches immediately. |
| **Verification Gate** | Real hardware profiling | Mandatory Xcode Instruments (**VM Tracker** + **Allocations**) run on a constrained physical iPhone (3–4 GB RAM class), never Simulator alone. |

---

## 5. Building `NepaliLinguisticsKit.xcframework` on macOS (Xcode 16+)

> [!NOTE]
> Apple targets (`iosArm64`, `iosSimulatorArm64`, `iosX64`) can only be compiled on **macOS** with **Xcode 16+** installed. Linux CI runs JVM/Android checks; macOS CI builds and tests the KMP Apple framework.

### Prerequisites
- macOS 14.5+ (Sonoma) or macOS 15+ (Sequoia)
- **Xcode 16.0+** with iOS 18 SDK and Command Line Tools (`xcode-select --install`)
- **JDK 17** (Temurin / Azul Zulu)

### Step 1 — Run Shared KMP Linguistic Tests on iOS Simulator
```bash
./gradlew :core:nepali-linguistics:iosSimulatorArm64Test
```

### Step 2 — Assemble the Universal `NepaliLinguisticsKit.xcframework`
```bash
# Release XCFramework (recommended for device testing & Instruments RSS profiling)
./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitReleaseXCFramework

# Or assemble both Debug + Release XCFrameworks
./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitXCFramework
```

Generated artifact paths:
- Release: `core/nepali-linguistics/build/XCFrameworks/release/NepaliLinguisticsKit.xcframework`
- Debug: `core/nepali-linguistics/build/XCFrameworks/debug/NepaliLinguisticsKit.xcframework`

### Step 3 — Linking in Xcode 16+ (Weeks 6–10 Workspace Setup)
When creating the Xcode project for `AksharApp` and `AksharKeyboardExtension`:
1. Drag `NepaliLinguisticsKit.xcframework` into **Frameworks, Libraries, and Embedded Content** for **both** `AksharApp` and `AksharKeyboardExtension`.
2. Set Embed mode to **Do Not Embed** — `:core:nepali-linguistics/build.gradle.kts` builds `NepaliLinguisticsKit` with `isStatic = true`, so embedding a static framework into an app bundle triggers App Store validation error `ITMS-90206`.
3. Add `ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift` and `ios/AksharKeyboard/Sources/AksharKeyboardViewModel.swift` to the `AksharKeyboardExtension` target (and optionally share them with `AksharApp` for the interactive typing sandbox).
4. Keep `RequestsOpenAccess` set to `NO` during core offline validation and verify all four modes (Bakaman, Romanized, Direct Alphabet, English) plus `< 20 MB` RSS in Xcode Instruments before enabling optional Full Access features.

---

## Related Documentation

- [`docs/IOS.md`](../docs/IOS.md) — Full iOS feasibility assessment & Android-vs-iOS feature parity matrix
- [`sdk/README.md`](../sdk/README.md) — Akshar SDK overview & public KMP API reference
- [`sdk/API_STABILITY.md`](../sdk/API_STABILITY.md) — SemVer & `akshar-dict-v1` schema/rollback policy
- [`sdk/LICENSING.md`](../sdk/LICENSING.md) — Apache-2.0 code vs. optional dictionary data licensing
- [`sdk/examples/ios-swift/AksharEngineSwiftExample.swift`](../sdk/examples/ios-swift/AksharEngineSwiftExample.swift) — Minimal standalone Swift usage example
