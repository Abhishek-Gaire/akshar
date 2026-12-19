# Privacy Policy — Akshar (अक्षर)

**Effective Date:** December 19, 2026 *(Phase 0 — Active Development)*  
**Tagline:** *Your language. Your keyboard. Your privacy.*

This document truthfully describes how **Akshar (अक्षर)** handles data today in the actual codebase, as well as the privacy boundaries that govern optional future features. We keep this policy strictly synchronized with actual implementation.

---

## 1. Core Privacy Commitments

Akshar is built as security-sensitive, privacy-first software. Akshar **never**:

- Collects, logs, or uploads your keystrokes or typed messages
- Records passwords, PINs, OTPs, or financial credentials
- Uploads your clipboard history or personal dictionary to project-owned servers
- Embeds advertising SDKs, analytics SDKs, or third-party tracking libraries
- Requires user accounts, registration, or sign-in
- Sends promotional push notifications
- Sells, rents, or shares user data

---

## 2. Actual Permissions & Network Behavior Today (Phase 0 Baseline)

Verified directly from [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

| Permission | Declared? | Purpose |
| --- | --- | --- |
| `android.permission.INTERNET` | **NO (Absent)** | Akshar currently has **zero network access** and zero direct HTTP/socket code. |
| `android.permission.VIBRATE` | Yes | Optional keypress haptic vibration feedback. |
| `android.permission.POST_NOTIFICATIONS` | Yes (optional, Android 13+) | Used only for optional crash notifications if the app encounters an error. |
| `android.permission.RECORD_AUDIO` | **NO (Absent)** | Not requested in Phase 0. Future voice typing will request microphone access strictly on explicit user tap. |
| `android.permission.CAMERA` | **NO (Absent)** | Not requested in Phase 0. Any future optional avatar feature will operate only in a visible companion screen on explicit opt-in. |

### User-Initiated Browser Links
Because Akshar has no `INTERNET` permission, clicking external links in Settings (such as the GitHub repository, changelog, or privacy policy) simply hands the URL to your device's web browser via an Android `ACTION_VIEW` intent. No typing data is ever sent.

---

## 3. Data Stored Locally on Your Device

All data Akshar stores resides locally inside Android's private application sandbox:

1. **Preferences (`JetPref` DataStore):** Your selected layouts, theme, keyboard height, haptics, and toolbar preferences.
2. **Clipboard History (Optional, Local Room SQLite DB):**
   - Disabled or cleared at any time in **Settings → Clipboard**.
   - Respects Android 13+ `EXTRA_IS_SENSITIVE` metadata (masks sensitive entries and supports automatic expiration).
   - *Known Phase 0 Audit Item:* Upstream FlorisBoard's clipboard listener currently does not suppress capture during Incognito mode; fixing this is a tracked Phase 1/3 security priority ([docs/THREAT_MODEL.md](docs/THREAT_MODEL.md)).
   - Never uploaded to any server.
3. **Personal Dictionary (Local Room SQLite DB):**
   - Words you explicitly add remain on your device.
   - *Known Phase 0 Audit Item:* Inherited Android `allowBackup="true"` rules currently include preferences and `floris_user_dictionary` in Android's OS-level backup (`res/xml/backup_rules.xml`), while excluding clipboard history. Before public release, Akshar will exclude learned vocabulary from cloud backups by default in favor of explicit user-controlled local export.
4. **Emoji History & Pinned Items:** Stored locally and hidden while the device lock screen is active.
5. **Imported Extensions / Themes (`.flex`):** Stored locally in internal app storage; themes are strictly data-driven JSON stylesheets.

---

## 4. Sensitive Fields & Incognito Mode

Akshar detects Android sensitive input flags—including password fields, visible passwords, numeric passwords, PIN fields, and `IME_FLAG_NO_PERSONALIZED_LEARNING`—and supports manual Incognito Mode.

In sensitive fields and Incognito Mode, Akshar's target invariant (enforced across every linguistic and productivity milestone) is:
- Disable personalized learning and vocabulary adaptation
- Disable clipboard history capture
- Disable unsolicited predictions/suggestions where appropriate
- Disable external translation and online expressive tools
- Prevent typed text from ever entering logs or persistent storage

---

## 5. Optional Future Features & Two Distribution Editions

To give privacy-conscious users an enforceable OS-level guarantee, Akshar plans two Android distribution variants ([ADR-0004](docs/adr/0004-distribution-variants-offline-vs-full.md)):

1. **Akshar Strict Offline Edition (F-Droid / Privacy Build):**
   - **Never declares `android.permission.INTERNET`** in the manifest.
   - Contains **zero proprietary SDKs** (no Google ML Kit).
   - 100% of core typing (Traditional Bakaman, Romanized Nepali, Direct Nepali Alphabet, English QWERTY, Unicode composition, offline predictions, autocorrection, personal dictionary, clipboard, text editing, emoji + Nepali emoji search, offline Nepali stickers, text-to-sticker, stylish text, BS calendar/Preeti utilities, Snygg themes) works completely offline.

2. **Akshar Full Edition (Optional Connected Features):**
   - All online or downloadable features remain **strictly optional, disabled by default, and activated only on explicit user interaction**:
     - **Voice Typing (`ne-NP`):** Uses Android's installed speech recognition service (`SpeechRecognizer`, typically Google Speech Services). Audio is processed by your chosen system speech provider only while you actively hold/tap the microphone button—never in the background.
     - **Handwriting Recognition (Optional):** If ML Kit Digital Ink Recognition is enabled, the `ne-NP` model downloads on demand and processes strokes on-device; Google's ML Kit SDK transmits basic diagnostic/API utilization metrics per Google's ML Kit Terms of Service.
     - **Translation Panel (Optional):** Prefer on-device open-source models (IndicTrans2 MIT / OPUS-MT CC-BY). If you explicitly configure a cloud or self-hosted translation provider, **only the specific text you select or enter for translation** is transmitted—never surrounding conversation or keystrokes.
     - **GIF Search (Optional, only if an ad-free provider is approved):** Disabled by default; only explicit search queries you type into the GIF search box are sent.

---

## 6. Crash Logs & Bug Reports

If Akshar crashes, its local crash dialog displays technical stack traces and device metadata so **you** can inspect them before deciding whether to copy and report them. Crash logs are **never** sent automatically. Please review and remove any sensitive information before posting any log publicly.

---

## 7. Your Controls & Data Deletion

You remain in complete control of all local data:
- Clear unpinned or all clipboard history from the Clipboard panel or **Settings → Clipboard**.
- Reset emoji history in **Settings → Media / Emojis**.
- Add, edit, delete, export, or reset personal dictionary entries (once wired in Week 2).
- Disable Android cloud backup or clear all app data at any time via **Android Settings → Apps → Akshar → Storage → Clear data**, or uninstall Akshar to permanently remove all sandboxed data.

---

## 8. Contact & Policy Updates

Questions or privacy concerns may be reported privately via [GitHub Security Advisories](https://github.com/Rajsitaula/akshar/security/advisories/new) or publicly in [GitHub Discussions](https://github.com/Rajsitaula/akshar/discussions). Any material change to data handling will be documented in this file and highlighted in release notes prior to release.
