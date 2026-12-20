# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

See [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) for complete details.

### [0.6.0-alpha.1] - 2026-12-20

- **Redesigned Nepali Utilities Panel (`NepaliUtilitiesPanel`, `NepaliSnippets`):** Modern rounded Material surface cards, pill tab rail, refined Bikram Sambat (Miti) date controls, and expanded categorized Nepali snippets (Wakyansa), preserving `isPasswordField`, `isIncognito`, and non-sensitive clipboard guards (`UtilitiesAndThemePreviewTest`).
- **Visual Theme Preview Cards (`ThemePreviewCard`, `ThemeScreen`, `ThemeManagerScreen`):** Live mini-keyboard theme preview cards with **All / Day / Night** filter chips rendered 100% locally from bundled Snygg stylesheets.
- **Reordered Smartbar Toolbar (`QuickActionArrangement`, `FlorisApplication`):** Promoted Emoji ahead of Handwriting in the default Smartbar with an automatic one-time upgrade migration (`SmartbarLanguageSwitchTest`).
- **Interactive Post-Setup Quick Guide (`AksharGuideScreen`, `SetupScreen`, `HomeScreen`, `Routes`):**
- Automatically displays a guided keyboard tour with a live **"Try out your setup"** preview box right after completing setup (and re-openable anytime from **Settings Home -> Quick Guide & Shortcuts**).
- Covers Flag layout switching & long-press Spacebar keyboard switching, long-press Enter (`Shift+Enter`), Devanagari `▸|◂` ZWJ / `◂|▸` ZWNJ key, Bikram Sambat (BS) date & offline converter, pre-formatted snippets/Preeti/Stylish utilities, offline Nepali/Romanized/English emoji search, and Smartbar toolbar tools, localized in both English and Nepali (`AksharGuideTopicsTest`).
- **Whisper-Subtle Spacebar Watermark & Distinct Preeti Badge (`SpaceBarMode`, `AksharSubtypeDisplay`, `TextKeyboardLayout`, `AppPrefs`):**
- Replaced verbose layout strings on the Spacebar with a barely-visible (`alpha = 0.28f`) **`अक्षर`** watermark on Nepali layouts and uppercase **`AKSHAR`** on English/Latin layouts as the new default `SpaceBarMode.BRAND_WATERMARK` (with `No label`, `Current language`, and `␣` still selectable in **Settings -> Keyboard**).
- Gave Preeti Half-Shift its own distinct Smartbar flag badge **`🇳🇵प`** so all 6 Akshar layouts are distinguishable from the flag button alone (`AksharSubtypeDisplayTest`).
- **Fixed Long-Press Enter Double-Firing (`Shift+Enter` + Regular `Enter`) (`InputEventDispatcher`, `TextKeyboardLayout`):**
- *…and 10 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
