# Akshar iOS Feasibility Analysis & Planned Architecture

> [!IMPORTANT]
> **Implementation Status (Verified)**: This repository is currently an Android Gradle project derived from FlorisBoard (`2a44855c`). No iOS Xcode target exists yet. This document defines Akshar's **technical feasibility assessment, hard Apple platform constraints, planned Swift + KMP architecture, and transparent Android-vs-iOS feature parity matrix** so shared linguistic work (`:core:nepali-linguistics`) is designed cleanly for iOS from day one.

- **Related ADRs**: [ADR-0002 (Shared KMP Linguistic Core)](./adr/0002-shared-cross-platform-linguistic-core.md), [ADR-0003 (Branding & Identity)](./adr/0003-branding-and-coexistence.md), [ADR-0004 (Offline vs Full Variants)](./adr/0004-distribution-variants-offline-vs-full.md)
- **Related Docs**: [ARCHITECTURE.md](./ARCHITECTURE.md), [UI_UX_DESIGN.md](./UI_UX_DESIGN.md)

---

## 1. Planned iOS System Architecture

Unlike Android - where Jetpack Compose renders both the companion app and the IME service inside a single process - iOS strictly isolates custom keyboards into a memory-constrained **App Extension** (`UIInputViewController`) hosted inside a separate sandboxed process.

For this reason, Akshar's planned iOS architecture uses **native Swift UI (`UIInputViewController` + SwiftUI companion app)** combined with the shared **Kotlin Multiplatform (`:core:nepali-linguistics`) XCFramework** and versioned read-only linguistic resource bundles - **NOT** Compose Multiplatform inside the keyboard extension (which would risk violating Apple's strict Jetsam memory ceiling and cold-start latency budget).

```mermaid
flowchart LR
    subgraph SharedKMP["Shared Cross-Platform Assets & Core"]
        KMP[":core:nepali-linguistics (KMP commonMain)"]
        Res["Versioned Shared Linguistic Resources (Binary Trie/FST, Layouts, Translit Tables, CLDR Emoji)"]
        XCF["NepaliLinguisticsKit.xcframework (iosArm64 + iosSimulatorArm64)"]
        KMP --> XCF
    end

    subgraph iOSBundle["Akshar iOS App Bundle"]
        Companion["AksharApp (SwiftUI Companion: Onboarding, Settings, Themes, Dictionary, Pack Manager)"]
        Ext["AksharKeyboardExtension (Native Swift UIInputViewController)"]
        AppGroup["App Group Container (Shared Prefs, User Dictionary, Custom Themes - Requires Full Access to Write/Share)"]
    end

    XCF --> Ext
    XCF --> Companion
    Res -->|"Read-Only Bundle (Works WITHOUT Full Access)"| Ext
    Res --> Companion
    Companion <--> AppGroup
    Ext -. "Optional Sync When Full Access Granted" .-> AppGroup
```

### Component Responsibilities

| Component | Technology | Role |
| :--- | :--- | :--- |
| **`AksharKeyboardExtension`** | Native Swift + UIKit (`UIInputViewController`, `UITextDocumentProxy`) | Ultra-fast, low-RAM key rendering, Devanagari keycaps, popup previews, candidate strip, globe (`needsInputModeSwitchKey`) switcher, and lightweight theme renderer reading Akshar's Snygg-compatible theme subset. |
| **`AksharApp`** | SwiftUI | Guided iOS Settings onboarding (explaining Full Access honestly), interactive Nepali typing sandbox, layout & theme customization, user dictionary management, Bikram Sambat utilities, and open-source attributions. |
| **`NepaliLinguisticsKit.xcframework`** | Kotlin Multiplatform (`:core:nepali-linguistics`) | Identical Bakaman, Romanized transliteration, Direct Alphabet, Devanagari Unicode composition, compact trie/FST prediction, emoji search, stylish text, and BS calendar logic as Android ([ADR-0002](./adr/0002-shared-cross-platform-linguistic-core.md)). |
| **Versioned Shared Resources** | Read-only binary files in extension bundle | Shipped inside the extension bundle so **all core Nepali typing and offline predictions work even when Full Access is OFF**. |
| **App Group Container** | `group.<production-bundle-id>.shared` | Shared SQLite/JSON storage for user-created themes, learned dictionary words, and customized preferences when the user opts into sharing between companion app and extension. |

---

## 2. Hard Apple Platform Constraints & Engineering Mitigations

Every constraint below is a documented iOS/iPadOS platform reality that Akshar MUST respect cleanly - never bypass or work around with private APIs.

### 2.1 Jetsam Memory Ceiling (~30–60 MB Physical RAM)
- **Constraint**: iOS enforces a strict per-extension physical memory limit via the kernel Jetsam daemon (historically ~30–48 MB on older iPhones and ~48–60 MB on newer devices, though Apple does not publish a guaranteed fixed number). Exceeding this ceiling triggers an **instant, silent `SIGKILL` (`EXC_RESOURCE`)** - the keyboard disappears mid-sentence and falls back to Apple's system keyboard.
- **Engineering Mitigations**:
  1. Target a **<= 15–20 MB steady-state RSS** (hard ceiling target **< 25 MB peak**) inside `AksharKeyboardExtension`.
  2. Use lightweight native UIKit views (or carefully profiled minimal view hierarchies) for key rows; avoid retaining off-screen emoji grids or decoded sticker bitmaps in memory.
  3. Store Nepali/English lexicons and transliteration tables in **read-only memory-mapped (`mmap`) compact binary tries/FSTs** so read-only pages can be paged cleanly by the OS rather than consuming dirty heap RAM ([ADR-0002](./adr/0002-shared-cross-platform-linguistic-core.md)).
  4. Handle `didReceiveMemoryWarning()` aggressively by purging candidate caches, emoji search indices, and popup layers immediately.
  5. Profile RSS continuously with Xcode Instruments (VM Tracker + Allocations) on constrained physical iPhones (e.g., 3–4 GB RAM iPhone SE / older models), not only high-RAM simulators.

### 2.2 Full Access (`RequestsOpenAccess` / `UIEnableOpenAccess`) Sandbox
- **Constraint**: By default, iOS runs keyboard extensions in a tight sandbox with **no network access, no shared App Group container write/read synchronization across processes (on strict configurations), restricted pasteboard access, and limited haptic APIs** unless the user manually toggles **"Allow Full Access"** in iOS Settings (which displays Apple's warning that the developer could transmit anything typed).
- **Non-Negotiable Akshar Guarantee**:
  > **Core Nepali typing MUST work 100% WITHOUT Full Access.**
  >
  > With Full Access turned **OFF**, users MUST be able to type seamlessly using **Bakaman/Traditional, Romanized phonetic transliteration, Direct Alphabet, and English QWERTY**, with full **Devanagari Unicode composition, bundled on-device Nepali/English word predictions, built-in offline themes, CLDR emoji + Nepali emoji search, stylish Unicode text, and Bikram Sambat date insertion**.
- **What Requires Full Access on iOS (Transparently Disclosed)**:
  - Reading/writing shared preferences, custom user themes, and companion-edited user dictionary entries via the App Group container (depending on iOS container permissions).
  - Reading/writing `UIPasteboard` (needed for sticker/image copy-paste insertion and manual snippet saving).
  - Reliable haptic feedback (`UIImpactFeedbackGenerator` requires Full Access on iOS).
  - Any optional opt-in online features (never enabled by default; zero ads or telemetry regardless of Full Access state).
- **Transparency UX**: The companion app explicitly tells users: *"You do NOT need to enable Full Access to type in Nepali."* Users only toggle Full Access if they want haptics, custom theme sync from the companion app, or pasteboard-based stickers.

### 2.3 Secure Text Fields & System-Enforced Reversion
- **Constraint**: Whenever focus moves to an `isSecureTextEntry` field (passwords, PINs, OTP codes) or restricted system inputs (e.g., certain phone-pad/numeric fields), iOS **automatically dismisses third-party keyboards** and displays Apple's built-in keyboard.
- **Mitigation**: Embrace this as a security feature. Do not store sensitive buffers across `textWillChange` / `textDidChange` transitions, and clear any active Romanized composing buffer immediately when the text field changes.

### 2.4 No Direct Microphone / Audio Capture Inside Keyboard Extensions
- **Constraint**: iOS prohibits keyboard extensions from accessing the microphone (`AVAudioEngine`, `SFSpeechRecognizer` live audio capture, or `NSMicrophoneUsageDescription` capture inside the extension process).
- **Sanctioned Paths Evaluated**:
  1. **System Dictation Fallback (Recommended Default)**: Guide users to tap the system Globe / Dictation control when they want Apple's built-in dictation.
  2. **Optional Companion-App Dictation Handoff (Evaluated Carefully)**: Using Apple's permitted `openURL` mechanism to briefly launch `AksharApp` to record Nepali speech and return via App Group / pasteboard. Because this causes a jarring app-switch and faces strict App Store Review scrutiny, it will only be considered if user research confirms clear value and Apple guidelines explicitly allow the flow.
- **Hard Rule**: Akshar will **never** use private APIs, background audio keep-alive tricks, or undocumented workarounds to bypass Apple's microphone restriction.

### 2.5 Clipboard / Pasteboard Throttling & iOS Privacy Prompts
- **Constraint**: Unlike Android's background `ClipboardManager.OnPrimaryClipChangedListener`, iOS keyboard extensions cannot silently monitor the system clipboard in the background. Furthermore, starting in iOS 16+, reading `UIPasteboard.general` programmatically triggers an intrusive system **"Allow Paste"** confirmation banner.
- **Mitigation**:
  - Do **not** attempt passive background clipboard history on iOS.
  - Instead, offer an explicit, user-triggered **"Saved Snippets / Pinned Phrases"** library managed inside `AksharApp` (or saved explicitly via a deliberate paste button when the user grants permission).

### 2.6 Rich Content Insertion (Stickers, Images, GIFs)
- **Constraint**: iOS has no direct equivalent to Android's `InputConnectionCompat.commitContent()` (`UITextDocumentProxy` only supports `insertText(_:)` and `deleteBackward()`).
- **Mitigation**:
  - **Unicode Emoji, Kaomoji & Stylish Text**: Insert directly via `textDocumentProxy.insertText(...)` - works everywhere without Full Access.
  - **Images / Stickers / Optional GIFs**: Require copying the image payload to `UIPasteboard.general` (requires Full Access) and showing an honest inline toast: *"Copied! Tap the text field and choose Paste."* Never pretend direct one-tap image insertion exists on iOS.

### 2.7 App Store Review Guidelines & Platform Compliance
To pass Apple App Review reliably (particularly **Guideline 4.4.1 - Keyboard Extensions**):
1. **Mandatory Globe / Next-Keyboard Key**: Always inspect `UIInputViewController.needsInputModeSwitchKey` and render the system globe button (`advanceToNextInputMode()` / `handleInputModeList(from:with:)`) whenever true (older/home-button iPhones and iPads; avoid duplicate globe clutter when false on Face ID iPhones that provide a system chin globe).
2. **Functional Standalone Keyboard Without Full Access**: Apple rejects keyboard apps that refuse to type unless Full Access is granted. Akshar's core design satisfies this natively.
3. **Meaningful Companion App**: `AksharApp` must provide genuine standalone utility (interactive typing test pad, layout reference charts, theme studio, dictionary manager, BS calendar utility, privacy transparency).
4. **Honest App Privacy Nutrition Labels**: Declare **"Data Not Collected"** for the offline/core keyboard, accurately disclosing any optional opt-in online providers if shipped in an iOS build.
5. **No Ads, No Dark Patterns, No External Payment Steering**: Akshar is 100% free and open-source; zero paywalls or in-app ad SDKs.

---

## 3. Transparent Android vs. iOS Feature Parity Matrix

This matrix sets honest user and engineering expectations between Android (Phase 1 primary platform) and iOS (planned Phase 2+ platform).

| Feature / Capability | Android (`offline` / `full`) | Planned iOS (`No Full Access`) | Planned iOS (`With Full Access`) | Parity Classification & Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Nepali Bakaman / Traditional Layout** | Full | Full | Full | **Full Parity** (shared KMP specs) |
| **Nepali Romanized Phonetic Typing** | Full | Full | Full | **Full Parity** (shared KMP transliterator) |
| **Nepali Direct Alphabet (कखग) Layout** | Full | Full | Full | **Full Parity** (shared KMP specs) |
| **English QWERTY + Fast Bilingual Switch** | Full | Full | Full | **Full Parity** |
| **Devanagari Unicode Composition & Smart Backspace** | Full | Full | Full | **Full Parity** (note: `UITextDocumentProxy.documentContextBeforeInput` has narrower context window than Android `InputConnection`) |
| **On-Device Nepali/English Predictions & Conservative Autocorrect** | Full | Full (bundled trie) | Full (bundled + synced user dict) | **Full Parity** (core) / **Partial** (user-dict sync needs Full Access) |
| **Built-In Free Themes (Parchment, Himalayan Night, AMOLED, etc.)** | Full (Snygg v2) | Full (bundled theme pack) | Full (+ custom companion themes) | **Full Parity** for built-in themes |
| **Material You Dynamic Wallpaper Color** | Full (Android 12+) | N/A | N/A | **Android Only** (iOS uses System Light/Dark dynamic colors instead) |
| **CLDR Emoji Palette + Nepali/English Emoji Search** | Full | Full | Full | **Full Parity** |
| **Stylish Unicode Text & BS Calendar / Nepali Numerals** | Full | Full | Full | **Full Parity** (shared KMP) |
| **Haptic Feedback on Key Press** | Full (`VIBRATE`) | Not available (iOS restriction) | Supported (`UIImpactFeedbackGenerator`) | **Full Access Required on iOS** |
| **Passive Background Clipboard History** | Full (Room DB) | Not permitted by iOS | Not permitted by iOS (replaced by manual Pinned Snippets) | **Android Only** (platform-adapted snippets on iOS) |
| **Direct Image / Sticker / GIF Insertion** | App-dependent (`commitContent`) | Not supported | Copy to Pasteboard + user Paste | **Partial / Platform-Adapted** |
| **Floating / Interactive Free-Resize Keyboard Window** | Full (`ImeWindowController`) | Platform-managed (iPadOS floating only) | Platform-managed | **Android Only** (custom free-floating) |
| **In-Keyboard Voice Typing (`ne-NP`)** | Opt-in in `full` (`SpeechRecognizer`); system handoff in `offline` | System Dictation only | System Dictation (or evaluated companion handoff) | **Android Advantage** (Apple blocks extension mic) |
| **In-Keyboard Handwriting Canvas** | Opt-in in `full` | Deferred (Jetsam RAM risk) | Evaluated only if within Jetsam budget | **Android First** |
| **Incognito / Password Privacy** | App-enforced + Android flags | System-enforced on passwords + manual incognito toggle | System-enforced on passwords + manual incognito toggle | **Full Parity** (different enforcement mechanism) |

---

## 4. Planned iOS Build, Verification & Release Milestones (Targets)

> [!NOTE]
> These milestones are **Targets** scheduled after Android core Nepali layouts and `:core:nepali-linguistics` stabilize.

1. **Milestone I1 - KMP XCFramework Packaging**: Add Apple targets (`iosArm64`, `iosSimulatorArm64`) and Gradle `XCFramework` build task to `:core:nepali-linguistics`; run full Devanagari/Romanized Kotest/KMP unit test suite on macOS CI.
2. **Milestone I2 - Minimal Swift `UIInputViewController` Prototype**: Render Bakaman, Romanized, Direct, and English layouts using bundled resources with **Full Access OFF**; verify `< 20 MB` steady-state RSS on physical iPhones via Xcode Instruments.
3. **Milestone I3 - Companion SwiftUI App & Theme/Dictionary Sync**: Build onboarding wizard, interactive Nepali test editor, built-in themes, optional App Group sync, and manual Pinned Snippets.
4. **Milestone I4 - TestFlight Beta & App Store Review Audit**: Validate Guideline 4.4.1 compliance, globe key behavior across iPhone SE / Face ID iPhones / iPad split-view, VoiceOver Nepali/English labels, and Privacy Nutrition Labels.
