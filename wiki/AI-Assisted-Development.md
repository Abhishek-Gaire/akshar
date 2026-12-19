# AI-Assisted Development Policy

**Built with AI. Maintained by humans. Open to everyone.**

**Akshar (अक्षर)** is an independent, Apache-2.0-licensed Nepali language technology ecosystem derived on Android from **[FlorisBoard](https://github.com/florisboard/florisboard)** (baseline commit `2a44855c`). This page summarizes Akshar's transparent policy for responsible AI-assisted engineering, grounded in [`AI_POLICY.md`](https://github.com/Rajsitaula/akshar/blob/main/AI_POLICY.md).

---

## Core Stance

- **Transparent embrace of AI-assisted engineering:** Akshar openly uses and welcomes responsible AI-assisted development to accelerate high-quality, privacy-first Nepali language technology.
- **Equal standards for all contributions:** Both human-written and AI-assisted pull requests are welcome. Contributions are evaluated strictly on correctness, security, privacy, linguistic accuracy, maintainability, and licensing compliance - not on whether AI tools assisted in drafting them.
- **No substitute for human accountability:** Frontier AI models and coding agents may assist with implementation, automated tests, documentation, linguistic tooling, and code review, but **humans remain 100% accountable** for every merged change.

---

## Mandatory Accountability & Verification Rules

Every contributor submitting code, tests, layouts, datasets, or documentation agrees to six non-negotiable standards:

1. **Human Accountability:** You must read, understand, and stand behind every line you submit.
2. **Mandatory Verification Before Submission:**
   - Automated build and test suites must pass cleanly in CI ([Testing](Testing)).
   - Human review for architectural coherence, security, and privacy (zero keystroke telemetry, sensitive-field/Incognito isolation, zero unexpected permissions).
   - Licensing and provenance verification (no copied proprietary code, dictionaries, fonts, or incompatible licenses).
3. **No Low-Effort Unreviewed Drops:** PRs containing fabricated tests, broken builds, unverified dependencies, placeholder UI claimed as working, or unreviewed agent dumps are rejected.
4. **Epistemic Honesty in Claims:** Never fabricate benchmark scores, device QA results, or production-readiness claims; clearly separate verified implementation from planned work.
5. **Strict Corpus Tier Separation:** Automatically generated or provisional Nepali vocabulary must stay strictly segregated in the `generated` corpus tier ([Akshar Corpus](Akshar-Corpus)) and must **never** be silently merged into `human-verified` datasets or production dictionaries. Native Nepali speakers, linguists, and experienced Bakaman typists review linguistic changes before stable releases.
6. **Benchmark Integrity:** Never scrape proprietary keyboard outputs (such as Google Gboard suggestions) as ground truth or training data, and never invent comparative scores ([Akshar Benchmark](Akshar-Benchmark)).

---

## Privacy & Secret Hygiene When Using AI Tools

Keyboard software is security-sensitive infrastructure. When using AI models or coding agents while working on Akshar:
- **Never paste secrets or credentials** (signing keystores, API tokens, SSH keys, `ADMIN_API_TOKEN`, database passwords) into AI prompts, logs, or issues.
- **Never share real private user data** (personal messages, typing histories, passwords, OTPs, or unredacted crash logs) with external AI services.
- **Use synthetic/public test inputs only** when debugging transliteration, Unicode composition, or clipboard behavior.

---

## Independence & Respect for Upstream FlorisBoard's AI Policy

Akshar builds gratefully on [FlorisBoard](https://github.com/florisboard/florisboard)'s Apache-2.0 Android foundation (anchored at commit `2a44855c`), preserving FlorisBoard's complete upstream Git history and copyright notices. Because upstream Git history is preserved, **historical FlorisBoard contributors appear in GitHub's contributor count alongside Akshar's contributors - this reflects upstream historical authorship only and does not imply that FlorisBoard maintainers actively maintain, sponsor, or endorse Akshar.**

Upstream **FlorisBoard enforces its own independent, strict human-only AI policy** ([`florisboard/florisboard/blob/main/AI_POLICY.md`](https://github.com/florisboard/florisboard/blob/main/AI_POLICY.md), snapshot preserved in Git history at `git show 2a44855c:AI_POLICY.md`) prohibiting AI-generated code, commits, PRs, docs, and issues on `florisboard/florisboard`.

Akshar strictly respects FlorisBoard's upstream boundary:
1. **Never submit AI-generated code, commits, PRs, documentation, or issue comments upstream to `florisboard/florisboard`.**
2. **Preserve all upstream copyright notices, Apache-2.0 notices, and Git history** across Akshar ([Upstream FlorisBoard](Upstream-FlorisBoard), [Licensing](Licensing)).
3. Any bug fix contributed back upstream to FlorisBoard must be authored purely by a human in strict compliance with FlorisBoard's policy.

---

## Disclosure (Optional & Encouraged)

Contributors are encouraged (and never penalized) to note AI tools or workflows used in pull request descriptions when helpful for reviewers - especially for large refactors, test generation, or pipeline tooling.

---

## Related Wiki Pages & Source Links

- **Wiki:** [Upstream FlorisBoard](Upstream-FlorisBoard) · [Governance](Governance) · [Licensing](Licensing) · [Contributing](Contributing)
- **Repository:** [`AI_POLICY.md`](https://github.com/Rajsitaula/akshar/blob/main/AI_POLICY.md) · [`docs/UPSTREAM.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/UPSTREAM.md)
