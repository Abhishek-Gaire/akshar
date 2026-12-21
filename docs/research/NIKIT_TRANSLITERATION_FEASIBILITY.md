# Feasibility Study: Integrating NikitHamal/transliteration into Akshar

- **Status**: Study complete; recommendation recorded in [ADR-0005](../adr/0005-nikit-transliteration-integration.md) (Proposed, pending owner approval)
- **Date**: 2026-12-21
- **Branch**: `feat/nikit-transliteration-feasibility` (based on `main` `b1791e65`, engine `0.7.0-alpha.1`)
- **Upstream studied**: [`NikitHamal/transliteration`](https://github.com/NikitHamal/transliteration) at `a555f6d3eb253aa35449f85121d07bf9aeda4722` (MIT). [`NikitHamal/Keyboard`](https://github.com/NikitHamal/Keyboard) has **no license** and was not used.
- **Full numbers**: [`benchmarks/reports/nikit-vs-akshar.md`](../../benchmarks/reports/nikit-vs-akshar.md)

> [!IMPORTANT]
> All measurements come from a Raspberry Pi 5 host (4× Cortex-A76 @ 2.4 GHz, 7.8 GiB, Linux aarch64). No Android device, emulator or Android SDK was available, so **every Android on-device metric is `NOT_MEASURED`**. Host latencies indicate relative cost only. Nothing in this study was published, released or sent to the upstream author.

---

## 1. Executive summary

1. **Nikit's neural engine is much better on open-vocabulary words; Akshar is much better on everyday typing and English code-switching.** On the external Nepalipi 4,092-word set (half named entities), `v6_pro` reaches 69.31% Top-1 and `v5_tiny` 66.96% (with Akshar's own lexicon) against Akshar's 36.34%. On Akshar's curated everyday suites, Akshar reaches 98.5–99.2% Top-1 against 78.5–85.8% for `v6_pro`, and keeps 100% of intentional English while `v6_pro`'s raw `suggest()` keeps 0%.
2. **Architecture A (model-free rule transfer) is implemented as an opt-in PoC** and gives a small, safe gain: +4.15 pp Top-1 on Nepalipi (36.34% → 40.49%), +0.37 pp on `0.2.0-expanded`, no loss on `0.1.0-seed`, and +1.25 pp sentence WER improvement on Nepalipi long sentences. With the default `DISABLED` config the engine is byte-identical to `0.7.0-alpha.1`.
3. **Architecture D (Akshar first, `v5_tiny` fallback on low-confidence/unattested words)** keeps Akshar's everyday quality (99.17% seed, 98.89% v2 at gate `g = 0`) and English preservation (100%), and lifts Nepalipi to 51.8% (g = 0) – 56.9% (g = 0.8) Top-1 in production EN+NE mode, or 58.6% – 66.9% in Nepali-only mode, at ~2.8 MB extra compressed payload and a blended mean of 7–10 ms per word on the host.
4. **The 95–98% figure** quoted for Nikit's engine describes curated everyday suites, `frequent-2000` Top-5 (95.8%) or sentence character accuracy (1 − CER ≈ 97.7%), not open-vocabulary Top-1 word accuracy (69.3%).
5. **Neural weights cannot ship in the F-Droid build today.** `s2s.tlmw` and `lex_ne.tsv` have no published training scripts or dataset license manifest, and `lex_ne.tsv` contains Nepali Wikipedia (CC BY-SA 4.0) artifacts.
6. **Unrelated size win found:** the APK carries 5.52 MB of `libfl_native.so` across four ABIs for a 3-line `dummy::addnumbers` JNI stub built without size optimizations. A stripped LTO build of the *entire* `tlm-core` engine is 397,856 B on arm64.

**Recommendation (ADR-0005):** a phased two-track strategy. Track 1 ships zero-model Arch A plus open-corpus (Leipzig CC BY 4.0) lexicon growth to every edition, including F-Droid. Track 2 keeps Arch D behind a feature flag, outside the F-Droid build, until weight/dataset provenance is confirmed and the owner approves.

## 2. Scope, method and evidence rules

- **Suites:** Akshar `0.1.0-seed` (120 words / 30 sentences), `0.2.0-expanded` (270 / 65), Section 9 targeted cases (56 words), Nepalipi public words (4,092) and long sentences (120 / 2,634 tokens).
- **Scoring:** [`benchmarks/tools/compare_nikit_akshar.py`](../../benchmarks/tools/compare_nikit_akshar.py) (pure stdlib, 19 unit tests) uses the Nepalipi convention everywhere and reproduces the official `score.mjs` / `score-sentences.mjs` exactly.
- **Engines:** Akshar via `AksharBenchmarkCli` and [`AksharHybridRunner.java`](../../benchmarks/tools/jvm/AksharHybridRunner.java); Nikit via upstream `tlm-core` `Engine::suggest` (Rust, NEON) in a local harness that vendors upstream sources and is therefore not committed.
- **Integrity:** every prior-session figure was re-scored from saved raw outputs. Two were corrected (§5.3, §6.3) and one could not be reproduced (§6.2). Section 9 is in-sample for Arch A and is labelled as such.

## 3. Audit: current Akshar engine (`0.7.0-alpha.1`)

| Aspect | Finding |
| :--- | :--- |
| Code | Pure Kotlin Multiplatform `:core:nepali-linguistics` (Android, iOS, JVM; TypeScript port for the website Lab). |
| Pipeline | Bypass (URL/e-mail/handle) → English detection (SCOWL 58k + curated code-switch list) → lexicon exact/alias/phonetic-key lookup → morphology (postpositions, verb inflections) → phonetic syllable lattice → bigram/trigram context → verbatim fallback. |
| Lexicon | `akshar_ne_v1.akd`: 136,940 headwords (MPP Hunspell LGPL-2.1 base + Leipzig CC BY 4.0 frequencies + headword-only extended vocabulary, see [THIRD_PARTY_NOTICES](../../THIRD_PARTY_NOTICES.md)). Stores lemmas/headwords rather than inflected surface forms. |
| Strengths | 98.5–99.2% Top-1 on everyday suites; 100% English preservation; bypass tokens never transliterated; deterministic; ~1 ms warm per word on the host; incognito/password policies. |
| Weaknesses | Unseen words fall back to a phonetic lattice with no learned spelling model: Nepalipi entities 11.45% Top-1; mid-word `jn` collapsed to `ज्ञ` (`rajnitile` → `रज्ञितिले`); no chat elongation handling; no negative `na-` verb prefix; plural `हरु` instead of Nepal Academy `हरू`; no sentence-level agreement. |

## 4. Audit: NikitHamal/transliteration

| Aspect | Finding |
| :--- | :--- |
| Code | Rust workspace (`desktop/crates/tlm-core`): Roman/Devanagari skeleton keys (`keys.rs`), lexicon (`lex.rs`), int8 transformer encoder-decoder (`net.rs`), hybrid ranker (`hybrid.rs`), sentence post-processing (`post.rs`). MIT. |
| Models | `v6_pro`: d=256, 8 heads, 6 encoder + 2 decoder layers, `s2s.tlmw` 6,089,174 B (5,055,654 B DEFLATE). `v5_tiny`: d=192, 6 heads, 5+2 layers, 3,108,454 B (2,585,723 B). INT8 weights; INT4 re-quantization costs `v5_tiny` ~0.8–1.8 pp Top-1 and `v6_pro` ~10 pp. |
| Data | `lex_ne.tsv`: 147,014 corpus surface forms (4.06 MB raw / 743 KB DEFLATE), only 29,238 (19.9%) overlap with Akshar's AKD; rich in inflected forms (`कडीहरू`, `रूपमा`, `रहेको`, `उनले`). `direct_ne.tsv`: 757 direct aliases, of which 167–173 collide with English words (`office`, `meeting`, `bank`, `college`, `birthday`). |
| Strengths | Learned spelling for unseen words and entities (Nepalipi entities 53.7% Top-1 vs 11.45%); strong inflected-form coverage; Nepal Academy orthography; sentence agreement rules. |
| Weaknesses for a keyboard | Transliterates intentional English and mangles URLs/e-mails in `suggest()`; no published training scripts or dataset manifest for the weights and lexicon; 5–40 ms per word on the host even with NEON. |

## 5. Reconciling the "95–98%" accuracy claim

| Measurement | `v6_pro` | Source |
| :--- | ---: | :--- |
| Curated everyday words (Akshar seed, upstream conversational mode) | 92.50% Top-1 | saved run |
| Nepalipi `frequent-2000` Top-5 | 95.80% | official scorer |
| Nepalipi long sentences, editor mode, 1 − CER | 97.66% | official scorer |
| Nepalipi public-full Top-1 (open vocabulary, ~half entities) | **69.31%** | official scorer |
| Nepalipi `entities-2000` Top-1 | 53.70% | official scorer |

The 95–98% figure is accurate for frequent words, Top-5 lists, or character-level sentence accuracy. It is not open-vocabulary Top-1 word accuracy. Akshar's own 98–99% figures have the same caveat: they come from curated everyday suites.

## 6. Benchmark results (summary)

### 6.1 Word Top-1 across suites

| Variant | `0.1.0-seed` (120) | `0.2.0-expanded` (270) | Section 9 (56, in-sample) | Nepalipi (4,092) | English kept (seed/v2) |
| :--- | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | 99.17% | 98.52% | 75.00% | 36.34% | 100% / 100% |
| Akshar Arch A | 99.17% | 98.89% | 98.21% | 40.49% | 100% / 100% |
| Nikit `v6_pro` (raw `suggest`) | 85.83% | 78.52% | 83.93% | 69.31% | 0% / 0% |
| `v5_tiny` INT8 + AKD | 84.17% | 77.78% | 82.14% | 66.96% | 0% / 0% |
| Arch D, g = 0 | 99.17% | 98.89% | 100.00% | 51.81% (Nepali-only 58.63%) | 100% / 100% |
| Arch D, g = 0.5 | 99.17% | 98.15% | 100.00% | 56.31% (Nepali-only 65.84%) | 100% / 100% |

### 6.2 Reproduction notes

- `v6_pro` seed 92.50% / v2 82.22% come from upstream's conversational mode; raw `Engine::suggest()` gives 85.83% / 78.52%. Both are reported.
- Section 9: a prior figure of 49/56 for `v6_pro` could not be reproduced (raw outputs not saved); measured raw `suggest()` is 47/56.

### 6.3 Long sentences (Nepalipi 120, exact / WER / CER)

| Variant | Result |
| :--- | :--- |
| Current Akshar | 1.67% / 18.11% / 5.67% |
| Arch A + grammar post-processor | 3.33% / 16.48% / 5.01% |
| Arch D + grammar, g = 0.5 (EN+NE / Nepali-only) | 8.33% / 14.62% / 4.23% · 10.83% / 13.10% / 2.67% |
| `v5_tiny` + 147k word composition | 10.83% / 14.20% / 2.73% |
| `v6_pro` editor mode | 12.50% / 11.09% / 2.34% |

Earlier Akshar sentence figures (20.39% WER / 6.05% CER) were inflated by a driver that left stand-alone `.` unmapped to danda. On Akshar's own sentence suites, current Akshar and Arch A are 100% (seed) and 98.46% (v2) exact, Arch D g = 0 is 100% / 96.92%, and `v6_pro` is 60.00% / 43.08%.

## 7. Architecture options

| Option | Description | Measured outcome | Verdict |
| :--- | :--- | :--- | :--- |
| **A — Rule transfer (model-free)** | Port upstream *ideas* (normalization, skeleton snapping, agreement) into Akshar's KMP engine behind a flag. | +4.15 pp Nepalipi; no loss on Akshar suites; +50 KB bytecode; ~2× JVM latency. | **Adopt (Track 1)** after latency work. |
| **B — Distillation into a compact non-neural model** | Learn a lookup/char-n-gram reranker from neural outputs. | B1 (3k lookup, 28 KB): 0/4,092 hits. B2 (8k char-3gram reranker, 33 KB): 37.10% (+0.76 pp). | **Reject** at this scale: the neural model's value is generalization, which tables do not capture. |
| **C — Full neural replacement** | Replace Akshar's engine with upstream `tlm-core` + weights + lexicon. | Nepalipi 69.31%, but seed −13.3 pp, v2 −20.0 pp, English kept 0%, URL/e-mail mangling, 6.0 MB payload, 14–60 ms. | **Reject**: breaks Akshar's core contracts. |
| **D — True hybrid** | Akshar Arch A first; `v5_tiny` fallback on low-confidence/unattested non-English words; Akshar's AKD replaces `lex_ne.tsv`. | Keeps Akshar suites (99.17% / 98.89%), 100% English, Nepalipi +15.5 to +30.6 pp depending on mode and gate; +2.8 MB; 7–10 ms blended mean on the host. | **Prototype further (Track 2)**, feature-flagged, outside F-Droid, pending provenance and owner approval. |

## 8. Architecture A PoC (implemented on this branch)

`TransliterationEnhancementConfig.ARCHITECTURE_A` enables, inside `RomanizedNepaliTransliterator`:

| Feature | File | Example |
| :--- | :--- | :--- |
| Elongation and chat normalization (`norm_roman`, `alt_roman` parity) | `NikitInspiredEnhancements.kt` | `ramroooo` → `राम्रो`, `testo` → `त्यस्तो`, `vayo` → `भयो`, `garirakheko` → `गरिरहेको` |
| Curated non-English direct aliases (upstream subset minus English collisions, plus an Akshar-authored supplement) | `DirectNepaliAliasesData.kt` | `aayesi` → `आएपछि`; `office`/`meeting` stay English |
| Orthographic skeleton snapping (`hdkey`) and Nepal Academy plural `हरू` | `NikitInspiredEnhancements.kt` | `wyaktiharumadhye` → `व्यक्तिहरूमध्ये` |
| Enhanced morphology (chained postpositions, `na-` negation, `-dainau`, `-nubhaeko`, `-nuparekoma`, curated-stem inflection) | `NepaliMorphologyEngine.kt` | `nagarne` → `नगर्ने`, `paunubhaeko` → `पाउनुभएको`, `rajnitile` → `राजनीतिले` |
| Compound split of long unseen tokens | `NikitInspiredEnhancements.kt` | `kathmandubasi` |
| Lattice fix: mid-word `j+n` no longer forced to `ज्ञ` | `PhoneticSyllableLattice.kt` | `rajnitile` never yields `रज्ञितिले` |
| Aspiration fidelity: penalty for aspiration the user did not type | `NepaliPhonetics.kt`, transliterator | `garam` → `गरम` (not `घरमा`) |
| Sentence grammar post-processor (agreement, `म`/`मा`, `पनि`/`पानी`, `कि`/`की`, optional Padayog joining, concessive `गए पनि` guard) | `NepaliGrammarPostProcessor.kt` | `मैले भात पकाए` → `मैले भात पकाएँ` |

Fixes made while completing the PoC:

1. The default-constructor test compared instances with different English engines; it now checks that omitting the config equals `DISABLED` for both the no-argument and production wiring.
2. The elongation unit expectation contradicted upstream `norm_roman` (`paraaaaa` → `paraa`); the end-to-end assertion (`hunxaaaa` → `हुन्छ`) still holds.
3. `rajnitile`: `राजनीति` is absent from the core lexicon, so curated alias stems now inflect with nominal postpositions in enhanced morphology.
4. First-person agreement required corpus frequency for the bare form; it now also accepts verbs attested through their perfect participle (`पकाएको` ⇒ `पकाए` → `पकाएँ`), without converting arbitrary `ए`-final words.
5. Aspiration fidelity: the strict edit cost alone could not outweigh a quality-1.0 loose-key match; an explicit unrequested-aspiration penalty now applies (enhanced mode only).
6. Compatibility: an explicit 2-argument constructor keeps JVM binary compatibility and the Swift initializer `RomanizedNepaliTransliterator(lexicon:englishEngine:)` used by `ios/AksharKeyboard/Sources/AksharLinguisticsBridge.swift` (Kotlin/Native exports no default arguments).

Result: 147/147 JVM tests pass. `DISABLED` output is byte-identical to `0.7.0-alpha.1` on all 215 seed, 490 v2 and 4,092 Nepalipi items.

## 9. Architecture D hybrid evaluation

- **Gate:** keep Akshar when its top-1 is verbatim (English/bypass) or a lexicon-attested reading with softmax confidence ≥ g; otherwise place the neural top-3 first and Akshar's candidates after them.
- **Gate rates:** 0–10% of seed words, 3–18% of v2 words, 45–60% of Nepalipi words (EN+NE), and 17–28% of running Nepalipi prose tokens (g = 0 to 0.5).
- **Choice of g:** g = 0 ("only unattested words go neural") is the a-priori definition. g = 0.5 and 0.8 were swept on the same suites and are therefore tuned values. Tuning g requires a held-out suite.
- **Production vs. Nepali-only:** in EN+NE production mode, Nepalipi English loanwords stay verbatim by design, capping Arch D at ~57%. In Nepali-only mode Arch D reaches 58.6% (g = 0) to 66.9% (g = 0.8), the latter close to `v5_tiny` alone (66.96%), while keeping Akshar's everyday behaviour.
- **Latency:** neural fallback dominates p95 (~20 ms on the host). Upstream's prose measurements with an LRU cache and frequency gate show the practical mean can fall to ~1.8 ms per token.

## 10. APK / AAB / ABI size analysis

| Item | Size | Note |
| :--- | ---: | :--- |
| Offline / full APK `v0.7.0-alpha.1` | 14,485,427 / 14,504,339 B | universal APKs, 4 ABIs |
| `lib/*/libfl_native.so` (4 ABIs) | 5,525,192 B, stored uncompressed | 3-line `dummy::addnumbers` JNI stub; `lib/native/src/main/rust/Cargo.toml` sets no `opt-level`, `lto`, `strip` or `panic` profile, so the binary keeps debug info |
| Stripped LTO `tlm-core` probe, arm64 | 397,856 B (216,438 B DEFLATE) | the whole neural engine is smaller than today's arm64 stub (1,454,320 B) |
| `assets/ime/dict` (compressed in APK) | ~2.57 MiB | includes a redundant `akshar_ne_v1.tsv` (199,424 B compressed) alongside the AKD |
| Arch A | +50,411 B compressed JVM bytecode | Android DEX after R8 `NOT_MEASURED` |
| Arch D | + `s2s.tlmw` 2,585,723 B compressed + direct/meta 6.7 KB + `.so` | `.so` per ABI is stored uncompressed in universal APKs; AAB/ABI splits deliver one ABI |

Size actions independent of this study: add a size-optimized release profile to the native crate (expected to remove most of the 5.52 MB; exact saving `NOT_MEASURED` because only arm64 was built), drop the redundant `akshar_ne_v1.tsv` if nothing reads it, and publish ABI-split APKs alongside the universal ones.

## 11. Runtime memory and CPU budget

| Component | Host measurement | Android |
| :--- | :--- | :--- |
| Akshar JVM heap with AKD | 13.26 MB; Arch A +0.14 MB | `NOT_MEASURED` |
| Akshar warm word latency | p50 0.72 ms / p95 1.88 ms (Nepalipi); Arch A 1.48 / 3.95 ms | `NOT_MEASURED` |
| `v5_tiny` (Rust NEON) | load 177–213 ms; PSS 21.4 MB process total with AKD lexicon (≈7 MB attributable to the network in the prior 147k run); p50 7.7 / p95 19.6 ms | `NOT_MEASURED` |
| `v6_pro` (Rust NEON) | PSS 25.66 MB; p50 14.2 / p95 39.1 ms | `NOT_MEASURED` |
| Pure JVM scalar INT8 port | `v5_tiny` 25.9 ms p50; `v6_pro` 50.3 ms p50 (3.3–3.5× slower than Rust NEON) | `NOT_MEASURED` |

Budget proposal for Track 2 (to verify on devices): ≤ 12 MB incremental PSS, model loaded lazily on first fallback and released on `onTrimMemory`, neural inference off the main thread with the Akshar candidate shown first and replaced only if the neural result arrives within one frame budget, and no neural work in password/incognito fields.

## 12. Kotlin vs. Rust

- **Arch A belongs in Kotlin.** It is plain string and lexicon logic and keeps the single KMP engine for Android, iOS and (via the TypeScript port) the website.
- **Neural inference belongs in Rust.** Measured on the host, Rust NEON is 3.3–3.5× faster than a scalar JVM port, the stripped `.so` is ~400 KB, and Akshar already ships a Rust JNI crate (`lib/native`) whose stub can be replaced. iOS would link the same crate as a static library. A Kotlin/Native or JS/Wasm neural path is not justified at current sizes.
- **Lexicon:** reuse Akshar's AKD in both paths (measured `v5_tiny` + AKD 66.96% vs + 147k 68.43%) instead of shipping a second 4 MB lexicon.

## 13. Strict Offline and privacy

- Arch A and Arch D are pure on-device computation; neither needs `INTERNET`. The offline flavor's manifest is unchanged.
- No model or data download is proposed. If Track 2 ever used a downloadable model, it would belong to the `full` flavor only, behind the ADR-0004 opt-in disclosure.
- Arch D must never run on password, incognito or bypass tokens, and must not log or cache typed text beyond an in-memory LRU of transliteration results cleared with the session.

## 14. Licensing and provenance inventory

| Artifact | License / status | Can Akshar use it? |
| :--- | :--- | :--- |
| `NikitHamal/transliteration` source (`tlm-core`, keys/post/hybrid rules) | MIT | Yes, with notice. Arch A adaptations carry MIT headers; `NOTICE` and `THIRD_PARTY_NOTICES.md` updated. |
| `direct_ne.tsv` (757 aliases) | In the MIT repo; authorship of entries not separately documented | A filtered subset is used (English collisions removed), with attribution. |
| `lex_ne.tsv` (147,014 forms) | In the MIT repo, but contains Nepali Wikipedia artifacts (CC BY-SA 4.0); no source manifest | **Not used.** Share-alike and unknown sources need clarification first. |
| `s2s.tlmw` / ONNX weights | In the MIT repo; no training scripts, data manifest or reproducible build | **Not bundled.** Usable only after provenance is documented and the owner approves. |
| `NikitHamal/Keyboard` | No license (all rights reserved) | **No.** |
| Nepalipi benchmark | MIT code; Aksharantar data CC BY / CC0 | Evaluation only; not committed. |

## 15. F-Droid implications

- Arch A is source code under Apache-2.0 with MIT-attributed adaptations, buildable from source with no blobs, so it is compatible with the F-Droid `offline` build (`tools/fdroid/validate_fdroid.py` passes).
- Pre-trained weights without training scripts and data are treated by F-Droid as non-reproducible binary blobs and would at least draw an anti-feature, or be refused. Track 2 therefore stays out of the F-Droid build until reproducible training (scripts, data manifest, deterministic export) exists, or until Akshar trains its own model from openly licensed data (for example Leipzig CC BY 4.0 and Aksharantar CC BY / CC0).

## 16. Website Akshar Lab parity plan

The Lab runs a TypeScript port of the engine (`website/src/lib/engine/*.ts`) guarded by `parity.test.ts`.

1. Port Arch A rule by rule behind a Lab toggle ("Experimental rules"), reusing the Kotlin test cases from `NikitInspiredEnhancementsTest.kt` as parity fixtures.
2. Port `NepaliGrammarPostProcessor` for the sentence mode first; it is self-contained and benefits Lab sentence conversion most.
3. Do not ship neural weights to the website until Track 2 provenance is resolved; a server-side or Wasm demo would need the same licensing clearance.

## 17. Risks

| Risk | Mitigation |
| :--- | :--- |
| Arch A over-fits Section 9 (in-sample) | Gate promotion on held-out suites (Nepalipi, a new v3 suite) and the existing seed/v2 non-regression limits. |
| Arch A latency (seed p95 6.3 ms > 5 ms CI ceiling) | Profile `canonicalizeOrthography` and compound split; cache skeleton keys; keep opt-in until under budget. |
| Aspiration penalty hurts users who omit `h` | Measure on a chat-style held-out set; make the penalty a tunable sub-flag (already `enableAspirationFidelity`). |
| Neural fallback surprises users (English-like or rare words) | Neural candidates appear only when Akshar is unattested or unsure; English and bypass tokens are never gated. |
| Weight/data provenance | Track 2 blocked on documented provenance and owner approval. |
| Binary/API changes | Explicit 2-argument constructor retained; new types are additive. |

## 18. Prioritized roadmap

| # | Item | Track | Effort | Blocked on |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Add a size-optimized release profile to `lib/native` (strip, LTO, `opt-level="z"`, `panic="abort"`) and measure the APK delta per ABI | Hygiene | S | — |
| 2 | Bring Arch A under the 5 ms p95 budget; add per-feature ablations | 1 | M | — |
| 3 | Grow inflected surface-form coverage from Leipzig CC BY 4.0 corpora into the AKD build (closes much of the `lex_ne.tsv` advantage without its licensing issues) | 1 | M | — |
| 4 | Build a held-out v3 evaluation suite (chat, entities, loanwords) to tune Arch A and gate thresholds | 1/2 | M | — |
| 5 | Enable Arch A by default in all editions, including F-Droid | 1 | S | 2, 4, owner approval |
| 6 | Port Arch A and the grammar post-processor to the website Lab | 1 | M | 5 |
| 7 | Request provenance for `s2s.tlmw` / `lex_ne.tsv` (training scripts, data sources), or train an Akshar-owned `v5_tiny`-class model from open data | 2 | L | owner decision |
| 8 | Replace the `libfl_native` stub with `tlm-core` (INT8 `v5_tiny`, AKD lexicon), confidence-gated, behind a feature flag in the non-F-Droid builds | 2 | L | 1, 7, owner approval |
| 9 | Measure Android PSS, latency, battery and APK/AAB deltas on low/mid/high-end devices | 2 | M | 8 |

## 19. Owner decisions & revised execution status (2026-12-21)

Following review of the initial feasibility report, the project owner established revised priorities (**Accuracy > Responsiveness > Privacy/Offline > CPU/RAM/Battery > Maintainability > APK size**; net +1–2 MB APK delta acceptable after native optimization, up to ~3 MB for substantial accuracy gains) and approved parallel **Architecture A optimization** and **Architecture D experimental development (`v5_tiny` INT8 primary)**. See revised [ADR-0005](../adr/0005-nikit-transliteration-integration.md) for the full decision record.

Implemented on `feat/nikit-transliteration-feasibility` (all production paths still gated off pending Android Studio device validation):
1. **Native optimization (`lib/native`):** Release profile (`opt-level="z"`, LTO, `panic="abort"`, `strip="symbols"`), `exports.map`, and `--gc-sections`/`--strip-all` shrunk ARM64 `libfl_native.so` from 1,454 KB down to **399 KB raw (180 KB compressed)** even with the zero-dependency INT8/INT4 NEON inference runtime compiled in (zero bundled weights).
2. **Arch A latency & modes:** Cut seed `romanized_words.latency.p95_ms` to **3.86 ms** (now passing the ≤ 5.0 ms CI regression gate; Nepalipi 4,092 p95 **3.69 ms**, zero accuracy loss), added `TransliterationMode` (`BILINGUAL_MIXED` vs `NEPALI_ONLY`), and added conservative non-destructive `NepaliGrammarPostProcessor.suggestConservativeCorrections`.
3. **Experimental Arch D async pipeline:** Added KMP `HybridTransliterationCoordinator` + Android `AsyncHybridSuggestionController` (Stage 1 immediate deterministic + Stage 2 debounced cancellable async fallback with bounded LRU cache, lazy load, idle unload, zero main-thread inference).
4. **Independent held-out suite (`benchmarks/datasets/v3_heldout`):** Zero-overlap 178 words + 35 sentences confirming Arch A (+5.06 pp T1) and Arch D `v5_tiny` INT8 + Akshar AKD (+11.24 pp T1 to 93.82%, 77.14% sentence exact, identical to 147k lexicon).
5. **Android Studio profiling suite:** Added `AksharTransliterationProfilingTest.kt`, `benchmarks/tools/android_profile.sh`, and [ANDROID_STUDIO_PROFILING_GUIDE.md](./ANDROID_STUDIO_PROFILING_GUIDE.md).
6. **Akshar-owned model blueprint:** Added [AKSHAR_OWNED_MODEL_TRAINING_PLAN.md](./AKSHAR_OWNED_MODEL_TRAINING_PLAN.md).

**Remaining gates before merging to `main` or enabling in production:**
- Physical Android Studio device measurements (APK/AAB size across ABIs, Android PSS, warm/sustained latency, CPU, battery, thermal).
- Weight/dataset provenance clarification with upstream or completion of an Akshar-owned open training run before bundling any weights (official F-Droid remains weight-free unless reproducible-from-source compliance is verified).
