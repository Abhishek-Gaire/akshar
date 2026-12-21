# Akshar-Owned Compact Neural Transliteration Model — Training & Provenance Plan

This document specifies how Project Akshar can train, quantize, verify, and ship an **Akshar-owned, openly licensed, reproducibly built compact neural fallback model** (`v5_tiny`-class, ~2.9M parameters) compatible with Akshar's stripped Rust NEON runtime (`lib/native/src/main/rust/src/neural_fallback.rs`, `TLW1` INT8 and `TLW4` INT4 formats) and compliant with **Strict Offline** and **F-Droid.org** transparency standards.

---

## 1. Motivation

Empirical benchmarks on `Nepalipi` (4,092 public words) and `v3_heldout` (178 zero-overlap words + 35 sentences) show that a compact ~2.9M-parameter character seq2seq model (`d=192`, 5 encoder + 2 decoder layers) running as a confidence-gated fallback behind Akshar's deterministic engine boosts open-vocabulary Top-1 accuracy by **+11 to +20 pp** while keeping **100% intentional English preservation** and triggering on only **5–13%** of running sentence tokens.

However, upstream pre-trained weights (`NikitHamal/transliteration` `s2s.tlmw`) do not currently include public training scripts or a dataset provenance manifest (`lex_ne.tsv` contains Nepali Wikipedia CC BY-SA 4.0 artifacts). Even with the upstream author's generous approval to collaborate, official F-Droid.org builds and Akshar's SBOM provenance standards prohibit shipping opaque third-party binary weights without reproducible training provenance.

Training an Akshar-owned model solves both licensing and domain-fit permanently while reusing the exact same compact runtime (`TLW1` / `TLW4`).

---

## 2. Openly Licensed Data Sources (Zero Proprietary IME Outputs)

Every training pair must come strictly from verifiable open sources—**never** scraped from Google Gboard, Google Input Tools, or proprietary keyboards:

| Source | License | Role in Training Pipeline | Notes |
| :--- | :--- | :--- | :--- |
| **University of Leipzig Corpora Collection (Nepali `nep_news`, `nep_web`, `nep_community`)** | **CC BY 4.0** | Primary clean Nepali Devanagari frequency corpus (surface-inflected words + sentence context) | Compatible with Apache-2.0 distribution with attribution; closes the surface-inflection gap (`रहेको`, `गरिएको`, `उनले`, `साथीहरूलाई`). |
| **Akshar Core & MPP / LibreOffice Nepali Lexicon (`akshar_ne_v1`)** | **Apache-2.0 / LGPL-2.1** | Core headwords, curated aliases, morphology stems | Already verified in Akshar's `PROVENANCE.json`. |
| **AI4Bharat Aksharantar (Nepali split, if verified clean)** | **CC BY 4.0 / CC0** | Human-typed Romanized ↔ Devanagari supervision pairs | Verify license & filter out Hindi-leaning spellings (`bhi`, `nahi`) and noisy entries before inclusion; keep held-out splits strictly disjoint from `Nepalipi` and `v3_heldout`. |
| **Akshar Lab Community Dataset (`projectakshar.org/lab`)** | **CC0-1.0 / CC BY 4.0** (explicit user consent) | Real Nepali chat spellings, regional dialectal forms, Nepali district/village/surname entities, and hard disambiguation corrections | Highest-value long-term data moat; strictly opt-in via website Lab (never collected from the offline keyboard). |
| **Nepali Wiktionary / Wikidata Labels (Names & Places)** | **CC0-1.0** (Wikidata) / **CC BY-SA 4.0** (Wiktionary) | Nepali geographic entities, rivers, temples, festivals, and proper names | Prefer **CC0-1.0 Wikidata** labels to avoid share-alike friction in Apache-2.0 bundles. |

### Strict Contamination / Split Isolation Rules
- Compute exact lowercase Romanized + normalized Devanagari deduplication against:
  - `benchmarks/datasets/` (`seed-v1`)
  - `benchmarks/datasets/v2_realworld/` (`v2_realworld`)
  - `benchmarks/datasets/v3_heldout/` (`v3_heldout`)
  - `Nepalipi/transliteration-benchmark` (`public-full`, `sentence-cases`)
- Zero test words or near-duplicate inflections from evaluation suites may appear in the training set.

---

## 3. Synthetic Forward-Romanization Augmentation Pipeline

Because clean Nepali Devanagari text (millions of tokens from Leipzig CC BY 4.0) is ~100× more abundant than paired Romanized↔Devanagari data, generate diverse realistic Romanized training inputs from clean Devanagari words using an open deterministic Python script (`tools/model/synth_romanize.py`):

1. **Canonical phonetic romanization** via Akshar's `NepaliPhonetics.romanize()` rules (preserving `ज्ञ→gy`, `क्ष→ksh/x`, vowel signs, nasalization).
2. **Stochastic Nepali chat-noise sampling** (calibrated against natural Nepali typing statistics):
   - Aspirate / non-aspirate variation (`chha`/`cha`/`xa`, `th`/`t`, `ph`/`f`, `bh`/`v`/`b`, `w`/`b`)
   - Vowel-length & schwa drop (`aa`/`a`, `ii`/`ee`/`i`, `uu`/`oo`/`u`, medial schwa syncope: `garne`, `karmachari`)
   - Nasal dropping (`chhaun`/`chau`, `sanchai`/`sancai`, `gaun`/`gau`)
   - Colloquial contractions (`-iraheko` → `-irako`, `yasto` → `yesto`, `tyasto` → `testo`)
   - Mild expressive elongations (`ramroo`, `hunxaa`) and single-character adjacent-key typos (5% rate)
3. **Frequency-tempered sampling:** Weight sampling probability by $\text{freq}^{0.5}$ so both frequent everyday words and long-tail inflections/entities are well represented.
4. **Mix ratio:** ~70% synthetic Leipzig + Wikidata pairs, ~30% human-typed pairs (Aksharantar Nepali + Akshar Lab community pairs), upsampling human pairs 3× in the final fine-tuning epochs.

---

## 4. Compact Architecture & Quantization-Aware Training (QAT)

Match the proven `v5_tiny` footprint so the model plugs directly into `lib/native/src/main/rust/src/neural_fallback.rs` with zero runtime rewrite:

| Parameter | Target Value | Notes |
| :--- | :--- | :--- |
| Architecture | Character-level Encoder–Decoder Transformer | Pre-LayerNorm, GELU, learned positional embeddings |
| `d_model` / `heads` / `ff_dim` | `192` / `6` / `576` | Matches `v5_tiny` NEON vector widths (192 = 12 × 16-byte NEON lanes) |
| Layers | `5` encoder + `2` decoder | Fast single-step KV-cached decoding |
| Vocabularies | `src`: 29 (`<pad>`, `<ne>`, `a-z`); `tgt`: ~79 Devanagari codepoints | Drops unused `<hi>` tag if Nepali-only |
| Parameters | ~2.9M | ~2.55 MB compressed INT8 (`TLW1`) / ~1.35 MB compressed INT4 (`TLW4`) |
| Loss & regularization | Cross-entropy with label smoothing `0.05`, AdamW, cosine LR decay, dropout `0.1` | 20–30 epochs on 500k–1M word pairs |
| **Quantization** | **QAT (Quantization-Aware Training)** for final 5 epochs | Eliminates post-training INT4/INT8 degradation; exports directly to `TLW1` (INT8, primary) and `TLW4` (per-row signed INT4, optional compact tier). |

### Deterministic `TLW1` / `TLW4` Export
- Write a pure-Python exporter (`tools/model/export_tlw.py`) that emits:
  - `s2s.tlmw` (`TLW1` per-tensor/per-row INT8, or `TLW4` kind=3 per-row packed signed INT4)
  - `model.meta` (`d`, `h`, `enc`, `dec`, `max_src`, `#src`, `#tgt`)
  - `PROVENANCE.json` recording exact dataset URLs, licenses, SHA-256 digests, training script commit SHA, random seed, PyTorch version, and held-out benchmark scores.

---

## 5. Compute & Cost Estimate

A ~2.9M-parameter character transformer with sequence length ≤ 34 is tiny by modern GPU standards:
- **Dataset size:** ~500k–1M `(roman, devanagari)` pairs (~50 MB text).
- **Hardware:** Single consumer GPU (RTX 3060/4070, Apple M-series, or cloud L4/T4/A10G).
- **Wall-clock time:** ~1.5–4 hours for full training + QAT fine-tuning.
- **Estimated cloud cost:** **~$3–$15 USD** total (including hyperparameter sweep and ablations).

---

## 6. F-Droid & Licensing Compliance Strategy

1. **Full reproducibility:** Commit the exact training recipe, data download/cleaning script, seed, and `TLW1`/`TLW4` exporter under `tools/model/` under Apache-2.0.
2. **Clear F-Droid separation:**
   - **Official F-Droid (`offline` flavor):** Continues shipping pure-source deterministic **Architecture A** + Leipzig CC BY 4.0 AKD expansion with **zero** binary model weights unless F-Droid maintainers explicitly approve a reproducible-from-source weight artifact or F-Droid's ML policy permits CC BY 4.0 / CC0 openly trained weights with published scripts.
   - **GitHub Releases / Play Store (`offline` & `full`):** Once trained from verifiable open data and validated on physical Android hardware, the Akshar-owned `v5_tiny`-class INT8 model can ship cleanly under Apache-2.0 / CC BY 4.0 attribution with complete SBOM provenance.

---

## 7. Phased Execution Milestones

1. **M1 — Open corpus assembly:** Build Leipzig CC BY 4.0 + Wikidata CC0 Nepali word/entity pipeline; verify zero overlap with `seed-v1`, `v2_realworld`, `v3_heldout`, and `Nepalipi`.
2. **M2 — Baseline PyTorch trainer + `TLW1` exporter:** Train first Akshar-owned `d=192` INT8 model; validate directly in `lib/native/src/main/rust` via `AKSHAR_TEST_V5_TINY_DIR`.
3. **M3 — QAT INT8 vs INT4 evaluation:** Compare against upstream `v5_tiny` on `v3_heldout` and `Nepalipi`; target ≥ 93% Top-1 on `v3_heldout` and ≥ 65% Top-1 on `Nepalipi` when paired with Akshar's AKD in Arch D.
4. **M4 — Akshar Lab active-learning loop:** Incorporate community-approved hard words and regional Nepali entities from `projectakshar.org/lab` into quarterly model refreshes.
