# Akshar Features

This page documents every feature in **Akshar (अक्षर)** with an honest status label matching the verified repository on `main`.

> [!IMPORTANT]
> **Status Definitions Used Across This Wiki:**
> - **Completed** - Implemented, automated tests passing, core behavior verified.
> - **Available (Alpha)** - Implemented and working in Android Alpha builds, still undergoing physical-device QA and linguistic tuning.
> - **Experimental** - Functional prototype available for testing; accuracy or ergonomics are still evolving.
> - **In development** - Active engineering work underway.
> - **Planned** - Designed on the roadmap; not yet shipped.

---

## 1. Nepali & Bilingual Input Modes

| Feature | Status | Edition | Notes |
| :--- | :--- | :--- | :--- |
| **Traditional Nepali Bakaman (`🇳🇵`)** | Available (Alpha) | Offline & Full | 4-row mobile MPP/LTK layout preserving `ब क म ा न ज व प ि स ु` home row + 47-key hardware mapper (`BakamanKeyMapper`). See **[Bakaman Keyboard](Bakaman-Keyboard)**. |
| **Bakaman Preeti Half-Shift Variant (`nepali_bakaman_preeti`)** | Available (Alpha) | Offline & Full | Replaces 11 shifted MPP conjuncts with Preeti/Hamro half-consonants (`ध् च् त् थ् क् म् न् स् श् ह् ल्`). |
| **Romanized Nepali Transliteration (`🇺🇸→🇳🇵`)** | Available (Alpha) | Offline & Full | 100% offline hybrid lexicon + phonetic syllable lattice handling `chha`/`cha`/`xa` → `छ`, `hunchha`/`huncha`/`hunxa` → `हुन्छ`, English code-switching, and URL/email preservation. See **[Romanized Nepali](Romanized-Nepali)**. |
| **Direct Nepali Alphabet (`🇳🇵अ`)** | Available (Alpha) | Offline & Full | Beginner-friendly Devanagari वर्णमाला layout (`क–ह` unshifted; matras, independent vowels & conjuncts on Shift and popups). See **[Keyboard Layouts](Keyboard-Layouts)**. |
| **English QWERTY (`🇺🇸`)** | Available (Alpha) | Offline & Full | Standard English typing powered by the 58,000-word SCOWL offline engine (`EnglishWordEngine`) with completions, bigrams, and conservative autocorrection. |
| **Nepali Numerals & Symbols (`०–९`, `।`, `॥`, `रु.`)** | Completed | Offline & Full | Dedicated Nepali symbols, numpad with ASCII popups, and Nepalese Rupee currency set. |
| **Flag Language Switch & Spacebar Picker UX** | Completed *(on `main`)* | Offline & Full | Bottom-row flag badges (`🇳🇵`, `🇺🇸→🇳🇵`, `🇳🇵अ`, `🇺🇸`): tap cycles Akshar modes, long-press opens Akshar Subtype Picker; long-press Spacebar opens Android System Keyboard Picker. |

---

## 2. Devanagari Unicode Composition & Language Intelligence

| Feature | Status | Offline? | Details |
| :--- | :--- | :--- | :--- |
| **Devanagari Unicode Composer (`DevanagariUnicodeComposer`)** | Completed *(unit-tested)* | 100% Offline | Logical-order NFC Devanagari composition, double-virama guard, combining-mark canonical ordering, eyelash-ra (`र्‍`) normalization, and opt-in Preeti-order `ि` reordering. |
| **Devanagari Deletion & Akshara Navigation (`DevanagariDeletionEngine`)** | Completed *(unit-tested)* | 100% Offline | Peels one matra, virama, or consonant per Backspace tap (while keeping emoji ZWJ/flag clusters atomic via ICU fallback), plus akshara-boundary cursor stepping. |
| **Bundled Open Dictionaries (`tools/dict-pipeline/`)** | Available *(on `main`)* | 100% Offline | **50,000-word Nepali** (`ne_NP`, LibreOffice/MPP `LGPL-2.1`) and **58,000-word English** (`en_US`, SCOWL Permissive) with SHA-256 `PROVENANCE.json`. Frequency weights are currently provisional until community-verified Nepali corpora are merged. |
| **Conservative Autocorrection (`NepaliAutocorrectEngine`)** | Available *(on `main`)* | 100% Offline | Weighted Damerau-Levenshtein tuned for Nepali confusions (`ब↔व`, `स↔श↔ष`, `ि↔ी`, `ु↔ू`, `ण↔न`, `त↔ट`, `ं↔ँ`) and adjacent Bakaman keys. Traditional Bakaman defaults to **suggestions only**; real `prefs.correction.autoCorrect` toggle wired. |
| **1-Tap Backspace Undo & Rejection Learning** | Completed *(on `main`)* | 100% Offline | Pressing Backspace right after an auto-committed candidate reverts cleanly to the typed word and suppresses repeating that unwanted correction (strictly disabled in Incognito/private sessions). |
| **Personal Dictionary & Text Expansion** | Completed *(on `main`)* | 100% Offline | Local Room DB + Android UserDictionary bridged into `UserLexiconOverlay` for personal words, shortcuts, and suggestion blocklist. Excluded from Android cloud backups. |

---

## 3. Productivity & Nepali-Specific Tools

| Feature | Status | Edition | Details |
| :--- | :--- | :--- | :--- |
| **Nepali Utilities Panel (`NepaliUtilitiesPanel`)** | Available *(on `main`)* | Offline & Full | 4 built-in offline tabs: **मिति / Date** (Bikram Sambat `1970–2100 BS` & Gregorian picker with day stepper), **वाक्यांश** (categorized Nepali greetings, formal letter & administrative snippets), **`१२३ ↔ 123`** (numeral converter on selected or non-sensitive clipboard text), and **`Preeti ↔ यूनिकोड`** (clean-room legacy converter separate from live typing). |
| **Devanagari-Safe Text Editing Panel (`TextEditingPanel`)** | Available *(on `main`)* | Offline & Full | 4×4 cursor navigation, selection toggle, select all, copy, cut, paste, undo, redo, and **Devanagari akshara-aware** left/right cursor stepping. |
| **Offline Handwriting Recognition (`HandwritingInputPanel`)** | Experimental *(on `main`)* | Offline & Full | Pure-Kotlin `$P`-style multi-stroke Nepali & English canvas recognizer with adjustable recognition delay (`Fast 450ms` / `Normal 750ms` / `Relaxed 1100ms`). Zero proprietary ML Kit SDKs and zero network calls. |
| **Voice Typing (`VoiceInputPanel`)** | Available *(on `main`, Full only)* | **Full Edition only** | Supports Nepali (`ne-NP`) and English (`en-US`) via the device's installed `SpeechRecognizer`. Displays explicit privacy disclosure, captures audio only after tapping **Speak**, and stops immediately on password fields. Strict Offline Edition has zero `RECORD_AUDIO` permission and offers a system voice IME handoff instead. |
| **Clipboard History & Privacy Hardening** | Completed *(on `main`)* | Offline & Full | Optional local Room clipboard manager that suppresses capture, media URI cloning, and smartbar suggestions in Incognito mode, `IME_FLAG_NO_PERSONALIZED_LEARNING`, password/PIN fields, and `EXTRA_IS_SENSITIVE` (API 26–36). |
| **Themes, Nepali UI & Window Modes** | Completed | Offline & Full | 4 original Akshar `Snygg v2` themes (Parchment Day, Himalayan Night, Rhododendron Day, AMOLED Night) + 6 FlorisBoard themes; full Nepali companion app UI (`values-ne`); fixed, one-handed compact, and resizable floating keyboard modes. |

---

## 4. Security & Privacy Protections

- **CI-Verified Strict Offline Manifest:** Automated CI fails if `INTERNET` or `RECORD_AUDIO` enters the merged `offlineDebug` manifest.
- **Archive Safety (`ZipUtils`):** Hardened against Zip-Slip path traversal and streamed Zip-Bombs when importing themes or extensions.
- **Cloud Backup Exclusion:** Personal dictionary database (`floris_user_dictionary`) is excluded from Android cloud backups in `backup_rules.xml`.
- **Release Debug-Tool Guard:** Developer diagnostic routes (`devtools`, `export-debug-log`) are gated behind `BuildConfig.DEBUG`.

See **[Offline & Privacy](Offline-Privacy)** and **[Security](Security)** for full verification details.

---

## 5. Planned & Upcoming Features

Tracked transparently in **[Roadmap](Roadmap)**:

| Feature | Status | Target Phase |
| :--- | :--- | :--- |
| **Gesture / Swipe Typing Tuning** *(English & Romanized, never interfering with Bakaman)* | In development / Planned | Phase 3 follow-up |
| **Nepali Emoji Search** *(Unicode CLDR v48 `annotations/ne.xml`)* | Planned | Phase 4 |
| **Original Open-Licensed Nepali Stickers & Offline Devanagari Text-to-Sticker** | Planned | Phase 4 |
| **Stylish English Unicode Text** *(with accessibility warnings & Devanagari guard)* | Planned | Phase 4 |
| **Optional Pluggable Translation & Ad-Free Replaceable GIF Interface** *(Full Edition, opt-in)* | Planned | Phase 4 |
| **Broad Physical-Device QA, TalkBack Accessibility Audit & Gboard Side-by-Side Benchmarks** | In development / Planned | Phase 5 (Android v1.0) |
| **Native iOS Keyboard Extension & SwiftUI Companion App** *(over CI-verified `NepaliLinguisticsKit.xcframework`)* | Planned | Phases 6–8 |
