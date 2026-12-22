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

# Akshar for iOS - Native Prototype & KMP Bridge

> [!IMPORTANT]
> **Implementation status:** This folder now includes an Xcode project with a SwiftUI companion app and a native UIKit keyboard extension. The extension supports Bakaman, Romanized Nepali, Direct Alphabet, and English through the shared Kotlin Multiplatform engine. The app guides keyboard setup and offers a typing sandbox. It is an early development build, not a TestFlight or App Store release; physical-device profiling and broader parity work remain.

For the full Apple platform feasibility analysis and Android-vs-iOS feature parity matrix, see [`docs/IOS.md`](../docs/IOS.md).

---

## 1. Run the iOS app

Requires macOS, Xcode 16 or newer, JDK 17+, and the repository's Gradle prerequisites. The shared engine framework is built locally and is not checked into git.

```bash
# From the repository root: produce the static KMP framework the Xcode project links.
# -Pakshar.kmpOnly=true skips the Android modules, so no Android SDK, NDK or Rust is needed.
./gradlew -Pakshar.kmpOnly=true :core:nepali-linguistics:assembleNepaliLinguisticsKitReleaseXCFramework

# Build the companion app and keyboard extension for the iOS Simulator (CI runs the same build).
xcodebuild \
  -project ios/Akshar.xcodeproj \
  -scheme Akshar \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath ios/build \
  CODE_SIGNING_ALLOWED=NO \
  build

# Boot any installed simulator (list them with `xcrun simctl list devices available`),
# then install and launch the app on it.
xcrun simctl boot "<simulator name>"
xcrun simctl install booted ios/build/Build/Products/Debug-iphonesimulator/Akshar.app
xcrun simctl launch booted org.projectakshar.keyboard.ios
```

In the simulator, enable the keyboard under **Settings → General → Keyboard → Keyboards → Add New Keyboard → Akshar**. Full Access is not needed for core offline typing. For a physical device, select a signing team for both Xcode targets.

The SwiftUI app includes setup guidance and a typing test field. The extension provides Bakaman, Romanized, Direct Alphabet, and English modes, candidate selection, smart backspace, layout switching, and the required iOS input-mode switch key. Core language logic is delegated to the shared KMP bridge; Swift does not implement its own transliterator.

### Known limitations of the prototype

- Not yet tested on a physical iPhone or iPad; memory, latency and VoiceOver have not been profiled.
- No numbers or symbols layer: only `,`, `.` and `।` are available besides letters.
- No long-press popups, no key repeat on Backspace, and no visible revert chip (Backspace right after an automatic conversion still reverts it).
- Light appearance only; Dark Mode colours are not implemented in the app or the keyboard.
- Only the KMP built-in starter lexicons are loaded, so Romanized suggestions are far less complete than on Android.
- The keyboard redraws all keys on every change; this is simple but not yet optimised.
- Deleting by `UITextDocumentProxy.deleteBackward()` assumes one call removes one UTF-16 unit; this needs checking on device with Devanagari candidates and reverts.
- Romanized auto-conversion is not yet switched off in email, web-address, username and one-time-code fields; the keyboard does not read `keyboardType` or `textContentType` yet.
- Tapping to move the cursor inside the same text field does not reset the word being typed, so the next Space can replace the wrong text.

## 2. System Architecture

iOS isolates third-party keyboards inside a tightly sandboxed **App Extension** (`UIInputViewController`) with strict physical RAM ceilings and startup latency requirements. Akshar therefore pairs a **native Swift UIKit keyboard extension + SwiftUI companion app** with the shared **Kotlin Multiplatform XCFramework (`NepaliLinguisticsKit.xcframework`)** - **never** duplicating Nepali linguistic logic in Swift, and **never** embedding Compose Multiplatform inside the keyboard extension.

```mermaid
flowchart LR
    subgraph SharedCore["Shared KMP Core (Single Source of Truth)"]
        KMP[":core:nepali-linguistics\n(org.akshar.linguistics.*)"]
        XCF["NepaliLinguisticsKit.xcframework\n(Static: iosArm64 + iosSimulatorArm64 + iosX64)"]
        KMP --> XCF
    end

    subgraph Extension["AksharKeyboardExtension (Native UIKit)"]
        VC["UIInputViewController\n(Keycaps, Popups, Candidate Bar, Globe Key)"]
        VM["AksharKeyboardViewModel\n(Mode State, Buffer, 1-Tap Revert)"]
        Bridge["AksharLinguisticsBridge\n(Swifty Protocol + KMP Adapter)"]
        BundledDict["KMP Built-In Offline Starter Lexicons"]
        VC <--> VM
        VM <--> Bridge
        BundledDict -->|"Works WITHOUT Full Access"| Bridge
    end

    subgraph Companion["AksharApp (SwiftUI Companion)"]
        AppUI["Keyboard Setup,\nTyping Sandbox, Privacy Guide"]
        AppGroup["Planned App Group\n(User Lexicon, Themes, Preferences)"]
        AppUI <--> AppGroup
    end

    XCF --> Bridge
    Bridge -. "Optional Read/Write Sync\n(When Full Access Allowed)" .-> AppGroup
```

The App Group and its synced data are design targets, not part of the current Xcode targets.

### Swift Modules (`ios/AksharKeyboard/Sources/`)

| File | Role | Status |
| :--- | :--- | :--- |
| [`AksharLinguisticsBridge.swift`](./AksharKeyboard/Sources/AksharLinguisticsBridge.swift) | Protocol (`AksharLinguisticsEngine`), Swifty value types (`AksharCandidate`, `AksharComposeResult`, `AksharInputMode`, `AksharBakamanVariant`), `#if canImport(NepaliLinguisticsKit)` KMP adapter (`KmpAksharLinguisticsBridge`), and explicit unlinked stub error (`AksharBridgeError.xcframeworkNotLinked`). | Linked into the extension |
| [`AksharKeyboardViewModel.swift`](./AksharKeyboard/Sources/AksharKeyboardViewModel.swift) | Platform-independent Swift state coordinator for **Bakaman**, **Romanized Nepali**, **Direct Alphabet**, and **English** modes, `UITextDocumentProxy`-compatible composing buffer management, candidate selection, **1-tap auto-commit revert** with private-session-safe rejection learning, and memory-warning cache eviction. | Wired into the keyboard extension |
| [`AksharKeyboardLayoutView.swift`](./AksharKeyboard/Sources/AksharKeyboardLayoutView.swift) | Native UIKit keycaps, candidates, mode switch, Devanagari punctuation, and parchment/indigo styling. | Implemented |
| [`AksharKeyboardViewController.swift`](./AksharKeyboard/Sources/AksharKeyboardViewController.swift) | `UIInputViewController`, host text proxy adapter, required globe key, and cache eviction. | Implemented |
| [`AksharApp/`](./AksharApp) | SwiftUI companion app, keyboard setup steps, offline privacy summary, layouts, and typing sandbox. | Implemented |

> **Why `UITextDocumentProxy` drives our composing buffer design:** Unlike Android's `InputConnection.setComposingText(...)`, Apple's `UITextDocumentProxy` exposes only `insertText(_:)`, `deleteBackward()`, and a limited `documentContextBeforeInput` window - with no native composing underline span. `AksharKeyboardViewModel` isolates all document mutations behind `AksharTextDocumentSink` (`applyComposeResult(_:)` and `deletePlatformBackward()`) using UTF-16 code unit counts matching Kotlin/ObjC `NSString` indexing.

---

## 3. Full Access Privacy Policy (Zero Full Access Required for Offline Typing!)

Akshar enforces a **non-negotiable iOS privacy guarantee**:

> **Core Nepali and English typing MUST work 100% with "Allow Full Access" turned OFF (`RequestsOpenAccess = NO` / user toggle disabled).**

The current prototype provides the four basic layouts and the KMP built-in starter lexicons without Full Access. The additional capabilities in the following table are long-term parity targets; they are not all implemented in this early build.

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
- **Secure Fields (`isSecureTextEntry`):** iOS automatically switches to the system keyboard on password fields. The extension clears transient composing state when it disappears.
- **Private / Incognito Sessions:** When `isPrivateSession == true`, `UserLexiconOverlay.recordRejection` is a guaranteed no-op inside `:core:nepali-linguistics`.
- **Mandatory Globe Key (App Store Review Guideline 4.4.1):** `UIInputViewController` inspects `needsInputModeSwitchKey` and renders the system globe switcher (`advanceToNextInputMode()` / `handleInputModeList(from:with:)`) whenever `true`.

---

## 4. App Group Offline Dictionary Sharing Design

To keep offline typing functional without Full Access while still supporting user customization and companion-edited dictionaries when permitted:

1. **Tier 1 - Read-Only Extension Bundle (Works Without Full Access):**
   - `akshar_ne_v1.tsv` (separable LGPL-2.1 MPP pack - see [`sdk/LICENSING.md`](../sdk/LICENSING.md)) and `akshar_en_v1.tsv` (SCOWL Permissive) are copied into the `AksharKeyboardExtension` resource bundle at build time alongside `PROVENANCE.json` and license notices.
   - If no external TSV is present (e.g., code-only builds), `:core:nepali-linguistics` automatically serves its Apache-2.0 built-in starter lexicons (`NepaliCoreLexicon.default()` and `EnglishWordEngine.builtIn()`).
2. **Tier 2 - Shared App Group Container (`group.org.akshar.keyboard.shared`):**
   - *Note:* `group.org.akshar.keyboard.shared` is a placeholder identifier pending permanent Apple Developer Team & App Store bundle ID registration.
   - Stores:
     - `user_lexicon_v1.tsv` (`UserLexiconOverlay` `# akshar-user-lexicon v1` format: personal words, shortcuts, blocked words, auto-correct rejections);
     - `custom_packs/` (optional user-imported `akshar-dict-v1` domain wordlists + `PROVENANCE.json`);
     - `preferences.json` & user-created Snygg-subset theme palettes.
   - **Concurrency & Corruption Safety:** Companion app writes use `NSFileCoordinator` + atomic file replacement (`Data.write(to:options:.atomic)`). Before swapping an updated dictionary pack, the host validates UTF-8 integrity, `# akshar-dict-v1` header version, and SHA-256 checksum - rolling back to the bundled Tier-1 pack on any failure (see [`sdk/API_STABILITY.md`](../sdk/API_STABILITY.md)).
   - **No iCloud Keystroke Backup:** Personal dictionary files in the App Group container MUST set `URLResourceValues.isExcludedFromBackup = true` so user words are not uploaded to iCloud Backup without explicit opt-in.

---

## 5. iOS Keyboard Extension Memory Budget (~30–48 MB Strict Jetsam Limit)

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

## 6. Building `NepaliLinguisticsKit.xcframework` on macOS (Xcode 16+)

> [!NOTE]
> Apple targets (`iosArm64`, `iosSimulatorArm64`, `iosX64`) can only be compiled on **macOS** with **Xcode 16+** installed. Linux CI runs JVM/Android checks; macOS CI builds and tests the KMP Apple framework.

### Prerequisites
- macOS 14.5+ (Sonoma) or macOS 15+ (Sequoia)
- **Xcode 16.0+** with iOS 18 SDK and Command Line Tools (`xcode-select --install`)
- **JDK 17** (Temurin / Azul Zulu)

### Step 1 - Run Shared KMP Linguistic Tests on iOS Simulator
```bash
./gradlew :core:nepali-linguistics:iosSimulatorArm64Test
```

### Step 2 - Assemble the Universal `NepaliLinguisticsKit.xcframework`
```bash
# Release XCFramework (recommended for device testing & Instruments RSS profiling)
./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitReleaseXCFramework

# Or assemble both Debug + Release XCFrameworks
./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitXCFramework
```

Generated artifact paths:
- Release: `core/nepali-linguistics/build/XCFrameworks/release/NepaliLinguisticsKit.xcframework`
- Debug: `core/nepali-linguistics/build/XCFrameworks/debug/NepaliLinguisticsKit.xcframework`

### Step 3 - Build the Xcode app and extension

The shared `Akshar` scheme in [`Akshar.xcodeproj`](./Akshar.xcodeproj) builds the SwiftUI app and embeds `AksharKeyboardExtension`. The extension links the static XCFramework using **Do Not Embed** behavior. `RequestsOpenAccess` remains `NO`; the extension starts with the KMP built-in offline lexicons. Physical-device memory profiling and the additional App Group, theme, calendar, and personal-dictionary features are still future work.

Use the simulator build and install commands in [Run the iOS app](#1-run-the-ios-app). For physical-device builds, select an Apple Developer signing team for both targets in Xcode.

---

## Related Documentation

- [`docs/IOS.md`](../docs/IOS.md) - Full iOS feasibility assessment & Android-vs-iOS feature parity matrix
- [`sdk/README.md`](../sdk/README.md) - Akshar SDK overview & public KMP API reference
- [`sdk/API_STABILITY.md`](../sdk/API_STABILITY.md) - SemVer & `akshar-dict-v1` schema/rollback policy
- [`sdk/LICENSING.md`](../sdk/LICENSING.md) - Apache-2.0 code vs. optional dictionary data licensing
- [`sdk/examples/ios-swift/AksharEngineSwiftExample.swift`](../sdk/examples/ios-swift/AksharEngineSwiftExample.swift) - Minimal standalone Swift usage example
