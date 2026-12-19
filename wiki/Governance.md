# Project Governance

This page defines the permanent charter, community roles, decision-making process, and upstream boundaries governing the **Akshar (अक्षर) Nepali Language Technology Ecosystem** - *"Your language. Your keyboard. Your privacy."*

Canonical source: [`GOVERNANCE.md`](https://github.com/Rajsitaula/akshar/blob/main/GOVERNANCE.md).

---

## 1. Permanent Product & Ecosystem Charter

Akshar upholds six permanent commitments across all six ecosystem pillars:

1. **Free & Open-Source Forever:** Source code is licensed under Apache License 2.0 (while preserving separate compatible open licenses of third-party libraries and datasets such as `LGPL-2.1`, `SCOWL`, and `CC0-1.0`). Core typing, language intelligence, and open corpora will never be locked behind paywalls or subscriptions.
2. **Zero Advertisements:** Neither Akshar Keyboard nor the official Akshar Website will ever embed ad networks, sponsored suggestions, promotional push notifications, or ad-injected media feeds.
3. **Privacy-First & Offline-First:** Core typing, transliteration, predictions, autocorrection, personal dictionaries, and offline utilities must work without internet access, mandatory accounts, or keystroke telemetry. The Strict Offline Edition must remain network-free and microphone-free.
4. **Honest Quality Standards (Gboard Benchmark):** Google Gboard serves as Akshar's primary external quality comparator, evaluated strictly against human-verified Nepali ground truth. Akshar never copies proprietary code, datasets, or suggestions from Gboard, and never claims superiority without published, reproducible measurements.
5. **Data Provenance & Verification Integrity:** `human-verified`, `imported`, `generated`, and `experimental` datasets stay strictly separated in [Akshar Corpus](Akshar-Corpus). Public [Akshar Lab](Akshar-Lab) submissions never modify production dictionaries without automated validation and human verification.
6. **Respect for Upstream & Independent Policies:** Upstream FlorisBoard Git history, copyright headers, and Apache-2.0 obligations remain strictly preserved.

---

## 2. Roles & Responsibilities

| Role | Responsibilities |
| :--- | :--- |
| **Project Owner / Lead Maintainer (`@Rajsitaula`)** | Sets long-term ecosystem direction, release quality standards, and permanent identity decisions. Holds final approval over licensing/legal compliance, official domain purchases, branding, production package IDs, store signing keys, new public repositories, paid hosting/production deployments, privacy policy boundaries, and major architectural shifts. |
| **Maintainers & Workstream Leads** | Review pull requests, enforce CI/testing/security/licensing gates, and coordinate the six parallel ecosystem workstreams (Keyboard, Engine, Corpus, Website & Lab, Benchmark, iOS & SDK). |
| **Linguistic Reviewers & Akshar Lab Moderators** | Native Nepali linguists, writers, teachers, editors, and experienced Bakaman typists who review layouts, dictionaries, transliteration rules, benchmarks, and Akshar Lab submissions. Serious Nepali typing, Bakaman ergonomics, or Devanagari Unicode defects block stable releases. |
| **Contributors** | Everyone contributing code, linguistic entries, verification votes, layouts, themes, translations, benchmarks, documentation, or security reviews under [Contributing](Contributing), [AI-Assisted Development](AI-Assisted-Development), and [`CODE_OF_CONDUCT.md`](https://github.com/Rajsitaula/akshar/blob/main/CODE_OF_CONDUCT.md). |

---

## 3. Decision-Making Process

- **Day-to-day engineering:** Handled transparently through GitHub Issues, Pull Requests, automated CI gates, and peer review.
- **Architectural & policy decisions:** Documented permanently as Architecture Decision Records in [`docs/adr/`](https://github.com/Rajsitaula/akshar/tree/main/docs/adr) and living governance specs ([`docs/CORPUS_GOVERNANCE.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/CORPUS_GOVERNANCE.md), [`docs/LAB_MODERATION.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/LAB_MODERATION.md), [`docs/BENCHMARK_METHODOLOGY.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/BENCHMARK_METHODOLOGY.md)).
- **Consensus first, owner tie-break:** Community input is actively sought; when consensus cannot be reached, the Project Owner makes a documented final decision aligned with the Permanent Charter.

---

## 4. Upstream FlorisBoard & Continuity

- **Independent Derivative:** Akshar is an independent Apache-2.0 derivative of [FlorisBoard](Upstream-FlorisBoard) (`2a44855c`), not affiliated with or endorsed by FlorisBoard. Akshar maintains its own responsible [AI-Assisted Development](AI-Assisted-Development) policy (*"Built with AI. Maintained by humans. Open to everyone."*) while fully respecting FlorisBoard's independent human-only upstream AI policy.
- **Continuity & Forkability:** Because Akshar's code, schemas, corpus pipelines, benchmarks, and website are openly licensed and reproducibly built, the Nepali community can always audit, sustain, or fork the ecosystem independently.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Licensing](Licensing) · [AI-Assisted Development](AI-Assisted-Development) · [Upstream FlorisBoard](Upstream-FlorisBoard) · [Contributing](Contributing) · [Security](Security)
- **Repository:** [`GOVERNANCE.md`](https://github.com/Rajsitaula/akshar/blob/main/GOVERNANCE.md) · [`AUTHORS.md`](https://github.com/Rajsitaula/akshar/blob/main/AUTHORS.md) · [`CODE_OF_CONDUCT.md`](https://github.com/Rajsitaula/akshar/blob/main/CODE_OF_CONDUCT.md)
