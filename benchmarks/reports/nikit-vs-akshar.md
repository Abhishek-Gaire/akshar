# Akshar vs. NikitHamal/transliteration — Reproducible Comparison

> [!IMPORTANT]
> **Provenance notice.** Every number below was measured on a **Raspberry Pi 5 host (4× ARM Cortex-A76 @ 2.4 GHz, 7.8 GiB RAM, Linux 6.8.0-1068-raspi aarch64)** with OpenJDK 17.0.21.1 (Temurin), rustc 1.100.1, Node.js 22.22.0 and Python 3.12.3, on branch `feat/nikit-transliteration-feasibility` (based on `main` `b1791e65`, engine `0.7.0-alpha.1`). **No Android device or emulator was available**: every Android on-device metric (PSS, battery, cold start, frame time, DEX size after R8) is `NOT_MEASURED`. Host latencies are *indicative only* and are not Android numbers.
>
> Upstream reference: [`NikitHamal/transliteration`](https://github.com/NikitHamal/transliteration) at commit `a555f6d3eb253aa35449f85121d07bf9aeda4722` (MIT). External benchmark: [`Nepalipi/transliteration-benchmark`](https://github.com/Nepalipi/transliteration-benchmark) at commit `bdaf9dba5a69fa4456e3b23a471e81bca065db26` (MIT code; Aksharantar data CC BY / CC0). No model weights, APKs or third-party datasets are committed to this repository.

Related: [Feasibility study](../../docs/research/NIKIT_TRANSLITERATION_FEASIBILITY.md) · [ADR-0005](../../docs/adr/0005-nikit-transliteration-integration.md) · [Comparison tool](../tools/compare_nikit_akshar.py)

---

## 1. Variants

| Label | What it is | Lexicon | Extra shipped payload (DEFLATE-6, vs. current APK) |
| :--- | :--- | :--- | ---: |
| **Current Akshar** (`akshar_current`) | `RomanizedNepaliTransliterator` with default `TransliterationEnhancementConfig.DISABLED` (byte-identical to `0.7.0-alpha.1`, see §7) | Akshar AKD 136,940 words + SCOWL English | 0 |
| **Akshar Enhanced PoC — Arch A** (`akshar_archA`) | `TransliterationEnhancementConfig.ARCHITECTURE_A` (model-free rules: elongation/chat normalization, curated aliases, orthographic snap, enhanced morphology, compound split, `jn` lattice fix, aspiration fidelity) | same | +50,411 B JVM bytecode (upper bound; Android DEX after R8 `NOT_MEASURED`) |
| **Upstream reference** (`nikit_v6pro_ref`) | upstream `tlm-core` `Engine::suggest` with `v6_pro` INT8 weights (`d=256, 6+2 layers`) and upstream `lex_ne.tsv` | Nikit 147,014 surface forms | 6,021,624 B (weights 5,055,654 + lexicon 742,797 + direct/meta 6,735 + stripped arm64 `.so` 216,438) |
| **Tiny neural** (`v5tiny_int8`) | upstream `tlm-core` with `v5_tiny` INT8 weights (`d=192, 5+2 layers`) | **Akshar AKD** (reused) | 2,808,896 B (weights 2,585,723 + direct/meta 6,735 + `.so` 216,438) |
| **Tiny neural INT4** (`v5tiny_int4sim`) | same, weights re-quantized to per-tensor INT4 in-process (simulation) | Akshar AKD | ≈1,886,347 B (packed INT4 **estimate** 1,663,174 B raw + direct/meta + `.so`; compressed INT4 file `NOT_MEASURED`) |
| **Hybrid — Arch D** (`archD_g*`) | Arch A first; neural `v5_tiny` INT8 fallback when Akshar's top-1 is **not** verbatim English/bypass **and** is either unattested in the lexicon or has softmax confidence `< g` | Akshar AKD (shared) | Arch A + 2,808,896 B |
| Distilled engine (B1/B2) | prior-session distillation probes (3k-pair lookup / 8k char-3gram reranker) | Akshar AKD | 28 KB / 33 KB |

The neural rows use upstream's own Rust engine (`tlm-core`, NEON) driven by a local measurement harness (not committed because it vendors upstream sources); Akshar rows use [`benchmarks/tools/jvm/AksharHybridRunner.java`](../tools/jvm/AksharHybridRunner.java) and `AksharBenchmarkCli`.

## 2. Word suites — Top-k, CER and slices

Scored with [`compare_nikit_akshar.py`](../tools/compare_nikit_akshar.py) using the Nepalipi convention for every suite (NFC, de-duplicate, first five, any accepted reference; CER = first output vs. closest reference). The scorer reproduces the official `score.mjs` exactly (e.g. `v6_pro` public-full 2,836/4,092 = 69.31%, CER 7.54%).

### 2.1 `0.1.0-seed` — 120 words (Akshar-curated, everyday)

| Variant | Top-1 | Top-3 | Top-5 | CER | Code-switch | Diacritic/conjunct | Top-1 %/KiB | Top-1 %/ms |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | **99.17%** | 100.00% | 100.00% | 0.46% | 100.00% | 100.00% | 0.0447 | 58.13 |
| Akshar Arch A | **99.17%** | 100.00% | 100.00% | 0.46% | 100.00% | 100.00% | 0.0437 | 36.36 |
| Nikit `v6_pro` (raw `suggest`) | 85.83% | 86.67% | 86.67% | 20.89% | 0.00% | 100.00% | 0.0146 | `NOT_MEASURED` |
| Nikit `v6_pro` (upstream conversational mode, saved) | 92.50% | — | 93.33% | — | 50.00% EngPres | — | — | — |
| `v5_tiny` INT8 + AKD | 84.17% | 86.67% | 86.67% | 21.57% | 0.00% | 97.78% | 0.0170 | 12.35 |
| `v5_tiny` INT4-sim + AKD | 82.50% | 86.67% | 86.67% | 22.22% | 0.00% | 97.78% | 0.0203 | `NOT_MEASURED` |
| **Arch D, g = 0** | **99.17%** | 100.00% | 100.00% | 0.46% | 100.00% | 100.00% | 0.0198 | 36.36 |
| Arch D, g = 0.5 | 99.17% | 100.00% | 100.00% | 0.46% | 100.00% | 100.00% | 0.0198 | 31.16 |
| Arch D, g = 0.8 | 97.50% | 100.00% | 100.00% | 1.08% | 100.00% | 97.78% | 0.0195 | 19.02 |

### 2.2 `0.2.0-expanded` (`v2_realworld`) — 270 words

| Variant | Top-1 | Top-3 | Top-5 | CER | Code-switch (45) | Proper noun (40) | Unknown word (22) | User-correction rate |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | 98.52% | 99.63% | 100.00% | 0.49% | 100.00% | 100.00% | 100.00% | 1.48% |
| Akshar Arch A | **98.89%** | 99.63% | 100.00% | 0.42% | 100.00% | 100.00% | 100.00% | 1.11% |
| Nikit `v6_pro` (raw `suggest`) | 78.52% | 80.74% | 81.48% | 24.96% | 0.00% | 95.00% | 95.45% | 21.48% |
| Nikit `v6_pro` (conversational, saved) | 82.22% | — | 85.19% | — | 22.22% EngPres | — | — | — |
| `v5_tiny` INT8 + AKD | 77.78% | 80.74% | 81.11% | 25.09% | 0.00% | 92.50% | 95.45% | 22.22% |
| `v5_tiny` INT4-sim + AKD | 76.67% | 80.37% | 81.11% | 25.45% | 0.00% | 92.50% | 90.91% | 23.33% |
| **Arch D, g = 0** | **98.89%** | 99.63% | 100.00% | 0.42% | 100.00% | 100.00% | 100.00% | 1.11% |
| Arch D, g = 0.5 | 98.15% | 98.89% | 100.00% | 0.49% | 100.00% | 100.00% | 100.00% | 1.85% |
| Arch D, g = 0.8 | 95.19% | 98.15% | 100.00% | 1.26% | 100.00% | 95.00% | 95.45% | 4.81% |

"Unknown word" = items whose every Devanagari reference is absent from the Akshar AKD lexicon.

### 2.3 Section 9 targeted cases — 56 words

> [!WARNING]
> Section 9 was authored during this study **from known failure modes**, and the Arch A rules were developed against these exact inputs (e.g. the `rajniti` alias and the aspiration penalty). Arch A / Arch D results here are **in-sample regression evidence, not generalization**.

| Variant | Top-1 | Top-3 | Top-5 | CER | Code-switch + bypass (9) | Diacritic/conjunct (25) | Unknown word (13) |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | 75.00% (42/56) | 87.50% | 89.29% (50/56) | 8.81% | 100.00% | 72.00% | 15.38% |
| Akshar Arch A | 98.21% (55/56) | 98.21% | 98.21% | 0.52% | 100.00% | 96.00% | 92.31% |
| Nikit `v6_pro` (raw `suggest`) | 83.93% (47/56) | 83.93% | 83.93% | 24.55% | 11.11% | 96.00% | 100.00% |
| `v5_tiny` INT8 + AKD | 82.14% | 83.93% | 83.93% | 22.94% | 11.11% | 92.00% | 100.00% |
| `v5_tiny` INT4-sim + AKD | 80.36% | 83.93% | 83.93% | 22.94% | 11.11% | 92.00% | 100.00% |
| **Arch D, g = 0** | 100.00% | 100.00% | 100.00% | 0.00% | 100.00% | 100.00% | 100.00% |
| Arch D on *current* Akshar, g = 0 | 89.29% | 94.64% | 96.43% | 3.62% | 100.00% | 88.00% | 76.92% |

A prior-session figure of 49/56 (87.5%) for `v6_pro` could not be re-derived because its raw predictions were not saved; the measured raw-`suggest()` figure is 47/56. `v6_pro` mangles `https://projectakshar.org` and `user@example.com` and transliterates `office`, `meeting`, `deadline`, `weekend`, `github`, `whatsapp`.

### 2.4 Nepalipi public words — 4,092 (Aksharantar test split; ~half named entities)

| Variant | Top-1 | Top-3 | Top-5 | CER | frequent-2000 T1/T5 | entities-2000 T1/T5 | Proper noun T1 | Diacritic/conjunct T1 | Unknown word T1 (3,027) |
| :--- | ---: | ---: | ---: | ---: | :---: | :---: | ---: | ---: | ---: |
| Current Akshar (EN+NE) | 36.34% | 45.23% | 48.92% | 35.24% | 60.55 / 72.25 | 11.45 / 25.05 | 11.37% | 37.48% | 23.89% |
| Current Akshar (Nepali-only) | 37.49% | 45.48% | 49.19% | 25.40% | 60.90 / 72.30 | 13.45 / 25.55 | 13.38% | — | 24.35% |
| Akshar Arch A (EN+NE) | 40.49% | 49.85% | 53.52% | 33.04% | 68.35 / 79.05 | 11.80 / 27.00 | 11.72% | 42.52% | 29.70% |
| Akshar Arch A (Nepali-only) | 41.74% | 50.20% | 53.86% | 22.91% | 68.70 / 79.10 | 13.95 / 27.65 | 13.88% | — | 30.29% |
| Nikit `v6_pro` + 147k lex (**reference**) | **69.31%** | 84.26% | **87.61%** | **7.54%** | 84.50 / 95.80 | 53.70 / 79.30 | 53.61% | 70.68% | 65.38% |
| Nikit `v6_pro` + AKD | 66.74% | 82.60% | 87.12% | 8.21% | — | — | — | — | — |
| `v5_tiny` INT8 + 147k lex | 68.43% | 84.04% | 86.97% | 7.76% | 83.95 / 95.60 | 52.45 / 78.30 | — | — | — |
| `v5_tiny` INT8 + AKD | 66.96% | 82.26% | 86.27% | 8.17% | 84.35 / 95.40 | 49.10 / 77.10 | 49.05% | 69.10% | 60.39% |
| `v5_tiny` INT4-sim + AKD | 65.15% | 81.16% | 85.24% | 8.62% | 82.60 / 95.10 | 47.15 / 75.30 | 47.09% | 66.81% | 58.34% |
| `v5_tiny` INT4-sim + 147k lex | 67.64% | 83.06% | 86.00% | 7.93% | — | — | — | — | — |
| `v6_pro` INT4-sim + 147k lex | 59.14% | 81.16% | 85.36% | 14.98% | — | — | — | — | — |
| `v5_tiny` Gated(200, 5×) + 147k | 67.77% | 83.43% | 86.36% | 7.99% | — | — | — | — | — |
| `v5_tiny` Gated(50, 3×) + 147k | 67.01% | 82.50% | 85.44% | 8.34% | — | — | — | — | — |
| Nikit rules-only + Akshar AKD | 27.03% | 33.38% | 34.58% | 61.88% | — | — | — | — | — (1,993 empty) |
| Nikit rules-only + 147k lex | 38.88% | 46.48% | 47.53% | 50.96% | — | — | — | — | — (1,634 empty) |
| Distilled B2 (8k char-3gram rerank) | 37.10% | 45.63% | 49.19% | 25.62% | — | — | — | — | — |
| **Arch D (EN+NE), g = 0** | 51.81% | 62.71% | 65.32% | 26.57% | 81.00 / 91.05 | 21.60 / 38.85 | 21.54% | 54.27% | 44.17% |
| **Arch D (EN+NE), g = 0.5** | 56.31% | 68.30% | 70.16% | 24.35% | 83.15 / 92.50 | 28.55 / 47.20 | 28.51% | 56.73% | 49.03% |
| Arch D (EN+NE), g = 0.8 | 56.94% | 69.77% | 71.33% | 24.18% | — | — | 29.41% | 56.98% | 49.98% |
| **Arch D (Nepali-only), g = 0.5** | 65.84% | 79.74% | 81.16% | 8.64% | 84.15 / 93.50 | 47.00 / 68.65 | 46.94% | — | 58.94% |
| Arch D (Nepali-only), g = 0.8 | 66.89% | 81.74% | 82.89% | 8.20% | 84.55 / 94.20 | 48.75 / 71.45 | 48.70% | — | 60.39% |

Why Arch D (EN+NE) trails `v5_tiny` alone on Nepalipi: Nepalipi expects English loanwords and foreign names in Devanagari (`scottish` → `स्कटिश`), while Akshar's production contract keeps known English verbatim (835/4,092 Nepalipi inputs return a verbatim English top-1), and the gate also keeps lexicon-attested but wrong readings. Arch D in Nepali-only mode removes the first effect. Neither effect exists on the Akshar suites, where English preservation is a hard requirement.

## 3. Sentence suites — exact match, WER, CER

Context-aware token-by-token typing (previous/previous-previous Nepali word), default choices accepted, periods → danda for Nepalipi. Arch D gates per token.

| Variant | Nepalipi 120 long sentences (2,634 tokens) Exact / WER / CER | `seed` 30 sentences Exact / WER / CER | `v2` 65 sentences Exact / WER / CER |
| :--- | :--- | :--- | :--- |
| Current Akshar (EN+NE) | 1.67% / 18.11% / 5.67% | **100.00% / 0.00% / 0.00%** | **98.46% / 0.34% / 0.13%** |
| Current Akshar (Nepali-only) | 1.67% / 17.62% / 4.68% | — | — |
| Akshar Arch A | 3.33% / 16.86% / 5.08% | 100.00% / 0.00% / 0.00% | 98.46% / 0.34% / 0.13% |
| Akshar Arch A + grammar post-processor | 3.33% / 16.48% / 5.01% | 100.00% / 0.00% / 0.00% | 98.46% / 0.34% / 0.13% |
| Akshar Arch A + grammar (Nepali-only) | 4.17% / 15.95% / 3.98% | — | — |
| Nikit `v6_pro` editor mode (saved, official scorer) | **12.50% / 11.09% / 2.34%** | 60.00% / 11.19% WER | 43.08% / 23.47% WER |
| Nikit `v6_pro` word composition (saved) | 13.33% / 12.98% / 2.36% | — | — |
| `v5_tiny` + 147k word composition (saved) | 10.83% / 14.20% / 2.73% | — | — |
| `v5_tiny` + AKD word composition | 6.67% / 16.40% / 3.45% | 60.00% / 17.36% / 14.64% | 40.00% / 23.31% / 19.91% |
| **Arch D + grammar, g = 0** | 5.83% / 15.83% / 4.70% (16.82% tokens → neural) | 100.00% / 0.00% / 0.00% (2.78%) | 96.92% / 0.68% / 0.20% (2.70%) |
| **Arch D + grammar, g = 0.5** | 8.33% / 14.62% / 4.23% (27.75%) | 90.00% / 2.08% / 0.41% (6.94%) | 93.85% / 1.35% / 0.33% (4.05%) |
| Arch D + grammar, g = 0.8 | 5.83% / 16.97% / 4.75% (54.56%) | 86.67% / 3.47% / 0.95% (33.33%) | 76.92% / 6.08% / 1.54% (30.41%) |
| **Arch D + grammar (Nepali-only), g = 0.5** | 10.83% / 13.10% / 2.67% (28.82%) | — | — |

> **Correction to prior-session figures.** The earlier Akshar Nepalipi sentence numbers (20.39% WER / 6.05% CER prod; 19.89% / 5.06% Nepali-only) were produced by a driver that did not map stand-alone `.` tokens to danda. The official scorer reproduces those numbers from the saved files, but they measure the driver bug, not the engine. Corrected figures are in the table above.

## 4. Latency and memory (host only)

Single-threaded, warm, per word. Akshar = JVM 17 (C2-compiled), uncached. Neural = upstream Rust `tlm-core` with NEON, uncached (`--profile`). Arch D "blended" = Akshar latency + neural latency for gated words (sequential worst case).

| Engine | Suite | p50 | p95 | p99 | mean | Neural fallback |
| :--- | :--- | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | Nepalipi 4,092 | 0.72 ms | 1.88 ms | 3.47 ms | 0.88 ms | — |
| Akshar Arch A | Nepalipi 4,092 | 1.48 ms | 3.95 ms | 6.34 ms | 1.77 ms | — |
| Current Akshar | seed 120 / v2 270 | 1.57 / 1.33 ms | 3.62 / 4.26 ms | — | 1.71 / 1.73 ms | — |
| Akshar Arch A | seed 120 / v2 270 | 2.61 / 2.17 ms | 6.31 / 7.74 ms | — | 2.73 / 2.72 ms | — |
| `v5_tiny` INT8 (Rust NEON, AKD) | Nepalipi 4,092 | 7.67 ms | 19.61 ms | 34.95 ms | 9.60 ms | 100% |
| `v5_tiny` INT8 (Rust NEON, AKD) | seed / v2 / Section 9 | 5.08 / 5.26 / 7.52 ms | 15.78 / 14.44 / 19.15 ms | — | 6.81 / 6.79 / 9.23 ms | 100% |
| `v6_pro` INT8 (Rust NEON, 147k), prior session | 500 stratified | 14.19 ms | 39.05 ms | 60.28 ms | — | 100% |
| **Arch D, g = 0** | Nepalipi 4,092 (EN+NE) | 2.63 ms | 20.59 ms | 34.50 ms | 7.25 ms | 45.33% |
| Arch D, g = 0.5 | Nepalipi 4,092 (EN+NE) | 7.13 ms | 21.08 ms | 35.83 ms | 8.28 ms | 60.31% |
| Arch D, g = 0.5 | Nepalipi 4,092 (Nepali-only) | 8.38 ms | 22.05 ms | 36.00 ms | 9.86 ms | 78.18% |
| **Arch D, g = 0** | seed / v2 / Section 9 | 2.61 / 2.20 / 3.25 ms | 6.30 / 8.78 / 19.74 ms | — | 2.73 / 2.95 / 6.32 ms | 0% / 2.96% / 21.43% |
| Arch D, g = 0.5 | seed / v2 / Section 9 | 2.67 / 2.31 / 3.36 ms | 8.83 / 10.50 / 19.74 ms | — | 3.18 / 3.81 / 6.55 ms | 10.0% / 18.15% / 26.79% |
| Pure-JVM scalar INT8 port (prior session) | `v5_tiny` / `v6_pro` | 25.9 / 50.3 ms | 26.6 / 55.6 ms | — | — | — |

Running-prose token gate rates (Nepalipi 2,634 tokens, with context): 16.82% (g = 0), 27.75% (g = 0.5), 54.56% (g = 0.8). The prior-session prose run with an LRU cache plus `Gated(200, 5×)` reached p50 0.014 ms / p95 9.19 ms / mean 1.84 ms (64.1% of tokens skipped the network).

| Memory / startup (host) | Value |
| :--- | :--- |
| Akshar JVM heap after AKD load (`AksharBenchmarkCli`) | 13.26 MB current → 13.40 MB Arch A (+0.14 MB) |
| Akshar JVM cold start incl. AKD parse (runner) | 0.89–1.03 s current, 0.94–1.07 s Arch A (JVM, not Android) |
| `v5_tiny` + AKD (Rust process) | load 177–213 ms; PSS 21.4 MB after load (process total, incl. lexicon) |
| `v5_tiny` + 147k lex, prior session | PSS 22.84 MB (≈7.1 MB attributable to the network over a 15.7 MB lexicon process) |
| `v6_pro` + 147k lex, prior session | PSS 25.66 MB (≈10 MB network) |
| Android PSS / battery / frame time | `NOT_MEASURED` |

## 5. Size

| Item | Raw | DEFLATE-6 / in-APK |
| :--- | ---: | ---: |
| Current offline APK `v0.7.0-alpha.1` | 14,485,427 B | — |
| Current full APK `v0.7.0-alpha.1` | 14,504,339 B | — |
| Old `lib/*/libfl_native.so` (4 ABIs, stored uncompressed) — 3-line `dummy::addnumbers` stub | 5,525,192 B (arm64: 1,454,320 B) | stored (method 0) |
| **Optimized `libfl_native.so` (arm64-v8a, THIS BRANCH — includes full INT8/INT4 NEON transformer + JNI bridge, `opt-level="z"`, LTO, `panic="abort"`, `exports.map`, `--gc-sections`, `--strip-all`)** | **398,840 B (389.5 KiB)** | **180,462 B (176.2 KiB)** *(other ABIs measured in Android CI)* |
| `akshar_ne_v1.akd` / `akshar_ne_v1.tsv` / `akshar_en_v1.tsv` / `data.json` | 4,357,258 / 1,331,586 / 843,718 / 843,145 B | 2,065,568 / 199,424 / 207,033 / 204,975 B |
| Arch A JVM bytecode delta (`nepali-linguistics-jvm.jar`) | +121,338 B | +50,411 B (Android DEX/R8 `NOT_MEASURED`) |
| `v5_tiny` `s2s.tlmw` (INT8) — *not bundled* | 3,108,454 B | 2,585,723 B |
| `v5_tiny` INT4 packed (`TLW4` estimate) — *not bundled* | 1,663,174 B | ~1,369,357 B |
| `v6_pro` `s2s.tlmw` (INT8) — *not bundled* | 6,089,174 B | 5,055,654 B |
| Nikit `lex_ne.tsv` (147,014 words; 29,238 overlap with AKD) — *not needed* | 4,057,945 B | 742,797 B |

> **Net APK impact after native-library optimization:** Reclaiming ~1.05 MB raw on `arm64-v8a` (~3.9–4.0 MB across all 4 ABIs stored uncompressed in universal APKs) means even an optional future `v5_tiny` INT8 fallback (+2.59 MB compressed weights, zero duplicate lexicon) yields a **smaller universal APK than v0.7.0** and only **+1.5 to +2.6 MB** net download delta on a single-ABI Play Store AAB—within the owner's revised 1–2 MB target (up to ~3 MB acceptable).

## 5b. Revised Phase Results — Optimized Arch A Latency & Independent Held-Out Suite (`v3_heldout`)

### Architecture A Latency Optimization (Zero Accuracy Loss)

Bounding `canonicalizeOrthography` to the top-8 non-exact candidates, short-circuiting dominant core entries, precomputing `NepaliPhonetics.precomputeFineKey` once per token, and skipping redundant alternate-probe rescans and enhanced morphology on explicit/exact matches eliminated the previous `6.3 ms` seed-p95 regression:

| Suite (`AksharBenchmarkCli` / `AksharHybridRunner`, 136,940 AKD words) | Baseline p95 | Previous Arch A p95 | **Optimized Arch A p95** | Top-1 Accuracy |
| :--- | ---: | ---: | ---: | ---: |
| `0.1.0-seed` `romanized_words` (`check_regression.py` CI gate ≤ 5.0 ms) | 4.502 ms | 6.30–7.30 ms (FAIL) | **3.859 ms (PASS)** (`prefix_p95 = 1.06 ms`) | 99.17% (unchanged) |
| `Nepalipi` 4,092 public words (`AksharHybridRunner`) | 1.88 ms | 3.95 ms | **3.690 ms** (mean 1.65 ms, p50 1.29 ms) | **40.49% / 53.52% T5** (bit-identical) |
| `v3_heldout` 178 zero-overlap words (`AksharHybridRunner`) | 4.25 ms | 13.52 ms | **8.893 ms** (mean 2.75 ms, p50 1.65 ms) | **87.64% / 94.38% T5** |

### Independent Zero-Overlap Held-Out Benchmark (`benchmarks/datasets/v3_heldout`)

Constructed with programmatically enforced **zero input overlap** against `seed-v1`, `v2_realworld`, Section 9 (56 cases), and `DirectNepaliAliasesData.kt` (592 aliases): **178 words** (42 colloquial chat, 39 inflected morphology, 31 Nepali geography/entities, 40 formal conjuncts, 22 English code-switching, 4 bypass tokens) + **35 real-world sentences**.

| Variant | Overall T1 | Overall T3 | Overall T5 | Nepali-only T1 (152w) | Chat T1 (42w) | Morph T1 (39w) | Entities T1 (31w) | Eng/Bypass (26w)* | Word CER | Gate % |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| **Current Akshar v0.7.0** | 82.58% | 89.33% | 91.01% | 82.89% | 61.90% | 84.62% | 90.32% | 80.77% | 7.33% | — |
| **Arch A Opt (Bilingual)** | **87.64%** | 92.70% | 94.38% | **88.82%** | 66.67% | **94.87%** | **100.00%** | 80.77% | 5.21% | 0% |
| Arch A Opt (`NEPALI_ONLY`) | 78.09% | 83.15% | 84.83% | 88.82% | 66.67% | 94.87% | 100.00% | 15.38% (bypass only) | 15.54% | 0% |
| `v5_tiny` INT8 + Akshar AKD (raw) | 78.65% | 83.15% | 84.27% | 92.11% | 76.19% | 97.44% | 96.77% | 0.00% | 17.82% | 100% |
| `v5_tiny` INT4 + Akshar AKD (raw) | 80.34% | 82.58% | 83.71% | 94.08% | 85.71% | 97.44% | 96.77% | 0.00% | 17.67% | 100% |
| `v6_pro` INT8 + 147k Lex (raw) | 79.21% | 82.58% | 83.15% | 92.76% | 78.57% | 97.44% | 100.00% | 0.00% | 17.82% | 100% |
| **Arch D (`v5_tiny` INT8 + AKD, OOV-only)** | **91.57%** | 95.51% | 96.07% | 93.42% | 80.95% | 97.44% | 100.00% | 80.77% | 4.18% | **20.2%** |
| **Arch D (`v5_tiny` INT8 + AKD, f200/c0.5)** | **93.82%** | **96.63%** | **97.19%** | **96.05%** | **88.10%** | **97.44%** | **100.00%** | 80.77% | **3.52%** | **32.0%** |
| Arch D (`v5_tiny` INT8 + 147k Lex, f200/c0.5) | **93.82%** | 97.19% | **97.19%** | 96.05% | 88.10% | 97.44% | 100.00% | 80.77% | 3.52% | 32.0% |
| Arch D (`v5_tiny` INT4 + AKD, OOV-only) | 93.26% | 94.94% | 96.07% | 95.39% | 88.10% | 97.44% | 100.00% | 80.77% | 3.96% | 20.2% |
| Arch D (`v5_tiny` INT4 + AKD, f200/c0.5) | 95.51% | 96.07% | 96.63% | 98.03% | 95.24% | 97.44% | 100.00% | 80.77% | 3.37% | 32.0% |

*\*Note on the 80.77% (21/26) English/bypass column: Akshar preserved 100% (21/21) of SCOWL-attested English words and bypass tokens; the 5 misses (`kubernetes`, `docker`, `gradle`, `backend`, `frontend`) are modern developer terms absent from the older SCOWL `akshar_en_v1.tsv` dictionary.*

**`v3_heldout` 35 Real-World Sentences:**

| Variant | Exact Match | Word Error Rate (WER) | Char Error Rate (CER) | Neural Gate % (of 228 tokens) |
| :--- | ---: | ---: | ---: | ---: |
| Current Akshar v0.7.0 | 62.86% (22/35) | 8.33% | 4.36% | 0.0% |
| Arch A Opt + Conservative Grammar | 68.57% (24/35) | 6.58% | 4.00% | 0.0% |
| **Arch D (`v5_tiny` INT8 + AKD, OOV-only)** | **74.29% (26/35)** | **5.70%** | 3.85% | **4.82%** (11/228) |
| **Arch D (`v5_tiny` INT8 + AKD, gate 0.5)** | **77.14% (27/35)** | 6.14% | **3.56%** | **12.72%** (29/228) |
| Arch D (`v5_tiny` INT4 + AKD, OOV-only) | 71.43% (25/35) | 6.14% | 4.00% | 4.82% (11/228) |
| Arch D (`v5_tiny` INT4 + AKD, gate 0.5) | 77.14% (27/35) | 6.14% | 3.71% | 12.72% (29/228) |

**Key empirical takeaways:**
1. **Reusing Akshar's AKD matches Nikit's 147k lexicon identically** (`93.82% T1 / 97.19% T5`) on `v3_heldout` — no duplicate lexicon is needed.
2. **`v5_tiny` INT8 is retained as primary experimental fallback over INT4:** INT8 outperforms INT4 on Nepalipi 4,092 (+0.79 pp T1 / +0.97 pp T5), on `v3_heldout` Top-3/Top-5 recall and sentence WER/CER, and runs directly on hardware ARM64 NEON INT8 instructions without nibble unpacking. INT4 (`TLW4`) remains implemented in Rust as a compact alternative.
3. **Minimal neural invocation rate:** In natural running sentences (`v3_heldout`), only **4.82%–12.72%** of tokens require Stage 2 neural inference; 87–95% finish instantaneously in Stage 1.

## 6. Accuracy-efficiency summary (Nepalipi 4,092 public words)

| Variant | Top-1 | Δ vs current (pp) | Relative gain | Top-1 % per KiB of linguistic payload | Top-1 % per ms (mean) |
| :--- | ---: | ---: | ---: | ---: | ---: |
| Current Akshar | 36.34% | — | — | 0.0164 | 41.20 |
| Akshar Arch A | 40.49% | +4.15 | +11.4% | 0.0179 | 22.83 |
| `v5_tiny` INT8 + AKD | 66.96% | +30.62 | +84.3% | 0.0135 | 6.98 |
| Nikit `v6_pro` reference | 69.31% | +32.97 | +90.7% | 0.0118 | `NOT_MEASURED` |
| Arch D (EN+NE), g = 0.5 | 56.31% | +19.97 | +55.0% | 0.0112 | 6.80 |

Payload for the KiB column is the compressed Nepali+English linguistic payload each variant would ship (Akshar AKD + English TSV = 2,272,601 B baseline). Lower %/KiB for neural variants reflects ~2.8 MB of weights buying ~20–30 pp.

## 7. Backward compatibility of the PoC

- `RomanizedNepaliTransliterator()` and the 2-argument constructor (kept explicitly for JVM binary compatibility and Swift/Objective-C callers) default to `TransliterationEnhancementConfig.DISABLED`.
- With `DISABLED`, predictions are **byte-identical** to `0.7.0-alpha.1`: 0 differences on `0.1.0-seed` (215 items) and `0.2.0-expanded` (490 items) against the saved v0.7.0 runs, and 0 differences on all 4,092 Nepalipi words. `check_regression.py` against `ci_baseline.json` passes with +0.00 pp on every gated metric.
- After hot-path optimization (top-8 orthographic snapping, precomputed fine keys, skipping redundant alternate-probe/morphology work on explicit/exact matches), Arch A `romanized_words.latency.p95_ms` on the seed suite dropped to **3.859 ms** (**PASSING** the ≤ 5.0 ms CI regression gate; `Nepalipi` 4,092 p95 **3.69 ms**, mean 1.65 ms). Arch A and Arch D remain opt-in (`DISABLED` / `enabled = false`) pending physical Android Studio device profiling.

## 8. Reproduction

```bash
export NIKIT=/path/to/NikitHamal/transliteration      # commit a555f6d3eb253aa35449f85121d07bf9aeda4722
export NEPALIPI=/path/to/Nepalipi/transliteration-benchmark  # commit bdaf9dba5a69fa4456e3b23a471e81bca065db26

# 1. Engine tests and JVM jar
./gradlew -Pakshar.kmpOnly=true :core:nepali-linguistics:jvmTest :core:nepali-linguistics:jvmJar --no-daemon

# 2. Akshar suites through the CI CLI (current vs. Arch A vs. Arch A + grammar)
CP=core/nepali-linguistics/build/libs/nepali-linguistics-jvm.jar:<kotlin-stdlib-2.3.20.jar>:<kotlinx-serialization-{core,json}-jvm-1.11.0.jar>
for SUITE in benchmarks/datasets benchmarks/datasets/v2_realworld; do
  java -cp "$CP" org.akshar.linguistics.benchmark.AksharBenchmarkCli --suite-dir $SUITE \
    --ne-akd app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd \
    --en-dict app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv \
    --predictions-out out/preds.jsonl --device-info-out out/device.json \
    --enhanced-rules true --apply-grammar true          # omit both flags for the current engine
  python3 benchmarks/tools/evaluate.py --datasets-dir $SUITE --predictions out/preds.jsonl --format markdown
done

# 3. Word lists through the Akshar runner (flags: --enhanced, --no-english, --grammar, --danda, --gate-conf)
javac -cp "$CP" -d out benchmarks/tools/jvm/AksharHybridRunner.java
java -cp "$CP:out" AksharHybridRunner --akd app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd \
  --en app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv --enhanced \
  --words nepalipi_words.txt --words-out out/ak_enh_pw.tsv

# 4. Neural outputs: upstream tlm-core Engine::suggest (5 candidates per word), one TSV row per input,
#    with the v5_tiny weights and Akshar's AKD exported as a word<TAB>freq lexicon; per-word latency file.

# 5. Compose Arch D and score
python3 benchmarks/tools/compare_nikit_akshar.py hybrid --akshar out/ak_enh_pw.tsv --neural out/v5t_pw.tsv \
  --neural-latency out/v5t_pw.lat --gate-conf 0.5 --out out/hyb_pw.tsv --stats-out out/hyb_pw.json
python3 benchmarks/tools/compare_nikit_akshar.py words --suite nepalipi:$NEPALIPI/data/word-cases.json \
  --baseline current --pred current=out/ak_base_pw.tsv --pred archA=out/ak_enh_pw.tsv \
  --pred v5tiny=out/v5t_pw.tsv --pred archD=out/hyb_pw.tsv --format markdown
python3 benchmarks/tools/compare_nikit_akshar.py sentences --suite nepalipi:$NEPALIPI/data/sentence-cases.json \
  --hyp current=out/s_np_base.txt --hyp archD=out/s_np_hyb.txt
node $NEPALIPI/score.mjs predictions.json            # official cross-check (matches compare_nikit_akshar.py)
```
