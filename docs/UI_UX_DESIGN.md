# Akshar UI/UX Design System

This specification defines the original visual identity, color architecture, Devanagari typography rules, keyboard layout ergonomics, progressive-disclosure toolbar, bilingual onboarding & settings architecture, and accessibility standards for **Akshar (अक्षर)** - *"Your language. Your keyboard. Your privacy."*

- **Technical Foundation (Verified)**: Built on FlorisBoard's data-driven **Snygg v2** theme engine ([lib/snygg](../lib/snygg)), **Material 3** (`androidx.compose.material3`), **Material You** palette generation (`material-kolor 4.1.1`), `ImeWindowController` (`PR #3174`), and `QuickAction` Smartbar infrastructure.
- **Related Docs**: [ARCHITECTURE.md](./ARCHITECTURE.md), [COMPATIBILITY.md](./COMPATIBILITY.md), [ADR-0003](./adr/0003-branding-and-coexistence.md), [ADR-0004](./adr/0004-distribution-variants-offline-vs-full.md)

---

## 1. Design Philosophy & Brand Identity

- **Brand Name**: **Akshar (अक्षर)** - literally *"letter / syllable / imperishable"* in Nepali.
- **Tagline**: *"Your language. Your keyboard. Your privacy."*
- **Visual Personality**: Calm, tactile, editorial, and unmistakably Nepali without visual clutter, novelty clipart, or paywall banners. Every pixel serves fast, comfortable Devanagari and English typing.
- **Zero-Noise Guarantee**: No advertisements, no "Pro/VIP" lock icons, no promotional stickers or trending news feeds inside the keyboard or companion app. **Every built-in theme and customization tool is 100% free.**

---

## 2. Color System & Built-In Snygg v2 Themes

### 2.1 Signature Akshar Palette

| Token Name | Hex Value | Cultural & Functional Role | Contrast & Usage Guidance |
| :--- | :--- | :--- | :--- |
| **Himalayan Deep Indigo** | `#1B2A4A` | Primary brand anchor, dark-surface foundation, high-contrast daytime ink & action accents | Exceeds **12:1** contrast on Warm Parchment (`#FAF6F0`); calm midnight-sky tone for dark UI and keycaps. |
| **Crimson Rhododendron (Lali Gurans)** | `#C8102E` | Expressive Nepali primary accent - Enter/Action key, active mode badges, focus highlights, setup primary CTAs | Exceeds **5.8:1** contrast with pure white (`#FFFFFF`) text; use intentionally for primary actions rather than overwhelming full backgrounds. |
| **Warm Parchment** | `#FAF6F0` | Signature daytime canvas (keyboard background & companion app background) inspired by traditional Nepali lokta paper | Reduces glare compared to sterile `#FFFFFF` during extended Devanagari reading/writing; pairs with elevated `#FFFFFF` keycaps and `#EAE2D6` modifier keys. |
| **Gold Accent (Marigold / Brass)** | `#E0A458` | Warm secondary highlight - Shift active indicator, dark-mode accents, pinned items, subtle visual warmth | Use on Himalayan Deep Indigo (`#1B2A4A` - contrast **7.7:1**) or dark surfaces (`#121826`); avoid using raw Gold as small text on light Parchment. |

### 2.2 Built-In Free Theme Catalog (`org.akshar.themes`)

All themes are implemented strictly as **data-driven Snygg v2 JSON stylesheets** (zero executable code, building on the verified `:lib:snygg` engine and replacing upstream's default `org.florisboard.themes` defaults with Akshar's own curated pack). Every theme supports both **bordered** (distinct keycap elevation) and **borderless** (minimalist) styles, plus full user editing and JSON extension **import/export**.

| Theme Name (EN / नेपाली) | Mode | Visual Recipe | Primary Use Case |
| :--- | :--- | :--- | :--- |
| **Akshar Parchment** / अक्षर कागज *(Default Day)* | Light | Canvas `#FAF6F0`, character keys `#FFFFFF`, modifiers `#ECE4D8`, ink `#1B2A4A`, Enter/Action `#C8102E` | Signature everyday daylight typing with low eye strain. |
| **Akshar Himalayan Night** / हिमाली रात *(Default Night)* | Dark | Canvas `#121B2E`, character keys `#1B2A4A`, modifiers `#15223B`, ink `#F5EFE6`, Enter `#C8102E`, Shift/active `#E0A458` | Comfortable evening typing without harsh contrast glare. |
| **Akshar AMOLED Night** / अमोलेड कालो | Dark (OLED) | True `#000000` canvas, subtle `#12151C` keycaps (or borderless `#000000`), ink `#F2F2F2`, accent `#E0A458` / `#C8102E` | OLED battery savings and pitch-black nighttime use. |
| **Material You Dynamic** / मटेरियल यु | Auto (Day/Night) | Dynamic wallpaper color extraction via `material-kolor` (`4.1.1`) on Android 12+ (clean fallback to Himalayan Deep Indigo palette on API 26–30) | Seamless integration with the user's Android wallpaper. |
| **Minimal Monochrome** / सरल श्यामश्वेत | Light & Dark | Pure neutral grayscale surfaces (`#F4F4F5` / `#18181B`) with crisp monochrome accents | Zero-distraction minimalists and accessibility-minded typists. |
| **Soft Pastel** / कोमल रङ *(Rhododendron Mist & Mountain Dawn)* | Light | Gentle muted rose/cream and soft glacier-blue/slate surfaces while maintaining >= 4.5:1 keycap text contrast | Friendly, warm personalization without sacrificing legibility. |
| **Himalayan Gradient** / हिमाली आभा | Dark & Light | Subtle top-to-bottom twilight indigo-to-slate or dawn warm-parchment gradient canvas behind crisp solid keycaps | Expressive modern look with zero keycap readability loss. |
| **High Contrast** / उच्च कन्ट्रास्ट | Light & Dark | Dedicated >= 7:1 WCAG AAA monochrome + vivid border outlines for low-vision accessibility | Low-vision users and bright outdoor sunlight legibility. |

---

## 3. Devanagari Typography & Keycap Legibility

Devanagari script has tall ascenders (upper vowel matras `ि`, `ी`, `े`, `ै`, `ं`, `ँ`, reph `र्`), deep descenders (lower matras `ु`, `ू`, `ृ`, halanta `्`), and horizontal connecting shirorekha bars that standard Latin-tuned keycap padding often clips.

### 3.1 Open-Source Font Pairing (SIL OFL-1.1)
1. **Primary Keycap & UI Font - `Noto Sans Devanagari` (SIL OFL-1.1)**:
   - Default across keyboard keycaps, suggestion chips, and settings UI.
   - Chosen for crisp optical balance at small sizes (`14–22 sp`), complete Nepali conjunct glyph coverage (`क्ष`, `त्र`, `ज्ञ`, `श्र`, `द्य`, `द्व`, eyelash `र्‍य`), and harmonious x-height alignment alongside Latin Roboto / Noto Sans.
2. **Optional Editorial / Display Font - `Mukta` (SIL OFL-1.1)**:
   - Available as a built-in user-selectable font option for keycaps and companion headings.
   - Celebrated for its warm, balanced Nepali-native Devanagari proportions and clean readability.

### 3.2 Devanagari Keycap Engineering Rules
- **Anti-Clipping Vertical Padding**: Allocate extra top/bottom internal font padding (`includeFontPadding` / explicit Compose vertical ascent-descent clearance) on every keycap so `ी`, `ै`, `ँ`, `ू`, and `ृ` never clip at `100%`–`200%` Android system font scale.
- **Dotted Circle (`◌`, U+25CC) for Standalone Matras**: Render standalone dependent vowel signs and virama with a subtle muted dotted circle on keycaps (e.g., `◌ा`, `◌ि`, `◌ी`, `◌ु`, `◌ू`, `◌े`, `◌ै`, `◌ो`, `◌ौ`, `◌्`) so users instantly distinguish `ा` from a vertical bar `|` or `।`.
- **Primary vs. Secondary Hint Hierarchy**:
  - Primary key label: Centered, Medium/Regular weight (`19–22 sp` default, scalable), contrast `>= 4.5:1` (`>= 7:1` in High Contrast).
  - Top-right Shift / long-press hint: `10–11 sp`, muted `60–70%` opacity (still `>= 3:1`), optional toggle to hide hints for minimalists.
- **Optical Sizing for Conjunct Keys**: Slightly reduce font scale (~88–92%) on wide multi-character conjuncts (`क्ष`, `त्र`, `ज्ञ`, `श्र`) or Romanized dual labels so they never crowd key edges.
- **Active Mode Clarity on Spacebar**: Clearly display the active mode/layout on the spacebar (`नेपाली · बाकमान`, `नेपाली · Romanized`, `नेपाली · कखग`, `English`) so bilingual users never wonder which layout is active before typing.

---

## 4. Main Keyboard Anatomy & Ergonomics

```mermaid
flowchart TD
    subgraph IMEWindow["Akshar IME Window (ImeWindowController: Fixed / Compact One-Handed / Floating)"]
        Smartbar["Zone 1: Smartbar (Candidate Strip OR Progressive-Disclosure Quick Actions Row)"]
        NumRow["Zone 2: Optional Number Row (१ २ ३ ४ ५ ६ ७ ८ ९ ० or 1-0, User Toggleable)"]
        CharGrid["Zone 3: Primary Character Grid (Bakaman / Romanized / Direct Alphabet / English QWERTY)"]
        BottomRow["Zone 4: Bottom Functional Row (Symbols ?१२३ | Mode/Globe | Comma | Spacebar Mode Label & Cursor Glide | । or . | Enter/Action)"]
    end

    Smartbar --> NumRow
    NumRow --> CharGrid
    CharGrid --> BottomRow
```

### Ergonomic & Interaction Specifications
- **One-Tap Nepali / English Switching**: Dedicated language/mode switcher key on the bottom row (tap toggles primary Nepali layout <-> English; long-press opens instant picker for Bakaman / Romanized / Direct Alphabet / English).
- **Nepali Punctuation First**: In Nepali layouts, place Purna Biram (`।`) prominently next to the spacebar, with `.`, `?`, `!`, ` - `, `‘’`, and `रु.` immediately accessible via long-press popup.
- **Spacebar Cursor Control & Gesture Ergonomics**: Horizontal glide across the spacebar moves the cursor smoothly (with Devanagari grapheme awareness); optional swipe-left on Backspace deletes a word (configurable, default conservative so new users aren't surprised).
- **Adjustable Geometry**: Users can independently configure keyboard height (Compact, Normal, Tall, Extra Tall, or custom percentage), key spacing/borders, one-handed left/right compact mode, and draggable floating mode via the verified `ImeWindowController` subsystem.

---

## 5. Progressive-Disclosure Expandable Toolbar (Smartbar)

Many keyboards overwhelm users with crowded rows of 10+ tiny icons. Akshar uses a **clean progressive-disclosure Smartbar** built on the verified `app/src/main/kotlin/dev/patrickgold/florisboard/ime/smartbar/quickaction/` subsystem (`QuickAction`, `QuickActionArrangement`, `QuickActionsRow`, `QuickActionsOverflowPanel`, `QuickActionsEditorPanel`).

### Smartbar Behavior
1. **While Actively Typing**: The Smartbar prioritizes **word suggestions / Romanized transliteration candidates** (left-to-right ranked chips, with the top candidate visually anchored), while keeping a single compact left chevron (`>`) to reveal the Quick Actions row on demand.
2. **Idle / Expanded Quick Actions Row**: Shows **4–5 crisp primary actions** plus an **Overflow toggle (`⋯`)**:
   - Default Pinned Primary Actions:
     1. **Input Mode Switcher** (Bakaman / Romanized / Direct / English quick toggle)
     2. **Clipboard** (Room local history & pinned snippets)
     3. **Emoji & Stickers** (CLDR v48 emoji + Nepali search + static/text stickers)
     4. **One-Handed / Floating Toggle** (or Theme quick switcher)
     5. **Overflow (`⋯`)** - opens the full 2-row Quick Actions drawer
   - Default Overflow Drawer Actions:
     - **Bikram Sambat (BS) Date & Nepali Numeral Utility** (one-tap insert today's BS date `२०८३/०९/०४` or convert AD <-> BS)
     - **Text Editing / Cursor Control Pad** (D-pad, Select, Copy, Paste, Undo/Redo)
     - **Stylish Unicode Text** toggle
     - **Incognito Mode** quick toggle (displays clear incognito indicator badge on Smartbar)
     - **Themes** quick picker
     - **Keyboard Settings** shortcut
     - *(`full` flavor only, ONLY when user has explicitly enabled them)*: Voice Input (`ne-NP`), Handwriting Pad, Quick Translate.
3. **Full User Control (`QuickActionsEditorPanel`)**: Users can **drag-to-reorder**, **pin** any favorite tool to the primary row, move unused tools to overflow, or **hide** them completely (including collapsing the Smartbar altogether for ultra-minimal typing).

---

## 6. Companion App Onboarding Wizard & Bilingual Settings IA

### 6.1 Onboarding Wizard (`SetupScreen` Evolution)
Designed to take under 60 seconds, fully bilingual (**नेपाली + English**), and respectful of user intelligence:

| Step | Screen Title (EN / नेपाली) | Purpose & Privacy Transparency |
| :--- | :--- | :--- |
| **Step 1** | **Welcome to Akshar** / अक्षरमा स्वागत छ | Present brand identity, let user pick preferred app language (**नेपाली** or **English**) immediately so every remaining onboarding screen speaks their language. |
| **Step 2** | **Enable Akshar** / अक्षर सक्षम पार्नुहोस् | Open Android Input Method settings **accompanied by a plain-language privacy card demystifying Android's mandatory warning** (*"Android shows this standard warning for every third-party keyboard. Akshar is open-source, ad-free, and keeps your typing on your device - in the Offline edition, Akshar doesn't even have Internet permission."*). |
| **Step 3** | **Select Akshar** / अक्षर छान्नुहोस् | Trigger Android's IME picker dialog to activate Akshar; automatically detects completion and advances. |
| **Step 4** | **Choose Your Nepali Style** / नेपाली टाइप शैली छान्नुहोस् | Visual cards with live previews for **Bakaman (बाकमान)**, **Romanized (रोमनाइज्ड)**, and **Direct Alphabet (कखग)** + English QWERTY, paired with an **embedded interactive try-it-now sandbox text field** right on the screen. |
| **Step 5** | **Pick Your Look** / थिम छान्नुहोस् | One-tap preview of **Akshar Parchment**, **Himalayan Night**, **AMOLED Night**, and **Material You** (with system Auto Day/Night option). |
| **Step 6 (Optional)** | **Ready to Type** / टाइप गर्न तयार | Optional Android 13+ notification toggle (skippable, strictly for backup/crash notices) and direct jump to Settings Home. |

### 6.2 Bilingual Settings Information Architecture (`FlorisAppActivity`)

All settings strings ship with **100% parity in English (`values`) and Nepali (`values-ne`)** using clear everyday Nepali terminology rather than stiff machine translations.

| Top-Level Section (EN / नेपाली) | Key Sub-Screens & Controls |
| :--- | :--- |
| **Home** / गृहपृष्ठ | Active IME status check, quick try-keyboard test box, quick theme/layout preview cards. |
| **Nepali & Languages** / नेपाली र भाषाहरू | Enable/reorder Bakaman, Romanized, Direct Alphabet, English (`SubtypeEditorScreen`); Romanized transliteration strictness; Nepali numeral default (`०-९` vs `0-9`); spacebar mode label. |
| **Typing & Predictions** / टाइपिङ र सुझाव | On-device suggestions, conservative autocorrection toggle, next-word prediction, auto-space, smart punctuation, Devanagari backspace preferences, glide/swipe gestures. |
| **Keyboard & Layout** / किबोर्ड र आकार | Number row toggle, height & padding, one-handed/floating modes, haptic strength, keypress sound, long-press delay. |
| **Smartbar & Toolbar** / टुलबार | Pin/reorder/hide quick actions, show/hide candidate strip, incognito indicator visibility. |
| **Appearance & Themes** / रूप र थिम | Built-in free themes, auto day/night pairing, Devanagari font selector (`Noto Sans Devanagari` / `Mukta`), Snygg Theme Editor, Import/Export theme archives. |
| **Dictionary & Personal Words** / शब्दकोश | Manage locally learned words, custom shortcuts/phrases, clear learned history, import/export user dictionary. |
| **Clipboard & Privacy** / क्लिपबोर्ड र गोपनीयता | Local clipboard history retention & auto-clean timer, Android 13+ sensitive item protection (`#3375`), manual Incognito Mode, clear all local data button, plain-language Privacy Promise summary. |
| **Nepali Utilities** / नेपाली उपकरण | Bikram Sambat (BS) <-> AD converter defaults, date format (`२०८३/०९/०४` vs `४ पुस २०८३`), stylish text presets. |
| **Optional Online & AI Tools** / ऐच्छिक अनलाइन उपकरण *(`full` flavor ONLY)* | All OFF by default: Voice Typing (`ne-NP`), Handwriting Recognition download, Translation provider opt-in, GIF Search opt-in, Face Landmarker opt-in - each showing exact data-flow disclosure and one-tap revoke. *(Section completely omitted in `offline` flavor.)* |
| **Backup & Restore** / ब्याकअप र रिस्टोर | Local encrypted/JSON export and import of settings, layouts, custom themes, and user dictionary. |
| **About & Licenses** / बारेमा र इजाजतपत्र | Akshar version & build flavor (`offline`/`full`), GitHub repository link, Apache-2.0 license, FlorisBoard upstream attribution, `AboutLibraries` third-party licenses. |

---

## 7. Accessibility & Inclusive Design

Akshar treats accessibility as core quality, not a checklist add-on:

1. **TalkBack & Screen Readers (Nepali + English)**:
   - Every keycap, modifier, Smartbar button, emoji item, and settings toggle carries explicit localized `contentDescription` labels in both English and Nepali.
   - Standalone Devanagari matras and diacritics announce descriptive names rather than silent combining marks (e.g., `◌ा` -> *"आ-कार मात्रा / Aa matra"*, `◌्` -> *"हलन्त / Halanta virama"*, `।` -> *"पूर्ण विराम / Purna Biram"*).
   - Popup variant menus and candidate suggestions announce cleanly when focused or committed.
2. **Contrast & Low Vision**:
   - Every default theme meets **WCAG 2.1 AA** (`>= 4.5:1` for primary key labels and settings copy; `>= 3:1` for UI controls and secondary hints).
   - Dedicated **High Contrast Light & Dark** Snygg themes deliver **>= 7:1 (WCAG AAA)** contrast with crisp keycap outlines.
   - Keycap labels scale cleanly with both in-app font-size overrides and Android system font scaling up to `200%` without clipping Devanagari upper/lower matras.
3. **Motor Accessibility & Touch Targets**:
   - Default minimum key row height targets comfortable thumb accuracy (`>= 44–48 dp` where portrait/landscape screen height allows), with user-adjustable keyboard height up to Extra Tall.
   - Adjustable long-press timeout (`200 ms` – `700 ms`) and customizable haptic feedback intensity.
   - One-handed compact mode (left or right) and floating repositionable mode assist single-hand or limited-reach typing.
4. **Reduced Motion**:
   - Automatically observes Android's system reduced-motion / `ANIMATOR_DURATION_SCALE == 0` setting (plus an explicit in-app **Reduce Animations** toggle): disables key-popup bounce, Smartbar slide animations, panel crossfades, and setup transitions when enabled.
