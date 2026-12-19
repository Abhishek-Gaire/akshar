# Upstream Provenance, Baseline Selection & Sync Guide

**Akshar (अक्षर)** — *"Your language. Your keyboard. Your privacy."* — is an independent, free, open-source, advertisement-free, privacy-first Nepali-first keyboard derived from [FlorisBoard](https://florisboard.org) under the [Apache License 2.0](../LICENSE).

- **Akshar Repository**: `https://github.com/Rajsitaula/akshar`
- **Upstream Project**: [FlorisBoard](https://florisboard.org) (`https://github.com/florisboard/florisboard.git`)
- **Related ADRs**: [ADR-0001 (Upstream Base Selection)](./adr/0001-upstream-base-selection.md), [ADR-0003 (Branding & Coexistence)](./adr/0003-branding-and-coexistence.md)

---

## 1. Selected Upstream Baseline (Verified)

Akshar is anchored on upstream FlorisBoard commit **`2a44855c7fcce943a2d3b2092fe45808037ad258`** (post-`v0.6.0-alpha02`), preserving full upstream Git history.

| Attribute | Verified Value | Source |
| :--- | :--- | :--- |
| **Commit Hash** | `2a44855c7fcce943a2d3b2092fe45808037ad258` | `git rev-parse HEAD` |
| **Commit Date** | `2026-07-01` | Upstream Git log |
| **Commit Subject** | `Rename and Refine Bengali Layout for Better Accuracy and Clarity (#2762)` | Upstream Git log |
| **Immediate Next Upstream Commit** | `860bb4c27082a1771ff618be3700149650580dca` (`2026-07-02`, `Impl base skeleton code for k3lp integration`) | `upstream/main` history |
| **Snapshot Dependencies** | **Zero (`0`) `-SNAPSHOT` artifacts** | [gradle/libs.versions.toml](../gradle/libs.versions.toml) |
| **Android SDK Levels** | `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` | [gradle.properties](../gradle.properties) |
| **Build Toolchain** | AGP `9.0.0`, Gradle `9.4.1`, Kotlin `2.3.20`, KSP `2.3.5`, JDK `17` | [gradle/libs.versions.toml](../gradle/libs.versions.toml), [gradle/tools.versions.toml](../gradle/tools.versions.toml) |
| **Native Toolchain** | NDK `29.0.14206865`, CMake `4.1.2`, Rust `1.93.0` (`rustup 1.28.2`) | [gradle/tools.versions.toml](../gradle/tools.versions.toml) |
| **Key Libraries** | Compose BOM `2026.03.01`, `jetpref = 0.3.0`, Room `2.8.4`, Coil `3.4.0`, `material-kolor = 4.1.1`, AboutLibraries `14.0.1`, Kotest `6.1.11`, `androidx.emoji2 = 1.6.0`, `androidx.window = 1.5.1` | [gradle/libs.versions.toml](../gradle/libs.versions.toml) |
| **Emoji Dataset** | CLDR v48 (`app/src/main/assets/ime/media/emoji/root.txt`) | Repository asset header |

### Why `2a44855c` Over `upstream/main` (`d92cf488`) and `v0.5.2` (`2e820602`)

See [ADR-0001](./adr/0001-upstream-base-selection.md) for the complete architectural rationale. In summary:

| Candidate | Commit & Date | Verdict | Key Verified Reason |
| :--- | :--- | :--- | :--- |
| **`2a44855c` (Pre-`k3lp` Tip)** | `2a44855c` (2026-07-01) | **Selected** | Final commit before `k3lp` rewrite; zero `-SNAPSHOT` dependencies; retains working JSON layouts (`MultiTextKeyData`, `CaseSelector`, `PopupMappingComponent`, `charactersMod`, `Composer`/`WithRules`), `SubtypeEditorScreen`, `SwipeGesture`, `ImeWindowController` (`PR #3174` floating/one-handed/resize/tablet), Room clipboard, CLDR v48 emoji, Snygg v2 themes, and `NlpManager` + `DictionaryManager` hooks. |
| **`upstream/main`** | `d92cf488` (2026-12-13) | Rejected for initial base | Mid-rewrite on `k3lp` (Unicode CLDR Keyboard3 alpha); hardcoded to a single German `qwertz.xml`; subtype switching, `SubtypeEditorScreen`, legacy JSON layouts, swipe gestures, composers, and NLP hooks disconnected/commented out; depends on `org.k3lp:k3lp-core:1fc45d5-SNAPSHOT`, Material 3 `1.5.0-alpha29`, and Android SDK 37 preview. |
| **`v0.5.2`** | `2e820602` (2025-11-28) | Rejected | Depends on expiring Maven snapshot `dev.patrickgold.jetpref:...:20251119T222500Z-SNAPSHOT`; lacks `PR #3174` (`ImeWindowController`, floating keyboard, interactive resize, `ImeFormFactor`); older LiveData patterns instead of Kotlin Flow. |

---

## 2. Git Remote & Sync Topology

Akshar preserves the entire upstream commit graph rather than importing a squashed tarball. This guarantees transparent licensing provenance, clean `git blame`, and direct `git cherry-pick -x` tracking.

```mermaid
flowchart LR
    U1["upstream: v0.5.2 (2e820602)"] --> U2["upstream: PR #3174 Window Modes (a9d6aaff)"]
    U2 --> Base["Akshar Base: 2a44855c (2026-07-01)"]
    Base --> K3LP["upstream/main: k3lp Rewrite (860bb4c2..d92cf488)"]
    Base --> AksharMain["Akshar main: Branding, Nepali Layouts, :core:nepali-linguistics"]
    K3LP -. "Selective Cherry-Picks (#3303, #3375, #3378, #3384)" .-> AksharMain
    K3LP -. "Future Evaluation Gate (Once k3lp Stabilizes)" .-> Eval["Future k3lp Migration Decision"]
```

### Standard Remote Configuration

```bash
# Verify configured remotes
git remote -v
# Expected:
# origin    https://github.com/Rajsitaula/akshar.git (fetch/push)
# upstream  https://github.com/florisboard/florisboard.git (fetch/push)

# Fetch upstream updates without modifying local branches
git fetch upstream --tags
```

**Hard Sync Rules**:
1. **Never blindly `git merge upstream/main`** while upstream's `k3lp` rewrite remains incomplete or depends on `-SNAPSHOT` / preview SDK artifacts.
2. **Never force-push or rewrite** commits inherited from `2a44855c` and earlier.
3. Always use `git cherry-pick -x <commit-sha>` (or record the source commit SHA explicitly in the commit message when manual adaptation is required) so every backported fix remains traceable.

---

## 3. Curated Upstream Cherry-Pick Ledger

The following post-`2a44855c` upstream commits on `upstream/main` have been audited directly in `git log 2a44855c..upstream/main` and identified as priority cherry-pick candidates or explicit exclusions.

### Priority Cherry-Pick Candidates (Verified in `upstream/main`)

| Upstream PR / Commit | Commit Date / Summary | Priority | Status in Akshar | Integration Notes |
| :--- | :--- | :--- | :--- | :--- |
| `#3303` (`bac346e8`) | `Fix crash in clipboard view caused by to long text (#3303)` | **High** | Queued | Stability fix for clipboard UI crash on large text payloads; low conflict risk. |
| `#3375` (`84e37b18`) | `Added option to show sensitive clipboard items (#3375)` | **High** | Queued | Improves explicit user control over Android 13+ `EXTRA_IS_SENSITIVE` clipboard entries; audit privacy defaults before enabling. |
| `#3378` (`5e84280e`) | `Use coil to display clipboard media items (#3378)` | **Medium** | Queued | Replaces manual clipboard image decoding with Coil (`3.4.0`, already present in `2a44855c`). Verify memory footprint on low-RAM devices. |
| `#3384` (`d92cf488`, commits `de8c5701`..`05e99a22`) | Multiline web editor state quirks, forward delete in web fields, reworked `replaceText()`, backspace low-context re-query, batch edit exception safety | **High** | Queued (Manual Adaptation) | Touches `EditorInstance` / `AbstractEditorInstance` after `k3lp`-era edits; adapt carefully and back with Kotest + WebView regression tests. |
| `#3357` (`e50fb531`) | `Add share selected text button in QuickAction (#3357)` | **Low** | Evaluate | Optional quick-action convenience; ensure it integrates cleanly with Akshar's progressive-disclosure toolbar. |

### Explicitly Excluded from Cherry-Picking (Until `k3lp` Gate Passes)

| Upstream Scope | Representative Commits | Reason Excluded |
| :--- | :--- | :--- |
| `k3lp` Keyboard3 rewrite | `860bb4c2` and subsequent `k3lp` integration commits | Replaces working JSON layouts with experimental `org.k3lp:k3lp-core:1fc45d5-SNAPSHOT` and disconnects subtypes/composers/NLP. |
| Material 3 `1.5.0-alpha29` / M3 Expressive churn | `#3358` (`50114247`) and related `SetupScreen`/Theme Editor alpha migrations | Introduces pre-release Material 3 alpha dependencies and conflicts with Akshar's planned original UI/UX design ([UI_UX_DESIGN.md](./UI_UX_DESIGN.md)). |
| Preview SDK 37 bump | Post-`2a44855c` `gradle.properties` changes | Unreleased preview SDKs break reproducible FOSS builds and F-Droid tooling. |

### Cherry-Pick Execution Checklist

1. Create a short-lived branch: `git checkout -b upstream/pick-<pr-number>`.
2. Inspect the full diff first: `git show <sha> --stat` and `git show <sha>`.
3. Verify the commit introduces **zero** `-SNAPSHOT` dependencies, **zero** `k3lp` references, and **zero** `INTERNET` permissions.
4. Apply with `git cherry-pick -x <sha>` (or manually port the fix and include `Ported from upstream/florisboard@<sha>` in the commit trailer).
5. Run unit tests (`./gradlew test`) and verify affected flows on device/emulator (especially clipboard or WebView editors).
6. Update the Status column in the ledger table above in the same pull request.

---

## 4. Future `k3lp` (Unicode CLDR Keyboard3) Migration Evaluation Gate

Upstream FlorisBoard is investing in `k3lp` (Unicode CLDR Keyboard3 XML layouts). Akshar will **not** adopt `k3lp` prematurely, but we keep our architecture decoupled ([ADR-0002](./adr/0002-shared-cross-platform-linguistic-core.md)) so migration remains feasible later.

Akshar will formally re-evaluate migrating its Android layout layer to `k3lp` **only when ALL of the following objective criteria are met**:

1. **Zero Snapshot / Alpha Dependencies**: `k3lp-core` is published as a stable Maven release (no `-SNAPSHOT`), and upstream builds on released Android SDK + stable Compose/Material 3 artifacts.
2. **Full Subtype & Multi-Language Parity**: Multi-subtype switching, `SubtypeEditorScreen`, and bilingual Nepali + English seamless switching are fully functional.
3. **Full Indic / Devanagari Expressiveness**: Native support for multi-codepoint keys (conjuncts like `क्ष`, `त्र`, `ज्ञ`), Shift/Alt layers, rich long-press popups, and rule-based or programmatic Devanagari composition (`Composer` parity).
4. **NLP, Gesture & Extension Parity**: `NlpManager` suggestions, spellcheck hooks, swipe/glide gestures, and Snygg v2 theming are reconnected and production-tested.
5. **Measured Regression Zero**: Akshar's full Nepali typing test suite (Bakaman, Romanized, Direct Alphabet, conjunct composition, backspace semantics) passes with zero regressions.

---

## 5. Attribution & Upstream Contribution Policy

### Apache License 2.0 Obligations
- Preserve [LICENSE](../LICENSE) unmodified at the repository root.
- Preserve all upstream copyright notices in derived files; append Akshar notices when making substantive additions rather than replacing upstream headers.
- Credit FlorisBoard (`https://florisboard.org`) transparently in the companion app's About screen and public documentation, clarifying that Akshar is an independent derivative project and is not endorsed by or affiliated with the FlorisBoard maintainers.

### Independent AI Contribution Policy

Akshar is an independent Apache-2.0-licensed derivative and maintains its own transparent **[Akshar AI Policy](../AI_POLICY.md)** (*"Built with AI. Maintained by humans. Open to everyone."*). Within Akshar (`https://github.com/Rajsitaula/akshar`), both human-written and responsibly reviewed AI-assisted contributions are welcome subject to human accountability, automated testing, security/privacy checks, and license verification. Akshar continues building on FlorisBoard's Apache-2.0 foundation without changing upstream base solely due to differing contributor policies.

> [!CAUTION]
> **CRITICAL UPSTREAM BOUNDARY — FLORISBOARD'S INDEPENDENT HUMAN-ONLY `AI_POLICY.md`**
>
> Upstream FlorisBoard enforces its own independent, strict human-only [AI Policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) (preserved for transparency in this repository's Git history at commit `2a44855c` via `git show 2a44855c:AI_POLICY.md`) prohibiting AI-generated code, commits, pull requests, documentation, code comments, and GitHub issues on `florisboard/florisboard`.
>
> If an Akshar maintainer or contributor wishes to upstream a bug fix, layout improvement, or security patch back to `https://github.com/florisboard/florisboard`:
> - **Never submit AI-generated code, commits, pull requests, or issue comments upstream to `florisboard/florisboard`.**
> - Every line of code, every commit message, every PR description, and every issue comment submitted upstream **MUST be written purely by a human** with zero AI code or text generation.
> - Follow all terms of upstream's [AI_POLICY.md](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) and [CODE_OF_CONDUCT.md](https://github.com/florisboard/florisboard/blob/main/CODE_OF_CONDUCT.md) without exception.
