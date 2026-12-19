# Project Management & Operations Guide - Akshar (अक्षर)

**Tagline:** *Your language. Your keyboard. Your privacy.*  
**Repository:** [`Rajsitaula/akshar`](https://github.com/Rajsitaula/akshar)  
**Central GitHub Project:** [`Akshar - Development & Ecosystem`](https://github.com/users/Rajsitaula/projects/1) (`PUBLIC`)  
**Declarative Source of Truth:** [`scripts/project/config.json`](../scripts/project/config.json)

This guide defines how Akshar plans, tracks, verifies, and automates development across all 12 ecosystem workstreams - **Android Keyboard**, **iOS Keyboard**, **Akshar Engine**, **Akshar Corpus**, **Akshar Lab**, **Akshar Benchmark**, **Akshar SDK**, **Website**, **Infrastructure**, **Security & Privacy**, **Documentation**, and **Community & Governance**.

> [!IMPORTANT]
> **Engineering Honesty Principle:** Project metrics must reflect verified reality. Opening a pull request never marks an issue `Done`, closing an issue as `not_planned` moves it to `Deferred` (never `Done`), unverified community reports are never auto-classified as confirmed `bug`s, and `Done` always requires concrete completion evidence (merged PR, commit, test artifact, or release verification).

---

## 1. Central GitHub Project Structure

- **Project Name:** [`Akshar - Development & Ecosystem`](https://github.com/users/Rajsitaula/projects/1)
- **Description:** *Central development dashboard for Akshar, an open-source Nepali keyboard and language technology ecosystem. Tracking Android, iOS, offline language intelligence, linguistic datasets, community contributions, benchmarks, SDKs and infrastructure.*
- **Visibility:** `PUBLIC` (transparent to contributors, testers, Nepali linguists, and F-Droid/security reviewers)
- **Owner & Repository Link:** User account `Rajsitaula`, linked directly to `Rajsitaula/akshar`

All repository labels, milestones, curated Epics/Sub-Issues, and Project v2 field schemas are declaratively defined in [`scripts/project/config.json`](../scripts/project/config.json) and synchronized idempotently via pure Python 3 stdlib scripts under `scripts/project/`.

---

## 2. Status Workflow (8 States)

| Status | Color | Meaning | Allowed Entry Conditions |
| :--- | :---: | :--- | :--- |
| **Backlog** | `GRAY` | Scoped work awaiting prioritization or milestone scheduling. | Newly opened issue or future-milestone task. |
| **Ready** | `BLUE` | Acceptance criteria complete, dependencies satisfied, claimable immediately. | Triaged and ready for a contributor or AI agent; reopened issues without blockers. |
| **In Progress** | `YELLOW` | Actively being implemented, drafted, or investigated. | Assigned contributor/agent begins work or opens a Draft PR linking the issue. |
| **Review** | `PURPLE` | Awaiting code, security/privacy, or human linguistic review. | Ready-for-review PR opened, or issue closed as `completed` without evidence (flagged `needs-evidence`). |
| **Testing** | `ORANGE` | Implementation merged/packaged and undergoing CI benchmark or physical-device QA. | Merged PR where physical-device QA, TalkBack/VoiceOver, or release verification remains open. |
| **Blocked** | `RED` | Cannot proceed due to an unresolved dependency, hardware need, or owner decision. | Issue carries the `blocked` label. |
| **Done** | `GREEN` | Completed with verified acceptance criteria, passing CI, and documented evidence. | Closed with `state_reason == "completed"` **and** verifiable completion evidence. |
| **Deferred** | `PINK` | Intentionally postponed or closed as `not_planned` / `duplicate`. | Closed with `state_reason == "not_planned"` or `"duplicate"`, or manually deferred. Never counted as `Done`. |

### Anti-Inflation Rules (Enforced by Automation)

1. **A PR is not `Done`:** Linking a draft PR moves an open issue to `In Progress`; marking it ready for review moves it to `Review`; merging a PR without closing the issue moves it to `Testing`.
2. **`not_planned` is never `Done`:** Closing an issue as `not_planned` or `duplicate` transitions it to `Deferred`.
3. **Evidence-gated `Done`:** When an issue closes with `state_reason == "completed"`, `sync_project_v2.py` inspects the issue body, comments, and timeline for a merged PR, commit SHA/URL, release link, or CI run URL. If none is found, the issue is moved to `Review` and tagged `needs-evidence` for maintainer follow-up.
4. **Community reports are never auto-labeled `bug`:** Newly opened external issues without `epic` or `area:*` labels automatically receive `needs-triage` only.

---

## 3. Custom Project Fields

### 3.1 Workstream (12 Options - Deterministic Label Mapping)

Every item in the Project maps deterministically to exactly one `Workstream` based on the ordered priority table in `scripts/project/config.json` (`label_to_workstream`). Best practice is to assign **exactly one `area:*` label** per issue.

| Priority | Label | Resolved Workstream | Scope |
| :---: | :--- | :--- | :--- |
| 1 | `area:security` | **Security & Privacy** | Threat modeling, privacy audits, Strict Offline invariants, SBOM |
| 2 | `area:engine` | **Akshar Engine** | Shared KMP `:core:nepali-linguistics` transliteration, prediction, autocorrection |
| 3 | `area:android` | **Android Keyboard** | Android IME app, layouts, themes, utilities, expressive features, Android QA |
| 4 | `area:ios` | **iOS Keyboard** | Native SwiftUI app, `UIInputViewController`, App Groups, Jetsam profiling |
| 5 | `area:corpus` | **Akshar Corpus** | Open Nepali datasets, schemas, ingestion CLI, four-tier provenance |
| 6 | `area:lab` | **Akshar Lab** | Community linguistic contribution, review cohorts, moderation workflow |
| 7 | `area:benchmark` | **Akshar Benchmark** | Human-verified ground truth, CI runner, Gboard comparative protocol |
| 8 | `area:sdk` | **Akshar SDK** | Kotlin/JVM/Android/XCFramework libraries, SemVer 1.0 API, integration tests |
| 9 | `area:website` | **Website** | Bilingual SvelteKit website, `/playground`, PostgreSQL, deployment |
| 10 | `area:infra` | **Infrastructure** | CI/CD, release signing, dependency scanning, project automation, runbooks |
| 11 | `area:docs` | **Documentation** | Architecture specs, contributor guides, ADRs, GitHub Wiki publishing |
| 12 | `area:community` | **Community & Governance** | Issue triage, onboarding, templates, licensing governance, release comms |
| *Fallback* | `security`, `privacy` | **Security & Privacy** | Applied only when no explicit `area:*` label is present |
| *Fallback* | `documentation` | **Documentation** | Applied only when no explicit `area:*` label is present |
| *Fallback* | `transliteration`, `prediction`, `autocorrection`, `nepali-language` | **Akshar Engine** | Fallback for untriaged linguistic template issues |
| *Fallback* | `dictionary` | **Akshar Corpus** | Fallback for untriaged dictionary issues |
| *Fallback* | `bakaman`, `accessibility` | **Android Keyboard** | Fallback for untriaged layout/accessibility issues |

### 3.2 Priority (4 Options)

| Value | Meaning |
| :--- | :--- |
| **P0 - Critical** | Release blocker, security/privacy vulnerability, crash, or data-loss defect requiring immediate action. |
| **P1 - High** | Core milestone deliverable or major Nepali typing accuracy/UX gap required for the target release. |
| **P2 - Medium** | Planned enhancement, verification suite, or ecosystem capability on the active roadmap. |
| **P3 - Low** | Ergonomic polish, minor extra, or exploratory follow-up. |

### 3.3 Effort (5 Options)

| Value | Typical Scope |
| :--- | :--- |
| **XS - Trivial** | Under 2 hours; isolated config, copy, or single-file fix. |
| **S - Small** | Half a day to 1 day; focused unit-tested change in one module. |
| **M - Medium** | 2–4 days; multi-file feature, QA matrix, or pipeline extension. |
| **L - Large** | 1–2 weeks; cross-module feature, dataset curation, or platform subsystem. |
| **XL - Complex** | Multi-week epic or cross-platform milestone initiative. |

### 3.4 Verification (6 Evidence Categories - Not Strictly Linear)

> [!NOTE]
> **Orthogonal Evidence Categories:** The `Verification` options below represent **distinct types of verification evidence**, NOT a strictly linear checklist that every issue must climb sequentially. For example, a pure corpus/linguistic issue requires `Human Linguistic Review` (not `Physical Device Verified`), a CI infrastructure script requires `Automated Tests Passed`, and a Bakaman layout change may require both `Automated Tests Passed` and `Physical Device Verified` + `Human Linguistic Review` recorded in the issue's completion evidence before reaching `Release Verified`.

| Value | Evidence Meaning |
| :--- | :--- |
| **Not Verified** | No verification evidence recorded yet. |
| **Implementation Verified** | Code, schema, or documentation implemented and peer-reviewed against requirements. |
| **Automated Tests Passed** | Unit, integration, manifest privacy, or CI benchmark checks executed and passing. |
| **Physical Device Verified** | Manually validated on real Android or iOS hardware across target OEMs and messaging apps. |
| **Human Linguistic Review** | Reviewed and approved by fluent Nepali speakers, typists, or linguists for script and language accuracy. |
| **Release Verified** | Confirmed in a signed/packaged release artifact and validated against Akshar release quality gates. |

### 3.5 Risk (4 Options) & Roadmap Dates

- **Risk:** `Low` | `Medium` | `High` | `Critical` (evaluates privacy exposure, keystroke handling, Jetsam/RAM impact, compatibility, and license compliance).
- **Start Date (`DATE`)** & **Target Date (`DATE`)**: Used optionally on the **Release Roadmap** view only when scheduling is explicitly committed - never fabricated arbitrarily.

---

## 4. GitHub Project Views (13 Views)

> [!NOTE]
> **GitHub Projects v2 Views API Limitation:** GitHub's public Projects v2 GraphQL API does not currently expose a `createProjectV2View` mutation. `sync_project_v2.py` automatically creates/configures the Project, description, public visibility, repository link, Status options, custom fields, and item enrollment, and prints this exact table to `$GITHUB_STEP_SUMMARY`. Configure these 13 views once in the GitHub Project UI using the exact layouts and filter queries below:

| # | View Name | Layout | Copy-Paste GitHub Projects Filter Query | Group By | Purpose |
| :---: | :--- | :---: | :--- | :--- | :--- |
| 1 | **Overview** | `TABLE` | `is:open` | `Workstream` | Master open backlog ordered by Priority. |
| 2 | **Development Board** | `BOARD` | `is:open` | `Status` | Primary Kanban board across all 8 Status stages. |
| 3 | **Release Roadmap** | `ROADMAP` | `is:open -status:Deferred` | `Milestone` | Milestone timeline using `Start Date` / `Target Date`. |
| 4 | **Language Intelligence** | `TABLE` | `workstream:"Akshar Engine"` | `Milestone` | Romanized transliteration, contextual n-grams, and morphology. |
| 5 | **Android Development** | `BOARD` | `workstream:"Android Keyboard"` | `Status` | Android IME UX, expressive features, TalkBack, and OEM QA. |
| 6 | **iOS Development** | `BOARD` | `workstream:"iOS Keyboard"` | `Status` | Native Swift keyboard extension, App Groups, and Jetsam budget. |
| 7 | **Corpus & Language Lab** | `TABLE` | `workstream:"Akshar Corpus","Akshar Lab"` | `Workstream` | Four-tier Nepali datasets and community linguistic review. |
| 8 | **Benchmark & Quality** | `TABLE` | `workstream:"Akshar Benchmark"` | `Verification` | Ground-truth benchmark expansion, CI runner, Gboard protocol. |
| 9 | **Website & Infrastructure** | `TABLE` | `workstream:"Website","Infrastructure"` | `Workstream` | Website deployment, release signing, CI/CD, security scanning. |
| 10 | **Security & Privacy** | `TABLE` | `label:area:security,privacy,security,strict-offline,licensing` | `Risk` | Cross-cutting privacy, Strict Offline invariants, SBOM, audits. |
| 11 | **Community Contributions** | `TABLE` | `label:"good first issue","help wanted","community-submission","linguistic-review-needed"` | `Status` | Welcoming queue for external contributors and Nepali linguists. |
| 12 | **Blocked Work** | `TABLE` | `status:Blocked` | `Workstream` | Active blockers requiring owner decisions or external unblocking. |
| 13 | **Release Readiness** | `TABLE` | `is:open label:release-blocker` | `Milestone` | Release-gating checklist per milestone. |

---

## 5. Standardized Labels Taxonomy (49 Labels)

All 10 pre-existing GitHub default labels (`accessibility`, `bug`, `documentation`, `duplicate`, `enhancement`, `good first issue`, `help wanted`, `invalid`, `question`, `wontfix`) are preserved and integrated cleanly into six categories (`bootstrap_repo.py` never deletes existing repository labels):

1. **Workstream (`12`):** `area:android`, `area:ios`, `area:engine`, `area:corpus`, `area:lab`, `area:benchmark`, `area:sdk`, `area:website`, `area:infra`, `area:security`, `area:docs`, `area:community`
2. **Issue Type (`9`):** `epic`, `feature`, `enhancement`, `bug`, `research`, `qa-testing`, `performance`, `documentation`, `question`
3. **Linguistic & Nepali Typing (`8`):** `nepali-language`, `bakaman`, `transliteration`, `prediction`, `autocorrection`, `dictionary`, `devanagari-unicode`, `accessibility`
4. **Community & Contribution (`4`):** `good first issue`, `help wanted`, `community-submission`, `linguistic-review-needed`
5. **Workflow, Triage & Verification (`11`):** `needs-triage`, `blocked`, `release-blocker`, `device-testing-needed`, `needs-reproduction`, `needs-evidence`, `ai-assisted`, `upstream-florisboard`, `duplicate`, `invalid`, `wontfix`
6. **Security, Privacy & Licensing (`5`):** `privacy`, `security`, `strict-offline`, `licensing`, `corpus-governance`

---

## 6. Release Milestones (10 Milestones)

Milestones are strictly **quality- and gate-driven** with **no arbitrary fabricated due dates** (`due_on: null`), matching [`ROADMAP.md`](../ROADMAP.md):

1. **Milestone 1 - Android Alpha Foundation (v0.1.0):** `v0.1.0-alpha.1` published with direct Strict Offline & Full APKs; tracks remaining physical-device OEM/app compatibility verification.
2. **Milestone 2 - Language Intelligence & Dictionaries (v0.2.0):** Core 50k Nepali + 58k English dictionaries and personal dictionary bridge implemented; tracks weighted phonetic Romanized tuning (`chha/cha/xa`, `hunchha/hunxa`, `janchhu/janxu`), contextual bigrams/trigrams, Nepali morphology, and replacing provisional frequencies with human-verified Akshar Corpus datasets.
3. **Milestone 3 - Android Expressive & Keyboard Experience (v0.3.0):** Core Phase 3 privacy hardening, voice, handwriting, and Nepali utilities implemented; tracks English/Romanized gesture typing (non-interfering with Bakaman), CLDR v48 Nepali emoji search, original Nepali cultural stickers & offline Devanagari text-to-sticker, stylish English text with accessibility warnings, opt-in pluggable translation panel, candidate strip polish, TalkBack audit, and Bakaman hardware ergonomics.
4. **Milestone 4 - Community Ecosystem: Corpus, Lab & Website:** Corpus CLI and 21-route bilingual SvelteKit Website/Lab implemented & passing CI; tracks domain selection, approved hosting + PostgreSQL + Cloudflare Turnstile deployment, contributor templates, and first community Nepali linguistic review cohort.
5. **Milestone 5 - Akshar Benchmark & Comparative Quality:** 215 seed items and metrics/leakage tooling implemented; tracks JVM CI benchmark runner executing `:core:nepali-linguistics`, expansion toward 5,000 human-verified items, CI regression thresholds, and physical-device Gboard offline/online comparative protocol.
6. **Milestone 6 - Android Public Beta & Release Operations (v0.5.0):** Consistent release APK signing & upgrade testing, low-end device latency profiling (`<16.6 ms` keypress, `<30 ms` suggestion), Dependabot/`cargo-deny`/`npm audit` + backup/recovery runbook, and live Wiki/Project verification.
7. **Milestone 7 - Native iOS Alpha (v0.6.0):** Xcode workspace, native Swift `UIInputViewController` keyboard extension + SwiftUI companion app over `NepaliLinguisticsKit.xcframework`, App Group offline dictionary sharing, zero Full Access required, and Jetsam profiling (`<= 30–48 MB`).
8. **Milestone 8 - Native iOS Public Beta (v0.8.0):** Cross-platform Android/iOS parity via shared Akshar Corpus packages, VoiceOver accessibility audit, `PrivacyInfo.xcprivacy`, and TestFlight public beta.
9. **Milestone 9 - Akshar SDK v1.0 Distribution:** SemVer 1.0 API audit (`apiCheck`), Maven Central and `NepaliLinguisticsKit.xcframework` release artifacts, and standalone Kotlin/Swift integration tests.
10. **Milestone 10 - Akshar 1.0 Release:** Pre-1.0 security & keystroke-privacy audit, CycloneDX SBOM & license/FlorisBoard/dataset provenance audit, reproducible Strict Offline build metadata, and F-Droid + Google Play submission.

---

## 7. Issue Hierarchy & Standard 10-Section Issue Format

### Parent Epics & Linked Sub-Issues
- High-level initiatives are tracked as **Epics** (`epic` label, title prefixed `[Epic]`).
- Concrete deliverables are tracked as **Sub-Issues** referencing their parent Epic.
- `bootstrap_repo.py` links Sub-Issues to parent Epics using GitHub's native Sub-Issues REST API (`POST /repos/{owner}/{repo}/issues/{parent_number}/sub_issues`) and automatically falls back to an idempotent `## Sub-Issues` Markdown task checklist bounded by `<!-- akshar-sub-issues:start -->` / `<!-- akshar-sub-issues:end -->` if the native endpoint returns HTTP 403/404/422.
- Every declarative issue embeds `<!-- akshar-issue-key: <key> -->` so repeated bootstrap runs create **0 duplicates** and preserve human edits to existing issues.

### 10-Section Standard Issue Format

Every Epic and engineering Sub-Issue follows this 10-section structure:

```markdown
## 1. Objective
Clear, measurable statement of what this issue accomplishes.

## 2. Background & Context
Verified current state in the codebase and why this work matters now.

## 3. Scope
### Included
- Concrete deliverables in scope.
### Excluded
- Explicit non-goals preventing scope creep.

## 4. Technical Requirements
- Platform, latency, memory, offline, and architectural constraints.

## 5. Acceptance Criteria
- [ ] Objective, verifiable exit criteria.

## 6. Testing & Verification Requirements
- Automated unit/CI suites, benchmark runs, physical-device checks, or linguistic reviews required.

## 7. Dependencies
- Upstream issues, owner decisions, or external artifacts required.

## 8. Privacy, Security & Licensing Considerations
- Keystroke privacy, Strict Offline invariants, license provenance, and zero-PII safeguards.

## 9. Completion Evidence Required
- Exact evidence needed before closing as `Done` (PR/commit links, test logs, QA matrix, SBOM).

## 10. Project Metadata
Workstream, Priority, Effort, Verification, Risk, and Milestone table + `<!-- akshar-issue-key: <key> -->`.
```

---

## 8. Definition of Done

An issue may transition to **Done** only when **all applicable gates** are met:

1. **Acceptance Criteria Satisfied:** Every checkbox in Section 5 is fulfilled without placeholder UI or simulated metrics.
2. **Automated CI Green:** Required builds and unit tests (`:core:nepali-linguistics:jvmTest`, Android `offlineDebug` & `fullDebug` unit tests, manifest zero-`INTERNET`/zero-`RECORD_AUDIO` checks, Python/website CI where touched) pass cleanly.
3. **Privacy & Security Verified:** Zero keystroke logging, sensitive-field/incognito isolation preserved, zero leaked secrets or hardcoded paths.
4. **Licensing & Provenance Verified:** Apache-2.0 headers present on new code, FlorisBoard notices preserved, third-party/dataset attributions updated in `THIRD_PARTY_NOTICES.md` and `docs/DATA_SOURCES.md`.
5. **Appropriate Verification Evidence Recorded:** Physical-device QA (`Physical Device Verified`) and/or fluent Nepali reviewer sign-off (`Human Linguistic Review`) attached whenever the task touches IME UX, Bakaman layouts, transliteration rules, or corpus/benchmark data.
6. **Concrete Completion Evidence Linked:** Merged PR URL, commit SHA, CI run, or release artifact is referenced in the issue timeline or closing comment.

---

## 9. 12-Step AI-Agent Coordination Protocol

In strict compliance with [`AI_POLICY.md`](../AI_POLICY.md), AI coding agents contributing to Akshar follow this 12-step operational protocol:

1. **Select a Scoped `Ready` Issue:** Never invent duplicate issues for already-implemented features; inspect the codebase and open issues first.
2. **Confirm File Boundaries & Dependencies:** Verify no conflicting PR or active workstream owns the same files, and confirm prerequisite issues are complete.
3. **Verify Privacy & Policy Constraints:** Re-read `PRIVACY.md`, `AI_POLICY.md`, and `docs/THREAT_MODEL.md` before modifying keyboard input, clipboard, permissions, or dictionary code.
4. **Move Status to `In Progress`:** Claim the issue (or open a Draft PR referencing `Refs #<num>` / `Closes #<num>`) so `project-sync.yml` reflects active work.
5. **Use Synthetic/Public Inputs Only:** Never paste secrets, keystores, private messages, or unredacted user crash logs into prompts, tests, or issues.
6. **Respect Corpus & Benchmark Separation:** Never merge unreviewed generated vocabulary into verified dictionaries and never scrape proprietary keyboard outputs as ground truth.
7. **Implement Minimal, Auditable Diffs:** Add Apache-2.0 headers on new source files, follow repo conventions, and avoid placeholder UI or fabricated scores.
8. **Run Local Verification Suites:** Execute the relevant Gradle, Python `unittest`, JSON/schema, and manifest privacy checks locally before pushing.
9. **Open Ready-for-Review PR (`Review`):** Reference the issue number, disclose AI assistance transparently per `AI_POLICY.md` §5, and attach real command outputs and evidence.
10. **Human Review & Linguistic/Device Sign-Off:** Wait for maintainer code review-and fluent Nepali speaker or physical-device validation where required-without bypassing gates.
11. **Attach Concrete Completion Evidence on Merge/Close:** Ensure the closing commit/PR/test log is linked so `project-sync.yml` verifies evidence before setting `Done`.
12. **Respect Upstream FlorisBoard Boundaries:** Never submit AI-generated commits, PRs, or issues to `florisboard/florisboard`; keep all AI-assisted contributions strictly within `Rajsitaula/akshar`.

---

## 10. Automation Workflows & `PROJECT_TOKEN` Setup

### GitHub Actions Workflows

| Workflow | File | Triggers | Permissions | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Akshar Project Bootstrap** | [`.github/workflows/project-bootstrap.yml`](../.github/workflows/project-bootstrap.yml) | `workflow_dispatch` (`dry_run`), `push` to `main` touching `config.json` / `bootstrap_repo.py` | `issues: write`, `contents: read` | Validates config & unit tests, idempotently bootstraps all 49 labels, 10 milestones, and 38 curated issues using `GITHUB_TOKEN`, and runs Project v2 setup when `PROJECT_TOKEN` is configured. |
| **Akshar Project Sync** | [`.github/workflows/project-sync.yml`](../.github/workflows/project-sync.yml) | `issues` lifecycle, `pull_request` lifecycle, `workflow_dispatch` | `issues: write`, `pull-requests: read`, `contents: read` | Runs repo triage (`needs-triage`, `needs-evidence`) with `GITHUB_TOKEN` and syncs Project v2 `Status` and `Workstream` with `PROJECT_TOKEN`; guards against bot loops. |
| **Akshar Project Reconcile** | [`.github/workflows/project-reconcile.yml`](../.github/workflows/project-reconcile.yml) | Daily `03:00 UTC` (`cron: '0 3 * * *'`), `workflow_dispatch` | `issues: read`, `contents: read` | Read-only audit across all 8 anomaly classes; publishes Markdown summary to `$GITHUB_STEP_SUMMARY` and JSON report without mutating issues. |

### Minimum `PROJECT_TOKEN` Scope Instructions

GitHub's default `GITHUB_TOKEN` cannot access user-owned GitHub Projects v2 via GraphQL. Repository bootstrapping (labels, milestones, issues, sub-issues) and issue triage work immediately with `GITHUB_TOKEN`, while Project v2 automation activates cleanly once `PROJECT_TOKEN` is configured:

1. Open **GitHub Settings → Developer settings → Personal access tokens → Fine-grained tokens** (preferred over classic tokens) - or use a dedicated GitHub App owned by `Rajsitaula`.
2. **Resource owner:** `Rajsitaula`.
3. **Repository access:** *Only select repositories* → `Rajsitaula/akshar`.
4. **Minimum Permissions:**
   - **Account permissions → Projects:** `Read and write`
   - **Repository permissions → Issues:** `Read and write`
   - **Repository permissions → Metadata:** `Read-only` (required automatically)
   - Leave all other permissions (`Administration`, `Contents`, `Secrets`, `Workflows`, etc.) set to **No access**.
5. Set a reasonable expiration reminder (e.g. 90–180 days) and store the token in **Repository Settings → Secrets and variables → Actions → New repository secret** named `PROJECT_TOKEN`.
6. Trigger **Actions → Akshar Project Bootstrap → Run workflow** (`dry_run: false`) to create/link `"Akshar - Development & Ecosystem"` and enroll all issues automatically.

---

## 11. Daily Reconciliation, Maintenance & Failure Recovery

### The 8 Daily Reconciliation Checks (`reconcile_project.py`)

`project-reconcile.yml` runs non-destructively every day at `03:00 UTC` and checks:

1. **Issues Missing from Project** (when `PROJECT_TOKEN` is configured)
2. **Workstream Mismatches / Unmapped Open Issues** (comparing Project `Workstream` against deterministic `label_to_workstream`)
3. **Missing Milestones** on open `release-blocker` or `P0`/`P1` issues
4. **Inconsistent Statuses** (e.g., `not_planned` marked `Done`, open issue marked `Done`, `blocked` label out of sync with `Blocked`)
5. **Stale Blocked Issues** (unupdated for `> 14` days)
6. **Potential Duplicate Open Issues** (normalized title similarity `>= 0.78`)
7. **Closed `completed` Issues Lacking Completion Evidence** (no merged PR, commit SHA, or release link)
8. **Milestone & Documentation Drift** (comparing live/configured milestones against `ROADMAP.md` and `wiki/manifest.json`)

### Maintenance & Failure Recovery Procedures

- **Previewing Config Changes Locally:**
  ```bash
  python3 -m json.tool scripts/project/config.json > /dev/null
  python3 -B -m unittest -v scripts/project/test_project_automation.py
  python3 -B scripts/project/bootstrap_repo.py --dry-run
  python3 -B scripts/project/reconcile_project.py --offline
  ```
- **Recovering from Expired or Missing `PROJECT_TOKEN`:**
  - Workflows never crash repository triage when `PROJECT_TOKEN` is absent (`--allow-missing-token`).
  - Rotate the fine-grained token, update the `PROJECT_TOKEN` secret, and run **Akshar Project Bootstrap** (or **Akshar Project Sync** via `workflow_dispatch`) to re-enroll any missed issues and reconcile all Workstream/Status fields idempotently.
- **Recovering from API Rate Limits or Transient GitHub 5xx Errors:**
  - `github_client.py` automatically inspects `X-RateLimit-Remaining` and `Retry-After` and performs bounded exponential backoff.
  - Because `bootstrap_repo.py` and `sync_project_v2.py --mode setup-project` are 100% idempotent, safely re-running a failed workflow resumes cleanly with zero duplicates.
- **Resolving `needs-evidence` Flags:**
  - Add a closing comment linking the merged PR, commit URL, release tag, or QA report, remove the `needs-evidence` label, and move Project `Status` from `Review` to `Done` (or reopen and re-close).
- **Adding New Declarative Issues or Milestones:**
  - Append entries to `scripts/project/config.json` with unique `key` values, ensure `test_project_automation.py` passes, and merge to `main` - `project-bootstrap.yml` automatically provisions new items without disturbing existing issues.
