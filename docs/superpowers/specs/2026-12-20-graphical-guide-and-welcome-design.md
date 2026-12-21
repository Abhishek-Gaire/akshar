# Graphical Quick Guide, Welcome and Home redesign (0.7.1)

## Why
New users read the Quick Guide as a wall of text and miss key features (flag switch,
calendar, Wakyansa, long-press Enter, themes). The first-run Welcome screen and the
settings Home are plain text lists. Goal: a visual, polished first impression for 0.7.1
(GitHub, F-Droid, Play) released 2026-12-21. Built 2026-12-20.

## Approaches considered
- **A. Guided tour on a drawn keyboard (chosen by owner).** Full-width keyboard drawn in
  the user's active theme (grown from `ThemePreviewCard.MiniKeyboardPreviewContent`), one
  spotlight per step. Works before the IME is enabled, cannot break typing, shippable today.
- B. Coach marks inside the real IME: most convincing, but touches the keyboard itself the
  day before release. Deferred.
- C. Animated GIF/video: does not follow theme/layout, adds size, hard to localize. Dropped.

## Goals
1. **Quick Guide = step-by-step tour.** Drawn keyboard (toolbar + 4 rows) in active theme.
   Each step dims everything except one target (animated glow ring), shows a caption card
   (title + 1-2 lines, English/Nepali via existing string resources), step dots, Back/Next,
   Skip. Last step: "Start using Akshar". "Try it" typing box stays (existing preview field).
   Steps (owner's list, then my additions marked *):
   1. Your keyboard (whole keyboard)
   2. Flag badge, toolbar top-right: tap to switch layout, long-press to manage
   3. Calendar icon: BS date and BS/AD converter
   4. Wakyansa: drawn utilities panel, tab वाक्यांश highlighted
   5. Long-press Enter = new line without sending
   6. Themes: drawn keyboard cycles through built-in themes; button opens Theme settings
   7. * Emoji search in Nepali/Romanized/English (smiley icon)
   8. * Preeti ↔ Unicode tab (same drawn panel)
   9. * Joiner key ▸|◂ (ZWJ/ZWNJ) on direct Nepali layouts
2. **Welcome (setup) screen:** hero header (Akshar logo, "अक्षर Akshar", tagline), small
   drawn keyboard illustration, existing steps restyled as numbered cards with done ticks.
   Same steps and logic, privacy/repo links kept.
3. **Settings Home:** hero card (logo, name, status chip: ready / not enabled / not
   selected, with the existing fix-it actions), live keyboard preview in current theme with
   "Take the tour" button, settings grouped into section cards. Every existing entry kept:
   Typing (Languages & Layouts, Keyboard, Typing, Gestures), Look (Theme, Toolbar),
   Extras (Clipboard, Emoji & media, Extensions), App (Other, About).

## Non-goals / anti-goals
- No change to the IME (keyboard window) or typing behaviour.
- No new settings, no removed settings, no navigation route changes.
- Must not look worse in dark mode or with borderless themes; must respect system font scale.

## Constraints
- Jetpack Compose + Material 3 already in app; no new dependencies.
- New user-facing text needs English and Nepali strings (values, values-ne).
- Respect reduced motion (no looping animation when animations are disabled).
- Unit tests for step list/order logic; build `assembleOfflineDebug` and `assembleFullDebug`.

## Left to the builder
Exact spacing, animation timing, icon choices, how the drawn panel is simplified.

## Added 2026-12-20 (owner decisions)

### Upstream branding
- Remove the About screen "Upstream foundation (FlorisBoard)" entry. FlorisBoard stays
  credited only in Open-source licenses with its Apache-2.0 notice (licence requirement);
  NOTICE/LICENSE files and source headers unchanged.

### Six new built-in themes (in `org.projectakshar.themes`)
Original artwork only, drawn by us, shipped as keyboard background images via Snygg
`background-image`; text contrast must stay readable (WCAG AA for key labels).
1. Mount Everest (Sagarmatha): dawn sky gradient, snow-peak skyline at the bottom.
2. Chandra-Surya: night blue with crescent moon and sun motifs from the flag.
3. Flag (Jhanda): crimson keys, blue border accents, white text.
4. Rastriya (National): colours and motifs only (rhododendron red, Himalayan white, green
   hills). **No coat of arms image** (legal restriction on commercial use).
5. Dhaka Topi: repeating geometric Dhaka textile pattern background, muted so keys stay legible.
6. Daura Style: cream/off-white with Daura-Suruwal tie-string and pleat motif accents.
All ship in 0.7.1 together with the guide, Welcome and Home redesign; one PR to GitHub.
