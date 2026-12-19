# ADR-0001: Upstream FlorisBoard Base Commit Selection (`2a44855c`)

- **Status**: Accepted
- **Date**: 2026-12-19
- **Deciders**: Akshar Architecture & Platform Engineering
- **Related Docs**: [UPSTREAM.md](../UPSTREAM.md), [ARCHITECTURE.md](../ARCHITECTURE.md), [ADR-0003](./0003-branding-and-coexistence.md)

---

## Context

**Akshar (अक्षर)** is an independent, free, open-source, advertisement-free, privacy-first Nepali-first keyboard derived from [FlorisBoard](https://florisboard.org) (`https://github.com/florisboard/florisboard.git`) under the [Apache License 2.0](../../LICENSE).

Building a production-quality Android Input Method Editor (IME) from scratch requires years of work across `InputConnection` edge cases, window insets, floating/one-handed layouts, Room-backed clipboard management, emoji compatibility, and Compose rendering performance. Deriving from FlorisBoard gives Akshar a clean, actively engineered Jetpack Compose IME foundation while letting engineering focus on Nepali-first layouts (Bakaman/Traditional, Romanized phonetic, Direct Alphabet), Devanagari Unicode composition, Nepali dictionaries/prediction, and cultural utilities.

Before introducing Akshar branding or Nepali linguistic engines, we audited three candidate upstream commits in the `upstream` Git history (`florisboard/florisboard`) to choose the most stable, maintainable, and reproducible starting point.

---

## Verified Findings vs. Assumptions & Targets

### Verified Findings (Audited Directly from Git History & Build Files)

| Criterion | Candidate A: `upstream/main` (`d92cf488`, 2026-12-13) | Candidate B: `v0.5.2` (`2e820602`, 2025-11-28) | Candidate C: Pre-`k3lp` Tip (`2a44855c`, 2026-07-01) |
| :--- | :--- | :--- | :--- |
| **Commit Title** | `Merge pull request #3384 from florisboard/fix/multiline-web-editor-state-quirks` | `Release v0.5.2` | `Rename and Refine Bengali Layout for Better Accuracy and Clarity (#2762)` |
| **Next Upstream Commit** | Current `upstream/main` tip | Post-0.5.2 `0.6.0` development | `860bb4c2` (2026-07-02): `Impl base skeleton code for k3lp integration` |
| **Snapshot Dependencies** | Yes - `org.k3lp:k3lp-core:1fc45d5-SNAPSHOT` | Yes - `dev.patrickgold.jetpref:...:20251119T222500Z-SNAPSHOT` | **None (zero `-SNAPSHOT` dependencies)** |
| **Android SDK / Preview Risk** | `compileSdk = 37`, `targetSdk = 37` (preview SDK); Material 3 `1.5.0-alpha29` | Older toolchain & SDK baseline | `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` (released SDKs) |
| **Core Toolchain** | Experimental K3LP + Compose Multiplatform alpha wiring | Older LiveData patterns; no AGP 9 / Gradle 9.4.1 | AGP `9.0.0`, Gradle `9.4.1`, Kotlin `2.3.20`, KSP `2.3.5`, Compose BOM `2026.03.01`, `jetpref = 0.3.0`, Room `2.8.4`, Coil `3.4.0`, `material-kolor = 4.1.1`, AboutLibraries `14.0.1`, Kotest `6.1.11`, JDK `17`, NDK `29.0.14206865`, CMake `4.1.2`, Rust `1.93.0` |
| **Layout Engine Status** | Mid-rewrite on `k3lp` (Unicode CLDR Keyboard3 alpha); hardcoded to a single German `qwertz.xml`; legacy JSON layouts, subtype switching, `SubtypeEditorScreen`, swipe gestures, composers, and NLP hooks disconnected or commented out | Working JSON layout engine | **Complete, working JSON layout engine**: `LayoutManager`, `KeyboardManager`, `EditorInstance`, `MultiTextKeyData`, `CaseSelector`, `PopupMappingComponent`, `charactersMod`, `Composer` (`WithRules`), `SubtypeEditorScreen`, `SwipeGesture` |
| **Window Modes (`PR #3174`)** | Present | **Absent** (no floating keyboard, no interactive resize, no `ImeFormFactor` tablet/desktop window controller) | **Present** (`a9d6aaff` merged prior to `2a44855c`: `ImeWindowController`, `ImeWindowMode`, `ImeFormFactor`, floating/compact/resize) |
| **NLP, Emoji, Clipboard, Themes** | NLP hooks disconnected during `k3lp` migration | Older LiveData-driven state; older emoji/dependency set | Working `NlpManager` + `DictionaryManager` hooks, Room clipboard (`ClipboardDatabase`), CLDR v48 emoji palette (`FlorisEmojiCompat`), Snygg v2 theme engine (`:lib:snygg`), Kotlin Flow state |

### Assumptions & Targets

- **Assumption**: Upstream's `k3lp` (CLDR Keyboard3) transition will take multiple upstream releases before reaching full parity for complex Indic/Devanagari scripts, composers, popups, swipe gestures, and NLP hooks.
- **Target**: Akshar requires a buildable, reproducible foundation on day one (including F-Droid/IzzyOnDroid compatibility with zero expiring Maven snapshots) so Nepali layouts and linguistic engines can ship without being blocked on upstream architectural churn.
- **Target**: Selective security and editor bug fixes landed on `upstream/main` after `2a44855c` (such as `#3303`, `#3375`, `#3378`, and `#3384`) can be cleanly evaluated and cherry-picked onto Akshar's branch.

---

## Options Considered

### Option 1: Track `upstream/main` (`d92cf488`) Directly
- **Pros**: Includes the latest editor/clipboard fixes (`#3303`, `#3375`, `#3378`, `#3384`) and M3 Expressive UI experiments.
- **Cons**: Unusable as a shipping keyboard base right now - hardcoded to German `qwertz.xml`, subtype switching and `SubtypeEditorScreen` are broken/disconnected, legacy JSON layouts and composers are unwired, depends on `org.k3lp:k3lp-core:1fc45d5-SNAPSHOT`, Material 3 `1.5.0-alpha29`, and Android SDK 37 preview. Breaks build reproducibility and blocks Nepali layout implementation.

### Option 2: Fork from Stable Release Tag `v0.5.2` (`2e820602`)
- **Pros**: Tagged upstream release.
- **Cons**: Relies on an expiring `jetpref` Maven snapshot (`20251119T222500Z-SNAPSHOT`), lacks `PR #3174` (`ImeWindowController`, floating keyboard, interactive resize, `ImeFormFactor` tablet/desktop adaptation), uses legacy LiveData patterns instead of Kotlin Flow, and sits roughly 7 months behind `2a44855c` in Gradle/Kotlin/Compose/CLDR updates.

### Option 3: Base on Pre-`k3lp` Commit `2a44855c7fcce943a2d3b2092fe45808037ad258` (Selected)
- **Pros**:
  - Exact final commit before the `k3lp` skeleton (`860bb4c2`).
  - **Zero `-SNAPSHOT` dependencies** across [gradle/libs.versions.toml](../../gradle/libs.versions.toml), ensuring repeatable offline/FOSS builds.
  - Modern released toolchain (AGP `9.0.0`, Gradle `9.4.1`, Kotlin `2.3.20`, Compose BOM `2026.03.01`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).
  - Full working JSON layout subsystem (`MultiTextKeyData` for Devanagari conjuncts like क्ष/त्र/ज्ञ, `CaseSelector` for Shift layers, `PopupMappingComponent` for long-press variants, `charactersMod`, and `Composer`/`WithRules` for rule-based Devanagari composition).
  - Includes `PR #3174` windowing (`ImeWindowController`, `ImeFormFactor`, floating/one-handed/resize), CLDR v48 emoji, Snygg v2 themes, Room clipboard, and `NlpManager` + `DictionaryManager` integration hooks.
- **Cons**:
  - Requires deliberate cherry-picking for post-`2a44855c` bug fixes on `upstream/main`.
  - Will eventually require a planned evaluation/migration decision once upstream stabilizes `k3lp`.

---

## Decision

We select commit **`2a44855c7fcce943a2d3b2092fe45808037ad258`** (2026-07-01, post-`v0.6.0-alpha02`) as the foundational upstream baseline for Akshar.

Operational rules accompanying this decision:
1. Preserve the full upstream Git commit history in the Akshar repository (`upstream` remote tracking `https://github.com/florisboard/florisboard.git`).
2. Maintain a curated cherry-pick workflow for high-value bug/security/editor fixes from `upstream/main` (starting with `#3303`, `#3375`, `#3378`, and `#3384`), as detailed in [UPSTREAM.md](../UPSTREAM.md).
3. Keep Nepali linguistic logic decoupled inside Akshar's own modules (`:core:nepali-linguistics`, see [ADR-0002](./0002-shared-cross-platform-linguistic-core.md)) so any future migration to a stabilized upstream `k3lp` layout engine affects only thin Android adapter code rather than core Nepali linguistics.
4. Re-evaluate `k3lp` migration only after upstream meets the objective readiness criteria defined in [UPSTREAM.md](../UPSTREAM.md).

---

## Consequences & Mitigations

### Positive
- Immediate, reproducible builds with zero snapshot dependencies on stable Android SDK 36.
- Every Android IME capability required for Nepali v1 (multi-codepoint conjunct keys, Shift layers, long-press popups, composers, subtypes, floating/one-handed/tablet windowing, Snygg themes, NLP hooks) is intact and verified.
- Clean separation between upstream fixes and Akshar feature work.

### Negative & Mitigations
- **Divergence from `upstream/main` over time**: Mitigated by retaining the internal `dev.patrickgold.florisboard` Kotlin package namespace initially ([ADR-0003](./0003-branding-and-coexistence.md)), keeping Akshar logic in dedicated modules, and tracking cherry-picks in [UPSTREAM.md](../UPSTREAM.md).
- **Conflict risk when cherry-picking late `upstream/main` commits**: Commits like `#3384` touch `EditorInstance` alongside `k3lp`-era changes. Mitigated by manual patch adaptation, Kotest unit tests, and WebView/Compose editor regression tests rather than blind merges.
- **Upstream contribution policy**: Upstream FlorisBoard enforces a strict human-only [AI_POLICY.md](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) forbidding AI-generated code, PRs, docs, or issues. Any patch contributed back upstream to `florisboard/florisboard` MUST be authored purely by a human in strict compliance with upstream's policy.
