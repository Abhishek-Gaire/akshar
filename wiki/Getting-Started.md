🌐 **Language:** **English** | [नेपाली](Getting-Started-ne)

# Getting Started with Akshar (अक्षर)

This guide walks you through enabling Akshar Keyboard on Android, switching smoothly between Nepali and English typing modes, and customizing your first-day experience.

> [!NOTE]
> Haven't installed the APK yet? Start with **[Installation](Installation)** to choose between the **Strict Offline Edition** and the **Full Edition**.

---

## Step 1: Enable & Select Akshar Keyboard

After installing `org.akshar.keyboard.debug`:

1. Open the **Akshar (अक्षर)** app from your Android launcher.
2. Follow the built-in setup wizard:
   - Tap **Enable in System Settings** → toggle **Akshar Debug** on.
   - Android displays its standard system warning for all third-party keyboards (*"This input method may be able to collect all the text you type..."*). Android shows this message for every non-system keyboard regardless of permissions. In Akshar's **Strict Offline Edition**, the app has **zero `INTERNET` permission** - see **[Offline & Privacy](Offline-Privacy)** to verify this yourself.
   - Tap **Select Input Method** → choose **Akshar Debug**.
   - *(Android 13+ optional)* You may skip notification permission if you don't want local crash alert notifications; typing does not require it.

### Manual Path (If You Prefer Android Settings)
- Open **Android Settings → System → Languages & input → On-screen keyboard → Manage on-screen keyboards** (on Samsung OneUI: **Settings → General management → Keyboard list and default**).
- Enable **Akshar Debug** and select it as your active keyboard.

---

## Step 2: Meet Your Four Built-In Layouts

On first launch, Akshar configures four ready-to-use subtypes (`AksharDefaultSubtypes`):

| Flag Badge | Spacebar Label | Layout | Best For |
| :---: | :--- | :--- | :--- |
| **`🇳🇵`** | `नेपाली · बकमान` / `नेपाली (Bakaman)` | **Traditional Nepali Bakaman** | Experienced Nepali typists, journalists, and Preeti/MPP desktop typists ([Bakaman Keyboard](Bakaman-Keyboard)) |
| **`🇺🇸→🇳🇵`** | `Romanized → नेपाली` | **Romanized Nepali** | Typing Nepali phonetically with English letters (`namaste` → `नमस्ते`) with natural English mixing ([Romanized Nepali](Romanized-Nepali)) |
| **`🇳🇵अ`** | `नेपाली · वर्णमाला` / `नेपाली (Alphabet)` | **Direct Nepali Alphabet** | Learners and casual typists who prefer direct क–ह / अ–औ letters ([Keyboard Layouts](Keyboard-Layouts)) |
| **`🇺🇸`** | `English (United States)` | **English QWERTY** | Standard English typing with offline completions and next-word predictions |

> [!TIP]
> **Using Preeti Half-Consonants?** You can add or switch to **`🇳🇵 नेपाली - प्रीति/बकमान (Preeti Half-Shift)`** (`nepali_bakaman_preeti`) inside **Akshar Settings → Typing → Subtypes**. See **[Bakaman Keyboard](Bakaman-Keyboard)** for details.

---

## Step 3: Switch Modes with the Flag Language Switch

*(Available on `main` / upcoming `v0.2.0-alpha.1`; `v0.1.0-alpha.1` uses the bottom-row language switch key to cycle subtypes.)*

Akshar replaces the generic monochrome globe icon with a **Flag Language Switch** key on the bottom row so you can always see which Nepali or English mode is active at a glance:

- **Single tap on the Flag key (`🇳🇵`, `🇺🇸→🇳🇵`, `🇳🇵अ`, `🇺🇸`):** Cycles to your next configured Akshar layout.
- **Long-press the Flag key:** Opens the **Akshar Subtype Picker** listing each configured mode with its flag badge and full name:
  - `🇳🇵 नेपाली - बकमान (Traditional Bakaman)`
  - `🇳🇵 नेपाली - प्रीति/बकमान (Preeti Half-Shift)` *(when enabled)*
  - `🇺🇸→🇳🇵 नेपाली - Romanized (English → Nepali)`
  - `🇳🇵अ नेपाली - वर्णमाला (Direct Alphabet)`
  - `🇺🇸 English (United States)`
- **Long-press the Spacebar:** Opens the **Android System Keyboard Picker** so you can jump to Gboard, FlorisBoard, or any other installed Android keyboard in one gesture.

---

## Step 4: Everyday Typing Tips

### Typing in Romanized Nepali (`🇺🇸→🇳🇵`)
- Type Nepali words the way you naturally spell them in chat - e.g., `chha`, `cha`, or `xa` for `छ`; `hunchha`, `huncha`, or `hunxa` for `हुन्छ`; `ramro` or `raamro` for `राम्रो`.
- Press **Space** to accept the top suggestion, or tap any candidate in the suggestion strip.
- **Mix English freely:** Common English words (`office`, `meeting`, `email`, `wifi`) stay in English automatically, and your verbatim Latin spelling is always kept as a 1-tap candidate.
- **Undo an auto-commit in 1 tap:** If pressing Space auto-committed the wrong word, press **Backspace immediately** once to revert it cleanly to what you originally typed.

### Typing in Traditional Bakaman (`🇳🇵`)
- The home row follows exact MPP/LTK Bakaman order: **`ब क म ा न ज व प ि स ु`**.
- Tap **`्` (halanta)** directly on the bottom row to form conjuncts (`क + ् + ष → क्ष`, `प + ् + र → प्र`), or use single-tap conjunct keys (`त्र`, `ज्ञ`, `द्ध`, and shifted `क्ष`, `श्र`, `द्य`, `द्व`).
- **Per-step Devanagari Backspace:** Pressing Backspace peels off one matra, virama, or consonant at a time (e.g., `कि` → `क`) without erasing the entire syllable, while keeping emoji sequences intact.
- **Suggestions stay non-intrusive:** Bakaman defaults to **suggestions only** (no aggressive auto-replacement of valid Nepali words or proper nouns).

### Quick Access to Nepali Productivity Tools *(on `main`)*
Open the Smartbar quick-actions tray to access:
- **Nepali Utilities Panel:** Bikram Sambat (`1970–2100 BS`) & Gregorian date picker, categorized Nepali snippets, `१२३ ↔ 123` numeral converter, and clean-room **Preeti ↔ Unicode** converter.
- **Text Editing Panel:** 4×4 cursor/selection/copy/cut/paste/undo/redo panel with **Devanagari akshara-aware** left/right movement.
- **Offline Handwriting Panel *(Experimental)*:** Draw Nepali or English characters directly on-device with zero network calls.
- **Voice Typing *(Full Edition only)*:** Dictate in Nepali (`ne-NP`) or English (`en-US`) with explicit tap-to-speak privacy disclosure (automatically blocked in password fields).

---

## Step 5: Personalize Appearance & Preferences

Open the **Akshar** companion app to customize:
- **Themes (`Snygg v2`):** Choose from 4 original Akshar themes - **Akshar Parchment (Day)**, **Akshar Himalayan (Night)**, **Akshar Rhododendron (Day)**, and **Akshar AMOLED (Night)** - plus 6 upstream FlorisBoard themes.
- **App Language:** Switch the companion app UI between **English** and **नेपाली** (`values-ne`, 1,015+ localized strings).
- **Keyboard Height & Window Modes:** Use standard full-width, one-handed compact (left/right), or freely resizable floating mode.
- **Personal Dictionary & Shortcuts:** Add custom Nepali/English names or text-expansion shortcuts in **Settings → Dictionary → Personal dictionary** (stored 100% locally and excluded from Android cloud backups).

---

## Next Steps

- Learn every layout in detail: **[Keyboard Layouts](Keyboard-Layouts)**
- Master phonetic transliteration & code-switching: **[Romanized Nepali](Romanized-Nepali)**
- View the complete 47-key desktop & 4-row mobile map: **[Bakaman Keyboard](Bakaman-Keyboard)**
- Review all privacy protections: **[Offline & Privacy](Offline-Privacy)**
- Hit an issue on Xiaomi, Samsung, or another device? Check **[Troubleshooting](Troubleshooting)** and **[FAQ](FAQ)**
