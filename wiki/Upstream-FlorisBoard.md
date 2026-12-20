# Upstream FlorisBoard & Provenance

**Akshar (अक्षर)** is an independent, free, open-source Nepali language technology ecosystem whose Android IME shell is derived from **[FlorisBoard](https://github.com/florisboard/florisboard)** ([florisboard.org](https://florisboard.org)) under the **Apache License 2.0**.

> *Akshar is independently developed and maintained and is not affiliated with, sponsored by, or endorsed by the FlorisBoard project or its maintainers.*

Canonical documentation: [`docs/UPSTREAM.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/UPSTREAM.md) and [ADR-0001](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0001-upstream-base-selection.md).

---

## Selected Upstream Baseline (`2a44855c`)

Akshar is anchored on upstream FlorisBoard commit **`2a44855c7fcce943a2d3b2092fe45808037ad258`** (`2026-07-01`, post-`v0.6.0-alpha02`, subject: *Rename and Refine Bengali Layout for Better Accuracy and Clarity (#2762)*) with **full upstream Git history preserved**.

### Why `2a44855c` Was Chosen Over `upstream/main` and `v0.5.2`

| Candidate | Commit | Decision | Key Technical Reason |
| :--- | :--- | :--- | :--- |
| **`2a44855c` (Pre-`k3lp` Tip)** | `2a44855c` (`2026-07-01`) | **Selected** | Final commit before upstream's experimental `k3lp` rewrite; **zero `-SNAPSHOT` dependencies**; retains working JSON layouts (`MultiTextKeyData`, `CaseSelector`, `PopupMappingComponent`, `Composer`), `SubtypeEditorScreen`, `ImeWindowController` (floating/one-handed/resize/tablet), Room clipboard, CLDR v48 emoji, Snygg v2 themes, and `NlpManager` hooks. |
| **`upstream/main` (`k3lp` era)** | `d92cf488` (`2026-12-13`) | Not selected | Mid-rewrite on `org.k3lp:k3lp-core:1fc45d5-SNAPSHOT`, Material 3 alpha, and Android SDK 37 preview; legacy JSON layouts, subtypes, composers, and NLP hooks disconnected. |
| **`v0.5.2`** | `2e820602` (`2025-11-28`) | Not selected | Depended on expiring `jetpref` Maven snapshot and lacked `PR #3174` windowing (`ImeWindowController`, floating/resizable keyboard). |

---

## Git History, Contributors & Attribution Transparency

Akshar deliberately preserved FlorisBoard's full Git commit graph instead of importing a squashed snapshot so `git blame`, authorship, and Apache-2.0 provenance stay 100% auditable.

- **GitHub Contributor Count Clarification:** Because FlorisBoard's original Git history is preserved, **historical FlorisBoard contributors appear in GitHub's contributor count alongside Akshar's own contributors.** We gratefully acknowledge their foundational work (`Copyright 2020–2026 The FlorisBoard Contributors`, led by Patrick Goldinger `@patrickgold`), while emphasizing that their presence in commit history **does not imply they actively maintain, sponsor, or endorse Akshar.**
- **Apache-2.0 Compliance:** Root [`LICENSE`](https://github.com/Rajsitaula/akshar/blob/main/LICENSE) is kept unmodified; [`NOTICE`](https://github.com/Rajsitaula/akshar/blob/main/NOTICE) credits FlorisBoard and AOSP/CLDR; every modified upstream file retains original headers verbatim with `Modified 2026 by The Akshar Contributors` directly beneath; branding, package ID (`org.projectakshar.keyboard`), and deep links (`ui://akshar/`) are completely separated from FlorisBoard trademarks.

---

## Independent AI Policies & Strict Upstream Boundary

Akshar operates under its own transparent **[AI-Assisted Development Policy](AI-Assisted-Development)**:

> **Built with AI. Maintained by humans. Open to everyone.**

Upstream **FlorisBoard maintains its own independent, strict human-only AI policy** ([`florisboard/florisboard/blob/main/AI_POLICY.md`](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md), historical snapshot preserved at `git show 2a44855c:AI_POLICY.md`) prohibiting AI-generated code, commits, PRs, docs, and issues on `florisboard/florisboard`.

Akshar respects FlorisBoard's upstream governance completely:
- **Never submit AI-generated code, commits, pull requests, or issue comments upstream to `florisboard/florisboard`.**
- Any general bug fix contributed back upstream to FlorisBoard must be authored purely by a human in strict compliance with FlorisBoard's upstream `AI_POLICY.md` and `CODE_OF_CONDUCT.md`.

---

## Sync Topology & Selective Cherry-Pick Strategy

```mermaid
flowchart LR
    U1["upstream: v0.5.2 (2e820602)"] --> U2["upstream: PR #3174 Window Modes"]
    U2 --> Base["Akshar Base: 2a44855c (2026-07-01)"]
    Base --> K3LP["upstream/main: k3lp Rewrite"]
    Base --> AksharMain["Akshar main: Nepali Layouts, :core:nepali-linguistics, Ecosystem"]
    K3LP -. "Selective Cherry-Picks (e.g. #3303, #3375, #3378, #3384)" .-> AksharMain
    K3LP -. "Future Evaluation Gate (Once k3lp Stabilizes)" .-> Eval["Future k3lp Migration Review"]
```

- **Hard sync rules:** Never blindly `git merge upstream/main` while `k3lp` uses `-SNAPSHOT` or preview SDKs; never rewrite commits inherited from `2a44855c`; track selective backports with `git cherry-pick -x <sha>` (or `Ported from upstream/florisboard@<sha>`).
- **Curated cherry-pick ledger** (tracked in [`docs/UPSTREAM.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/UPSTREAM.md)): audited post-`2a44855c` candidates include clipboard long-text crash fix (`#3303`), sensitive clipboard display control (`#3375`), Coil clipboard image display (`#3378`), and WebView/multiline `EditorInstance` hardening (`#3384`), while explicitly excluding `k3lp` snapshot churn, Material 3 alpha churn, and preview SDK 37 bumps until all five objective `k3lp` readiness criteria are satisfied.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Licensing](Licensing) · [AI-Assisted Development](AI-Assisted-Development) · [Architecture](Architecture) · [Governance](Governance)
- **Repository:** [`docs/UPSTREAM.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/UPSTREAM.md) · [`docs/adr/0001-upstream-base-selection.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0001-upstream-base-selection.md) · [`NOTICE`](https://github.com/Rajsitaula/akshar/blob/main/NOTICE) · [`AUTHORS.md`](https://github.com/Rajsitaula/akshar/blob/main/AUTHORS.md)
