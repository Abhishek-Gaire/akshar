# AI-Assisted Development & Contribution Policy - Akshar (अक्षर)

**Built with AI. Maintained by humans. Open to everyone.**

Akshar (अक्षर) is an independent, Apache-2.0-licensed Nepali language technology ecosystem (including Akshar Keyboard, Akshar Engine, Akshar Corpus, Akshar Lab & Website, Akshar Benchmark, and Akshar SDK) derived on Android from FlorisBoard. This document defines how Akshar responsibly uses and welcomes AI-assisted development while upholding strict engineering, linguistic, security, privacy, and licensing standards.

---

## 1. Core Stance

- **Akshar openly embraces responsible AI-assisted development** as a transparent engineering methodology to accelerate Nepali language technology and make high-quality, privacy-first Nepali typing accessible to everyone.
- **Both human-written and AI-assisted contributions are welcome.** Contributors are evaluated on the correctness, security, linguistic accuracy, maintainability, and licensing compliance of their work - not on whether they used AI tools.
- **Frontier AI models and autonomous coding agents** may be used across implementation, automated testing, linguistic research, performance analysis, code review assistance, and documentation.
- **AI assistance is never a substitute for engineering rigor, human accountability, security review, or linguistic validation.**

---

## 2. Contributor Accountability & Quality Requirements

Every contributor submitting code, tests, linguistic data, layouts, or documentation to Akshar agrees to the following standards:

1. **Human Accountability:** The submitting contributor remains fully accountable for every line of code, configuration, dataset, and documentation in their pull request. You must understand and stand behind what you submit.
2. **Mandatory Verification Before Submission:** All AI-generated or AI-assisted changes must undergo:
   - Automated build and test verification (CI must pass cleanly)
   - Human review for architectural coherence, readability, and maintainability
   - Security and privacy review (zero keystroke logging, sensitive-field protection, zero unauthorized permissions or network calls)
   - Licensing and provenance verification (no copied proprietary code, dictionaries, fonts, or incompatible licenses)
3. **No Unreviewed Low-Effort Submissions:** Pull requests containing fabricated tests, broken builds, unverified dependencies, placeholder UI, or unreviewed agent output will be rejected.
4. **Honesty in Documentation & Claims:** Do not fabricate benchmark numbers, device test results, or feature availability statuses. Clearly distinguish verified implementation from planned work.
5. **Linguistic Accuracy & Corpus Integrity:** AI-assisted Nepali dictionaries, transliteration rules, and Bakaman layout changes must pass automated regression tests and human review by Nepali speakers, linguists, or experienced typists before stable release. Automatically generated or provisional vocabulary must remain strictly segregated in the `generated` corpus tier ([docs/CORPUS_GOVERNANCE.md](docs/CORPUS_GOVERNANCE.md)) and must **never** be silently merged into human-verified or production dictionaries.
6. **Benchmark Honesty:** Never use proprietary keyboard outputs (such as Gboard suggestions) as ground truth or scrape them to build training data, and never fabricate benchmark scores.
7. **Project Tracking & Verification Integrity:** AI agents and automated workflows may triage issues, link PRs, and update Wiki snapshots, but must **never** automatically mark items requiring physical-device testing, linguistic validation, security/privacy review, or project-owner approval as `Done` without verifiable human evidence ([docs/PROJECT_MANAGEMENT.md](docs/PROJECT_MANAGEMENT.md)).

---

## 3. Privacy & Secret Protection When Using AI Tools

Keyboard software is security-sensitive. When using AI models or coding agents while developing Akshar:

- **Never expose secrets or credentials:** Never paste signing keys, keystores, API tokens, SSH keys, or personal credentials into AI prompts, logs, or issue templates.
- **Never expose private user data:** Never feed private user typing histories, private messages, passwords, OTPs, or unredacted user crash logs containing personal text into external AI services.
- **Use synthetic/public test inputs only** when debugging transliteration, Unicode composition, or clipboard behavior with AI tools.

---

## 4. Independence from Upstream FlorisBoard's AI Policy

Upstream **[FlorisBoard](https://github.com/florisboard/florisboard)** enforces its own independent, strict human-only policy restricting AI-generated contributions:

- Upstream FlorisBoard AI Policy: https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md
- Historical snapshot preserved in this repository's Git history at upstream baseline commit `2a44855c` (`git show 2a44855c:AI_POLICY.md`).

Akshar fully respects FlorisBoard's upstream rules and governance:

1. **Do NOT submit AI-generated code, commits, pull requests, or issues to `florisboard/florisboard`** in violation of FlorisBoard's upstream AI policy.
2. **Preserve all upstream notices:** All original FlorisBoard copyright notices, Apache License 2.0 obligations, Git history, and attribution requirements remain strictly intact across Akshar (see [LICENSE](LICENSE), [NOTICE](NOTICE), and [docs/UPSTREAM.md](docs/UPSTREAM.md)).
3. **Separate policies, shared respect:** Akshar continues building upon FlorisBoard's excellent Apache-2.0 technical foundation without changing upstream base solely due to differing contributor policies. Any general bug fix contributed back upstream to FlorisBoard must be authored purely by a human in strict compliance with FlorisBoard's policy.

---

## 5. Disclosure (Optional & Encouraged)

Contributors are encouraged (though not penalized) to mention AI tools or workflows used in pull request descriptions when helpful for reviewers - especially for large refactors, generated test suites, or linguistic pipeline scripts. Transparency builds trust across our open-source community.
