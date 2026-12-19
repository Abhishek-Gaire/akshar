# Project Governance - Akshar (अक्षर) Ecosystem

**Tagline:** *Your language. Your keyboard. Your privacy.*

This document defines how the **Akshar (अक्षर) Nepali Language Technology Ecosystem** - spanning **Akshar Keyboard**, **Akshar Engine**, **Akshar Corpus**, **Akshar Lab & Website**, **Akshar Benchmark**, and **Akshar SDK** - is governed, how decisions are made, and the permanent commitments the project upholds.

---

## 1. Permanent Product & Ecosystem Charter

1. **Free & Open-Source Forever:** Source code is licensed under Apache License 2.0 (while respecting separate compatible open licenses of third-party libraries and datasets such as `LGPL-2.1`, `SCOWL`, and `CC0-1.0`). Core typing, language intelligence, and open corpora will never be placed behind paywalls or subscriptions.
2. **Zero Advertisements:** Neither Akshar Keyboard nor the official Akshar Website will ever include ad networks, sponsored suggestions, promotional push notifications, or ad-injected media feeds.
3. **Privacy-First & Offline-First:** Core typing, transliteration, predictions, autocorrection, personal dictionaries, and offline utilities must work without internet access, mandatory accounts, or keystroke telemetry. The Strict Offline Edition must remain network-free and microphone-free.
4. **Honest Quality Standards (Gboard Benchmark):** Google Gboard serves as our primary external quality benchmark, evaluated strictly against human-verified Nepali ground truth. Akshar never copies proprietary code, datasets, or suggestions from Gboard, and never claims superiority without published, reproducible measurements.
5. **Data Provenance & Verification Integrity:** Human-verified, imported, automatically generated, and experimental datasets remain strictly separated in Akshar Corpus. Public Akshar Lab submissions never modify production dictionaries without validation and human verification.
6. **Respect for Upstream & Independent Policies:** Upstream FlorisBoard Git history, copyright headers, and Apache-2.0 obligations remain strictly preserved.

---

## 2. Roles & Responsibilities

### Project Owner / Lead Maintainer
- Sets long-term ecosystem direction, release quality standards, and permanent identity decisions.
- Holds final approval over consequential decisions affecting:
  - Licensing, copyright, and dataset legal compliance
  - Official domain purchases, branding, production package identifiers, and store signing keys
  - New public GitHub repositories, paid hosting/infrastructure commitments, or production deployments requiring account credentials
  - Privacy policy and data-handling boundaries
  - Major architectural changes

### Maintainers & Workstream Leads
- Review PRs, enforce CI/testing/security/licensing gates, and coordinate the six parallel ecosystem workstreams (Keyboard, Engine, Corpus, Website & Lab, Benchmark, iOS & SDK).

### Linguistic Reviewers & Akshar Lab Moderators
- Nepali linguists, writers, teachers, editors, and experienced Bakaman typists who review layouts, dictionary entries, transliteration rules, benchmark datasets, and Akshar Lab community submissions.
- Serious Nepali typing, Bakaman ergonomics, or Unicode defects block stable releases.

### Contributors
- Anyone contributing code, linguistic entries, verification votes, layouts, themes, translations, benchmarks, documentation, or security reviews under [CONTRIBUTING.md](CONTRIBUTING.md), [AI_POLICY.md](AI_POLICY.md), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), and [docs/CORPUS_GOVERNANCE.md](docs/CORPUS_GOVERNANCE.md).

---

## 3. Decision-Making Process

- **Day-to-day engineering:** Handled transparently through GitHub Issues, Pull Requests, GitHub Milestones & Projects ([docs/PROJECT_MANAGEMENT.md](docs/PROJECT_MANAGEMENT.md)), automated CI gates, and peer review.
- **Architectural & policy decisions:** Recorded as ADRs in [`docs/adr/`](docs/adr/README.md) and living governance docs (`docs/CORPUS_GOVERNANCE.md`, `docs/LAB_MODERATION.md`, `docs/BENCHMARK_METHODOLOGY.md`, `docs/PROJECT_MANAGEMENT.md`), and published to the self-updating [Akshar GitHub Wiki](https://github.com/Rajsitaula/akshar/wiki).
- **Consensus first, owner tie-break:** Community input is actively sought; when consensus cannot be reached, the Project Owner makes a documented final decision aligned with the Permanent Charter.

---

## 4. Relationship with Upstream FlorisBoard & Independent AI Policy

Akshar is an independent Apache-2.0 derivative of [FlorisBoard](https://github.com/florisboard/florisboard). Akshar is not affiliated with or endorsed by FlorisBoard and maintains its own governance - including Akshar's responsible [AI_POLICY.md](AI_POLICY.md) (*"Built with AI. Maintained by humans. Open to everyone."*).

We respect FlorisBoard's independent [upstream AI Policy](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md) (preserved in Git history at `2a44855c`), never submit AI-generated changes upstream to `florisboard/florisboard`, and keep all FlorisBoard copyright notices intact ([docs/UPSTREAM.md](docs/UPSTREAM.md)).

---

## 5. Continuity & Forkability

Because Akshar's code, schemas, corpus tooling, benchmarks, and website are openly licensed and reproducibly built, the Nepali community can always audit, sustain, or fork the ecosystem independently.
