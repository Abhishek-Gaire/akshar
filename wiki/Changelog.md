# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

See [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) for complete details.

### [0.8.0-alpha.1] - 2026-12-22

- **Romanized Nepali Transliteration in Search Fields & Suggestion-Disabled Editors (`AksharInputPolicy`, `AbstractEditorInstance`, `EditorInstance`, `NlpManager`, `NepaliRomanizedProvider`, `KeyboardManager`, `RomanizedComposingTracker`):** Decoupled Romanized Nepali transliteration from Android's `TYPE_TEXT_FLAG_NO_SUGGESTIONS`, predictive-text settings, Smartbar visibility, and host editor composing-span quirks so typing Nepali in search bars across Facebook, Messenger, Instagram, YouTube, Contacts, Play Store, WebViews, and custom search views commits Nepali Unicode reliably on Space, punctuation, and Search/Enter (`IME_ACTION_SEARCH`). Added atomic `deleteSurroundingText` + `commitText` replacement when host editors declare `flagTextNoSuggestions` or strip composing spans, fallback hydration when `initialSelStart = -1`, bounded shadow token tracking for raw/selection-less editors, `finishComposingText()` before editor actions, and strict sensitive-field guards (Password, PIN/OTP, Email, URI, Number, Phone, DateTime) alongside full English preservation and regression tests (`RomanizedSearchInputRegressionTest`, `RomanizedSearchInputInstrumentedTest`).
- **Month view in the keyboard date tool (`NepaliUtilitiesPanel`, `BsMonthCalendar`, `BsMonthCalendarModel`):** The मिति / Date tab now shows a Bikram Sambat month grid instead of the single-day card and day stepper. Every day shows its BS date in Nepali digits with the AD date of the same day, today is highlighted, Saturdays and Sundays are red, and the arrows move to the previous or next month (a Today button jumps back). Tapping a day inserts that date straight into the text field, for forms and letters (निवेदन), in the format picked below the calendar: नेपाली मिति (`२०८३ पुस ७`), बार सहित, अङ्क (`२०८३/०९/०७`), BS English, BS ISO or AD ISO. The chosen format is remembered while the keyboard runs.
- **In-app Nepali calendar screen (`NepaliCalendarScreen`, `Routes.Tools.Calendar`):** A new **Nepali calendar / नेपाली पात्रो** entry on Settings Home opens the same month view full screen (also reachable as `ui://akshar/tools/calendar`). Tapping a day shows it in every format with copy buttons.
- **Offline and honest:** Dates come from the shared on-device `BikramSambatCalendar` (1970-2100 BS); nothing is downloaded and no permission was added. The screen notes that month lengths after about 2090 BS are projections and that public holidays are not shown yet.
- **Tests:** Added `BsMonthCalendarModelTest` (grid layout, today and weekend flags, every supported month contiguous, month navigation and range clamping, labels, insert formats, time-zone handling, bilingual strings) and updated `HomeSectionsTest`.
- **Today's Nepali date on the home screen (`BsDateWidgetProvider`, `BsDateWidgetContent`):** A new **Nepali date / नेपाली मिति** widget shows today's Bikram Sambat date (day in Nepali digits, month and year), the Nepali weekday and the AD date, for example `७`, `पुस २०८३`, `मंगलबार`, `22 Dec 2026`. Saturdays and Sundays are red, like the month calendar. Tapping it opens the in-app Nepali calendar. It is resizable and uses the wallpaper colours on Android 12 and later.
- **Changes on its own after midnight, with no new permission:** A non-waking, inexact alarm refreshes the widget in a short window just after local midnight (no exact-alarm permission), so a sleeping phone shows the new date as soon as it wakes. Time and time zone changes refresh it at once, the system update after a reboot or an app update schedules it again, and a 3-hour periodic update is a slow backstop. The app still asks only for the vibration and notification permissions.
- **Tests:** Added `BsDateWidgetTest` (content for a normal day, a Saturday and a Sunday, out-of-range clocks, next local midnight in Nepal and across a daylight saving jump, the midnight change of BS day, no added permission, a non-exported receiver, provider info and bilingual strings).
- **Today stays current (`rememberTodayEpochDay`, `NepaliCalendarScreen`, `NepaliUtilitiesPanel`):** The keyboard date tool and the in-app calendar read the date again when they come back on screen and just after local midnight, so a calendar left open overnight no longer highlights yesterday. A calendar left on the current month (and, in the app, a selection left on today) moves to the new day; a month or day the user picked stays.
- **Today button selects today (`BsMonthCalendar`, `NepaliCalendarScreen`):** In the in-app calendar the Today button now also selects today, so the details card matches the month shown.
- *…and 45 additional entries in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md).*

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
