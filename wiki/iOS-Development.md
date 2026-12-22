# iOS Development

Akshar's iOS app pairs an early-prototype **native Swift UIKit keyboard extension (`UIInputViewController`) + SwiftUI companion app** with Akshar's shared Kotlin Multiplatform engine compiled as static **`NepaliLinguisticsKit.xcframework`** - reusing 100% of Akshar's Nepali linguistic logic without embedding Compose Multiplatform inside Apple's memory-constrained keyboard extension process.

> [!IMPORTANT]
> **Status - Early prototype (Android stays the priority):**
> An early native iOS app is in [`ios/`](https://github.com/Rajsitaula/akshar/tree/main/ios): a SwiftUI companion app and a UIKit keyboard extension with Bakaman, Romanized Nepali, Direct Alphabet and English modes, running on the shared KMP engine [`:core:nepali-linguistics`](Akshar-Engine). Build it from source in Xcode ([`ios/README.md`](https://github.com/Rajsitaula/akshar/blob/main/ios/README.md)); CI builds it for the iOS Simulator on macOS.
> - **Not released:** no TestFlight or App Store build, and no testing on physical iPhones yet. See the known limitations in [`ios/README.md`](https://github.com/Rajsitaula/akshar/blob/main/ios/README.md).
> - **Maintainer time:** none planned until Android v1.0. The prototype is community-contributed, and Milestones 7–8 remain open without dates.

---

## Configured Apple KMP Targets & Artifacts

<!-- AKSHAR:GENERATED:START id="ios-targets" -->
| Property | Verified Configuration | Source |
| :--- | :--- | :--- |
| **XCFramework Name** | `NepaliLinguisticsKit.xcframework` | [`core/nepali-linguistics/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/build.gradle.kts) |
| **Linkage** | `isStatic = true` | [`core/nepali-linguistics/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/build.gradle.kts) |
| **Apple Targets** | `iosArm64`, `iosSimulatorArm64`, `iosX64` | [`core/nepali-linguistics/build.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/core/nepali-linguistics/build.gradle.kts) |
| **KMP-Only Gradle Flag** | `-Pakshar.kmpOnly=true` (skips Android modules on macOS CI) | [`settings.gradle.kts`](https://github.com/Rajsitaula/akshar/blob/main/settings.gradle.kts) |
| **Swift Sources** | [`AksharKeyboardLayoutView.swift`](https://github.com/Rajsitaula/akshar/blob/main/ios/AksharKeyboard/Sources/AksharKeyboardLayoutView.swift), [`AksharKeyboardViewController.swift`](https://github.com/Rajsitaula/akshar/blob/main/ios/AksharKeyboard/Sources/AksharKeyboardViewController.swift), [`AksharKeyboardViewModel.swift`](https://github.com/Rajsitaula/akshar/blob/main/ios/AksharKeyboard/Sources/AksharKeyboardViewModel.swift), [`AksharLinguisticsBridge.swift`](https://github.com/Rajsitaula/akshar/blob/main/ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift) | [`ios/README.md`](https://github.com/Rajsitaula/akshar/blob/main/ios/README.md) |
| **macOS CI Job** | `ios-kmp-verify` (`compileKotlinIosArm64`, `iosSimulatorArm64Test`, `linkDebugFrameworkIosSimulatorArm64`, then `xcodebuild` of the app for the iOS Simulator) | [`.github/workflows/android.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/android.yml) |
<!-- AKSHAR:GENERATED:END id="ios-targets" -->

---

## Native iOS System Architecture

```mermaid
flowchart LR
    subgraph SharedCore["Shared KMP Core (Single Source of Truth)"]
        KMP[":core:nepali-linguistics (org.akshar.linguistics.*)"]
        XCF["NepaliLinguisticsKit.xcframework (Static)"]
        KMP --> XCF
    end

    subgraph Extension["AksharKeyboardExtension (Planned Native UIKit)"]
        VC["UIInputViewController (Keycaps, Popups, Candidate Bar, Globe)"]
        VM["AksharKeyboardViewModel (Modes, Buffer, 1-Tap Revert)"]
        Bridge["AksharLinguisticsBridge (Swifty Protocol + KMP Adapter)"]
        BundledDict["Read-Only Bundled Dictionaries (Works WITHOUT Full Access)"]
        VC <--> VM
        VM <--> Bridge
        BundledDict --> Bridge
    end

    subgraph Companion["AksharApp (Planned SwiftUI Companion)"]
        AppUI["Onboarding, Typing Sandbox, Themes, User Dictionary, BS Calendar"]
        AppGroup["App Group Container (Optional Sync When Full Access Allowed)"]
        AppUI <--> AppGroup
    end

    XCF --> Bridge
    XCF --> AppUI
    Bridge -. "Optional Sync" .-> AppGroup
```

### Swift Files (`ios/`)
- **`AksharApp/AksharApp.swift`, `AksharApp/AksharHomeView.swift`:** SwiftUI companion app with keyboard setup steps, privacy notes and a typing test area.
- **`AksharKeyboard/Sources/AksharKeyboardViewController.swift`:** The `UIInputViewController` host. Creates the engine and view model, wires the system globe key and writes text through `UITextDocumentProxy`.
- **`AksharKeyboard/Sources/AksharKeyboardLayoutView.swift`:** UIKit key layouts for all four modes and the suggestion bar.
- **`AksharLinguisticsBridge.swift`:** Defines protocol `AksharLinguisticsEngine`, Swifty value types (`AksharCandidate`, `AksharComposeResult`, `AksharInputMode`, `AksharBakamanVariant`), `#if canImport(NepaliLinguisticsKit)` KMP adapter (`KmpAksharLinguisticsBridge`), and explicit unlinked stub error (`AksharBridgeError.xcframeworkNotLinked`).
- **`AksharKeyboardViewModel.swift`:** Coordinates Bakaman, Romanized Nepali, Direct Alphabet, and English modes, manages composing buffers cleanly over Apple's `UITextDocumentProxy` (`AksharTextDocumentSink`, UTF-16 code unit indexing), implements 1-tap auto-commit revert with private-session-safe rejection learning, and purges caches on memory warnings.

---

## Hard Apple Platform Constraints & Non-Negotiable Guarantees

1. **Core Offline Typing Works 100% WITHOUT "Allow Full Access":**
   - With `RequestsOpenAccess` OFF, users get full Bakaman, Romanized Nepali, Direct Alphabet, English QWERTY, Devanagari Unicode composition, bundled on-device Nepali & English suggestions, built-in offline themes, Bikram Sambat dates, and Nepali snippets.
   - Only Apple-restricted features require optional Full Access (transparently disclosed): `UIImpactFeedbackGenerator` haptics, App Group sync of companion-edited `UserLexiconOverlay` (`isExcludedFromBackup = true` for iCloud exclusion), and explicit user-triggered `UIPasteboard` copy-paste for images/stickers.
2. **Strict Jetsam Memory Budget (~30–48 MB Extension Ceiling):**
   - Steady-state target **≤ 15–20 MB RSS** (peak **< 25 MB**) verified on constrained physical iPhones via Xcode Instruments (VM Tracker + Allocations), never Simulator alone.
   - `NepaliCoreLexicon.romanIndex` is lazily initialized so Bakaman-only users never allocate phonetic tables; `didReceiveMemoryWarning()` invokes `viewModel.handleMemoryWarning()` → `bridge.purgeTransientCaches()`.
   - Planned Phase 6 binary `.akd` trie/FST format will use OS-pageable read-only `mmap` pages.
3. **Platform Rules Respected Cleanly (Zero Private APIs):**
   - **Secure fields (`isSecureTextEntry`):** iOS automatically reverts to Apple's keyboard; `handleContextDidChange(isSecureTextEntry:)` clears composing/revert buffers immediately.
   - **Microphone:** Apple blocks live audio capture inside keyboard extensions; Akshar guides users to Apple System Dictation rather than using private workarounds.
   - **Clipboard:** No passive background clipboard scraping; replaced by explicit user-managed Pinned Snippets in `AksharApp`.
   - **App Store Review Guideline 4.4.1:** Always inspect `needsInputModeSwitchKey` to show the mandatory Globe switcher when required, and link `NepaliLinguisticsKit.xcframework` with **Do Not Embed** (embedding a static XCFramework causes `ITMS-90206`).

---

## Building & Testing on macOS (Xcode 16+)

Prerequisites: macOS 14.5+, Xcode 16.0+ with Command Line Tools (`xcode-select --install`), and JDK 17. Passing `-Pakshar.kmpOnly=true` skips Android SDK, NDK, and Rust completely:

```bash
./gradlew -Pakshar.kmpOnly=true \
  :core:nepali-linguistics:compileKotlinIosArm64 \
  :core:nepali-linguistics:iosSimulatorArm64Test \
  :core:nepali-linguistics:assembleNepaliLinguisticsKitReleaseXCFramework
```

---

## Related Wiki Pages & Source Links

- **Wiki:** [Akshar Engine](Akshar-Engine) · [Akshar SDK](Akshar-SDK) · [Build From Source](Build-From-Source) · [Roadmap](Roadmap)
- **Repository:** [`ios/README.md`](https://github.com/Rajsitaula/akshar/blob/main/ios/README.md) · [`docs/IOS.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/IOS.md) · [`sdk/examples/ios-swift/AksharEngineSwiftExample.swift`](https://github.com/Rajsitaula/akshar/blob/main/sdk/examples/ios-swift/AksharEngineSwiftExample.swift)
