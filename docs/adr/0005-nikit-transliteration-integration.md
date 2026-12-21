# ADR-0005: Integrating Ideas and Models from NikitHamal/transliteration

- **Status**: Proposed (pending owner approval)
- **Date**: 2026-12-21
- **Deciders**: Akshar Architecture & Linguistics Engineering; Project Owner (approval pending)
- **Related Docs**: [Feasibility study](../research/NIKIT_TRANSLITERATION_FEASIBILITY.md), [Benchmark report](../../benchmarks/reports/nikit-vs-akshar.md), [ADR-0002](./0002-shared-cross-platform-linguistic-core.md), [ADR-0004](./0004-distribution-variants-offline-vs-full.md), [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md)

---

## Context

[`NikitHamal/transliteration`](https://github.com/NikitHamal/transliteration) (MIT, studied at `a555f6d3eb253aa35449f85121d07bf9aeda4722`) is a Rust Romanized-Nepali engine combining skeleton-key lexicon lookup with a small INT8 transformer and sentence-level grammar rules. It is far stronger than Akshar on open-vocabulary words and named entities, and weaker on Akshar's core contracts: everyday accuracy, preserving intentional English, never touching URLs or e-mail addresses, and Strict Offline / F-Droid reproducibility.

The owner asked whether, and how, Akshar should adopt it.

## Verified Findings vs. Assumptions & Targets

### Verified Findings (host measurements; see the benchmark report)

- Nepalipi 4,092 public words, Top-1: current Akshar 36.34%, Akshar Arch A 40.49%, `v5_tiny` + Akshar AKD 66.96%, `v6_pro` + upstream lexicon 69.31%.
- Akshar everyday suites, Top-1 (seed / v2): current Akshar 99.17% / 98.52%, Arch A 99.17% / 98.89%, `v6_pro` 85.83% / 78.52% (raw `suggest`), with 0% English preservation against Akshar's 100%.
- Arch D (Arch A first, `v5_tiny` fallback for unattested or low-confidence non-English words) keeps 99.17% / 98.89% at gate g = 0 with 100% English preservation and reaches 51.81–56.94% on Nepalipi in production EN+NE mode (58.63–66.89% Nepali-only).
- With the default `TransliterationEnhancementConfig.DISABLED`, the engine on this branch is byte-identical to `0.7.0-alpha.1` on 215 seed, 490 v2 and 4,092 Nepalipi items.
- `v5_tiny` weights add 2,585,723 B compressed; a stripped LTO `tlm-core` arm64 `.so` is 397,856 B. Today's `libfl_native.so` stub occupies 5,525,192 B across four ABIs.
- `s2s.tlmw` and `lex_ne.tsv` have no published training scripts or dataset manifest; `lex_ne.tsv` contains Nepali Wikipedia (CC BY-SA 4.0) artifacts. `NikitHamal/Keyboard` has no license.

### Assumptions & Targets (not yet measured)

- Android latency, PSS, battery and DEX size of Arch A and Arch D (`NOT_MEASURED`; no device was available).
- That gate thresholds tuned on a future held-out suite transfer to real typing.
- That upstream weight/dataset provenance can be clarified, or that an Akshar-trained model of similar size can match `v5_tiny` from openly licensed data.

## Options Considered

| Option | Summary | Outcome |
| :--- | :--- | :--- |
| A — Model-free rule transfer | Port normalization, skeleton snapping, morphology and agreement ideas into the KMP engine, opt-in | Small, safe gain; no new assets; F-Droid compatible |
| B — Distillation into tables / n-gram reranker | 28–33 KB artifacts | ≤ +0.8 pp; rejected |
| C — Full neural replacement | Ship upstream engine, weights and lexicon | Loses 13–20 pp on everyday suites and all English preservation; rejected |
| D — True hybrid | Akshar first, gated `v5_tiny` fallback reusing Akshar's AKD | Keeps everyday quality, large open-vocabulary gain; blocked on provenance |

## Decision

Adopt a **phased two-track strategy**:

**Track 1 — zero-model, all editions (including F-Droid).**
1. Keep the Architecture A PoC (`TransliterationEnhancementConfig.ARCHITECTURE_A`) opt-in and default-disabled until it meets the 5 ms warm p95 budget and passes a held-out suite, then make it the default.
2. Grow inflected surface-form coverage in the AKD lexicon from openly licensed corpora (University of Leipzig Corpora Collection, CC BY 4.0) instead of importing `lex_ne.tsv`.
3. Retain MIT attribution for every adapted idea or data subset (`NOTICE`, `THIRD_PARTY_NOTICES.md`, file headers). Never use `NikitHamal/Keyboard`.

**Track 2 — optional neural fallback, feature-flagged, outside the F-Droid build.**
1. Prototype Arch D with `v5_tiny` (INT8; INT4 only if device measurements justify it) running in a stripped, size-optimized Rust `tlm-core` replacing the `libfl_native` stub, reusing Akshar's AKD lexicon, gated on Akshar confidence and never applied to English, bypass, password or incognito input.
2. Do not bundle any third-party weights until their training data and scripts are documented and the owner approves. An Akshar-trained model from openly licensed data is an acceptable substitute.
3. Measure Android PSS, latency, battery and APK/AAB deltas on real devices before any release.

Independently of both tracks, fix the native library's release profile (strip, LTO, `opt-level="z"`, `panic="abort"`).

## Consequences & Mitigations

- **Positive:** Users get better chat, inflection and orthography handling with no new assets or permissions (Track 1). Track 2 can roughly close the open-vocabulary gap later without giving up Akshar's English and privacy guarantees.
- **Negative:** Arch A doubles warm JVM word latency today. Track 2 adds ~2.8 MB and a native dependency, and its best configuration depends on provenance outside Akshar's control.
- **Compatibility:** `RomanizedNepaliTransliterator` keeps an explicit 2-argument constructor (JVM binary compatibility; Swift `init(lexicon:englishEngine:)`), and all new types are additive. Promoting Arch A to the default is a behaviour change that needs a CHANGELOG entry and refreshed CI baselines.
- **Strict Offline:** no `INTERNET` permission, downloads or telemetry are introduced. Any future downloadable model would be `full`-flavor only under ADR-0004's opt-in rules.
- **Reversibility:** both tracks sit behind configuration flags; disabling them restores `0.7.0-alpha.1` behaviour exactly.
