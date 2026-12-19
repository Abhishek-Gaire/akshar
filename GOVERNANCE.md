# Project Governance — Akshar (अक्षर)

**Tagline:** *Your language. Your keyboard. Your privacy.*

This document defines how Akshar is maintained, how decisions are made, and the permanent values the project commits to uphold.

---

## 1. Permanent Product Charter

Akshar exists to provide a production-quality, modern, privacy-respecting Nepali-first keyboard for everyone. The following commitments are permanent project invariants:

1. **Free & Open-Source Forever:** Source code is distributed under the Apache License 2.0 (subject to separate compatible open licenses of third-party components and linguistic datasets). Core functionality will never be placed behind paywalls, subscriptions, or "Pro" unlocks.
2. **Zero Advertisements:** Akshar will never include ad SDKs, banner ads, sponsored word suggestions, promotional push notifications, or ad-injected media/GIF feeds.
3. **Privacy-First & Offline-First:** Normal Nepali and English typing, Unicode composition, layouts, predictions, and personalization must work completely offline without accounts or keystroke telemetry.
4. **Independence & Transparency:** Akshar is an independent keyboard—not a super app and not affiliated with commercial ad ecosystems. Optional voluntary donations or sponsorships may be considered in the future to sustain development, but must never restrict features or influence product privacy.
5. **Respect for Upstream & Open Licenses:** Upstream FlorisBoard Git history, copyright notices, and all third-party/dataset licenses are respected and documented accurately.

---

## 2. Roles & Responsibilities

### Project Owner / Lead Maintainer
- Sets long-term project vision, release standards, and permanent identity decisions.
- Holds final approval over consequential decisions affecting:
  - Licensing and legal compliance
  - Permanent branding, official domains, and production package identifiers
  - Ongoing infrastructure costs or external service contracts
  - User privacy guarantees and data-handling policies
  - Public store distribution (Google Play, App Store, F-Droid) and production signing credentials
  - Major architectural changes

### Maintainers & Module Owners
- Appointed by the Project Owner based on sustained, high-quality contributions.
- Review pull requests, enforce quality/privacy/testing gates, maintain assigned workstreams, and coordinate upstream FlorisBoard synchronization.

### Linguistic & Cultural Reviewers
- Nepali linguists, writers, editors, teachers, and experienced Bakaman typists who review layout mappings, Devanagari Unicode behavior, dictionary entries, transliteration rules, and benchmark datasets.
- Linguistic accuracy holds veto power over public stable releases: serious Nepali typing or Bakaman layout defects block release.

### Contributors
- Anyone submitting code, linguistic corrections, layouts, themes, stickers, translations, tests, benchmarks, security reviews, or documentation under [CONTRIBUTING.md](CONTRIBUTING.md), [AI_POLICY.md](AI_POLICY.md), and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

---

## 3. Decision-Making Process

- **Day-to-day engineering:** Handled via GitHub Issues, Pull Requests, and code review with automated CI checks.
- **Architectural & policy decisions:** Documented as **Architecture Decision Records (ADRs)** in [`docs/adr/`](docs/adr/README.md) with clear context, alternatives considered, trade-offs, and consequences.
- **Consensus first, maintainer tie-break:** Community feedback in GitHub Discussions and PRs is actively sought; when consensus cannot be reached, the Project Owner makes a documented final decision aligned with the Permanent Product Charter.

---

## 4. Release Quality Gates

No milestone is marked production-ready until its release gates are verified:

- Accurate Traditional Bakaman typing and Unicode Devanagari composition
- Verified Nepali dictionary/prediction/transliteration benchmarks (without aggressive false autocorrection)
- Responsive performance on affordable Android devices
- Verified privacy protections (no keystroke logging, sensitive-field isolation, audited permissions)
- Real working features (zero placeholder buttons or simulated capabilities in stable releases)
- Complete license, attribution, and SBOM compliance

---

## 5. Relationship with Upstream FlorisBoard & Independent Policies

Akshar is an independent Apache-2.0 derivative of [FlorisBoard](https://github.com/florisboard/florisboard). Akshar does not speak for or claim endorsement from FlorisBoard, and maintains its own independent contribution governance—including Akshar's responsible [AI_POLICY.md](AI_POLICY.md), which openly welcomes both human-written and AI-assisted contributions subject to human review, testing, security checks, and licensing compliance.

We continue building on FlorisBoard's foundation without changing upstream base due to differing contributor policies, preserve all FlorisBoard copyright notices and Git history, and strictly prohibit submitting AI-generated changes upstream to `florisboard/florisboard` in violation of FlorisBoard's independent [upstream AI Policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md). Generally useful, purely human-authored fixes may be contributed upstream in compliance with upstream guidelines ([docs/UPSTREAM.md](docs/UPSTREAM.md)).

---

## 6. Continuity & Forkability

Because Akshar is licensed under Apache License 2.0 with public documentation, reproducible builds, and open linguistic pipelines, the community can always inspect, audit, sustain, or fork the project if maintainer availability changes.
