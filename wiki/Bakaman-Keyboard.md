🌐 **Language:** **English** | [नेपाली](Bakaman-Keyboard-ne)

# Traditional Nepali Bakaman Keyboard (`🇳🇵`)

**Bakaman (बकमान)** - named after its iconic home row **`ब क म ा न`** - is Nepal's traditional typewriter and desktop Unicode keyboard standard. Millions of journalists, government staff, students, and everyday Nepali typists rely on Bakaman and Preeti-style muscle memory, yet mobile keyboards frequently drop Bakaman or confuse it with Indian InScript.

Akshar treats **Traditional Bakaman** as a first-class, primary-source-verified standard backed by [`specs/layouts/bakaman_mpp_traditional.json`](https://github.com/Rajsitaula/akshar/blob/main/specs/layouts/bakaman_mpp_traditional.json).

<p align="center">
  <img src="https://raw.githubusercontent.com/Rajsitaula/akshar/main/docs/assets/screenshots/akshar-bakaman.jpg" alt="Akshar Traditional Bakaman Keyboard on Android" width="320">
</p>

> [!IMPORTANT]
> **Bakaman is NOT Indian InScript:** Akshar never aliases Indian InScript or Hindi touch layouts as Nepali Traditional. Every key mapping is verified against three open-source primary references:
> 1. **MPP / LTK Traditional Unicode** (`keymanapp/keyboards` - `nepali_mpp_traditional.kmn`) - Canonical default
> 2. **Preeti Half-Consonant Variant** (`keymanapp/keyboards` - `nepali_traditional.kmn`) - Supported as `nepali_bakaman_preeti`
> 3. **Linux XKB Confirmation Reference** (`freedesktop/xkeyboard-config` - `symbols/np`, section `olpc`)

---

## 4-Row Mobile Bakaman Layout (`nepali_bakaman`)

Akshar adapts the 47-key desktop layout into an ergonomic **11-column, 4-row mobile layout** with zero home-row drift (`ब क म ा न ज व प ि स ु` stays in exact desktop column order) and direct single-tap access to `ट ठ ड ढ ण घ छ`, `्` (halanta), `े`, `ु`, and `।` (danda):

### Unshifted Layer (Both MPP Traditional & Preeti Half-Shift)
```text
Row 0 (11): [ ञ ] [ ज्ञ ] [ ई ] [ घ ] [ द्ध ] [ छ ] [ ट ] [ ठ ] [ ड ] [ ढ ] [ ण ]
Row 1 (11): [ त्र ] [ ध ] [ भ ] [ च ] [ त ] [ थ ] [ ग ] [ ष ] [ य ] [ उ ] [ े ]
Row 2 (11): [ ब ] [ क ] [ म ] [ ा ] [ न ] [ ज ] [ व ] [ प ] [ ि ] [ स ] [ ु ]
Row 3 ( 9): [ ⇧ ] [ श ] [ ह ] [ अ ] [ ख ] [ द ] [ ल ] [ ङ ] [ ् ] [ र ] [ ⌫ ]
Action Row: [ ?१२३ ] [ , ] [ 🇳🇵 ] [ 😊 ] [      नेपाली · बकमान      ] [ । ] [ ↵ ]
```

### Shifted Layer - MPP Traditional (`nepali_bakaman`, Default)
```text
Row 0 (11): [ ॥ ] [ श्र ] [ ओ ] [ औ ] [ ः ] [ ऽ ] [ ्र ] [ रु ] [ ड्ड ] [ रू ] [ र्‍ ]
Row 1 (11): [ त्त ] [ ड्ढ ] [ ऐ ] [ द्व ] [ ट्ट ] [ ठ्ठ ] [ ऊ ] [ क्ष ] [ इ ] [ ए ] [ ै ]
Row 2 (11): [ आ ] [ ङ्क ] [ ङ्ग ] [ ँ ] [ द्द ] [ झ ] [ ो ] [ फ ] [ ी ] [ ट्ठ ] [ ू ]
Row 3 ( 9): [ ⇪ ] [ क्क ] [ ह्म ] [ ऋ ] [ ॐ ] [ ौ ] [ द्य ] [ ृ ] [ ं ] [ र् ] [ ⌫ ]
```

### Preeti Half-Consonant Shift Variant (`nepali_bakaman_preeti`)
Typists migrating from legacy Preeti or Hamro Keyboard can enable **`🇳🇵 नेपाली - प्रीति/बकमान (Preeti Half-Shift)`** in **Akshar Settings → Typing → Subtypes**. All unshifted rows remain identical, while 11 shifted keys emit half-consonants instead of MPP classical conjuncts:

| Base Key | MPP Traditional Shift (`nepali_bakaman`) | Preeti Half-Shift (`nepali_bakaman_preeti`) | Desktop Key |
| :---: | :---: | :---: | :---: |
| `ध` | `ड्ढ` | `ध्` | `Shift + W` |
| `च` | `द्व` | `च्` | `Shift + R` |
| `त` | `ट्ट` | `त्` | `Shift + T` |
| `थ` | `ठ्ठ` | `थ्` | `Shift + Y` |
| `क` | `ङ्क` | `क्` | `Shift + S` |
| `म` | `ङ्ग` | `म्` | `Shift + D` |
| `न` | `द्द` | `न्` | `Shift + G` |
| `स` | `ट्ठ` | `स्` | `Shift + ;` |
| `श` | `क्क` | `श्` | `Shift + Z` |
| `ह` | `ह्म` | `ह्` | `Shift + X` |
| `ल` | `द्य` | `ल्` | `Shift + N` |

---

## Handy Long-Press Popups on Mobile Bakaman

- **Instant Nepali & ASCII Digits:** Long-press Row 0 keys (`ज्ञ` → `१`/`1`, `ई` → `२`/`2`, `घ` → `३`/`3`, `द्ध` → `४`/`4`, `छ` → `५`/`5`, `ट` → `६`/`6`, `ठ` → `७`/`7`, `ड` → `८`/`8`, `ढ` → `९`/`9`, `ण` → `०`/`0`) without leaving the letter layer.
- **`ञ`:** `॥`, `ङ`, `ZWJ`, `ZWNJ`.
- **`्` (Halanta):** `ं`, `ँ`, `ः`, `र्`, `्र`, `ZWJ`, `ZWNJ`.
- **`र`:** `र्` (reph), `्र` (rakar), `रु`, `रू`, `र्‍` (eyelash-ra), `श्र`.
- **`।` (Danda):** `॥`, `.` (ASCII period), `श्र`, `?`, `!`.
- **Consonants (`क`..`ह`):** Long-pressing a consonant offers its shifted conjunct and half-consonant form directly.

---

## Complete 47-Key Physical / Desktop Reference (`BakamanKeyMapper`)

Shared across Android and iOS in `:core:nepali-linguistics` (`BakamanKeyMapper.kt`), verified 1-to-1 against `specs/layouts/bakaman_mpp_traditional.json`:

| Row | Unshifted Keys (`Normal`) | Shifted Keys (`MPP Traditional`) |
| :--- | :--- | :--- |
| **Number Row** (`` ` 1..0 - = ``) | `ञ १ २ ३ ४ ५ ६ ७ ८ ९ ० औ ZWJ` | `॥ ज्ञ ई घ द्ध छ ट ठ ड ढ ण ओ ZWNJ` |
| **Top Row** (`q..p [ ] \`) | `त्र ध भ च त थ ग ष य उ र् े ्` | `त्त ड्ढ ऐ द्व ट्ट ठ्ठ ऊ क्ष इ ए ृ ै ं` |
| **Home Row** (`a..; '`) | `ब क म ा न ज व प ि स ु` | `आ ङ्क ङ्ग ँ द्द झ ो फ ी ट्ठ ू` |
| **Bottom Row** (`z../`) | `श ह अ ख द ल ः ऽ । र` | `क्क ह्म ऋ ॐ ौ द्य ड्ड ङ श्र रु` |

*(In `Variant.PREETI_HALF_CONSONANT`, the 11 shifted keys listed above emit `ध् च् त् थ् क् म् न् स् श् ह् ल्`.)*

---

## Devanagari Unicode Composition & Backspace Behavior

Akshar's shared `DevanagariUnicodeComposer` and `DevanagariDeletionEngine` (100% unit-tested in `:core:nepali-linguistics`) guarantee clean, standards-compliant Nepali Unicode:

1. **Logical-Order Unicode & NFC Normalization:** Type `क` then `ि` → `कि`; reph (`र्`) precedes its consonant (`क + र् + त + व + ् + य` → `कर्तव्य`); rakar (`्र`) follows its consonant (`प + ् + र` → `प्र`, `रा + ष + ् + ट + ् + र` → `राष्ट्र`).
2. **Double-Virama Guard:** Prevents accidental stacking of two consecutive viramas (`््`), while respecting explicit `ZWJ` / `ZWNJ`.
3. **Eyelash-Ra (`र्‍`) & Joiners (`ZWJ`/`ZWNJ`):**
   - Preferred Nepali eyelash-ra `र्‍` (`U+0930 U+094D U+200D`, e.g., `गर्‍यो`, `पर्‍यो`, `मर्‍यो`) is available directly on Shift+`ण` and the `र` popup.
   - `ZWNJ` forces an explicit visible halanta (e.g., `श्रीमान्‌को`), while `ZWJ` requests a half-form instead of a fused ligature (e.g., `क्‍ष`).
4. **Per-Step Devanagari Backspace:** Backspace peels one logical step at a time (matra, modifier, virama, or consonant - e.g., `कि` → `क`, `संस्कृति` → `संस्कृत` → `संस्कृ`...) while leaving emoji ZWJ sequences and flags untouched via platform ICU deletion.
5. **Opt-In Preeti-Order `ि` Reordering (`preetiIkarReorder`):** Implemented and tested inside `DevanagariUnicodeComposer` for typists who tap `ि` before the consonant cluster (`ि` + `स` + `्` + `त` → `स्ति`).
6. **Conservative Suggestions Only:** Traditional Bakaman (`NepaliDevanagariProvider`) displays completions, next-word predictions, and Nepali spelling suggestions (`बिकाश` → `विकास`) **without force-replacing** what you deliberately typed.

---

## Converting Legacy Preeti Text (`Preeti ↔ Unicode`)

Akshar keeps live keyboard typing **100% standard Unicode** so your messages display properly on every phone and website. When you need to convert legacy Preeti-encoded documents or paste Unicode text back into a legacy Preeti workflow, open the **Nepali Utilities Panel → `Preeti ↔ यूनिकोड`** tab (available on `main`) - a dedicated, 100% offline, clean-room converter (`PreetiUnicodeConverter`).

---

## Testing & Feedback

We actively welcome experienced Nepali Bakaman typists to test key ergonomics, conjuncts, and real-world speed. Report any Bakaman key mapping or rendering issue via the **[Bakaman Layout Issue Template](https://github.com/Rajsitaula/akshar/issues/new/choose)** or see **[Linguistic Contributions](Linguistic-Contributions)**.
