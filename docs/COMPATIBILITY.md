# Android Compatibility, Device Optimization & Editor Quirks

This document defines Akshar's Android OS compatibility baseline, low-RAM device strategy, Devanagari/Emoji rendering guarantees, rich-content insertion rules, editor/OEM quirk mitigations, and target QA matrix.

- **Verified Baseline**: `minSdk = 26` (Android 8.0 Oreo), `compileSdk = 36` (Android 16), `targetSdk = 36` (Android 16), audited from [gradle.properties](../gradle.properties).
- **Related Docs**: [ARCHITECTURE.md](./ARCHITECTURE.md), [UPSTREAM.md](./UPSTREAM.md), [UI_UX_DESIGN.md](./UI_UX_DESIGN.md), [ADR-0004](./adr/0004-distribution-variants-offline-vs-full.md)

---

## 1. Android API-Level Compatibility Matrix (API 26–36)

| Android Version (API) | Status | Key IME & System Platform Behaviors Verified / Handled |
| :--- | :--- | :--- |
| **Android 8.0–9 (API 26–28)** | Supported (`minSdk = 26`) | Direct Boot (`android:directBootAware="true"` in [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)); Devanagari Unicode 10/11 shaping via Skia/HarfBuzz; older system emoji fonts rely on `EmojiCompat` filtering; standard navigation bar insets. |
| **Android 10 (API 29)** | Supported | System gesture navigation (`edge-to-edge` bottom gesture pill); background clipboard access restrictions (IME only receives clipboard updates when active/default IME); Dark Theme system toggle. |
| **Android 11 (API 30)** | Supported | Package visibility `<queries>` required for `InputMethod` and `SpellCheckerService` (verified in [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)); IME `WindowInsetsAnimation` APIs; inline autofill suggestions (`androidx.autofill 1.3.0`). |
| **Android 12–12L (API 31–32)** | Supported | Material You dynamic color via `material-kolor` (`4.1.1`); clipboard access toast notifications (Akshar must never read clipboard gratuitously); large-screen/foldable `WindowSizeClass` refinements. |
| **Android 13 (API 33)** | Supported | Runtime `POST_NOTIFICATIONS` permission (optional, handled cleanly in `SetupScreen`); `ClipDescription.EXTRA_IS_SENSITIVE` flag for masked passwords/OTPs (enhanced by upstream `#3375` cherry-pick); per-app language preferences. |
| **Android 14 (API 34)** | Supported | Predictive Back gesture support (`android:enableOnBackInvokedCallback="true"` verified in manifest); strict foreground/background service limits; non-linear font scaling up to 200% (verify Devanagari keycaps do not clip!). |
| **Android 15 (API 35)** | Supported | Mandatory edge-to-edge rendering for apps targeting API 35+; system bar & keyboard inset alignment inside `FlorisAppActivity` and `ImeSystemUi`. |
| **Android 16 (API 36)** | Target (`compileSdk = 36`, `targetSdk = 36`) | Adaptive large-screen/desktop windowing expectations; verified via `ImeFormFactor` (`androidx.window:window-core 1.5.1`, `WindowSizeClass.BREAKPOINTS_V2`). |

---

## 2. Affordable & Low-RAM Android Device Optimization

A large share of Nepali mobile users type daily on budget and mid-range Android handsets (2–4 GB RAM, older Cortex-A53/A55 SoCs, 32–64 GB eMMC storage). Performance on affordable hardware is a **first-class requirement**, not an afterthought.

### Concrete Engineering Practices
1. **Lean Binary Dictionaries & Lazy Loading**: Load `:core:nepali-linguistics` lexicons as compact binary tries/FSTs lazily on a background dispatcher; never block `onCreateInputView()` or allocate huge JSON maps on the main thread.
2. **On-Demand Panel Composition**: Compose heavy auxiliary panels (Emoji palette, Clipboard history, Sticker picker, BS Date converter, Quick Actions editor) **only when opened** (`ImeUiMode` switch), releasing transient UI caches when returning to `ImeUiMode.TEXT`.
3. **Audit `FlorisEmojiCompat` Memory Footprint**: Verified code inspection of [FlorisEmojiCompat.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/media/emoji/FlorisEmojiCompat.kt) shows two simultaneous `EmojiCompat` instances (`replaceAll = true` and `false`) with an upstream `TODO` to audit memory overhead. Akshar will profile this on 2–3 GB RAM devices and consolidate if measurable PSS savings exist.
4. **R8 Shrinking & Baseline Profiles**: Preserve `isMinifyEnabled = true` and `isShrinkResources = true` on `beta` and `release` builds ([app/build.gradle.kts](../app/build.gradle.kts)), and generate Baseline Profiles (`androidx.profileinstaller 1.4.1`) once `:benchmark` is upgraded to AGP 9.0 / SDK 36.
5. **Conservative Image Decoding**: Ensure clipboard media thumbnails (especially after cherry-picking `#3378` Coil media display) downsample strictly to thumbnail dp bounds with bounded cache sizes so large screenshots cannot trigger OOM inside the IME process.
6. **Reduced Animation Fallback**: Respect Android's `ANIMATOR_DURATION_SCALE` and offer a low-overhead rendering mode (no heavy blur/drop-shadow layers on low-end GPUs).

---

## 3. Devanagari Script & Emoji Compatibility (`EmojiCompat`)

### Devanagari Rendering Integrity (API 26–36)
- **Bundled SIL OFL Fonts**: Bundle `Noto Sans Devanagari` (and optional `Mukta`) for keyboard keycaps and companion UI ([UI_UX_DESIGN.md](./UI_UX_DESIGN.md)) so keycap rendering is consistent across OEM ROMs regardless of whether the device ships a flawed system Devanagari font.
- **Conjunct & Combining Mark Verification**: Test every release against a golden Nepali rendering & composition corpus covering:
  - Core Nepali conjuncts: `क्ष`, `त्र`, `ज्ञ`, `श्र`, `द्य`, `द्व`, `क्त`, `स्त`, `प्र`, `क्र`, `ट्र`, `ड्र`
  - Half-forms + explicit halanta (`्`, U+094D) + ZWNJ (`U+200C`) / ZWJ (`U+200D`) edge cases (e.g., `र्‍य` eyelash Ra in Nepali words such as `गर्‍यो`, `पर्‍यो`, `मर्‍यो`!)
  - Reph (`र्` + consonant), Rafar / Paden (`consonant` + `्र`), Chandrabindu (`ँ`, U+0901) vs Anusvara (`ं`, U+0902), Visarga (`ः`, U+0903)
  - Devanagari numerals (`०१२३४५६७८९`), Purna Biram (`।`, U+0964), and Nepali rupee sign (`रु.` / `रू`).

### Emoji Compatibility (`androidx.emoji2`)
- **Verified Setup**:
  - `androidx.emoji2` (`1.6.0`) is bundled ([gradle/libs.versions.toml](../gradle/libs.versions.toml)).
  - Default automatic `EmojiCompatInitializer` is explicitly removed in [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) so startup never blocks the IME main thread.
  - [FlorisEmojiCompat.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/media/emoji/FlorisEmojiCompat.kt) initializes `DefaultEmojiCompatConfig.create(context)` with `LOAD_STRATEGY_MANUAL` on a background thread.
  - Bundled emoji catalog uses **CLDR v48** (`app/src/main/assets/ime/media/emoji/root.txt`).
- **Offline / No-Play-Services Fallback**: On de-Googled / AOSP / LineageOS / F-Droid devices lacking a downloadable font provider, `DefaultEmojiCompatConfig.create(context)` may return `null`. `EmojiPaletteView` gracefully falls back to platform paint capability checks (`getEmojiMatch` / `PaintCompat.hasGlyph`) so unsupported newer emojis are filtered instead of rendering tofu boxes (`□`).

---

## 4. Rich Content Insertion (`commitContent`) & Graceful Fallback

> [!IMPORTANT]
> **Honest Capability Rule**: Akshar **NEVER** claims universal GIF, sticker, or image insertion across all Android apps. Rich media insertion depends strictly on whether the focused target app advertises support for that MIME type via `EditorInfoCompat.getContentMimeTypes(editorInfo)`.

### Verified Code Path
In [EditorInstance.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/editor/EditorInstance.kt) (`commitClipboardItem`), Akshar inherits AndroidX `InputConnectionCompat.commitContent(ic, activeInfo.base, inputContentInfo, INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)` backed by `${applicationId}.provider.clipboard` (`ClipboardMediaProvider`).

### Required Capability Probing & Fallback Flow

```mermaid
flowchart TD
    Tap["User Selects Sticker, Image, or GIF"] --> CheckInfo["Read EditorInfoCompat.getContentMimeTypes(editorInfo)"]
    CheckInfo --> Match{"Target App Declares Matching MIME Type?"}
    Match -->|Yes| Commit["Call InputConnectionCompat.commitContent() with READ_URI_PERMISSION"]
    Commit --> Result{"commitContent Returned true?"}
    Result -->|Yes| Done["Media Inserted Directly in Target App"]
    Result -->|No| Fallback["Show Brief Non-Intrusive Notice + Offer Fallback"]
    Match -->|No| Fallback
    Fallback --> Opt1["Option A: Copy Media URI/Image to Clipboard (Where Supported)"]
    Fallback --> Opt2["Option B: Insert Text/Emoji Equivalent (For Text Stickers)"]
```

### Observed Real-World App MIME Behavior (Assumptions to Re-Verify Per Release)
- **Typically Support Rich Media (`image/png`, `image/webp`, `image/gif`)**: WhatsApp, Viber, Messenger, Telegram, Signal, Google Messages, Discord, Gmail compose body.
- **WhatsApp Stickers (`image/webp.wasticker`)**: WhatsApp and WhatsApp Business chat boxes post a picture as a real sticker only when it arrives under this type as an exactly 512x512 WebP (still up to 100 KB, animated up to 500 KB). Akshar sends its stickers that way there (`NepaliStickerPacks.deliveryPlan`, `StickerWebp`), and as GIF or PNG everywhere else. Messenger shows keyboard stickers as a GIF or photo, and Facebook comment boxes may refuse keyboard images altogether (reported on a test phone, December 2026).
- **Typically Reject Rich Media (Empty MIME List)**: Plain `EditText` forms, browser URL/search bars, SMS-only legacy apps, banking apps, terminal/code editors, Notes apps accepting plain text only.
- **UX Guardrail**: When the active editor advertises zero image MIME types, display a subtle banner inside the sticker/media tray (*"Direct image insertion isn't supported in this app - tap to copy instead"*) rather than failing silently.

---

## 5. Target App & Editor Quirks

Different Android UI toolkits implement `InputConnection` with notorious inconsistencies, especially around composing spans, cursor offsets, and multiline edits:

| Editor Engine / App Category | Known Quirks & Failure Modes | Akshar Mitigation |
| :--- | :--- | :--- |
| **Android `EditText` / `AppCompatEditText`** | Reference baseline, though custom `InputFilter`s (e.g., max-length counters in SMS/forms) can split a multi-codepoint Devanagari cluster mid-conjunct. | Commit normalized NFC clusters atomically inside `beginBatchEdit()` / `endBatchEdit()`; never assume `getTextBeforeCursor` matches prior committed length without verification. |
| **Jetpack Compose `BasicTextField` / `TextField`** | Older Compose versions had composing-span desync on rapid `setComposingText` + `commitText` bursts and cursor jumps. | Test Romanized live-transliteration composing spans explicitly on Compose `BasicTextField` (both v1 and `TextFieldState` v2). |
| **Chromium / Chrome / Android `WebView` / GeckoView (Firefox)** | Multiline cursor jumps, stale `getTextBeforeCursor` context, broken forward-delete, and uncaught exceptions leaving batch edits unbalanced. | Prioritize cherry-picking upstream **PR `#3384`** (`de8c5701`..`05e99a22`: multiline web editor quirks, forward delete, reworked `replaceText()`, low-context backspace re-query, batch edit exception safety; see [UPSTREAM.md](./UPSTREAM.md)). |
| **Cross-Platform Apps (React Native, Flutter, Electron/Capacitor)** | Often ignore `finishComposingText()` or drop combining diacritics if sent as rapid separate key events (`sendKeyEvent`). | Always commit Devanagari via `commitText` / `setComposingText` strings rather than raw `KeyEvent` simulation; verify popular Nepali banking/e-wallet/ride-sharing apps (frequently Flutter/React Native). |
| **Devanagari Backspace Semantics** | Deleting a single UTF-16 code unit vs full grapheme cluster feels wrong differently depending on typing mode: users fixing a typo in `कि` expect backspace to strip `ि` leaving `क` (codepoint-level edit), whereas deleting selected/committed text or Romanized tokens must avoid leaving orphaned ZWJ/ZWNJ. | Define explicit, tested backspace semantics per mode (Bakaman/Direct codepoint-step matra/virama peel vs clean ZWJ/ZWNJ cleanup) inside `:core:nepali-linguistics`. |
| **Password, OTP & Incognito Fields** | Must never record keystrokes, learn words, save clipboard entries, or activate online features. | Strictly honor `TYPE_TEXT_VARIATION_PASSWORD`, `TYPE_TEXT_VARIATION_WEB_PASSWORD`, `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD`, `TYPE_NUMBER_VARIATION_PASSWORD`, and `IME_FLAG_NO_PERSONALIZED_LEARNING`. |

---

## 6. OEM-Specific Android Quirks

OEM Android skins widely used in Nepal introduce behavioral differences that affect third-party keyboards:

| OEM Skin | Common Devices in Nepal | Known IME / System Quirks | Akshar Mitigation & User Guidance |
| :--- | :--- | :--- | :--- |
| **Xiaomi MIUI / HyperOS** | Redmi, POCO, Xiaomi | Aggressive background process killing; MIUI "Secure Keyboard" forcefully replaces third-party keyboards in password fields; bottom navigation chin padding variations; MIUI Clipboard privacy popups. | Keep IME lightweight to avoid LMK kills; respect `directBootAware`; document MIUI Secure Keyboard toggle transparently in Help/FAQ (never try to bypass it); respect dynamic `WindowInsets` for bottom chin. |
| **Samsung OneUI** | Galaxy A / M / S / Z Fold series | Samsung's custom keyboard-button chin in gesture navigation; Samsung DeX / multi-window desktop sizing; OneUI battery optimizer ("Deep Sleeping Apps") can disable IME helper services or spellchecker; foldable cover <-> main display transitions. | Verify bottom inset alignment with OneUI's "Show button to hide keyboard" toggle; support `ImeFormFactor.Type.DESKTOP` and `TABLET_*` smoothly; handle `onConfigurationChanged` cleanly across Z Fold / Z Flip transitions. |
| **Oppo / Realme / OnePlus (ColorOS / Realme UI / OxygenOS)** | Realme C/Narzo, Oppo A/Reno, OnePlus Nord | Aggressive OEM RAM manager kills IME between apps; "Use secure keyboard for passwords" toggle; occasional gesture-nav edge swipe conflicts with outer keyboard keys (`क`/`प`/`Backspace`). | Maintain forgiving edge key hitboxes and configurable horizontal side padding in `ImeWindowController`; fast cold-start recovery (< 250–400 ms target) if killed by OEM RAM manager. |
| **Vivo FuntouchOS / OriginOS** | Vivo Y / V series | Strict auto-start & background restrictions; custom font engine can affect system Devanagari metrics. | Bundle SIL OFL Devanagari keycap fonts so OEM theme fonts never break key alignment; avoid relying on persistent background services. |
| **Stock / Near-Stock Android (Pixel, Motorola, Nothing, LineageOS)** | Pixel, Moto G, Nothing, AOSP | Baseline reference behavior; strict Android 15/16 edge-to-edge enforcement; de-Googled ROMs may lack downloadable `EmojiCompat` font provider. | Verified reference target for edge-to-edge insets and `EmojiCompat` graceful fallback. |

---

## 7. Window Insets, Navigation Bars, Cutouts, Foldables & Tablets

Akshar inherits FlorisBoard's modern `PR #3174` windowing subsystem in `app/src/main/kotlin/dev/patrickgold/florisboard/ime/window/` (verified in `2a44855c`):

- **`ImeFormFactor`** ([ImeFormFactor.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/window/ImeFormFactor.kt)): Computes `androidx.window.core.layout.WindowSizeClass.BREAKPOINTS_V2` and maps root bounds into 6 form factors:
  - `PHONE_PORTRAIT`
  - `PHONE_LANDSCAPE`
  - `TABLET_PORTRAIT`
  - `TABLET_LANDSCAPE`
  - `LARGE_TABLET`
  - `DESKTOP`
- **`ImeWindowMode`** ([ImeWindowMode.kt](../app/src/main/kotlin/dev/patrickgold/florisboard/ime/window/ImeWindowMode.kt)):
  - `FIXED`: `NORMAL` (full width), `COMPACT` (one-handed left/right docked with swap/expand side controls), `THUMBS` (placeholder enum for future split-thumb tablet layout)
  - `FLOATING`: `NORMAL` (freely draggable, interactively resizable floating keyboard via `ImeWindowController` and `ImeWindowEditorHandles`)
- **`ImeInsets` & `ImeSystemUi`**: Track root window bounds in dp/px and synchronize navigation-bar / cutout / system-bar insets.

### Required Edge-Case Validations
1. **3-Button vs. Gesture Navigation Bars**: Bottom keyboard row must never overlap the gesture pill or 3-button nav bar, and nav bar tint must harmonize with active Snygg theme (Light Parchment vs Dark Himalayan/AMOLED) on API 26–36.
2. **Display Cutouts (Camera Holes & Notches) in Landscape**: Apply safe horizontal cutout insets (`WindowInsetsCompat.Type.displayCutout()`) in `PHONE_LANDSCAPE` so leftmost/rightmost Nepali keys (`ट`/`प` or `Backspace`/`Shift`) are never obscured by a punch-hole camera or notch.
3. **Foldables (Cover <-> Unfolded Posture)**: Recompute `ImeFormFactor`, keyboard width/height constraints, and keycap sizing instantaneously without dropping active Devanagari composing state when folding/unfolding.
4. **Landscape Fullscreen Extract View**: Keep portrait/landscape compact heights comfortable so users can still see their chat/document above the keyboard; evaluate implementing `ImeWindowMode.Fixed.THUMBS` (split keyboard) for `TABLET_LANDSCAPE` and `LARGE_TABLET` ergonomics in a post-v1 milestone.

---

## 8. Target QA Compatibility Matrix

> [!NOTE]
> The table below is a **Target Release Verification Matrix** to execute before beta and production releases.

| Test Tier | Target Hardware / Emulator Profile | OS / OEM Focus | Mandatory Verification Scenarios |
| :--- | :--- | :--- | :--- |
| **Tier 1 (Entry-Level / Low-RAM)** | 2–3 GB RAM ARM device (e.g., Redmi A / Samsung A0x / Moto E class) | Android 8.1–11 (API 27–30), MIUI / OneUI Core | Cold start, RAM PSS ceiling, zero jank on rapid Bakaman/Romanized typing, Devanagari conjunct rendering, `EmojiCompat` fallback. |
| **Tier 2 (Mainstream Nepal Daily Driver)** | 4–6 GB RAM mid-range (Redmi Note, Samsung Galaxy A, Realme, Vivo) | Android 12–14 (API 31–34), MIUI/HyperOS, OneUI, ColorOS, FuntouchOS | Material You theme, clipboard `EXTRA_IS_SENSITIVE`, WhatsApp/Viber/Messenger/Facebook/Telegram `commitContent`, edge-swipe vs outer keys, password-field incognito stop. |
| **Tier 3 (Latest Android & Edge-to-Edge)** | Pixel / AOSP Emulator | Android 15–16 (API 35–36) | Edge-to-edge insets, Predictive Back, 200% font scale keycap non-clipping, Chrome/WebView multiline editing (`#3384`), TalkBack Nepali/English accessibility. |
| **Tier 4 (Large Screen & Foldable)** | Tablet (10–12") + Foldable Emulator / Device | Android 13–16 | `ImeFormFactor` transitions (`TABLET_*`, `LARGE_TABLET`, `DESKTOP`), floating keyboard drag/resize, landscape display cutouts, cover-to-inner fold persistence. |
| **Tier 5 (De-Googled / FOSS)** | LineageOS / GrapheneOS / AOSP without Play Services | Android 13–16 | `offline` flavor install, zero network permission verification, `EmojiCompat` no-provider fallback, F-Droid reproducible build check. |
